package forward08

let stored: () -> Int64 = { => later }
var assigned: () -> Int64 = { => 0 }
let writeOnly: Int64 = writeLater()
let storeOnly: Int64 = storeLater()
var later: Int64 = 1

func writeLater(): Int64 {
    later = 2
    Holder.later = 3
    return 0
}
func storeLater(): Int64 {
    assigned = { => later }
    return 0
}

class Holder {
    public static let stored: () -> Int64 = { => Holder.later }
    public static var later: Int64 = 2
}
