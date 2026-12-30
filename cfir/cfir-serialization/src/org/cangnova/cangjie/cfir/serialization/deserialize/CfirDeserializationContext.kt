package org.cangnova.cangjie.cfir.serialization.deserialize

import PackageFormat.Package
import PackageFormat.Position
import org.cangnova.cangjie.LanguageVersionSettings
import org.cangnova.cangjie.builtins.StandardNames
import org.cangnova.cangjie.cfir.CfirEvaluatorResult
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.declarations.CfirBuiltInTypeKind
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirPatternVariable
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameter
import org.cangnova.cangjie.cfir.declarations.CfirValueParameter
import org.cangnova.cangjie.cfir.declarations.CfirVariable
import org.cangnova.cangjie.cfir.declarations.cjoDeclarationIndex
import org.cangnova.cangjie.cfir.declarations.cjoDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.replaceResolvePhase
import org.cangnova.cangjie.cfir.declarations.utils.evaluatedInitializer
import org.cangnova.cangjie.cfir.expressions.CfirConstantValue
import org.cangnova.cangjie.cfir.expressions.CfirConstantValueExpression
import org.cangnova.cangjie.cfir.resolve.providers.CfirPrimitiveDeclarationFactory
import org.cangnova.cangjie.cfir.serialization.cjo.CjoConstantRootSlot
import org.cangnova.cangjie.cfir.serialization.cjo.CjoManager
import org.cangnova.cangjie.cfir.serialization.cjo.CjoPackageHeader
import org.cangnova.cangjie.cfir.serialization.cjo.CjoSavedConstantRoot
import org.cangnova.cangjie.cfir.serialization.cjo.CjoSavedConstantStorage
import org.cangnova.cangjie.cfir.serialization.cjo.CjoSavedSourcePosition
import org.cangnova.cangjie.cfir.serialization.cjo.CjoSourceExportSnapshot
import org.cangnova.cangjie.cfir.serialization.cjo.CjoSourcePositionResolver
import org.cangnova.cangjie.cfir.serialization.provider.CfirClassLikeSymbolLookup
import org.cangnova.cangjie.cfir.serialization.provider.CjoPackageContextProvider
import org.cangnova.cangjie.cfir.session.implicitSystemAnnotations
import org.cangnova.cangjie.cfir.session.languageVersionSettings
import org.cangnova.cangjie.cfir.source.CfirImportedDeclarationHeaderSource
import org.cangnova.cangjie.cfir.source.CfirSourceCallableSignature
import org.cangnova.cangjie.cfir.source.CfirSourceImportedPosition
import org.cangnova.cangjie.cfir.source.CfirSourcePositionIdentity
import org.cangnova.cangjie.cfir.source.patterns
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.symbols.CfirBuiltInTypeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumSymbol
import org.cangnova.cangjie.cfir.symbols.CfirInterfaceSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPrimitiveTypeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirStructSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeAliasSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeParameterSymbol
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterType
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.PrimitiveTypeKind
import org.cangnova.cangjie.cfir.types.isExposedBuiltinClassifier
import org.cangnova.cangjie.source.CjSourceLocation
import org.cangnova.cangjie.utils.exceptions.shouldIjPlatformExceptionBeRethrown
import java.util.concurrent.ConcurrentHashMap

/** loaded Generic 的原分组与最终 GenericTyInfo 上界分开，重复/位置/派生标记完整保留。 */
data class CfirDeserializedGenericConstraint(
    val subject: ConeCangJieType,
    val upperBounds: List<CfirTypeRef>,
    val isImplicitlyIntroduced: Boolean,
    val begin: CjSourceLocation?,
    val end: CjSourceLocation?,
)

/**
 * 反序列化上下文。
 *
 * 该对象承载当前包数据、跨包加载能力以及面向 `FullId` 的统一解析入口。
 */
class CfirDeserializationContext(
    /** 当前反序列化的 FlatBuffers Package。 */
    pkg: Package,
    /** 当前包头。 */
    val header: CjoPackageHeader,
    /** 库模块元数据。 */
    val moduleData: CfirModuleData,
    /** `.cjo` 包管理器，用于跨包声明索引和包头装载。 */
    cjoManager: CjoManager,
    /** 反序列化期间的 class-like 符号查找入口，只读 `.cjo` 头部与 flatbuffer，不得进 PSI。 */
    classSymbolLookup: CfirClassLikeSymbolLookup,
    /** 实际读取 CJO 的路径；内存/旧调用方默认不加载 sidecar。 */
    sourcePath: java.nio.file.Path? = null,
    /** 从 session-owned 平台配置读取隐式系统注解；绝不从 sourcePath 推断。 */
    implicitSystemAnnotations: Set<org.cangnova.cangjie.name.FqName> =
        moduleData.session.implicitSystemAnnotations,
    val mode: CjoDeserializationMode = CjoDeserializationMode.FULL,
    val binding: org.cangnova.cangjie.cfir.serialization.provider.CjoDeserializationBinding =
        (classSymbolLookup as? org.cangnova.cangjie.cfir.serialization.provider.CfirDeserializedSymbolProvider)
            ?.deserializationBinding ?: cjoManager.deserializedSymbolLookups.bindingForModule(moduleData),
    /** 导入必须进入实际目标模块的 metadata provider；独立 reader 使用本 manager 的模块入口。 */
    packageContextProvider: CjoPackageContextProvider = binding,
    /** 实际 snapshot 或明确的内存 Package 身份，withMode 保留同一对象。 */
    val snapshotIdentity: Any = binding.publishedSnapshot(header, sourcePath) ?: pkg,
) {
    /** 来源键在入口规范化一次；authority 检查继续验证实际 snapshot、owner 与发行 pool。 */
    val sourcePath: java.nio.file.Path? = sourcePath?.toAbsolutePath()?.normalize()

    /** 仅事务内可见的真实参数壳；完成上界和元数据后才进入公开声明缓存。 */
    internal val reservedTypeParameters = HashMap<Int, CfirTypeParameter>()
    internal val genericTypes = HashMap<CfirTypeParameterSymbol, ConeTypeParameterType>()
    internal val genericBounds = HashMap<CfirTypeParameterSymbol, List<CfirTypeRef>>()
    internal val genericBoundsInProgress = HashSet<CfirTypeParameterSymbol>()

    /** 名义身份先于 self/header；仅本次事务可见，不写入旧 Cone/tag 或公开 classifier cache。 */
    internal val reservedClassLikeSymbols = HashMap<Int, CfirClassLikeSymbol<*>>()
    internal val classLikeHeadersInProgress = HashSet<Int>()
    private val pendingClassLikeHeaders = LinkedHashSet<Int>()
    private val pendingGenericTypes = LinkedHashSet<Int>()
    private val pendingClassLikeSelections = HashMap<Int, CjoSourceContentSelection>()
    private val pendingGenericSelections = HashMap<Int, CjoSourceContentSelection>()

    internal fun enqueueGenericType(index: Int) {
        val selection = checkNotNull(currentSourceSelection)
        pendingGenericTypes.add(index)
        pendingGenericSelections.putIfAbsent(index, selection)
    }

    internal fun finishGenericType(index: Int) {
        pendingGenericTypes.remove(index)
        pendingGenericSelections.remove(index)
    }

    internal fun isGenericTypePending(index: Int): Boolean = index in pendingGenericTypes

    private val poolAuthority = pkg

    /** actual 输入只授权已发布 wire pool；根视图由该 snapshot 提供，不能由 caller 另指 bb_pos。 */
    val pkg: Package =
        if (snapshotIdentity is org.cangnova.cangjie.cfir.serialization.cjo.CjoLoadedPackage) {
            snapshotIdentity.pkg
        } else {
            pkg
        }

    private val lookupAuthority = classSymbolLookup
    private val sourceManager = cjoManager

    /** 实际 lookup 由当前 context 绑定；ctor 的 named lookup 参数只验证原 producer authority。 */
    val classSymbolLookup: CfirClassLikeSymbolLookup = CjoSnapshotClassSymbolLookup(this)
    val packageContextProvider: CjoPackageContextProvider = binding.contextRouter(packageContextProvider)
    val cjoManager: CjoManager = binding.dependencyManager
    val implicitSystemAnnotations: Set<org.cangnova.cangjie.name.FqName> = implicitSystemAnnotations.toSet()

    /** 保留原完整位置参数构造入口；装配仍必须来自原 metadata 服务。 */
    constructor(
        pkg: Package,
        header: CjoPackageHeader,
        moduleData: CfirModuleData,
        cjoManager: CjoManager,
        classSymbolLookup: CfirClassLikeSymbolLookup,
        sourcePath: java.nio.file.Path?,
        implicitSystemAnnotations: Set<org.cangnova.cangjie.name.FqName>,
        mode: CjoDeserializationMode,
        legacyPackageContextProvider: CjoPackageContextProvider,
    ) : this(
        pkg = pkg,
        header = header,
        moduleData = moduleData,
        cjoManager = cjoManager,
        classSymbolLookup = classSymbolLookup,
        sourcePath = sourcePath,
        implicitSystemAnnotations = implicitSystemAnnotations,
        mode = mode,
        packageContextProvider = legacyPackageContextProvider,
    )

    init {
        require(sourceManager === binding.ownManager || sourceManager === binding.dependencyManager)
        binding.requireLookupAuthority(lookupAuthority)
        requireAuthority()
    }

    /** 先验证原服务和实际 pool/source，再允许 canonical publication；先到的 reader 没有重配权。 */
    internal fun requireAuthority() {
        binding.requireSessionAuthority(moduleData)
        require(moduleData in binding.moduleDataProvider.allModuleData)
        require(
            packageContextProvider === binding && cjoManager === binding.dependencyManager &&
                implicitSystemAnnotations == binding.implicitSystemAnnotations &&
                classSymbolLookup is CjoSnapshotClassSymbolLookup && classSymbolLookup.owns(this),
        ) {
            "CJO context services differ from their original producer"
        }
        if (sourcePath != null) {
            require(binding.moduleDataProvider.getModuleData(sourcePath) === moduleData) {
                "CJO context source has another module owner"
            }
            val snapshot =
                checkNotNull(binding.publishedSnapshot(header, sourcePath)) {
                    "CJO actual context has no published source snapshot"
                }
            require(snapshotIdentity === snapshot) { "CJO actual context has another snapshot identity" }
            require(binding.ownsPublishedPool(snapshot, poolAuthority) && binding.ownsPublishedPool(snapshot, pkg)) {
                "CJO actual context does not contain its published wire pool"
            }
        } else {
            require(snapshotIdentity === pkg) { "CJO memory context must retain its explicit Package identity" }
        }
        require(
            header.fullPkgName == poolAuthority.fullPkgName && header.moduleName == poolAuthority.moduleName.orEmpty() &&
                header.fullPkgName == pkg.fullPkgName && header.moduleName == pkg.moduleName.orEmpty(),
        ) {
            "CJO context header does not describe its actual Package"
        }
    }

    /** 跨图入口在进入 target materialization 前统一核验 mode、来源 authority 和事务。 */
    internal fun validatedTarget(
        sourceBinding: org.cangnova.cangjie.cfir.serialization.provider.CjoDeserializationBinding,
        packageName: String,
        requestedMode: CjoDeserializationMode,
    ): CfirDeserializationContext {
        require(header.fullPkgName == packageName && mode == requestedMode) {
            "CJO import target has a different package or deserialization mode"
        }
        require(materialization === sourceBinding.dependencyManager.declarationMaterialization) {
            "CJO import target belongs to another metadata graph transaction"
        }
        requireAuthority()
        return canonical()
    }

    internal fun packageContextOrNull(packageName: String): CfirDeserializationContext? =
        binding.getPackageContext(packageName, mode, moduleData)?.validatedTarget(binding, packageName, mode)

    internal val loadedPackage: org.cangnova.cangjie.cfir.serialization.cjo.CjoLoadedPackage?
        get() = snapshotIdentity as? org.cangnova.cangjie.cfir.serialization.cjo.CjoLoadedPackage

    /**
     * 反序列化必须消费所属 session 的同一份语言设置；不能为 CJO 重新创建默认设置。
     */
    val languageVersionSettings: LanguageVersionSettings
        get() = binding.languageVersionSettings

    /** 在首次声明物化前完成快照与匹配计划；整代 context/provider/session 重建才会重新读取。 */
    val sidecar: org.cangnova.cangjie.cfir.serialization.cjd.CjdBinaryAnnotationOverlay? by lazy {
        sourcePath?.let {
            org.cangnova.cangjie.cfir.serialization.cjd.CjdBinaryAnnotationOverlay
                .load(this, it)
        }
    }

    private data class CompletedGraph(
        val types: Map<Int, ConeCangJieType>,
        val declarations: Map<Int, CfirDeclaration>,
        val constraints: Map<CfirBasedSymbol<*>, List<CfirDeserializedGenericConstraint>>,
        val source: CfirDeserializedSourceGraph?,
        val headerSource: CfirDeserializedSourceGraph?,
        val sourceHeaders: Map<CfirCallableDeclaration, org.cangnova.cangjie.cfir.source.CfirSourceImportedFunctionHeader>,
        val sourceFunctions: Map<CjoSourceFunctionIdentity, org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration>,
        val constantValues: Map<UInt, CfirConstantValue>,
        val constantRoots: Map<CjoConstantRootSlot, CjoSavedConstantRoot>,
        val constantStorage: Map<CfirConstantValue, CjoSavedConstantStorage>,
        val sourcePositions: Map<CfirSourcePositionIdentity, CjoSavedSourcePosition>,
        val callableSignatures: Map<CfirCallableDeclaration, CfirSourceCallableSignature>,
        val initializationOwners: Set<Int>,
        val bodies: CfirBodyDeserializationSnapshot,
        val sourceRegistry: CjoSourceOwnershipPlan? = null,
        val sourceGraphPublications:
            Map<org.cangnova.cangjie.cfir.source.CfirSourceGraph, org.cangnova.cangjie.cfir.source.CfirSourceGraph> =
            emptyMap(),
        val definitionScopes: Map<Any, DefinitionScope> = emptyMap(),
        val positionFileBindings: Map<
            org.cangnova.cangjie.cfir.serialization.cjo.CjoSavedFileReference,
            org.cangnova.cangjie.cfir.serialization.cjo.CjoPositionFileBinding,
        > = emptyMap(),
        val metadataSnapshots: CjoSourceMetadataSnapshots = CjoSourceMetadataSnapshots(),
        val metadataGeneration: Long = 0,
    ) {
        val declarationIdentities: Set<CfirDeclaration> by lazy(LazyThreadSafetyMode.PUBLICATION) {
            java.util.Collections.newSetFromMap(java.util.IdentityHashMap<CfirDeclaration, Boolean>()).apply {
                addAll(declarations.values)
                addAll(sourceFunctions.values)
            }
        }

        val sourceFunctionIdentities: Map<CfirCallableDeclaration, CjoSourceFunctionIdentity> by lazy(LazyThreadSafetyMode.PUBLICATION) {
            java.util.IdentityHashMap<CfirCallableDeclaration, CjoSourceFunctionIdentity>(sourceFunctions.size).apply {
                sourceFunctions.forEach { (identity, function) -> put(function, identity) }
            }
        }
    }

    @Volatile
    private var publishedGraph =
        CompletedGraph(
            emptyMap(),
            emptyMap(),
            emptyMap(),
            null,
            null,
            emptyMap(),
            emptyMap(),
            emptyMap(),
            emptyMap(),
            emptyMap(),
            emptyMap(),
            emptyMap(),
            emptySet(),
            CfirBodyDeserializationSnapshot(),
        )

    /** 固定点后形成的不可变图，等待共同事务发布；工作表不通过此字段暴露。 */
    private var pendingGraph: CompletedGraph? = null
    private val completedGraph: CompletedGraph
        get() = publishedGraph
    internal var bodyState = CfirBodyDeserializationState()
    internal var sourceMetadataSnapshots = CjoSourceMetadataSnapshots()
        private set
    private var sourceRegistry: CjoSourceOwnershipPlan? = null
    private var workingMetadataGeneration: Long = 0

    /** metadata 目录代次随完成图共同提交/回滚，临时根资格不能跨目录增长继续使用。 */
    internal val metadataGeneration: Long
        get() =
            if (materialization.lock.isHeldByCurrentThread && workspaceCreated) {
                workingMetadataGeneration
            } else {
                completedGraph.metadataGeneration
            }

    private fun installSourceRegistry(registry: CjoSourceOwnershipPlan) {
        check(inMaterialization && registry.ownerPackage === pkg)
        if (sourceRegistry !== registry) {
            check(workingMetadataGeneration != Long.MAX_VALUE)
            workingMetadataGeneration++
            sourceRegistry = registry
        }
    }

    /** 已验证请求只保留实际完成对象；不可按每个 root 长期保存整个传递依赖闭包。 */
    private class CompletedMetadataProof(
        val generation: Long,
        val binding: CjoMetadataBinding,
    )

    private val completedMetadataDemands = ConcurrentHashMap<CjoSourceContentRoot, CompletedMetadataProof>()

    /** 只记录本根写入的键，完成时读取最终绑定；同根中被替换的临时对象不能获得完成资格。 */
    private class RootCompletion {
        var succeeded: Boolean = false
        val declarationIndices = HashSet<Int>()
        val sourceFunctionIdentities = HashSet<CjoSourceFunctionIdentity>()
        val sourceHeaderOwners =
            java.util.Collections.newSetFromMap(java.util.IdentityHashMap<CfirCallableDeclaration, Boolean>())
        val deferredMetadataDemands = ArrayList<Pair<CjoSourceContentRoot, CjoSourceContentSelection>>()
    }

    /** 共享同一纯 metadata 闭包的发布期 D/T 完整性校验，避免批量根重复扫描同一节点清单。 */
    private class SharedMetadataClosureCheck(
        val validatedGeneration: Long,
        val declarationIndices: IntArray,
        val typeIndices: IntArray,
        val validatedPublishedGraph: CompletedGraph?,
    ) {
        private var verifiedGraph: CompletedGraph? = null

        fun verifyPublished(
            currentPublished: CompletedGraph,
            root: CjoSourceContentRoot,
        ) {
            if (verifiedGraph === currentPublished) return
            check(validatedGeneration == currentPublished.metadataGeneration) {
                "Metadata publication requires a root validated against the final registry generation"
            }
            check(
                declarationIndices.all { it in currentPublished.declarations } &&
                    typeIndices.all { it in currentPublished.types },
            ) {
                "Metadata proof requires all actual declaration/type bindings to be published: $root"
            }
            validatedPublishedGraph?.let { inventory ->
                check(
                    declarationIndices.all { currentPublished.declarations[it] === inventory.declarations[it] } &&
                        typeIndices.all { currentPublished.types[it] === inventory.types[it] },
                ) { "Published metadata inventory changed canonical bindings before proof publication: $root" }
            }
            verifiedGraph = currentPublished
        }
    }

    /** 每个 callback 保存其所属包根的真实完成事实，不能在回滚时反查已被撤销的 pendingGraph。 */
    private var activeRootCompletion: RootCompletion? = null

    /**
     * 已发表绑定按 snapshot/module/mode 与实际对象身份复用，对位 Kotlin 的按 key 完成缓存。
     * 无关正文发现新 header 不改变此前已闭合的签名；活动 SOURCE 域仍独立检查自己的授权。
     */
    internal fun completedMetadataDeclaration(reference: UInt): CfirDeclaration? =
        materialization.read {
            if (currentSourceSelection != null) return@read null
            val proof = completedMetadataDemands[CjoSourceContentRoot.DeclarationHeader(reference)] ?: return@read null
            val binding = proof.binding as? CjoMetadataBinding.Declaration ?: return@read null
            check(declCache[reference.toInt() - 1] === binding.value) { "Completed metadata declaration identity changed" }
            binding.value
        }

    /** 类型热查询复用同一已发表绑定，目录增长不撤销完成 key，也不扩大当前内容请求的类型权限。 */
    internal fun completedMetadataType(reference: UInt): ConeCangJieType? =
        materialization.read {
            if (currentSourceSelection != null) return@read null
            val proof = completedMetadataDemands[CjoSourceContentRoot.TypeMetadata(reference)] ?: return@read null
            val binding = proof.binding as? CjoMetadataBinding.Type ?: return@read null
            check(typeCache[reference.toInt() - 1] === binding.value) { "Completed metadata type identity changed" }
            binding.value
        }

    /** 同次读取按发表目录或真实 WORK 的来源复用完成根；活动内容域继续核验自身授权。 */
    internal fun preparedMetadataDeclaration(reference: UInt): CfirDeclaration? {
        if (currentSourceSelection != null) return null
        val root = CjoSourceContentRoot.DeclarationHeader(reference)
        val publishedBinding = materialization.completedPublishedMetadata(this, root) as? CjoMetadataBinding.Declaration
        if (publishedBinding != null) {
            check(publishedGraph.declarations[reference.toInt() - 1] === publishedBinding.value) {
                "Prepared published metadata declaration identity changed"
            }
            return publishedBinding.value
        }
        val binding =
            materialization.completedMetadataWork(this, root)
                as? CjoMetadataBinding.Declaration ?: return null
        check(declarations[reference.toInt() - 1] === binding.value && binding.value in completedWorkDeclarations) {
            "Prepared metadata declaration identity changed before publication"
        }
        return binding.value
    }

    /** 类型根分别核验发表目录或包完成代，不能用 working type 或 classifier 壳冒充完成产品。 */
    internal fun preparedMetadataType(reference: UInt): ConeCangJieType? {
        if (currentSourceSelection != null) return null
        val root = CjoSourceContentRoot.TypeMetadata(reference)
        val publishedBinding = materialization.completedPublishedMetadata(this, root) as? CjoMetadataBinding.Type
        if (publishedBinding != null) {
            check(publishedGraph.types[reference.toInt() - 1] === publishedBinding.value) {
                "Prepared published metadata type identity changed"
            }
            return publishedBinding.value
        }
        val binding =
            materialization.completedMetadataWork(this, root)
                as? CjoMetadataBinding.Type ?: return null
        check(types[reference.toInt() - 1] === binding.value) {
            "Prepared metadata type identity changed before publication"
        }
        return binding.value
    }

    /** 完整的已发表 D/T 目录可直接验证；工作表或单个 root 的缓存命中不授予该资格。 */
    private fun hasCompletedPublishedMetadata(selection: CjoSourceContentSelection): Boolean =
        !workspaceCreated &&
            selection.registeredHeaders === publishedGraph.sourceRegistry &&
            metadataGeneration == publishedGraph.metadataGeneration &&
            selection.borrowedContexts.declarations.keys
                .all { it.toInt() - 1 in publishedGraph.declarations } &&
            selection.types.keys.all { it.toInt() - 1 in publishedGraph.types }

    /** 真实完成根或已发表目录只登记紧凑索引；共同发布末阶段创建 proof，同一失败链负责撤销。 */
    internal fun rememberCompletedMetadataDemand(
        root: CjoSourceContentRoot,
        selection: CjoSourceContentSelection,
    ) {
        check(root is CjoSourceContentRoot.DeclarationHeader || root is CjoSourceContentRoot.TypeMetadata)
        check(selection.registeredHeaders.ownerPackage === pkg && selection.roots == listOf(root))
        if (!workspaceCreated && !hasCompletedPublishedMetadata(selection)) {
            materialize {
                registerSourceSelection(selection)
                withSourceSelection(selection) {
                    CfirSourceGraphLoader(this).prepareMetadataHeaders(selection)
                }
            }
        }
        materialization.completeMetadataRoot(this, root)
        if (inMaterialization) {
            checkNotNull(activeRootCompletion).deferredMetadataDemands += (root to selection)
            return
        }
        var validatedSelection = selection
        // 后置完成可发现新的 metadata 槽；旧需求不能直接盖上新目录代次作为完成证明。
        while (validatedSelection.registeredHeaders !== sourceHeaderRegistry) {
            validatedSelection = metadataDemand(root)
            materialize {
                registerSourceSelection(validatedSelection)
                withSourceSelection(validatedSelection) {
                    CfirSourceGraphLoader(this).prepareMetadataHeaders(validatedSelection)
                }
            }
        }
        finalizeCompletedMetadataRoots(listOf(root), validatedSelection)
    }

    /** 批量显式请求共享同一次闭包与发布校验，避免为每个顶层声明重复重算全包闭包。 */
    internal fun rememberCompletedBatchMetadataDemands(
        roots: List<CjoSourceContentRoot>,
        selection: CjoSourceContentSelection,
    ) {
        if (roots.isEmpty()) return
        check(!inMaterialization)
        check(selection.registeredHeaders.ownerPackage === pkg)
        val batchRoots = roots.toList()
        check(selection.roots == batchRoots)
        batchRoots.forEach { root ->
            check(root is CjoSourceContentRoot.DeclarationHeader || root is CjoSourceContentRoot.TypeMetadata)
        }
        materialization.completeMetadataRoots(this, batchRoots)
        if (selection.registeredHeaders !== sourceHeaderRegistry) return
        finalizeCompletedMetadataRoots(batchRoots, selection)
    }

    /** 同包共同工作只消费实际已选 metadata 根全集；目录增长重新闭合，不增加内容授权。 */
    internal fun completeMetadataDemands(roots: List<CjoSourceContentRoot>) {
        check(!inMaterialization)
        roots.forEach { check(it is CjoSourceContentRoot.DeclarationHeader || it is CjoSourceContentRoot.TypeMetadata) }
        var demand: CjoSourceContentSelection
        do {
            demand = CjoSourceOwnershipPlan.request(sourceHeaderRegistry, roots)
            materialize {
                registerSourceSelection(demand)
                withSourceSelection(demand) {
                    CfirSourceGraphLoader(this).prepareMetadataHeaders(demand)
                }
            }
        } while (demand.registeredHeaders !== sourceHeaderRegistry)
        finalizeCompletedMetadataRoots(roots, demand)
    }

    private fun finalizeCompletedMetadataRoots(
        roots: List<CjoSourceContentRoot>,
        validatedSelection: CjoSourceContentSelection,
    ) {
        check(!inMaterialization)
        val declarationIndices =
            validatedSelection.borrowedContexts.declarations.keys
                .map { it.toInt() - 1 }
                .toIntArray()
        val typeIndices =
            validatedSelection.types.keys
                .map { it.toInt() - 1 }
                .toIntArray()
        val validatedPublishedGraph = publishedGraph.takeUnless { workspaceCreated }
        val (completedDeclarations, completedTypes) =
            if (workspaceCreated) {
                check(
                    declarationIndices.all {
                        it in declarations && declarations.getValue(it) in completedWorkDeclarations
                    } && typeIndices.all { it in types },
                ) {
                    "Metadata work requires all actual declaration/type bindings in the completed package root: ${roots.first()}"
                }
                declarations to types
            } else {
                check(hasCompletedPublishedMetadata(validatedSelection)) {
                    "Metadata publication requires the complete canonical D/T inventory of the current published registry: ${roots.first()}"
                }
                publishedGraph.declarations to publishedGraph.types
            }
        val validatedGeneration = metadataGeneration
        val closureCheck =
            SharedMetadataClosureCheck(
                validatedGeneration = validatedGeneration,
                declarationIndices = declarationIndices,
                typeIndices = typeIndices,
                validatedPublishedGraph = validatedPublishedGraph,
            )
        for (root in roots) {
            val completedBinding =
                when (root) {
                    is CjoSourceContentRoot.DeclarationHeader -> {
                        CjoMetadataBinding.Declaration(completedDeclarations.getValue(root.declaration.toInt() - 1))
                    }

                    is CjoSourceContentRoot.TypeMetadata -> {
                        CjoMetadataBinding.Type(completedTypes.getValue(root.reference.toInt() - 1))
                    }

                    else -> {
                        error("Only declaration/type metadata requests have completed bindings")
                    }
                }
            if (workspaceCreated) {
                materialization.rememberCompletedMetadataWork(this, root, completedBinding)
            } else {
                materialization.rememberCompletedPublishedMetadata(this, root, completedBinding)
            }
            var inserted: CompletedMetadataProof? = null
            var replaced: CompletedMetadataProof? = null
            materialization.onMetadataPublication(
                owner = this,
                root = root,
                publish = publish@{
                    // 后续根可再次增长目录；发布阶段不能补做 WORK，也不能给旧证据盖上最终代次。
                    closureCheck.verifyPublished(publishedGraph, root)
                    val binding =
                        when (root) {
                            is CjoSourceContentRoot.DeclarationHeader -> {
                                CjoMetadataBinding.Declaration(
                                    publishedGraph.declarations.getValue(root.declaration.toInt() - 1),
                                )
                            }

                            is CjoSourceContentRoot.TypeMetadata -> {
                                CjoMetadataBinding.Type(
                                    publishedGraph.types.getValue(root.reference.toInt() - 1),
                                )
                            }

                            else -> {
                                error("Only declaration/type metadata requests have completed binding proofs")
                            }
                        }
                    check(
                        when (binding) {
                            is CjoMetadataBinding.Declaration -> {
                                completedBinding is CjoMetadataBinding.Declaration && binding.value === completedBinding.value
                            }

                            is CjoMetadataBinding.Type -> {
                                completedBinding is CjoMetadataBinding.Type && binding.value === completedBinding.value
                            }
                        },
                    ) { "Metadata proof must publish the actually validated root binding: $root" }
                    val proof = CompletedMetadataProof(validatedGeneration, binding)
                    val previous = completedMetadataDemands[root]
                    check(
                        previous == null ||
                            when (binding) {
                                is CjoMetadataBinding.Declaration -> {
                                    previous.binding is CjoMetadataBinding.Declaration &&
                                        previous.binding.value === binding.value
                                }

                                is CjoMetadataBinding.Type -> {
                                    previous.binding is CjoMetadataBinding.Type && previous.binding.value === binding.value
                                }
                            },
                    ) { "One metadata request cannot publish a different binding identity" }
                    if (previous == null || previous.generation != validatedGeneration) {
                        completedMetadataDemands[root] = proof
                        inserted = proof
                        replaced = previous
                    }
                },
                rollback = {
                    inserted?.let { proof ->
                        val previous = replaced
                        if (previous == null) {
                            check(completedMetadataDemands.remove(root, proof))
                        } else {
                            check(completedMetadataDemands.replace(root, proof, previous))
                        }
                    }
                },
            )
        }
    }

    internal fun metadataDemand(root: CjoSourceContentRoot): CjoSourceContentSelection {
        check(root is CjoSourceContentRoot.DeclarationHeader || root is CjoSourceContentRoot.TypeMetadata)
        val selection = CjoSourceOwnershipPlan.request(sourceHeaderRegistry, listOf(root))
        return selection
    }

    /** 同包metadata登记目录只在根完成代发表；未选正文不进入registry。 */
    internal val sourceHeaderRegistry: CjoSourceOwnershipPlan
        get() {
            if (materialization.lock.isHeldByCurrentThread && workspaceCreated) {
                sourceRegistry?.let { return it }
            } else {
                completedGraph.sourceRegistry?.let { return it }
            }
            return materialize {
                sourceRegistry ?: CjoSourceOwnershipPlan
                    .headers(
                        pkg,
                        if (header.isCjmpCommonPart) {
                            CjoSourceHeaderBindingPolicy.COMMON_DEPENDENCIES
                        } else {
                            CjoSourceHeaderBindingPolicy.STANDARD
                        },
                    ).also(::installSourceRegistry)
            }
        }

    internal fun registerSourceSelection(selection: CjoSourceContentSelection) {
        check(transactionDepth != 0 && selection.registeredHeaders.ownerPackage === pkg)
        installSourceRegistry(selection.registeredHeaders)
    }

    internal fun registerDiscoveredHeaders(registry: CjoSourceOwnershipPlan) {
        check(inMaterialization && registry.kind == CjoSourcePlanKind.HEADER_REGISTRY && registry.ownerPackage === pkg)
        installSourceRegistry(registry)
    }

    /** 仅此前成功语义根的绑定可供后置请求复用，当前根的声明壳不取得完成资格。 */
    internal fun isCompletedDeclaration(declaration: CfirDeclaration): Boolean =
        (materialization.lock.isHeldByCurrentThread && declaration in completedWorkDeclarations) ||
            declaration in completedGraph.declarationIdentities

    internal fun sourceFunctionIdentity(function: org.cangnova.cangjie.cfir.declarations.CfirFunction): CjoSourceFunctionIdentity {
        val working = materialization.lock.isHeldByCurrentThread && workspaceCreated
        if (working && !inMaterialization) check(function in completedWorkDeclarations)
        return checkNotNull(
            if (working) workingSourceFunctionIdentities[function] else completedGraph.sourceFunctionIdentities[function],
        )
    }

    internal fun workingDeclarationIndexOrNull(declaration: CfirDeclaration): Int? = workingDeclarationIndices[declaration]

    internal fun workingSourceFunctionIdentity(function: CfirCallableDeclaration): CjoSourceFunctionIdentity =
        checkNotNull(workingSourceFunctionIdentities[function])

    /** 实际 Package 的唯一被动数据源；读取只捕获已发布快照，不进入 materialize。 */
    private val readOnlyContentDepth = ThreadLocal.withInitial { 0 }
    internal val publishedContentSource: CfirImportedDeclarationHeaderSource =
        object :
            CfirImportedDeclarationHeaderSource,
            org.cangnova.cangjie.cfir.serialization.cjo.CjoSourceGraphPublicationOwner {
            override fun snapshot(): org.cangnova.cangjie.cfir.CfirPublishedContentSnapshot = publishedGraph.bodies

            override val binderIdentity: Any get() = sourceExportBinderIdentity

            override fun completedSnapshotOf(original: org.cangnova.cangjie.cfir.source.CfirSourceGraph): CjoSourceExportSnapshot =
                completedGraphSnapshotOf(original)

            override fun currentPublicationIdentity(): Any =
                materialization.withLock {
                    check(transactionDepth == 0) { "SOURCE export cannot observe a running materialization transaction" }
                    publishedGraph
                }

            override fun requirePublicationUnchanged(publicationIdentity: Any) =
                materialization.withLock {
                    check(
                        transactionDepth == 0 && publishedGraph === publicationIdentity,
                    ) { "SOURCE export publication changed after final preparation" }
                }

            override fun completeHeader(declaration: CfirDeclaration) {
                check(declaration.symbol.isBound && declaration.symbol.cfir === declaration && declaration.contentSource === this) {
                    "Imported header completion requires its original bound declaration and content owner"
                }
                val root = checkNotNull(publishedDeclarationRoot(declaration))
                createDeclDeserializer().deserializeHeaderContents(root)
            }

            override fun <T> withReadOnlyContent(action: () -> T): T {
                val previous = readOnlyContentDepth.get()
                readOnlyContentDepth.set(previous + 1)
                return try {
                    action()
                } finally {
                    readOnlyContentDepth.set(previous)
                }
            }
        }

    /** 仅向根事务工作集登记正文；所有真实节点的 getter 仍观察上一完成代。 */
    internal fun publishFunctionBody(
        function: CfirCallableDeclaration,
        body: org.cangnova.cangjie.cfir.expressions.CfirBlock,
    ) {
        check(transactionDepth != 0 && function is org.cangnova.cangjie.cfir.CfirFunctionBodyOwner)
        check(function.symbol.isBound && function.symbol.cfir === function)
        check(function.contentSource === publishedContentSource) { "The F owner must use its actual package content source" }
        check(bodyState.bodies.putIfAbsent(function, body).let { it == null || it === body }) {
            "A canonical F cannot acquire a different completed body"
        }
    }

    /** initializer 与正文同代发布；新声明及旧声明均不得直接写普通字段。 */
    internal fun publishInitializer(
        variable: org.cangnova.cangjie.cfir.declarations.CfirVariable,
        initializer: org.cangnova.cangjie.cfir.expressions.CfirExpression,
    ) {
        check(transactionDepth != 0 && variable.symbol.isBound && variable.symbol.cfir === variable)
        check(variable.contentSource === publishedContentSource) { "The initializer owner must use its actual package content source" }
        check(bodyState.initializers.putIfAbsent(variable, initializer).let { it == null || it === initializer }) {
            "A canonical variable cannot acquire a different completed initializer"
        }
    }

    /** 默认值只归原参数；身份与普通正文/注解在同一个根完成代可见。 */
    internal fun publishDefaultValue(
        parameter: CfirValueParameter,
        expression: org.cangnova.cangjie.cfir.expressions.CfirExpression,
    ) {
        check(transactionDepth != 0 && parameter.symbol.isBound && parameter.symbol.cfir === parameter)
        check(parameter.contentSource === publishedContentSource)
        check(
            bodyState.defaults.putIfAbsent(parameter, expression).let {
                it == null || it === expression
            },
        ) { "A canonical parameter cannot acquire another completed default" }
    }

    /** inline AnnoArgument的named wrapper没有独立e槽，其来源必须指向同一真实argument e。 */
    internal fun registerSourceOrigin(
        element: org.cangnova.cangjie.cfir.CfirElement,
        reference: UInt,
    ) {
        check(transactionDepth != 0 && reference in bodyState.records)
        val identity = bodyState.identities.getValue(reference)
        check(bodyState.additionalOrigins.putIfAbsent(element, identity).let { it == null || it === identity })
    }

    /** 注解工作只写未发布列表；已有完成声明的注解节点不得被后续事务改写。 */
    internal fun stageAnnotations(
        declaration: CfirDeclaration,
        annotations: List<org.cangnova.cangjie.cfir.expressions.CfirAnnotation>,
    ) {
        check(transactionDepth != 0 && declaration.symbol.isBound && declaration.contentSource === publishedContentSource)
        check(declaration !in bodyState.annotationContents) { "Completed annotation nodes cannot be rebound or replaced" }
        check(bodyState.annotationDrafts.putIfAbsent(declaration, annotations).let { it == null || it === annotations })
    }

    /** 旧Unselected header可以首次完成内容；旧Complete产品及其nodes永久复用，不能再次写入。 */
    internal fun publishAnnotations(
        declaration: CfirDeclaration,
        product: org.cangnova.cangjie.cfir.CfirPublishedAnnotations.Complete,
        wireOwner: CfirDeclaration = declaration,
    ) {
        check(transactionDepth != 0 && declaration.symbol.isBound && declaration.contentSource === publishedContentSource)
        check(declaration !in completedGraph.bodies.annotationContents) { "A completed annotation product cannot be replaced" }
        check(bodyState.annotationDrafts.remove(declaration) != null) { "Annotation metadata requires its actual binding draft" }
        check(bodyState.annotationContents.putIfAbsent(declaration, product) == null)
        if (wireOwner !== declaration) {
            // 单个包变量 wire record 在真实 binding 上完成注解，两侧读取同一份产品。
            check(wireOwner.symbol.isBound && wireOwner.contentSource === publishedContentSource)
            check(wireOwner !in completedGraph.bodies.annotationContents)
            check(bodyState.annotationContents.putIfAbsent(wireOwner, product) == null)
        }
    }

    private var initializationOwners = linkedSetOf<Int>()
    private var initializationRestorer: ((Set<Int>) -> Set<Int>)? = null

    /** 每个新header都会产生依赖完成工作，包括依赖向量为空的新owner。 */
    private var initializationWorkPending = false
    private val initializationSelections = ArrayDeque<CjoSourceContentSelection>()
    private val queuedInitializationSelections =
        java.util.Collections.newSetFromMap(
            java.util.IdentityHashMap<CjoSourceContentSelection, Boolean>(),
        )

    /** metadata header的真实依赖也在第一次根提交前完成，不等normal注解升级才改旧字段。 */
    internal fun enqueueHeaderDependencies() {
        if (!header.isCjmpCommonPart) return
        val selection = checkNotNull(currentSourceSelection)
        if (queuedInitializationSelections.add(selection)) initializationSelections.addLast(selection)
        initializationWorkPending = true
    }

    /** 初始化依赖由共同根事务完成；type-first和公开声明入口不得各自后补旧字段。 */
    internal fun registerInitializationRestorer(restore: (Set<Int>) -> Set<Int>) {
        if (initializationRestorer == null) initializationRestorer = restore
    }

    private var callableSignatures = java.util.IdentityHashMap<CfirCallableDeclaration, CfirSourceCallableSignature>()

    /** 正式 binder 一次捕获语义签名；header/decoder 只查询该产品，不再读取活动 returnTypeRef。 */
    internal fun registerCallableSignature(
        function: CfirCallableDeclaration,
        signature: CfirSourceCallableSignature,
    ) {
        check(transactionDepth != 0 && function.symbol.isBound)
        check(callableSignatures.putIfAbsent(function, signature).let { it == null || it == signature }) {
            "A canonical callable cannot acquire a different semantic signature"
        }
    }

    internal fun callableSignature(function: CfirCallableDeclaration): CfirSourceCallableSignature {
        val working = materialization.lock.isHeldByCurrentThread && workspaceCreated
        if (working && !inMaterialization) check(function in completedWorkDeclarations)
        return (if (working) callableSignatures else completedGraph.callableSignatures).getValue(function)
    }

    internal var constantValues = HashMap<UInt, CfirConstantValue>()
    internal val constantValuesInProgress = HashSet<UInt>()
    internal var constantRoots = HashMap<CjoConstantRootSlot, CjoSavedConstantRoot>()
    internal var constantStorage = java.util.IdentityHashMap<CfirConstantValue, CjoSavedConstantStorage>()
    private var sourcePositions = java.util.IdentityHashMap<CfirSourcePositionIdentity, CjoSavedSourcePosition>()

    private class ConstantCompletion(
        val selection: CjoSourceContentSelection,
        val complete: () -> Unit,
    )

    private val pendingConstantInitializers = ArrayDeque<ConstantCompletion>()

    /** 声明身份/header先完成，注解及其派生产品在同一根事务的后置完成阶段装配。 */
    private class DeclarationCompletion(
        val declaration: CfirDeclaration,
        val selection: CjoSourceContentSelection?,
        val complete: () -> Unit,
        val headerContentRequest: HeaderContentRequest? = null,
    )

    private val pendingDeclarationCompletions = ArrayDeque<DeclarationCompletion>()
    private val pendingAnnotationBindings = ArrayDeque<DeclarationCompletion>()
    private val pendingDeclarationMetadata = ArrayDeque<DeclarationCompletion>()
    private val queuedDeclarationCompletions =
        java.util.Collections.newSetFromMap(
            java.util.IdentityHashMap<CfirDeclaration, Boolean>(),
        )
    private val declarationCompletionsInProgress =
        java.util.Collections.newSetFromMap(
            java.util.IdentityHashMap<CfirDeclaration, Boolean>(),
        )

    /** 排队时只保存真实保存槽需求；闭包属于执行期，不属于长期工作项。 */
    private class HeaderContentRequest(
        var includeInitializers: Boolean,
        roots: List<CjoSourceContentRoot>,
        val completeAction: (Boolean) -> Unit,
    ) {
        var roots: List<CjoSourceContentRoot> = roots.toList()
        var started: Boolean = false
    }

    private val headerContentRequests = java.util.IdentityHashMap<CfirDeclaration, HeaderContentRequest>()

    /** 同一header的显式normal需求合并到根工作项；只合并已请求策略，不修改旧完成声明。 */
    internal fun enqueueHeaderContents(
        declaration: CfirDeclaration,
        includeInitializers: Boolean,
        roots: List<CjoSourceContentRoot>,
        complete: (Boolean) -> Unit,
    ) {
        headerContentRequests[declaration]?.let { request ->
            check(!request.started || !includeInitializers || request.includeInitializers) {
                "A running header completion cannot acquire a new initializer demand"
            }
            check(!request.started || roots.all { it in request.roots }) {
                "A running header completion cannot acquire new content roots"
            }
            request.includeInitializers = request.includeInitializers || includeInitializers
            if (!request.started) {
                request.roots = (request.roots + roots).distinct()
            }
            return
        }
        val request = HeaderContentRequest(includeInitializers, roots, complete)
        headerContentRequests[declaration] = request
        withSourceSelection(null) {
            check(transactionDepth != 0 && declaration.symbol.isBound && queuedDeclarationCompletions.add(declaration)) {
                "A declaration header must be bound exactly once before its completion is queued"
            }
            check(declaration in workingDeclarationIndices) { "Declaration completion requires its registered header" }
            pendingDeclarationCompletions.addLast(
                DeclarationCompletion(
                    declaration = declaration,
                    selection = null,
                    complete = {
                        request.started = true
                        val selection = CjoSourceOwnershipPlan.request(sourceHeaderRegistry, request.roots).also(::registerSourceSelection)
                        withSourceSelection(selection) { complete(request.includeInitializers) }
                    },
                    headerContentRequest = request,
                ),
            )
        }
    }

    internal fun enqueueDeclarationCompletion(
        declaration: CfirDeclaration,
        complete: () -> Unit,
    ) {
        check(transactionDepth != 0 && declaration.symbol.isBound && queuedDeclarationCompletions.add(declaration)) {
            "A declaration header must be bound exactly once before its completion is queued"
        }
        check(declaration in workingDeclarationIndices) { "Declaration completion requires its registered header" }
        pendingDeclarationCompletions.addLast(DeclarationCompletion(declaration, currentSourceSelection, complete))
    }

    internal fun enqueueAnnotationBinding(
        owner: CfirDeclaration,
        bind: () -> Unit,
    ) {
        check(transactionDepth != 0 && owner.symbol.isBound)
        pendingAnnotationBindings.addLast(DeclarationCompletion(owner, currentSourceSelection, bind))
    }

    internal fun enqueueDeclarationMetadata(
        declaration: CfirDeclaration,
        complete: () -> Unit,
    ) {
        check(transactionDepth != 0 && declaration.symbol.isBound)
        pendingDeclarationMetadata.addLast(DeclarationCompletion(declaration, currentSourceSelection, complete))
    }

    private fun runDeclarationCompletion(pending: DeclarationCompletion) {
        check(declarationCompletionsInProgress.add(pending.declaration))
        try {
            withSourceSelection(pending.selection, pending.complete)
        } finally {
            check(declarationCompletionsInProgress.remove(pending.declaration))
        }
    }

    /** 同一轮待处理的显式 header 内容共享一次闭包请求，避免每个成员/注解重复做整包 BFS。 */
    private fun runBatchedHeaderContentCompletions(batch: List<DeclarationCompletion>) {
        var activeSelection: CjoSourceContentSelection? = null
        var activeRoots: Set<CjoSourceContentRoot> = emptySet()
        var index = 0
        while (index < batch.size) {
            val pending = batch[index]
            val request = checkNotNull(pending.headerContentRequest)
            // 前一项回调可向尚未启动的后续项追加合法内容根；目录身份不变也要重建实际需求闭包。
            if (activeSelection == null || activeSelection.registeredHeaders !== sourceHeaderRegistry ||
                !activeRoots.containsAll(request.roots)
            ) {
                val combinedRoots = LinkedHashSet<CjoSourceContentRoot>()
                for (i in index until batch.size) {
                    combinedRoots.addAll(checkNotNull(batch[i].headerContentRequest).roots)
                }
                activeSelection =
                    CjoSourceOwnershipPlan
                        .request(sourceHeaderRegistry, combinedRoots.toList())
                        .also(::registerSourceSelection)
                activeRoots = combinedRoots
            }
            check(declarationCompletionsInProgress.add(pending.declaration))
            try {
                request.started = true
                withSourceSelection(activeSelection) {
                    request.completeAction(request.includeInitializers)
                }
            } finally {
                check(declarationCompletionsInProgress.remove(pending.declaration))
            }
            index++
        }
    }

    private fun hasHeaderWork(): Boolean =
        pendingDeclarationCompletions.isNotEmpty() ||
            pendingClassLikeHeaders.isNotEmpty() || pendingGenericTypes.isNotEmpty() || initializationWorkPending

    /** 类型、声明与owner依赖互相产生新工作；下游阶段只能消费同一个完整header闭包。 */
    private fun completeHeaderWork() {
        do {
            completeTypeHeaders()
            if (initializationWorkPending) {
                val restore = checkNotNull(initializationRestorer) { "Header dependencies require their registered producer" }
                while (initializationSelections.isNotEmpty()) {
                    val selection = initializationSelections.removeFirst()
                    withSourceSelection(selection) { initializationOwners.addAll(restore(initializationOwners.toSet())) }
                }
                initializationWorkPending = false
            }
            while (pendingDeclarationCompletions.isNotEmpty()) {
                completeTypeHeaders()
                val first = pendingDeclarationCompletions.removeFirst()
                val firstRequest = first.headerContentRequest
                if (firstRequest != null && pendingDeclarationCompletions.firstOrNull()?.headerContentRequest != null) {
                    val batch = ArrayList<DeclarationCompletion>()
                    batch += first
                    while (pendingDeclarationCompletions.firstOrNull()?.headerContentRequest != null) {
                        batch += pendingDeclarationCompletions.removeFirst()
                    }
                    runBatchedHeaderContentCompletions(batch)
                } else {
                    runDeclarationCompletion(first)
                }
            }
        } while (hasHeaderWork())
    }

    /** 后置工作可登记其所需的新header；排空所有工作和类型header之后才允许联合发布。 */
    internal fun completeDeclarationHeaders() {
        check(declarationCompletionsInProgress.isEmpty()) {
            "A declaration completion cannot force whole-package SOURCE materialization"
        }
        do {
            completeHeaderWork()
            while (pendingAnnotationBindings.isNotEmpty() && !hasHeaderWork()) {
                runDeclarationCompletion(pendingAnnotationBindings.removeFirst())
            }
            if (hasHeaderWork() || pendingAnnotationBindings.isNotEmpty()) continue
            while (pendingDeclarationMetadata.isNotEmpty() && !hasHeaderWork() && pendingAnnotationBindings.isEmpty()) {
                runDeclarationCompletion(pendingDeclarationMetadata.removeFirst())
            }
            completeConstantInitializers()
        } while (hasHeaderWork() || pendingAnnotationBindings.isNotEmpty() ||
            pendingDeclarationMetadata.isNotEmpty() || pendingConstantInitializers.isNotEmpty() ||
            pendingClassLikeHeaders.isNotEmpty() || pendingGenericTypes.isNotEmpty()
        )
    }

    private val queuedConstantVariables = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<CfirVariable, Boolean>())

    /** 同一 container 的 VarInfo/Pattern/v 池使用唯一语义 helper；所有调用都在本 context 事务内。 */
    internal val constDeserializer: CfirConstDeserializer by lazy { CfirConstDeserializer(this) }

    /** Header-first 的匿名 F 与后续 SOURCE 使用同一内联 table 身份；随完成图原子发布。 */
    private var workingSourceFunctions = HashMap<CjoSourceFunctionIdentity, CfirCallableDeclaration>()
    private var workingSourceFunctionIdentities = java.util.IdentityHashMap<CfirCallableDeclaration, CjoSourceFunctionIdentity>()
    internal val sourceFunctions: Map<CjoSourceFunctionIdentity, CfirCallableDeclaration> get() = workingSourceFunctions

    /** 单个 header 只来自已发表快照或本次读取中成功语义根的收据，不暴露可变全表。 */
    internal fun completedSourceHeader(
        function: CfirCallableDeclaration,
    ): org.cangnova.cangjie.cfir.source.CfirSourceImportedFunctionHeader? =
        materialization.withLock {
            if (workspaceCreated) completedWorkHeaders[function] else completedGraph.sourceHeaders[function]
        }

    private var workingSourceHeaders =
        HashMap<CfirCallableDeclaration, org.cangnova.cangjie.cfir.source.CfirSourceImportedFunctionHeader>()
    internal val sourceHeaders: Map<CfirCallableDeclaration, org.cangnova.cangjie.cfir.source.CfirSourceImportedFunctionHeader>
        get() = workingSourceHeaders
    internal val completedSourceGraph: CfirDeserializedSourceGraph?
        get() =
            if (materialization.lock.isHeldByCurrentThread && workspaceCreated) {
                completedWorkSourceGraph
            } else {
                completedGraph.source
            }
    internal var sourceGraph: CfirDeserializedSourceGraph? = null
    internal var headerSourceGraph: CfirDeserializedSourceGraph? = null

    /** 公开查询只见完成图；一次 volatile 发布同时切换声明与类型缓存。 */
    val typeCache: Map<Int, ConeCangJieType> get() = publishedGraph.types
    val declCache: Map<Int, CfirDeclaration> get() = publishedGraph.declarations
    val genericConstraints: Map<CfirBasedSymbol<*>, List<CfirDeserializedGenericConstraint>>
        get() = publishedGraph.constraints
    internal var constraints: MutableMap<CfirBasedSymbol<*>, List<CfirDeserializedGenericConstraint>> = HashMap()
        private set
    internal var types: MutableMap<Int, ConeCangJieType> = HashMap()
        private set
    private var workingDeclarations: MutableMap<Int, CfirDeclaration> = HashMap()
    private var workingDeclarationIndices = java.util.IdentityHashMap<CfirDeclaration, Int>()
    internal val declarations: Map<Int, CfirDeclaration> get() = workingDeclarations
    private var transactionDepth = 0

    /** 工作集归共同读取拥有；语义根的真实完成资格由下列收据单独保存。 */
    private var workspaceCreated = false
    private var workspaceFailure: Throwable? = null
    private val completedWorkDeclarations =
        java.util.Collections.newSetFromMap(java.util.IdentityHashMap<CfirDeclaration, Boolean>())
    private val completedWorkHeaders =
        java.util.IdentityHashMap<CfirCallableDeclaration, org.cangnova.cangjie.cfir.source.CfirSourceImportedFunctionHeader>()
    private val completedWorkInitializers =
        java.util.IdentityHashMap<CfirVariable, org.cangnova.cangjie.cfir.expressions.CfirExpression>()
    private val completedWorkSelections = LinkedHashMap<List<CjoSourceContentRoot>, CfirDeserializedSourceGraph>()
    private var completedWorkSourceGraph: CfirDeserializedSourceGraph? = null
    private val completedWorkGraphs =
        java.util.Collections.newSetFromMap(
            java.util.IdentityHashMap<org.cangnova.cangjie.cfir.source.CfirSourceGraph, Boolean>(),
        )

    private class DefinitionScope(
        val request: org.cangnova.cangjie.cfir.serialization.cjo.CjoDefinitionSnapshotRequest,
        val roots: List<CjoSourceContentRoot>,
        val declarations: List<UInt>,
        val functions: Set<CjoSourceFunctionIdentity>,
        val patterns: Set<Int>,
        val positionFiles: Set<org.cangnova.cangjie.cfir.serialization.cjo.CjoSavedFileReference>,
    )

    private var definitionScopes = java.util.IdentityHashMap<Any, DefinitionScope>()
    private var positionFileBindings =
        HashMap<
            org.cangnova.cangjie.cfir.serialization.cjo.CjoSavedFileReference,
            org.cangnova.cangjie.cfir.serialization.cjo.CjoPositionFileBinding,
        >()

    /** 同一 context 在共同 WORK 中仅 fork 一次；固定点前保留工作表，不构造伪完成图。 */
    private fun beginWorkspace() {
        materialization.requireWorkPhase()
        check(!workspaceCreated && transactionDepth == 0 && pendingGraph == null)
        val previous = publishedGraph
        val oldGenericTypes = genericTypes.toMap()
        val oldGenericBounds = genericBounds.toMap()
        workspaceCreated = true
        materialization.onPackageCompletion(
            owner = this,
            completeWork = {
                workspaceFailure?.let { throw it }
                if (hasIncompletePackageWork()) materialize {}
            },
            freeze = ::freezeWorkingPackage,
            publish = {
                publishedGraph = checkNotNull(pendingGraph)
                pendingGraph = null
                sourceMetadataSnapshots = publishedGraph.metadataSnapshots
            },
            fail = {
                publishedGraph = previous
                pendingGraph = null
                sourceMetadataSnapshots = previous.metadataSnapshots
                genericTypes.clear()
                genericTypes.putAll(oldGenericTypes)
                genericBounds.clear()
                genericBounds.putAll(oldGenericBounds)
            },
            release = ::releaseWorkspace,
        )
        sourceMetadataSnapshots = completedGraph.metadataSnapshots.fork()
        types = HashMap(completedGraph.types)
        workingDeclarations = HashMap(completedGraph.declarations)
        workingDeclarationIndices =
            java.util.IdentityHashMap<CfirDeclaration, Int>(completedGraph.declarations.size).apply {
                completedGraph.declarations.forEach { (index, declaration) -> put(declaration, index) }
            }
        constraints = HashMap(completedGraph.constraints)
        sourceGraph = completedGraph.source
        headerSourceGraph = completedGraph.headerSource
        workingSourceHeaders = HashMap(completedGraph.sourceHeaders)
        workingSourceFunctions = HashMap(completedGraph.sourceFunctions)
        workingSourceFunctionIdentities =
            java.util.IdentityHashMap<CfirCallableDeclaration, CjoSourceFunctionIdentity>(completedGraph.sourceFunctions.size).apply {
                completedGraph.sourceFunctions.forEach { (identity, function) -> put(function, identity) }
            }
        constantValues = HashMap(completedGraph.constantValues)
        constantRoots = HashMap(completedGraph.constantRoots)
        constantStorage = java.util.IdentityHashMap(completedGraph.constantStorage)
        sourcePositions = java.util.IdentityHashMap(completedGraph.sourcePositions)
        callableSignatures = java.util.IdentityHashMap(completedGraph.callableSignatures)
        initializationOwners = LinkedHashSet(completedGraph.initializationOwners)
        bodyState = CfirBodyDeserializationState(completedGraph.bodies)
        sourceRegistry = completedGraph.sourceRegistry
        workingMetadataGeneration = completedGraph.metadataGeneration
        definitionScopes = java.util.IdentityHashMap(completedGraph.definitionScopes)
        positionFileBindings = HashMap(completedGraph.positionFileBindings)
        completedWorkDeclarations.addAll(declarations.values)
        completedWorkDeclarations.addAll(sourceFunctions.values)
        completedWorkHeaders.putAll(sourceHeaders)
        completedWorkInitializers.putAll(bodyState.initializers)
        completedWorkSelections.putAll(bodyState.selectedGraphs)
        completedWorkSourceGraph = sourceGraph
    }

    private fun hasIncompletePackageWork(): Boolean =
        hasHeaderWork() || pendingAnnotationBindings.isNotEmpty() ||
            pendingDeclarationMetadata.isNotEmpty() || pendingConstantInitializers.isNotEmpty()

    /** 工作表写入只登记本根的键；完成资格仍由根的 header/dependency 验证成功后发布。 */
    private fun completionForWorkMutation(): RootCompletion {
        check(transactionDepth > 0)
        return checkNotNull(activeRootCompletion)
    }

    internal fun cacheWorkDeclaration(
        index: Int,
        declaration: CfirDeclaration,
    ) {
        val completion = completionForWorkMutation()
        val previous = workingDeclarations.put(index, declaration)
        if (previous !== declaration) {
            if (previous != null) workingDeclarationIndices.remove(previous)
            workingDeclarationIndices[declaration] = index
            completion.declarationIndices += index
        }
    }

    internal fun cacheWorkDeclarationIfAbsent(
        index: Int,
        declaration: CfirDeclaration,
    ): CfirDeclaration? {
        val completion = completionForWorkMutation()
        return workingDeclarations.putIfAbsent(index, declaration).also { previous ->
            if (previous == null) {
                workingDeclarationIndices[declaration] = index
                completion.declarationIndices += index
            }
        }
    }

    internal fun cacheWorkSourceFunctionIfAbsent(
        identity: CjoSourceFunctionIdentity,
        function: CfirCallableDeclaration,
    ): CfirCallableDeclaration? {
        val completion = completionForWorkMutation()
        return workingSourceFunctions.putIfAbsent(identity, function).also { previous ->
            if (previous == null) {
                workingSourceFunctionIdentities[function] = identity
                completion.sourceFunctionIdentities += identity
            }
        }
    }

    internal fun cacheWorkSourceHeader(
        function: CfirCallableDeclaration,
        header: org.cangnova.cangjie.cfir.source.CfirSourceImportedFunctionHeader,
    ) {
        val completion = completionForWorkMutation()
        if (workingSourceHeaders.put(function, header) !== header) completion.sourceHeaderOwners += function
    }

    /** 每个真实语义根仍完成自身 header 与依赖；工作集生命周期不代替 call depth 或根完成。 */
    internal fun <T> materialize(action: () -> T): T =
        materialization.read {
            materialization.requireWorkPhase()
            check(readOnlyContentDepth.get() == 0) { "Imported content materialization is forbidden in a read-only input region" }
            if (!workspaceCreated) beginWorkspace()
            workspaceFailure?.let { throw it }
            val root = transactionDepth == 0
            if (root) {
                check(activeRootCompletion == null)
                activeRootCompletion = RootCompletion()
            }
            var succeededDeferredDemands: List<Pair<CjoSourceContentRoot, CjoSourceContentSelection>>? = null
            transactionDepth++
            val result =
                try {
                    val value = action()
                    if (root) {
                        completeDeclarationHeaders()
                        requireCompletedPackageRoot()
                        val completion = checkNotNull(activeRootCompletion)
                        completion.declarationIndices.forEach { index ->
                            completedWorkDeclarations += checkNotNull(declarations[index])
                        }
                        completion.sourceFunctionIdentities.forEach { identity ->
                            completedWorkDeclarations += checkNotNull(sourceFunctions[identity])
                        }
                        completion.sourceHeaderOwners.forEach { function ->
                            val header = checkNotNull(sourceHeaders[function])
                            val previous = completedWorkHeaders.putIfAbsent(function, header)
                            check(previous == null || previous === header) { "A completed function header cannot be replaced" }
                        }
                        bodyState.initializers.forEach { (variable, initializer) ->
                            val previous = completedWorkInitializers.putIfAbsent(variable, initializer)
                            check(previous == null || previous === initializer) { "A completed initializer cannot be replaced" }
                        }
                        bodyState.selectedGraphs.forEach { (roots, graph) ->
                            val previous = completedWorkSelections.putIfAbsent(roots, graph)
                            check(previous == null || previous === graph) { "A completed SOURCE selection cannot be replaced" }
                            completedWorkGraphs += graph.graph
                        }
                        sourceGraph?.let { completedWorkGraphs += it.graph }
                        headerSourceGraph?.let { completedWorkGraphs += it.graph }
                        completedWorkSourceGraph = sourceGraph
                        completion.succeeded = true
                        if (completion.deferredMetadataDemands.isNotEmpty()) {
                            succeededDeferredDemands = completion.deferredMetadataDemands
                        }
                    }
                    value
                } catch (failure: Throwable) {
                    if (root) workspaceFailure = failure
                    throw failure
                } finally {
                    transactionDepth--
                    if (root) activeRootCompletion = null
                }
            // 根事务完成后立即在当前目录代次登记已验证的 metadata 根，避免 completeWork 对同代全包重算闭包。
            succeededDeferredDemands?.forEach { (demandRoot, selection) ->
                if (selection.registeredHeaders === sourceHeaderRegistry) {
                    finalizeCompletedMetadataRoots(listOf(demandRoot), selection)
                }
            }
            result
        }

    /** 成功根必须排空实际工作和保留符号，完成收据不接受仍在执行的 producer。 */
    private fun requireCompletedPackageRoot() {
        check(!hasHeaderWork()) { "CJO cannot publish incomplete header or owner dependencies" }
        check(declarationCompletionsInProgress.isEmpty()) { "CJO cannot publish a running declaration completion" }
        check(reservedTypeParameters.isEmpty() && genericBoundsInProgress.isEmpty()) {
            "CJO materialization cannot publish incomplete generic owners"
        }
        check(constantValuesInProgress.isEmpty()) { "CJO materialization cannot publish incomplete constant values" }
        check(sourceFunctions.values.all { sourceHeaders.containsKey(it) }) {
            "CJO materialization cannot publish an incomplete FuncBody header"
        }
        check(
            reservedClassLikeSymbols.isEmpty() && pendingClassLikeHeaders.isEmpty() && classLikeHeadersInProgress.isEmpty() &&
                pendingGenericTypes.isEmpty(),
        ) {
            "CJO materialization cannot publish incomplete classifier headers"
        }
    }

    /** 共同固定点后，仅一次完成别名映射和不可变图冻结；此阶段不能新增物化工作。 */
    private fun freezeWorkingPackage() {
        check(workspaceCreated && transactionDepth == 0 && pendingGraph == null && workspaceFailure == null)
        requireCompletedPackageRoot()
        check(normalReferenceInitializers.values.all { it.state == NormalInitializerState.COMPLETE }) {
            "CJO cannot freeze pending or running normal initializers"
        }
        val ordinary =
            bodyState.identities
                .mapNotNull { (reference, identity) ->
                    bodyState.expressions[identity]?.let { reference to it }
                }.toMap()
        val aliasGraphs =
            java.util
                .IdentityHashMap<org.cangnova.cangjie.cfir.source.CfirSourceGraph, org.cangnova.cangjie.cfir.source.CfirSourceGraph>()
        val publications = java.util.IdentityHashMap(completedGraph.sourceGraphPublications)

        fun aliased(graph: org.cangnova.cangjie.cfir.source.CfirSourceGraph): org.cangnova.cangjie.cfir.source.CfirSourceGraph =
            aliasGraphs.getOrPut(graph) {
                check(
                    (graph.provenance as? org.cangnova.cangjie.cfir.source.CfirSourceGraphProvenance.Published)?.owner ===
                        sourceGraphPublicationOwner,
                ) {
                    "SOURCE publication requires the graph's actual decoding owner"
                }
                val aliases =
                    java.util
                        .IdentityHashMap<
                            org.cangnova.cangjie.cfir.CfirElement,
                            org.cangnova.cangjie.cfir.source.CfirSourceExpressionIdentity,
                        >()
                ordinary.forEach { (reference, expression) ->
                    val identity = bodyState.identities.getValue(reference)
                    if (identity in graph.expressions) aliases[expression] = identity
                }
                bodyState.additionalOrigins.forEach { (element, identity) ->
                    if (identity in graph.expressions) aliases[element] = identity
                }
                graph.withOriginAliases(aliases).also { final ->
                    // 历史发布 key 与本次成功根的原图收据，在最终出版时共同映射到最终图。
                    publications.entries.forEach { if (it.value === graph) it.setValue(final) }
                    check(graph in completedWorkGraphs || graph in completedGraph.sourceGraphPublications) {
                        "SOURCE publication requires a successful root receipt for its original graph"
                    }
                    publications[graph] = final
                    publications[final] = final
                }
            }
        sourceGraph = sourceGraph?.let { it.withGraph(aliased(it.graph)) }
        headerSourceGraph = headerSourceGraph?.let { it.withGraph(aliased(it.graph)) }
        bodyState.remapSourceGraphs(::aliased)
        val bodySnapshot = bodyState.snapshot()
        val publication =
            CompletedGraph(
                java.util.Collections.unmodifiableMap(HashMap(types)),
                java.util.Collections.unmodifiableMap(HashMap(declarations)),
                java.util.Collections.unmodifiableMap(HashMap(constraints)),
                sourceGraph,
                headerSourceGraph,
                java.util.Collections.unmodifiableMap(HashMap(sourceHeaders)),
                java.util.Collections.unmodifiableMap(HashMap(sourceFunctions)),
                java.util.Collections.unmodifiableMap(HashMap(constantValues)),
                java.util.Collections.unmodifiableMap(HashMap(constantRoots)),
                java.util.Collections.unmodifiableMap(java.util.IdentityHashMap(constantStorage)),
                java.util.Collections.unmodifiableMap(java.util.IdentityHashMap(sourcePositions)),
                java.util.Collections.unmodifiableMap(java.util.IdentityHashMap(callableSignatures)),
                java.util.Collections.unmodifiableSet(LinkedHashSet(initializationOwners)),
                bodySnapshot,
                sourceRegistry,
                java.util.Collections.unmodifiableMap(publications),
                java.util.Collections.unmodifiableMap(java.util.IdentityHashMap(definitionScopes)),
                java.util.Collections.unmodifiableMap(HashMap(positionFileBindings)),
                metadataSnapshots = sourceMetadataSnapshots,
                metadataGeneration = workingMetadataGeneration,
            )
        pendingGraph = publication
    }

    /** 成功、失败和取消均释放同一工作集，旧 published graph 不借用这些可变表。 */
    private fun releaseWorkspace() {
        check(transactionDepth == 0)
        activeRootCompletion = null
        pendingGraph = null
        sourceMetadataSnapshots = publishedGraph.metadataSnapshots
        types = HashMap()
        workingDeclarations = HashMap()
        workingDeclarationIndices = java.util.IdentityHashMap()
        constraints = HashMap()
        sourceGraph = null
        headerSourceGraph = null
        workingSourceHeaders = HashMap()
        workingSourceFunctions = HashMap()
        workingSourceFunctionIdentities = java.util.IdentityHashMap()
        constantValues = HashMap()
        constantRoots = HashMap()
        constantStorage = java.util.IdentityHashMap()
        sourcePositions = java.util.IdentityHashMap()
        callableSignatures = java.util.IdentityHashMap()
        initializationOwners = linkedSetOf()
        initializationWorkPending = false
        initializationSelections.clear()
        queuedInitializationSelections.clear()
        bodyState = CfirBodyDeserializationState()
        sourceRegistry = null
        workingMetadataGeneration = 0
        constantValuesInProgress.clear()
        pendingConstantInitializers.clear()
        pendingDeclarationCompletions.clear()
        pendingAnnotationBindings.clear()
        pendingDeclarationMetadata.clear()
        queuedDeclarationCompletions.clear()
        headerContentRequests.clear()
        declarationCompletionsInProgress.clear()
        queuedConstantVariables.clear()
        reservedClassLikeSymbols.clear()
        pendingClassLikeHeaders.clear()
        pendingClassLikeSelections.clear()
        classLikeHeadersInProgress.clear()
        pendingGenericTypes.clear()
        pendingGenericSelections.clear()
        reservedTypeParameters.clear()
        genericBoundsInProgress.clear()
        definitionScopes = java.util.IdentityHashMap()
        positionFileBindings = HashMap()
        completedWorkDeclarations.clear()
        completedWorkHeaders.clear()
        completedWorkInitializers.clear()
        completedWorkSelections.clear()
        completedWorkGraphs.clear()
        completedWorkSourceGraph = null
        workspaceFailure = null
        workspaceCreated = false
        normalReferenceInitializers.clear()
    }

    /**
     * 声明 header 的 identity/字段先完成，再填保存的值；类自身 static const 不可重入未完成类。
     * 新值及 evaluatedInitializer 在同一根事务完成后发布，不改写此前完成的值或字段集合。
     */
    internal fun enqueueConstantInitializer(
        variable: CfirVariable,
        info: PackageFormat.VarInfo,
        typeReference: UInt,
        hostPosition: Int,
    ) {
        check(transactionDepth != 0 && queuedConstantVariables.add(variable))
        pendingConstantInitializers.addLast(
            ConstantCompletion(checkNotNull(currentSourceSelection)) {
                val value =
                    try {
                        checkNotNull(constDeserializer.read(info, typeReference, hostPosition))
                    } catch (failure: RuntimeException) {
                        if (failure is java.util.concurrent.CancellationException ||
                            (failure !is IllegalArgumentException && failure !is IllegalStateException) ||
                            (failure as? CjoDeclarationDeserializationException)?.constantOwner != null
                        ) {
                            throw failure
                        }
                        throw CjoDeclarationDeserializationException(this, checkNotNull(variable.cjoDeclarationIndex), failure)
                    }
                variable.evaluatedInitializer =
                    CfirEvaluatorResult.Evaluated(
                        CfirConstantValueExpression(source = null, constantValue = value),
                    )
            },
        )
    }

    /** 允许值的真实 classifier header 继续登记常量依赖，直到整个相连值产品完成。 */
    internal fun completeConstantInitializers() {
        check(transactionDepth != 0)
        while (pendingConstantInitializers.isNotEmpty()) {
            completeTypeHeaders()
            val pending = pendingConstantInitializers.removeFirst()
            withSourceSelection(pending.selection, pending.complete)
        }
        completeTypeHeaders()
    }

    /** Type-first 与 declaration-first 同一个 d 身份；先登记自身 TP，再允许解析递归 self 类型。 */
    internal fun reserveClassLikeSymbol(index: Int): CfirClassLikeSymbol<*> {
        requireSourceDeclaration(index)
        (declarations[index] as? CfirClassLikeDeclaration)?.let { return it.symbol }
        reservedClassLikeSymbols[index]?.let { return it }
        val wire = checkNotNull(pkg.allDecls(index))
        check(sourceHeaderRegistry.declarations.containsKey((index + 1).toUInt())) { "CJO classifier has no owning root" }
        val classId = checkNotNull(fullIdResolver.resolveClassIdOfDeclaration(index))
        val symbol =
            when (wire.kind) {
                PackageFormat.DeclKind.ClassDecl -> {
                    CfirClassSymbol(classId, useFixedSymbolLookupTag = true)
                }

                PackageFormat.DeclKind.InterfaceDecl -> {
                    CfirInterfaceSymbol(classId, useFixedSymbolLookupTag = true)
                }

                PackageFormat.DeclKind.StructDecl -> {
                    CfirStructSymbol(classId, useFixedSymbolLookupTag = true)
                }

                PackageFormat.DeclKind.EnumDecl -> {
                    CfirEnumSymbol(classId, isRefEnum = false, useFixedSymbolLookupTag = true)
                }

                PackageFormat.DeclKind.TypeAliasDecl -> {
                    CfirTypeAliasSymbol(classId)
                }

                PackageFormat.DeclKind.BuiltInDecl -> {
                    val info = wire.info(PackageFormat.BuiltInInfo()) as PackageFormat.BuiltInInfo
                    val kind =
                        when (info.builtInType) {
                            PackageFormat.BuiltInType.Array -> CfirBuiltInTypeKind.ARRAY
                            PackageFormat.BuiltInType.VArray -> CfirBuiltInTypeKind.VARRAY
                            PackageFormat.BuiltInType.CPointer -> CfirBuiltInTypeKind.CPOINTER
                            PackageFormat.BuiltInType.CString -> CfirBuiltInTypeKind.CSTRING
                            PackageFormat.BuiltInType.CFunc -> CfirBuiltInTypeKind.CFUNC
                            else -> error("Invalid BuiltInType classifier")
                        }
                    CfirBuiltInTypeSymbol(classId, kind)
                }

                else -> {
                    error("FullId does not identify a class-like declaration")
                }
            }
        reservedClassLikeSymbols[index] = symbol
        pendingClassLikeHeaders += index
        pendingClassLikeSelections.putIfAbsent(index, checkNotNull(currentSourceSelection))
        createDeclDeserializer().reserveClassLikeTypeParameters(index, symbol)
        return symbol
    }

    internal fun materializeClassLikeSymbol(fullId: PackageFormat.FullId): CfirClassLikeSymbol<*> {
        val target =
            fullIdResolver.resolve(fullId) as? ResolvedFullId.Declaration
                ?: error("Invalid classifier FullId")
        return if (target.source == ResolvedFullId.Declaration.Source.CURRENT_PACKAGE) {
            reserveClassLikeSymbol(target.declaration.zeroBasedIndex)
        } else {
            checkNotNull(materializeExternalDeclaration(target) as? CfirClassLikeDeclaration).symbol
        }
    }

    internal fun completeClassLikeHeader(
        index: Int,
        declaration: CfirClassLikeDeclaration,
    ) {
        check(reservedClassLikeSymbols[index] === declaration.symbol && declaration.symbol.isBound)
        reservedClassLikeSymbols.remove(index)
        pendingClassLikeHeaders.remove(index)
        pendingClassLikeSelections.remove(index)
    }

    /** 类型身份缓存不等于 bounds/header 完成；所有新增工作在值比较或根发布前排空。 */
    internal fun completeTypeHeaders() {
        check(transactionDepth != 0)
        while (pendingClassLikeHeaders.isNotEmpty() || pendingGenericTypes.isNotEmpty()) {
            while (pendingClassLikeHeaders.isNotEmpty()) {
                val index = pendingClassLikeHeaders.first()
                check(index !in classLikeHeadersInProgress) { "A classifier header is still being constructed" }
                withSourceSelection(pendingClassLikeSelections.getValue(index)) {
                    checkNotNull(createDeclDeserializer().deserializeCanonicalDeclaration(index) as? CfirClassLikeDeclaration)
                }
            }
            while (pendingGenericTypes.isNotEmpty()) {
                val index = pendingGenericTypes.first()
                withSourceSelection(pendingGenericSelections.getValue(index)) { createTypeDeserializer().completeGenericType(index) }
            }
        }
    }

    /** GenericParamDecl.type 可缺失；同表真实 GenericTyInfo 仍是其最终语义产品的索引。 */
    internal val genericTypeIndicesByParameter: Map<Int, List<Int>> by lazy {
        sourceHeaderRegistry.genericTypesByParameter
            .mapKeys { (parameter, _) -> parameter.toInt() - 1 }
            .mapValues { (_, references) -> references.map { it.toInt() - 1 } }
    }

    internal val packageIndex: CjoPackageIndex by lazy { CjoPackageIndex(header, pkg, sourcePath) }
    internal val lambdaHeaderOwners by lazy { CjoSourceOwnershipPlan.LambdaHeaderOwners(this.pkg) }
    internal val declarationEntries = mutableMapOf<Int, CjoDeclarationCacheEntry>()

    /** 当前 module/snapshot/mode 的 Lambda wire index 对应唯一匿名函数；不跨读取模式共用。 */
    internal val anonymousFunctionEntries = mutableMapOf<Int, CjoAnonymousFunctionCacheEntry>()

    internal fun trackColdLambdaParameter(
        index: Int,
        expression: Int,
    ) {
        val completion = checkNotNull(activeRootCompletion)
        materialization.onCompletion(publish = {}, fail = { failure ->
            if (!completion.succeeded && !materialization.isPublicationPhase &&
                (failure as? CjoDeclarationDeserializationException)?.constantOwner == null
            ) {
                recordWireFailure(index, failure)
                recordAnonymousFunctionFailure(expression, failure)
            }
        })
    }

    internal fun recordAnonymousFunction(
        expression: Int,
        function: org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction,
    ) {
        val completion = checkNotNull(activeRootCompletion)
        var inserted: CjoAnonymousFunctionCacheEntry.Ready? = null
        materialization.onCompletion(
            publish = {
                val ready = CjoAnonymousFunctionCacheEntry.Ready(function)
                val previous = anonymousFunctionEntries.putIfAbsent(expression, ready)
                if (previous == null) inserted = ready
                check(previous == null || previous is CjoAnonymousFunctionCacheEntry.Ready && previous.function === function)
            },
            fail = { failure ->
                if (completion.succeeded || materialization.isPublicationPhase) {
                    inserted?.let { ready ->
                        check(anonymousFunctionEntries[expression] === ready)
                        check(anonymousFunctionEntries.remove(expression, ready))
                    }
                } else {
                    recordAnonymousFunctionFailure(expression, failure)
                }
            },
        )
    }

    private fun recordAnonymousFunctionFailure(
        expression: Int,
        failure: Throwable,
    ) {
        // 对位 Kotlin storage 的 transient 失败：取消不是 wire 输入的结果，解除后仍须可重试。
        if (failure is VirtualMachineError || shouldIjPlatformExceptionBeRethrown(failure)) return
        if ((failure as? CjoDeclarationDeserializationException)?.constantOwner == null) {
            anonymousFunctionEntries.putIfAbsent(expression, CjoAnonymousFunctionCacheEntry.Failed(failure))
        }
    }

    internal val materialization: CjoDeclarationMaterialization
        get() = binding.dependencyManager.deserializedSymbolLookups.materialization()

    internal fun canonical(): CfirDeserializationContext = binding.dependencyManager.deserializedSymbolLookups.canonical(this)

    /** 同包不同模式独立物化；不允许用 FULL 的结果补 signature-only 缓存。 */
    internal fun withMode(requested: CjoDeserializationMode): CfirDeserializationContext {
        if (mode == requested) return canonical()
        val changed =
            CfirDeserializationContext(
                pkg = pkg,
                header = header,
                moduleData = moduleData,
                cjoManager = cjoManager,
                classSymbolLookup = binding.dependencyManager.deserializedSymbolLookups.forBinding(binding, moduleData, requested),
                sourcePath = sourcePath,
                implicitSystemAnnotations = implicitSystemAnnotations,
                mode = requested,
                binding = binding,
                snapshotIdentity = snapshotIdentity,
                packageContextProvider = packageContextProvider,
            )
        return changed.canonical()
    }

    /** 导入使用目标 provider 的 manager、module、语言设置与模式，不创建 consumer 的目标副本。 */
    internal fun importedContext(packageName: String): CfirDeserializationContext =
        checkNotNull(packageContextOrNull(packageName)) {
            "Cannot load CJO FullId target package $packageName"
        }.canonical()

    /** ClassId 只用于目标包内查询；目标模块由 metadata provider 先确定，禁止 session/PSI 查询。 */
    internal fun lookupClassLikeSymbol(
        classId: org.cangnova.cangjie.name.ClassId,
    ): org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol<*>? = classSymbolLookup.getClassLikeSymbolByClassId(classId)

    /** primitive 没有普通 CJO Decl；其 module/session 由实际 std.core 元数据 owner 决定。 */
    internal fun lookupPrimitiveTypeSymbol(kind: PrimitiveTypeKind): CfirPrimitiveTypeSymbol {
        check(kind.isExposedBuiltinClassifier) { "CJO primitive qualifier has a non-language type" }
        val coreName = StandardNames.FqNames.core.asString()
        val owner = if (header.fullPkgName == coreName) this else importedContext(coreName)
        return CfirPrimitiveDeclarationFactory
            .getInstance(owner.moduleData.session, owner.moduleData)
            .getDeclaration(kind)
            .symbol
    }

    /** wire 投影引用本次物化的同一个拥有根；不另建声明树或替身符号。 */
    internal fun recordWireHeader(
        index: Int,
        root: CfirDeclaration,
        wireSymbol: CfirBasedSymbol<*>,
    ) {
        check(inMaterialization && materialization.lock.isHeldByCurrentThread)
        check(root.symbol.isBound && wireSymbol.isBound)
        val record = CfirDeserializedDeclaration(root, wireSymbol)
        val completion = checkNotNull(activeRootCompletion)
        when (val previous = declarationEntries[index]) {
            is CjoDeclarationCacheEntry.Header -> {
                check(previous.record.declarationRoot === root && previous.record.wireSymbol === wireSymbol)
                return
            }

            is CjoDeclarationCacheEntry.Ready -> {
                check(previous.record.declarationRoot === root && previous.record.wireSymbol === wireSymbol)
                return
            }

            is CjoDeclarationCacheEntry.Failed -> {
                throw previous.failure
            }

            CjoDeclarationCacheEntry.Building, null -> {
                Unit
            }
        }
        declarationEntries[index] = CjoDeclarationCacheEntry.Header(record)
        materialization.onCompletion(
            publish = {
                if (root is CfirPatternVariable && wireSymbol !== root.symbol) {
                    // 普通 VarDecl 的真实拥有根及绑定 leaf 随共享事务完成一起前进。
                    root.replaceResolvePhase(CfirResolvePhase.BODY_RESOLVE)
                    wireSymbol.cfir.replaceResolvePhase(CfirResolvePhase.BODY_RESOLVE)
                }
                declarationEntries[index] = CjoDeclarationCacheEntry.Ready(record)
            },
            fail = { failure ->
                if (completion.succeeded || materialization.isPublicationPhase) {
                    val current = declarationEntries[index]
                    if ((current is CjoDeclarationCacheEntry.Header && current.record === record) ||
                        (current is CjoDeclarationCacheEntry.Ready && current.record === record)
                    ) {
                        declarationEntries.remove(index)
                    }
                    return@onCompletion
                }
                val rejection = failure as? CjoDeclarationDeserializationException
                val constantOwner = rejection?.constantOwner
                if (constantOwner == null || constantOwner === this && rejection.declarationIndex == index) {
                    recordWireFailure(index, failure)
                } else {
                    // A rejected constant can pull valid classifier/member headers into its transaction.
                    // Discard those pending headers so a later independent read can bind them again.
                    if ((declarationEntries[index] as? CjoDeclarationCacheEntry.Header)?.record === record) {
                        declarationEntries.remove(index)
                    }
                }
            },
        )
    }

    internal fun recordWireFailure(
        index: Int,
        failure: Throwable,
    ) {
        val previous = declarationEntries[index]
        if (previous is CjoDeclarationCacheEntry.Failed ||
            previous is CjoDeclarationCacheEntry.Ready && publishedGraph.declarations[index] === previous.record.declarationRoot
        ) {
            return
        }
        // 对位 Kotlin LockBasedStorageManager：取消或 VM 错误恢复未计算状态，不记为损坏的 CJO。
        if (failure is VirtualMachineError || shouldIjPlatformExceptionBeRethrown(failure)) {
            declarationEntries.remove(index)
            return
        }
        val accepted =
            (failure as? CjoDeclarationDeserializationException)?.takeIf {
                it.packageName == header.fullPkgName && it.declarationIndex == index && it.mode == mode
            } ?: CjoDeclarationDeserializationException(header.fullPkgName, index, mode, failure)
        declarationEntries[index] = CjoDeclarationCacheEntry.Failed(accepted)
    }

    /** 包级变量的 wire binding 只投影其真实拥有根；两者共享一个已发布 d 条目。 */
    internal fun publishedDeclarationRoot(declaration: CfirDeclaration): CfirDeclaration? =
        materialization.withLock {
            if (declaration in publishedGraph.declarationIdentities) return@withLock declaration
            val index = declaration.cjoDeclarationIndex ?: return@withLock null
            val record = (declarationEntries[index] as? CjoDeclarationCacheEntry.Ready)?.record ?: return@withLock null
            record.declarationRoot.takeIf {
                record.wireSymbol === declaration.symbol && record.wireSymbol.isBound &&
                    record.wireSymbol.cfir === declaration && publishedGraph.declarations[index] === it
            }
        }

    /** 完成根的 initializer 收据独立于公开快照，普通引用不能因旧快照未发布而重复生产。 */
    internal fun completedInitializer(variable: CfirVariable): org.cangnova.cangjie.cfir.expressions.CfirExpression? =
        materialization.withLock {
            if (workspaceCreated) completedWorkInitializers[variable] else publishedGraph.bodies.initializer(variable)
        }

    private enum class NormalInitializerState { PENDING, RUNNING, COMPLETE }

    private class NormalReferenceInitializer(
        val complete: () -> Unit,
        var state: NormalInitializerState = NormalInitializerState.PENDING,
    )

    private val normalReferenceInitializers = LinkedHashMap<Int, NormalReferenceInitializer>()

    /** 显式声明读取与后置完成执行同一个实际 producer；运行中的自引用不取得完成资格。 */
    internal fun completeNormalReferenceInitializer(index: Int) {
        materialization.requireWorkPhase()
        val work = normalReferenceInitializers[index] ?: return
        when (work.state) {
            NormalInitializerState.PENDING -> {
                work.state = NormalInitializerState.RUNNING
                work.complete()
                work.state = NormalInitializerState.COMPLETE
            }

            NormalInitializerState.RUNNING -> {
                error("CJO declaration has a running normal initializer: $index")
            }

            NormalInitializerState.COMPLETE -> {
                Unit
            }
        }
    }

    /** 只有普通 FULL wire reference 才请求该变量自己的 initializer。 */
    internal fun enqueueNormalReferenceInitializer(
        index: Int,
        complete: () -> Unit,
    ) {
        materialization.requireWorkPhase()
        if (index in normalReferenceInitializers) return
        val work = NormalReferenceInitializer(complete)
        normalReferenceInitializers[index] = work
        materialization.postCompute { completeNormalReferenceInitializer(index) }
        materialization.onCompletion(
            publish = { check(normalReferenceInitializers.remove(index) === work) },
            fail = { normalReferenceInitializers.remove(index) },
        )
    }

    internal fun headerRecordOrNull(index: Int): CfirDeserializedDeclaration? =
        when (val entry = declarationEntries[index]) {
            is CjoDeclarationCacheEntry.Header -> entry.record
            is CjoDeclarationCacheEntry.Ready -> entry.record
            is CjoDeclarationCacheEntry.Failed -> throw entry.failure
            else -> null
        }

    /** 导入包索引 -> 同次取得的 target context/pool 索引；物化不再按包名重新选目标。 */
    internal val importedPackageIndices = ConcurrentHashMap<Int, CjoImportedPackage>()

    /** FullId 统一解析器。 */
    internal val fullIdResolver: CjoFullIdResolver by lazy(LazyThreadSafetyMode.PUBLICATION) {
        CjoFullIdResolver(this)
    }

    private var sourceSelectionThread: Thread? = null
    private var sourceSelection: CjoSourceContentSelection? = null

    internal val inMaterialization: Boolean get() = transactionDepth != 0
    internal val currentSourceSelection: CjoSourceContentSelection?
        get() = if (sourceSelectionThread === Thread.currentThread()) sourceSelection else null

    internal fun selectedSourceGraph(roots: List<CjoSourceContentRoot>): CfirDeserializedSourceGraph? =
        if (materialization.lock.isHeldByCurrentThread && workspaceCreated) {
            completedWorkSelections[roots]
        } else {
            completedGraph.bodies.selectedGraphs[roots]
        }

    /** 请求不继承外层全集；队列的null scope表示必须从自己的原槽重新取得显式授权。 */
    internal fun <T> withSourceSelection(
        selection: CjoSourceContentSelection?,
        action: () -> T,
    ): T {
        check(transactionDepth != 0)
        if (selection != null) check(selection.ownedContent.ownerPackage === pkg)
        val previousSelection = sourceSelection
        val previousThread = sourceSelectionThread
        sourceSelection = selection
        sourceSelectionThread = Thread.currentThread()
        return try {
            action()
        } finally {
            sourceSelection = previousSelection
            sourceSelectionThread = previousThread
        }
    }

    internal fun requireSourceDeclaration(declarationIndex: Int) {
        val selection = checkNotNull(currentSourceSelection) { "A declaration requires its explicit SOURCE header demand" }
        check((declarationIndex + 1).toUInt() in selection.borrowedContexts.declarations) {
            "SOURCE declaration d ${declarationIndex + 1} is outside its frozen header demand"
        }
    }

    /** 缓存命中也必须检查同包冻结的type槽；planner负责完整结构/type/TP固定点。 */
    internal fun requireSourceTypeIdentity(typeIndex: Int) {
        val selection = checkNotNull(currentSourceSelection) { "A type requires its explicit SOURCE metadata demand" }
        check((typeIndex + 1).toUInt() in selection.types) {
            "SOURCE type ${typeIndex + 1} is outside its frozen typed demand"
        }
    }

    /** 通过所属管理器解析位置自己的源码包，声明的二进制归属仍由当前 context 持有。 */
    internal fun sourceLocation(position: Position?): CjSourceLocation? =
        CjoSourcePositionResolver.resolve(
            pkg,
            position,
            object : org.cangnova.cangjie.cfir.serialization.cjo.CjoLoadedPackageProvider {
                override fun loadPackageSnapshot(fullPkgName: String) = importedSnapshot(fullPkgName)
            },
        )

    /** 原保存槽与诊断锚点同时捕获；无效行列仍保留存在性和全部标量。 */
    internal fun sourcePositions(
        begin: Position?,
        end: Position?,
    ): CfirSourceImportedPosition {
        check(transactionDepth != 0)

        fun record(position: Position?): CfirSourcePositionIdentity? =
            position?.let {
                CfirSourcePositionIdentity().also { identity ->
                    sourcePositions[identity] = CjoSavedSourcePosition(it.file, it.pkgId, it.line, it.column, it.ignore)
                }
            }
        return CfirSourceImportedPosition(sourceLocation(begin), sourceLocation(end), record(begin), record(end))
    }

    private val sourceExportBinderIdentity = Any()

    /** graph 携带的是原 owner 身份；只有此 context 的成功完成目录可以证明 membership。 */
    internal val sourceGraphPublicationOwner: org.cangnova.cangjie.cfir.serialization.cjo.CjoSourceGraphPublicationOwner
        get() = publishedContentSource as org.cangnova.cangjie.cfir.serialization.cjo.CjoSourceGraphPublicationOwner

    private fun completedGraphSnapshotOf(original: org.cangnova.cangjie.cfir.source.CfirSourceGraph): CjoSourceExportSnapshot =
        materialization.withLock {
            check(transactionDepth == 0) { "SOURCE export cannot capture a running materialization transaction" }
            check(
                (original.provenance as? org.cangnova.cangjie.cfir.source.CfirSourceGraphProvenance.Published)?.owner ===
                    sourceGraphPublicationOwner,
            ) {
                "SOURCE graph belongs to a different publication owner"
            }
            val completed = publishedGraph
            val final =
                checkNotNull(completed.sourceGraphPublications[original]) {
                    "SOURCE graph was not successfully published by its actual context"
                }
            exportSnapshot(completed, checkNotNull(loadedPackage), final)
        }

    /** 仅读取所选 e 的保存字段和既有 header 证明；VArray 的 unused factory 不进入 binder。 */
    internal fun savedSourceReference(reference: PackageFormat.FullId?): org.cangnova.cangjie.cfir.source.CfirSourceSavedReference {
        val target =
            when (reference?.pkgId) {
                null -> {
                    org.cangnova.cangjie.cfir.serialization.cjo.CjoSavedSourceReference.Target.Missing
                }

                org.cangnova.cangjie.cfir.serialization.cjo.PackageIndex.INVALID.value -> {
                    org.cangnova.cangjie.cfir.serialization.cjo.CjoSavedSourceReference.Target.Invalid
                }

                org.cangnova.cangjie.cfir.serialization.cjo.PackageIndex.CURRENT.value -> {
                    val header =
                        checkNotNull(sourceHeaderRegistry.declarations[reference.index]) {
                            "A saved-only SOURCE reference requires its actual registered declaration header"
                        }
                    org.cangnova.cangjie.cfir.serialization.cjo.CjoSavedSourceReference.Target.Current(
                        reference.index.toInt() - 1,
                        header.wire.kind,
                    )
                }

                org.cangnova.cangjie.cfir.serialization.cjo.PackageIndex.PACKAGE_REFERENCE.value -> {
                    org.cangnova.cangjie.cfir.serialization.cjo.CjoSavedSourceReference.Target.Package(
                        checkNotNull(reference.decl),
                        reference.index,
                    )
                }

                else -> {
                    require(reference.pkgId >= 0 && reference.pkgId < pkg.importsLength)
                    org.cangnova.cangjie.cfir.serialization.cjo.CjoSavedSourceReference.Target.External(
                        checkNotNull(pkg.imports(reference.pkgId)),
                        checkNotNull(reference.decl),
                    )
                }
            }
        return org.cangnova.cangjie.cfir.serialization.cjo.CjoSavedSourceReference(
            sourceExportBinderIdentity,
            target,
            reference?.decl,
            reference?.index ?: 0u,
        )
    }

    /** 只导出同一实际 context 已完成的产品；不交出事务工作容器或活动 reader。 */
    internal fun sourceExportSnapshot(
        source: org.cangnova.cangjie.cfir.serialization.cjo.CjoLoadedPackage,
        includeContent: Boolean,
    ): CjoSourceExportSnapshot =
        materialization.withLock {
            check(transactionDepth == 0) { "SOURCE export cannot capture a running materialization transaction" }
            check(source === loadedPackage)
            val completed = publishedGraph
            val graph = if (includeContent) checkNotNull(completed.source).graph else checkNotNull(completed.headerSource).graph
            exportSnapshot(completed, source, graph)
        }

    private fun exportSnapshot(
        completed: CompletedGraph,
        source: org.cangnova.cangjie.cfir.serialization.cjo.CjoLoadedPackage,
        graph: org.cangnova.cangjie.cfir.source.CfirSourceGraph,
    ): CjoSourceExportSnapshot {
        check(source === loadedPackage && completed.sourceGraphPublications[graph] === graph)
        return CjoSourceExportSnapshot(
            source,
            sourceExportBinderIdentity,
            moduleData.session,
            graph,
            completed.declarations,
            completed.types,
            completed.sourceHeaders,
            completed.sourcePositions,
            completed.constantStorage,
            completed.constantRoots,
            completed,
            completed.sourceGraphPublications,
            completed.positionFileBindings,
        )
    }

    /** 原 request 的 source/binder/session 和 canonical d 必须同时属于当前 context。 */
    internal fun definitionRequestViolation(request: org.cangnova.cangjie.cfir.serialization.cjo.CjoDefinitionSnapshotRequest): String? =
        materialization.withLock {
            if (request.source !== loadedPackage || request.binderIdentity !== sourceExportBinderIdentity ||
                request.domain !== moduleData.session
            ) {
                return@withLock "Definition request belongs to a different source/binder/session"
            }
            (request.seeds + request.contents.map { it.declaration }).forEach { declaration ->
                val origin = declaration.cjoDeclarationOrigin
                if (origin == null || !declaration.symbol.isBound || declaration.symbol.cfir !== declaration ||
                    declaration.contentSource !== publishedContentSource ||
                    publishedGraph.declarations[origin.declarationIndex] !== declaration
                ) {
                    return@withLock "Definition request requires the original published canonical d binding"
                }
            }
            null
        }

    internal fun matchesDefinitionSource(request: org.cangnova.cangjie.cfir.serialization.cjo.CjoDefinitionSnapshotRequest): Boolean =
        request.source === loadedPackage && request.binderIdentity === sourceExportBinderIdentity && request.domain === moduleData.session

    internal fun registerDefinitionScope(
        request: org.cangnova.cangjie.cfir.serialization.cjo.CjoDefinitionSnapshotRequest,
        roots: List<CjoSourceContentRoot>,
        declarations: Set<UInt>,
        functions: Set<CjoSourceFunctionIdentity>,
        patterns: Set<Int>,
    ) {
        check(transactionDepth != 0 && matchesDefinitionSource(request))
        check(bodyState.selectedGraphs.containsKey(roots)) { "Definition scope requires its actual completed SOURCE selection" }
        val graph = bodyState.selectedGraphs.getValue(roots)
        declarations.forEach { reference ->
            val declaration = this.declarations.getValue(reference.toInt() - 1)
            check(
                declaration.symbol.isBound && declaration.symbol.cfir === declaration &&
                    declaration.contentSource === publishedContentSource,
            )
            check(graph.graph.declarationOwners.containsKey(declaration)) { "Definition scope lacks its actual declaration owner product" }
        }
        functions.forEach { identity ->
            val function = sourceFunctions.getValue(identity)
            check(
                graph.graph.functionHeaders[function] === sourceHeaders.getValue(function),
            ) { "Definition scope lacks its actual F header product" }
        }
        patterns.forEach { position -> graph.graph.pattern(bodyState.patternIdentities.getValue(position)) }
        graph.selection.typeBindings
            .filter { it.reference != 0u }
            .forEach { types.getValue(it.reference.toInt() - 1) }
        val files = completeDefinitionPositionFiles(request, graph.graph, declarations)
        check(
            definitionScopes.putIfAbsent(
                request.identity,
                DefinitionScope(request, roots.toList(), declarations.toList(), functions.toSet(), patterns.toSet(), files),
            ) ==
                null,
        ) {
            "A definition request cannot replace its completed scope"
        }
    }

    /** 只查成功 request 目录；别名升级由同一次 body/graph publication 提供最终图。 */
    internal fun completedDefinitionSnapshot(
        request: org.cangnova.cangjie.cfir.serialization.cjo.CjoDefinitionSnapshotRequest,
    ): org.cangnova.cangjie.cfir.serialization.cjo.CjoDefinitionSnapshotResult.Completed? =
        materialization.withLock {
            check(transactionDepth == 0) { "Definition snapshot cannot observe a running materialization" }
            val completed = publishedGraph
            val scope = completed.definitionScopes[request.identity] ?: return@withLock null
            check(scope.request === request && matchesDefinitionSource(request))
            val graph = completed.bodies.selectedGraphs.getValue(scope.roots)
            val definitions =
                scope.declarations.associate { reference ->
                    reference.toInt() - 1 to
                        completed.declarations.getValue(reference.toInt() - 1)
                }
            val borrowed =
                graph.selection.borrowedContexts.declarations.keys
                    .filterNot { it in scope.declarations }
                    .associate { reference -> reference.toInt() - 1 to completed.declarations.getValue(reference.toInt() - 1) }
            val owners = java.util.IdentityHashMap<CfirDeclaration, CfirDeclaration?>()
            definitions.values.forEach { owners[it] = graph.graph.declarationOwners.getValue(it) }
            val selection =
                org.cangnova.cangjie.cfir.serialization.cjo.CjoDefinitionSnapshotSelection(
                    request,
                    scope,
                    definitions,
                    borrowed,
                    owners,
                    scope.functions.associate { it.tablePosition to completed.sourceFunctions.getValue(it) },
                    scope.patterns.associateWith { completed.bodies.patternIdentities.getValue(it) },
                    scope.patterns.filterNot { it in graph.selection.ownedContent.patterns }.toSet(),
                    scope.roots,
                    graph.selection.declarationBindings.map { binding ->
                        org.cangnova.cangjie.cfir.serialization.cjo.CjoDefinitionDeclarationBinding(
                            binding.site,
                            org.cangnova.cangjie.cfir.serialization.cjo.CjoExpressionTargetMetadata(
                                binding.target.pkgId,
                                binding.target.decl,
                                binding.target.index,
                            ),
                        )
                    },
                    graph.selection.typeBindings.map { binding ->
                        org.cangnova.cangjie.cfir.serialization.cjo.CjoDefinitionTypeBinding(
                            binding.site,
                            binding.reference,
                            if (binding.reference == 0u) null else completed.types.getValue(binding.reference.toInt() - 1),
                        )
                    },
                    scope.positionFiles.associateWith { completed.positionFileBindings.getValue(it) },
                )
            org.cangnova.cangjie.cfir.serialization.cjo.CjoDefinitionSnapshotResult.Completed(
                exportSnapshot(completed, request.source, graph.graph),
                selection,
            )
        }

    /** 只解析所选声明/载荷的原位置，不扫描其它位置或借 FILE 读取源码/声明。 */
    private fun completeDefinitionPositionFiles(
        request: org.cangnova.cangjie.cfir.serialization.cjo.CjoDefinitionSnapshotRequest,
        graph: org.cangnova.cangjie.cfir.source.CfirSourceGraph,
        definitions: Set<UInt>,
    ): Set<org.cangnova.cangjie.cfir.serialization.cjo.CjoSavedFileReference> {
        check(transactionDepth != 0 && matchesDefinitionSource(request))
        val files = linkedSetOf<org.cangnova.cangjie.cfir.serialization.cjo.CjoSavedFileReference>()

        fun bind(
            packageIndex: UInt,
            fileIndex: UInt,
        ) {
            val reference =
                org.cangnova.cangjie.cfir.serialization.cjo
                    .CjoSavedFileReference(packageIndex, fileIndex)
            files += reference
            if (positionFileBindings.containsKey(reference)) return
            val binding =
                if (packageIndex == 0u && fileIndex == 0u) {
                    org.cangnova.cangjie.cfir.serialization.cjo.CjoPositionFileBinding.NoFile(
                        request.source,
                        sourceGraphPublicationOwner,
                        sourceExportBinderIdentity,
                        moduleData.session,
                        reference,
                    )
                } else {
                    val target =
                        if (packageIndex == 0u) {
                            request.source
                        } else {
                            require(packageIndex <= pkg.importsLength.toUInt()) { "A scoped Position requires its actual import slot" }
                            checkNotNull(importedSnapshot(checkNotNull(pkg.imports(packageIndex.toInt() - 1)))) {
                                "A scoped Position requires its actually selected imported source"
                            }
                        }
                    val ordinal =
                        if (packageIndex == 0u) {
                            require(fileIndex in 1u..target.pkg.allFilesLength.toUInt()) { "Invalid current scoped FILE ordinal" }
                            fileIndex.toInt() - 1
                        } else {
                            require(fileIndex < target.pkg.allFilesLength.toUInt()) { "Invalid imported scoped FILE ordinal" }
                            fileIndex.toInt()
                        }
                    // LoadedPackage 的原 allFiles 表仍是独立只读目录，不借 source/common 混合 CfirFile 向量。
                    checkNotNull(target.pkg.allFiles(ordinal))
                    org.cangnova.cangjie.cfir.serialization.cjo.CjoPositionFileBinding.Loaded(
                        request.source,
                        sourceGraphPublicationOwner,
                        sourceExportBinderIdentity,
                        moduleData.session,
                        reference,
                        org.cangnova.cangjie.cfir.serialization.cjo.CjoSnapshotTableEntry(
                            target,
                            org.cangnova.cangjie.cfir.serialization.cjo.CjoSnapshotTableDomain.FILE,
                            ordinal,
                        ),
                    )
                }
            positionFileBindings[reference] = binding
        }

        fun position(position: PackageFormat.Position?) {
            position?.let { bind(it.pkgId, it.file) }
        }

        fun imported(position: org.cangnova.cangjie.cfir.source.CfirSourceImportedPosition?) {
            listOfNotNull(position?.beginIdentity, position?.endIdentity).forEach { identity ->
                val saved = sourcePositions.getValue(identity)
                bind(saved.pkgId, saved.file)
            }
        }

        fun pattern(pattern: org.cangnova.cangjie.cfir.source.CfirSourcePattern) {
            imported(pattern.importedPosition)
            pattern.patterns.forEach(::pattern)
        }
        definitions.forEach { reference ->
            val declaration = checkNotNull(pkg.allDecls(reference.toInt() - 1))
            position(declaration.begin)
            position(declaration.end)
            position(declaration.identifierPos)
            declaration.generic?.let { generic ->
                (0 until generic.constraintsLength).forEach { index ->
                    val constraint = checkNotNull(generic.constraints(index))
                    position(constraint.begin)
                    position(constraint.end)
                }
            }
            if (declaration.infoType == PackageFormat.DeclInfo.EnumInfo) {
                position((declaration.info(PackageFormat.EnumInfo()) as PackageFormat.EnumInfo).ellipsisPos)
            }
        }
        (graph.expressions.values + graph.borrowedExpressions.values).forEach { record ->
            imported(record.importedPosition)
            record.payload.patterns().forEach(::pattern)
        }
        graph.declarationPatterns.values.forEach(::pattern)
        return java.util.Collections.unmodifiableSet(files)
    }

    /** 按 FullId 的包与声明下标，通过拥有该包的真实 provider context 物化 canonical 声明。 */
    internal fun deserializeInitializationDependency(
        targetSourcePath: java.nio.file.Path?,
        fullPackageName: String,
        ownerDeclarationIndex: Int,
        declarationIndex: Int,
    ): CfirDeclaration? {
        val target =
            if (header.fullPkgName == fullPackageName && sourcePath == targetSourcePath) {
                this
            } else {
                packageContextOrNull(fullPackageName) ?: return null
            }
        if (targetSourcePath != target.sourcePath) return null
        return target.createDeclDeserializer().deserializeInitializationDependency(ownerDeclarationIndex, declarationIndex)
    }

    /**
     * `CfirDeclDeserializer` / `CfirTypeDeserializer` 都带有调用栈态，
     * 必须按次创建，不能像 Kotlin 的无栈 member deserializer 那样直接复用实例。
     */
    internal fun createTypeDeserializer(): CfirTypeDeserializer = CfirTypeDeserializer(this)

    /** 创建一次性的声明反序列化器，并配套创建同上下文的类型反序列化器。 */
    internal fun createDeclDeserializer(): CfirDeclDeserializer =
        if (currentSourceSelection != null) {
            CfirDeclDeserializer.forSourceGraph(this)
        } else {
            CfirDeclDeserializer(this, createTypeDeserializer())
        }

    /** 类型回指先恢复真实 owner 的参数域，当前域可读取尚未发布的已绑定参数壳。 */
    internal fun materializeTypeParameter(fullId: PackageFormat.FullId): CfirTypeParameter {
        val resolved =
            fullIdResolver.resolve(fullId) as? ResolvedFullId.Declaration
                ?: error("Generic type does not reference a declaration: ${fullIdResolver.describe(fullId)}")
        val index = resolved.declaration.zeroBasedIndex
        check(resolved.declaration.decl.kind == PackageFormat.DeclKind.GenericParamDecl)
        val parameter =
            if (resolved.source == ResolvedFullId.Declaration.Source.CURRENT_PACKAGE) {
                requireSourceDeclaration(index)
                reservedTypeParameters[index] ?: declarations[index] ?: createDeclDeserializer().deserializeCanonicalDeclaration(index)
            } else {
                materializeExternalDeclaration(resolved)
            }
        return checkNotNull(parameter as? CfirTypeParameter) {
            "Cannot materialize canonical generic parameter: ${fullIdResolver.describe(fullId)}"
        }
    }

    internal fun importedSnapshot(fullPackageName: String): org.cangnova.cangjie.cfir.serialization.cjo.CjoLoadedPackage? =
        packageContextOrNull(fullPackageName)?.loadedPackage

    internal fun materializeExternalDeclaration(target: ResolvedFullId.Declaration): CfirDeclaration? {
        check(target.packageIndex === target.targetContext.packageIndex)
        return target.targetContext.createDeclDeserializer().deserializeCanonicalDeclaration(target.declaration.zeroBasedIndex)
    }

    internal fun materializeExternalDefaults(
        target: ResolvedFullId.Declaration,
        parameters: List<CfirValueParameter>,
    ): Map<CfirValueParameter, org.cangnova.cangjie.cfir.expressions.CfirExpression?> {
        check(target.packageIndex === target.targetContext.packageIndex)
        val indices = parameters.map { checkNotNull(it.cjoDeclarationOrigin).declarationIndex }
        return target.targetContext.createDeclDeserializer().deserializeParameterDefaults(indices)
    }
}
