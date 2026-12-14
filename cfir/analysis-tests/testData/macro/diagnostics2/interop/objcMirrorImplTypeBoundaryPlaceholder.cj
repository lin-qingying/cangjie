// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
// RUN_PIPELINE_TILL: FRONTEND
@ObjCMirror
open class NativeMirror {
    public init()

    @ForeignName["ok:"]
    public open func ok(value: Int64): Unit
}

@ObjCImpl
class NativeImpl <: NativeMirror {
    @ForeignName["ok:"]
    public override func ok(value: Int64): Unit {}
}

// 镜像类没有声明 init() 时，子类的隐式 super() 没有可调用的目标。
@ObjCMirror
open class MirrorWithoutInit {}

@ObjCImpl
class <!NO_NON_PARAM_CONSTRUCTOR_IN_SUPER_CLASS!>ImplWithoutSuperInit<!> <: MirrorWithoutInit {}

@ObjCImpl
class <!OBJC_IMPL_MUST_HAVE_OBJC_MIRROR_SUPER_CLASS, OBJC_MIRROR_SUBTYPE_MUST_INHERIT_MIRROR!>MissingMirrorInheritance<!> {
    public func ok(value: Int64): Unit {}
}
