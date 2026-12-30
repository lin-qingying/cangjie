package org.cangnova.cangjie.lsp.analysis

import org.cangnova.cangjie.lsp.capabilities.CangjieLspFeatureSet
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.eclipse.lsp4j.CodeAction
import org.eclipse.lsp4j.CodeActionParams
import org.eclipse.lsp4j.Command
import org.eclipse.lsp4j.CompletionItem
import org.eclipse.lsp4j.CompletionList
import org.eclipse.lsp4j.CompletionParams
import org.eclipse.lsp4j.DefinitionParams
import org.eclipse.lsp4j.DeclarationParams
import org.eclipse.lsp4j.Diagnostic
import org.eclipse.lsp4j.DocumentFormattingParams
import org.eclipse.lsp4j.DocumentHighlight
import org.eclipse.lsp4j.DocumentHighlightParams
import org.eclipse.lsp4j.DocumentSymbol
import org.eclipse.lsp4j.DocumentSymbolParams
import org.eclipse.lsp4j.FoldingRange
import org.eclipse.lsp4j.FoldingRangeRequestParams
import org.eclipse.lsp4j.Hover
import org.eclipse.lsp4j.HoverParams
import org.eclipse.lsp4j.InlayHint
import org.eclipse.lsp4j.InlayHintParams
import org.eclipse.lsp4j.Location
import org.eclipse.lsp4j.LocationLink
import org.eclipse.lsp4j.PrepareRenameDefaultBehavior
import org.eclipse.lsp4j.PrepareRenameResult
import org.eclipse.lsp4j.Range
import org.eclipse.lsp4j.ReferenceParams
import org.eclipse.lsp4j.RenameParams
import org.eclipse.lsp4j.SelectionRange
import org.eclipse.lsp4j.SelectionRangeParams
import org.eclipse.lsp4j.SemanticTokens
import org.eclipse.lsp4j.SemanticTokensParams
import org.eclipse.lsp4j.SemanticTokensRangeParams
import org.eclipse.lsp4j.SignatureHelp
import org.eclipse.lsp4j.SignatureHelpParams
import org.eclipse.lsp4j.SymbolInformation
import org.eclipse.lsp4j.TextEdit
import org.eclipse.lsp4j.TypeDefinitionParams
import org.eclipse.lsp4j.WorkspaceEdit
import org.eclipse.lsp4j.WorkspaceDocumentDiagnosticReport
import org.eclipse.lsp4j.WorkspaceFolder
import org.eclipse.lsp4j.WorkspaceSymbol
import org.eclipse.lsp4j.WorkspaceSymbolParams
import org.eclipse.lsp4j.jsonrpc.messages.Either
import org.eclipse.lsp4j.jsonrpc.messages.Either3

/**
 * LSP 模块与真实分析模块之间的统一桥接接口。
 *
 * 这里定义的是框架契约，真正的 CFIR/Analysis API 对接后续实现。
 */
interface CangjieAnalysisFacade : AutoCloseable {
    /**
     * 当前分析实现实际支持的 LSP 功能集合。
     */
    val supportedFeatures: CangjieLspFeatureSet

    /**
     * 通知分析层某个文档已经打开。
     */
    fun didOpen(context: CangjieAnalysisRequestContext, document: LspTextDocument) {}

    /**
     * 通知分析层某个打开文档的内容已经变化。
     */
    fun didChange(context: CangjieAnalysisRequestContext, document: LspTextDocument) {}

    /**
     * 通知分析层某个打开文档已经保存。
     */
    fun didSave(context: CangjieAnalysisRequestContext, document: LspTextDocument) {}

    /**
     * 通知分析层某个文档已经关闭。
     */
    fun didClose(context: CangjieAnalysisRequestContext, document: LspTextDocument) {}

    /**
     * 通知分析层工作区目录集合已经变化。
     */
    fun didChangeWorkspaceFolders(
        context: CangjieAnalysisRequestContext,
        added: List<WorkspaceFolder>,
        removed: List<WorkspaceFolder>,
    ) {
    }

    /**
     * 工作区结构刷新后，允许分析后端重新绑定打开文档的快照模块。
     *
     * LSP 外层不再自己猜测哪些 snapshot 需要重建，而是把“结构已更新”这一事实显式通知给语义层。
     */
    fun didRefreshProjectStructure(context: CangjieAnalysisRequestContext) {}

    /**
     * 收集指定打开文档的诊断。
     *
     * 返回值使用 LSP Diagnostic 模型，调用方负责决定 push 或 pull 的发布方式。
     */
    fun collectDiagnostics(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
    ): List<Diagnostic>

    /** 支持异步语义的后端同时返回完成资格；同步后端的 collectDiagnostics 已是完整结果。 */
    fun collectDiagnosticReport(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
    ): CangjieDiagnosticReport = CangjieDiagnosticReport(collectDiagnostics(context, document))

    /**
     * 统一收集工作区级诊断。
     *
     * 这里要求后端同时覆盖：
     * 1. 打开文档对应的内存快照；
     * 2. 工作区内未打开但仍可见的磁盘源码文件。
     */
    fun collectWorkspaceDiagnostics(
        context: CangjieAnalysisRequestContext,
    ): List<WorkspaceDocumentDiagnosticReport>

    /**
     * 计算指定文档位置的补全结果。
     */
    fun completion(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: CompletionParams,
    ): Either<List<CompletionItem>, CompletionList>

    /**
     * 补齐候选的文档（LSP `completionItem/resolve`）。
     *
     * 文档**延迟到这一刻**才算：候选快照按契约不持有符号或会话，而查文档必须重进分析；
     * 若在生成候选时顺手算好，每个候选都要背一份渲染结果，而绝大多数候选永远不会被查看。
     *
     * 默认返回原样：实现不支持、会话已过期、恢复不出声明时都**只是不填文档**——
     * 候选本身仍然可用，`resolve` 失败不该让候选消失。
     */
    fun resolveCompletionItem(
        context: CangjieAnalysisRequestContext,
        item: CompletionItem,
    ): CompletionItem = item

    /**
     * 计算指定文档位置的悬停信息。
     */
    fun hover(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: HoverParams,
    ): Hover?

    /**
     * 计算指定文档位置的签名帮助。
     */
    fun signatureHelp(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: SignatureHelpParams,
    ): SignatureHelp?

    /**
     * 解析指定位置的声明跳转目标。
     */
    fun declaration(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: DeclarationParams,
    ): Either<List<Location>, List<LocationLink>>

    /**
     * 解析指定位置的定义跳转目标。
     */
    fun definition(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: DefinitionParams,
    ): Either<List<Location>, List<LocationLink>>

    /**
     * 解析指定位置的类型定义跳转目标。
     */
    fun typeDefinition(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: TypeDefinitionParams,
    ): Either<List<Location>, List<LocationLink>>

    /**
     * 解析指定位置的实现跳转目标。
     */
    fun implementation(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: org.eclipse.lsp4j.ImplementationParams,
    ): Either<List<Location>, List<LocationLink>>

    /**
     * 查找指定位置符号的引用位置。
     */
    fun references(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: ReferenceParams,
    ): List<Location>

    /**
     * 计算指定位置的文档高亮结果。
     */
    fun documentHighlight(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: DocumentHighlightParams,
    ): List<DocumentHighlight>

    /**
     * 收集当前文档中的符号列表或符号树。
     */
    fun documentSymbols(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: DocumentSymbolParams,
    ): List<Either<SymbolInformation, DocumentSymbol>>

    /**
     * 收集工作区符号查询结果。
     */
    fun workspaceSymbols(
        context: CangjieAnalysisRequestContext,
        params: WorkspaceSymbolParams,
    ): Either<List<SymbolInformation>, List<WorkspaceSymbol>>

    /**
     * 计算指定范围或诊断对应的 code action。
     */
    fun codeActions(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: CodeActionParams,
    ): List<Either<Command, CodeAction>>

    /**
     * 补齐 code action 的编辑（LSP `codeAction/resolve`）。
     *
     * 编辑**延迟到这一刻**才算：列表阶段不修改任何 PSI，用户真正选中动作后才进入
     * headless 写路径。默认返回原样：实现不支持、诊断已消失、应用后无差异时
     * **只是不填编辑**——动作本身仍然可用，resolve 失败不该让动作消失。
     */
    fun resolveCodeAction(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: CodeAction,
    ): CodeAction = params

    /**
     * 计算文档格式化产生的文本编辑。
     */
    fun formatting(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: DocumentFormattingParams,
    ): List<TextEdit>

    /**
     * 计算指定范围格式化产生的文本编辑。
     */
    fun rangeFormatting(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: org.eclipse.lsp4j.DocumentRangeFormattingParams,
    ): List<TextEdit> = emptyList()

    /**
     * 执行重命名并返回工作区编辑。
     */
    fun rename(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: RenameParams,
    ): WorkspaceEdit?

    /**
     * 准备重命名并返回可重命名范围。
     */
    fun prepareRename(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: RenameParams,
    ): Either3<Range, PrepareRenameResult, PrepareRenameDefaultBehavior>?

    /**
     * 计算当前文档的折叠范围。
     */
    fun foldingRanges(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: FoldingRangeRequestParams,
    ): List<FoldingRange>

    /**
     * 计算当前文档的选择范围链。
     */
    fun selectionRanges(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: SelectionRangeParams,
    ): List<SelectionRange>

    /**
     * 计算整篇文档的语义 token。
     */
    fun semanticTokensFull(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: SemanticTokensParams,
    ): SemanticTokens?

    /**
     * 计算指定范围内的语义 token。
     */
    fun semanticTokensRange(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: SemanticTokensRangeParams,
    ): SemanticTokens?

    /**
     * 计算当前文档范围内的 inlay hints。
     */
    fun inlayHints(
        context: CangjieAnalysisRequestContext,
        document: LspTextDocument,
        params: InlayHintParams,
    ): List<InlayHint>

    /**
     * 补齐 inlay hint 的悬浮提示/跳转（LSP `inlayHint/resolve`）。
     *
     * 默认返回原样：P0 阶段 hint 在列表请求时已经渲染成最终文本，`resolve` 只是协议
     * 上被广告出去的那条链路——未实装时必须原样返回，**不能**走 `unsupported()`：
     * 抛异常会让客户端把一条本来可用的提示当成错误。
     *
     * P3 才会把 label/tooltip 延迟到这一刻计算（经会话存储按 hint.data 回查）。
     */
    fun resolveInlayHint(
        context: CangjieAnalysisRequestContext,
        hint: InlayHint,
    ): InlayHint = hint

    /**
     * 释放分析 facade 持有的资源。
     */
    override fun close() {}
}
