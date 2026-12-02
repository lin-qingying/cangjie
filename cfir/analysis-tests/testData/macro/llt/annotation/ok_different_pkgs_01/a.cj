// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
// FILE: b.cj


package pkg

@Annotation
public class A {
    public const init() {}
}

// FILE: a.cj



internal import pkg.A

@A
class B {}

main() {}
