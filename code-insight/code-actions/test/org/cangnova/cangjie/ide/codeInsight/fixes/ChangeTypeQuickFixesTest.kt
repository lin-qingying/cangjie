package org.cangnova.cangjie.ide.codeInsight.fixes

import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.cfir.diagnostics.CaCfirDiagnostic
import org.cangnova.cangjie.analysis.api.standalone.cfir.test.configurators.CaCfirStandaloneAnalysisApiTestConfigurator
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.codeinsight.api.applicators.fixes.CangJieQuickFixFactory
import org.cangnova.cangjie.psi.CjFile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 类型修复消费真实诊断和实际表达式类型；候选必须满足同一声明的全部返回义务。
 * 官方 1.1.3 已验证普通函数可将 Int64 返回类型改为 Bool，main 的入口类型不允许 Bool。
 */
@OptIn(CaExperimentalApi::class)
class ChangeTypeQuickFixesTest : AbstractAnalysisApiExecutionTest("code-insight/code-actions/testData/fixes/changeType") {
    override val configurator = CaCfirStandaloneAnalysisApiTestConfigurator

    @Test
    fun literalReturnChangesOrdinaryFunctionType(file: CjFile) {
        assertEquals(
            listOf("Change return type to 'Bool'"),
            fixesFor(file, ChangeTypeQuickFixFactories.cannotConvertLiteral).map { it.text },
        )
    }

    /** 仓颉块尾值属于真实隐式返回义务，修复必须定位其外层普通函数。 */
    @Test
    fun implicitTailChangesOrdinaryFunctionType(file: CjFile) {
        assertTailTypeFixes(file)
    }

    /** 尾部 if 的两个分支共同满足 Bool 类型，不能把当前分支的语法父节点当成返回 owner。 */
    @Test
    fun conditionalTailChangesOrdinaryFunctionType(file: CjFile) {
        assertTailTypeFixes(file)
    }

    @Test
    fun literalInitializerChangesVariableType(file: CjFile) {
        assertEquals(
            listOf("Change type to 'Bool'"),
            fixesFor(file, ChangeTypeQuickFixFactories.cannotConvertLiteral).map { it.text },
        )
    }

    @Test
    fun resolvedReturnChangesOrdinaryFunctionType(file: CjFile) {
        assertEquals(
            listOf("Change return type to 'Bool'"),
            fixesFor(file, ChangeTypeQuickFixFactories.returnTypeMismatch).map { it.text },
        )
    }

    @Test
    fun resolvedInitializerChangesVariableType(file: CjFile) {
        assertEquals(
            listOf("Change type to 'Bool'"),
            fixesFor(file, ChangeTypeQuickFixFactories.typeMismatch).map { it.text },
        )
    }

    @Test
    fun flowReturnChangesOrdinaryFunctionType(file: CjFile) {
        assertEquals(
            listOf("Change return type to 'Bool'"),
            fixesFor(file, ChangeTypeQuickFixFactories.typeMismatch).map { it.text },
        )
    }

    /** 两个真实 return 都属于同一 owner；从任一字面量诊断请求修复必须得到相同候选。 */
    @Test
    fun matchingReturnsShareOneCandidateType(file: CjFile) {
        val presentations =
            analyzeForTest(file) {
                val diagnostics = collectCommonDiagnostics(file).filterIsInstance<CaCfirDiagnostic.CannotConvertLiteral>()
                assertEquals(2, diagnostics.size, "两个不兼容字面量 return 都必须实际产生诊断")
                diagnostics.map { diagnostic ->
                    with(QuickFixTestSupport) {
                        fixesFor(listOf(diagnostic), ChangeTypeQuickFixFactories.cannotConvertLiteral).map { it.text }
                    }
                }
            }
        assertEquals(List(2) { listOf("Change return type to 'Bool'") }, presentations)
    }

    /** Bool 与 Int64 没有可直接替换的共同返回类型，不能只使用发生错误的那个 return。 */
    @Test
    fun incompatibleReturnsDoNotProduceTypeChange(file: CjFile) {
        QuickFixTestSupport.assertNoFix(fixesFor(file, ChangeTypeQuickFixFactories.cannotConvertLiteral))
    }

    /** 内层 lambda 的 Int64 return 不属于外层具名函数，不参与其 Bool 候选计算。 */
    @Test
    fun nestedLambdaReturnDoesNotChangeOuterCandidate(file: CjFile) {
        assertEquals(
            listOf("Change return type to 'Bool'"),
            fixesFor(file, ChangeTypeQuickFixFactories.cannotConvertLiteral).map { it.text },
        )
    }

    @Test
    fun mainReturnDoesNotProduceInvalidBoolTypeChange(file: CjFile) {
        QuickFixTestSupport.assertNoFix(fixesFor(file, ChangeTypeQuickFixFactories.cannotConvertLiteral))
    }

    /** 属性有 getter/setter 的完整类型义务，不能用普通函数的返回类型修改动作代替。 */
    @Test
    fun getterReturnDoesNotChangeIncompletePropertyType(file: CjFile) {
        QuickFixTestSupport.assertNoFix(fixesFor(file, ChangeTypeQuickFixFactories.cannotConvertLiteral))
    }

    /** 官方 CheckReturnInConstructors 固定检查 Unit，构造器不能套用具名函数的 Bool 签名修改。 */
    @Test
    fun constructorReturnDoesNotProduceFunctionTypeChange(file: CjFile) {
        QuickFixTestSupport.assertNoFix(fixesFor(file, ChangeTypeQuickFixFactories.cannotConvertLiteral))
    }

    /** 析构声明不允许显式返回类型，不能用函数类型修复生成 ~init(): Bool。 */
    @Test
    fun finalizerReturnDoesNotProduceFunctionTypeChange(file: CjFile) {
        QuickFixTestSupport.assertNoFix(fixesFor(file, ChangeTypeQuickFixFactories.cannotConvertLiteral))
    }

    /** 使用本次实际收集的类型诊断选择相应 factory，不预设隐式返回的诊断分类。 */
    private fun assertTailTypeFixes(file: CjFile) {
        val presentations =
            analyzeForTest(file) {
                val diagnostics =
                    collectCommonDiagnostics(file).filter { diagnostic ->
                        diagnostic is CaCfirDiagnostic.CannotConvertLiteral ||
                            diagnostic is CaCfirDiagnostic.TypeMismatch ||
                            diagnostic is CaCfirDiagnostic.ReturnTypeMismatch
                    }
                assertTrue(diagnostics.isNotEmpty(), "尾值夹具必须实际产生返回类型或字面量转换诊断")
                diagnostics.map { diagnostic ->
                    with(QuickFixTestSupport) {
                        when (diagnostic) {
                            is CaCfirDiagnostic.CannotConvertLiteral -> {
                                fixesFor(listOf(diagnostic), ChangeTypeQuickFixFactories.cannotConvertLiteral)
                            }

                            is CaCfirDiagnostic.TypeMismatch -> {
                                fixesFor(listOf(diagnostic), ChangeTypeQuickFixFactories.typeMismatch)
                            }

                            is CaCfirDiagnostic.ReturnTypeMismatch -> {
                                fixesFor(listOf(diagnostic), ChangeTypeQuickFixFactories.returnTypeMismatch)
                            }

                            else -> {
                                error("类型诊断筛选与 factory 映射必须一致")
                            }
                        }.map { it.text }
                    }
                }
            }
        presentations.forEach { fixes -> assertEquals(listOf("Change return type to 'Bool'"), fixes) }
    }

    private inline fun <reified D : CaCfirDiagnostic<*>> fixesFor(
        file: CjFile,
        factory: CangJieQuickFixFactory<D>,
    ): List<QuickFixTestSupport.PresentedQuickFix> =
        analyzeForTest(file) {
            with(QuickFixTestSupport) { fixesFor(collectCommonDiagnostics(file), factory) }
        }
}
