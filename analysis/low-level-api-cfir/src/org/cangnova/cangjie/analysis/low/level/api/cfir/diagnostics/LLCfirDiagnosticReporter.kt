/*
 * Copyright 2010-2021 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics

import com.intellij.psi.PsiElement
import org.cangnova.cangjie.source.CjFakeSourceElementKind
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.addValueFor
import org.cangnova.cangjie.cfir.diagnostics.*
import org.cangnova.cangjie.cfir.diagnostics.PendingDiagnosticReporter
import org.cangnova.cangjie.cfir.diagnostics.impl.CfirDiagnosticCommitPolicy
import org.cangnova.cangjie.source.AbstractCjSourceElement
import org.cangnova.cangjie.source.CjFakePsiSourceElement
import org.cangnova.cangjie.source.CjLightSourceElement
import org.cangnova.cangjie.source.CjPsiSourceElement
import org.cangnova.cangjie.source.CjOffsetsOnlySourceElement
import org.cangnova.cangjie.source.SuspiciousFakeSourceCheck
import org.cangnova.cangjie.source.withRange

/**
 * low-level CFIR diagnostics 收集使用的 pending reporter。
 */
internal class LLCfirDiagnosticReporter(
    /**
     * 将宏展开等生成源码位置映射回原始源码位置的函数。
     */
    private val sourceMapper: (AbstractCjSourceElement) -> AbstractCjSourceElement? = { null },
    /**
     * 提交期裁决策略；必须与编译管线的 `PendingDiagnosticsReporterImpl` 保持一致，
     * 否则同一源码在 IDE 与 CLI 中得到不同的诊断集合。
     */
    private val commitPolicy: DiagnosticCommitPolicy = CfirDiagnosticCommitPolicy,
) : PendingDiagnosticReporter() {
    /**
     * 尚未提交到最终结果的 diagnostics，按 PSI 元素归组。
     */
    private val pendingDiagnostics = mutableMapOf<PsiElement, MutableList<CjPsiDiagnostic>>()

    /**
     * 已经提交给调用方的 diagnostics，按 PSI 元素归组。
     */
    private val _committedDiagnostics = mutableMapOf<PsiElement, MutableList<CjPsiDiagnostic>>()

    /**
     * 当前已提交 diagnostics 的只读 map。
     */
    val committedDiagnostics get() = _committedDiagnostics.ifEmpty { emptyMap() }

    /**
     * 已提交 diagnostics 中是否存在 error。
     */
    override val hasErrors: Boolean
        get() = committedDiagnostics.any { (_, diagnostics) -> diagnostics.any { it.severity.isError } }

    /**
     * 已提交 diagnostics 中是否存在 `-Werror` 下会提升为 error 的 warning。
     */
    override val hasWarningsForWError: Boolean
        get() = committedDiagnostics.any { (_, diagnostics) -> diagnostics.any { it.severity.isErrorWhenWError } }

    /**
     * 低层分析在一个 reporter 中可能收集多个结构元素，必须按 PSI 所属文件判断 Sema gate。
     */
    override fun hasErrorsInFile(filePath: String): Boolean = committedDiagnostics
        .asSequence()
        .filter { (element, _) -> element.containingFile.virtualFile?.path == filePath }
        .flatMap { (_, diagnostics) -> diagnostics.asSequence() }
        .any { it.severity.isError }

    /**
     * 接收 checker 报告的 diagnostic，过滤 suppressed 和隐式 import 相关诊断后进入 pending 集合。
     */
    override fun report(diagnostic: CjDiagnostic?, context: DiagnosticContext) {
        if (diagnostic == null) return
        if (context.isDiagnosticSuppressed(diagnostic)) return

        // Implicit imports for scripts are currently implemented via CFIR-tree mutation (they do not exist in default importing scopes).
        // So as a temporary solution we filter out related diagnostics here.
        if (diagnostic.isAboutImplicitImport()) return

        val psiDiagnostic = diagnostic.toPsiDiagnosticOrNull()
            ?: diagnostic.toContainerBackedPsiDiagnostic(context)
            ?: return
        pendingDiagnostics.addValueFor(psiDiagnostic.psiElement, psiDiagnostic)
    }

    /**
     * 将任意 CFIR diagnostic 转换为 PSI diagnostic，并应用 source mapper；没有 PSI 源时返回 `null`。
     *
     * 部分 checker 只持有 offsets-only 源（`CjOffsetsOnlyDiagnostic`）：这在 headless 批处理路径
     * 合法，但 IDE/LL 路径要求 PSI 锚点。这里不再 `error()`——单个元素缺锚点会中断整份文件的
     * 诊断收集（真实项目 `server_auth_more_data.cj` 即此形态），改由调用方降级或丢弃。
     */
    private fun CjDiagnostic.toPsiDiagnosticOrNull(): CjPsiDiagnostic? {
        val currentElement = when (this) {
            is CjPsiDiagnostic -> element
            is CjDiagnosticWithSource -> element
            is CjOffsetsOnlyDiagnostic -> element
            else -> error("Unknown diagnostic type ${this::class.simpleName}")
        }
        val mappedElement = sourceMapper(currentElement)
        if (mappedElement != null && mappedElement != currentElement) {
            val mappedSource = mappedElement.toPsiSourceElementPreservingRange()
                ?: return null
            if (this is CjOffsetsOnlyDiagnostic) {
                val ranges = textRanges
                val fixedRanges = object : AbstractSourceElementPositioningStrategy() {
                    override fun markDiagnostic(diagnostic: CjDiagnosticWithSource) = ranges
                    override fun isValid(element: AbstractCjSourceElement): Boolean = mappedSource.psi.isValid
                }
                return toPsiDiagnosticAt(mappedSource, fixedRanges)
            }
            return toPsiDiagnosticAt(mappedSource)
        }
        return when (this) {
            is CjPsiDiagnostic -> this
            is CjLightDiagnostic -> this.toPsiDiagnosticFromLight()
            is CjOffsetsOnlyDiagnostic -> {
                val anchor = when (currentElement) {
                    is org.cangnova.cangjie.source.CjSourceElement -> currentElement
                    is CjOffsetsOnlySourceElement -> currentElement.sourceAnchor ?: return null
                    else -> return null
                }
                val psiAnchor = when (anchor) {
                    is CjPsiSourceElement -> anchor
                    is CjLightSourceElement -> anchor.unwrapToCjPsiSourceElement() ?: return null
                    else -> return null
                }
                val ranges = textRanges
                val fixedRanges = object : AbstractSourceElementPositioningStrategy() {
                    override fun markDiagnostic(diagnostic: CjDiagnosticWithSource) = ranges
                    override fun isValid(element: AbstractCjSourceElement): Boolean = psiAnchor.psi.isValid
                }
                toPsiDiagnosticAt(psiAnchor, fixedRanges)
            }
            else -> currentElement.toPsiSourceElementPreservingRange()?.let { toPsiDiagnosticAt(it) }
        }
    }

    /**
     * 把没有 PSI 源的诊断降级到最近的 PSI-backed 容器。
     *
     * 官方/IDE 语义要求诊断有 PSI 锚点；offsets-only 源只能定位到偏移，无法投影为 PSI 诊断。
     * 这里取当前遍历栈（[org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext]）
     * 里最内层的 PSI-backed 容器作为替代锚点，保证诊断仍可见；完全没有容器时才丢弃。
     */
    private fun CjDiagnostic.toContainerBackedPsiDiagnostic(context: DiagnosticContext): CjPsiDiagnostic? {
        val checkerContext = context as? org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext
            ?: return null
        val containerSource = checkerContext.containingElements.asReversed()
            .firstNotNullOfOrNull { element ->
                val rawSource = element.source ?: return@firstNotNullOfOrNull null
                val mappedSource = sourceMapper(rawSource) ?: rawSource
                mappedSource.toPsiSourceElementPreservingRange()
            }
            ?: return null
        if (this is CjOffsetsOnlyDiagnostic) {
            val ranges = textRanges
            val fixedRanges =
                object : AbstractSourceElementPositioningStrategy() {
                    override fun markDiagnostic(diagnostic: CjDiagnosticWithSource) = ranges

                    override fun isValid(element: AbstractCjSourceElement): Boolean = containerSource.psi.isValid
                }
            return toPsiDiagnosticAt(containerSource, fixedRanges)
        }
        return toPsiDiagnosticAt(containerSource)
    }

    /**
     * 提交指定 source element 上的 pending diagnostics，或在需要时提交全部 pending diagnostics。
     */
    override fun checkAndCommitReportsOn(element: AbstractCjSourceElement, context: DiagnosticContext, commitEverything: Boolean) {
        // report已按真实来源导航归组，提交范围必须使用相同来源，才能在Sema结束前提交error并门控CFA。
        val commitSource = sourceMapper(element) ?: element
        for ((diagnosticElement, pendingList) in pendingDiagnostics) {
            val committedList = _committedDiagnostics.getOrPut(diagnosticElement) { mutableListOf() }
            val iterator = pendingList.iterator()
            while (iterator.hasNext()) {
                val diagnostic = iterator.next()
                when {
                    context.isDiagnosticSuppressed(diagnostic as CjDiagnostic) -> {
                        if (diagnostic.element == commitSource ||
                            diagnostic.element.startOffset >= commitSource.startOffset && diagnostic.element.endOffset <= commitSource.endOffset
                        ) {
                            iterator.remove()
                        }
                    }
                    diagnostic.element == commitSource || commitEverything -> {
                        iterator.remove()
                        val coreDiagnostic = diagnostic as CjDiagnostic
                        if (commitPolicy.isSupersededByMoreSpecific(
                                diagnostic = coreDiagnostic,
                                pending = pendingDiagnostics.diagnosticsInFileOf(diagnosticElement),
                                committed = _committedDiagnostics.diagnosticsInFileOf(diagnosticElement),
                            )
                        ) {
                            continue
                        }
                        if (commitPolicy.isDuplicateOfCommitted(
                                diagnostic = coreDiagnostic,
                                committed = _committedDiagnostics.diagnosticsInFileOf(diagnosticElement),
                            )
                        ) {
                            continue
                        }
                        committedList += diagnostic
                    }
                }
            }
        }
    }
}

/**
 * 返回与 [anchor] 同一 PSI 文件的诊断序列；与编译管线一致，提交期裁决按文件进行。
 */
private fun Map<PsiElement, List<CjPsiDiagnostic>>.diagnosticsInFileOf(anchor: PsiElement): Sequence<CjDiagnostic> {
    val file = anchor.containingFile
    return asSequence()
        .filter { (element, _) -> element.containingFile == file }
        .flatMap { (_, diagnostics) -> diagnostics.asSequence() }
        .map { it as CjDiagnostic }
}

/**
 * 判断 diagnostic 是否来自脚本隐式 import 的 fake source。
 */
@OptIn(SuspiciousFakeSourceCheck::class)
private fun CjDiagnostic.isAboutImplicitImport(): Boolean {
    if (this !is CjPsiDiagnostic) return false
    return (element is CjFakePsiSourceElement && (element as CjFakePsiSourceElement).kind == CjFakeSourceElementKind.ImplicitImport)
}


/**
 * 将 light diagnostic 解包为 IDE 路径需要的 PSI diagnostic。
 */
private fun CjLightDiagnostic.toPsiDiagnosticFromLight(): CjPsiDiagnostic {
    val psiSourceElement = element.toPsiSourceElementPreservingRange()
        ?: error("Diagnostic should be created from PSI in IDE")
    return (this as CjDiagnostic).toPsiDiagnosticAt(psiSourceElement)
}

/** 将 PSI-backed LightTree source 转成 IDE source，并保留其自定义文本范围。 */
private fun AbstractCjSourceElement.toPsiSourceElementPreservingRange(): CjPsiSourceElement? {
    return when (this) {
        is CjPsiSourceElement -> this
        is CjLightSourceElement -> {
            val unwrapped = unwrapToCjPsiSourceElement() ?: return null
            if (unwrapped.kind == kind && unwrapped.startOffset == startOffset && unwrapped.endOffset == endOffset) {
                unwrapped
            } else {
                unwrapped.withRange(startOffset, endOffset) as CjPsiSourceElement
            }
        }
        else -> null
    }
}

/**
 * 在指定 PSI source element 上重新创建保持原 factory 和参数的 PSI diagnostic。
 */
@Suppress("UNCHECKED_CAST")
private fun CjDiagnostic.toPsiDiagnosticAt(
    psiSourceElement: CjPsiSourceElement,
    positioningStrategy: AbstractSourceElementPositioningStrategy = (this as CjDiagnosticWithSource).positioningStrategy,
): CjPsiDiagnostic {
    @Suppress("UNCHECKED_CAST")
    return when (this) {
        is CjSimpleDiagnostic -> CjPsiSimpleDiagnostic(
            psiSourceElement,
            severity,
            factory,
            positioningStrategy,
            context,
        )

        is CjDiagnosticWithParameters1<*> -> CjPsiDiagnosticWithParameters1(
            psiSourceElement,
            a,
            severity,
            factory as CjDiagnosticFactory1<Any?>,
            positioningStrategy,
            context,
        )

        is CjDiagnosticWithParameters2<*, *> -> CjPsiDiagnosticWithParameters2(
            psiSourceElement,
            a, b,
            severity,
            factory as CjDiagnosticFactory2<Any?, Any?>,
            positioningStrategy,
            context,
        )

        is CjDiagnosticWithParameters3<*, *, *> -> CjPsiDiagnosticWithParameters3(
            psiSourceElement,
            a, b, c,
            severity,
            factory as CjDiagnosticFactory3<Any?, Any?, Any?>,
            positioningStrategy,
            context,
        )

        is CjDiagnosticWithParameters4<*, *, *, *> -> CjPsiDiagnosticWithParameters4(
            psiSourceElement,
            a, b, c, d,
            severity,
            factory as CjDiagnosticFactory4<Any?, Any?, Any?, Any?>,
            positioningStrategy,
            context,
        )
        else -> error("Unknown diagnostic type ${this::class.simpleName}")
    }
}
