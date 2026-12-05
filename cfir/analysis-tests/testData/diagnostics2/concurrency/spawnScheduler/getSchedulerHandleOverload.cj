// WITH_STDLIB
package ohos.base

// 官方 TypeCheckClassLike.cpp:82-103 允许非 open 的 ohos.base.MainThreadContext 实现接口。
// 官方 TypeCheckExpr/SpawnExpr.cpp:60-65 要求同名查找结果恰好一个，不按零参调用筛选重载。
class MainThreadContext <: ThreadContext {
    public func end(): Unit {}
    public func hasEnded(): Bool {
        false
    }

    public func getSchedulerHandle(): CPointer<Unit> {
        CPointer<Unit>()
    }

    public func getSchedulerHandle(index: Int64): CPointer<Unit> {
        CPointer<Unit>()
    }
}

// 两个函数按参数个数构成合法重载，直接调用均不应产生诊断。
func legalHandleCalls(): Unit {
    let scheduler = MainThreadContext()
    let zeroArgumentHandle: CPointer<Unit> = scheduler.getSchedulerHandle()
    let oneArgumentHandle: CPointer<Unit> = scheduler.getSchedulerHandle(1)
}

// 无目标类型：SynSpawnExpr 同样必须拒绝多候选句柄。
func inferredSpawn(): Unit {
    let future = spawn (<!SPAWN_ARG_INVALID!>MainThreadContext()<!>) {}
}

// 显式 Future<Unit>：ChkSpawnExpr 不能因存在合法零参函数而接受 scheduler。
func expectedSpawn(): Unit {
    let scheduler = MainThreadContext()
    let future: Future<Unit> = spawn (<!SPAWN_ARG_INVALID!>scheduler<!>) {}
}
