// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


func mem() {}

main() {
    @IfAvailable(<!IFAVAILABLE_UNKNOWN_ARG_NAME!>APILevel<!>:11, <!IFAVAILABLE_ARG_NOT_LITERAL!>mem<!>, <!IFAVAILABLE_ARG_NOT_LITERAL!>mem<!>)
}
