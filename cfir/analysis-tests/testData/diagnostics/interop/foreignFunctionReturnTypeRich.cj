// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
// RUN_PIPELINE_TILL: FRONTEND
foreign func ok(): <!INVALID_CFUNC_RETURN_TYPE!>CType<!>

foreign func badString(): <!INVALID_CFUNC_RETURN_TYPE!>String<!>

foreign func badTuple(): <!INVALID_CFUNC_RETURN_TYPE!>(Int64, Int64)<!>

type CTypeAlias = CType
foreign func aliasOk(): <!INVALID_CFUNC_RETURN_TYPE!>CTypeAlias<!>
