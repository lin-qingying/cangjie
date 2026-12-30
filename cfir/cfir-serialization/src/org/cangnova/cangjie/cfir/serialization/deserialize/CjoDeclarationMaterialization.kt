package org.cangnova.cangjie.cfir.serialization.deserialize

import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import java.util.ArrayDeque
import java.util.concurrent.locks.ReentrantLock
import java.util.concurrent.TimeUnit
import com.intellij.openapi.progress.ProgressManager

/** 真实完成的 metadata 根只保留其规范绑定，不持有 selection 或传递闭包。 */
internal sealed interface CjoMetadataBinding {
    class Declaration(
        val value: CfirDeclaration,
    ) : CjoMetadataBinding

    class Type(
        val value: ConeCangJieType,
    ) : CjoMetadataBinding
}

/** 非法 wire 的失败保留包、索引和读取模式，失败记录不能被当作完成的声明再次发布。 */
class CjoDeclarationDeserializationException(
    val packageName: String,
    val declarationIndex: Int,
    val mode: CjoDeserializationMode,
    cause: Throwable,
) : IllegalStateException("Invalid CJO declaration $packageName[$declarationIndex] ($mode)", cause) {
    internal var constantOwner: CfirDeserializationContext? = null
        private set

    internal constructor(owner: CfirDeserializationContext, declarationIndex: Int, cause: Throwable) :
        this(owner.header.fullPkgName, declarationIndex, owner.mode, cause) {
        constantOwner = owner
    }
}

/** 状态中的 Header 是已经绑定真实声明的规范记录，绝不创建临时符号。 */
internal sealed interface CjoDeclarationCacheEntry {
    data object Building : CjoDeclarationCacheEntry
    data class Header(val record: CfirDeserializedDeclaration) : CjoDeclarationCacheEntry
    data class Ready(val record: CfirDeserializedDeclaration) : CjoDeclarationCacheEntry
    data class Failed(val failure: CjoDeclarationDeserializationException) : CjoDeclarationCacheEntry
}

/** 表达式池里的匿名函数同样先绑定签名，再读取正文；正文递归与 FullId 签名重入分别处理。 */
internal sealed interface CjoAnonymousFunctionCacheEntry {
    data object Building : CjoAnonymousFunctionCacheEntry
    data class Header(val function: org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction) : CjoAnonymousFunctionCacheEntry
    data class BodyBuilding(val function: org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction) : CjoAnonymousFunctionCacheEntry
    data class BodyBuilt(val function: org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction) : CjoAnonymousFunctionCacheEntry
    data class Ready(val function: org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction) : CjoAnonymousFunctionCacheEntry
    data class Failed(val failure: Throwable) : CjoAnonymousFunctionCacheEntry
}

/**
 * Kotlin createCacheWithPostCompute 的包级对应：先建立并绑定签名，再执行成员、注解与 initializer。
 * 仓颉 FullId 跨模块递归需要 metadata 图的共同事务；模块独立锁会在 A→B / B→A 时死锁。
 * 外部声明读取只在整次完成事务提交后返回；表达式内部只能取得已绑定的 header symbol。
 */
class CjoDeclarationMaterialization {
    val lock = ReentrantLock()
    private var active = false
    private val postComputations = ArrayDeque<() -> Unit>()
    private val publications = mutableListOf<() -> Unit>()
    private val failures = mutableListOf<(Throwable) -> Unit>()

    private class MetadataPublication(
        var publish: () -> Unit,
        var rollback: () -> Unit,
    )

    private val metadataPublications = mutableListOf<MetadataPublication>()
    private val metadataPublicationKeys = java.util.IdentityHashMap<Any, MutableMap<Any, MetadataPublication>>()
    private val metadataCompletions =
        java.util.IdentityHashMap<CfirDeserializationContext, MutableSet<CjoSourceContentRoot>>()

    /**
     * 同一 context 的工作表贯穿共同 WORK；完成语义根后仍保留，固定点后才冻结一次。
     * 冻结图、成功缓存与 metadata proof 分阶段发布，不能把可变工作表当作完成快照。
     */
    private class PackageCompletion(
        val completeWork: () -> Unit,
        val freeze: () -> Unit,
        val publish: () -> Unit,
        val fail: (Throwable) -> Unit,
        val release: () -> Unit,
    )

    private val packageCompletions = LinkedHashMap<CfirDeserializationContext, PackageCompletion>()

    /** WORK 根收据与已发表目录证明各有来源，不能互相冒充完成的工作产品。 */
    private sealed class CompletedMetadataRoot(
        val generation: Long,
        val binding: CjoMetadataBinding,
    ) {
        class Work(
            generation: Long,
            binding: CjoMetadataBinding,
        ) : CompletedMetadataRoot(generation, binding)

        class Published(
            generation: Long,
            binding: CjoMetadataBinding,
        ) : CompletedMetadataRoot(generation, binding)
    }

    private val completedMetadataRoots =
        java.util.IdentityHashMap<CfirDeserializationContext, MutableMap<CjoSourceContentRoot, CompletedMetadataRoot>>()
    private var freezingStarted = false
    private var publicationStarted = false
    private var rollingBack = false

    /** 只复用同一共同 WORK 内已经排空全部完成工作的根；该状态不对外提供 publication proof。 */
    internal fun completedMetadataWork(
        owner: CfirDeserializationContext,
        root: CjoSourceContentRoot,
    ): CjoMetadataBinding? {
        requireWorkPhase()
        val completed = completedMetadataRoots[owner]?.get(root) as? CompletedMetadataRoot.Work ?: return null
        return completed.binding.takeIf { completed.generation == owner.metadataGeneration }
    }

    /** 同次读取可复用已验证的发表目录绑定；目录增长后必须先重新验证，不能提前公开长期 proof。 */
    internal fun completedPublishedMetadata(
        owner: CfirDeserializationContext,
        root: CjoSourceContentRoot,
    ): CjoMetadataBinding? {
        requireWorkPhase()
        val completed = completedMetadataRoots[owner]?.get(root) as? CompletedMetadataRoot.Published ?: return null
        return completed.binding.takeIf { completed.generation == owner.metadataGeneration }
    }

    /** 包根完成后才能登记；声明壳、部分类型或仍在执行的包工作均不授予根完成资格。 */
    internal fun rememberCompletedMetadataWork(
        owner: CfirDeserializationContext,
        root: CjoSourceContentRoot,
        binding: CjoMetadataBinding,
    ) {
        requireWorkPhase()
        check(!owner.inMaterialization)
        val roots = completedMetadataRoots.getOrPut(owner) { HashMap() }
        val previous = roots[root]
        check(
            previous == null ||
                when (binding) {
                    is CjoMetadataBinding.Declaration -> {
                        previous.binding is CjoMetadataBinding.Declaration && previous.binding.value === binding.value
                    }

                    is CjoMetadataBinding.Type -> {
                        previous.binding is CjoMetadataBinding.Type && previous.binding.value === binding.value
                    }
                },
        ) { "A completed metadata root cannot acquire a different binding in the same transaction" }
        if (previous !is CompletedMetadataRoot.Work || previous.generation != owner.metadataGeneration) {
            roots[root] = CompletedMetadataRoot.Work(owner.metadataGeneration, binding)
        }
    }

    /** 当前已发表的完整目录可以产生 proof；该登记不会创建 WORK 或赋予未发表根的读取权限。 */
    internal fun rememberCompletedPublishedMetadata(
        owner: CfirDeserializationContext,
        root: CjoSourceContentRoot,
        binding: CjoMetadataBinding,
    ) {
        requireWorkPhase()
        check(!owner.inMaterialization)
        val roots = completedMetadataRoots.getOrPut(owner) { HashMap() }
        val previous = roots[root]
        check(
            previous == null ||
                when (binding) {
                    is CjoMetadataBinding.Declaration -> {
                        previous.binding is CjoMetadataBinding.Declaration && previous.binding.value === binding.value
                    }

                    is CjoMetadataBinding.Type -> {
                        previous.binding is CjoMetadataBinding.Type && previous.binding.value === binding.value
                    }
                },
        ) { "A completed published metadata root cannot acquire a different canonical binding" }
        if (previous !is CompletedMetadataRoot.Published || previous.generation != owner.metadataGeneration) {
            roots[root] = CompletedMetadataRoot.Published(owner.metadataGeneration, binding)
        }
    }

    /** 失败所属的真实提交阶段；只有当前共同事务持锁线程可以读取。 */
    internal val isPublicationPhase: Boolean
        get() {
            check(lock.isHeldByCurrentThread && active)
            return publicationStarted
        }

    /** 共同工作期结束后不能再追加绑定或提交工作，避免边发布边扩张依赖图。 */
    internal fun requireWorkPhase() {
        check(lock.isHeldByCurrentThread && active && !freezingStarted && !publicationStarted && !rollingBack) {
            "CJO publication cannot register or materialize new metadata work"
        }
    }

    /** context 仅在第一次建立本轮工作表时登记；不同 mode/module/snapshot 的 context 不合并。 */
    internal fun onPackageCompletion(
        owner: CfirDeserializationContext,
        completeWork: () -> Unit,
        freeze: () -> Unit,
        publish: () -> Unit,
        fail: (Throwable) -> Unit,
        release: () -> Unit,
    ) {
        requireWorkPhase()
        check(owner !in packageCompletions) { "A CJO context can only create one workspace in a shared read" }
        packageCompletions[owner] = PackageCompletion(completeWork, freeze, publish, fail, release)
    }

    /** 目录增长后必须重新运行实际根验证；旧 receipt 不能直接改盖最终 generation。 */
    private fun hasIncompleteMetadataRoots(): Boolean =
        metadataCompletions.any { (owner, roots) ->
            roots.any { root ->
                completedMetadataRoots[owner]?.get(root)?.generation != owner.metadataGeneration
            }
        }

    private fun completeWork() {
        var packageCount: Int
        do {
            ProgressManager.checkCanceled()
            while (postComputations.isNotEmpty()) {
                ProgressManager.checkCanceled()
                postComputations.removeFirst().invoke()
            }
            packageCount = packageCompletions.size
            packageCompletions.values.toList().forEach { it.completeWork() }
            // 同包实际已登记根共同闭合元数据图，不按每个 root 重做依赖闭包。
            // 新 producer 工作仍由原 post 队列处理，目录增长后在固定点重验真实根全集。
            val roots = metadataCompletions.map { (owner, selected) -> owner to selected.toList() }
            roots.forEach { (owner, selected) ->
                ProgressManager.checkCanceled()
                if (selected.any { completedMetadataRoots[owner]?.get(it)?.generation != owner.metadataGeneration }) {
                    owner.completeMetadataDemands(selected)
                }
            }
        } while (
            postComputations.isNotEmpty() ||
            packageCompletions.size != packageCount ||
            hasIncompleteMetadataRoots()
        )
    }

    /**
     * 外部读者等待共同事务时响应取消；持锁线程的重入仍属于原事务，不能中断其回滚和清理。
     * 对齐 Kotlin lockWithPCECheck 的定时加锁协议，不创建替代 mutex 或返回旧产品。
     */
    internal fun <T> withLock(action: () -> T): T {
        if (lock.isHeldByCurrentThread) return action()
        while (true) {
            ProgressManager.checkCanceled()
            if (lock.tryLock(50, TimeUnit.MILLISECONDS)) {
                try {
                    ProgressManager.checkCanceled()
                    return action()
                } finally {
                    lock.unlock()
                }
            }
        }
    }

    fun <T> read(action: () -> T): T =
        withLock {
            if (active) return@withLock action()
            active = true
            try {
                val value = action()
                completeWork()
                ProgressManager.checkCanceled()
                freezingStarted = true
                packageCompletions.values.forEach { it.freeze() }
                publicationStarted = true
                // 包图先全部公开，随后成功缓存才能向消费端暴露真实声明。
                packageCompletions.values.forEach { it.publish() }
                publications.forEach { it() }
                // 所有包的实际 d/t 已共同发布后，才可记录元数据热查询证明。
                metadataPublications.forEach { it.publish() }
                value
            } catch (failure: Throwable) {
                // 回滚期间不能读取或登记 WORK 资格；先撤销临时工作，再恢复各包的完成代。
                rollingBack = true
                completedMetadataRoots.clear()
                // 先撤销本轮新增 proof；一个回滚回调失败也不能阻止其余包和缓存恢复。
                metadataPublications.asReversed().forEach { publication ->
                    try {
                        publication.rollback()
                    } catch (rollbackFailure: Throwable) {
                        if (rollbackFailure !== failure) failure.addSuppressed(rollbackFailure)
                    }
                }
                packageCompletions.values.toList().asReversed().forEach { completion ->
                    try {
                        completion.fail(failure)
                    } catch (rollbackFailure: Throwable) {
                        if (rollbackFailure !== failure) failure.addSuppressed(rollbackFailure)
                    }
                }
                failures.forEach { rollback ->
                    try {
                        rollback(failure)
                    } catch (rollbackFailure: Throwable) {
                        if (rollbackFailure !== failure) failure.addSuppressed(rollbackFailure)
                    }
                }
                throw failure
            } finally {
                postComputations.clear()
                publications.clear()
                failures.clear()
                metadataPublications.clear()
                metadataPublicationKeys.clear()
                metadataCompletions.clear()
                completedMetadataRoots.clear()
                packageCompletions.values
                    .toList()
                    .asReversed()
                    .forEach { it.release() }
                packageCompletions.clear()
                freezingStarted = false
                publicationStarted = false
                rollingBack = false
                active = false
            }
        }

    fun postCompute(action: () -> Unit) {
        requireWorkPhase()
        postComputations.addLast(action)
    }

    /** 包工作中的根证明在其完成之后重新验证；只登记实际 context/root，不持有旧 selection。 */
    internal fun completeMetadataRoot(
        owner: CfirDeserializationContext,
        root: CjoSourceContentRoot,
    ) {
        completeMetadataRoots(owner, listOf(root))
    }

    /** 原批量显式根参与同包共同完成；身份与各根 receipt 独立保存，不授予正文槽权限。 */
    internal fun completeMetadataRoots(
        owner: CfirDeserializationContext,
        roots: List<CjoSourceContentRoot>,
    ) {
        requireWorkPhase()
        roots.forEach { root -> check(root is CjoSourceContentRoot.DeclarationHeader || root is CjoSourceContentRoot.TypeMetadata) }
        metadataCompletions.getOrPut(owner) { LinkedHashSet() }.addAll(roots)
    }

    fun onCompletion(
        publish: () -> Unit,
        fail: (Throwable) -> Unit,
    ) {
        requireWorkPhase()
        publications += publish
        failures += fail
    }

    /** metadata 证明属于共同提交的末阶段，失败时必须撤销本轮新增条目。 */
    internal fun onMetadataPublication(
        publish: () -> Unit,
        rollback: () -> Unit,
    ) {
        requireWorkPhase()
        metadataPublications += MetadataPublication(publish, rollback)
    }

    /** 同一实际 context/root 在共同事务中只登记一次；不保存完整 selection 或目录副本。 */
    internal fun onMetadataPublication(
        owner: Any,
        root: Any,
        publish: () -> Unit,
        rollback: () -> Unit,
    ) {
        requireWorkPhase()
        val roots = metadataPublicationKeys.getOrPut(owner) { HashMap() }
        val previous = roots[root]
        if (previous == null) {
            val publication = MetadataPublication(publish, rollback)
            roots[root] = publication
            metadataPublications += publication
        } else {
            // 同根在 WORK 中完成了新目录代次，末阶段必须发布最新的实际验证结果。
            previous.publish = publish
            previous.rollback = rollback
        }
    }

    /** provider 的成功缓存也只在完整事务提交时发布，失败时不留下 header symbol。 */
    fun publishWhenComplete(
        action: () -> Unit,
        rollback: () -> Unit,
    ) {
        onCompletion(action) { rollback() }
    }
}
