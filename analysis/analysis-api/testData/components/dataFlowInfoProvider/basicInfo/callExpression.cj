// FILE: callExpression.cj
// TARGET_EXPRESSION_TEXT: computeValue()
// EXPECTED_STABILITY: COMPUTED_VALUE
// EXPECTED_IS_PURE_REFERENCE: false
// EXPECTED_DATA_FLOW_EXPRESSION_TYPE: Int64
// 普通函数调用是计算值；即使 CjCallExpression 实现引用接口，调用语法也不是纯引用。
package sample.dataflow

func computeValue(): Int64 {
    return 1
}

func useCall() {
    let value = computeValue()
}
