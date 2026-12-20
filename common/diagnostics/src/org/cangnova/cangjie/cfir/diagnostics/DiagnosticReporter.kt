package org.cangnova.cangjie.cfir.diagnostics

import org.cangnova.cangjie.LanguageVersionSettings
import org.cangnova.cangjie.LanguageVersionSettingsImpl
import org.cangnova.cangjie.source.AbstractCjSourceElement
import java.util.concurrent.ConcurrentHashMap


/**
 * The diagnostic context is required for creating `CjDiagnostic` instances, and it is used for two purposes:
 * 1. To compute the proper diagnostic factory based on language features for [CjDiagnosticFactoryForDeprecation]
 * 2. To be stored inside the diagnostic instances and later accessed by the implementations of the
 *    [org.cangnova.cangjie.cfir.diagnostics.rendering.RenderingContext.Key]. To be precise, some fir-specific renderers
 *    downcast the [DiagnosticBaseContext] to context from the FIR to access the FIR session.
 */
interface DiagnosticBaseContext {
    /**
     * 当前诊断创建和渲染使用的语言版本设置。
     */
    val languageVersionSettings: LanguageVersionSettings

    /** 主诊断附带的相关源码位置；常规诊断为空。 */
    val relatedInformation: List<CjDiagnosticRelatedInformation>
        get() = emptyList()

    /** 正规 parser 报告的原生身份、类别、主/辅助提示和 note；SEMA 诊断没有此文法事件。 */
    val parsingDiagnostic: org.cangnova.cangjie.messages.ParsingDiagnostic?
        get() = null
}

/** 一条指向另一源码位置的诊断说明。 */
data class CjDiagnosticRelatedInformation(
    /** 相关源码位置；二进制来源可能没有可绘制的源码范围。 */
    val element: AbstractCjSourceElement?,
    /** 供编译器消息与 IDE 导航使用的说明文本。 */
    val message: String,
    /** 反序列化 CJO 声明携带的原始源文件位置。 */
    val sourceLocation: CjDiagnosticRelatedSourceLocation? = null,
)

/** CJO 声明对应的源文件位置，行和列均为一基。 */
data class CjDiagnosticRelatedSourceLocation(
    /** CJO metadata 保存的原始源码路径。 */
    val filePath: String,
    /** 原始源码行号。 */
    val line: Int,
    /** 原始源码列号。 */
    val column: Int,
)

/**
 * 诊断上报时使用的完整上下文。
 */
interface DiagnosticContext : DiagnosticBaseContext {
    /**
     * 当前诊断创建和渲染使用的语言版本设置。
     */
    override val languageVersionSettings: LanguageVersionSettings
    /**
     * 当前诊断所属文件路径。
     */
    val containingFilePath: String?

    /**
     * 该诊断是否已经在所属源文件之外被发现。
     *
     * 跨包 extend 检查由消费文件触发，但诊断 source 属于依赖文件；这类诊断不能进入
     * 当前文件的 pending bucket，否则当前文件提交时会把它错误地当作同文件诊断提交。
     */
    val isCrossFileDiagnostic: Boolean
        get() = false

    /**
     * 判断指定诊断是否被当前上下文 suppress。
     */
    fun isDiagnosticSuppressed(diagnostic: CjDiagnostic): Boolean

    /**
     * 默认诊断上下文，不绑定文件且不 suppress 任何诊断。
     */
    object Default : DiagnosticContext {
        /**
         * 默认语言版本设置。
         */
        override val languageVersionSettings: LanguageVersionSettings get() = LanguageVersionSettingsImpl.DEFAULT
        /**
         * 默认上下文没有文件路径。
         */
        override val containingFilePath: String? get() = null
        /**
         * 默认上下文不屏蔽任何诊断。
         */
        override fun isDiagnosticSuppressed(diagnostic: CjDiagnostic): Boolean = false
    }
}

/** 在保留原 suppress、文件归属和语言设置语义的同时附加相关源码说明。 */
fun DiagnosticContext.withRelatedInformation(
    relatedInformation: List<CjDiagnosticRelatedInformation>,
): DiagnosticContext {
    if (relatedInformation.isEmpty()) return this
    val inheritedInformation = this.relatedInformation
    val base = if (this is RelatedInformationDiagnosticContext) baseContext else this
    return RelatedInformationDiagnosticContext(base, inheritedInformation + relatedInformation)
}

/** 相关位置换代替换投影，语义上下文不随编辑代次逐层嵌套或持有旧位置链。 */
fun DiagnosticBaseContext.withReplacedRelatedInformation(relatedInformation: List<CjDiagnosticRelatedInformation>): DiagnosticBaseContext {
    val information = relatedInformation.toList()
    val base =
        when (this) {
            is RelatedInformationDiagnosticContext -> baseContext
            is RelatedInformationBaseContext -> baseContext
            else -> this
        }
    return if (base is DiagnosticContext) {
        RelatedInformationDiagnosticContext(base, information)
    } else {
        RelatedInformationBaseContext(base, information)
    }
}

/** 语义方法仍由唯一原上下文负责，相关位置是独立且可替换的本代投影。 */
private class RelatedInformationDiagnosticContext(
    val baseContext: DiagnosticContext,
    override val relatedInformation: List<CjDiagnosticRelatedInformation>,
) : DiagnosticContext by baseContext

private class RelatedInformationBaseContext(
    val baseContext: DiagnosticBaseContext,
    override val relatedInformation: List<CjDiagnosticRelatedInformation>,
) : DiagnosticBaseContext by baseContext

/**
 * 诊断上报器基类。
 */
abstract class DiagnosticReporter {
    /**
     * 当前 reporter 对应诊断收集轮次的共享状态。
     *
     * 一次模块诊断收集可能分文件创建 checker visitor；这些 visitor 需要共享去重与跨文件
     * 事实，但状态不能挂到长期存活的 session，否则后续编辑轮次会错误沿用旧结果。
     */
    @Volatile
    private var collectionState = DiagnosticCollectionState()

    /** 开始新的完整诊断收集轮次，丢弃上一轮的 checker 共享事实。 */
    @Synchronized
    fun beginDiagnosticCollection() {
        collectionState = DiagnosticCollectionState()
    }

    /** 在当前诊断收集轮次内按类型化 key 创建并复用状态。 */
    fun <T : Any> getOrCreateCollectionState(
        key: DiagnosticCollectionStateKey<T>,
        factory: () -> T,
    ): T = collectionState.getOrCreate(key, factory)

    /**
     * 上报一个诊断；diagnostic 为 null 时表示当前配置禁用了该诊断。
     */
    abstract fun report(diagnostic: CjDiagnostic?, context: DiagnosticContext)

    /**
     * 当前 reporter 是否已接收错误级别诊断。
     */
    abstract val hasErrors: Boolean
    /**
     * 当前 reporter 是否已有会因 Werror 被提升为错误的警告。
     */
    abstract val hasWarningsForWError: Boolean
}

/** 一轮诊断收集内供不同 visitor 共享的类型化状态表。 */
private class DiagnosticCollectionState {
    private val values = ConcurrentHashMap<DiagnosticCollectionStateKey<*>, Any>()

    fun <T : Any> getOrCreate(key: DiagnosticCollectionStateKey<T>, factory: () -> T): T {
        val value = values.computeIfAbsent(key) { factory() }
        return key.type.cast(value)
    }
}

/** 诊断收集状态的强类型 key；key 的类型令状态读取无需 unchecked cast。 */
class DiagnosticCollectionStateKey<T : Any>(
    internal val type: Class<T>,
)

/**
 * No diagnostic reported with [DiagnosticReporter.report] wouldn't be commited to resulting diagnostic
 * storage until [checkAndCommitReportsOn] function for the corresponding source element would be called.
 *
 * This is required for proper work of diagnostic suppressions in the frontend environment:
 * in the frontend the checkers stage visits files and computes the suppression information for the subtree
 * upon visiting the annotated element. But in some cases the diagnostic on some element could be reported
 * before this element was visited (e.g. class checkers could report diagnostics on members).
 *
 * ```
 * class Some {
 *     @Suppress("ABSTRACT_PROPERTY_IN_NON_ABSTRACT_CLASS")
 *     abstract val x: Int // ABSTRACT_PROPERTY_IN_NON_ABSTRACT_CLASS is reported during visiting class `Some`, not property `x`
 * }
 * ```
 *
 * So to work around this situation the pending reporter just records that some diagnostics were reported during [report]
 * call. And when the visitor reaches the underlying elements, the [checkAndCommitReportsOn] is called with [context]
 * which is aware of the suppressions on the particular element.
 *
 * This whole situation is not the case for backend diagnostics reporting, as
 * [org.jetbrains.kotlin.ir.CjDiagnosticReporterWithImplicitIrBasedContext] creates the suppression mapping once for the whole
 * file, so it doesn't matter when the diagnostic is reported, the suppressions would be already computed.
 *
 * @param commitEverything whether to commit all pending reports regardless of the element
 */
abstract class PendingDiagnosticReporter : DiagnosticReporter() {
    /**
     * 判断指定源文件是否已经提交了错误级诊断。
     *
     * Sema 成功后才能进入的诊断阶段必须按文件判断，而不能使用全局 [hasErrors]：一个包中
     * 其他文件的失败不应阻断当前文件的后续阶段。
     */
    abstract fun hasErrorsInFile(filePath: String): Boolean

    /**
     * 检查指定元素上的挂起诊断，并根据 suppress 上下文提交可见诊断。
     */
    abstract fun checkAndCommitReportsOn(element: AbstractCjSourceElement, context: DiagnosticContext, commitEverything: Boolean)
}
