// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
// RUN_PIPELINE_TILL: FRONTEND
class Holder {
    <!ILLEGAL_SCOPE_USE_OF_ANNOTATION!>@CallingConv[CDECL]<!>
    let value = 1
}
