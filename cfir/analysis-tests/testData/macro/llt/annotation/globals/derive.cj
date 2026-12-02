// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


import std.deriving.*

@Annotation
public class APILevel {
    public const init() {}
}

@Derive[Equatable]
public enum Battery {
    @APILevel[]
    NONE
    | ENABLE
}

main() {}
