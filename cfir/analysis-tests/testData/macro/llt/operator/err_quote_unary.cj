// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


import std.ast.*

main() {
    quote($(<!INVALID_UNARY_EXPR!>-""<!>))
}
