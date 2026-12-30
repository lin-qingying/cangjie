package org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostic

import org.cangnova.cangjie.analysis.low.level.api.cfir.api.DiagnosticCheckerFilter
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.collectDiagnosticsForFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.DiagnosticCollectionFailures
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.configurators.analysisApiCfirSourceTestConfigurator
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolutionFacadeForTest
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirFieldVariable
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirProperty
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.CfirResolvedDeclarationStatus
import org.cangnova.cangjie.cfir.expressions.CfirAssignment
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
import org.cangnova.cangjie.psi.CjFile
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 访问错误继续承载诊断，只有成功绑定的属性才生成访问器调用。
 * 官方 cjc 1.1.3 对同形 private/public 属性赋值分别报告访问错误和成功；
 * AfterTypeCheck.cpp:294–320 要求赋值及左值类型正确后才能进行 setter 脱糖。
 */
class CfirPropertyAccessorErrorTest :
    AbstractAnalysisApiExecutionTest(
        "analysis/low-level-api-cfir/testData/propertyAccessorError",
    ) {
    override val configurator = analysisApiCfirSourceTestConfigurator(analyseInDependentSession = false)

    @Test
    fun privatePropertyAssignmentKeepsVisibilityDiagnostic(mainFile: CjFile) {
        val diagnostics =
            mainFile.collectDiagnosticsForFile(
                mainFile.getResolutionFacadeForTest(),
                DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS,
            )
        val failures = DiagnosticCollectionFailures.drain()
        assertTrue(failures.isEmpty(), failures.joinToString("\n") { it.stackTraceToString() })
        assertTrue(
            diagnostics.any { it.factoryName == CfirErrors.INVALID_ACCESS_CONTROL.name },
            diagnostics.joinToString { it.factoryName },
        )
    }

    @Test
    fun publicPropertyAssignmentBindsItsDeclaredSetter(mainFile: CjFile) {
        assertPropertyAssignmentBindsItsDeclaredSetter(mainFile)
    }

    /** 官方 cjc 1.1.3 允许同包 helper 写入 protected mutable property。 */
    @Test
    fun samePackageProtectedPropertyAssignmentBindsItsDeclaredSetter(mainFile: CjFile) {
        assertPropertyAssignmentBindsItsDeclaredSetter(mainFile)
    }

    /** 官方 cjc 1.1.3 允许 var struct receiver 写入 public mutable property。 */
    @Test
    fun structPublicPropertyAssignmentBindsItsDeclaredSetter(mainFile: CjFile) {
        assertPropertyAssignmentBindsItsDeclaredSetter(mainFile)
    }

    /** 继承泛型父类字段在子类属性 getter 中被当作函数调用时，fake override 字段必须先完成 STATUS 解析且不得崩溃。 */
    @Test
    fun inheritedGenericFieldCallInPropertyGetter(mainFile: CjFile) {
        val facade = mainFile.getResolutionFacadeForTest()
        val cfirFile = mainFile.getOrBuildCfirFile(facade)
        val classes = cfirFile.declarations.filterIsInstance<CfirClassDeclaration>()
        val holder = classes.single { it.symbol.name.asString() == "Holder" }
        val meter = classes.single { it.symbol.name.asString() == "Meter" }
        val countProp = meter.declarations.filterIsInstance<CfirProperty>().single { it.name.asString() == "count" }
        val valueField = holder.declarations.filterIsInstance<CfirFieldVariable>().single { it.name.asString() == "value" }
        // 复现实机路径：先以 OnlyTarget 将 Holder/Meter 推进到 STATUS，再直接解析 Meter.count 的 BODY（不先解析 Holder.value）。
        holder.lazyResolveToPhase(CfirResolvePhase.STATUS)
        meter.lazyResolveToPhase(CfirResolvePhase.STATUS)
        countProp.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE)
        assertTrue(valueField.status is CfirResolvedDeclarationStatus, "继承字段在 fake override 前必须拥有已解析的 declaration status")

        val diagnostics =
            mainFile.collectDiagnosticsForFile(
                facade,
                DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS,
            )
        val failures = DiagnosticCollectionFailures.drain()
        assertTrue(failures.isEmpty(), failures.joinToString("\n") { it.stackTraceToString() })
        assertTrue(diagnostics.any { it.severity.isError }, diagnostics.joinToString { it.factoryName })
    }

    /** 合法赋值必须绑定声明自己的 setter，不能以跳过访问器解析来伪装为成功。 */
    private fun assertPropertyAssignmentBindsItsDeclaredSetter(mainFile: CjFile) {
        val facade = mainFile.getResolutionFacadeForTest()
        val diagnostics = mainFile.collectDiagnosticsForFile(facade, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS)
        val failures = DiagnosticCollectionFailures.drain()
        assertTrue(failures.isEmpty(), failures.joinToString("\n") { it.stackTraceToString() })
        assertTrue(diagnostics.none { it.severity.isError }, diagnostics.joinToString { it.factoryName })
        val file = mainFile.getOrBuildCfirFile(facade)
        val holder = file.declarations.filterIsInstance<CfirClassDeclaration>().single()
        val property = holder.declarations.filterIsInstance<CfirProperty>().single()
        val assign = file.declarations.filterIsInstance<CfirNamedFunction>().single()
        val assignment = requireNotNull(assign.body).statements.filterIsInstance<CfirAssignment>().single()
        val setterCall = requireNotNull(assignment.resolvedSetterCall)
        val reference = setterCall.calleeReference as CfirResolvedNamedReference
        assertSame(requireNotNull(property.setter).symbol, reference.resolvedSymbol)
    }
}
