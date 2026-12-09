// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
// RUN_PIPELINE_TILL: FRONTEND
// DUMP_MACRO_EXPANDED_CFIR

// FILE: macros.cj
macro package macros.local

import std.ast.*

public macro DeclareGenerated(input: Tokens): Tokens {
    return quote(func generatedValue(): Int64 { return 43 })
}

// FILE: main.cj
import macros.local.DeclareGenerated

@DeclareGenerated
func macroCarrier(): Unit {}

func useGeneratedDeclaration(): Int64 {
    return generatedValue()
}
