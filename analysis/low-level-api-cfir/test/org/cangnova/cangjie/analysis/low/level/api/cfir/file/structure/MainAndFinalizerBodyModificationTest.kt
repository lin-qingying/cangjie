@file:OptIn(
    org.cangnova.cangjie.analysis.api.CaPlatformInterface::class,
    org.cangnova.cangjie.cfir.CfirImplementationDetail::class,
)

package org.cangnova.cangjie.analysis.low.level.api.cfir.file.structure

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.api.platform.modification.CaElementModificationType
import org.cangnova.cangjie.analysis.api.platform.modification.CaSourceModificationLocality
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.DiagnosticCheckerFilter
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.collectDiagnosticsForFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.resolveToCfirSymbol
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.configurators.analysisApiCfirModifiablePsiSourceTestConfigurator
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolutionFacadeForTest
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.cfir.declarations.CfirFinalizer
import org.cangnova.cangjie.cfir.declarations.CfirMainFunction
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.diagnostics.Severity
import org.cangnova.cangjie.cfir.expressions.CfirLazyBlock
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjFinalizer
import org.cangnova.cangjie.psi.CjMainFunction
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjPsiFactory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 验证 `main` 与 `~init` 函数体编辑走块内增量路径，保留源码 session 与其它未改声明的诊断。
 */
class MainAndFinalizerBodyModificationTest :
    AbstractAnalysisApiExecutionTest("analysis/low-level-api-cfir/testData/mainAndFinalizerBodyModification") {
    override val configurator = analysisApiCfirModifiablePsiSourceTestConfigurator(analyseInDependentSession = false)

    @Test
    fun mainExplicitReturnType(mainFile: CjFile) {
        val mainFunc = PsiTreeUtil.findChildOfType(mainFile, CjMainFunction::class.java)!!
        val untouched = PsiTreeUtil.findChildrenOfType(mainFile, CjNamedFunction::class.java).single { it.name == "untouched" }
        val initialFacade = mainFile.getResolutionFacadeForTest()
        val initialFile = mainFile.getOrBuildCfirFile(initialFacade)
        val mainSymbol = mainFunc.resolveToCfirSymbol(initialFacade, CfirResolvePhase.BODY_RESOLVE)
        val untouchedSymbol = untouched.resolveToCfirSymbol(initialFacade, CfirResolvePhase.BODY_RESOLVE)
        val mainDeclaration = mainSymbol.cfir as CfirMainFunction
        val previousBody = requireNotNull(mainDeclaration.body)
        assertTrue(
            mainFile.collectDiagnosticsForFile(initialFacade, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS).none {
                it.severity ==
                    Severity.ERROR
            },
        )

        val service = LLCfirDeclarationModificationService.getInstance(mainFile.project)
        val replacement =
            requireNotNull(
                CjPsiFactory(
                    mainFile.project,
                ).createFunction("func replacement() { let y: Int64 = unknownSymbol\n return y }").bodyExpression,
            )
        lateinit var locality: CaSourceModificationLocality
        WriteCommandAction.runWriteCommandAction(mainFile.project) {
            val body = requireNotNull(mainFunc.bodyExpression).replace(replacement)
            locality = service.detectLocality(body, CaElementModificationType.Unknown)
            service.handleInvalidation(body, locality)
            service.flushDeferredModifications()
        }
        assertTrue(locality is CaSourceModificationLocality.InBlock, "显式返回类型 main() 函数体修改应归类为 InBlock")
        assertTrue(mainDeclaration.body is CfirLazyBlock)

        val nextFacade = mainFile.getResolutionFacadeForTest()
        assertSame(initialFacade.useSiteCfirSession, nextFacade.useSiteCfirSession, "main() 块内编辑不得重建源码 session")
        assertSame(initialFile, mainFile.getOrBuildCfirFile(nextFacade))
        assertSame(untouchedSymbol, untouched.resolveToCfirSymbol(nextFacade, CfirResolvePhase.BODY_RESOLVE))
        assertSame(mainSymbol, mainFunc.resolveToCfirSymbol(nextFacade, CfirResolvePhase.BODY_RESOLVE))
        assertNotSame(previousBody, mainDeclaration.body)
        val errors =
            mainFile.collectDiagnosticsForFile(nextFacade, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS).filter {
                it.severity ==
                    Severity.ERROR
            }
        assertTrue(errors.isNotEmpty(), "修改后的 main() 错误必须被实时重新收集")
    }

    @Test
    fun mainImplicitReturnType(mainFile: CjFile) {
        val mainFunc = PsiTreeUtil.findChildOfType(mainFile, CjMainFunction::class.java)!!
        val initialFacade = mainFile.getResolutionFacadeForTest()
        val mainSymbol = mainFunc.resolveToCfirSymbol(initialFacade, CfirResolvePhase.BODY_RESOLVE)
        val mainDeclaration = mainSymbol.cfir as CfirMainFunction
        assertEquals(ConePrimitiveType.INT64, mainDeclaration.returnTypeRef.coneTypeOrNull)

        val service = LLCfirDeclarationModificationService.getInstance(mainFile.project)
        val replacement =
            requireNotNull(
                CjPsiFactory(mainFile.project).createFunction("func replacement() { () }").bodyExpression,
            )
        lateinit var locality: CaSourceModificationLocality
        WriteCommandAction.runWriteCommandAction(mainFile.project) {
            val body = requireNotNull(mainFunc.bodyExpression).replace(replacement)
            locality = service.detectLocality(body, CaElementModificationType.Unknown)
            service.handleInvalidation(body, locality)
            service.flushDeferredModifications()
        }
        assertTrue(locality is CaSourceModificationLocality.InBlock, "省略返回类型的 main() 函数体修改应归类为 InBlock")

        val nextFacade = mainFile.getResolutionFacadeForTest()
        assertSame(initialFacade.useSiteCfirSession, nextFacade.useSiteCfirSession, "省略返回类型的 main() 块内编辑不得重建源码 session")
        assertSame(mainSymbol, mainFunc.resolveToCfirSymbol(nextFacade, CfirResolvePhase.BODY_RESOLVE))
        assertEquals(ConePrimitiveType.UNIT, mainDeclaration.returnTypeRef.coneTypeOrNull, "省略返回类型的 main() 修改后必须重新推导返回类型")
    }

    @Test
    fun finalizerBodyEdit(mainFile: CjFile) {
        val finalizer = PsiTreeUtil.findChildOfType(mainFile, CjFinalizer::class.java)!!
        val untouched = PsiTreeUtil.findChildrenOfType(mainFile, CjNamedFunction::class.java).single { it.name == "untouched" }
        val initialFacade = mainFile.getResolutionFacadeForTest()
        val finalizerSymbol = finalizer.resolveToCfirSymbol(initialFacade, CfirResolvePhase.BODY_RESOLVE)
        val untouchedSymbol = untouched.resolveToCfirSymbol(initialFacade, CfirResolvePhase.BODY_RESOLVE)
        val finalizerDeclaration = finalizerSymbol.cfir as CfirFinalizer
        val previousBody = requireNotNull(finalizerDeclaration.body)

        val service = LLCfirDeclarationModificationService.getInstance(mainFile.project)
        val replacement =
            requireNotNull(
                CjPsiFactory(mainFile.project).createFunction("func replacement() { let _ = missingInFinalizer }").bodyExpression,
            )
        lateinit var locality: CaSourceModificationLocality
        WriteCommandAction.runWriteCommandAction(mainFile.project) {
            val body = requireNotNull(finalizer.bodyExpression).replace(replacement)
            locality = service.detectLocality(body, CaElementModificationType.Unknown)
            service.handleInvalidation(body, locality)
            service.flushDeferredModifications()
        }
        assertTrue(locality is CaSourceModificationLocality.InBlock, "finalizer 函数体修改应归类为 InBlock")
        assertTrue(finalizerDeclaration.body is CfirLazyBlock)

        val nextFacade = mainFile.getResolutionFacadeForTest()
        assertSame(initialFacade.useSiteCfirSession, nextFacade.useSiteCfirSession, "finalizer 块内编辑不得重建源码 session")
        assertSame(untouchedSymbol, untouched.resolveToCfirSymbol(nextFacade, CfirResolvePhase.BODY_RESOLVE))
        assertSame(finalizerSymbol, finalizer.resolveToCfirSymbol(nextFacade, CfirResolvePhase.BODY_RESOLVE))
        assertNotSame(previousBody, finalizerDeclaration.body)
        val errors =
            mainFile.collectDiagnosticsForFile(nextFacade, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS).filter {
                it.severity ==
                    Severity.ERROR
            }
        assertTrue(errors.isNotEmpty(), "修改后的 finalizer 错误必须被实时重新收集")
    }

    @Test
    fun invalidatedQueuedElementPublishesOutOfBlock(mainFile: CjFile) {
        val mainFunc = PsiTreeUtil.findChildOfType(mainFile, CjMainFunction::class.java)!!
        val initialFacade = mainFile.getResolutionFacadeForTest()
        mainFile.getOrBuildCfirFile(initialFacade)
        mainFunc.resolveToCfirSymbol(initialFacade, CfirResolvePhase.BODY_RESOLVE)

        val service = LLCfirDeclarationModificationService.getInstance(mainFile.project)
        val replacementBody =
            requireNotNull(
                CjPsiFactory(mainFile.project).createFunction("func replacement() { return 1 }").bodyExpression,
            )
        val replacementMain =
            requireNotNull(
                PsiTreeUtil.findChildOfType(
                    CjPsiFactory(mainFile.project).createFile("package demo\nmain(): Int64 { return 2 }\n"),
                    CjMainFunction::class.java,
                ),
            )
        WriteCommandAction.runWriteCommandAction(mainFile.project) {
            val body = requireNotNull(mainFunc.bodyExpression).replace(replacementBody)
            val locality = service.detectLocality(body, CaElementModificationType.Unknown)
            assertTrue(locality is CaSourceModificationLocality.InBlock)
            service.handleInvalidation(body, locality)
            // 模拟同一次写动作内粘贴/撤销把已入队的声明整体替换，使其 PSI 锚点变为 invalid。
            mainFunc.replace(replacementMain)
            service.flushDeferredModifications()
        }

        val nextFacade = mainFile.getResolutionFacadeForTest()
        assertNotSame(
            initialFacade.useSiteCfirSession,
            nextFacade.useSiteCfirSession,
            "已入队 PSI 锚点在同一写动作内失效后，flushDeferredModifications 必须发布模块级 OOBM 而非残留过期代次",
        )
        assertTrue(
            mainFile.collectDiagnosticsForFile(nextFacade, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS).none {
                it.severity == Severity.ERROR
            },
            "模块级 OOBM 后的新代次必须能正常收集诊断，不能抛出 PSI source view 过期异常",
        )
    }
}
