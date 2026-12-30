package sample.renameReference

class Box {
    public var writable: Int64 = 0

    public prop readOnly: Int64 {
        get() {
            return 42
        }
    }
}

func mutate(box: Box): Unit {
    box.missing = 1
}
