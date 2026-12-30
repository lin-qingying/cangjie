package org.cangnova.cangjie.lsp.analysis

import org.cangnova.cangjie.analysis.api.components.CaDiagnosticCompleteness
import org.eclipse.lsp4j.Diagnostic

/** 单次诊断批次的完成资格独立于 items；零诊断也必须携带宏等待/缺产物状态。 */
data class CangjieDiagnosticReport(
    val items: List<Diagnostic>,
    val completeness: CaDiagnosticCompleteness = CaDiagnosticCompleteness.COMPLETE,
    val dependencyToken: Long? = null,
)
