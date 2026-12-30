package sample.renameReference

class Box {
    public static var staticValue: Int64 = 42
    public var instanceValue: Int64 = 7
    public static var wrongType: Bool = false
}

func value(): Int64 {
    return Box.noMarker
}
