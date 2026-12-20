package org.cangnova.cangjie.analysis.api.cfir.components

import org.cangnova.cangjie.analysis.api.completion.CaCompletionCandidateDecision
import org.cangnova.cangjie.analysis.api.cfir.CaCfirSession
import org.cangnova.cangjie.analysis.api.components.CaCompletionCandidateChecker
import org.cangnova.cangjie.analysis.api.impl.base.components.CaBaseSessionComponent
import org.cangnova.cangjie.analysis.api.lifetime.withValidityAssertion
import org.cangnova.cangjie.analysis.api.symbols.CaSymbol
import org.cangnova.cangjie.psi.CjElement
import java.util.IdentityHashMap

/**
 * 补全候选判定组件。
 *
 * 组件随单次 [CaCfirSession] 生命周期存活，按 use-site [CjElement] 缓存位置作用域、
 * 文件 lookup 作用域与可见性检查器，避免索引补全批量判定数百/数千个候选时反复重建同一位置上下文。
 */
internal class CaCfirCompletionCandidateChecker(
    /**
     * 延迟取得当前 CFIR Analysis session，候选判定委托给 session 级导入规划实现。
     */
    override val analysisSessionProvider: () -> CaCfirSession,
) : CaBaseSessionComponent<CaCfirSession>(), CaCompletionCandidateChecker {
    private val positionContexts = IdentityHashMap<CjElement, CompletionPositionLookupContext>()

    /**
     * 判断符号在指定位置作为补全候选时的可用状态。
     */
    override fun CaSymbol.checkCompletionCandidate(position: CjElement): CaCompletionCandidateDecision = withValidityAssertion {
        val context =
            positionContexts.getOrPut(position) {
                analysisSession.createCompletionPositionLookupContext(position)
            }
        analysisSession.checkCompletionCandidate(this@checkCompletionCandidate, context)
    }
}
