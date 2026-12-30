package org.cangnova.cangjie.analysis.api.cfir.test

import org.cangnova.cangjie.analysis.api.cfir.components.resolver.mapArgumentExpressionToParameter
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirLiteralKind
import org.cangnova.cangjie.cfir.expressions.builder.buildArrayLiteral
import org.cangnova.cangjie.cfir.expressions.builder.buildLiteralExpression
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.parsing.CangJieParserDefinition
import org.cangnova.cangjie.psi.CjExpression
import org.cangnova.cangjie.psi.CjPsiFactory
import org.cangnova.cangjie.source.CjFakeSourceElementKind
import org.cangnova.cangjie.source.fakeElement
import org.cangnova.cangjie.source.toCjPsiSourceElement
import org.cangnova.cangjie.test.testFramework.CjParsingTestCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.math.BigInteger

/** 固定 Kotlin 的组级缺来源合同：保留已映射实参，停止该变参数组的后续投影。 */
class ArgumentSourceMappingContractTest : CjParsingTestCase("", "cj", CangJieFileType.INSTANCE, CangJieParserDefinition()) {
    @BeforeEach
    fun setUpFixture() = setUp()

    @AfterEach
    fun tearDownFixture() = tearDown()

    @Test
    fun missingMiddleSourceStopsTheVarargGroup() {
        val first = CjPsiFactory(project).createExpression("1")
        val third = CjPsiFactory(project).createExpression("3")

        fun literal(
            psi: CjExpression?,
            number: Long,
        ): CfirExpression =
            buildLiteralExpression {
                source = psi?.toCjPsiSourceElement()
                kind = CfirLiteralKind.INT
                value = BigInteger.valueOf(number)
            }

        val argument =
            buildArrayLiteral {
                source = first.toCjPsiSourceElement().fakeElement(CjFakeSourceElementKind.VarargArgument)
                elements.addAll(listOf(literal(first, 1), literal(null, 2), literal(third, 3)))
            }
        val parameter = Any()
        val mapping = linkedMapOf<CjExpression, Any>()
        mapArgumentExpressionToParameter(argument, parameter, mapping, project)
        assertEquals(1, mapping.size)
        assertSame(first, mapping.keys.single())
        assertSame(parameter, mapping.values.single())
    }
}
