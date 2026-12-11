package test

func query(): Int64 {
    let value: Int64 = missingLocal
    return value
}

func unrelated(): Int64 {
    return missingElsewhere
}
