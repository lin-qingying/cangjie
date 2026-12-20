// MODULE: main
// MAIN_MODULE
// MAIN_FILE_NAME: main.cj
// FILE: main.cj
package sample.lowlevel.extenddiscovery

public class Receiver {}

public interface VisibleMarker {}

// FILE: extensions.cj
package sample.lowlevel.extenddiscovery

extend Receiver <: VisibleMarker {}

// FILE: helper.cj
package sample.lowlevel.extenddiscovery

public func helper(): Int64 {
    7
}
