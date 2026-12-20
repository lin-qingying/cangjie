// MODULE: dependency
// FILE: dependency.cj
package index.dependency

public func indexedLoad(): Int64 { 1 }

// MODULE: main(dependency)
// MAIN_MODULE
// FILE: main.cj
package completion.sections

// 含 main() 的文件触发索引补全：CjMainFunction.symbol 分派必须合法，不能抛 IllegalStateException。
main(): Int64 {
    indexedLoad
}
