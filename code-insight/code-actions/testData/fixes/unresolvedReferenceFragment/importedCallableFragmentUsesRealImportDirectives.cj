// MODULE: dependency
// FILE: dependency.cj
package lib

public func helper(value: Int64): Int64 {
    return value
}

// MODULE: main(dependency)
// MAIN_MODULE
// FILE: main.cj
package sample.renameFragment

func value(): Int64 {
    return missing(1)
}
