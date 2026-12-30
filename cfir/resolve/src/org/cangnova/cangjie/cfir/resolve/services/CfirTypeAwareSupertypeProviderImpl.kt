/*
 * Copyright 2026 LinQingYing. and contributors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * The use of this source code is governed by the Apache License 2.0,
 * which allows users to freely use, modify, and distribute the code,
 * provided they adhere to the terms of the license.
 *
 * The software is provided "as-is", and the authors are not responsible for
 * any damages or issues arising from its use.
 *
 */

package org.cangnova.cangjie.cfir.resolve.services

import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.CfirTypeAlias
import org.cangnova.cangjie.cfir.declarations.isInReferenceCycle
import org.cangnova.cangjie.cfir.declarations.util.expandedConeType
import org.cangnova.cangjie.cfir.resolve.CfirTypeResolutionConfiguration
import org.cangnova.cangjie.cfir.resolve.SupertypeSupplier
import org.cangnova.cangjie.cfir.resolve.expandedConeTypeWithEnsuredPhase
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.resolve.fullyExpandedTypeUsingAbbreviation
import org.cangnova.cangjie.cfir.resolve.isReferenceCycleTarget
import org.cangnova.cangjie.cfir.resolve.providers.CfirDirectSupertypeProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirExtendProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirInstantiatedSupertypeDescriptor
import org.cangnova.cangjie.cfir.resolve.providers.CfirInstantiatedSupertypeOrigin
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirTypeAwareSupertypeInputDependency
import org.cangnova.cangjie.cfir.resolve.providers.CfirTypeAwareSupertypeInputRevision
import org.cangnova.cangjie.cfir.resolve.providers.CfirTypeAwareSupertypeInputStamp
import org.cangnova.cangjie.cfir.resolve.providers.CfirTypeAwareSupertypeProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirTypeAwareSupertypeSources
import org.cangnova.cangjie.cfir.resolve.providers.classifyDeclaredSupertype
import org.cangnova.cangjie.cfir.resolve.providers.createExtendDeclarationSubstitution
import org.cangnova.cangjie.cfir.resolve.providers.isExtendSuperTypeRefPredicateVisible
import org.cangnova.cangjie.cfir.resolve.providers.ordinaryMemberSupertypeOrNull
import org.cangnova.cangjie.cfir.resolve.providers.ordinarySupertypeTypeOrNull
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor
import org.cangnova.cangjie.cfir.resolve.substitution.createTypeSubstitutorByTypeConstructor
import org.cangnova.cangjie.cfir.resolve.toSymbol
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.directSupertypeProviderOrNull
import org.cangnova.cangjie.cfir.session.extendProvider
import org.cangnova.cangjie.cfir.session.typeAwareSupertypeProviderOrNull
import org.cangnova.cangjie.cfir.session.typeResolver
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirInterfaceSymbol
import org.cangnova.cangjie.cfir.symbols.ConeClassLikeLookupTagWithFixedSymbol
import org.cangnova.cangjie.cfir.symbols.ConeClassifierLookupTagWithFixedSymbol
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
import org.cangnova.cangjie.cfir.symbols.toLookupTag
import org.cangnova.cangjie.cfir.toCfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.*
import org.cangnova.cangjie.type.model.TypeConstructorMarker
import java.util.concurrent.ConcurrentHashMap

/**
 * 为类型系统提供“具体类型 -> 已实例化父类型”的统一入口。
 *
 * 设计要点：
 * 1. declared supertype 和 extend supertype 都在这里汇总，类型比较不再直接依赖 ClassId 图。
 * 2. extend 的匹配与实例化基于当前 concrete type，因此泛型 extend 不会丢失 use-site 实参。
 * 3. extend 接口会沿 superclass 链继续传播，和官方编译器 `GetAllExtendInterfaceTy` 的语义保持一致。
 */
class CfirTypeAwareSupertypeProviderImpl private constructor(
    /**
     * 当前解析会话。
     */
    private val session: CfirSession,
    private val boundSources: CfirTypeAwareSupertypeSources?,
) : CfirTypeAwareSupertypeProvider {
    constructor(session: CfirSession) : this(session, null)

    private val sourceProviders = mutableMapOf<CfirTypeAwareSupertypeSources, CfirTypeAwareSupertypeProviderImpl>()

    /** 实际读取的 Source 声明拥有图；use-site 的图版本不能代替 refinement 声明的原图版本。 */
    private val declarationSessions = linkedSetOf<CfirSession>()

    /** 只在新增 ownerSession 时发布的不可变快照，避免高频读取 `inputStamp` 反复加锁拷贝。 */
    @Volatile
    private var declarationSessionsSnapshot: List<CfirSession> = emptyList()

    /** 另一直接图是显式父边查询源；默认 session 图保留既有声明 AST 生产合同。 */
    private val declaredFromGraph = boundSources != null && boundSources.directSupertypes !== session.directSupertypeProviderOrNull

    private fun recordDeclarationSession(ownerSession: CfirSession) {
        val snapshot = declarationSessionsSnapshot
        for (i in snapshot.indices) {
            if (snapshot[i] === ownerSession) return
        }
        synchronized(declarationSessions) {
            if (declarationSessions.add(ownerSession)) {
                declarationSessionsSnapshot = ArrayList(declarationSessions)
            }
        }
    }

    private class CachedInputStamp(
        val stamp: CfirTypeAwareSupertypeInputStamp,
        val symbols: CfirSymbolProvider,
        val extends: CfirExtendProvider?,
        val graph: CfirDirectSupertypeProvider,
        val extendModCount: Long?,
        val graphModCount: Long,
        val canonicalSymbols: CfirSymbolProvider,
        val canonicalExtends: CfirExtendProvider?,
        val canonicalGraph: CfirDirectSupertypeProvider?,
        val canonicalExtendModCount: Long?,
        val canonicalGraphModCount: Long?,
        val canonicalProvider: CfirTypeAwareSupertypeProvider?,
        val canonicalStamp: CfirTypeAwareSupertypeInputStamp?,
        val declSessions: List<CfirSession>,
        val declSymbols: Array<CfirSymbolProvider>,
        val declGraphs: Array<CfirDirectSupertypeProvider>,
        val declGraphModCounts: LongArray,
    )

    @Volatile
    private var lastCachedStamp: CachedInputStamp? = null

    init {
        val graph = if (boundSources == null) session.directSupertypeProviderOrNull else boundSources.directSupertypes
        checkNotNull(graph) {
            "Type-aware supertypes require the registered completed source-publication graph"
        }
    }

    private fun currentSources(): CfirTypeAwareSupertypeSources = if (boundSources == null) {
        CfirTypeAwareSupertypeSources(session, session.symbolProvider, session.extendProvider, session.directSupertypeProviderOrNull)
    } else boundSources

    override fun forSources(sources: CfirTypeAwareSupertypeSources): CfirTypeAwareSupertypeProvider {
        require(sources.session === session) { "Type-aware input sources belong to a different type context" }
        if (sources == currentSources()) return this
        return synchronized(sourceProviders) {
            sourceProviders.getOrPut(sources) { CfirTypeAwareSupertypeProviderImpl(session, sources) }
        }
    }

    /** 结构父图始终读取这些真实来源；不受某次 scope 禁止直接 extend 成员的开关影响。 */
    override val inputStamp: CfirTypeAwareSupertypeInputStamp
        get() {
            val bound = boundSources
            val symbols = bound?.symbols ?: session.symbolProvider
            val extends = bound?.extends ?: session.extendProvider
            val graph =
                checkNotNull(if (bound == null) session.directSupertypeProviderOrNull else bound.directSupertypes) {
                    "The completed source-publication graph cannot be removed from a live semantic session"
                }
            val extendMod = extends?.modificationCount
            val graphMod = graph.modificationCount
            val canonicalSymbols = session.symbolProvider
            val canonicalExtends = session.extendProvider
            val canonicalGraph = session.directSupertypeProviderOrNull
            val canonicalExtendMod = canonicalExtends?.modificationCount
            val canonicalGraphMod = canonicalGraph?.modificationCount
            val canonical = session.typeAwareSupertypeProviderOrNull
            val canonicalStamp = if (canonical != null && canonical !== this) canonical.inputStamp else null
            val declSessions = declarationSessionsSnapshot

            val cached = lastCachedStamp
            if (cached != null &&
                cached.symbols === symbols &&
                cached.extends === extends &&
                cached.graph === graph &&
                cached.extendModCount == extendMod &&
                cached.graphModCount == graphMod &&
                cached.canonicalSymbols === canonicalSymbols &&
                cached.canonicalExtends === canonicalExtends &&
                cached.canonicalGraph === canonicalGraph &&
                cached.canonicalExtendModCount == canonicalExtendMod &&
                cached.canonicalGraphModCount == canonicalGraphMod &&
                cached.canonicalProvider === canonical &&
                cached.canonicalStamp === canonicalStamp &&
                cached.declSessions === declSessions
            ) {
                var declMatched = true
                for (i in declSessions.indices) {
                    val ownerSession = declSessions[i]
                    val ownerGraph =
                        checkNotNull(ownerSession.directSupertypeProviderOrNull) {
                            "An original Source supertype provider was removed"
                        }
                    if (ownerSession.symbolProvider !== cached.declSymbols[i] ||
                        ownerGraph !== cached.declGraphs[i] ||
                        ownerGraph.modificationCount != cached.declGraphModCounts[i]
                    ) {
                        declMatched = false
                        break
                    }
                }
                if (declMatched) return cached.stamp
            }

            val sources = bound ?: CfirTypeAwareSupertypeSources(session, symbols, extends, graph)
            val revision = CfirTypeAwareSupertypeInputRevision(extendMod, graphMod, 0L)
            val canonicalSources = CfirTypeAwareSupertypeSources(session, canonicalSymbols, canonicalExtends, canonicalGraph)
            val dependencies =
                linkedSetOf(
                    CfirTypeAwareSupertypeInputDependency(
                        null,
                        canonicalSources,
                        CfirTypeAwareSupertypeInputRevision(canonicalExtendMod, canonicalGraphMod, 0L),
                    ),
                )
            if (canonical != null && canonical !== this && canonicalStamp != null) {
                dependencies += CfirTypeAwareSupertypeInputDependency(canonical, canonicalStamp.sources, canonicalStamp.revision)
                dependencies += canonicalStamp.dependencies
            }
            val declCount = declSessions.size
            val declSymbols = arrayOfNulls<CfirSymbolProvider>(declCount)
            val declGraphs = arrayOfNulls<CfirDirectSupertypeProvider>(declCount)
            val declGraphModCounts = LongArray(declCount)
            for (i in 0 until declCount) {
                val ownerSession = declSessions[i]
                val ownerSymbols = ownerSession.symbolProvider
                val ownerGraph =
                    checkNotNull(ownerSession.directSupertypeProviderOrNull) {
                        "An original Source supertype provider was removed"
                    }
                val ownerGraphMod = ownerGraph.modificationCount
                declSymbols[i] = ownerSymbols
                declGraphs[i] = ownerGraph
                declGraphModCounts[i] = ownerGraphMod
                val ownerSources = CfirTypeAwareSupertypeSources(ownerSession, ownerSymbols, null, ownerGraph)
                dependencies +=
                    CfirTypeAwareSupertypeInputDependency(
                        null,
                        ownerSources,
                        CfirTypeAwareSupertypeInputRevision(null, ownerGraphMod, 0L),
                    )
            }
            val stamp = CfirTypeAwareSupertypeInputStamp(sources, revision, dependencies)
            @Suppress("UNCHECKED_CAST")
            lastCachedStamp =
                CachedInputStamp(
                    stamp = stamp,
                    symbols = symbols,
                    extends = extends,
                    graph = graph,
                    extendModCount = extendMod,
                    graphModCount = graphMod,
                    canonicalSymbols = canonicalSymbols,
                    canonicalExtends = canonicalExtends,
                    canonicalGraph = canonicalGraph,
                    canonicalExtendModCount = canonicalExtendMod,
                    canonicalGraphModCount = canonicalGraphMod,
                    canonicalProvider = canonical,
                    canonicalStamp = canonicalStamp,
                    declSessions = declSessions,
                    declSymbols = declSymbols as Array<CfirSymbolProvider>,
                    declGraphs = declGraphs as Array<CfirDirectSupertypeProvider>,
                    declGraphModCounts = declGraphModCounts,
                )
            return stamp
        }

    /**
     * 具体类型到来源保留父边列表的按代无锁缓存状态。
     *
     * 类型系统的去重父类型视图由该缓存投影得到，禁止反向用去重类型重建成员来源。
     * 类型系统可能在 EXTENSIONS 阶段之前查询父类型；索引 rebuild 后通过切换整个状态对象整体失效。
     */
    private class SupertypeCacheState(
        val stamp: CfirTypeAwareSupertypeInputStamp,
        val map: ConcurrentHashMap<ConeCangJieType, List<CfirInstantiatedSupertypeDescriptor>> = ConcurrentHashMap(),
    )

    @Volatile
    private var cacheState: SupertypeCacheState? = null
    private val cacheLock = Any()

    /**
     * 当前调用栈上正在计算直接父类型的类型集合。
     *
     * 父类型计算本身是可重入的：官方 `TypeManager::GetAllExtendInterfaceTyHelper`
     * 在收集 extend 接口之前先用 `CheckGenericDeclInstantiation` 求值 extend 的 where 约束，
     * 后者再调用 `IsSubtype`，而子类型判定又会回来查询父类型。递归只发生在同一调用栈内，
     * 因此用线程封闭状态记录“计算中”标记，既能覆盖所有调用入口，
     * 又不改变缓存的并发安全语义。
     */
    private val computingSupertypes: ThreadLocal<MutableSet<ConeCangJieType>> =
        ThreadLocal.withInitial { linkedSetOf() }

    /**
     * 获取具体类型的直接父类型列表。
     *
     * 已完成计算的类型仍然优先返回缓存结果；只有在对“计算中”的类型重入时，
     * 才按最小不动点返回空父类型列表，即“该 extend 在这条回边上不贡献自己的接口”。
     * 这与官方 `TypeManager::IsSubtype` 先把 `(leaf, root, ...)` 以 `false`
     * 预置进 `subtypeCache`、再用真实结果覆盖的做法语义一致。
     */
    override fun getDirectSupertypeDescriptors(type: ConeCangJieType): List<CfirInstantiatedSupertypeDescriptor> {
        while (true) {
            val revision = inputStamp
            val state = ensureCacheFreshState(revision)
            state.map[type]?.let { return it }

            val semanticType = expandForSources(type)
            val computingTypes = computingSupertypes.get()
            if (semanticType.isSupertypeComputationReentry(computingTypes)) return emptyList()

            computingTypes += semanticType
            val computed =
                try {
                    computeDirectSupertypeDescriptors(semanticType)
                } finally {
                    computingTypes -= semanticType
                }

            // 正规解析回调可能发布新的完成图；跨代结果重新计算，不能写入新代缓存。
            val afterState = ensureCacheFreshState(inputStamp)
            if (afterState.stamp != revision) continue
            return afterState.map.putIfAbsent(type, computed) ?: computed
        }
    }

    /**
     * 官方赋值/子类型谓词视图的直接父类型投影。
     *
     * 与 [getDirectSupertypes] 的唯一差异：接口类型中仍残留 extend 类型形参的
     * extend 边（官方 `TypeManager::HasExtendInterfaceTyHelper` 的 direct-TyVar-only
     * 映射规则下无法实例化的边）不参与本视图。成员查找、可达性遍历与 match 绑定
     * 消费的 [getDirectSupertypes] 保持完整结构化语义。
     */
    override fun getPredicateSupertypes(type: ConeCangJieType): List<ConeCangJieType> =
        getDirectSupertypeDescriptors(type).mapNotNull { descriptor ->
            when (val origin = descriptor.origin) {
                is CfirInstantiatedSupertypeOrigin.Extend -> descriptor.type.takeIf { origin.predicateVisible }
                else -> descriptor.type
            }
        }.distinct()

    /**
     * 判断当前类型是否构成对进行中父类型计算的递归回边。
     *
     * 判定分两级，命中任意一级都视为重入，从而在该回边上取最小不动点（空父类型列表）：
     *
     * 1. 精确回边：结构完全相同的类型再次进入。`class A<X>` 配合
     *    `extend<V> A<V> <: I where V <: I` 与 `T <: A<T>` 就是这种形状：
     *    计算 `A<T>` 的父类型要求 `T <: I`，而 `T` 的唯一上界又是 `A<T>`，
     *    于是重新查询 `A<T>`。官方编译器在这里读到的正是预置的 `false`。
     * 2. 膨胀回边：类型构造器相同，且新查询把某个进行中的类型整体包含为真子项。
     *    这类回边每层都生成结构更大的类型，精确相等永远不会再次成立，
     *    是唯一可能让“计算中”键空间无界增长的形状，必须一并截断。
     *    截断不会改变不动点：这条更大的查询要成立，仍必须在下一层回来判定被包含的进行中类型，
     *    那一步会命中第 1 级，同样得到“不贡献”。
     *
     * 反过来，构造器相同但结构更小或互不包含的实例化必须照常计算：官方 `subtypeCache`
     * 以完整实参类型（而非类型构造器）为键，若只按构造器截断，
     * 计算 `A<A<B>>` 期间对 `A<B>` 的查询会被误判为重入，
     * 从而把官方判定为成立的 `A<A<B>> <: I` 错误地变成不成立。
     *
     * 终止性：固定任一类型构造器，其嵌套查询链上的类型两两不等（第 1 级），
     * 且后出现的类型不包含先出现的类型（第 2 级）。链上所有类型都由当前程序中有限的
     * 源码类型表达式经代换得到，而代换引起结构增长的唯一形状就是
     * “把进行中的类型代入它自身的上界”，已被第 2 级截断，因此嵌套链必然有限。
     */
    private fun ConeCangJieType.isSupertypeComputationReentry(
        computingTypes: Set<ConeCangJieType>,
    ): Boolean {
        if (computingTypes.isEmpty()) return false
        val queriedType = this
        val classifierKey = queriedType.expandedExtendTargetKey
        return computingTypes.any { computingType ->
            computingType == queriedType ||
                    classifierKey != null &&
                    computingType.expandedExtendTargetKey == classifierKey &&
                    queriedType.contains { nestedType -> nestedType == computingType }
        }
    }

    /**
     * 根据 session 级 extend 索引版本清理本地父类型缓存。
     */
    private fun ensureCacheFreshState(revision: CfirTypeAwareSupertypeInputStamp): SupertypeCacheState {
        val current = cacheState
        if (current != null && current.stamp === revision) return current
        synchronized(cacheLock) {
            val locked = cacheState
            if (locked != null && locked.stamp == revision) return locked
            return SupertypeCacheState(revision).also { cacheState = it }
        }
    }

    /**
     * 计算已完全展开的语义类型的声明父类型与 extend 父类型。
     *
     * typealias 展开由 [getDirectSupertypeDescriptors] 统一完成，保证“计算中”标记与这里消费的
     * 是同一份语义类型，别名拼写不会绕开递归回边判定。
     */
    private fun computeDirectSupertypeDescriptors(
        semanticType: ConeCangJieType,
    ): List<CfirInstantiatedSupertypeDescriptor> {
        if (!semanticType.isSupportedClassifierType()) return emptyList()

        val declaredSupertypes = resolveDeclaredDirectSupertypeDescriptors(semanticType)
        val effectiveExtendSupertypes = collectEffectiveExtendSupertypeDescriptors(
            type = semanticType,
            visited = linkedSetOf(),
            propagationPath = emptyList(),
        )

        if (declaredSupertypes.isEmpty() && effectiveExtendSupertypes.isEmpty()) return emptyList()
        return buildList {
            addAll(declaredSupertypes)
            addAll(effectiveExtendSupertypes)
        }.distinctBy { descriptor -> descriptor.type to descriptor.origin }
    }

    /**
     * 解析声明头中写出的直接父类型，并代入 use-site 类型实参。
     */
    private fun resolveDeclaredDirectSupertypeDescriptors(type: ConeCangJieType): List<CfirInstantiatedSupertypeDescriptor> {
        val declaration = resolveClassLikeDeclaration(type) ?: return emptyList()
        val substitutor = declaration.createDeclarationSubstitutor(type)

        val refs =
            if (declaredFromGraph) {
                checkNotNull(checkNotNull(currentSources().directSupertypes).getCompletedSupertypeProduct(declaration.symbol)) {
                    "The selected supertype source has no completed product for ${declaration.symbol}"
                }.declaredSuperTypes.map { it.typeRef }
            } else if (declaration.origin.fromSource) {
                val ownerSession = declaration.moduleData.session
                val ownerGraph =
                    checkNotNull(ownerSession.directSupertypeProviderOrNull) {
                        "A Source declaration requires its original completed supertype source"
                    }
                recordDeclarationSession(ownerSession)
                checkNotNull(ownerGraph.getCompletedSupertypeProduct(declaration.symbol)) {
                    "The original Source declaration has no completed supertype product: ${declaration.symbol}"
                }.superTypeRefs
            } else {
                declaration.superTypeRefs
            }
        val declaredSupertypes =
            refs.mapNotNull { superTypeRef ->
                val semanticType =
                    superTypeRef.ordinaryMemberSupertypeOrNull(
                        declaration,
                        session,
                        ::expandForSources,
                        symbolProvider,
                        ::isCycleTargetForSources,
                    ) ?: return@mapNotNull null
                CfirInstantiatedSupertypeDescriptor(
                    type = substitutor?.substituteOrSelf(semanticType) ?: semanticType,
                    provenanceType = semanticType,
                    origin = CfirInstantiatedSupertypeOrigin.Declared(superTypeRef),
                )
            }
        return declaredSupertypes
    }

    /**
     * 递归收集当前类型及其 superclass 链上所有可继承的 extend 接口。
     *
     * 这里只传播 extend 接口，不展开 superclass 自身的 declared supertype，
     * 避免把“普通名义继承”与“extend 注入接口”这两层语义混在一起。
     */
    private fun collectEffectiveExtendSupertypeDescriptors(
        type: ConeCangJieType,
        visited: MutableSet<ConeCangJieType>,
        propagationPath: List<CfirTypeRef>,
    ): List<CfirInstantiatedSupertypeDescriptor> {
        if (!visited.add(type)) return emptyList()

        val result = mutableListOf<CfirInstantiatedSupertypeDescriptor>()
        result += resolveDirectExtendSupertypeDescriptors(type, propagationPath)

        if (!type.shouldInheritExtendsFromSuperclassChain()) {
            return result
        }

        for (supertype in resolveDeclaredDirectSupertypeDescriptors(type)) {
            if (!supertype.type.shouldParticipateInSuperclassExtendPropagation()) continue
            val nextPropagationPath = when (val origin = supertype.origin) {
                is CfirInstantiatedSupertypeOrigin.Declared -> propagationPath + origin.sourceTypeRef
                is CfirInstantiatedSupertypeOrigin.Extend -> error(
                    "Declared-supertype traversal produced an extend edge: $supertype",
                )
            }
            result += collectEffectiveExtendSupertypeDescriptors(
                type = supertype.type,
                visited = visited,
                propagationPath = nextPropagationPath,
            )
        }

        return result
    }

    /**
     * 解析当前类型直接匹配到的 extend 父类型。
     */
    private fun resolveDirectExtendSupertypeDescriptors(
        type: ConeCangJieType,
        propagationPath: List<CfirTypeRef>,
    ): List<CfirInstantiatedSupertypeDescriptor> {
        val extends = resolveExtends(type)
        if (extends.isEmpty()) return emptyList()

        return extends.flatMap { extend ->
            instantiateExtendSupertypeDescriptors(extend, type, propagationPath)
        }
    }

    /**
     * 将 extend 声明中的父类型按具体接收者类型实例化。
     */
    private fun instantiateExtendSupertypeDescriptors(
        extend: CfirExtend,
        concreteType: ConeCangJieType,
        propagationPath: List<CfirTypeRef>,
    ): List<CfirInstantiatedSupertypeDescriptor> {
        val targetPattern = resolveExtendTypeRef(extend, extend.extendedTypeRef).coneType
        val substitutor = createExtendDeclarationSubstitution(
            session = session,
            extend = extend,
            targetPattern = targetPattern,
            concreteReceiverType = concreteType,
            symbolProvider = symbolProvider,
            expandedConeType = ::expandedAliasForSources,
        )?.substitutor ?: return emptyList()
        return extend.superTypeRefs.mapNotNull { superTypeRef ->
            val resolvedRef = resolveExtendTypeRef(extend, superTypeRef)
            val coneType = resolvedRef.classifyDeclaredSupertype(::expandForSources).ordinarySupertypeTypeOrNull()
                ?: return@mapNotNull null
            if (!coneType.isInterface || isCycleTargetForSources(coneType)) return@mapNotNull null
            CfirInstantiatedSupertypeDescriptor(
                type = substitutor.substituteOrSelf(coneType),
                provenanceType = coneType,
                origin = CfirInstantiatedSupertypeOrigin.Extend(
                    sourceExtend = extend,
                    declarationPackage = requireNotNull(checkNotNull(extendProvider).getPackageFqName(extend)) {
                        "Extend declaration package is not indexed: ${extend.symbol}"
                    },
                    sourceTypeRef = superTypeRef,
                    propagationPath = propagationPath,
                    predicateVisible = isExtendSuperTypeRefPredicateVisible(
                        session = session,
                        extend = extend,
                        targetPattern = targetPattern,
                        concreteReceiverType = concreteType,
                        superTypeRefType = coneType,
                        symbolProvider = symbolProvider,
                        expandedConeType = ::expandedAliasForSources,
                    ),
                ),
            )
        }
    }

    /**
     * LL source session 可能在 EXTENSIONS 阶段原地替换 extend typeRef 之前查询类型感知父类型。
     *
     * provider 层消费的仍然是同一份 extend 语义，因此未解析的 extend typeRef 要通过当前
     * session 的 typeResolver，并以 extend 声明作为 top container 解析。
     */
    private fun resolveExtendTypeRef(
        extend: CfirExtend,
        typeRef: CfirTypeRef,
    ): CfirResolvedTypeRef {
        if (typeRef is CfirResolvedTypeRef) return typeRef
        check(boundSources == null) { "A specialized supertype source must publish resolved extend headers" }

        return session.typeResolver.resolveType(
            typeRef = typeRef,
            configuration = CfirTypeResolutionConfiguration.EMPTY
                .withTopContainer(extend)
                .withAdditionalTypeParameters(extend.typeParameters),
            areBareTypesAllowed = false,
            isOperandOfIsOperator = false,
            resolveDeprecations = false,
            supertypeSupplier = SupertypeSupplier.Default,
        ).type.toCfirResolvedTypeRef(typeRef.source, typeRef).also {
            it.replaceAnnotations(typeRef.annotations)
        }
    }

    /**
     * 查询当前类型可匹配的 extend 声明。
     */
    private fun resolveExtends(type: ConeCangJieType): List<CfirExtend> {
        val provider = extendProvider ?: return emptyList()
        return when (type) {
            is ConeIdealLiteralType -> type.idealExtendLookupTypes
                .flatMap { provider.getExtendsForBuiltinType(it.kind) }
                .distinct()
            is ConePrimitiveType -> provider.getExtendsForBuiltinType(type.kind)
            else -> {
                val targetKey = type.expandedExtendTargetKey ?: return emptyList()
                provider.getExtendsForTarget(targetKey)
            }
        }
    }

    /**
     * 解析类型对应的 class-like 声明。
     */
    private fun resolveClassLikeDeclaration(type: ConeCangJieType): CfirClassDeclaration? {
        val symbol = if (type is ConeClassifierType) when (val tag = type.lookupTag) {
            is ConeClassLikeLookupTagWithFixedSymbol -> tag.symbol
            is ConeClassifierLookupTagWithFixedSymbol -> tag.symbol
            is ConeClassLikeLookupTag -> symbolProvider.getClassLikeSymbolByClassId(tag.classId)
            else -> error("Unknown classifier lookup tag in the selected supertype source: $tag")
        } else {
            val classId = type.classIdOrPrimitiveClassId ?: return null
            symbolProvider.getClassLikeSymbolByClassId(classId)
        } ?: return null
        if (!symbol.isBound) return null

        symbol.lazyResolveToPhase(CfirResolvePhase.SUPER_TYPES)
        return symbol.cfir as? CfirClassDeclaration
    }

    /** 父边过滤观察其目标的同代发布结论；目标图也是本次 typed 产品的独立依赖。 */
    private fun isCycleTargetForSources(type: ConeCangJieType): Boolean {
        val symbol = (if (type is ConeLookupTagBasedType) type.lookupTag.toSymbol(session, symbolProvider)
            else type.classIdOrPrimitiveClassId?.let(symbolProvider::getClassLikeSymbolByClassId)) as? CfirClassLikeSymbol<*>
            ?: return false
        if (declaredFromGraph) return checkNotNull(checkNotNull(currentSources().directSupertypes).getPublishedReferenceCycleState(symbol)) {
            "The selected supertype source has no published cycle input for $symbol"
        }
        if (!symbol.cfir.origin.fromSource) return symbol.cfir.isInReferenceCycle
        val ownerSession = symbol.cfir.moduleData.session
        recordDeclarationSession(ownerSession)
        return type.isReferenceCycleTarget(session, symbolProvider)
    }

    /**
     * 为 class-like 声明类型参数创建 use-site 替换器。
     */
    private fun CfirClassLikeDeclaration.createDeclarationSubstitutor(type: ConeCangJieType): ConeSubstitutor? {
        if (type !is ConeLookupTagBasedType) return null
        if (typeParameters.isEmpty()) return null
        val arguments = type.declarationTypeArguments()
        if (typeParameters.size != arguments.size) return null

        val replacements: Map<TypeConstructorMarker, ConeCangJieType> =
            typeParameters.zip(arguments).associate { (typeParameter, argument) ->
                typeParameter.symbol.toLookupTag() to argument.type
        }
        return createTypeSubstitutorByTypeConstructor(replacements, session.typeContext, false)
    }

    /**
     * 判断当前类型是否应从 superclass 链继承 extend 接口。
     */
    private fun ConeCangJieType.shouldInheritExtendsFromSuperclassChain(): Boolean {
        return when (this) {

            is ConeClassLikeType -> !isInterface
            is ConeStructType, is ConeEnumType -> true
            else -> false
        }
    }

    /**
     * 判断父类型是否继续参与 superclass extend 传播。
     */
    private fun ConeCangJieType.shouldParticipateInSuperclassExtendPropagation(): Boolean {
        val symbol = if (this is ConeClassifierType) when (val tag = lookupTag) {
            is ConeClassLikeLookupTagWithFixedSymbol -> tag.symbol
            is ConeClassifierLookupTagWithFixedSymbol -> tag.symbol
            is ConeClassLikeLookupTag -> symbolProvider.getClassLikeSymbolByClassId(tag.classId)
            else -> error("Unknown classifier lookup tag in the selected superclass source: $tag")
        } else {
            val classId = classIdOrPrimitiveClassId ?: return false
            symbolProvider.getClassLikeSymbolByClassId(classId)
        } ?: return false
        return symbol !is CfirInterfaceSymbol
    }

    /**
     * 判断类型是否属于该 provider 支持的分类器类型集合。
     */
    private fun ConeCangJieType.isSupportedClassifierType(): Boolean {
        return this is ConeClassLikeType ||
                this is ConeStructType ||
                this is ConeEnumType ||
                isBuiltin
    }

    /**
     * 当前会话的符号 provider。
     */
    private val symbolProvider
        get() = currentSources().symbols

    /** 来源 specialization 只消费完成的 alias RHS，不调用默认 session resolver。 */
    private fun expandedAliasForSources(alias: CfirTypeAlias): ConeCangJieType? {
        if (alias.origin.fromSource) {
            if (boundSources == null) alias.lazyResolveToPhase(CfirResolvePhase.SUPER_TYPES)
            val ownerSession = alias.moduleData.session
            val graph =
                if (declaredFromGraph) {
                    checkNotNull(currentSources().directSupertypes)
                } else {
                    checkNotNull(ownerSession.directSupertypeProviderOrNull) {
                        "A Source alias requires its original completed supertype source"
                    }.also { recordDeclarationSession(ownerSession) }
                }
            val product =
                checkNotNull(graph.getCompletedSupertypeProduct(alias.symbol)) {
                    "A Source alias has no completed RHS product: ${alias.symbol}"
                }
            return checkNotNull(product.superTypeRefs.singleOrNull() as? CfirResolvedTypeRef) {
                "An alias product requires exactly one completed RHS"
            }.coneType
        }
        if (boundSources == null) return alias.expandedConeTypeWithEnsuredPhase()
        check(alias.expandedTypeRef is CfirResolvedTypeRef) { "A specialized supertype source must publish resolved alias headers" }
        return alias.expandedConeType
    }

    private fun expandForSources(type: ConeCangJieType): ConeCangJieType =
        type.fullyExpandedType(session, symbolProvider, ::expandedAliasForSources)
            .fullyExpandedTypeUsingAbbreviation(session, symbolProvider, ::expandedAliasForSources)

    /**
     * 当前会话的 extend provider。
     */
    private val extendProvider: CfirExtendProvider?
        get() = currentSources().extends
}
