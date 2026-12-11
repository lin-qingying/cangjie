

class A {
    public static var a = A.<!GLOBAL_VAR_USED_BEFORE_INITIALIZATION, USED_BEFORE_INITIALIZATION!>b<!>
    public static var b = 1
}
