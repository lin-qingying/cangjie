// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


@Annotation[target: [MemberFunction]]
public class APILevel {
    public const init() {}
}

public class C {
    @APILevel
    ~init() {}
}

main() {}
