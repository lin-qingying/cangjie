package sample.advanced

public type IntAlias = Int64

public interface Comparable<T> {
    operator func <(other: T): Bool
}

public interface Named {
    prop name: String {
        get() {
            return "named"
        }
    }
}

public class Gauge <: Named & Comparable<Gauge> {
    private var store: Int64 = 0

    public init(store: Int64) {
        this.store = store
    }

    public mut prop value: Int64 {
        get() {
            return this.store
        }
        set(v) {
            this.store = v
        }
    }

    public override prop name: String {
        get() {
            return "gauge"
        }
    }

    public operator func ==(other: Gauge): Bool {
        return this.store == other.store
    }

    public operator func <(other: Gauge): Bool {
        return this.store < other.store
    }

    public static func zero(): Int64 {
        return 0
    }
}

public class Box<T> where T <: Comparable<T> {
    private var value: T

    public init(value: T) {
        this.value = value
    }

    public func get(): T {
        return this.value
    }
}

public enum Shape {
    | Circle(Float64)
    | Rectangle(Float64, Float64)
}

public func area(shape: Shape): Float64 {
    match (shape) {
        case Circle(r) => r * r
        case Rectangle(w, h) => w * h
    }
}

public func maxOf<T>(a: T, b: T): T where T <: Comparable<T> {
    if (a < b) {
        return b
    }
    return a
}

extend Int64 {
    public func doubled(): Int64 {
        return this * 2
    }
}

public func use(): Float64 {
    let gauge = Gauge(1)
    gauge.value = 2
    let alias: IntAlias = 1
    let doubled = alias.doubled()
    let box = Box<Gauge>(gauge)
    let boxed = box.get()
    let shape: Shape = Circle(1.0)
    let other = Gauge(2)
    let chosen = maxOf<Gauge>(gauge, other)
    return area(shape) + Float64(doubled) + Float64(Gauge.zero()) + Float64(boxed.value) + Float64(chosen.value)
}
