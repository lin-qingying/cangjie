package org.cangnova.cangjie.cfir.references.impl

import org.cangnova.cangjie.cfir.CfirImplementationDetail
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CfirCallableCandidateDiscovery
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.references.CfirReferenceParentType
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.visitors.CfirTransformer
import org.cangnova.cangjie.cfir.visitors.CfirVisitor
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.source.CjSourceElement

/**
 * 已应用类型替换后的 callable 引用。
 *
 * 普通 resolved reference 只记录命中的符号；该实现额外保存 use-site 替换后的返回类型和参数类型，
 * 供调用解析、签名渲染和后续诊断在不重新构造 substitutor 的情况下消费。
 *
 * @property source 引用源码位置。
 * @property name 被解析的 callable 名称。
 * @property resolvedSymbol 解析命中的 callable 符号。
 * @property substitutedReturnType callee完成签名的返回类型，保留DynamicBindingThisType的ClassThis/Generic角色。
 * @property substitutedParameterTypes 替换后的参数类型列表。
 * @property isFunctionValue 是否表示函数名作为值的访问，而不是函数调用结果。
 */
class CfirResolvedAppliedCallableReference @CfirImplementationDetail constructor(
    /**
     * 引用表达式在源码中的位置。
     */
    override var source: CjSourceElement?,
    /**
     * 源码中被解析的 callable 名称。
     */
    override val name: Name,
    /**
     * 解析命中的目标符号。
     */
    override val resolvedSymbol: CfirBasedSymbol<*>,
    /**
     * 按 use-site 类型实参替换后的返回类型。
     */
    val substitutedReturnType: ConeCangJieType?,
    /**
     * 按 use-site 类型实参替换后的参数类型列表。
     */
    val substitutedParameterTypes: List<ConeCangJieType>,
    /**
     * 该引用是否来自函数值访问。
     *
     * applied reference 同时服务于 `f` 与 `f(...)` 两种语法；仅凭替换后的
     * 返回类型无法区分“函数本身返回函数”和“函数值本身”。该事实由 resolve
     * owner 在构造引用时发布，避免后续重新猜测调用形态。
     */
    val isFunctionValue: Boolean = false,
    /** 候选完成阶段发布的真实父类型状态；格式层不得从 receiver 或声明 owner 反推。 */
    val matchedParentType: CfirReferenceParentType,
    /** 引用所在表达式的完成类型；GetCallTy结果/函数值与callee签名返回各自保存。 */
    val callSiteType: ConeCangJieType?,
    /** 已选属性的不可变结构来源，不携带候选 CS 或可写完成权限。 */
    callableDiscovery: CfirCallableCandidateDiscovery? = null,
) : CfirResolvedNamedReference {
    var callableDiscovery: CfirCallableCandidateDiscovery? = callableDiscovery
        private set

    /** 复制事务完成声明绑定后写回新 discovery；该引用壳此前不能发布。 */
    internal fun replaceCallableDiscovery(discovery: CfirCallableCandidateDiscovery) {
        callableDiscovery = discovery
    }
    /** 保留已解析符号和替换类型，仅迁移实际源关联。 */
    @org.cangnova.cangjie.cfir.CfirImplementationDetail
    override fun replaceSource(newSource: CjSourceElement?) {
        source = newSource
    }

    /**
     * 已解析 callable 引用没有 CFIR 子节点。
     */
    override fun <R, D> acceptChildren(visitor: CfirVisitor<R, D>, data: D) {
    }

    /**
     * 已解析 callable 引用没有可转换子节点，直接返回自身。
     */
    override fun <D> transformChildren(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirResolvedAppliedCallableReference {
        return this
    }
}
