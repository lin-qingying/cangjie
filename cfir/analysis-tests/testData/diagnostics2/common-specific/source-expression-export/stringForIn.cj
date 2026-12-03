package source_string_for_in

public interface StringForIn {
    func countBytes(text: String): Int64 {
        var count: Int64 = 0
        for (byte in text) {
            count += 1
        }
        return count
    }
}
