package test

// 四种名义声明各保留真实成员；interface 成员的 public 是隐含的。
class AliasPayload {
    public init() {}
    public static func classNumber(): Int64 {
        1
    }
}

interface AliasContract {
    func contractNumber(): Int64 {
        3
    }
}

struct AliasValue <: AliasContract {
    public init() {}
    public func valueNumber(): Int64 {
        2
    }
}

enum AliasChoice {
    | First
    | Second

    public func choiceNumber(): Int64 {
        4
    }
}

// alias 不拥有独立类体，静态成员和枚举构造器仍通过实际目标类型访问。
type PayloadAlias = AliasPayload
type ContractAlias = AliasContract
type ValueAlias = AliasValue
type ChoiceAlias = AliasChoice

func nominalDeclarationsAndAliases(contract: ContractAlias): Int64 {
    PayloadAlias.classNumber() +
        ValueAlias().valueNumber() +
        contract.contractNumber() +
        ChoiceAlias.First.choiceNumber()
}
