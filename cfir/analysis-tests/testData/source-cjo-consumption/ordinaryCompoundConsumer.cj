package source_compound_assignments_consumer

import source_compound_assignments.*

// 独立普通 consumer：接口与全部 helper 类型由参数传入，按源接口声明顺序实际调用每个默认方法。
public func consumeSourceGraphOwner(
    owner: CompoundAssignments,
    counterSeed: Counter,
    counterDelta: Counter,
    state: CompoundReceiver,
    arrayState: CompoundArray,
    subscriptState: CompoundSubscript
): Unit {
    owner.numericInt(10)
    owner.numericFloat(10.0)
    owner.integerPostfix(10)
    owner.stringVariable("source", "-consumer")
    owner.counterVariable(counterSeed, counterDelta)
    owner.numericFieldReceiver(state, 3)
    owner.counterFieldReceiver(state, counterDelta)
    owner.propertyAssignment(state, 20)
    owner.propertyReceiver(state, 3)
    owner.counterPropertyReceiver(state, counterDelta)
    owner.propertyPostfix(state)
    owner.arrayIndex(arrayState, 3)
    owner.subscriptPostfix(subscriptState)
}
