package org.cangnova.cangjie.ide.completion.impl.cfir.sections

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.components.CaMacroExpansionMapping
import org.cangnova.cangjie.analysis.api.components.CaMacroExpansionReliability
import org.cangnova.cangjie.analysis.api.standalone.cfir.test.configurators.CaCfirStandaloneAnalysisApiTestConfigurator
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.ide.completion.api.CompletionSnapshot
import org.cangnova.cangjie.ide.completion.impl.cfir.CfirCompletionService
import org.cangnova.cangjie.ide.completion.impl.shared.CompletionSection
import org.cangnova.cangjie.ide.completion.impl.shared.context.CompletionPositionContexts
import org.cangnova.cangjie.ide.completion.impl.shared.context.CompletionPositionKind
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjMacroAttr
import org.cangnova.cangjie.psi.CjPsiFactory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 宏 token 位置的**上下文分流**。
 *
 * 分流要证明的是「不该给的一个都不给」：宏 token 序列里没有可解析的代码上下文，
 * 任何语义候选（局部、成员、顶层、索引）在那里都是噪音；更不能退化成词补全或
 * 全工作区扫描。同时区段在非仓颉 PSI 的叶子上**不得抛异常**——一个没做位置守卫的
 * 区段在这里抛异常，表现就是「在宏里补全整条管线崩掉」。
 */
@OptIn(CaExperimentalApi::class)
class CfirMacroTokenPositionTest : AbstractAnalysisApiExecutionTest(
    "code-insight/completion/testData/sections",
) {
    override val configurator = CaCfirStandaloneAnalysisApiTestConfigurator

    /**
     * 位置分类确为 `MACRO_TOKENS`，且**每个**区段都返回空且不抛异常。
     */
    @Test
    fun macroTokenPositionYieldsNoSemanticCandidates(macroTokenPositionYieldsNoSemanticCandidates: CjFile) {
        val host = macroTokenPositionYieldsNoSemanticCandidates
        val sections = CfirCompletionService.createSections()
        assertEquals(11, sections.size, "必须覆盖生产默认注册的全部十一个区段")
        assertTrue(
            sections.any { it.id == CfirImportAndPackageCompletionSection.ID },
            "全区段断言必须包含 importAndPackage",
        )
        assertTrue(
            sections.any { it.id == CfirImplicitMemberCompletionSection.ID },
            "全区段断言必须包含 implicitMember",
        )
        assertTrue(
            sections.any { it.id == CfirDeclarationSuggestionCompletionSection.ID },
            "全区段断言必须包含 declarationSuggestion",
        )
        assertNoSemanticCandidates(host, macroTokenLeaf(host), sections, "原有方括号属性夹具")

        // 官方 ParseMacroCallTokens 对 [] 和 () 都收集 token；缺少闭合分隔符仍处于输入区域。
        // 显式提供普通 value/Foo 声明，防止空作用域让语义候选泄漏测试虚假通过。
        val factory = CjPsiFactory.contextual(host)
        for ((description, input) in TOKEN_INPUTS) {
            val source = "$TOKEN_SCOPE\n$input"
            val file = factory.createFile(source.replace(CARET, ""))
            val position =
                requireNotNull(file.findElementAt(source.indexOf(CARET))) {
                    "$description 的 token 位置必须存在"
                }
            assertNoSemanticCandidates(file, position, sections, description)

            // 同一个 token 输入放进块片段，不能先被 CODE_FRAGMENT_BLOCK 分支认走。
            val fragmentSource = "let value = 1\n$input"
            val fragment = factory.createBlockCodeFragment(fragmentSource.replace(CARET, ""), host)
            val fragmentPosition =
                requireNotNull(fragment.findElementAt(fragmentSource.indexOf(CARET))) {
                    "块片段中 $description 的 token 位置必须存在"
                }
            assertNoSemanticCandidates(fragment, fragmentPosition, sections, "块片段：$description")
        }
    }

    /**
     * 原始 token 叶子负责位置分类，所在文件负责请求承载；逐一执行生产注册区段。
     */
    private fun assertNoSemanticCandidates(
        file: CjFile,
        position: PsiElement,
        sections: List<CompletionSection>,
        description: String,
    ) {
        val context = CompletionPositionContexts.classify(position)
        assertEquals(CompletionPositionKind.MACRO_TOKENS, context.kind, description)
        val request = TestCompletionRequest(position = file, prefix = "", positionElement = position)
        val offending = linkedMapOf<String, List<CompletionSnapshot>>()
        for (section in sections) {
            val candidates = section.collectCandidates(request)
            if (candidates.isNotEmpty()) offending[section.id] = candidates
        }
        assertTrue(
            offending.isEmpty(),
            "$description 不得产出语义候选，实际 ${offending.mapValues { (_, v) -> v.map { it.lookupString } }}",
        )
    }

    /**
     * 宏 token 位置的**映射结论**与**候选来源**必须同时成立。
     *
     * 变更 `macro-expansion-source-mapping` 的 3.1 要求：位置在**可靠展开**的内容内时，
     * 候选来源限定为「展开自身可见的名字 + 宏调用处作用域」——也就是**与展开无关的工作区名字禁止出现**。
     *
     * 本用例把两件事钉在一起：
     * 1. 映射查询确实把这个位置判为「落在可靠展开面内」（不是「无展开」）；
     * 2. 候选集合里确实没有索引/工作区来源的名字。
     *
     * 只验其一都会得出错误的结论：只看 ① 会以为「映射已就绪但没人消费」，
     * 只看 ② 会把「位置分流挡掉了」误当成「按映射收紧生效了」。
     */
    @Test
    fun macroTokenPositionIsInsideReliableExpansion(
        macroTokenPositionIsInsideReliableExpansion: CjFile,
    ) {
        val file = macroTokenPositionIsInsideReliableExpansion
        val position = macroTokenLeaf(file)
        val offset = position.textRange.startOffset

        lateinit var mapping: CaMacroExpansionMapping
        analyzeForTest(file) { mapping = macroExpansionMappingAt(file, offset) }

        val inside = mapping as? CaMacroExpansionMapping.Inside
            ?: error("宏 token 位置必须落在展开面内，实际是 $mapping")
        assertEquals(
            CaMacroExpansionReliability.RELIABLE,
            inside.reliability,
            "顶层宏调用没有父边，通道不存在歧义，可靠性必须是「可靠」",
        )

        // 位置分流与映射结论是两件事：这里分别断言，避免任一条坏了另一条替它背锅。
        assertEquals(
            CompletionPositionKind.MACRO_TOKENS,
            CompletionPositionContexts.classify(position).kind,
            "夹具必须落在属性宏的 token 输入里",
        )
        val indexCandidates = CfirIndexCompletionSection().collectCandidates(
            TestCompletionRequest(
                position = file,
                prefix = "",
                positionElement = position,
            ),
        )
        assertTrue(
            indexCandidates.isEmpty(),
            "可靠展开内不得出现工作区来源的名字，实际 ${indexCandidates.map { it.lookupString }}",
        )
    }

    /**
     * 取属性宏方括号内的叶子。
     *
     * `CjMacroAttr` 的内容不是仓颉 PSI（就是 token 序列），因此这里刻意不假设叶子类型，
     * 与产品路径上 `positionElement` 承载原始叶子的语义一致。
     */
    private fun macroTokenLeaf(file: CjFile): PsiElement {
        val attr = PsiTreeUtil.findChildrenOfType(file, CjMacroAttr::class.java).first()
            ?: error("夹具必须含属性宏的方括号输入")
        return attr.findElementAt(1) ?: error("方括号内必须存在叶子元素")
    }

    companion object {
        private const val CARET = "<caret>"

        /**
         * 合法 token 序列可以不构成表达式；未闭合案例只验证编辑中的位置边界。
         */
        private val TOKEN_INPUTS =
            listOf(
                "方括号属性" to "var generated = @Transform[<caret>value Foo](1)",
                "形似表达式的方括号属性" to "var generated = @Transform[<caret>value](1)",
                "圆括号输入" to "var generated = @Transform(<caret>value Foo)",
                "形似表达式的圆括号输入" to "var generated = @Transform(<caret>value)",
                "形似成员访问的圆括号输入" to "var generated = @Transform(value.<caret>member)",
                "形似声明类型的圆括号输入" to "@Transform(func generated(): <caret>Foo { return value })",
                "属性中不匹配的圆括号 token" to "var generated = @Transform[(<caret>value](1)",
                "输入中不匹配的方括号 token" to "var generated = @Transform([<caret>value)",
                "未闭合方括号属性" to "var generated = @Transform[<caret>value Foo",
                "未闭合圆括号输入" to "var generated = @Transform(<caret>value Foo",
                "未闭合外层圆括号输入" to "var generated = @Transform((<caret>value)",
            )

        private val TOKEN_SCOPE =
            """
            package completion.sections

            class Foo {}
            var value: Int64 = 1
            """.trimIndent()
    }
}
