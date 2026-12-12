@file:OptIn(
    org.cangnova.cangjie.analysis.api.CaPlatformInterface::class,
    org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirInternals::class,
    org.cangnova.cangjie.cfir.SessionConfiguration::class,
)

package org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostic

import com.intellij.openapi.application.ReadAction
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.projectStructure.LLCfirModuleData
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.configurators.analysisApiCfirSourceTestConfigurator
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolutionFacadeForTest
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.analysis.test.framework.projectStructure.cjTestModuleStructure
import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.analysis.checkers.context.MutableCheckerContext
import org.cangnova.cangjie.cfir.analysis.checkers.declaration.CfirCommonSpecificExtendChecker
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.builder.buildExtendCopy
import org.cangnova.cangjie.cfir.resolve.CfirDiagnosticCollector
import org.cangnova.cangjie.cfir.resolve.SessionHolderImpl
import org.cangnova.cangjie.cfir.resolve.providers.CfirExtendProvider
import org.cangnova.cangjie.cfir.resolve.transformers.ReturnTypeCalculatorForFullBodyResolve
import org.cangnova.cangjie.cfir.session.extendProvider
import org.cangnova.cangjie.cfir.symbols.CfirExtendSymbol
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.test.directives.CfirDiagnosticsDirectives
import org.cangnova.cangjie.test.services.TestServices
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Test

/** 真实 LL 元数据包装与源码签名共同决定 common extend 的重复成员组。 */
class CfirCjmpExtendModuleIdentityTest :
    AbstractAnalysisApiExecutionTest("analysis/low-level-api-cfir/testData/diagnostics/cjmpExtendModuleIdentity") {
    override val configurator = analysisApiCfirSourceTestConfigurator(analyseInDependentSession = false)
    override val additionalDirectives = super.additionalDirectives + CfirDiagnosticsDirectives

    @Test
    fun equalModuleDataRetainsDuplicatePrivateSignature(mainFile: CjFile) {
        assertEquals(
            listOf("CFIR_COMMON_DIRECT_EXTENSION_HAS_DUPLICATE_PRIVATE_MEMBERS"),
            checkExtensions(mainFile, foreignModule = false),
        )
    }

    @Test
    fun equalModuleDataKeepsPrivateOverloadsDistinct(mainFile: CjFile) {
        assertEquals(emptyList<String>(), checkExtensions(mainFile, foreignModule = false))
    }

    @Test
    fun equallyNamedForeignModuleDoesNotContributePrivateSignatures(
        mainFile: CjFile,
        testServices: TestServices,
    ) {
        val foreignFile = testServices.cjTestModuleStructure.allCjFiles.single { it.name == "foreign.cj" }
        assertEquals(emptyList<String>(), checkExtensions(mainFile, foreignModule = true, firstFile = foreignFile))
    }

    private fun checkExtensions(
        mainFile: CjFile,
        foreignModule: Boolean,
        firstFile: CjFile = mainFile,
    ): List<String> =
        ReadAction.compute<List<String>, RuntimeException> {
            val file = mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest())
            val extensions = file.declarations.filterIsInstance<CfirExtend>()
            assertEquals(if (foreignModule) 1 else 2, extensions.size)
            val original =
                firstFile
                    .getOrBuildCfirFile(firstFile.getResolutionFacadeForTest())
                    .declarations
                    .filterIsInstance<CfirExtend>()
                    .first()
            val target = extensions.last()
            listOf(original, target).forEach { it.symbol.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE) }
            val moduleData = original.moduleData as LLCfirModuleData
            val targetModuleData = target.moduleData as LLCfirModuleData
            val session = targetModuleData.session
            val candidateModuleData =
                if (foreignModule) {
                    // 两个真实源码模块保持独立归属；显示名称碰撞不能改变模块身份。
                    object : LLCfirModuleData(moduleData.caModule) {
                        override val name = targetModuleData.name
                    }
                } else {
                    LLCfirModuleData(session)
                }
            assertNotSame(moduleData, candidateModuleData)
            assertEquals(moduleData, candidateModuleData)
            assertEquals(targetModuleData.name, candidateModuleData.name)
            if (foreignModule) {
                assertNotEquals(targetModuleData, candidateModuleData)
            } else {
                assertEquals(targetModuleData, candidateModuleData)
            }
            val candidate =
                buildExtendCopy(original) {
                    this.moduleData = candidateModuleData
                    symbol = CfirExtendSymbol()
                }
            assertEquals(candidateModuleData, candidate.declarations.single().moduleData)

            val provider = session.extendProvider
            val orderedExtensions = listOf(candidate, target)
            session.register(
                CfirExtendProvider::class,
                object : CfirExtendProvider by provider {
                    override fun getExtendsInPackage(packageFqName: FqName): List<CfirExtend> = orderedExtensions
                },
            )
            try {
                val reporter = CfirDiagnosticCollector()
                val context =
                    MutableCheckerContext(
                        SessionHolderImpl(session, ScopeSession()),
                        ReturnTypeCalculatorForFullBodyResolve.Default,
                    ).also { it.enterFile(file) }
                with(context) {
                    with(reporter) {
                        CfirCommonSpecificExtendChecker.check(target)
                    }
                }
                reporter.rawDiagnostics.map { it.factoryName }
            } finally {
                session.register(CfirExtendProvider::class, provider)
            }
        }
}
