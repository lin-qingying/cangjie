package org.cangnova.cangjie.lsp.analysis

import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.PsiManager
import org.cangnova.cangjie.CangJieCoreEnvironmentMode
import org.cangnova.cangjie.analysis.api.CaSession
import org.cangnova.cangjie.analysis.api.analyze
import org.cangnova.cangjie.analysis.api.projectStructure.CaLibraryModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaSourceModule
import org.cangnova.cangjie.analysis.api.restoreSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPatternBindingSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaSymbolOrigin
import org.cangnova.cangjie.analysis.decompiled.psi.CjoFileDecompilers
import org.cangnova.cangjie.analysis.decompiler.stub.file.CangJieMetadataStubBuilder
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getResolutionFacade
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.resolveToCfirSymbol
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.DiagnosticCollectionFailures
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirResolvableModuleSession
import org.cangnova.cangjie.analysis.macro.expansion.MacroSemanticExpansionEnvironment
import org.cangnova.cangjie.analysis.macro.expansion.MacroSemanticExpansionService
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroConstructionService
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.resolve.toSymbol
import org.cangnova.cangjie.config.CompilerConfiguration
import org.cangnova.cangjie.config.addCangJieSourceRoot
import org.cangnova.cangjie.config.addClasspathRoot
import org.cangnova.cangjie.config.languageVersionSettings
import org.cangnova.cangjie.config.moduleName
import org.cangnova.cangjie.config.targetPlatform
import org.cangnova.cangjie.config.useLightTree
import org.cangnova.cangjie.frontend.pipeline.FrontendMacroSemanticExpansionEngine
import org.cangnova.cangjie.frontend.pipeline.MacroArtifactPackage
import org.cangnova.cangjie.frontend.pipeline.MacroCompilationCacheContext
import org.cangnova.cangjie.frontend.pipeline.MacroExecutorFactory
import org.cangnova.cangjie.frontend.pipeline.installDefaultMacroFragmentParserFactory
import org.cangnova.cangjie.frontend.pipeline.macroArtifactPackages
import org.cangnova.cangjie.frontend.pipeline.macroCompilationCacheContext
import org.cangnova.cangjie.frontend.pipeline.macroCompilerEnvironment
import org.cangnova.cangjie.frontend.pipeline.macroConstructionMode
import org.cangnova.cangjie.frontend.pipeline.macroConstructionReadAccess
import org.cangnova.cangjie.frontend.pipeline.macroExecutorFactory
import org.cangnova.cangjie.frontend.pipeline.macroExpansionDemandAutoCompilationEnabled
import org.cangnova.cangjie.frontend.pipeline.macroSdkHome
import org.cangnova.cangjie.lsp.CangjieLspEnvironment
import org.cangnova.cangjie.lsp.CangjieLspServerOptions
import org.cangnova.cangjie.lsp.framework.AbstractLspIntegrationTest
import org.cangnova.cangjie.lsp.framework.LspIntegrationTestSession
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.cangnova.cangjie.lsp.testkit.CangjieSdkFixture
import org.cangnova.cangjie.lsp.testkit.LspTestData
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixture
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.cangnova.cangjie.lsp.testkit.ServiceLoadedLspTestEnvironment
import org.cangnova.cangjie.macro.expansion.MacroConstructionReadAccess
import org.cangnova.cangjie.macro.expansion.MacroExpansionBarrier
import org.cangnova.cangjie.macro.expansion.MacroExpansionOutcome
import org.cangnova.cangjie.macro.expansion.SdkHandle
import org.cangnova.cangjie.macro.process.LspMacroServerMacroExecutor
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CjBindingPattern
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjMacroExpression
import org.cangnova.cangjie.psi.CjPatternVariable
import org.cangnova.cangjie.psi.CjSimpleNameExpression
import org.cangnova.cangjie.psi.psiUtil.collectDescendantsOfType
import org.cangnova.cangjie.psi.psiUtil.getStrictParentOfType
import org.cangnova.cangjie.test.sdk.SdkProcessRunner
import org.eclipse.lsp4j.DefinitionParams
import org.eclipse.lsp4j.Diagnostic
import org.eclipse.lsp4j.DiagnosticSeverity
import org.eclipse.lsp4j.HoverParams
import org.eclipse.lsp4j.Location
import org.eclipse.lsp4j.Range
import org.eclipse.lsp4j.ReferenceContext
import org.eclipse.lsp4j.ReferenceParams
import org.eclipse.lsp4j.TextDocumentIdentifier
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.logging.Handler
import java.util.logging.Level
import java.util.logging.LogRecord
import java.util.logging.Logger

/** 官方 cjc/CJO/DLL 与真实 LSP 双端连接共同验证；SDK 缺失或 native 失败必须失败。 */
@org.junit.jupiter.api.Tag("sdkRequired")
@org.junit.jupiter.api.Tag("sdkSuite-macro-lsp")
@org.junit.jupiter.api.Tag("sdkCompatibility")
@org.cangnova.cangjie.test.sdk.SdkTestMetadata(
    suite = "macro-lsp",
    components = ["cjc", "stdlib", "macro-server", "macro-runtime"],
    sdkCompatibility = true,
    realProject = false,
)
@EnabledOnOs(OS.WINDOWS)
@Timeout(180)
class CangjieRealPatternArtifactProtocolTest : AbstractLspIntegrationTest() {
    override val autoCreateDefaultSession: Boolean = false
    private lateinit var environment: CangjieLspEnvironment
    private var macroOptions: LspMacroExpansionOptions? = null

    /** 只记录真实 construction 回调；同一个 session 的每次 started 都有独立观测对象。 */
    private class NativeConstruction(
        val session: LLCfirResolvableModuleSession,
    ) {
        @Volatile
        var outcome: MacroExpansionOutcome? = null
    }

    /** 仅暂停首个真实 provider 写发布之后的终态前窗口，不构造或替换任何 snapshot。 */
    private class NativePublicationGate {
        val published = CountDownLatch(1)
        val release = CountDownLatch(1)
        private val claimed = AtomicBoolean()

        @Volatile
        var session: LLCfirResolvableModuleSession? = null
            private set

        fun pauseAfterPublished(publishedSession: LLCfirResolvableModuleSession) {
            if (!claimed.compareAndSet(false, true)) return
            session = publishedSession
            published.countDown()
            assertTrue(release.await(30, TimeUnit.SECONDS), "真实写发布窗口必须由测试释放，不能等待到关闭阶段")
        }
    }

    private val nativeConstructions = CopyOnWriteArrayList<NativeConstruction>()
    private val nativeTerminalEvents =
        CopyOnWriteArrayList<Pair<LLCfirResolvableModuleSession, MacroExpansionOutcome>>()
    private val severeLogs = CopyOnWriteArrayList<LogRecord>()
    private val severeHandler =
        object : Handler() {
            override fun publish(record: LogRecord) {
                if (record.level.intValue() >= Level.SEVERE.intValue()) severeLogs.add(record)
            }

            override fun flush() {}

            override fun close() {}
        }

    /** 保留原日志输出，同时让异步刷新/关闭阶段的 SEVERE 成为真实失败。 */
    @BeforeEach
    fun observeNativeProtocolFailures() {
        Logger.getLogger("").addHandler(severeHandler)
    }

    @AfterEach
    @Timeout(30)
    fun assertNativeProtocolFailuresAreNotIgnored() {
        try {
            assertAll(
                { assertNoNativeConstructionFailures() },
                {
                    nativeConstructions.forEach { construction ->
                        assertNotNull(
                            construction.outcome,
                            "真实 native started 没有终态回调，不能把 idle 当成功：${construction.session}",
                        )
                    }
                },
                {
                    val failures = DiagnosticCollectionFailures.drain()
                    assertEquals(
                        emptyList<Throwable>(),
                        failures,
                        "真实 LL 诊断隔离异常不能作为零 error：$failures",
                    )
                },
                {
                    assertEquals(
                        emptyList<LogRecord>(),
                        severeLogs.toList(),
                        "真实协议不能忽略 SEVERE：${severeLogs.map { "${it.loggerName}: ${it.message} ${it.thrown}" }}",
                    )
                },
            )
        } finally {
            Logger.getLogger("").removeHandler(severeHandler)
        }
    }

    override fun defaultServerOptions(): CangjieLspServerOptions =
        CangjieLspServerOptions(
            environmentMode = CangJieCoreEnvironmentMode.UnitTest,
            macroExpansion = macroOptions,
            environmentFactory = {
                ServiceLoadedLspTestEnvironment.create(macroExpansion = macroOptions).also { environment = it }
            },
            exitHandler = {},
        )

    /** 库源码不进入 LSP source roots；声明 oracle 来自实际 cjc CJO 的独立 compiled PSI。 */
    @Test
    fun `real CJO tuple leaves preserve aliases and includeDeclaration`(
        @TempDir root: Path,
    ) {
        val sdk = CangjieSdkFixture.requireSdkHome("真实 CJO pattern LSP 协议")
        val out = Files.createDirectories(root.resolve("binary"))
        official(
            sdk,
            out,
            "-p",
            LspTestData.path("realSemantics/patternArtifacts/library").toString(),
            "--output-type=staticlib",
            "--output-dir",
            out.toString(),
            "-o",
            "libbinarypatterns.a",
        )
        val cjo = out.resolve("sample.binarypatterns.cjo")
        assertTrue(Files.isRegularFile(cjo), "必须使用官方编译产物")
        official(
            sdk,
            root,
            "-p",
            LspTestData.path("realSemantics/patternArtifacts/binary-consumer").toString(),
            "--import-path",
            out.toString(),
            "--output-type=staticlib",
            "--output-dir",
            root.toString(),
            "-o",
            "libconsumer.a",
        )
        LspWorkspaceFixtureBuilder()
            .addModule(name = "consumer", packageSearchPaths = listOf(out.toString()))
            .sourceFromTestData("Consumer.cj", "realSemantics/patternArtifacts/binary-consumer/Consumer.cj")
            .build()
            .use { fixture ->
                // 全新 server/project 重复同一 oracle；不复用旧 session 的 symbol。
                repeat(2) {
                    createSession(fixture.initializeParams()).use { session ->
                        session.openDocument(fixture.uri("src/Consumer.cj"), fixture.text("src/Consumer.cj"))
                        assertNoErrors(session, fixture, "src/Consumer.cj")
                        val vf = requireNotNull(VirtualFileManager.getInstance().refreshAndFindFileByNioPath(cjo))
                        val manager = PsiManager.getInstance(environment.project)
                        val psi = manager.findFile(vf)
                        val compiled =
                            requireNotNull(psi as? CjFile) {
                                val full = CjoFileDecompilers.find(vf, CjoFileDecompilers.Full::class.java)
                                val builder = full?.getStubBuilder() as? CangJieMetadataStubBuilder
                                val header =
                                    vf.inputStream
                                        .use {
                                            it.readNBytes(
                                                16,
                                            )
                                        }.joinToString(" ") { "%02x".format(it.toInt() and 0xff) }
                                "真实 CJO PSI 缺失：type=${vf.fileType.name}/${vf.fileType.javaClass.name}; " +
                                    "binary=${vf.fileType.isBinary}; extension=${vf.extension}; header=$header; " +
                                    "projectDefault=${environment.project.isDefault}; psi=${psi?.javaClass?.name}; " +
                                    "view=${manager.findViewProvider(vf)?.javaClass?.name}; " +
                                    "registeredFull=${CjoFileDecompilers.EP_NAME.extensionList.map { it.javaClass.name }}; " +
                                    "acceptedFull=${full?.javaClass?.name}; supported=${builder?.isSupported(vf)}; " +
                                    "hasStub=${builder?.hasStub(
                                        vf,
                                    )}; metadata=${builder?.readFileSafely(vf, project = environment.project)?.javaClass?.name}"
                            }
                        assertTrue(compiled.isCompiled)
                        // 真实 compiled stub 是声明树来源；此处不能用强制加载反编译 AST 的遍历入口。
                        val pending = ArrayDeque<com.intellij.psi.stubs.StubElement<*>>()
                        pending.add(requireNotNull(compiled.stub))
                        val bindings =
                            buildList {
                                while (pending.isNotEmpty()) {
                                    val stub = pending.removeFirst()
                                    (stub.psi as? CjBindingPattern)?.let(::add)
                                    pending.addAll(stub.childrenStubs)
                                }
                            }.associateBy { it.name }
                        assertEquals(setOf("libraryCount", "libraryLabel", "libraryFlag"), bindings.keys)
                        val uses = binaryUses(fixture)
                        val source = currentFile(fixture, "src/Consumer.cj")
                        readAnalyze(source) {
                            for (name in uses.keys) {
                                val declaration = bindings.getValue(name)
                                val leaf = requireNotNull(declaration.bindingSymbol)
                                assertInstanceOf(CaPatternBindingSymbol::class.java, leaf)
                                val owner = requireNotNull(declaration.getStrictParentOfType<CjPatternVariable>()).symbol
                                assertEquals(listOf(leaf), owner.entries)
                                val module = assertInstanceOf(CaLibraryModule::class.java, leaf.containingModule)
                                assertNotEquals(useSiteModule, module)
                                assertEquals(CaSymbolOrigin.LIBRARY, leaf.origin)
                                assertSame(declaration, leaf.psi)
                                assertEquals(FqName("sample.binarypatterns"), requireNotNull(leaf.callableId).packageName)
                                assertEquals(
                                    leaf,
                                    getTopLevelCallableSymbols(FqName("sample.binarypatterns"), Name.identifier(name)).single(),
                                )
                                val alias =
                                    when (name) {
                                        "libraryCount" -> "firstCount"
                                        else -> name
                                    }
                                val use =
                                    source
                                        .collectDescendantsOfType<CjSimpleNameExpression>()
                                        .last { it.text == alias }
                                assertEquals(leaf, use.resolveToSymbol())
                                assertEquals(name, leaf.name.asString())
                            }
                        }
                        for ((name, expectedUses) in uses) {
                            val declaration = bindings.getValue(name)
                            val libraryDocument = LspTextDocument(cjo.toUri().toString(), "cangjie", 0, compiled.text)
                            val nameRange = requireNotNull(declaration.nameIdentifier).textRange
                            val declarationLocation =
                                Location(
                                    cjo.toUri().toString(),
                                    Range(
                                        libraryDocument.positionAt(nameRange.startOffset),
                                        libraryDocument.positionAt(nameRange.endOffset),
                                    ),
                                )
                            val definition =
                                Location(
                                    cjo.toUri().toString(),
                                    Range(
                                        libraryDocument.positionAt(declaration.textRange.startOffset),
                                        libraryDocument.positionAt(declaration.textRange.endOffset),
                                    ),
                                )
                            assertProtocol(session, expectedUses, declarationLocation, definition)
                        }
                    }
                }
            }
    }

    /** 三个生成叶子共享 producing invocation，但跨包别名引用集合必须各自独立。 */
    @Test
    fun `real native macro tuple leaves preserve canonical identities`(
        @TempDir root: Path,
    ) {
        val sdk = CangjieSdkFixture.requireSdkHome("真实 native macro pattern LSP 协议")
        CangjieSdkFixture.requireMacroServer(sdk)
        val out = Files.createDirectories(root.resolve("macros"))
        official(
            sdk,
            out,
            "-p",
            LspTestData.path("realSemantics/patternArtifacts/macros").toString(),
            "--compile-macro",
            "--output-dir",
            out.toString(),
        )
        assertTrue(Files.isRegularFile(out.resolve("patternmacros.cjo")))
        assertTrue(Files.isRegularFile(out.resolve("lib-macro_patternmacros.dll")))
        val hostOut = Files.createDirectories(root.resolve("host"))
        official(
            sdk,
            hostOut,
            "-p",
            LspTestData.path("realSemantics/patternArtifacts/macro-host").toString(),
            "--import-path",
            out.toString(),
            "--output-type=staticlib",
            "--output-dir",
            hostOut.toString(),
            "-o",
            "libhost.a",
        )
        official(
            sdk,
            root,
            "-p",
            LspTestData.path("realSemantics/patternArtifacts/macro-consumer").toString(),
            "--import-path",
            hostOut.toString(),
            "--output-type=staticlib",
            "--output-dir",
            root.toString(),
            "-o",
            "libconsumer.a",
        )
        macroOptions = nativeMacroOptions(sdk, out)
        LspWorkspaceFixtureBuilder()
            // 宏 CJO 的 std.ast 类型依赖必须与编译宏 DLL 的 SDK 一致，不能使用仅含 std.core 的夹具。
            .withStdlibRoot(CangjieSdkFixture.requireStdlibRoot(sdk))
            .addModule(name = "provider", rootRelativePath = "provider", packageSearchPaths = listOf(out.toString()))
            .addModule(name = "consumer", rootRelativePath = "consumer", requiredModuleNames = listOf("provider"))
            .fileFromTestData("provider/src/Host.cj", "realSemantics/patternArtifacts/macro-host/Host.cj")
            .file(
                "provider/src/Ordinary.cj",
                (
                    "package sample.patternmacro\npublic func ordinarySibling(): Int64 { return " +
                        "ordinaryHelper() }\npublic func ordinaryHelper(): Int64 { return 1 }"
                ),
            ).fileFromTestData("consumer/src/Consumer.cj", "realSemantics/patternArtifacts/macro-consumer/Consumer.cj")
            .build()
            .use { fixture ->
                repeat(2) { iteration ->
                    val publicationGate = if (iteration == 0) NativePublicationGate() else null
                    createSession(fixture.initializeParams()).use { session ->
                        try {
                            publicationGate?.let(::installNativePublicationGate)
                            if (iteration == 1) assertRawOrdinaryEnumCacheChangesAfterRealPublication(fixture)
                            listOf("provider/src/Host.cj", "provider/src/Ordinary.cj", "consumer/src/Consumer.cj").forEach { path ->
                                session.openDocument(fixture.uri(path), fixture.text(path))
                            }
                            val expectedDocuments =
                                listOf("provider/src/Host.cj", "provider/src/Ordinary.cj", "consumer/src/Consumer.cj")
                                    .associateWith { 1 to fixture.text(it) }
                            awaitServerDocuments(session, fixture, expectedDocuments)
                            // 从真实通知完成后的当前模块构造；awaitIdle 不能代替 PUBLISHED。
                            val structure = AnalysisApiLspProjectStructureState.getInstance(environment.project)
                            val module = structure.allSourceLikeModules.filterIsInstance<CaSourceModule>().single { it.name == "provider" }
                            val ll =
                                ReadAction.compute<LLCfirResolvableModuleSession, RuntimeException> {
                                    module.getResolutionFacade(environment.project).sessionProvider.getResolvableSession(module)
                                }
                            val expansion = MacroSemanticExpansionService.getInstance(environment.project)
                            assertCurrentNativeOwner(fixture, "provider/src/Host.cj", module, ll)
                            expansion.request(ll)
                            if (publicationGate != null) {
                                assertTrue(publicationGate.published.await(30, TimeUnit.SECONDS), "native 构造必须抵达真实写发布后的确定性窗口")
                                assertSame(ll, publicationGate.session, "发布窗口必须属于当前实际 provider session")
                                val snapshot = requireNotNull(ll.macroSemanticSnapshot) { "gate 只能暂停已经真实发布的 snapshot" }
                                val storeVersion = ll.macroSemanticSnapshotModificationTracker.modificationCount
                                val gatedMetrics = expansion.metrics(module)
                                assertEquals(1L, gatedMetrics.constructionsStarted)
                                assertEquals(0L, gatedMetrics.published, "写发布已经完成，但模块终态尚未登记")
                                repeat(8) {
                                    expansion.request(ll)
                                    assertSame(snapshot, ll.macroSemanticSnapshot, "同 revision 在途重复 request 不得撤销已发布 snapshot")
                                    assertEquals(
                                        storeVersion,
                                        ll.macroSemanticSnapshotModificationTracker.modificationCount,
                                        "重复 request 不得推进实际 snapshot store 版本",
                                    )
                                    assertEquals(1L, expansion.metrics(module).constructionsStarted)
                                    assertEquals(0L, expansion.metrics(module).published)
                                }
                                publicationGate.release.countDown()
                            }
                            expansion.awaitIdle(module)
                            assertPublishedNativeSnapshot(fixture, "provider/src/Host.cj", module, ll, expansion)
                            assertOrdinaryProtectedEnumAfterPublication(session, fixture, module, ll)
                            assertProviderExportsReachConsumer(fixture, "provider/src/Host.cj", "consumer/src/Consumer.cj", module)
                            assertFreshNativeDiagnostics(session, fixture, expectedDocuments)
                            assertNotNull(ll.macroSemanticSnapshot, "native 宏必须发布当前 snapshot")
                            assertNoErrors(session, fixture, "provider/src/Host.cj")
                            assertNoErrors(session, fixture, "consumer/src/Consumer.cj")
                            // 完整模块快照同时保留普通兄弟文件；发布索引不读取 lazy 占位的 source，
                            // 后续真实诊断必须仍能进入该文件函数体，导航保持原始文件身份。
                            val ordinaryPath = "provider/src/Ordinary.cj"
                            assertNoErrors(session, fixture, ordinaryPath)
                            val ordinaryLocation = location(fixture, ordinaryPath, "return ordinaryHelper()", "ordinaryHelper")
                            val ordinaryDefinition =
                                session.definition(
                                    DefinitionParams(TextDocumentIdentifier(ordinaryLocation.uri), ordinaryLocation.range.start),
                                )
                            val ordinaryLocations =
                                if (ordinaryDefinition.isLeft) {
                                    ordinaryDefinition.left
                                } else {
                                    ordinaryDefinition.right.map { Location(it.targetUri, it.targetRange) }
                                }
                            val expectedOrdinaryDefinition =
                                location(
                                    fixture,
                                    ordinaryPath,
                                    "public func ordinaryHelper(): Int64 { return 1 }",
                                    "public func ordinaryHelper(): Int64 { return 1 }",
                                )
                            assertEquals(listOf(expectedOrdinaryDefinition), ordinaryLocations, "普通文件正文的引用仍能通过真实 LSP 定义入口恢复")
                            val producer =
                                location(
                                    fixture,
                                    "provider/src/Host.cj",
                                    "@EmitGlobals\npublic func carrier(): Unit {}",
                                    "@EmitGlobals\npublic func carrier(): Unit {}",
                                )
                            val uses = macroUses(fixture)
                            val host = currentFile(fixture, "provider/src/Host.cj")
                            val producingPsi =
                                ReadAction.compute<CjMacroExpression, RuntimeException> {
                                    host.collectDescendantsOfType<CjMacroExpression>().single { it.text.startsWith("@EmitGlobals") }
                                }
                            readAnalyze(host) {
                                val choice =
                                    getTopLevelClassLikeSymbols(
                                        FqName("sample.patternmacro"),
                                        Name.identifier("VisibilityChoice"),
                                    ).single()
                                val choicePsi = assertInstanceOf(org.cangnova.cangjie.psi.CjEnum::class.java, choice.psi)
                                val rawSymbol = choicePsi.resolveToCfirSymbol(module.getResolutionFacade(environment.project))
                                assertSame(
                                    rawSymbol,
                                    choicePsi.resolveToCfirSymbol(module.getResolutionFacade(environment.project)),
                                    "identity 宏保留的规范 enum PSI 必须能以 RAW 阶段重复恢复同一声明身份",
                                )
                                val leaves =
                                    uses.keys.map { name ->
                                        val leaf =
                                            assertInstanceOf(
                                                CaPatternBindingSymbol::class.java,
                                                getTopLevelCallableSymbols(FqName("sample.patternmacro"), Name.identifier(name)).single(),
                                            )
                                        assertSame(module, leaf.containingModule)
                                        assertEquals(FqName("sample.patternmacro"), requireNotNull(leaf.callableId).packageName)
                                        assertNotNull(leaf.psi)
                                        assertNotSame(producingPsi, leaf.psi, "规范生成叶子不能变成共同 producing invocation")
                                        leaf
                                    }
                                assertEquals(3, leaves.toSet().size, "共同 producing invocation 不得合并叶子身份")
                                assertEquals(3, leaves.map { it.psi }.toSet().size, "每个 generated binder 必须拥有独立当前 PSI")
                            }
                            uses.values.forEach { assertProtocol(session, it, producer, producer) }
                            val expectedTypes =
                                mapOf(
                                    "generatedCount" to "Int64",
                                    "generatedLabel" to "String",
                                    "generatedFlag" to "Bool",
                                )
                            uses.forEach { (name, locations) ->
                                assertBindingHover(session, locations.last(), name, expectedTypes.getValue(name), uses.keys - name)
                            }
                        } finally {
                            publicationGate?.release?.countDown()
                            awaitStartedNativeConstructions()
                        }
                    }
                }
            }
    }

    /**
     * 在同一个真实 server 中更新宿主，旧 source/library 会话退役后重新展开 DLL。
     * 全部 declaration/use/alias/includeDeclaration oracle 保持不变，pointer 只在 fresh analyze 中恢复。
     */
    @Test
    fun `native macro targets restore after host version change`(
        @TempDir root: Path,
    ) {
        val sdk = CangjieSdkFixture.requireSdkHome("native macro current-generation LSP 协议")
        CangjieSdkFixture.requireMacroServer(sdk)
        val out = Files.createDirectories(root.resolve("macros"))
        official(
            sdk,
            out,
            "-p",
            LspTestData.path("realSemantics/patternArtifacts/macros").toString(),
            "--compile-macro",
            "--output-dir",
            out.toString(),
        )
        assertTrue(Files.isRegularFile(out.resolve("patternmacros.cjo")))
        assertTrue(Files.isRegularFile(out.resolve("lib-macro_patternmacros.dll")))
        macroOptions = nativeMacroOptions(sdk, out)
        LspWorkspaceFixtureBuilder()
            .withStdlibRoot(CangjieSdkFixture.requireStdlibRoot(sdk))
            .addModule(name = "provider", rootRelativePath = "provider", packageSearchPaths = listOf(out.toString()))
            .addModule(name = "consumer", rootRelativePath = "consumer", requiredModuleNames = listOf("provider"))
            .fileFromTestData("provider/src/Host.cj", "realSemantics/patternArtifacts/macro-host/Host.cj")
            .fileFromTestData("consumer/src/Consumer.cj", "realSemantics/patternArtifacts/macro-consumer/Consumer.cj")
            .build()
            .use { fixture ->
                createSession(fixture.initializeParams()).use { session ->
                    try {
                        val hostPath = "provider/src/Host.cj"
                        val consumerPath = "consumer/src/Consumer.cj"
                        listOf(hostPath, consumerPath).forEach { path ->
                            session.openDocument(fixture.uri(path), fixture.text(path))
                        }
                        val expectedDocuments = listOf(hostPath, consumerPath).associateWith { 1 to fixture.text(it) }
                        awaitServerDocuments(session, fixture, expectedDocuments)
                        val structure = AnalysisApiLspProjectStructureState.getInstance(environment.project)
                        val expansion = MacroSemanticExpansionService.getInstance(environment.project)
                        val oldModule = structure.allSourceLikeModules.filterIsInstance<CaSourceModule>().single { it.name == "provider" }
                        val oldSession =
                            ReadAction.compute<LLCfirResolvableModuleSession, RuntimeException> {
                                oldModule.getResolutionFacade(environment.project).sessionProvider.getResolvableSession(oldModule)
                            }
                        assertCurrentNativeOwner(fixture, hostPath, oldModule, oldSession)
                        expansion.request(oldSession)
                        expansion.awaitIdle(oldModule)
                        assertPublishedNativeSnapshot(fixture, hostPath, oldModule, oldSession, expansion)
                        assertProviderExportsReachConsumer(fixture, hostPath, consumerPath, oldModule)
                        assertFreshNativeDiagnostics(session, fixture, expectedDocuments)
                        val oldSnapshot = requireNotNull(oldSession.macroSemanticSnapshot)
                        val uses = macroUses(fixture)
                        val producer =
                            location(
                                fixture,
                                hostPath,
                                "@EmitGlobals\npublic func carrier(): Unit {}",
                                "@EmitGlobals\npublic func carrier(): Unit {}",
                            )
                        val pointers =
                            readAnalyze(currentFile(fixture, hostPath)) {
                                uses.keys.associateWith { name ->
                                    val symbol =
                                        assertInstanceOf(
                                            CaPatternBindingSymbol::class.java,
                                            getTopLevelCallableSymbols(FqName("sample.patternmacro"), Name.identifier(name)).single(),
                                        )
                                    assertSame(oldModule, symbol.containingModule)
                                    symbol.createPointer()
                                }
                            }
                        uses.values.forEach { assertProtocol(session, it, producer, producer) }
                        val updatedHost = fixture.text(hostPath).replace("hostAnchor: Int64 = 40", "hostAnchor: Int64 = 41")
                        assertNotEquals(fixture.text(hostPath), updatedHost)
                        assertEquals(fixture.text(hostPath).length, updatedHost.length)
                        session.changeDocument(fixture.uri(hostPath), updatedHost, 2)
                        // 等待真实服务端已消费版本通知，不过滤任何 error/severe 诊断。
                        session.awaitPublishedDiagnostics(fixture.uri(hostPath)) { it.version == 2 }
                        assertServerDocuments(
                            fixture,
                            mapOf(hostPath to (2 to updatedHost), consumerPath to (1 to fixture.text(consumerPath))),
                        )
                        val freshModule = structure.allSourceLikeModules.filterIsInstance<CaSourceModule>().single { it.name == "provider" }
                        assertSame(oldModule, freshModule, "源码编辑保持实际模块身份，变化由独立会话代次表达")
                        assertFalse(oldSession.isValid, "旧 session 必须退役，不能复用旧宏树")
                        val freshSession =
                            ReadAction.compute<LLCfirResolvableModuleSession, RuntimeException> {
                                freshModule.getResolutionFacade(environment.project).sessionProvider.getResolvableSession(freshModule)
                            }
                        assertNotSame(oldSession, freshSession)
                        assertCurrentNativeOwner(fixture, hostPath, freshModule, freshSession)
                        expansion.request(freshSession)
                        expansion.awaitIdle(freshModule)
                        assertPublishedNativeSnapshot(fixture, hostPath, freshModule, freshSession, expansion)
                        assertProviderExportsReachConsumer(fixture, hostPath, consumerPath, freshModule)
                        val freshSnapshot = requireNotNull(freshSession.macroSemanticSnapshot)
                        assertNotSame(oldSnapshot, freshSnapshot)
                        assertEquals(
                            updatedHost.replace("\r\n", "\n"),
                            ReadAction.compute<String, RuntimeException> { currentFile(fixture, hostPath).text },
                        )
                        readAnalyze(currentFile(fixture, hostPath)) {
                            for ((name, pointer) in pointers) {
                                val restored = assertInstanceOf(CaPatternBindingSymbol::class.java, restoreSymbol(pointer))
                                assertSame(freshModule, restored.containingModule)
                                assertEquals(
                                    restored,
                                    getTopLevelCallableSymbols(FqName("sample.patternmacro"), Name.identifier(name)).single(),
                                )
                            }
                        }
                        // 当前 pull 与回调旧 push 分开：只验 fresh generation 的实际诊断，不把 push 时序当语义结论。
                        listOf(hostPath, consumerPath).forEach { path ->
                            val report = session.documentDiagnostic(session.documentDiagnosticParams(fixture.uri(path)))
                            assertTrue(report.isRelatedFullDocumentDiagnosticReport)
                            assertEquals(
                                emptyList<Diagnostic>(),
                                report.relatedFullDocumentDiagnosticReport.items
                                    .filter { it.severity == DiagnosticSeverity.Error },
                            )
                        }
                        uses.values.forEach { assertProtocol(session, it, producer, producer) }
                    } finally {
                        awaitStartedNativeConstructions()
                    }
                }
            }
    }

    /**
     * didOpen/didChange 只发送通知；以真实 versioned push 确认服务端已消费指定版本。
     * predicate 只判断版本，失败诊断保持原记录；零 error 由后续真实 pull/原 push 断言验证。
     */
    private fun awaitServerDocuments(
        session: LspIntegrationTestSession,
        fixture: LspWorkspaceFixture,
        expected: Map<String, Pair<Int, String>>,
    ) {
        expected.forEach { (path, value) ->
            session.awaitPublishedDiagnostics(fixture.uri(path)) { it.version == value.first }
        }
        assertServerDocuments(fixture, expected)
    }

    /** 当前 document、source graph 和 PSI 登记必须表示同一个真实 generation。 */
    private fun assertServerDocuments(
        fixture: LspWorkspaceFixture,
        expected: Map<String, Pair<Int, String>>,
    ) = ReadAction.run<RuntimeException> {
        val structure = AnalysisApiLspProjectStructureState.getInstance(environment.project)
        expected.forEach { (path, value) ->
            val uri = fixture.uri(path)
            val opened = requireNotNull(structure.openDocumentSnapshot(uri))
            assertEquals(value.first, opened.document.version)
            assertEquals(value.second, opened.document.text)
            assertEquals(value.second.replace("\r\n", "\n"), opened.psiFile.text)
            assertSame(
                opened.psiFile,
                currentFile(fixture, path),
                "通知后的 PSI 必须是当前 source graph 登记对象",
            )
            val module =
                assertInstanceOf(
                    CaSourceModule::class.java,
                    requireNotNull(structure.useSiteModuleForOpenDocument(uri)),
                )
            assertSame(module, structure.getModuleForFile(opened.psiFile))
        }
    }

    /** 先让真实 base 获得 server 监听接线，再于 didOpen 前包装发布屏障，保持原诊断刷新合同。 */
    private fun installNativePublicationGate(gate: NativePublicationGate) {
        val project = environment.project
        val point = project.extensionArea.getExtensionPoint(MacroSemanticExpansionEnvironment.extensionPointName)
        val base = point.extensions.single()
        assertInstanceOf(LspMacroSemanticExpansionEnvironment::class.java, base, "必须委托真实已接线的 LSP 宏环境")
        val wrapper =
            object : MacroSemanticExpansionEnvironment by base {
                override fun barrier(): MacroExpansionBarrier =
                    object : MacroExpansionBarrier {
                        override fun <T> publish(block: () -> T): T? {
                            val result = base.barrier().publish(block)
                            if (result != null) {
                                nativeConstructions
                                    .lastOrNull { construction ->
                                        val sourceModule = construction.session.caModule as? CaSourceModule
                                        construction.session.project === project && construction.session.isValid &&
                                            sourceModule?.name == "provider" && construction.outcome == null &&
                                            construction.session.macroSemanticSnapshot != null
                                    }?.let { gate.pauseAfterPublished(it.session) }
                            }
                            return result
                        }
                    }
            }
        point.unregisterExtension(base)
        MacroSemanticExpansionEnvironment.registerExtension(project, wrapper)
        assertSame(wrapper, MacroSemanticExpansionEnvironment.getInstance(project))
    }

    /** fixture 名称只用于选择模块；owner 来自文档、PSI 和真实 requested session 的实际绑定。 */
    private fun assertCurrentNativeOwner(
        fixture: LspWorkspaceFixture,
        hostPath: String,
        module: CaSourceModule,
        nativeSession: LLCfirResolvableModuleSession,
    ) = ReadAction.run<RuntimeException> {
        val structure = AnalysisApiLspProjectStructureState.getInstance(environment.project)
        assertSame(module, structure.useSiteModuleForOpenDocument(fixture.uri(hostPath)))
        assertSame(module, structure.getModuleForFile(currentFile(fixture, hostPath)))
        assertSame(module, nativeSession.caModule)
        assertTrue(nativeSession.isValid, "当前 native 构造不能使用已退役 session")
        assertNoNativeConstructionFailures()
    }

    /** idle 只证明在途任务结束；PUBLISHED 必须同时来自实际 session 回调、metrics 和当前 source snapshot。 */
    private fun assertPublishedNativeSnapshot(
        fixture: LspWorkspaceFixture,
        hostPath: String,
        module: CaSourceModule,
        nativeSession: LLCfirResolvableModuleSession,
        expansion: MacroSemanticExpansionService,
    ) {
        assertCurrentNativeOwner(fixture, hostPath, module, nativeSession)
        assertEquals(
            MacroExpansionOutcome.PUBLISHED,
            nativeTerminalEvents.lastOrNull { it.first === nativeSession }?.second,
            "requested session 没有真实 PUBLISHED 回调",
        )
        val metrics = expansion.metrics(module)
        assertEquals(MacroExpansionOutcome.PUBLISHED, metrics.lastOutcome, "当前 native 构造未成功：$metrics")
        assertTrue(metrics.published > 0)
        val snapshot =
            requireNotNull(nativeSession.macroSemanticSnapshot) {
                "当前 native session 未发布真实 snapshot：$metrics"
            }
        assertNotNull(
            snapshot.fileForSource(currentFile(fixture, hostPath)),
            "snapshot 必须包含当前 Host PSI generation",
        )
    }

    /** 同一 LL session 的 raw 正/负缓存跨真实 native 发布后必须切到 semantic 文件，不能认领另一棵树。 */
    private fun assertRawOrdinaryEnumCacheChangesAfterRealPublication(fixture: LspWorkspaceFixture) {
        val project = environment.project
        val structure = AnalysisApiLspProjectStructureState.getInstance(project)
        lateinit var providerModule: CaSourceModule
        lateinit var nativeSession: LLCfirResolvableModuleSession
        lateinit var rawConstructor: org.cangnova.cangjie.cfir.symbols.CfirEnumConstructorSymbol
        lateinit var firstEnumTag: org.cangnova.cangjie.cfir.symbols.ConeClassLikeLookupTagImpl
        lateinit var secondEnumTag: org.cangnova.cangjie.cfir.symbols.ConeClassLikeLookupTagImpl
        lateinit var originalHost: CjFile
        val packageName = FqName("sample.patternmacro")
        val constructorName = Name.identifier("Unsigned")
        val generatedName = Name.identifier("generatedCount")
        // session configurator 可以自动提交真实构造；同一个平台读动作阻止它在 raw 查询前写发布。
        ReadAction.run<RuntimeException> {
            providerModule = structure.allSourceLikeModules.filterIsInstance<CaSourceModule>().single { it.name == "provider" }
            originalHost = providerModule.psiRoots.filterIsInstance<CjFile>().single { it.name == "Host.cj" }
            nativeSession = providerModule.getResolutionFacade(project).sessionProvider.getResolvableSession(providerModule)
            assertNull(nativeSession.macroSemanticSnapshot, "创建与 raw 查询共用读锁，真实 native 发布不能提前进入写屏障")
            val enumSymbol =
                requireNotNull(
                    nativeSession.symbolProvider.getClassLikeSymbolByClassId(
                        org.cangnova.cangjie.name
                            .ClassId(packageName, Name.identifier("ColumnFlag")),
                    ),
                )
            rawConstructor =
                assertInstanceOf(
                    org.cangnova.cangjie.cfir.symbols.CfirEnumConstructorSymbol::class.java,
                    nativeSession.symbolProvider.getTopLevelCallableSymbols(packageName, constructorName).single(),
                )
            val rawEnum = assertInstanceOf(org.cangnova.cangjie.cfir.declarations.CfirEnum::class.java, enumSymbol.cfir)
            firstEnumTag =
                org.cangnova.cangjie.cfir.symbols
                    .ConeClassLikeLookupTagImpl(enumSymbol.classId)
            secondEnumTag =
                org.cangnova.cangjie.cfir.symbols
                    .ConeClassLikeLookupTagImpl(enumSymbol.classId)
            assertNotSame(firstEnumTag, secondEnumTag)
            assertEquals(firstEnumTag, secondEnumTag, "相同 ClassId 的不同动态 tag 都必须参加失效")
            assertSame(enumSymbol, firstEnumTag.toSymbol(nativeSession))
            // 与 raw copier 相同的直接绑定入口也必须被登记。
            secondEnumTag.boundSymbol =
                org.cangnova.cangjie.utils
                    .WeakPair(nativeSession, enumSymbol)
            assertSame(
                rawConstructor,
                rawEnum.declarations
                    .filterIsInstance<org.cangnova.cangjie.cfir.declarations.CfirEnumConstructor>()
                    .single()
                    .symbol,
            )
            assertSame(rawConstructor, nativeSession.symbolProvider.getTopLevelCallableSymbols(packageName, constructorName).single())
            assertTrue(
                nativeSession.symbolProvider.getTopLevelCallableSymbols(packageName, generatedName).isEmpty(),
                "raw 负缓存必须在真实 EmitGlobals 发布前建立",
            )
            assertNull(nativeSession.macroSemanticSnapshot)
        }
        val expansion = MacroSemanticExpansionService.getInstance(project)
        expansion.request(nativeSession)
        expansion.awaitIdle(providerModule)
        assertPublishedNativeSnapshot(fixture, "provider/src/Host.cj", providerModule, nativeSession, expansion)
        ReadAction.run<RuntimeException> {
            assertTrue(nativeSession.isValid)
            assertSame(
                nativeSession,
                providerModule.getResolutionFacade(project).sessionProvider.getResolvableSession(providerModule),
                "本回归不能靠换 session 丢弃 raw 缓存",
            )
            val snapshot = requireNotNull(nativeSession.macroSemanticSnapshot)
            val semantic = requireNotNull(snapshot.fileForSource(originalHost))
            val semanticEnum =
                semantic.declarations
                    .filterIsInstance<org.cangnova.cangjie.cfir.declarations.CfirEnum>()
                    .single { it.name.asString() == "ColumnFlag" }
            val semanticConstructor =
                semanticEnum.declarations
                    .filterIsInstance<org.cangnova.cangjie.cfir.declarations.CfirEnumConstructor>()
                    .single()
                    .symbol
            assertSame(semanticEnum.symbol, firstEnumTag.toSymbol(nativeSession), "真实发布撤销旧 raw 正绑定")
            assertSame(semanticEnum.symbol, secondEnumTag.toSymbol(nativeSession), "相等 tag 的直接复制绑定同样失效")
            assertNotNull(
                snapshot.containerFile(requireNotNull(firstEnumTag.toSymbol(nativeSession)).cfir),
                "重查后的 symbol 必须属于当前 snapshot，不能给旧 raw symbol 补授容器",
            )
            val published = nativeSession.symbolProvider.getTopLevelCallableSymbols(packageName, constructorName).single()
            assertSame(semanticConstructor, published, "相同 CallableId 的查询必须返回当前 semantic enum 的实际构造项")
            assertNotSame(rawConstructor, published, "发布后不能复用 raw 另一棵树的构造项")
            assertSame(published, nativeSession.symbolProvider.getTopLevelCallableSymbols(packageName, constructorName).single())
            assertTrue(
                nativeSession.symbolProvider.getTopLevelCallableSymbols(packageName, generatedName).isNotEmpty(),
                "先前 generatedCount 负缓存不能遮蔽真实 native 生成叶",
            )
            readAnalyze(originalHost) {
                val diagnostics =
                    originalHost.collectDiagnostics(
                        org.cangnova.cangjie.analysis.api.components.CaDiagnosticCheckerFilter.EXTENDED_AND_COMMON_CHECKERS,
                    )
                assertTrue(
                    diagnostics.none { it.factoryName.startsWith("UNRESOLVED") },
                    "原始源码入口的完整诊断必须读取当前 PUBLISHED 语义树：${diagnostics.map { it.factoryName }}",
                )
            }
        }
    }

    /** 普通未注解 enum 在真实 PUBLISHED 文件中仍由原位置导航，不能回到另一棵 raw file 查询构造项。 */
    private fun assertOrdinaryProtectedEnumAfterPublication(
        session: LspIntegrationTestSession,
        fixture: LspWorkspaceFixture,
        module: CaSourceModule,
        nativeSession: LLCfirResolvableModuleSession,
    ) {
        val host = currentFile(fixture, "provider/src/Host.cj")
        assertNotNull(requireNotNull(nativeSession.macroSemanticSnapshot).fileForSource(host))
        readAnalyze(host) {
            val ordinary =
                assertInstanceOf(
                    org.cangnova.cangjie.psi.CjEnum::class.java,
                    getTopLevelClassLikeSymbols(FqName("sample.patternmacro"), Name.identifier("ColumnFlag")).single().psi,
                )
            assertTrue(ordinary.text.startsWith("protected enum ColumnFlag"), "本例 enum 不经 Keep 替换，仍必须属于实际 semantic file")
            val raw = ordinary.resolveToCfirSymbol(module.getResolutionFacade(environment.project))
            assertSame(raw, ordinary.resolveToCfirSymbol(module.getResolutionFacade(environment.project)))
            val bare = host.collectDescendantsOfType<CjSimpleNameExpression>().filter { it.referencedName == "Unsigned" }
            assertEquals(2, bare.size)
            bare.forEach { reference ->
                val symbol =
                    assertInstanceOf(
                        org.cangnova.cangjie.analysis.api.symbols.CaEnumConstructorSymbol::class.java,
                        reference.resolveToSymbols().single(),
                    )
                assertEquals("Unsigned", (symbol.psi as org.cangnova.cangjie.psi.CjEnumConstructor).name)
            }
        }
        val declaration = location(fixture, "provider/src/Host.cj", "protected enum ColumnFlag {\n    | Unsigned\n}", "Unsigned")
        val uses =
            listOf(
                location(fixture, "provider/src/Host.cj", "case Unsigned => true", "Unsigned"),
                location(fixture, "provider/src/Host.cj", "definition.hasFlag(Unsigned)", "Unsigned"),
            )
        assertProtocol(session, uses, declaration, declaration)
        val diagnostics = session.documentDiagnostic(session.documentDiagnosticParams(fixture.uri("provider/src/Host.cj")))
        assertTrue(diagnostics.isRelatedFullDocumentDiagnosticReport)
        assertTrue(
            diagnostics.relatedFullDocumentDiagnosticReport.items.none { it.code?.left?.startsWith("UNRESOLVED") == true },
            "真实 PUBLISHED 后 ordinary protected enum 不能出现裸构造项误报",
        )
    }

    /** 先证明真实 provider 导出了逐叶符号，再证明 consumer 当前依赖视图能恢复同一身份。 */
    private fun assertProviderExportsReachConsumer(
        fixture: LspWorkspaceFixture,
        hostPath: String,
        consumerPath: String,
        providerModule: CaSourceModule,
    ) = ReadAction.run<RuntimeException> {
        val structure = AnalysisApiLspProjectStructureState.getInstance(environment.project)
        val consumerModule =
            assertInstanceOf(
                CaSourceModule::class.java,
                requireNotNull(structure.useSiteModuleForOpenDocument(fixture.uri(consumerPath))),
            )
        assertTrue(consumerModule.directRegularDependencies.any { it === providerModule })
        val pointers =
            readAnalyze(currentFile(fixture, hostPath)) {
                macroUses(fixture).keys.associateWith { name ->
                    val symbol =
                        assertInstanceOf(
                            CaPatternBindingSymbol::class.java,
                            getTopLevelCallableSymbols(FqName("sample.patternmacro"), Name.identifier(name)).single(),
                        )
                    assertSame(providerModule, symbol.containingModule)
                    assertNotNull(symbol.psi)
                    symbol.createPointer()
                }
            }
        readAnalyze(currentFile(fixture, consumerPath)) {
            assertSame(consumerModule, useSiteModule)
            pointers.forEach { (name, pointer) ->
                val restored = assertInstanceOf(CaPatternBindingSymbol::class.java, restoreSymbol(pointer))
                val imported =
                    assertInstanceOf(
                        CaPatternBindingSymbol::class.java,
                        getTopLevelCallableSymbols(FqName("sample.patternmacro"), Name.identifier(name)).single(),
                    )
                assertSame(providerModule, imported.containingModule)
                assertEquals(restored, imported, "consumer 依赖 session 必须读取实际 provider 的当前生成叶子")
            }
        }
    }

    /** 成功 snapshot 后直接查询当前完整诊断；不通过挑选无 Error 的 push 等待成功。 */
    private fun assertFreshNativeDiagnostics(
        session: LspIntegrationTestSession,
        fixture: LspWorkspaceFixture,
        expected: Map<String, Pair<Int, String>>,
    ) {
        expected.keys.forEach { path ->
            val report = session.documentDiagnostic(session.documentDiagnosticParams(fixture.uri(path)))
            assertTrue(report.isRelatedFullDocumentDiagnosticReport)
            assertEquals(
                emptyList<Diagnostic>(),
                report.relatedFullDocumentDiagnosticReport.items
                    .filter { it.severity == DiagnosticSeverity.Error },
            )
            // 后台刷新可被本次 pull 抢占；等待同版本完整 push 与真实当前 pull 一致，
            // 不能把宏发表前的旧 push 当成发表后的结果，也不能只挑无 Error 的通知。
            session.awaitPublishedDiagnostics(fixture.uri(path)) { published ->
                published.version == expected.getValue(path).first &&
                    published.diagnostics == report.relatedFullDocumentDiagnosticReport.items
            }
        }
        assertServerDocuments(fixture, expected)
        assertNoNativeConstructionFailures()
    }

    private fun assertNoNativeConstructionFailures() {
        assertTrue(
            nativeTerminalEvents.none { it.second == MacroExpansionOutcome.FAILED },
            "真实 native FAILED 不能被后续发布/退役覆盖：$nativeTerminalEvents",
        )
    }

    /** 排队任务可能在 started 之前取消；所有真实终态事件都保留，不能只保存最近成功结果。 */
    private fun recordNativeOutcome(
        session: LLCfirResolvableModuleSession,
        outcome: MacroExpansionOutcome,
    ) {
        nativeTerminalEvents.add(session to outcome)
        nativeConstructions.lastOrNull { it.session === session && it.outcome == null }?.outcome = outcome
    }

    /** 在 use 关闭连接之前等待本工程已观测 started 的实际构造，不吞取消/中断或把超时算作完成。 */
    private fun awaitStartedNativeConstructions() {
        val expansion = MacroSemanticExpansionService.getInstance(environment.project)
        var index = 0
        while (index < nativeConstructions.size) {
            val construction = nativeConstructions[index++]
            if (construction.session.project === environment.project) {
                expansion.awaitIdle(assertInstanceOf(CaSourceModule::class.java, construction.session.caModule))
            }
        }
    }

    /** 独立 fixture 范围 oracle；所有用法作为查询入口，true/false 差集恰为一个声明导航位置。 */
    private fun assertProtocol(
        session: LspIntegrationTestSession,
        uses: List<Location>,
        declaration: Location,
        definition: Location,
    ) {
        assertTrue(uses.isNotEmpty())
        for (query in uses) {
            for (includeDeclaration in listOf(false, true)) {
                val expected = if (includeDeclaration) uses + declaration else uses
                val actual =
                    session.references(
                        ReferenceParams(TextDocumentIdentifier(query.uri), query.range.start, ReferenceContext(includeDeclaration)),
                    )
                assertEquals(expected.size, actual.size, "query=$query includeDeclaration=$includeDeclaration")
                assertEquals(expected.toSet(), actual.toSet(), "精确范围、全部别名、sibling/wildcard 隔离")
            }
            val actual = session.definition(DefinitionParams(TextDocumentIdentifier(query.uri), query.range.start))
            val locations = if (actual.isLeft) actual.left else actual.right.map { Location(it.targetUri, it.targetRange) }
            assertEquals(listOf(definition), locations, "definition 与 reference 声明位置来自同一 canonical leaf")
        }
    }

    /** 从跨模块真实使用处查询宏生成叶子的文档，兄弟叶子不能混进同一结果。 */
    private fun assertBindingHover(
        session: LspIntegrationTestSession,
        use: Location,
        name: String,
        type: String,
        siblings: Set<String>,
    ) {
        val hover = session.hover(HoverParams(TextDocumentIdentifier(use.uri), use.range.start))
        val markdown = requireNotNull(hover.contents?.right?.value) { "No documentation for $name at $use" }
        assertTrue(name in markdown && type in markdown && siblings.none(markdown::contains), markdown)
    }

    private fun binaryUses(f: LspWorkspaceFixture): Map<String, List<Location>> =
        linkedMapOf(
            "libraryCount" to
                listOf(
                    location(f, "src/Consumer.cj", "libraryCount as firstCount", "libraryCount"),
                    location(f, "src/Consumer.cj", "libraryCount as secondCount", "libraryCount"),
                    location(f, "src/Consumer.cj", "return firstCount +", "firstCount"),
                    location(f, "src/Consumer.cj", "+ secondCount", "secondCount"),
                ),
            "libraryLabel" to
                listOf(
                    location(f, "src/Consumer.cj", "import sample.binarypatterns.libraryLabel", "libraryLabel"),
                    location(f, "src/Consumer.cj", "println(libraryLabel)", "libraryLabel"),
                ),
            "libraryFlag" to
                listOf(
                    location(f, "src/Consumer.cj", "import sample.binarypatterns.libraryFlag", "libraryFlag"),
                    location(f, "src/Consumer.cj", "if (libraryFlag)", "libraryFlag"),
                ),
        )

    private fun macroUses(f: LspWorkspaceFixture): Map<String, List<Location>> =
        linkedMapOf(
            "generatedCount" to
                listOf(
                    location(f, "provider/src/Host.cj", "return generatedCount", "generatedCount"),
                    location(f, "consumer/src/Consumer.cj", "generatedCount as firstCount", "generatedCount"),
                    location(f, "consumer/src/Consumer.cj", "generatedCount as secondCount", "generatedCount"),
                    location(f, "consumer/src/Consumer.cj", "return firstCount +", "firstCount"),
                    location(f, "consumer/src/Consumer.cj", "+ secondCount", "secondCount"),
                ),
            "generatedLabel" to
                listOf(
                    location(f, "provider/src/Host.cj", "return generatedLabel", "generatedLabel"),
                    location(f, "consumer/src/Consumer.cj", "import sample.patternmacro.generatedLabel", "generatedLabel"),
                    location(f, "consumer/src/Consumer.cj", "println(generatedLabel)", "generatedLabel"),
                ),
            "generatedFlag" to
                listOf(
                    location(f, "provider/src/Host.cj", "return generatedFlag", "generatedFlag"),
                    location(f, "consumer/src/Consumer.cj", "import sample.patternmacro.generatedFlag", "generatedFlag"),
                    location(f, "consumer/src/Consumer.cj", "if (generatedFlag)", "generatedFlag"),
                ),
        )

    /** 原生协议的 PSI/API 短读；通知、协议 future 和 awaitIdle 全部留在读动作之外。 */
    private inline fun <R> readAnalyze(
        file: CjFile,
        crossinline action: CaSession.() -> R,
    ): R = ReadAction.compute<R, RuntimeException> { analyze(file) { action() } }

    private fun currentFile(
        fixture: LspWorkspaceFixture,
        path: String,
    ): CjFile =
        ReadAction.compute<CjFile, RuntimeException> {
            val structure = AnalysisApiLspProjectStructureState.getInstance(environment.project)
            structure.allSourceFiles.filterIsInstance<CjFile>().single { structure.documentUriOf(it) == fixture.uri(path) }
        }

    private fun assertNoErrors(
        session: LspIntegrationTestSession,
        fixture: LspWorkspaceFixture,
        path: String,
    ) {
        val errors = session.awaitPublishedDiagnostics(fixture.uri(path)).diagnostics.filter { it.severity == DiagnosticSeverity.Error }
        assertEquals(emptyList<Diagnostic>(), errors, "真实 fixture 的 error/severe 不能忽略")
    }

    /** 只按独立源码片段生成协议期望，绝不由产品 target key 计算期望。 */
    private fun location(
        f: LspWorkspaceFixture,
        path: String,
        anchor: String,
        token: String,
    ): Location {
        // LSP/Analysis 使用规范化文本；独立范围 oracle 同样按 LF 定位，不能因 fixture 的 CRLF 失配。
        val text = f.text(path).replace("\r\n", "\n")
        val start = text.indexOf(anchor)
        check(start >= 0 && text.indexOf(anchor, start + 1) < 0)
        val tokenStart = anchor.indexOf(token)
        check(tokenStart >= 0)
        val doc = LspTextDocument(f.uri(path), "cangjie", 1, text)
        return Location(f.uri(path), Range(doc.positionAt(start + tokenStart), doc.positionAt(start + tokenStart + token.length)))
    }

    @OptIn(CompilerConfiguration.Internals::class)
    private fun nativeMacroOptions(
        sdk: Path,
        out: Path,
    ): LspMacroExpansionOptions {
        val processEnvironment = nativeEnvironment(sdk)
        val handle =
            SdkHandle(
                id = "test:${sdk.toAbsolutePath()}",
                homePath = sdk.toString(),
                environment = processEnvironment,
                macroServerPath = CangjieSdkFixture.requireMacroServer(sdk).toString(),
            )
        return LspMacroExpansionOptions(
            engine = FrontendMacroSemanticExpansionEngine(),
            constructionStartedListener = { nativeConstructions.add(NativeConstruction(it)) },
            publishListener = { session, _ -> recordNativeOutcome(session, MacroExpansionOutcome.PUBLISHED) },
            abandonedListener = { session, outcome -> recordNativeOutcome(session, outcome) },
            sdkProvider = { handle },
            fragmentParserInstaller = { module, configuration -> configuration.installDefaultMacroFragmentParserFactory(module.project) },
            externalMacroPackagesProvider = { setOf(FqName("patternmacros")) },
            compilerConfigurationProvider = { module, roots, _ ->
                CompilerConfiguration().apply {
                    languageVersionSettings = module.languageVersionSettings
                    targetPlatform = module.targetPlatform
                    moduleName = module.name
                    useLightTree = false
                    macroConstructionMode = MacroConstructionService.Mode.STRICT
                    macroSdkHome = sdk.toString()
                    macroCompilerEnvironment = processEnvironment
                    macroConstructionReadAccess = MacroConstructionReadAccess.Direct
                    macroExpansionDemandAutoCompilationEnabled = false
                    macroCompilationCacheContext =
                        MacroCompilationCacheContext(
                            targetPlatform = module.targetPlatform,
                            runtimeLoaderEnvironmentFingerprint = "test:${sdk.toAbsolutePath()}",
                        )
                    roots.sourceRoots.forEach { addCangJieSourceRoot(it) }
                    roots.classpathRoots.forEach { addClasspathRoot(it) }
                    addClasspathRoot(out.toString())
                    macroArtifactPackages =
                        listOf(
                            MacroArtifactPackage(
                                packageFqName = FqName("patternmacros"),
                                kind = MacroArtifactPackage.Kind.MACRO,
                                cjoPath = out.resolve("patternmacros.cjo").toString(),
                                dynamicLibPath = out.resolve("lib-macro_patternmacros.dll").toString(),
                                origin = MacroArtifactPackage.Origin.EXTERNAL_PATH,
                            ),
                        )
                    macroExecutorFactory =
                        MacroExecutorFactory {
                            LspMacroServerMacroExecutor(
                                CangjieSdkFixture.requireMacroServer(sdk).toString(),
                                sdk.toString(),
                                processEnvironment,
                            )
                        }
                }
            },
        )
    }

    private fun nativeEnvironment(sdk: Path): Map<String, String> =
        CangjieSdkFixture.processEnvironment(sdk) +
            mapOf(
                "PATH" to listOf(sdk.resolve("bin"), sdk.resolve("runtime/lib/windows_x86_64_cjnative"), sdk.resolve("tools/bin"))
                    .joinToString(";") + ";" + System.getenv("PATH"),
            )

    /** bounded native 进程，退出码/输出即 oracle；没有 executor 替身或手写二进制 metadata。 */
    private fun official(
        sdk: Path,
        directory: Path,
        vararg arguments: String,
    ) {
        val command = listOf(CangjieSdkFixture.requireCompiler(sdk).toString()) + arguments
        val result =
            SdkProcessRunner.run(
                command = command,
                timeout = Duration.ofSeconds(45),
                workingDirectory = directory,
                environment = nativeEnvironment(sdk),
            )
        assertEquals(0, result.exitCode, "官方命令失败：$command\n${result.output}")
    }
}
