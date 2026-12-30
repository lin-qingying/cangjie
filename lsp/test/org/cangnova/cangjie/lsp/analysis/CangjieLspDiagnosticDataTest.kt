package org.cangnova.cangjie.lsp.analysis

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * 诊断稳定身份的纯单元测试。
 *
 * 该 JSON 是诊断与后续 `codeAction` 之间的匹配键：字段缺失或类型漂移会让
 * quick fix 静默消失，因此锁死往返与畸形输入拒绝。
 */
class CangjieLspDiagnosticDataTest {
    /**
     * 所有字段经 JSON 往返后保持不变。
     */
    @Test
    fun `diagnostic data round trips through json`() {
        val data =
            CangjieLspDiagnosticData(
                documentUri = "file:///workspace/main.cj",
                documentVersion = 3,
                diagnosticClass = "org.example.DiagnosticImpl",
                factoryName = "RETURN_TYPE_MISMATCH",
                severityName = "ERROR",
                psiStartOffset = 42,
                psiEndOffset = 48,
            )

        assertEquals(data, CangjieLspDiagnosticData.parse(data.toJson()))
        assertEquals(
            data,
            CangjieLspDiagnosticData.parse(
                mapOf(
                    "documentUri" to data.documentUri,
                    "documentVersion" to 3,
                    "diagnosticClass" to data.diagnosticClass,
                    "factoryName" to data.factoryName,
                    "severity" to data.severityName,
                    "psiStartOffset" to 42,
                    "psiEndOffset" to 48,
                ),
            ),
        )
    }

    /**
     * 缺失字段、错误类型与非对象输入统一返回 null，不抛异常。
     */
    @Test
    fun `malformed diagnostic data is rejected`() {
        val valid =
            CangjieLspDiagnosticData(
                "file:///a.cj",
                1,
                "C",
                "F",
                "WARNING",
                0,
                1,
            ).toJson()

        assertNull(CangjieLspDiagnosticData.parse(null))
        assertNull(CangjieLspDiagnosticData.parse("not-an-object"))
        assertNull(CangjieLspDiagnosticData.parse(mapOf("documentUri" to "file:///a.cj")))

        val missingFactory = valid.deepCopy().apply { remove("factoryName") }
        assertNull(CangjieLspDiagnosticData.parse(missingFactory))

        val wrongVersion = valid.deepCopy().apply { addProperty("documentVersion", "1") }
        assertNull(CangjieLspDiagnosticData.parse(wrongVersion))

        val wrongOffset = valid.deepCopy().apply { addProperty("psiStartOffset", "zero") }
        assertNull(CangjieLspDiagnosticData.parse(wrongOffset))
    }
}
