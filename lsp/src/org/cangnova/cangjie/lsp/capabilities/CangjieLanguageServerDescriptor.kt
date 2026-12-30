package org.cangnova.cangjie.lsp.capabilities

import org.cangnova.cangjie.lsp.completion.LspCompletionCommands
import org.cangnova.cangjie.lsp.quickfix.LspQuickFixCommands
import org.cangnova.cangjie.lsp.semantic.CangJieSemanticTokenModifier
import org.cangnova.cangjie.lsp.semantic.CangJieSemanticTokenType
import org.eclipse.lsp4j.CodeActionKind
import org.eclipse.lsp4j.PositionEncodingKind
import org.eclipse.lsp4j.TextDocumentSyncKind

/**
 * 语言服务器的静态能力描述。
 *
 * 这个对象只描述协议层“可以声明什么”，不直接代表最终启用的能力；
 * 最终可见能力还要再与 Analysis facade 的支持矩阵求交。
 */
data class CangjieLanguageServerDescriptor(
    /**
     * 初始化响应中暴露给客户端的服务端名称。
     */
    val name: String = "Cangjie Language Server",

    /**
     * 初始化响应中暴露给客户端的可选版本号。
     */
    val version: String? = null,

    /**
     * 服务端偏好的 LSP 位置编码。
     */
    val positionEncoding: String = PositionEncodingKind.UTF16,

    /**
     * 是否声明支持 textDocument/didOpen 与 didClose。
     */
    val openClose: Boolean = true,

    /**
     * 文本文档同步的变更粒度。
     */
    val changeSyncKind: TextDocumentSyncKind = TextDocumentSyncKind.Incremental,

    /**
     * 保存通知中是否要求客户端带上全文文本。
     */
    val saveIncludeText: Boolean = false,

    /**
     * 是否声明支持 workspace folders。
     */
    val workspaceFoldersSupported: Boolean = true,

    /**
     * workspace folder 变更通知注册标识。
     */
    val workspaceFolderChangeNotificationsId: String = "workspace/didChangeWorkspaceFolders",

    /**
     * completion item 是否支持 resolve 阶段。
     *
     * 服务端实现了延迟文档（按候选身份重进分析、取回 CDoc 再渲染 Markdown），
     * 因此默认声明支持；客户端据此才会在候选被选中时发 `completionItem/resolve`。
     */
    val completionResolveProvider: Boolean = true,

    /**
     * 触发补全请求的字符集合。
     */
    val completionTriggerCharacters: List<String> = listOf(".", ":", "@"),

    /**
     * code action 是否支持 resolve 阶段。
     *
     * 编辑延迟到用户真正选中动作后才计算（列表阶段绝不修改 PSI），
     * 因此默认声明支持；客户端据此才会在动作被选中时发 `codeAction/resolve`。
     */
    val codeActionResolveProvider: Boolean = true,

    /**
     * 触发 signature help 请求的字符集合。
     */
    val signatureHelpTriggerCharacters: List<String> = listOf("(", ","),

    /**
     * 服务端声明支持的 code action kind 集合。
     */
    val codeActionKinds: List<String> = listOf(
        // 当前 LSP 适配层只产出 quick fix（共享 quick-fix 服务）；Refactor/Source 尚无对应动作，
        // 不能宣告做不到的能力。
        CodeActionKind.QuickFix,
    ),

    /**
     * rename provider 是否支持 prepareRename。
     */
    val renamePrepareProvider: Boolean = true,

    /**
     * pull diagnostics provider 的协议标识。
     */
    val diagnosticIdentifier: String = "cangjie",
    /**
     * pull diagnostics 只有在客户端与服务端对刷新、缓存和结果增量语义完全对齐后才应启用。
     *
     * 当前默认关闭，服务端继续通过 `publishDiagnostics` 提供诊断，
     * 避免在端到端验证尚未完成前过早声明 `diagnosticProvider`。
     */
    val pullDiagnosticsEnabled: Boolean = false,

    /**
     * 语义 token legend 中声明的 token 类型名称。
     */
    val semanticTokenTypes: List<String> = CangJieSemanticTokenType.lspValues,

    /**
     * 语义 token legend 中声明的 token 修饰符名称。
     */
    val semanticTokenModifiers: List<String> = CangJieSemanticTokenModifier.lspValues,

    /**
     * 是否回退到旧补全实现。
     *
     * **默认关闭**：补全走与 IDE 共用的候选管线（设计 L1），旧实现只在需要对照时打开。
     * 旧实现按击键遍历工作区源码、类别一律 `Text`、不带导入计划，因此不混用两条路径——
     * 混用会让「候选质量」这类验收无法判定（设计 §7.11.5）。
     */
    val useLegacyCompletion: Boolean = false,

    /**
     * workspace/executeCommand 可接受的命令名称集合。
     *
     * 默认声明服务端实际路由的补全插入与 quick-fix 命令；未声明的命令不会由客户端调用。
     */
    val executeCommands: List<String> = listOf(
        LspCompletionCommands.APPLY_COMPLETION,
        LspQuickFixCommands.APPLY_MOD_COMMAND,
    ),

    /**
     * 服务端框架层默认愿意暴露的功能集合。
     */
    val features: CangjieLspFeatureSet = CangjieLspFeatureSet.frameworkDefaults(),
)
