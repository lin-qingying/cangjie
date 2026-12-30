// 验证 `?T` / `??T` / `?Array<Byte>` 语法糖引用解析到内层类型，且 `std.core.Option` 的 Find Usages 可命中 `?T`；
// 同时验证真实 CJO 反编译属性（如 `Array.size`）能稳定创建并恢复 pointer。
package sample.references

public interface BinaryCodec<T> {
    static func fromBinary(data: ?Array<Byte>): ?T
    static func nested(value: ??T): ?T
}

func useExplicit(opt: Option<Int64>): ?Int64 {
    return opt
}
