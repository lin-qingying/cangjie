// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


@Annotation[target: [EnumConstructor]]
public class APILevel {
    let a: UInt8
    const init(v: UInt8) {
        a = v
    }
}

enum E {
    @APILevel[11]
    caseA
    | @APILevel[11]
    caseB(Int64)
}

main() {}
