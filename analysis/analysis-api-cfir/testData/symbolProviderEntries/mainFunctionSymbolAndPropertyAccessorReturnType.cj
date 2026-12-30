package sample.symbol.provider

class Meter {
    public prop count: Int64 {
        get() {
            return missingCall()
        }
    }
}

main(): Int64 {
    return 0
}
