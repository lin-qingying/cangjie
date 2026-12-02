// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


@Annotation
public class A {
    const init() {}
}

class B {
    func f(@A x: Int64) {
        x
    }
}

main() {
    B().f(0)
}
