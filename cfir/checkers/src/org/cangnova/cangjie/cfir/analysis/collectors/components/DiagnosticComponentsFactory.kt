package org.cangnova.cangjie.cfir.analysis.collectors.components

import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import org.cangnova.cangjie.cfir.analysis.checkers.declaration.DeclarationCheckersDiagnosticComponent
import org.cangnova.cangjie.cfir.analysis.checkers.expression.ExpressionCheckersDiagnosticComponent
import org.cangnova.cangjie.cfir.analysis.checkers.type.TypeCheckersDiagnosticComponent
import org.cangnova.cangjie.cfir.analysis.collectors.CliDiagnosticsCollector
import org.cangnova.cangjie.cfir.analysis.collectors.CfirCheckerComponentKind
import org.cangnova.cangjie.cfir.analysis.collectors.DiagnosticCollectorComponents
import org.cangnova.cangjie.cfir.diagnostics.PendingDiagnosticReporter
import org.cangnova.cangjie.cfir.session.CfirSession

/** CLI 诊断收集器及其默认组件集合的工厂。 */
object DiagnosticComponentsFactory {
    /** 创建一次诊断收集所需的全部常规组件和提交组件。 */
    private fun createAllDiagnosticComponents(
        session: CfirSession,
        reporter: PendingDiagnosticReporter,
        mppCheckerKind: MppCheckerKind,
    ): DiagnosticCollectorComponents {
        val regularComponents = buildList {
            add(DeclarationCheckersDiagnosticComponent(session, reporter, mppCheckerKind))
            add(ExpressionCheckersDiagnosticComponent(session, reporter, mppCheckerKind))
            add(TypeCheckersDiagnosticComponent(session, reporter, mppCheckerKind))
            if (mppCheckerKind == MppCheckerKind.Common) {
                add(MacroConstructionDiagnosticCollectorComponent(session, reporter))
                add(ErrorNodeDiagnosticCollectorComponent(session, reporter))
                add(LanguageVersionSettingsDiagnosticComponent(session, reporter))
            } else {
                add(CfirCjmpBinaryDiagnosticsCollectorComponent(session, reporter))
            }
        }.toTypedArray()
        val checkerComponentKinds = buildList {
            add(CfirCheckerComponentKind.DECLARATION)
            add(CfirCheckerComponentKind.EXPRESSION)
            add(CfirCheckerComponentKind.TYPE)
            if (mppCheckerKind == MppCheckerKind.Common) {
                add(CfirCheckerComponentKind.MACRO_CONSTRUCTION)
                add(CfirCheckerComponentKind.ERROR_NODE)
                add(CfirCheckerComponentKind.LANGUAGE_VERSION_SETTINGS)
            } else {
                add(CfirCheckerComponentKind.CJMP_BINARY)
            }
        }.toTypedArray()
        // 是否到达完整 Sema 边界由调用编排决定；Common/Platform 使用相同的后置检查产品。
        val postSemaComponents =
            arrayOf<AbstractDiagnosticCollectorComponent>(
                ControlFlowAnalysisDiagnosticComponent(session, reporter),
                CfirChirArithmeticDiagnosticCollectorComponent(session, reporter),
            )
        return DiagnosticCollectorComponents(
            regularComponents = regularComponents,
            postSemaComponents = postSemaComponents,
            reportCommitter = ReportCommitterDiagnosticComponent(session, reporter),
            checkerComponentKinds = checkerComponentKinds,
        )
    }

    /** 为指定 session/scopeSession 创建 CLI 诊断收集器。 */
    fun create(
        session: CfirSession,
        scopeSession: ScopeSession,
        mppCheckerKind: MppCheckerKind,
        ): CliDiagnosticsCollector {
        return CliDiagnosticsCollector(session, scopeSession) { reporter ->
            createAllDiagnosticComponents(session, reporter, mppCheckerKind)
        }
    }
}
