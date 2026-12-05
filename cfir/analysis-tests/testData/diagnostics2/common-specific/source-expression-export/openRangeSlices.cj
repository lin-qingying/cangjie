package source_open_range_slices

public interface OpenRangeSlices {
    func fromStart(values: Array<Int64>): Array<Int64> {
        values[2..]
    }

    func toEnd(values: Array<Int64>): Array<Int64> {
        values[..4]
    }
}
