package org.cangnova.cangjie.cfir.resolve.services

import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.resolve.expandedConeTypeWithEnsuredPhase
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.resolve.fullyExpandedTypeUsingAbbreviation
import org.cangnova.cangjie.cfir.resolve.providers.CfirExtendMemberPeerPreparationInput
import org.cangnova.cangjie.cfir.resolve.providers.CfirInstantiatedSupertypeDescriptor
import org.cangnova.cangjie.cfir.resolve.providers.CfirInstantiatedSupertypeOrigin
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirTypeAwareSupertypeInputStamp
import org.cangnova.cangjie.cfir.resolve.providers.CfirTypeAwareSupertypeProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirTypeAwareSupertypeSources
import org.cangnova.cangjie.cfir.resolve.providers.prepareExtendMemberTypeMapping
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.resolve.providers.symbolProviderOrNull
import org.cangnova.cangjie.cfir.resolve.substitution.createTypeSubstitutorByTypeConstructor
import org.cangnova.cangjie.cfir.resolve.toSymbol
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.directSupertypeProviderOrNull
import org.cangnova.cangjie.cfir.session.extendProvider
import org.cangnova.cangjie.cfir.session.extendProviderOrNull
import org.cangnova.cangjie.cfir.session.services.CfirExtendInheritedInterfaceSemantic
import org.cangnova.cangjie.cfir.session.services.CfirExtendInterfaceOccurrence
import org.cangnova.cangjie.cfir.session.services.CfirExtendMemberPeerConflictChain
import org.cangnova.cangjie.cfir.session.services.CfirExtendMemberPeerConflictRelation
import org.cangnova.cangjie.cfir.session.services.CfirExtendMemberPeerConflictWitness
import org.cangnova.cangjie.cfir.session.services.CfirExtendMemberPeerDecision
import org.cangnova.cangjie.cfir.session.services.CfirExtendMemberPeerDisposition
import org.cangnova.cangjie.cfir.session.services.CfirExtendMemberPeerFacts
import org.cangnova.cangjie.cfir.session.services.CfirExtendMemberPeerRelation
import org.cangnova.cangjie.cfir.session.services.CfirExtendMemberPeerSequenceConflict
import org.cangnova.cangjie.cfir.session.services.CfirExtendRuleQueryService
import org.cangnova.cangjie.cfir.session.services.CfirExtendTargetInterfaceView
import org.cangnova.cangjie.cfir.session.services.CfirExtendTargetKey
import org.cangnova.cangjie.cfir.session.typeAwareSupertypeProviderOrNull
import org.cangnova.cangjie.cfir.session.typeResolver
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeParameterSymbol
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterType
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.ConeLookupTagBasedType
import org.cangnova.cangjie.cfir.types.classIdOrPrimitiveClassId
import org.cangnova.cangjie.cfir.types.coneType
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.contains
import org.cangnova.cangjie.cfir.types.declarationTypeArguments
import org.cangnova.cangjie.cfir.types.extendTargetKey
import org.cangnova.cangjie.cfir.types.type
import org.cangnova.cangjie.cfir.types.typeContext
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.type.AbstractTypeChecker
import java.util.concurrent.ConcurrentHashMap

/**
 * 基于 [CfirExtendIndexStore] 的 extend 规则查询服务实现。
 */
class CfirExtendRuleQueryServiceImpl(
    /** 当前解析会话，提供组合后的类型父图与依赖 extend 元数据。 */
    private val session: CfirSession,
    /**
     * 会话级 extend 索引存储。
     */
    private val indexStore: CfirExtendIndexStore,
) : CfirExtendRuleQueryService {
    /** 接口关系比较只依赖完成类型向量与真实父图；每个 owner/peer 保存最近一份完成产品。 */
    private data class PeerTypeEnvironment(
        val sourceExtendVersion: Long?,
        val sourceGraphVersion: Long?,
        val canonicalSources: CfirTypeAwareSupertypeSources?,
        val canonicalExtendVersion: Long?,
        val canonicalGraphVersion: Long?,
        val canonicalProvider: CfirTypeAwareSupertypeProvider?,
        val canonicalStamp: CfirTypeAwareSupertypeInputStamp?,
    )

    private data class PeerComparisonInput(
        val sources: CfirTypeAwareSupertypeSources,
        val structuralProvider: CfirTypeAwareSupertypeProvider,
        val environment: PeerTypeEnvironment,
        val ownerTarget: ConeCangJieType,
        val peerTarget: ConeCangJieType,
        val ownerInterfaces: List<ConeCangJieType>,
        val peerInterfaces: List<ConeCangJieType>,
        val ownerSemantics: List<CfirExtendInheritedInterfaceSemantic>,
        val peerSemantics: List<CfirExtendInheritedInterfaceSemantic>,
        val parameterBounds: Map<CfirTypeParameterSymbol, List<ConeCangJieType>>,
    )

    private data class CompletedPeerComparison(
        val input: PeerComparisonInput,
        val facts: CfirExtendMemberPeerFacts,
    )

    private val completedPeerComparisons = ConcurrentHashMap<Pair<CfirExtend, CfirExtend>, CompletedPeerComparison>()

    private fun peerTypeEnvironment(sources: CfirTypeAwareSupertypeSources): PeerTypeEnvironment {
        val canonical =
            session.symbolProviderOrNull?.let { symbols ->
                CfirTypeAwareSupertypeSources(session, symbols, session.extendProviderOrNull, session.directSupertypeProviderOrNull)
            }
        val canonicalProvider = session.typeAwareSupertypeProviderOrNull
        return PeerTypeEnvironment(
            sources.extends?.modificationCount,
            sources.directSupertypes?.modificationCount,
            canonical,
            canonical?.extends?.modificationCount,
            canonical?.directSupertypes?.modificationCount,
            canonicalProvider,
            canonicalProvider?.inputStamp,
        )
    }

    /** 子类型比较会读接口实参中的 peer/游离类型参数上界，不能只以 owner 的归一化约束替代。 */
    private fun comparisonParameterBounds(types: List<ConeCangJieType>): Map<CfirTypeParameterSymbol, List<ConeCangJieType>> {
        val bounds = linkedMapOf<CfirTypeParameterSymbol, List<ConeCangJieType>>()
        val pending = ArrayDeque<CfirTypeParameterSymbol>()

        fun collect(type: ConeCangJieType) {
            type.contains { candidate ->
                if (candidate is ConeTypeParameterType) pending.addLast(candidate.lookupTag.typeParameterSymbol)
                false
            }
        }
        types.forEach(::collect)
        while (pending.isNotEmpty()) {
            val parameter = pending.removeFirst()
            if (parameter in bounds) continue
            val completed = parameter.resolvedBounds.map { it.coneType }
            bounds[parameter] = completed
            completed.forEach(::collect)
        }
        return bounds
    }

    /**
     * 返回声明对应的 extend 目标键。
     */
    override fun targetKeyOf(declaration: Any): CfirExtendTargetKey? =
        indexStore.targetKeyOf(declaration)

    /**
     * 返回完整实例化目标模式相同的 extend 声明。
     */
    override fun extendDeclarationsForSameTarget(declaration: Any): List<Any> {
        val targetSemanticKey = indexStore.modelForDeclaration(declaration)?.targetSemanticKey ?: return emptyList()
        return indexStore.modelsForSemanticTarget(targetSemanticKey).map { it.declaration }
    }

    /**
     * 返回同一 nominal target bucket 中的 extend 声明，并保留源码顺序。
     */
    override fun extendDeclarationsForNominalTarget(declaration: Any): List<Any> {
        val targetKey = indexStore.modelForDeclaration(declaration)?.targetKey ?: return emptyList()
        return indexStore.modelsForTarget(targetKey).map { it.declaration }
    }

    /**
     * 返回指定直接接口的重复检查 occurrence 信息。
     */
    override fun duplicateInterfaceOccurrenceOf(
        declaration: Any,
        superTypeIndex: Int,
    ): CfirExtendInterfaceOccurrence? =
        indexStore.duplicateInterfaceOccurrenceOf(declaration, superTypeIndex)

    /**
     * 统一从类型感知父图投影目标已经具备的接口。
     */
    override fun targetAvailableInterfacesOf(
        declaration: Any,
        view: CfirExtendTargetInterfaceView,
    ): List<CfirExtendInheritedInterfaceSemantic> {
        val extend = declaration as? CfirExtend
            ?: error("Target interface query requires a CfirExtend declaration")
        val targetType = requireNotNull(extend.extendedTypeRef.coneTypeOrNull) {
            "Extend target type must be resolved before rule queries: ${extend.symbol}"
        }
        val normalizer = CfirExtendTypeSemanticNormalizer(extend, session, session.typeResolver)
        val result = linkedMapOf<String, CfirExtendInheritedInterfaceSemantic>()
        collectAvailableInterfaces(
            type = targetType,
            currentExtend = extend,
            currentPackage = packageFqNameOf(extend),
            view = view,
            traversalMode = CfirExtendInterfaceTraversalMode.TARGET_ROOT,
            normalizer = normalizer,
            result = result,
            visiting = linkedSetOf(),
        )
        return result.values.toList()
    }

    /**
     * 返回声明对应的目标 classId。
     */
    override fun targetClassIdOf(declaration: Any): ClassId? =
        indexStore.modelForDeclaration(declaration)?.targetClassId

    /**
     * 返回声明所在包名。
     */
    override fun packageFqNameOf(declaration: Any): FqName {
        val extend = declaration as? CfirExtend
        val ownerProviderPackage = extend?.let { owner ->
            owner.moduleData.session.extendProviderOrNull?.getPackageFqName(owner)
        }
        val currentSessionProviderPackage = extend?.let { current ->
            session.extendProviderOrNull?.getPackageFqName(current)
        }
        return requireNotNull(
            ownerProviderPackage
                ?: currentSessionProviderPackage
                ?: indexStore.packageFqNameOf(declaration)
        ) {
            "Extend declaration package is not indexed: $declaration"
        }
    }

    /**
     * 返回声明继承的 interface 语义项。
     */
    override fun inheritedInterfacesOf(declaration: Any): List<CfirExtendInheritedInterfaceSemantic> =
        indexStore.modelForDeclaration(declaration)?.inheritedInterfaces.orEmpty()

    /**
     * 按目标 classId 查询继承的 interface 语义项。
     */
    override fun inheritedInterfacesForTarget(
        targetClassId: ClassId,
        excludingDeclaration: Any?,
    ): List<CfirExtendInheritedInterfaceSemantic> =
        inheritedInterfacesForTarget(CfirExtendTargetKey.ClassLike(targetClassId), excludingDeclaration)

    /**
     * 按目标键查询继承的 interface 语义项。
     */
    override fun inheritedInterfacesForTarget(
        targetKey: CfirExtendTargetKey,
        excludingDeclaration: Any?,
    ): List<CfirExtendInheritedInterfaceSemantic> {
        return indexStore.modelsForTarget(targetKey)
            .asSequence()
            .filter { excludingDeclaration == null || it.declaration !== excludingDeclaration }
            .flatMap { it.inheritedInterfaces.asSequence() }
            .toList()
    }

    /**
     * 返回声明继承的 interface classId。
     */
    override fun inheritedInterfaceClassIdsOf(declaration: Any): List<ClassId> =
        indexStore.inheritedInterfaceClassIdsOf(declaration)

    /**
     * 按目标 classId 查询继承的 interface classId。
     */
    override fun inheritedInterfaceClassIdsForTarget(targetClassId: ClassId, excludingDeclaration: Any?): List<ClassId> =
        inheritedInterfaceClassIdsForTarget(CfirExtendTargetKey.ClassLike(targetClassId), excludingDeclaration)

    /**
     * 按目标键查询继承的 interface classId。
     */
    override fun inheritedInterfaceClassIdsForTarget(targetKey: CfirExtendTargetKey, excludingDeclaration: Any?): List<ClassId> {
        return indexStore.modelsForTarget(targetKey)
            .asSequence()
            .filter { excludingDeclaration == null || it.declaration !== excludingDeclaration }
            .flatMap { it.inheritedInterfaceClassIds.asSequence() }
            .toList()
    }

    /**
     * 返回声明继承 interface 的闭包 classId 集合。
     */
    override fun inheritedInterfaceClosureClassIdsOf(declaration: Any): Set<ClassId> =
        indexStore.inheritedInterfaceClosureClassIdsOf(declaration)

    /**
     * 判断两个 extend 声明是否处于继承关系。
     */
    override fun areExtendsInInheritRelation(firstDeclaration: Any, secondDeclaration: Any): Boolean =
        indexStore.areExtendsInInheritRelation(firstDeclaration, secondDeclaration)

    /**
     * 判断第一个 extend 的接口检查序列是否位于第二个 extend 之后。
     */
    override fun doesExtendInheritFrom(childDeclaration: Any, parentDeclaration: Any): Boolean =
        indexStore.doesExtendInheritFrom(childDeclaration, parentDeclaration)

    /**
     * 对齐官方 `DeterminingSkipExtendByInheritanceRelationship` 的逐 owner/peer 接口比较。
     *
     * ClassId 闭包只能回答是否存在某种继承关系，无法保留同一直接接口重复出现、多个接口分别
     * 指向父/子方向，以及泛型接口的不同实例。本查询直接消费类型感知父图中的接口实例边。
     */
    override fun extendMemberPeerDecision(ownerDeclaration: Any, peerDeclaration: Any): CfirExtendMemberPeerDecision {
        val owner = ownerDeclaration as? CfirExtend ?: error("Peer owner must be a CfirExtend")
        val peer = peerDeclaration as? CfirExtend ?: error("Peer must be a CfirExtend")
        val target = owner.extendedTypeRef.coneTypeOrNull
        if (owner === peer || target == null) return extendMemberPeerDecision(
            CfirExtendMemberPeerFacts(owner, peer, CfirExtendMemberPeerDisposition.INCLUDE, emptyList(), emptyList(), emptyList()))
        val structural = checkNotNull(session.typeAwareSupertypeProviderOrNull)
        val aliasExpansion: (org.cangnova.cangjie.cfir.declarations.CfirTypeAlias) -> ConeCangJieType? =
            { it.expandedConeTypeWithEnsuredPhase() }
        val input = CfirExtendMemberPeerPreparationInput(
            structural.inputStamp.sources, structural, target, peer.extendedTypeRef.coneTypeOrNull,
            owner.superTypeRefs.mapNotNull { it.coneTypeOrNull },
            peer.superTypeRefs.mapNotNull { it.coneTypeOrNull },
            owner.typeParameters.map { it.symbol },
            owner.typeParameters.associate { it.symbol to it.bounds.mapNotNull { ref -> ref.coneTypeOrNull } },
            aliasExpansion,
        )
        return extendMemberPeerDecision(prepareExtendMemberPeerFacts(owner, peer, input))
    }

    private fun initialPeerDisposition(owner: CfirExtend, peer: CfirExtend, ownerKey: CfirExtendTargetKey?,
        peerKey: CfirExtendTargetKey?, target: ConeCangJieType?): CfirExtendMemberPeerDisposition? = when {
        owner === peer || ownerKey == null -> CfirExtendMemberPeerDisposition.INCLUDE
        peerKey == null || ownerKey != peerKey -> CfirExtendMemberPeerDisposition.EXCLUDE
        target == null -> CfirExtendMemberPeerDisposition.INCLUDE
        else -> null
    }

    override fun prepareExtendMemberPeerFacts(ownerDeclaration: Any, peerDeclaration: Any, preparationInput: Any): CfirExtendMemberPeerFacts {
        val owner = ownerDeclaration as? CfirExtend ?: error("Peer owner must be a CfirExtend")
        val peer = peerDeclaration as? CfirExtend ?: error("Peer must be a CfirExtend")
        val input = preparationInput as? CfirExtendMemberPeerPreparationInput ?: error("Peer preparation requires completed type inputs")
        check(input.sources.session === session) { "Peer facts must use their actual type context" }
        val targetType = input.ownerTargetType
        if (owner === peer || targetType == null) return CfirExtendMemberPeerFacts(owner, peer,
            CfirExtendMemberPeerDisposition.INCLUDE, emptyList(), emptyList(), emptyList())
        fun expand(type: ConeCangJieType) = type.fullyExpandedTypeUsingAbbreviation(session, input.sources.symbols, input.aliasExpansion)
        val ownerTarget = expand(targetType)
        val peerTarget = input.peerTargetType?.let(::expand)
        val initial = initialPeerDisposition(owner, peer, ownerTarget.extendTargetKey, peerTarget?.extendTargetKey, ownerTarget)
        if (initial != null) return CfirExtendMemberPeerFacts(owner, peer, initial, emptyList(), emptyList(), emptyList())
        checkNotNull(peerTarget)
        if (ownerTarget is ConeLookupTagBasedType || peerTarget is ConeLookupTagBasedType) {
            check(ownerTarget is ConeLookupTagBasedType && peerTarget is ConeLookupTagBasedType) {
                "Peer target kinds do not describe the same declaration"
            }
            val declaration = checkNotNull(ownerTarget.lookupTag.toSymbol(session, input.sources.symbols))
            if (declaration !== peerTarget.lookupTag.toSymbol(session, input.sources.symbols)) {
                return CfirExtendMemberPeerFacts(
                    owner,
                    peer,
                    CfirExtendMemberPeerDisposition.EXCLUDE,
                    emptyList(),
                    emptyList(),
                    emptyList(),
                )
            }
        } else if (ownerTarget::class != peerTarget::class) {
            return CfirExtendMemberPeerFacts(owner, peer, CfirExtendMemberPeerDisposition.EXCLUDE, emptyList(), emptyList(), emptyList())
        }
        val normalizer = CfirExtendTypeSemanticNormalizer(owner, input)

        fun semantic(type: ConeCangJieType) =
            CfirExtendInheritedInterfaceSemantic(type.classIdOrPrimitiveClassId, normalizer.semanticKeyOrNull(type))

        fun interfaces(types: List<ConeCangJieType>) =
            types.map(::expand).filter { type ->
                type is ConeLookupTagBasedType && type.lookupTag.toSymbol(session, input.sources.symbols)?.cfir is CfirInterface
            }
        var owners = interfaces(input.ownerInterfaces)
        val peers = interfaces(input.peerInterfaces)
        val ownerArgs = ownerTarget.declarationTypeArguments()
        val peerArgs = peerTarget.declarationTypeArguments()
        if (ownerArgs.size == peerArgs.size) {
            ownerArgs.indices.forEach { index ->
                val mapping =
                    prepareExtendMemberTypeMapping(
                        session,
                        ownerArgs[index].type,
                        peerArgs[index].type,
                        input.sources.symbols,
                        input.aliasExpansion,
                    )
                val step = createTypeSubstitutorByTypeConstructor(mapping, session.typeContext, false)
                owners = owners.map { step.substituteOrSelf(it) }
            }
        }
        // 先完成原 alias/参数投影与语义键，依赖读取仍由本次调用登记；命中不缓存文件可见性或适用性。
        val ownerSemantics = owners.map(::semantic)
        val peerSemantics = peers.map(::semantic)
        val comparisonTypes = owners + peers + ownerTarget + peerTarget
        val parameterBounds = comparisonParameterBounds(comparisonTypes)
        val comparison =
            PeerComparisonInput(
                input.sources,
                input.structuralProvider,
                peerTypeEnvironment(input.sources),
                ownerTarget,
                peerTarget,
                owners,
                peers,
                ownerSemantics,
                peerSemantics,
                parameterBounds,
            )
        val pair = owner to peer
        completedPeerComparisons[pair]?.takeIf { it.input == comparison }?.let { return it.facts }
        val relations =
            owners.map { left ->
                peers.map { right ->
                    val equal = AbstractTypeChecker.equalTypes(session.typeContext, left, right)
                    CfirExtendMemberPeerRelation(
                        equal,
                        !equal && AbstractTypeChecker.isSubtypeOf(session.typeContext, right, left),
                        !equal && AbstractTypeChecker.isSubtypeOf(session.typeContext, left, right),
                    )
                }
            }
        val facts = CfirExtendMemberPeerFacts(owner, peer, null, ownerSemantics, peerSemantics, relations)
        // 父图在 subtype 查询期间可能首次发布新来源，旧输入不能登记为当前完成产品。
        if (comparison.environment == peerTypeEnvironment(input.sources) && parameterBounds == comparisonParameterBounds(comparisonTypes)) {
            completedPeerComparisons[pair] = CompletedPeerComparison(comparison, facts)
        }
        return facts
    }

    override fun extendMemberPeerDecision(facts: CfirExtendMemberPeerFacts): CfirExtendMemberPeerDecision {
        facts.initialDisposition?.let { return CfirExtendMemberPeerDecision(it) }
        fun undecidable(chains: List<List<Pair<CfirExtendInheritedInterfaceSemantic, CfirExtendInheritedInterfaceSemantic>>>) =
            CfirExtendMemberPeerDecision(CfirExtendMemberPeerDisposition.UNDECIDABLE,
                CfirExtendMemberPeerConflictWitness(facts.ownerInterfaces, facts.peerInterfaces,
                    java.util.Collections.unmodifiableList(chains.map { chain -> CfirExtendMemberPeerConflictChain(
                        java.util.Collections.unmodifiableList(chain.map { (sub, superType) -> CfirExtendMemberPeerConflictRelation(sub, superType) })) })))
        var previousSkip: Boolean? = null
        var previousRelation: Pair<CfirExtendInheritedInterfaceSemantic, CfirExtendInheritedInterfaceSemantic>? = null
        for ((i, ownerInterface) in facts.ownerInterfaces.withIndex()) {
            var sub: CfirExtendInheritedInterfaceSemantic? = null
            var superType: CfirExtendInheritedInterfaceSemantic? = null
            for ((j, peerInterface) in facts.peerInterfaces.withIndex()) {
                val relation = facts.relations[i][j]
                if (relation.equal) continue
                if (relation.peerSubtypeOfOwner) sub = peerInterface
                if (relation.ownerSubtypeOfPeer) superType = peerInterface
            }
            if (sub != null && superType != null) return undecidable(listOf(listOf(sub to ownerInterface, ownerInterface to superType)))
            if (sub == null && superType == null) continue
            val skip = sub != null
            val relation = if (skip) checkNotNull(sub) to ownerInterface else ownerInterface to checkNotNull(superType)
            if (previousSkip != null && previousSkip != skip) return undecidable(listOf(listOf(checkNotNull(previousRelation)), listOf(relation)))
            previousSkip = skip
            previousRelation = relation
        }
        return CfirExtendMemberPeerDecision(if (previousSkip == true) CfirExtendMemberPeerDisposition.EXCLUDE else CfirExtendMemberPeerDisposition.INCLUDE)
    }

    private fun List<CfirInstantiatedSupertypeDescriptor>.directInterfaceTypesFrom(
        extend: CfirExtend,
        symbols: CfirSymbolProvider,
        aliasExpansion: (org.cangnova.cangjie.cfir.declarations.CfirTypeAlias) -> ConeCangJieType?,
    ): List<ConeCangJieType> = mapNotNull { descriptor ->
        val origin = descriptor.origin as? CfirInstantiatedSupertypeOrigin.Extend ?: return@mapNotNull null
        if (origin.sourceExtend !== extend || origin.propagationPath.isNotEmpty()) return@mapNotNull null
        val interfaceType = descriptor.type.fullyExpandedType(session, symbols, aliasExpansion)
        val declaration = (interfaceType as? org.cangnova.cangjie.cfir.types.ConeLookupTagBasedType)?.lookupTag?.toSymbol(session, symbols)?.cfir
        interfaceType.takeIf { declaration is CfirInterface }
    }

    /**
     * 通过同一 pairwise 实例接口判据查找不可决定的 owner/peer 顺序；该关系同时驱动
     * `EXTEND_CHECK_SEQUENCE_CANNOT_DECIDE` 报告与实例化成员 peer 的纳入决策。
     */
    override fun hasUndecidableExtendCheckSequence(declaration: Any): Boolean =
        undecidableExtendCheckSequenceConflicts(declaration).isNotEmpty()

    override fun undecidableExtendCheckSequenceConflicts(
        declaration: Any,
    ): List<CfirExtendMemberPeerSequenceConflict> {
        val owner = declaration as? CfirExtend ?: return emptyList()
        val targetKey = indexStore.targetKeyOf(owner) ?: return emptyList()
        val ownerPackage = session.extendProvider.getPackageFqName(owner)
        if (ownerPackage != null) {
            session.extendProvider.getExtendsForTarget(targetKey, ownerPackage)
        } else {
            session.extendProvider.getExtendsForTarget(targetKey)
        }
        return indexStore.modelsForTarget(targetKey).mapNotNull { model ->
            val peer = model.declaration
            if (peer === owner) return@mapNotNull null
            if (ownerPackage == null || session.extendProvider.getPackageFqName(peer) != ownerPackage) return@mapNotNull null
            extendMemberPeerDecision(owner, peer).conflictWitness?.let { witness ->
                CfirExtendMemberPeerSequenceConflict(peer, witness)
            }
        }
    }

    /**
     * 返回声明继承 interface 的语义 key。
     */
    override fun inheritedInterfaceSemanticKeysOf(declaration: Any): List<String> =
        indexStore.modelForDeclaration(declaration)?.inheritedInterfaceSemanticKeys.orEmpty()

    /**
     * 按目标 classId 查询继承 interface 的语义 key。
     */
    override fun inheritedInterfaceSemanticKeysForTarget(targetClassId: ClassId, excludingDeclaration: Any?): List<String> =
        inheritedInterfaceSemanticKeysForTarget(CfirExtendTargetKey.ClassLike(targetClassId), excludingDeclaration)

    /**
     * 按目标键查询继承 interface 的语义 key。
     */
    override fun inheritedInterfaceSemanticKeysForTarget(targetKey: CfirExtendTargetKey, excludingDeclaration: Any?): List<String> {
        return indexStore.modelsForTarget(targetKey)
            .asSequence()
            .filter { excludingDeclaration == null || it.declaration !== excludingDeclaration }
            .flatMap { it.inheritedInterfaceSemanticKeys.asSequence() }
            .toList()
    }

    /**
     * 返回 interface 中默认独立成员名称。
     */
    override fun defaultIndependentMembersOfInterface(interfaceClassId: ClassId): List<Name> =
        indexStore.defaultIndependentMembersOfInterface(interfaceClassId)

    /**
     * 返回 extend 继承接口连同传递父接口的语义列表。
     */
    override fun inheritedInterfaceClosureOf(declaration: Any): List<CfirExtendInheritedInterfaceSemantic> =
        indexStore.modelForDeclaration(declaration)?.inheritedInterfaceClosure.orEmpty()

    /**
     * 判断声明是否是目标 classId 上的第一个 extend。
     */
    override fun isFirstExtendForTarget(declaration: Any, targetClassId: ClassId): Boolean =
        indexStore.isFirstExtendForTarget(declaration, targetClassId)

    /**
     * 判断声明是否是目标键上的第一个 extend。
     */
    override fun isFirstExtendForTarget(declaration: Any, targetKey: CfirExtendTargetKey): Boolean =
        indexStore.isFirstExtendForTarget(declaration, targetKey)

    /** 递归收集父图中的接口节点；origin 与递归深度只在共享 owner 内解释。 */
    private fun collectAvailableInterfaces(
        type: ConeCangJieType,
        currentExtend: CfirExtend,
        currentPackage: FqName,
        view: CfirExtendTargetInterfaceView,
        traversalMode: CfirExtendInterfaceTraversalMode,
        normalizer: CfirExtendTypeSemanticNormalizer,
        result: MutableMap<String, CfirExtendInheritedInterfaceSemantic>,
        visiting: MutableSet<String>,
    ) {
        val visitingKey = "${traversalMode.name}:${normalizer.semanticKeyOrNull(type)}"
        if (!visiting.add(visitingKey)) return

        val descriptors = session.typeAwareSupertypeProviderOrNull
            ?.getDirectSupertypeDescriptors(type)
            .orEmpty()
        for (descriptor in descriptors) {
            val decision = descriptor.traversalDecision(
                currentExtend = currentExtend,
                currentPackage = currentPackage,
                view = view,
                traversalMode = traversalMode,
            )
            if (decision == CfirExtendInterfaceEdgeDecision.SKIP) continue

            val semanticSupertype = descriptor.type.fullyExpandedType(session)
            semanticSupertype.addInterfaceSemanticIfNeeded(normalizer, result)
            val nextTraversalMode = decision.nextTraversalMode ?: continue
            collectAvailableInterfaces(
                type = semanticSupertype,
                currentExtend = currentExtend,
                currentPackage = currentPackage,
                view = view,
                traversalMode = nextTraversalMode,
                normalizer = normalizer,
                result = result,
                visiting = visiting,
            )
        }
        visiting.remove(visitingKey)
    }

    /**
     * 把父边投影为明确的收集决策。
     *
     * 官方 duplicate 与 orphan 都使用父图，但两者的边界不同：duplicate 对同目标
     * extend 只比较直接 `inheritedTypes`，orphan 则需要展开其他包 extend 接口的
     * nominal 父接口闭包。因此这里不能再用单个 Boolean 表示“可见即递归”。
     */
    private fun CfirInstantiatedSupertypeDescriptor.traversalDecision(
        currentExtend: CfirExtend,
        currentPackage: FqName,
        view: CfirExtendTargetInterfaceView,
        traversalMode: CfirExtendInterfaceTraversalMode,
    ): CfirExtendInterfaceEdgeDecision = when (val edgeOrigin = origin) {
        is CfirInstantiatedSupertypeOrigin.Declared -> when (traversalMode) {
            CfirExtendInterfaceTraversalMode.TARGET_ROOT -> when (view) {
                CfirExtendTargetInterfaceView.DUPLICATE_BASELINE ->
                    CfirExtendInterfaceEdgeDecision.INCLUDE_AND_RECURSE_DUPLICATE_NOMINAL

                CfirExtendTargetInterfaceView.ORPHAN_BASELINE ->
                    CfirExtendInterfaceEdgeDecision.INCLUDE_AND_RECURSE_DECLARED_ONLY
            }

            CfirExtendInterfaceTraversalMode.DUPLICATE_NOMINAL_CLOSURE ->
                CfirExtendInterfaceEdgeDecision.INCLUDE_AND_RECURSE_DUPLICATE_NOMINAL

            CfirExtendInterfaceTraversalMode.DECLARED_ONLY_CLOSURE ->
                CfirExtendInterfaceEdgeDecision.INCLUDE_AND_RECURSE_DECLARED_ONLY
        }

        is CfirInstantiatedSupertypeOrigin.Extend -> {
            if (edgeOrigin.sourceExtend === currentExtend) {
                CfirExtendInterfaceEdgeDecision.SKIP
            } else {
                when (view) {
                    CfirExtendTargetInterfaceView.DUPLICATE_BASELINE -> when (traversalMode) {
                        CfirExtendInterfaceTraversalMode.TARGET_ROOT -> {
                            if (edgeOrigin.propagationPath.isEmpty()) {
                                CfirExtendInterfaceEdgeDecision.INCLUDE_ONLY
                            } else {
                                /* 传播边由 declared superclass 路径回到真实 owner 处收集。 */
                                CfirExtendInterfaceEdgeDecision.SKIP
                            }
                        }

                        CfirExtendInterfaceTraversalMode.DUPLICATE_NOMINAL_CLOSURE -> {
                            if (edgeOrigin.propagationPath.isEmpty()) {
                                CfirExtendInterfaceEdgeDecision.INCLUDE_AND_RECURSE_DUPLICATE_NOMINAL
                            } else {
                                CfirExtendInterfaceEdgeDecision.SKIP
                            }
                        }

                        CfirExtendInterfaceTraversalMode.DECLARED_ONLY_CLOSURE ->
                            CfirExtendInterfaceEdgeDecision.SKIP
                    }

                    CfirExtendTargetInterfaceView.ORPHAN_BASELINE -> when (traversalMode) {
                        CfirExtendInterfaceTraversalMode.TARGET_ROOT -> {
                            if (edgeOrigin.declarationPackage != currentPackage) {
                                CfirExtendInterfaceEdgeDecision.INCLUDE_AND_RECURSE_DECLARED_ONLY
                            } else {
                                CfirExtendInterfaceEdgeDecision.SKIP
                            }
                        }

                        CfirExtendInterfaceTraversalMode.DUPLICATE_NOMINAL_CLOSURE,
                        CfirExtendInterfaceTraversalMode.DECLARED_ONLY_CLOSURE,
                        -> CfirExtendInterfaceEdgeDecision.SKIP
                    }
                }
            }
        }
    }

    /** 将接口父节点投影到 extend 规则的稳定语义表示。 */
    private fun ConeCangJieType.addInterfaceSemanticIfNeeded(
        normalizer: CfirExtendTypeSemanticNormalizer,
        result: MutableMap<String, CfirExtendInheritedInterfaceSemantic>,
    ) {
        val classId = classIdOrPrimitiveClassId ?: return
        val hasInterfaceShape = (this as? ConeClassLikeType)?.isInterface == true
        if (!hasInterfaceShape) {
            val declaration = (session.symbolProvider.getClassLikeSymbolByClassId(classId) as? CfirClassLikeSymbol<*>)
                ?.cfir
            if (declaration !is CfirInterface) return
        }
        val semanticKey = normalizer.semanticKeyOrNull(this)
        result.putIfAbsent(
            semanticKey,
            CfirExtendInheritedInterfaceSemantic(classId, semanticKey),
        )
    }

    /** 父图递归所处的官方语义投影。 */
    private enum class CfirExtendInterfaceTraversalMode {
        /** 当前 extend 的目标类型根节点。 */
        TARGET_ROOT,

        /** duplicate 的 nominal 父图闭包，包含该 nominal 类型自身的 extend 接口。 */
        DUPLICATE_NOMINAL_CLOSURE,

        /** 只沿声明父边展开的 nominal 接口闭包。 */
        DECLARED_ONLY_CLOSURE,
    }

    /** 单条父边的收集与递归决策。 */
    private enum class CfirExtendInterfaceEdgeDecision(
        val nextTraversalMode: CfirExtendInterfaceTraversalMode?,
    ) {
        /** 当前规则不消费该边。 */
        SKIP(null),

        /** 只收集该边指向的直接接口。 */
        INCLUDE_ONLY(null),

        /** 收集该边，并按 duplicate nominal 语义继续展开。 */
        INCLUDE_AND_RECURSE_DUPLICATE_NOMINAL(CfirExtendInterfaceTraversalMode.DUPLICATE_NOMINAL_CLOSURE),

        /** 收集该边，并仅沿 nominal 声明父边继续展开。 */
        INCLUDE_AND_RECURSE_DECLARED_ONLY(CfirExtendInterfaceTraversalMode.DECLARED_ONLY_CLOSURE),
    }
}
