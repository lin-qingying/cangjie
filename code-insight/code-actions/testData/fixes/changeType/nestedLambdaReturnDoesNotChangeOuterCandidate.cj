package sample.changeType

func value(): Int64 {
    let nested: () -> Int64 = { => return 1 }
    let _ = nested
    return false
}
