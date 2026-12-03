package org.cangnova.cangjie.cfir.scopes

import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.resolve.providers.CfirInstantiatedSupertypeDescriptor
import org.cangnova.cangjie.cfir.resolve.providers.CfirInstantiatedSupertypeOrigin
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.name.Name


/** callable symbol 与其结构来源组成的不可分候选。 */
data class CfirCallableWithLookupProvenance(
    val symbol: CfirCallableSymbol<*>,
    val provenance: CfirCallableLookupProvenance,
)

/**
 * 能够在普通成员查询之外保留 callable 结构来源的 scope。
 *
 * 该接口不做访问控制；它只让 tower、override 和 declaration checker 消费同一份
 * effective member graph，而不是各自重走父类型/extend 图。
 */
interface CfirCallableLookupProvenanceScope {
    fun processCallablesByNameWithLookupProvenance(
        name: Name,
        processor: (CfirCallableWithLookupProvenance) -> Unit,
    )
}

/**
 * 暴露尚未按 receiver 适用性过滤的直接 extend callable 候选。
 *
 * K2 的类型限定 KDoc 查询先枚举作用域中的扩展 callable，再用 fresh-variable 子类型约束
 * 判断 receiver 适用性。仓颉 use-site member scope 会提前按完整实例 receiver 过滤 extend，
 * 因此 CDoc 需要一个只供该关系检查读取的原始候选通道；常规成员查询仍保持严格过滤。
 */
interface CfirPotentialDirectExtendCallableScope {
    fun processPotentialDirectExtendCallablesByName(
        name: Name,
        processor: (CfirCallableWithLookupProvenance) -> Unit,
    )
}

/** 对不提供来源能力的普通 scope 生成显式 [CfirCallableLookupProvenance.None]。 */
fun CfirScope.processCallablesByNameWithLookupProvenance(
    name: Name,
    processor: (CfirCallableWithLookupProvenance) -> Unit,
) {
    val provenanceScope = this as? CfirCallableLookupProvenanceScope
    if (provenanceScope != null) {
        provenanceScope.processCallablesByNameWithLookupProvenance(name, processor)
        return
    }
    processCallablesByName(name) { symbol ->
        processor(CfirCallableWithLookupProvenance(symbol, CfirCallableLookupProvenance.None))
    }
}
