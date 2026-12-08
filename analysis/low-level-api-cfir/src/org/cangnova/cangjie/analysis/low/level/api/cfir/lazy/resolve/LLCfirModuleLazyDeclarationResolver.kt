

package org.cangnova.cangjie.analysis.low.level.api.cfir.lazy.resolve

import org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirModuleResolveComponents
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.targets.LLCfirResolveTarget
import org.cangnova.cangjie.analysis.low.level.api.cfir.element.builder.getNonLocalContainingOrThisDeclaration
import org.cangnova.cangjie.analysis.low.level.api.cfir.projectStructure.llCfirModuleData
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.llCfirSession
import org.cangnova.cangjie.analysis.low.level.api.cfir.transformers.LLCfirLazyResolverRunner
import org.cangnova.cangjie.analysis.low.level.api.cfir.transformers.PartialBodyAnalysisSuspendedException
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.LLFlightRecorder
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.checkAnalysisReadiness
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.checkCanceled
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.checkPhase
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.getContainingFile
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.CfirElementWithResolveState
import org.cangnova.cangjie.cfir.declarations.*
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.cfir.resolve.transformers.CfirImportResolveTransformer
import org.cangnova.cangjie.cfir.resolve.transformers.CfirResolvePhaseWork
import org.cangnova.cangjie.cfir.resolve.transformers.measurePhase
import org.cangnova.cangjie.cfir.session.diagnosticReporter
import org.cangnova.cangjie.cfir.session.importBindingStore
import org.cangnova.cangjie.cfir.session.resolvePhaseTimingObserverOrNull
import org.cangnova.cangjie.cfir.visitors.transformSingle
import org.cangnova.cangjie.parsing.compilationParsingResultOrNull
import org.cangnova.cangjie.utils.exceptions.rethrowExceptionWithDetails
import org.cangnova.cangjie.utils.exceptions.withCfirEntry

/**
 * This is the entry point for lazy resolution.
 *
 * The class is responsible to [collect][LLCfirResolveDesignationCollector] required [LLCfirResolveTarget]
 * and resolve it for the requested phase.
 *
 * @see org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
 * @see LLCfirLazyResolverRunner
 */
internal class LLCfirModuleLazyDeclarationResolver(
    val moduleComponents: LLCfirModuleResolveComponents,
) {
    /**
     * Lazily resolves the [target] to a given [toPhase].
     *
     * Might resolve additional required declarations.
     *
     * Resolution is performed under the lock specific to each declaration that is going to be resolved.
     */
    fun lazyResolve(
        target: CfirElementWithResolveState,
        toPhase: CfirResolvePhase,
    ) {
        // helper 是参数 metadata 的拥有声明；通过原 owner 的锁和正常重建入口解析。
        (target as? CfirNamedFunction)?.defaultParameterHelperInfo?.let { info ->
            lazyResolve(info.owner, toPhase)
            check(target.resolvePhase >= toPhase) { "Owner resolution did not complete its default helper lifecycle" }
            return
        }

        if (target is CfirPatternBindingVariable && !target.isLocal &&
            toPhase.publishesCjmpPatternBindings(target.moduleData.session)
        ) {
            val owner =
                checkNotNull(target.patternTreeOwner as? CfirPatternVariable) {
                    "CJMP matching requires the original declaration pattern owner."
                }
            lazyResolve(owner, toPhase)
            target.checkPhase(toPhase)
            return
        }

        // Kotlin designation 的参数/访问器 owner 规则必须早于 readiness 短路。
        // 不提升请求阶段；TYPES 只解析签名，IMPLICIT_TYPES 仍遵守真实声明的推断协议。
        val owner = LLCfirResolveDesignationCollector.getResolveOwner(target) ?: return
        if (owner !== target) {
            // 与 Kotlin 相同，阶段校验归实际 designation 的 resolver runner。
            // 正文私有副本可能没有 LL designation；其签名仍由 callable 的 resolved type-ref 校验。
            lazyResolve(owner, toPhase)
            return
        }
        if (
            checkAnalysisReadiness(target, containingDeclarations = null, toPhase) &&
            target.hasImportBindingsForContainingFile()
        ) {
            return
        }

        val expressionHost: CfirElement? =
            when {
                target is CfirPatternBindingVariable && target.isLocal -> {
                    checkNotNull(target.patternTreeOwner as? CfirElement) { "Local pattern binding has no host" }
                }

                target is org.cangnova.cangjie.cfir.declarations.CfirResourceVariable -> {
                    target
                }

                else -> {
                    null
                }
            }
        if (expressionHost != null && toPhase >= CfirResolvePhase.IMPLICIT_TYPES) {
            // 外部 leaf 查询才提升宿主；正文内部的返回类型计算继续当前推断，不重入正文。
            val host = expressionHost
            val snapshot = moduleComponents.macroSemanticSnapshotStore.snapshot
            if (snapshot != null) {
                // 快照的宏树与 raw 缓存是不同解析单元，必须在当前语义文件中推进原 target。
                val semanticFile = checkNotNull(snapshot.containerFile(target as CfirDeclaration))
                lazyResolveRecursively(semanticFile, CfirResolvePhase.BODY_RESOLVE)
            } else {
                val rawPsi = checkNotNull(host.psi)
                val rawFile = checkNotNull(rawPsi.containingFile as? org.cangnova.cangjie.psi.CjFile)
                val originPsi = rawFile.compilationParsingResultOrNull()?.originalElementOrNull(rawPsi) ?: rawPsi
                val sourceFile = checkNotNull(originPsi.containingFile as? org.cangnova.cangjie.psi.CjFile)
                val cfirFile = moduleComponents.cfirFileBuilder.buildRawCfirFileWithCaching(sourceFile)
                val container =
                    if (sourceFile is org.cangnova.cangjie.psi.CjCodeFragment) {
                        cfirFile.declarations.filterIsInstance<CfirCodeFragment>().single()
                    } else {
                        val containerPsi = checkNotNull(originPsi.getNonLocalContainingOrThisDeclaration())
                        checkNotNull(
                            org.cangnova.cangjie.analysis.low.level.api.cfir.util.CfirElementFinder
                                .findDeclaration(cfirFile, containerPsi),
                        )
                    }
                lazyResolve(container, CfirResolvePhase.BODY_RESOLVE)
            }
            org.cangnova.cangjie.analysis.low.level.api.cfir.util.checkReturnTypeRefIsResolved(
                target as org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration,
            )
            target.checkPhase(toPhase)
            return
        }

        lazyResolve(target, toPhase, LLCfirResolveDesignationCollector::getDesignationToResolve)
    }

    /**
     * Lazily resolves the [target] with all callable members to a given [toPhase].
     *
     * Might resolve additional required declarations.
     *
     * Resolution is performed under the lock specific to each declaration that is going to be resolved.
     */
    fun lazyResolveWithCallableMembers(
        target: CfirClassDeclaration,
        toPhase: CfirResolvePhase,
    ) {
        if (
            target.resolvePhase >= toPhase &&
            target.declarations.all { it !is CfirCallableDeclaration || it.resolvePhase >= toPhase } &&
            target.hasImportBindingsForContainingFile()
        ) {
            LLFlightRecorder.readyPhase(target, toPhase)
            return
        }

        lazyResolve(target, toPhase, LLCfirResolveDesignationCollector::getDesignationToResolveWithCallableMembers)
    }

    /**
     * Lazily resolves the [target] with nested declarations to a given [toPhase] recursively.
     *
     * Might resolve additional required declarations.
     *
     * Resolution is performed under the lock specific to each declaration that is going to be resolved.
     */
    fun lazyResolveRecursively(
        target: CfirElementWithResolveState,
        toPhase: CfirResolvePhase,
    ) {
        lazyResolve(target, toPhase, LLCfirResolveDesignationCollector::getDesignationToResolveRecursively)
    }

    /**
     * lazy resolve 的公共执行骨架。
     *
     * 先保证目标所在文件至少完成 import resolve，再通过 [resolveTarget] 收集真正需要推进的 designation；
     * 所有异常都会附带目标元素、起止阶段和模块会话信息后重新抛出。
     */
    private inline fun <T : CfirElementWithResolveState> lazyResolve(
        targetElement: T,
        toPhase: CfirResolvePhase,
        resolveTarget: (T) -> LLCfirResolveTarget?,
    ) {
        val fromPhase = targetElement.resolvePhase
        try {
            resolveContainingFileToImports(targetElement)
            if (toPhase == CfirResolvePhase.IMPORTS) return

            val target = resolveTarget(targetElement) ?: return
            // IGNORE_SELF dangling designation 会把文件路径映射到上下文模块的原始 CFIR 文件；
            // 该文件的 IMPORTS 事实由其 owner session 持有，后续 consumer 从文件 owner 读取。
            target.cfirFile?.let(::resolveDesignationFileToImports)
            lazyResolveTargets(target, toPhase)
        } catch (e: Exception) {
            handleExceptionFromResolve(e, targetElement, fromPhase, toPhase)
        }
    }

    /**
     * Lazily resolves all the declarations which are specified for resolve by [target]
     *
     * Might resolve additional required declarations.
     *
     * Resolution is performed under the lock specific to each declaration which is going to be resolved.
     */
    fun lazyResolveTarget(
        target: LLCfirResolveTarget,
        toPhase: CfirResolvePhase,
    ) {
        try {
            target.cfirFile?.let(::resolveDesignationFileToImports)
            if (toPhase == CfirResolvePhase.IMPORTS) return

            lazyResolveTargets(target, toPhase)
        } catch (_: PartialBodyAnalysisSuspendedException) {
            // Do nothing, partial body resolve is complete
        } catch (e: Exception) {
            handleExceptionFromResolve(e, target, toPhase)
        }
    }

    /**
     * 确保 [target] 所在文件已经推进到 [CfirResolvePhase.IMPORTS]。
     *
     * 对没有包含文件的 synthetic 或特殊 CFIR 元素直接返回。
     */
    private fun resolveContainingFileToImports(target: CfirElementWithResolveState) {
        val containingCfirFile = target.getContainingFile() ?: return
        if (
            checkAnalysisReadiness(target, containingDeclarations = null, CfirResolvePhase.IMPORTS) &&
            containingCfirFile.moduleData.session.importBindingStore
                .getBindings(containingCfirFile) != null
        ) {
            return
        }
        resolveFileToImportsWithLock(containingCfirFile)
    }

    /** Phase readiness is declaration-local, while import bindings are stored per CFIR file object and session. */
    private fun CfirElementWithResolveState.hasImportBindingsForContainingFile(): Boolean {
        val file = (this as? CfirFile) ?: getContainingFile() ?: return true
        return file.moduleData.session.importBindingStore
            .getBindings(file) != null
    }

    /**
     * 在文件 owner session 中推进 [cfirFile] 的 IMPORTS phase。
     */
    private fun resolveFileToImportsWithLock(cfirFile: CfirFile) {
        val lockProvider = moduleComponents.globalResolveComponents.lockProvider
        val session = cfirFile.moduleData.session
        lockProvider.withGlobalLock {
            val transformer = CfirImportResolveTransformer(session, session.diagnosticReporter)
            if (cfirFile.resolvePhase < CfirResolvePhase.IMPORTS) {
                lockProvider.withWriteLock(cfirFile, CfirResolvePhase.IMPORTS) {
                    // 按需解析没有阶段循环，IMPORTS 在这里单独推进并计时；
                    // 被推进的是文件本身，而 CfirFile 也是 CfirDeclaration，故记 1 个声明。
                    val work = CfirResolvePhaseWork(files = 0, declarations = 1)
                    session.resolvePhaseTimingObserverOrNull.measurePhase(CfirResolvePhase.IMPORTS, work) {
                        cfirFile.transformSingle(transformer, null)
                    }
                }
            }
            // withWriteLock 对已达到 IMPORTS 的文件会跳过 action；owner session 仍需补录自己的 binding。
            if (cfirFile.resolvePhase >= CfirResolvePhase.IMPORTS) transformer.recordImportBindingsForFile(cfirFile)
        }
    }

    /**
     * 在全局锁和文件写锁下解析 [cfirFile] 的 imports。
     *
     * import resolve 是同文件后续声明 resolve 的前置条件，必须通过 lock provider 串行化。
     */
    private fun resolveDesignationFileToImports(cfirFile: CfirFile) {
        resolveFileToImportsWithLock(cfirFile)
    }

    /**
     * 将 [target] 中的所有目标声明逐阶段推进到 [toPhase]。
     *
     * 起始阶段取所有目标声明当前阶段的最小值，保证同一个 designation 中阶段较低的声明不会被跳过。
     */
    private fun lazyResolveTargets(
        target: LLCfirResolveTarget,
        toPhase: CfirResolvePhase,
    ) {
        var currentPhase = getMinResolvePhase(target).coerceAtLeast(CfirResolvePhase.IMPORTS)
        if (checkAnalysisReadiness(target.target, target.path, toPhase, currentPhase)) return

        val helper = LLCfirResolutionActivityTracker.getInstance()
        val timingObserver = moduleComponents.session.resolvePhaseTimingObserverOrNull
        // 按需解析推进的是单个 designation，负载以其中被解析的声明数衡量。
        val work = CfirResolvePhaseWork(files = 0, declarations = target.declarationCount())
        try {
            helper.beforeLazyResolve()

            while (currentPhase < toPhase) {
                val phase = currentPhase.next
                currentPhase = phase
                checkCanceled()

                timingObserver.measurePhase(phase, work) {
                    LLCfirLazyResolverRunner.runLazyResolverByPhase(
                        phase = phase,
                        target = target,
                    )
                }
            }
        } finally {
            helper.afterLazyResolve()
        }
    }

    /**
     * 返回 [designation] 中所有待解析声明的最低解析阶段。
     */
    private fun getMinResolvePhase(designation: LLCfirResolveTarget): CfirResolvePhase {
        var min = CfirResolvePhase.BODY_RESOLVE
        designation.forEachTarget { target ->
            min = minOf(min, target.resolvePhase)
        }

        return min
    }
}

/**
 * 为单个 CFIR 元素 lazy resolve 失败补充模块、会话、阶段和声明附件后重新抛出。
 */
private fun handleExceptionFromResolve(
    exception: Exception,
    cfirDeclarationToResolve: CfirElementWithResolveState,
    fromPhase: CfirResolvePhase,
    toPhase: CfirResolvePhase,
): Nothing {
    val session = cfirDeclarationToResolve.llCfirSession
    val moduleData = cfirDeclarationToResolve.llCfirModuleData
    val module = moduleData.caModule

    rethrowExceptionWithDetails(
        buildString {
            appendLine("Error while resolving ${cfirDeclarationToResolve::class.java.name} ")
            appendLine("from $fromPhase to $toPhase")
            appendLine("current declaration phase ${cfirDeclarationToResolve.resolvePhase}")
            appendLine("origin: ${(cfirDeclarationToResolve as? CfirDeclaration)?.origin}")
            appendLine("session: ${session::class}")
            appendLine("module data: ${moduleData::class}")
            appendLine("CaModule: ${module::class}")
        },
        exception = exception,
    ) {
        withEntry("CaModule", module) { it.moduleDescription }
        withEntry("session", session) { it.toString() }
        withEntry("moduleData", cfirDeclarationToResolve.moduleData) { it.toString() }
        withCfirEntry("cfirDeclarationToResolve", cfirDeclarationToResolve)
    }
}

/**
 * 为 designation 级 lazy resolve 失败补充模块、会话和 designation 附件后重新抛出。
 */
private fun handleExceptionFromResolve(
    exception: Exception,
    designation: LLCfirResolveTarget,
    toPhase: CfirResolvePhase,
): Nothing {
    val session = designation.target.llCfirSession
    val moduleData = session.llCfirModuleData
    val module = moduleData.caModule

    rethrowExceptionWithDetails(
        buildString {
            appendLine("Error while resolving ${designation::class.java.name} ")
            appendLine("to $toPhase")
            appendLine("module data: ${moduleData::class}")
            appendLine("CaModule: ${module::class}")
        },
        exception = exception,
    ) {
        withEntry("CaModule", module) { it.moduleDescription }
        withEntry("session", session) { it.toString() }
        withEntry("moduleData", moduleData) { it.toString() }
        withEntry("cfirDesignationToResolve", designation) { it.toString() }
    }
}
