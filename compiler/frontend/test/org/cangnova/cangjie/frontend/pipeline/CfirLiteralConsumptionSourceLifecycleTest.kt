package org.cangnova.cangjie.frontend.pipeline

import com.intellij.openapi.util.Disposer
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.CfirImplementationDetail
import org.cangnova.cangjie.cfir.declarations.CfirControlFlowGraphOwner
import org.cangnova.cangjie.cfir.declarations.CfirVariable
import org.cangnova.cangjie.cfir.declarations.ownedInitializerExpression
import org.cangnova.cangjie.cfir.declarations.parsingSourceContext
import org.cangnova.cangjie.cfir.diagnostics.impl.DiagnosticsCollectorImpl
import org.cangnova.cangjie.cfir.expressions.CfirLiteralExpression
import org.cangnova.cangjie.cfir.expressions.CfirLiteralKind
import org.cangnova.cangjie.cfir.references.CfirControlFlowGraphReference
import org.cangnova.cangjie.cfir.resolve.dfa.controlFlowGraph
import org.cangnova.cangjie.cfir.types.ConeIdealLiteralType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.ConeStubType
import org.cangnova.cangjie.cfir.types.ConeTypeVariableType
import org.cangnova.cangjie.cfir.types.coneType
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.contains
import org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid
import org.cangnova.cangjie.config.CompilerConfiguration
import org.cangnova.cangjie.config.addCangJieSourceRoot
import org.cangnova.cangjie.config.diagnosticsCollector
import org.cangnova.cangjie.config.messageCollector
import org.cangnova.cangjie.config.moduleName
import org.cangnova.cangjie.config.useLightTree
import org.cangnova.cangjie.messages.CompilerMessageSeverity
import org.cangnova.cangjie.messages.CompilerMessageSourceLocation
import org.cangnova.cangjie.messages.MessageCollector
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Path
import java.util.Collections
import java.util.IdentityHashMap

/** 用真实 frontend 验证独立消费与待形参目标的边界，不能只把 declaration header 默认化。 */
@OptIn(CompilerConfiguration.Internals::class, CfirImplementationDetail::class)
class CfirLiteralConsumptionSourceLifecycleTest {
    @Test
    fun psiInitializersFinishActualTypesBeforeDataFlowEvents() = assertConsumption(false)

    @Test
    fun lightTreeInitializersFinishActualTypesBeforeDataFlowEvents() = assertConsumption(true)

    private fun assertConsumption(lightTree: Boolean) {
        val root = Path.of(checkNotNull(System.getProperty("cangjie.test.project.root")))
        val source = root.resolve("cfir/analysis-tests/testData/ownedGraphAnalysis/literalInitializers.cj")
        val disposable = Disposer.newDisposable("literal-consumption-source")
        try {
            val diagnostics = DiagnosticsCollectorImpl()
            val messages = LiteralMessages()
            val configuration =
                CompilerConfiguration().apply {
                    moduleName = "literal_consumption_source"
                    useLightTree = lightTree
                    messageCollector = messages
                    diagnosticsCollector = diagnostics
                    MacroSdkSelector.select(macroSdkHome).requireSelected()
                    addHostSdkStdlibRoot()
                    addCangJieSourceRoot(source.toString())
                }
            val artifact =
                checkNotNull(CfirFrontendPipelinePhase.executePhase(ConfigurationPipelineArtifact(configuration, disposable))) {
                    messages.messages.toString()
                }
            assertFalse(messages.hasErrors(), messages.messages.toString())
            assertTrue(diagnostics.diagnostics.none { it.severity.isError }, diagnostics.diagnostics.toString())
            val file =
                artifact.frontendOutput.outputs
                    .single()
                    .fir
                    .single()
            // 所有 source offset 属于本次 parser 的 LF 快照，磁盘 CRLF 不能参与范围判定。
            val text = checkNotNull(file.parsingSourceContext).snapshot.text
            val narrowStart = text.indexOf("acceptNarrow((1, 1.5))")
            val narrowEnd = narrowStart + "acceptNarrow((1, 1.5))".length
            assertTrue(narrowStart >= 0)
            val elements = mutableListOf<CfirElement>()
            val seen = Collections.newSetFromMap(IdentityHashMap<CfirElement, Boolean>())
            file.accept(
                object : CfirVisitorVoid() {
                    override fun visitElement(element: CfirElement) {
                        if (element is CfirControlFlowGraphReference || !seen.add(element)) return
                        elements += element
                        element.acceptSourceChildren(this)
                    }
                },
            )
            val literals =
                elements
                    .filterIsInstance<CfirLiteralExpression>()
                    .filter { it.kind == CfirLiteralKind.INT || it.kind == CfirLiteralKind.FLOAT }
            assertEquals(22, literals.size)
            var narrowCount = 0
            for (literal in literals) {
                val origin = checkNotNull(literal.source)
                val narrow = origin.startOffset in narrowStart until narrowEnd
                if (narrow) narrowCount++
                val expected =
                    when (literal.kind) {
                        CfirLiteralKind.INT -> if (narrow) ConePrimitiveType.INT8 else ConePrimitiveType.INT64
                        CfirLiteralKind.FLOAT -> if (narrow) ConePrimitiveType.FLOAT32 else ConePrimitiveType.FLOAT64
                        else -> continue
                    }
                assertEquals(expected, literal.coneTypeOrNull, "${origin.startOffset}: actual literal type")
            }
            assertEquals(2, narrowCount, "两个无后缀实参必须按实际窄形参类型完成")
            val graphs =
                elements
                    .filterIsInstance<CfirControlFlowGraphOwner>()
                    .mapNotNull { it.controlFlowGraphReference?.controlFlowGraph }
                    .distinct()
            for (variable in elements.filterIsInstance<CfirVariable>()) {
                val initializer = variable.ownedInitializerExpression ?: continue
                val type = checkNotNull(initializer.coneTypeOrNull)
                assertFalse(
                    type.contains {
                        it is ConeIdealLiteralType || it is ConeTypeVariableType || it is ConeStubType ||
                            (it is ConePrimitiveType && it.kind.isIdeal)
                    },
                    "initializer 保留未完成类型：$type",
                )
                assertFalse(variable.returnTypeRef.coneType.contains { it is ConePrimitiveType && it.kind.isIdeal })
                val completions =
                    graphs
                        .flatMap { it.nodes }
                        .filter { it.fir === initializer && it.flowInitialized }
                        .mapNotNull { it.flow.getExpressionCompletionOrNull(initializer) }
                assertTrue(completions.isNotEmpty(), "initializer 必须有实际求值完成事件")
                assertTrue(completions.all { it.type == type }, "节点类型与已完成的 DFA 事件必须相同")
            }
        } finally {
            Disposer.dispose(disposable)
        }
    }

    private class LiteralMessages : MessageCollector {
        val messages = mutableListOf<Pair<CompilerMessageSeverity, String>>()

        override fun clear() = messages.clear()

        override fun report(
            severity: CompilerMessageSeverity,
            message: String,
            location: CompilerMessageSourceLocation?,
        ) {
            messages += severity to message
        }

        override fun hasErrors(): Boolean = messages.any { it.first.isError }
    }
}
