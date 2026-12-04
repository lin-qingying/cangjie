package owned_graph_literal_initializers

// 没有目标类型的初始化器应将整数字面量和浮点字面量确定为 Int64、Float64。
public let integer = 1
public let floating = 1.5
public let mixed = (1, 1.5)

public class LiteralOwner {
    public let memberInteger = 1
    public let memberFloating = 1.5
    public let memberMixed = (1, 1.5)
}

public func localInitializers() {
    let localInteger = 1
    let localFloating = 1.5
    let localNested = ((1, 1.5), (1, (1.5, 1)))
    return (localInteger, localFloating, localNested)
}

// 返回类型省略时，返回表达式中的字面量也必须得到完整的实际类型。
public func integerReturn() {
    return 1
}

public func floatingReturn() {
    return 1.5
}

public func tupleReturn() {
    return (1, (1.5, 1))
}

public func acceptNarrow(pair: (Int8, Float32)): Unit {}

// 实参中的元组元素等待形参目标类型，不能提前固定为 Int64、Float64。
public func callNarrow(): Unit {
    acceptNarrow((1, 1.5))
}
