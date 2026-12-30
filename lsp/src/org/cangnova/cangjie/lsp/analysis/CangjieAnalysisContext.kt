package org.cangnova.cangjie.lsp.analysis

import org.cangnova.cangjie.lsp.CangjieLspEnvironment
import org.cangnova.cangjie.lsp.capabilities.CangjieLanguageServerDescriptor
import org.cangnova.cangjie.lsp.completion.LspCompletionSessionStore
import org.cangnova.cangjie.lsp.server.LspRequestCancellation
import org.cangnova.cangjie.lsp.state.LspDocumentStore
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.cangnova.cangjie.lsp.state.LspWorkspaceState
import org.eclipse.lsp4j.WorkspaceFolder

/**
 * Analysis facade 生命周期级上下文。
 *
 * 该上下文在 facade 创建时固定，提供环境、服务端描述、工作区状态和文档存储等长期依赖。
 */
data class CangjieAnalysisLifecycleContext(
    /**
     * 当前 LSP 会话的编译器和 IntelliJ 环境。
     */
    val environment: CangjieLspEnvironment,

    /**
     * 当前服务端的静态能力描述。
     */
    val descriptor: CangjieLanguageServerDescriptor,

    /**
     * 当前工作区初始化和配置状态。
     */
    val workspaceState: LspWorkspaceState,

    /**
     * 当前打开文档的快照存储。
     */
    val documentStore: LspDocumentStore,

    /**
     * 补全会话存储。
     *
     * 放在生命周期上下文里，是因为它有**两个使用者**：门面产出候选时写入（一次补全一个会话），
     * `applyCompletion` 命令消费候选时读取。两边必须是同一份，否则命令永远取不到会话。
     */
    val completionSessions: LspCompletionSessionStore,
)

/** 工作区诊断的实际查询范围；宏刷新不重算无宏文件的普通语义检查。 */
enum class WorkspaceDiagnosticScope {
    ALL_FILES,
    MACRO_CANDIDATES,
}

/**
 * 单次 Analysis facade 请求上下文。
 * 该上下文在协议请求处理时创建，保证语义操作读取请求开始时的最新 workspace/document 状态。
 */
data class CangjieAnalysisRequestContext(
    /**
     * 当前 LSP 会话的编译器和 IntelliJ 环境。
     */
    val environment: CangjieLspEnvironment,

    /**
     * 当前服务端的静态能力描述。
     */
    val descriptor: CangjieLanguageServerDescriptor,

    /**
     * 当前工作区初始化和配置状态。
     */
    val workspaceState: LspWorkspaceState,

    /**
     * 当前打开文档的快照存储。
     */
    val documentStore: LspDocumentStore,

    /**
     * 本次请求的取消状态。
     *
     * 默认 [LspRequestCancellation.NONE]：没有请求上下文时（测试、非请求路径）不可取消。
     * 需要支持 `$/cancelRequest` 的路径（补全）由文档服务传入可取消实例。
     */
    val cancellation: LspRequestCancellation = LspRequestCancellation.NONE,
    val workspaceDiagnosticScope: WorkspaceDiagnosticScope = WorkspaceDiagnosticScope.ALL_FILES,
) {
    /**
     * 查询指定 URI 当前打开的文档快照。
     */
    fun openedDocument(uri: String): LspTextDocument? = documentStore.get(uri)

    /**
     * 返回当前工作区目录列表。
     */
    fun workspaceFolders(): List<WorkspaceFolder> = workspaceState.workspaceFolders()
}
