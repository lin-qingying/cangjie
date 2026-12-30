package org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics

import com.intellij.openapi.progress.ProgressManager
import org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirModuleResolveComponents
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.cfir.PersistentCheckerContextFactory
import org.cangnova.cangjie.cfir.analysis.collectors.components.MacroConstructionDiagnosticCollectorComponent
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.diagnostics.CjPsiDiagnostic
import org.cangnova.cangjie.cfir.resolve.SessionHolderImpl
import org.cangnova.cangjie.cfir.session.macroExpansionRegistry
import org.cangnova.cangjie.psi.CjFile

/**
 * 专项收集 construction registry 已完成的宏诊断，复用正式工厂、来源映射与 pending 提交。
 * 宏回调不需要普通语义检查，不建立 file structure，也不推进声明体的 BODY_RESOLVE。
 */
internal fun collectMacroConstructionDiagnostics(
    file: CfirFile,
    originalFile: CjFile,
    components: LLCfirModuleResolveComponents,
): Collection<CjPsiDiagnostic> {
    ProgressManager.checkCanceled()
    val session = components.session
    val reporter =
        LLCfirDiagnosticReporter(sourceMapper = { source ->
            val origin = session.macroExpansionRegistry?.originSourceForGeneratedSource(source) ?: source
            components.cache.originalSource(origin) ?: origin
        })
    reporter.beginDiagnosticCollection()
    val holder = SessionHolderImpl(session, components.scopeSessionProvider.getScopeSession())
    val context =
        PersistentCheckerContextFactory
            .createEmptyPersistenceCheckerContext(holder)
            .addDeclaration(file)
            .enterFile(file)
    MacroConstructionDiagnosticCollectorComponent(session, reporter).visitFile(file, context)
    file.source?.let { reporter.checkAndCommitReportsOn(it, context, commitEverything = true) }
    // 同包 registry 可包含其它文件的报告；每个 URI 只接收其实际原始 PSI 的诊断。
    return reporter.committedDiagnostics.values
        .flatten()
        .filter { it.psiFile === originalFile }
}
