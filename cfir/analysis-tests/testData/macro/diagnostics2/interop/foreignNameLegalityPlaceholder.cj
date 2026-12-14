// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime
// RUN_PIPELINE_TILL: FRONTEND
@ObjCImpl
class <!OBJC_IMPL_MUST_HAVE_OBJC_MIRROR_SUPER_CLASS, OBJC_MIRROR_SUBTYPE_MUST_INHERIT_MIRROR!>GoodObjCImpl<!> {
    @ForeignName["doThing:withValue:"]
    public func doThing(a: Int64, b: Int64): Unit {}
}

@ObjCImpl
class <!OBJC_IMPL_MUST_HAVE_OBJC_MIRROR_SUPER_CLASS, OBJC_MIRROR_SUBTYPE_MUST_INHERIT_MIRROR!>MissingForeignNameObjCImpl<!> {
    public func <!OBJC_METHOD_MUST_HAVE_FOREIGN_NAME!>doThing<!>(a: Int64, b: Int64): Unit {}
}

@JavaMirror
<!JAVA_MIRROR_INTEROPLIB_MUST_BE_IMPORTED!>open class <!MEMBER_NOT_IMPORTED!>JavaBase<!> {}<!>

<!JAVA_MIRROR_SUBTYPE_MUST_BE_ANNOTATED, MISSING_JAVA_INTEROP_ANNOTATION!>class <!NO_NON_PARAM_CONSTRUCTOR_IN_SUPER_CLASS!>IllegalJavaChild<!> <: JavaBase {}<!>
