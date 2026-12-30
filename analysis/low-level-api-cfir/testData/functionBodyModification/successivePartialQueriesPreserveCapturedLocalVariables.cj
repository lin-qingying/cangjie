package lowlevel.functionbodymodification

func compute(): Int64 {
    var result: Int64 = 1
    let delta: Int64 = 2
    func update(): Unit { result = result + delta }
    update()
    return result
}
