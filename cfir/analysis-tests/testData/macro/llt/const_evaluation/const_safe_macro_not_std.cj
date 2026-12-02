// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime



package example

internal import std.ast.*

public macro ConstSafe(inpt: Tokens): Tokens { inpt }

main() {}
