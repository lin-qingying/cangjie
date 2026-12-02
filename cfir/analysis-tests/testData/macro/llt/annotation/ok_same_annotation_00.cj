// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


@Annotation
public class A {
    const init() {}
    const init(_: Int64) {}
}

@A
@A[0]
class B {}

main() {}
