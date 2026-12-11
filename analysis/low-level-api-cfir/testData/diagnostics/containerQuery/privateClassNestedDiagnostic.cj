package test

private class Holder<T> where T <: MissingBound {
    let first: Int64 = second
    let second: Int64 = 1

    func query(): Int64 {
        return missingNested
    }

    func valid(): Int64 {
        return second
    }
}

func unrelated(): Int64 {
    return missingElsewhere
}
