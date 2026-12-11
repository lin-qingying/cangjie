package ohos.base

class MainThreadContext <: ThreadContext {
    public func end(): Unit {}
    public func hasEnded(): Bool {
        false
    }
    func getSchedulerHandle(): CPointer<Unit> {
        CPointer<Unit>()
    }
}

public interface ScheduledSpawnGraph {
    func submit(seed: Int64): Future<Unit> {
        spawn(MainThreadContext()) {
            println(seed)
        }
    }
}
