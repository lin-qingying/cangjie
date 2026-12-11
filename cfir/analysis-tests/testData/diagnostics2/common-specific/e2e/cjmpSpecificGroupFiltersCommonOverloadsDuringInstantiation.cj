// LANGUAGE_VERSION: 1.1.0
// RUN_PIPELINE_TILL: FRONTEND
// RENDER_DIAGNOSTIC_ARGUMENTS
// f 与 g 各自的签名都在 String 实例化后冲突。cjc 1.1.3 的命令行按位置和严重性去重，
// 在同一个类型引用上只打印先发现的 f 冲突。IDE 诊断保留两组候选。

// MODULE: common
// CJMP_MODE: COMMON
// FILE: common.cj
package cjmp_p

public common class GenericGroupBox<T> {
    public common init()
    public common func f(value: T): Unit { }
    public common func f(value: String): Unit { }
}

common extend<T> GenericGroupBox<T> {
    public common func g(value: T): Unit { }
    public common func g(value: String): Unit { }
}

// MODULE: specific()()(common)
// CJMP_MODE: SPECIFIC
// MAIN_MODULE
// FILE: specific.cj
package cjmp_p

public specific class GenericGroupBox<U> {
    public specific init() { }
    public specific func f(value: U): Unit { }
}

specific extend<V> GenericGroupBox<V> {
    public specific func g(value: V): Unit { }
}

public func instantiateStringMembers(
    nominal: <!GENERIC_INSTANTIATION_CAUSES_AMBIGUOUS_FUNCTIONS("GenericGroupBox<String>; f"), GENERIC_INSTANTIATION_CAUSES_AMBIGUOUS_FUNCTIONS("GenericGroupBox<String>; g")!>GenericGroupBox<String><!>,
    extension: <!GENERIC_INSTANTIATION_CAUSES_AMBIGUOUS_FUNCTIONS("GenericGroupBox<String>; f"), GENERIC_INSTANTIATION_CAUSES_AMBIGUOUS_FUNCTIONS("GenericGroupBox<String>; g")!>GenericGroupBox<String><!>,
): Unit { }

public func instantiateInt64Members(box: GenericGroupBox<Int64>): Unit { }
