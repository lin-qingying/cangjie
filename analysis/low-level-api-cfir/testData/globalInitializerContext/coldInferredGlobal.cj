package sample.lowlevel.globalinit

func computeGlobalValue(): Int64 {
    return 42
}

public let globalValue = computeGlobalValue()
