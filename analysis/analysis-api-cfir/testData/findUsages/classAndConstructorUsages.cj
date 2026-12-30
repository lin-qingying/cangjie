// FILE: model.cj
package demo

public open class Holder<T> {
    public init(value: T) {}
}

public class Meter <: Holder<Int64> {
    public init(seed: Int64) {
        super(seed)
    }

    public init() {
        this(0)
    }
}

// FILE: main.cj
package demo

import demo.Meter as Counter

func useMeter(): Int64 {
    let direct: Meter = Meter(42)
    let defaulted = Meter()
    let aliased = Counter(7)
    return 0
}
