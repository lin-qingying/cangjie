// LANGUAGE_VERSION: 1.1.0
// MODULE: main
// CJMP_MODE: COMMON
// FILE: extensions.cj
package cjmp_module_identity

common extend Int64 {
    private func operation(value: Int64): Unit {}
}
common extend Int64 {
    private func operation(value: String): Unit {}
}
