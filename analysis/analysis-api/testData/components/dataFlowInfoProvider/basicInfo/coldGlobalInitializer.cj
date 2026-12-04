// FILE: coldGlobalInitializer.cj
// TARGET_EXPRESSION_TEXT: computeGlobalValue()
// EXPECTED_STABILITY: COMPUTED_VALUE
// EXPECTED_IS_PURE_REFERENCE: false
// EXPECTED_DATA_FLOW_EXPRESSION_TYPE: Int64
// 在全局声明进入 BODY 解析前查询初始化器；普通函数调用是计算值，且不是纯引用。
// let 固定全局绑定；初始化器的表达式类型为 Int64，没有隐式类型转换。
package sample.dataflow

public func computeGlobalValue(): Int64 {
    return 42
}

public let globalValue: Int64 = computeGlobalValue()
