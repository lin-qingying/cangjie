package completion.sections

func countOnes(x: Int64): Int64 {
    return x
}

open class Holder<T> {
    public let value: T

    public init(seed: T) {
        value = seed
    }
}

class Meter <: Holder<Int64> {
    public init(seed: Int64) {
        super(seed)
    }

    public prop count: Int64 {
        get() {
            return this.value
        }
    }

    public func read(): Int64 {
        return completionTarget
    }
}
