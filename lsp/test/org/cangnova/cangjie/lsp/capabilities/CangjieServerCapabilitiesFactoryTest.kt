package org.cangnova.cangjie.lsp.capabilities

import org.eclipse.lsp4j.PositionEncodingKind
import org.eclipse.lsp4j.TextDocumentSyncKind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 服务端初始化能力构造的纯单元测试。
 *
 * 直接驱动 factory，逐项断言「协商结果 → ServerCapabilities 字段」的映射，
 * 不依赖真实 LanguageServer 与 Analysis facade。
 */
class CangjieServerCapabilitiesFactoryTest {
    private val descriptor = CangjieLanguageServerDescriptor()

    /**
     * 全部能力开启时所有 provider、选项字段与执行命令都被声明。
     */
    @Test
    fun `enabled negotiation advertises every provider`() {
        val capabilities =
            CangjieServerCapabilitiesFactory.createCapabilities(
                descriptor,
                fullNegotiation(),
            )

        assertEquals(PositionEncodingKind.UTF16, capabilities.positionEncoding)
        assertTrue(capabilities.textDocumentSync.isRight)
        val sync = capabilities.textDocumentSync.right
        assertEquals(true, sync.openClose)
        assertEquals(TextDocumentSyncKind.Incremental, sync.change)
        assertFalse(sync.save.right.includeText)

        assertTrue(capabilities.hoverProvider.isLeft)
        assertNotNull(capabilities.completionProvider)
        assertTrue(capabilities.completionProvider.resolveProvider)
        assertEquals(descriptor.completionTriggerCharacters, capabilities.completionProvider.triggerCharacters)
        assertNotNull(capabilities.signatureHelpProvider)
        assertEquals(descriptor.signatureHelpTriggerCharacters, capabilities.signatureHelpProvider.triggerCharacters)
        assertTrue(capabilities.declarationProvider.isLeft)
        assertTrue(capabilities.definitionProvider.isLeft)
        assertTrue(capabilities.typeDefinitionProvider.isLeft)
        assertTrue(capabilities.implementationProvider.isLeft)
        assertTrue(capabilities.referencesProvider.isLeft)
        assertTrue(capabilities.documentHighlightProvider.isLeft)
        assertTrue(capabilities.documentSymbolProvider.isLeft)
        assertTrue(capabilities.workspaceSymbolProvider.isLeft)

        assertTrue(capabilities.codeActionProvider.isRight)
        assertTrue(capabilities.codeActionProvider.right.resolveProvider)
        assertEquals(descriptor.codeActionKinds, capabilities.codeActionProvider.right.codeActionKinds)
        assertEquals(
            listOf(org.eclipse.lsp4j.CodeActionKind.QuickFix),
            capabilities.codeActionProvider.right.codeActionKinds,
            "当前适配层只产出 quick fix，不得广告 Refactor/Source",
        )

        assertTrue(capabilities.documentFormattingProvider.isRight)
        assertTrue(capabilities.documentRangeFormattingProvider.isLeft)
        assertTrue(capabilities.renameProvider.isRight)
        assertTrue(capabilities.renameProvider.right.prepareProvider)
        assertTrue(capabilities.foldingRangeProvider.isLeft)
        assertTrue(capabilities.selectionRangeProvider.isLeft)

        assertNotNull(capabilities.semanticTokensProvider)
        assertEquals(descriptor.semanticTokenTypes, capabilities.semanticTokensProvider.legend.tokenTypes)
        assertEquals(descriptor.semanticTokenModifiers, capabilities.semanticTokensProvider.legend.tokenModifiers)
        assertTrue(capabilities.semanticTokensProvider.full.isRight)
        assertEquals(true, capabilities.semanticTokensProvider.range.left)

        assertTrue(capabilities.inlayHintProvider.isRight)
        assertTrue(capabilities.inlayHintProvider.right.resolveProvider)

        assertNotNull(capabilities.diagnosticProvider)
        assertEquals(descriptor.diagnosticIdentifier, capabilities.diagnosticProvider.identifier)
        assertTrue(capabilities.diagnosticProvider.isInterFileDependencies)
        assertTrue(capabilities.diagnosticProvider.isWorkspaceDiagnostics)

        assertEquals(descriptor.executeCommands, capabilities.executeCommandProvider.commands)
        assertTrue(capabilities.workspace.workspaceFolders.supported)
    }

    /**
     * 全部能力关闭时不声明任何 provider，也不声明工作区能力。
     */
    @Test
    fun `disabled negotiation advertises no providers`() {
        val capabilities =
            CangjieServerCapabilitiesFactory.createCapabilities(
                descriptor.copy(executeCommands = emptyList()),
                CangjieClientCapabilityNegotiation(
                    features = CangjieLspFeatureSet.none(),
                    pullDiagnostics = false,
                    workspaceFolders = false,
                    workspaceApplyEdit = false,
                    positionEncoding = null,
                ),
            )

        assertNull(capabilities.positionEncoding)
        assertNull(capabilities.hoverProvider)
        assertNull(capabilities.completionProvider)
        assertNull(capabilities.signatureHelpProvider)
        assertNull(capabilities.declarationProvider)
        assertNull(capabilities.definitionProvider)
        assertNull(capabilities.typeDefinitionProvider)
        assertNull(capabilities.implementationProvider)
        assertNull(capabilities.referencesProvider)
        assertNull(capabilities.documentHighlightProvider)
        assertNull(capabilities.documentSymbolProvider)
        assertNull(capabilities.workspaceSymbolProvider)
        assertNull(capabilities.codeActionProvider)
        assertNull(capabilities.documentFormattingProvider)
        assertNull(capabilities.documentRangeFormattingProvider)
        assertNull(capabilities.renameProvider)
        assertNull(capabilities.foldingRangeProvider)
        assertNull(capabilities.selectionRangeProvider)
        assertNull(capabilities.semanticTokensProvider)
        assertNull(capabilities.inlayHintProvider)
        assertNull(capabilities.diagnosticProvider)
        assertNull(capabilities.executeCommandProvider)
        assertNull(capabilities.workspace)
    }

    /**
     * pull diagnostics 只有在协商位为 true 时广告，默认描述不声明该 provider。
     */
    @Test
    fun `pull diagnostics provider is gated by negotiation flag`() {
        val client =
            org.cangnova.cangjie.lsp.testkit.LspClientCapabilitiesBuilder
                .pullDiagnostics()
        val params =
            org.eclipse.lsp4j
                .InitializeParams()
                .apply { capabilities = client }
        val off =
            CangjieClientCapabilityNegotiator.negotiate(
                params,
                CangjieLspFeatureSet.frameworkDefaults(),
                descriptor,
            )
        val on =
            CangjieClientCapabilityNegotiator.negotiate(
                params,
                CangjieLspFeatureSet.frameworkDefaults(),
                descriptor.copy(pullDiagnosticsEnabled = true),
            )

        assertNull(
            CangjieServerCapabilitiesFactory.createCapabilities(descriptor, off).diagnosticProvider,
        )
        assertNotNull(
            CangjieServerCapabilitiesFactory.createCapabilities(descriptor, on).diagnosticProvider,
        )
    }

    /**
     * 初始化响应携带服务端名称；版本缺失时回落到 1.0.0。
     */
    @Test
    fun `initialize result carries server info with version fallback`() {
        val unnamed = CangjieServerCapabilitiesFactory.createInitializeResult(descriptor, fullNegotiation())
        val versioned =
            CangjieServerCapabilitiesFactory.createInitializeResult(
                descriptor.copy(name = "Custom LSP", version = "2.3.4"),
                fullNegotiation(),
            )

        assertEquals("Cangjie Language Server", unnamed.serverInfo.name)
        assertEquals("1.0.0", unnamed.serverInfo.version)
        assertEquals("Custom LSP", versioned.serverInfo.name)
        assertEquals("2.3.4", versioned.serverInfo.version)
    }

    /**
     * 全部能力开启的协商结果。
     */
    private fun fullNegotiation(): CangjieClientCapabilityNegotiation =
        CangjieClientCapabilityNegotiation(
            features = CangjieLspFeatureSet.frameworkDefaults(),
            pullDiagnostics = true,
            workspaceFolders = true,
            workspaceApplyEdit = true,
            positionEncoding = PositionEncodingKind.UTF16,
        )
}
