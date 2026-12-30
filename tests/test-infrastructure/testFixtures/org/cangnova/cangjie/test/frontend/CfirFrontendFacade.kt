package org.cangnova.cangjie.test.frontend

import org.cangnova.cangjie.cfir.DependencyListForCliModule
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.common.CfirPlatform
import org.cangnova.cangjie.cfir.common.CfirSourceModuleData
import org.cangnova.cangjie.cfir.deserialization.ModuleDataProvider
import org.cangnova.cangjie.cfir.entrypoint.checkers.registerExperimentalCheckers
import org.cangnova.cangjie.cfir.entrypoint.checkers.registerExtraCommonCheckers
import org.cangnova.cangjie.cfir.entrypoint.session.CfirDefaultSessionFactory
import org.cangnova.cangjie.cfir.entrypoint.session.createDefaultCfirSessionFactoryContext
import org.cangnova.cangjie.cfir.entrypoint.session.createCfirCjmpSettingsComponent
import org.cangnova.cangjie.cfir.session.CfirCjmpSettingsComponent
import org.cangnova.cangjie.cfir.builder.toParsingContext
import org.cangnova.cangjie.cfir.entrypoint.session.CfirSessionConfigurator
import org.cangnova.cangjie.cfir.extensions.CfirExtensionRegistrar
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.parsing.compilationParsingResultOrNull
import org.cangnova.cangjie.source.CjPsiSourceElement
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroConstructionResult
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroConstructionDiagnostic
import org.cangnova.cangjie.CjSourceFile
import org.cangnova.cangjie.config.CompilerConfiguration
import org.cangnova.cangjie.config.classpathRoots
import org.cangnova.cangjie.config.languageVersionSettings
import org.cangnova.cangjie.config.targetPlatform
import org.cangnova.cangjie.frontend.pipeline.initializeCfirFrontendMacroCompilationConfiguration
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.platform.CangJiePlatforms
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.parsing.cjmpParsingContext
import org.cangnova.cangjie.test.CfirParser
import org.cangnova.cangjie.test.directives.CfirDiagnosticsDirectives
import org.cangnova.cangjie.test.directives.MacroConstructionDirectives
import org.cangnova.cangjie.test.codeMetaInfo.model.ParsedCodeMetaInfo
import org.cangnova.cangjie.test.directives.model.singleValue
import org.cangnova.cangjie.test.model.DependencyDescription
import org.cangnova.cangjie.test.model.DependencyKind.Source
import org.cangnova.cangjie.test.model.FrontendFacade
import org.cangnova.cangjie.test.model.FrontendKinds
import org.cangnova.cangjie.test.model.TestFile
import org.cangnova.cangjie.test.model.TestModule
import org.cangnova.cangjie.test.services.ServiceRegistrationData
import org.cangnova.cangjie.test.services.TestServices
import org.cangnova.cangjie.test.services.frontendBasedFacadesMarkerRegistrationData
import org.cangnova.cangjie.test.services.compilerConfigurationProvider
import org.cangnova.cangjie.test.services.defaultsProvider
import org.cangnova.cangjie.test.services.getCjFilesForSourceFiles
import org.cangnova.cangjie.test.services.getCjSourceFilesForSourceFiles
import org.cangnova.cangjie.test.services.service
import org.cangnova.cangjie.test.services.sourceFileProvider
import org.cangnova.cangjie.test.services.globalMetadataInfoHandler
import org.cangnova.cangjie.utils.DFS
import java.io.File

/**
 * CFIR frontend facade for test infrastructure.
 *
 * Mirrors Kotlin FIR facade architecture while using Cangjie single-platform facilities.
 */
open class CfirFrontendFacade(
    testServices: TestServices,
) : FrontendFacade<CfirOutputArtifact>(testServices, FrontendKinds.CFIR) {

    /**
     * 保存 `additionalServices`，供CFIR 前端测试在测试执行期间读取或传递。
     */
    override val additionalServices: List<ServiceRegistrationData>
        get() = listOf(
            frontendBasedFacadesMarkerRegistrationData,
            service(::CfirModuleInfoProvider),
            service(::CfirDiagnosticCollectorService),
        )

    /**
     * 保存 `directiveContainers`，供CFIR 前端测试在测试执行期间读取或传递。
     */
    override val directiveContainers
        get() = listOf(CfirDiagnosticsDirectives)

    /**
     * 执行 `shouldTransform` 对应的CFIR 前端测试流程，维持测试框架的阶段契约。
     */
    override fun shouldTransform(module: TestModule): Boolean {
        return shouldRunCfirFrontendFacade(module, testServices)
    }

    /**
     * 执行 `analyze` 对应的CFIR 前端测试流程，维持测试框架的阶段契约。
     */
    override fun analyze(module: TestModule): CfirOutputArtifact? {
        val sortedModules = sortDependsOnTopologically(module)
        val (moduleDataMap, moduleDataProvider) = initializeModuleData(sortedModules)

        val configuration = testServices.compilerConfigurationProvider.getCompilerConfiguration(module)
        configuration.initializeCfirFrontendMacroCompilationConfiguration()
        val extensionRegistrars = emptyList<CfirExtensionRegistrar>()
        val sessionFactoryContext = createDefaultCfirSessionFactoryContext(configuration)
        val librarySession = createLibrarySession(
            module,
            Name.special("<${module.name}>"),
            moduleDataProvider,
            configuration,
            extensionRegistrars,
            sessionFactoryContext,
        )

        val firOutputPartForDependsOnModules = sortedModules.map {
            analyze(
                module = it,
                moduleData = moduleDataMap.getValue(it),
                librarySession = librarySession,
                extensionRegistrars = extensionRegistrars,
                sessionFactoryContext = sessionFactoryContext,
            ) ?: return null
        }

        return CfirOutputArtifactImpl(firOutputPartForDependsOnModules)
    }

    /**
     * 提供 `sortDependsOnTopologically` 对应的CFIR 前端测试流程，维持测试框架的阶段契约。
     */
    protected fun sortDependsOnTopologically(module: TestModule): List<TestModule> {
        val reachableModules = linkedSetOf<TestModule>()

        fun collect(current: TestModule) {
            if (!reachableModules.add(current)) return
            current.sourceDependencyModules().forEach(::collect)
        }

        collect(module)

        return DFS.topologicalOrder(reachableModules) { current ->
            current.sourceDependencyModules().filter { it in reachableModules }
        }.asReversed()
    }

    /**
     * 提供 `initializeModuleData` 对应的CFIR 前端测试流程，维持测试框架的阶段契约。
     */
    private fun initializeModuleData(
        modules: List<TestModule>,
    ): Pair<Map<TestModule, CfirModuleData>, ModuleDataProvider> {
        val mainModule = modules.last()
        val moduleName = Name.special("<${mainModule.name}>")
        val configuration = testServices.compilerConfigurationProvider.getCompilerConfiguration(mainModule)
        val libraryList = initializeLibraryList(mainModule, moduleName, configuration, testServices)

        val moduleInfoProvider = testServices.cfirModuleInfoProvider
        val moduleDataMap = mutableMapOf<TestModule, CfirModuleData>()

        for (module in modules) {
            val regularModules = libraryList.regularDependencies +
                moduleInfoProvider.getRegularDependentSourceModules(module) +
                moduleInfoProvider.getDependentFriendSourceModules(module)
            val dependsOnModules = libraryList.dependsOnDependencies +
                moduleInfoProvider.getDependentDependsOnSourceModules(module)

            val moduleData = CfirSourceModuleData(
                name = Name.special("<${module.name}>"),
                dependencies = regularModules,
                refinementDependencies = dependsOnModules,
                targetPlatform = configuration.targetPlatform ?: CangJiePlatforms.defaultCangJiePlatform,
                platform = CfirPlatform.DEFAULT,
                isCommon = false,
            )
            moduleInfoProvider.registerModuleData(module, moduleData)
            moduleDataMap[module] = moduleData
        }

        return moduleDataMap to libraryList.moduleDataProvider
    }

    /**
     * 提供 `createLibrarySession` 对应的CFIR 前端测试流程，维持测试框架的阶段契约。
     */
    private fun createLibrarySession(
        module: TestModule,
        moduleName: Name,
        moduleDataProvider: ModuleDataProvider,
        configuration: CompilerConfiguration,
        extensionRegistrars: List<CfirExtensionRegistrar>,
        sessionFactoryContext: CfirDefaultSessionFactory.Context,
    ): CfirSession {
        val languageVersionSettings = module.languageVersionSettings ?: configuration.languageVersionSettings
        configuration.initializeCfirFrontendMacroCompilationConfiguration()
        val factory = CfirDefaultSessionFactory()
        val sharedLibrarySession = factory.createSharedLibrarySession(
            mainModuleName = moduleName,
            extensionRegistrars = extensionRegistrars,
            languageVersionSettings = languageVersionSettings,
            context = sessionFactoryContext,
        )
        return factory.createLibrarySession(
            sharedLibrarySession = sharedLibrarySession,
            moduleDataProvider = moduleDataProvider,
            extensionRegistrars = extensionRegistrars,
            languageVersionSettings = languageVersionSettings,
            context = sessionFactoryContext,
        )
    }

    /**
     * 提供 `analyze` 对应的CFIR 前端测试流程，维持测试框架的阶段契约。
     */
    private fun analyze(
        module: TestModule,
        moduleData: CfirModuleData,
        librarySession: CfirSession,
        extensionRegistrars: List<CfirExtensionRegistrar>,
        sessionFactoryContext: CfirDefaultSessionFactory.Context,
    ): CfirOutputPartForDependsOnModule? {
        val project = testServices.compilerConfigurationProvider.getProject(module)
        val parser = module.directives[CfirDiagnosticsDirectives.CFIR_PARSER].lastOrNull() ?: CfirParser.LightTree

        val (cjFiles, lightTreeFiles) = when (parser) {
            CfirParser.LightTree -> {
                emptyMap<TestFile, CjFile>() to testServices.sourceFileProvider.getCjSourceFilesForSourceFiles(module.files)
            }

            CfirParser.Psi -> {
                val configuration = testServices.compilerConfigurationProvider.getCompilerConfiguration(module)
                val options = createCfirCjmpSettingsComponent(configuration).toParsingContext(
                    module.languageVersionSettings ?: configuration.languageVersionSettings,
                )
                testServices.sourceFileProvider.getCjFilesForSourceFiles(module.files, project).also { files ->
                    files.values.forEach { it.cjmpParsingContext = options }
                } to emptyMap()
            }
        }

        val sessionConfigurator: CfirSessionConfigurator.() -> Unit = {
            testServices.cfirLazyDeclarationResolverWithPhaseCheckingSessionComponentRegistrar
                ?.registerAdditionalComponent(this)

            if (CfirDiagnosticsDirectives.WITH_EXTRA_CHECKERS in module.directives) {
                registerExtraCommonCheckers()
            }
            if (CfirDiagnosticsDirectives.WITH_EXPERIMENTAL_CHECKERS in module.directives) {
                registerExperimentalCheckers()
            }
        }

        val moduleBasedSession = createModuleBasedSession(
            module = module,
            moduleData = moduleData,
            extensionRegistrars = extensionRegistrars,
            sessionConfigurator = sessionConfigurator,
            sessionFactoryContext = sessionFactoryContext,
        )

        val firAnalyzerFacade = CfirAnalyzerFacade(
            session = moduleBasedSession,
            configuration = testServices.compilerConfigurationProvider.getCompilerConfiguration(module),
            cjFiles = cjFiles.values,
            lightTreeFiles = lightTreeFiles.values,
            parser = parser,
        )
        if (MacroConstructionDirectives.EXPECT_MACRO_CONSTRUCTION_FAILURE in module.directives) {
            val result = firAnalyzerFacade.runConstruction()
            require(result is MacroConstructionResult.Failed && !firAnalyzerFacade.hasFrontendOutput) {
                "Expected a failed macro construction with no ordinary frontend output, got $result"
            }
            require(result.registry.parsingFailures.isEmpty()) { "Unexpected macro fragment parsing failure" }
            require(result.registry.diagnostics.isNotEmpty()) { "Expected macro construction diagnostics" }
            val usedFiles =
                when (parser) {
                    CfirParser.LightTree -> lightTreeFiles
                    CfirParser.Psi -> cjFiles
                }
            for (diagnostic in result.registry.diagnostics) {
                require(diagnostic.severity == MacroConstructionDiagnostic.Severity.ERROR) {
                    "Unexpected construction diagnostic severity: $diagnostic"
                }
                val surfaceId = checkNotNull(diagnostic.originSurfaceId) { "Diagnostic has no actual source surface: $diagnostic" }
                val originFile = checkNotNull(result.registry.originFileForSurface(surfaceId))
                val surface = checkNotNull(result.registry.originSurface(surfaceId))
                val range = checkNotNull(surface.sourceRange)
                val testFile = usedFiles.entries.single { originFile.matchesTestSourceFile(it.value) }.key
                testServices.globalMetadataInfoHandler.addMetadataInfosForFile(
                    testFile,
                    listOf(ParsedCodeMetaInfo(range.startOffset, range.endOffset, mutableListOf(), diagnostic.kind.name, null)),
                )
            }
            // null 是生产管线的真实失败输出；测试运行器仍逐文件比较全部诊断元信息。
            return null
        }
        val firFiles = firAnalyzerFacade.runResolution()

        val usedFilesMap = when (parser) {
            CfirParser.LightTree -> lightTreeFiles
            CfirParser.Psi -> cjFiles
        }

        val filesMap = usedFilesMap.keys.associateWith { testFile ->
            val sourceFile = usedFilesMap.getValue(testFile)
            val candidates = firFiles.filter { it.matchesTestSourceFile(sourceFile) }
            require(candidates.size == 1) {
                "Expected exactly one CFIR file for test file $testFile, got ${candidates.size}"
            }
            candidates.single()
        }

        return CfirOutputPartForDependsOnModule(
            module = module,
            session = moduleBasedSession,
            scopeSession = firAnalyzerFacade.scopeSession,
            firAnalyzerFacade = firAnalyzerFacade,
            firFilesByTestFile = filesMap,
        )
    }

    /**
     * 测试框架中的 `TestFile.relativePath` 只属于 fixture 标识，CFIR 文件必须回连到真实前端源对象。
     * LightTree 直接复用同一个 [CjSourceFile]；PSI 完整编译产品保存原树、目标树与冻结来源的精确身份。
     */
    private fun CfirFile.matchesTestSourceFile(testSourceFile: Any): Boolean = when (testSourceFile) {
        is CjSourceFile -> sourceFile === testSourceFile
        is CjFile -> {
            val target = (source as CjPsiSourceElement).psi as CjFile
            val product = checkNotNull(target.compilationParsingResultOrNull()) {
                "A PSI frontend output must retain its actual complete parsing product"
            }
            product.file === target && product.originFile === testSourceFile && sourceFile === product.sourceFile
        }
        else -> false
    }

    /**
     * 提供 `createModuleBasedSession` 对应的CFIR 前端测试流程，维持测试框架的阶段契约。
     */
    private fun createModuleBasedSession(
        module: TestModule,
        moduleData: CfirModuleData,
        extensionRegistrars: List<CfirExtensionRegistrar>,
        sessionConfigurator: CfirSessionConfigurator.() -> Unit,
        sessionFactoryContext: CfirDefaultSessionFactory.Context,
    ): CfirSession {
        val configuration = testServices.compilerConfigurationProvider.getCompilerConfiguration(module)
        module.languageVersionSettings?.let { configuration.languageVersionSettings = it }
        configuration.initializeCfirFrontendMacroCompilationConfiguration()
        val factory = CfirDefaultSessionFactory()
        return factory.createSourceSession(
            moduleData = moduleData,
            extensionRegistrars = extensionRegistrars,
            configuration = configuration,
            context = sessionFactoryContext,
            init = sessionConfigurator,
        ).also { session ->
            // CJMP 模式是 per-session 事实（计划 D14/G19）：多模块 fixture 中 common 模块与
            // specific 模块由各自的 `// CJMP_MODE` 指令决定，不能共用主模块派生的上下文值
            session.register(CfirCjmpSettingsComponent::class, createCfirCjmpSettingsComponent(configuration))
        }
    }

    companion object {
        fun initializeLibraryList(
            @Suppress("UNUSED_PARAMETER") mainModule: TestModule,
            mainModuleName: Name,
            configuration: CompilerConfiguration,
            @Suppress("UNUSED_PARAMETER") testServices: TestServices,
        ): DependencyListForCliModule {
            return DependencyListForCliModule.build {
                defaultDependenciesSet(mainModuleName) {
                    dependencies(configuration.classpathRoots.map { it.path })
                }
            }
        }

        fun shouldRunCfirFrontendFacade(
            @Suppress("UNUSED_PARAMETER") module: TestModule,
            testServices: TestServices,
        ): Boolean {
            return testServices.defaultsProvider.frontendKind == FrontendKinds.CFIR
        }
    }
}

/**
 * 提供 `sourceDependencyModules` 对应的CFIR 前端测试流程，维持测试框架的阶段契约。
 */
private fun TestModule.sourceDependencyModules(): List<TestModule> {
    return allDependencies
        .filter { it.kind == Source }
        .mapNotNull(DependencyDescription::dependencyModule)
}
