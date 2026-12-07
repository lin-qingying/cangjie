package forward07

let immediate: Int64 = ({ => later })()
let later: Int64 = 1

class Holder {
    public static let immediate: Int64 = ({ => Holder.later })()
    public static let later: Int64 = 2
}

let viaArgument: Int64 = ignore({ => last })
let last: Int64 = 3
func ignore(f: () -> Int64): Int64 {
    return 0
}
