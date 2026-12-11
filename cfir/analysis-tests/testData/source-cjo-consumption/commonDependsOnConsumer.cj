// LANGUAGE_VERSION: 1.1.3
// CJMP_MODE: SPECIFIC
// RUN_PIPELINE_TILL: FRONTEND
package source_cjo_common

// harness 以 depends-on 关联 common 源包；同包直接使用其 owner 与默认成员。
public func consumeSourceGraphOwner(owner: CommonSourceGraph): Int64 {
    let numeric: Int64 = owner.numeric(10)
    let ranged: Int64 = owner.walk(20)
    let values: Array<Int64> = [10, 20]
    let indexed: Int64 = owner.arrayUpdate(values, 0, 3)
    return numeric + ranged + indexed
}
