package org.cangnova.cangjie.analysis.low.level.api.cfir

import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfir
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.configurators.analysisApiCfirSourceTestConfigurator
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolutionFacadeForTest
import org.cangnova.cangjie.analysis.low.level.api.cfir.transformers.BodyStateKeepers
import org.cangnova.cangjie.analysis.low.level.api.cfir.transformers.resolveWithKeeper
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.ContextCollector
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.cfir.declarations.CfirPatternVariable
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.patterns.simpleVariableBindingOrNull
import org.cangnova.cangjie.cfir.resolve.dfa.ExternalReadInitialization
import org.cangnova.cangjie.cfir.resolve.dfa.RealVariable
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.ControlFlowGraph
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.FunctionCallExitNode
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.VariableDeclarationExitNode
import org.cangnova.cangjie.cfir.resolve.dfa.controlFlowGraph
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.coneType
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.psi.CjCallExpression
import org.cangnova.cangjie.psi.CjFile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 非局部初始化器的冷查询、已完成事件复用与 BODY keeper 由真实源码 session 验收。 */
class CfirGlobalInitializerContextTest :
    AbstractAnalysisApiExecutionTest(
        "analysis/low-level-api-cfir/testData/globalInitializerContext",
    ) {
    override val configurator = analysisApiCfirSourceTestConfigurator(analyseInDependentSession = false)

    @Test
    fun coldExplicitGlobal(mainFile: CjFile) {
        assertColdInitializer(mainFile)
    }

    @Test
    fun coldInferredGlobal(mainFile: CjFile) {
        assertColdInitializer(mainFile)
    }

    /** 对真实完成图注入 keeper 事务取消，恢复同代 initializer、pattern 和 graph。 */
    @Test
    fun keeperRestoresGlobalInitializerGraph(mainFile: CjFile) {
        val variable = assertColdInitializer(mainFile)
        val facade = mainFile.getResolutionFacadeForTest()
        val file = mainFile.getOrBuildCfirFile(facade)
        val call = PsiTreeUtil.findChildrenOfType(mainFile, CjCallExpression::class.java).single()
        val designation = checkNotNull(ContextCollector.computeDesignation(file, call))
        assertSame(variable, designation.target)
        val initializer = variable.initializer
        val pattern = variable.pattern
        val type = variable.returnTypeRef
        val graph = variable.controlFlowGraphReference
        val binding = checkNotNull(variable.pattern.simpleVariableBindingOrNull())
        val proof = checkNotNull(ExternalReadInitialization.GlobalInitializer.from(binding))
        val cancellation = InitializerCancellation()
        val thrown =
            assertThrows(InitializerCancellation::class.java) {
                resolveWithKeeper(variable, designation, BodyStateKeepers.PATTERN_VARIABLE) {
                    variable.replaceControlFlowGraphReference(null)
                    assertNull(variable.controlFlowGraphReference)
                    assertNull(ExternalReadInitialization.GlobalInitializer.from(binding))
                    assertThrows(IllegalArgumentException::class.java) { proof.requireCurrent() }
                    throw cancellation
                }
            }
        assertSame(cancellation, thrown)
        assertSame(initializer, variable.initializer)
        assertSame(pattern, variable.pattern)
        assertSame(type, variable.returnTypeRef)
        assertSame(graph, variable.controlFlowGraphReference)
        proof.requireCurrent()
        assertEquals(CfirResolvePhase.BODY_RESOLVE, variable.resolvePhase)
    }

    /** 文件 CFG 保持关闭；同一 RHS 的完成值初始化真实 binding，并且重复查询不换图。 */
    private fun assertColdInitializer(mainFile: CjFile): CfirPatternVariable {
        val facade = mainFile.getResolutionFacadeForTest()
        val file = mainFile.getOrBuildCfirFile(facade)
        val variable = file.declarations.filterIsInstance<CfirPatternVariable>().single()
        val call = PsiTreeUtil.findChildrenOfType(mainFile, CjCallExpression::class.java).single()
        assertTrue(variable.resolvePhase < CfirResolvePhase.BODY_RESOLVE)
        assertNull(variable.controlFlowGraphReference)
        val context = checkNotNull(ContextCollector.process(facade, file, call))
        val expression = call.getOrBuildCfir(facade) as CfirExpression
        val reference = checkNotNull(variable.controlFlowGraphReference)
        val graph = checkNotNull(reference.controlFlowGraph)
        assertNull(file.controlFlowGraphReference)
        assertSame(variable, graph.declaration)
        assertEquals(ControlFlowGraph.Kind.VariableInitializer, graph.kind)
        assertEquals(CfirResolvePhase.BODY_RESOLVE, variable.resolvePhase)
        assertEquals(ConePrimitiveType.INT64, expression.coneTypeOrNull)
        val callExit = graph.nodes.filterIsInstance<FunctionCallExitNode>().single { it.fir === expression }
        val binding = checkNotNull(variable.pattern.simpleVariableBindingOrNull())
        val initialized = graph.nodes.filterIsInstance<VariableDeclarationExitNode>().single { it.fir === binding }
        val prototype = RealVariable(binding.symbol, false, null, null, binding.returnTypeRef.coneType)
        val storage = checkNotNull(initialized.flow.getVariableIfKnown(prototype))
        val value = checkNotNull(initialized.flow.getValueBinding(storage))
        val completion = checkNotNull(callExit.flow.getExpressionCompletionOrNull(expression))
        assertSame(completion.value, value.value)
        assertSame(completion.value, checkNotNull(context.expressionCompletion).value)
        assertNull(callExit.flow.getValueBinding(storage))
        assertNotNull(ContextCollector.process(facade, file, call))
        assertSame(reference, variable.controlFlowGraphReference)
        assertSame(expression, call.getOrBuildCfir(facade))
        return variable
    }

    private class InitializerCancellation : RuntimeException()
}
