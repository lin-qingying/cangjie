// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


let x = Type

@Annotation[target: [<!EXPECT_CONST!>x<!>]]
public class A {
    const init() {}
}

main() {}
