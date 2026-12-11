package test

// 真实类作为正向对照：类体与成员仍须进入正常的类上下文。
class Payload {
    public init() {}

    public func number(): Int64 {
        1
    }
}

// alias 只有自身形参和 RHS，不因 RHS 的种类而拥有类体或成员容器。
type Handler = (Int64) -> Unit
type TupleAlias = (Int64, Bool)
type PrimitiveAlias = Int64
type NominalAlias = Payload
type GenericTupleAlias<T> = (T, T)
type GenericHandler<T> = (T) -> Unit

// 实际函数体使用函数别名，整文件递归 BODY 不能为 Handler 构造类 qualifier scope。
func invokeHandler(handler: Handler): Unit {
    handler(1)
}
