package sample.coverage

/**
 * Doc comment.
 */
public enum Color {
    | Red | Green
}

public struct Point {
    public let x: Int64 = 1
}

public interface Named {
    func name(): String
}

public abstract class Base {
    public var count: Int64 = 0
    public mut prop label: String {
        get() { return "base" }
        set(v) { }
    }
    public open func describe(): String {
        return "base"
    }
}

public class Impl <: Base & Named {
    public override func name(): String {
        return "impl"
    }
    public override func describe(): String {
        return "impl"
    }
}

public type Alias = Base

public func generic<T>(value: T): T {
    return value
}

public func use(): String {
    let color: Color = Red
    let point = Point()
    let base: Base = Impl()
    let named: Named = Impl()
    // line comment
    let label = base.label
    base.label = "changed"
    let number = 42
    let text = "hello"
    let alias: Alias = base
    let result = generic<Int64>(number)
    return named.name() + text + label
}
