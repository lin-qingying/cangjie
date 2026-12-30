package org.cangnova.cangjie.lsp.analysis

import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.eclipse.lsp4j.Position
import org.eclipse.lsp4j.TextEdit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 文本差异编辑计算的纯单元测试。
 *
 * 只依赖 [LspTextDocument] 的坐标换算，验证最小编辑范围、编辑应用结果、CRLF 与 UTF-16 代理对。
 */
class LspTextEditsComputerTest {
    /**
     * 文本未变化时不产生任何编辑。
     */
    @Test
    fun `identical text produces no edits`() {
        val text = "func twice(value: Int64): Int64 { return value * 2 }"
        val edits = LspTextEditsComputer.computeTextEdits(document(text), text, text)

        assertTrue(edits.isEmpty(), "相同文本不应产生编辑，实际 $edits")
    }

    /**
     * 单个标识符改名只替换该 token，不整文件重写。
     */
    @Test
    fun `single rename produces a minimal edit`() {
        val oldText = "func twice(value: Int64): Int64 {\n    return value * 2\n}\n"
        val newText = oldText.replace("twice", "doubled")

        val edits = LspTextEditsComputer.computeTextEdits(document(oldText), oldText, newText)

        assertEquals(1, edits.size, "单点改名应只产生一个编辑，实际 $edits")
        assertEquals(Position(0, 5), edits.single().range.start)
        assertEquals(Position(0, 10), edits.single().range.end)
        assertEquals("doubled", edits.single().newText)
        assertEquals(newText, apply(oldText, edits))
    }

    /**
     * 多处出现时每处各自产生编辑，应用后的文本与目标完全一致。
     */
    @Test
    fun `multiple occurrences produce independent edits`() {
        val oldText = "func twice(value: Int64): Int64 {\n    return twice(value)\n}\n"
        val newText = oldText.replace("twice", "doubled")

        val edits = LspTextEditsComputer.computeTextEdits(document(oldText), oldText, newText)

        assertEquals(2, edits.size, "两处出现应产生两个编辑，实际 $edits")
        assertEquals(newText, apply(oldText, edits))
    }

    /**
     * 纯插入且旧中间段为空时，编辑位置必须保留公共前缀偏移，不能落回文件开头。
     */
    @Test
    fun `insertion after common prefix keeps prefix offset`() {
        val oldText = "package sample.app\nfunc use(): Int64 { return helper() }"
        val newText = "package sample.app\n\nimport sample.lib.helper\n\nfunc use(): Int64 { return helper() }"

        val edits = LspTextEditsComputer.computeTextEdits(document(oldText), oldText, newText)

        assertEquals(1, edits.size, "纯插入应只有一个编辑，实际 $edits")
        assertEquals(Position(1, 0), edits.single().range.start, "插入点必须在 package 行之后（下一行行首）")
        assertEquals(Position(1, 0), edits.single().range.end, "纯插入编辑范围应为空")
        assertEquals("\nimport sample.lib.helper\n\n", edits.single().newText)
        assertEquals(newText, apply(oldText, edits), "应用后文本必须与目标一致")
    }

    /**
     * 空文本插入与全文删除都表达为有效编辑。
     */
    @Test
    fun `insertion into empty document and full deletion are represented`() {
        val insertEdits = LspTextEditsComputer.computeTextEdits(document(""), "", "let x = 1\n")
        val deleteEdits = LspTextEditsComputer.computeTextEdits(document("let x = 1\n"), "let x = 1\n", "")

        assertEquals("let x = 1\n", apply("", insertEdits))
        assertEquals("", apply("let x = 1\n", deleteEdits))
    }

    /**
     * CRLF 文档使用规范化文本计算 offset，编辑坐标仍落在客户端原始行列表位置上。
     */
    @Test
    fun `crlf document maps edits through analysis coordinates`() {
        val rawText = "func a() {\r\n    twice()\r\n}\r\n"
        val document = document(rawText)
        val oldAnalysisText = document.analysisText
        val newAnalysisText = oldAnalysisText.replace("twice", "doubled")

        val edits = LspTextEditsComputer.computeTextEdits(document, oldAnalysisText, newAnalysisText)

        assertEquals(1, edits.size, "CRLF 文档应产生一个局部编辑，实际 $edits")
        assertEquals(Position(1, 4), edits.single().range.start)
        assertEquals(Position(1, 9), edits.single().range.end)
        assertEquals("func a() {\r\n    doubled()\r\n}\r\n", apply(rawText, edits), "应用编辑必须保留原始 CRLF 行尾")
    }

    /**
     * 代理对按 UTF-16 码元计列，前面的 emoji 不能让后续编辑错位。
     */
    @Test
    fun `surrogate pair before rename keeps utf16 columns`() {
        val oldText = "let x = \"😀\"; twice()"
        val newText = oldText.replace("twice", "doubled")

        val edits = LspTextEditsComputer.computeTextEdits(document(oldText), oldText, newText)

        assertEquals(1, edits.size)
        assertEquals(Position(0, 14), edits.single().range.start)
        assertEquals(Position(0, 19), edits.single().range.end)
        assertEquals(newText, apply(oldText, edits))
    }

    /**
     * 把编辑应用到文本（按起始 offset 倒序，避免前序编辑影响后序坐标）。
     */
    private fun apply(
        text: String,
        edits: List<TextEdit>,
    ): String {
        var result = text
        edits
            .sortedByDescending { LspTextDocument.offsetAt(text, it.range.start) }
            .forEach { edit ->
                val start = LspTextDocument.offsetAt(result, edit.range.start)
                val end = LspTextDocument.offsetAt(result, edit.range.end).coerceAtLeast(start)
                result = result.replaceRange(start, end, edit.newText)
            }
        return result
    }

    /**
     * 构造测试用文档快照。
     */
    private fun document(text: String): LspTextDocument = LspTextDocument("file:///edit.cj", "cangjie", 1, text)
}
