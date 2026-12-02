// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
<!INVALID_INTRINSIC_DECL!>@Intrinsic
func declared(): Int64<!>

@Intrinsic
func withBody(): Int64 <!INTRINSIC_FUNCTION_CANNOT_HAVE_BODY!>{
    return 1
}<!>

class Host {
    <!INTRINSIC_FUNCTION_MUST_BE_TOPLEVEL, INVALID_INTRINSIC_DECL!>@Intrinsic
    func member(): Int64<!>
}

main() {}
