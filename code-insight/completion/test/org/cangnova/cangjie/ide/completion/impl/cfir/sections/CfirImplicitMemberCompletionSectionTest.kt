package org.cangnova.cangjie.ide.completion.impl.cfir.sections

import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.standalone.cfir.test.configurators.CaCfirStandaloneAnalysisApiTestConfigurator
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.ide.completion.api.CompletionItemKind
import org.cangnova.cangjie.ide.completion.api.lookup.CompletionOrigin
import org.cangnova.cangjie.ide.completion.impl.cfir.CfirCompletionService
import org.cangnova.cangjie.psi.CjFile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 隐式接收者与外围类型成员区段回归。
 *
 * 验证类方法体内的非限定补全包含当前类型属性/方法及继承字段，
 * 不为字段/属性插入括号，且在完整补全管线中稳定排在同名或同前缀顶层声明之前。
 */
@OptIn(CaExperimentalApi::class)
class CfirImplicitMemberCompletionSectionTest :
    AbstractAnalysisApiExecutionTest(
        "code-insight/completion/testData/sections",
    ) {
    override val configurator = CaCfirStandaloneAnalysisApiTestConfigurator

    @Test
    fun implicitMemberRanksAheadOfTopLevel(mainFile: CjFile) {
        val request = mainFile.requestAtReference("completionTarget", "cou")

        val implicitMembers = section.collectCandidates(request)
        val countMember = implicitMembers.singleOrNull { it.lookupString == "count" }
        assertTrue(countMember != null, "当前类属性 count 必须由隐式成员区段产出，实际 ${implicitMembers.lookupNames()}")
        assertEquals(CompletionItemKind.MEMBER, countMember!!.kind)
        assertEquals(CompletionOrigin.MEMBER, countMember.sort.origin)
        assertFalse(countMember.insertion.insertParenthesis, "属性候选不得要求插入括号")
        assertEquals(": Int64", countMember.tailText, "属性尾文本应为 `: Int64`")

        val all = CfirCompletionService().complete(request)
        val names = all.lookupNames()
        val countIndex = names.indexOf("count")
        val countOnesIndex = names.indexOf("countOnes")
        assertTrue(countIndex >= 0, "完整补全列表必须包含当前类属性 count，实际 $names")
        assertTrue(countOnesIndex >= 0, "完整补全列表应包含顶层函数 countOnes，实际 $names")
        assertTrue(
            countIndex < countOnesIndex,
            "当前类成员 count 必须排在顶层函数 countOnes 之前，实际顺序 $names",
        )
    }

    private val section = CfirImplicitMemberCompletionSection()
}
