// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


macro package mm

import std.ast.*

public macro b(a: Tokens) {
    a
}
