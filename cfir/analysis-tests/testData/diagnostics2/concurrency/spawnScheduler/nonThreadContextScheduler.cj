// WITH_STDLIB
package ohos.base

// 合法白名单上下文作为对照，不引入继承白名单限制之外的声明。
class MainThreadContext <: ThreadContext {
    public func end(): Unit {}
    public func hasEnded(): Bool {
        false
    }

    public func getSchedulerHandle(): CPointer<Unit> {
        CPointer<Unit>()
    }
}

// 同名、同签名句柄方法及 end/hasEnded 不能代替 ThreadContext 的名义子类型关系。
class NonThreadContextScheduler {
    public func end(): Unit {}
    public func hasEnded(): Bool {
        false
    }

    public func getSchedulerHandle(): CPointer<Unit> {
        CPointer<Unit>()
    }
}

func legalScheduler(): Unit {
    let future: Future<Unit> = spawn (MainThreadContext()) {}
}

// 官方 SpawnExpr.cpp:49-52 在句柄查找前报告类型不匹配。
func inferredSpawn(): Unit {
    let future = spawn (<!TYPE_MISMATCH!>NonThreadContextScheduler()<!>) {}
}

func expectedSpawn(): Unit {
    let scheduler = NonThreadContextScheduler()
    let future: Future<Unit> = spawn (<!TYPE_MISMATCH!>scheduler<!>) {}
}
