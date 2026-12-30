package org.cangnova.cangjie.ide.codeInsight.fixes

import org.cangnova.cangjie.analysis.api.analyze
import org.cangnova.cangjie.analysis.api.standalone.cfir.test.configurators.CaCfirStandaloneAnalysisApiTestConfigurator
import org.cangnova.cangjie.analysis.api.types.CaPrimitiveType
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.cfir.types.PrimitiveTypeKind
import org.cangnova.cangjie.psi.CjExpressionCodeFragment
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjNamedFunction
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 后台重试复用分析输入，同时保留不同表达式、导入计划和源码上下文的独立语义。 */
class QuickFixExpressionFragmentsTest :
    AbstractAnalysisApiExecutionTest("code-insight/code-actions/testData/fixes/expressionFragments") {
    override val configurator = CaCfirStandaloneAnalysisApiTestConfigurator

    @Test
    fun repeatedCandidateInputsPreserveIdentityAndIndependentTypes(file: CjFile) {
        analyzeForTest(file) {
            val context =
                requireNotNull(
                    file.declarations
                        .filterIsInstance<CjNamedFunction>()
                        .single()
                        .bodyBlockExpression,
                ).statements
                    .single()
            val boolean = QuickFixExpressionFragments.get("false", context)
            val integer = QuickFixExpressionFragments.get("42", context)
            val imported = QuickFixExpressionFragments.get("false", context, "std.core.*")
            assertSame(boolean, QuickFixExpressionFragments.get("false", context), "重试不能创建新的片段会话")
            assertSame(imported, QuickFixExpressionFragments.get("false", context, "std.core.*"))
            assertNotSame(boolean, integer)
            assertNotSame(boolean, imported, "导入计划必须参与分析输入身份")
            assertNotSame(boolean, QuickFixExpressionFragments.get("false", file), "不同源码上下文不能共享片段")
            assertEquals(PrimitiveTypeKind.BOOLEAN, boolean.primitiveKind())
            assertEquals(PrimitiveTypeKind.INT64, integer.primitiveKind())
            assertEquals(PrimitiveTypeKind.BOOLEAN, imported.primitiveKind())
            assertTrue(token.isValid(), "分析输入注册不能使原源码会话失效")
        }
    }

    private fun CjExpressionCodeFragment.primitiveKind(): PrimitiveTypeKind =
        analyze(this) {
            (requireNotNull(getContentElement()).expressionType as CaPrimitiveType).kind
        }
}
