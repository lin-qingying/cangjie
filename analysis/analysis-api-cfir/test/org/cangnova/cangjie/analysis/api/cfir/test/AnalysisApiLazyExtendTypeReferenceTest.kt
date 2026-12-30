package org.cangnova.cangjie.analysis.api.cfir.test

import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.api.cfir.CaCfirSession
import org.cangnova.cangjie.analysis.api.cfir.test.configurators.CaCfirAnalysisApiTestConfiguratorFactory
import org.cangnova.cangjie.analysis.api.resolution.CaSymbolResolutionSuccess
import org.cangnova.cangjie.analysis.api.symbols.CaClassSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaTypeParameterSymbol
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.analysis.test.framework.test.configurators.AnalysisApiMode
import org.cangnova.cangjie.analysis.test.framework.test.configurators.AnalysisApiTestConfiguratorFactoryData
import org.cangnova.cangjie.analysis.test.framework.test.configurators.AnalysisSessionMode
import org.cangnova.cangjie.analysis.test.framework.test.configurators.FrontendKind
import org.cangnova.cangjie.analysis.test.framework.test.configurators.TestModuleKind
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.expressions.CfirLazyBlock
import org.cangnova.cangjie.psi.CjExtend
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjInterface
import org.cangnova.cangjie.psi.CjUserType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** extend 的 inheritedTypes 消费真实接口；Option 语法糖中的 T 仍消费类型参数自己的声明身份。 */
class AnalysisApiLazyExtendTypeReferenceTest :
    AbstractAnalysisApiExecutionTest(
        "analysis/analysis-api-cfir/testData/lazyExtendTypeReferences",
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

    /** 冷态下名称解析与 PSI reference 解析都必须登记到本文件真实声明，并保留视口外正文惰性。 */
    @Test
    fun interfaceAndOptionNamesResolveBeforeExtendBodies(mainFile: CjFile) {
        val declaration = mainFile.declarations.filterIsInstance<CjInterface>().single()
        val typeParameter = declaration.typeParameters.single()
        val extend = mainFile.declarations.filterIsInstance<CjExtend>().single()
        val interfaceName =
            PsiTreeUtil
                .findChildrenOfType(extend, CjUserType::class.java)
                .single { it.referencedName == "MariaBinary" }
                .referenceExpression!!
        val parameterNames =
            PsiTreeUtil
                .findChildrenOfType(declaration, CjUserType::class.java)
                .filter { it.referencedName == "T" }
                .map { requireNotNull(it.referenceExpression) }
        assertEquals(3, parameterNames.size, "夹具必须同时覆盖 ?T 与 ??T 中的三个引用")

        analyzeForTest(mainFile) {
            val cfirFile = mainFile.getOrBuildCfirFile((this as CaCfirSession).resolutionFacade)
            val cfirExtend = cfirFile.declarations.filterIsInstance<CfirExtend>().single()
            val bodies =
                cfirExtend.declarations.filterIsInstance<CfirNamedFunction>() +
                    cfirFile.declarations.filterIsInstance<CfirNamedFunction>()
            assertEquals(3, bodies.size)

            val byElement = (interfaceName.tryResolveSymbols() as CaSymbolResolutionSuccess).symbols.single()
            val byReference = interfaceName.resolveToSymbols().single()
            assertTrue(byElement is CaClassSymbol)
            assertSame(declaration, byElement.psi, "extend 头名称解析必须恢复本文件接口声明")
            assertSame(declaration, byReference.psi, "extend 头 reference 解析必须使用同一个接口声明")

            for (name in parameterNames) {
                val symbol = (name.tryResolveSymbols() as CaSymbolResolutionSuccess).symbols.single()
                assertTrue(symbol is CaTypeParameterSymbol, "${name.parent.text} 必须指向 T 而非 Option")
                assertSame(typeParameter, symbol.psi)
                assertSame(typeParameter, name.resolveToSymbols().single().psi)
            }
            bodies.forEach { function ->
                assertTrue(function.resolvePhase < CfirResolvePhase.BODY_RESOLVE, "类型名查询不得预热 ${function.name}")
                assertTrue(function.body is CfirLazyBlock, "${function.name} 的正文必须保持惰性")
            }
        }
    }
}
