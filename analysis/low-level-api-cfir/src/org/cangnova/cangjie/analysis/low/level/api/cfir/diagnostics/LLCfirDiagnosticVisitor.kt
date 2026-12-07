@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

/*
 * Copyright 2010-2024 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics

import com.intellij.openapi.diagnostic.thisLogger
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CangJieProjectStructureProvider
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getResolutionFacade
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.resolveToCfirSymbolOrUnresolved
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbols.valueOrNull
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.checkCanceled
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.forEachDeclaration
import org.cangnova.cangjie.analysis.utils.printer.parentsOfType
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContextForProvider
import org.cangnova.cangjie.cfir.analysis.collectors.CheckerRunningDiagnosticCollectorVisitor
import org.cangnova.cangjie.cfir.analysis.collectors.DiagnosticCollectorComponents
import org.cangnova.cangjie.cfir.declarations.*
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.psi.CjCodeFragment
import org.cangnova.cangjie.psi.CjDeclaration
import org.cangnova.cangjie.utils.exceptions.shouldIjPlatformExceptionBeRethrown

/**
 * low-level CFIR diagnostics 收集使用的 checker-running visitor。
 */
internal open class LLCfirDiagnosticVisitor(
    context: CheckerContextForProvider,
    components: DiagnosticCollectorComponents,
) : CheckerRunningDiagnosticCollectorVisitor(context, components) {
    /**
     * 可选的元素访问前 diagnostics 收集钩子。
     */
    private val beforeElementDiagnosticCollectionHandler = context.session.beforeElementDiagnosticCollectionHandler

    /**
     * 进入嵌套声明前通知 handler，然后执行默认嵌套遍历。
     */
    override fun visitNestedElements(element: CfirElement) {
        if (element is CfirDeclaration) {
            beforeElementDiagnosticCollectionHandler?.beforeGoingNestedDeclaration(element, context, components.phase)
        }

        super.visitNestedElements(element)
    }

    /**
     * 对当前 CFIR 元素运行所有 diagnostics 组件并提交嵌套声明上的 pending diagnostics。
     */
    override fun checkElement(element: CfirElement) {
        beforeElementDiagnosticCollectionHandler?.beforeCollectingForElement(element, components.phase)
        forEachTimedCheckerComponent { diagnosticVisitor ->
            checkCanceled()
            suppressAndLogExceptions {
                element.accept(diagnosticVisitor, context)
            }
        }

        checkCanceled()
        suppressAndLogExceptions {
            element.accept(components.reportCommitter, context)
        }

        suppressAndLogExceptions {
            commitPendingDiagnosticsOnNestedDeclarations(element)
        }
    }

    /**
     * 对 code fragment 补充其上下文声明链，保证 checker context 与宿主声明一致。
     */
    override fun visitCodeFragment(
        codeFragment: CfirCodeFragment,
        data: Nothing?,
    ) {
        val cjCodeFragment = codeFragment.psi as CjCodeFragment

        val contextElement = cjCodeFragment.context
        if (contextElement != null) {
            fun process(containingSymbols: List<CfirDeclaration>) {
                if (containingSymbols.isEmpty()) {
                    super.visitCodeFragment(codeFragment, data)
                } else {
                    withDeclaration(containingSymbols.first()) {
                        process(containingSymbols.subList(1, containingSymbols.size))
                    }
                }
            }

            val project = contextElement.project
            val module = CangJieProjectStructureProvider.getModule(project, contextElement, useSiteModule = null)
            val resolutionFacade = module.getResolutionFacade(project)

            // Register containing declarations of a context element.
            // 符号不可恢复的祖先声明跳过：诊断要能为其余祖先继续收集，
            // 不能因为一个库符号缺失让整份文件的诊断变成空。
            contextElement
                .parentsOfType<CjDeclaration>()
                .toList()
                .asReversed()
                .mapNotNull { declaration: CjDeclaration ->
                    declaration.resolveToCfirSymbolOrUnresolved(resolutionFacade).valueOrNull?.cfir
                }.run(::process)

            return
        }

        super.visitCodeFragment(codeFragment, data)
    }

    /**
     * File and class checkers may report diagnostics on top-level declarations and class members, such as conflicting overload errors.
     * Because we are collecting diagnostics for each structure element separately, this visitor will not visit these nested declarations by
     * default, as the file/class and its nested declarations are different structure elements. Instead, all diagnostics produced during the
     * visitor run will be committed at the end (see [FileStructureElementDiagnosticsCollector.collectForStructureElement]).
     *
     * Skipping nested declarations circumvents error suppression with `@Suppress` on top-level declarations and class members. This is
     * because suppression usually works as such: When a diagnostic is first reported on an element `E`, it is "pending". Once element `E`
     * is visited by the diagnostic visitor, it commits all pending diagnostics for `E`, including those reported by a file/class checker.
     * Diagnostics which are suppressed in the current context are instead removed. Without committing pending diagnostics on each element
     * `E`, suppression cannot take effect.
     *
     * [commitPendingDiagnosticsOnNestedDeclarations] commits pending diagnostics for directly nested elements, allowing the report
     * committer to take suppression into account.
     *
     * It suffices to commit pending diagnostics for directly nested declarations, because checkers can only report diagnostics on directly
     * accessible children. For example, a file checker can report a diagnostic on a top-level class, but not its member function.
     */
    private fun commitPendingDiagnosticsOnNestedDeclarations(element: CfirElement) {
        val declarationContainer: CfirDeclaration =
            when (element) {
                // 仓颉的 class/struct/interface/enum 对应 Kotlin 的同一 regular-class 容器协议。
                is CfirFile, is CfirClassDeclaration, is CfirExtend -> element

                else -> return
            }

        declarationContainer.forEachDeclaration { declaration ->
            withAnnotationContainer(declaration) {
                declaration.accept(components.reportCommitter, context)
            }
        }
    }

    companion object {
        /**
         * We don't want to throw exceptions right away to not interrupt other checkers there possible.
         * It is better to report as much as possible and not crash the entire visitor.
         *
         * By default, a logger throws exceptions, but it is up to the user code to provide
         * an alternative handler.
         *
         * For instance, the IntelliJ plugin reports such exceptions and doesn't interrupt the execution flow.
         *
         * 偏差说明：默认测试 logger 的 `error` 会抛出 AssertionError，从而让一个元素的失败
         * 终止整份文件的诊断收集。这里以 warn 记录完整异常并继续，保证诊断隔离粒度是
         * “单个 checker / structure element”，而不是整个文件。被隔离的异常同时写入
         * [DiagnosticCollectionFailures]，测试与真实项目报告必须显式断言其数量为 0，
         * 因此异常不会被静默忽略。
         */
        inline fun <T> suppressAndLogExceptions(block: () -> T): T? =
            try {
                block()
            } catch (e: Throwable) {
                if (shouldIjPlatformExceptionBeRethrown(e)) {
                    throw e
                }

                DiagnosticCollectionFailures.record(e)
                thisLogger().warn("The diagnostic collector has been interrupted by an exception. The result may be incomplete", e)
                null
            }
    }
}
