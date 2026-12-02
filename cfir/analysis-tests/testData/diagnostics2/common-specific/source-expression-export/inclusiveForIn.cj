package source_inclusive_for_in

public interface InclusiveForIn {
    func sumInclusive(): Int64 {
        var total: Int64 = 0
        for (index in 1..=3) {
            total += index
        }
        return total
    }
}
