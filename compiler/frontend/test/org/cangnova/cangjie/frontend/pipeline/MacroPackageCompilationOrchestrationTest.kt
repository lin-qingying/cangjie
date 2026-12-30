package org.cangnova.cangjie.frontend.pipeline

import PackageFormat.PackageKind
import org.cangnova.cangjie.CjIoFileSourceFile
import org.cangnova.cangjie.annotations.BuiltInAnnotationRegistry
import org.cangnova.cangjie.cfir.common.CfirPlatform
import org.cangnova.cangjie.cfir.common.CfirSourceModuleData
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirImport
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.builder.buildFile
import org.cangnova.cangjie.cfir.declarations.builder.buildImport
import org.cangnova.cangjie.cfir.declarations.builder.buildPackageDirective
import org.cangnova.cangjie.cfir.entrypoint.configuration.createForCfirFrontend
import org.cangnova.cangjie.cfir.resolve.providers.macro.CfirAnnotationMetadataBuilder
import org.cangnova.cangjie.cfir.resolve.providers.macro.CfirReplaceHandle
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroConstructionDiagnostic
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroDefinitionEntry
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroDemandClassification
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurface
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurfaceContainerContext
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurfaceExpr
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurfaceScopeContext
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurfaceToken
import org.cangnova.cangjie.cfir.resolve.providers.macro.PreMacroCfirFile
import org.cangnova.cangjie.cfir.resolve.providers.macro.PreMacroRawBuildResult
import org.cangnova.cangjie.cfir.resolve.providers.macro.buildPreMacroRawFiles
import org.cangnova.cangjie.cfir.serialization.cjo.CjoPackageMetadata
import org.cangnova.cangjie.cfir.serialization.cjo.CjoPackageWriter
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.symbols.CfirFileSymbol
import org.cangnova.cangjie.config.CompilerConfiguration
import org.cangnova.cangjie.config.addCangJieSourceRoot
import org.cangnova.cangjie.config.addClasspathRoot
import org.cangnova.cangjie.config.targetPlatform
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.platform.CangJiePlatforms
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicInteger

@OptIn(CompilerConfiguration.Internals::class)
/**
 * 覆盖宏源码包按需编译选择、artifact 准备和外部 cjc 调度行为。
 */
class MacroPackageCompilationOrchestrationTest {
    /**
     * 每个测试独占的临时目录。
     */
    @TempDir
    lateinit var tempDir: Path

    /**
     * 验证未配置 orchestrator 时报告缺少宏产物，而不声称已经编译失败。
     */
    @Test
    fun missingOrchestratorReportsUnavailableArtifactDiagnostic() {
        val request =
            MacroSourcePackageCompilationRequest(
                packageFqName = FqName("macros.pkg"),
                sourceRoots = listOf("src/macros"),
                compileInvocationId = "compile-macros.pkg",
                sourceDiagnosticsRef = "diagnostics://macros.pkg",
            )

        val diagnostics = unresolvedMacroPackageCompilationDiagnostics(listOf(request))

        val diagnostic = diagnostics.single()
        assertEquals(MacroConstructionDiagnostic.Kind.MACRO_ARTIFACT_UNAVAILABLE, diagnostic.kind)
        assertEquals(MacroConstructionDiagnostic.Origin.ORCHESTRATION, diagnostic.diagnosticOrigin)
        assertEquals(FqName("macros.pkg"), diagnostic.artifactPackage)
        assertEquals("compile-macros.pkg", diagnostic.compileInvocationId)
        assertEquals("diagnostics://macros.pkg", diagnostic.sourceDiagnosticsRef)
        assertTrue(diagnostic.message.contains("compile-macro"))
    }

    /**
     * 验证显式配置的 orchestrator 会收到请求列表和缓存上下文。
     */
    @Test
    fun configuredOrchestratorReceivesRequestsAndCacheContext() {
        val configuration = CompilerConfiguration()
        val cacheContext = MacroCompilationCacheContext(
            compilerOptionsFingerprint = "options",
            debugFlagsFingerprint = "debug",
            parallelFlagsFingerprint = "parallel",
            targetPlatform = CangJiePlatforms.cjvm,
            runtimeLoaderEnvironmentFingerprint = "loader-env",
        )
        val request = MacroSourcePackageCompilationRequest(
            packageFqName = FqName("macros.pkg"),
            sourceRoots = listOf("src/macros"),
        )

        configuration.macroSourcePackageCompilationRequests = listOf(request)
        configuration.macroCompilationCacheContext = cacheContext
        configuration.macroPackageCompilationOrchestrator = MacroPackageCompilationOrchestrator { requests, context ->
            assertEquals(listOf(request), requests)
            assertSame(configuration, context.configuration)
            assertEquals(configuration.macroExecutorAbiVersion, context.executorAbiVersion)
            assertEquals(cacheContext, context.cacheContext)
            MacroPackageCompilationResult()
        }

        val result = configuration.macroPackageCompilationOrchestrator!!.compileMacroPackages(
            configuration.macroSourcePackageCompilationRequests,
            MacroPackageCompilationContext(
                configuration = configuration,
                executorAbiVersion = configuration.macroExecutorAbiVersion,
                cacheContext = configuration.macroCompilationCacheContext,
            ),
        )

        assertTrue(result.diagnostics.isEmpty())
        assertTrue(result.artifactPackages.isEmpty())
    }

    /**
     * 验证默认宏缓存上下文继承编译配置中的 target platform。
     */
    @Test
    fun defaultMacroCacheContextInheritsConfigurationTargetPlatformPlaceholder() {
        val configuration = CompilerConfiguration().apply {
            targetPlatform = CangJiePlatforms.cjvm
        }

        assertSame(CangJiePlatforms.cjvm, configuration.macroCompilationCacheContext.targetPlatform)
    }

    /**
     * 验证 CFIR 前端默认安装外部 cjc 宏包编译 orchestrator。
     */
    @Test
    fun cfirFrontendConfigurationInstallsDefaultMacroPackageCompilationOrchestrator() {
        val configuration = CompilerConfiguration.createForCfirFrontend()
        configuration.initializeCfirFrontendMacroCompilationConfiguration()
        assertTrue(
            configuration.macroPackageCompilationOrchestrator is ExternalCjcMacroPackageCompilationOrchestrator,
            "CFIR frontend configuration should install the external cjc macro compilation orchestrator by default.",
        )
    }

    /**
     * 验证初始化前端配置时不会覆盖用户自定义 orchestrator。
     */
    @Test
    fun cfirFrontendInitializationPreservesCustomMacroPackageCompilationOrchestrator() {
        val custom = MacroPackageCompilationOrchestrator { _, _ -> MacroPackageCompilationResult() }
        val configuration = CompilerConfiguration().apply {
            macroPackageCompilationOrchestrator = custom
        }

        configuration.initializeCfirFrontendMacroCompilationConfiguration()

        assertSame(custom, configuration.macroPackageCompilationOrchestrator)
    }

    /**
     * 验证仅被 import 实际 demand 的宏源码包会被选中编译。
     */
    @Test
    fun expansionDemandSelectsOnlyImportedMacroSourcePackageRequests() {
        val fixture = macroDemandFixture(
            imports = listOf(macroImport("macros.pkg.Generated")),
            surface = macroSurface("Generated"),
        )
        val required = MacroSourcePackageCompilationRequest(
            packageFqName = FqName("macros.pkg"),
            sourceRoots = listOf("src/macros"),
        )
        val unrelated = MacroSourcePackageCompilationRequest(
            packageFqName = FqName("unused.pkg"),
            sourceRoots = listOf("src/unused"),
        )

        val selected = selectMacroSourcePackageCompilationRequestsForExpansion(
            preResults = listOf(fixture.pre),
            requests = listOf(required, unrelated),
            suppliedArtifacts = emptyList(),
        )

        assertEquals(listOf(required), selected)
    }

    /**
     * 验证全限定宏调用无需 import 也能选择对应宏源码包请求。
     */
    @Test
    fun expansionDemandSelectsQualifiedMacroSourcePackageRequestWithoutImport() {
        val fixture = macroDemandFixture(
            imports = emptyList(),
            surface = macroSurface("macros.pkg.Generated"),
        )
        val request = MacroSourcePackageCompilationRequest(
            packageFqName = FqName("macros.pkg"),
            sourceRoots = listOf("src/macros"),
        )

        val selected = selectMacroSourcePackageCompilationRequestsForExpansion(
            preResults = listOf(fixture.pre),
            requests = listOf(request),
            suppliedArtifacts = emptyList(),
        )

        assertEquals(listOf(request), selected)
    }

    /**
     * 验证 all-under import 能触发宏源码包请求选择。
     */
    @Test
    fun expansionDemandSelectsAllUnderImportedMacroSourcePackageRequest() {
        val fixture = macroDemandFixture(
            imports = listOf(macroImport("macros.pkg", isAllUnder = true)),
            surface = macroSurface("Generated"),
        )
        val request = MacroSourcePackageCompilationRequest(
            packageFqName = FqName("macros.pkg"),
            sourceRoots = listOf("src/macros"),
        )

        val selected = selectMacroSourcePackageCompilationRequestsForExpansion(
            preResults = listOf(fixture.pre),
            requests = listOf(request),
            suppliedArtifacts = emptyList(),
        )

        assertEquals(listOf(request), selected)
    }

    /**
     * 验证带 alias 的宏 import 能触发对应源码包请求选择。
     */
    @Test
    fun expansionDemandSelectsAliasedMacroSourcePackageRequest() {
        val fixture = macroDemandFixture(
            imports = listOf(macroImport("macros.pkg.Generated", alias = "Make")),
            surface = macroSurface("Make"),
        )
        val request = MacroSourcePackageCompilationRequest(
            packageFqName = FqName("macros.pkg"),
            sourceRoots = listOf("src/macros"),
        )

        val selected = selectMacroSourcePackageCompilationRequestsForExpansion(
            preResults = listOf(fixture.pre),
            requests = listOf(request),
            suppliedArtifacts = emptyList(),
        )

        assertEquals(listOf(request), selected)
    }

    /**
     * 验证已有 artifact 能满足 demand，避免重复编译源码包。
     */
    @Test
    fun expansionDemandDoesNotCompileSourcePackageWhenArtifactIsAlreadySupplied() {
        val fixture = macroDemandFixture(
            imports = listOf(macroImport("macros.pkg.Generated")),
            surface = macroSurface("Generated"),
        )
        val request = MacroSourcePackageCompilationRequest(
            packageFqName = FqName("macros.pkg"),
            sourceRoots = listOf("src/macros"),
        )
        val suppliedArtifact = MacroArtifactPackage(
            packageFqName = FqName("macros.pkg"),
            kind = MacroArtifactPackage.Kind.MACRO,
            cjoPath = "compiled/macros.pkg.cjo",
            dynamicLibPath = "compiled/lib-macro_macros.pkg.${dynamicLibraryExtension()}",
            dependenciesBchirPaths = emptyList(),
            origin = MacroArtifactPackage.Origin.ORCHESTRATION,
        )

        val selected = selectMacroSourcePackageCompilationRequestsForExpansion(
            preResults = listOf(fixture.pre),
            requests = listOf(request),
            suppliedArtifacts = listOf(suppliedArtifact),
        )

        assertTrue(selected.isEmpty())
    }

    /**
     * 验证同项目宏源码根可从 source root 中发现。
     */
    @Test
    fun expansionDemandDiscoversSameProjectMacroSourcePackageRoot() {
        val sourceRoot = Files.createDirectories(tempDir.resolve("src"))
        val packageSourceRoot = Files.createDirectories(sourceRoot.resolve("macros"))
        val macroSource = packageSourceRoot.resolve("macros.cj")
        Files.writeString(
            macroSource,
            "macro package app.macros\npublic macro Generated(input: Tokens): Tokens { input }\n"
        )
        val fixture = macroDemandFixture(
            imports = listOf(macroImport("app.macros.Generated")),
            surface = macroSurface("Generated"),
            extraFiles = listOf(macroPackageFile("app.macros", macroSource.toFile())),
        )
        val configuration = CompilerConfiguration().apply {
            addCangJieSourceRoot(sourceRoot.toString())
            macroPackageCompilationOrchestrator = MacroPackageCompilationOrchestrator { requests, _ ->
                val request = requests.single()
                assertEquals(FqName("app.macros"), request.packageFqName)
                assertEquals(listOf(packageSourceRoot.toFile().absoluteFile.normalize().path), request.sourceRoots)
                MacroPackageCompilationResult(
                    diagnostics = listOf(
                        MacroConstructionDiagnostic(
                            severity = MacroConstructionDiagnostic.Severity.ERROR,
                            message = "stop after request assertion",
                            kind = MacroConstructionDiagnostic.Kind.MACRO_DEPENDENCY_COMPILE_FAILED,
                            artifactPackage = request.packageFqName,
                            diagnosticOrigin = MacroConstructionDiagnostic.Origin.ORCHESTRATION,
                        ),
                    ),
                )
            }
        }

        val result = prepareMacroArtifactDefinitionsForPreResults(configuration, listOf(fixture.pre))

        assertEquals(
            MacroConstructionDiagnostic.Kind.MACRO_DEPENDENCY_COMPILE_FAILED,
            result.diagnostics.single().kind,
        )
    }

    /**
     * 验证缺失的同项目宏源码包会被编译、重新定位并解析为定义。
     */
    @Test
    fun expansionDemandCompilesMissingSameProjectMacroPackageThenRelocatesAndResolvesArtifact() {
        val sourceRoot = Files.createDirectories(tempDir.resolve("src"))
        val macroSource = sourceRoot.resolve("macros.cj")
        Files.writeString(
            macroSource,
            "macro package macros.pkg\npublic macro Generated(input: Tokens): Tokens { input }\n"
        )
        val outputDir = Files.createDirectories(tempDir.resolve("compiled"))
        val fixture = macroDemandFixture(
            imports = listOf(macroImport("macros.pkg.Generated")),
            surface = macroSurface("Generated"),
            extraFiles = listOf(macroPackageFile("macros.pkg", macroSource.toFile())),
        )
        var compileCalls = 0
        val configuration = CompilerConfiguration().apply {
            addCangJieSourceRoot(sourceRoot.toString())
            macroPackageCompilationOrchestrator = MacroPackageCompilationOrchestrator { requests, context ->
                compileCalls++
                assertEquals(listOf(FqName("macros.pkg")), requests.map { it.packageFqName })
                assertEquals(CompilerConfiguration().macroExecutorAbiVersion, context.executorAbiVersion)
                writeCompiledMacroArtifact(outputDir, "macros.pkg")
                MacroPackageCompilationResult(artifactSearchPaths = listOf(outputDir.toString()))
            }
        }

        val result = prepareMacroArtifactDefinitionsForPreResults(configuration, listOf(fixture.pre))

        assertEquals(1, compileCalls)
        assertTrue(result.diagnostics.isEmpty(), "Unexpected diagnostics: ${result.diagnostics}")
        assertEquals(listOf("Generated"), result.definitions.map { it.name.asString() })
        assertEquals(MacroDefinitionEntry.Source.MACRO_ARTIFACT, result.definitions.single().source)
        assertEquals(
            outputDir.resolve("lib-macro_macros.pkg.${dynamicLibraryExtension()}").toString(),
            result.definitions.single().libPath
        )
        assertEquals(listOf(FqName("macros.pkg")), result.locatedArtifacts.map { it.packageFqName })
    }

    /**
     * 验证禁用按需自动编译时直接报告缺失 artifact，且不调用 orchestrator。
     */
    @Test
    fun expansionDemandAutoCompilationDisabledReportsMissingArtifactWithoutCallingOrchestrator() {
        val sourceRoot = Files.createDirectories(tempDir.resolve("src"))
        val macroSource = sourceRoot.resolve("macros.cj")
        Files.writeString(
            macroSource,
            "macro package macros.pkg\npublic macro Generated(input: Tokens): Tokens { input }\n"
        )
        val fixture = macroDemandFixture(
            imports = listOf(macroImport("macros.pkg.Generated")),
            surface = macroSurface("Generated"),
            extraFiles = listOf(macroPackageFile("macros.pkg", macroSource.toFile())),
        )
        var compileCalls = 0
        val configuration = CompilerConfiguration().apply {
            addCangJieSourceRoot(sourceRoot.toString())
            macroExpansionDemandAutoCompilationEnabled = false
            macroPackageCompilationOrchestrator = MacroPackageCompilationOrchestrator { _, _ ->
                compileCalls++
                error("Auto compilation is disabled and must not invoke the orchestrator")
            }
        }

        val result = prepareMacroArtifactDefinitionsForPreResults(configuration, listOf(fixture.pre))

        assertEquals(0, compileCalls)
        assertTrue(result.definitions.isEmpty())
        val diagnostic = result.diagnostics.single()
        assertEquals(MacroConstructionDiagnostic.Kind.MACRO_ARTIFACT_UNAVAILABLE, diagnostic.kind)
        assertEquals(FqName("macros.pkg"), diagnostic.artifactPackage)
        assertTrue(diagnostic.message.contains("disabled"))
    }

    /**
     * 验证找不到同项目宏源码根时报告缺失根诊断。
     */
    @Test
    fun expansionDemandWithoutSameProjectSourceRootReportsMissingRootDiagnostic() {
        val fixture =
            macroDemandFixture(
                imports = listOf(macroImport("macros.pkg.Generated")),
                surface = macroSurface("Generated"),
            )
        var compileCalls = 0
        val configuration =
            CompilerConfiguration().apply {
                macroPackageCompilationOrchestrator =
                    MacroPackageCompilationOrchestrator { _, _ ->
                        compileCalls++
                        error("Missing same-project source root must be reported before invoking the orchestrator")
                    }
            }

        val classification = MacroDemandClassification.create(fixture.pre, externalMacroPackages = setOf(FqName("macros.pkg")))
        val result = prepareMacroArtifactDefinitionsForExpansion(configuration, listOf(classification))

        assertEquals(0, compileCalls)
        assertTrue(result.definitions.isEmpty())
        val diagnostic = result.diagnostics.single()
        assertEquals(MacroConstructionDiagnostic.Kind.MACRO_ARTIFACT_UNAVAILABLE, diagnostic.kind)
        assertEquals(MacroConstructionDiagnostic.Origin.ORCHESTRATION, diagnostic.diagnosticOrigin)
        assertEquals(FqName("macros.pkg"), diagnostic.artifactPackage)
        assertEquals(1, diagnostic.originSurfaceId)
        assertTrue(diagnostic.message.contains("no same-project macro source root"))
    }

    /** 未知包的文本需求不能变成需要构建的宏包事实，开关不改变此语义。 */
    @Test
    fun unknownNamedMacroPackageRemainsUndefinedWithEitherCompilationPolicy() {
        for (enabled in listOf(false, true)) {
            val fixture = macroDemandFixture(imports = listOf(macroImport("unknown.macros.Generated")), surface = macroSurface("Generated"))
            var compileCalls = 0
            val configuration =
                CompilerConfiguration().apply {
                    macroExpansionDemandAutoCompilationEnabled = enabled
                    macroPackageCompilationOrchestrator =
                        MacroPackageCompilationOrchestrator { _, _ ->
                            compileCalls++
                            error("Unknown packages cannot produce compiler requests")
                        }
                }
            val result = prepareMacroArtifactDefinitionsForPreResults(configuration, listOf(fixture.pre))
            assertEquals(0, compileCalls)
            assertEquals(listOf(MacroConstructionDiagnostic.Kind.MACRO_UNDEFINED_PACKAGE), result.diagnostics.map { it.kind })
            assertEquals(FqName("unknown.macros"), result.diagnostics.single().artifactPackage)
        }
    }

    /** 配置中的实际编译请求是包事实，不能要求 LL caller 重新把它复制进 classification。 */
    @Test
    fun configuredCompilationRequestRemainsKnownToDirectPreparation() {
        val fixture = macroDemandFixture(imports = listOf(macroImport("macros.pkg.Generated")), surface = macroSurface("Generated"))
        val configuration =
            CompilerConfiguration().apply {
                macroExpansionDemandAutoCompilationEnabled = false
                macroSourcePackageCompilationRequests =
                    listOf(MacroSourcePackageCompilationRequest(FqName("macros.pkg"), listOf("configured/macros")))
            }
        val result = prepareMacroArtifactDefinitionsForExpansion(configuration, listOf(MacroDemandClassification.create(fixture.pre)))
        assertEquals(listOf(MacroConstructionDiagnostic.Kind.MACRO_ARTIFACT_UNAVAILABLE), result.diagnostics.map { it.kind })
    }

    /** CJO 元数据已经证明包存在，缺少动态库只能报告 resolver 的实际执行产物错误。 */
    @Test
    fun namedMetadataArtifactWithoutLibraryDoesNotBecomeUndefinedPackage() {
        val artifactRoot = Files.createDirectories(tempDir.resolve("metadata-only"))
        writeCompiledMacroArtifact(artifactRoot, "macros.pkg")
        Files.delete(artifactRoot.resolve("lib-macro_${toCjoFileName(FqName("macros.pkg"))}.${dynamicLibraryExtension()}"))
        for (enabled in listOf(false, true)) {
            val fixture = macroDemandFixture(imports = listOf(macroImport("macros.pkg.Generated")), surface = macroSurface("Generated"))
            val configuration =
                CompilerConfiguration().apply {
                    macroExpansionDemandAutoCompilationEnabled = enabled
                    addClasspathRoot(artifactRoot.toString())
                }
            val result = prepareMacroArtifactDefinitionsForPreResults(configuration, listOf(fixture.pre))
            assertEquals(listOf(MacroConstructionDiagnostic.Kind.MACRO_CANNOT_OPEN_LIB), result.diagnostics.map { it.kind })
        }
    }

    /**
     * 验证已有 classpath artifact 可直接解析，不再触发同项目源码包编译。
     */
    @Test
    fun existingArtifactIsResolvedWithoutRepeatedSameProjectMacroCompilation() {
        val sourceRoot = Files.createDirectories(tempDir.resolve("src"))
        val artifactRoot = Files.createDirectories(tempDir.resolve("artifacts"))
        val macroSource = sourceRoot.resolve("macros.cj")
        Files.writeString(
            macroSource,
            "macro package macros.pkg\npublic macro Generated(input: Tokens): Tokens { input }\n"
        )
        writeCompiledMacroArtifact(artifactRoot, "macros.pkg")
        val fixture = macroDemandFixture(
            imports = listOf(macroImport("macros.pkg.Generated")),
            surface = macroSurface("Generated"),
            extraFiles = listOf(macroPackageFile("macros.pkg", macroSource.toFile())),
        )
        var compileCalls = 0
        val configuration = CompilerConfiguration().apply {
            addCangJieSourceRoot(sourceRoot.toString())
            addClasspathRoot(artifactRoot.toString())
            macroPackageCompilationOrchestrator = MacroPackageCompilationOrchestrator { _, _ ->
                compileCalls++
                error("Existing artifact should satisfy demand before source compilation")
            }
        }

        val result = prepareMacroArtifactDefinitionsForPreResults(configuration, listOf(fixture.pre))

        assertEquals(0, compileCalls)
        assertTrue(result.diagnostics.isEmpty(), "Unexpected diagnostics: ${result.diagnostics}")
        assertEquals(listOf("Generated"), result.definitions.map { it.name.asString() })
        assertEquals(MacroArtifactPackage.Origin.EXTERNAL_PATH, result.locatedArtifacts.single().origin)
    }

    /**
     * 验证无效现有 artifact 只报告 resolver 诊断，不回退编译源码包。
     */
    @Test
    fun invalidExistingArtifactReportsResolverDiagnosticWithoutSourceCompilationFallback() {
        val sourceRoot = Files.createDirectories(tempDir.resolve("src"))
        val artifactRoot = Files.createDirectories(tempDir.resolve("artifacts"))
        val macroSource = sourceRoot.resolve("macros.cj")
        Files.writeString(
            macroSource,
            "macro package macros.pkg\npublic macro Generated(input: Tokens): Tokens { input }\n"
        )
        writeCompiledMacroArtifact(
            outputDir = artifactRoot,
            packageFqName = "macros.pkg",
            cjoPackageFqName = "ordinary.pkg",
            kind = PackageKind.Normal,
            macroNames = emptySet(),
        )
        val fixture =
            macroDemandFixture(
                imports = listOf(macroImport("macros.pkg.Generated")),
                surface = macroSurface("Generated"),
                extraFiles = listOf(macroPackageFile("macros.pkg", macroSource.toFile())),
            )
        var compileCalls = 0
        val configuration =
            CompilerConfiguration().apply {
                addCangJieSourceRoot(sourceRoot.toString())
                addClasspathRoot(artifactRoot.toString())
                macroPackageCompilationOrchestrator =
                    MacroPackageCompilationOrchestrator { _, _ ->
                        compileCalls++
                        error("Invalid existing artifact must be reported by resolver, not bypassed by fallback compilation")
                    }
            }

        val result = prepareMacroArtifactDefinitionsForPreResults(configuration, listOf(fixture.pre))

        assertEquals(0, compileCalls)
        assertTrue(result.definitions.isEmpty())
        assertEquals(MacroConstructionDiagnostic.Kind.MACRO_UNDEFINED_PACKAGE, result.diagnostics.single().kind)
        assertEquals(FqName("macros.pkg"), result.diagnostics.single().artifactPackage)
    }

    /**
     * 验证 SDK 标准库宏包可直接从 SDK 定位解析。
     */
    @Test
    fun sdkStdMacroPackageIsResolvedFromSdkWithoutSameProjectCompilation() {
        val sdkHome = Files.createDirectories(tempDir.resolve("sdk"))
        val modulesDir =
            Files.createDirectories(sdkHome.resolve("modules").resolve(defaultCangjieLibHost()).resolve("std"))
        val runtimeDir =
            Files.createDirectories(sdkHome.resolve("runtime").resolve("lib").resolve(defaultCangjieLibHost()))
        CjoPackageWriter.write(
            modulesDir.resolve("std.deriving.cjo"),
            CjoPackageMetadata(
                fullPackageName = "std.deriving",
                moduleName = "std",
                kind = PackageKind.Macro,
                declarations = macroCjoTestDeclarations(listOf("Generated")),
            ),
        )
        Files.write(runtimeDir.resolve("libcangjie-std-deriving.${dynamicLibraryExtension()}"), byteArrayOf(1, 2, 3))
        val fixture =
            macroDemandFixture(
                imports = emptyList(),
                surface = macroSurface("std.deriving.Generated"),
            )
        var compileCalls = 0
        val configuration =
            CompilerConfiguration().apply {
                macroSdkHome = sdkHome.toString()
                macroPackageCompilationOrchestrator =
                    MacroPackageCompilationOrchestrator { _, _ ->
                        compileCalls++
                        error("SDK std macro artifact should be resolved from SDK modules/runtime paths")
                    }
            }

        val result = prepareMacroArtifactDefinitionsForPreResults(configuration, listOf(fixture.pre))

        assertEquals(0, compileCalls)
        assertTrue(result.diagnostics.isEmpty(), "Unexpected diagnostics: ${result.diagnostics}")
        assertEquals(listOf("Generated"), result.definitions.map { it.name.asString() })
        assertEquals(MacroArtifactPackage.Origin.SDK_STDLIB, result.locatedArtifacts.single().origin)
        assertTrue(requireNotNull(result.definitions.single().libPath).endsWith("libcangjie-std-deriving.${dynamicLibraryExtension()}"))
    }

    /** 外部 artifact 的定位与校验不要求存在可用 SDK，也不触发源码编译。 */
    @Test
    fun suppliedAndSearchRootArtifactsRemainUsableWithoutAValidSdk() {
        val outputDir = Files.createDirectories(tempDir.resolve("artifacts"))
        writeCompiledMacroArtifact(outputDir, "macros.pkg")
        val explicitArtifact = MacroArtifactPackage(
            packageFqName = FqName("macros.pkg"),
            kind = MacroArtifactPackage.Kind.MACRO,
            cjoPath = outputDir.resolve("macros.pkg.cjo").toString(),
            dynamicLibPath = outputDir.resolve("lib-macro_macros.pkg.${dynamicLibraryExtension()}").toString(),
            origin = MacroArtifactPackage.Origin.EXTERNAL_PATH,
        )
        val selections = listOf(
            MacroSdkSelection.Absent,
            MacroSdkSelector.select(MacroSdkSelectionInputs(tempDir.resolve("missing-sdk").toString(), null, null, null)),
        )
        for (selection in selections) {
            for (supplyExplicitly in listOf(false, true)) {
                val fixture = macroDemandFixture(
                    imports = listOf(macroImport("macros.pkg.Generated")),
                    surface = macroSurface("Generated"),
                )
                val configuration = CompilerConfiguration().apply {
                    if (supplyExplicitly) macroArtifactPackages = listOf(explicitArtifact)
                    else addClasspathRoot(outputDir.toString())
                    macroPackageCompilationOrchestrator = MacroPackageCompilationOrchestrator { _, _ ->
                        error("Available artifact must not trigger SDK-dependent source compilation")
                    }
                }
                val result = prepareMacroArtifactDefinitionsForExpansion(
                    configuration, listOf(configuration.createMacroDemandClassification(fixture.pre)), selection,
                )
                assertSame(selection, result.sdkSelection)
                assertTrue(result.diagnostics.isEmpty(), "Unexpected diagnostics: ${result.diagnostics}")
                assertEquals(listOf("Generated"), result.definitions.map { it.name.asString() })
                assertEquals(explicitArtifact.cjoPath, result.locatedArtifacts.single().cjoPath)
            }
        }
    }

    /** 同一配置切换 SDK 时，每轮的 compiler、环境和 artifact 准备结果使用同一选择。 */
    @Test
    fun repeatedPreparationSharesEachSelectedSdkWithCompilerAndChildEnvironment() {
        val sourceRoot = Files.createDirectories(tempDir.resolve("source"))
        val outputDir = Files.createDirectories(tempDir.resolve("out"))
        val sdkHomes = listOf("sdk-a", "sdk-b").map { Files.createDirectories(tempDir.resolve(it)) }
        sdkHomes.forEach { writeCjcExecutable(it) }
        val commands = mutableListOf<MacroCompilerCommand>()
        val configuration = CompilerConfiguration().apply {
            macroSourcePackageCompilationRequests = listOf(
                MacroSourcePackageCompilationRequest(
                    packageFqName = FqName("macros.pkg"), sourceRoots = listOf(sourceRoot.toString()),
                    outputDirectory = outputDir.toString(),
                ),
            )
            macroPackageCompilationOrchestrator = ExternalCjcMacroPackageCompilationOrchestrator(
                commandRunner = MacroCompilerCommandRunner { command ->
                    commands += command
                    writeCompiledMacroArtifact(outputDir, "macros.pkg")
                    MacroCompilerCommandResult(0, "ok", "")
                },
            )
        }
        val results = sdkHomes.map { sdkHome ->
            configuration.macroSdkHome = sdkHome.toString()
            val fixture = macroDemandFixture(
                imports = listOf(macroImport("macros.pkg.Generated")), surface = macroSurface("Generated"),
            )
            prepareMacroArtifactDefinitionsForExpansion(
                configuration, listOf(configuration.createMacroDemandClassification(fixture.pre)),
            )
        }

        assertEquals(2, commands.size)
        for (index in sdkHomes.indices) {
            val selected = results[index].sdkSelection.requireSelected()
            assertEquals(sdkHomes[index], selected.home)
            assertEquals(selected.compilerExecutable.toString(), commands[index].arguments.first())
            assertEquals(selected.home.toString(), commands[index].environment["CANGJIE_HOME"])
            val childPath = commands[index].environment.entries.single { it.key.equals("PATH", ignoreCase = true) }.value
            assertEquals(selected.home.resolve("bin").toString(), childPath.split(File.pathSeparatorChar).first())
            assertTrue(results[index].diagnostics.isEmpty(), "Unexpected diagnostics: ${results[index].diagnostics}")
            assertEquals(listOf("Generated"), results[index].definitions.map { it.name.asString() })
        }
    }

    /**
     * 验证默认 cjc resolver 优先使用配置的宏 SDK 根。
     */
    @Test
    fun defaultCjcResolverUsesConfiguredMacroSdkHome() {
        val sdkHome = Files.createDirectories(tempDir.resolve("configured-sdk"))
        val cjc = writeCjcExecutable(sdkHome)

        val selection = MacroSdkSelector.select(MacroSdkSelectionInputs(sdkHome.toString(), null, null, null))
        assertEquals(cjc, DefaultMacroCompilerExecutableResolver.resolve(selection))
    }

    @Test
    fun defaultCjcResolverUsesCangjieHomeWhenNoSdkIsConfigured() {
        val sdkHome = Files.createDirectories(tempDir.resolve("environment-sdk"))
        val cjc = writeCjcExecutable(sdkHome)
        val selection = MacroSdkSelector.select(MacroSdkSelectionInputs(null, sdkHome.toString(), null, null))

        assertEquals(MacroSdkOrigin.CANGJIE_HOME, selection.requireSelected().origin)
        assertEquals(cjc, DefaultMacroCompilerExecutableResolver.resolve(selection))
    }

    @Test
    fun defaultCjcResolverUsesSystemPropertyHomeWhenEnvironmentHomeIsAbsent() {
        val sdkHome = Files.createDirectories(tempDir.resolve("property-sdk"))
        val cjc = writeCjcExecutable(sdkHome)
        val selection = MacroSdkSelector.select(MacroSdkSelectionInputs(null, null, sdkHome.toString(), null))

        assertEquals(MacroSdkOrigin.CJC_HOME_PROPERTY, selection.requireSelected().origin)
        assertEquals(cjc, DefaultMacroCompilerExecutableResolver.resolve(selection))
    }

    @Test
    fun defaultCjcResolverUsesPathWhenNoSdkHomesAreConfigured() {
        val sdkHome = Files.createDirectories(tempDir.resolve("discovered-sdk"))
        val cjc = writeCjcExecutable(sdkHome)
        val selection = MacroSdkSelector.select(MacroSdkSelectionInputs(null, null, null, cjc.parent.toString()))

        assertEquals(MacroSdkOrigin.PATH, selection.requireSelected().origin)
        assertEquals(cjc, DefaultMacroCompilerExecutableResolver.resolve(selection))
    }

    @Test
    fun defaultCjcResolverUsesNewestUserHomeSdkWhenNoSdkIsOtherwiseSelected() {
        val userHome = Files.createDirectories(tempDir.resolve("home"))
        val olderSdk = Files.createDirectories(userHome.resolve("sdk/cangjie-sdk-1.0.4/cangjie"))
        val newerSdk = Files.createDirectories(userHome.resolve("sdk/cangjie-sdk-1.0.5/cangjie"))
        writeCjcExecutable(olderSdk)
        val cjc = writeCjcExecutable(newerSdk)
        val selection = MacroSdkSelector.select(MacroSdkSelectionInputs(null, null, null, null, userHome = userHome))

        assertEquals(cjc, DefaultMacroCompilerExecutableResolver.resolve(selection))
    }

    /**
     * 显式 SDK 无效时必须拒绝，不能使用另一个有效环境 SDK。
     */
    @Test
    fun defaultCjcResolverRejectsInvalidConfiguredSdkInsteadOfChangingToEnvironmentSdk() {
        val cangjieHome = Files.createDirectories(tempDir.resolve("cangjie-home"))
        writeCjcExecutable(cangjieHome)
        val selection = MacroSdkSelector.select(
            MacroSdkSelectionInputs(tempDir.resolve("missing-sdk").toString(), cangjieHome.toString(), null, null),
        )
        val error = assertThrows(IllegalStateException::class.java) {
            DefaultMacroCompilerExecutableResolver.resolve(selection)
        }
        assertTrue(error.message.orEmpty().contains("COMPILER_CONFIGURATION"))
    }

    /**
     * 无效 CANGJIE_HOME 不能被有效 cjc.home 静默替换。
     */
    @Test
    fun defaultCjcResolverRejectsInvalidEnvironmentHomeInsteadOfChangingToPropertySdk() {
        val cjcHome = Files.createDirectories(tempDir.resolve("cjc-home"))
        writeCjcExecutable(cjcHome)
        val selection = MacroSdkSelector.select(
            MacroSdkSelectionInputs(null, tempDir.resolve("missing-cangjie-home").toString(), cjcHome.toString(), null),
        )
        val error = assertThrows(IllegalStateException::class.java) {
            DefaultMacroCompilerExecutableResolver.resolve(selection)
        }
        assertTrue(error.message.orEmpty().contains("CANGJIE_HOME"))
    }

    /**
     * 无效系统属性 SDK 不能被 PATH 中的另一个安装替换。
     */
    @Test
    fun defaultCjcResolverRejectsInvalidPropertyHomeInsteadOfChangingToPathSdk() {
        val pathSdk = Files.createDirectories(tempDir.resolve("path-sdk"))
        val cjc = writeCjcExecutable(pathSdk)
        val selection = MacroSdkSelector.select(
            MacroSdkSelectionInputs(null, null, tempDir.resolve("missing-cjc-home").toString(), cjc.parent.toString()),
        )
        val error = assertThrows(IllegalStateException::class.java) {
            DefaultMacroCompilerExecutableResolver.resolve(selection)
        }
        assertTrue(error.message.orEmpty().contains("CJC_HOME_PROPERTY"))
    }

    /**
     * 已选择 SDK 缺少 cjc 时报告该组件缺失，不能重新发现安装。
     */
    @Test
    fun defaultCjcResolverRejectsSelectedSdkWithoutCompilerComponent() {
        val sdkHome = Files.createDirectories(tempDir.resolve("artifact-only-sdk"))
        val selection = MacroSdkSelector.select(
            MacroSdkSelectionInputs(sdkHome.toString(), null, null, null),
        )
        assertTrue(selection is MacroSdkSelection.Selected)
        val error = assertThrows(IllegalStateException::class.java) {
            DefaultMacroCompilerExecutableResolver.resolve(selection)
        }
        assertTrue(error.message.orEmpty().contains("Selected macro SDK has no cjc executable"))
        assertTrue(error.message.orEmpty().contains(sdkHome.toString()))
    }

    /**
     * 未选择 SDK 时 cjc resolver 明确报告配置缺失。
     */
    @Test
    fun defaultCjcResolverReportsMissingExecutableWhenNoSourceMatches() {
        val selection = MacroSdkSelector.select(MacroSdkSelectionInputs(null, null, null, null, userHome = null))
        assertEquals(MacroSdkSelection.Absent, selection)
        val error = assertThrows(IllegalStateException::class.java) {
            DefaultMacroCompilerExecutableResolver.resolve(selection)
        }
        assertTrue(error.message.orEmpty().contains("Macro SDK is not configured"))
    }

    /**
     * 验证显式宏 SDK 是唯一可用的 SDK，不能被进程级环境变量替换。
     */
    @Test
    fun defaultCjcResolverDoesNotReplaceConfiguredSdkWithEnvironmentSdk() {
        val configuredSdk = tempDir.resolve("configured-sdk-without-cjc")
        val cangjieHome = Files.createDirectories(tempDir.resolve("environment-sdk"))
        writeCjcExecutable(cangjieHome)

        val error = kotlin.runCatching {
            DefaultMacroCompilerExecutableResolver.resolve(
                MacroSdkSelector.select(
                    MacroSdkSelectionInputs(configuredSdk.toString(), cangjieHome.toString(), null, null, tempDir.resolve("home")),
                ),
            )
        }.exceptionOrNull()

        assertTrue(requireNotNull(error).message.orEmpty().contains(configuredSdk.toString()))
    }

    /**
     * 验证外部 cjc orchestrator 可从编译输出生成 artifact 包。
     */
    @Test
    fun externalCjcOrchestratorProducesArtifactPackageFromCompiledOutputs() {
        val sourceRoot = Files.createDirectories(tempDir.resolve("src").resolve("macros"))
        val outputDir = Files.createDirectories(tempDir.resolve("out"))
        val cjoPath = outputDir.resolve("macros.pkg.cjo")
        CjoPackageWriter.write(
            cjoPath,
            CjoPackageMetadata(
                fullPackageName = "macros.pkg",
                moduleName = "macros",
                kind = PackageKind.Macro,
                declarations = macroCjoTestDeclarations(listOf("Generated")),
            ),
        )
        val dylib = outputDir.resolve("lib-macro_macros.pkg.${dynamicLibraryExtension()}")
        Files.write(dylib, byteArrayOf(1, 2, 3))
        val depRoot = Files.createDirectories(tempDir.resolve("deps"))
        val depBchir = depRoot.resolve("std.core.bchir")
        Files.write(depBchir, byteArrayOf(9, 9))

        val orchestrator = ExternalCjcMacroPackageCompilationOrchestrator(
            executableResolver = MacroCompilerExecutableResolver { Path.of("C:/sdk/bin/cjc.exe") },
            commandRunner = MacroCompilerCommandRunner {
                MacroCompilerCommandResult(exitCode = 0, stdout = "ok", stderr = "")
            },
        )

        val result = orchestrator.compileMacroPackages(
            requests = listOf(
                MacroSourcePackageCompilationRequest(
                    packageFqName = FqName("macros.pkg"),
                    sourceRoots = listOf(sourceRoot.toString()),
                    importPaths = listOf(depRoot.toString()),
                    outputDirectory = outputDir.toString(),
                    compileInvocationId = "compile-macros.pkg",
                ),
            ),
            context = MacroPackageCompilationContext(
                configuration = CompilerConfiguration(),
                executorAbiVersion = "executor-abi-v1",
                cacheContext = MacroCompilationCacheContext(),
            ),
        )

        assertTrue(result.diagnostics.isEmpty(), "Unexpected diagnostics: ${result.diagnostics}")
        val artifact = result.artifactPackages.single()
        assertEquals(FqName("macros.pkg"), artifact.packageFqName)
        assertEquals(cjoPath.toString(), artifact.cjoPath)
        assertEquals(dylib.toString(), artifact.dynamicLibPath)
        assertEquals(listOf(depBchir.toString()), artifact.dependenciesBchirPaths)
        assertEquals("executor-abi-v1", artifact.abiVersion)
        assertEquals(MacroArtifactPackage.Origin.ORCHESTRATION, artifact.origin)
        assertEquals("compile-macros.pkg", artifact.compileInvocationId)
    }

    /**
     * 验证同一源码输入复用不可变输出目录，源码变化后使用新的宏库路径重新编译。
     */
    @Test
    fun externalCjcOrchestratorReusesContentAddressedDefaultOutput() {
        val sourceRoot = Files.createDirectories(tempDir.resolve("src").resolve("macros"))
        val sourceFile = sourceRoot.resolve("macros.cj")
        Files.writeString(sourceFile, "macro package macros.pkg\n")
        val commandCalls = AtomicInteger()
        val orchestrator = ExternalCjcMacroPackageCompilationOrchestrator(
            executableResolver = MacroCompilerExecutableResolver { Path.of("C:/sdk/bin/cjc.exe") },
            commandRunner = MacroCompilerCommandRunner { command ->
                commandCalls.incrementAndGet()
                writeCompiledMacroArtifact(command.workingDirectory.toPath(), "macros.pkg")
                MacroCompilerCommandResult(exitCode = 0, stdout = "ok", stderr = "")
            },
        )
        val request = MacroSourcePackageCompilationRequest(
            packageFqName = FqName("macros.pkg"),
            sourceRoots = listOf(sourceRoot.toString()),
        )
        val context = MacroPackageCompilationContext(
            configuration = CompilerConfiguration(),
            executorAbiVersion = "executor-abi-v1",
            cacheContext = MacroCompilationCacheContext(),
        )

        val first = orchestrator.compileMacroPackages(listOf(request), context)
        val second = orchestrator.compileMacroPackages(listOf(request), context)

        assertTrue(first.diagnostics.isEmpty(), "Unexpected diagnostics: ${first.diagnostics}")
        assertTrue(second.diagnostics.isEmpty(), "Unexpected diagnostics: ${second.diagnostics}")
        assertEquals(1, commandCalls.get())
        assertEquals(first.artifactPackages.single().dynamicLibPath, second.artifactPackages.single().dynamicLibPath)

        Files.writeString(sourceFile, "macro package macros.pkg\n// changed\n")
        val changed = orchestrator.compileMacroPackages(listOf(request), context)

        assertTrue(changed.diagnostics.isEmpty(), "Unexpected diagnostics: ${changed.diagnostics}")
        assertEquals(2, commandCalls.get())
        assertTrue(first.artifactPackages.single().dynamicLibPath != changed.artifactPackages.single().dynamicLibPath)
    }

    /**
     * 验证 Windows 下项目输出路径过长时会使用短的内容寻址缓存根目录。
     */
    @Test
    fun externalCjcOrchestratorUsesCompactCacheForLongWindowsProjectPath() {
        assumeTrue(System.getProperty("os.name").startsWith("Windows", ignoreCase = true))

        val sourceRoot = Files.createDirectories(
            tempDir.resolve("macro-project-${"x".repeat(90)}")
                .resolve("src")
                .resolve("macros"),
        )
        Files.writeString(sourceRoot.resolve("macros.cj"), "macro package macros.pkg\n")
        var capturedCommand: MacroCompilerCommand? = null
        val orchestrator = ExternalCjcMacroPackageCompilationOrchestrator(
            executableResolver = MacroCompilerExecutableResolver { Path.of("C:/sdk/bin/cjc.exe") },
            commandRunner = MacroCompilerCommandRunner { command ->
                capturedCommand = command
                writeCompiledMacroArtifact(command.workingDirectory.toPath(), "macros.pkg")
                MacroCompilerCommandResult(exitCode = 0, stdout = "ok", stderr = "")
            },
        )

        val result = orchestrator.compileMacroPackages(
            requests = listOf(
                MacroSourcePackageCompilationRequest(
                    packageFqName = FqName("macros.pkg"),
                    sourceRoots = listOf(sourceRoot.toString()),
                ),
            ),
            context = MacroPackageCompilationContext(
                configuration = CompilerConfiguration(),
                executorAbiVersion = "executor-abi-v1",
                cacheContext = MacroCompilationCacheContext(),
            ),
        )

        assertTrue(result.diagnostics.isEmpty(), "Unexpected diagnostics: ${result.diagnostics}")
        val outputDirectory = requireNotNull(capturedCommand).workingDirectory.toPath().toAbsolutePath().normalize()
        assertTrue(outputDirectory.startsWith(Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().normalize()))
        assertTrue(outputDirectory.toString().length <= 180, "cjc output directory is too long: $outputDirectory")
    }

    /**
     * 验证 orchestrator 会通过 CANGJIE_LIBRARY 环境变量传递 classpath。
     */
    @Test
    fun externalCjcOrchestratorPassesSdkEnvironmentAndClasspath() {
        val sourceRoot = Files.createDirectories(tempDir.resolve("src").resolve("macros"))
        val outputDir = Files.createDirectories(tempDir.resolve("out"))
        val classpathA = Files.createDirectories(tempDir.resolve("classpath-a"))
        val classpathB = Files.createDirectories(tempDir.resolve("classpath-b"))
        writeCompiledMacroArtifact(outputDir, "macros.pkg")
        val selectedSdkEnvironment = mapOf(
            "CANGJIE_HOME" to tempDir.resolve("selected-sdk").toString(),
            "PATH" to "${tempDir.resolve("selected-sdk").resolve("bin")}${File.pathSeparator}inherited-path",
        )

        var capturedCommand: MacroCompilerCommand? = null
        val orchestrator = ExternalCjcMacroPackageCompilationOrchestrator(
            executableResolver = MacroCompilerExecutableResolver { Path.of("C:/sdk/bin/cjc.exe") },
            commandRunner = MacroCompilerCommandRunner { command ->
                capturedCommand = command
                MacroCompilerCommandResult(exitCode = 0, stdout = "ok", stderr = "")
            },
        )

        val result = orchestrator.compileMacroPackages(
            requests = listOf(
                MacroSourcePackageCompilationRequest(
                    packageFqName = FqName("macros.pkg"),
                    sourceRoots = listOf(sourceRoot.toString()),
                    classpath = listOf(classpathA.toString(), classpathB.toString(), classpathA.toString()),
                    outputDirectory = outputDir.toString(),
                ),
            ),
            context = MacroPackageCompilationContext(
                configuration = CompilerConfiguration().apply {
                    macroCompilerEnvironment = selectedSdkEnvironment
                },
                executorAbiVersion = "executor-abi-v1",
                cacheContext = MacroCompilationCacheContext(),
                sdkSelection = MacroSdkSelection.Absent,
            ),
        )

        assertTrue(result.diagnostics.isEmpty(), "Unexpected diagnostics: ${result.diagnostics}")
        val command = requireNotNull(capturedCommand)
        assertEquals(
            listOf("-p", sourceRoot.toAbsolutePath().normalize().toString(), "--compile-macro"),
            command.arguments.drop(1),
        )
        assertEquals(outputDir.toFile().absoluteFile, command.workingDirectory)
        assertTrue("-o" !in command.arguments)
        assertEquals(selectedSdkEnvironment, command.environment.filterKeys(selectedSdkEnvironment::containsKey))
        assertEquals(
            listOf(classpathA.toString(), classpathB.toString()).joinToString(File.pathSeparator),
            command.environment["CANGJIE_LIBRARY"],
        )
    }

    /**
     * 验证外部 cjc 非零退出会生成编译失败诊断并持久化输出。
     */
    @Test
    fun externalCjcOrchestratorReturnsCompileFailedDiagnosticWithPersistedOutputReference() {
        val sourceRoot = Files.createDirectories(tempDir.resolve("src").resolve("broken"))
        val outputDir = Files.createDirectories(tempDir.resolve("broken-out"))
        var commandCalls = 0
        val orchestrator =
            ExternalCjcMacroPackageCompilationOrchestrator(
                executableResolver = MacroCompilerExecutableResolver { Path.of("C:/sdk/bin/cjc.exe") },
                commandRunner =
                    MacroCompilerCommandRunner {
                        commandCalls++
                        MacroCompilerCommandResult(exitCode = 1, stdout = "", stderr = "macro compilation failed")
                    },
            )

        val result =
            orchestrator.compileMacroPackages(
                requests =
                    listOf(
                        MacroSourcePackageCompilationRequest(
                            packageFqName = FqName("broken.pkg"),
                            sourceRoots = listOf(sourceRoot.toString()),
                            outputDirectory = outputDir.toString(),
                            compileInvocationId = "compile-broken.pkg",
                        ),
                    ),
                context =
                    MacroPackageCompilationContext(
                        configuration = CompilerConfiguration(),
                        executorAbiVersion = "executor-abi-v1",
                        cacheContext = MacroCompilationCacheContext(),
                    ),
            )

        assertEquals(1, commandCalls)
        assertTrue(result.artifactPackages.isEmpty())
        val diagnostic = result.diagnostics.single()
        assertEquals(MacroConstructionDiagnostic.Kind.MACRO_DEPENDENCY_COMPILE_FAILED, diagnostic.kind)
        assertEquals("compile-broken.pkg", diagnostic.compileInvocationId)
        assertTrue(diagnostic.message.contains("exit code 1"))
        val diagnosticsRef = requireNotNull(diagnostic.sourceDiagnosticsRef)
        assertTrue(Files.exists(Path.of(diagnosticsRef)))
        val storedOutput = Files.readString(Path.of(diagnosticsRef))
        assertTrue(storedOutput.contains("macro compilation failed"))
    }

    /**
     * 验证空 source root 和多 source root 在调用命令前被拒绝。
     */
    @Test
    fun externalCjcOrchestratorRejectsEmptyAndMultipleSourceRootsBeforeCommandInvocation() {
        var commandCalls = 0
        val orchestrator = ExternalCjcMacroPackageCompilationOrchestrator(
            executableResolver = MacroCompilerExecutableResolver { Path.of("C:/sdk/bin/cjc.exe") },
            commandRunner = MacroCompilerCommandRunner {
                commandCalls++
                error("Invalid source roots must be reported before cjc command invocation")
            },
        )

        val result = orchestrator.compileMacroPackages(
            requests = listOf(
                MacroSourcePackageCompilationRequest(
                    packageFqName = FqName("empty.pkg"),
                    sourceRoots = emptyList(),
                    compileInvocationId = "compile-empty.pkg",
                ),
                MacroSourcePackageCompilationRequest(
                    packageFqName = FqName("multi.pkg"),
                    sourceRoots = listOf("src/one", "src/two"),
                    compileInvocationId = "compile-multi.pkg",
                ),
            ),
            context = MacroPackageCompilationContext(
                configuration = CompilerConfiguration(),
                executorAbiVersion = "executor-abi-v1",
                cacheContext = MacroCompilationCacheContext(),
            ),
        )

        assertEquals(0, commandCalls)
        assertTrue(result.artifactPackages.isEmpty())
        assertTrue(result.artifactSearchPaths.isEmpty())
        assertEquals(2, result.diagnostics.size)
        assertEquals(
            listOf("compile-empty.pkg", "compile-multi.pkg"),
            result.diagnostics.map { it.compileInvocationId })
        assertTrue(result.diagnostics[0].message.contains("has no source roots"))
        assertTrue(result.diagnostics[1].message.contains("exactly one package source root"))
    }

    /**
     * 验证 command runner 抛出的异常会被记录为诊断并持久化堆栈。
     */
    @Test
    fun externalCjcOrchestratorPersistsCommandRunnerExceptionDiagnostic() {
        val sourceRoot = Files.createDirectories(tempDir.resolve("src").resolve("throwing"))
        val outputDir = Files.createDirectories(tempDir.resolve("throwing-out"))
        var commandCalls = 0
        val orchestrator =
            ExternalCjcMacroPackageCompilationOrchestrator(
                executableResolver = MacroCompilerExecutableResolver { Path.of("C:/sdk/bin/cjc.exe") },
                commandRunner =
                    MacroCompilerCommandRunner {
                        commandCalls++
                        throw IllegalStateException("runner exploded")
                    },
            )

        val result =
            orchestrator.compileMacroPackages(
                requests =
                    listOf(
                        MacroSourcePackageCompilationRequest(
                            packageFqName = FqName("throwing.pkg"),
                            sourceRoots = listOf(sourceRoot.toString()),
                            outputDirectory = outputDir.toString(),
                            compileInvocationId = "compile-throwing.pkg",
                        ),
                    ),
                context =
                    MacroPackageCompilationContext(
                        configuration = CompilerConfiguration(),
                        executorAbiVersion = "executor-abi-v1",
                        cacheContext = MacroCompilationCacheContext(),
                    ),
            )

        assertEquals(1, commandCalls)
        assertTrue(result.artifactPackages.isEmpty())
        val diagnostic = result.diagnostics.single()
        assertEquals(MacroConstructionDiagnostic.Kind.MACRO_DEPENDENCY_COMPILE_FAILED, diagnostic.kind)
        assertEquals("compile-throwing.pkg", diagnostic.compileInvocationId)
        assertTrue(diagnostic.message.contains("invocation failed before completion"))
        assertTrue(diagnostic.message.contains("runner exploded"))
        val diagnosticsRef = requireNotNull(diagnostic.sourceDiagnosticsRef)
        assertTrue(Files.exists(Path.of(diagnosticsRef)))
        val storedOutput = Files.readString(Path.of(diagnosticsRef))
        assertTrue(storedOutput.contains("runner exploded"))
    }

    /**
     * 验证命令成功但缺少 artifact 文件时报告编译失败诊断。
     */
    @Test
    fun externalCjcOrchestratorReportsSuccessfulInvocationWithMissingArtifacts() {
        val sourceRoot = Files.createDirectories(tempDir.resolve("src").resolve("missing-artifact"))
        val outputDir = Files.createDirectories(tempDir.resolve("missing-artifact-out"))
        var commandCalls = 0
        val orchestrator =
            ExternalCjcMacroPackageCompilationOrchestrator(
                executableResolver = MacroCompilerExecutableResolver { Path.of("C:/sdk/bin/cjc.exe") },
                commandRunner =
                    MacroCompilerCommandRunner {
                        commandCalls++
                        MacroCompilerCommandResult(exitCode = 0, stdout = "compiled", stderr = "")
                    },
            )

        val result =
            orchestrator.compileMacroPackages(
                requests =
                    listOf(
                        MacroSourcePackageCompilationRequest(
                            packageFqName = FqName("missing.pkg"),
                            sourceRoots = listOf(sourceRoot.toString()),
                            outputDirectory = outputDir.toString(),
                            compileInvocationId = "compile-missing.pkg",
                        ),
                    ),
                context =
                    MacroPackageCompilationContext(
                        configuration = CompilerConfiguration(),
                        executorAbiVersion = "executor-abi-v1",
                        cacheContext = MacroCompilationCacheContext(),
                    ),
            )

        assertEquals(1, commandCalls)
        assertTrue(result.artifactPackages.isEmpty())
        assertTrue(result.artifactSearchPaths.isEmpty())
        val diagnostic = result.diagnostics.single()
        assertEquals(MacroConstructionDiagnostic.Kind.MACRO_DEPENDENCY_COMPILE_FAILED, diagnostic.kind)
        assertEquals("compile-missing.pkg", diagnostic.compileInvocationId)
        assertTrue(diagnostic.message.contains("compilation succeeded but required artifact files were not found"))
        val diagnosticsRef = requireNotNull(diagnostic.sourceDiagnosticsRef)
        assertTrue(Files.exists(Path.of(diagnosticsRef)))
        assertTrue(Files.readString(Path.of(diagnosticsRef)).contains("compiled"))
    }

    /**
     * 同时 `import std.collection.*` 与 `import app.macros.*` 并调用 `@EmitMarker(arg)` 时，
     * 必须优先指向已知同项目宏包，不能把非宏标准库包 `std.collection` 当成宏包产物。
     */
    @Test
    fun wildcardMacroCallPrefersKnownMacroPackageOverStdCollection() {
        val macroFile =
            tempDir.resolve("src/macros/emit.cj").toFile().apply {
                parentFile.mkdirs()
                writeText("macro package app.macros\n")
            }
        val fixture =
            macroDemandFixture(
                imports =
                    listOf(
                        macroImport("std.collection", isAllUnder = true),
                        macroImport("app.macros", isAllUnder = true),
                    ),
                surface = macroSurface("EmitMarker"),
                extraFiles = listOf(macroPackageFile("app.macros", macroFile)),
            )

        val classification = MacroDemandClassification.create(fixture.pre)
        assertEquals(
            setOf(FqName("app.macros")),
            classification.preArtifactSnapshot.externalPackageDemandSurfaces.keys,
        )
    }

    /**
     * 宏包来自外部且同时存在 `import std.collection.*` 与 `import ext.macros.*` 时，
     * 应跳过已知非宏的普通 `std.collection` 包，避免误报 `std.collection is not a macro package artifact`。
     */
    @Test
    fun wildcardMacroCallSkipsKnownNonMacroStdlibPackageForExternalMacroPackage() {
        val fixture =
            macroDemandFixture(
                imports =
                    listOf(
                        macroImport("std.collection", isAllUnder = true),
                        macroImport("ext.macros", isAllUnder = true),
                    ),
                surface = macroSurface("EmitMarker"),
            )

        val classification = MacroDemandClassification.create(fixture.pre)
        assertEquals(
            setOf(FqName("ext.macros")),
            classification.preArtifactSnapshot.externalPackageDemandSurfaces.keys,
        )
    }

    /**
     * 宏包 demand 测试夹具。
     */
    private data class MacroDemandFixture(
        /**
         * 预宏 raw 构建结果。
         */
        val pre: org.cangnova.cangjie.cfir.resolve.providers.macro.PreMacroRawBuildResult,
    )

    /**
     * 构造带 import 和宏 surface 的 demand fixture。
     */
    private fun macroDemandFixture(
        imports: List<CfirImport>,
        surface: MacroSurface,
        extraFiles: List<CfirFile> = emptyList(),
    ): MacroDemandFixture {
        val session = object : CfirSession(CfirSession.Kind.Source) {}
        val moduleData = CfirSourceModuleData(
            name = Name.identifier("test"),
            dependencies = emptyList(),
            refinementDependencies = emptyList(),
            targetPlatform = CangJiePlatforms.defaultCangJiePlatform,
            platform = CfirPlatform.DEFAULT,
        ).also {
            it.bindSession(session)
            session.register(org.cangnova.cangjie.cfir.common.CfirModuleData::class, it)
        }
        val file = buildFile {
            source = null
            this.moduleData = moduleData
            resolvePhase = CfirResolvePhase.RAW_CFIR
            origin = CfirDeclarationOrigin.Library
            attributes = CfirDeclarationAttributes.EMPTY
            symbol = CfirFileSymbol()
            name = "sample.cj"
            sourceFile = null
            packageDirective = buildPackageDirective {
                source = null
                packageFqName = FqName("app")
                isMacroPackage = false
            }
            this.imports += imports
            sourceFileLinesMapping = null
        }
        return MacroDemandFixture(
            pre = buildPreMacroRawFiles(
                session,
                listOf(PreMacroCfirFile(file, listOf(surface), CfirAnnotationMetadataBuilder())) +
                    extraFiles.map { extraFile ->
                        extraFile.moduleData.bindSession(session)
                        PreMacroCfirFile(extraFile, annotationMetadata = CfirAnnotationMetadataBuilder())
                    },
            ),
        )
    }

    /**
     * 构造同项目宏包源文件对应的 CFIR 文件。
     */
    private fun macroPackageFile(packageFqName: String, file: File): CfirFile = buildFile {
        source = null
        moduleData = CfirSourceModuleData(
            name = Name.identifier("test"),
            dependencies = emptyList(),
            refinementDependencies = emptyList(),
            targetPlatform = CangJiePlatforms.defaultCangJiePlatform,
            platform = CfirPlatform.DEFAULT,
        )
        resolvePhase = CfirResolvePhase.RAW_CFIR
        origin = CfirDeclarationOrigin.Library
        attributes = CfirDeclarationAttributes.EMPTY
        symbol = CfirFileSymbol()
        name = file.name
        sourceFile = CjIoFileSourceFile(file)
        packageDirective = buildPackageDirective {
            source = null
            this.packageFqName = FqName(packageFqName)
            isMacroPackage = true
        }
        sourceFileLinesMapping = null
    }

    /**
     * 构造测试用宏 import。
     */
    private fun macroImport(fqName: String, isAllUnder: Boolean = false, alias: String? = null): CfirImport =
        buildImport {
            source = null
            importedFqName = FqName(fqName)
            this.isAllUnder = isAllUnder
            aliasName = alias?.let(Name::identifier)
            aliasSource = null
        }

    /**
     * 构造测试用表达式宏 surface。
     * qualifiedName 参数就是 capturedRawSyntax 中的源码拼写。
     */
    private fun macroSurface(qualifiedName: String): MacroSurfaceExpr = MacroSurfaceExpr(
        surfaceId = 1,
        qualifiedName = FqName(qualifiedName),
        isQualifiedName = '.' in qualifiedName,
        kind = MacroSurface.Kind.PLAIN,
        parsingFacts = org.cangnova.cangjie.parsing.MacroParsingFacts(
            org.cangnova.cangjie.parsing.MacroParsingScope.Expression(
                org.cangnova.cangjie.parsing.CjExprKind.UNKNOWN_EXPR,
            ),
            org.cangnova.cangjie.parsing.CjMacroFragmentParent.OTHER,
            null,
        ),
        hasParenthesis = true,
        attrTokens = emptyList(),
        hasAttr = false,
        inputTokens = listOf(MacroSurfaceToken("arg", 0, 3)),
        sourceRange = null,
        scopeContext = MacroSurfaceScopeContext(
            packageFqName = FqName("app"),
            sourceModuleName = BuiltInAnnotationRegistry.sourceModuleName(FqName("app")),
            enclosingClassFqName = null,
            enclosingFunctionName = null,
        ),
        modifiers = emptyList(),
        carriedAnnotations = emptyList(),
        capturedRawSyntax = "@$qualifiedName(arg)",
        containerContext = MacroSurfaceContainerContext(
            outerDeclarationKind = MacroSurfaceContainerContext.OuterDeclarationKind.FUNCTION_BODY,
            isInsidePrimaryConstructor = false,
            isInsideEnumBody = false,
            isInsideBlock = true,
        ),
        replaceHandle = CfirReplaceHandle(1, topLevelMacroOwnerSnapshot(FqName("app"))),
    )

    /**
     * 写入一组可被 locator/resolver 识别的已编译宏 artifact 文件。
     */
    private fun writeCompiledMacroArtifact(
        outputDir: Path,
        packageFqName: String,
        cjoPackageFqName: String = packageFqName,
        kind: UByte = PackageKind.Macro,
        declarations: List<String> = listOf("Generated"),
        macroNames: Set<String> = declarations.toSet(),
    ) {
        CjoPackageWriter.write(
            outputDir.resolve("$packageFqName.cjo"),
            CjoPackageMetadata(
                fullPackageName = cjoPackageFqName,
                moduleName = "macros",
                kind = kind,
                declarations = macroCjoTestDeclarations(declarations, macroNames),
            ),
        )
        Files.write(
            outputDir.resolve("lib-macro_${toCjoFileName(FqName(packageFqName))}.${dynamicLibraryExtension()}"),
            byteArrayOf(1, 2, 3),
        )
    }

    /**
     * 写入测试用 cjc 可执行文件占位。
     */
    private fun writeCjcExecutable(root: Path): Path {
        val executableName =
            if (System.getProperty("os.name").contains("Windows", ignoreCase = true)) "cjc.exe" else "cjc"
        val binDirectory = root.resolve("bin")
        val cjc = binDirectory.resolve(executableName)
        Files.createDirectories(cjc.parent)
        Files.write(cjc, byteArrayOf(1, 2, 3))
        return cjc
    }

    /**
     * 从 pre-macro 结果调用 artifact 准备入口。
     */
    private fun prepareMacroArtifactDefinitionsForPreResults(
        configuration: CompilerConfiguration,
        preResults: List<PreMacroRawBuildResult>,
    ): MacroExpansionArtifactPreparationResult =
        prepareMacroArtifactDefinitionsForExpansion(
            configuration,
            preResults.map(MacroDemandClassification::create),
        )
}
