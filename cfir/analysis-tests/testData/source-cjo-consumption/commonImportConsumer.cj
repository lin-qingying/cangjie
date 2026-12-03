package source_cjo_common_consumer

import source_cjo_common.*

// 跨包普通 import 消费 common 源包的默认成员，三个结果都进入最终返回值。
public func consumeSourceGraphOwner(owner: CommonSourceGraph): Int64 {
    let numeric: Int64 = owner.numeric(10)
    let ranged: Int64 = owner.walk(20)
    let values: Array<Int64> = [10, 20]
    let indexed: Int64 = owner.arrayUpdate(values, 0, 3)
    return numeric + ranged + indexed
}
