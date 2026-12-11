@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

package org.cangnova.cangjie.lsp.analysis

import com.intellij.openapi.util.Disposer
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.PsiManager
import com.intellij.psi.search.GlobalSearchScope
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CaContentScopeRefiner
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CangJieProjectStructureProvider
import org.cangnova.cangjie.analysis.api.projectStructure.CaModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaSourceModule
import org.cangnova.cangjie.lsp.framework.AbstractLspIntegrationTest
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.cangnova.cangjie.lsp.state.LspWorkspaceState
import org.cangnova.cangjie.lsp.testkit.ServiceLoadedLspTestEnvironment
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjPsiFactory
import org.eclipse.lsp4j.InitializeParams
import org.eclipse.lsp4j.WorkspaceFolder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/** G3：磁盘文件与打开文档 overlay 归属同一真实工作区，跨模块 use-site 不能替换其 owner。 */
class AnalysisApiLspModuleOwnershipTest : AbstractLspIntegrationTest() {
    override val autoCreateDefaultSession: Boolean = false

    @TempDir
    lateinit var directory: Path

    @Test
    fun diskAndOverlayFilesKeepTheirWorkspaceOwners() {
        val dependencyRoot = Files.createDirectories(directory.resolve("dependency"))
        val consumerRoot = Files.createDirectories(directory.resolve("consumer"))
        val dependencyPath = dependencyRoot.resolve("dependency.cj")
        val consumerPath = consumerRoot.resolve("consumer.cj")
        Files.writeString(dependencyPath, "package owner_dependency\npublic func exported(): Int64 { 1 }", StandardCharsets.UTF_8)
        Files.writeString(consumerPath, "package owner_consumer\npublic func consume(): Int64 { 2 }", StandardCharsets.UTF_8)
        val previousStdlib = System.getProperty("cangjie.stdlib.module")
        val previousLibrary = System.getProperty("cangjie.library")
        try {
            ServiceLoadedLspTestEnvironment.create().use { environment ->
                val workspace =
                    LspWorkspaceState().apply {
                        initialize(
                            InitializeParams().apply {
                                workspaceFolders =
                                    listOf(
                                        WorkspaceFolder(dependencyRoot.toUri().toString(), "dependency"),
                                        WorkspaceFolder(consumerRoot.toUri().toString(), "consumer"),
                                    )
                            },
                        )
                    }
                val state = AnalysisApiLspProjectStructureState(environment.project)
                state.configure(workspace)
                val dependencyModule = state.allSourceLikeModules.filterIsInstance<CaSourceModule>().single { it.name == "dependency" }
                val consumerModule = state.allSourceLikeModules.filterIsInstance<CaSourceModule>().single { it.name == "consumer" }
                val dependencyFile = state.allSourceFiles.single { it.name == "dependency.cj" }
                val consumerFile = state.allSourceFiles.single { it.name == "consumer.cj" }
                assertSame(dependencyModule, state.getModule(dependencyFile))
                assertSame(consumerModule, state.getModule(consumerFile))

                val document =
                    LspTextDocument(
                        dependencyPath.toUri().toString(),
                        "cangjie",
                        2,
                        "package owner_dependency\npublic func updated(): Int64 { 3 }",
                    )
                val overlay =
                    CjPsiFactory(environment.project, markGenerated = false)
                        .createFile("dependency.cj", document.analysisText)
                state.upsertOpenDocumentSnapshot(document, overlay)
                state.configure(workspace)
                val currentDependencyModule =
                    state.allSourceLikeModules.filterIsInstance<CaSourceModule>().single {
                        it.name == "dependency"
                    }
                val currentConsumerModule = state.allSourceLikeModules.filterIsInstance<CaSourceModule>().single { it.name == "consumer" }
                assertSame(currentDependencyModule, state.getModule(overlay.declarations.single()))
                assertEquals("consumer", currentConsumerModule.name)
                assertEquals(listOf(overlay), state.allSourceFiles.filter { it.name == "dependency.cj" })
            }
        } finally {
            restoreProperty("cangjie.stdlib.module", previousStdlib)
            restoreProperty("cangjie.library", previousLibrary)
        }
    }

    @Test
    fun unregisteredPhysicalFileUsesItsUniqueContentScopeOwner() {
        val dependencyRoot = Files.createDirectories(directory.resolve("dependency"))
        val consumerRoot = Files.createDirectories(dependencyRoot.resolve("consumer"))
        Files.writeString(
            dependencyRoot.resolve("dependency.cj"),
            "package owner_dependency\npublic func exported(): Int64 { 1 }",
            StandardCharsets.UTF_8,
        )
        Files.writeString(
            consumerRoot.resolve("consumer.cj"),
            "package owner_consumer\npublic func consume(): Int64 { 2 }",
            StandardCharsets.UTF_8,
        )

        ServiceLoadedLspTestEnvironment.create().use { environment ->
            val workspace =
                LspWorkspaceState().apply {
                    initialize(
                        InitializeParams().apply {
                            workspaceFolders =
                                listOf(
                                    WorkspaceFolder(dependencyRoot.toUri().toString(), "dependency"),
                                    WorkspaceFolder(consumerRoot.toUri().toString(), "consumer"),
                                )
                        },
                    )
                }
            val state = AnalysisApiLspProjectStructureState.getInstance(environment.project)
            state.configure(workspace)
            val dependencyModule = state.allSourceLikeModules.filterIsInstance<CaSourceModule>().single { it.name == "dependency" }
            val consumerModule = state.allSourceLikeModules.filterIsInstance<CaSourceModule>().single { it.name == "consumer" }

            // Add a real disk file only after workspace enumeration so the provider must resolve it by its path.
            val lateFilePath = consumerRoot.resolve("late.cj")
            Files.writeString(
                lateFilePath,
                "package owner_consumer\npublic func late(): Int64 { 3 }",
                StandardCharsets.UTF_8,
            )
            val virtualFile =
                checkNotNull(
                    VirtualFileManager.getInstance().refreshAndFindFileByNioPath(lateFilePath),
                ) { "Late workspace source must be present in VFS: $lateFilePath" }
            val physicalFile =
                checkNotNull(
                    PsiManager.getInstance(environment.project).findFile(virtualFile) as? CjFile,
                ) { "Late workspace source must parse as CjFile" }

            val restriction = GlobalSearchScope.notScope(GlobalSearchScope.fileScope(physicalFile))
            val refiner =
                object : CaContentScopeRefiner {
                    override fun getRestrictionScopes(module: CaModule): List<GlobalSearchScope> =
                        if (module === consumerModule) listOf(restriction) else emptyList()
                }
            val extensionDisposable = Disposer.newDisposable("lsp-content-scope-refiner-test")
            try {
                environment.project.extensionArea
                    .getExtensionPoint<CaContentScopeRefiner>(CaContentScopeRefiner.EP_NAME.name)
                    .registerExtension(refiner, extensionDisposable)

                assertTrue(physicalFile.isPhysical)
                assertFalse(state.isRegisteredFile(physicalFile), "The late physical file was not part of configure-time registration")
                assertTrue(consumerModule.baseContentScope.contains(virtualFile))
                assertFalse(
                    consumerModule.contentScope.contains(virtualFile),
                    "The refiner removes the file from the nested consumer scope",
                )
                assertTrue(dependencyModule.contentScope.contains(virtualFile))
                val contentScopeOwners = state.allSourceLikeModules.filter { it.contentScope.contains(virtualFile) }
                assertEquals(listOf(dependencyModule), contentScopeOwners, "Only the surviving dependency content scope owns the file")

                val provider = CangJieProjectStructureProvider.getInstance(environment.project)
                assertSame(
                    dependencyModule,
                    provider.getModule(physicalFile.declarations.single(), consumerModule),
                    "A consumer use-site must not replace the physical file's unique content-scope owner",
                )
            } finally {
                Disposer.dispose(extensionDisposable)
            }
        }
    }

    private fun restoreProperty(
        name: String,
        value: String?,
    ) {
        if (value == null) System.clearProperty(name) else System.setProperty(name, value)
    }
}
