package org.cangnova.cangjie.psi

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.LightVirtualFile
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.lang.declarations.CangJieDeclarationFileType
import org.cangnova.cangjie.parsing.CangJieParserDefinition
import org.cangnova.cangjie.psi.stubs.elements.CjFileElementType
import org.cangnova.cangjie.test.testFramework.CjParsingTestCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 平台 2025.3 起 stub-based PSI 必须通过 `getIElementType()` 暴露元素类型；
 * 由 AST 构造、节点类型又不是 stub 类型的元素（如 `MATCH_CONDITION_WITH_EXPRESSION`）
 * 不能走已废弃的 `getElementType()`，否则高亮/chameleon 遍历会抛 `ClassCastException`。
 */
class StubBasedElementTypeTest : CjParsingTestCase(
    dataPath = "",
    fileExt = "cj",
    fileType = CangJieFileType.INSTANCE,
    CangJieParserDefinition(),
) {

    @BeforeEach
    fun setUpFixture() {
        setUp()
    }

    @AfterEach
    fun tearDownFixture() {
        tearDown()
    }

    @Test
    fun testMatchConditionWithExpressionExposesItsNodeType() {
        val file = createPsiFile("matchConditionExpression", SOURCE) as CjFile

        val condition = PsiTreeUtil.findChildOfType(file, CjMatchConditionWithExpression::class.java)
            ?: error("CjMatchConditionWithExpression not found in parsed file")

        assertEquals(CjNodeTypes.MATCH_CONDITION_EXPRESSION, condition.iElementType)
    }

    @Test
    fun testFileElementTypeRejectsMacroCallOutputFilesFromStubBuilding() {
        val sourceFile = LightVirtualFile("tls_common.cj", CangJieFileType.INSTANCE, "package demo")
        val declarationFile = LightVirtualFile("api.cj.d", CangJieDeclarationFileType, "package demo")
        val macroCallDoubleExt = LightVirtualFile("tls_common.cj.macrocall", CangJieFileType.INSTANCE, "package demo")
        val macroCallSingleExt = LightVirtualFile("tls_common.macrocall", CangJieFileType.INSTANCE, "package demo")
        val macroCallUpperCase = LightVirtualFile("tls_common.CJ.MACROCALL", CangJieFileType.INSTANCE, "package demo")

        assertTrue(CjFileElementType.INSTANCE.shouldBuildStubFor(sourceFile))
        assertTrue(CjFileElementType.INSTANCE.shouldBuildStubFor(declarationFile))
        assertFalse(CjFileElementType.INSTANCE.shouldBuildStubFor(macroCallDoubleExt))
        assertFalse(CjFileElementType.INSTANCE.shouldBuildStubFor(macroCallSingleExt))
        assertFalse(CjFileElementType.INSTANCE.shouldBuildStubFor(macroCallUpperCase))
    }

    private companion object {
        private val SOURCE = """
            func f(x: Int64): Int64 {
                match {
                    case x > 0 => 1
                    case _ => 0
                }
            }
        """.trimIndent()
    }
}
