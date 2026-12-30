@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

package org.cangnova.cangjie.lsp.server

import com.intellij.openapi.application.ReadAction
import com.intellij.psi.impl.source.PsiFileImpl
import com.intellij.psi.impl.source.tree.LazyParseableElement
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieDeclarationProviderFactory
import org.cangnova.cangjie.analysis.api.platform.packages.createPackageProvider
import org.cangnova.cangjie.analysis.api.projectStructure.CaSourceModule
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getResolutionFacade
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirSession
import org.cangnova.cangjie.lsp.framework.AbstractLspIntegrationTest
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.cangnova.cangjie.lsp.state.LspWorkspaceState
import org.cangnova.cangjie.lsp.testkit.LspIntegrationTestConnection
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjNodeTypes
import org.eclipse.lsp4j.DidChangeWatchedFilesParams
import org.eclipse.lsp4j.FileChangeType
import org.eclipse.lsp4j.FileEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files

/** 模块身份与失效边界经过真实协议连接；内容变化只退休修改者和实际消费者。 */
class LspProjectStructureLifecycleTest : AbstractLspIntegrationTest() {
    override val autoCreateDefaultSession = false

    private fun fixture() =
        LspWorkspaceFixtureBuilder()
            .addModule("workspace", requiredModuleNames = listOf("dependency"))
            .addModule("dependency", rootRelativePath = "dependency")
            .addModule("independent", rootRelativePath = "independent")
            .source("Main.cj", "package app\nimport dependency.value\nfunc use(): Int64 { return value() }")
            .file("dependency/src/Value.cj", "package dependency\npublic func value(): Int64 { return 1 }")
            .file("independent/src/Main.cj", "package independent\nfunc read(): Int64 { return 1 }")
            .build()

    /** 冷包索引读取未加载的真实源码；不能借已解析的 AST 掩盖整树 stub 的正文展开。 */
    @Test
    fun `cold source package indexes preserve lazy function bodies`() {
        LspWorkspaceFixtureBuilder()
            .source("Header.cj", "package sample.header\npublic func value(): Int64 { return 1 }")
            .build()
            .use { fixture ->
                LspIntegrationTestConnection.create(defaultServerOptions()).use { connection ->
                    connection.initialize(fixture.initializeParams())
                    val context = connection.server.context
                    val project = context.environment.project
                    val module =
                        context.projectStructureState.allSourceLikeModules
                            .filterIsInstance<CaSourceModule>()
                            .single()
                    ReadAction.run<RuntimeException> {
                        val file = module.psiRoots.filterIsInstance<CjFile>().single()
                        assertFalse((file as PsiFileImpl).isContentsLoaded, "冷输入不能先加载整棵 AST")
                        assertTrue(project.createPackageProvider(module.contentScope).doesPackageExist(FqName("sample.header")))
                        val provider =
                            CangJieDeclarationProviderFactory
                                .getInstance(project)
                                .createDeclarationProvider(module.contentScope, module)
                        assertEquals(listOf(file), provider.getPackageFiles(FqName("sample.header")).toList())
                        val function = checkNotNull(file.node.findChildByType(CjNodeTypes.FUNC))
                        val body = checkNotNull(function.findChildByType(CjNodeTypes.BLOCK)) as LazyParseableElement
                        assertFalse(body.isParsed, "源码包事实不需要正文的局部模式 stub")
                    }
                }
            }
    }

    /** 保留同一个 provider 验证包索引的输入换代，不能依靠新建 provider 掩盖旧包残留。 */
    @Test
    fun `source package index follows overlay package changes and disk restoration`() {
        fixture().use { fixture ->
            LspIntegrationTestConnection.create(defaultServerOptions()).use { connection ->
                connection.initialize(fixture.initializeParams())
                connection.initialized()
                val uri = fixture.uri("independent/src/Main.cj")
                val state = connection.server.context.projectStructureState
                val project = connection.server.context.environment.project
                val module = state.allSourceLikeModules.filterIsInstance<CaSourceModule>().single { it.name == "independent" }
                val provider =
                    ReadAction
                        .compute<org.cangnova.cangjie.analysis.api.platform.declarations.CangJieDeclarationProvider, RuntimeException> {
                            CangJieDeclarationProviderFactory.getInstance(project).createDeclarationProvider(module.contentScope, module)
                        }
                ReadAction.run<RuntimeException> {
                    assertEquals(1, provider.getPackageFiles(FqName("independent")).size)
                    assertTrue(provider.getPackageFiles(FqName("replacement")).isEmpty())
                }
                connection.openDocument(uri, fixture.text("independent/src/Main.cj"))
                connection.awaitPublishedDiagnostics(uri) { it.diagnostics.isEmpty() }
                connection.clearPublishedDiagnostics()
                connection.changeDocument(uri, "package replacement\nfunc read(): Int64 { return 2 }", 2)
                connection.awaitPublishedDiagnostics(uri) { it.version == 2 && it.diagnostics.isEmpty() }
                ReadAction.run<RuntimeException> {
                    assertTrue(provider.getPackageFiles(FqName("independent")).isEmpty())
                    assertEquals(listOf("Main.cj"), provider.getPackageFiles(FqName("replacement")).map { it.name })
                    assertTrue(provider.getPackageFiles(FqName("dependency")).isEmpty(), "索引必须保留实际模块 scope")
                }
                connection.clearPublishedDiagnostics()
                connection.closeDocument(uri)
                connection.awaitPublishedDiagnostics(uri) { it.diagnostics.isEmpty() }
                connection.documentSymbol(connection.documentSymbolParams(fixture.uri("src/Main.cj")))
                ReadAction.run<RuntimeException> {
                    assertEquals(1, provider.getPackageFiles(FqName("independent")).size)
                    assertTrue(provider.getPackageFiles(FqName("replacement")).isEmpty())
                }
            }
        }
    }

    @Test
    fun `independent edits preserve module identities and other sessions across restore and save`() {
        fixture().use { fixture ->
            LspIntegrationTestConnection.create(defaultServerOptions()).use { connection ->
                connection.initialize(fixture.initializeParams())
                connection.initialized()
                val uri = fixture.uri("independent/src/Main.cj")
                connection.openDocument(uri, Files.readString(fixture.workspaceRoot.resolve("independent/src/Main.cj")))
                connection.awaitPublishedDiagnostics(uri) { it.diagnostics.isEmpty() }
                val state = connection.server.context.projectStructureState
                val project = connection.server.context.environment.project
                val modules = state.allSourceLikeModules.filterIsInstance<CaSourceModule>().associateBy { it.name }
                val sessions =
                    ReadAction.compute<Map<String, LLCfirSession>, RuntimeException> {
                        modules.mapValues { (_, module) -> module.getResolutionFacade(project).useSiteCfirSession }
                    }
                val counts = modules.mapValues { (_, module) -> state.getModuleModificationCount(module) }
                val rootsCount = state.projectRootsModificationCount

                connection.clearPublishedDiagnostics()
                connection.changeDocument(uri, "package independent\nfunc read(): Int64 { return \"bad\" }", 2)
                connection.awaitPublishedDiagnostics(uri) { report -> report.diagnostics.any { it.code?.left == "RETURN_TYPE_MISMATCH" } }
                for (name in listOf("workspace", "dependency", "independent")) {
                    assertSame(
                        modules.getValue(name),
                        state.allSourceLikeModules.filterIsInstance<CaSourceModule>().single {
                            it.name ==
                                name
                        },
                    )
                }
                ReadAction.run<RuntimeException> {
                    for (name in listOf("workspace", "dependency")) {
                        val module = modules.getValue(name)
                        assertSame(sessions.getValue(name), module.getResolutionFacade(project).useSiteCfirSession)
                        assertEquals(counts.getValue(name), state.getModuleModificationCount(module))
                    }
                    assertNotSame(
                        sessions.getValue("independent"),
                        modules.getValue("independent").getResolutionFacade(project).useSiteCfirSession,
                    )
                }
                assertEquals(rootsCount, state.projectRootsModificationCount)

                connection.clearPublishedDiagnostics()
                connection.changeDocument(uri, "package independent\nfunc read(): Int64 { return 1 }", 3)
                connection.awaitPublishedDiagnostics(uri) { it.diagnostics.isEmpty() }
                val restoredSession =
                    ReadAction.compute<LLCfirSession, RuntimeException> {
                        modules.getValue("independent").getResolutionFacade(project).useSiteCfirSession
                    }
                connection.saveDocument(uri)
                connection.documentSymbol(connection.documentSymbolParams(uri))
                ReadAction.run<RuntimeException> {
                    assertSame(restoredSession, modules.getValue("independent").getResolutionFacade(project).useSiteCfirSession)
                }
            }
        }
    }

    @Test
    fun `watched dependency content retires consumers and preserves unrelated session`() {
        fixture().use { fixture ->
            LspIntegrationTestConnection.create(defaultServerOptions()).use { connection ->
                connection.initialize(fixture.initializeParams())
                connection.initialized()
                val uri = fixture.uri("src/Main.cj")
                connection.openDocument(uri, Files.readString(fixture.workspaceRoot.resolve("src/Main.cj")))
                connection.awaitPublishedDiagnostics(uri) { it.diagnostics.isEmpty() }
                val state = connection.server.context.projectStructureState
                val project = connection.server.context.environment.project
                val modules = state.allSourceLikeModules.filterIsInstance<CaSourceModule>().associateBy { it.name }
                val sessions =
                    ReadAction.compute<Map<String, LLCfirSession>, RuntimeException> {
                        modules.mapValues { (_, module) -> module.getResolutionFacade(project).useSiteCfirSession }
                    }
                val dependencyPath = fixture.workspaceRoot.resolve("dependency/src/Value.cj")
                Files.writeString(dependencyPath, "package dependency\npublic func renamed(): Int64 { return 1 }")
                connection.clearPublishedDiagnostics()
                connection.didChangeWatchedFiles(
                    DidChangeWatchedFilesParams(listOf(FileEvent(dependencyPath.toUri().toString(), FileChangeType.Changed))),
                )
                connection.documentSymbol(connection.documentSymbolParams(uri))
                ReadAction.run<RuntimeException> {
                    val file =
                        modules
                            .getValue("dependency")
                            .psiRoots
                            .filterIsInstance<CjFile>()
                            .single()
                    assertEquals(
                        "renamed",
                        file.declarations
                            .filterIsInstance<CjNamedFunction>()
                            .single()
                            .name,
                        "磁盘事件必须重载实际 PSI 声明",
                    )
                }
                connection.awaitPublishedDiagnostics(uri) { report ->
                    report.diagnostics.any {
                        it.code?.left == "UNRESOLVED_IMPORT" ||
                            it.code?.left == "UNRESOLVED_REFERENCE"
                    }
                }
                ReadAction.run<RuntimeException> {
                    assertSame(
                        sessions.getValue("independent"),
                        modules.getValue("independent").getResolutionFacade(project).useSiteCfirSession,
                    )
                    for (name in listOf("workspace", "dependency")) {
                        assertSame(
                            modules.getValue(name),
                            state.allSourceLikeModules.filterIsInstance<CaSourceModule>().single {
                                it.name ==
                                    name
                            },
                        )
                        assertNotSame(sessions.getValue(name), modules.getValue(name).getResolutionFacade(project).useSiteCfirSession)
                    }
                }
            }
        }
    }

    /** 无效 refinement 配置不得把待提交的 overlay 或依赖列表写进已发布模块。 */
    @Suppress("UNCHECKED_CAST")
    @Test
    fun `rejected configuration leaves published module inputs and sessions intact`() {
        fixture().use { fixture ->
            LspIntegrationTestConnection.create(defaultServerOptions()).use { connection ->
                connection.initialize(fixture.initializeParams())
                val context = connection.server.context
                val state = context.projectStructureState
                val project = context.environment.project
                val modules = state.allSourceLikeModules.filterIsInstance<CaSourceModule>().associateBy { it.name }
                val oldRoots = modules.getValue("independent").psiRoots.toList()
                val oldDependencies = modules.getValue("workspace").directRegularDependencies.toList()
                val oldRevision = state.modificationCount
                val oldSession =
                    ReadAction.compute<LLCfirSession, RuntimeException> {
                        modules.getValue("independent").getResolutionFacade(project).useSiteCfirSession
                    }
                context.analysisFacade.didChange(
                    context.requestContext(),
                    LspTextDocument(
                        fixture.uri("independent/src/Main.cj"),
                        "Cangjie",
                        2,
                        "package independent\nfunc replacement(): Int64 { return 2 }",
                    ),
                )
                val badParams = fixture.initializeParams()
                val options = (badParams.initializationOptions as Map<String, Any>).toMutableMap()
                val definitions = options.getValue("multiModuleOption") as Map<String, Map<String, Any>>
                options["multiModuleOption"] =
                    definitions.mapValues { (_, definition) ->
                        if (definition["name"] == "workspace") definition + ("depends_on" to listOf("missing")) else definition
                    }
                badParams.initializationOptions = options
                val badState = LspWorkspaceState().also { it.initialize(badParams) }
                assertThrows(IllegalStateException::class.java) { state.configure(badState) }
                assertEquals(oldRoots, modules.getValue("independent").psiRoots)
                assertEquals(oldDependencies, modules.getValue("workspace").directRegularDependencies)
                assertEquals(oldRevision, state.modificationCount)
                ReadAction.run<RuntimeException> {
                    assertSame(oldSession, modules.getValue("independent").getResolutionFacade(project).useSiteCfirSession)
                }
                context.refreshProjectStructure()
                assertNotEquals(oldRoots, modules.getValue("independent").psiRoots)
                assertSame(
                    modules.getValue("independent"),
                    state.allSourceLikeModules.filterIsInstance<CaSourceModule>().single {
                        it.name ==
                            "independent"
                    },
                )
            }
        }
    }
}
