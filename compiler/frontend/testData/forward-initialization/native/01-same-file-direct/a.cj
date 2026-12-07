package forward01

let first: Int64 = second + second
let second: Int64 = 1

class Holder {
    public static let first: Int64 = Holder.second
    public static let second: Int64 = 2
}
