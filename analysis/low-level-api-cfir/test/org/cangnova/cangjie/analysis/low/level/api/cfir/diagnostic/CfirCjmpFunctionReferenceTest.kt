package org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostic

import org.cangnova.cangjie.analysis.low.level.api.cfir.api.DiagnosticCheckerFilter
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.collectDiagnosticsForFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.configurators.analysisApiCfirSourceTestConfigurator
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolutionFacadeForTest
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.analysis.test.framework.projectStructure.CjTestModule
import org.cangnova.cangjie.analysis.test.framework.projectStructure.cjTestModuleStructure
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.expressions.CfirNamedAccessExpression
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.session.cjmpSettings
import org.cangnova.cangjie.cfir.unwrapSubstitutionOverrides
import org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.test.directives.CfirDiagnosticsDirectives
import org.cangnova.cangjie.test.services.TestServices
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

/** 仓颉普通名字函数值、成员函数值和 postponed 参数经真实 LL body 查询实际化。 */
class CfirCjmpFunctionReferenceTest :
    AbstractAnalysisApiExecutionTest(
        "analysis/low-level-api-cfir/testData/diagnostics/cjmpFunctionReferences",
    ) {
    override val configurator = analysisApiCfirSourceTestConfigurator(analyseInDependentSession = false)
    override val additionalDirectives = super.additionalDirectives + CfirDiagnosticsDirectives

    @Test
    fun functionValues(
        mainFile: CjFile,
        mainModule: CjTestModule,
        testServices: TestServices,
    ) {
        prepareModules(testServices)
        val facade = mainFile.getResolutionFacadeForTest()
        assertEquals(
            emptyList<String>(),
            mainFile.collectDiagnosticsForFile(facade, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS).map {
                it.factoryName
            },
        )
        val calleePsi = mainModule.cjFiles.single { it.name == "callee.cj" }
        val callee = calleePsi.getOrBuildCfirFile(calleePsi.getResolutionFacadeForTest())
        val specific = callee.declarations.filterIsInstance<CfirNamedFunction>().single()
        val member =
            callee.declarations
                .filterIsInstance<CfirExtend>()
                .single()
                .declarations
                .filterIsInstance<CfirNamedFunction>()
                .single()
        val accesses = references(mainFile)
        for ((name, target, count) in listOf(Triple("value", specific, 3), Triple("member", member, 2))) {
            val matching = accesses.filter { (it.calleeReference as? CfirNamedReference)?.name == Name.identifier(name) }
            assertEquals(count, matching.size, "顶层函数值覆盖 typed/inferred/postponed，成员覆盖 typed/postponed")
            matching.forEach { access ->
                val symbol = (access.calleeReference as CfirResolvedNamedReference).resolvedSymbol
                assertSame(target.symbol, (symbol.cfir as CfirCallableDeclaration).unwrapSubstitutionOverrides().symbol)
            }
        }
    }

    @Test
    fun unmatchedOverload(
        mainFile: CjFile,
        mainModule: CjTestModule,
        testServices: TestServices,
    ) {
        prepareModules(testServices)
        val facade = mainFile.getResolutionFacadeForTest()
        assertEquals(
            emptyList<String>(),
            mainFile.collectDiagnosticsForFile(facade, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS).map {
                it.factoryName
            },
        )
        val accesses = references(mainFile).filter { (it.calleeReference as? CfirNamedReference)?.name == Name.identifier("value") }
        assertEquals(2, accesses.size)
        val targets =
            accesses.map {
                ((it.calleeReference as CfirResolvedNamedReference).resolvedSymbol.cfir as CfirCallableDeclaration)
                    .unwrapSubstitutionOverrides()
            }
        assertEquals(listOf(true, false), targets.map { it.status.isSpecific })
        assertEquals(listOf(false, true), targets.map { it.status.isCommon })
    }

    @Test
    fun ambiguousFunctionValue(
        mainFile: CjFile,
        mainModule: CjTestModule,
        testServices: TestServices,
    ) {
        prepareModules(testServices)
        val diagnostics =
            mainFile.collectDiagnosticsForFile(
                mainFile.getResolutionFacadeForTest(),
                DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS,
            )
        assertEquals(listOf("CFIR_AMBIGUOUS_USE"), diagnostics.map { it.factoryName })
    }

    private fun prepareModules(testServices: TestServices) {
        for (module in testServices.cjTestModuleStructure.mainModules) {
            val file = module.cjFiles.first()
            val cfir = file.getOrBuildCfirFile(file.getResolutionFacadeForTest())
            assertEquals(
                module.testModule.directives[CfirDiagnosticsDirectives.CJMP_MODE].single(),
                cfir.moduleData.session.cjmpSettings.mode,
            )
        }
    }

    private fun references(file: CjFile): List<CfirNamedAccessExpression> =
        buildList {
            file.getOrBuildCfirFile(file.getResolutionFacadeForTest()).accept(
                object : CfirVisitorVoid() {
                    override fun visitElement(element: CfirElement) = element.acceptChildren(this)

                    override fun visitNamedAccessExpression(namedAccessExpression: CfirNamedAccessExpression) {
                        add(namedAccessExpression)
                        namedAccessExpression.acceptChildren(this)
                    }
                },
            )
        }
}
