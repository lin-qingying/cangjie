package org.cangnova.cangjie.analysis.api.cfir.test

import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.components.CaDiagnosticCheckerFilter
import org.cangnova.cangjie.analysis.api.diagnostics.CaSeverity
import org.cangnova.cangjie.analysis.api.projectStructure.CaModuleProvider
import org.cangnova.cangjie.analysis.api.resolution.CaErrorCallInfo
import org.cangnova.cangjie.analysis.api.resolution.successfulFunctionCallOrNull
import org.cangnova.cangjie.analysis.api.restoreType
import org.cangnova.cangjie.analysis.api.standalone.cfir.test.configurators.CaCfirStandaloneAnalysisApiTestConfigurator
import org.cangnova.cangjie.analysis.api.symbols.name
import org.cangnova.cangjie.analysis.api.types.CaType
import org.cangnova.cangjie.analysis.api.types.CaTypePointer
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfir
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getResolutionFacade
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.psi.CjCallExpression
import org.cangnova.cangjie.psi.CjExpressionCodeFragment
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjSimpleNameExpression
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 独立验证 rename 候选使用的正式片段解析与类型指针恢复，诊断输出用于定位空候选的首个偏差。
 * 片段保留真实调用实参和原始引用上下文，不修改生产 factory 或放宽候选适用性。
 */
@OptIn(CaExperimentalApi::class, org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)
class UnresolvedReferenceFragmentAnalysisTest :
    AbstractAnalysisApiExecutionTest("code-insight/code-actions/testData/fixes/unresolvedReferenceFragment") {
    override val configurator = CaCfirStandaloneAnalysisApiTestConfigurator

    @Test
    fun compatibleInt64CallFragmentResolvesAndRestoresItsReturnType(file: CjFile) {
        assertCallFragment(file, "takeInt")
    }

    @Test
    fun genericCallFragmentInfersAndRestoresItsReturnType(file: CjFile) {
        assertCallFragment(file, "id")
    }

    @Test
    fun importedCallableFragmentUsesRealImportDirectives(file: CjFile) {
        assertCallFragment(file, "helper", "lib.helper")
    }

    private fun assertCallFragment(
        file: CjFile,
        replacement: String,
        imports: String? = null,
    ) {
        val reference =
            PsiTreeUtil.findChildrenOfType(file, CjSimpleNameExpression::class.java).single { it.referencedName == "missing" }
        val originalCall = reference.parent as CjCallExpression
        val (fragment, sourceReport) =
            analyzeForTest(file) {
                CjExpressionCodeFragment(file.project, "fragment.cj", "$replacement(1)", imports, reference) to
                    "sourceContext: reference=${reference.javaClass.name}, parent=${originalCall.javaClass.name}, " +
                    "expected=${originalCall.expectedType?.presentation}, text=${originalCall.text}"
            }
        val result =
            analyzeForTest(fragment) {
                val content = requireNotNull(fragment.getContentElement())
                val diagnostics = fragment.collectDiagnostics(CaDiagnosticCheckerFilter.ONLY_COMMON_CHECKERS)
                val callInfo = content.resolveToCall()
                val module = CaModuleProvider.getModule(fragment.project, fragment, useSiteModule = null)
                val cfir = content.getOrBuildCfir(module.getResolutionFacade(fragment.project))
                val functionCall = callInfo?.successfulFunctionCallOrNull()
                val returnType = functionCall?.partiallyAppliedSymbol?.signature?.returnType
                val pointer = returnType?.createPointer()
                val report =
                    "$sourceReport\nfragment: contentClass=${content.javaClass.name}, text=${content.text}, " +
                        "callInfo=${callInfo?.javaClass?.name}, cfir=${cfir?.javaClass?.name}, " +
                        "callError=${(callInfo as? CaErrorCallInfo)?.diagnostic?.defaultMessage}, " +
                        "successfulCall=${functionCall?.javaClass?.name}, " +
                        "symbol=${functionCall?.partiallyAppliedSymbol?.signature?.symbol?.name?.asString()}, " +
                        "expressionType=${content.expressionType?.presentation}, " +
                        "returnType=${returnType?.presentation}, pointer=${pointer?.javaClass?.name}\n" +
                        diagnostics.joinToString("\n") { diagnostic ->
                            "diagnosticClass=${diagnostic.javaClass.name}, factory=${diagnostic.factoryName}, " +
                                "severity=${diagnostic.severity}, psi=${diagnostic.psi.text}, " +
                                "ranges=${diagnostic.textRanges}, message=${diagnostic.defaultMessage}"
                        }
                FragmentResult(
                    report,
                    pointer,
                    diagnostics.any { it.severity == CaSeverity.ERROR },
                    functionCall != null,
                )
            }
        val (restored, compatible, restorationReport) =
            analyzeForTest(file) {
                val actual = result.pointer?.let { restoreType(it) }
                val expected = originalCall.expectedType
                Triple(
                    actual != null,
                    actual != null && expected != null && actual.isSubTypeOf(expected),
                    "restored: actual=${actual?.presentation}, expected=${expected?.presentation}, " +
                        "pointer=${result.pointer?.javaClass?.name}",
                )
            }
        val report = result.report + "\n" + restorationReport
        assertFalse(result.hasErrors, report)
        assertTrue(result.hasSuccessfulCall, report)
        assertTrue(restored, report)
        assertTrue(compatible, report)
    }

    private data class FragmentResult(
        val report: String,
        val pointer: CaTypePointer<CaType>?,
        val hasErrors: Boolean,
        val hasSuccessfulCall: Boolean,
    )
}
