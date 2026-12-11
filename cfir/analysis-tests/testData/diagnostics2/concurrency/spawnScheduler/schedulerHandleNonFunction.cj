// WITH_STDLIB
package ohos.base

// 官方 SpawnExpr.cpp:62-65 要求 ASTKind::FUNC_DECL，函数类型的字段也不能充当句柄方法。
// 字段类型恰好为 () -> CPointer<Unit>，单独覆盖声明种类检查。
class MainThreadContext <: ThreadContext {
    public func end(): Unit {}
    public func hasEnded(): Bool {
        false
    }

    public let getSchedulerHandle: () -> CPointer<Unit> = { => CPointer<Unit>() }
}

// 函数类型字段可以正常读取、调用；它仍然不是函数声明。
func legalHandleValueCall(): Unit {
    let scheduler = MainThreadContext()
    let handleFunction: () -> CPointer<Unit> = scheduler.getSchedulerHandle
    let handle: CPointer<Unit> = handleFunction()
}

func inferredSpawn(): Unit {
    let future = spawn (<!SPAWN_ARG_INVALID!>MainThreadContext()<!>) {}
}

func expectedSpawn(): Unit {
    let scheduler = MainThreadContext()
    let future: Future<Unit> = spawn (<!SPAWN_ARG_INVALID!>scheduler<!>) {}
}
