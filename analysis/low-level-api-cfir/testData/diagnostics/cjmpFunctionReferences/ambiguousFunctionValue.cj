// LANGUAGE_VERSION: 1.1.3
// MODULE: common
// CJMP_MODE: COMMON
// FILE: common.cj
package cjmp_function_ambiguity

public common func value(x: Int64): Int64
public common func value(x: Bool): Bool { x }

// MODULE: specific()()(common)
// CJMP_MODE: SPECIFIC
// MAIN_MODULE
// MAIN_FILE_NAME: caller.cj
// FILE: caller.cj
package cjmp_function_ambiguity

public func caller(): Unit {
    let ref = value
    let _ = ref
}

// FILE: callee.cj
package cjmp_function_ambiguity

public specific func value(x: Int64): Int64 { x }
