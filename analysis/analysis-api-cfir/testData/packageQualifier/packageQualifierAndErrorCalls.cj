// WITH_STDLIB
// FILE: main.cj
package demo.pkg

import std.core
import std.core as c

public class Foo {}

internal open class Holder<T> {}

func probe(): Unit {
    core.println("hello")
    let values = core.ArrayList<Int64>()
    values.add(1)
    println(values.size)
    let aliasValues = c.ArrayList<Int64>()
    let f = Foo()
    f.missing()
    std.core.println("bare")
    std.core.nonExistent()
}
