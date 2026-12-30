package sample.hl

class Box {
    var field: Int64 = 1

    func update(value: Int64): Int64 {
        field = value
        let local = field
        return local + field
    }
}

func call(box: Box): Int64 {
    return box.update(1)
}
