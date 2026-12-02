// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


// API_LEVEL: 0

main() {
    <!USE_EXPR_WITHOUT_IMPORT!>@IfAvailable(level:19, { => println(0) }, {=>println(3)})<!>
    <!USE_EXPR_WITHOUT_IMPORT!>@IfAvailable(syscap:"AA", { => println(0) }, {=>println(3)})<!>
}
