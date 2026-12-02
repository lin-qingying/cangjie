// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime



interface I {}

extend<T> Array<T> <: I {}

main() {
    var a: I = "abc".toArray() // Array<UInt8>
    return 0
}
