// FILE: coldFieldInitializer.cj
// TARGET_EXPRESSION_TEXT: computeFieldValue()
// EXPECTED_STABILITY: COMPUTED_VALUE
// EXPECTED_IS_PURE_REFERENCE: false
// EXPECTED_DATA_FLOW_EXPRESSION_TYPE: Int64
// 在所属类进入 BODY 解析前查询字段初始化器；初始化表达式应独立完成类型分析。
// let 固定字段绑定；普通函数调用仍是计算值，且不是纯引用。
package sample.dataflow

public class ColdFieldOwner {
    public let field: Int64 = computeFieldValue()
}

public func computeFieldValue(): Int64 {
    return 7
}
