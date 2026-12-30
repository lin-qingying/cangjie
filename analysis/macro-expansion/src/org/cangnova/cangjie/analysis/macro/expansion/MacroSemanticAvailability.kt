package org.cangnova.cangjie.analysis.macro.expansion

import com.intellij.openapi.application.ApplicationManager
import org.cangnova.cangjie.analysis.api.projectStructure.CaSourceModule
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirResolvableModuleSession
import org.cangnova.cangjie.cfir.resolve.providers.macro.CfirMacroSemanticAvailability
import org.cangnova.cangjie.cfir.resolve.providers.macro.CfirMacroSemanticAvailabilitySnapshot
import org.cangnova.cangjie.cfir.resolve.providers.macro.CfirMacroSemanticDependency
import org.cangnova.cangjie.cfir.resolve.providers.macro.CfirMacroSemanticState
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroConstructionDiagnostic
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroDemandClassification
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroExpansionRegistry
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurface
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurfaceContainerContext
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurfaceDecl
import org.cangnova.cangjie.cfir.resolve.providers.macro.macroSemanticAvailabilityOrNull
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.macro.expansion.MacroExpansionOutcome
import org.cangnova.cangjie.macro.expansion.MacroExpansionRevision
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.source.psiOrNull
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/** 宏构造拥有当前输入的状态，CFIR 消费者不能读到已退役 revision 的完成资格。 */
internal class MacroSemanticAvailability(
    private val session: LLCfirResolvableModuleSession,
    private val module: CaSourceModule,
    private val environment: MacroSemanticExpansionEnvironment,
    revision: MacroExpansionRevision,
) : CfirMacroSemanticAvailability {
    private class Product(
        val revision: MacroExpansionRevision,
        val snapshot: CfirMacroSemanticAvailabilitySnapshot,
    )

    private val sequence = AtomicLong()
    private val product =
        AtomicReference(Product(revision, CfirMacroSemanticAvailabilitySnapshot(0L, CfirMacroSemanticState.PENDING, emptyList())))

    // 查找是热路径，只读已提交产品。输入检查属于构造/发布协议，不能每次查找重新扫描 artifact 指纹。
    override fun current(): CfirMacroSemanticAvailabilitySnapshot = product.get().snapshot

    fun pending(
        revision: MacroExpansionRevision,
        invalidateAnalysis: Boolean = true,
    ): Boolean = update(revision, CfirMacroSemanticState.PENDING, emptyList(), invalidateAnalysis)

    /** 实际分类确认的声明替换才影响名称空间；内建普通注解不制造宏依赖域。 */
    fun classified(
        revision: MacroExpansionRevision,
        classification: MacroDemandClassification,
    ): Boolean {
        val dependencies =
            classification.preArtifactSnapshot.decisions
                .filter { decision ->
                    decision.builtinNonMacroResult == null &&
                        (decision.surface is MacroSurfaceDecl || decision.surface.replaceHandle.annotationCarrier != null) &&
                        (
                            decision.sourcePackageDemands.isNotEmpty() || decision.externalPackageDemands.isNotEmpty() ||
                                decision.builtinMacroResult != null
                        )
                }.map { decision -> dependency(decision.surface, CfirMacroSemanticState.PENDING, "Macro expansion is pending") }
        return update(revision, CfirMacroSemanticState.PENDING, dependencies)
    }

    /** 发布的 degraded 产品仍逐 surface 保留缺产物/失败，不把部分展开冒充完整语义。 */
    fun completed(
        revision: MacroExpansionRevision,
        outcome: MacroExpansionOutcome,
        registry: MacroExpansionRegistry?,
        invalidateAnalysis: Boolean = true,
    ): Boolean {
        if (outcome == MacroExpansionOutcome.CANCELLED || outcome == MacroExpansionOutcome.INPUT_CHANGED) {
            return false
        }
        // 宏库可以报告用户错误并仍返回完整输出。只有 construction/executor 失败影响展开资格。
        val errors =
            registry?.diagnostics.orEmpty().filter {
                it.severity == MacroConstructionDiagnostic.Severity.ERROR &&
                    it.diagnosticOrigin != MacroConstructionDiagnostic.Origin.DIAG_REPORT
            }
        val dependencies =
            errors
                .mapNotNull { diagnostic ->
                    val surface = diagnostic.originSurfaceId?.let { registry?.originSurfaceById?.get(it) } ?: return@mapNotNull null
                    val state =
                        if (diagnostic.kind ==
                            MacroConstructionDiagnostic.Kind.MACRO_ARTIFACT_UNAVAILABLE
                        ) {
                            CfirMacroSemanticState.NEEDS_BUILD
                        } else {
                            CfirMacroSemanticState.FAILED
                        }
                    dependency(surface, state, diagnostic.message)
                }.toMutableList()
        registry?.parsingFailures.orEmpty().forEach { failure ->
            registry?.originSurface(failure.originNode.surface.surfaceId)?.let { surface ->
                dependencies += dependency(surface, CfirMacroSemanticState.FAILED, "Macro output contains syntax errors")
            }
        }
        if (outcome == MacroExpansionOutcome.FAILED && dependencies.isEmpty()) {
            dependencies +=
                product.get().snapshot.dependencies.map {
                    it.copy(state = CfirMacroSemanticState.FAILED, reason = "Macro semantic construction failed")
                }
        }
        val state =
            when {
                errors.any { it.kind == MacroConstructionDiagnostic.Kind.MACRO_ARTIFACT_UNAVAILABLE } -> {
                    CfirMacroSemanticState.NEEDS_BUILD
                }

                errors.isNotEmpty() || registry?.parsingFailures?.isNotEmpty() == true || outcome == MacroExpansionOutcome.FAILED -> {
                    CfirMacroSemanticState.FAILED
                }

                outcome == MacroExpansionOutcome.NO_MACRO_SURFACE -> {
                    CfirMacroSemanticState.NOT_REQUIRED
                }

                else -> {
                    CfirMacroSemanticState.READY
                }
            }
        return update(revision, state, dependencies.distinct(), invalidateAnalysis)
    }

    private fun dependency(
        surface: MacroSurface,
        state: CfirMacroSemanticState,
        reason: String,
    ): CfirMacroSemanticDependency =
        CfirMacroSemanticDependency(
            state,
            surface.scopeContext.packageFqName,
            surface.replaceHandle.ownerSnapshot.containerSymbols
                .filterIsInstance<CfirClassLikeSymbol<*>>()
                .lastOrNull()
                ?.classId,
            surface.sourceRange?.source,
            surface.qualifiedName?.asString().orEmpty(),
            reason,
            affectsNamespace =
                (surface is MacroSurfaceDecl || surface.replaceHandle.annotationCarrier != null) &&
                    !surface.replaceHandle.ownerSnapshot.inLocalContext &&
                    surface.replaceHandle.ownerSnapshot.containerSymbols
                        .none { it is CfirCallableSymbol<*> } &&
                    surface.containerContext.outerDeclarationKind != MacroSurfaceContainerContext.OuterDeclarationKind.EXTEND_BODY,
            organizationName =
                (
                    surface.sourceRange
                        ?.source
                        ?.psiOrNull
                        ?.containingFile as? CjFile
                )?.packageDirective?.organizationName,
        )

    private fun update(
        revision: MacroExpansionRevision,
        state: CfirMacroSemanticState,
        dependencies: List<CfirMacroSemanticDependency>,
        invalidateAnalysis: Boolean = true,
    ): Boolean {
        check(ApplicationManager.getApplication().isWriteAccessAllowed) { "Macro availability requires the semantic publication barrier" }
        if (!session.isValid || session.project.isDisposed || environment.revision(module) != revision) return false
        val previous = product.get()
        if (previous.revision == revision && previous.snapshot.state == state &&
            previous.snapshot.dependencies == dependencies
        ) {
            return false
        }
        product.set(Product(revision, CfirMacroSemanticAvailabilitySnapshot(sequence.incrementAndGet(), state, dependencies)))
        // 初始 Pending(empty) -> NotRequired 只结束完成资格，没有名称/正文产品变化。
        // 清空这种模块的 raw IR 会让正常编辑和无宏终态互相触发重复解析。
        if (invalidateAnalysis && previous.snapshot.dependencies != dependencies) session.invalidateMacroSemanticAnalysis()
        return true
    }
}

/** 入口只登记请求拥有的状态；构造与诊断都消费同一个组件，不建立另一套模块任务。 */
internal fun LLCfirResolvableModuleSession.ensureMacroSemanticAvailability(
    module: CaSourceModule,
    environment: MacroSemanticExpansionEnvironment,
    revision: MacroExpansionRevision,
): MacroSemanticAvailability =
    synchronized(this) {
        (macroSemanticAvailabilityOrNull as? MacroSemanticAvailability)
            ?: MacroSemanticAvailability(this, module, environment, revision).also {
                register(CfirMacroSemanticAvailability::class, it)
            }
    }
