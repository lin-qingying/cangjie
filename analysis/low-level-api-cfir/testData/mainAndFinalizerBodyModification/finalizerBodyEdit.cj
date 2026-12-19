package demo

class Resource {
    var count: Int64 = 0

    ~init() {
        let local = 1
        let _ = local
    }
}

func untouched(): Int64 {
    return 9
}
