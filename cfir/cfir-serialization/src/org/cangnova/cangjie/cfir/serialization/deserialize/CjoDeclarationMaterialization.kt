package org.cangnova.cangjie.cfir.serialization.deserialize

import java.util.ArrayDeque
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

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
        val publish: () -> Unit,
        val rollback: () -> Unit,
    )

    private val metadataPublications = mutableListOf<MetadataPublication>()
    private val metadataPublicationKeys = java.util.IdentityHashMap<Any, MutableSet<Any>>()
    private var publicationStarted = false

    /** 失败所属的真实提交阶段；只有当前共同事务持锁线程可以读取。 */
    internal val isPublicationPhase: Boolean
        get() {
            check(lock.isHeldByCurrentThread && active)
            return publicationStarted
        }

    /** 共同工作期结束后不能再追加绑定或提交工作，避免边发布边扩张依赖图。 */
    internal fun requireWorkPhase() {
        check(lock.isHeldByCurrentThread && active && !publicationStarted) {
            "CJO publication cannot register or materialize new metadata work"
        }
    }

    fun <T> read(action: () -> T): T =
        lock.withLock {
            if (active) return@withLock action()
            active = true
            try {
                val value = action()
                while (postComputations.isNotEmpty()) postComputations.removeFirst().invoke()
                publicationStarted = true
                publications.forEach { it() }
                // 所有包的实际 d/t 已共同发布后，才可记录元数据热查询证明。
                metadataPublications.forEach { it.publish() }
                value
            } catch (failure: Throwable) {
                // 先撤销本轮新增 proof；一个回滚回调失败也不能阻止其余包和缓存恢复。
                metadataPublications.asReversed().forEach { publication ->
                    try {
                        publication.rollback()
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
                publicationStarted = false
                active = false
            }
        }

    fun postCompute(action: () -> Unit) {
        requireWorkPhase()
        postComputations.addLast(action)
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
        if (metadataPublicationKeys.getOrPut(owner) { HashSet() }.add(root)) {
            metadataPublications += MetadataPublication(publish, rollback)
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
