// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime



struct A {}

main() {
    sizeOf<<!GENERIC_TYPE_ARGUMENT_NOT_MATCH_CONSTRAINT!>VArray<A, $3><!>>()
}
