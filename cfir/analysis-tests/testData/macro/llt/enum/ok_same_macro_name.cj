// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


macro package define

internal import std.ast.*

enum E {
    e
}

public macro e(x: Tokens) {
    x
}

main() {
    let _ = e
}
