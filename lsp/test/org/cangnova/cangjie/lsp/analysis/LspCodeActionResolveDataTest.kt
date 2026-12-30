package org.cangnova.cangjie.lsp.analysis

import com.google.gson.JsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * 通用 codeAction resolve 定位数据的纯单元测试。
 *
 * 兼容 `JsonObject`（lsp4j 反序列化）与 `Map`（内部构造）两种输入形态，拒绝空字段与缺字段。
 */
class LspCodeActionResolveDataTest {
    /**
     * 完整字段经 JsonObject 与 Map 两种形态解析结果一致。
     */
    @Test
    fun `resolve data parses from json and map`() {
        val expected =
            LspCodeActionResolveData(
                documentUri = "file:///workspace/main.cj",
                diagnosticFactoryName = "UNRESOLVED_REFERENCE",
                startLine = 2,
                startCharacter = 27,
                endLine = 2,
                endCharacter = 32,
            )
        val json =
            JsonObject().apply {
                addProperty("documentUri", expected.documentUri)
                addProperty("diagnosticFactoryName", expected.diagnosticFactoryName)
                addProperty("startLine", expected.startLine)
                addProperty("startCharacter", expected.startCharacter)
                addProperty("endLine", expected.endLine)
                addProperty("endCharacter", expected.endCharacter)
            }

        assertEquals(expected, LspCodeActionResolveData.parse(json))
        assertEquals(
            expected,
            LspCodeActionResolveData.parse(
                mapOf(
                    "documentUri" to expected.documentUri,
                    "diagnosticFactoryName" to expected.diagnosticFactoryName,
                    "startLine" to expected.startLine,
                    "startCharacter" to expected.startCharacter,
                    "endLine" to expected.endLine,
                    "endCharacter" to expected.endCharacter,
                ),
            ),
        )
    }

    /**
     * 空串、缺失字段、错误类型与非对象输入统一返回 null。
     */
    @Test
    fun `invalid resolve data is rejected`() {
        assertNull(LspCodeActionResolveData.parse(null))
        assertNull(LspCodeActionResolveData.parse("not-an-object"))
        assertNull(LspCodeActionResolveData.parse(mapOf("documentUri" to "file:///a.cj")))
        assertNull(
            LspCodeActionResolveData.parse(
                mapOf(
                    "documentUri" to "file:///a.cj",
                    "diagnosticFactoryName" to " ",
                    "startLine" to 0,
                    "startCharacter" to 0,
                    "endLine" to 0,
                    "endCharacter" to 1,
                ),
            ),
            "空白 factoryName 应被拒绝",
        )
        assertNull(
            LspCodeActionResolveData.parse(
                mapOf(
                    "documentUri" to "file:///a.cj",
                    "diagnosticFactoryName" to "F",
                    "startLine" to "zero",
                    "startCharacter" to 0,
                    "endLine" to 0,
                    "endCharacter" to 1,
                ),
            ),
            "非数字行号应被拒绝",
        )
    }
}
