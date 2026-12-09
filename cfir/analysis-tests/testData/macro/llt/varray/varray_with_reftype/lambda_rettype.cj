// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime



main() {
    let a = {
        => [VArray<Int64, $3> {_ => 0}]
    }
    a()[0][0]
}
