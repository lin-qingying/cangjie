package org.cangnova.cangjie.frontend.common.cfir

import com.intellij.openapi.util.TextRange
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnostic
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticRelatedInformation
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithSource
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithoutSource
import org.cangnova.cangjie.cfir.diagnostics.impl.BaseDiagnosticsCollector
import org.cangnova.cangjie.config.CompilerConfiguration
import org.cangnova.cangjie.config.messageCollector
import org.cangnova.cangjie.messages.CompilerMessageLocation
import org.cangnova.cangjie.messages.CompilerMessageLocationWithRange
import org.cangnova.cangjie.messages.CompilerMessageRelatedLocation
import org.cangnova.cangjie.messages.CompilerMessageSourceLocation
import org.cangnova.cangjie.messages.MessageCollector
import org.cangnova.cangjie.parsing.CjParsingSourceSnapshot
import org.cangnova.cangjie.source.CjBinarySourceElement

/**
 * 对齐 Kotlin FirDiagnosticsCompilerResultsReporter 的文件排序、定位与消息发布职责。
 *
 * 仓颉来源使用本次 parser 捕获的文本和 UTF-8 字节列，CJO 使用已保存的位置；错误收口不能
 * 重新打开源文件。parser 已发送的规范报告和提前发送的二进制诊断均通过同一身份状态去重。
 */
object CfirDiagnosticsCompilerResultsReporter {
    /** 调用结束与显式错误收口共用入口，同时发布 warning 和 error。 */
    fun reportToMessageCollector(
        diagnosticsCollector: BaseDiagnosticsCollector,
        configuration: CompilerConfiguration,
    ): Boolean =
        reportByFile(diagnosticsCollector, configuration.cfirDiagnosticReportingContext) { diagnostic, location ->
            reportDiagnosticToMessageCollector(diagnostic, location, configuration.messageCollector, false)
        }

    /** 二进制输入无法继续产出有效 frontend artifact 时，立即发布同一 collector 的二进制诊断。 */
    internal fun reportBinarySourceDiagnostics(
        diagnosticsCollector: BaseDiagnosticsCollector,
        configuration: CompilerConfiguration,
        diagnostics: Collection<CjDiagnostic>,
    ): Boolean =
        reportByFile(
            diagnosticsCollector,
            configuration.cfirDiagnosticReportingContext,
            select = { it in diagnostics && (it as? CjDiagnosticWithSource)?.element is CjBinarySourceElement },
        ) { diagnostic, location ->
            reportDiagnosticToMessageCollector(diagnostic, location, configuration.messageCollector, false)
        }

    /** 每个文件按首范围和工厂名排序；只有成功交付消息后才推进发布状态。 */
    fun reportByFile(
        diagnosticsCollector: BaseDiagnosticsCollector,
        reportingContext: CfirDiagnosticReportingContext,
        select: (CjDiagnostic) -> Boolean = { true },
        report: (CjDiagnostic, CompilerMessageSourceLocation?) -> Unit,
    ): Boolean {
        var hasErrors = false
        for ((path, diagnostics) in diagnosticsCollector.diagnosticsByFilePath) {
            for (diagnostic in diagnostics.sortedWith(InFileDiagnosticsComparator)) {
                if (!select(diagnostic)) continue
                hasErrors = hasErrors || diagnostic.severity.isError
                if (reportingContext.isReported(diagnostic)) continue
                val location =
                    when (diagnostic) {
                        is CjDiagnosticWithoutSource -> {
                            diagnostic.location
                        }

                        is CjDiagnosticWithSource -> {
                            val source = diagnostic.element
                            if (source is CjBinarySourceElement) {
                                binaryLocation(source)
                            } else {
                                sourceLocation(
                                    reportingContext.sourceFor(source, path),
                                    diagnostic.firstRange,
                                    diagnostic.relatedInformation.mapNotNull { relatedLocation(it, reportingContext) },
                                )
                            }
                        }
                    }
                report(diagnostic, location)
                reportingContext.markReported(diagnostic)
            }
        }
        return hasErrors
    }

    /** 使用既有诊断渲染器保留完整消息与严重级别，工厂名由显式调用选项控制。 */
    fun reportDiagnosticToMessageCollector(
        diagnostic: CjDiagnostic,
        location: CompilerMessageSourceLocation?,
        reporter: MessageCollector,
        renderDiagnosticName: Boolean,
    ) {
        val message = diagnostic.renderMessage()
        reporter.report(
            diagnostic.severity.toCompilerMessageSeverity(),
            if (renderDiagnosticName) "[${diagnostic.factoryName}] $message" else message,
            location,
        )
    }

    private fun binaryLocation(source: CjBinarySourceElement): CompilerMessageSourceLocation? =
        source.sourceLocation?.let { CompilerMessageLocation.create(it.filePath, it.line, it.column, null) }
            ?: CompilerMessageLocation.create(source.binaryFilePath)

    private fun relatedLocation(
        information: CjDiagnosticRelatedInformation,
        reportingContext: CfirDiagnosticReportingContext,
    ): CompilerMessageRelatedLocation? {
        val location =
            information.sourceLocation?.let { CompilerMessageLocation.create(it.filePath, it.line, it.column, null) }
                ?: when (val element = information.element) {
                    null -> null
                    is CjBinarySourceElement -> binaryLocation(element)
                    else -> sourceLocation(reportingContext.sourceForRelated(element), TextRange(element.startOffset, element.endOffset))
                }
        return location?.let { CompilerMessageRelatedLocation(it, information.message) }
    }

    private fun sourceLocation(
        snapshot: CjParsingSourceSnapshot,
        range: TextRange,
        related: List<CompilerMessageRelatedLocation> = emptyList(),
    ): CompilerMessageSourceLocation? {
        val begin = snapshot.nativePosition(range.startOffset)
        val end = snapshot.nativePosition(range.endOffset)
        return CompilerMessageLocationWithRange.createWithRelatedLocations(
            snapshot.filePath ?: snapshot.fileName,
            begin.first,
            begin.second,
            end.first,
            end.second,
            snapshot.lineContent(begin.first),
            related,
        )
    }

    private object InFileDiagnosticsComparator : Comparator<CjDiagnostic> {
        override fun compare(
            first: CjDiagnostic,
            second: CjDiagnostic,
        ): Int {
            val start = first.firstRange.startOffset.compareTo(second.firstRange.startOffset)
            if (start != 0) return start
            val end = first.firstRange.endOffset.compareTo(second.firstRange.endOffset)
            return if (end != 0) end else first.factoryName.compareTo(second.factoryName)
        }
    }
}
