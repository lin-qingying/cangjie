package org.cangnova.cangjie.analysis.test.framework.projectStructure

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.StandardFileSystems
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileSystemItem
import com.intellij.psi.PsiManager
import org.cangnova.cangjie.LanguageVersionSettings
import org.cangnova.cangjie.LanguageVersionSettingsImpl
import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.projectStructure.CaCjmpCompilationMode
import org.cangnova.cangjie.analysis.api.projectStructure.CaLibraryFallbackDependenciesModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaLibraryModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaModule
import org.cangnova.cangjie.analysis.api.projectStructure.explicitModule
import org.cangnova.cangjie.analysis.decompiled.psi.BuiltinsVirtualFileProvider
import org.cangnova.cangjie.analysis.test.framework.AnalysisApiTestDirectives
import org.cangnova.cangjie.analysis.test.framework.analysisApiModuleKind
import org.cangnova.cangjie.analysis.test.framework.hasAnalysisApiFallbackDependencies
import org.cangnova.cangjie.analysis.test.framework.test.configurators.TestModuleKind
import org.cangnova.cangjie.analysis.test.framework.services.libraries.compiledLibraryProvider
import org.cangnova.cangjie.analysis.test.framework.services.libraries.testModuleDecompiler
import org.cangnova.cangjie.test.model.DependencyDescription
import org.cangnova.cangjie.test.model.TestModule
import org.cangnova.cangjie.test.model.TestModuleStructure
import org.cangnova.cangjie.test.directives.CfirDiagnosticsDirectives
import org.cangnova.cangjie.cfir.session.CfirCjmpMode
import org.cangnova.cangjie.config.classpathRoots
import org.cangnova.cangjie.test.services.CompilationStage
import org.cangnova.cangjie.test.services.compilerConfigurationProvider
import org.cangnova.cangjie.test.services.TestServices
import org.cangnova.cangjie.test.services.getCjFilesForSourceFiles
import org.cangnova.cangjie.test.services.sourceFileProvider
import org.cangnova.cangjie.test.services.getOrCreateTempDirectory
import org.cangnova.cangjie.test.services.isCjFile
import java.nio.file.Files
import java.nio.file.Path

/**
 * Analysis API 测试模块结构工厂。
 *
 * 它负责把 tests:test-infrastructure 的 [TestModuleStructure] 提升成 Analysis API 可直接消费的模块图，
 * 并在显式声明 `LibraryBinaryDecompiled` 时构建真实 compiled/decompiled library 场景。
 *
 * 这里保留 Kotlin `TestModuleStructureFactory` 的 owner 边界：
 * builtins 由环境层安装；fallback dependencies 只作为库模块的直接依赖注入；
 * 测试模块本身不再伪造额外 builtins/fallback owner。
 */
object CjTestModuleStructureFactory {
    /**
     * 从测试基础设施模块结构创建 Analysis API 测试模块结构。
     */
    fun createProjectStructureByTestStructure(
        testModuleStructure: TestModuleStructure,
        testServices: TestServices,
        project: Project,
    ): CjTestModuleStructure {
        val modulesByName = linkedMapOf<String, CjTestModule>()
        testModuleStructure.modules.forEach { testModule ->
            val moduleKind = inferModuleKind(testModule)
            val dependencyBinaryRoots = testModule.getDependencyBinaryRoots(modulesByName, testServices)
            val moduleSet = createModuleSet(
                testModule = testModule,
                moduleKind = moduleKind,
                project = project,
                testServices = testServices,
                dependencyBinaryRoots = dependencyBinaryRoots,
            )

            modulesByName[testModule.name] = CjTestModule(
                testModule = testModule,
                moduleKind = moduleKind,
                caModule = moduleSet.primaryModule,
                binaryArtifactModule = moduleSet.binaryArtifactModule,
                psiFiles = moduleSet.psiFiles,
            )
        }

        val libraryCache = LibraryCache()
        modulesByName.values.map(CjTestModule::caModule).forEach(libraryCache::registerLibraryModuleIfNeeded)
        modulesByName.values.forEach { cjTestModule ->
            wireDependencies(
                cjTestModule = cjTestModule,
                modulesByName = modulesByName,
            )
            addLibraryDependencies(cjTestModule, testServices, libraryCache)
        }

        return CjTestModuleStructure(
            testModuleStructure = testModuleStructure,
            mainModules = modulesByName.values.toList(),
            libraryModules = libraryCache.libraryModules,
        )
    }

    /** Kotlin TestModuleStructureFactory 同位入口：配置根映射为唯一普通库 owner。 */
    private fun addLibraryDependencies(
        module: CjTestModule,
        testServices: TestServices,
        libraryCache: LibraryCache,
    ) {
        // code fragment 继承 context module 的依赖图，不另建一组 classpath owner。
        if (module.caModule is CaDanglingFileModuleImpl) return
        val configuration = testServices.compilerConfigurationProvider.getCompilerConfiguration(module.testModule, CompilationStage.FIRST)
        val dependencyOwners = listOfNotNull(module.caModule as? CaMutableTestModule, module.binaryArtifactModule as? CaMutableTestModule)
        val builtins = BuiltinsVirtualFileProvider.getInstance()
        for (root in configuration.classpathRoots) {
            val path = Path.of(root.path).toAbsolutePath().normalize()
            val psiRoot = listOf(path).toPsiBinaryRoots(module.caModule.project).single()
            // 标准库由已有 builtins owner 管理；stdx 和用户 CJO 保持普通库身份。
            if (builtins.isInBuiltinRoot(psiRoot.virtualFile, module.caModule.project)) continue
            val libraryModule =
                libraryCache.getOrCreateLibraryModule(psiRoot.virtualFile) {
                    CaLibraryModuleImpl(
                        libraryName = path.fileName.toString(),
                        project = module.caModule.project,
                        binaryRoots = listOf(psiRoot),
                        targetPlatform = module.caModule.targetPlatform,
                    )
                }
            dependencyOwners.forEach { it.addRegularDependencyIfAbsent(libraryModule) }
        }
    }

    /**
     * 根据测试依赖声明为当前模块写入 regular/friend/fallback dependency。
     */
    private fun wireDependencies(
        cjTestModule: CjTestModule,
        modulesByName: Map<String, CjTestModule>,
    ) {
        val primaryModule = cjTestModule.caModule
        val dependencyOwner = primaryModule as? CaMutableTestModule
            ?: error("Test module `${cjTestModule.name}` does not support dependency wiring: ${primaryModule::class.simpleName}")
        val binaryArtifactOwner = cjTestModule.binaryArtifactModule as? CaMutableTestModule

        val resolvedRegularDependencies = cjTestModule.testModule.regularDependencies.map { dependency ->
            resolveDependencyModule(modulesByName, dependency)
        }
        val resolvedFriendDependencies = cjTestModule.testModule.friendDependencies.map { dependency ->
            resolveDependencyModule(modulesByName, dependency)
        }
        val resolvedDependsOnDependencies = cjTestModule.testModule.dependsOnDependencies.map { dependency ->
            resolveDependencyModule(modulesByName, dependency)
        }

        if (cjTestModule.testModule.hasAnalysisApiFallbackDependencies) {
            require(
                cjTestModule.moduleKind == TestModuleKind.LibraryBinary ||
                    cjTestModule.moduleKind == TestModuleKind.LibraryBinaryDecompiled ||
                    cjTestModule.moduleKind == TestModuleKind.LibrarySource,
            ) {
                "FALLBACK_DEPENDENCIES 仅允许用于库模块：`${cjTestModule.name}` 当前是 ${cjTestModule.moduleKind}。"
            }
            require(resolvedRegularDependencies.isEmpty() && resolvedFriendDependencies.isEmpty()) {
                "声明 FALLBACK_DEPENDENCIES 的测试模块 `${cjTestModule.name}` 不能再声明显式 regular/friend dependencies。"
            }
            val libraryModule = (cjTestModule.binaryArtifactModule ?: primaryModule) as? CaLibraryModule
                ?: error("FALLBACK_DEPENDENCIES 仅允许绑定到库模块：`${cjTestModule.name}` 当前主模块为 ${primaryModule::class.simpleName}")
            val fallbackModule = CaLibraryFallbackDependenciesModuleImpl(libraryModule)
            dependencyOwner.addRegularDependencyIfAbsent(fallbackModule)
            binaryArtifactOwner?.addRegularDependencyIfAbsent(fallbackModule)
        } else {
            resolvedRegularDependencies.forEach(dependencyOwner::addRegularDependencyIfAbsent)
            resolvedFriendDependencies.forEach(dependencyOwner::addFriendDependencyIfAbsent)
            binaryArtifactOwner?.let { binaryOwner ->
                resolvedRegularDependencies.forEach(binaryOwner::addRegularDependencyIfAbsent)
                resolvedFriendDependencies.forEach(binaryOwner::addFriendDependencyIfAbsent)
            }
        }

        dependencyOwner.directDependsOnDependencies += resolvedDependsOnDependencies
        binaryArtifactOwner?.directDependsOnDependencies?.addAll(resolvedDependsOnDependencies)

        if (primaryModule is CaDanglingFileModuleImpl) {
            primaryModule.contextModule = requireNotNull(resolvedRegularDependencies.firstOrNull()) {
                "Code fragment 测试模块 `${cjTestModule.name}` 必须显式绑定 context module。"
            }
            primaryModule.files.forEach { file ->
                @OptIn(CaExperimentalApi::class)
                file.explicitModule = primaryModule
            }
        }

    }

    /**
     * 根据依赖描述解析目标测试模块应暴露的 Analysis API 模块视图。
     */
    private fun resolveDependencyModule(
        modulesByName: Map<String, CjTestModule>,
        dependency: DependencyDescription,
    ): CaModule {
        return modulesByName.getValue(dependency.dependencyModuleName).moduleForDependency(dependency.kind)
    }

    /**
     * 为单个测试模块创建主模块、可选 binary artifact 模块和 PSI 文件集合。
     */
    private fun createModuleSet(
        testModule: TestModule,
        moduleKind: TestModuleKind,
        project: Project,
        testServices: TestServices,
        dependencyBinaryRoots: List<Path>,
    ): TestModuleSet {
        val languageVersionSettings = testModule.languageVersionSettings ?: LanguageVersionSettingsImpl.DEFAULT
        val moduleName = testModule.name
        val cjmpModes = testModule.directives[CfirDiagnosticsDirectives.CJMP_MODE]
        val configuredCjmpMode = if (cjmpModes.isEmpty()) null else when (cjmpModes.single()) {
            CfirCjmpMode.NONE -> CaCjmpCompilationMode.NONE
            CfirCjmpMode.COMMON -> CaCjmpCompilationMode.COMMON
            CfirCjmpMode.SPECIFIC -> CaCjmpCompilationMode.SPECIFIC
        }

        return when (moduleKind) {
            TestModuleKind.Source -> {
                val psiFiles = createSourcePsiFiles(testModule, testServices, project)
                val sourceModule = CaSourceModuleImpl(
                    name = moduleName,
                    languageVersionSettings = languageVersionSettings,
                    project = project,
                    psiRoots = psiFiles,
                    cjmpCompilationMode = configuredCjmpMode,
                )
                TestModuleSet(
                    primaryModule = sourceModule,
                    binaryArtifactModule = null,
                    psiFiles = psiFiles,
                )
            }

            TestModuleKind.LibraryBinary -> {
                val psiFiles = createSourcePsiFiles(testModule, testServices, project)
                val libraryModule = CaLibraryModuleImpl(
                    libraryName = moduleName,
                    project = project,
                    binaryRoots = psiFiles,
                )
                TestModuleSet(
                    primaryModule = libraryModule,
                    binaryArtifactModule = null,
                    psiFiles = psiFiles,
                )
            }

            TestModuleKind.LibraryBinaryDecompiled -> {
                val compiledLibrary = testServices.compiledLibraryProvider.compileToLibrary(testModule, dependencyBinaryRoots)
                val binaryRoots = compiledLibrary.roots.toPsiBinaryRoots(project)
                val decompiledPsiFiles = compiledLibrary.roots
                    .flatMap { root -> testServices.testModuleDecompiler.getAllPsiFilesFromLibrary(root, project) }
                    .distinctBy { it.virtualFile?.url ?: it.name }
                val libraryModule = CaLibraryModuleImpl(
                    libraryName = moduleName,
                    project = project,
                    binaryRoots = binaryRoots,
                )

                TestModuleSet(
                    primaryModule = libraryModule,
                    binaryArtifactModule = null,
                    psiFiles = decompiledPsiFiles,
                )
            }

            TestModuleKind.LibrarySource -> {
                val psiFiles = createSourcePsiFiles(testModule, testServices, project)
                val binaryModule = CaLibraryModuleImpl(
                    libraryName = "$moduleName.binary",
                    project = project,
                    binaryRoots = psiFiles,
                )
                TestModuleSet(
                    primaryModule = CaLibrarySourceModuleImpl(
                        libraryName = moduleName,
                        binaryLibraryModule = binaryModule,
                        project = project,
                        sourceRoots = psiFiles,
                    ),
                    binaryArtifactModule = binaryModule,
                    psiFiles = psiFiles,
                )
            }

            TestModuleKind.ScriptSource -> {
                error("Test module kind `${TestModuleKind.ScriptSource}` is not implemented in Cangjie analysis test framework yet.")
            }

            TestModuleKind.CodeFragment -> {
                val psiFiles = createSourcePsiFiles(testModule, testServices, project)
                val danglingFileModule = CaDanglingFileModuleImpl(
                    name = moduleName,
                    languageVersionSettings = languageVersionSettings,
                    project = project,
                    psiRoots = psiFiles,
                )
                TestModuleSet(
                    primaryModule = danglingFileModule,
                    binaryArtifactModule = null,
                    psiFiles = psiFiles,
                )
            }

            TestModuleKind.NotUnderContentRoot -> {
                error("Test module kind `${TestModuleKind.NotUnderContentRoot}` is not supported by the generic Cangjie analysis test framework module factory.")
            }

            TestModuleKind.NotUnderContentRootWithDependencies -> {
                error("Test module kind `${TestModuleKind.NotUnderContentRootWithDependencies}` is not supported by the generic Cangjie analysis test framework module factory.")
            }
        }
    }

    /**
     * 推断测试模块应使用的 Analysis API 模块种类。
     */
    private fun inferModuleKind(testModule: TestModule): TestModuleKind {
        findExplicitModuleKind(testModule)?.let { return it }

        val fileNames = testModule.files.map { it.name }
        if (fileNames.any { it.endsWith(".fragment.cj") }) {
            return TestModuleKind.CodeFragment
        }
        return TestModuleKind.Source
    }

    /**
     * 读取测试模块上显式声明的 Analysis API 模块种类。
     */
    private fun findExplicitModuleKind(testModule: TestModule): TestModuleKind? {
        return testModule.analysisApiModuleKind
    }

    /**
     * 单个测试模块创建出的 Analysis API 模块视图集合。
     */
    private data class TestModuleSet(
        /**
         * 当前测试模块的主 Analysis API 模块。
         */
        val primaryModule: CaModule,
        /**
         * 当前测试模块额外暴露的 binary artifact 模块。
         */
        val binaryArtifactModule: CaLibraryModule?,
        /**
         * 当前测试模块对应的 PSI 文件集合。
         */
        val psiFiles: List<PsiFile>,
    )
}

/** 每个实际 binary root 只属于一个库；显式库与配置附加库共享同一个缓存。 */
private class LibraryCache {
    private val binaryRootToLibraryModule = linkedMapOf<VirtualFile, CaLibraryModule>()

    val libraryModules: List<CaLibraryModule>
        get() = binaryRootToLibraryModule.values.distinct()

    fun registerLibraryModuleIfNeeded(module: CaModule) {
        if (module !is CaLibraryModule) return
        for (root in module.binaryRoots) {
            val binaryRoot = root.virtualFile
            val previous = binaryRootToLibraryModule.putIfAbsent(binaryRoot, module)
            check(previous == null || previous === module) {
                "Each binary root must belong to one library module: $binaryRoot ($previous, $module)"
            }
        }
    }

    fun getOrCreateLibraryModule(
        binaryRoot: VirtualFile,
        createLibraryModule: () -> CaLibraryModule,
    ): CaLibraryModule = binaryRootToLibraryModule.getOrPut(binaryRoot, createLibraryModule)
}

/**
 * 将测试模块的源码文件转换为 PSI 文件集合。
 */
private fun createSourcePsiFiles(
    testModule: TestModule,
    testServices: TestServices,
    project: Project,
): List<PsiFile> {
    if (AnalysisApiTestDirectives.PHYSICAL_SOURCE_FILES in testModule.directives) {
        val root = testServices.getOrCreateTempDirectory("source-${testModule.name}").toPath().toAbsolutePath().normalize()
        return testModule.files.filter { it.isCjFile }.map { testFile ->
            val path = root.resolve(testFile.relativePath).normalize()
            require(path.startsWith(root)) { "Source fixture must stay inside its module root: $path" }
            Files.createDirectories(path.parent)
            Files.writeString(path, testServices.sourceFileProvider.getContentOfSourceFile(testFile), Charsets.UTF_8)
            val virtualFile = requireNotNull(StandardFileSystems.local().refreshAndFindFileByPath(path.toString().replace('\\', '/')))
            requireNotNull(PsiManager.getInstance(project).findFile(virtualFile))
        }
    }
    return testServices.sourceFileProvider
        .getCjFilesForSourceFiles(testModule.files, project)
        .values
        .toList()
}

/**
 * 收集当前模块编译为 binary library 时需要传给 `cjc` 的依赖 binary root。
 */
private fun TestModule.getDependencyBinaryRoots(
    existingModules: Map<String, CjTestModule>,
    testServices: TestServices,
): List<Path> {
    val dependencyTestModules = if (hasAnalysisApiFallbackDependencies) {
        existingModules.values
            .filter { cjTestModule ->
                cjTestModule.moduleKind == TestModuleKind.LibraryBinaryDecompiled
            }
            .map(CjTestModule::testModule)
    } else {
        regularDependencies.map { dependency ->
            dependency.dependencyModule ?: existingModules.getValue(dependency.dependencyModuleName).testModule
        }
    }

    return dependencyTestModules.flatMap { dependencyModule ->
        testServices.compiledLibraryProvider.getCompiledLibrary(dependencyModule.name)?.roots.orEmpty()
    }
}

/**
 * 将本地文件系统上的 compiled library root 转换为 PSI 文件系统项。
 */
private fun List<Path>.toPsiBinaryRoots(project: Project): List<PsiFileSystemItem> {
    val psiManager = PsiManager.getInstance(project)
    return map { path ->
        val normalizedPath = path.toAbsolutePath().normalize().toString().replace('\\', '/')
        val localFileSystem = StandardFileSystems.local()
        val virtualFile = localFileSystem.findFileByPath(normalizedPath)
            ?: localFileSystem.refreshAndFindFileByPath(normalizedPath)
            ?: VirtualFileManager.getInstance().findFileByNioPath(path.toAbsolutePath().normalize())
            ?: error("Cannot find compiled library root: $path")
        if (virtualFile.isDirectory) {
            psiManager.findDirectory(virtualFile)
                ?: error("Cannot create PsiDirectory for compiled library root: $path")
        } else {
            psiManager.findFile(virtualFile)
                ?: error("Cannot create PsiFile for compiled library root: $path")
        }
    }
}

/**
 * 若依赖尚未存在，则写入普通依赖列表。
 */
private fun CaMutableTestModule.addRegularDependencyIfAbsent(module: CaModule) {
    if (module !== this && module !in directRegularDependencies) {
        directRegularDependencies += module
    }
}

/**
 * 若依赖尚未存在，则写入 friend 依赖列表。
 */
private fun CaMutableTestModule.addFriendDependencyIfAbsent(module: CaModule) {
    if (module !== this && module !in directFriendDependencies) {
        directFriendDependencies += module
    }
}
