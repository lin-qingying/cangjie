package org.cangnova.cangjie.frontend.pipeline

import com.intellij.openapi.util.Disposer
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.declarations.CfirMainFunction
import org.cangnova.cangjie.cfir.diagnostics.impl.DiagnosticsCollectorImpl
import org.cangnova.cangjie.cfir.expressions.CfirAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCall
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid
import org.cangnova.cangjie.config.CompilerConfiguration
import org.cangnova.cangjie.config.addCangJieSourceRoot
import org.cangnova.cangjie.config.configureLanguageVersionSettings
import org.cangnova.cangjie.config.diagnosticsCollector
import org.cangnova.cangjie.config.messageCollector
import org.cangnova.cangjie.config.moduleName
import org.cangnova.cangjie.config.useLightTree
import org.cangnova.cangjie.messages.MessageCollector
import org.cangnova.cangjie.name.OperatorNameConventions
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

@OptIn(CompilerConfiguration.Internals::class)
class CfirComparisonCallLifecycleTest {
    @TempDir
    lateinit var tempDir: Path

    @Test fun psiComparisonInsideOuterCall() = assertComparisonInsideOuterCall(useLightTree = false)
    @Test fun lightTreeComparisonInsideOuterCall() = assertComparisonInsideOuterCall(useLightTree = true)

    private fun assertComparisonInsideOuterCall(useLightTree: Boolean) {
        val source = Files.writeString(tempDir.resolve("comparison.cj"), """
            package comparisonlambda
            public struct LambdaOperand {
                let value: Int64
                public LambdaOperand(v: Int64) { value = v }
                public operator func !=(other: (Int64) -> Int64): Bool {
                    return value != other(value)
                }
            }
            func next(value: Int64): Int64 { return value + 1 }
            func choose(value: Bool, fallback: Int64): Int64 { if (value) { return 0 }; return fallback }
            main(): Int64 {
                let state = 7
                let result = choose(LambdaOperand(5) != { n => next(n + state) }, next(state))
                if (result != 0 && next(state) > 0) { return result }
                return 0
            }
        """.trimIndent())
        val disposable = Disposer.newDisposable("comparison-call-lifecycle")
        try {
            val diagnostics = DiagnosticsCollectorImpl()
            val configuration = CompilerConfiguration().apply {
                moduleName = "comparisonlambda"
                diagnosticsCollector = diagnostics
                messageCollector = MessageCollector.NONE
                this.useLightTree = useLightTree
                check(configureLanguageVersionSettings("1.1.3"))
                MacroSdkSelector.select(macroSdkHome).requireSelected()
                addHostSdkStdlibRoot()
                addCangJieSourceRoot(source.toString())
            }
            val artifact = cfirFrontendPipeline().executePhase(ConfigurationPipelineArtifact(configuration, disposable))
            assertFalse(diagnostics.hasErrors) { diagnostics.diagnostics.joinToString { it.factoryName } }
            val file = checkNotNull(artifact).frontendOutput.outputs.single().fir.single()
            val main = file.declarations.filterIsInstance<CfirMainFunction>().single()
            val calls = mutableListOf<CfirFunctionCall>()
            main.accept(object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirFunctionCall) calls += element
                    element.acceptChildren(this)
                }
            })
            val overload = calls.single { call ->
                (call.calleeReference as? CfirNamedReference)?.name == OperatorNameConventions.NOT_EQUALS &&
                    call.argumentList.arguments.singleOrNull() is CfirAnonymousFunctionExpression
            }
            assertInstanceOf(CfirResolvedNamedReference::class.java, overload.calleeReference)
            assertEquals(3, calls.count { (it.calleeReference as? CfirNamedReference)?.name?.asString() == "next" })
        } finally {
            Disposer.dispose(disposable)
        }
    }
}
