package default_constructor_java_mirror

// 故意不导入 interoplib.interop；即使存在互操作环境错误，Mirror 也不应获得默认 init。
@JavaMirror
<!JAVA_MIRROR_INTEROPLIB_MUST_BE_IMPORTED!>public open class <!MEMBER_NOT_IMPORTED!>JavaWithoutInit<!> {}<!>

@JavaMirror
<!JAVA_MIRROR_INTEROPLIB_MUST_BE_IMPORTED!>public open class <!MEMBER_NOT_IMPORTED!>JavaWithDeclaredInit<!> {
    public init()
}<!>
