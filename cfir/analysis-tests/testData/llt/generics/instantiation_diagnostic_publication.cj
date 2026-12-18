// 同一实例化保留所有成员碰撞，但只发布一个主诊断；独立触发点分别报告。
// foo 写在 bar 前面，主诊断仍按成员名称顺序选择 bar。
class G<T> {
    func foo(value: T): Unit {}
    func foo(value: Int64): Unit {}
    func bar(value: T): Unit {}
    func bar(value: Int64): Unit {}
}

class H<T, U> {
    func foo(value: T): Unit {}
    func foo(value: U): Unit {}
    func foo(value: Int64): Unit {}
}

main(): Int64 {
    let first = <!GENERIC_INSTANTIATION_CAUSES_AMBIGUOUS_FUNCTIONS!>G<Int64><!>()
    let second = <!GENERIC_INSTANTIATION_CAUSES_AMBIGUOUS_FUNCTIONS!>G<Int64><!>()
    let multiplePairs = <!GENERIC_INSTANTIATION_CAUSES_AMBIGUOUS_FUNCTIONS!>H<Int64, Int64><!>()
    let distinctNames = G<String>()
    let distinctPairs = H<String, Rune>()
    return 0
}
