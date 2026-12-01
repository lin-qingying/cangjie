// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


package pkga

@Annotation[target: [MemberVariable, Type, Init]]
public class B {
    public const B(public let a: Int64) {}
}
