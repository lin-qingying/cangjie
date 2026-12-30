package org.cangnova.cangjie.frontend.pipeline

import PackageFormat.PackageKind
import org.cangnova.cangjie.annotations.BuiltInAnnotationRegistry
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroConstructionDiagnostic
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroDefinitionEntry
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroResolution
import org.cangnova.cangjie.cfir.serialization.cjo.CjoFunctionBodyInfo
import org.cangnova.cangjie.cfir.serialization.cjo.CjoFunctionInfo
import org.cangnova.cangjie.cfir.serialization.cjo.CjoPackageDeclaration
import org.cangnova.cangjie.cfir.serialization.cjo.CjoPackageFileImports
import org.cangnova.cangjie.cfir.serialization.cjo.CjoPackageImport
import org.cangnova.cangjie.cfir.serialization.cjo.CjoPackageMetadata
import org.cangnova.cangjie.cfir.serialization.cjo.CjoPackageWriter
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * 覆盖宏 artifact resolver 的文件校验、定义投影和缓存签名规则。
 */
class MacroArtifactResolverTest {
    /**
     * 每个测试独占的 artifact 临时目录。
     */
    @TempDir
    lateinit var tempDir: Path

    /**
     * 验证合法宏 artifact 会按导出名称生成 artifact 宏定义。
     */
    @Test
    fun explicitArtifactOwnsItsMetadataWhenAnAdjacentFileHasTheSamePackage() {
        writeCjo("a-shadow.cjo", "macros.pkg", PackageKind.Macro, listOf("Shadow"))
        val selectedCjo = writeCjo("selected.cjo", "macros.pkg", PackageKind.Macro, listOf("Selected"))
        val result =
            MacroArtifactResolver().resolve(
                packages = listOf(artifact("macros.pkg", selectedCjo, writeFile("selected.dll"))),
                searchRoots = listOf(tempDir.toString()),
            )
        assertTrue(result.diagnostics.isEmpty(), result.diagnostics.toString())
        assertEquals(listOf(Name.identifier("Selected")), result.definitions.map { it.name })
        assertTrue(result.definitions.all { it.executableFqName == FqName("macros.pkg.Selected") })
    }

    /** 验证合法宏 artifact 会按导出名称生成 artifact 宏定义。 */
    @Test
    fun validMacroArtifactEmitsArtifactDefinitionsWithDynamicLibraryAndAbi() {
        val cjo = writeCjo("macro.cjo", "macros.pkg", PackageKind.Macro, listOf("Beta", "Alpha"))
        val dylib = writeFile("macro.dll")
        val bchir = writeFile("dep.bchir")

        val result = MacroArtifactResolver().resolve(
            listOf(
                artifact(
                    packageFqName = "macros.pkg",
                    cjoPath = cjo,
                    dynamicLibPath = dylib,
                    dependenciesBchirPaths = listOf(bchir),
                    abiVersion = "macro-abi-v1",
                )
            )
        )

        assertTrue(result.diagnostics.isEmpty(), "Unexpected diagnostics: ${result.diagnostics}")
        assertEquals(listOf("Alpha", "Beta"), result.definitions.map { it.name.asString() })
        assertTrue(result.definitions.all { it.source == MacroDefinitionEntry.Source.MACRO_ARTIFACT })
        assertTrue(result.definitions.all { it.libPath == dylib.toString() })
        assertTrue(result.definitions.all { it.executorAbi == "macro-abi-v1" })
        assertTrue(result.definitions.all { !it.artifactSignature.isNullOrBlank() })
        assertTrue(result.definitions.all { !it.cjoHash.isNullOrBlank() })
        assertTrue(result.definitions.all { !it.dynamicLibHash.isNullOrBlank() })
        assertTrue(result.definitions.all { !it.dependenciesArtifactHash.isNullOrBlank() })
        assertTrue(result.definitions.all { it.resolverAlgorithmVersion == MacroArtifactResolver.ALGORITHM_VERSION })
    }

    /**
     * 验证 orchestration 提供的显式 artifact 签名会原样进入定义。
     */
    @Test
    fun explicitArtifactSignatureIsPreservedForCacheKey() {
        val cjo = writeCjo("macro.cjo", "macros.pkg", PackageKind.Macro, listOf("Generated"))
        val dylib = writeFile("macro.dll")

        val result = MacroArtifactResolver().resolve(
            listOf(
                artifact(
                    packageFqName = "macros.pkg",
                    cjoPath = cjo,
                    dynamicLibPath = dylib,
                    signature = "orchestration-signature",
                )
            )
        )

        assertEquals("orchestration-signature", result.definitions.single().artifactSignature)
    }

    /**
     * 验证缺失 `.cjo`、动态库和 BCHIR 时产生结构化诊断且不生成定义。
     */
    @Test
    fun missingArtifactFilesReportStructuredDiagnosticsAndEmitNoDefinitions() {
        val missingCjo = tempDir.resolve("missing.cjo")
        val missingDylib = tempDir.resolve("missing.dll")
        val missingBchir = tempDir.resolve("missing.bchir")

        val result = MacroArtifactResolver().resolve(
            listOf(
                artifact(
                    packageFqName = "macros.pkg",
                    cjoPath = missingCjo,
                    dynamicLibPath = missingDylib,
                    dependenciesBchirPaths = listOf(missingBchir),
                )
            )
        )

        assertTrue(result.definitions.isEmpty())
        assertEquals(
            setOf(
                MacroConstructionDiagnostic.Kind.MACRO_UNDEFINED_PACKAGE,
                MacroConstructionDiagnostic.Kind.MACRO_CANNOT_OPEN_LIB,
                MacroConstructionDiagnostic.Kind.MACRO_CANNOT_FIND_DEPENDENCY_BCHIR,
            ),
            result.diagnostics.mapTo(mutableSetOf()) { it.kind },
        )
        assertTrue(result.diagnostics.all { it.diagnosticOrigin == MacroConstructionDiagnostic.Origin.ARTIFACT_RESOLVER })
    }

    /**
     * 验证 orchestration artifact 失败诊断保留 invocation 和原始诊断引用。
     */
    @Test
    fun orchestrationArtifactFailureKeepsCompileInvocationDiagnosticsReference() {
        val result = MacroArtifactResolver().resolve(
            listOf(
                artifact(
                    packageFqName = "macros.pkg",
                    cjoPath = tempDir.resolve("missing.cjo"),
                    dynamicLibPath = tempDir.resolve("missing.dll"),
                    compileInvocationId = "compile-macros.pkg",
                    sourceDiagnosticsRef = "diagnostics://macros.pkg",
                    origin = MacroArtifactPackage.Origin.ORCHESTRATION,
                )
            )
        )

        assertTrue(result.definitions.isEmpty())
        assertTrue(result.diagnostics.isNotEmpty())
        assertTrue(result.diagnostics.all { it.compileInvocationId == "compile-macros.pkg" })
        assertTrue(result.diagnostics.all { it.sourceDiagnosticsRef == "diagnostics://macros.pkg" })
    }

    /**
     * 验证普通包和空宏包都会被拒绝为宏定义错误。
     */
    @Test
    fun nonMacroPackageAndEmptyMacroPackageAreRejectedAsMacroDefinitionErrors() {
        val normalCjo = writeCjo("normal.cjo", "macros.normal", PackageKind.Normal, listOf("NotMacro"), macroNames = emptySet())
        val emptyMacroCjo = writeCjo("empty.cjo", "macros.empty", PackageKind.Macro, emptyList())
        val dylib = writeFile("macro.dll")

        val result = MacroArtifactResolver().resolve(
            listOf(
                artifact("macros.normal", normalCjo, dylib),
                artifact("macros.empty", emptyMacroCjo, dylib),
            )
        )

        assertTrue(result.definitions.isEmpty())
        assertEquals(
            listOf(
                MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION,
                MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION,
            ),
            result.diagnostics.map { it.kind },
        )
    }

    /**
     * 验证 `.cjo` 内包名与期望包名不一致时报 undefined package。
     */
    @Test
    fun packageNameMismatchReportsUndefinedPackageAndSkipsDefinitions() {
        val cjo = writeCjo("macro.cjo", "actual.pkg", PackageKind.Macro, listOf("Generated"))
        val dylib = writeFile("macro.dll")

        val result = MacroArtifactResolver().resolve(
            listOf(artifact("expected.pkg", cjo, dylib))
        )

        assertTrue(result.definitions.isEmpty())
        assertEquals(MacroConstructionDiagnostic.Kind.MACRO_UNDEFINED_PACKAGE, result.diagnostics.single().kind)
        assertEquals(FqName("expected.pkg"), result.diagnostics.single().artifactPackage)
        assertEquals(cjo.toString(), result.diagnostics.single().artifactPath)
    }

    /**
     * 验证 artifact ABI 与 executor ABI 不一致时拒绝定义。
     */
    @Test
    fun abiMismatchReportsArtifactErrorAndSkipsDefinitions() {
        val cjo = writeCjo("macro.cjo", "macros.pkg", PackageKind.Macro, listOf("Generated"))
        val dylib = writeFile("macro.dll")

        val result = MacroArtifactResolver().resolve(
            packages = listOf(
                artifact(
                    packageFqName = "macros.pkg",
                    cjoPath = cjo,
                    dynamicLibPath = dylib,
                    abiVersion = "artifact-abi-v2",
                )
            ),
            expectedExecutorAbiVersion = "executor-abi-v1",
        )

        assertTrue(result.definitions.isEmpty())
        val diagnostic = result.diagnostics.single()
        assertEquals(MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION, diagnostic.kind)
        assertEquals(MacroConstructionDiagnostic.Origin.ARTIFACT_RESOLVER, diagnostic.diagnosticOrigin)
        assertTrue(
            diagnostic.message.contains("artifact-abi-v2") &&
                diagnostic.message.contains("executor-abi-v1"),
            "ABI mismatch diagnostic must include both artifact and executor ABI: ${diagnostic.message}",
        )
    }

    /**
     * 验证 public import 重导出的宏定义可见且使用真实 executable artifact。
     */
    @Test
    fun publicImportReexportedMacroDefinitionsAreVisibleToResolver() {
        val executablePackage = "upstream.deriving"
        writeCjo(
            "${toCjoFileName(FqName(executablePackage))}.cjo",
            executablePackage,
            PackageKind.Macro,
            listOf("Derive"),
        )
        val executableDylib = writeFile("lib-macro_${toCjoFileName(FqName(executablePackage))}.${dynamicLibraryExtension()}")
        val facadeCjo = writeCjo(
            name = "facade.cjo",
            packageFqName = "a",
            kind = PackageKind.Macro,
            callableNames = emptyList(),
            fileImports = listOf(
                CjoPackageFileImports(
                    listOf(
                        CjoPackageImport(
                            prefixPaths = listOf("upstream", "deriving"),
                            identifier = "Derive",
                            isDecl = true,
                            withImplicitExport = true,
                        ),
                    ),
                ),
            ),
        )
        val dylib = writeFile("macro.dll")

        val result = MacroArtifactResolver().resolve(
            packages = listOf(artifact("a", facadeCjo, dylib)),
            searchRoots = listOf(tempDir.toString()),
        )

        assertTrue(result.diagnostics.isEmpty(), "Unexpected diagnostics: ${result.diagnostics}")
        assertEquals(listOf("Derive"), result.definitions.map { it.name.asString() })
        assertEquals(FqName("a"), result.definitions.single().packageFqName)
        assertEquals(FqName(executablePackage), result.definitions.single().executablePackageFqName)
        assertEquals("Derive", result.definitions.single().executableName.asString())
        assertEquals(executableDylib.toString(), result.definitions.single().libPath)
    }

    /**
     * 受控夹具验证标准宏包门面重导出真实宏包定义时，使用绑定执行 owner 的库；不声称 SDK 发行包含此导入边。
     */
    @Test
    fun sdkMacroFacadeUsesExecutableOwnerRuntimeLibrary() {
        val sdkHome = tempDir.resolve("sdk")
        val host = currentHost()
        val modulesRoot = Files.createDirectories(sdkHome.resolve("modules").resolve(host))
        val runtimeRoot = Files.createDirectories(sdkHome.resolve("runtime").resolve("lib").resolve(host))
        val facadeCjo =
            writeCjoAt(
                path = modulesRoot.resolve("std").resolve("std.deriving.cjo"),
                packageFqName = "std.deriving",
                kind = PackageKind.Macro,
                callableNames = emptyList(),
                fileImports =
                    listOf(
                        CjoPackageFileImports(
                            listOf(
                                CjoPackageImport(
                                    prefixPaths = listOf("std", "unittest", "testmacro"),
                                    identifier = "deriveImpl",
                                    alias = "Derive",
                                    isDecl = true,
                                    withImplicitExport = true,
                                ),
                            ),
                        ),
                    ),
            )
        writeCjoAt(
            path = modulesRoot.resolve("std").resolve("std.unittest.testmacro.cjo"),
            packageFqName = "std.unittest.testmacro",
            kind = PackageKind.Macro,
            callableNames = listOf("deriveImpl"),
        )
        val facadeDylib = writeFile(runtimeRoot, "libcangjie-std-deriving.${dynamicLibraryExtension()}")
        val executableDylib = writeFile(runtimeRoot, "libcangjie-std-unittest.testmacro.${dynamicLibraryExtension()}")

        val result =
            MacroArtifactResolver().resolve(
                packages =
                    listOf(
                        artifact(
                            packageFqName = "std.deriving",
                            cjoPath = facadeCjo,
                            dynamicLibPath = facadeDylib,
                            origin = MacroArtifactPackage.Origin.SDK_STDLIB,
                        ),
                    ),
                searchRoots = listOf(modulesRoot.toString()),
                sdkHome = sdkHome.toString(),
            )

        assertTrue(result.diagnostics.isEmpty(), "Unexpected diagnostics: ${result.diagnostics}")
        val definition = result.definitions.single()
        assertEquals(FqName("std.deriving"), definition.packageFqName)
        assertEquals("Derive", definition.name.asString())
        assertEquals(FqName("std.unittest.testmacro"), definition.executablePackageFqName)
        assertEquals("deriveImpl", definition.executableName.asString())
        assertEquals(executableDylib.toString(), definition.libPath)
    }

    /** 通配导入中没有所请求名称的普通包、空宏包和非匹配宏包均只是未命中的候选。 */
    @Test
    fun wildcardCandidatesWithoutRequestedNameDoNotReportMacroDefinitionErrors() {
        val dylib = writeFile("candidate.dll")
        val packages =
            listOf(
                artifact(
                    "ordinary.pkg",
                    writeCjo("ordinary.cjo", "ordinary.pkg", PackageKind.Normal, listOf("Other"), macroNames = emptySet()),
                    dylib,
                ),
                artifact("empty.macros", writeCjo("empty.cjo", "empty.macros", PackageKind.Macro, emptyList()), dylib),
                artifact(
                    "nonmatching.macros",
                    writeCjo("nonmatching.cjo", "nonmatching.macros", PackageKind.Macro, listOf("Other")),
                    dylib,
                ),
            )
        val result =
            MacroArtifactResolver().resolve(
                packages = packages,
                candidateMacroNames = packages.associate { it.packageFqName to setOf(Name.identifier("Wanted")) },
                requiredPackages = emptySet(),
            )

        assertTrue(result.diagnostics.isEmpty(), "Nonmatching wildcard candidates must not fail construction: ${result.diagnostics}")
        assertTrue(result.definitions.isEmpty())
    }

    /** 显式目标仍须严格验证包种类，即使同一次准备也包含通配候选。 */
    @Test
    fun explicitlyRequiredOrdinaryPackageRetainsMacroDefinitionError() {
        val packageFqName = FqName("ordinary.pkg")
        val cjo = writeCjo("ordinary.cjo", packageFqName.asString(), PackageKind.Normal, listOf("Other"), macroNames = emptySet())
        val result =
            MacroArtifactResolver().resolve(
                packages = listOf(artifact(packageFqName.asString(), cjo, writeFile("ordinary.dll"))),
                candidateMacroNames = mapOf(packageFqName to setOf(Name.identifier("Wanted"))),
                requiredPackages = setOf(packageFqName),
            )

        assertTrue(result.definitions.isEmpty())
        assertEquals(MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION, result.diagnostics.single().kind)
        assertEquals(packageFqName, result.diagnostics.single().artifactPackage)
    }

    /** 普通包真正导出同名普通声明时不是“无匹配”，带括号宏调用须保留定义种类错误。 */
    @Test
    fun wildcardOrdinaryDeclarationWithRequestedNameRetainsMacroDefinitionError() {
        val packageFqName = FqName("ordinary.pkg")
        val cjo = writeCjo("ordinary.cjo", packageFqName.asString(), PackageKind.Normal, listOf("Wanted"), macroNames = emptySet())
        val result =
            MacroArtifactResolver().resolve(
                packages = listOf(artifact(packageFqName.asString(), cjo, writeFile("ordinary.dll"))),
                candidateMacroNames = mapOf(packageFqName to setOf(Name.identifier("Wanted"))),
                requiredPackages = emptySet(),
            )

        assertTrue(result.definitions.isEmpty())
        assertEquals(MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION, result.diagnostics.single().kind)
    }

    /** 名称匹配的多个通配来源全部保留，不能在 artifact 阶段按导入顺序选第一个。 */
    @Test
    fun matchingWildcardCandidatesFromBothPackagesAreRetainedInEitherOrder() {
        val dylib = writeFile("candidate.dll")
        val first = artifact("first.macros", writeCjo("first.cjo", "first.macros", PackageKind.Macro, listOf("Wanted")), dylib)
        val second = artifact("second.macros", writeCjo("second.cjo", "second.macros", PackageKind.Macro, listOf("Wanted")), dylib)
        val nonmatching = artifact("other.macros", writeCjo("other.cjo", "other.macros", PackageKind.Macro, listOf("Other")), dylib)
        val candidates = listOf(first, second, nonmatching)
        for (packages in listOf(candidates, candidates.reversed())) {
            val result =
                MacroArtifactResolver().resolve(
                    packages = packages,
                    candidateMacroNames = candidates.associate { it.packageFqName to setOf(Name.identifier("Wanted")) },
                    requiredPackages = emptySet(),
                )

            assertTrue(result.diagnostics.isEmpty(), "Unexpected candidate diagnostics: ${result.diagnostics}")
            assertEquals(
                setOf(FqName("first.macros"), FqName("second.macros")),
                result.definitions.mapTo(linkedSetOf()) { it.packageFqName },
            )
            assertTrue(result.definitions.all { it.name == Name.identifier("Wanted") })
        }
    }

    /** 候选发现不能吞掉名称已匹配 artifact 的真实 ABI 错误。 */
    @Test
    fun matchingWildcardCandidateRetainsAbiMismatchDiagnostic() {
        val packageFqName = FqName("candidate.macros")
        val cjo = writeCjo("candidate.cjo", packageFqName.asString(), PackageKind.Macro, listOf("Wanted"))
        val result =
            MacroArtifactResolver().resolve(
                packages = listOf(artifact(packageFqName.asString(), cjo, writeFile("candidate.dll"), abiVersion = "artifact-v2")),
                expectedExecutorAbiVersion = "executor-v1",
                candidateMacroNames = mapOf(packageFqName to setOf(Name.identifier("Wanted"))),
                requiredPackages = emptySet(),
            )

        assertTrue(result.definitions.isEmpty())
        val diagnostic = result.diagnostics.single()
        assertEquals(MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION, diagnostic.kind)
        assertTrue(diagnostic.message.contains("artifact-v2") && diagnostic.message.contains("executor-v1"))
    }

    /** 通配候选必须使用真实 public import 可见名查询，并保留执行定义的真实所属包。 */
    @Test
    fun wildcardCandidateMatchesReexportedVisibleNameAndKeepsExecutableOwner() {
        val executablePackage = "upstream.macros"
        writeCjo("${toCjoFileName(FqName(executablePackage))}.cjo", executablePackage, PackageKind.Macro, listOf("Execute"))
        val executableDylib = writeFile("lib-macro_${toCjoFileName(FqName(executablePackage))}.${dynamicLibraryExtension()}")
        val facadePackage = FqName("facade.macros")
        val facadeCjo =
            writeCjo(
                name = "facade.cjo",
                packageFqName = facadePackage.asString(),
                kind = PackageKind.Macro,
                callableNames = emptyList(),
                fileImports =
                    listOf(
                        CjoPackageFileImports(
                            listOf(
                                CjoPackageImport(
                                    prefixPaths = listOf("upstream", "macros"),
                                    identifier = "Execute",
                                    alias = "Wanted",
                                    isDecl = true,
                                    withImplicitExport = true,
                                ),
                            ),
                        ),
                    ),
            )
        val result =
            MacroArtifactResolver().resolve(
                packages = listOf(artifact(facadePackage.asString(), facadeCjo, writeFile("facade.dll"))),
                searchRoots = listOf(tempDir.toString()),
                candidateMacroNames = mapOf(facadePackage to setOf(Name.identifier("Wanted"))),
                requiredPackages = emptySet(),
            )

        assertTrue(result.diagnostics.isEmpty(), "Unexpected reexport candidate diagnostics: ${result.diagnostics}")
        val definition = result.definitions.single()
        assertEquals(facadePackage, definition.packageFqName)
        assertEquals(Name.identifier("Wanted"), definition.name)
        assertEquals(FqName(executablePackage), definition.executablePackageFqName)
        assertEquals(Name.identifier("Execute"), definition.executableName)
        assertEquals(executableDylib.toString(), definition.libPath)
    }

    /** 元数据候选没有请求名称时，无需存在宏执行库，不能因此使整个构造失败。 */
    @Test
    fun nonmatchingMetadataCandidateDoesNotRequireMissingDynamicLibrary() {
        val packageFqName = FqName("candidate.macros")
        val cjo = writeCjo("${toCjoFileName(packageFqName)}.cjo", packageFqName.asString(), PackageKind.Macro, listOf("Other"))
        val locator = MacroArtifactLocator()
        assertTrue(locator.locate(setOf(packageFqName), listOf(tempDir.toString())).isEmpty())
        val located = locator.locateCandidates(setOf(packageFqName), listOf(tempDir.toString())).single()
        assertEquals(cjo.toString(), located.cjoPath)
        assertFalse(Files.exists(Path.of(located.dynamicLibPath)))

        val result =
            MacroArtifactResolver().resolve(
                packages = listOf(located),
                candidateMacroNames = mapOf(packageFqName to setOf(Name.identifier("Wanted"))),
                requiredPackages = emptySet(),
            )

        assertTrue(result.definitions.isEmpty())
        assertTrue(
            result.diagnostics.isEmpty(),
            "Nonmatching metadata candidate must not require an execution library: ${result.diagnostics}",
        )
    }

    /** 元数据名称已匹配后必须严格校验宏执行库，报告规范缺失路径。 */
    @Test
    fun matchingMetadataCandidateReportsMissingDynamicLibrary() {
        val packageFqName = FqName("candidate.macros")
        val cjo = writeCjo("${toCjoFileName(packageFqName)}.cjo", packageFqName.asString(), PackageKind.Macro, listOf("Wanted"))
        val located = MacroArtifactLocator().locateCandidates(setOf(packageFqName), listOf(tempDir.toString())).single()
        assertEquals(cjo.toString(), located.cjoPath)
        assertFalse(Files.exists(Path.of(located.dynamicLibPath)))

        val result =
            MacroArtifactResolver().resolve(
                packages = listOf(located),
                candidateMacroNames = mapOf(packageFqName to setOf(Name.identifier("Wanted"))),
                requiredPackages = emptySet(),
            )

        assertTrue(result.definitions.isEmpty())
        val diagnostic = result.diagnostics.single()
        assertEquals(MacroConstructionDiagnostic.Kind.MACRO_CANNOT_OPEN_LIB, diagnostic.kind)
        assertEquals(packageFqName, diagnostic.artifactPackage)
        assertEquals(located.dynamicLibPath, diagnostic.artifactPath)
        assertEquals(MacroConstructionDiagnostic.Origin.ARTIFACT_RESOLVER, diagnostic.diagnosticOrigin)
    }

    /** public import 不能把普通函数变成宏定义，即使门面本身是 macro package。 */
    @Test
    fun macroFacadeRejectsPublicImportOfOrdinaryFunction() {
        val executablePackage = "upstream.macros"
        writeCjo(
            "${toCjoFileName(FqName(executablePackage))}.cjo",
            executablePackage,
            PackageKind.Macro,
            listOf("Ordinary"),
            macroNames = emptySet(),
        )
        writeFile("lib-macro_${toCjoFileName(FqName(executablePackage))}.${dynamicLibraryExtension()}")
        val facadePackage = FqName("facade.macros")
        val facadeCjo =
            writeCjo(
                name = "facade.cjo",
                packageFqName = facadePackage.asString(),
                kind = PackageKind.Macro,
                callableNames = emptyList(),
                fileImports =
                    listOf(
                        CjoPackageFileImports(
                            listOf(
                                CjoPackageImport(
                                    prefixPaths = listOf("upstream", "macros"),
                                    identifier = "Ordinary",
                                    alias = "Wanted",
                                    isDecl = true,
                                    withImplicitExport = true,
                                ),
                            ),
                        ),
                    ),
            )
        val result =
            MacroArtifactResolver().resolve(
                packages = listOf(artifact(facadePackage.asString(), facadeCjo, writeFile("facade.dll"))),
                searchRoots = listOf(tempDir.toString()),
            )

        assertTrue(result.definitions.isEmpty())
        assertTrue(result.diagnostics.any { it.kind == MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION })
    }

    /** 宏包中的普通 wrapper 不进入定义投影，也不干扰对实际宏名称的匹配。 */
    @Test
    fun ordinaryWrapperIsExcludedFromMatchingMacroPackageDefinitions() {
        val packageFqName = FqName("candidate.macros")
        val wrapperName = "macroCall_c_Wanted_candidate_macros"
        val cjo =
            writeCjo(
                "candidate.cjo",
                packageFqName.asString(),
                PackageKind.Macro,
                listOf("Wanted", wrapperName),
                macroNames = setOf("Wanted"),
            )
        val result =
            MacroArtifactResolver().resolve(
                packages = listOf(artifact(packageFqName.asString(), cjo, writeFile("candidate.dll"))),
                candidateMacroNames = mapOf(packageFqName to setOf(Name.identifier("Wanted"))),
                requiredPackages = emptySet(),
            )

        assertTrue(result.diagnostics.isEmpty(), "Ordinary wrapper must not affect the actual macro: ${result.diagnostics}")
        assertEquals(listOf(Name.identifier("Wanted")), result.definitions.map { it.name })
    }

    /** 仅有普通 wrapper 且不含请求名称的通配宏包候选应当未命中。 */
    @Test
    fun ordinaryWrapperWithoutRequestedNameIsIgnoredAsWildcardCandidate() {
        val packageFqName = FqName("candidate.macros")
        val cjo =
            writeCjo(
                "candidate.cjo",
                packageFqName.asString(),
                PackageKind.Macro,
                listOf("macroCall_c_Wanted_candidate_macros"),
                macroNames = emptySet(),
            )
        val result =
            MacroArtifactResolver().resolve(
                packages = listOf(artifact(packageFqName.asString(), cjo, writeFile("candidate.dll"))),
                candidateMacroNames = mapOf(packageFqName to setOf(Name.identifier("Wanted"))),
                requiredPackages = emptySet(),
            )

        assertTrue(result.definitions.isEmpty())
        assertTrue(result.diagnostics.isEmpty(), "Unmatched ordinary wrapper must not fail construction: ${result.diagnostics}")
    }

    /** 实际 CJO 的一参/二参物理重载分别参与普通与带属性调用，不能给二参声明默认一参身份。 */
    @Test
    fun actualCjoOverloadSignaturesSelectPlainAndAttributedCalls() {
        val packageFqName = FqName("candidate.macros")
        val cjo =
            writeCjo(
                name = "overloads.cjo",
                packageFqName = packageFqName.asString(),
                kind = PackageKind.Macro,
                callableNames = listOf("Generate", "Generate"),
                parameterCounts = listOf(1, 2),
            )
        val result =
            MacroArtifactResolver().resolve(
                packages = listOf(artifact(packageFqName.asString(), cjo, writeFile("overloads.dll"))),
            )

        assertTrue(result.diagnostics.isEmpty(), "Unexpected actual overload diagnostics: ${result.diagnostics}")
        assertEquals(listOf(1, 2), result.definitions.map { it.parameterCount }.sorted())
        assertEquals(
            2,
            result.definitions
                .map { it.declarationIdentity }
                .toSet()
                .size,
        )
        assertTrue(result.definitions.all { !it.declarationIdentity.isNullOrBlank() })
        val context = macroArtifactTestResolutionContext(result.definitions)
        val sourceModule = BuiltInAnnotationRegistry.sourceModuleName(FqName("app"))
        val plain =
            context.resolveMacroCall(
                callPackage = FqName("app"),
                qualifier = null,
                name = Name.identifier("Generate"),
                sourceModuleName = sourceModule,
                hasAttr = false,
            )
        val attributed =
            context.resolveMacroCall(
                callPackage = FqName("app"),
                qualifier = null,
                name = Name.identifier("Generate"),
                sourceModuleName = sourceModule,
                hasAttr = true,
            )

        assertTrue(plain is MacroResolution.Resolved)
        assertTrue(attributed is MacroResolution.Resolved)
        assertEquals(1, (plain as MacroResolution.Resolved).entry.parameterCount)
        assertEquals(2, (attributed as MacroResolution.Resolved).entry.parameterCount)
        assertFalse(plain.entry.declarationIdentity == attributed.entry.declarationIdentity)
    }

    /** 缺 FuncInfo、缺函数体或缺参数列表都是实际签名缺失，不能猜测为普通一参宏。 */
    @Test
    fun macroDeclarationWithoutActualSignatureIsRejected() {
        val packageFqName = FqName("candidate.macros")
        val infos =
            listOf(
                null,
                CjoFunctionInfo(hasFunctionBody = false),
                CjoFunctionInfo(body = CjoFunctionBodyInfo()),
            )
        val library = writeFile("malformed.dll")
        for ((index, info) in infos.withIndex()) {
            val cjo =
                CjoPackageWriter.write(
                    tempDir.resolve("malformed-$index.cjo"),
                    CjoPackageMetadata(
                        fullPackageName = packageFqName.asString(),
                        moduleName = "macro-test",
                        kind = PackageKind.Macro,
                        declarations =
                            listOf(
                                CjoPackageDeclaration(
                                    identifier = "Generate",
                                    attributes = macroCjoTestAttributes(isMacro = true),
                                    info = info,
                                ),
                            ),
                    ),
                )
            val result =
                MacroArtifactResolver().resolve(
                    packages = listOf(artifact(packageFqName.asString(), cjo, library)),
                )

            assertTrue(result.definitions.isEmpty(), "Missing signature case $index produced a guessed definition")
            assertTrue(result.diagnostics.any { it.kind == MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION })
        }
    }

    /** 完整一参 FuncInfo 不能替代缺失的 MACRO_FUNC 属性，空属性向量仍是普通函数。 */
    @Test
    fun emptyAttributesDoNotInferMacroIdentityFromPackageOrSignature() {
        val packageFqName = FqName("candidate.macros")
        val declarations = macroCjoTestDeclarations(listOf("Generate")).toMutableList()
        declarations[0] = declarations[0].copy(attributes = emptyList())
        val cjo =
            CjoPackageWriter.write(
                tempDir.resolve("empty-attributes.cjo"),
                CjoPackageMetadata(
                    fullPackageName = packageFqName.asString(),
                    moduleName = "macro-test",
                    kind = PackageKind.Macro,
                    declarations = declarations,
                ),
            )
        val result =
            MacroArtifactResolver().resolve(
                packages = listOf(artifact(packageFqName.asString(), cjo, writeFile("empty-attributes.dll"))),
            )

        assertTrue(result.definitions.isEmpty())
        assertTrue(result.diagnostics.any { it.kind == MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION })
    }

    /**
     * 构造测试用宏 artifact 包。
     */
    private fun artifact(
        packageFqName: String,
        cjoPath: Path,
        dynamicLibPath: Path,
        dependenciesBchirPaths: List<Path> = emptyList(),
        abiVersion: String? = null,
        signature: String? = null,
        origin: MacroArtifactPackage.Origin = MacroArtifactPackage.Origin.EXTERNAL_PATH,
        compileInvocationId: String? = null,
        sourceDiagnosticsRef: String? = null,
    ): MacroArtifactPackage = MacroArtifactPackage(
        packageFqName = FqName(packageFqName),
        kind = MacroArtifactPackage.Kind.MACRO,
        cjoPath = cjoPath.toString(),
        dynamicLibPath = dynamicLibPath.toString(),
        dependenciesBchirPaths = dependenciesBchirPaths.map(Path::toString),
        abiVersion = abiVersion,
        signature = signature,
        origin = origin,
        compileInvocationId = compileInvocationId,
        sourceDiagnosticsRef = sourceDiagnosticsRef,
    )

    /**
     * 写入测试用普通二进制文件。
     */
    private fun writeFile(name: String): Path {
        val path = tempDir.resolve(name)
        Files.write(path, byteArrayOf(1))
        return path
    }

    /**
     * 在指定目录写入测试用普通二进制文件。
     */
    private fun writeFile(directory: Path, name: String): Path {
        val path = directory.resolve(name)
        Files.createDirectories(path.parent)
        Files.write(path, byteArrayOf(1))
        return path
    }

    /**
     * 写入带指定包元数据的 `.cjo` 文件。
     */
    private fun writeCjo(
        name: String,
        packageFqName: String,
        kind: UByte,
        callableNames: List<String>,
        fileImports: List<CjoPackageFileImports> = emptyList(),
        macroNames: Set<String> = callableNames.toSet(),
        parameterCounts: List<Int> = List(callableNames.size) { 1 },
    ): Path {
        val path = tempDir.resolve(name)
        return writeCjoAt(path, packageFqName, kind, callableNames, fileImports, macroNames, parameterCounts)
    }

    /**
     * 写入带指定包元数据的 `.cjo` 文件到明确路径。
     */
    private fun writeCjoAt(
        path: Path,
        packageFqName: String,
        kind: UByte,
        callableNames: List<String>,
        fileImports: List<CjoPackageFileImports> = emptyList(),
        macroNames: Set<String> = callableNames.toSet(),
        parameterCounts: List<Int> = List(callableNames.size) { 1 },
    ): Path {
        path.parent?.let(Files::createDirectories)
        return CjoPackageWriter.write(
            path,
            CjoPackageMetadata(
                fullPackageName = packageFqName,
                moduleName = "macro-test",
                fileImports = fileImports,
                kind = kind,
                declarations = macroCjoTestDeclarations(callableNames, macroNames, parameterCounts),
            ),
        )
    }

    /**
     * 与生产 locator 相同的 SDK host 目录名。
     */
    private fun currentHost(): String =
        when {
            System.getProperty("os.name").contains("Windows", ignoreCase = true) -> "windows_x86_64_cjnative"
            System.getProperty("os.name").contains("Mac", ignoreCase = true) -> "darwin_x86_64_cjnative"
            else -> "linux_x86_64_cjnative"
        }
}
