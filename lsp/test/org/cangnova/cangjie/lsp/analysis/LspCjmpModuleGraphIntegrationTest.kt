@file:OptIn(
    org.cangnova.cangjie.analysis.api.CaPlatformInterface::class,
    org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirInternals::class,
)

package org.cangnova.cangjie.lsp.analysis

import com.intellij.openapi.application.ReadAction
import org.cangnova.cangjie.analysis.api.analyze
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CangJieProjectStructureProvider
import org.cangnova.cangjie.analysis.api.projectStructure.CaCjmpCompilationMode
import org.cangnova.cangjie.analysis.api.projectStructure.CaSourceModule
import org.cangnova.cangjie.analysis.api.resolution.successfulFunctionCallOrNull
import org.cangnova.cangjie.analysis.api.resolution.symbol
import org.cangnova.cangjie.analysis.low.level.api.cfir.projectStructure.LLCfirModuleData
import org.cangnova.cangjie.analysis.low.level.api.cfir.projectStructure.moduleData
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirSessionCache
import org.cangnova.cangjie.cfir.session.CfirCjmpMode
import org.cangnova.cangjie.cfir.session.cjmpSettings
import org.cangnova.cangjie.lsp.framework.AbstractLspIntegrationTest
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.cangnova.cangjie.platform.CangJiePlatforms
import org.cangnova.cangjie.psi.CjCallExpression
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.psiUtil.findDescendantOfType
import org.eclipse.lsp4j.DefinitionParams
import org.eclipse.lsp4j.Position
import org.eclipse.lsp4j.TextDocumentIdentifier
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 经生产 LSP 配置、模块 provider 和 Analysis API 验证 native common/specific 源码图。 */
class LspCjmpModuleGraphIntegrationTest : AbstractLspIntegrationTest() {
    override val autoCreateDefaultSession: Boolean = false

    @Test
    fun `explicit native module roles match and select the specific declaration`() = checkGraph(explicitRoles = true)

    @Test
    fun `refinement graph determines roles without a target platform heuristic`() = checkGraph(explicitRoles = false)

    private fun checkGraph(explicitRoles: Boolean) {
        LspWorkspaceFixtureBuilder()
            .addModule(
                name = "base-definitions",
                rootRelativePath = "base",
                cjmpCompilationMode = CaCjmpCompilationMode.COMMON.takeIf { explicitRoles },
            ).addModule(
                name = "native-implementation",
                rootRelativePath = "native",
                dependsOnModuleNames = listOf("base-definitions"),
                cjmpCompilationMode = CaCjmpCompilationMode.SPECIFIC.takeIf { explicitRoles },
            ).fileFromTestData("base/src/common.cj", "cjmpModules/common.cj")
            .fileFromTestData("native/src/specific.cj", "cjmpModules/specific.cj")
            .build()
            .use { fixture ->
                lateinit var lifecycle: CangjieAnalysisLifecycleContext
                val options = defaultServerOptions()
                val observedOptions =
                    options.copy(
                        analysisFacadeFactory = { context ->
                            lifecycle = context
                            options.analysisFacadeFactory(context)
                        },
                    )
                createSession(fixture.initializeParams(), observedOptions).use { session ->
                    val commonUri = fixture.uri("base/src/common.cj")
                    val specificUri = fixture.uri("native/src/specific.cj")
                    session.openDocument(commonUri, fixture.text("base/src/common.cj"))
                    session.openDocument(specificUri, fixture.text("native/src/specific.cj"))

                    val text = fixture.text("native/src/specific.cj")
                    val offset = text.lastIndexOf("value()")
                    assertTrue(offset >= 0)
                    val position = Position(text.take(offset).count { it == '\n' }, offset - text.lastIndexOf('\n', offset) - 1)
                    val definition = session.definition(DefinitionParams(TextDocumentIdentifier(specificUri), position))
                    val targetUris =
                        if (definition.isLeft) {
                            definition.left.orEmpty().map { it.uri }
                        } else {
                            definition.right.orEmpty().map { it.targetUri }
                        }
                    assertEquals(listOf(specificUri), targetUris.distinct(), definition.toString())

                    assertTrue(session.awaitPublishedDiagnostics(commonUri).diagnostics.isEmpty())
                    assertTrue(session.awaitPublishedDiagnostics(specificUri).diagnostics.isEmpty())

                    ReadAction.run<RuntimeException> {
                        val project = lifecycle.environment.project
                        val state = AnalysisApiLspProjectStructureState.getInstance(project)
                        val provider = CangJieProjectStructureProvider.getInstance(project)
                        val modules = state.allModules.filterIsInstance<CaSourceModule>()
                        val common = modules.single { it.name == "base-definitions" }
                        val specific = modules.single { it.name == "native-implementation" }
                        assertNotSame(common, specific)
                        assertEquals(CangJiePlatforms.cjNative, common.targetPlatform)
                        assertEquals(CangJiePlatforms.cjNative, specific.targetPlatform)
                        assertEquals(CaCjmpCompilationMode.COMMON, provider.getCjmpCompilationMode(common))
                        assertEquals(CaCjmpCompilationMode.SPECIFIC, provider.getCjmpCompilationMode(specific))
                        assertSame(common, specific.directDependsOnDependencies.single())
                        assertFalse(specific.directRegularDependencies.any { it === common })

                        val files = state.allSourceFiles.filterIsInstance<CjFile>()
                        val commonFile = files.single { it.name == "common.cj" }
                        val specificFile = files.single { it.name == "specific.cj" }
                        assertSame(common, provider.getModule(commonFile, null))
                        assertSame(specific, provider.getModule(specificFile, null))

                        val sessions = LLCfirSessionCache.getInstance(project)
                        val commonSession = sessions.getSession(common)
                        val specificSession = sessions.getSession(specific)
                        assertEquals(CfirCjmpMode.COMMON, commonSession.cjmpSettings.mode)
                        assertEquals(CfirCjmpMode.SPECIFIC, specificSession.cjmpSettings.mode)
                        assertTrue(commonSession.moduleData.isCommon)
                        assertFalse(specificSession.moduleData.isCommon)
                        val parent = specificSession.moduleData.refinementDependencies.single() as LLCfirModuleData
                        val transitiveParent = specificSession.moduleData.allRefinementDependencies.single() as LLCfirModuleData
                        assertSame(common, parent.caModule)
                        assertSame(common, transitiveParent.caModule)

                        val caller = specificFile.declarations.filterIsInstance<CjNamedFunction>().single { it.name == "use" }
                        val call = requireNotNull(caller.bodyExpression?.findDescendantOfType<CjCallExpression>())
                        val selectedModule =
                            analyze(call) {
                                requireNotNull(call.resolveToCall()?.successfulFunctionCallOrNull()?.symbol).containingModule
                            }
                        assertSame(specific, selectedModule)
                    }
                }
            }
    }
}
