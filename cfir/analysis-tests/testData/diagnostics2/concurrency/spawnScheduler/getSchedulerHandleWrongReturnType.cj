// WITH_STDLIB
package ohos.base

// 白名单声明合法；唯一句柄函数的返回类型不满足 () -> CPointer<Unit>。
// 官方 SpawnExpr.cpp:54-65；TypeManager.cpp:954-965、1032-1046 要求指针类型参数相同。
class MainThreadContext <: ThreadContext {
    public func end(): Unit {}
    public func hasEnded(): Bool {
        false
    }

    public func getSchedulerHandle(): CPointer<Int64> {
        CPointer<Int64>()
    }
}

// CPointer<Int64> 函数本身合法，错误只发生在将上下文用作 scheduler 时。
func legalHandleCall(): Unit {
    let scheduler = MainThreadContext()
    let handle: CPointer<Int64> = scheduler.getSchedulerHandle()
}

func inferredSpawn(): Unit {
    let future = spawn (<!SPAWN_ARG_INVALID!>MainThreadContext()<!>) {}
}

func expectedSpawn(): Unit {
    let scheduler = MainThreadContext()
    let future: Future<Unit> = spawn (<!SPAWN_ARG_INVALID!>scheduler<!>) {}
}
