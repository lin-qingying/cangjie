package source_descending_range_for_in

public interface DescendingRangeForIn {
    func sumDescending(): Int64 {
        var total: Int64 = 0
        for (index in 3..0 : -1) {
            total += index
        }
        return total
    }
}
