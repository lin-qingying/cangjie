// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime



import define_10004.*
import std.ast.Tokens

main() {
    var a = quote(1+1) // empty lambda
    a.dump()
    return 0
}
