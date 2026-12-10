

var a = B.<!GLOBAL_VAR_USED_BEFORE_INITIALIZATION!>a<!>
var b = A.<!GLOBAL_VAR_USED_BEFORE_INITIALIZATION!>b<!>
var d = 1

class B {
    public static var a: Int64 = A.<!GLOBAL_VAR_USED_BEFORE_INITIALIZATION!>b<!>
    public static var c = d
}

class A {
    public static var b: Int64 = B.a
}
