// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
// RUN_PIPELINE_TILL: FRONTEND

// FILE: macros.cj
macro package untitled89.b

import std.ast.*

public macro a11(a1: Tokens): Tokens {
    return a1
}

// FILE: main.cj
import untitled89.b.a11

func testLowercaseMacroImport(): Int64 {
    let value: Int64 = @a11(42)
    return value
}
