// 验证单元素诊断查询（触发 RootStructureElement 等外围容器检查）不会强制把同文件内其它顶层声明、
// 类成员或 extend 成员提前推进到 BODY_RESOLVE。
package lazy.diagnostics

func first(): Int64 {
    let x: Int64 = "bad"
    return x
}

func second(): Int64 {
    let y: Int64 = 1
    return y
}

class Box {
    func member(): Int64 {
        return 2
    }
}

extend Box {
    func extMember(): Int64 {
        return 3
    }
}
