// MODULE: main
// MAIN_MODULE
// MAIN_FILE_NAME: zMain.cj
// FILE: zMain.cj
package sample.lowlevel.relatedreuse

public func duplicate(): Int64 {
    1
}

// FILE: aPeers.cj
package sample.lowlevel.relatedreuse

public func beforePeer(): Int64 {
    2
}

public func duplicate(): Int64 {
    3
}
