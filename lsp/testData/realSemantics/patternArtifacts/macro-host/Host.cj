package sample.patternmacro

import patternmacros.EmitGlobals
import patternmacros.Keep

let hostAnchor: Int64 = 40

@EmitGlobals
public func carrier(): Unit {}

public func readCount(): Int64 {
    return generatedCount
}

public func readLabel(): String {
    return generatedLabel
}

public func readFlag(): Bool {
    return generatedFlag
}

@Keep
public enum VisibilityChoice {
    | Ready
}

public func readChoice(): VisibilityChoice {
    return VisibilityChoice.Ready
}

protected enum ColumnFlag {
    | Unsigned
}

protected class ColumnDefinition {
    public func hasFlag(flag: ColumnFlag): Bool {
        match (flag) {
            case Unsigned => true
        }
    }
}

protected func ordinaryHasUnsigned(definition: ColumnDefinition): Bool {
    return definition.hasFlag(Unsigned)
}
