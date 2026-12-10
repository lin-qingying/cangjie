

class A {
    static init() {
        println(B.<!GLOBAL_VAR_USED_BEFORE_INITIALIZATION!>FLAG<!>)
    }
}

class B {
    public static let FLAG: Bool = true
}

main(): Int64 {
    0
}
