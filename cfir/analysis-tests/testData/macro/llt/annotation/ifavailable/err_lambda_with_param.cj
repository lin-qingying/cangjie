// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


main() {
    @IfAvailable(<!IFAVAILABLE_UNKNOWN_ARG_NAME!>Level<!>:11, {=>}, <!TYPE_MISMATCH!>{ a:Int=>() }<!>)
}
