package sameclass

class Holder {
    public static let directFirst: Int64 = directSecond
    public static let functionFirst: Int64 = readFunctionSecond()
    public static let directSecond: Int64 = 2
    public static let functionSecond: Int64 = 4
    public static func readFunctionSecond(): Int64 {
        return functionSecond
    }
}
