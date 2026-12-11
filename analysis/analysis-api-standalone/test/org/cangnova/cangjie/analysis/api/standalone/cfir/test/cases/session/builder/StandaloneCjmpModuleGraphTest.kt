@file:OptIn(
    org.cangnova.cangjie.analysis.api.CaPlatformInterface::class,
    org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirInternals::class,
)

package org.cangnova.cangjie.analysis.api.standalone.cfir.test.cases.session.builder

import com.intellij.openapi.application.ReadAction
import org.cangnova.cangjie.analysis.api.components.CaDiagnosticCheckerFilter
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CangJieProjectStructureProvider
import org.cangnova.cangjie.analysis.api.projectStructure.CaCjmpCompilationMode
import org.cangnova.cangjie.analysis.api.projectStructure.CaSourceModule
import org.cangnova.cangjie.analysis.api.resolution.successfulFunctionCallOrNull
import org.cangnova.cangjie.analysis.api.resolution.symbol
import org.cangnova.cangjie.analysis.api.standalone.cfir.test.configurators.CaCfirStandaloneAnalysisApiTestConfigurator
import org.cangnova.cangjie.analysis.api.standalone.projectStructure.AnalysisApiServiceRegistrar
import org.cangnova.cangjie.analysis.api.standalone.projectStructure.CaStandaloneLibraryModule
import org.cangnova.cangjie.analysis.api.standalone.projectStructure.CaStandaloneLibrarySourceModule
import org.cangnova.cangjie.analysis.api.standalone.projectStructure.CaStandaloneSourceModule
import org.cangnova.cangjie.analysis.api.standalone.session.CaStandaloneSessionBuilder
import org.cangnova.cangjie.analysis.low.level.api.cfir.projectStructure.LLCfirModuleData
import org.cangnova.cangjie.analysis.low.level.api.cfir.projectStructure.moduleData
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirSessionCache
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.analysis.test.framework.projectStructure.CjTestModule
import org.cangnova.cangjie.analysis.test.framework.projectStructure.cjTestModuleStructure
import org.cangnova.cangjie.cfir.session.CfirCjmpMode
import org.cangnova.cangjie.cfir.session.cjmpSettings
import org.cangnova.cangjie.platform.CangJiePlatforms
import org.cangnova.cangjie.platform.CjNativeSimplePlatform
import org.cangnova.cangjie.platform.CjvmSimplePlatform
import org.cangnova.cangjie.platform.TargetPlatform
import org.cangnova.cangjie.psi.CjCallExpression
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.psiUtil.findDescendantOfType
import org.cangnova.cangjie.test.services.TestServices
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 验证 standalone 平台模块、生产 LL 角色快照和依赖图使用同一事实。 */
class StandaloneCjmpModuleGraphTest :
    AbstractAnalysisApiExecutionTest(
        "analysis/analysis-api-standalone/testData/cjmpModuleGraph",
    ) {
    override val configurator = CaCfirStandaloneAnalysisApiTestConfigurator
    override val additionalServiceRegistrars: List<AnalysisApiServiceRegistrar<TestServices>> =
        listOf(StandaloneBuilderPlatformTestServiceRegistrar)

    @Test
    fun nativeCommonAndSpecificModules(
        mainFile: CjFile,
        mainModule: CjTestModule,
        testServices: TestServices,
    ) {
        val files = testServices.cjTestModuleStructure.allCjFiles
        val commonFile = files.single { it.name == "common.cj" }
        val specificFile = files.single { it.name == "specific.cj" }
        val settings = (mainModule.caModule as CaSourceModule).languageVersionSettings
        val common =
            CaStandaloneSourceModule(
                "base-definitions",
                settings,
                mainFile.project,
                listOf(commonFile),
                cjmpCompilationMode = CaCjmpCompilationMode.COMMON,
            )
        val specific =
            CaStandaloneSourceModule(
                "native-implementation",
                settings,
                mainFile.project,
                listOf(specificFile),
                cjmpCompilationMode = CaCjmpCompilationMode.SPECIFIC,
            )
        specific.directDependsOnDependencies += common
        val context = CaStandaloneSessionBuilder(mainFile.project).build(specific)
        assertSame(common, context.getUseSiteModule(commonFile))
        assertSame(specific, context.getUseSiteModule(specificFile))
        assertEquals(CangJiePlatforms.cjNative, common.targetPlatform)
        assertEquals(CangJiePlatforms.cjNative, specific.targetPlatform)

        ReadAction.run<RuntimeException> {
            val sessions = LLCfirSessionCache.getInstance(mainFile.project)
            val commonSession = sessions.getSession(common)
            val specificSession = sessions.getSession(specific)
            assertEquals(CfirCjmpMode.COMMON, commonSession.cjmpSettings.mode)
            assertEquals(CfirCjmpMode.SPECIFIC, specificSession.cjmpSettings.mode)
            assertTrue(commonSession.moduleData.isCommon)
            assertFalse(specificSession.moduleData.isCommon)
            assertSame(common, (specificSession.moduleData.refinementDependencies.single() as LLCfirModuleData).caModule)
            assertSame(common, (specificSession.moduleData.allRefinementDependencies.single() as LLCfirModuleData).caModule)
        }
        val diagnostics =
            context.analyzeFiles(listOf(commonFile, specificFile)) { file ->
                file.collectDiagnostics(CaDiagnosticCheckerFilter.ONLY_COMMON_CHECKERS).map { it.factoryName }
            }
        assertTrue(diagnostics.all { it.isEmpty() }, diagnostics.toString())
        val caller = specificFile.declarations.filterIsInstance<CjNamedFunction>().single { it.name == "use" }
        val call = requireNotNull(caller.bodyExpression?.findDescendantOfType<CjCallExpression>())
        val selectedModule =
            context.analyze(call) {
                requireNotNull(call.resolveToCall()?.successfulFunctionCallOrNull()?.symbol).containingModule
            }
        assertSame(specific, selectedModule)
    }

    @Test
    fun librarySessionsShareTheirModuleRole(
        mainFile: CjFile,
        mainModule: CjTestModule,
    ) {
        val settings = (mainModule.caModule as CaSourceModule).languageVersionSettings
        val library = CaStandaloneLibraryModule("common-library", mainFile.project, emptyList())
        val sources = CaStandaloneLibrarySourceModule(library.libraryName, library, mainFile.project, emptyList())
        val specific = CaStandaloneSourceModule("consumer", settings, mainFile.project, listOf(mainFile))
        specific.directDependsOnDependencies += library
        specific.directRegularDependencies += sources
        CaStandaloneSessionBuilder(mainFile.project).build(specific)
        ReadAction.run<RuntimeException> {
            val sessions = LLCfirSessionCache.getInstance(mainFile.project)
            for (session in listOf(
                sessions.getSession(library),
                sessions.getSession(library, preferBinary = true),
                sessions.getSession(sources),
            )) {
                assertTrue(session.moduleData.isCommon)
                assertEquals(CfirCjmpMode.COMMON, session.cjmpSettings.mode)
            }
        }
    }

    @Test
    fun moduleRoleDoesNotFollowTargetCombination(
        mainFile: CjFile,
        mainModule: CjTestModule,
    ) {
        val settings = (mainModule.caModule as CaSourceModule).languageVersionSettings
        val module =
            CaStandaloneSourceModule(
                "native-and-vm",
                settings,
                mainFile.project,
                listOf(mainFile),
                targetPlatform = TargetPlatform(setOf(CjNativeSimplePlatform, CjvmSimplePlatform)),
            )
        val context = CaStandaloneSessionBuilder(mainFile.project).build(module)
        assertSame(module, context.getUseSiteModule(mainFile))
        ReadAction.run<RuntimeException> {
            val provider = CangJieProjectStructureProvider.getInstance(mainFile.project)
            assertEquals(CaCjmpCompilationMode.NONE, provider.getCjmpCompilationMode(module))
            val session = LLCfirSessionCache.getInstance(mainFile.project).getSession(module)
            assertEquals(CfirCjmpMode.NONE, session.cjmpSettings.mode)
            assertFalse(session.moduleData.isCommon)
        }
        val diagnostics =
            context.analyze(mainFile) {
                mainFile.collectDiagnostics(CaDiagnosticCheckerFilter.ONLY_COMMON_CHECKERS).map { it.factoryName }
            }
        assertTrue(diagnostics.isEmpty(), diagnostics.toString())
    }

    @Test
    fun diamondRefinementKeepsBothParentsBeforeTheirAncestor(
        mainFile: CjFile,
        mainModule: CjTestModule,
    ) {
        val settings = (mainModule.caModule as CaSourceModule).languageVersionSettings

        fun module(name: String) = CaStandaloneSourceModule(name, settings, mainFile.project, emptyList())
        val base = module("base")
        val left = module("left")
        val right = module("right")
        val leaf = module("leaf")
        left.directDependsOnDependencies += base
        right.directDependsOnDependencies += base
        leaf.directDependsOnDependencies += listOf(left, right)
        val context = CaStandaloneSessionBuilder(mainFile.project).build(leaf)
        assertEquals(listOf(left, right, base), leaf.transitiveDependsOnDependencies)
        assertEquals(setOf(base, left, right, leaf), context.allModules.toSet())
    }

    @Test
    fun cyclicRefinementIsRejectedBeforePublishingTheModuleGraph(
        mainFile: CjFile,
        mainModule: CjTestModule,
    ) {
        val settings = (mainModule.caModule as CaSourceModule).languageVersionSettings
        val left = CaStandaloneSourceModule("left", settings, mainFile.project, emptyList())
        val right = CaStandaloneSourceModule("right", settings, mainFile.project, emptyList())
        left.directDependsOnDependencies += right
        right.directDependsOnDependencies += left
        assertThrows(IllegalStateException::class.java) {
            CaStandaloneSessionBuilder(mainFile.project).build(left)
        }
    }
}
