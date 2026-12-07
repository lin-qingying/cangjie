package test

private class ExtendedHolder<T> {
    let first: Int64 = second
    let second: Int64 = 1

    func classQuery(): Int64 {
        return missingClass
    }

    func classValid(): Int64 {
        return second
    }
}

extend<T> ExtendedHolder<T> where T <: MissingExtendBound {
    func extendQuery(): Int64 {
        return missingExtend
    }

    func extendValid(): Int64 {
        return 2
    }
}

func unrelated(): Int64 {
    return missingElsewhere
}
