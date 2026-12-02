// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


@Annotation[target: [GlobalFunction]]
public class APILevel {
    let a: UInt8
    const init(v: UInt8) {
        a = v
    }
}

<!ANNOTATION_NOT_APPLICABLE_JFFI!>@APILevel[11]<!>
var (a, b) = (3, "")

<!ANNOTATION_NOT_APPLICABLE_JFFI!>@APILevel[11]<!>
const c = -1

main() {}
