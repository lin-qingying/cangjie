package sample.changeType

class Meter {
    var stored: Int64 = 0

    prop value: Int64 {
        get() {
            return false
        }
        set(next) {
            stored = next
        }
    }
}
