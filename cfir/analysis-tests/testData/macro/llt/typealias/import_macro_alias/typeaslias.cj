// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
// FILE: define.cj


macro package FFF

internal import std.ast.*

public macro QA2(input: Tokens): Tokens {
    input
}

// FILE: typeaslias.cj



import FFF as TT

@TT.QA2
func fk() {}

var vt1 = fk()

main() {}
