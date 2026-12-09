// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
// RUN_PIPELINE_TILL: FRONTEND
<!ILLEGAL_USE_OF_ANNOTATION!>@C<!>
class NativeBox {}

@<!UNRESOLVED_REFERENCE!>Java<!>
class JavaBox {}

interface Printable {}

extend <!EXTEND_C_TYPE_NOT_ALLOWED!>NativeBox<!> <: Printable {}
extend JavaBox <: Printable {}
