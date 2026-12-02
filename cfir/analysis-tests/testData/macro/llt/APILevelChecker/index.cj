// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime



import mm.*

@b
func build() {
    <!USE_EXPR_WITHOUT_IMPORT!>@IfAvailable(level:19, {=> }, {=> })<!>
}

func bar() {
    <!USE_EXPR_WITHOUT_IMPORT!>@IfAvailable(level:19, {=> }, {=> })<!>
}
