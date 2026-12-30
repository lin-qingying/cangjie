// MODULE: main
// MAIN_MODULE
// MAIN_FILE_NAME: zMain.cj
// FILE: convert.cj
package sample.convert

public func parse(): Int64 { return 1 }

// FILE: zMain.cj
package sample.consumer

private import sample.convert.*

func consume(): Int64 { return parse() }
