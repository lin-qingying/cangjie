// This 返回类型绑定声明所在类，并保留该类的类型参数。
class Box<T> {
    func self(): This {
        return this
    }
}
