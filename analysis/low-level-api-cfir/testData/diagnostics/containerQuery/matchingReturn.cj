package test

interface Required {
    func value(): Int64
}

class ExtendedHolder<T> {}

extend<T> ExtendedHolder<T> <: Required where T <: MissingBound {
    public func value(): Int64 {
        return 1
    }
}
