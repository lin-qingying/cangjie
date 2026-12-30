package sample.renameReference

class Box {
    public let marker: Int64 = 42
    private let hidden: Int64 = 7
    public let wrongType: Bool = false
}

func value(box: Box): Int64 {
    return box.noMarker
}
