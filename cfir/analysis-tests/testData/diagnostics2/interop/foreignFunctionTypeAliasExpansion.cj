// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
// RUN_PIPELINE_TILL: FRONTEND
type CTypeAlias = CType
type StringAlias = String
type A = StringAlias
type PairAlias = (Int64, Int64)

foreign func aliasOk(value: <!INVALID_CFUNC_PARAMETER_TYPE!>CTypeAlias<!>): <!INVALID_CFUNC_RETURN_TYPE!>CTypeAlias<!>

foreign func badAliasParam(value: <!INVALID_CFUNC_PARAMETER_TYPE!>StringAlias<!>): Unit

foreign func badAliasReturn(): <!INVALID_CFUNC_RETURN_TYPE!>A<!>

foreign func badTupleAlias(value: <!INVALID_CFUNC_PARAMETER_TYPE!>PairAlias<!>): Unit
