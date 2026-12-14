package org.cangnova.cangjie.cfir.diagnostics.impl

import org.cangnova.cangjie.cfir.diagnostics.DiagnosticContext
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticCommitPolicy
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnostic
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithSource
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithParameters1
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithParameters2
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithParameters3
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithParameters4
import org.cangnova.cangjie.cfir.diagnostics.CjOffsetsOnlyDiagnosticWithParameters1
import org.cangnova.cangjie.cfir.diagnostics.CjOffsetsOnlyDiagnosticWithParameters2
import org.cangnova.cangjie.cfir.diagnostics.CjOffsetsOnlyDiagnosticWithParameters3
import org.cangnova.cangjie.cfir.diagnostics.CjOffsetsOnlyDiagnosticWithParameters4
import org.cangnova.cangjie.cfir.diagnostics.CjOffsetsOnlySimpleDiagnostic
import org.cangnova.cangjie.cfir.diagnostics.PendingDiagnosticReporter
import org.cangnova.cangjie.cfir.diagnostics.CjSimpleDiagnostic
import org.cangnova.cangjie.source.AbstractCjSourceElement

/**
 * 支持延迟提交和 suppress 二次判断的诊断 reporter 实现。
 */
class PendingDiagnosticsReporterImpl(
    /**
     * 最终接收已提交诊断的 reporter。
     */
    private val delegate: BaseDiagnosticsCollector,
    /**
     * 可选的源码元素映射函数，用于把诊断重定向到 offset-only 元素。
     */
    private val sourceMapper: (AbstractCjSourceElement) -> AbstractCjSourceElement? = { null },
    /**
     * 提交期裁决策略；必须与 IDE 低级 API 的 reporter 保持一致。
     */
    private val commitPolicy: DiagnosticCommitPolicy = CfirDiagnosticCommitPolicy,
) : PendingDiagnosticReporter() {
    private val pendingDiagnosticsByFilePath: MutableMap<String, MutableList<CjDiagnostic>> = mutableMapOf()
    private val committedDiagnosticsByFilePath: MutableMap<String, MutableList<CjDiagnostic>> = mutableMapOf()

    override val hasErrors: Boolean
        get() = delegate.hasErrors

    override val hasWarningsForWError: Boolean
        get() = delegate.hasWarningsForWError

    /**
     * 同一 reporter 会连续处理多个源文件；后续阶段不能在当前文件仍有待提交的
     * Sema 错误时提前启动。官方按 package/file 的 Sema 阶段结果门控 CHIR，pending
     * 诊断虽然尚未完成 suppression 提交，但已经足以阻止后端阶段。
     */
    override fun hasErrorsInFile(filePath: String): Boolean =
        pendingDiagnosticsByFilePath[filePath]?.any { it.severity.isError } == true ||
            committedDiagnosticsByFilePath[filePath]?.any { it.severity.isError } == true ||
            // Common/Platform 包装器按轮次创建，最终 collector 保存本次完整 Sema 已提交的文件事实。
            delegate.diagnosticsByFilePath[filePath]?.any { it.severity.isError } == true

    override fun report(diagnostic: CjDiagnostic?, context: DiagnosticContext) {
        if (diagnostic == null) return
        val remappedDiagnostic = diagnostic.remapSourceIfNeeded()
        if (context.isCrossFileDiagnostic) {
            if (!context.isDiagnosticSuppressed(remappedDiagnostic)) {
                // 跨文件检查已提供目标声明上下文，仍须登记提交记录以保持去重和阶段错误状态。
                commitDiagnostic(context.containingFilePath, remappedDiagnostic, context)
            }
            return
        }
        when (val filePath = context.containingFilePath) {
            null -> delegate.report(remappedDiagnostic, context)
            else -> {
                if (context.isDiagnosticSuppressed(remappedDiagnostic)) return
                val pendingDiagnostics = pendingDiagnosticsByFilePath.getOrPut(filePath) { mutableListOf() }
                pendingDiagnostics.add(remappedDiagnostic)
            }
        }
    }

    private fun CjDiagnostic.remapSourceIfNeeded(): CjDiagnostic {
        val currentElement = (this as? CjDiagnosticWithSource)?.element ?: return this
        val mappedElement = sourceMapper(currentElement) ?: return this
        if (mappedElement == currentElement) return this
        return when (this) {
            is CjSimpleDiagnostic -> CjOffsetsOnlySimpleDiagnostic(
                element = mappedElement,
                severity = severity,
                factory = factory,
                positioningStrategy = positioningStrategy,
                context = context,
            )
            is CjDiagnosticWithParameters1<*> -> CjOffsetsOnlyDiagnosticWithParameters1(
                element = mappedElement,
                a = a,
                severity = severity,
                factory = factory,
                positioningStrategy = positioningStrategy,
                context = context,
            )
            is CjDiagnosticWithParameters2<*, *> -> CjOffsetsOnlyDiagnosticWithParameters2(
                element = mappedElement,
                a = a,
                b = b,
                severity = severity,
                factory = factory,
                positioningStrategy = positioningStrategy,
                context = context,
            )
            is CjDiagnosticWithParameters3<*, *, *> -> CjOffsetsOnlyDiagnosticWithParameters3(
                element = mappedElement,
                a = a,
                b = b,
                c = c,
                severity = severity,
                factory = factory,
                positioningStrategy = positioningStrategy,
                context = context,
            )
            is CjDiagnosticWithParameters4<*, *, *, *> -> CjOffsetsOnlyDiagnosticWithParameters4(
                element = mappedElement,
                a = a,
                b = b,
                c = c,
                d = d,
                severity = severity,
                factory = factory,
                positioningStrategy = positioningStrategy,
                context = context,
            )
            else -> this
        }
    }

    override fun checkAndCommitReportsOn(
        element: AbstractCjSourceElement,
        context: DiagnosticContext,
        commitEverything: Boolean,
    ) {
        if (pendingDiagnosticsByFilePath.isEmpty()) return
        val pathFromContext = context.containingFilePath
        val pendingIterator = pendingDiagnosticsByFilePath.iterator()
        while (pendingIterator.hasNext()) {
            val (path, pendingList) = pendingIterator.next()
            assert(pathFromContext == null || path == pathFromContext) {
                "Pending diagnostics for file $path are commited on file $pathFromContext"
            }

            val iterator = pendingList.iterator()
            while (iterator.hasNext()) {
                val diagnostic = iterator.next()
                val diagnosticElement = (diagnostic as? CjDiagnosticWithSource)?.element
                when {
                    context.isDiagnosticSuppressed(diagnostic) -> {
                        if (diagnosticElement != null &&
                            (diagnosticElement == element ||
                                    diagnosticElement.startOffset >= element.startOffset && diagnosticElement.endOffset <= element.endOffset)
                        ) {
                            iterator.remove()
                        }
                    }
                    diagnostic.isCfirDceWarning() && !commitEverything -> {
                        // CHIR DCE 类 warning 在官方编译器中位于 sema 成功之后。
                        // 因此这里延迟到文件结束，再根据同文件是否存在 error 统一决定提交或丢弃。
                    }
                    diagnostic.isAccessibilityError() && !commitEverything -> {
                        // 可见性与 override 返回类型诊断可能落在完全相同的成员名范围；
                        // 延迟可见性诊断，使文件级提交时能够按官方诊断优先级统一裁决。
                    }
                    diagnosticElement == element || commitEverything -> {
                        iterator.remove()
                        if (diagnostic.isCfirDceWarning() && hasErrorInFile(path, pendingList)) {
                            continue
                        }
                        if (commitPolicy.isSupersededByMoreSpecific(
                                diagnostic = diagnostic,
                                pending = pendingList.asSequence(),
                                committed = committedDiagnosticsByFilePath[path].orEmpty().asSequence(),
                            )
                        ) {
                            continue
                        }
                        commitDiagnostic(path, diagnostic, context)
                    }
                }
            }
            if (pendingList.isEmpty()) {
                pendingIterator.remove()
            }
        }
    }

    /**
     * 安全网：提交所有剩余的 pending 诊断，无论元素匹配。
     * 正常流程中 [CfirReportCommitterDiagnosticComponent.endOfFile] 会处理，
     * 此方法作为最终兜底。
     */
    fun commitAll(context: DiagnosticContext) {
        val iterator = pendingDiagnosticsByFilePath.iterator()
        while (iterator.hasNext()) {
            val (_, pendingList) = iterator.next()
            for (diagnostic in pendingList) {
                if (!context.isDiagnosticSuppressed(diagnostic)) {
                    if (commitPolicy.isSupersededByMoreSpecific(
                            diagnostic = diagnostic,
                            pending = pendingList.asSequence(),
                            committed = committedDiagnosticsByFilePath[
                                (diagnostic.context as? DiagnosticContext)?.containingFilePath
                            ].orEmpty().asSequence(),
                        )
                    ) {
                        continue
                    }
                    commitDiagnostic(
                        filePath = (diagnostic.context as? DiagnosticContext)?.containingFilePath,
                        diagnostic = diagnostic,
                        context = context,
                    )
                }
            }
            iterator.remove()
        }
    }

    private fun commitDiagnostic(
        filePath: String?,
        diagnostic: CjDiagnostic,
        context: DiagnosticContext,
    ) {
        val committedDiagnostics = filePath?.let {
            committedDiagnosticsByFilePath.getOrPut(it) { mutableListOf() }
        }
        if (committedDiagnostics != null) {
            if (commitPolicy.isDuplicateOfCommitted(diagnostic, committedDiagnostics.asSequence())) return
        }
        // Common/Platform 的 wrapper 可以不同，已发布诊断的 authority 仍是同一个最终 collector。
        // 复用既有官方身份协议，跨轮次保留不同消息或不同完整范围的独立诊断。
        if (commitPolicy.isDuplicateOfCommitted(
                diagnostic,
                delegate.diagnosticsByFilePath[filePath].orEmpty().asSequence(),
            )
        ) {
            return
        }

        delegate.report(diagnostic, context)
        committedDiagnostics?.add(diagnostic)
    }

    private fun hasErrorInFile(filePath: String, pendingList: List<CjDiagnostic>): Boolean =
        committedDiagnosticsByFilePath[filePath]?.any { it.severity.isError } == true ||
            pendingList.any { it.severity.isError }
}

/**
 * 判断诊断是否是 CFIR DCE 产生的 unused warning。
 */
private fun CjDiagnostic.isCfirDceWarning(): Boolean =
    factoryName == "CFIR_UNUSED_VARIABLE" || factoryName == "CFIR_UNUSED_EXPRESSION"
