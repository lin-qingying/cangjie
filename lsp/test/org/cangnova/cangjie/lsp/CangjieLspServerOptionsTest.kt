package org.cangnova.cangjie.lsp

import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.PsiManager
import org.cangnova.cangjie.CangJieCoreEnvironmentMode
import org.cangnova.cangjie.analysis.api.projectStructure.CaSourceModule
import org.cangnova.cangjie.analysis.macro.expansion.MacroSemanticExpansionEnvironment
import org.cangnova.cangjie.frontend.pipeline.macroExpansionDemandAutoCompilationEnabled
import org.cangnova.cangjie.lsp.analysis.AnalysisApiLspProjectStructureState
import org.cangnova.cangjie.lsp.state.LspWorkspaceState
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.cangnova.cangjie.lsp.testkit.ServiceLoadedLspTestEnvironment
import org.cangnova.cangjie.psi.CjFile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class CangjieLspServerOptionsTest {
    @Test
    fun `no sdk home keeps macro expansion disabled`() {
        val options = lspServerOptionsFromArgs(emptyArray(), emptyMap())
        assertNull(options.macroExpansion)
    }

    @Test
    fun `sdk home assembles host provided handle`() {
        val sdk = lspSdkHandleFromArgs(
            arrayOf(
                "--sdk-home", "/opt/cangjie",
                "--stdlib", "/opt/cangjie/modules",
                "--macro-server=/opt/cangjie/tools/bin/LSPMacroServer",
            ),
            mapOf("PATH" to "/usr/bin"),
        )
        assertNotNull(sdk)
        assertEquals("lsp:/opt/cangjie", sdk!!.id)
        assertEquals("/opt/cangjie", sdk.homePath)
        assertEquals("/opt/cangjie/modules", sdk.stdlibPath)
        assertEquals("/opt/cangjie/tools/bin/LSPMacroServer", sdk.macroServerPath)
        assertEquals("/opt/cangjie", sdk.environment["CANGJIE_HOME"])
        assertEquals("/usr/bin", sdk.environment["PATH"])
    }

    @Test
    fun `sdk home produces macro expansion options`() {
        val options = lspServerOptionsFromArgs(arrayOf("--sdk-home=/opt/cangjie"), emptyMap())
        assertNotNull(options.macroExpansion)
    }

    @Test
    fun `sdk home does not grant automatic macro source compilation`() {
        assertMacroCompilationPermission(emptyArray(), expected = false)
    }

    @Test
    fun `explicit project permission enables automatic macro source compilation`() {
        assertMacroCompilationPermission(arrayOf("--auto-compile-macros=true"), expected = true)
    }

    @Test
    fun `explicit false keeps automatic macro source compilation disabled`() {
        assertMacroCompilationPermission(arrayOf("--auto-compile-macros", "false"), expected = false)
    }

    @Test
    fun `invalid macro source compilation permission rejects startup`() {
        val failure =
            assertThrows(IllegalArgumentException::class.java) {
                lspServerOptionsFromArgs(
                    arrayOf("--sdk-home=/opt/cangjie", "--auto-compile-macros=truefalse"),
                    emptyMap(),
                )
            }
        assertEquals("--auto-compile-macros must be true or false", failure.message)
    }

    /** 用实际源码模块读取最终 frontend 配置，验证许可真正到达宏编译入口。 */
    private fun assertMacroCompilationPermission(
        args: Array<String>,
        expected: Boolean,
    ) {
        val options = lspServerOptionsFromArgs(arrayOf("--sdk-home=/opt/cangjie", *args), emptyMap())
        val macroOptions = checkNotNull(options.macroExpansion)
        ServiceLoadedLspTestEnvironment
            .create(
                mode = CangJieCoreEnvironmentMode.UnitTest,
                macroExpansion = macroOptions,
            ).use { environment ->
                LspWorkspaceFixtureBuilder()
                    .source("Permission.cj", "package sample\npublic func probe(): Int64 { return 1 }\n")
                    .build()
                    .use { fixture ->
                        val workspaceState = LspWorkspaceState().apply { initialize(fixture.initializeParams()) }
                        val structureState = AnalysisApiLspProjectStructureState.getInstance(environment.project)
                        structureState.configure(workspaceState)
                        val sourcePath = fixture.workspaceRoot.resolve("src/Permission.cj")
                        val file = checkNotNull(VirtualFileManager.getInstance().refreshAndFindFileByNioPath(sourcePath))
                        val psiFile = checkNotNull(PsiManager.getInstance(environment.project).findFile(file) as? CjFile)
                        val module = checkNotNull(structureState.getModuleForFile(psiFile)) as CaSourceModule
                        val registered = checkNotNull(MacroSemanticExpansionEnvironment.getInstance(environment.project))
                        val configuration = registered.compilerConfiguration(module, registered.roots(module), registered.sdk(module))
                        assertEquals(expected, configuration.macroExpansionDemandAutoCompilationEnabled)
                    }
            }
    }
}
