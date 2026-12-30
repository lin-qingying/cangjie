

package org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics

import com.intellij.util.SmartFMap
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.DiagnosticCheckerFilter
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.LLCheckersFactory.Provider.Companion.filterToCheckersMapUpdater
import org.cangnova.cangjie.analysis.low.level.api.cfir.projectStructure.llCfirModuleData
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirSession
import org.cangnova.cangjie.cfir.analysis.CheckersComponentInternal
import org.cangnova.cangjie.cfir.analysis.checkers.*
import org.cangnova.cangjie.cfir.analysis.checkers.declaration.ComposedDeclarationCheckers
import org.cangnova.cangjie.cfir.analysis.checkers.declaration.CfirUnusedImportChecker
import org.cangnova.cangjie.cfir.analysis.checkers.declaration.DeclarationCheckers
import org.cangnova.cangjie.cfir.analysis.checkers.declaration.DeclarationCheckersDiagnosticComponent
import org.cangnova.cangjie.cfir.analysis.checkers.expression.ComposedExpressionCheckers
import org.cangnova.cangjie.cfir.analysis.checkers.expression.ExpressionCheckers
import org.cangnova.cangjie.cfir.analysis.checkers.expression.ExpressionCheckersDiagnosticComponent
import org.cangnova.cangjie.cfir.analysis.checkers.type.ComposedTypeCheckers
import org.cangnova.cangjie.cfir.analysis.checkers.type.TypeCheckers
import org.cangnova.cangjie.cfir.analysis.checkers.type.TypeCheckersDiagnosticComponent
import org.cangnova.cangjie.cfir.analysis.collectors.AbstractDiagnosticCollector
import org.cangnova.cangjie.cfir.analysis.collectors.CfirCheckerComponentKind
import org.cangnova.cangjie.cfir.analysis.collectors.DiagnosticCollectorComponents
import org.cangnova.cangjie.cfir.analysis.collectors.components.AbstractDiagnosticCollectorComponent
import org.cangnova.cangjie.cfir.analysis.collectors.components.CfirChirArithmeticDiagnosticCollectorComponent
import org.cangnova.cangjie.cfir.analysis.collectors.components.ControlFlowAnalysisDiagnosticComponent
import org.cangnova.cangjie.cfir.analysis.collectors.components.ErrorNodeDiagnosticCollectorComponent
import org.cangnova.cangjie.cfir.analysis.collectors.components.MacroConstructionDiagnosticCollectorComponent
import org.cangnova.cangjie.cfir.analysis.collectors.components.ReportCommitterDiagnosticComponent
import org.cangnova.cangjie.cfir.analysis.extensions.CfirAdditionalCheckersExtension
import org.cangnova.cangjie.cfir.analysis.extensions.additionalCheckers
import org.cangnova.cangjie.cfir.diagnostics.PendingDiagnosticReporter
import org.cangnova.cangjie.cfir.extensions.extensionService
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.CfirSessionComponent
import java.util.concurrent.atomic.AtomicReferenceFieldUpdater

/**
 * low-level CFIR diagnostics collector 基类，按给定 checker filter 创建诊断组件。
 */
internal abstract class AbstractLLCfirDiagnosticsCollector(
    session: CfirSession,
    filter: DiagnosticCheckerFilter,
    mppCheckerKind: MppCheckerKind? = null,
) : AbstractDiagnosticCollector(
    session,
    createComponents = { reporter ->
        session.checkersFactory.createComponents(filter, reporter, mppCheckerKind)
    }
)

/**
 * 从 CFIR session 取得 low-level checker factory。
 */
private val CfirSession.checkersFactory: LLCheckersFactory by CfirSession.sessionComponentAccessor()

/**
 * In the CLI mode all checkers are created once during the session initialization phase.
 * In the Analysis API checkers depend on [DiagnosticCheckerFilter].
 *
 * This factory provides an efficient way to get checkers for a given filter.
 *
 * @see org.cangnova.cangjie.cfir.analysis.CheckersComponent
 */
internal class LLCheckersFactory(val session: LLCfirSession) : CfirSessionComponent {
    /** CLI 默认检查包含未使用导入；IDE 文件头查询保持惰性，完整引用图检查属于 EXTRA。 */
    @OptIn(CheckersComponentInternal::class)
    private val defaultIdeDeclarationCheckers =
        ComposedDeclarationCheckers { it !== CfirUnusedImportChecker }.apply {
            register(CommonDeclarationCheckers)
        }

    /** 文件级使用检查与语言默认检查共用同一个 checker，避免两套诊断语义。 */
    private val fileUsageDeclarationCheckers =
        object : DeclarationCheckers() {
            override val fileCheckers = setOf(CfirUnusedImportChecker)
        }

    /**
     * declaration checker 的按 filter 懒加载 provider。
     */
    private val declarationCheckersProvider = Provider(session, ::createDeclarationCheckers)

    /**
     * expression checker 的按 filter 懒加载 provider。
     */
    private val expressionCheckersProvider = Provider(session, ::createExpressionCheckers)

    /**
     * type checker 的按 filter 懒加载 provider。
     */
    private val typeCheckersProvider = Provider(session, ::createTypeCheckers)

    /**
     * 根据 checker filter 和 reporter 创建完整 diagnostics collector 组件集合。
     */
    fun createComponents(
        filter: DiagnosticCheckerFilter,
        reporter: PendingDiagnosticReporter,
        mppCheckerKind: MppCheckerKind? = null,
    ): DiagnosticCollectorComponents {
        val declarationCheckers = declarationCheckersProvider.getOrCreateCheckers(filter, mppCheckerKind)
        val expressionCheckers = expressionCheckersProvider.getOrCreateCheckers(filter, mppCheckerKind)
        val typeCheckers = typeCheckersProvider.getOrCreateCheckers(filter, mppCheckerKind)

        val regularComponentEntries =
            buildList<Pair<AbstractDiagnosticCollectorComponent, CfirCheckerComponentKind>> {
                if (mppCheckerKind != MppCheckerKind.Platform && !filter.runExtraCheckers && !filter.runExperimentalCheckers) {
                    add(ErrorNodeDiagnosticCollectorComponent(session, reporter) to CfirCheckerComponentKind.ERROR_NODE)
                }
                add(DeclarationCheckersDiagnosticComponent(session, reporter, declarationCheckers) to CfirCheckerComponentKind.DECLARATION)
                add(ExpressionCheckersDiagnosticComponent(session, reporter, expressionCheckers) to CfirCheckerComponentKind.EXPRESSION)
                add(TypeCheckersDiagnosticComponent(session, reporter, typeCheckers) to CfirCheckerComponentKind.TYPE)
                if (filter.runDefaultCheckers) {
                    add(MacroConstructionDiagnosticCollectorComponent(session, reporter) to CfirCheckerComponentKind.MACRO_CONSTRUCTION)
                }
            }
        val regularComponents = regularComponentEntries.map { it.first }.toTypedArray()
        val checkerComponentKinds = regularComponentEntries.map { it.second }.toTypedArray()

        val postSemaComponents = if (filter.runDefaultCheckers && mppCheckerKind != MppCheckerKind.Platform) {
            arrayOf<AbstractDiagnosticCollectorComponent>(
                ControlFlowAnalysisDiagnosticComponent(session, reporter),
                CfirChirArithmeticDiagnosticCollectorComponent(session, reporter),
            )
        } else {
            emptyArray()
        }

        return DiagnosticCollectorComponents(
            regularComponents = regularComponents,
            postSemaComponents = postSemaComponents,
            reportCommitter = ReportCommitterDiagnosticComponent(session, reporter),
            checkerComponentKinds = checkerComponentKinds,
        )
    }

    /**
     * This provider allows creating checkers lazily based on a given [filter][DiagnosticCheckerFilter].
     */
    private class Provider<T>(
        /**
         * 创建 checker 时读取扩展点和 session 组件的 CFIR session。
         */
        private val session: CfirSession,
        /**
         * 根据 filter 与扩展 checker 列表创建目标 checker 集合的工厂函数。
         */
        private val checkersFactory: (
            filter: DiagnosticCheckerFilter,
            mppCheckerKind: MppCheckerKind?,
            additionalCheckers: List<CfirAdditionalCheckersExtension>,
        ) -> T,
    ) {
        /** @see filterToCheckersMapUpdater */
        @Volatile
        private var filterToCheckersMap: SmartFMap<CheckerSelection, T> = SmartFMap.emptyMap()

        /**
         * 返回指定 filter 对应的 checker 集合；未命中时原子创建并缓存。
         */
        fun getOrCreateCheckers(filter: DiagnosticCheckerFilter, mppCheckerKind: MppCheckerKind?): T {
            val selection = CheckerSelection(filter, mppCheckerKind)
            // Happy-path to avoid checkers recreation
            filterToCheckersMap[selection]?.let { return it }

            val checkers = createCheckers(filter, mppCheckerKind)
            do {
                val oldMap = filterToCheckersMap
                oldMap[selection]?.let { return it }

                val newMap = oldMap.plus(selection, checkers)
            } while (!filterToCheckersMapUpdater.compareAndSet(/* obj = */ this, /* expect = */ oldMap, /* update = */ newMap))

            return checkers
        }

        /**
         * 从 session 扩展服务中读取额外 checker 并创建实际 checker 集合。
         */
        private fun createCheckers(filter: DiagnosticCheckerFilter, mppCheckerKind: MppCheckerKind?): T {
            val additionalCheckers = session.extensionService.additionalCheckers
            return checkersFactory(filter, mppCheckerKind, additionalCheckers)
        }

        private data class CheckerSelection(
            val filter: DiagnosticCheckerFilter,
            val mppCheckerKind: MppCheckerKind?,
        )

        companion object {
            private val filterToCheckersMapUpdater = AtomicReferenceFieldUpdater.newUpdater(
                /* tclass = */ Provider::class.java,
                /* vclass = */ SmartFMap::class.java,
                /* fieldName = */ "filterToCheckersMap",
            )
        }
    }

    /**
     * 根据 filter 组合默认、IDE-only、扩展和 extra declaration checkers。
     */
    private fun createDeclarationCheckers(
        filter: DiagnosticCheckerFilter,
        mppCheckerKind: MppCheckerKind?,
        extensionCheckers: List<CfirAdditionalCheckersExtension>
    ) = createDeclarationCheckers(mppCheckerKind) {
        if (filter.runDefaultCheckers) {
            add(defaultIdeDeclarationCheckers)
            add(CommonIdeOnlyDeclarationCheckers)
            addAll(extensionCheckers.map { it.declarationCheckers })
        }

        if (filter.runExtraCheckers) {
            add(ExtraDeclarationCheckers)
            add(fileUsageDeclarationCheckers)
        }
    }

    /**
     * 根据 filter 组合默认、扩展、extra 和 experimental expression checkers。
     */
    private fun createExpressionCheckers(
        filter: DiagnosticCheckerFilter,
        mppCheckerKind: MppCheckerKind?,
        extensionCheckers: List<CfirAdditionalCheckersExtension>
    ) = createExpressionCheckers(mppCheckerKind) {
        if (filter.runDefaultCheckers) {
            add(CommonExpressionCheckers)
            addAll(extensionCheckers.map { it.expressionCheckers })
        }

        if (filter.runExtraCheckers) {
            add(ExtraExpressionCheckers)
        }

        if (filter.runExperimentalCheckers) {
            add(ExperimentalExpressionCheckers)
        }
    }

    /**
     * 根据 filter 组合默认、扩展和 experimental type checkers。
     */
    private fun createTypeCheckers(
        filter: DiagnosticCheckerFilter,
        mppCheckerKind: MppCheckerKind?,
        extensionCheckers: List<CfirAdditionalCheckersExtension>,
    ) = createTypeCheckers(mppCheckerKind) {
        if (filter.runDefaultCheckers) {
            add(CommonTypeCheckers)
            addAll(extensionCheckers.map { it.typeCheckers })
        }

        if (filter.runExperimentalCheckers) {
            add(ExperimentalTypeCheckers)
        }
    }


    /**
     * 用 DSL 构建 declaration checker 列表并合成为一个 checker 集合。
     */
    private inline fun createDeclarationCheckers(
        mppCheckerKind: MppCheckerKind?,
        createDeclarationCheckers: MutableList<DeclarationCheckers>.() -> Unit
    ): DeclarationCheckers = createDeclarationCheckers(buildList(createDeclarationCheckers), mppCheckerKind)


    /**
     * 将一个或多个 declaration checker 集合合成为 collector 可消费的实例。
     */
    @OptIn(CheckersComponentInternal::class)
    private fun createDeclarationCheckers(
        declarationCheckers: List<DeclarationCheckers>,
        mppCheckerKind: MppCheckerKind?,
    ): DeclarationCheckers {
        return when {
            declarationCheckers.size == 1 && mppCheckerKind == null -> declarationCheckers.single()
            else -> ComposedDeclarationCheckers { checker ->
                mppCheckerKind == null || checker.mppKind == mppCheckerKind
            }.apply {
                declarationCheckers.forEach(::register)
            }
        }
    }

    /**
     * 用 DSL 构建 expression checker 列表并合成为一个 checker 集合。
     */
    private inline fun createExpressionCheckers(
        mppCheckerKind: MppCheckerKind?,
        createExpressionCheckers: MutableList<ExpressionCheckers>.() -> Unit
    ): ExpressionCheckers = createExpressionCheckers(buildList(createExpressionCheckers), mppCheckerKind)

    /**
     * 将一个或多个 expression checker 集合合成为 collector 可消费的实例。
     */
    @OptIn(CheckersComponentInternal::class)
    private fun createExpressionCheckers(
        expressionCheckers: List<ExpressionCheckers>,
        mppCheckerKind: MppCheckerKind?,
    ): ExpressionCheckers {
        return when {
            expressionCheckers.size == 1 && mppCheckerKind == null -> expressionCheckers.single()
            else -> ComposedExpressionCheckers { checker ->
                mppCheckerKind == null || checker.mppKind == mppCheckerKind
            }.apply {
                expressionCheckers.forEach(::register)
            }
        }
    }

    /**
     * 用 DSL 构建 type checker 列表并合成为一个 checker 集合。
     */
    private inline fun createTypeCheckers(
        mppCheckerKind: MppCheckerKind?,
        createTypeCheckers: MutableList<TypeCheckers>.() -> Unit
    ): TypeCheckers = createTypeCheckers(buildList(createTypeCheckers), mppCheckerKind)

    /**
     * 将一个或多个 type checker 集合合成为 collector 可消费的实例。
     */
    @OptIn(CheckersComponentInternal::class)
    private fun createTypeCheckers(
        typeCheckers: List<TypeCheckers>,
        mppCheckerKind: MppCheckerKind?,
    ): TypeCheckers {
        return when {
            typeCheckers.size == 1 && mppCheckerKind == null -> typeCheckers.single()
            else -> ComposedTypeCheckers { checker ->
                mppCheckerKind == null || checker.mppKind == mppCheckerKind
            }.apply {
                typeCheckers.forEach(::register)
            }
        }
    }
}
