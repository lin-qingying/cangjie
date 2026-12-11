

class A {
    static init() {
        C.fun()
    }
}

func getNum() {
    8
}

class C {
    static let NUM = getNum()
    public static func fun(): Int64 {
        println(<!GLOBAL_VAR_USED_BEFORE_INITIALIZATION!>NUM<!>)
        NUM
    }
}

main(): Int64 {
    0
}
