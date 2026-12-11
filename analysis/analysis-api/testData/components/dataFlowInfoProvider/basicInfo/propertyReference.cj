// FILE: propertyReference.cj
// TARGET_EXPRESSION_TEXT: holder.state
// EXPECTED_STABILITY: COMPUTED_VALUE
// EXPECTED_IS_PURE_REFERENCE: true
// EXPECTED_DATA_FLOW_EXPRESSION_TYPE: Int64
// 官方 src/Sema/Desugar/AfterTypeCheck.cpp:248-290 将属性读取降为 getter 调用。
// 访问链仍是纯引用形状；getter 计算值与接收结果的 let 绑定稳定性独立。
package sample.dataflow

class Holder {
    prop state: Int64 {
        get() {
            1
        }
    }
}

func useProperty(holder: Holder) {
    let value = holder.state
}
