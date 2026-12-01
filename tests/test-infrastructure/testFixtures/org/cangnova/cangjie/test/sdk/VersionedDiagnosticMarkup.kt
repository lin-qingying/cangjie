package org.cangnova.cangjie.test.sdk

/** The external-toolchain version that controls a diagnostic expectation. */
enum class DiagnosticVersionAxis {
    CJC_VERSION,
    SDK_VERSION,
}

/** Numeric major/minor/patch version. Suffixes in tool output are ignored after the numeric triplet. */
data class NumericToolchainVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<NumericToolchainVersion> {
    override fun compareTo(other: NumericToolchainVersion): Int =
        compareValuesBy(this, other, NumericToolchainVersion::major, NumericToolchainVersion::minor, NumericToolchainVersion::patch)

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        private val STRICT = Regex("^(\\d+)\\.(\\d+)\\.(\\d+)$")
        private val IN_OUTPUT = Regex("(?<![0-9])(\\d+)\\.(\\d+)\\.(\\d+)(?![0-9])")

        fun parse(value: String): NumericToolchainVersion {
            val match =
                STRICT.matchEntire(value.trim())
                    ?: error("Expected a numeric major.minor.patch version, got '$value'")
            return fromMatch(match)
        }

        fun extract(output: String): NumericToolchainVersion {
            val match =
                IN_OUTPUT.find(output)
                    ?: error("Cannot find a major.minor.patch CJC version in: ${output.take(500)}")
            return fromMatch(match)
        }

        private fun fromMatch(match: MatchResult): NumericToolchainVersion =
            NumericToolchainVersion(
                major = match.groupValues[1].toInt(),
                minor = match.groupValues[2].toInt(),
                patch = match.groupValues[3].toInt(),
            )
    }
}

/** A lower-inclusive/upper-exclusive interval, with optional inclusive exact/comparison bounds. */
data class ToolchainVersionRange(
    val lower: NumericToolchainVersion? = null,
    val lowerInclusive: Boolean = true,
    val upper: NumericToolchainVersion? = null,
    val upperInclusive: Boolean = false,
) {
    init {
        require(lower != null || upper != null) { "Version range cannot be unbounded on both sides" }
        if (lower != null && upper != null) {
            require(lower < upper || (lower == upper && lowerInclusive && upperInclusive)) {
                "Empty or reversed version range: $this"
            }
        }
    }

    fun contains(version: NumericToolchainVersion): Boolean {
        val aboveLower = lower == null || version > lower || (lowerInclusive && version == lower)
        val belowUpper = upper == null || version < upper || (upperInclusive && version == upper)
        return aboveLower && belowUpper
    }

    companion object {
        fun parse(raw: String): ToolchainVersionRange {
            val value = raw.trim()
            if (value.startsWith("[") && (value.endsWith(")") || value.endsWith("]"))) {
                val separator = value.indexOf(',')
                require(separator > 0 && separator == value.lastIndexOf(',')) {
                    "Expected one comma in version interval '$raw'"
                }
                val lower =
                    value
                        .substring(1, separator)
                        .trim()
                        .takeUnless { it == "*" }
                        ?.let(NumericToolchainVersion::parse)
                val upper =
                    value
                        .substring(
                            separator + 1,
                            value.lastIndex,
                        ).trim()
                        .takeUnless { it == "*" }
                        ?.let(NumericToolchainVersion::parse)
                return ToolchainVersionRange(
                    lower = lower,
                    lowerInclusive = true,
                    upper = upper,
                    upperInclusive = value.endsWith("]"),
                )
            }

            val operator =
                listOf(">=", "<=", ">", "<", "=").firstOrNull(value::startsWith)
                    ?: error("Expected [lower, upper), <, <=, >, >=, or = version rule, got '$raw'")
            val version = NumericToolchainVersion.parse(value.removePrefix(operator))
            return when (operator) {
                "=" -> ToolchainVersionRange(version, lowerInclusive = true, upper = version, upperInclusive = true)
                ">=" -> ToolchainVersionRange(lower = version, lowerInclusive = true)
                ">" -> ToolchainVersionRange(lower = version, lowerInclusive = false)
                "<=" -> ToolchainVersionRange(upper = version, upperInclusive = true)
                else -> ToolchainVersionRange(upper = version, upperInclusive = false)
            }
        }
    }
}

data class ExpectedDiagnosticMark(
    val name: String,
    val startOffset: Int,
    val endOffset: Int,
    val range: ToolchainVersionRange?,
)

data class VersionedDiagnosticDocument(
    val cleanText: String,
    val axis: DiagnosticVersionAxis?,
    val diagnostics: List<ExpectedDiagnosticMark>,
    private val filePath: String,
) {
    val hasVersionedRules: Boolean get() = diagnostics.any { it.range != null }

    fun expectedDiagnostics(identity: SdkToolchainIdentity?): List<ExpectedDiagnosticMark> =
        diagnostics.filter { mark ->
            val range = mark.range ?: return@filter true
            val selectedAxis = axis ?: fail("versioned marker requires DIAGNOSTIC_VERSION_AXIS")
            val toolchain = identity ?: fail("versioned marker requires an SDK toolchain identity")
            range.contains(toolchain.version(selectedAxis))
        }

    private fun fail(message: String): Nothing = error("$filePath: $message")

    companion object {
        private val axisDirective = Regex("(?m)^\\s*//\\s*DIAGNOSTIC_VERSION_AXIS:\\s*([A-Z_]+)\\s*$")

        fun parse(
            source: String,
            filePath: String = "<inline>",
        ): VersionedDiagnosticDocument {
            val axes =
                axisDirective
                    .findAll(source)
                    .map { it.groupValues[1] }
                    .distinct()
                    .toList()
            require(axes.size <= 1) { "$filePath: conflicting DIAGNOSTIC_VERSION_AXIS declarations: $axes" }
            val axis =
                axes.singleOrNull()?.let { raw ->
                    runCatching { DiagnosticVersionAxis.valueOf(raw) }
                        .getOrElse { error("$filePath: unknown diagnostic version axis '$raw'") }
                }

            val clean = StringBuilder(source.length)
            val expected = mutableListOf<ExpectedDiagnosticMark>()
            val stack = mutableListOf<OpenMark>()
            var index = 0
            while (index < source.length) {
                if (source.startsWith("<!>", index)) {
                    require(stack.isNotEmpty()) { "$filePath: closing marker without opening marker near offset $index" }
                    val open = stack.removeAt(stack.lastIndex)
                    expected +=
                        open.entries.map { entry ->
                            ExpectedDiagnosticMark(entry.name, open.startOffset, clean.length, entry.range)
                        }
                    index += 3
                    continue
                }
                if (!source.startsWith("<!", index)) {
                    clean.append(source[index++])
                    continue
                }
                // A version comparison can itself contain `>` (`@>1.1.0` / `@>=1.1.0`).
                // Opening markers always end with `!>`, so use that unambiguous delimiter.
                val end = source.indexOf("!>", index + 2)
                require(end >= 0) { "$filePath: unterminated diagnostic marker near offset $index" }
                val payload = source.substring(index + 2, end).trim()
                val entries = splitTopLevelByComma(payload).map { raw -> parseEntry(raw, axis, filePath) }
                require(entries.isNotEmpty()) { "$filePath: no diagnostic name in '<!$payload!>'" }
                stack += OpenMark(entries, clean.length)
                index = end + 2
            }
            require(stack.isEmpty()) {
                val unclosed = stack.flatMap { it.entries }.joinToString { it.name }
                "$filePath: unclosed diagnostic marker(s): $unclosed"
            }
            require(expected.none { it.range != null } || axis != null) {
                "$filePath: versioned diagnostic markers require DIAGNOSTIC_VERSION_AXIS"
            }
            return VersionedDiagnosticDocument(clean.toString(), axis, expected, filePath)
        }

        private data class Entry(
            val name: String,
            val range: ToolchainVersionRange?,
        )

        private data class OpenMark(
            val entries: List<Entry>,
            val startOffset: Int,
        )

        private fun parseEntry(
            raw: String,
            axis: DiagnosticVersionAxis?,
            filePath: String,
        ): Entry {
            val at = raw.indexOf('@')
            val namePart = if (at < 0) raw else raw.substring(0, at)
            val name = namePart.substringBefore('(').trim().removePrefix("CFIR_")
            require(name.isNotEmpty()) { "$filePath: empty diagnostic name in '<!$raw!>'" }
            val rule =
                if (at < 0) {
                    null
                } else {
                    require(axis != null) { "$filePath: versioned marker '$raw' requires DIAGNOSTIC_VERSION_AXIS" }
                    runCatching { ToolchainVersionRange.parse(raw.substring(at + 1)) }
                        .getOrElse { error("$filePath: invalid version rule in '<!$raw!>': ${it.message}") }
                }
            return Entry(name, rule)
        }

        private fun splitTopLevelByComma(raw: String): List<String> {
            val result = mutableListOf<String>()
            var parenDepth = 0
            var bracketDepth = 0
            var start = 0
            raw.forEachIndexed { index, char ->
                when (char) {
                    '(' -> {
                        parenDepth++
                    }

                    ')' -> {
                        if (parenDepth > 0) {
                            parenDepth--
                        } else if (bracketDepth > 0) {
                            bracketDepth--
                        }
                    }

                    '[' -> {
                        bracketDepth++
                    }

                    ']' -> {
                        if (bracketDepth > 0) bracketDepth--
                    }

                    ',' -> {
                        if (parenDepth == 0 && bracketDepth == 0) {
                            result += raw.substring(start, index)
                            start = index + 1
                        }
                    }
                }
            }
            result += raw.substring(start)
            return result.map(String::trim).filter(String::isNotEmpty)
        }
    }
}
