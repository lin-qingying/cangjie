package org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders

import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectRootModificationTracker
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.extensionSignatureKey
import org.cangnova.cangjie.cfir.resolve.providers.CfirExtendProvider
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

/**
 * 物化 extend 的 provider：二进制 extend 若有对应 decompiled PSI，则以带 PSI 的物化声明对外提供。
 *
 * 按 `targetKey` / 包名惰性委托给 [binaryProvider]，避免冷启动时经由 `getAllExtends()` 急切加载
 * 全部标准库 `.cjo` 包；命中后再按需物化并缓存结果。没有匹配 PSI 时保留原二进制声明；物化失败与取消原样传播。
 */
internal class LLPsiBackedExtendProvider(
    private val binaryProvider: CfirExtendProvider,
    private val project: Project,
    private val materialize: (CfirExtend) -> CfirExtend?,
) : CfirExtendProvider {
    /**
     * CJO 索引与项目根变更会使二进制扩展缓存失效。
     * 真实源码 PSI 修改由 `LLCfirSessionInvalidationService` 整体重建 session；
     * 不绑定 `PsiModificationTracker`，避免 BODY_RESOLVE 惰性反编译库 PSI 误触发 scope 缓存抖动。
     */
    override val modificationCount: Long
        get() =
            binaryProvider.modificationCount +
                ProjectRootModificationTracker.getInstance(project).modificationCount

    /** 仅在调用方显式请求全量列表时才回退 `binaryProvider.getAllExtends()`。 */
    private val allBinaries: List<CfirExtend> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        deduplicateBinaries(binaryProvider.getAllExtends())
    }

    /** 按 targetKey 惰性缓存去重后的二进制 extend 列表，避免触发未导入 `.cjo` 包加载。 */
    private val byTargetCache = ConcurrentHashMap<CfirExtendTargetKey, List<CfirExtend>>()

    /** 按 (targetKey, packageFqName) 惰性缓存去重后的二进制 extend 列表。 */
    private val byTargetPackageCache = ConcurrentHashMap<Pair<CfirExtendTargetKey, FqName>, List<CfirExtend>>()

    /** 按包名惰性缓存去重后的二进制 extend 列表。 */
    private val byPackageCache = ConcurrentHashMap<FqName, List<CfirExtend>>()

    /** 二进制声明的物化结果缓存。 */
    private val effectiveCache = ConcurrentHashMap<CfirExtend, CfirExtend>()

    /** 物化成员 symbol -> 物化 extend。 */
    private val materializedCallableOwners = ConcurrentHashMap<CfirCallableSymbol<*>, CfirExtend>()

    /** 物化 extend -> 所属包（物化声明不在二进制索引里）。 */
    private val materializedPackages = ConcurrentHashMap<CfirExtend, FqName>()

    /** 只对二进制来源按完整结构键去重；源码 extend 原样保留。 */
    private fun deduplicateBinaries(extends: List<CfirExtend>): List<CfirExtend> {
        if (extends.size <= 1) return extends
        val seen = HashSet<String>(extends.size)
        val result = ArrayList<CfirExtend>(extends.size)
        for (binary in extends) {
            if (binary.source != null) {
                result += binary
            } else if (seen.add(LLExtendStructuralKeys.of(binary))) {
                result += binary
            }
        }
        return result
    }

    /** 按需物化单条二进制 extend（结果与包、成员归属一起缓存）。 */
    private fun effective(binary: CfirExtend): CfirExtend {
        effectiveCache[binary]?.let { return it }
        val value =
            if (binary.source != null) {
                binary
            } else {
                materialize(binary)?.also { materializedExtend ->
                    binaryProvider.getPackageFqName(binary)?.let { packageFqName ->
                        materializedPackages[materializedExtend] = packageFqName
                    }
                    materializedExtend.declarations.forEach { declaration ->
                        (declaration as? CfirCallableDeclaration)?.let { callable ->
                            materializedCallableOwners[callable.symbol] = materializedExtend
                        }
                    }
                } ?: binary
            }
        effectiveCache[binary] = value
        return value
    }

    /**
     * 批量枚举不物化：该入口主要服务于统计/全量遍历，物化 505 个 std extend 成本过高；
     * 成员解析/导航走按目标的查询，那里才按需物化。
     */
    override fun getAllExtends(): List<CfirExtend> = allBinaries

    override fun getExtendsForTarget(targetKey: CfirExtendTargetKey): List<CfirExtend> {
        val binaries =
            byTargetCache.computeIfAbsent(targetKey) {
                deduplicateBinaries(binaryProvider.getExtendsForTarget(it))
            }
        return binaries.map(::effective)
    }

    override fun getExtendsForTarget(
        targetKey: CfirExtendTargetKey,
        packageFqName: FqName,
    ): List<CfirExtend> {
        val binaries =
            byTargetPackageCache.computeIfAbsent(targetKey to packageFqName) { (key, pkg) ->
                deduplicateBinaries(binaryProvider.getExtendsForTarget(key, pkg))
            }
        return binaries.map(::effective)
    }

    override fun getExtendsForClass(classId: ClassId): List<CfirExtend> = getExtendsForTarget(CfirExtendTargetKey.ClassLike(classId))

    override fun getExtendsInPackage(packageFqName: FqName): List<CfirExtend> {
        val binaries =
            byPackageCache.computeIfAbsent(packageFqName) {
                deduplicateBinaries(binaryProvider.getExtendsInPackage(it))
            }
        return binaries.map(::effective)
    }

    override fun getExtendsForBuiltinType(kind: PrimitiveTypeKind): List<CfirExtend> =
        kind.extendLookupKinds.flatMap { lookupKind -> getExtendsForClass(lookupKind.classId) }.distinct()

    override fun getContainingExtend(symbol: CfirCallableSymbol<*>): CfirExtend? =
        materializedCallableOwners[symbol] ?: binaryProvider.getContainingExtend(symbol)

    override fun getPackageFqName(extend: CfirExtend): FqName? {
        materializedPackages[extend]?.let { return it }
        // 源码 extend 不归二进制 provider 管理；先行分流避免触发底层全包加载。
        if (extend.origin.fromSource) return null
        return binaryProvider.getPackageFqName(extend)
    }

    override fun getContainingFile(extend: CfirExtend): CfirFile? = binaryProvider.getContainingFile(extend)

    override fun getExtendByStructuralKey(key: String): CfirExtend? = binaryProvider.getExtendByStructuralKey(key)?.let(::effective)
}
