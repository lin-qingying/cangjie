interface Bound {}

// 类头约束仍引用外层类型，类体参数类型则被同名成员函数遮蔽。
class Box<T> where T <: Bound {
    func Bound(): Unit {}

    func consume(value: Bound): Unit {}
}

// 解析下一个类时，前一个类的成员作用域不能泄漏。
class Plain<T> where T <: Bound {
    func identity(value: T): T {
        return value
    }
}
