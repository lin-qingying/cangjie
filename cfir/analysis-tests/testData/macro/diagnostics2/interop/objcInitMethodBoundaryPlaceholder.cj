// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
// RUN_PIPELINE_TILL: FRONTEND
// DUMP_MACRO_EXPANDED_CFIR
@ObjCMirror
open class WidgetMirror {
    @ObjCInit
    public static func buildOk(): WidgetMirror

    @ObjCInit
    public static func buildBad(): <!TYPE_MISMATCH!>Int64<!>
}

// @ObjCInit 标记的工厂方法不会为镜像类生成无参构造器。
func constructWithoutInit(): WidgetMirror {
    return <!NO_CONSTRUCTOR!>WidgetMirror<!>()
}
