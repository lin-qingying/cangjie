package org.cangnova.cangjie.lsp.analysis

import com.intellij.openapi.application.ReadAction
import org.cangnova.cangjie.analysis.api.projectStructure.CaLibraryModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaSourceModule
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getResolutionFacade
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.DiagnosticCollectionFailures
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirSession
import org.cangnova.cangjie.lsp.framework.AbstractLspIntegrationTest
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.cangnova.cangjie.lsp.testkit.CangjieSdkFixture
import org.cangnova.cangjie.lsp.testkit.LspIntegrationTestConnection
import org.cangnova.cangjie.lsp.testkit.LspTestData
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.cangnova.cangjie.test.sdk.SdkProcessRunner
import org.cangnova.cangjie.test.sdk.SdkTestMetadata
import org.eclipse.lsp4j.DefinitionParams
import org.eclipse.lsp4j.DiagnosticSeverity
import org.eclipse.lsp4j.DidChangeWatchedFilesParams
import org.eclipse.lsp4j.FileChangeType
import org.eclipse.lsp4j.FileEvent
import org.eclipse.lsp4j.TextDocumentIdentifier
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration

/** 官方 cjc 生成独立 CJO；真实 watched-files 协议必须更新目录视图、消费者诊断与精确会话失效。 */
@Tag("sdkRequired")
@Tag("sdkCompatibility")
@Tag("sdkSuite-binary-lsp")
@SdkTestMetadata(suite = "binary-lsp", components = ["cjc", "stdlib"], sdkCompatibility = true)
@EnabledOnOs(OS.WINDOWS)
@Timeout(180)
class LspBinaryArtifactChangeProtocolTest : AbstractLspIntegrationTest() {
    override val autoCreateDefaultSession = false

    /** 空库目录已进入 VFS 后，首次 CJO 创建与随后删除都只退休消费者，保留两个无关源码会话。 */
    @Test
    fun `created and deleted real CJO refresh consumers without retiring independent modules`(
        @TempDir root: Path,
    ) {
        val sdk = CangjieSdkFixture.requireSdkHome("真实 CJO Created/Deleted LSP 协议")
        val staging = Files.createDirectories(root.resolve("compiled"))
        val watchedRoot = Files.createDirectories(root.resolve("watched")).toRealPath()
        official(sdk, staging, "library", "libbinarychanges.a")
        official(sdk, staging, "dependency", "libdependency.a")
        val compiledCjo = staging.resolve("sample.binarychanges.cjo")
        assertTrue(Files.isRegularFile(compiledCjo), "测试必须使用官方 cjc 的专用包产物")
        // 独立编译 consumer 验证导入、函数签名与源码场景；LSP 之后只看到 watchedRoot 的实际目录。
        val consumerOutput = Files.createDirectories(root.resolve("consumer-oracle"))
        official(sdk, consumerOutput, "consumer", "libconsumer.a", staging)

        LspWorkspaceFixtureBuilder()
            .withStdlibRoot(CangjieSdkFixture.requireStdlibRoot(sdk))
            .addModule("consumer", packageSearchPaths = listOf(watchedRoot.toString()), requiredModuleNames = listOf("dependency"))
            .addModule("dependency", rootRelativePath = "dependency")
            .addModule("independent", rootRelativePath = "independent")
            .sourceFromTestData("Consumer.cj", "realSemantics/binaryChanges/consumer/Consumer.cj")
            .fileFromTestData("dependency/src/Dependency.cj", "realSemantics/binaryChanges/dependency/Dependency.cj")
            .fileFromTestData("independent/src/Independent.cj", "realSemantics/binaryChanges/independent/Independent.cj")
            .build()
            .use { fixture ->
                LspIntegrationTestConnection.create(defaultServerOptions()).use { connection ->
                    connection.initialize(fixture.initializeParams())
                    connection.initialized()
                    for (relative in listOf("independent/src/Independent.cj", "dependency/src/Dependency.cj")) {
                        connection.openDocument(fixture.uri(relative), fixture.text(relative))
                        connection.awaitPublishedDiagnostics(fixture.uri(relative)) { report ->
                            report.diagnostics.none { it.severity == DiagnosticSeverity.Error }
                        }
                    }
                    val consumerUri = fixture.uri("src/Consumer.cj")
                    val consumerText = fixture.text("src/Consumer.cj")
                    connection.openDocument(consumerUri, consumerText)
                    connection.awaitPublishedDiagnostics(consumerUri) { report ->
                        report.diagnostics.any { it.code?.left == "UNRESOLVED_IMPORT" }
                    }
                    val context = connection.server.context
                    val project = context.environment.project
                    val state = context.projectStructureState
                    val modules = state.allSourceLikeModules.filterIsInstance<CaSourceModule>().associateBy { it.name }
                    assertEquals(setOf("consumer", "dependency", "independent"), modules.keys)
                    val library =
                        modules
                            .getValue("consumer")
                            .directRegularDependencies
                            .filterIsInstance<CaLibraryModule>()
                            .single { module ->
                                module.binaryRoots.any { Path.of(it.virtualFile.path).toRealPath() == watchedRoot.toRealPath() }
                            }
                    val virtualRoot = library.binaryRoots.single().virtualFile
                    assertTrue(virtualRoot.children.isEmpty(), "创建前必须先缓存空目录的 VFS 子节点视图")
                    val sessions =
                        ReadAction.compute<Map<String, LLCfirSession>, RuntimeException> {
                            modules.mapValues { (_, module) -> module.getResolutionFacade(project).useSiteCfirSession }
                        }
                    val counts = modules.mapValues { (_, module) -> state.getModuleModificationCount(module) }
                    val rootsCount = state.projectRootsModificationCount
                    val watchedCjo = watchedRoot.resolve(compiledCjo.fileName)

                    Files.copy(compiledCjo, watchedCjo)
                    connection.clearPublishedDiagnostics()
                    connection.didChangeWatchedFiles(
                        DidChangeWatchedFilesParams(listOf(FileEvent(watchedCjo.toUri().toString(), FileChangeType.Created))),
                    )
                    connection.documentSymbol(connection.documentSymbolParams(consumerUri))
                    assertTrue(virtualRoot.children.any { it.name == compiledCjo.fileName.toString() }, "Created 必须更新实际 VFS 目录内容")
                    val created =
                        connection.awaitPublishedDiagnostics(consumerUri) { report ->
                            report.diagnostics.none { it.severity == DiagnosticSeverity.Error }
                        }
                    assertEquals(1, created.version, "磁盘库事件不得改变打开文档版本")
                    assertTrue(virtualRoot.children.any { it.name == compiledCjo.fileName.toString() }, "Created 通知必须刷新已经缓存的目录视图")
                    assertSame(library, modules.getValue("consumer").directRegularDependencies.single { it === library })
                    assertEquals(rootsCount, state.projectRootsModificationCount, "CJO 内容事件不得改变既有根图")
                    assertStableUnrelatedModules(connection, modules, sessions, counts)
                    val createdConsumerSession =
                        ReadAction.compute<LLCfirSession, RuntimeException> {
                            modules.getValue("consumer").getResolutionFacade(project).useSiteCfirSession
                        }
                    assertNotSame(sessions.getValue("consumer"), createdConsumerSession)
                    assertTrue(state.getModuleModificationCount(modules.getValue("consumer")) > counts.getValue("consumer"))
                    val position =
                        LspTextDocument(consumerUri, "cangjie", 1, consumerText)
                            .positionAt(consumerText.indexOf("externalValue()"))
                    val definition = connection.definition(DefinitionParams(TextDocumentIdentifier(consumerUri), position))
                    val targetUris = if (definition.isLeft) definition.left.map { it.uri } else definition.right.map { it.targetUri }
                    assertEquals(listOf(watchedCjo.toUri().toString()), targetUris.distinct(), "首次创建的实际 CJO 必须提供函数导航目标")

                    Files.delete(watchedCjo)
                    connection.clearPublishedDiagnostics()
                    connection.didChangeWatchedFiles(
                        DidChangeWatchedFilesParams(listOf(FileEvent(watchedCjo.toUri().toString(), FileChangeType.Deleted))),
                    )
                    val deleted =
                        connection.awaitPublishedDiagnostics(consumerUri) { report ->
                            report.diagnostics.any { it.code?.left == "UNRESOLVED_IMPORT" }
                        }
                    assertEquals(1, deleted.version)
                    assertFalse(virtualRoot.children.any { it.name == compiledCjo.fileName.toString() }, "Deleted 通知必须删除目录视图中的旧 CJO")
                    assertStableUnrelatedModules(connection, modules, sessions, counts)
                    ReadAction.run<RuntimeException> {
                        assertNotSame(createdConsumerSession, modules.getValue("consumer").getResolutionFacade(project).useSiteCfirSession)
                    }
                    assertEquals(rootsCount, state.projectRootsModificationCount)
                    assertTrue(DiagnosticCollectionFailures.drain().isEmpty(), "CJO 增删不能以隔离异常伪装为诊断刷新")
                }
            }
    }

    /** 精确检查旧源模块身份、无关会话与计数，不能只靠消费者诊断变化推断失效边界正确。 */
    private fun assertStableUnrelatedModules(
        connection: LspIntegrationTestConnection,
        modules: Map<String, CaSourceModule>,
        sessions: Map<String, LLCfirSession>,
        counts: Map<String, Long>,
    ) {
        val context = connection.server.context
        val state = context.projectStructureState
        for ((name, module) in modules) {
            assertSame(module, state.allSourceLikeModules.filterIsInstance<CaSourceModule>().single { it.name == name })
        }
        ReadAction.run<RuntimeException> {
            for (name in listOf("dependency", "independent")) {
                val module = modules.getValue(name)
                assertSame(sessions.getValue(name), module.getResolutionFacade(context.environment.project).useSiteCfirSession)
                assertEquals(counts.getValue(name), state.getModuleModificationCount(module))
            }
        }
    }

    /** 官方 CJO 的生成与 consumer 独立编译都走既有 SDK 进程工具，不自行构造二进制元数据。 */
    private fun official(
        sdk: Path,
        output: Path,
        sourceDirectory: String,
        libraryName: String,
        importRoot: Path? = null,
    ) {
        val command =
            buildList {
                add(CangjieSdkFixture.requireCompiler(sdk).toString())
                addAll(listOf("-p", LspTestData.path("realSemantics/binaryChanges/$sourceDirectory").toString()))
                if (importRoot != null) addAll(listOf("--import-path", importRoot.toString()))
                addAll(listOf("--output-type=staticlib", "--output-dir", output.toString(), "-o", libraryName))
            }
        val result =
            SdkProcessRunner.run(
                command = command,
                timeout = Duration.ofSeconds(45),
                workingDirectory = output,
                environment =
                    CangjieSdkFixture.processEnvironment(sdk) +
                        mapOf(
                            "PATH" to
                                listOf(sdk.resolve("bin"), sdk.resolve("runtime/lib/windows_x86_64_cjnative"), sdk.resolve("tools/bin"))
                                    .joinToString(";") + ";" + System.getenv("PATH"),
                        ),
            )
        assertEquals(0, result.exitCode, "官方命令失败：$command\n${result.output}")
    }
}
