package org.cangnova.cangjie.cfir.analysis.tests

import org.cangnova.cangjie.cfir.resolve.CfirDiagnosticCollector
import org.cangnova.cangjie.test.sdk.SdkToolchainIdentity
import org.cangnova.cangjie.test.sdk.VersionedDiagnosticDocument
import java.io.File

/**
 * 诊断测试基类：支持 Kotlin/CFIR 风格内联标注
 * `<!DIAGNOSTIC_NAME!>...<!>`。
 */
abstract class AbstractCfirAnalysisDiagnosticsTest : AbstractCfirAnalysisResolveTest() {
    /**
     * 执行单个内联诊断测试。
     *
     * 方法会移除源码中的 `<!...!>` 标记，运行 CFIR 诊断收集器，并把实际诊断
     * 与标记中声明的诊断名称及区间逐项比较。
     */
    protected fun runDiagnosticsTest(testDataFilePath: String) {
        val sourceFile = resolveTestDataPath(testDataFilePath)
        val originalText = loadFile(sourceFile.path)
        val parsed = VersionedDiagnosticDocument.parse(originalText, sourceFile.path)
        val identity = if (parsed.diagnostics.any { it.range != null }) SdkToolchainIdentity.resolve() else null
        val expected =
            parsed.expectedDiagnostics(identity).map { mark ->
                MarkedDiagnostic(mark.name, mark.startOffset, mark.endOffset)
            }
        val cjFile = createCjFile(sourceFile.nameWithoutExtension, parsed.cleanText)

        val session = createTestSession()
        val cfirFile = cjFile.toCfirFile(session = session)
        val diagnosticCollector = CfirDiagnosticCollector()
        resolveToPhase(cfirFile, session, targetPhase, diagnosticCollector)

        val actual =
            diagnosticCollector.rawDiagnostics.map { diagnostic ->
                MarkedDiagnostic(
                    name = normalizeDiagnosticName(diagnostic.factoryName),
                    startOffset = diagnostic.firstRange.startOffset,
                    endOffset = diagnostic.firstRange.endOffset,
                )
            }

        assertDiagnosticsEqual(
            sourceFile = sourceFile,
            expected = expected,
            actual = actual,
            cleanText = parsed.cleanText,
        )
    }

    /**
     * 规范化诊断名称，去除旧式 `CFIR_` 前缀并裁剪空白。
     */
    private fun normalizeDiagnosticName(name: String): String = name.removePrefix("CFIR_").trim()

    /**
     * 比较期望诊断和实际诊断的多重集合。
     *
     * 同一个诊断在同一范围重复出现时按次数比较，并输出缺失/多余诊断的源码片段。
     */
    private fun assertDiagnosticsEqual(
        sourceFile: File,
        expected: List<MarkedDiagnostic>,
        actual: List<MarkedDiagnostic>,
        cleanText: String,
    ) {
        val expectedCounts = expected.groupingBy { it }.eachCount().toMutableMap()
        val actualCounts = actual.groupingBy { it }.eachCount().toMutableMap()

        val allKeys =
            (expectedCounts.keys + actualCounts.keys).sortedWith(
                compareBy<MarkedDiagnostic> { it.startOffset }
                    .thenBy { it.endOffset }
                    .thenBy { it.name },
            )

        val missing = mutableListOf<String>()
        val unexpected = mutableListOf<String>()
        for (key in allKeys) {
            val expectedCount = expectedCounts[key] ?: 0
            val actualCount = actualCounts[key] ?: 0
            if (expectedCount > actualCount) {
                repeat(expectedCount - actualCount) { missing += renderDiagnostic(key, cleanText) }
            } else if (actualCount > expectedCount) {
                repeat(actualCount - expectedCount) { unexpected += renderDiagnostic(key, cleanText) }
            }
        }

        if (missing.isEmpty() && unexpected.isEmpty()) return

        val message =
            buildString {
                appendLine("Inline diagnostic assertion failed for: ${sourceFile.path}")
                if (missing.isNotEmpty()) {
                    appendLine("Missing diagnostics:")
                    missing.forEach { appendLine("  - $it") }
                }
                if (unexpected.isNotEmpty()) {
                    appendLine("Unexpected diagnostics:")
                    unexpected.forEach { appendLine("  - $it") }
                }
            }
        error(message.trimEnd())
    }

    /**
     * 将单个诊断渲染成稳定的错误说明。
     *
     * 渲染内容包含诊断名、偏移区间以及对应源码片段，便于定位标记错位。
     */
    private fun renderDiagnostic(
        diagnostic: MarkedDiagnostic,
        cleanText: String,
    ): String {
        val start = diagnostic.startOffset.coerceIn(0, cleanText.length)
        val end = diagnostic.endOffset.coerceIn(start, cleanText.length)
        val snippet = cleanText.substring(start, end).replace("\n", "\\n")
        return "${diagnostic.name} @ [$start, $end): \"$snippet\""
    }

    /**
     * 标记化诊断的最小比较单元。
     *
     * @property name 规范化后的诊断名称。
     * @property startOffset 诊断范围起始偏移。
     * @property endOffset 诊断范围结束偏移。
     */
    private data class MarkedDiagnostic(
        /** 规范化后的诊断名称。 */
        val name: String,
        /** 诊断范围起始偏移。 */
        val startOffset: Int,
        /** 诊断范围结束偏移。 */
        val endOffset: Int,
    )
}
