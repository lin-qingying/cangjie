// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


internal import std.ast.*

main() {
    let x: String = if (true) {
        "a"
    } else {
        <!TYPE_MISMATCH!>quote(1)<!>
    }
}
