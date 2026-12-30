package org.cangnova.cangjie.lsp.server

import org.eclipse.lsp4j.jsonrpc.services.JsonNotification
import org.eclipse.lsp4j.services.LanguageClient

/** 扩展通知与标准 publishDiagnostics 同次发布；错误列表为空也能明确语义是否已完成。 */
interface CangjieLanguageClient : LanguageClient {
    @JsonNotification("cangjie/diagnosticStatus")
    fun diagnosticStatus(status: CangjieDiagnosticStatus)
}

data class CangjieDiagnosticStatus(
    val uri: String,
    val version: Int?,
    val completeness: String,
    val dependencyToken: Long?,
)
