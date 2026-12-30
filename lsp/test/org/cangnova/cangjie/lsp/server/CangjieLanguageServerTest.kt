package org.cangnova.cangjie.lsp.server

import org.cangnova.cangjie.lsp.analysis.AbstractCangjieAnalysisFacade
import org.cangnova.cangjie.lsp.analysis.CangjieAnalysisRequestContext
import org.cangnova.cangjie.lsp.capabilities.CangjieLspFeatureSet
import org.cangnova.cangjie.lsp.framework.AbstractLspIntegrationTest
import org.cangnova.cangjie.lsp.framework.LspIntegrationTestSession
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.cangnova.cangjie.lsp.testkit.LspClientCapabilitiesBuilder
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.eclipse.lsp4j.Diagnostic
import org.eclipse.lsp4j.DiagnosticSeverity
import org.eclipse.lsp4j.Position
import org.eclipse.lsp4j.Range
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 校验语言服务器默认能力和诊断发布通道。
 */
class CangjieLanguageServerTest : AbstractLspIntegrationTest() {
    /**
     * 校验默认服务端通过 push diagnostics 通道发布诊断，不声明 pull diagnostics provider。
     */
    @Test
    fun `default server keeps diagnostics on notification channel over real lsp connection`() {
        val result = session.initializeResult()

        assertNotNull(result.capabilities.textDocumentSync)
        assertNotNull(result.capabilities.completionProvider)
        assertNotNull(result.capabilities.hoverProvider)
        assertNull(result.capabilities.diagnosticProvider)
    }

    /**
     * 校验服务端可以通过真实 LSP 连接发布 facade 产生的诊断。
     */
    @Test
    fun `publishes diagnostics through real lsp connection`() {
        val diagnosticsSession =
            createSession(
                params = LspClientCapabilitiesBuilder.initializeParams(),
                options =
                    defaultServerOptions().copy(
                        analysisFacadeFactory = { RecordingDiagnosticsFacade() },
                    ),
            )

        diagnosticsSession.use {
            it.openDocument(
                uri = "file:///workspace/main.cj",
                text = "let answer = 42",
            )
            // didOpen 只完成状态通知；诊断由后台任务独立发布，必须等待目标文档的完整结果。
            val published =
                it.awaitPublishedDiagnostics("file:///workspace/main.cj") { report ->
                    report.version == 1 && report.diagnostics.size == 1 &&
                        report.diagnostics
                            .single()
                            .message.left == "framework diagnostic"
                }
            val diagnostic = published.diagnostics.single()
            assertEquals("file:///workspace/main.cj", published.uri)
            assertEquals("framework diagnostic", diagnostic.message.left)
            assertEquals(DiagnosticSeverity.Warning, diagnostic.severity)
            assertEquals(Range(Position(0, 0), Position(0, 3)), diagnostic.range)
        }
    }

    /**
     * 校验默认 Analysis API facade 会在文档变更后刷新诊断。
     */
    @Test
    fun `default analysis facade refreshes diagnostics after document changes`() {
        val source =
            """
            import ghost.pkg.MissingSymbol

            func useGreeting(): Int64 {
                return 42
            }
            """.trimIndent()
        withSourceSession(source) { session, uri ->
            val firstPublish =
                session.awaitPublishedDiagnostics(uri) { report ->
                    report.version == 1 && report.diagnostics.any { it.code?.left == "UNRESOLVED_IMPORT" }
                }
            assertEquals(uri, firstPublish.uri)
            assertFalse(firstPublish.diagnostics.isEmpty(), "未收到真实 Analysis API 诊断")

            session.changeDocument(
                uri = uri,
                version = 2,
                newText =
                    """
                    func useGreeting(): Int64 {
                        return 42
                    }
                    """.trimIndent(),
            )
            val secondPublish =
                session.awaitPublishedDiagnostics(uri) { report ->
                    report.version == 2 && report.diagnostics.isEmpty()
                }
            assertEquals(uri, secondPublish.uri)
            assertTrue(secondPublish.diagnostics.isEmpty(), "文档修复后诊断没有刷新为空")
        }
    }

    /**
     * 校验文档关闭后会向客户端发布空诊断以清理旧结果。
     */
    @Test
    fun `default analysis facade clears diagnostics after document closed`() {
        withSourceSession("import missing.symbol") { session, uri ->
            session.awaitPublishedDiagnostics(uri) { report ->
                report.version == 1 && report.diagnostics.any { it.code?.left == "UNRESOLVED_IMPORT" }
            }

            session.closeDocument(uri)
            val secondPublish =
                session.awaitPublishedDiagnostics(uri) { report ->
                    report.version == 1 && report.diagnostics.isEmpty()
                }
            assertEquals(uri, secondPublish.uri)
            assertTrue(secondPublish.diagnostics.isEmpty(), "文档关闭后诊断没有刷新为空")
        }
    }

    private fun withSourceSession(
        source: String,
        action: (LspIntegrationTestSession, String) -> Unit,
    ) {
        LspWorkspaceFixtureBuilder().source("main.cj", source).build().use { fixture ->
            createSession(fixture.initializeParams()).use { session ->
                val uri = fixture.uri("src/main.cj")
                session.openDocument(uri, source)
                action(session, uri)
            }
        }
    }

    /**
     * 测试用诊断 facade。
     */
    private class RecordingDiagnosticsFacade : AbstractCangjieAnalysisFacade() {
        /**
         * 该 facade 只声明诊断能力。
         */
        override val supportedFeatures = CangjieLspFeatureSet(diagnostics = true)

        /**
         * 返回固定的单条测试诊断。
         */
        override fun collectDiagnostics(
            context: CangjieAnalysisRequestContext,
            document: LspTextDocument,
        ): List<Diagnostic> {
            return listOf(
                Diagnostic(
                    Range(Position(0, 0), Position(0, 3)),
                    "framework diagnostic",
                    DiagnosticSeverity.Warning,
                    "cangjie",
                    "framework",
                ),
            )
        }
    }
}
