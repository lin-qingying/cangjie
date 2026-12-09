// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


macro package define

internal import std.ast.*

public macro SumOfEachAbs(input: Tokens) {
    let x = parseExpr(input) | return quote($<!UNRESOLVED_REFERENCE!>x<!>)
    input
}

main() {}
