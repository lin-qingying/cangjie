package owned_graph_global_initializer_runtime

// 普通全局 let 的初始化表达式只求值一次，结果存入全局绑定。
// 预期标准输出（每行一个值）：
// seed
// 42
// 42
func seed(): Int64 {
    println("seed")
    return 42
}

let global: Int64 = seed()

main() {
    println(global)
    println(global)
}
