package org.cangnova.cangjie.cfir.diagnostic

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction
import org.cangnova.cangjie.cfir.declarations.CfirValueParameter
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirLiteralExpression
import org.cangnova.cangjie.cfir.semantics.ResolutionDiagnostic
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeDiagnostic
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.DiagnosticSourceOwner
import org.cangnova.cangjie.cfir.types.DiagnosticSourceSlot
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.resolve.calls.tower.CandidateApplicability
import org.cangnova.cangjie.source.AbstractCjSourceElement

/**
 * 成员 scope 因声明父类型错误而无法证明 lookup 完整。
 *
 * 该诊断不属于任何 callable 候选，只通过 candidate collector 转发到最终空候选规约。
 * resolver 根据声明与访问的文件及源码顺序决定它是否支配派生的成员缺失诊断。
 */
data class MemberLookupBlockedByDeclaredSupertype(
    val ownerSymbol: CfirClassLikeSymbol<*>,
    val rootDiagnostic: ConeDiagnostic,
) : ResolutionDiagnostic(CandidateApplicability.HIDDEN)

/** 实际作用域存在未完成的宏语义依赖；不制造候选，最终空查找保留这个明确原因。 */
data class MacroLookupIncomplete(
    val diagnostic: ConeDiagnostic,
) : ResolutionDiagnostic(CandidateApplicability.HIDDEN)

/**
 * 官方 CheckWithCache 按当前候选的目标整数类型检查字面量范围。
 * 范围失败会淘汰该候选，但其根诊断是数值越界，不能改成参数类型不匹配。
 */
class LiteralNumericOverflow(
    val literal: CfirLiteralExpression,
    val literalText: String,
    val targetType: ConePrimitiveType,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE)

/**
 * 调用实参类型与形参期望类型不匹配。
 *
 * @property expectedType 形参或上下文期望类型。
 * @property actualType 实参实际类型。
 * @property argument 触发错误的实参表达式。
 * @property isMismatchDueToNullability 不匹配是否仅由可空性差异导致。
 * @property anonymousFunctionIfReturnExpression 当实参检查复用于 lambda 返回检查时，保存所属匿名函数。
 * @property systemHadContradiction 类型约束系统是否已经存在矛盾。
 * @property isInoutArgument 实参是否由结构化 `inout` 包装节点承载。
 */
class ArgumentTypeMismatch(
    /**
     * 形参或上下文期望类型。
     */
    val expectedType: ConeCangJieType,
    /**
     * 实参实际类型。
     */
    val actualType: ConeCangJieType,
    /**
     * 触发错误的实参表达式。
     */
    val argument: CfirExpression,
    /**
     * 不匹配是否仅由可空性差异导致。
     */
    val isMismatchDueToNullability: Boolean,
    // 用于 lambda 返回语句的类型不匹配报告（对齐 K2 anonymousFunctionIfReturnExpression）
    /**
     * 当实参检查复用于 lambda 返回检查时，保存所属匿名函数。
     */
    val anonymousFunctionIfReturnExpression: CfirFunction? = null,
    /**
     * 类型约束系统是否已经存在矛盾。
     */
    val systemHadContradiction: Boolean = false,
    /**
     * 当前类型不匹配是否发生在 `inout` 实参上。
     *
     * 该事实由解析阶段从 CFIR 包装节点传入；诊断映射层不能通过源码文本或
     * source range 猜测，因为同一表达式可能同时出现在普通调用和 CFunc 调用中。
     */
    val isInoutArgument: Boolean = false,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE)

/**
 * 官方 CFFICheck::CheckCallCompatible 的专用规则：带 `@C` 的 struct
 * 不能在调用实参位置隐式装箱为其他目标类型。
 *
 * 该诊断必须在普通 ArgumentTypeMismatch 之前保留，否则候选规约会把
 * 官方的 `sema_cstruct_cannot_autobox` 降级成泛化的类型不匹配。
 */
class CStructCannotAutobox(
    /** 触发隐式装箱的实参表达式。 */
    val argument: CfirExpression,
    /** 官方诊断消息中展示的目标参数类型。 */
    val expectedType: ConeCangJieType,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE)

/** Native sema_unit_cannot_as_cfunc_arg：C声明调用的直接Unit实参禁令，不改变全局CType关系。 */
class UnitCannotBeCFunctionArgument(val argument: CfirExpression) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE)

/**
 * Lambda 参数列表个数与目标函数类型参数个数不匹配。
 *
 * 该诊断对应官方 `sema_param_miss_match`，用于把 lambda 头部形状错误
 * 与普通调用实参数量错误分层，避免后续省略参数注解诊断覆盖主错误。
 *
 * @property anonymousFunction 出错的 lambda 声明。
 * @property expectedCount 目标函数类型期望的参数个数。
 * @property actualCount lambda 参数列表实际提供的参数个数。
 */
class LambdaParameterCountMismatch(
    /**
     * 出错的 lambda 声明。
     */
    val anonymousFunction: CfirAnonymousFunction,
    /**
     * 目标函数类型期望的参数个数。
     */
    val expectedCount: Int,
    /**
     * lambda 参数列表实际提供的参数个数。
     */
    val actualCount: Int,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE_ARGUMENTS_MAPPING_ERROR)

/**
 * Lambda 显式参数类型与目标函数类型参数不兼容。
 *
 * 当同一 lambda 仍含省略类型参数时，官方会释放被抑制的参数级类型不匹配，
 * 而不是额外报告整个 lambda 表达式不匹配。
 *
 * @property anonymousFunction 出错的 lambda 声明。
 * @property parameter 不兼容的 lambda 参数。
 * @property expectedType 目标函数类型中的参数类型。
 * @property actualType 源码显式写出的 lambda 参数类型。
 */
class LambdaParameterTypeMismatch(
    /**
     * 出错的 lambda 声明。
     */
    val anonymousFunction: CfirAnonymousFunction,
    /**
     * 不兼容的 lambda 参数。
     */
    val parameter: CfirValueParameter,
    /**
     * 目标函数类型中的参数类型。
     */
    val expectedType: ConeCangJieType,
    /**
     * 源码显式写出的 lambda 参数类型。
     */
    val actualType: ConeCangJieType,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE)

/**
 * 官方 Cangjie `TypeCheckCall::GetArgTyPossibilities` 在调用实参是重载函数引用、
 * 且外层调用只能从实参类型反推泛型时，把错误归属到外层调用本身。
 *
 * @property callSite 需要承载错误的外层调用节点。
 * @property argument 触发歧义的实参表达式。
 */
class AmbiguousArgumentType(
    /**
     * 需要承载错误的外层调用节点。
     */
    val callSite: CfirElement,
    /**
     * 触发歧义的实参表达式。
     */
    val argument: CfirExpression,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE)

/**
 * 候选被隐藏，不能参与最终解析。
 */
class HiddenCandidate : ResolutionDiagnostic(CandidateApplicability.HIDDEN)

/**
 * 调用实参数量与候选形参数量不匹配。
 *
 * @property expectedCount 候选期望的参数数量。
 * @property actualCount 调用实际提供的参数数量。
 */
class WrongArgumentCount(
    /**
     * 候选期望的参数数量。
     */
    val expectedCount: Int,
    /**
     * 调用实际提供的参数数量。
     */
    val actualCount: Int,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE_ARGUMENTS_MAPPING_ERROR)

/** 对象成员调用试图用显式类型实参实例化非泛型函数。 */
object NonGenericFunctionWithTypeArguments : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE)

/**
 * 对齐 Kotlin FIR 的参数映射错误分层：
 * 参数绑定阶段先产出结构化 ResolutionDiagnostic，
 * 后续统一通过 coneDiagnosticToCfirDiagnostic 做前端诊断映射。
 *
 * @property valueParameter 未获得实参的形参声明。
 */
class NoValueForParameter(
    /**
     * 未获得实参的形参声明。
     */
    val valueParameter: CfirValueParameter,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE_ARGUMENTS_MAPPING_ERROR)

/**
 * 调用提供了多余实参。
 *
 * @property argument 多余的实参表达式。
 * @property targetName 被调用目标名称。
 */
class TooManyArguments(
    /**
     * 多余的实参表达式。
     */
    val argument: CfirExpression,
    /**
     * 被调用目标名称。
     */
    val targetName: Name,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE_ARGUMENTS_MAPPING_ERROR)

/**
 * 函数值调用的实参数量与函数类型参数数量不一致。
 *
 * 官方 `CheckFuncPtrCall` 对函数值调用使用一个 call-level
 * `sema_wrong_number_of_arguments`，不拆成逐形参 missing/extra 诊断。
 *
 * @property expectedCount 函数类型要求的实参数量。
 * @property actualCount 调用实际提供的实参数量。
 */
class WrongNumberOfArguments(
    /** 参数列表或调用参数区域的精确源码区间。 */
    source: AbstractCjSourceElement,
    val expectedCount: Int,
    val actualCount: Int,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE_ARGUMENTS_MAPPING_ERROR), DiagnosticSourceOwner {
    var source: AbstractCjSourceElement = source
        private set

    override val diagnosticSourceSlots: List<DiagnosticSourceSlot> = listOf(DiagnosticSourceSlot(
        { this.source }, { this.source = it },
    ))
}

/**
 * `CPointer` 内建构造器的参数数量错误。
 *
 * 官方在 `DesugarPointerCall` 中直接以 pointer call 为 source 报告该错误，
 * 不能退化为普通 callable 的 `WRONG_NUMBER_OF_ARGUMENTS`。
 */
class BuiltinPointerConstructorTooManyArguments(
    /** 官方 pointer call 的诊断范围。 */
    source: AbstractCjSourceElement,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE_ARGUMENTS_MAPPING_ERROR), DiagnosticSourceOwner {
    var source: AbstractCjSourceElement = source
        private set

    override val diagnosticSourceSlots: List<DiagnosticSourceSlot> = listOf(DiagnosticSourceSlot(
        { this.source }, { this.source = it },
    ))
}

/** `CPointer` 唯一值参数不是 pointer/CFunc。 */
class BuiltinPointerConstructorArgumentType(
    /** 官方 `PointerExpr` 的完整调用 source。 */
    source: AbstractCjSourceElement,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE), DiagnosticSourceOwner {
    var source: AbstractCjSourceElement = source
        private set

    override val diagnosticSourceSlots: List<DiagnosticSourceSlot> = listOf(DiagnosticSourceSlot(
        { this.source }, { this.source = it },
    ))
}

/** `CFunc` 构造器的实参数量错误。 */
class BuiltinCFuncConstructorTooManyArguments(
    /** 官方 `CFunc` callee source，不包含调用参数表。 */
    source: AbstractCjSourceElement,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE_ARGUMENTS_MAPPING_ERROR), DiagnosticSourceOwner {
    var source: AbstractCjSourceElement = source
        private set

    override val diagnosticSourceSlots: List<DiagnosticSourceSlot> = listOf(DiagnosticSourceSlot(
        { this.source }, { this.source = it },
    ))
}

/** `CFunc` 构造器实参不是 CPointer。 */
class BuiltinCFuncConstructorArgumentType(
    /** 官方错误所对应的实参表达式。 */
    val argument: CfirExpression,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE)

/** `CString` 对其唯一 `CPointer<UInt8>` 实参执行的普通类型检查结果。 */
class BuiltinCStringConstructorArgumentType(
    /** CString 构造器要求的 CPointer<UInt8> 类型。 */
    val expectedType: ConeCangJieType,
    /** 实参实际类型。 */
    val actualType: ConeCangJieType,
    /** 触发类型检查的实参。 */
    val argument: CfirExpression,
    /** 数字/字符字面量的官方描述；非字面量为 null。 */
    val literalDescription: String? = null,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE)

/**
 * 命名实参找不到对应形参。
 *
 * @property argument 触发错误的命名实参表达式。
 * @property source 命名实参名称 token 的源码区间。
 * @property name 不存在的形参名。
 */
class NamedParameterNotFound(
    /**
     * 触发错误的命名实参表达式。
     */
    val argument: CfirExpression,
    /** 命名实参名称 token 的源码区间。 */
    source: AbstractCjSourceElement,
    /**
     * 不存在的形参名。
     */
    val name: Name,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE_ARGUMENTS_MAPPING_ERROR), DiagnosticSourceOwner {
    var source: AbstractCjSourceElement = source
        private set

    override val diagnosticSourceSlots: List<DiagnosticSourceSlot> = listOf(DiagnosticSourceSlot(
        { this.source }, { this.source = it },
    ))
}

/**
 * 对齐 Kotlin FIR：当候选自身没有更细粒度的结构化错误类型时，
 * 仍然需要一个统一的“不可适用候选”诊断挂到 Candidate 上，
 * 以便 overload 收集、IDE all-candidates 查询、错误引用回写使用同一语义锚点。
 */
object InapplicableCandidate : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE)

/**
 * 候选的返回类型与调用点目标类型不兼容。
 *
 * 此诊断由返回类型预筛阶段产生。它仍使候选不适用于 overload 选择，但保留失败来源，
 * 以便显式目标类型的消费点在调用完成后恢复已解析 callee 并报告 TYPE_MISMATCH。
 */
object InapplicableCandidateByExpectedReturnType :
    ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE_BY_EXPECTED_RETURN_TYPE)

/**
 * 用户 `operator ()` 的解糖候选不能满足原调用的目标返回类型。
 *
 * 官方 CheckCandidate 对带 sourceExpr 的解糖调用只保留 no-match，不能用这个返回失败
 * 抢占其它候选的实参错误。它与普通不可适用候选同组，由既有目标类型规约选择诊断候选。
 */
object InapplicableOperatorInvokeByExpectedReturnType :
    ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE)

/**
 * 函数引用候选本身可以形成有效函数类型，但该类型与上下文目标类型不兼容。
 *
 * 该分类对应官方 `ChkRefExpr` 的 `validCandidateTy`：它与参数形状不匹配、递归隐式
 * 返回类型等“无法形成有效函数引用”的失败不同，最终应在引用表达式上报告类型不匹配。
 */
object InapplicableCandidateByCallableReferenceExpectedType :
    ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE)

/**
 * 函数引用实参在当前期望函数类型下没有可适用声明。
 *
 * 该诊断对齐 Kotlin FIR `UnsuccessfulCallableReferenceArgument`：resolve 阶段记录
 * callable reference 实参的失败根因和源码锚点，用户可见的 no-match-ref 诊断由 checker 映射层统一生成。
 *
 * @property argument 作为函数引用使用、但没有匹配声明的实参表达式。
 */
/**
 * callable reference 实参失败的结构化分类。
 *
 * resolve 阶段将函数引用实参的失败原因归入该枚举，供 checker 映射层选择
 * 对应的诊断模板；不同分类决定后续是否继续做泛型实参推断等补救流程。
 */
enum class CallableReferenceFailureKind {
    /** 目标函数类型下没有匹配声明。 */
    NO_MATCH,
    /** 目标函数类型下仍有多个匹配声明。 */
    AMBIGUITY,
    /** 多个不同函数类型会形成不同的外层泛型实参映射。 */
    AMBIGUOUS_ARGUMENT_TYPE,
    /** 裸函数引用只存在必须显式实例化的泛型函数候选。 */
    GENERIC_TYPE_ARGUMENT_REQUIRED,
}

/**
 * 函数引用实参在当前期望函数类型下没有可适用声明。
 *
 * 对齐 Kotlin FIR `UnsuccessfulCallableReferenceArgument`：resolve 阶段记录
 * callable reference 实参的失败根因和源码锚点，用户可见的 no-match-ref
 * 诊断由 checker 映射层统一生成。
 *
 * @property argument 作为函数引用使用、但没有匹配声明的实参表达式。
 * @property failureKind 当前外层候选下 callable reference 的失败分类。
 */
class UnsuccessfulCallableReferenceArgument(
    /**
     * 作为函数引用使用、但没有匹配声明的实参表达式。
     */
    val argument: CfirExpression,
    /** 当前外层候选下 callable reference 的失败分类。 */
    val failureKind: CallableReferenceFailureKind = CallableReferenceFailureKind.NO_MATCH,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE)

/**
 * 接收者类型不适用。
 *
 * 对齐 Kotlin FIR `InapplicableWrongReceiver`，用于把 receiver 约束失败与普通参数
 * 类型失败分层，保证 tower resolve 的候选排序使用 `INAPPLICABLE_WRONG_RECEIVER`。
 *
 * @property expectedType 候选期望的接收者类型。
 * @property actualType 调用侧实际接收者类型。
 */
class InapplicableWrongReceiver(
    /**
     * 候选期望的接收者类型。
     */
    val expectedType: ConeCangJieType? = null,
    /**
     * 调用侧实际接收者类型。
     */
    val actualType: ConeCangJieType? = null,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE_WRONG_RECEIVER)

/**
 * 对象接收者不能访问 static 成员。
 *
 * 官方 `FilterAndGetTargetsOfObjAccess` 会在对象成员访问中移除 static 目标；
 * 若剩余目标为空，则报告 `sema_object_cannot_access_static_member`。
 *
 * @property memberName 被对象接收者错误访问的 static 成员名。
 */
class ObjectCannotAccessStaticMember(
    /**
     * 被对象接收者错误访问的 static 成员名。
     */
    val memberName: Name,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE)

/**
 * 类型名不能访问实例成员。
 *
 * 官方 `CheckStaticMemberAccessLegality` 在 class/struct/enum/interface/typealias
 * qualifier 访问非 static 成员时报告 `sema_illegal_access_non_static_member`。
 *
 * @property memberName 被类型名错误访问的实例成员名。
 */
class IllegalAccessNonStaticMember(
    /**
     * 被类型名错误访问的实例成员名。
     */
    val memberName: Name,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE)

/**
 * 同一个形参被重复传参。
 *
 * @property argument 重复传入的实参表达式。
 * @property parameter 被重复绑定的形参。
 */
class ArgumentPassedTwice(
    /**
     * 重复传入的实参表达式。
     */
    val argument: CfirExpression,
    /** 应由诊断覆盖的名称 token 或尾随 closure 左花括号。 */
    source: AbstractCjSourceElement,
    /**
     * 被重复绑定的形参。
     */
    val parameter: CfirValueParameter,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE_ARGUMENTS_MAPPING_ERROR), DiagnosticSourceOwner {
    var source: AbstractCjSourceElement = source
        private set

    override val diagnosticSourceSlots: List<DiagnosticSourceSlot> = listOf(DiagnosticSourceSlot(
        { this.source }, { this.source = it },
    ))
}

/**
 * 函数值调用不支持命名实参，但该错误不阻断按位置映射和逐实参类型检查。
 */
class UnsupportedNamedArgument(
    /** 命名实参名称 token 的源码区间。 */
    source: AbstractCjSourceElement,
) : ResolutionDiagnostic(CandidateApplicability.RESOLVED), DiagnosticSourceOwner {
    var source: AbstractCjSourceElement = source
        private set

    override val diagnosticSourceSlots: List<DiagnosticSourceSlot> = listOf(DiagnosticSourceSlot(
        { this.source }, { this.source = it },
    ))
}

/**
 * 尾随 closure 在参数数量正确且最后形参尚未绑定时只能传给函数类型形参。
 */
class TrailingLambdaCannotUsedForNonFunction(
    /** 完整尾随 closure 的源码区间。 */
    source: AbstractCjSourceElement,
    /** 最后形参的实际类型。 */
    val parameterType: ConeCangJieType,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE_ARGUMENTS_MAPPING_ERROR), DiagnosticSourceOwner {
    var source: AbstractCjSourceElement = source
        private set

    override val diagnosticSourceSlots: List<DiagnosticSourceSlot> = listOf(DiagnosticSourceSlot(
        { this.source }, { this.source = it },
    ))
}

/**
 * 目标调用不允许命名实参。
 *
 * @property argument 使用命名形式的实参表达式。
 * @property source 命名实参名称 token 的源码区间。
 * @property targetDescription 目标调用的可读描述。
 */
class NamedArgumentsNotAllowed(
    /**
     * 使用命名形式的实参表达式。
     */
    val argument: CfirExpression,
    /** 命名实参名称 token 的源码区间。 */
    source: AbstractCjSourceElement,
    /**
     * 目标调用的可读描述。
     */
    val targetDescription: String,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE_ARGUMENTS_MAPPING_ERROR), DiagnosticSourceOwner {
    var source: AbstractCjSourceElement = source
        private set

    override val diagnosticSourceSlots: List<DiagnosticSourceSlot> = listOf(DiagnosticSourceSlot(
        { this.source }, { this.source = it },
    ))
}

/**
 * 调用混用了命名实参和位置实参。
 *
 * @property argument 触发混用错误的实参表达式。
 */
class MixingNamedAndPositionalArguments(
    /**
     * 触发混用错误的实参表达式。
     */
    val argument: CfirExpression,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE_ARGUMENTS_MAPPING_ERROR)

/**
 * 某个实参必须以命名形式传入。
 *
 * @property argument 当前未命名的实参表达式。
 * @property parameter 要求命名传入的形参。
 */
class NeedNamedArgument(
    /**
     * 当前未命名的实参表达式。
     */
    val argument: CfirExpression,
    /**
     * 要求命名传入的形参。
     */
    val parameter: CfirValueParameter,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE_ARGUMENTS_MAPPING_ERROR)

/**
 * 候选符号可见性失败。
 *
 * @property symbol 不可访问的符号。
 */
class VisibilityError(
    /**
     * 不可访问的符号。
     */
    val symbol: CfirBasedSymbol<*>,
) : ResolutionDiagnostic(CandidateApplicability.RESOLVED_WITH_ERROR)

/**
 * 类型推断约束错误。
 *
 * @property message 约束系统给出的错误消息。
 */
class InferenceConstraintError(
    /**
     * 约束系统给出的错误消息。
     */
    val message: String,
) : ResolutionDiagnostic(CandidateApplicability.INAPPLICABLE)

/**
 * 为兼容性保留的解析结果覆盖了其他结果。
 */
object ResolutionResultOverridesOtherToPreserveCompatibility :
    ResolutionDiagnostic(CandidateApplicability.RESOLVED_NEED_PRESERVE_COMPATIBILITY)
