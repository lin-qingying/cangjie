@file:OptIn(
    org.cangnova.cangjie.analysis.api.CaPlatformInterface::class,
    org.cangnova.cangjie.cfir.CfirImplementationDetail::class,
)

package org.cangnova.cangjie.analysis.low.level.api.cfir.file.builder

import com.intellij.openapi.command.WriteCommandAction
import org.cangnova.cangjie.analysis.api.platform.modification.CaElementModificationType
import org.cangnova.cangjie.analysis.api.platform.modification.CaSourceModificationLocality
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfir
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.resolveToCfirSymbol
import org.cangnova.cangjie.analysis.low.level.api.cfir.file.structure.LLCfirDeclarationModificationService
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.configurators.analysisApiCfirModifiablePsiSourceTestConfigurator
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolutionFacadeForTest
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.parsing.compilationParsingResultOrNull
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjPsiFactory
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 原始编辑文件、编译目标 PSI 与缓存的共同代次通过正式块内失效协议整体迁移。 */
class SourceCompilationLifecycleTest :
    AbstractAnalysisApiExecutionTest("analysis/low-level-api-cfir/testData/sourceCompilationLifecycle") {
    override val configurator = analysisApiCfirModifiablePsiSourceTestConfigurator(analyseInDependentSession = false)

    /** 旧 target 仍可确定模块归属，但必须取消语义查询，不能重新发布退休产品。 */
    @Test
    fun retiredTargetCannotPublishAfterBodyEdit(mainFile: CjFile) {
        val compute = mainFile.declarations.filterIsInstance<CjNamedFunction>().single { it.name == "compute" }
        val untouched = mainFile.declarations.filterIsInstance<CjNamedFunction>().single { it.name == "untouched" }
        val facade = mainFile.getResolutionFacadeForTest()
        val module = facade.moduleProvider.getModule(mainFile)
        val file = mainFile.getOrBuildCfirFile(facade)
        val symbol = compute.resolveToCfirSymbol(facade, CfirResolvePhase.BODY_RESOLVE)
        val untouchedSymbol = untouched.resolveToCfirSymbol(facade, CfirResolvePhase.BODY_RESOLVE)
        val oldTarget = file.psi as CjFile
        val oldProduct = requireNotNull(oldTarget.compilationParsingResultOrNull())
        val oldCompute = oldTarget.declarations.filterIsInstance<CjNamedFunction>().single { it.name == "compute" }
        assertSame(mainFile, oldProduct.originFile)
        assertSame(symbol.cfir, oldCompute.getOrBuildCfir(facade))

        val service = LLCfirDeclarationModificationService.getInstance(mainFile.project)
        val replacement =
            requireNotNull(
                CjPsiFactory(mainFile.project).createFunction("func replacement() { return 42 }").bodyExpression,
            )
        lateinit var locality: CaSourceModificationLocality
        WriteCommandAction.runWriteCommandAction(mainFile.project) {
            val body = requireNotNull(compute.bodyExpression).replace(replacement)
            locality = service.detectLocality(body, CaElementModificationType.Unknown)
            service.handleInvalidation(body, locality)
            service.flushDeferredModifications()
        }
        assertTrue(locality is CaSourceModificationLocality.InBlock)
        val currentFacade = mainFile.getResolutionFacadeForTest()
        val currentFile = mainFile.getOrBuildCfirFile(currentFacade)
        val currentTarget = currentFile.psi as CjFile
        val currentProduct = requireNotNull(currentTarget.compilationParsingResultOrNull())
        assertSame(facade.useSiteCfirSession, currentFacade.useSiteCfirSession)
        assertSame(file, currentFile)
        assertNotSame(oldTarget, currentTarget)
        assertNotSame(oldProduct, currentProduct)
        assertSame(mainFile, currentProduct.originFile)

        assertSame(module, currentFacade.moduleProvider.getModule(oldTarget))
        assertSame(module, currentFacade.moduleProvider.getModule(oldCompute))
        assertThrows(LLCfirSourcePsiInvalidatedException::class.java) { oldCompute.getOrBuildCfir(currentFacade) }
        assertThrows(LLCfirSourcePsiInvalidatedException::class.java) { oldTarget.getOrBuildCfirFile(currentFacade) }

        assertSame(symbol, compute.resolveToCfirSymbol(currentFacade, CfirResolvePhase.BODY_RESOLVE))
        assertSame(untouchedSymbol, untouched.resolveToCfirSymbol(currentFacade, CfirResolvePhase.BODY_RESOLVE))
        assertSame(currentFile, mainFile.getOrBuildCfirFile(currentFacade))
        assertSame(currentTarget, currentFile.psi, "旧 target 查询取消后不能覆盖当前文件来源")
        assertSame(currentProduct, currentTarget.compilationParsingResultOrNull())
        currentProduct.requireConsistentInput()
    }
}
