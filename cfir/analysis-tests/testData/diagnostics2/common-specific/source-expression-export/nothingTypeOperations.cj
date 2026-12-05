package source_nothing_type_operations

public open class RuntimeCheckBase {}

public interface NothingTypeOperations {
    func checkIsNothing(value: RuntimeCheckBase): Bool {
        value is Nothing
    }

    func checkAsNothing(value: RuntimeCheckBase): Option<Nothing> {
        value as Nothing
    }
}
