// LANGUAGE_VERSION: 1.1.3
// MODULE: common
// CJMP_MODE: COMMON
// FILE: common.cj
package cjmp_function_values

public common func value(x: Int64): Int64
public class Item {}
common extend Item {
    public common func member(x: Int64): Int64
}

// MODULE: specific()()(common)
// CJMP_MODE: SPECIFIC
// MAIN_MODULE
// MAIN_FILE_NAME: caller.cj
// FILE: caller.cj
package cjmp_function_values

public func accept(ref: (Int64) -> Int64): Int64 { ref(1) }
public func caller(item: Item): Int64 {
    let typed: (Int64) -> Int64 = value
    let inferred = value
    let memberTyped: (Int64) -> Int64 = item.member
    typed(1) + inferred(2) + memberTyped(3) + accept(value) + accept(item.member)
}

// FILE: callee.cj
package cjmp_function_values

public specific func value(x: Int64): Int64 { x }
specific extend Item {
    public specific func member(x: Int64): Int64 { x }
}
