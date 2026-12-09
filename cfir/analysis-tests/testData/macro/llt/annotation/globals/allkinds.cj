// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


@Annotation
public class APILevel {
    let a: UInt8
    const init(v: UInt8) {
        a = v
    }
}

@APILevel[11]
var x = 10

@APILevel[11]
func f(@APILevel[11] v: Int64): Int64 {
    11
}

@APILevel[11]
struct S {
    @APILevel[11]
    let x: Int64 = 1

    @APILevel[11]
    static let y: Int64 = 1

    @APILevel[11]
    init(@APILevel[11] v: Int64) {
        c = 8
    }

    @APILevel[12]
    S(@APILevel[12] let c!: Int32 = 9) {}
}

@APILevel[11]
enum E {
    @APILevel[11]
    caseA
    | @APILevel[11]
    caseB(Int64)
}

@APILevel[11]
extend S {}

main() {}
