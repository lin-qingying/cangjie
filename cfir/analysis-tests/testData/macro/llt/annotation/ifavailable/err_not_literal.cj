// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


const v = 11

main() {
    @IfAvailable(level:<!IFAVAILABLE_ARG_NOT_LITERAL!>v<!>, { => println(0) }, {=>println(3)})
}
