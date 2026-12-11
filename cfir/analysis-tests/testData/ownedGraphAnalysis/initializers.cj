package owned_graph_initializers

// 普通全局变量的初始化器；不是属性、const 或函数正文。
public let topLevelField: Int64 = 41

public class InitializerOwner {
    public let classField: Int64 = 7
}

// 两个独立局部声明分别借用真实参数和域外全局变量的符号。
public func localInitializers(input: Int64): Int64 {
    let fromParameter: Int64 = input
    let fromField: Int64 = topLevelField
    return fromParameter + fromField
}
