package sample.lazyreferences

protected interface MariaBinary<T> {
    static func fromBinary(data: ?Array<Byte>): ?T
    static func nested(value: ??T): ?T
}

extend Bool <: MariaBinary<Bool> {
    public static func fromBinary(data: ?Array<Byte>): ?Bool {
        return None
    }

    public static func nested(value: ??Bool): ?Bool {
        return None
    }
}

func offscreen(): Int64 {
    return 0
}
