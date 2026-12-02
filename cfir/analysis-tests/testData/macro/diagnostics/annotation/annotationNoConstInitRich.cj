// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
// RUN_PIPELINE_TILL: FRONTEND
@Annotation
public class <!ANNOTATION_NO_CONST_INIT!>BadAnnotation<!> {
    init(value: String) {
        let _ = value
    }
}

@Annotation
public class GoodAnnotation {
    const init(value: String) {
        let _ = value
    }
}
