// TEST_SDK_SUITE: macro-lsp
// TEST_TAGS: sdkRequired
// TEST_SDK_COMPONENTS: cjc stdlib macro-server macro-runtime



public interface PermissionValue {
    operator func &(rhs: PermissionValue): PermissionValue
    operator func |(rhs: PermissionValue): PermissionValue
}

public class PermissionAnd <: PermissionValue {
    public const init(lhs_: PermissionValue, rhs_: PermissionValue) {
        lhs = lhs_
        rhs = rhs_
    }
    public operator const override func &(rhs: PermissionValue): PermissionValue {
        return PermissionAnd(this, rhs)
    }
    public operator const override func |(rhs: PermissionValue): PermissionValue {
        return PermissionOr(this, rhs)
    }

    public let lhs: PermissionValue
    public let rhs: PermissionValue
}

public class PermissionOr <: PermissionValue {
    public const init(lhs_: PermissionValue, rhs_: PermissionValue) {
        lhs = lhs_
        rhs = rhs_
    }
    public operator const override func &(rhs: PermissionValue): PermissionValue {
        return PermissionAnd(this, rhs)
    }
    public operator const override func |(rhs: PermissionValue): PermissionValue {
        return PermissionOr(this, rhs)
    }
    public let lhs: PermissionValue
    public let rhs: PermissionValue
}

extend String <: PermissionValue {
    public operator const func &(rhs: PermissionValue): PermissionValue {
        return PermissionAnd(this, rhs)
    }
    public operator const func |(rhs: PermissionValue): PermissionValue {
        return PermissionOr(this, rhs)
    }
}

@Annotation
public class APILevel {
    // since
    public let level: UInt8
    public let permission: ?PermissionValue
    public const init(level_val: UInt8, permission!: ?PermissionValue = None) {
        this.level = level_val
        this.permission = permission
    }
}

class C {
    @APILevel[10, permission: "hah" | "world"]
    func foo() {
        1
    }
}

main() {
}
