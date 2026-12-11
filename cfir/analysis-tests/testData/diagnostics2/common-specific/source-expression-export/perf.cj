// LANGUAGE: +EffectHandlers
// Test-only stdx.effect declarations keep this structural fixture independent of an installed Cangjie SDK.

package stdx.effect

public interface Command<T> {}

public class HandlerFrame {
    public static func perf<C, R>(command: C): R {
        return perf<C, R>(command)
    }
}

public interface EffectPerform {
    func run(command: Command<Int64>): Int64 {
        perform command
    }
}
