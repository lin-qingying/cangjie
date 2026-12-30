package org.cangnova.cangjie.analysis.api.cfir.test

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.util.Computable
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirSymbol
import org.cangnova.cangjie.analysis.api.cfir.test.configurators.CaCfirAnalysisApiTestConfiguratorFactory
import org.cangnova.cangjie.analysis.api.impl.base.test.configurators.CaAnalysisApiDecompiledTestServiceRegistrar
import org.cangnova.cangjie.analysis.api.platform.modification.publishGlobalModuleStateModificationEvent
import org.cangnova.cangjie.analysis.api.session.restoreSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaMacroSymbol
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.analysis.test.framework.test.configurators.AnalysisApiMode
import org.cangnova.cangjie.analysis.test.framework.test.configurators.AnalysisApiTestConfiguratorFactoryData
import org.cangnova.cangjie.analysis.test.framework.test.configurators.AnalysisSessionMode
import org.cangnova.cangjie.analysis.test.framework.test.configurators.FrontendKind
import org.cangnova.cangjie.analysis.test.framework.test.configurators.TestModuleKind
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjMacroDeclaration
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

/** 真实模块失效后恢复源码与 CJO 库宏，不能复用旧 token 下的缓存符号。 */
class MacroSymbolPointerInvalidationTest :
    AbstractAnalysisApiExecutionTest(
        "analysis/analysis-api-cfir/testData/macroPointerInvalidation",
    ) {
    override val configurator =
        CaCfirAnalysisApiTestConfiguratorFactory.createConfigurator(
            AnalysisApiTestConfiguratorFactoryData(
                frontend = FrontendKind.Cfir,
                moduleKind = TestModuleKind.Source,
                analysisSessionMode = AnalysisSessionMode.Normal,
                analysisApiMode = AnalysisApiMode.Ide,
            ),
        )
    override val additionalServiceRegistrars = listOf(CaAnalysisApiDecompiledTestServiceRegistrar)

    @Test
    fun sourceMacroAfterModuleInvalidation(mainFile: CjFile) = assertRestoration(mainFile, library = false)

    @Test
    fun libraryMacroAfterModuleInvalidation(mainFile: CjFile) = assertRestoration(mainFile, library = true)

    private fun assertRestoration(
        mainFile: CjFile,
        library: Boolean,
    ) {
        val sourceMacro = PsiTreeUtil.findChildrenOfType(mainFile, CjMacroDeclaration::class.java).single()
        val previous =
            readAction {
                analyzeForTest(mainFile) {
                    val symbols =
                        if (library) {
                            getTopLevelCallableSymbols(FqName("std.unittest.testmacro"), Name.identifier("Test"))
                                .filterIsInstance<CaMacroSymbol>()
                        } else {
                            listOf(sourceMacro.symbol)
                        }
                    assertEquals(if (library) 2 else 1, symbols.size)
                    token to symbols.map { Triple(it.callableId, it.valueParameters.size, it.createPointer()) }
                }
            }
        ApplicationManager.getApplication().runWriteAction {
            mainFile.project.publishGlobalModuleStateModificationEvent()
        }
        readAction {
            analyzeForTest(mainFile) {
                assertFalse(previous.first.isValid())
                assertNotSame(previous.first, token)
                for ((callableId, parameterCount, pointer) in previous.second) {
                    val restored = restoreSymbol(pointer)
                    assertNotNull(restored)
                    assertEquals(callableId, restored!!.callableId)
                    val current =
                        if (library) {
                            getTopLevelCallableSymbols(FqName("std.unittest.testmacro"), Name.identifier("Test"))
                                .filterIsInstance<CaMacroSymbol>()
                                .single { it.valueParameters.size == parameterCount }
                        } else {
                            sourceMacro.symbol
                        }
                    assertSame((current as CaCfirSymbol<*>).cfirSymbol, (restored as CaCfirSymbol<*>).cfirSymbol)
                    assertEquals(parameterCount, restored.valueParameters.size)
                    if (!library) assertSame(sourceMacro, restored.psi)
                    assertSame(token, restored.token)
                }
            }
        }
    }

    private fun <R> readAction(action: () -> R): R = ApplicationManager.getApplication().runReadAction(Computable { action() })
}
