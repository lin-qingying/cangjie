class Holder {
    private var stored: Int64 = 0

    private mut prop state: Int64 {
        get() {
            stored
        }
        set(value) {
            stored = value
        }
    }
}

func assignOutside(holder: Holder): Unit {
    holder.state = 1
}
