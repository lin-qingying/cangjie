package sample.lowlevel.nomatchrangereuse

public func first(): Int64 {
    1
}

class A {}

// 同包 private extend 成员外部访问错误，复用 llt/Extend/extend_access_control1.cj 的既有语义。
extend A {
    private func test() {}

    func foo() {
        test()
        0
    }
}

public func following(): Int64 {
    let a: A = A()
    a.test()
    return 0
}
