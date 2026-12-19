// 官方 cjc 1.1.3 同形 probe 退出 0；证据位于 diagnostics-latency-20261219。
class Holder {
    private var stored: Int64 = 0

    protected mut prop state: Int64 {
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
