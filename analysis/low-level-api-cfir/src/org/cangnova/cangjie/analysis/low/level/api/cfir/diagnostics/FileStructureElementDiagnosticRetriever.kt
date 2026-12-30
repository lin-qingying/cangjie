

package org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics

import com.intellij.openapi.progress.ProgressManager
import org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirModuleResolveComponents
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.DiagnosticCheckerFilter
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.cfir.PersistenceContextCollector
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.cfir.PersistentCheckerContextFactory
import org.cangnova.cangjie.analysis.low.level.api.cfir.file.structure.declarationsToIgnore
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.forEachDeclaration
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContextForProvider
import org.cangnova.cangjie.cfir.analysis.collectors.DiagnosticCollectorComponents
import org.cangnova.cangjie.cfir.correspondingField
import org.cangnova.cangjie.cfir.declarations.*
import org.cangnova.cangjie.cfir.declarations.impl.CfirPrimaryConstructor
import org.cangnova.cangjie.cfir.resolve.SessionHolderImpl
import org.cangnova.cangjie.cfir.resolve.providers.cfirProvider
import org.cangnova.cangjie.cfir.resolve.providers.macro.macroSemanticAvailabilityOrNull
import org.cangnova.cangjie.cfir.resolve.providers.requiresPackageImportUsageCheck
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
import org.cangnova.cangjie.source.CjFakeSourceElementKind
import org.cangnova.cangjie.util.withSourceCodeAnalysisExceptionUnwrapping

/**
 * Collects [FileStructureElementDiagnosticList] for specific [declaration].
 *
 * @see FileStructureElementDiagnostics
 * @see org.cangnova.cangjie.analysis.low.level.api.cfir.file.structure.FileStructureElement
 */
internal sealed class FileStructureElementDiagnosticRetriever(
    /**
     * 当前 structure element 对应的 CFIR 声明。
     */
    val declaration: CfirDeclaration,
    /**
     * 声明所在的 CFIR 文件。
     */
    private val file: CfirFile,
    /**
     * 当前模块的 low-level 解析组件。
     */
    val moduleComponents: LLCfirModuleResolveComponents,
) {
    /** 当前依赖 token 是结果完成资格，Pending/NeedsBuild 不得成为永久 lazy 诊断。 */
    fun macroDiagnosticToken(): Pair<Long, Boolean>? =
        moduleComponents.session.macroSemanticAvailabilityOrNull
            ?.current()
            ?.let { it.token to it.isComplete }

    /**
     * 强制必要的 body resolve，恢复 checker context，并收集当前 structure element 的 diagnostics。
     */
    fun retrieve(
        filter: DiagnosticCheckerFilter,
        checkerComponents: LLCfirModuleResolveComponents = moduleComponents,
        mppCheckerKind: MppCheckerKind? = null,
    ): FileStructureElementDiagnosticList {
        forceBodyResolve(filter)

        val sessionHolder = SessionHolderImpl(checkerComponents.session, checkerComponents.scopeSessionProvider.getScopeSession())
        val context =
            if (declaration is CfirFile) {
                PersistentCheckerContextFactory.createEmptyPersistenceCheckerContext(sessionHolder)
            } else {
                PersistenceContextCollector.collectContext(sessionHolder, file, declaration)
            }

        return withSourceCodeAnalysisExceptionUnwrapping {
            collectForStructureElement(
                declaration,
                checkerComponents,
                filter,
                mppCheckerKind,
                createVisitor = { components -> createVisitor(context, components) },
                diagnosticsStatistics = moduleComponents.globalResolveComponents.diagnosticsStatistics,
            )
        }
    }

    /**
     * 基于持久 checker context 和 diagnostics 组件创建具体 visitor。
     */
    abstract fun createVisitor(
        context: CheckerContextForProvider,
        components: DiagnosticCollectorComponents,
    ): LLCfirDiagnosticVisitor

    /**
     * 仅对当前 structure element 自身拥有的声明执行 `BODY_RESOLVE`（对齐 Kotlin
     * `FileStructureElementDiagnosticRetriever.forceBodyResolve`）：
     *
     * 容器（`CfirFile` / `CfirClassDeclaration` / `CfirExtend`）中的独立子声明各自拥有自己的
     * `FileStructureElement`，不应在查询容器级诊断（如 `RootStructureElement` 或单成员编辑后的
     * 局部检查）时提前强制解析整文件/整类的所有成员体，否则局部诊断和可见区域优先高亮会被退化为全文件解析。
     * 只有没有独立结构元素的合成成员或归当前容器托管的声明（不在 `ignoredDeclarations()` 中）
     * 才需要在此一并完成 `BODY_RESOLVE`。
     *
     * 仓颉的文件级扩展检查需要完整使用图；这项要求来自官方 `PostTypeCheck`，并非 Kotlin
     * retriever 的递归解析行为。默认导入使用检查与显式 `runExtraCheckers` 的文件检查
     * （如 `CfirUnusedImportChecker`、`CfirDceUnusedDeclarationChecker`）必须遍历整文件全部
     * 声明体才能得到完整引用图，因此在此处递归确保整文件所有子声明（含 class/extend 成员体）
     * 已完成 `BODY_RESOLVE`。
     */
    protected open fun ignoredDeclarationsForBodyResolve(): Set<CfirDeclaration> = emptySet()

    private fun forceBodyResolve(filter: DiagnosticCheckerFilter) {
        ProgressManager.checkCanceled()

        declaration.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE)

        val declarationContainer =
            when (declaration) {
                is CfirFile, is CfirClassDeclaration, is CfirExtend -> declaration
                else -> return
            }

        if (declaration is CfirFile &&
            (filter.runExtraCheckers || (filter.runDefaultCheckers && declaration.imports.isNotEmpty()))
        ) {
            forceFullTreeBodyResolve(declaration)
            // internal import 在 noSubPackage 模式下按整个包统计使用，其他文件正文也必须完整。
            if (declaration.requiresPackageImportUsageCheck(moduleComponents.session)) {
                for (packageFile in moduleComponents.session.cfirProvider.getCfirFilesByPackage(
                    declaration.packageDirective.packageFqName,
                )) {
                    if (packageFile === declaration) continue
                    ProgressManager.checkCanceled()
                    packageFile.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE)
                    forceFullTreeBodyResolve(packageFile)
                }
            }
            return
        }

        val ignored = ignoredDeclarationsForBodyResolve()
        declarationContainer.forEachDeclaration { member ->
            if (member !in ignored) {
                ProgressManager.checkCanceled()
                member.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE)
            }
        }
    }

    private fun forceFullTreeBodyResolve(container: CfirDeclaration) {
        container.forEachDeclaration { member ->
            ProgressManager.checkCanceled()
            member.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE)
            if (member is CfirClassDeclaration || member is CfirExtend) {
                forceFullTreeBodyResolve(member)
            }
        }
    }
}

/**
 * The visitor is supposed to check the container itself and all declarations that belong to its structure element.
 *
 * @see org.cangnova.cangjie.analysis.low.level.api.cfir.file.structure.CfirElementContainerRecorder
 */
private abstract class LLCfirContainerDiagnosticVisitor(
    /**
     * 当前容器 diagnostics 收集时不应递归访问的声明集合。
     */
    private val declarationsToIgnore: Set<CfirDeclaration>,
    context: CheckerContextForProvider,
    components: DiagnosticCollectorComponents,
) : LLCfirDiagnosticVisitor(context, components) {
    /**
     * 跳过属于其它结构元素的嵌套声明。
     */
    override fun shouldVisitDeclaration(declaration: CfirDeclaration): Boolean = declaration !in declarationsToIgnore
}

/**
 * class-like declaration 对应的 structure element diagnostics retriever。
 */
internal class ClassDiagnosticRetriever(
    declaration: CfirClassDeclaration,
    file: CfirFile,
    moduleComponents: LLCfirModuleResolveComponents,
) : FileStructureElementDiagnosticRetriever(declaration, file, moduleComponents) {
    override fun ignoredDeclarationsForBodyResolve(): Set<CfirDeclaration> =
        (declaration as CfirClassDeclaration).declarationsToIgnore(moduleComponents.macroSemanticSnapshotStore.snapshot)

    /**
     * 创建忽略子结构元素声明的 class diagnostics visitor。
     */
    override fun createVisitor(
        context: CheckerContextForProvider,
        components: DiagnosticCollectorComponents,
    ): LLCfirDiagnosticVisitor {
        val regularClass = declaration as CfirClassDeclaration
        return Visitor(
            regularClass.declarationsToIgnore(moduleComponents.macroSemanticSnapshotStore.snapshot),
            context,
            components,
        )
    }

    /**
     * class-like 容器 diagnostics visitor。
     */
    private class Visitor(
        declarationsToIgnore: Set<CfirDeclaration>,
        context: CheckerContextForProvider,
        components: DiagnosticCollectorComponents,
    ) : LLCfirContainerDiagnosticVisitor(
            declarationsToIgnore = declarationsToIgnore,
            context = context,
            components = components,
        )

    companion object {
        /**
         * 判断 fake-source 元素是否必须在 class diagnostics 中检查。
         */
        fun shouldDiagnosticsAlwaysBeCheckedOn(cfirElement: CfirElement) =
            when (cfirElement.source?.kind) {
                CjFakeSourceElementKind.FieldFromParameter -> true
                CjFakeSourceElementKind.ImplicitConstructor -> true
                else -> false
            }
    }
}

/**
 * extend 声明对应的 structure element diagnostics retriever。
 *
 * 与 [ClassDiagnosticRetriever] 同形：extend 成员各自是独立的 structure element，
 * 收集 extend 自身 diagnostics 时必须跳过成员，否则同一成员会被访问两次。
 */
internal class ExtendDiagnosticRetriever(
    declaration: CfirExtend,
    file: CfirFile,
    moduleComponents: LLCfirModuleResolveComponents,
) : FileStructureElementDiagnosticRetriever(declaration, file, moduleComponents) {
    override fun ignoredDeclarationsForBodyResolve(): Set<CfirDeclaration> =
        (declaration as CfirExtend).declarationsToIgnore(moduleComponents.macroSemanticSnapshotStore.snapshot)

    /**
     * 创建忽略成员声明的 extend diagnostics visitor。
     */
    override fun createVisitor(
        context: CheckerContextForProvider,
        components: DiagnosticCollectorComponents,
    ): LLCfirDiagnosticVisitor {
        val extend = declaration as CfirExtend
        return Visitor(
            extend.declarationsToIgnore(moduleComponents.macroSemanticSnapshotStore.snapshot),
            context,
            components,
        )
    }

    /**
     * extend 容器 diagnostics visitor。
     */
    private class Visitor(
        declarationsToIgnore: Set<CfirDeclaration>,
        context: CheckerContextForProvider,
        components: DiagnosticCollectorComponents,
    ) : LLCfirContainerDiagnosticVisitor(
            declarationsToIgnore = declarationsToIgnore,
            context = context,
            components = components,
        )
}

/**
 * 单个非局部声明对应的 structure element diagnostics retriever。
 */
internal class SingleNonLocalDeclarationDiagnosticRetriever(
    declaration: CfirDeclaration,
    file: CfirFile,
    moduleComponents: LLCfirModuleResolveComponents,
) : FileStructureElementDiagnosticRetriever(declaration, file, moduleComponents) {
    /**
     * 创建只检查当前非局部声明的 visitor。
     */
    override fun createVisitor(
        context: CheckerContextForProvider,
        components: DiagnosticCollectorComponents,
    ): LLCfirDiagnosticVisitor = Visitor(context, components)

    /**
     * 单声明 diagnostics visitor，额外处理主构造参数对应属性。
     */
    private class Visitor(
        context: CheckerContextForProvider,
        components: DiagnosticCollectorComponents,
    ) : LLCfirDiagnosticVisitor(context, components) {
        /**
         * 主构造器 diagnostics 收集后，补充访问由构造参数生成的属性。
         */
        override fun visitConstructor(
            constructor: CfirConstructor,
            data: Nothing?,
        ) {
            super.visitConstructor(constructor, data)

            if (constructor is CfirPrimaryConstructor) {
                for (valueParameter in constructor.valueParameters) {
                    valueParameter.correspondingField?.let {
                        visitFieldVariable(it, data)
                    }
                }
            }
        }
    }
}

/**
 * 整个 CFIR 文件对应的 structure element diagnostics retriever。
 */
internal class FileDiagnosticRetriever(
    file: CfirFile,
    private val declarationsToIgnore: Set<CfirDeclaration>,
    moduleComponents: LLCfirModuleResolveComponents,
) : FileStructureElementDiagnosticRetriever(file, file, moduleComponents) {
    override fun ignoredDeclarationsForBodyResolve(): Set<CfirDeclaration> = declarationsToIgnore

    /**
     * 创建忽略子结构元素声明的 file diagnostics visitor。
     */
    override fun createVisitor(
        context: CheckerContextForProvider,
        components: DiagnosticCollectorComponents,
    ): LLCfirDiagnosticVisitor = Visitor(declaration as CfirFile, declarationsToIgnore, context, components)

    /**
     * 文件级容器 diagnostics visitor。
     */
    private class Visitor(
        file: CfirFile,
        declarationsToIgnore: Set<CfirDeclaration>,
        context: CheckerContextForProvider,
        components: DiagnosticCollectorComponents,
    ) : LLCfirContainerDiagnosticVisitor(
            declarationsToIgnore = declarationsToIgnore,
            context = context,
            components = components,
        )
}
