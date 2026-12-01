// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


@Annotation
public class A {
    const init() {}
}

enum E {
    A

    @A
    func f() {}
}

main() {
    E.A.f()
}
