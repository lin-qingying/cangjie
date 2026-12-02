// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime



import pkga.*

@B
public class Test {
    <!ANNOTATION_NOT_APPLICABLE_JFFI!>@B<!>
    public func testfunc() {
        println("testfunc")
    }
}

main() {}
