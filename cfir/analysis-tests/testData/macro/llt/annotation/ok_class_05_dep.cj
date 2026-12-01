// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


package pkga

private const func foo() {
    return MemberVariable
}

private const b = Init

@Annotation[target: [foo(), Type, b]]
public class B {
    public const init() {}
}
