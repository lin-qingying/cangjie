package org.cangnova.cangjie.cfir.scopes

import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.resolve.providers.CfirInstantiatedSupertypeDescriptor
import org.cangnova.cangjie.cfir.resolve.providers.CfirInstantiatedSupertypeOrigin
import org.cangnova.cangjie.cfir.types.ConeCangJieType

/**
 * callable 从结构成员图到达使用点时保留的来源身份。
 *
 * 普通 declared/import/package 候选使用 [None]。由 extend 直接声明的成员记录
 * [sourceExtend]；由 extend 注入接口后继承到接收者的成员还记录最初的超类型边和
 * 当前 requirement 所属的实例化接口类型。可见性层据此判断具体导出依据，禁止从最终
 * symbol 的 containing declaration 反推已丢失的 extend 来源。
 */
data class CfirCallableLookupProvenance(
    /** 贡献该成员或接口父边的 extend 声明。 */
    val sourceExtend: CfirExtend?,
    /** 最初把接口注入目标类型、且已按 receiver 实例化的来源父边。 */
    val sourceSupertypeDescriptor: CfirInstantiatedSupertypeDescriptor?,
    /** 当前继承成员 requirement 所属的实例化接口类型。 */
    val requirementInterfaceType: ConeCangJieType?,
    /** 实际名字查找所在的结构类型；泛型上界匹配必须保留该上下文，不能用 receiver 的 T 替代。 */
    val referenceContextType: ConeCangJieType? = null,
) {
    init {
        val descriptorExtend =
            (sourceSupertypeDescriptor?.origin as? CfirInstantiatedSupertypeOrigin.Extend)?.sourceExtend
        require(descriptorExtend == null || descriptorExtend === sourceExtend) {
            "Callable lookup provenance has inconsistent extend owners"
        }
        require(requirementInterfaceType == null || sourceExtend != null) {
            "Requirement interface provenance requires an extend owner"
        }
    }

    companion object {
        /** 不经过 extend 接口边的普通结构候选。 */
        val None: CfirCallableLookupProvenance =
            CfirCallableLookupProvenance(
                sourceExtend = null,
                sourceSupertypeDescriptor = null,
                requirementInterfaceType = null,
            )

        /** extend 体内直接声明的成员。 */
        fun directExtendMember(extend: CfirExtend): CfirCallableLookupProvenance =
            CfirCallableLookupProvenance(
                sourceExtend = extend,
                sourceSupertypeDescriptor = null,
                requirementInterfaceType = null,
            )

        /** 由 extend 注入接口后沿继承图到达的 requirement/default member。 */
        fun inheritedThroughExtend(descriptor: CfirInstantiatedSupertypeDescriptor): CfirCallableLookupProvenance {
            val origin =
                descriptor.origin as? CfirInstantiatedSupertypeOrigin.Extend
                    ?: error("Extend inheritance provenance requires an extend descriptor: $descriptor")
            return CfirCallableLookupProvenance(
                sourceExtend = origin.sourceExtend,
                sourceSupertypeDescriptor = descriptor,
                requirementInterfaceType = descriptor.type,
            )
        }
    }
}
