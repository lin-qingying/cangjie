package org.cangnova.cangjie.cfir.resolve.services

import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.isInReferenceCycle
import org.cangnova.cangjie.cfir.resolve.providers.CfirDirectSupertypeProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirCompletedSupertypeProduct
import org.cangnova.cangjie.cfir.resolve.providers.CfirSuperTypeGraphEdge
import org.cangnova.cangjie.cfir.resolve.providers.CfirSuperTypeGraphNode
import org.cangnova.cangjie.cfir.resolve.providers.mergeSuperTypes
import org.cangnova.cangjie.cfir.resolve.providers.stableKey
import org.cangnova.cangjie.cfir.session.CfirSessionComponent
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeAliasSymbol
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.name.ClassId

/**
 * 会话级超类型图的计算与完成发布。
 *
 * 预采集和断环使用工作拓扑；普通查询只读取完成快照。版本覆盖完整引用、真实循环状态
 * 和来源边，不能以普通成员投影过滤后的边集合代替完成产品。
 *
 * 低阶懒解析可按声明并行执行：工作集合由同一监视器保护，完成产品与版本通过单一
 * volatile 快照发布，读者不会混用不同发布代次，也不会回读正在修改的工作集合。
 */
class CfirSuperTypeGraphStore :
    CfirSessionComponent,
    CfirDirectSupertypeProvider {
    override val modificationCount: Long
        get() = publishedState.modificationCount

    private data class DeclarationProduct(
        val refs: List<CfirTypeRef>,
        val isInReferenceCycle: Boolean,
        val edges: List<CfirSuperTypeGraphEdge>,
    )

    private val declarationProducts = mutableMapOf<CfirClassLikeSymbol<*>, DeclarationProduct>()
    private val extendedSuperTypesByOwner = mutableMapOf<CfirClassLikeSymbol<*>, List<CfirSuperTypeGraphEdge>>()

    private class PublishedState(
        val declarations: Map<CfirClassLikeSymbol<*>, DeclarationProduct>,
        val extendedEdges: Map<CfirClassLikeSymbol<*>, List<CfirSuperTypeGraphEdge>>,
        val completedProducts: Map<CfirClassLikeSymbol<*>, CfirCompletedSupertypeProduct>,
        val modificationCount: Long,
    )

    @Volatile
    private var publishedState = PublishedState(emptyMap(), emptyMap(), emptyMap(), 0)

    /** 记录计算中的完整声明引用及其普通父边投影；由完成 owner 统一发布。 */
    @Synchronized
    fun recordDeclared(
        owner: CfirClassLikeDeclaration,
        resolvedRefs: List<CfirTypeRef>,
        superTypes: List<CfirSuperTypeGraphEdge>,
    ) {
        val edges = superTypes.distinctBy(CfirSuperTypeGraphEdge::stableKey)
        declarationProducts[owner.symbol] = DeclarationProduct(resolvedRefs.toList(), owner.isInReferenceCycle, edges)
    }

    /** extend 预采集保留工作边，采集中间状态不成为新的完成版本。 */
    @Synchronized
    fun recordExtended(
        ownerSymbol: CfirClassLikeSymbol<*>,
        superTypes: List<CfirSuperTypeGraphEdge>,
    ) {
        extendedSuperTypesByOwner[ownerSymbol] =
            mergeSuperTypes(
                extendedSuperTypesByOwner[ownerSymbol].orEmpty(),
                superTypes,
            ).distinctBy(CfirSuperTypeGraphEdge::stableKey)
    }

    /** 同步工作拓扑中的旧 extend 引用，保留原目标和来源供原生拓扑及诊断查询。 */
    @Synchronized
    fun replaceExtendedTypeRef(
        extend: CfirExtend,
        original: CfirResolvedTypeRef,
        replacement: CfirResolvedTypeRef,
    ) {
        if (original === replacement) return
        for ((owner, edges) in extendedSuperTypesByOwner.toMap()) {
            extendedSuperTypesByOwner[owner] =
                edges.map { edge ->
                    if (edge.sourceExtend === extend && edge.typeRef === original) edge.copy(typeRef = replacement) else edge
                }
        }
    }

    /** 开始重建工作 extend 集合；普通查询仍使用上一份完成快照。 */
    @Synchronized
    fun clearExtended() {
        extendedSuperTypesByOwner.clear()
    }

    /** AST、引用与循环状态完成后统一发布；相同完整产品重发与懒加载新 typealias 首次发布不递增版本。 */
    @Synchronized
    fun publishCompletedProducts() {
        val previous = publishedState
        if (previous.declarations == declarationProducts &&
            previous.extendedEdges == extendedSuperTypesByOwner
        ) {
            return
        }

        val shouldAdvanceRevision =
            previous.extendedEdges != extendedSuperTypesByOwner ||
                previous.declarations.any { (symbol, product) -> declarationProducts[symbol] != product } ||
                declarationProducts.keys.any { symbol ->
                    symbol !in previous.declarations && symbol !is CfirTypeAliasSymbol
                }
        val declarations = declarationProducts.toMap()
        val extendedEdges = extendedSuperTypesByOwner.toMap()
        // marker-only 循环发布保留原始引用和状态；尚未完成的语法引用不授予完整父图产品。
        val completedProducts =
            declarations
                .filterValues { product ->
                    product.refs.all { it is CfirResolvedTypeRef }
                }.mapValues { (symbol, product) ->
                    CfirCompletedSupertypeProduct(
                        symbol,
                        product.refs,
                        product.edges,
                        extendedEdges[symbol].orEmpty(),
                        product.isInReferenceCycle,
                    )
                }
        publishedState =
            PublishedState(
                declarations,
                extendedEdges,
                completedProducts,
                previous.modificationCount + if (shouldAdvanceRevision) 1 else 0,
            )
    }

    /** 断环计算读取保留原来源的工作拓扑，不能改用已剪边的普通成员闭包。 */
    @Synchronized
    fun getNode(ownerClassId: ClassId): CfirSuperTypeGraphNode? {
        val owner = uniqueOwner(ownerClassId, declarationProducts.keys + extendedSuperTypesByOwner.keys) ?: return null
        return getNode(owner)
    }

    /** 工作拓扑也保留真实 owner，两个同名声明不会串换父边。 */
    @Synchronized
    fun getNode(owner: CfirClassLikeSymbol<*>): CfirSuperTypeGraphNode? {
        val declared = declarationProducts[owner]?.edges.orEmpty()
        val extended = extendedSuperTypesByOwner[owner].orEmpty()
        if (declared.isEmpty() && extended.isEmpty()) return null
        return CfirSuperTypeGraphNode(owner.classId, declared, extended)
    }

    override fun getDirectSuperTypeEdges(ownerClassId: ClassId): List<CfirSuperTypeGraphEdge> {
        val snapshot = publishedState
        val owner = uniqueOwner(ownerClassId, snapshot.declarations.keys + snapshot.extendedEdges.keys) ?: return emptyList()
        return mergeSuperTypes(snapshot.declarations[owner]?.edges.orEmpty(), snapshot.extendedEdges[owner].orEmpty())
    }

    /** 名称接口只适用于唯一 owner；有歧义时调用方必须使用原 symbol 的产品接口。 */
    private fun uniqueOwner(classId: ClassId, symbols: Collection<CfirClassLikeSymbol<*>>): CfirClassLikeSymbol<*>? {
        val matching = symbols.filter { it.classId == classId }.distinct()
        check(matching.size <= 1) { "ClassId does not identify a unique supertype owner: $classId" }
        return matching.singleOrNull()
    }

    override fun getDirectSuperTypes(ownerClassId: ClassId): List<CfirResolvedTypeRef> =
        getDirectSuperTypeEdges(ownerClassId).map(CfirSuperTypeGraphEdge::typeRef)

    override fun getCompletedSupertypeProduct(ownerSymbol: CfirClassLikeSymbol<*>): CfirCompletedSupertypeProduct? =
        publishedState.completedProducts[ownerSymbol]

    override fun getPublishedReferenceCycleState(ownerSymbol: CfirClassLikeSymbol<*>): Boolean? =
        publishedState.declarations[ownerSymbol]
            ?.takeIf { it.isInReferenceCycle || it.refs.all { ref -> ref is CfirResolvedTypeRef } }
            ?.isInReferenceCycle
}
