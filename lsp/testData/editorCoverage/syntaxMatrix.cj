package sample.syntax

public enum Color {
    | Red | Green
}

public struct Point {
    public let x: Int64 = 1
    public var y: Int64 = 2
}

public interface Shape {
    func area(): Int64
}

public class Square <: Shape {
    public var side: Int64 = 2

    public override func area(): Int64 {
        return side * side
    }
}

extend Point {
    public func sum(): Int64 {
        return x + y
    }
}

public type PointAlias = Point

public func generic<T>(value: T): T {
    return value
}

public func matchColor(c: Color): Int64 {
    match (c) {
        case Red => 1
        case Green => 2
    }
}

public func use(): Int64 {
    let p = Point()
    let alias: PointAlias = p
    let total = generic<Int64>(alias.sum())
    return matchColor(Color.Red) + total
}
