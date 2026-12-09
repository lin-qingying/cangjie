// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


@Annotation
public class A { const init(_: Int64) {} }

@A[{ =>
    <!ANNOTATION_CUSTOM_PLACE!>@A[0]<!> let x = 0
    x
}()]
class B {}

main() {}
