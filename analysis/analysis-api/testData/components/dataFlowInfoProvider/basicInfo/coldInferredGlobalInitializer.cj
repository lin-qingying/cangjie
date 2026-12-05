// FILE: coldInferredGlobalInitializer.cj
// TARGET_EXPRESSION_TEXT: computeInferredGlobalValue()
// EXPECTED_STABILITY: COMPUTED_VALUE
// EXPECTED_IS_PURE_REFERENCE: false
// EXPECTED_DATA_FLOW_EXPRESSION_TYPE: Int64
// 在全局声明进入 BODY 解析前查询初始化器；普通函数调用是计算值，且不是纯引用。
// 全局 let 从初始化器推断出 Int64；初始化器求值一次后存储，没有隐式类型转换。
package sample.dataflow

public func computeInferredGlobalValue(): Int64 {
    return 42
}

public let inferredGlobalValue = computeInferredGlobalValue()
