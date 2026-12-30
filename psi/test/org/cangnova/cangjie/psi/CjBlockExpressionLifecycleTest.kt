package org.cangnova.cangjie.psi

import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.parsing.CangJieParserDefinition
import org.cangnova.cangjie.test.testFramework.CjParsingTestCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertNull
import kotlin.test.assertSame

/** 补全替换或异常诊断会读取已脱离 AST 的块，父节点必须遵守平台的可空契约。 */
class CjBlockExpressionLifecycleTest : CjParsingTestCase("", "cj", CangJieFileType.INSTANCE, CangJieParserDefinition()) {
    @BeforeEach fun setUpFixture() = setUp()

    @AfterEach fun tearDownFixture() = tearDown()

    @Test
    fun detachedBlockHasNoParent() {
        val block = CjBlockExpression("{ 42 }")
        assertNull(block.parent)
    }

    @Test
    fun attachedBlockKeepsItsActualFunctionParent() {
        val file = createPsiFile("attachedBlock", "func value(): Int64 { 42 }") as CjFile
        val function = file.declarations.single() as CjNamedFunction
        assertSame(function, requireNotNull(function.bodyBlockExpression).parent)
    }
}
