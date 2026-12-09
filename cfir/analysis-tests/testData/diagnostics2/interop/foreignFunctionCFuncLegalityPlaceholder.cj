// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
// RUN_PIPELINE_TILL: FRONTEND
type GoodFunc = CFunc<() -> <!INVALID_CFUNC_RETURN_TYPE!>CType<!>>
type BadReturnFunc = CFunc<() -> <!INVALID_CFUNC_RETURN_TYPE!>String<!>>
type BadParamFunc = CFunc<(<!INVALID_CFUNC_PARAMETER_TYPE!>String<!>) -> <!INVALID_CFUNC_RETURN_TYPE!>CType<!>>

foreign func takesGood(fn: GoodFunc): Unit

foreign func takesBadReturn(
    fn: BadReturnFunc,
): Unit

foreign func takesBadParam(
    fn: BadParamFunc,
): Unit
