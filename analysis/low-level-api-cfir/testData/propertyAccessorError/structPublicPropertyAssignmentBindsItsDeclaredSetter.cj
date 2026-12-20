// 官方 cjc 1.1.3 同形 probe 退出 0；var receiver 保留真实可变值语义。
struct Holder {
    private var stored: Int64 = 0

    public mut prop state: Int64 {
        get() {
            stored
        }
        set(value) {
            stored = value
        }
    }
}

func assignOutside(): Unit {
    var holder = Holder()
    holder.state = 1
}
