// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime


import std.ast.*
import <!UNUSED_IMPORT!>std.deriving.*<!>

@Annotation
public class APILevel {
    public const init() {}
}

func foo() {
    let tokens = quote(
    public enum Battery {
        @APILevel
        NONE
        | ENABLE
    }
    )
    let decl = parseDecl(tokens)
    let e = (decl as EnumDecl).getOrThrow()
    println(e.toTokens().toString())
}

main() {
    foo()
    0
}
