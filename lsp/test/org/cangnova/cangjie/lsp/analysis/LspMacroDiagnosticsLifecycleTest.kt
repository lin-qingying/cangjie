package org.cangnova.cangjie.lsp.analysis

import com.intellij.openapi.application.ReadAction
import org.cangnova.cangjie.CangJieCoreEnvironmentMode
import org.cangnova.cangjie.analysis.api.projectStructure.CaSourceModule
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getResolutionFacade
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirResolvableModuleSession
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.buildPreMacroRawBuildResultForModule
import org.cangnova.cangjie.analysis.macro.expansion.MacroSemanticExpansionEnvironment
import org.cangnova.cangjie.analysis.macro.expansion.MacroSemanticExpansionService
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.expressions.CfirLazyBlock
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.cfir.resolve.providers.macro.CfirMacroSemanticState
import org.cangnova.cangjie.cfir.resolve.providers.macro.macroSemanticAvailabilityOrNull
import org.cangnova.cangjie.config.CompilerConfiguration
import org.cangnova.cangjie.lsp.CangjieLspServerOptions
import org.cangnova.cangjie.lsp.capabilities.CangjieLspFeatureSet
import org.cangnova.cangjie.lsp.server.CangjieLanguageServer
import org.cangnova.cangjie.lsp.server.CangjieLspRequest
import org.cangnova.cangjie.lsp.server.CangjieRequestExecutor
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.cangnova.cangjie.lsp.testkit.LspIntegrationTestConnection
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.cangnova.cangjie.lsp.testkit.ServiceLoadedLspTestEnvironment
import org.cangnova.cangjie.macro.expansion.MacroExpansionOutcome
import org.cangnova.cangjie.macro.expansion.MacroSemanticExpansionEngine
import org.cangnova.cangjie.psi.CjFile
import org.eclipse.lsp4j.Diagnostic
import org.eclipse.lsp4j.WorkspaceDocumentDiagnosticReport
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger
import java.util.logging.Handler
import java.util.logging.Level
import java.util.logging.LogRecord
import java.util.logging.Logger

/** 使用真实 server、环境与宏生命周期回调，仅控制 facade 收集边界，不伪造宏展开或诊断语义。 */
@Timeout(20)
class LspMacroDiagnosticsLifecycleTest {
    /** 完整模块输入保留全部文件，只有实际含宏的文件构造正文；嵌套调用不能漏采。 */
    @Test
    fun `macro module input retains lazy ordinary bodies and nested macro surfaces`() {
        val options =
            CangjieLspServerOptions(
                environmentMode = CangJieCoreEnvironmentMode.UnitTest,
                environmentFactory = { ServiceLoadedLspTestEnvironment.create() },
                exitHandler = {},
            )
        LspWorkspaceFixtureBuilder()
            .source("Ordinary.cj", "package sample.input\nfunc ordinary(): Int64 { return 1 }")
            .source("Macro.cj", "package sample.input\nfunc nested(): Int64 { return @Missing(1) }")
            .build()
            .use { fixture ->
                LspIntegrationTestConnection.create(options).use { connection ->
                    connection.initialize(fixture.initializeParams())
                    val project = connection.server.context.environment.project
                    val module =
                        connection.server.context.projectStructureState.allSourceLikeModules
                            .filterIsInstance<CaSourceModule>()
                            .single()
                    val session =
                        ReadAction.compute<LLCfirResolvableModuleSession, RuntimeException> {
                            module.getResolutionFacade(project).sessionProvider.getResolvableSession(module)
                        }
                    val pre = checkNotNull(session.buildPreMacroRawBuildResultForModule())
                    assertEquals(2, pre.files.size)
                    val ordinary = pre.files.single { (it.sourceFileIdentity as CjFile).name == "Ordinary.cj" }
                    assertTrue(ordinary.surfaces.isEmpty())
                    assertTrue(
                        ordinary.cfirFile.declarations
                            .filterIsInstance<CfirNamedFunction>()
                            .single()
                            .body is CfirLazyBlock,
                    )
                    ReadAction.run<RuntimeException> {
                        val ordinarySource = ordinary.sourceFileIdentity as CjFile
                        val raw = ordinarySource.getOrBuildCfirFile(module.getResolutionFacade(project))
                        assertNotSame(ordinary.cfirFile, raw, "构造与实时分析各自拥有 CFIR 产品")
                        assertSame(ordinary.cfirFile.psi, raw.psi, "同 session、源码和编译输入复用完整 parser 产品")
                    }
                    val macro = pre.files.single { (it.sourceFileIdentity as CjFile).name == "Macro.cj" }
                    assertTrue(macro.surfaces.isNotEmpty(), "嵌套表达式宏必须进入正式构造输入")
                    assertFalse(
                        macro.cfirFile.declarations
                            .filterIsInstance<CfirNamedFunction>()
                            .single()
                            .body is CfirLazyBlock,
                    )
                }
            }
    }

    /** 空诊断仍通过真实协议发布当前版本的完成资格，不能依赖首条 diagnostic.data。 */
    @Test
    fun `empty diagnostics carry semantic completion over json rpc`() {
        val options =
            CangjieLspServerOptions(
                environmentMode = CangJieCoreEnvironmentMode.UnitTest,
                environmentFactory = { ServiceLoadedLspTestEnvironment.create() },
                exitHandler = {},
            )
        LspWorkspaceFixtureBuilder()
            .source("main.cj", "package sample.status\nfunc value(): Int64 { return 1 }")
            .build()
            .use { fixture ->
                LspIntegrationTestConnection.create(options).use { connection ->
                    connection.initialize(fixture.initializeParams())
                    connection.initialized()
                    val uri = fixture.uri("src/main.cj")
                    connection.openDocument(uri, fixture.text("src/main.cj"), version = 3)
                    assertTrue(connection.awaitPublishedDiagnostics(uri).diagnostics.isEmpty())
                    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
                    while (connection.diagnosticStatuses().none { it.uri == uri && it.version == 3 } && System.nanoTime() < deadline) {
                        Thread.sleep(10)
                    }
                    val status = connection.diagnosticStatuses().last { it.uri == uri }
                    assertEquals(3, status.version)
                    assertEquals("COMPLETE", status.completeness)
                }
            }
    }

    /** 取消/输入变更没有新语义产品；无宏终态的正式刷新结束后，它们不能再安排诊断。 */
    @Test
    fun `cancelled and changed input macro outcomes do not schedule diagnostics`() {
        val collections = AtomicInteger()
        val facade =
            object : AbstractCangjieAnalysisFacade() {
                override val supportedFeatures = CangjieLspFeatureSet(diagnostics = true)

                override fun collectWorkspaceDiagnostics(context: CangjieAnalysisRequestContext): List<WorkspaceDocumentDiagnosticReport> {
                    assertEquals(WorkspaceDiagnosticScope.MACRO_CANDIDATES, context.workspaceDiagnosticScope)
                    collections.incrementAndGet()
                    return emptyList()
                }
            }
        withServer(facade) { server, module, macroEnvironment ->
            val session =
                ReadAction.compute<LLCfirResolvableModuleSession, RuntimeException> {
                    module.getResolutionFacade(server.context.environment.project).sessionProvider.getResolvableSession(module)
                }
            MacroSemanticExpansionService.getInstance(server.context.environment.project).awaitIdle(module)
            server.context.requestExecutor
                .computeBackground(CangjieLspRequest.PUBLISH_DIAGNOSTICS) {}
                .get(5, TimeUnit.SECONDS)
            assertEquals(1, collections.get(), "真实无宏终态须刷新一次诊断完整性")
            listOf(MacroExpansionOutcome.CANCELLED, MacroExpansionOutcome.INPUT_CHANGED)
                .forEach { macroEnvironment.onAbandoned(session, it) }
            // 同一后台优先级的正式屏障才能证明先前诊断任务已完成；前台屏障会越过后台任务。
            server.context.requestExecutor
                .computeBackground(CangjieLspRequest.PUBLISH_DIAGNOSTICS) {}
                .get(5, TimeUnit.SECONDS)
            assertEquals(1, collections.get())
            macroEnvironment.onSnapshotInvalidated(module)
            server.context.requestExecutor
                .computeBackground(CangjieLspRequest.PUBLISH_DIAGNOSTICS) {}
                .get(5, TimeUnit.SECONDS)
            assertEquals(2, collections.get(), "实际快照失效仍需刷新相关诊断")
        }
    }

    /** 无宏确认产生正式完整产品；由刷新触发的同会话请求不能构造/刷新成环。 */
    @Test
    fun `no macro surface completes semantic availability and refreshes once without rebuilding`() {
        val collections = AtomicInteger()
        val facade =
            object : AbstractCangjieAnalysisFacade() {
                override val supportedFeatures = CangjieLspFeatureSet(diagnostics = true)

                override fun collectWorkspaceDiagnostics(context: CangjieAnalysisRequestContext): List<WorkspaceDocumentDiagnosticReport> {
                    assertEquals(WorkspaceDiagnosticScope.MACRO_CANDIDATES, context.workspaceDiagnosticScope)
                    collections.incrementAndGet()
                    val project = context.environment.project
                    val structure = AnalysisApiLspProjectStructureState.getInstance(project)
                    val module = structure.allSourceLikeModules.filterIsInstance<CaSourceModule>().single()
                    val session =
                        ReadAction.compute<LLCfirResolvableModuleSession, RuntimeException> {
                            module.getResolutionFacade(project).sessionProvider.getResolvableSession(module)
                        }
                    MacroSemanticExpansionService.getInstance(project).request(session)
                    return emptyList()
                }
            }
        withServer(facade) { server, module, _ ->
            val project = server.context.environment.project
            val session =
                ReadAction.compute<LLCfirResolvableModuleSession, RuntimeException> {
                    module.getResolutionFacade(project).sessionProvider.getResolvableSession(module)
                }
            val service = MacroSemanticExpansionService.getInstance(project)
            service.awaitIdle(module)
            server.context.requestExecutor
                .computeBackground(CangjieLspRequest.PUBLISH_DIAGNOSTICS) {}
                .get(5, TimeUnit.SECONDS)
            val completed = checkNotNull(session.macroSemanticAvailabilityOrNull).current()
            assertEquals(CfirMacroSemanticState.NOT_REQUIRED, completed.state)
            assertTrue(completed.isComplete)
            assertTrue(completed.dependencies.isEmpty())
            assertEquals(MacroExpansionOutcome.NO_MACRO_SURFACE, service.metrics(module).lastOutcome)
            assertEquals(1L, service.metrics(module).constructionsStarted)
            assertEquals(1, collections.get())

            repeat(8) { service.request(session) }
            service.awaitIdle(module)
            server.context.requestExecutor
                .computeBackground(CangjieLspRequest.PUBLISH_DIAGNOSTICS) {}
                .get(5, TimeUnit.SECONDS)
            assertSame(completed, checkNotNull(session.macroSemanticAvailabilityOrNull).current())
            assertEquals(1L, service.metrics(module).constructionsStarted)
            assertEquals(1, collections.get(), "完成后的重复请求及诊断反馈不能产生第二次刷新")
        }
    }

    /** 宏刷新只收集可能拥有宏的文件，显式工作区诊断仍保留所有文件的常规错误。 */
    @Test
    fun `macro refresh excludes unrelated non macro files before semantic checking`() {
        val options =
            CangjieLspServerOptions(
                environmentMode = CangJieCoreEnvironmentMode.UnitTest,
                environmentFactory = { ServiceLoadedLspTestEnvironment.create() },
                exitHandler = {},
            )
        LspWorkspaceFixtureBuilder()
            .source("Ordinary.cj", "package sample\nfunc ordinary(): Int64 { return \"bad\" }")
            .source("Macro.cj", "package sample\n@Missing\nfunc macroRoot(): Unit {}")
            .build()
            .use { fixture ->
                LspIntegrationTestConnection.create(options).use { connection ->
                    connection.initialize(fixture.initializeParams())
                    val server = connection.server
                    val context = server.context.requestContext()
                    val macroReports =
                        server.context.analysisFacade.collectWorkspaceDiagnostics(
                            context.copy(workspaceDiagnosticScope = WorkspaceDiagnosticScope.MACRO_CANDIDATES),
                        )
                    assertEquals(
                        listOf(fixture.uri("src/Macro.cj")),
                        macroReports.map { it.workspaceFullDocumentDiagnosticReport.uri },
                    )
                    ReadAction.run<RuntimeException> {
                        val module =
                            server.context.projectStructureState.allSourceLikeModules
                                .filterIsInstance<CaSourceModule>()
                                .single()
                        val file = module.psiRoots.filterIsInstance<CjFile>().single { it.name == "Macro.cj" }
                        val cfir = file.getOrBuildCfirFile(module.getResolutionFacade(server.context.environment.project))
                        val function = cfir.declarations.filterIsInstance<CfirNamedFunction>().single()
                        assertTrue(function.resolvePhase < CfirResolvePhase.BODY_RESOLVE)
                        assertTrue(function.body is CfirLazyBlock, "专项宏诊断不能执行普通声明体解析")
                    }
                    val allReports = server.context.analysisFacade.collectWorkspaceDiagnostics(context)
                    val ordinary = allReports.single { it.workspaceFullDocumentDiagnosticReport.uri == fixture.uri("src/Ordinary.cj") }
                    assertTrue(ordinary.workspaceFullDocumentDiagnosticReport.items.any { it.code.left == "RETURN_TYPE_MISMATCH" })
                }
            }
    }

    /** close 必须等当前收集退出才释放环境；其拥有的刷新 future 取消不应记作 SEVERE。 */
    @Test
    fun `closing macro diagnostics collection waits for cleanup without severe cancellation logs`() {
        val facade = BlockingWorkspaceDiagnosticsFacade()
        val closingExecutor = Executors.newSingleThreadExecutor()
        val logs = SevereLogRecorder()
        try {
            withServer(facade) { server, module, macroEnvironment ->
                try {
                    val project = server.context.environment.project
                    macroEnvironment.onSnapshotInvalidated(module)
                    assertTrue(facade.started.await(5, TimeUnit.SECONDS), "宏回调必须抵达真实 server 的 workspace diagnostics")
                    val closing = closingExecutor.submit { server.close() }
                    assertTrue(facade.interrupted.await(5, TimeUnit.SECONDS), "close 必须中断在途工作线程")
                    assertThrows(TimeoutException::class.java) { closing.get(100, TimeUnit.MILLISECONDS) }
                    assertEquals(0, facade.closeCount.get(), "正在收集时不得关闭 facade")
                    assertFalse(project.isDisposed, "正在收集时不得释放平台环境")

                    facade.finishCleanup.countDown()
                    closing.get(5, TimeUnit.SECONDS)
                    assertEquals(1, facade.closeCount.get())
                    assertTrue(project.isDisposed)
                    assertTrue(logs.records.isEmpty(), "关闭取消不应产生 SEVERE：${logs.records.map { it.message }}")

                    macroEnvironment.onSnapshotInvalidated(module)
                    assertEquals(1, facade.collections.get(), "close 后宏回调不得再提交诊断刷新")
                    assertTrue(logs.records.isEmpty(), "关闭后回调不得把拒绝提交记作诊断失败")
                } finally {
                    // 断言失败也必须先释放收集闸门，再交给真实 connection 执行 close。
                    facade.finishCleanup.countDown()
                }
            }
        } finally {
            facade.finishCleanup.countDown()
            closingExecutor.shutdownNow()
            logs.close()
        }
    }

    /** 生命周期取消之外的真实 facade 失败仍须保留异常与 SEVERE，不能用取消规则吞掉。 */
    @Test
    fun `macro diagnostics facade failure retains severe error evidence`() {
        val failure = IllegalStateException("workspace diagnostic collection failed")
        val facade =
            object : AbstractCangjieAnalysisFacade() {
                override val supportedFeatures = CangjieLspFeatureSet(diagnostics = true)

                override fun collectWorkspaceDiagnostics(context: CangjieAnalysisRequestContext): List<WorkspaceDocumentDiagnosticReport> =
                    throw failure
            }
        val logs = SevereLogRecorder()
        try {
            withServer(facade) { _, module, macroEnvironment ->
                macroEnvironment.onSnapshotInvalidated(module)
                assertTrue(logs.serverReceived.await(5, TimeUnit.SECONDS), "真实刷新失败必须记录服务端 SEVERE")
                val record = logs.records.single { it.loggerName == CangjieLanguageServer::class.java.name }
                assertTrue(record.message.contains("Failed to refresh LSP diagnostics"))
                val cause = generateSequence(record.thrown) { it.cause }.last()
                assertSame(failure, cause, "SEVERE 必须保留真实 facade 失败原因")
            }
        } finally {
            logs.close()
        }
    }

    @OptIn(CompilerConfiguration.Internals::class)
    private fun withServer(
        facade: AbstractCangjieAnalysisFacade,
        action: (CangjieLanguageServer, CaSourceModule, MacroSemanticExpansionEnvironment) -> Unit,
    ) {
        val macroOptions =
            LspMacroExpansionOptions(
                engine = MacroSemanticExpansionEngine.Unavailable,
                compilerConfigurationProvider = { _, _, _ -> CompilerConfiguration() },
            )
        val options =
            CangjieLspServerOptions(
                environmentMode = CangJieCoreEnvironmentMode.UnitTest,
                macroExpansion = macroOptions,
                environmentFactory = { ServiceLoadedLspTestEnvironment.create(macroExpansion = macroOptions) },
                analysisFacadeFactory = { facade },
                exitHandler = {},
            )
        LspWorkspaceFixtureBuilder()
            .source("main.cj", "package sample.lifecycle\nfunc value(): Int64 { return 1 }")
            .build()
            .use { fixture ->
                LspIntegrationTestConnection.create(options).use { connection ->
                    connection.initialize(fixture.initializeParams())
                    connection.initialized()
                    val server = connection.server
                    val module =
                        server.context.projectStructureState.allSourceLikeModules
                            .filterIsInstance<CaSourceModule>()
                            .single()
                    val macroEnvironment = requireNotNull(MacroSemanticExpansionEnvironment.getInstance(server.context.environment.project))
                    action(server, module, macroEnvironment)
                }
            }
    }

    /** 中断后仍保留实际收集的清理窗口，让测试准确控制 close 等待的生命周期边界。 */
    private class BlockingWorkspaceDiagnosticsFacade : AbstractCangjieAnalysisFacade() {
        override val supportedFeatures = CangjieLspFeatureSet(diagnostics = true)
        val started = CountDownLatch(1)
        val interrupted = CountDownLatch(1)
        val finishCleanup = CountDownLatch(1)
        val collections = AtomicInteger()
        val closeCount = AtomicInteger()

        override fun collectDiagnostics(
            context: CangjieAnalysisRequestContext,
            document: LspTextDocument,
        ): List<Diagnostic> = emptyList()

        override fun collectWorkspaceDiagnostics(context: CangjieAnalysisRequestContext): List<WorkspaceDocumentDiagnosticReport> {
            collections.incrementAndGet()
            started.countDown()
            try {
                finishCleanup.await()
            } catch (_: InterruptedException) {
                interrupted.countDown()
                finishCleanup.await()
            }
            return emptyList()
        }

        override fun close() {
            closeCount.incrementAndGet()
        }
    }

    private class SevereLogRecorder : Handler() {
        val records = CopyOnWriteArrayList<LogRecord>()
        val received = CountDownLatch(1)
        val serverReceived = CountDownLatch(1)
        private val loggers =
            listOf(
                Logger.getLogger(CangjieLanguageServer::class.java.name),
                Logger.getLogger(CangjieRequestExecutor::class.java.name),
            )

        init {
            loggers.forEach { it.addHandler(this) }
        }

        override fun publish(record: LogRecord) {
            if (record.level.intValue() >= Level.SEVERE.intValue()) {
                records += record
                received.countDown()
                if (record.loggerName == CangjieLanguageServer::class.java.name) serverReceived.countDown()
            }
        }

        override fun flush() {}

        override fun close() {
            loggers.forEach { it.removeHandler(this) }
        }
    }
}
