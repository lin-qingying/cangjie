/*
 * Copyright 2010-2020 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.cangnova.cangjie.analysis.low.level.api.cfir.file.structure

import com.intellij.util.containers.ContainerUtil
import org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirModuleResolveComponents
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.types.DiagnosticSourceUpdate
import org.cangnova.cangjie.analysis.low.level.api.cfir.file.builder.LLCfirFileSourceGeneration
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.FileStructureElementDiagnostics
import java.util.concurrent.ConcurrentMap
import kotlin.time.TimeSource

/**
 * Caches [FileStructure] instances for an [LLResolutionFacade][org.cangnova.cangjie.analysis.low.level.api.cfir.api.LLResolutionFacade].
 */
internal class FileStructureCache(private val moduleResolveComponents: LLCfirModuleResolveComponents) {
    /**
     * File structure elements can be rebuilt at any time and do not need to be unique (like CFIR symbols), so they can be soft-referenced
     * from this cache to reduce memory consumption. Any `analyze` call in a file causes file structure elements to be built, so during
     * operations which cause a lot of files to be analyzed (such as Find Usages), a session might accumulate a lot of file structure
     * elements.
     */
    private val cache: ConcurrentMap<CjFile, FileStructure> = ContainerUtil.createConcurrentSoftKeySoftValueMap()

    /**
     * 返回指定 PSI 文件的 file structure，缺失时构建并缓存。
     */
    fun getFileStructure(cjFile: CjFile): FileStructure {
        val cfirFile = moduleResolveComponents.cfirFileBuilder.getOrBuildFileForResolution(cjFile)
        val targetFile = checkNotNull(cfirFile.psi as? CjFile)
        return cache.computeIfAbsent(targetFile) {
        val statistics = moduleResolveComponents.globalResolveComponents.diagnosticsStatistics
        if (statistics == null) return@computeIfAbsent FileStructure.build(targetFile, moduleResolveComponents)

        // 只在缓存未命中时计时：命中意味着结构早已建好，把它算进本次请求会虚增结构构建成本。
        statistics.onStructureBuildStarted()
        val startedAt = TimeSource.Monotonic.markNow()
        try {
            FileStructure.build(targetFile, moduleResolveComponents)
        } finally {
            statistics.onStructureBuildFinished(startedAt.elapsedNow().inWholeNanoseconds)
        }
        }
    }

    /**
     * 返回已缓存的 file structure，不触发构建。
     */
    fun getCachedFileStructure(cjFile: CjFile): FileStructure? {
        val snapshot = moduleResolveComponents.macroSemanticSnapshotStore.snapshot
        val cfirFile = snapshot?.fileForSource(cjFile) ?: snapshot?.fileForReparsedPsi(cjFile)
            ?: moduleResolveComponents.cache.getCachedCfirFile(cjFile) ?: return null
        return cache[cfirFile.psi as CjFile]
    }

    /** target 整树换代时，声明、表达式、partial mapper 和诊断均属于旧结构产品，整体淘汰。 */
    fun invalidateFile(cjFile: CjFile) {
        cache.remove(cjFile)
    }

    /**
     * 来源换代只退休 PSI 映射；未修改声明继续继承绑定原始 PSI 的 checker 结果。
     * 直接读取已登记旧 target 的缓存，不能经失效原始 PSI 再次请求 raw 文件。
     */
    internal fun prepareSourceReplacement(
        previous: LLCfirFileSourceGeneration,
        next: LLCfirFileSourceGeneration,
        invalidatedDeclarations: Set<CfirDeclaration>,
    ): SourceReplacement {
        val old = cache[previous.product.file]
        val diagnostics = old?.cachedDiagnostics().orEmpty()
        val retained = diagnostics.filterKeys { it !== previous.cfirFile && it !in invalidatedDeclarations }
        val retainedDiagnostics = retained.values.toSet()
        // 其他文件的 internal import 使用图同样消费修改正文；仅退休其 root，不清空声明缓存。
        val dependentFileDiagnostics =
            if (invalidatedDeclarations.isEmpty()) {
                emptyMap()
            } else {
                cache.values
                    .distinct()
                    .filter { it !== old && it.dependsOnPackageImportUsageOf(previous.cfirFile) }
                    .mapNotNull { structure -> structure.cachedFileDiagnostics()?.let { structure to it } }
                    .toMap()
            }
        val invalidated = (diagnostics.values.filter { it !in retainedDiagnostics } + dependentFileDiagnostics.values).distinct()
        val successor = old?.let { FileStructure.forSourceGeneration(next, moduleResolveComponents, retained) }
        return SourceReplacement(
            invalidated,
            validate = {
                check(cache[previous.product.file] === old) { "File structure changed before source adoption." }
                dependentFileDiagnostics.forEach { (structure, diagnostics) ->
                    check(
                        structure.cachedFileDiagnostics() === diagnostics,
                    ) { "Package import diagnostics changed before source adoption." }
                }
            },
            commit = {
                cache.remove(previous.product.file)
                if (successor != null) cache[next.product.file] = successor
                dependentFileDiagnostics.forEach { (structure, diagnostics) ->
                    check(structure.invalidateFileDiagnostics() === diagnostics)
                }
            },
        )
    }

    /** 与 IR 来源和文件结构一同提交的已准备缓存替换。 */
    internal class SourceReplacement(
        val invalidatedDiagnostics: Collection<FileStructureElementDiagnostics>,
        private val validate: () -> Unit,
        private val commit: () -> Unit,
    ) : DiagnosticSourceUpdate {
        private var committed = false

        override fun validate() {
            check(!committed)
            validate.invoke()
        }

        override fun commit() {
            validate()
            commit.invoke()
            committed = true
        }
    }

    /** 清除基于旧物理 CFIR 构造的 PSI 到 CFIR 映射。 */
    fun clear() {
        cache.clear()
    }
}
