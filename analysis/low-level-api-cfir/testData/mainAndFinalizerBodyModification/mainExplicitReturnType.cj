package demo

func untouched(): Int64 {
    return 7
}

main(): Int64 {
    let x: Int64 = untouched()
    return x
}
