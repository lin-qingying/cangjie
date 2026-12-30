package sample.renameReference

func foo(flag: Bool): Int64 {
    return 0
}

func foo(): Int64 {
    return 0
}

func takeInt(value: Int64): Int64 {
    return value
}

func value(): Int64 {
    return missing(1)
}
