package org.cangnova.cangjie.lsp.hints

import org.cangnova.cangjie.codeinsight.hints.CangJieInlayHint
import org.cangnova.cangjie.codeinsight.hints.CangJieInlayHintKind
import org.cangnova.cangjie.codeinsight.hints.CangJieInlayHintLabelPart
import org.cangnova.cangjie.codeinsight.hints.CangJieInlayHintTarget
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.eclipse.lsp4j.InlayHintKind
import org.eclipse.lsp4j.Position
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 共享 inlay hint → LSP 协议对象的转换测试。
 *
 * 协议只接受单字符串标签；这里锁死标签拼接、类别映射、tooltip 与 CRLF 文档坐标。
 */
class CangjieLspInlayHintConverterTest {
    /**
     * 标签片段折叠成单个字符串，位置、padding 与 tooltip 原样传递。
     */
    @Test
    fun `type hint converts position label padding and tooltip`() {
        val document = document("let a = 1\nlet b = Square()\n")
        val hint =
            hint(
                offset = document.analysisText.indexOf("Square()"),
                kind = CangJieInlayHintKind.TYPE,
                label = listOf(": ", "Square"),
                paddingLeft = true,
                paddingRight = false,
                tooltip = "inferred type",
            )

        val converted = CangjieLspInlayHintConverter.toInlayHint(document, hint)

        assertEquals(Position(1, 8), converted.position)
        assertTrue(converted.label.isLeft, "标签必须是单字符串分支")
        assertEquals(": Square", converted.label.left)
        assertEquals(InlayHintKind.Type, converted.kind)
        assertTrue(converted.paddingLeft)
        assertEquals(false, converted.paddingRight)
        assertTrue(converted.tooltip.isLeft, "tooltip 必须是纯文本分支")
        assertEquals("inferred type", converted.tooltip.left)
    }

    /**
     * 共享类别映射到协议类别；`OTHER` 在协议里没有对应值，保持 null。
     */
    @Test
    fun `kinds map to protocol values and other stays unset`() {
        val document = document("f()")

        val parameter =
            CangjieLspInlayHintConverter.toInlayHint(
                document,
                hint(1, CangJieInlayHintKind.PARAMETER_NAME, listOf("value")),
            )
        val other =
            CangjieLspInlayHintConverter.toInlayHint(
                document,
                hint(1, CangJieInlayHintKind.OTHER, listOf("custom")),
            )

        assertEquals(InlayHintKind.Parameter, parameter.kind)
        assertNull(other.kind, "OTHER 不应映射到协议类别")
        assertNull(parameter.tooltip, "无 tooltip 时不得写入空串")
    }

    /**
     * CRLF 文档的提示 offset 属于规范化文本，转换坐标必须按 analysis 文本解释。
     */
    @Test
    fun `crlf document resolves position from analysis text`() {
        val rawText = "let a = 1\r\nlet b = 2\r\n"
        val document = document(rawText)
        val analysisOffset = document.analysisText.indexOf("2")

        val converted =
            CangjieLspInlayHintConverter.toInlayHint(
                document,
                hint(analysisOffset, CangJieInlayHintKind.TYPE, listOf(": Int64")),
            )

        assertEquals(Position(1, 8), converted.position)
    }

    /**
     * 构造共享提示。
     */
    private fun hint(
        offset: Int,
        kind: CangJieInlayHintKind,
        label: List<String>,
        paddingLeft: Boolean = false,
        paddingRight: Boolean = false,
        tooltip: String? = null,
    ): CangJieInlayHint =
        CangJieInlayHint(
            offset = offset,
            paddingLeft = paddingLeft,
            paddingRight = paddingRight,
            kind = kind,
            target = CangJieInlayHintTarget.LOCAL_VARIABLE_TYPE,
            label = label.map { CangJieInlayHintLabelPart(it) },
            tooltip = tooltip,
        )

    /**
     * 构造测试用文档快照。
     */
    private fun document(text: String): LspTextDocument = LspTextDocument("file:///hint.cj", "cangjie", 1, text)
}
