// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
// RUN_PIPELINE_TILL: FRONTEND
// EXPECT_MACRO_CONSTRUCTION_FAILURE

// FILE: main.cj
import macros.missing.MakeInt64

func useMissingMacroArtifact(): Int64 {
    let value: Int64 = <!MACRO_UNDEFINED_PACKAGE!>@MakeInt64()<!>
    return value
}
