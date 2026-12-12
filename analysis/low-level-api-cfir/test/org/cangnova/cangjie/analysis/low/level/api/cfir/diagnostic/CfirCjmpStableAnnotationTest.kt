package org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostic

import org.cangnova.cangjie.LanguageVersion
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.DiagnosticCheckerFilter
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.collectDiagnosticsForFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.configurators.analysisApiCfirSourceTestConfigurator
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolutionFacadeForTest
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.cfir.session.languageVersionSettings
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.test.directives.CfirDiagnosticsDirectives
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** 稳定 1.2.1 的前端语言身份与独立 CJMP/CFFI 注解诊断经真实 LL 会话验证。 */
class CfirCjmpStableAnnotationTest :
    AbstractAnalysisApiExecutionTest(
        "analysis/low-level-api-cfir/testData/diagnostics/cjmpStableAnnotations",
    ) {
    override val configurator = analysisApiCfirSourceTestConfigurator(analyseInDependentSession = false)
    override val additionalDirectives = super.additionalDirectives + CfirDiagnosticsDirectives

    @Test
    fun stableAnnotationOwners(mainFile: CjFile) {
        val facade = mainFile.getResolutionFacadeForTest()
        val file = mainFile.getOrBuildCfirFile(facade)
        assertEquals(LanguageVersion.CANGJIE_1_2_1, file.moduleData.session.languageVersionSettings.languageVersion)
        val diagnostics = mainFile.collectDiagnosticsForFile(facade, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS)
        assertEquals(
            listOf(
                "CFIR_COMMON_SPECIFIC_ANNOTATION_NOT_ALLOWED",
                "CFIR_COMMON_SPECIFIC_ANNOTATION_NOT_ALLOWED",
                "CFIR_ONLY_CFUNC_CAN_USE_ANNOTATION",
            ),
            diagnostics.map { it.factoryName }.sorted(),
        )
        val wrongConvention = diagnostics.filter { it.psiElement.text.contains("CallingConv") }
        assertEquals(2, wrongConvention.size, "CJMP 禁止与 CFFI owner 检查必须独立报告")
    }
}
