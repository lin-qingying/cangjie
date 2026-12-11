package source_cjo_common

// 唯一 common owner；有正文的 common 成员提供真实默认实现，不需要 helper 声明。
public common interface CommonSourceGraph {
    common func numeric(seed: Int64): Int64 {
        var value: Int64 = seed
        value += 2
        value -= 1
        value *= 3
        value /= 2
        value %= 5
        // postfix 表达式的类型是 Unit，返回值单独读取更新后的局部。
        value++
        value--
        return value
    }

    common func walk(seed: Int64): Int64 {
        var total: Int64 = seed
        // index 是不可反驳的绑定模式；固定区间实际经过 continue 与 break。
        for (index in 1..6) {
            if (index == 2) {
                continue
            }
            if (index == 5) {
                break
            }
            total += index
        }
        return total
    }

    common func arrayUpdate(values: Array<Int64>, index: Int64, delta: Int64): Int64 {
        let previous: Int64 = values[index]
        values[index] = previous + delta
        values[index] += 1
        values[index]++
        return values[index]
    }
}
