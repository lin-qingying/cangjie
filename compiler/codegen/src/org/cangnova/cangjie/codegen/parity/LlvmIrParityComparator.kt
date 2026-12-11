package org.cangnova.cangjie.codegen.parity

/**
 * LLVM IR parity 比较前的规范化选项。
 */
data class LlvmIrNormalizationOptions(
    /**
     * 是否排序顶层声明以消除声明顺序差异。
     */
    val sortTopLevelDeclarations: Boolean = true,
    /**
     * 是否折叠连续空行。
     */
    val collapseEmptyLines: Boolean = true,
    /**
     * 是否忽略 LLVM 注释行。
     */
    val ignoreCommentLines: Boolean = true,
)

/**
 * LLVM IR 首个差异项。
 */
data class LlvmIrDiffEntry(
    /**
     * 差异所在的 1-based 行号。
     */
    val lineNumber: Int,
    /**
     * 期望 IR 中的行；实际多出行时为空。
     */
    val expected: String?,
    /**
     * 实际 IR 中的行；期望多出行时为空。
     */
    val actual: String?,
)

/**
 * LLVM IR parity 比较结果。
 */
data class LlvmIrComparisonResult(
    /**
     * 规范化后 IR 是否完全一致。
     */
    val matches: Boolean,
    /**
     * 规范化后的期望 IR。
     */
    val normalizedExpected: String,
    /**
     * 规范化后的实际 IR。
     */
    val normalizedActual: String,
    /**
     * 首个差异；完全一致时为空。
     */
    val firstDiff: LlvmIrDiffEntry?,
)

/**
 * LLVM IR 文本 parity 比较器。
 */
class LlvmIrParityComparator(
    /**
     * 当前比较器使用的规范化选项。
     */
    private val options: LlvmIrNormalizationOptions = LlvmIrNormalizationOptions(),
) {
    /**
     * 对 LLVM IR 文本做稳定规范化。
     */
    fun normalize(ir: String): String {
        val normalizedLines = ir
            .replace("\r\n", "\n")
            .split('\n')
            .map { it.removePrefix("\uFEFF").trimEnd() }

        val maybeSorted = if (options.sortTopLevelDeclarations) {
            sortTopLevelDeclarations(normalizedLines)
        } else {
            normalizedLines
        }

        val withoutComments = if (options.ignoreCommentLines) {
            maybeSorted.filterNot { it.trimStart().startsWith(";") }
        } else {
            maybeSorted
        }

        val withoutSourceFilename = withoutComments.filterNot { it.trimStart().startsWith("source_filename =") }
        val withoutAbiAlignment = withoutSourceFilename.map { it.replace(Regex(""", align [0-9]+"""), "") }
        val withoutNoOpAliases = canonicalizeNoOpAliases(withoutAbiAlignment)
        val canonicalValues = canonicalizeLocalValueNames(withoutNoOpAliases)
        val canonicalSyntax = canonicalValues.map(::canonicalizeLiteralSyntax)

        val compacted = if (options.collapseEmptyLines) {
            collapseEmptyLines(canonicalSyntax)
        } else {
            canonicalSyntax
        }

        return trimOuterEmptyLines(compacted).joinToString("\n").trimEnd()
    }



    /**
     * Remove representation-only aliases that disappear with opaque pointers or
     * are emitted as identity values by the structured builder.
     */
    private fun canonicalizeNoOpAliases(lines: List<String>): List<String> {
        val result = mutableListOf<String>()
        val valueName = """%[-a-zA-Z$._0-9]+"""
        val pointerBitcast = Regex("""^\s*($valueName)\s*=\s*bitcast\s+(\S+)\s+($valueName)\s+to\s+(\S+)\s*$""")
        val integerAdd = Regex("""^\s*($valueName)\s*=\s*add\s+i[0-9]+\s+($valueName|[-+]?[0-9]+),\s*($valueName|[-+]?[0-9]+)\s*$""")
        val valueReference = Regex(valueName)
        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            if (!line.trimStart().startsWith("define ")) {
                result += line
                index++
                continue
            }
            result += line
            index++
            val body = mutableListOf<String>()
            while (index < lines.size && lines[index] != "}") {
                body += lines[index]
                index++
            }
            val aliases = linkedMapOf<String, String>()
            val removed = hashSetOf<String>()
            fun resolveAlias(name: String): String {
                var current = name
                val seen = hashSetOf<String>()
                while (seen.add(current)) current = aliases[current] ?: return current
                return current
            }
            for (instruction in body) {
                val bitcast = pointerBitcast.matchEntire(instruction)
                if (bitcast != null) {
                    val sourceType = bitcast.groupValues[2]
                    val targetType = bitcast.groupValues[4]
                    val pointerTypes = { type: String -> type == "ptr" || type.endsWith("*") }
                    if (pointerTypes(sourceType) && pointerTypes(targetType)) {
                        val name = bitcast.groupValues[1]
                        aliases[name] = bitcast.groupValues[3]
                        removed += name
                        continue
                    }
                }
                val add = integerAdd.matchEntire(instruction)
                if (add != null) {
                    val left = add.groupValues[2]
                    val right = add.groupValues[3]
                    val source = when {
                        left == "0" -> right
                        right == "0" -> left
                        else -> null
                    }
                    if (source != null) {
                        val name = add.groupValues[1]
                        aliases[name] = source
                        removed += name
                    }
                }
            }
            body.filterNot { instruction ->
                val bitcast = pointerBitcast.matchEntire(instruction)
                val add = integerAdd.matchEntire(instruction)
                (bitcast != null && bitcast.groupValues[1] in removed) ||
                    (add != null && add.groupValues[1] in removed)
            }.forEach { instruction ->
                result += valueReference.replace(instruction) { match -> resolveAlias(match.value) }
            }
            if (index < lines.size && lines[index] == "}") {
                result += lines[index]
                index++
            }
        }
        return result
    }

    /**
     * Canonicalize instruction-result names while preserving function parameters,
     * basic-block labels, global symbols and identified LLVM types.
     */
    private fun canonicalizeLocalValueNames(lines: List<String>): List<String> {
        val definitions = linkedMapOf<String, String>()
        var inFunctionBody = false
        val definition = Regex("""^\s*(%[-a-zA-Z$._0-9]+)\s*=""")
        val value = Regex("""%[-a-zA-Z$._0-9]+""")
        return lines.map { line ->
            if (line.trimStart().startsWith("define ")) {
                inFunctionBody = true
                return@map line
            }
            if (!inFunctionBody) return@map line
            if (line == "}") {
                inFunctionBody = false
                return@map line
            }
            definition.find(line)?.groupValues?.get(1)?.let { name ->
                definitions.getOrPut(name) { "%ssa" + definitions.size }
            }
            value.replace(line) { match -> definitions[match.value] ?: match.value }
        }
    }

    /**
     * Normalize equivalent LLVM spellings used by different construction APIs.
     */
    private fun canonicalizeLiteralSyntax(line: String): String {
        val withoutPredecessorComments = line.replace(Regex("""\s+;\s*preds =.*$"""), "")
        val booleans = withoutPredecessorComments
            .replace(Regex("""\bi1\s+1\b"""), "i1 true")
            .replace(Regex("""\bi1\s+0\b"""), "i1 false")
        val floating = Regex("""(?<![A-Za-z0-9_])[-+]?(?:[0-9]+\.[0-9]*|\.[0-9]+)(?:[eE][-+]?[0-9]+)?""")
        return floating.replace(booleans) { match ->
            val value = java.math.BigDecimal(match.value).stripTrailingZeros().toPlainString()
            if (value.contains('.')) value else "$value.0"
        }
    }

    /**
     * 比较两段 LLVM IR 文本的规范化结果。
     */
    fun compare(expected: String, actual: String): LlvmIrComparisonResult {
        val normalizedExpected = normalize(expected)
        val normalizedActual = normalize(actual)
        val diff = firstDiff(normalizedExpected, normalizedActual)
        return LlvmIrComparisonResult(
            matches = diff == null,
            normalizedExpected = normalizedExpected,
            normalizedActual = normalizedActual,
            firstDiff = diff,
        )
    }

    /**
     * 格式化首个差异报告。
     */
    fun formatFirstDiffReport(result: LlvmIrComparisonResult): String {
        val diff = result.firstDiff ?: return "LLVM-IR parity matched."
        val expected = diff.expected ?: "<missing>"
        val actual = diff.actual ?: "<missing>"
        val expectedLines = result.normalizedExpected.lines()
        val actualLines = result.normalizedActual.lines()
        val start = (diff.lineNumber - 2).coerceAtLeast(1)
        val end = (diff.lineNumber + 2).coerceAtMost(maxOf(expectedLines.size, actualLines.size))
        return buildString {
            appendLine("LLVM-IR parity mismatch")
            appendLine("line: " + diff.lineNumber)
            appendLine("expected: " + expected)
            appendLine("actual  : " + actual)
            appendLine("normalized expected:")
            appendLine(result.normalizedExpected)
            appendLine("normalized actual:")
            appendLine(result.normalizedActual)
        }.trimEnd()
    }

    /**
     * 查找两段规范化 IR 文本的首个行级差异。
     */
    private fun firstDiff(expected: String, actual: String): LlvmIrDiffEntry? {
        val expectedLines = expected.split('\n')
        val actualLines = actual.split('\n')
        val limit = maxOf(expectedLines.size, actualLines.size)
        for (index in 0 until limit) {
            val left = expectedLines.getOrNull(index)
            val right = actualLines.getOrNull(index)
            if (left != right) {
                return LlvmIrDiffEntry(
                    lineNumber = index + 1,
                    expected = left,
                    actual = right,
                )
            }
        }
        return null
    }

    /**
     * 排序函数体之外的顶层声明，保留函数体内部顺序。
     */
    private fun sortTopLevelDeclarations(lines: List<String>): List<String> {
        val prefix = mutableListOf<String>()
        val declarations = mutableListOf<String>()
        val body = mutableListOf<String>()

        var inFunctionBody = false
        lines.forEach { rawLine ->
            val line = rawLine
            when {
                line.trimStart().startsWith("define ") -> {
                    inFunctionBody = true
                    body += line
                }
                inFunctionBody -> {
                    body += line
                    if (line == "}") {
                        inFunctionBody = false
                    }
                }
                line.startsWith("declare ") || line.startsWith("%") || line.startsWith("@") -> declarations += line
                else -> prefix += line
            }
        }

        return prefix + declarations.sorted() + body
    }

    /**
     * 折叠连续空行。
     */
    private fun collapseEmptyLines(lines: List<String>): List<String> = lines.filterNot(String::isBlank)

    /**
     * 裁剪首尾空行。
     */
    private fun trimOuterEmptyLines(lines: List<String>): List<String> {
        if (lines.isEmpty()) return lines
        var start = 0
        var end = lines.lastIndex
        while (start <= end && lines[start].isBlank()) start++
        while (end >= start && lines[end].isBlank()) end--
        if (start > end) return emptyList()
        return lines.subList(start, end + 1)
    }
}
