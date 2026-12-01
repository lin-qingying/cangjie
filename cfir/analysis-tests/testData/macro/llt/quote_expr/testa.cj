// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


macro package define_10004

import std.ast.*

public macro M(input: Tokens) {
    return quote(1+1)
}
