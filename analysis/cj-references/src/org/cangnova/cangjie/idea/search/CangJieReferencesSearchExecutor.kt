@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

package org.cangnova.cangjie.idea.search

import com.intellij.openapi.application.QueryExecutorBase
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.DumbService
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFileSystemItem
import com.intellij.psi.PsiManager
import com.intellij.psi.PsiPolyVariantReferenceBase
import com.intellij.psi.PsiReference
import com.intellij.psi.ResolveResult
import com.intellij.psi.impl.cache.CacheManager
import com.intellij.psi.impl.source.tree.LeafPsiElement
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.LocalSearchScope
import com.intellij.psi.search.SearchScope
import com.intellij.psi.search.UsageSearchContext
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.util.IncorrectOperationException
import com.intellij.util.Processor
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CaModuleProvider
import org.cangnova.cangjie.idea.references.CangJieReferenceSearchSupport
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.psi.CangJieReferenceProvidersService
import org.cangnova.cangjie.psi.CangJieResolveResult
import org.cangnova.cangjie.psi.CjElement
import org.cangnova.cangjie.psi.CjEnum
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjOptionType

/**
 * 仓颉 `ReferencesSearch` 执行器。
 *
 * Kotlin 在 IDE 中主要依赖索引驱动的 usages 搜索；仓颉当前 headless/standalone 主线
 * 还没有完整复刻 IntelliJ 索引服务，因此这里明确采用一条与 analysis session 对齐的
 * source-backed 搜索链：
 *
 * `useScope` -> 候选文件裁剪 -> reference 名称裁剪 -> `isReferenceTo` / resolve 复核
 *
 * 关键点不是“遍历 PSI”本身，而是 usages 搜索与 `cj-references` 的统一协议共用：
 * 1. `resolvesByNames`
 * 2. `isReferenceTo`
 * 3. original/navigation element identity
 * 4. import alias 扩展搜索名
 */
class CangJieReferencesSearchExecutor :
    QueryExecutorBase<PsiReference, ReferencesSearch.SearchParameters>(true),
    DumbAware {

    /**
     * 执行仓颉 references 搜索。
     *
     * Local scope 直接遍历给定 PSI roots；Global scope 从项目结构 source files 出发，
     * 并在文件文本和 reference 名称层面先裁剪，再做解析目标复核。
     */
    override fun processQuery(
        queryParameters: ReferencesSearch.SearchParameters,
        consumer: Processor<in PsiReference>,
    ) {
        val target = queryParameters.elementToSearch
        val baseSearchNames = CangJieReferenceSearchSupport.baseSearchNames(target)
        if (baseSearchNames.isEmpty()) {
            return
        }

        val effectiveScope = effectiveScope(queryParameters, target)
        val psiManager = PsiManager.getInstance(target.project)
        val searchOptionSugar = isStdCoreOptionTarget(target)

        when (effectiveScope) {
            is LocalSearchScope -> {
                val roots = LinkedHashSet(effectiveScope.scope.asList())
                for (root in roots) {
                    ProgressManager.checkCanceled()
                    val searchNames = localSearchNames(root, target, baseSearchNames)
                    if (!processElementTree(root, target, searchNames, searchOptionSugar, consumer)) {
                        return
                    }
                }
            }

            is GlobalSearchScope -> {
                // `std.core.Option` 可以通过 `?T` 语法糖隐式使用，文件中不一定包含标识符文本 `Option`，
                // 因此不能用 WordIndex 按 `Option` 过滤掉只含 `?` 的文件，改走全源码集合并由文本含 `?` 快速剪枝。
                val wordIndexFiles =
                    if (searchOptionSugar) {
                        null
                    } else {
                        findCandidateFilesViaWordIndex(target.project, effectiveScope, baseSearchNames)
                    }
                if (wordIndexFiles != null) {
                    for (virtualFile in wordIndexFiles) {
                        ProgressManager.checkCanceled()
                        if (virtualFile.fileType != CangJieFileType.INSTANCE || !effectiveScope.contains(virtualFile)) {
                            continue
                        }
                        val psiFile = psiManager.findFile(virtualFile) as? CjFile ?: continue
                        val searchNames = CangJieReferenceSearchSupport.searchNamesForFile(psiFile, target, baseSearchNames)
                        if (!psiFile.mayContainAnyName(searchNames)) {
                            continue
                        }
                        if (!processElementTree(psiFile, target, searchNames, false, consumer)) {
                            return
                        }
                    }
                } else {
                    val sourceItems =
                        target.project
                            .getService(CaModuleProvider::class.java)
                            ?.snapshot
                            ?.allSourceFiles
                            .orEmpty()

                    for (item in sourceItems) {
                        ProgressManager.checkCanceled()
                        if (!processSourceItem(item, psiManager, effectiveScope, baseSearchNames, target, searchOptionSugar, consumer)) {
                            return
                        }
                    }
                }
            }

            else -> return
        }

        for (provider in CjGeneratedReferenceSearchProvider.getInstances(target.project)) {
            ProgressManager.checkCanceled()
            val shouldContinue = provider.processGeneratedReferences(target.project, effectiveScope) { generated ->
                ProgressManager.checkCanceled()
                val file = generated.navigationElement.containingFile as? CjFile
                    ?: return@processGeneratedReferences true
                val searchNames = CangJieReferenceSearchSupport.searchNamesForFile(file, target, baseSearchNames)
                if (!CangJieReferenceSearchSupport.mayResolveByName(generated.reference, searchNames)) {
                    return@processGeneratedReferences true
                }
                val matchesTarget = CangJieReferenceSearchSupport.matchesResolvedTargets(
                    setOf(generated.resolveResult.canonicalTarget), target,
                )
                if (!matchesTarget) {
                    return@processGeneratedReferences true
                }

                consumer.process(
                    MacroGeneratedUsageReference(
                        generated.reference,
                        generated.navigationElement,
                        generated.resolveResult,
                    ),
                )
            }
            if (!shouldContinue) return
        }
    }

    /**
     * 计算实际搜索作用域。
     */
    private fun effectiveScope(
        queryParameters: ReferencesSearch.SearchParameters,
        target: PsiElement,
    ): SearchScope {
        val userScope = queryParameters.scopeDeterminedByUser
        return if (queryParameters.isIgnoreAccessScope) {
            userScope
        } else {
            userScope.intersectWith(target.useScope)
        }
    }

    /**
     * 为局部搜索根计算包含 import alias 的搜索名集合。
     */
    private fun localSearchNames(
        root: PsiElement,
        target: PsiElement,
        baseSearchNames: Set<String>,
    ): Set<String> {
        val file = root.containingFile as? CjFile ?: return baseSearchNames
        return CangJieReferenceSearchSupport.searchNamesForFile(file, target, baseSearchNames)
    }

    /**
     * 处理 project structure 暴露的单个 source item。
     */
    private fun processSourceItem(
        item: PsiFileSystemItem,
        psiManager: PsiManager,
        scope: GlobalSearchScope,
        baseSearchNames: Set<String>,
        target: PsiElement,
        searchOptionSugar: Boolean,
        consumer: Processor<in PsiReference>,
    ): Boolean {
        return when (item) {
            is CjFile -> {
                val searchNames = CangJieReferenceSearchSupport.searchNamesForFile(item, target, baseSearchNames)
                val virtualFile = item.virtualFile
                if ((virtualFile != null && !scope.contains(virtualFile)) ||
                    !item.mayContainTargetOrOptionSugar(searchNames, searchOptionSugar)
                ) {
                    true
                } else {
                    processElementTree(item, target, searchNames, searchOptionSugar, consumer)
                }
            }

            else -> {
                val root = item.virtualFile ?: return true
                var shouldContinue = true
                VfsUtilCore.iterateChildrenRecursively(root, null) { child ->
                    ProgressManager.checkCanceled()
                    if (!shouldContinue) {
                        return@iterateChildrenRecursively false
                    }
                    if (child.isDirectory) {
                        return@iterateChildrenRecursively true
                    }
                    if (child.fileType != CangJieFileType.INSTANCE || !scope.contains(child)) {
                        return@iterateChildrenRecursively true
                    }

                    val psiFile = psiManager.findFile(child) as? CjFile ?: return@iterateChildrenRecursively true
                    val searchNames = CangJieReferenceSearchSupport.searchNamesForFile(psiFile, target, baseSearchNames)
                    if (!psiFile.mayContainTargetOrOptionSugar(searchNames, searchOptionSugar)) {
                        return@iterateChildrenRecursively true
                    }

                    shouldContinue = processElementTree(psiFile, target, searchNames, searchOptionSugar, consumer)
                    shouldContinue
                }
                shouldContinue
            }
        }
    }

    /**
     * 递归遍历 PSI 子树并向 consumer 输出匹配目标的 references。
     *
     * 仅复合 [CjElement] 会挂接仓颉引用提供者，跳过叶子 token 避免无意义的 `getReferences()` 与
     * `element.children` 数组分配，并在遍历过程中响应取消信号防止长时间持读锁阻塞编辑。
     */
    private fun processElementTree(
        element: PsiElement,
        target: PsiElement,
        searchNames: Set<String>,
        searchOptionSugar: Boolean,
        consumer: Processor<in PsiReference>,
    ): Boolean {
        if (element is LeafPsiElement) {
            return true
        }
        ProgressManager.checkCanceled()

        if (searchOptionSugar && element is CjOptionType) {
            // `?T` 语法糖在源码上不挂接 `PsiReference`（避免光标放在 `T` 或 `?` 上误跳转到 `Option`），
            // 仅在主动查找 `std.core.Option` 的使用者时，以 `?` 记号范围向 Find Usages 产出命中。
            val questionMark = element.node.findChildByType(org.cangnova.cangjie.lexer.CjTokens.QUEST)
            val range =
                if (questionMark != null) {
                    TextRange.from(questionMark.startOffset - element.textRange.startOffset, questionMark.textLength)
                } else {
                    TextRange.from(0, minOf(1, element.textLength))
                }
            if (!consumer.process(OptionSugarUsageReference(element, range, target))) {
                return false
            }
        }

        if (element is CjElement) {
            for (reference in element.references) {
                ProgressManager.checkCanceled()
                if (!CangJieReferenceSearchSupport.mayResolveByName(reference, searchNames)) {
                    continue
                }

                if (CangJieReferenceSearchSupport.matchesTarget(reference, target) && !consumer.process(reference)) {
                    return false
                }
            }
        }

        var child = element.firstChild
        while (child != null) {
            if (!processElementTree(child, target, searchNames, searchOptionSugar, consumer)) {
                return false
            }
            child = child.nextSibling
        }

        return true
    }

    private fun CjFile.mayContainTargetOrOptionSugar(
        names: Set<String>,
        searchOptionSugar: Boolean,
    ): Boolean {
        if (mayContainAnyName(names)) return true
        return searchOptionSugar && text.contains('?')
    }

    private fun isStdCoreOptionTarget(target: PsiElement): Boolean {
        val declaration =
            CangJieReferenceProvidersService
                .getInstance(target.project)
                .getNamedDeclarationTarget(target) as? CjEnum
                ?: (target.originalElement as? CjEnum)
                ?: return false
        if (declaration.name != "Option") return false
        val fqName =
            declaration.fqName
                ?: CangJieReferenceProvidersService.getInstance(target.project).getDeclarationFqName(declaration)
        return fqName == STD_CORE_OPTION_FQ_NAME
    }

    /**
     * 在 IDE 索引服务就绪且搜索名均为标准标识符时优先通过 Word Index 裁剪候选文件，
     * 避免遍历全项目 VFS；standalone/dumb/运算符名场景返回 `null` 退回 sourceItems 路径。
     */
    private fun findCandidateFilesViaWordIndex(
        project: Project,
        scope: GlobalSearchScope,
        baseSearchNames: Set<String>,
    ): Set<VirtualFile>? {
        if (baseSearchNames.any { !isWordIndexableIdentifier(it) }) return null
        val dumbService = project.getService(DumbService::class.java)
        if (dumbService?.isDumb == true) return null
        val cacheManager = project.getService(CacheManager::class.java) ?: return null

        val files = LinkedHashSet<VirtualFile>()
        for (name in baseSearchNames) {
            ProgressManager.checkCanceled()
            val matched =
                try {
                    cacheManager.getVirtualFilesWithWord(
                        name,
                        UsageSearchContext.IN_CODE,
                        scope,
                        true,
                    )
                } catch (_: UnsupportedOperationException) {
                    return null
                }
            files.addAll(matched)
        }
        return files
    }

    private fun isWordIndexableIdentifier(name: String): Boolean {
        if (name.isEmpty()) return false
        val first = name[0]
        if (!first.isLetter() && first != '_') return false
        for (i in 1 until name.length) {
            val ch = name[i]
            if (!ch.isLetterOrDigit() && ch != '_') return false
        }
        return true
    }

    /**
     * 通过文件文本快速判断文件中是否可能出现任一搜索名。
     */
    private fun CjFile.mayContainAnyName(names: Set<String>): Boolean = names.any(text::contains)

    private companion object {
        private val STD_CORE_OPTION_FQ_NAME = FqName("std.core.Option")
    }
}

/**
 * 将 `?T` 语法糖中的 `?` 记号映射为 `std.core.Option` 的 Find Usages 结果，
 * 而不把它注册为源码 `PsiReference`（从而保证编辑器中不会从 `?T` 误跳转到 `Option`）。
 */
private class OptionSugarUsageReference(
    element: CjOptionType,
    rangeInElement: TextRange,
    private val optionTarget: PsiElement,
) : PsiPolyVariantReferenceBase<CjOptionType>(element, rangeInElement, true) {
    override fun multiResolve(incompleteCode: Boolean): Array<ResolveResult> = arrayOf(CangJieResolveResult(optionTarget))

    override fun resolve(): PsiElement = optionTarget

    override fun getCanonicalText(): String = "Option"

    override fun isReferenceTo(element: PsiElement): Boolean =
        CangJieReferenceSearchSupport.matchesResolvedTargets(setOf(optionTarget), element)

    override fun getVariants(): Array<Any> = emptyArray()

    override fun handleElementRename(newElementName: String): PsiElement =
        throw IncorrectOperationException("Option shorthand syntax `?T` cannot be renamed.")

    override fun bindToElement(element: PsiElement): PsiElement =
        throw IncorrectOperationException("Option shorthand syntax `?T` cannot be rebound.")
}

/** 将不可编辑的生成引用映射为宏调用源码上的 Find Usages 结果。 */
private class MacroGeneratedUsageReference(
    private val generatedReference: PsiReference,
    navigationElement: PsiElement,
    private val resolveResult: CangJieResolveResult,
) : PsiPolyVariantReferenceBase<PsiElement>(
    navigationElement,
    TextRange(0, navigationElement.textLength),
    true,
) {
    override fun multiResolve(incompleteCode: Boolean): Array<ResolveResult> = arrayOf(resolveResult)

    override fun resolve(): PsiElement? = resolveResult.element

    override fun getCanonicalText(): String = generatedReference.canonicalText

    override fun isReferenceTo(element: PsiElement): Boolean =
        CangJieReferenceSearchSupport.matchesResolvedTargets(setOf(resolveResult.canonicalTarget), element)

    override fun getVariants(): Array<Any> = generatedReference.variants

    override fun handleElementRename(newElementName: String): PsiElement =
        throw IncorrectOperationException("Generated macro references are read-only.")

    override fun bindToElement(element: PsiElement): PsiElement =
        throw IncorrectOperationException("Generated macro references are read-only.")
}
