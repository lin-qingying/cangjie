

class A {
    static init() {
        C.fun()
    }
}

class C {
    static let NUM = 8
    public static func fun(): Int64 {
        println(<!GLOBAL_VAR_USED_BEFORE_INITIALIZATION!>NUM<!>)
        NUM
    }
}

main(): Int64 {
    0
}
