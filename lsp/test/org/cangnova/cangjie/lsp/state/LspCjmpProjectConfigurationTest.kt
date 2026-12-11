package org.cangnova.cangjie.lsp.state

import org.cangnova.cangjie.analysis.api.projectStructure.CaCjmpCompilationMode
import org.eclipse.lsp4j.InitializeParams
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/** CJMP 角色与 refinement 边是独立的配置事实，不能借 regular 依赖或目标平台代替。 */
class LspCjmpProjectConfigurationTest {
    @Test
    fun `roles and refinement inputs remain distinct from regular dependencies`() {
        for (mode in CaCjmpCompilationMode.entries) {
            val definition =
                configuration(
                    mapOf(
                        "cjmp_mode" to mode.name.lowercase(),
                        "depends_on" to listOf("base", "base"),
                        "requires" to mapOf("utility" to mapOf("path" to "file:///workspace/utility")),
                    ),
                ).workspaceModules.single()
            assertEquals(mode, definition.cjmpCompilationMode)
            assertEquals(listOf("base"), definition.dependsOnModuleNames)
            assertEquals(listOf("utility"), definition.requiredModuleNames)
        }
        val ordinary = configuration(emptyMap()).workspaceModules.single()
        assertNull(ordinary.cjmpCompilationMode)
        assertEquals(emptyList<String>(), ordinary.dependsOnModuleNames)
    }

    @Test
    fun `invalid explicit roles are rejected`() {
        for (invalid in listOf("unknown", "", 1)) {
            assertThrows(IllegalArgumentException::class.java) {
                configuration(mapOf("cjmp_mode" to invalid))
            }
        }
    }

    @Test
    fun `invalid refinement module lists are rejected`() {
        for (invalid in listOf("base", listOf("base", 1), listOf(""))) {
            assertThrows(IllegalArgumentException::class.java) {
                configuration(mapOf("depends_on" to invalid))
            }
        }
    }

    private fun configuration(moduleOptions: Map<String, Any>): LspProjectConfiguration {
        val params =
            InitializeParams().apply {
                initializationOptions =
                    mapOf(
                        "multiModuleOption" to
                            mapOf(
                                "file:///workspace/native" to (moduleOptions + ("name" to "native-implementation")),
                            ),
                    )
            }
        return LspProjectConfiguration.fromInitializeParams(params)
    }
}
