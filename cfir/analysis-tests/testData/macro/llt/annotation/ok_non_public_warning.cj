// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


@Annotation
class <!ANNOTATION_NON_PUBLIC!>A<!> {
    const init() {}
}

@A
class B {}

main() {}
