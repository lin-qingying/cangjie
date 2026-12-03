// WITH_STDLIB
package ohos.base

// 保留 spawn9 的合法白名单上下文，句柄函数没有声明或签名错误。
class MainThreadContext <: ThreadContext {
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

// 官方 ThrowExpr.cpp:12-36 将合法 throw 表达式赋为 Nothing。
// 官方 SpawnExpr.cpp:49-52 显式拒绝 Nothing，报告类型不匹配并跳过句柄查找。
// 使用 throw 表达式取得 Nothing，不显式书写 Nothing 类型。
func inferredSpawn(): Unit {
    let future = spawn (<!TYPE_MISMATCH!>throw Exception("no scheduler")<!>) {}
}

func expectedSpawn(): Unit {
    let future: Future<Unit> = spawn (<!TYPE_MISMATCH!>throw Exception("no scheduler")<!>) {}
}
