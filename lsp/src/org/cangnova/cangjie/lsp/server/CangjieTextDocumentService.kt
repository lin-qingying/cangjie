package org.cangnova.cangjie.lsp.server

import org.cangnova.cangjie.lsp.analysis.LspCodeActionResolveData
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.eclipse.lsp4j.CodeAction
import org.eclipse.lsp4j.CodeActionParams
import org.eclipse.lsp4j.Command
import org.eclipse.lsp4j.CompletionItem
import org.eclipse.lsp4j.CompletionList
import org.eclipse.lsp4j.CompletionParams
import org.eclipse.lsp4j.DeclarationParams
import org.eclipse.lsp4j.DefinitionParams
import org.eclipse.lsp4j.DidChangeTextDocumentParams
import org.eclipse.lsp4j.DidCloseTextDocumentParams
import org.eclipse.lsp4j.DidOpenTextDocumentParams
import org.eclipse.lsp4j.DidSaveTextDocumentParams
import org.eclipse.lsp4j.DocumentDiagnosticParams
import org.eclipse.lsp4j.DocumentDiagnosticReport
import org.eclipse.lsp4j.DocumentFormattingParams
import org.eclipse.lsp4j.DocumentHighlight
import org.eclipse.lsp4j.DocumentHighlightParams
import org.eclipse.lsp4j.DocumentSymbol
import org.eclipse.lsp4j.DocumentSymbolParams
import org.eclipse.lsp4j.FoldingRange
import org.eclipse.lsp4j.FoldingRangeRequestParams
import org.eclipse.lsp4j.Hover
import org.eclipse.lsp4j.HoverParams
import org.eclipse.lsp4j.ImplementationParams
import org.eclipse.lsp4j.InlayHint
import org.eclipse.lsp4j.InlayHintParams
import org.eclipse.lsp4j.Location
import org.eclipse.lsp4j.LocationLink
import org.eclipse.lsp4j.Position
import org.eclipse.lsp4j.PrepareRenameDefaultBehavior
import org.eclipse.lsp4j.PrepareRenameParams
import org.eclipse.lsp4j.PrepareRenameResult
import org.eclipse.lsp4j.Range
import org.eclipse.lsp4j.ReferenceParams
import org.eclipse.lsp4j.RelatedFullDocumentDiagnosticReport
import org.eclipse.lsp4j.RenameParams
import org.eclipse.lsp4j.SemanticTokens
import org.eclipse.lsp4j.SemanticTokensParams
import org.eclipse.lsp4j.SemanticTokensRangeParams
import org.eclipse.lsp4j.SelectionRange
import org.eclipse.lsp4j.SelectionRangeParams
import org.eclipse.lsp4j.SignatureHelp
import org.eclipse.lsp4j.SignatureHelpParams
import org.eclipse.lsp4j.SymbolInformation
import org.eclipse.lsp4j.TextEdit
import org.eclipse.lsp4j.TypeDefinitionParams
import org.eclipse.lsp4j.WorkspaceEdit
import org.eclipse.lsp4j.jsonrpc.messages.Either
import org.eclipse.lsp4j.jsonrpc.messages.Either3
import org.eclipse.lsp4j.services.TextDocumentService
import java.util.concurrent.CancellationException
import java.util.concurrent.CompletableFuture
import java.util.logging.Logger

/**
 * LSP 文档服务。
 *
 * 这一层只负责文档事件编排和协议入口转发：
 * 1. 先更新文档存储；
 * 2. 再刷新 project-structure 快照；
 * 3. 然后把文档生命周期事件通知 Analysis facade；
 * 4. 最后按统一入口发布 diagnostics。
 *
 * 这样文档生命周期、Analysis snapshot、push diagnostics 三条链就始终围绕同一份平台状态工作。
 */
class CangjieTextDocumentService(
    /**
     * 文本服务共享的 LSP 运行时上下文。
     */
    private val serverContext: CangjieServerContext,
) : TextDocumentService {
    /**
     * 文本服务日志记录器。
     */
    private val logger = Logger.getLogger(CangjieTextDocumentService::class.java.name)

    /**
     * 处理 textDocument/didOpen 通知。
     *
     * 方法写入文档存储、通知分析层、刷新项目结构，并在诊断启用时重发打开文档诊断。
     */
    override fun didOpen(params: DidOpenTextDocumentParams) {
        serverContext.requestExecutor.executeNotification {
            logger.info("====> didOpen: ${params.textDocument.uri}")
            val document = serverContext.documentStore.open(params.textDocument)
            val context = serverContext.requestContext()
            serverContext.analysisFacade.didOpen(context, document)
            serverContext.refreshProjectStructure()
            if (serverContext.enabledFeatures.diagnostics) {
                serverContext.republishOpenDiagnostics()
            }
        }.join()
    }

    /**
     * 处理 textDocument/didChange 通知。
     *
     * 方法按 LSP 变更列表更新文档快照，并刷新依赖该文档的语义状态。
     */
    override fun didChange(params: DidChangeTextDocumentParams) {
        serverContext.requestExecutor.executeNotification {
            logger.info("====> didChange: ${params.textDocument.uri}")
            val document = serverContext.documentStore.applyChanges(params)
            val context = serverContext.requestContext()
            serverContext.analysisFacade.didChange(context, document)
            serverContext.refreshProjectStructure()
            if (serverContext.enabledFeatures.diagnostics) {
                serverContext.republishOpenDiagnostics()
            }
        }.join()
    }

    /**
     * 处理 textDocument/didClose 通知。
     *
     * 方法移除文档快照，向客户端清空该文档诊断，并重发其他打开文档诊断。
     */
    override fun didClose(params: DidCloseTextDocumentParams) {
        serverContext.requestExecutor.executeNotification {
            logger.info("====> didClose: ${params.textDocument.uri}")
            val document = serverContext.documentStore.close(params.textDocument.uri) ?: return@executeNotification
            val context = serverContext.requestContext()
            serverContext.analysisFacade.didClose(context, document)
            serverContext.refreshProjectStructure()
            if (serverContext.enabledFeatures.diagnostics) {
                serverContext.publishDiagnostics(document, emptyList())
                serverContext.republishOpenDiagnostics()
            }
        }.join()
    }

    /**
     * 处理 textDocument/didSave 通知。
     *
     * 保存不会改变内存文本，但会通知分析层并刷新项目结构相关诊断。
     */
    override fun didSave(params: DidSaveTextDocumentParams) {
        serverContext.requestExecutor.executeNotification {
            logger.info("====> didSave: ${params.textDocument.uri}")
            val document = serverContext.documentStore.get(params.textDocument.uri) ?: return@executeNotification
            val context = serverContext.requestContext()
            serverContext.analysisFacade.didSave(context, document)
            serverContext.refreshProjectStructure()
            if (serverContext.enabledFeatures.diagnostics) {
                serverContext.republishOpenDiagnostics()
            }
        }.join()
    }

    /**
     * 处理补全请求。
     *
     * 文档缺失或能力关闭时返回空补全；启用时转发到分析 facade。
     */
    override fun completion(params: CompletionParams): CompletableFuture<Either<List<CompletionItem>, CompletionList>> {
        logger.info("====> completion: ${params.textDocument.uri}")
        val document = serverContext.documentStore.get(params.textDocument.uri)
            ?: return completed(Either.forLeft(emptyList()))
        if (!serverContext.enabledFeatures.completion) return completed(Either.forLeft(emptyList()))
        /*
         * 取消要显式传进去：客户端 `$/cancelRequest` 后 LSP4J 对下面的 future 调 `cancel(true)`
         * （`RemoteEndpoint` 收到取消通知即如此），但工作跑在执行器自己的线程上，
         * `supplyAsync` 的取消**不中断**正在跑的 supplier。所以这里把取消状态翻给管线，
         * 让 `ProgressManager.checkCanceled()` 真正能抛出。
         */
        val cancellation = CancellableRequest()
        val future = serverContext.requestExecutor.compute(CangjieLspRequest.COMPLETION) {
            serverContext.analysisFacade.completion(
                serverContext.requestContext(cancellation),
                document,
                params,
            )
        }
        future.whenComplete { _, failure ->
            if (failure is CancellationException) cancellation.cancel()
        }
        return future.also { it.thenAccept { logger.info("<==== completion") } }
    }

    /**
     * 处理补全候选的 resolve 请求（LSP `completionItem/resolve`）。
     *
     * 协议上 resolve **不带文档 URI**：候选自己携带定位信息（会话键 + 下标），
     * 因此这里不查文档存储，直接转发给分析 facade 延迟补齐文档。
     * 补全能力关闭时原样返回候选——resolve 只是补文档，失败不得让候选消失。
     */
    override fun resolveCompletionItem(item: CompletionItem): CompletableFuture<CompletionItem> {
        logger.info("====> completionItem/resolve: ${item.label}")
        if (!serverContext.enabledFeatures.completion) return completed(item)
        return serverContext.requestExecutor.compute(CangjieLspRequest.RESOLVE_COMPLETION_ITEM) {
            serverContext.analysisFacade.resolveCompletionItem(serverContext.requestContext(), item)
        }.also { it.thenAccept { logger.info("<==== completionItem/resolve") } }
    }

    /**
     * 处理悬停请求。
     *
     * 文档缺失或能力关闭时返回空 hover；启用时转发到分析 facade。
     */
    override fun hover(params: HoverParams): CompletableFuture<Hover> {
        logger.info("====> hover: ${params.textDocument.uri}")
        val document = serverContext.documentStore.get(params.textDocument.uri)
            ?: return completed(Hover(emptyList()))
        if (!serverContext.enabledFeatures.hover) return completed(Hover(emptyList()))
        return serverContext.requestExecutor.compute(CangjieLspRequest.HOVER) {
            serverContext.analysisFacade.hover(serverContext.requestContext(), document, params) ?: Hover(emptyList())
        }.also { it.thenAccept { logger.info("<==== hover") } }
    }

    /**
     * 处理签名帮助请求。
     */
    override fun signatureHelp(params: SignatureHelpParams): CompletableFuture<SignatureHelp> {
        logger.info("====> signatureHelp: ${params.textDocument.uri}")
        val document = serverContext.documentStore.get(params.textDocument.uri)
            ?: return completed(SignatureHelp(emptyList(), null, null))
        if (!serverContext.enabledFeatures.signatureHelp) return completed(SignatureHelp(emptyList(), null, null))
        return serverContext.requestExecutor.compute(CangjieLspRequest.SIGNATURE_HELP) {
            serverContext.analysisFacade.signatureHelp(serverContext.requestContext(), document, params)
                ?: SignatureHelp(emptyList(), null, null)
        }.also { it.thenAccept { logger.info("<==== signatureHelp") } }
    }

    /**
     * 处理声明跳转请求。
     */
    override fun declaration(params: DeclarationParams): CompletableFuture<Either<List<Location>, List<LocationLink>>> {
        logger.info("====> declaration: ${params.textDocument.uri}")
        val document = serverContext.documentStore.get(params.textDocument.uri)
            ?: return completed(Either.forLeft(emptyList()))
        if (!serverContext.enabledFeatures.declaration) return completed(Either.forLeft(emptyList()))
        return serverContext.requestExecutor.compute(CangjieLspRequest.DECLARATION) {
            serverContext.analysisFacade.declaration(serverContext.requestContext(), document, params)
        }.also { it.thenAccept { logger.info("<==== declaration") } }
    }

    /**
     * 处理定义跳转请求。
     */
    override fun definition(params: DefinitionParams): CompletableFuture<Either<List<Location>, List<LocationLink>>> {
        logger.info("====> definition: ${params.textDocument.uri}")
        val document = serverContext.documentStore.get(params.textDocument.uri)
            ?: return completed(Either.forLeft(emptyList()))
        if (!serverContext.enabledFeatures.definition) return completed(Either.forLeft(emptyList()))
        return serverContext.requestExecutor.compute(CangjieLspRequest.DEFINITION) {
            serverContext.analysisFacade.definition(serverContext.requestContext(), document, params)
        }.also { it.thenAccept { logger.info("<==== definition") } }
    }

    /**
     * 处理类型定义跳转请求。
     */
    override fun typeDefinition(params: TypeDefinitionParams): CompletableFuture<Either<List<Location>, List<LocationLink>>> {
        logger.info("====> typeDefinition: ${params.textDocument.uri}")
        val document = serverContext.documentStore.get(params.textDocument.uri)
            ?: return completed(Either.forLeft(emptyList()))
        if (!serverContext.enabledFeatures.typeDefinition) return completed(Either.forLeft(emptyList()))
        return serverContext.requestExecutor.compute(CangjieLspRequest.TYPE_DEFINITION) {
            serverContext.analysisFacade.typeDefinition(serverContext.requestContext(), document, params)
        }.also { it.thenAccept { logger.info("<==== typeDefinition") } }
    }

    /**
     * 处理实现跳转请求。
     */
    override fun implementation(params: ImplementationParams): CompletableFuture<Either<List<Location>, List<LocationLink>>> {
        logger.info("====> implementation: ${params.textDocument.uri}")
        val document = serverContext.documentStore.get(params.textDocument.uri)
            ?: return completed(Either.forLeft(emptyList()))
        if (!serverContext.enabledFeatures.implementation) return completed(Either.forLeft(emptyList()))
        return serverContext.requestExecutor.compute(CangjieLspRequest.IMPLEMENTATION) {
            serverContext.analysisFacade.implementation(serverContext.requestContext(), document, params)
        }.also { it.thenAccept { logger.info("<==== implementation") } }
    }

    /**
     * 处理引用查找请求。
     */
    override fun references(params: ReferenceParams): CompletableFuture<List<Location>> {
        logger.info("====> references: ${params.textDocument.uri}")
        val document = serverContext.documentStore.get(params.textDocument.uri)
            ?: return completed(emptyList())
        if (!serverContext.enabledFeatures.references) return completed(emptyList())
        return serverContext.requestExecutor.compute(CangjieLspRequest.REFERENCES) {
            serverContext.analysisFacade.references(serverContext.requestContext(), document, params)
        }.also { it.thenAccept { logger.info("<==== references") } }
    }

    /**
     * 处理文档高亮请求。
     */
    override fun documentHighlight(params: DocumentHighlightParams): CompletableFuture<List<DocumentHighlight>> {
        logger.info("====> documentHighlight: ${params.textDocument.uri}")
        val document =
            serverContext.documentStore.get(params.textDocument.uri)
                ?: return completed(emptyList())
        if (!serverContext.enabledFeatures.documentHighlight) return completed(emptyList())
        return serverContext
            .computeBackgroundDocumentRequest(CangjieLspRequest.DOCUMENT_HIGHLIGHT, document) {
                serverContext.analysisFacade.documentHighlight(serverContext.requestContext(), document, params)
            }.also { it.thenAccept { logger.info("<==== documentHighlight") } }
    }

    /**
     * 处理文档符号请求。
     */
    override fun documentSymbol(params: DocumentSymbolParams): CompletableFuture<List<Either<SymbolInformation, DocumentSymbol>>> {
        logger.info("====> documentSymbol: ${params.textDocument.uri}")
        val document = serverContext.documentStore.get(params.textDocument.uri)
            ?: return completed(emptyList())
        if (!serverContext.enabledFeatures.documentSymbol) return completed(emptyList())
        return serverContext.requestExecutor.compute(CangjieLspRequest.DOCUMENT_SYMBOL) {
            serverContext.analysisFacade.documentSymbols(serverContext.requestContext(), document, params)
        }.also { it.thenAccept { logger.info("<==== documentSymbol") } }
    }

    /**
     * 处理 code action 请求。
     */
    override fun codeAction(params: CodeActionParams): CompletableFuture<List<Either<Command, CodeAction>>> {
        logger.info("====> codeAction: ${params.textDocument.uri}")
        val document =
            serverContext.documentStore.get(params.textDocument.uri)
                ?: return completed(emptyList())
        if (!serverContext.enabledFeatures.codeAction) return completed(emptyList())
        return serverContext
            .computeBackgroundDocumentRequest(CangjieLspRequest.CODE_ACTION, document) {
                serverContext.codeActions(document, params)
            }.also { it.thenAccept { logger.info("<==== codeAction") } }
    }

    /**
     * 处理 code action resolve 请求（LSP `codeAction/resolve`）。
     *
     * 通用延迟 CodeAction 可通过 data 中的 URI 找回文档；ModCommand quick fix 已携带 command，
     * 不依赖此 resolve 阶段。
     */
    override fun resolveCodeAction(params: CodeAction): CompletableFuture<CodeAction> {
        logger.info("====> codeAction/resolve: ${params.title}")
        if (!serverContext.enabledFeatures.codeAction) return completed(params)
        val data = LspCodeActionResolveData.parse(params.data) ?: return completed(params)
        val document = serverContext.documentStore.get(data.documentUri) ?: return completed(params)
        return serverContext.requestExecutor.compute(CangjieLspRequest.RESOLVE_CODE_ACTION) {
            serverContext.resolveCodeAction(document, params)
        }.also { it.thenAccept { logger.info("<==== codeAction/resolve") } }
    }

    /**
     * 处理整篇文档格式化请求。
     */
    override fun formatting(params: DocumentFormattingParams): CompletableFuture<List<TextEdit>> {
        logger.info("====> formatting: ${params.textDocument.uri}")
        val document = serverContext.documentStore.get(params.textDocument.uri)
            ?: return completed(emptyList())
        if (!serverContext.enabledFeatures.formatting) return completed(emptyList())
        return serverContext.requestExecutor.compute(CangjieLspRequest.FORMATTING) {
            serverContext.analysisFacade.formatting(serverContext.requestContext(), document, params)
        }.also { it.thenAccept { logger.info("<==== formatting") } }
    }

    /**
     * 处理范围格式化请求。
     */
    override fun rangeFormatting(params: org.eclipse.lsp4j.DocumentRangeFormattingParams): CompletableFuture<List<TextEdit>> {
        logger.info("====> rangeFormatting: ${params.textDocument.uri}")
        val document = serverContext.documentStore.get(params.textDocument.uri) ?: return completed(emptyList())
        if (!serverContext.enabledFeatures.formatting) return completed(emptyList())
        return serverContext.requestExecutor
            .compute(CangjieLspRequest.RANGE_FORMATTING) {
                serverContext.analysisFacade.rangeFormatting(serverContext.requestContext(), document, params)
            }.also { it.thenAccept { logger.info("<==== rangeFormatting") } }
    }

    /**
     * 处理重命名请求。
     */
    override fun rename(params: RenameParams): CompletableFuture<WorkspaceEdit> {
        logger.info("====> rename: ${params.textDocument.uri}")
        val document = serverContext.documentStore.get(params.textDocument.uri)
            ?: return completed(WorkspaceEdit())
        if (!serverContext.enabledFeatures.rename) return completed(WorkspaceEdit())
        return serverContext.requestExecutor.compute(CangjieLspRequest.RENAME) {
            serverContext.analysisFacade.rename(serverContext.requestContext(), document, params) ?: WorkspaceEdit()
        }.also { it.thenAccept { logger.info("<==== rename") } }
    }

    /**
     * 处理 prepareRename 请求。
     */
    @Suppress("UNCHECKED_CAST")
    override fun prepareRename(
        params: PrepareRenameParams,
    ): CompletableFuture<Either3<Range, PrepareRenameResult, PrepareRenameDefaultBehavior>> {
        logger.info("====> prepareRename: ${params.textDocument.uri}")
        val document = serverContext.documentStore.get(params.textDocument.uri)
            ?: return CompletableFuture.completedFuture(null)
        if (!serverContext.enabledFeatures.rename) return CompletableFuture.completedFuture(null)
        return serverContext.requestExecutor.compute(CangjieLspRequest.PREPARE_RENAME) {
            serverContext.analysisFacade.prepareRename(
                serverContext.requestContext(),
                document,
                RenameParams(params.textDocument, params.position, ""),
            )
        }.also { it.thenAccept { logger.info("<==== prepareRename") } }
            as CompletableFuture<Either3<Range, PrepareRenameResult, PrepareRenameDefaultBehavior>>
    }

    /**
     * 编辑器打开文件时自动请求全文件折叠，按后台文档任务调度。
     * 遍历惰性正文时必须允许悬停/补全抢占，重试仍返回完整折叠范围并核验文档版本。
     */
    override fun foldingRange(params: FoldingRangeRequestParams): CompletableFuture<List<FoldingRange>> {
        logger.info("====> foldingRange: ${params.textDocument.uri}")
        val document =
            serverContext.documentStore.get(params.textDocument.uri)
                ?: return completed(emptyList())
        if (!serverContext.enabledFeatures.foldingRange) return completed(emptyList())
        return serverContext
            .computeBackgroundDocumentRequest(CangjieLspRequest.FOLDING_RANGE, document) {
                serverContext.analysisFacade.foldingRanges(serverContext.requestContext(), document, params)
            }.also { it.thenAccept { logger.info("<==== foldingRange") } }
    }

    /**
     * 处理选择范围请求。
     */
    override fun selectionRange(params: SelectionRangeParams): CompletableFuture<List<SelectionRange>> {
        logger.info("====> selectionRange: ${params.textDocument.uri}")
        val document = serverContext.documentStore.get(params.textDocument.uri)
            ?: return completed(emptyList())
        if (!serverContext.enabledFeatures.selectionRange) return completed(emptyList())
        return serverContext.requestExecutor.compute(CangjieLspRequest.SELECTION_RANGE) {
            serverContext.analysisFacade.selectionRanges(serverContext.requestContext(), document, params)
        }.also { it.thenAccept { logger.info("<==== selectionRange") } }
    }

    /**
     * 处理整篇文档语义 token 请求。
     */
    override fun semanticTokensFull(params: SemanticTokensParams): CompletableFuture<SemanticTokens> {
        logger.info("====> semanticTokensFull: ${params.textDocument.uri}")
        val document =
            serverContext.documentStore.get(params.textDocument.uri)
                ?: return completed(SemanticTokens(emptyList()))
        if (!serverContext.enabledFeatures.semanticTokens) return completed(SemanticTokens(emptyList()))
        return serverContext
            .computeBackgroundDocumentRequest(CangjieLspRequest.SEMANTIC_TOKENS_FULL, document) {
                serverContext.analysisFacade.semanticTokensFull(serverContext.requestContext(), document, params)
                    ?: SemanticTokens(emptyList())
            }.also { it.thenAccept { logger.info("<==== semanticTokensFull") } }
    }

    /**
     * 处理指定范围语义 token 请求。
     */
    override fun semanticTokensRange(params: SemanticTokensRangeParams): CompletableFuture<SemanticTokens> {
        logger.info("====> semanticTokensRange: ${params.textDocument.uri}")
        val document =
            serverContext.documentStore.get(params.textDocument.uri)
                ?: return completed(SemanticTokens(emptyList()))
        if (!serverContext.enabledFeatures.semanticTokens) return completed(SemanticTokens(emptyList()))
        return serverContext
            .computeBackgroundDocumentRequest(CangjieLspRequest.SEMANTIC_TOKENS_RANGE, document) {
                serverContext.analysisFacade.semanticTokensRange(serverContext.requestContext(), document, params)
                    ?: SemanticTokens(emptyList())
            }.also { it.thenAccept { logger.info("<==== semanticTokensRange") } }
    }

    /**
     * 处理 inlay hint 请求。
     */
    override fun inlayHint(params: InlayHintParams): CompletableFuture<List<InlayHint>> {
        logger.info("====> inlayHint: ${params.textDocument.uri}")
        val document =
            serverContext.documentStore.get(params.textDocument.uri)
                ?: return completed(emptyList())
        if (!serverContext.enabledFeatures.inlayHints) return completed(emptyList())
        return serverContext
            .computeBackgroundDocumentRequest(CangjieLspRequest.INLAY_HINT, document) {
                serverContext.analysisFacade.inlayHints(serverContext.requestContext(), document, params)
            }.also { it.thenAccept { logger.info("<==== inlayHint") } }
    }

    /**
     * 处理 inlay hint 的 resolve 请求（LSP `inlayHint/resolve`）。
     *
     * 协议上 resolve **不带文档 URI**：提示自己携带 `data` 定位信息，
     * 因此这里不查文档存储，直接转发给分析 facade。能力关闭或实现未就绪时原样返回——
     * resolve 只是补悬浮提示，失败不得让提示消失。
     */
    override fun resolveInlayHint(hint: InlayHint): CompletableFuture<InlayHint> {
        logger.info("====> inlayHint/resolve")
        if (!serverContext.enabledFeatures.inlayHints) return completed(hint)
        return serverContext.requestExecutor.compute(CangjieLspRequest.RESOLVE_INLAY_HINT) {
            serverContext.analysisFacade.resolveInlayHint(serverContext.requestContext(), hint)
        }.also { it.thenAccept { logger.info("<==== inlayHint/resolve") } }
    }

    /**
     * 处理 pull diagnostics 请求。
     */
    override fun diagnostic(params: DocumentDiagnosticParams): CompletableFuture<DocumentDiagnosticReport> {
        logger.info("====> diagnostic: ${params.textDocument.uri}")
        val document =
            serverContext.documentStore.get(params.textDocument.uri)
                ?: return completed(DocumentDiagnosticReport(RelatedFullDocumentDiagnosticReport(emptyList())))
        if (!serverContext.enabledFeatures.diagnostics) {
            return completed(DocumentDiagnosticReport(RelatedFullDocumentDiagnosticReport(emptyList())))
        }
        return serverContext
            .computeBackgroundDocumentRequest(CangjieLspRequest.DIAGNOSTIC, document) {
                val report = serverContext.collectDiagnosticReport(document)
                DocumentDiagnosticReport(
                    RelatedFullDocumentDiagnosticReport(report.items).apply {
                        resultId = "${document.version}:${report.dependencyToken}:${report.completeness}"
                    },
                )
            }.also { it.thenAccept { logger.info("<==== diagnostic") } }
    }

    /**
     * 构造表示不可重命名位置的空 prepareRename 结果。
     */
    private fun emptyPrepareRenameResult(): Either3<Range, PrepareRenameResult, PrepareRenameDefaultBehavior> =
        Either3.forFirst(Range(Position(0, 0), Position(0, 0)))

    /**
     * 创建已经完成的 `CompletableFuture`。
     */
    private fun <T> completed(value: T): CompletableFuture<T> = CompletableFuture.completedFuture(value)
}
