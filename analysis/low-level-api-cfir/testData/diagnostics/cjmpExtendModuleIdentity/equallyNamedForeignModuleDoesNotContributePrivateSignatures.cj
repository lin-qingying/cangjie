// LANGUAGE_VERSION: 1.1.0
// MODULE: other
// CJMP_MODE: COMMON
// FILE: foreign.cj
package cjmp_module_identity

common extend Int64 {
    private func operation(value: Int64): Unit {}
}

// MODULE: main
// MAIN_MODULE
// CJMP_MODE: COMMON
// FILE: main.cj
package cjmp_module_identity

common extend Int64 {
    private func operation(value: Int64): Unit {}
}
