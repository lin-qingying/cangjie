package org.cangnova.cangjie.ide.completion.impl.cfir.sections

import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.standalone.cfir.test.configurators.CaCfirStandaloneAnalysisApiTestConfigurator
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.ide.completion.impl.cfir.CfirCompletionService
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjSimpleNameExpression
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(CaExperimentalApi::class)
class CfirImportAndPackageCompletionSectionTest :
    AbstractAnalysisApiExecutionTest(
        "code-insight/completion/testData/sections",
    ) {
    override val configurator = CaCfirStandaloneAnalysisApiTestConfigurator

    @Test
    fun importSubpackageCompletion(importSubpackageCompletion: CjFile) {
        val file = importSubpackageCompletion
        val asSegment =
            PsiTreeUtil
                .findChildrenOfType(file, CjSimpleNameExpression::class.java)
                .single { it.referencedName == "asTarget" }
        val request =
            TestCompletionRequest(
                position = asSegment,
                positionElement = asSegment,
                prefix = "as",
            )
        val names = CfirCompletionService().complete(request).map { it.lookupString }.toSet()

        assertTrue("ast" in names, "import std.as 应补全直接子包 ast，实际 $names")
        assertFalse("arraySet" in names, "import std.as 不得混入全局作用域符号 arraySet，实际 $names")
        assertFalse("arraySize" in names, "import std.as 不得混入全局作用域符号 arraySize，实际 $names")
    }

    @Test
    fun packageQualifierMemberCompletion(packageQualifierMemberCompletion: CjFile) {
        val file = packageQualifierMemberCompletion
        val target =
            PsiTreeUtil
                .findChildrenOfType(file, CjSimpleNameExpression::class.java)
                .single { it.referencedName == "target" }
        val request =
            TestCompletionRequest(
                position = target,
                positionElement = target,
                prefix = "",
            )
        val names = CfirCompletionService().complete(request).map { it.lookupString }.toSet()

        assertTrue("println" in names, "core. 应补全 std.core 成员 println，实际 $names")
        assertFalse(
            names.any { it.startsWith("*operator_") },
            "补全结果绝对不能泄漏编译器内部运算符名，实际 ${names.filter { it.startsWith("*operator_") }}",
        )
    }
}
