// 静态成员函数不能以 This 作为返回类型。
class Box<T> {
    static func self(): This {
        throw Exception()
    }
}
