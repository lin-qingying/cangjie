@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

package org.cangnova.cangjie.idea.search

import com.intellij.openapi.application.QueryExecutorBase
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFileSystemItem
import com.intellij.psi.PsiManager
import com.intellij.psi.PsiReference
import com.intellij.psi.PsiPolyVariantReferenceBase
import com.intellij.psi.ResolveResult
import com.intellij.psi.impl.source.tree.LeafPsiElement
import org.cangnova.cangjie.psi.CangJieResolveResult
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.LocalSearchScope
import com.intellij.psi.search.SearchScope
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.openapi.util.TextRange
import com.intellij.util.IncorrectOperationException
import com.intellij.util.Processor
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CaModuleProvider
import org.cangnova.cangjie.idea.references.CangJieReferenceSearchSupport
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.psi.CjElement
import org.cangnova.cangjie.psi.CjFile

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

        when (effectiveScope) {
            is LocalSearchScope -> {
                val roots = LinkedHashSet(effectiveScope.scope.asList())
                for (root in roots) {
                    ProgressManager.checkCanceled()
                    val searchNames = localSearchNames(root, target, baseSearchNames)
                    if (!processElementTree(root, target, searchNames, consumer)) {
                        return
                    }
                }
            }

            is GlobalSearchScope -> {
                val sourceItems = target.project.getService(CaModuleProvider::class.java)
                    ?.snapshot
                    ?.allSourceFiles
                    .orEmpty()

                for (item in sourceItems) {
                    ProgressManager.checkCanceled()
                    if (!processSourceItem(item, psiManager, effectiveScope, baseSearchNames, target, consumer)) {
                        return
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
        consumer: Processor<in PsiReference>,
    ): Boolean {
        return when (item) {
            is CjFile -> {
                val searchNames = CangJieReferenceSearchSupport.searchNamesForFile(item, target, baseSearchNames)
                val virtualFile = item.virtualFile
                if ((virtualFile != null && !scope.contains(virtualFile)) || !item.mayContainAnyName(searchNames)) {
                    true
                } else {
                    processElementTree(item, target, searchNames, consumer)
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
                    if (!psiFile.mayContainAnyName(searchNames)) {
                        return@iterateChildrenRecursively true
                    }

                    shouldContinue = processElementTree(psiFile, target, searchNames, consumer)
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
        consumer: Processor<in PsiReference>,
    ): Boolean {
        if (element is LeafPsiElement) {
            return true
        }
        ProgressManager.checkCanceled()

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
            if (!processElementTree(child, target, searchNames, consumer)) {
                return false
            }
            child = child.nextSibling
        }

        return true
    }

    /**
     * 通过文件文本快速判断文件中是否可能出现任一搜索名。
     */
    private fun CjFile.mayContainAnyName(names: Set<String>): Boolean {
        return names.any(text::contains)
    }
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
