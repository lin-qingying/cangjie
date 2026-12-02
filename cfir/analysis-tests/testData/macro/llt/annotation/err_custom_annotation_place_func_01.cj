// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


@Annotation
public class A {
    const init() {}
}

@A
class B {
    func f() {
        <!ANNOTATION_CUSTOM_PLACE!>@A<!>
        func g() {}
        g()
    }
}

main() {
    B().f()
}
