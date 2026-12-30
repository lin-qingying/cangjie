package org.cangnova.cangjie.lsp.quickfix

import com.intellij.modcommand.ModDisplayMessage
import org.cangnova.cangjie.lsp.state.LspDocumentStore
import org.eclipse.lsp4j.ApplyWorkspaceEditParams
import org.eclipse.lsp4j.ApplyWorkspaceEditResponse
import org.eclipse.lsp4j.ShowDocumentParams
import org.eclipse.lsp4j.TextDocumentEdit
import org.eclipse.lsp4j.TextDocumentItem
import org.eclipse.lsp4j.jsonrpc.ResponseErrorException
import org.eclipse.lsp4j.services.LanguageClient
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.lang.reflect.Proxy
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

/**
 * quick-fix 命令执行器的单元测试。
 *
 * 覆盖所有前置校验的失败分支（非法载荷、版本/文本过期、客户端能力缺失、未连接客户端），
 * 并用假客户端断言成功路径确实发出带版本号的 `workspace/applyEdit`。
 */
class LspQuickFixCommandHandlerTest {
    private val uri = "file:///workspace/main.cj"

    /**
     * 非法 command payload 与无效果命令直接返回协议错误。
     */
    @Test
    fun `invalid payload and no-op command fail with protocol errors`() {
        val handler = handler()

        assertFailure(handler, listOf("not-json"), "invalid command payload")
        assertFailure(handler, listOf(ModCommandData.Nothing.toJson().toString()), "no applicable effect")
    }

    /**
     * 文档版本变化或旧文本不匹配时拒绝应用，避免旧区间写坏新文档。
     */
    @Test
    fun `stale version or old text rejects the command`() {
        val store = store("current")
        val handler = handler(store = store)

        val versionMismatch = ModCommandData.UpdateFileText(uri, 2, "current", "changed")
        assertFailure(handler, arguments(versionMismatch), "document changed after the quick fix was created")

        val staleText = ModCommandData.UpdateFileText(uri, 1, "stale", "changed")
        assertFailure(handler, arguments(staleText), "source text no longer matches the document")
    }

    /**
     * 客户端未声明 documentChanges、资源操作或 applyEdit 时拒绝执行。
     */
    @Test
    fun `missing client capabilities reject the command`() {
        val store = store("current")

        val delete = ModCommandData.DeleteFile(uri)
        assertFailure(
            handler(store = store, supportsDocumentChanges = { false }),
            arguments(delete),
            "did not advertise workspace edit documentChanges",
        )
        assertFailure(
            handler(store = store, supportsResourceOperation = { false }),
            arguments(delete),
            "does not support the delete resource operation",
        )

        val update = ModCommandData.UpdateFileText(uri, 1, "current", "changed")
        assertFailure(
            handler(store = store, supportsApplyEdit = { false }),
            arguments(update),
            "did not advertise workspace/applyEdit",
        )
    }

    /**
     * 编辑器未连接时无法应用编辑或展示消息。
     */
    @Test
    fun `missing client connection fails the command`() {
        val handler = handler(store = store("current"), client = null)

        assertFailure(
            handler,
            arguments(ModCommandData.UpdateFileText(uri, 1, "current", "changed")),
            "LSP client is not connected",
        )
        assertFailure(
            handler,
            arguments(ModCommandData.Navigate(uri, 1, 0, 0, 0)),
            "LSP client is not connected",
        )
    }

    /**
     * 成功路径：发出带版本文档编辑的 applyEdit，应用后文本为目标文本。
     */
    @Test
    fun `valid update emits versioned workspace edit through client`() {
        val store = store("abc")
        val captured = mutableListOf<ApplyWorkspaceEditParams>()
        val client = fakeClient(captured)
        val handler = handler(store = store, client = client)

        val result =
            handler
                .applyModCommand(
                    arguments(ModCommandData.UpdateFileText(uri, 1, "abc", "abd")),
                ).get(1, TimeUnit.SECONDS)

        assertTrue(result is ApplyWorkspaceEditResponse)
        assertEquals(1, captured.size, "必须恰好发起一次 workspace/applyEdit")
        assertEquals("Apply Cangjie quick fix", captured.single().label)
        val documentChanges = captured.single().edit.documentChanges
        assertNotNull(documentChanges, "有版本且支持 documentChanges 时必须使用带版本文档编辑")
        val textDocumentEdit = documentChanges.single().left as TextDocumentEdit
        assertEquals(1, textDocumentEdit.textDocument.version)
        val textEdit = textDocumentEdit.edits.single().left
        val applied =
            "abc".replaceRange(
                textEdit.range.start.character,
                textEdit.range.end.character,
                textEdit.newText,
            )
        assertEquals("abd", applied)
    }

    /**
     * 展示消息不需要 applyEdit，客户端能力未开启也能完成。
     */
    @Test
    fun `display message completes without apply edit capability`() {
        val captured = mutableListOf<ApplyWorkspaceEditParams>()
        val handler =
            handler(
                store = store("current"),
                client = fakeClient(captured),
                supportsApplyEdit = { false },
            )

        val result =
            handler
                .applyModCommand(
                    arguments(ModCommandData.DisplayMessage("hello", ModDisplayMessage.MessageKind.INFORMATION)),
                ).get(1, TimeUnit.SECONDS)

        assertEquals(true, result)
        assertTrue(captured.isEmpty(), "DisplayMessage 不应触发 applyEdit")
    }

    /**
     * 构造 handler，默认启用全部客户端能力。
     */
    private fun handler(
        store: LspDocumentStore = store("current"),
        client: LanguageClient? = fakeClient(mutableListOf()),
        supportsApplyEdit: () -> Boolean = { true },
        supportsDocumentChanges: () -> Boolean = { true },
        supportsResourceOperation: (String) -> Boolean = { true },
    ): LspQuickFixCommandHandler =
        LspQuickFixCommandHandler(
            documentStore = store,
            clientProvider = { client },
            supportsApplyEdit = supportsApplyEdit,
            supportsDocumentChanges = supportsDocumentChanges,
            supportsResourceOperation = supportsResourceOperation,
        )

    /**
     * 构造只有一个打开文档的文档存储。
     */
    private fun store(text: String): LspDocumentStore =
        LspDocumentStore().apply {
            open(TextDocumentItem(uri, "cangjie", 1, text))
        }

    /**
     * 把命令数据编码为 executeCommand 实参形态。
     */
    private fun arguments(data: ModCommandData): List<Any> = listOf(data.toJson().toString())

    /**
     * 断言命令以指定消息的协议错误失败。
     */
    private fun assertFailure(
        handler: LspQuickFixCommandHandler,
        arguments: List<Any>,
        expectedMessage: String,
    ) {
        val exception =
            assertThrows(ExecutionException::class.java) {
                handler.applyModCommand(arguments).get(1, TimeUnit.SECONDS)
            }
        val error = exception.cause as ResponseErrorException
        val message = error.responseError.message
        assertTrue(message.contains(expectedMessage), "期望错误消息含 `$expectedMessage`，实际：$message")
    }

    /**
     * 构造只实现 applyEdit / showMessage / showDocument 的假 LSP 客户端。
     */
    private fun fakeClient(captured: MutableList<ApplyWorkspaceEditParams>): LanguageClient =
        Proxy.newProxyInstance(
            LanguageClient::class.java.classLoader,
            arrayOf(LanguageClient::class.java),
        ) { _, method, args ->
            when (method.name) {
                "applyEdit" -> {
                    captured += args[0] as ApplyWorkspaceEditParams
                    CompletableFuture.completedFuture(ApplyWorkspaceEditResponse(true))
                }

                "showMessage" -> {
                    CompletableFuture.completedFuture(null)
                }

                "showDocument" -> {
                    CompletableFuture.completedFuture(null)
                }

                "toString" -> {
                    "FakeLanguageClient"
                }

                "hashCode" -> {
                    System.identityHashCode(captured)
                }

                "equals" -> {
                    false
                }

                else -> {
                    throw UnsupportedOperationException("Unexpected client call: ${method.name}")
                }
            }
        } as LanguageClient
}
