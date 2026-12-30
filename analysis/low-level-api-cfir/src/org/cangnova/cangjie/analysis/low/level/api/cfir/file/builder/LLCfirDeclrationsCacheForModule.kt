/*
 * Copyright 2010-2020 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.cangnova.cangjie.analysis.low.level.api.cfir.file.builder

import com.google.common.collect.MapMaker
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.api.CaPlatformInterface
import org.cangnova.cangjie.analysis.api.platform.modification.publishModuleOutOfBlockModificationEvent
import org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirModuleResolveComponents
import org.cangnova.cangjie.analysis.low.level.api.cfir.statistics.LLStatisticsOnlyApi
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.expressions.CfirBlock
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirLazyBlock
import org.cangnova.cangjie.cfir.expressions.CfirLazyExpression
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid
import org.cangnova.cangjie.parsing.compilationParsingResultOrNull
import org.cangnova.cangjie.psi.CjElement
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.source.AbstractCjSourceElement
import org.cangnova.cangjie.source.psi
import org.cangnova.cangjie.utils.ThreadSafe
import java.util.concurrent.ConcurrentMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Caches the [CjFile] to [CfirFile] mapping of a [CaModule][org.cangnova.cangjie.analysis.api.projectStructure.CaModule].
 */
@ThreadSafe
internal abstract class ModuleFileCache {
    /**
     * 当前 cache 所属模块的解析组件。
     */
    abstract val moduleComponents: LLCfirModuleResolveComponents

    /** RAW 表整体清空的代次，符号缓存不能只按宏发布代次判断声明仍然有效。 */
    abstract val rawInvalidationCount: Long

    /** 文件集合及宏语义视图的版本；查询派生索引不需要为缓存命中枚举全部源树。 */
    abstract fun getFileSetVersion(): ModuleFileCacheVersion

    /** 同一次读取捕获文件视图及其版本，避免混用宏发布前后的展开与源视图。 */
    abstract fun getFileSetSnapshot(): ModuleFileCacheSnapshot

    /** 扩展索引的实际输入版本；无扩展的文件首次加载不改变已经完成的目标或包查询。 */
    abstract fun getExtendSourcesVersion(): ModuleExtendSourcesVersion

    /** 同一次捕获真实扩展文件清单与其版本，保留宏发布视图和所有原声明身份。 */
    abstract fun getExtendSourcesSnapshot(): ModuleExtendSourcesSnapshot

    /**
     * @return [CfirFile] by [file] if it was previously built or runs [createValue] otherwise
     * The [createValue] is run under the lock so [createValue] is executed at most once for each [CjFile]
     */
    abstract fun fileCached(file: CjFile, createValue: () -> LLCfirFileSourceGeneration): CfirFile

    /** 原入口查询在任何声明/表达式查找前进入本代 target；退休 target 不能成为另一个原入口。 */
    abstract fun compilationElement(element: PsiElement): PsiElement?

    /** 只供修改服务读取已登记 owner，不验证或使用已经失效的旧产品对应表。 */
    abstract fun getFileSourceForModification(originFile: CjFile): LLCfirFileSourceGeneration?

    /** 同一 session 写事务中提交已经准备好的整代来源，不保留旧 target 的反查入口。 */
    abstract fun replaceFileSource(previous: LLCfirFileSourceGeneration, next: LLCfirFileSourceGeneration)

    /** 当前 target 的诊断源映射回原始编辑入口。 */
    abstract fun originalSource(source: AbstractCjSourceElement): AbstractCjSourceElement?

    /**
     * 返回包含指定 CFIR 声明的已缓存 CFIR 文件。
     */
    abstract fun getContainerCfirFile(declaration: CfirDeclaration): CfirFile?

    /**
     * 返回指定 PSI 文件已经构建过的 raw CFIR 文件。
     */
    abstract fun getCachedCfirFile(cjFile: CjFile): CfirFile?

    /**
     * 丢弃按当前源码语义版本构建的 raw CFIR 文件。
     */
    abstract fun invalidateRawCfirFiles()

    /**
     * 返回当前 low-level session 可参与 lazy resolve 的 CFIR 文件。
     *
     * 宏语义快照发布后，解析阶段使用快照中的 expanded 文件；未发布快照时使用已构建的 raw 文件。
     */
    abstract fun getAllCachedCfirFilesForResolution(): Collection<CfirFile>

    @LLStatisticsOnlyApi
    /**
     * 返回统计 API 可见的所有已缓存 CFIR 文件。
     */
    fun getAllCachedCfirFiles(): Collection<CfirFile> = getAllCachedCfirFilesForResolution()
}

/**
 * 派生索引消费的文件集合版本。
 * 宏发布或显式失效改变语义视图，必须同时区分展开视图与物理源视图。
 */
internal data class ModuleFileCacheVersion(
    val rawFiles: Long,
    val macroPublication: Long,
    val hasMacroSnapshot: Boolean,
)

/** 一次文件集合读取的完整产品。 */
internal data class ModuleFileCacheSnapshot(
    val version: ModuleFileCacheVersion,
    val files: Collection<CfirFile>,
)

/** 扩展来源增长、来源替换和宏语义发布独立于普通 raw 文件加载。 */
internal data class ModuleExtendSourcesVersion(
    val rawExtendSources: Long,
    val macroPublication: Long,
    val hasMacroSnapshot: Boolean,
)

/** 只裁剪不含扩展的文件；每个保留文件仍是原完整 CFIR 产品。 */
internal data class ModuleExtendSourcesSnapshot(
    val version: ModuleExtendSourcesVersion,
    val files: Collection<CfirFile>,
)

/**
 * 基于弱 key map 的模块文件 cache 实现。
 */
internal class ModuleFileCacheImpl(override val moduleComponents: LLCfirModuleResolveComponents) : ModuleFileCache() {
    /**
     * 物理 PSI 文件到 raw CFIR 文件的弱 key 缓存。
     */
    private val cjFileToSource: ConcurrentMap<CjFile, LLCfirFileSourceGeneration> = MapMaker().weakKeys().makeMap()

    /** 按物理源文件隔离构建锁，避免解析文件 A 时阻塞其他文件的构建与全部缓存读路径。 */
    private val fileCreationLocks: ConcurrentMap<CjFile, Any> = MapMaker().weakKeys().makeMap()

    /** 仅保护表发布 / 替换 / 全局清空的叶子锁（不持有时调用任何外部回调或 session 锁）。 */
    private val cacheWriteLock = Any()

    private val rawFilesVersion = AtomicLong(0L)
    private val rawExtendSourcesVersion = AtomicLong(0L)

    /** 每次 `invalidateRawCfirFiles` 递增，防止并发构建将失效前的旧结果写回已清空的表。 */
    private val invalidateEpoch = AtomicLong(0L)

    override val rawInvalidationCount: Long get() = invalidateEpoch.get()

    /** 防止同一失活 session 在并发读请求里重复调度写动作失效。 */
    private val staleSessionInvalidationScheduled = AtomicBoolean(false)

    override fun getFileSetVersion(): ModuleFileCacheVersion {
        val macroStore = moduleComponents.macroSemanticSnapshotStore
        val publication = macroStore.publicationState()
        return ModuleFileCacheVersion(rawFilesVersion.get(), publication.modificationCount, publication.snapshot != null)
    }

    override fun getExtendSourcesVersion(): ModuleExtendSourcesVersion =
        synchronized(cacheWriteLock) {
            val publication = moduleComponents.macroSemanticSnapshotStore.publicationState()
            ModuleExtendSourcesVersion(rawExtendSourcesVersion.get(), publication.modificationCount, publication.snapshot != null)
        }

    override fun getExtendSourcesSnapshot(): ModuleExtendSourcesSnapshot {
        // 发布锁只捕获表与计数；一致性验证和声明读取在锁外完成，不能在叶子锁内调用解析器。
        val (publication, rawSnapshot) =
            synchronized(cacheWriteLock) {
                moduleComponents.macroSemanticSnapshotStore.publicationState() to
                    (rawExtendSourcesVersion.get() to cjFileToSource.values.distinct())
            }
        val files =
            publication.snapshot?.files ?: rawSnapshot.second.map { source ->
                requireConsistentOrInvalidateStaleSession(source)
                source.cfirFile
            }
        return ModuleExtendSourcesSnapshot(
            ModuleExtendSourcesVersion(rawSnapshot.first, publication.modificationCount, publication.snapshot != null),
            files.filter { it.hasTopLevelExtends() },
        )
    }

    override fun getFileSetSnapshot(): ModuleFileCacheSnapshot {
        val macroStore = moduleComponents.macroSemanticSnapshotStore
        val publication = macroStore.publicationState()
        val macroSnapshot = publication.snapshot
        val version = ModuleFileCacheVersion(rawFilesVersion.get(), publication.modificationCount, macroSnapshot != null)
        val files =
            macroSnapshot?.files ?: cjFileToSource.values.distinct().map { source ->
                requireConsistentOrInvalidateStaleSession(source)
                source.cfirFile
            }
        return ModuleFileCacheSnapshot(version, files)
    }

    /**
     * 返回物理 PSI 对应的 raw CFIR 文件，缺失时按源文件粒度加锁原子创建并缓存。
     *
     * 宏语义快照属于 provider 的 expanded 视图，不能替换这份按 PSI 身份映射的源树。
     */
    override fun fileCached(
        file: CjFile,
        createValue: () -> LLCfirFileSourceGeneration,
    ): CfirFile {
        val suppliedProduct = file.compilationParsingResultOrNull()
        // 目标树的请求只属于该产品；已经退休的目标不能以 origin 身份命中新一代缓存。
        if (suppliedProduct != null && !suppliedProduct.isCurrent()) throw LLCfirSourcePsiInvalidatedException()
        val origin = suppliedProduct?.originFile ?: file

        // 命中快路径完全无锁：避免所有并发读线程在 session 监视器上排队。
        cjFileToSource[origin]?.let { existing ->
            return validateAndExtractCfirFile(existing, suppliedProduct)
        }

        val fileLock = fileCreationLocks.computeIfAbsent(origin) { Any() }
        val entry =
            synchronized(fileLock) {
                cjFileToSource[origin]?.let { return@synchronized it }
                val epochBefore = invalidateEpoch.get()
                val created = createValue()
                check(created.product.originFile === origin)
                created.requireConsistentInput(moduleComponents.session)
                created.registerDeclarationOwners()
                synchronized(cacheWriteLock) {
                    if (invalidateEpoch.get() != epochBefore) {
                        // 构建期间发生了全局 raw 失效，不污染已清空的表；直接返回当前最新或本次构建结果。
                        cjFileToSource[origin] ?: created
                    } else {
                        // 先写 product.file 再写 origin，保证无锁读路径看到 origin 时 product.file 已可见。
                        cjFileToSource[created.product.file] = created
                        cjFileToSource[origin] = created
                        rawFilesVersion.incrementAndGet()
                        if (created.cfirFile.hasTopLevelExtends()) rawExtendSourcesVersion.incrementAndGet()
                        created
                    }
                }
            }
        return validateAndExtractCfirFile(entry, suppliedProduct)
    }

    private fun validateAndExtractCfirFile(
        entry: LLCfirFileSourceGeneration,
        suppliedProduct: org.cangnova.cangjie.parsing.ParsedCangJiePsiFile?,
    ): CfirFile {
        if (suppliedProduct != null && suppliedProduct !== entry.product) throw LLCfirSourcePsiInvalidatedException()
        if (suppliedProduct == null) {
            requireConsistentOrInvalidateStaleSession(entry)
        } else {
            entry.requireConsistentInput(moduleComponents.session)
        }
        return entry.cfirFile
    }

    /**
     * 校验缓存代次；当物理源文件的文档已提交而缓存代次仍被外部事件（如索引期间的 `onContentReload`）
     * 永久撤销时，调度一次模块级 out-of-block 失效，打破 Daemon 在旧 session 上反复抛出 PCE 的死循环。
     */
    @OptIn(CaPlatformInterface::class)
    private fun requireConsistentOrInvalidateStaleSession(entry: LLCfirFileSourceGeneration) {
        try {
            entry.requireConsistentInput(moduleComponents.session)
        } catch (invalidated: LLCfirSourcePsiInvalidatedException) {
            scheduleStaleSessionInvalidationIfCommitted(entry.product.originFile)
            throw invalidated
        }
    }

    @OptIn(CaPlatformInterface::class)
    private fun scheduleStaleSessionInvalidationIfCommitted(originFile: CjFile) {
        val session = moduleComponents.session
        val project = session.project
        if (project.isDisposed || !session.isValid) return
        // 未提交的文档编辑属于正常短暂不一致，等待 commitDocument 走常规修改通道，不提前触发 OOBM。
        if (originFile.isValid) {
            val documentManager = PsiDocumentManager.getInstance(project)
            val cachedDocument = documentManager.getCachedDocument(originFile)
            if (cachedDocument != null && documentManager.isUncommited(cachedDocument)) return
        }
        if (!staleSessionInvalidationScheduled.compareAndSet(false, true)) return
        val application = ApplicationManager.getApplication() ?: return
        application.invokeLater(
            {
                if (project.isDisposed || !session.isValid) return@invokeLater
                application.runWriteAction {
                    if (!project.isDisposed && session.isValid) {
                        session.caModule.publishModuleOutOfBlockModificationEvent()
                    }
                }
            },
            ModalityState.nonModal(),
        )
    }

    override fun compilationElement(element: PsiElement): PsiElement? {
        val psiFile = element.containingFile as? CjFile ?: return null
        val snapshot = moduleComponents.macroSemanticSnapshotStore.snapshot
        if (snapshot != null && (snapshot.fileForSource(psiFile) != null || snapshot.ownsReparsedPsi(element))) {
            return snapshot.compilationElement(element)
        }
        return cjFileToSource[psiFile]?.compilationElement(element, moduleComponents.session)
    }

    override fun getFileSourceForModification(originFile: CjFile): LLCfirFileSourceGeneration? =
        synchronized(cacheWriteLock) {
            cjFileToSource[originFile]?.also {
                check(it.product.originFile === originFile)
                it.requireConsistentConfiguration(moduleComponents.session)
            }
        }

    override fun replaceFileSource(
        previous: LLCfirFileSourceGeneration,
        next: LLCfirFileSourceGeneration,
    ): Unit =
        synchronized(cacheWriteLock) {
            check(previous.cfirFile === next.cfirFile && previous.product.originFile === next.product.originFile)
            check(cjFileToSource[previous.product.originFile] === previous && cjFileToSource[previous.product.file] === previous)
            next.requireConsistentInput(moduleComponents.session)
            if (previous.cfirFile.hasTopLevelExtends() || next.cfirFile.hasTopLevelExtends()) rawExtendSourcesVersion.incrementAndGet()
            cjFileToSource[next.product.file] = next
            cjFileToSource[next.product.originFile] = next
            if (previous.product.file !== next.product.file && previous.product.file !== next.product.originFile) {
                cjFileToSource.remove(previous.product.file)
            }
        }

    override fun originalSource(source: AbstractCjSourceElement): AbstractCjSourceElement? {
        val syntax =
            when (source) {
                is org.cangnova.cangjie.source.CjSourceElement -> source
                is org.cangnova.cangjie.source.CjOffsetsOnlySourceElement -> source.sourceAnchor ?: return null
            }
        val file = syntax.psi?.containingFile as? CjFile ?: return null
        val snapshot = moduleComponents.macroSemanticSnapshotStore.snapshot
        if (snapshot?.fileForSource(file) != null) {
            return mapPsiSource(syntax, snapshot::originalElement)
        }
        return cjFileToSource[file]?.originalSource(source, moduleComponents.session)
    }

    /**
     * 从弱 key cache 中查询已构建 raw CFIR 文件。
     */
    override fun getCachedCfirFile(cjFile: CjFile): CfirFile? =
        cjFileToSource[cjFile]?.also { it.requireConsistentInput(moduleComponents.session) }?.cfirFile

    /**
     * 快照发布改变了 raw CFIR 后续解析所依赖的符号视图，旧树的已解析引用必须整体退役。
     */
    override fun invalidateRawCfirFiles(): Unit =
        synchronized(cacheWriteLock) {
            invalidateEpoch.incrementAndGet()
            cjFileToSource.clear()
            rawFilesVersion.incrementAndGet()
            rawExtendSourcesVersion.incrementAndGet()
        }

    /**
     * 通过声明 PSI 所在文件定位包含它的已缓存 CFIR 文件。
     */
    override fun getContainerCfirFile(declaration: CfirDeclaration): CfirFile? {
        moduleComponents.macroSemanticSnapshotStore.snapshot?.let { snapshot ->
            return snapshot.containerFile(declaration)
        }
        val cjFile = declaration.psi?.containingFile as? CjFile ?: return null
        val cfirFile = getCachedCfirFile(cjFile) ?: return null
        return cfirFile.takeIf { it.containsDeclarationIdentity(declaration) }
    }

    /**
     * 同一 PSI 可同时作为 live raw 与未发布 construction 的 source。
     * container 查询必须确认声明实际位于当前树中，不能由相同 PSI 文件替另一棵树授予 source 身份。
     *
     * 先在声明骨架层检查（跳过所有表达式/函数体 `CfirBlock`），避免在并发 `BODY_RESOLVE` 期间
     * 无锁遍历其他函数的可变 `CfirBlockImpl.statements` 触发 `ConcurrentModificationException`；
     * 仅当目标声明确实不在骨架层（局部声明）时，才对函数体做容错重试遍历。
     */
    private fun CfirFile.containsDeclarationIdentity(declaration: CfirDeclaration): Boolean {
        if (declaration.moduleData.session !== this.moduleData.session) return false
        if (containsDeclarationInSkeleton(declaration)) return true
        return containsDeclarationInBodies(declaration)
    }

    private fun CfirFile.containsDeclarationInSkeleton(declaration: CfirDeclaration): Boolean {
        val targetPsi = declaration.psi ?: return false
        var found = false
        accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (found) return
                    if (element === declaration) {
                        found = true
                        return
                    }
                    // 只访问目标声明的源码祖先路径，避免扫描兄弟声明正在解析的可变正文。
                    if (element is CfirDeclaration && element !== this@containsDeclarationInSkeleton) {
                        val sourcePsi = element.psi
                        if (sourcePsi != null && !PsiTreeUtil.isAncestor(sourcePsi, targetPsi, false)) return
                    }
                    if (element is CfirBlock || element is CfirLazyBlock || element is CfirExpression || element is CfirLazyExpression) {
                        return
                    }
                    element.acceptChildren(this)
                }
            },
        )
        return found
    }

    private fun CfirFile.containsDeclarationInBodies(declaration: CfirDeclaration): Boolean {
        val targetPsi = declaration.psi ?: return false
        repeat(8) {
            try {
                var found = false
                accept(
                    object : CfirVisitorVoid() {
                        override fun visitElement(element: CfirElement) {
                            if (found) return
                            if (element === declaration) {
                                found = true
                                return
                            }
                            if (element is CfirDeclaration && element !== this@containsDeclarationInBodies) {
                                val sourcePsi = element.psi
                                if (sourcePsi != null && !PsiTreeUtil.isAncestor(sourcePsi, targetPsi, false)) return
                            }
                            if (element is CfirLazyBlock || element is CfirLazyExpression) {
                                return
                            }
                            element.acceptChildren(this)
                        }
                    },
                )
                return found
            } catch (_: ConcurrentModificationException) {
                Thread.onSpinWait()
            } catch (_: IndexOutOfBoundsException) {
                Thread.onSpinWait()
            }
        }
        return false
    }

    @LLStatisticsOnlyApi
    /**
     * 返回当前语义解析要推进的全部 CFIR 文件。
     */
    override fun getAllCachedCfirFilesForResolution(): Collection<CfirFile> =
        getFileSetSnapshot().files

    private fun CfirFile.hasTopLevelExtends(): Boolean = declarations.any { it is CfirExtend }
}
