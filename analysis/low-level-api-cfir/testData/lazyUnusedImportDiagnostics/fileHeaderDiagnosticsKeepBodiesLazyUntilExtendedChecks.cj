// MODULE: main
// MAIN_MODULE
// MAIN_FILE_NAME: zMain.cj
// FILE: io.cj
package sample.io

public class ByteBuffer {
    public init() {}
}

// FILE: convert.cj
package sample.convert

public func parse(): Int64 { return 1 }

// FILE: unused.cj
package sample.unused

public func neverCalled(): Int64 { return 2 }

// FILE: zMain.cj
package sample.consumer

private import sample.io.*
private import sample.convert.*
private import sample.unused.*

func top(): Int64 { return parse() }

class Holder {
    func member(): Unit { ByteBuffer() }
}

extend Holder {
    func extendMember(): Int64 { return parse() }
}
