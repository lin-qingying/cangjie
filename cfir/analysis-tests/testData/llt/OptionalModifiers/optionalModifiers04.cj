


interface I {
    <!REDUNDANT_MODIFIER_FOR_TARGET!>open<!> func f() {}
    mut <!REDUNDANT_MODIFIER_FOR_TARGET!>open<!> prop b: Int64 {
        get() {
            print("get")
            0
        }
        set(value) {
            print("set")
        }
    }
    func g() {}
}

main() {
    return 0
}
