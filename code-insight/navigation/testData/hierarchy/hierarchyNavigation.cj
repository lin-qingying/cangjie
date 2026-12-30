package navtest

public interface Greeter {
    func greet(name: String): String
    prop label: String
    static func kind(): String
}

public open class BaseGreeter <: Greeter {
    public open func greet(name: String): String {
        return "base:" + name
    }

    public open func greet(count: Int64): String {
        return "count"
    }

    public open prop label: String {
        get() { "base" }
    }

    public redef static func kind(): String {
        return "BaseGreeter"
    }
}

public type BaseAlias = BaseGreeter

public open class MidGreeter <: BaseAlias {
}

public class LeafGreeter <: MidGreeter {
    public override func greet(name: String): String {
        return "leaf:" + name
    }

    public override prop label: String {
        get() { "leaf" }
    }

    public redef static func kind(): String {
        return "LeafGreeter"
    }
}

public open class ExternalHost {
    public func own(): Unit {}
}

extend ExternalHost <: Greeter {
    public func greet(name: String): String {
        return "ext:" + name
    }

    public prop label: String {
        get() { "ext" }
    }

    public static func kind(): String {
        return "ExternalHost"
    }
}

public class SubExternalHost <: ExternalHost {
}
