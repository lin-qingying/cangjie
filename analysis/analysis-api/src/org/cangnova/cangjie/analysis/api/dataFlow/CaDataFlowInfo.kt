package org.cangnova.cangjie.analysis.api.dataFlow

import org.cangnova.cangjie.analysis.api.evaluation.CaCompileTimeValue
import org.cangnova.cangjie.analysis.api.lifetime.CaLifetimeOwner
import org.cangnova.cangjie.analysis.api.types.CaType

/**
 * 表达式的数据流分析结果。
 *
 * - 把类型推断、常量折叠、纯引用判定、稳定性等数据流相关结果集中暴露;
 * - IDE 据此取得实际表达式类型、常量与值稳定性;
 * - 受 [CaLifetimeOwner] 约束,只在 session 内有效。
 *
 * 通过 CFIR 的实际 CFG 位置和完成值发布仓颉的数据流事实。
 */
interface CaDataFlowInfo : CaLifetimeOwner {
    /** 表达式的已完成类型；运行时 is 谓词不授予原变量隐式类型转换。无法确定时为 `null`。 */
    val expressionType: CaType?

    /** 表达式的常量求值结果;若非编译期常量则为 `null`。 */
    val compileTimeValue: CaCompileTimeValue?

    /**
     * 表达式是否为"纯引用"。引用形状和取值稳定性是两项独立事实。
     */
    val isPureReference: Boolean

    /** 引用值的稳定性等级,见 [CaDataFlowStability]。 */
    val stability: CaDataFlowStability
}
