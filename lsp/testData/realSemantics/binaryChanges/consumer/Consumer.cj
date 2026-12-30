package sample.binaryconsumer

import sample.binarychanges.externalValue
import dependency.value

func use(): Int64 {
    return externalValue() + value()
}
