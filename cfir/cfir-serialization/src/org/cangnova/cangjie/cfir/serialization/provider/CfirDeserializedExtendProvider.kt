package org.cangnova.cangjie.cfir.serialization.provider

import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.extensionSignatureKey
import org.cangnova.cangjie.cfir.resolve.providers.CfirCompositeSymbolProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirExtendProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProvider
import org.cangnova.cangjie.cfir.session.services.CfirExtendTargetKey
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.types.PrimitiveTypeKind
import org.cangnova.cangjie.cfir.types.classId
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.expandedExtendTargetKey
import org.cangnova.cangjie.cfir.types.extendLookupKinds
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * 反序列化 extend provider。
 *
 * 除了按目标类型建索引，也要把 extend 内部 callable 映射回 owner extend，
 * 这样库符号路径与源码路径在 substitution scope 上保持一致。
 *
 * 采用按包懒装载 + 轻量 `.cjo` extend 目标摘要过滤，避免单包查询或单文件诊断
 * 触发全部未导入标准库 `.cjo` 包的整包反序列化。
 */
class CfirDeserializedExtendProvider(
    /** 当前 session 可见的反序列化 symbol provider 列表。 */
    private val providers: List<AbstractCfirDeserializedSymbolProvider>,
) : CfirExtendProvider {
    private val indexLock = Any()
    private val loadedPackages = ConcurrentHashMap<FqName, List<CfirExtend>>()
    private val loadedTargets = ConcurrentHashMap.newKeySet<CfirExtendTargetKey>()
    private val byTargetKey = linkedMapOf<CfirExtendTargetKey, MutableList<CfirExtend>>()
    private val byCallableSymbol = linkedMapOf<CfirCallableSymbol<*>, CfirExtend>()
    private val byDeclarationPackage = linkedMapOf<CfirExtend, FqName>()
    private val byStructuralKey = linkedMapOf<String, CfirExtend>()
    private val versionCounter = AtomicLong(0L)
    private val targetRoutingIndex: ExtendTargetRoutingIndex by lazy(LazyThreadSafetyMode.PUBLICATION) {
        buildTargetRoutingIndex()
    }

    @Volatile
    private var allPackagesLoaded = false

    /** 每次新包 extend 写入索引时递增版本号，通知上游 scope 缓存刷新。 */
    override val modificationCount: Long
        get() = versionCounter.get()

    override fun getAllExtends(): List<CfirExtend> {
        ensureAllPackagesLoaded()
        return synchronized(indexLock) { byDeclarationPackage.keys.toList() }
    }

    /** 按规范化目标 key 查询库中声明的 extend；通过轻量包头路由索引跳过无关包并缓存已完成的目标查询。 */
    override fun getExtendsForTarget(targetKey: CfirExtendTargetKey): List<CfirExtend> {
        if (!allPackagesLoaded && targetKey !in loadedTargets) {
            for (packageFqName in targetRoutingIndex.candidatePackagesFor(targetKey)) {
                ensurePackageLoaded(packageFqName)
            }
            loadedTargets += targetKey
        }
        return synchronized(indexLock) { byTargetKey[targetKey]?.toList().orEmpty() }
    }

    override fun getExtendsForTarget(
        targetKey: CfirExtendTargetKey,
        packageFqName: FqName,
    ): List<CfirExtend> {
        val mayMatch =
            providers.any { provider ->
                val quick = provider.quickExtendTargetIndex(packageFqName.asString())
                quick == null || quick.mightMatch(targetKey)
            }
        if (!mayMatch) return emptyList()
        ensurePackageLoaded(packageFqName)
        return synchronized(indexLock) {
            byTargetKey[targetKey].orEmpty().filter { byDeclarationPackage[it] == packageFqName }
        }
    }

    /** 按 class-like 目标类型查询 extend。 */
    override fun getExtendsForClass(classId: ClassId): List<CfirExtend> =
        getExtendsForTarget(CfirExtendTargetKey.ClassLike(classId))

    /** 查询指定包内所有顶层 extend 声明。 */
    override fun getExtendsInPackage(packageFqName: FqName): List<CfirExtend> =
        ensurePackageLoaded(packageFqName)

    /** 查询内建基础类型族对应的 extend 声明。 */
    override fun getExtendsForBuiltinType(kind: PrimitiveTypeKind): List<CfirExtend> =
        kind.extendLookupKinds.flatMap { getExtendsForClass(it.classId) }.distinct()

    /** 通过 extend 成员 callable 符号反查其所属 extend；仅装载该 callable 所在包。 */
    override fun getContainingExtend(symbol: CfirCallableSymbol<*>): CfirExtend? {
        synchronized(indexLock) { byCallableSymbol[symbol] }?.let { return it }
        ensurePackageLoaded(symbol.callableId.packageName)
        return synchronized(indexLock) { byCallableSymbol[symbol] }
    }

    /** 反查反序列化 extend 所属包名。 */
    override fun getPackageFqName(extend: CfirExtend): FqName? {
        synchronized(indexLock) { byDeclarationPackage[extend] }?.let { return it }
        ensureAllPackagesLoaded()
        return synchronized(indexLock) { byDeclarationPackage[extend] }
    }

    /** 按「接收者 + 父类型」结构签名查询 extend。 */
    override fun getExtendByStructuralKey(key: String): CfirExtend? {
        synchronized(indexLock) { byStructuralKey[key] }?.let { return it }
        ensureAllPackagesLoaded()
        return synchronized(indexLock) { byStructuralKey[key] }
    }

    /** 反序列化声明不携带可作为 use-site 身份的源码文件。 */
    override fun getContainingFile(extend: CfirExtend): CfirFile? = null

    /** 按需装载单个包的顶层 extend 并增量写入多维索引。 */
    private fun ensurePackageLoaded(packageFqName: FqName): List<CfirExtend> {
        loadedPackages[packageFqName]?.let { return it }
        val loaded = linkedSetOf<CfirExtend>()
        for (provider in providers) {
            val extends = provider.getTopLevelExtendDeclarations(packageFqName)
            if (extends.isNotEmpty()) {
                loaded.addAll(extends)
            }
        }
        val frozen = loaded.toList()
        synchronized(indexLock) {
            loadedPackages[packageFqName]?.let { return it }
            loadedPackages[packageFqName] = frozen
            if (frozen.isNotEmpty()) {
                for (extend in frozen) {
                    byDeclarationPackage[extend] = packageFqName
                    byStructuralKey.putIfAbsent(extend.extensionSignatureKey(), extend)
                    extend.extendedTypeRef.coneTypeOrNull?.expandedExtendTargetKey?.let { targetKey ->
                        val bucket = byTargetKey.getOrPut(targetKey) { mutableListOf() }
                        if (extend !in bucket) {
                            bucket.add(extend)
                        }
                    }
                    for (declaration in extend.declarations) {
                        val callableDeclaration = declaration as? CfirCallableDeclaration ?: continue
                        byCallableSymbol[callableDeclaration.symbol] = extend
                    }
                }
                versionCounter.incrementAndGet()
            }
            return frozen
        }
    }

    /** 装载所有可见包的顶层 extend（供全量枚举或结构签名回退查询使用）。 */
    private fun ensureAllPackagesLoaded() {
        if (allPackagesLoaded) return
        for (provider in providers) {
            val packageNames = provider.symbolNamesProvider.getPackageNames().orEmpty()
            for (packageName in packageNames) {
                ensurePackageLoaded(FqName(packageName))
            }
        }
        allPackagesLoaded = true
    }

    /** 为本代反序列化 provider 构建一次轻量目标路由索引，避免热路径重复扫描所有可见包。 */
    private fun buildTargetRoutingIndex(): ExtendTargetRoutingIndex {
        val byExact = linkedMapOf<CfirExtendTargetKey, MutableList<FqName>>()
        val byImportedPackage = linkedMapOf<FqName, MutableList<FqName>>()
        val fallback = linkedSetOf<FqName>()

        for (provider in providers) {
            val packageNames = provider.symbolNamesProvider.getPackageNames().orEmpty()
            for (packageName in packageNames) {
                val packageFqName = FqName(packageName)
                val quick = provider.quickExtendTargetIndex(packageName)
                if (quick == null) {
                    fallback += packageFqName
                    continue
                }
                if (!quick.hasTopLevelExtends) continue
                if (quick.hasUnclassifiedExtendTarget) {
                    fallback += packageFqName
                    continue
                }
                for (target in quick.exactExtendTargets) {
                    val bucket = byExact.getOrPut(target) { mutableListOf() }
                    if (packageFqName !in bucket) {
                        bucket += packageFqName
                    }
                }
                for (importedPkg in quick.importedPackageExtendTargets) {
                    val bucket = byImportedPackage.getOrPut(importedPkg) { mutableListOf() }
                    if (packageFqName !in bucket) {
                        bucket += packageFqName
                    }
                }
            }
        }

        return ExtendTargetRoutingIndex(
            packagesByExactTarget = byExact,
            packagesByImportedTargetPackage = byImportedPackage,
            fallbackPackages = fallback.toList(),
        )
    }

    private class ExtendTargetRoutingIndex(
        private val packagesByExactTarget: Map<CfirExtendTargetKey, List<FqName>>,
        private val packagesByImportedTargetPackage: Map<FqName, List<FqName>>,
        private val fallbackPackages: List<FqName>,
    ) {
        fun candidatePackagesFor(targetKey: CfirExtendTargetKey): List<FqName> {
            val exact = packagesByExactTarget[targetKey]
            val imported = targetKey.classIdOrNull?.packageFqName?.let { packagesByImportedTargetPackage[it] }
            if (exact == null && imported == null) return fallbackPackages
            return buildList {
                if (exact != null) addAll(exact)
                if (imported != null) addAll(imported)
                addAll(fallbackPackages)
            }.distinct()
        }
    }
}

/**
 * 展开 [CfirSymbolProvider] 树中的反序列化 provider。
 *
 * 该工具用于从任意符号 provider 集合中提取二进制 extend 元数据来源，供 entrypoint 的库
 * extend provider 与 LL/IDE 侧组合 extend provider 共用。
 */
fun CfirSymbolProvider.flattenDeserializedProviders(): List<AbstractCfirDeserializedSymbolProvider> {
    return when (this) {
        is CfirCompositeSymbolProvider -> providers.flatMap(CfirSymbolProvider::flattenDeserializedProviders)
        is AbstractCfirDeserializedSymbolProvider -> listOf(this)
        else -> emptyList()
    }
}

/** 依 FullId 所属包与声明索引，在 session provider 链中取回共享 CJO canonical 成员。 */
internal fun CfirSymbolProvider.deserializeCjoInitializationDependency(
    fullPackageName: String,
    ownerDeclarationIndex: Int,
    declarationIndex: Int,
): CfirDeclaration? = flattenDeserializedProviders().firstNotNullOfOrNull { provider ->
    provider.deserializeCjoInitializationDependency(fullPackageName, ownerDeclarationIndex, declarationIndex)
}
