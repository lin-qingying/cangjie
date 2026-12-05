package org.cangnova.cangjie.ide.completion.impl.shared.context

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiNameIdentifierOwner
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.parsing.CangJieParserDefinition
import org.cangnova.cangjie.psi.CjDotQualifiedExpression
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjNamedDeclaration
import org.cangnova.cangjie.psi.CjPatternVariable
import org.cangnova.cangjie.psi.CjPsiFactory
import org.cangnova.cangjie.psi.CjSimpleNameExpression
import org.cangnova.cangjie.test.testFramework.CjParsingTestCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * 补全位置分类回归。
 *
 * 只验证位置形态判定：分类错误会让候选生成选错家族，
 * 而且这种错误在界面上表现为「少补了一些东西」，很难定位。
 */
class CompletionPositionContextTest : CjParsingTestCase(
    dataPath = "",
    fileExt = "cj",
    fileType = CangJieFileType.INSTANCE,
    CangJieParserDefinition(),
) {
    /**
     * 初始化 PSI 解析测试环境。
     */
    @BeforeEach
    fun setUpFixture() {
        setUp()
    }

    /**
     * 释放 PSI 解析测试环境。
     */
    @AfterEach
    fun tearDownFixture() {
        tearDown()
    }

    /**
     * 解析源码为仓颉文件。
     */
    private fun parse(text: String): CjFile = createPsiFile("completionContext", text) as CjFile

    /**
     * `receiver.` 之后属于成员访问，接收者一侧仍是普通表达式位置。
     */
    @Test
    fun classifiesMemberAccess() {
        val file = parse(
            """
            class Box {
                func unwrap(): Int64 {
                    1
                }
            }

            func use(box: Box): Int64 {
                box.unwrap()
            }
            """.trimIndent(),
        )

        val qualified = PsiTreeUtil.findChildrenOfType(file, CjDotQualifiedExpression::class.java).single()
        val selector = qualified.selectorExpression
        assertNotNull(selector, "限定表达式的选择器必须存在")

        val onSelector = CompletionPositionContexts.classify(selector)
        assertEquals(CompletionPositionKind.MEMBER_ACCESS, onSelector.kind)
        assertEquals(qualified.receiverExpression, onSelector.receiverExpression)

        // 接收者一侧仍是普通函数体位置：只有选择器一侧才构成成员访问。
        val onReceiver = CompletionPositionContexts.classify(qualified.receiverExpression)
        assertEquals(CompletionPositionKind.FUNCTION_BODY, onReceiver.kind)
        assertNull(onReceiver.receiverExpression, "接收者一侧不是成员访问位置")
    }

    /**
     * 函数体内部归为函数体位置。
     */
    @Test
    fun classifiesFunctionBody() {
        val file = parse(
            """
            func compute(): Int64 {
                let value = 1
                value
            }
            """.trimIndent(),
        )

        val usage = file.lastReference("value")
        val context = CompletionPositionContexts.classify(usage)
        assertEquals(CompletionPositionKind.FUNCTION_BODY, context.kind)
        assertNull(context.receiverExpression, "函数体位置不是成员访问")
    }

    /**
     * import 语句内部归为 import 位置。
     */
    @Test
    fun classifiesImport() {
        val file = parse(
            """
            package sample.imports

            import std.collection.ArrayList
            """.trimIndent(),
        )

        val context = CompletionPositionContexts.classify(file.lastReference("ArrayList"))
        assertEquals(CompletionPositionKind.IMPORT, context.kind)
    }

    /**
     * 表达式片段内部归为片段表达式位置，且不给出所属声明。
     */
    @Test
    fun classifiesExpressionCodeFragment() {
        val host = parse(
            """
            package sample.fragments

            func host(): Int64 {
                1
            }
            """.trimIndent(),
        )
        val fragment = CjPsiFactory.contextual(host).createExpressionCodeFragment("host()", host)
        val target = PsiTreeUtil.findChildrenOfType(fragment, CjSimpleNameExpression::class.java)
            .last { it.referencedName == "host" }

        val context = CompletionPositionContexts.classify(target)
        assertEquals(CompletionPositionKind.CODE_FRAGMENT_EXPRESSION, context.kind)
        assertNull(context.declaration, "片段表达式没有所属声明")
        assertNull(context.receiverExpression, "片段表达式不是成员访问位置")
    }

    /**
     * 块片段内部归为片段块位置。
     *
     * 片段里带 `let` 时必须仍然是片段形态——这正是 3.9 的验收点：
     * 片段内部也有块，若按普通块位置处理，片段就退化成函数体位置，
     * 丢掉「作用域只来自片段自身上下文」这一事实。
     */
    @Test
    fun classifiesBlockCodeFragment() {
        val host = parse(
            """
            package sample.fragments

            func host(): Int64 {
                1
            }
            """.trimIndent(),
        )
        val fragment = CjPsiFactory.contextual(host)
            .createBlockCodeFragment("let local = 1\nhost()", host)
        val target = PsiTreeUtil.findChildrenOfType(fragment, CjSimpleNameExpression::class.java)
            .last { it.referencedName == "host" }

        val context = CompletionPositionContexts.classify(target)
        assertEquals(CompletionPositionKind.CODE_FRAGMENT_BLOCK, context.kind)
        assertNull(context.receiverExpression, "片段块不是成员访问位置")
    }

    /**
     * 反例：普通文件里的块位置不得被误判成片段位置。
     */
    @Test
    fun doesNotClassifyOrdinaryFileAsFragment() {
        val file = parse(
            """
            package sample.fragments

            func ordinary(): Int64 {
                let local = 1
                local
            }
            """.trimIndent(),
        )

        val context = CompletionPositionContexts.classify(file.lastReference("local"))
        assertEquals(CompletionPositionKind.FUNCTION_BODY, context.kind)
    }

    /**
     * 方括号属性是任意合法 token 序列，内容不必构成普通表达式。
     */
    @Test
    fun macroAttributeTokensAreClassifiedAsMacroTokens() {
        val sources =
            listOf(
                "var generated = @Transform[<caret>value Foo](1)",
                "var generated = @Transform[<caret>value](1)",
                "var generated = @Transform[1+<caret>2](3)",
                "var generated = @Transform[(<caret>value](1)",
            )
        for (source in sources) {
            assertMacroTokenPosition(parseAtCaret(source), source)
        }
    }

    /**
     * 圆括号输入同样由官方 parser 收集为 token；看起来像表达式或声明也不改变输入类别。
     */
    @Test
    fun parenthesizedMacroInputsAreClassifiedAsMacroTokens() {
        val sources =
            listOf(
                "var generated = @Transform(<caret>value Foo)",
                "var generated = @Transform[public](<caret>value)",
                "var generated = @Transform(1 + <caret>value)",
                "var generated = @Transform(value.<caret>member)",
                "@Transform(func generated(): <caret>Foo { return value })",
                "var generated = @Transform([<caret>value)",
            )
        for (source in sources) {
            assertMacroTokenPosition(parseAtCaret(source), source)
        }
    }

    /**
     * 编辑中的不完整分隔符不应把尚未闭合的 token 输入降为普通语义位置。
     */
    @Test
    fun incompleteMacroDelimitersRemainMacroTokens() {
        val sources =
            listOf(
                "var generated = @Transform[<caret>value Foo",
                "var generated = @Transform(<caret>value Foo",
                "var generated = @Transform((<caret>value)",
                "var generated = @Transform[public](<caret>value",
            )
        for (source in sources) {
            assertMacroTokenPosition(parseAtCaret(source), source)
        }
    }

    /**
     * 无括号声明输入经过 ParseDecl，其初始化表达式仍是普通表达式位置。
     */
    @Test
    fun unparenthesizedMacroDeclarationInitializerRemainsExpression() {
        for (invocation in listOf("@Transform", "@Transform[public]")) {
            val file = parse(MACRO_DECLARATION_INPUT_FILE.replace("@Transform[public]", invocation))
            val reference = file.lastReference("value")
            val context = CompletionPositionContexts.classify(reference)

            assertEquals(CompletionPositionKind.EXPRESSION, context.kind, invocation)
            assertNotNull(context.declaration, "声明输入的初始化表达式必须保留所属声明")
            val declaration = context.declaration as CjPatternVariable
            kotlin.test.assertSame(PsiTreeUtil.getParentOfType(reference, CjPatternVariable::class.java), declaration)
            // 模式容器可以包含多个绑定；名称属于模式节点，不属于容器。
            assertEquals("generated", (declaration.pattern as PsiNameIdentifierOwner).name)
            assertNull(context.receiverExpression)
        }
    }

    /**
     * 属性 token 区域不能覆盖其后无括号声明输入的类型引用。
     */
    @Test
    fun unparenthesizedMacroDeclarationTypeRemainsType() {
        for (invocation in listOf("@Transform", "@Transform[public]")) {
            val file = parse(MACRO_DECLARATION_INPUT_FILE.replace("@Transform[public]", invocation))
            val reference = file.lastReference("Foo")
            val context = CompletionPositionContexts.classify(reference)

            assertEquals(CompletionPositionKind.TYPE, context.kind, invocation)
            assertNotNull(context.declaration, "声明输入的类型引用必须保留所属声明")
            val declaration = context.declaration as CjPatternVariable
            kotlin.test.assertSame(PsiTreeUtil.getParentOfType(reference, CjPatternVariable::class.java), declaration)
            assertEquals("generated", (declaration.pattern as PsiNameIdentifierOwner).name)
            assertNull(context.receiverExpression)
        }
    }

    /**
     * 无括号函数声明输入的函数体与返回类型各自保持普通 AST 分类。
     */
    @Test
    fun unparenthesizedMacroFunctionInputRetainsOrdinaryAstContexts() {
        val file =
            parse(
                """
                class Foo {}

                @Transform[public]
                func use(value: Foo): Foo {
                    return value
                }
                """.trimIndent(),
            )

        assertEquals(
            CompletionPositionKind.FUNCTION_BODY,
            CompletionPositionContexts.classify(file.lastReference("value")).kind,
        )
        assertEquals(
            CompletionPositionKind.TYPE,
            CompletionPositionContexts.classify(file.lastReference("Foo")).kind,
        )
    }

    /**
     * token 边界优先于块片段分类；完整调用后的普通语句仍由片段规则处理。
     */
    @Test
    fun macroTokensTakePrecedenceOverBlockCodeFragment() {
        val host = parse("func host(): Int64 { return 1 }")
        val sources =
            listOf(
                "let generated = @Transform[<caret>value Foo](1)",
                "let generated = @Transform(<caret>value Foo)",
                "let generated = @Transform[<caret>value Foo",
                "let generated = @Transform(<caret>value Foo",
            )
        for (source in sources) {
            val fragment =
                CjPsiFactory
                    .contextual(host)
                    .createBlockCodeFragment(source.replace(CARET, ""), host)
            val position =
                requireNotNull(fragment.findElementAt(source.indexOf(CARET))) {
                    "块片段中的 token 位置必须存在：$source"
                }
            assertMacroTokenPosition(position, source)
        }

        val fragment =
            CjPsiFactory
                .contextual(host)
                .createBlockCodeFragment("let generated = @Transform(value)\ngenerated", host)
        val ordinaryReference =
            PsiTreeUtil
                .findChildrenOfType(fragment, CjSimpleNameExpression::class.java)
                .last { it.referencedName == "generated" }
        assertEquals(
            CompletionPositionKind.CODE_FRAGMENT_BLOCK,
            CompletionPositionContexts.classify(ordinaryReference).kind,
            "宏 token 输入之外的普通引用仍属于块片段",
        )
    }

    /**
     * 宏定义体是普通代码块，Tokens 形参的引用不能被误判为宏调用的 token 输入。
     */
    @Test
    fun macroDefinitionBodyRetainsOrdinaryFunctionSemantics() {
        val file =
            parse(
                """
                macro package sample.macros

                import std.ast.*

                public macro Transform(attrTokens: Tokens, inputTokens: Tokens): Tokens {
                    return attrTokens + inputTokens
                }
                """.trimIndent(),
            )
        for (name in listOf("attrTokens", "inputTokens")) {
            val context = CompletionPositionContexts.classify(file.lastReference(name))
            assertEquals(CompletionPositionKind.FUNCTION_BODY, context.kind, name)
            assertNotNull(context.declaration, "宏定义体的普通引用必须保留所属声明")
            assertEquals("Transform", (context.declaration as CjNamedDeclaration).name)
            assertNull(context.receiverExpression)
        }
    }

    /**
     * 以光标标记定位原始叶子，避免测试依赖 token 输入内部存在普通表达式 PSI。
     */
    private fun parseAtCaret(source: String): PsiElement {
        val offset = source.indexOf(CARET)
        require(offset >= 0 && offset == source.lastIndexOf(CARET)) { "源码必须含一个光标标记" }
        return requireNotNull(parse(source.replace(CARET, "")).findElementAt(offset)) {
            "光标处必须存在 token 叶子：$source"
        }
    }

    /**
     * 不透明 token 内容不建立成员访问接收者，即使文本形似普通代码。
     */
    private fun assertMacroTokenPosition(
        position: PsiElement,
        description: String,
    ) {
        val context = CompletionPositionContexts.classify(position)
        assertEquals(CompletionPositionKind.MACRO_TOKENS, context.kind, description)
        assertNull(context.receiverExpression, description)
    }
}

/**
 * 官方无括号声明输入语法；属性只占 []，其后的声明保留普通 AST。
 */
private val MACRO_DECLARATION_INPUT_FILE =
    """
    package sample.macros

    class Foo {}
    var value: Foo = Foo()

    @Transform[public]
    var generated: Foo = value
    """.trimIndent()

private const val CARET = "<caret>"

/**
 * 取得最后一个引用指定名字的表达式。
 */
private fun CjFile.lastReference(name: String): CjSimpleNameExpression =
    PsiTreeUtil.findChildrenOfType(this, CjSimpleNameExpression::class.java).last { it.referencedName == name }
