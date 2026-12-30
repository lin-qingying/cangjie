package org.cangnova.cangjie.ide.completion.impl.cfir

import com.intellij.openapi.progress.ProgressManager
import org.cangnova.cangjie.ide.completion.api.CangJieCompletionService
import org.cangnova.cangjie.ide.completion.api.CompletionFilter
import org.cangnova.cangjie.ide.completion.api.CompletionRequest
import org.cangnova.cangjie.ide.completion.api.CompletionResultSink
import org.cangnova.cangjie.ide.completion.api.CompletionSnapshot
import org.cangnova.cangjie.ide.completion.api.statistics.CompletionStage
import org.cangnova.cangjie.ide.completion.api.statistics.completionStatistics
import org.cangnova.cangjie.ide.completion.impl.cfir.filter.CfirExpectedTypeCompletionFilter
import org.cangnova.cangjie.ide.completion.impl.cfir.sections.CfirCDocCompletionSection
import org.cangnova.cangjie.ide.completion.impl.cfir.sections.CfirDeclarationSuggestionCompletionSection
import org.cangnova.cangjie.ide.completion.impl.cfir.sections.CfirEnumEntryCompletionSection
import org.cangnova.cangjie.ide.completion.impl.cfir.sections.CfirImplicitMemberCompletionSection
import org.cangnova.cangjie.ide.completion.impl.cfir.sections.CfirImportAndPackageCompletionSection
import org.cangnova.cangjie.ide.completion.impl.cfir.sections.CfirIndexCompletionSection
import org.cangnova.cangjie.ide.completion.impl.cfir.sections.CfirKeywordCompletionSection
import org.cangnova.cangjie.ide.completion.impl.cfir.sections.CfirLocalScopeCompletionSection
import org.cangnova.cangjie.ide.completion.impl.cfir.sections.CfirMemberCompletionSection
import org.cangnova.cangjie.ide.completion.impl.cfir.sections.CfirNamedArgumentCompletionSection
import org.cangnova.cangjie.ide.completion.impl.cfir.sections.CfirTopLevelCompletionSection
import org.cangnova.cangjie.ide.completion.impl.shared.CompletionRunner
import org.cangnova.cangjie.ide.completion.impl.shared.CompletionSection
import org.cangnova.cangjie.ide.completion.impl.shared.context.positionContext
import org.cangnova.cangjie.ide.completion.impl.shared.createCompletionRunner
import org.cangnova.cangjie.ide.completion.impl.shared.lookup.sortedByAnalysisWeight

/**
 * 基于 Analysis API 的仓颉补全服务。
 *
 * 服务只做三件事：选择区段、按优先级串行执行、按稳定顺序归并结果。
 * 它不解析语义，也不决定候选内容——语义全部来自 Analysis 组件。
 *
 * 并行执行尚未启用：必须先通过会话隔离、确定顺序、取消传播与串并行结果等价四项准入。
 */
class CfirCompletionService private constructor(
    /**
     * 期望类型过滤器。SMART 请求会在此按期望类型过滤并重写匹配结论；
     * BASIC 请求由过滤实现保证原样返回。
     */
    private val filter: CompletionFilter,
    private val sections: List<CompletionSection>,
    private val runner: CompletionRunner,
) : CangJieCompletionService {
    constructor(filter: CompletionFilter = CfirExpectedTypeCompletionFilter()) :
        this(filter, createSections(), createCompletionRunner())

    /** 模块测试复用生产交付路径，仅替换区段及调度依赖。 */
    internal constructor(sections: List<CompletionSection>, runner: CompletionRunner, filter: CompletionFilter) :
        this(filter, sections, runner)

    companion object {
        /** 生产服务与区段集成测试共用的完整装配入口，防止测试遗漏新增区段。 */
        internal fun createSections(): List<CompletionSection> =
            listOf(
                CfirKeywordCompletionSection(),
                CfirCDocCompletionSection(),
                CfirImportAndPackageCompletionSection(),
                CfirLocalScopeCompletionSection(),
                CfirImplicitMemberCompletionSection(),
                CfirMemberCompletionSection(),
                CfirEnumEntryCompletionSection(),
                CfirTopLevelCompletionSection(),
                CfirNamedArgumentCompletionSection(),
                CfirDeclarationSuggestionCompletionSection(),
                CfirIndexCompletionSection(),
            )
    }

    /**
     * 执行补全并返回稳定快照。
     *
     * 归并顺序固定为「按身份去重 → 期望类型过滤 → 按分析期权重稳定排序」：
     * - 去重放在过滤前：同一声明可能被两个区段各产一次（如类型位置的类型建议
     *   同时来自关键字区段与顶层区段），先按身份键合并，过滤与排序只处理一份；
     * - 排序放在过滤后：过滤会按匹配结论重写权重（MATCH 加权、MISMATCH 出局），
     *   排序必须看到最终权重，否则 SMART 的排序与 BASIC 不一致。
     *
     * 取消与失败都向上传播：把异常吞成空列表会让真实缺陷看起来像「没有候选」。
     */
    override fun complete(request: CompletionRequest): List<CompletionSnapshot> {
        val collected = mutableListOf<CompletionSnapshot>()
        complete(
            request,
            object : CompletionResultSink {
                override fun consume(
                    batch: List<CompletionSnapshot>,
                    isLast: Boolean,
                ) {
                    collected += batch
                }
            },
        )
        return collected.sortedByAnalysisWeight()
    }

    /** 全局去重后立即交付每批快照，快速候选不能被延迟索引阶段阻挡。 */
    override fun complete(
        request: CompletionRequest,
        sink: CompletionResultSink,
    ) {
        // 统计只记数值、不做 IO：弹窗路径上宁可少记，也不能因为埋点变慢（设计 §7.10）。
        val statistics = completionStatistics(request.completionPosition.project)
        val startedNanos = System.nanoTime()
        val seen = hashSetOf<String>()
        var producedCount = 0
        var deliveredCount = 0
        val delivery =
            object : CompletionResultSink {
                override fun consume(
                    batch: List<CompletionSnapshot>,
                    isLast: Boolean,
                ) {
                    producedCount += batch.size
                    val distinct = batch.filter { seen.add(it.identity.deduplicationKey) }
                    val delivered = filter.apply(request, distinct).sortedByAnalysisWeight()
                    deliveredCount += delivered.size
                    sink.consume(delivered, isLast)
                }
            }
        // 无进度上下文（无头宿主、测试）时退化为不可取消的空指示器：
        // 取消能力由宿主提供，没有它不该把一次补全变成 NPE。
        val indicator = ProgressManager.getInstance().progressIndicator ?: HeadlessIndicator
        indicator.checkCanceled()
        val context = request.positionContext
        runner.runSerial(request, sections.filter { it.isAppropriatePosition(context) }, delivery, indicator)
        statistics.recordStage(CompletionStage.CANDIDATES, System.nanoTime() - startedNanos)
        // 产出与交付分开记：只记其一都看不出「过滤吃掉了多少」。
        statistics.recordCandidates(produced = producedCount, delivered = deliveredCount)
    }

/**
 * 无进度上下文时使用的空指示器：不取消、不抛异常，只让执行器的取消检查有对象可用。
 */
private object HeadlessIndicator : com.intellij.openapi.progress.EmptyProgressIndicator()

}
