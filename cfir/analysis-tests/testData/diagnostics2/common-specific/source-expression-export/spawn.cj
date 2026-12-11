package ohos.base

interface SpawnGraph {
    func submit(seed: Int64): Future<Unit> {
        let launch: () -> Future<Unit> = { =>
            let plain = spawn {
                var local = seed
                local = local + 1
                return local
            }
            println(plain.get())
            return spawn {
                println(seed)
                println("scheduled")
            }
        }
        return launch()
    }
}
