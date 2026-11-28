package org.cangnova.cangjie.cfir.resolve.dfa

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.EdgeLabel

/**
 * DFA flow 的分支路径标识。
 *
 * 同一个 CFG 节点可以保存默认 flow 和按边标签区分的备用 flow；该模型用于索引这些路径。
 */
sealed class FlowPath {
    /** 默认控制流路径。 */
    data object Default : FlowPath()

    /**
     * 某条 CFG 边对应的备用 flow 路径。
     *
     * @property label 边标签。
     * @property fir 产生该边语义的 CFIR 元素。
     * @property enclosing 进入该 finally 时仍活动的外层完成路径；Default 表示没有外围完成原因。
     */
    data class CfgEdge(val label: EdgeLabel, val fir: CfirElement, val enclosing: FlowPath = Default) : FlowPath() {
    }

    /** context 复制须重绑每一层控制标签，不能只复制最内层 finally。 */
    fun mapLabels(mapper: (EdgeLabel) -> EdgeLabel): FlowPath = when (this) {
        Default -> Default
        is CfgEdge -> CfgEdge(mapper(label), fir, enclosing.mapLabels(mapper))
    }

    /** SOURCE 遍历覆盖完整完成栈的语法元素及控制标签。 */
    fun forEachLevel(action: (CfgEdge) -> Unit) {
        if (this is CfgEdge) {
            action(this)
            enclosing.forEachLevel(action)
        }
    }

    /** abrupt completion 只替换被覆盖层的原因，其仍活动的外层上下文继续保留。 */
    fun withoutFinally(element: CfirElement): FlowPath = when (this) {
        Default -> Default
        is CfgEdge -> if (fir === element) enclosing else copy(enclosing = enclosing.withoutFinally(element))
    }
}
