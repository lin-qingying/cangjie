@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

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
 */

package org.cangnova.cangjie.analysis.api.standalone.base.declarations

import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiManager
import com.intellij.psi.search.GlobalSearchScope
import org.cangnova.cangjie.analysis.api.analyze
import org.cangnova.cangjie.analysis.api.components.isDirectSubClassOf
import org.cangnova.cangjie.analysis.api.components.isEquivalentTo
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieDirectInheritorsProvider
import org.cangnova.cangjie.analysis.api.platform.modification.CaModificationTracker
import org.cangnova.cangjie.analysis.api.symbols.CaClassSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaExtendSymbol
import org.cangnova.cangjie.analysis.api.symbols.symbol
import org.cangnova.cangjie.psi.CjClass
import org.cangnova.cangjie.psi.CjExtend
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjInterface
import org.cangnova.cangjie.psi.CjPsiUtil
import org.cangnova.cangjie.psi.CjTypeAlias
import org.cangnova.cangjie.psi.CjTypeStatement
import org.cangnova.cangjie.psi.psiUtil.collectDescendantsOfType
import org.cangnova.cangjie.psi.psiUtil.extractExpandedShortName
import org.cangnova.cangjie.psi.psiUtil.getSuperNames
import org.cangnova.cangjie.psi.psiUtil.normalizeSuperTypeShortName

/**
 * Standalone / 无平台模式下的直接继承/实现者提供器，对位 Kotlin `KotlinStandaloneFirDirectInheritorsProvider`。
 *
 * 采用与 IDE 持久索引同构的两阶段漏斗：
 * 1. 按 `CaModificationTracker` 版本维护会话内倒排快照（超类型短名 -> 文件、`typealias` 展开名 -> 别名名）；
 * 2. 查询时先递归展开别名短名集合缩圈，再通过 Analysis API 做 `isDirectSubClassOf` / `CaExtendSymbol.superTypes` 精确核验。
 */
class CangJieStandaloneDirectInheritorsProvider(
    private val project: Project,
) : CangJieDirectInheritorsProvider {
    private val collector = CangJieStandaloneSourceFileCollector(project)

    @Volatile
    private var cachedSnapshot: InheritorIndexSnapshot? = null

    override fun processDirectCangJieInheritors(
        baseDeclaration: CjTypeStatement,
        scope: GlobalSearchScope,
        includeLocalInheritors: Boolean,
        processor: (CjTypeStatement) -> Boolean,
    ): Boolean {
        if (baseDeclaration !is CjClass && baseDeclaration !is CjInterface) {
            return true
        }
        val baseShortName = baseDeclaration.name?.let(::normalizeSuperTypeShortName) ?: return true

        val baseSymbolPointer =
            analyze(baseDeclaration) {
                (baseDeclaration.symbol as? CaClassSymbol)?.createPointer()
            } ?: return true

        val snapshot = getSnapshot()
        val candidateNames = expandAliasNames(baseShortName, snapshot.aliasesByExpandedShortName)

        val candidateFiles = LinkedHashSet<VirtualFile>()
        for (name in candidateNames) {
            snapshot.filesBySuperShortName[name]?.forEach { vFile ->
                if (vFile.isValid && scope.contains(vFile)) {
                    candidateFiles.add(vFile)
                }
            }
        }
        if (candidateFiles.isEmpty()) return true

        val psiManager = PsiManager.getInstance(project)
        for (vFile in candidateFiles) {
            ProgressManager.checkCanceled()
            val cjFile = psiManager.findFile(vFile) as? CjFile ?: continue
            val declarations = cjFile.collectDescendantsOfType<CjTypeStatement>()
            for (candidate in declarations) {
                ProgressManager.checkCanceled()
                if (candidate == baseDeclaration) continue
                if (!includeLocalInheritors && CjPsiUtil.isLocal(candidate)) continue

                val superNames =
                    candidate
                        .getSuperNames()
                        .mapNotNull(::normalizeSuperTypeShortName)
                if (superNames.none { it in candidateNames }) continue

                val isDirectInheritor =
                    analyze(candidate) {
                        val baseSymbol =
                            baseSymbolPointer.restoreSymbol(this) as? CaClassSymbol
                                ?: return@analyze false
                        when (candidate) {
                            is CjExtend -> {
                                val extendSymbol = candidate.symbol as? CaExtendSymbol ?: return@analyze false
                                extendSymbol.superTypes.any { superType ->
                                    val superClass = superType.classLikeSymbol as? CaClassSymbol
                                    superClass != null && superClass.isEquivalentTo(baseSymbol)
                                }
                            }

                            else -> {
                                val candidateSymbol = candidate.symbol as? CaClassSymbol ?: return@analyze false
                                candidateSymbol.isDirectSubClassOf(baseSymbol)
                            }
                        }
                    }
                if (!isDirectInheritor) continue
                if (!processor(candidate)) return false
            }
        }

        return true
    }

    private fun expandAliasNames(
        baseShortName: String,
        aliasesByExpandedShortName: Map<String, Set<String>>,
    ): Set<String> {
        val result = linkedSetOf(baseShortName)
        val queue = ArrayDeque<String>()
        queue.addLast(baseShortName)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            aliasesByExpandedShortName[current]?.forEach { aliasName ->
                if (result.add(aliasName)) {
                    queue.addLast(aliasName)
                }
            }
        }
        return result
    }

    @Synchronized
    private fun getSnapshot(): InheritorIndexSnapshot {
        val version = project.getService(CaModificationTracker::class.java)?.modificationCount ?: -1L
        cachedSnapshot?.takeIf { it.version == version }?.let { return it }

        val files = collector.collect(GlobalSearchScope.allScope(project))
        val filesBySuperShortName = linkedMapOf<String, MutableSet<VirtualFile>>()
        val aliasesByExpandedShortName = linkedMapOf<String, MutableSet<String>>()

        for (file in files) {
            ProgressManager.checkCanceled()
            val vFile = file.virtualFile ?: continue
            file.collectDescendantsOfType<CjTypeStatement>().forEach { declaration ->
                declaration
                    .getSuperNames()
                    .mapNotNull(::normalizeSuperTypeShortName)
                    .forEach { superName ->
                        filesBySuperShortName.getOrPut(superName, ::linkedSetOf).add(vFile)
                    }
            }
            file.collectDescendantsOfType<CjTypeAlias>().forEach { typeAlias ->
                val aliasName = typeAlias.name?.let(::normalizeSuperTypeShortName) ?: return@forEach
                val expandedName = typeAlias.extractExpandedShortName() ?: return@forEach
                aliasesByExpandedShortName.getOrPut(expandedName, ::linkedSetOf).add(aliasName)
            }
        }

        return InheritorIndexSnapshot(
            version = version,
            filesBySuperShortName = filesBySuperShortName,
            aliasesByExpandedShortName = aliasesByExpandedShortName,
        ).also { cachedSnapshot = it }
    }

    private class InheritorIndexSnapshot(
        val version: Long,
        val filesBySuperShortName: Map<String, Set<VirtualFile>>,
        val aliasesByExpandedShortName: Map<String, Set<String>>,
    )
}
