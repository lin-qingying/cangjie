package mixed

class BareHolder {
    public static let first: Int64 = second
    public static let second: Int64 = 2
}

let globalFirst: Int64 = globalSecond
let globalSecond: Int64 = 3

class FunctionHolder {
    public static let first: Int64 = readSecond()
    public static let second: Int64 = 4
    public static func readSecond(): Int64 {
        return second
    }
}
