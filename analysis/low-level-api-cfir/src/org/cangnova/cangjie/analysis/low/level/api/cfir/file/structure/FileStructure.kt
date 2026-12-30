/*
 * Copyright 2010-2024 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.cangnova.cangjie.analysis.low.level.api.cfir.file.structure

import com.intellij.openapi.progress.ProgressManager
import com.intellij.psi.PsiElement
import org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirModuleResolveComponents
import org.cangnova.cangjie.analysis.low.level.api.cfir.file.builder.LLCfirSourcePsiGeneration
import org.cangnova.cangjie.analysis.low.level.api.cfir.file.builder.LLCfirFileSourceGeneration
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.FileStructureElementDiagnosticRetriever
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.FileStructureElementDiagnostics
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.DiagnosticCheckerFilter
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.DiagnosticCollectionFailures
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.LLCfirDiagnosticVisitor
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.forEachWithDiagnosticIsolation
import org.cangnova.cangjie.analysis.low.level.api.cfir.element.builder.getNonLocalContainingOrThisElement
import org.cangnova.cangjie.analysis.low.level.api.cfir.element.builder.isAutonomousElement
import org.cangnova.cangjie.analysis.low.level.api.cfir.lazy.resolve.elementCanBeLazilyResolved
import org.cangnova.cangjie.analysis.low.level.api.cfir.macro.LLCfirMacroSemanticSnapshot
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.*
import org.cangnova.cangjie.cfir.diagnostics.CjPsiDiagnostic
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.cfir.realPsi
import org.cangnova.cangjie.cfir.resolve.providers.cfirProvider
import org.cangnova.cangjie.cfir.resolve.providers.requiresPackageImportUsageCheck
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
import org.cangnova.cangjie.parsing.compilationParsingResultOrNull
import org.cangnova.cangjie.psi.*
import org.cangnova.cangjie.psi.CjVisitorUnit
import org.cangnova.cangjie.psi.psiUtil.isAncestorOf
import org.cangnova.cangjie.source.psi
import org.cangnova.cangjie.source.toCjPsiSourceElement
import org.cangnova.cangjie.utils.exceptions.errorWithAttachment
import org.cangnova.cangjie.utils.exceptions.withPsiEntry
import org.cangnova.cangjie.utils.exceptions.withCfirEntry
import java.util.IdentityHashMap
import java.util.concurrent.ConcurrentHashMap

/**
 * Aggregates [KT][CjElement] -> [CFIR][org.cangnova.cangjie.cfir.CfirElement] mappings and diagnostics for the associated [CjFile].
 *
 * For every [CjFile] we need a mapping for, we have a [FileStructure] which contains a tree-like structure of [FileStructureElement]s.
 *
 * When we want to get a `KT -> CFIR` mapping,
 * we [getOrPut][getStructureElementFor] a [FileStructureElement] for the closest non-local element (usually a declaration)
 * which contains the requested [CjElement].
 *
 * Some [FileStructureElement]s can be invalidated in case of an in-block PSI modification.
 * See [invalidateElement] and [LLCfirDeclarationModificationService] for details.
 *
 * The mapping is an optimization to avoid searching for the associated [CfirElement][org.cangnova.cangjie.cfir.CfirElement]
 * by a [CjElement], as it requires a deep traversal through the main element of [FileStructureElement].
 *
 * @see org.cangnova.cangjie.analysis.low.level.api.cfir.element.builder.CfirElementBuilder
 * @see FileStructureElement
 * @see LLCfirDeclarationModificationService
 */
internal class FileStructure private constructor(
    /**
     * 当前文件结构对应的 PSI 文件。
     */
    private val cjFile: CjFile,
    /**
     * 当前 PSI 文件对应的 raw CFIR 文件。
     */
    private val cfirFile: CfirFile,
    /**
     * 当前模块的 low-level 解析组件。
     */
    private val moduleComponents: LLCfirModuleResolveComponents,
    /** 仅继承已证明未失效的声明诊断；目标 PSI 映射仍在本代结构中重新创建。 */
    private val inheritedDiagnostics: Map<CfirDeclaration, FileStructureElementDiagnostics> = emptyMap(),
) {
    companion object {
        fun build(
            cjFile: CjFile,
            moduleComponents: LLCfirModuleResolveComponents,
        ): FileStructure {
            val cfirFile = moduleComponents.cfirFileBuilder.getOrBuildFileForResolution(cjFile)
            val compilationFile = checkNotNull(cfirFile.psi as? CjFile)
            return FileStructure(compilationFile, cfirFile, moduleComponents)
        }

        internal fun forSourceGeneration(
            source: LLCfirFileSourceGeneration,
            components: LLCfirModuleResolveComponents,
            diagnostics: Map<CfirDeclaration, FileStructureElementDiagnostics>,
        ): FileStructure = FileStructure(source.product.file, source.cfirFile, components, diagnostics)

        /**
         * Returns [CjElement] which will be used inside [getStructureElementFor].
         * `null` means that [CjElement.containingCjFile] will be used instead.
         *
         * @see getNonLocalContainingOrThisElement
         */
        private fun findNonLocalContainer(element: PsiElement): CjElement? =
            element.getNonLocalContainingOrThisElement(predicate = CjElement::isAutonomousElement)
    }

    /**
     * 当前 PSI 文件在统一语义视图中的 CFIR；快照发布后，文件级和声明级结构都必须使用同一棵展开树。
     */
    private val sourceGeneration = LLCfirSourcePsiGeneration.capture(
        listOf(cjFile.compilationParsingResultOrNull()?.originFile ?: cjFile),
        compareModificationStamps = false,
    )

    private fun semanticCfirFile(): CfirFile {
        sourceGeneration.requireCurrent()
        val snapshot = moduleComponents.macroSemanticSnapshotStore.snapshot ?: return cfirFile
        return checkNotNull(snapshot.fileForSource(cjFile) ?: snapshot.fileForReparsedPsi(cjFile)) {
            "The current source PSI generation must belong to the published macro snapshot"
        }
    }

    /**
     * PSI 容器到 structure element 的缓存。
     */
    private val structureElements = ConcurrentHashMap<CjElement, FileStructureElement>()

    /** 包含尚未再次建立 PSI 映射的继承结果，连续编辑不能丢失它们。此读取不会运行 checker。 */
    internal fun cachedDiagnostics(): Map<CfirDeclaration, FileStructureElementDiagnostics> =
        inheritedDiagnostics + structureElements.values.associate { it.declaration to it.diagnostics }

    /** 包级导入诊断依赖同包所有正文；不构造结构元素，也不预热 checker。 */
    internal fun dependsOnPackageImportUsageOf(file: CfirFile): Boolean =
        cfirFile.packageDirective.packageFqName == file.packageDirective.packageFqName &&
            cfirFile.requiresPackageImportUsageCheck(moduleComponents.session)

    internal fun cachedFileDiagnostics(): FileStructureElementDiagnostics? = structureElements[cjFile]?.diagnostics

    /** 只退休文件级使用图；独立声明的诊断仍可复用。换代继承结果本身从不包含文件级诊断。 */
    internal fun invalidateFileDiagnostics(): FileStructureElementDiagnostics? = structureElements.remove(cjFile)?.diagnostics

    private fun diagnosticsFor(retriever: FileStructureElementDiagnosticRetriever): FileStructureElementDiagnostics =
        inheritedDiagnostics[retriever.declaration] ?: FileStructureElementDiagnostics(retriever)

    /**
     * Must be called only under write-lock.
     *
     * This method is responsible for "invalidation" of re-analyzable declarations.
     *
     * @see LLCfirDeclarationModificationService
     * @see getNonLocalReanalyzableContainingDeclaration
     */
    fun invalidateElement(element: CjElement) {
        val container = getContainerCjElement(element, findNonLocalContainer(element))
        structureElements.remove(container)
    }

    /**
     * @return [FileStructureElement] for the closest non-local element which contains this [element].
     */
    fun getStructureElementFor(element: CjElement): FileStructureElement {
        // Kotlin 的默认参数在进入函数前求值；父链读取必须发生在当前 source generation 校验之后。
        sourceGeneration.requireCurrent()
        return getStructureElementFor(element, findNonLocalContainer(element))
    }

    fun getStructureElementFor(
        element: CjElement,
        nonLocalContainer: CjElement?,
    ): FileStructureElement {
        sourceGeneration.requireCurrent()
        val targetElement = checkNotNull(moduleComponents.cache.compilationElement(element) as? CjElement) {
            "A structure query must identify a syntax element in the current target product."
        }
        val targetContainer = nonLocalContainer?.let {
            checkNotNull(moduleComponents.cache.compilationElement(it) as? CjElement) { "The non-local container has no current grammar correspondence." }
        }
        val container = getContainerCjElement(targetElement, targetContainer)
        return getStructureElementForContainer(container)
    }

    /** 已经定位的祖先容器不再应用当前元素的 super-call 重定向。 */
    private fun getStructureElementForContainer(container: CjElement): FileStructureElement {
        sourceGeneration.requireCurrent()
        return structureElements.getOrPut(container) { createStructureElement(container) }
    }

    /**
     * 最近容器及其全部语法祖先，文件是最外层；宏 carrier 沿已有唯一语义 owner 关系提升。
     * 容器中的 checker 可以把诊断报告在子声明内部，因此元素查询不能停在最近声明。
     */
    private fun containersOf(closestContainer: CjElement): Sequence<CjElement> =
        generateSequence(closestContainer) { container ->
            sourceGeneration.requireCurrent()
            if (container is CjFile) {
                null
            } else {
                val parent = findNonLocalContainer(checkNotNull(container.parent)) ?: container.containingCjFile
                if (parent is CjDeclaration && !hasSemanticStructure(parent)) nearestSemanticStructureOwner(parent) else parent
            }
        }

    /**
     * 查询仅挂在原始请求 PSI 上的诊断；按最近声明到文件的次序惰性收集祖先结构。
     * 编译目标用于结构定位，诊断索引仍使用公开原始 PSI，不能按相同文本或偏移认领另一代。
     */
    fun directDiagnostics(
        element: CjElement,
        filter: DiagnosticCheckerFilter,
        platformCheckerComponents: LLCfirModuleResolveComponents? = null,
    ): Sequence<CjPsiDiagnostic> =
        sequence {
            sourceGeneration.requireCurrent()
            val targetElement =
                checkNotNull(moduleComponents.cache.compilationElement(element) as? CjElement) {
                    "A diagnostic query must identify syntax in the current target product."
                }
            // reporter 与查询使用同一代 source 映射；target 请求也以原始编辑对象索引诊断。
            val diagnosticElement =
                checkNotNull(moduleComponents.cache.originalSource(targetElement.toCjPsiSourceElement())?.psi as? CjElement) {
                    "A diagnostic query must identify its original syntax in the current source generation."
                }
            val closestContainer = getContainerCjElement(targetElement, findNonLocalContainer(targetElement))
            for (container in containersOf(closestContainer)) {
                ProgressManager.checkCanceled()
                val structureElement = getStructureElementForContainer(container)
                yieldAll(structureElement.diagnostics.diagnosticsFor(filter, diagnosticElement, platformCheckerComponents))
            }
        }

    /** 单个结构创建保留正式诊断失败记录；宏多输出声明由其语义容器统一拥有。 */
    private fun structureElementForOrNull(element: CjElement): FileStructureElement? {
        checkCanceled()
        if (element is CjDeclaration && !hasSemanticStructure(element)) return null
        return LLCfirDiagnosticVisitor.suppressAndLogExceptions {
            getStructureElementFor(element)
        }
    }

    private fun structureElementForContainerOrNull(container: CjElement): FileStructureElement? =
        LLCfirDiagnosticVisitor.suppressAndLogExceptions {
            checkCanceled()
            getStructureElementForContainer(container)
        }

    /** 声明只有在最终快照中有精确的一对一 PSI 身份映射时才拥有独立结构。 */
    private fun hasSemanticStructure(declaration: CjDeclaration): Boolean {
        val snapshot = moduleComponents.macroSemanticSnapshotStore.snapshot ?: return true
        return snapshot.declarationsForSource(declaration).size == 1
    }

    /**
     * 返回用于缓存 structure element 的 PSI 容器；无法定位时回退到文件。
     */
    private fun getContainerCjElement(element: CjElement, nonLocalContainer: CjElement?): CjElement {
        val container = getStructureCjElement(element, nonLocalContainer) ?: return element.containingCjFile
        if (container !is CjDeclaration || hasSemanticStructure(container)) return container
        return nearestSemanticStructureOwner(container)
    }

    /** 零/多输出 carrier 没有自己的 CFIR 声明结构，诊断归属沿 PSI 声明树提升到最近有效 owner。 */
    private fun nearestSemanticStructureOwner(declaration: CjDeclaration): CjElement {
        var parent = declaration.parent
        while (parent != null) {
            when (parent) {
                is CjFile -> return parent
                is CjDeclaration -> if (hasSemanticStructure(parent)) return parent
            }
            parent = parent.parent
        }
        return declaration.containingCjFile
    }

    /**
     * 根据非局部容器和 super constructor call 特例选择实际 structure PSI 容器。
     */
    private fun getStructureCjElement(element: CjElement, nonLocalContainer: CjElement?): CjElement? {
        val container = if (nonLocalContainer?.isAutonomousElement == true)
            nonLocalContainer
        else {
            nonLocalContainer?.let(::findNonLocalContainer)
        }

        val resultedContainer = when {
            container is CjTypeStatement && container.isPartOfSuperClassCall(element) -> {
                container.primaryConstructor
            }
            else -> null
        }

        return resultedContainer ?: container
    }

    /**
     * 判断元素是否位于 class super constructor call 中。
     */
    private fun CjTypeStatement.isPartOfSuperClassCall(element: CjElement): Boolean {
        for (entry in superTypeListEntries) {
            if (entry !is CjSuperTypeCallEntry) continue

            // the structure element for `CjTypeReference` inside the super class call is a class declaration and not a primary constructor
            val typeReference = entry.calleeExpression.typeReference
            val typeReferenceIsAncestor = typeReference == element || typeReference?.isAncestorOf(element) == true
            if (typeReferenceIsAncestor) return false

            // the structure element for `CjSuperTypeCallEntry` is a primary constructor
            if (entry == element || entry.isAncestorOf(element)) return true
        }

        return false
    }

    /**
     * 收集整个文件所有 structure element 的 diagnostics。
     */
    fun getAllDiagnosticsForFile(
        diagnosticCheckerFilter: DiagnosticCheckerFilter,
        platformCheckerComponents: LLCfirModuleResolveComponents? = null,
    ): List<CjPsiDiagnostic> {
        // 每次顶层收集前重置当前 worker 的记录，避免混入该 worker 上一次收集的异常。
        DiagnosticCollectionFailures.clear()
        val structureElements = getAllStructureElements()
        return buildList {
            collectDiagnosticsFromStructureElements(structureElements, diagnosticCheckerFilter, platformCheckerComponents)
        }
    }

    /**
     * 将每个 structure element 的 diagnostics 追加到当前集合。
     */
    private fun MutableCollection<CjPsiDiagnostic>.collectDiagnosticsFromStructureElements(
        structureElements: Collection<FileStructureElement>,
        diagnosticCheckerFilter: DiagnosticCheckerFilter,
        platformCheckerComponents: LLCfirModuleResolveComponents?,
    ) {
        /*
         * 单个 structure element 的解析/收集失败不能丢弃整份文件其余元素的诊断。
         * 隔离边界放在 element 级；[forEachWithDiagnosticIsolation] 同时把失败写入
         * DiagnosticCollectionFailures，测试/报告必须断言该计数为 0。
         */
        forEachWithDiagnosticIsolation(structureElements) { structureElement ->
            structureElement.diagnostics.forEach(diagnosticCheckerFilter, platformCheckerComponents) { diagnostics ->
                addAll(diagnostics)
            }
        }
    }

    /** 后序惰性创建诊断结构，实际声明解析先于其外层容器；文件级解析最后执行。 */
    fun getAllStructureElements(): Collection<FileStructureElement> = getStructureElementsFor(cjFile).toList()

    private fun getStructureElementsFor(element: CjElement): Sequence<FileStructureElement> {
        sourceGeneration.requireCurrent()
        val closestContainer = getContainerCjElement(element, findNonLocalContainer(element))
        val innerElements =
            collectInnerAnchorsFor(element, closestContainer)
                .asSequence()
                .mapNotNull(::structureElementForOrNull)
        val outerElements = containersOf(closestContainer).mapNotNull(::structureElementForContainerOrNull)
        return (innerElements + outerElements).distinct()
    }

    /** 只遍历能拥有独立结构的容器；函数正文中的局部声明由其函数结构收集。 */
    private fun collectInnerAnchorsFor(
        element: CjElement,
        closestContainer: CjElement,
    ): List<CjElement> {
        if (!closestContainer.canHaveInnerStructureElements) return emptyList()
        val anchors = mutableListOf<CjElement>()
        element.accept(
            object : CjVisitorUnit() {
                override fun visitElement(element: PsiElement) {
                    checkCanceled()
                    element.acceptChildren(this)
                }

                override fun visitDeclaration(dcl: CjDeclaration) {
                    if (dcl.canHaveInnerStructureElements) {
                        dcl.acceptChildren(this)
                    }
                    anchors += dcl
                }

                override fun visitSuperTypeCallEntry(call: CjSuperTypeCallEntry) {
                    anchors += call
                }
            },
        )
        return anchors
    }

    private val CjElement.canHaveInnerStructureElements: Boolean
        get() = this is CjFile || this is CjTypeStatement

    /**
     * 创建根文件 structure element。
     *
     * 根结构元素只负责**文件级**诊断（imports/package 等）：凡是在 [getAllStructureElements]
     * 中获得独立结构单元的顶层声明，都必须在这里跳过，否则同一声明内部的诊断会被根与声明结构单元
     * 各收集一次。
     *
     * 判据是「声明有自己的真实 PSI 且该 PSI 属于本文件」，**不是「PSI 是否物理」**：
     * dangling file 等非物理副本的整棵 PSI 树都不是物理 PSI，但 [getAllStructureElements] 仍然
     * 逐条为它们建立结构单元。按物理性判据会让副本的声明既由根、又由自身结构单元收集，
     * 同一 PSI、同一 text range 的诊断被报告两次。
     *
     * 一对多宏替换输出没有唯一 carrier（[LLCfirMacroSemanticSnapshot.physicalSourceForDeclaration]
     * 返回 null），它们仍然归根结构元素统一拥有。
     */
    private fun createRootStructure(): RootStructureElement {
        val semanticCfirFile = semanticCfirFile()
        val snapshot = moduleComponents.macroSemanticSnapshotStore.snapshot
        val declarationsWithOwnStructure = semanticCfirFile.declarations.filterTo(linkedSetOf()) { declaration ->
            declaration.sourceDeclarationIn(cjFile, snapshot) != null
        }
        semanticCfirFile.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE.previous)
        return RootStructureElement(
            sourceCfirFile = cfirFile,
            semanticCfirFile = semanticCfirFile,
            declarationsWithOwnStructure = declarationsWithOwnStructure,
            moduleComponents = moduleComponents,
        )
    }

    /**
     * 创建 code fragment 对应的 declaration structure element。
     */
    private fun createCodeFragmentStructure(): DeclarationStructureElement {
        val cfirCodeFragment = cfirFile.codeFragment
        cfirCodeFragment.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE)
        return DeclarationStructureElement(cfirFile, cfirCodeFragment, moduleComponents)
    }

    /**
     * 在统一语义视图中定位 PSI 声明，并用该声明构造诊断与 PSI 映射结构。
     */
    private fun createDeclarationStructure(declaration: CjDeclaration): FileStructureElement {
        val semanticCfirFile = semanticCfirFile()
        val snapshot = moduleComponents.macroSemanticSnapshotStore.snapshot
        val cfirDeclaration = if (snapshot != null) {
            snapshot.declarationForSource(declaration)
                ?: errorWithAttachment("No unique semantic declaration is mapped to physical PSI") {
                    withPsiEntry("declaration", declaration)
                    withCfirEntry("semanticCfirFile", semanticCfirFile)
                }
        } else {
            val semanticCfirProvider = semanticCfirFile.moduleData.session.cfirProvider
            declaration.findSourceNonLocalCfirDeclaration(semanticCfirFile, semanticCfirProvider)
        }
        val semanticMappings = IdentityHashMap<CjElement, CfirElement>().apply {
            snapshot?.declarationForSource(declaration)?.let { put(declaration, it) }
            snapshot?.expressionReplacementsForSource(declaration.containingCjFile).orEmpty().forEach { (macroPsi, replacement) ->
                if (findNonLocalContainer(macroPsi) === declaration) put(macroPsi, replacement)
            }
        }
        return FileElementFactory.createFileStructureElement(
            cfirDeclaration = cfirDeclaration,
            cfirFile = semanticCfirFile,
            moduleComponents = moduleComponents,
            additionalMappings = semanticMappings,
            diagnosticsFactory = ::diagnosticsFor,
        )
    }

    /**
     * 根据 PSI 容器种类分派创建对应 structure element。
     */
    private fun createStructureElement(container: CjElement): FileStructureElement = when (container) {
        is CjCodeFragment -> createCodeFragmentStructure()
        is CjFile -> createRootStructure()
        is CjDeclaration -> createDeclarationStructure(container)
        else -> errorWithAttachment("Invalid container ${container::class}") {
            withPsiEntry("container", container)
        }
    }
}
