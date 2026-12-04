package org.cangnova.cangjie.analysis.api.dataFlow

/**
 * 数据流稳定性等级。
 *
 * 描述完成求值后绑定能否被重新赋值，以及取值是否需要再次执行计算。
 * 稳定的引用绑定不保证对象成员不变，也不授予仓颉不存在的隐式类型转换。
 */
enum class CaDataFlowStability {
    /** 当前 binding 的不可变值稳定性；不授予隐式类型转换或可变成员的地址稳定性。 */
    STABLE_VALUE,

    /** 可被显式赋值改变的可变引用。 */
    MUTABLE_VALUE,

    /** 取值产生自计算(如 getter、函数调用),每次访问可能不同。 */
    COMPUTED_VALUE,

    /** 无法判定稳定性(信息缺失或属于 error type)。 */
    UNKNOWN,
}
