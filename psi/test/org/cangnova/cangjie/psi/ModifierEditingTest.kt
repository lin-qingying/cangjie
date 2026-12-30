package org.cangnova.cangjie.psi

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.lexer.CjTokens
import org.cangnova.cangjie.parsing.CangJieParserDefinition
import org.cangnova.cangjie.psi.psiUtil.addModifier
import org.cangnova.cangjie.test.testFramework.CjParsingTestCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 公共修饰符写入器必须直接生成可重新解析的源码，不能依赖 IDE 格式化补分隔空白。 */
class ModifierEditingTest : CjParsingTestCase("", "cj", CangJieFileType.INSTANCE, CangJieParserDefinition()) {
    @BeforeEach fun setUpFixture() = setUp()

    @AfterEach fun tearDownFixture() = tearDown()

    @Test
    fun visibilityReplacementPreservesOverrideAndBody() {
        val file = parse("class C { private override func value(): Int64 { return 1 } }")
        val function = PsiTreeUtil.findChildOfType(file, CjNamedFunction::class.java)!!
        WriteCommandAction.runWriteCommandAction(project) { addModifier(function, CjTokens.PROTECTED_KEYWORD) }
        assertEquals("class C { protected override func value(): Int64 { return 1 } }", file.text)
        assertReparses(file)
    }

    @Test
    fun addingMutSeparatesPublicAndProp() {
        val file = parse("class C { public prop value: Int64 { get() { return 1 } set(v) {} } }")
        val property = PsiTreeUtil.findChildOfType(file, CjProperty::class.java)!!
        WriteCommandAction.runWriteCommandAction(project) { addModifier(property, CjTokens.MUT_KEYWORD) }
        assertEquals("class C { public mut prop value: Int64 { get() { return 1 } set(v) {} } }", file.text)
        assertReparses(file)
    }

    @Test
    fun firstModifierSeparatesDeclarationKeyword() {
        val file = parse("func value(): Int64 { return 1 }")
        val function = file.declarations.single() as CjNamedFunction
        WriteCommandAction.runWriteCommandAction(project) { addModifier(function, CjTokens.PUBLIC_KEYWORD) }
        assertEquals("public func value(): Int64 { return 1 }", file.text)
        assertReparses(file)
    }

    @Test
    fun addingMutWithoutExistingModifierListSeparatesProp() {
        val file = parse("class C { prop value: Int64 { get() { return 1 } set(v) {} } }")
        val property = PsiTreeUtil.findChildOfType(file, CjProperty::class.java)!!
        WriteCommandAction.runWriteCommandAction(project) { addModifier(property, CjTokens.MUT_KEYWORD) }
        assertEquals("class C { mut prop value: Int64 { get() { return 1 } set(v) {} } }", file.text)
        assertReparses(file)
    }

    @Test
    fun modifierInsertionPreservesCommentsAndLineBreaks() {
        val file = parse("class C { public // 保留说明\n prop value: Int64 { get() { return 1 } set(v) {} } }")
        val property = PsiTreeUtil.findChildOfType(file, CjProperty::class.java)!!
        WriteCommandAction.runWriteCommandAction(project) { addModifier(property, CjTokens.MUT_KEYWORD) }
        assertTrue(file.text.contains("// 保留说明\n"), file.text)
        val reparsed = assertReparses(file)
        val modified = PsiTreeUtil.findChildOfType(reparsed, CjProperty::class.java)!!
        assertTrue(modified.hasModifier(CjTokens.PUBLIC_KEYWORD))
        assertTrue(modified.hasModifier(CjTokens.MUT_KEYWORD))
    }

    @Test
    fun addingExistingModifierIsIdempotent() {
        val source = "class C { public mut prop value: Int64 { get() { return 1 } set(v) {} } }"
        val file = parse(source)
        val property = PsiTreeUtil.findChildOfType(file, CjProperty::class.java)!!
        WriteCommandAction.runWriteCommandAction(project) { addModifier(property, CjTokens.MUT_KEYWORD) }
        assertEquals(source, file.text)
        assertReparses(file)
    }

    private fun parse(source: String): CjFile = createPsiFile("modifierEditing", source) as CjFile

    /** 重新解析文本验证词法边界，不能只读取已经修改过的 AST。 */
    private fun assertReparses(file: CjFile): CjFile {
        val reparsed = createPsiFile("modifiedDeclaration", file.text) as CjFile
        assertTrue(PsiTreeUtil.findChildrenOfType(reparsed, PsiErrorElement::class.java).isEmpty(), file.text)
        return reparsed
    }
}
