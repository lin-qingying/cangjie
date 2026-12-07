package forward02

let first: Int64 = readSecond()
let second: Int64 = 1
func readSecond(): Int64 {
    return second + second
}
let storedFunction: () -> Int64 = readFourth
let fourth: Int64 = 2
func readFourth(): Int64 {
    return fourth
}
