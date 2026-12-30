package sample.findusages.patterns

enum Box {
    | Wrap(Int64)
    | Empty
}

func useMatch(input: Any, box: Box): Int64 {
    let <caret_localBinding>localVal = 1
    let fromMatch = match (input) {
        case <caret_typedBinding>typedVal: Int64 => typedVal + typedVal
        case <caret_bareBinding>bareVal => 0
    }
    let fromEnum = match (box) {
        case Wrap(<caret_enumPayload>payload) => payload + payload
        case Empty => 0
    }
    return localVal + fromMatch + fromEnum
}

func useLoopsAndLet(items: Array<Int64>, box: Box): Int64 {
    var acc = 0
    for (<caret_forBinding>item in items where item > 0) {
        acc = acc + item
    }
    if (let Wrap(<caret_ifLetBinding>ifVal) <- box && ifVal > 0) {
        acc = acc + ifVal
    }
    while (let Wrap(<caret_whileLetBinding>whileVal) <- box) {
        acc = acc + whileVal
        break
    }
    return acc
}
