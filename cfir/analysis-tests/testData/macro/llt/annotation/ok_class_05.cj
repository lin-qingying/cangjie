// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime



import pkga.*

@B
class Test {
    @B
    public init() {
        println("testfunc")
    }
    @B
    private var a = 1
}

main() {}
