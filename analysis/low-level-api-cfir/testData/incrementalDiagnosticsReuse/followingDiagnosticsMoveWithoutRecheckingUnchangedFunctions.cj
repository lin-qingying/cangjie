package sample.lowlevel.diagnosticsreuse

public func first(): Int64 {
    1
}

public func second(): Int64 {
    2
}

public func third(): Int64 {
    // 条件必须为 Bool；该已知类型错误锚定条件的完整 token。
    if (1) {}
    return 3
}
