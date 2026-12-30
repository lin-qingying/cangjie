package org.cangnova.cangjie.frontend.pipeline

import PackageFormat.Package
import PackageFormat.PackageKind
import org.cangnova.cangjie.LanguageVersionSettings
import org.cangnova.cangjie.LanguageVersionSettingsImpl
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroConstructionDiagnostic
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroDefinitionEntry
import org.cangnova.cangjie.cfir.serialization.cjo.CjoExportedTopLevelNamesResolver
import org.cangnova.cangjie.cfir.serialization.cjo.CjoFormatVersionPolicy
import org.cangnova.cangjie.cfir.serialization.cjo.CjoMacroSignature
import org.cangnova.cangjie.cfir.serialization.cjo.CjoManager
import org.cangnova.cangjie.cfir.serialization.cjo.CjoPackageHeader
import org.cangnova.cangjie.cfir.serialization.cjo.CjoSearchPath
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.utils.StableHash
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest

/**
 * 已编译宏包 artifact。
 *
 * Phase 1 只消费已经由独立 `--compile-macro` invocation 产出的 `.cjo + 动态库`，
 * 不在当前使用方 frontend invocation 中调度源码宏包编译。
 */
data class MacroArtifactPackage(
    /**
     * artifact 对应的宏包全限定名。
     */
    val packageFqName: FqName,
    /**
     * artifact 包类型。
     */
    val kind: Kind,
    /**
     * 已编译 `.cjo` 文件路径。
     */
    val cjoPath: String,
    /**
     * 宏执行需要加载的动态库路径。
     */
    val dynamicLibPath: String,
    /**
     * 宏包依赖的 BCHIR 文件路径列表。
     */
    val dependenciesBchirPaths: List<String> = emptyList(),
    /**
     * artifact 期望的宏执行器 ABI 版本。
     */
    val abiVersion: String? = null,
    /**
     * 外部提供的 artifact 签名；为空时由 resolver 根据文件内容计算。
     */
    val signature: String? = null,
    /**
     * artifact 的来源。
     */
    val origin: Origin,
    /** 产生该 artifact 的独立宏包编译 invocation。 */
    val compileInvocationId: String? = null,
    /** 独立宏包编译原始诊断引用，由 orchestration/CLI 层维护生命周期。 */
    val sourceDiagnosticsRef: String? = null,
) {
    /**
     * 已编译 artifact 包的类别。
     */
    enum class Kind {
        MACRO,
    }

    /**
     * artifact 被发现或产出的来源。
     */
    enum class Origin {
        SDK_STDLIB,
        EXTERNAL_PATH,
        ORCHESTRATION,
    }
}

/**
 * 宏 artifact resolver 的输出结果。
 */
data class MacroArtifactResolverResult(
    /**
     * 从已校验 artifact 中投影出的宏定义。
     */
    val definitions: List<MacroDefinitionEntry>,
    /**
     * artifact 校验与解析过程中产生的结构化诊断。
     */
    val diagnostics: List<MacroConstructionDiagnostic>,
) {
    /**
     * 当前结果是否包含错误级诊断。
     */
    val hasErrors: Boolean
        get() = diagnostics.any { it.severity == MacroConstructionDiagnostic.Severity.ERROR }
}

/**
 * 已编译宏包 resolver。
 *
 * 职责仅限发现/校验 artifact 并把 `.cjo` 中的 macro package 导出名称投影成
 * [MacroDefinitionEntry.Source.MACRO_ARTIFACT]；不加载动态库、不执行宏、不编译源码宏包。
 */
class MacroArtifactResolver {
    companion object {
        /** Artifact resolver 算法版本；搜索路径、校验规则或签名算法变化时必须递增。 */
        const val ALGORITHM_VERSION: Int = 4
    }

    /**
     * 校验已定位 artifact 并解析出可供宏调用绑定的定义。
     */
    fun resolve(
        packages: List<MacroArtifactPackage>,
        languageVersionSettings: LanguageVersionSettings = LanguageVersionSettingsImpl.DEFAULT,
        expectedExecutorAbiVersion: String? = null,
        searchRoots: List<String> = emptyList(),
        sdkHome: String? = null,
        candidateMacroNames: Map<FqName, Set<Name>> = emptyMap(),
        requiredPackages: Set<FqName> = packages.mapTo(linkedSetOf()) { it.packageFqName },
        nonMacroCandidateNames: Map<FqName, Set<Name>> = emptyMap(),
        requiredMacroNames: Map<FqName, Set<Name>> = emptyMap(),
    ): MacroArtifactResolverResult {
        val definitions = mutableListOf<MacroDefinitionEntry>()
        val diagnostics = mutableListOf<MacroConstructionDiagnostic>()
        val exportedTopLevelNamesResolver =
            buildExportedTopLevelNamesResolver(
                packages = packages,
                searchRoots = searchRoots,
                languageVersionSettings = languageVersionSettings,
            )
        val artifactLocator = createArtifactLocator(packages, sdkHome)
        val providedArtifactsByPackage = packages.associateBy(MacroArtifactPackage::packageFqName)
        val executableArtifactCache = mutableMapOf<FqName, MacroArtifactPackage?>()
        val fileHashCache = mutableMapOf<String, String>()

        for (artifact in packages) {
            val isCandidate = artifact.packageFqName !in requiredPackages && artifact.packageFqName in candidateMacroNames
            val requestedMacroNames = candidateMacroNames[artifact.packageFqName]
            val requiredNames = requiredMacroNames[artifact.packageFqName]

            fun isRequiredName(name: Name): Boolean =
                artifact.packageFqName in requiredPackages &&
                    (requiredNames == null || name in requiredNames)
            val packageDiagnostics =
                if (!isCandidate && !File(artifact.cjoPath).isFile) {
                    validateFiles(artifact, expectedExecutorAbiVersion)
                } else {
                    emptyList()
                }
            diagnostics += packageDiagnostics
            if (packageDiagnostics.any { it.severity == MacroConstructionDiagnostic.Severity.ERROR }) continue

            val cjoFile = File(artifact.cjoPath)
            val header =
                runCatching { readCjoHeader(cjoFile) }.getOrElse { error ->
                    diagnostics +=
                        artifact.error(
                            kind = MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION,
                            message = "Cannot read macro artifact `.cjo` `${artifact.cjoPath}`: ${error.message.orEmpty()}",
                            artifactPath = artifact.cjoPath,
                        )
                    continue
                }

            if (header.fullPkgName != artifact.packageFqName.asString()) {
                diagnostics +=
                    artifact.error(
                        kind = MacroConstructionDiagnostic.Kind.MACRO_UNDEFINED_PACKAGE,
                        message = (
                            "Macro artifact `${artifact.cjoPath}` contains package `${header.fullPkgName}`, " +
                                "expected `${artifact.packageFqName.asString()}`."
                        ),
                        artifactPath = artifact.cjoPath,
                    )
                continue
            }
            if (header.kind != PackageKind.Macro && artifact.packageFqName in requiredPackages && requiredNames == null) {
                diagnostics +=
                    artifact.error(
                        kind = MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION,
                        message = "Package `${artifact.packageFqName}` is not a macro package artifact.",
                        artifactPath = artifact.cjoPath,
                    )
                continue
            }
            val exportedMacros =
                resolveExportedMacros(
                    artifact = artifact,
                    header = header,
                    exportedTopLevelNamesResolver = exportedTopLevelNamesResolver,
                )
            // 通配导入先按真实导出名称发现声明；未命中的包没有执行库、ABI 或 BCHIR 需求。
            val matchingCandidateNames =
                if (requestedMacroNames != null) {
                    val exportedClassifiers =
                        exportedTopLevelNamesResolver?.resolve(artifact.packageFqName)?.classifierNames
                            ?: header.topLevelClassNames
                    val exportedNames = exportedMacros.mapTo(linkedSetOf()) { it.visibleName } + exportedClassifiers
                    val matchingNames = requestedMacroNames.filterTo(linkedSetOf()) { it in exportedNames }
                    for (missingName in requestedMacroNames.filter { it !in matchingNames && isRequiredName(it) }) {
                        diagnostics +=
                            artifact.error(
                                kind = MacroConstructionDiagnostic.Kind.MACRO_UNDECLARED_IDENTIFIER,
                                message = "Package `${artifact.packageFqName}` has no imported declaration `${missingName.asString()}`.",
                                artifactPath = artifact.cjoPath,
                                relatedName = missingName,
                            )
                    }
                    if (matchingNames.isEmpty()) continue
                    matchingNames
                } else {
                    emptySet()
                }
            if (header.kind != PackageKind.Macro) {
                val invalidNames =
                    matchingCandidateNames.filter {
                        isRequiredName(it) ||
                            it !in nonMacroCandidateNames[artifact.packageFqName].orEmpty()
                    }
                if (requestedMacroNames != null) {
                    for (name in invalidNames) {
                        diagnostics +=
                            artifact.error(
                                kind = MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION,
                                message = "Package `${artifact.packageFqName}` is not a macro package artifact.",
                                artifactPath = artifact.cjoPath,
                                relatedName = name,
                                requiresParenthesizedCall = true,
                            )
                    }
                } else {
                    diagnostics +=
                        artifact.error(
                            kind = MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION,
                            message = "Package `${artifact.packageFqName}` is not a macro package artifact.",
                            artifactPath = artifact.cjoPath,
                        )
                }
                continue
            }

            val relevantExports =
                if (requestedMacroNames != null) {
                    exportedMacros.filter { it.visibleName in requestedMacroNames }
                } else {
                    exportedMacros
                }
            val requestedNames = candidateMacroNames[artifact.packageFqName].orEmpty()
            val nonMacroTargets =
                relevantExports.filter {
                    !it.isMacro && it.visibleName in requestedNames &&
                        (isRequiredName(it.visibleName) || it.visibleName !in nonMacroCandidateNames[artifact.packageFqName].orEmpty())
                }
            for (target in nonMacroTargets) {
                diagnostics +=
                    artifact.error(
                        kind = MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION,
                        message =
                            "Imported declaration is not a macro definition: " +
                                target.visibleName.asString(),
                        artifactPath = artifact.cjoPath,
                        relatedName = target.visibleName,
                        requiresParenthesizedCall = true,
                    )
            }
            val macroExports = relevantExports.filter { it.isMacro }
            if (macroExports.isEmpty()) {
                if (nonMacroTargets.isNotEmpty()) continue
                if (requestedMacroNames != null) {
                    for (name in matchingCandidateNames.filter {
                        isRequiredName(it) ||
                            it !in nonMacroCandidateNames[artifact.packageFqName].orEmpty()
                    }) {
                        diagnostics +=
                            artifact.error(
                                kind = MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION,
                                message = "Imported declaration `${name.asString()}` is not a macro function.",
                                artifactPath = artifact.cjoPath,
                                relatedName = name,
                                requiresParenthesizedCall = true,
                            )
                    }
                    continue
                }
                diagnostics +=
                    artifact.error(
                        kind = MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION,
                        message = "Macro package `${artifact.packageFqName.asString()}` contains no exported macro definitions.",
                        artifactPath = artifact.cjoPath,
                    )
                continue
            }

            val executionDiagnostics =
                validateFiles(
                    artifact,
                    expectedExecutorAbiVersion,
                    requireExecutionLibrary = macroExports.any { it.executablePackageFqName == artifact.packageFqName },
                )
            diagnostics +=
                if (requestedMacroNames == null) {
                    executionDiagnostics
                } else {
                    executionDiagnostics.flatMap { diagnostic ->
                        macroExports.map { diagnostic.copy(relatedName = it.visibleName) }
                    }
                }
            if (executionDiagnostics.any { it.severity == MacroConstructionDiagnostic.Severity.ERROR }) continue

            val visibleCjoHash = hashFile(artifact.cjoPath, fileHashCache)

            val signatures =
                macroExports.flatMap { exportedMacro ->
                    exportedMacro.signatures.map { exportedMacro to it }
                }
            for (exportedMacro in macroExports.filter { it.signatures.isEmpty() }) {
                diagnostics +=
                    artifact.error(
                        kind = MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION,
                        message = "Macro `${exportedMacro.visibleName.asString()}` has no physical function signature.",
                        artifactPath = artifact.cjoPath,
                        relatedName = exportedMacro.visibleName,
                    )
            }
            definitions +=
                signatures.mapNotNull { (exportedMacro, signature) ->
                    val parameterCount = signature.parameterCount
                    if (parameterCount == null || parameterCount !in 1..2) {
                        diagnostics +=
                            artifact.error(
                                kind = MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION,
                                message = (
                                    "Macro `${exportedMacro.visibleName.asString()}` has an invalid Tokens parameter " +
                                        "signature: $parameterCount."
                                ),
                                artifactPath = artifact.cjoPath,
                                relatedName = exportedMacro.visibleName,
                            )
                        return@mapNotNull null
                    }
                    val executableArtifact =
                        resolveExecutableArtifact(
                            exportedMacro = exportedMacro,
                            ownerArtifact = artifact,
                            providedArtifactsByPackage = providedArtifactsByPackage,
                            artifactLocator = artifactLocator,
                            searchRoots = searchRoots,
                            cache = executableArtifactCache,
                        ) ?: run {
                            diagnostics +=
                                artifact.error(
                                    kind = MacroConstructionDiagnostic.Kind.MACRO_UNDEFINED_PACKAGE,
                                    message = (
                                        "Re-exported macro `" +
                                            "${macroFqName(
                                                artifact.packageFqName,
                                                exportedMacro.visibleName,
                                            ).asString()}" +
                                            "` resolves to `${exportedMacro.executableFqName.asString()}`, but the " +
                                            "executable macro artifact package `" +
                                            "${exportedMacro.executablePackageFqName.asString()}` was not found."
                                    ),
                                    relatedTargets = listOf(exportedMacro.executableFqName),
                                    relatedName = exportedMacro.visibleName,
                                )
                            return@mapNotNull null
                        }

                    val executionDiagnostics =
                        validateExecutableArtifact(
                            ownerArtifact = artifact,
                            ownerMacro = exportedMacro,
                            executableArtifact = executableArtifact,
                            expectedExecutorAbiVersion = expectedExecutorAbiVersion,
                        )
                    if (executionDiagnostics.any { it.severity == MacroConstructionDiagnostic.Severity.ERROR }) {
                        diagnostics += executionDiagnostics.map { it.copy(relatedName = exportedMacro.visibleName) }
                        return@mapNotNull null
                    }

                    val runtimeArtifact = executableArtifact
                    val executableCjoHash = hashFile(executableArtifact.cjoPath, fileHashCache)
                    val executableDynamicLibHash = hashFile(runtimeArtifact.dynamicLibPath, fileHashCache)
                    val executableBchirHash =
                        StableHash.sha256Of(
                            executableArtifact.dependenciesBchirPaths.map { hashFile(it, fileHashCache) },
                        )
                    val artifactSignature =
                        artifact.signature ?: StableHash.sha256Of(
                            artifact.packageFqName.asString(),
                            exportedMacro.visibleName.asString(),
                            "visibleCjo=${artifact.cjoPath}",
                            "visibleCjoHash=$visibleCjoHash",
                            "executableTarget=${exportedMacro.executableFqName.asString()}",
                            "executableDeclaration=${signature.declarationIndex}",
                            "parameterCount=$parameterCount",
                            "executableCjo=${executableArtifact.cjoPath}",
                            "executableCjoHash=$executableCjoHash",
                            "runtimeArtifact=${runtimeArtifact.packageFqName.asString()}",
                            "executableDylib=${runtimeArtifact.dynamicLibPath}",
                            "executableDylibHash=$executableDynamicLibHash",
                            "executableBchirHash=$executableBchirHash",
                            "executableAbi=${executableArtifact.abiVersion ?: artifact.abiVersion.orEmpty()}",
                            "ownerOrigin=${artifact.origin.name}",
                            "executableOrigin=${executableArtifact.origin.name}",
                            ALGORITHM_VERSION.toString(),
                        )

                    MacroDefinitionEntry(
                        packageFqName = artifact.packageFqName,
                        name = exportedMacro.visibleName,
                        executablePackageFqName = exportedMacro.executablePackageFqName,
                        executableName = exportedMacro.executableName,
                        source = MacroDefinitionEntry.Source.MACRO_ARTIFACT,
                        libPath = runtimeArtifact.dynamicLibPath,
                        executorAbi = executableArtifact.abiVersion ?: artifact.abiVersion,
                        artifactSignature = artifactSignature,
                        cjoHash = visibleCjoHash,
                        dynamicLibHash = executableDynamicLibHash,
                        dependenciesArtifactHash = executableBchirHash,
                        resolverAlgorithmVersion = ALGORITHM_VERSION,
                        parameterCount = parameterCount,
                        declarationIdentity = "${exportedMacro.executableFqName.asString()}@${signature.declarationIndex}",
                    )
                }
        }

        return MacroArtifactResolverResult(definitions, diagnostics)
    }

    /**
     * 物理顶层宏声明和 `public import` 重导出的宏声明都应当计入 artifact surface。
     */
    private fun resolveExportedMacros(
        artifact: MacroArtifactPackage,
        header: CjoPackageHeader,
        exportedTopLevelNamesResolver: CjoExportedTopLevelNamesResolver?,
    ): List<ResolvedExportedMacro> {
        val exportedNames = exportedTopLevelNamesResolver?.resolve(artifact.packageFqName)
        return (exportedNames?.callableNames ?: header.topLevelCallableNames)
            .sortedBy { it.asString() }
            .map { visibleName ->
                val executableTarget = exportedNames?.callableTargets?.get(visibleName)
                ResolvedExportedMacro(
                    visibleName = visibleName,
                    executablePackageFqName = executableTarget?.packageFqName ?: artifact.packageFqName,
                    executableName = executableTarget?.name ?: visibleName,
                    isMacro = executableTarget?.isMacro ?: (visibleName in header.topLevelMacroNames),
                    signatures = executableTarget?.macroSignatures ?: header.topLevelMacroSignatures[visibleName].orEmpty(),
                )
            }
    }

    /**
     * 构建用于解析 `.cjo` 物理声明和 public import 重导出名称的 resolver。
     */
    private fun buildExportedTopLevelNamesResolver(
        packages: List<MacroArtifactPackage>,
        searchRoots: List<String>,
        languageVersionSettings: LanguageVersionSettings,
    ): CjoExportedTopLevelNamesResolver? {
        val explicitInputs = packages.map { File(it.cjoPath).absoluteFile.normalize() }
        val resolvedRoots =
            searchRoots
                .map(String::trim)
                .filter(String::isNotEmpty)
                .map(::File)
                .filter(File::isDirectory)
                .map(File::getAbsolutePath)
                .distinct()
        if (resolvedRoots.isEmpty() && explicitInputs.isEmpty()) return null
        val manager =
            CjoManager(
                // 单文件根按其实际包头绑定，优先于普通搜索根；不重新选取相邻同名工件。
                CjoSearchPath(
                    additionalLibrarySearchPaths = explicitInputs,
                    explicitStdlibSearchPaths = resolvedRoots.map(::File),
                    envProvider = { if (it == "CANGJIE_LIBRARY") resolvedRoots.joinToString(File.pathSeparator) else null },
                ),
                CjoFormatVersionPolicy.Compilation(languageVersionSettings),
            )
        return CjoExportedTopLevelNamesResolver(manager)
    }

    /**
     * 校验 artifact 的必要文件、依赖文件和 ABI 信息。
     */
    private fun validateFiles(
        artifact: MacroArtifactPackage,
        expectedExecutorAbiVersion: String?,
        requireExecutionLibrary: Boolean = true,
    ): List<MacroConstructionDiagnostic> {
        val diagnostics = mutableListOf<MacroConstructionDiagnostic>()
        if (!File(artifact.cjoPath).isFile) {
            diagnostics +=
                artifact.error(
                    kind = MacroConstructionDiagnostic.Kind.MACRO_UNDEFINED_PACKAGE,
                    message = "Cannot find macro artifact `.cjo` for package `${artifact.packageFqName.asString()}`: ${artifact.cjoPath}",
                    artifactPath = artifact.cjoPath,
                )
        }
        if (requireExecutionLibrary && !File(artifact.dynamicLibPath).isFile) {
            diagnostics +=
                artifact.error(
                    kind = MacroConstructionDiagnostic.Kind.MACRO_CANNOT_OPEN_LIB,
                    message = (
                        "Cannot find macro dynamic library for package `" +
                            "${artifact.packageFqName.asString()}`: ${artifact.dynamicLibPath}"
                    ),
                    artifactPath = artifact.dynamicLibPath,
                    macroLibraryPath = artifact.dynamicLibPath,
                )
        }
        for (bchirPath in if (requireExecutionLibrary) artifact.dependenciesBchirPaths else emptyList()) {
            if (!File(bchirPath).isFile) {
                diagnostics +=
                    artifact.error(
                        kind = MacroConstructionDiagnostic.Kind.MACRO_CANNOT_FIND_DEPENDENCY_BCHIR,
                        message = "Cannot find macro dependency BCHIR for package `${artifact.packageFqName.asString()}`: $bchirPath",
                        artifactPath = bchirPath,
                    )
            }
        }
        if (
            !artifact.abiVersion.isNullOrBlank() &&
            !expectedExecutorAbiVersion.isNullOrBlank() &&
            artifact.abiVersion != expectedExecutorAbiVersion
        ) {
            diagnostics +=
                artifact.error(
                    kind = MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION,
                    message = (
                        "Macro artifact `${artifact.cjoPath}` ABI `${artifact.abiVersion}` does not " +
                            "match executor ABI `$expectedExecutorAbiVersion`."
                    ),
                    artifactPath = artifact.cjoPath,
                )
        }
        return diagnostics
    }

    /**
     * 构造重导出宏解析使用的 artifact 定位器。
     *
     * 调用方显式配置 `sdkHome` 时以配置为准（与 `MacroExpandPhase` 的
     * "不隐式选择机器级 SDK" 约定一致）。未配置时，若输入 artifact 本身来自 SDK stdlib，
     * 就从它自己的 `modules/<host>/…` 与 `runtime/lib/<host>/…` 路径反推 SDK 根：
     * 重导出宏的可执行包与入口包属于同一个 SDK，这是 artifact 自带的事实，
     * 不是对机器级 SDK 的猜测。
     */
    private fun createArtifactLocator(
        packages: List<MacroArtifactPackage>,
        sdkHome: String?,
    ): MacroArtifactLocator {
        if (!sdkHome.isNullOrBlank()) return MacroArtifactLocator(sdkHome = sdkHome)
        val derived =
            packages.mapNotNull { it.deriveSdkArtifactRoot() }.distinct().singleOrNull()
                ?: return MacroArtifactLocator(sdkHome = sdkHome)
        return MacroArtifactLocator(sdkHome = derived.home, host = derived.host)
    }

    /**
     * 从 SDK stdlib artifact 的路径反推 SDK 根目录与宿主库目录名。
     *
     * 官方 SDK 的固定布局是 `<sdk>/modules/<host>/[<pkg>/]<name>.cjo` 与
     * `<sdk>/runtime/lib/<host>/libcangjie-…`；只有两者结构都对上才返回结果，
     * 结构不匹配时返回 `null`，绝不兜底猜测。
     */
    private fun MacroArtifactPackage.deriveSdkArtifactRoot(): SdkArtifactRoot? {
        if (origin != MacroArtifactPackage.Origin.SDK_STDLIB) return null
        val cjo = File(cjoPath).absoluteFile
        val ancestors = generateSequence(cjo.parentFile) { it.parentFile }.take(6).toList()
        val modulesIndex = ancestors.indexOfFirst { it.name == "modules" }
        // modules 之上必须还有 SDK 根，之下必须紧邻宿主目录。
        if (modulesIndex < 1) return null
        val hostDir = ancestors[modulesIndex - 1]
        val sdkDir = ancestors.getOrNull(modulesIndex + 1) ?: return null
        val host = hostDir.name.ifBlank { return null }

        val runtimeLibDir = File(sdkDir, "runtime/lib/$host")
        if (!runtimeLibDir.isDirectory) return null
        val dynamicLib = File(dynamicLibPath).absoluteFile
        if (!dynamicLib.toPath().startsWith(runtimeLibDir.toPath())) return null
        return SdkArtifactRoot(home = sdkDir.path, host = host)
    }

    /** 由 SDK stdlib artifact 反推出的 SDK 根与宿主库目录名。 */
    private class SdkArtifactRoot(
        /** SDK 根目录。 */
        val home: String,
        /** `modules` / `runtime/lib` 下的宿主目录名。 */
        val host: String,
    )

    /**
     * 为重导出的宏解析真正执行宏的 artifact 包。
     */
    private fun resolveExecutableArtifact(
        exportedMacro: ResolvedExportedMacro,
        ownerArtifact: MacroArtifactPackage,
        providedArtifactsByPackage: Map<FqName, MacroArtifactPackage>,
        artifactLocator: MacroArtifactLocator,
        searchRoots: List<String>,
        cache: MutableMap<FqName, MacroArtifactPackage?>,
    ): MacroArtifactPackage? {
        if (exportedMacro.executablePackageFqName == ownerArtifact.packageFqName) {
            return ownerArtifact
        }
        cache[exportedMacro.executablePackageFqName]?.let { return it }
        val provided = providedArtifactsByPackage[exportedMacro.executablePackageFqName]
        if (provided != null) {
            cache[exportedMacro.executablePackageFqName] = provided
            return provided
        }

        val located =
            artifactLocator
                .locateCandidates(
                    packageDemands = setOf(exportedMacro.executablePackageFqName),
                    searchRoots = searchRoots,
                    explicitArtifacts = providedArtifactsByPackage.values.toList(),
                ).singleOrNull { it.packageFqName == exportedMacro.executablePackageFqName }
        cache[exportedMacro.executablePackageFqName] = located
        return located
    }

    /**
     * 校验重导出宏的可执行 artifact 是否存在且与声明目标匹配。
     */
    private fun validateExecutableArtifact(
        ownerArtifact: MacroArtifactPackage,
        ownerMacro: ResolvedExportedMacro,
        executableArtifact: MacroArtifactPackage,
        expectedExecutorAbiVersion: String?,
    ): List<MacroConstructionDiagnostic> {
        if (executableArtifact.packageFqName == ownerArtifact.packageFqName) return emptyList()

        val diagnostics = mutableListOf<MacroConstructionDiagnostic>()
        val visibleMacroFqName = macroFqName(ownerArtifact.packageFqName, ownerMacro.visibleName)
        val executableMacroFqName = ownerMacro.executableFqName

        if (!File(executableArtifact.cjoPath).isFile) {
            diagnostics +=
                ownerArtifact.error(
                    kind = MacroConstructionDiagnostic.Kind.MACRO_UNDEFINED_PACKAGE,
                    message = (
                        "Re-exported macro `${visibleMacroFqName.asString()}` resolves to `" +
                            "${executableMacroFqName.asString()}`, but the executable macro artifact `.cjo` " +
                            "was not found: ${executableArtifact.cjoPath}"
                    ),
                    artifactPath = executableArtifact.cjoPath,
                    relatedTargets = listOf(executableMacroFqName),
                )
            return diagnostics
        }
        if (!File(executableArtifact.dynamicLibPath).isFile) {
            diagnostics +=
                ownerArtifact.error(
                    kind = MacroConstructionDiagnostic.Kind.MACRO_CANNOT_OPEN_LIB,
                    message = (
                        "Re-exported macro `${visibleMacroFqName.asString()}` resolves to `" +
                            "${executableMacroFqName.asString()}`, but the executable macro dynamic library " +
                            "was not found: ${executableArtifact.dynamicLibPath}"
                    ),
                    artifactPath = executableArtifact.dynamicLibPath,
                    macroLibraryPath = executableArtifact.dynamicLibPath,
                    relatedTargets = listOf(executableMacroFqName),
                )
        }
        for (bchirPath in executableArtifact.dependenciesBchirPaths) {
            if (!File(bchirPath).isFile) {
                diagnostics +=
                    ownerArtifact.error(
                        kind = MacroConstructionDiagnostic.Kind.MACRO_CANNOT_FIND_DEPENDENCY_BCHIR,
                        message = (
                            "Re-exported macro `${visibleMacroFqName.asString()}` resolves to `" +
                                "${executableMacroFqName.asString()}`, but a dependency BCHIR of the executable " +
                                "macro artifact was not found: $bchirPath"
                        ),
                        artifactPath = bchirPath,
                        relatedTargets = listOf(executableMacroFqName),
                    )
            }
        }
        if (diagnostics.any { it.severity == MacroConstructionDiagnostic.Severity.ERROR }) {
            return diagnostics
        }

        val header =
            runCatching { readCjoHeader(File(executableArtifact.cjoPath)) }.getOrElse { error ->
                diagnostics +=
                    ownerArtifact.error(
                        kind = MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION,
                        message = (
                            "Re-exported macro `${visibleMacroFqName.asString()}` resolves to `" +
                                "${executableMacroFqName.asString()}`, but the executable macro artifact `.cjo` " +
                                "cannot be read: ${error.message.orEmpty()}"
                        ),
                        artifactPath = executableArtifact.cjoPath,
                        relatedTargets = listOf(executableMacroFqName),
                    )
                return diagnostics
            }
        if (header.fullPkgName != ownerMacro.executablePackageFqName.asString()) {
            diagnostics +=
                ownerArtifact.error(
                    kind = MacroConstructionDiagnostic.Kind.MACRO_UNDEFINED_PACKAGE,
                    message = (
                        "Re-exported macro `${visibleMacroFqName.asString()}` resolves to `" +
                            "${executableMacroFqName.asString()}`, but the executable artifact `" +
                            "${executableArtifact.cjoPath}` contains package `${header.fullPkgName}`."
                    ),
                    artifactPath = executableArtifact.cjoPath,
                    relatedTargets = listOf(executableMacroFqName),
                )
        }
        if (header.kind != PackageKind.Macro) {
            diagnostics +=
                ownerArtifact.error(
                    kind = MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION,
                    message = (
                        "Re-exported macro `${visibleMacroFqName.asString()}` resolves to `" +
                            "${executableMacroFqName.asString()}`, but package `" +
                            "${ownerMacro.executablePackageFqName.asString()}` is not a macro package " +
                            "artifact."
                    ),
                    artifactPath = executableArtifact.cjoPath,
                    relatedTargets = listOf(executableMacroFqName),
                )
        }
        if (ownerMacro.executableName !in header.topLevelMacroNames) {
            diagnostics +=
                ownerArtifact.error(
                    kind = MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION,
                    message = "Re-exported target `${executableMacroFqName.asString()}` is not a macro function declaration.",
                    artifactPath = executableArtifact.cjoPath,
                    relatedTargets = listOf(executableMacroFqName),
                )
        }
        val resolvedAbi = executableArtifact.abiVersion ?: ownerArtifact.abiVersion
        if (
            !resolvedAbi.isNullOrBlank() &&
            !expectedExecutorAbiVersion.isNullOrBlank() &&
            resolvedAbi != expectedExecutorAbiVersion
        ) {
            diagnostics +=
                ownerArtifact.error(
                    kind = MacroConstructionDiagnostic.Kind.MACRO_EXPECT_MACRO_DEFINITION,
                    message = (
                        "Re-exported macro `${visibleMacroFqName.asString()}` resolves to `" +
                            "${executableMacroFqName.asString()}`, but the executable artifact ABI `" +
                            "$resolvedAbi` does not match executor ABI `$expectedExecutorAbiVersion`."
                    ),
                    artifactPath = executableArtifact.cjoPath,
                    relatedTargets = listOf(executableMacroFqName),
                )
        }
        return diagnostics
    }

    /**
     * 读取 `.cjo` 文件头部元数据。
     */
    private fun readCjoHeader(file: File): CjoPackageHeader {
        val bytes = file.readBytes()
        val buffer = ByteBuffer.allocate(bytes.size)
        buffer.put(bytes)
        buffer.flip()
        return CjoPackageHeader.fromPackage(Package.getRootAsPackage(buffer))
    }

    /**
     * 计算文件 SHA-256，并在同一次解析中复用缓存。
     */
    private fun hashFile(
        path: String,
        cache: MutableMap<String, String>,
    ): String =
        cache.getOrPut(path) {
            val file = File(path)
            MessageDigest
                .getInstance("SHA-256")
                .digest(file.readBytes())
                .joinToString(separator = "") { byte -> "%02x".format(byte) }
        }

    /**
     * 基于当前 artifact 构造 artifact resolver 诊断。
     */
    private fun MacroArtifactPackage.error(
        kind: MacroConstructionDiagnostic.Kind,
        message: String,
        artifactPath: String? = null,
        macroLibraryPath: String? = null,
        relatedTargets: List<FqName> = emptyList(),
        relatedName: Name? = null,
        requiresParenthesizedCall: Boolean = false,
    ): MacroConstructionDiagnostic =
        MacroConstructionDiagnostic(
            severity = MacroConstructionDiagnostic.Severity.ERROR,
            message = message,
            kind = kind,
            artifactPackage = packageFqName,
            artifactPath = artifactPath,
            macroLibraryPath = macroLibraryPath,
            diagnosticOrigin = MacroConstructionDiagnostic.Origin.ARTIFACT_RESOLVER,
            compileInvocationId = compileInvocationId,
            sourceDiagnosticsRef = sourceDiagnosticsRef,
            relatedTargets = relatedTargets,
            relatedName = relatedName,
            requiresParenthesizedCall = requiresParenthesizedCall,
        )

    /**
     * 组合包名和宏名得到宏全限定名。
     */
    private fun macroFqName(
        packageFqName: FqName,
        name: Name,
    ): FqName = if (packageFqName.isRoot) FqName.topLevel(name) else packageFqName.child(name)

    /**
     * 已解析的导出宏信息。
     */
    private data class ResolvedExportedMacro(
        /** 真实声明属性，不能仅凭包种类把普通函数或包装函数当成宏。 */
        val isMacro: Boolean,
        /** 真实声明的物理索引与参数个数，保持同名宏重载。 */
        val signatures: List<CjoMacroSignature>,
        /**
         * 当前包对外可见的宏名称。
         */
        val visibleName: Name,
        /**
         * 真正执行宏所在的包。
         */
        val executablePackageFqName: FqName,
        /**
         * 真正执行宏的名称。
         */
        val executableName: Name,
    ) {
        /**
         * 真正执行宏的全限定名。
         */
        val executableFqName: FqName
            get() =
                if (executablePackageFqName.isRoot) {
                    FqName.topLevel(executableName)
                } else {
                    executablePackageFqName.child(executableName)
                }
    }
}
