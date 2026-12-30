package demo

class Resource {
    ~init() {
        let local: Int64 = untouched()
        let _ = local
        let _ = missingInFinalizer
    }
}

func untouched(): Int64 {
    return 9
}
