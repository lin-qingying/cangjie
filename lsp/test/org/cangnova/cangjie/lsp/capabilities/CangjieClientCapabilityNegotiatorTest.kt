package org.cangnova.cangjie.lsp.capabilities

import org.cangnova.cangjie.lsp.testkit.LspClientCapabilitiesBuilder
import org.eclipse.lsp4j.ClientCapabilities
import org.eclipse.lsp4j.GeneralClientCapabilities
import org.eclipse.lsp4j.InitializeParams
import org.eclipse.lsp4j.PositionEncodingKind
import org.eclipse.lsp4j.PublishDiagnosticsCapabilities
import org.eclipse.lsp4j.TextDocumentClientCapabilities
import org.eclipse.lsp4j.WorkspaceClientCapabilities
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 客户端能力协商的纯单元测试。
 *
 * 集成测试只覆盖「最小客户端 / 全功能客户端」两个端点；这里逐字段覆盖协商规则：
 * 核心能力默认开启、高级能力必须显式声明、诊断通道回退策略、编码选择与工作区能力开关。
 */
class CangjieClientCapabilityNegotiatorTest {
    private val defaults = CangjieLspFeatureSet.frameworkDefaults()
    private val descriptor = CangjieLanguageServerDescriptor()

    /**
     * 客户端未上报能力时保留核心能力，隐藏所有需显式声明的高级能力。
     */
    @Test
    fun `minimal client keeps core features and hides advanced features`() {
        val negotiation = negotiate(InitializeParams())

        assertTrue(negotiation.features.completion)
        assertTrue(negotiation.features.hover)
        assertTrue(negotiation.features.signatureHelp)
        assertTrue(negotiation.features.definition)
        assertTrue(negotiation.features.references)
        assertTrue(negotiation.features.documentHighlight)
        assertTrue(negotiation.features.documentSymbol)
        assertTrue(negotiation.features.workspaceSymbol)
        assertTrue(negotiation.features.codeAction)
        assertTrue(negotiation.features.formatting)
        assertTrue(negotiation.features.rename)
        assertTrue(negotiation.features.diagnostics)

        assertFalse(negotiation.features.declaration)
        assertFalse(negotiation.features.typeDefinition)
        assertFalse(negotiation.features.implementation)
        assertFalse(negotiation.features.foldingRange)
        assertFalse(negotiation.features.selectionRange)
        assertFalse(negotiation.features.semanticTokens)
        assertFalse(negotiation.features.inlayHints)
        assertFalse(negotiation.pullDiagnostics)
        assertFalse(negotiation.workspaceFolders)
        assertFalse(negotiation.workspaceApplyEdit)
        assertEquals(PositionEncodingKind.UTF16, negotiation.positionEncoding)
    }

    /**
     * 高级能力在客户端显式声明后才开启，工作区协商位同理。
     */
    @Test
    fun `advanced features follow explicit client declarations`() {
        val capabilities = LspClientCapabilitiesBuilder.fullFeatured()
        val negotiation =
            negotiate(
                InitializeParams().apply { this.capabilities = capabilities },
            )

        assertTrue(negotiation.features.declaration)
        assertTrue(negotiation.features.typeDefinition)
        assertTrue(negotiation.features.implementation)
        assertTrue(negotiation.features.foldingRange)
        assertTrue(negotiation.features.selectionRange)
        assertTrue(negotiation.features.semanticTokens)
        assertTrue(negotiation.features.inlayHints)
        // 客户端已声明 diagnostic，但默认描述关闭 pull provider：协商位仍为 false。
        assertFalse(negotiation.pullDiagnostics)
        assertTrue(negotiation.workspaceFolders)
        assertTrue(negotiation.workspaceApplyEdit)
    }

    /**
     * 服务端关闭的能力不会被客户端声明重新打开。
     */
    @Test
    fun `server feature mask wins over client declarations`() {
        val negotiation =
            negotiate(
                InitializeParams().apply {
                    capabilities = LspClientCapabilitiesBuilder.fullFeatured()
                },
                serverFeatures = CangjieLspFeatureSet.none(),
                descriptor = descriptor.copy(pullDiagnosticsEnabled = true),
            )

        assertEquals(CangjieLspFeatureSet.none(), negotiation.features)
        assertFalse(negotiation.pullDiagnostics)
    }

    /**
     * 诊断通道：旧客户端按 publish 兼容；显式上报能力但既无 publish 也无 diagnostic 时关闭。
     */
    @Test
    fun `diagnostics channel follows publish fallback and explicit absence`() {
        val legacy = negotiate(InitializeParams())

        val publishOnly =
            negotiate(
                InitializeParams().apply {
                    capabilities =
                        ClientCapabilities().apply {
                            textDocument =
                                TextDocumentClientCapabilities().apply {
                                    publishDiagnostics = PublishDiagnosticsCapabilities()
                                }
                            workspace = WorkspaceClientCapabilities()
                        }
                },
            )

        val emptyExplicit =
            negotiate(
                InitializeParams().apply {
                    capabilities =
                        ClientCapabilities().apply {
                            textDocument = TextDocumentClientCapabilities()
                            workspace = WorkspaceClientCapabilities()
                        }
                },
            )

        assertTrue(legacy.features.diagnostics)
        assertTrue(publishOnly.features.diagnostics)
        assertFalse(emptyExplicit.features.diagnostics)
        assertFalse(publishOnly.pullDiagnostics)
    }

    /**
     * pull diagnostics 需要服务端显式开启与客户端 diagnostic 能力同时成立。
     */
    @Test
    fun `pull diagnostics require descriptor opt in and client diagnostic support`() {
        val client =
            InitializeParams().apply {
                capabilities = LspClientCapabilitiesBuilder.pullDiagnostics()
            }

        val defaultDescriptor = negotiate(client, descriptor = descriptor)
        val enabledDescriptor = negotiate(client, descriptor = descriptor.copy(pullDiagnosticsEnabled = true))

        assertFalse(defaultDescriptor.pullDiagnostics)
        assertTrue(enabledDescriptor.pullDiagnostics)
    }

    /**
     * 位置编码从客户端集合中选择；无交集时返回 null 而不是硬塞服务端偏好。
     */
    @Test
    fun `position encoding picks preferred then utf16 or stays unset`() {
        val preferredUtf8 = descriptor.copy(positionEncoding = PositionEncodingKind.UTF8)

        assertEquals(
            PositionEncodingKind.UTF16,
            negotiate(InitializeParams()).positionEncoding,
        )
        assertEquals(
            PositionEncodingKind.UTF8,
            negotiate(withEncodings(listOf(PositionEncodingKind.UTF8)), descriptor = preferredUtf8).positionEncoding,
        )
        assertEquals(
            PositionEncodingKind.UTF16,
            negotiate(withEncodings(listOf(PositionEncodingKind.UTF16)), descriptor = preferredUtf8).positionEncoding,
        )
        assertNull(
            negotiate(withEncodings(listOf(PositionEncodingKind.UTF8)), descriptor = descriptor).positionEncoding,
        )
    }

    /**
     * 工作区能力依赖客户端标志与服务端描述双方允许。
     */
    @Test
    fun `workspace flags require both sides to allow them`() {
        val client =
            InitializeParams().apply {
                capabilities =
                    ClientCapabilities().apply {
                        workspace =
                            WorkspaceClientCapabilities().apply {
                                workspaceFolders = true
                                applyEdit = true
                            }
                    }
            }

        val allowed = negotiate(client)
        val foldersDisabled = negotiate(client, descriptor = descriptor.copy(workspaceFoldersSupported = false))

        assertTrue(allowed.workspaceFolders)
        assertTrue(allowed.workspaceApplyEdit)
        assertFalse(foldersDisabled.workspaceFolders)
        assertTrue(foldersDisabled.workspaceApplyEdit)
    }

    /**
     * 用指定客户端能力构造初始化参数。
     */
    private fun withEncodings(encodings: List<String>): InitializeParams =
        InitializeParams().apply {
            capabilities =
                ClientCapabilities().apply {
                    general = GeneralClientCapabilities().apply { positionEncodings = encodings }
                }
        }

    /**
     * 按测试默认描述执行协商。
     */
    private fun negotiate(
        params: InitializeParams,
        serverFeatures: CangjieLspFeatureSet = defaults,
        descriptor: CangjieLanguageServerDescriptor = this.descriptor,
    ): CangjieClientCapabilityNegotiation = CangjieClientCapabilityNegotiator.negotiate(params, serverFeatures, descriptor)
}
