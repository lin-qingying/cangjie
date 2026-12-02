package ohos.base

class SpawnThreadContext <: ThreadContext {
    public func end(): Unit {}
    public func hasEnded(): Bool {
        false
    }
    func getSchedulerHandle(): CPointer<Unit> {
        CPointer<Unit>()
    }
}

interface SpawnGraph {
    func submit(seed: Int64): Future<Unit> {
        let launch: () -> Future<Unit> = { =>
            let plain = spawn {
                var local = seed
                local = local + 1
                return local
            }
            println(plain.get())
            return spawn (SpawnThreadContext()) {
                println(seed)
                println("scheduled")
            }
        }
        return launch()
    }
}
