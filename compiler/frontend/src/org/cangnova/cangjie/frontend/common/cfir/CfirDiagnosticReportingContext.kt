package org.cangnova.cangjie.frontend.common.cfir

import com.intellij.psi.PsiFile
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.parsingSourceContext
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnostic
import org.cangnova.cangjie.config.CompilerConfiguration
import org.cangnova.cangjie.config.CompilerConfigurationKey
import org.cangnova.cangjie.messages.ParsingDiagnostic
import org.cangnova.cangjie.parsing.CjParsingSourceSnapshot
import org.cangnova.cangjie.source.AbstractCjSourceElement
import org.cangnova.cangjie.source.CjBinarySourceElement
import org.cangnova.cangjie.source.CjLightSourceElement
import org.cangnova.cangjie.source.CjOffsetsOnlySourceElement
import org.cangnova.cangjie.source.CjPsiSourceElement
import java.util.Collections
import java.util.IdentityHashMap

/**
 * 一次前端调用的诊断来源与发布状态。
 *
 * 只保存 raw 构建实际输入的不可变快照和语法来源身份，不持有 CFIR、解析器或可变文档。
 * 提前报告、parser 报告与 finally 收口按诊断对象身份共享状态，不能按正文合并两个错误。
 */
class CfirDiagnosticReportingContext {
    private val sourcesByPath = linkedMapOf<String, CjParsingSourceSnapshot>()
    private val psiSources = IdentityHashMap<PsiFile, CjParsingSourceSnapshot>()
    private val treeSources = IdentityHashMap<Any, CjParsingSourceSnapshot>()
    private val reported = Collections.newSetFromMap(IdentityHashMap<CjDiagnostic, Boolean>())
    private val parsingReported = Collections.newSetFromMap(IdentityHashMap<ParsingDiagnostic, Boolean>())

    /** 在 raw 文件进入 resolve 前捕获输入；多个 module 可以解析同一份完整源文本。 */
    fun registerSource(file: CfirFile) {
        val snapshot = checkNotNull(file.parsingSourceContext) { "Diagnostic reporting requires the actual parsing input" }.snapshot
        val path = file.sourceFile?.path
        val source = file.source
        check(source is CjPsiSourceElement || source is CjLightSourceElement) {
            "A parsed source file must retain its actual PSI or LightTree source"
        }
        if (path != null) {
            val previous = sourcesByPath[path]
            check(previous == null || previous.text == snapshot.text) {
                "A frontend invocation cannot report different source generations under the same path"
            }
        }
        // 所有输入约束验证后再提交映射，失败的注册不能留下半份路径目录。
        if (path != null) sourcesByPath[path] = snapshot
        when (source) {
            is CjPsiSourceElement -> psiSources[source.psi.containingFile] = snapshot
            is CjLightSourceElement -> treeSources[source.treeStructure] = snapshot
            else -> error("A parsed source file must retain its actual PSI or LightTree source")
        }
    }

    /** 源码范围只读取本次已捕获的输入；有语法锚点时必须核验其实际来源身份。 */
    internal fun sourceFor(
        element: AbstractCjSourceElement,
        containingFilePath: String?,
    ): CjParsingSourceSnapshot =
        when (element) {
            is CjPsiSourceElement -> {
                checkNotNull(psiSources[element.psi.containingFile]) {
                    "A PSI diagnostic must belong to a captured source file"
                }
            }

            is CjLightSourceElement -> {
                checkNotNull(treeSources[element.treeStructure]) {
                    "A LightTree diagnostic must belong to a captured source tree"
                }
            }

            is CjOffsetsOnlySourceElement -> {
                element.sourceAnchor?.let { sourceFor(it, containingFilePath) }
                    ?: checkNotNull(
                        sourcesByPath[
                            checkNotNull(containingFilePath) {
                                "An anonymous offset diagnostic requires an actual source anchor"
                            },
                        ],
                    ) { "An offset diagnostic must retain its captured file input" }
            }

            is CjBinarySourceElement -> {
                error("Binary diagnostics use saved source locations, not parsing snapshots")
            }
        }

    internal fun sourceForRelated(element: AbstractCjSourceElement): CjParsingSourceSnapshot =
        when (element) {
            is CjOffsetsOnlySourceElement -> {
                sourceFor(
                    checkNotNull(element.sourceAnchor) {
                        "A related offset range must retain its actual source anchor"
                    },
                    null,
                )
            }

            else -> {
                sourceFor(element, null)
            }
        }

    /** 仅在消息收集器接受该诊断后登记，报告失败不会掩盖未发出的诊断。 */
    fun markReported(diagnostic: CjDiagnostic) {
        reported.add(diagnostic)
    }

    /** parser 的规范报告已直接发布；对应 typed warning 仍保留 collector 中的严重级别。 */
    fun markParsingReported(diagnostic: ParsingDiagnostic) {
        parsingReported.add(diagnostic)
    }

    internal fun isReported(diagnostic: CjDiagnostic): Boolean =
        diagnostic in reported || diagnostic.parsingDiagnostic?.let { it in parsingReported } == true
}

private val DIAGNOSTIC_REPORTING_CONTEXT =
    CompilerConfigurationKey.create<CfirDiagnosticReportingContext>(
        "CFIR diagnostic reporting context",
    )

/** 同一次调用的所有阶段与错误收口共用一个诊断发布上下文。 */
val CompilerConfiguration.cfirDiagnosticReportingContext: CfirDiagnosticReportingContext
    get() = get(DIAGNOSTIC_REPORTING_CONTEXT) ?: CfirDiagnosticReportingContext().also { put(DIAGNOSTIC_REPORTING_CONTEXT, it) }

/** 配置复制不能让下一次调用继承上一轮来源或已发布状态。 */
fun CompilerConfiguration.resetCfirDiagnosticReportingContext() {
    put(DIAGNOSTIC_REPORTING_CONTEXT, CfirDiagnosticReportingContext())
}
