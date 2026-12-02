// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime



internal import std.reflect.*

@Annotation
public class A {
    const init() {}
}

public class B {
    public func f(@A x: Int64) {
        x
    }
}

main() {
    let v = TypeInfo.of<B>().getInstanceFunction("f", TypeInfo.of<Int64>()).parameters[0].annotations.size
    if (v == 1) {
        return 0
    }
    return 1
}
