// NO_SUB_PKG
// MODULE: main
// MAIN_MODULE
// MAIN_FILE_NAME: zMain.cj
// FILE: convert.cj
package sample.convert

public func parse(): Int64 { return 1 }

// FILE: aImports.cj
package sample.consumer

internal import sample.convert.*

// FILE: zMain.cj
package sample.consumer

func consume(): Int64 { return parse() }
