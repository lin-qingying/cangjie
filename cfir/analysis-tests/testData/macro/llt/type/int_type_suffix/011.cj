// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime



internal import std.ast.*

main() {
    var a = quote(b'A')
    if (a[0].kind.toString() != "CHAR_BYTE_LITERAL") {
        return 1
    }
    return 0
}
