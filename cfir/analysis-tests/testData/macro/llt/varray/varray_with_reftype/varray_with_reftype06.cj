// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime



func foo1<T>(x: T): Unit {
    var s1: VArray<<!VARRAY_ARG_TYPE_WITH_REFTYPE!>S<T><!>, $1> = [S(x)] // error
    var s2: VArray<<!VARRAY_ARG_TYPE_WITH_REFTYPE!>T<!>, $1> = [x] //error
}

struct S<T> {
    var a: T
    init(a1: T) {
        a = a1
    }
}

main(): Int64 {
    0
}
