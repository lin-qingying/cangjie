package org.cangnova.cangjie.lsp.quickfix

import com.intellij.modcommand.ModDisplayMessage
import org.cangnova.cangjie.lsp.state.LspDocumentStore
import org.eclipse.lsp4j.TextDocumentItem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * quick-fix 命令传输数据的纯单元测试。
 *
 * 覆盖 JSON 往返、能力查询与文本更新对文档版本的校验；这些是 LSP 与平台 ModCommand
 * 之间的边界，出错会表现为客户端应用错版本编辑或静默无操作。
 */
class ModCommandDataTest {
    private val uri = "file:///workspace/main.cj"

    /**
     * 所有命令变体经 JSON 序列化再解析后与原始对象一致。
     */
    @Test
    fun `all variants round trip through json`() {
        val values: List<ModCommandData> =
            listOf(
                ModCommandData.Nothing,
                ModCommandData.Composite(
                    listOf(
                        ModCommandData.UpdateFileText(uri, 2, "old", "new"),
                        ModCommandData.CreateFile("file:///workspace/new.cj", ModCommandData.CreateFile.Content.Text("content")),
                        ModCommandData.CreateFile("file:///workspace/dir", ModCommandData.CreateFile.Content.Directory),
                        ModCommandData.CreateFile("file:///workspace/bin", ModCommandData.CreateFile.Content.Binary("AQID")),
                        ModCommandData.DeleteFile(uri),
                        ModCommandData.MoveFile(uri, "file:///workspace/moved.cj"),
                        ModCommandData.Navigate(uri, 3, 1, 4, 2),
                        ModCommandData.DisplayMessage("done", ModDisplayMessage.MessageKind.INFORMATION),
                    ),
                ),
            )

        values.forEach { value ->
            assertEquals(value, ModCommandData.parse(value.toJson()), "JSON 往返不一致：$value")
        }
    }

    /**
     * 合法 JSON 字符串与 Map 形态都能被解析；畸形载荷统一返回 null。
     */
    @Test
    fun `parse accepts string and map payloads and rejects malformed input`() {
        val data = ModCommandData.UpdateFileText(uri, null, "a", "b")

        assertEquals(data, ModCommandData.parse(data.toJson().toString()))
        assertEquals(
            data,
            ModCommandData.parse(mapOf("kind" to "updateFileText", "documentUri" to uri, "oldText" to "a", "newText" to "b")),
        )
        assertNull(ModCommandData.parse(null))
        assertNull(ModCommandData.parse("not json"))
        assertNull(ModCommandData.parse("{}"))
        assertNull(ModCommandData.parse("""{"kind":"updateFileText","documentUri":"$uri"}"""))
        assertNull(ModCommandData.parse("""{"kind":"createFile","fileUri":"$uri","contentKind":"unknown"}"""))
        assertNull(ModCommandData.parse("""{"kind":"displayMessage","message":"x","messageKind":"NOPE"}"""))
    }

    /**
     * 是否产生效果、是否需要调客户端 applyEdit 由命令树决定。
     */
    @Test
    fun `effect and apply edit flags aggregate over composites`() {
        val update = ModCommandData.UpdateFileText(uri, null, "a", "b")
        val navigate = ModCommandData.Navigate(uri, null, 0, 0, 0)
        val message = ModCommandData.DisplayMessage("x", ModDisplayMessage.MessageKind.INFORMATION)

        assertFalse(ModCommandData.Nothing.hasEffect())
        assertTrue(ModCommandData.Composite(listOf(ModCommandData.Nothing, update)).hasEffect())
        assertFalse(ModCommandData.Composite(listOf(ModCommandData.Nothing)).hasEffect())

        assertFalse(navigate.requiresApplyEdit())
        assertFalse(message.requiresApplyEdit())
        assertTrue(update.requiresApplyEdit())
        assertTrue(ModCommandData.Composite(listOf(update, message)).requiresApplyEdit())
        assertFalse(ModCommandData.Composite(listOf(navigate, message)).requiresApplyEdit())
    }

    /**
     * 文件操作类命令声明所需的客户端资源操作；二进制创建在 LSP 不可执行。
     */
    @Test
    fun `resource operations determine document changes requirement`() {
        val composite =
            ModCommandData.Composite(
                listOf(
                    ModCommandData.CreateFile("file:///a", ModCommandData.CreateFile.Content.Directory),
                    ModCommandData.DeleteFile("file:///b"),
                    ModCommandData.MoveFile("file:///c", "file:///d"),
                ),
            )

        assertEquals(setOf("create", "delete", "rename"), composite.requiredResourceOperations())
        assertTrue(composite.requiresDocumentChanges())
        assertFalse(ModCommandData.Nothing.requiresDocumentChanges())
        assertTrue(
            ModCommandData.CreateFile("file:///a", ModCommandData.CreateFile.Content.Text("x")).isLspExecutable(),
        )
        assertFalse(
            ModCommandData.CreateFile("file:///a", ModCommandData.CreateFile.Content.Binary("AQ==")).isLspExecutable(),
        )
    }

    /**
     * 文本更新按文档版本与旧文本校验；连续更新必须首尾相接。
     */
    @Test
    fun `applicability checks document version and chained old text`() {
        val store = LspDocumentStore()
        store.open(TextDocumentItem(uri, "cangjie", 1, "old"))

        assertTrue(ModCommandData.UpdateFileText(uri, 1, "old", "new").isApplicableTo(store))
        assertFalse(ModCommandData.UpdateFileText(uri, 2, "old", "new").isApplicableTo(store))
        assertFalse(ModCommandData.UpdateFileText(uri, 1, "stale", "new").isApplicableTo(store))
        assertFalse(
            ModCommandData
                .UpdateFileText(uri, 1, "old", "new")
                .copy(documentVersion = null)
                .copy(oldText = "stale")
                .isApplicableTo(store),
            "无版本号时仍需校验旧文本",
        )

        val chained =
            ModCommandData.Composite(
                listOf(
                    ModCommandData.UpdateFileText(uri, 1, "old", "new"),
                    ModCommandData.UpdateFileText(uri, 1, "new", "newer"),
                ),
            )
        val disconnected =
            ModCommandData.Composite(
                listOf(
                    ModCommandData.UpdateFileText(uri, 1, "old", "new"),
                    ModCommandData.UpdateFileText(uri, 1, "old", "newer"),
                ),
            )
        assertTrue(chained.isApplicableTo(store))
        assertFalse(disconnected.isApplicableTo(store))
    }

    /**
     * 未打开文档只在没有版本约束且旧文本明确时可用。
     */
    @Test
    fun `unopened document with version constraint is not applicable`() {
        val store = LspDocumentStore()
        val otherUri = "file:///workspace/other.cj"

        assertTrue(ModCommandData.UpdateFileText(otherUri, null, "text", "changed").isApplicableTo(store))
        assertFalse(ModCommandData.UpdateFileText(otherUri, 1, "text", "changed").isApplicableTo(store))
    }

    /**
     * import 被插到文件头时，`package` 必须被移回首行。
     */
    @Test
    fun `normalize package first moves displaced package back to top`() {
        val old = "package sample.app\nfunc use(): Int64 { return helper() }"
        val broken = "\nimport sample.lib.helper\n\npackage sample.app\nfunc use(): Int64 { return helper() }"
        val normalized = normalizePackageFirst(old, broken)
        assertTrue(normalized.startsWith("package sample.app\n"), "package 必须在首行：$normalized")
        assertTrue(
            normalized.indexOf("import sample.lib.helper") > normalized.indexOf("package sample.app"),
            "import 必须位于 package 之后：$normalized",
        )
        assertTrue(normalized.contains("func use(): Int64"), "原有代码必须保留：$normalized")
    }

    /**
     * package 已在首行或原文件没有 package 时保持文本不变。
     */
    @Test
    fun `normalize package first leaves already valid text unchanged`() {
        val old = "package sample.app\nfunc f(): Int64 { return 1 }"
        val valid = "package sample.app\nimport sample.lib.helper\nfunc f(): Int64 { return 1 }"
        assertEquals(valid, normalizePackageFirst(old, valid))

        val noPackage = "func f(): Int64 { return 1 }"
        assertEquals("import sample.lib.helper\n$noPackage", normalizePackageFirst(noPackage, "import sample.lib.helper\n$noPackage"))
    }
}
