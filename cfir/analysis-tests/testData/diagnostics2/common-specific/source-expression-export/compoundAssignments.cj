package source_compound_assignments

// 只重载真实二元加法；Counter += 通过返回同类型的新值完成赋值。
public struct Counter {
    public let value: Int64

    public init(value: Int64) {
        this.value = value
    }

    public operator func +(other: Counter): Counter {
        return Counter(this.value + other.value)
    }
}

// receiver、getter、setter 的计数可观察重复求值；字段和属性分别覆盖两种写入目标。
public class CompoundReceiver {
    public var number: Int64 = 10
    public var field: Counter = Counter(10)
    public var receiverCalls: Int64 = 0
    public var getterCalls: Int64 = 0
    public var setterCalls: Int64 = 0
    private var storedValue: Int64 = 10
    private var storedCounter: Counter = Counter(10)

    public func receiver(): CompoundReceiver {
        receiverCalls = receiverCalls + 1
        return this
    }

    public mut prop value: Int64 {
        get() {
            getterCalls = getterCalls + 1
            return storedValue
        }
        set(value) {
            setterCalls = setterCalls + 1
            storedValue = value
        }
    }

    public mut prop counter: Counter {
        get() {
            getterCalls = getterCalls + 1
            return storedCounter
        }
        set(value) {
            setterCalls = setterCalls + 1
            storedCounter = value
        }
    }
}

// Array 的 receiver 和 index 都是有副作用的真实调用。
public class CompoundArray {
    public let values: Array<Int64> = [10, 20]
    public var receiverCalls: Int64 = 0
    public var indexCalls: Int64 = 0

    public func receiver(): Array<Int64> {
        receiverCalls = receiverCalls + 1
        return values
    }

    public func index(): Int64 {
        indexCalls = indexCalls + 1
        return 0
    }
}

// 自定义下标的 setter 使用官方 value! 命名参数，++ 的整数值来自 getter。
public class CompoundSubscript {
    public var receiverCalls: Int64 = 0
    public var indexCalls: Int64 = 0
    public var getterCalls: Int64 = 0
    public var setterCalls: Int64 = 0
    private let values: Array<Int64> = [10, 20]

    public func receiver(): CompoundSubscript {
        receiverCalls = receiverCalls + 1
        return this
    }

    public func index(): Int64 {
        indexCalls = indexCalls + 1
        return 0
    }

    public operator func [](index: Int64): Int64 {
        getterCalls = getterCalls + 1
        return values[index]
    }

    public operator func [](index: Int64, value!: Int64): Unit {
        setterCalls = setterCalls + 1
        values[index] = value
    }
}

// 普通接口的有正文成员提供原生 DEFAULT 实现；唯一 SOURCE owner，成员默认 public。
public interface CompoundAssignments {
    func numericInt(seed: Int64): Int64 {
        var value: Int64 = seed
        value += 2
        value -= 1
        value *= 3
        value /= 2
        value %= 5
        return value
    }

    func numericFloat(seed: Float64): Float64 {
        var value: Float64 = seed
        value += 2.0
        value -= 1.0
        value *= 3.0
        value /= 2.0
        return value
    }

    // 合法 postfix 的类型为 Unit；不把 ++/-- 当作整数返回值使用。
    func integerPostfix(seed: Int64): Int64 {
        var value: Int64 = seed
        value++
        value--
        return value
    }

    func stringVariable(seed: String, suffix: String): String {
        var value: String = seed
        value += suffix
        return value
    }

    func counterVariable(seed: Counter, delta: Counter): Counter {
        var value: Counter = seed
        value += delta
        return value
    }

    func numericFieldReceiver(state: CompoundReceiver, delta: Int64): Unit {
        state.receiver().number += delta
    }

    func counterFieldReceiver(state: CompoundReceiver, delta: Counter): Unit {
        state.receiver().field += delta
    }

    // 普通属性赋值只调用 setter，不读取 getter。
    func propertyAssignment(state: CompoundReceiver, delta: Int64): Unit {
        state.receiver().value = delta
    }

    func propertyReceiver(state: CompoundReceiver, delta: Int64): Unit {
        state.receiver().value += delta
    }

    // 非数值属性先走 operator +，再把 mapped 关系迁移到 getter/setter 的 receiver。
    func counterPropertyReceiver(state: CompoundReceiver, delta: Counter): Unit {
        state.receiver().counter += delta
    }

    func propertyPostfix(state: CompoundReceiver): Unit {
        state.receiver().value++
    }

    func arrayIndex(state: CompoundArray, delta: Int64): Unit {
        state.receiver()[state.index()] += delta
    }

    func subscriptPostfix(state: CompoundSubscript): Unit {
        state.receiver()[state.index()]++
    }
}
