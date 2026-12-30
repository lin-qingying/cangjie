package org.cangnova.cangjie.analysis.api.components

import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.diagnostics.CaDiagnosticWithPsi
import org.cangnova.cangjie.analysis.api.lifetime.CaLifetimeOwner
import org.cangnova.cangjie.analysis.api.lifetime.CaSessionComponentImplementationDetail
import org.cangnova.cangjie.psi.CjElement
import org.cangnova.cangjie.psi.CjFile

/** 文件诊断的语义完成状态，不能把等待宏结果的首批诊断标为最终完整。 */
enum class CaDiagnosticCompleteness { COMPLETE, MACRO_PENDING, MACRO_NEEDS_BUILD, MACRO_FAILED }

/** 当前实际依赖状态和诊断同次取得；宏错误本身仍通过正常诊断报告，不隐藏普通错误。 */
class CaDiagnosticCollection(
    diagnostics: Collection<CaDiagnosticWithPsi<*>>,
    val completeness: CaDiagnosticCompleteness,
    val dependencyToken: Long?,
) {
    val diagnostics: Collection<CaDiagnosticWithPsi<*>> = java.util.Collections.unmodifiableList(diagnostics.toList())
}

/**
 * 诊断信息查询协议。
 *
 * 设计要点/职责:
 * - 暴露对元素与文件粒度的诊断收集入口,过滤维度统一由 [CaDiagnosticCheckerFilter] 控制。
 * - 元素级 API 不保证子元素诊断完整,文件级 API 才是完整快照;调用方应优先使用 [CjFile.collectDiagnostics]。
 *
 * 对齐 Kotlin Analysis API 的 `KaDiagnosticProvider`。
 */
@CaSessionComponentImplementationDetail
@SubclassOptInRequired(CaSessionComponentImplementationDetail::class)
interface CaDiagnosticProvider : CaLifetimeOwner {
    /**
     * 收集元素本身关联的诊断。
     *
     * 注意:可能不包含子元素或上层 checker 的诊断,
     * 因而面向完整结果时应使用 [CjFile.collectDiagnostics]。
     */
    @CaExperimentalApi

    fun CjElement.diagnostics(filter: CaDiagnosticCheckerFilter): Collection<CaDiagnosticWithPsi<*>>

    /**
     * 收集整个文件下所有诊断,作为元素级 API 的完整对应物。
     */
    fun CjFile.collectDiagnostics(filter: CaDiagnosticCheckerFilter): Collection<CaDiagnosticWithPsi<*>>

    /** 同次返回文件诊断及宏语义完成资格，宿主应使用此入口区分首批和完整结果。 */
    @CaExperimentalApi
    fun CjFile.collectDiagnosticsWithCompleteness(filter: CaDiagnosticCheckerFilter): CaDiagnosticCollection

    /** 宏快照通知使用的专项诊断查询；读取已完成的 construction 报告，不解析普通声明体。 */
    @CaExperimentalApi
    fun CjFile.collectMacroConstructionDiagnostics(): Collection<CaDiagnosticWithPsi<*>>
}
