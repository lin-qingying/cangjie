@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

package org.cangnova.cangjie.analysis.low.level.api.cfir.file.structure

import com.intellij.mock.MockProject
import com.intellij.openapi.command.WriteCommandAction
import org.cangnova.cangjie.analysis.api.platform.modification.CaElementModificationType
import org.cangnova.cangjie.analysis.api.platform.modification.CaSourceModificationLocality
import org.cangnova.cangjie.analysis.api.standalone.projectStructure.AnalysisApiServiceRegistrar
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.DiagnosticCheckerFilter
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.collectDiagnosticsForFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getDiagnostics
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.DiagnosticCollectionFailures
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirSession
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirSessionConfigurator
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.configurators.analysisApiCfirModifiablePsiSourceTestConfigurator
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolutionFacadeForTest
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolvableSessionForTest
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.analysis.test.framework.projectStructure.CjTestModule
import org.cangnova.cangjie.analysis.test.framework.projectStructure.cjTestModuleStructure
import org.cangnova.cangjie.analysis.test.framework.test.configurators.AnalysisApiTestServiceRegistrar
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.diagnostics.CjPsiDiagnostic
import org.cangnova.cangjie.cfir.expressions.CfirLazyBlock
import org.cangnova.cangjie.cfir.session.CfirPackageCompilationSettingsComponent
import org.cangnova.cangjie.cfir.session.noSubPackage
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjPsiFactory
import org.cangnova.cangjie.test.directives.CfirDiagnosticsDirectives
import org.cangnova.cangjie.test.services.TestServices
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 官方未使用导入在 PostTypeCheck 中消费完整引用图；IDE 文件头常规诊断不得提前消费惰性正文。
 * 使用源码包隔离导入目标，覆盖顶层函数、类成员及 extend 成员，不依赖本机标准库安装。
 */
class CfirLazyUnusedImportDiagnosticsTest :
    AbstractAnalysisApiExecutionTest(
        "analysis/low-level-api-cfir/testData/lazyUnusedImportDiagnostics",
    ) {
    override val configurator = analysisApiCfirModifiablePsiSourceTestConfigurator(analyseInDependentSession = false)

    override val additionalServiceRegistrars: List<AnalysisApiServiceRegistrar<TestServices>>
        get() = super.additionalServiceRegistrars + PackageCompilationSettingsRegistrar

    /** 文件头 common 查询保留所有独立正文的惰性；extra 查询只报告完整文件中真实未使用的导入。 */
    @Test
    fun fileHeaderDiagnosticsKeepBodiesLazyUntilExtendedChecks(mainFile: CjFile) {
        val facade = mainFile.getResolutionFacadeForTest()
        val cfirFile = mainFile.getOrBuildCfirFile(facade)
        val top = cfirFile.declarations.filterIsInstance<CfirNamedFunction>().single()
        val owner = cfirFile.declarations.filterIsInstance<CfirClass>().single()
        val member = owner.declarations.filterIsInstance<CfirNamedFunction>().single()
        val extend = cfirFile.declarations.filterIsInstance<CfirExtend>().single()
        val extendMember = extend.declarations.filterIsInstance<CfirNamedFunction>().single()
        val bodies = listOf(top, member, extendMember)

        for (item in mainFile.importDirectives.flatMap { it.importItems }) {
            val common = item.getDiagnostics(facade, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS)
            assertTrue(common.isEmpty(), "有效导入头不得依赖正文产生诊断：${common.map { it.factoryName }}")
        }
        bodies.forEach { function ->
            assertTrue(function.resolvePhase < CfirResolvePhase.BODY_RESOLVE, "${function.name} 被文件头查询提前解析")
            assertTrue(function.body is CfirLazyBlock, "${function.name} 的视口外正文必须仍是 CfirLazyBlock")
        }

        val unused = unusedImports(mainFile)
        assertEquals(listOf("sample.unused.*"), unused.map { it.psiElement.text })
        bodies.forEach { function ->
            assertEquals(CfirResolvePhase.BODY_RESOLVE, function.resolvePhase)
            assertFalse(function.body is CfirLazyBlock, "全文件扩展检查必须解析 ${function.name} 的正文")
        }
        assertEquals(unused.map { it.textRanges }, unusedImports(mainFile).map { it.textRanges })
    }

    /** 已缓存的文件级 extra 结果在局部正文用→未用→用时必须重新判定，同时保留原模块会话。 */
    @Test
    fun unusedImportsFollowLocalBodyReplacement(mainFile: CjFile) {
        val session = mainFile.getResolvableSessionForTest()
        val function = mainFile.declarations.filterIsInstance<CjNamedFunction>().single()
        assertTrue(unusedImports(mainFile).isEmpty())

        replaceBody(mainFile, function, "{ return 0 }")
        assertSame(session, mainFile.getResolvableSessionForTest())
        val unused = unusedImports(mainFile)
        assertEquals(listOf("sample.convert.*"), unused.map { it.psiElement.text })
        assertSame(mainFile, unused.single().psiFile)
        assertEquals(unused.map { it.textRanges }, unusedImports(mainFile).map { it.textRanges })

        replaceBody(mainFile, function, "{ return parse() }")
        assertSame(session, mainFile.getResolvableSessionForTest())
        assertTrue(unusedImports(mainFile).isEmpty(), "重新使用导入后不得复用上一代 UNUSED_IMPORT")
    }

    /** internal import 按包统计正文引用；同包另一文件的局部编辑必须使导入根的 extra 缓存失效。 */
    @Test
    fun packageVisibleImportsFollowSiblingFileBodyReplacement(
        mainFile: CjFile,
        mainModule: CjTestModule,
    ) {
        val importsFile = mainModule.cjFiles.single { it.name == "aImports.cj" }
        val session = mainFile.getResolvableSessionForTest()
        assertTrue(CfirDiagnosticsDirectives.NO_SUB_PKG in mainModule.testModule.directives)
        assertTrue(session.noSubPackage, "NO_SUB_PKG 必须配置生产 session 的包模式，不能依赖 internal import 豁免")
        val cfirFile = mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest())
        val cfirFunction = cfirFile.declarations.filterIsInstance<CfirNamedFunction>().single()
        val function = mainFile.declarations.filterIsInstance<CjNamedFunction>().single()
        val item =
            importsFile.importDirectives
                .single()
                .importItems
                .single()

        val common = item.getDiagnostics(importsFile.getResolutionFacadeForTest(), DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS)
        assertTrue(common.isEmpty(), "internal import 头应正常解析")
        assertTrue(cfirFunction.resolvePhase < CfirResolvePhase.BODY_RESOLVE)
        assertTrue(cfirFunction.body is CfirLazyBlock, "导入头 common 查询不得预热另一文件的正文")

        assertTrue(unusedImports(importsFile).isEmpty(), "同包另一文件的 parse 调用消费 internal import")
        assertEquals(CfirResolvePhase.BODY_RESOLVE, cfirFunction.resolvePhase)
        assertFalse(cfirFunction.body is CfirLazyBlock, "包级 import extra 查询必须解析另一文件的正文")

        replaceBody(mainFile, function, "{ return 0 }")
        assertSame(session, mainFile.getResolvableSessionForTest())
        val unused = unusedImports(importsFile)
        assertEquals(listOf("sample.convert.*"), unused.map { it.psiElement.text })
        assertSame(importsFile, unused.single().psiFile, "跨文件正文变化的 warning 必须仍落在原导入文件")
        assertEquals(unused.map { it.textRanges }, unusedImports(importsFile).map { it.textRanges })

        replaceBody(mainFile, function, "{ return parse() }")
        assertSame(session, mainFile.getResolvableSessionForTest())
        assertTrue(unusedImports(importsFile).isEmpty(), "恢复另一文件使用后不得保留导入根旧 warning")
    }

    private fun unusedImports(mainFile: CjFile): List<CjPsiDiagnostic> {
        val diagnostics =
            mainFile.collectDiagnosticsForFile(
                mainFile.getResolutionFacadeForTest(),
                DiagnosticCheckerFilter.ONLY_EXTRA_CHECKERS,
            )
        val failures = DiagnosticCollectionFailures.drain()
        assertTrue(failures.isEmpty(), failures.joinToString("\n") { it.stackTraceToString() })
        return diagnostics.filter { it.factoryName == CfirErrors.UNUSED_IMPORT.name }
    }

    /** 通过生产块内修改协议提交替换，不能靠重新创建测试项目丢弃文件级诊断缓存。 */
    private fun replaceBody(
        mainFile: CjFile,
        function: CjNamedFunction,
        bodyText: String,
    ) {
        val service = LLCfirDeclarationModificationService.getInstance(mainFile.project)
        WriteCommandAction.runWriteCommandAction(mainFile.project) {
            val replacement = CjPsiFactory(mainFile.project).createFunction("func replacement(): Int64 $bodyText")
            val body = requireNotNull(function.bodyExpression).replace(requireNotNull(replacement.bodyExpression))
            val locality = service.detectLocality(body, CaElementModificationType.Unknown)
            assertTrue(locality is CaSourceModificationLocality.InBlock)
            service.handleInvalidation(body, locality)
            service.flushDeferredModifications()
        }
    }

    /** CLI 的 NO_SUB_PKG 指令在本测试映射到同一个生产包配置组件，未标记的测试保持原模式。 */
    private object PackageCompilationSettingsRegistrar : AnalysisApiTestServiceRegistrar() {
        override fun registerProjectExtensionPoints(
            project: MockProject,
            testServices: TestServices,
        ) {
            LLCfirSessionConfigurator.registerExtensionPoint(project)
        }

        override fun registerProjectServices(
            project: MockProject,
            testServices: TestServices,
        ) {
            LLCfirSessionConfigurator.registerExtension(
                project,
                object : LLCfirSessionConfigurator {
                    override fun configure(session: LLCfirSession) {
                        val module =
                            testServices.cjTestModuleStructure.mainModules
                                .singleOrNull { it.caModule === session.caModule } ?: return
                        if (CfirDiagnosticsDirectives.NO_SUB_PKG in module.testModule.directives) {
                            session.register(
                                CfirPackageCompilationSettingsComponent::class,
                                CfirPackageCompilationSettingsComponent(noSubPackage = true),
                            )
                        }
                    }
                },
            )
        }
    }
}
