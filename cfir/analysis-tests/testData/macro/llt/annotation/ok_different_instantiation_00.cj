// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


@Annotation
public class A<T> {
    public const A(let data: T) {}
}

@A[0]
@A["zero"]
class B {}

main() {}
