// WITH_STDLIB
package ohos.base

// end/hasEnded 满足 ThreadContext 接口；getSchedulerHandle 并非接口必需成员。
// 官方 SpawnExpr.cpp:60-65 对零个句柄查找结果报告 sema_spawn_arg_invalid。
class MainThreadContext <: ThreadContext {
    public func end(): Unit {}
    public func hasEnded(): Bool {
        false
    }
}

func inferredSpawn(): Unit {
    let future = spawn (<!SPAWN_ARG_INVALID!>MainThreadContext()<!>) {}
}

func expectedSpawn(): Unit {
    let scheduler = MainThreadContext()
    let future: Future<Unit> = spawn (<!SPAWN_ARG_INVALID!>scheduler<!>) {}
}
