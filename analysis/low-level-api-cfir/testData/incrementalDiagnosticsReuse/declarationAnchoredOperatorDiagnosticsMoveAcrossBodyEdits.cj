package sample.lowlevel.operatorrangereuse

public func first(): Int64 {
    1
}

// 已核证形态来自 diagnostics2/operator/subscriptAssignNoPositional.cj。
class MissingIndex {
    operator func [](value!: Int64): Unit {}
}

// 已核证形态来自 diagnostics2/operator/subscriptAssignReturnType.cj。
class WrongReturn {
    operator func [](index: Int64, value!: Int64): Int64 {
        0
    }
}

// 官方 cjc 1.0.5 已核证的 immutable extend 形态，复用原 operator 名称范围合同。
extend Int64 {
    operator func [](index: Int64, value!: Int64): Unit {}
}
