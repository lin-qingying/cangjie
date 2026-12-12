package java_mirror_constructor_shapes

@JavaMirror
public open class JavaWithoutInit {}

@JavaMirror
public open class JavaWithDeclaredInit {
    public init()
}

public class StaticOnly {
    static init() {}
}
