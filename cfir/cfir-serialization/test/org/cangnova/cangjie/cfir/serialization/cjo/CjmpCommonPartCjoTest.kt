@file:OptIn(ExperimentalUnsignedTypes::class)

package org.cangnova.cangjie.cfir.serialization.cjo

import PackageFormat.DeclKind
import PackageFormat.Package
import com.google.flatbuffers.FlatBufferBuilder
import org.cangnova.cangjie.LanguageVersion
import org.cangnova.cangjie.LanguageVersionSettingsImpl
import org.cangnova.cangjie.cfir.common.CfirBinaryDependenciesModuleData
import org.cangnova.cangjie.cfir.scopes.CfirCangJieScopeProvider
import org.cangnova.cangjie.cfir.serialization.CjoConstants
import org.cangnova.cangjie.cfir.serialization.provider.CfirDeserializedSymbolProvider
import org.cangnova.cangjie.cfir.session.CfirCjmpLoadDiagnostic
import org.cangnova.cangjie.cfir.session.CfirCjmpMode
import org.cangnova.cangjie.cfir.session.CfirCjmpOptimizationLevel
import org.cangnova.cangjie.cfir.session.CfirCjmpSettingsComponent
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.registerCliCompilerAndCommonComponents
import org.cangnova.cangjie.metadata.model.Attribute
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.test.cjoFixtureModuleDataProvider
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * CJMP common part cjo 的写出 / 读回与加载门验收（计划 Phase 4.2 与 4.3）。
 *
 * 覆盖：
 * - 写侧属性位（COMMON / FROM_COMMON_PART / COMMON_WITH_DEFAULT）与包级 CJMP 字段
 *  （`Package.options`、`FileInfo.feature`）的往返一致；
 * - 加载门四条的判定（版本 / 包名 / features 子集 / 编译选项）；
 * - alpha.05 起普通库和显式 common-part 共用格式版本门，并由实际消费者选择语言版本。
 */
class CjmpCommonPartCjoTest {
    /** 按官方 AttributePack 位布局构造属性位图。 */
    private fun attributeWords(vararg attributes: Attribute): List<ULong> {
        val max = attributes.maxOf { it.ordinal }
        val words = ULongArray(max / 64 + 1)
        attributes.forEach { attribute ->
            words[attribute.ordinal / 64] = words[attribute.ordinal / 64] or (1uL shl (attribute.ordinal % 64))
        }
        return words.toList()
    }

    private fun cjmpMetadata(
        packageName: String = "sample.cjmp",
        includeCjmpBits: Boolean = true,
        fileFeatures: List<List<String>> = listOf(listOf("Foo"), listOf("Bar", "Baz")),
        options: CjoModuleOptionMetadata? = CjoModuleOptionMetadata(debug = true, optLevel = 2u),
    ): CjoPackageMetadata = CjoPackageMetadata(
        fullPackageName = packageName,
        moduleName = "sample",
        schemaProfile = CjoSchemaProfile.OFFICIAL_CJMP,
        allFiles = listOf("$packageName/common.cj"),
        fileInfo = listOf(
            CjoFileInfoMetadata(
                fileId = 1u,
                begin = CjoPositionMetadata(file = 1u, line = 1, column = 0),
                end = CjoPositionMetadata(file = 1u, line = 3, column = 1),
                feature = CjoFeaturesDirectiveMetadata(features = fileFeatures),
            ),
        ),
        options = options,
        declarations = listOf(
            CjoPackageDeclaration(
                identifier = "Platform",
                kind = DeclKind.FuncDecl,
                attributes = if (includeCjmpBits) {
                    attributeWords(Attribute.COMMON, Attribute.FROM_COMMON_PART, Attribute.COMMON_WITH_DEFAULT)
                } else {
                    emptyList()
                },
            ),
        ),
    )

    @Test
    fun `cjmp common part cjo round-trips package level cjmp facts`() {
        val bytes = CjoPackageWriter.toByteArray(cjmpMetadata())
        val pkg = Package.getRootAsPackage(ByteBuffer.wrap(bytes))
        val header = CjoPackageHeader.fromPackage(pkg)

        assertEquals(CjmpCommonPartLoadGate.supportedVersion, header.cjoVersion)
        assertEquals(CjoModuleOptionInfo(debug = true, optLevel = 2u), header.options)
        assertEquals(
            mapOf("sample.cjmp/common.cj" to listOf(listOf("Foo"), listOf("Bar", "Baz"))),
            header.fileFeatures,
        )
        assertTrue(header.isCjmpCommonPart, "declaration carries CJMP attribute bits")

        val decl = assertNotNull(pkg.allDecls(0))
        val words = (0 until decl.attributesLength).map { decl.attributes(it) }
        assertEquals(
            attributeWords(Attribute.COMMON, Attribute.FROM_COMMON_PART, Attribute.COMMON_WITH_DEFAULT),
            words,
        )
    }

    @Test
    fun `cjmp facts stay absent for plain packages`() {
        val bytes = CjoPackageWriter.toByteArray(
            CjoPackageMetadata(
                fullPackageName = "sample.plain",
                moduleName = "sample",
                schemaProfile = CjoSchemaProfile.OFFICIAL_V1_1_3,
            ),
        )
        val header = CjoPackageHeader.fromPackage(Package.getRootAsPackage(ByteBuffer.wrap(bytes)))
        assertNull(header.options)
        assertTrue(header.fileFeatures.isEmpty())
        assertTrue(!header.isCjmpCommonPart)
    }

    @Test
    fun `format version gate rejects missing or unsupported versions`() {
        val missing = CjmpCommonPartLoadGate.checkFormatVersion("sample.cjmp", null)
        assertNotNull(missing)
        assertEquals(org.cangnova.cangjie.cfir.session.CfirCjmpLoadDiagnosticKind.CJO_VERSION, missing.kind)

        val tooNew = CjmpCommonPartLoadGate.checkFormatVersion(
            "sample.cjmp",
            CjoModuleVersion(major = 0u, minor = 2u, patch = 0u),
        )
        assertNotNull(tooNew)

        val wrongMajor = CjmpCommonPartLoadGate.checkFormatVersion(
            "sample.cjmp",
            CjoModuleVersion(major = 1u, minor = 0u, patch = 0u),
        )
        assertNotNull(wrongMajor)

        assertNull(
            CjmpCommonPartLoadGate.checkFormatVersion("sample.cjmp", CjmpCommonPartLoadGate.supportedVersion),
        )
        assertNull(
            CjmpCommonPartLoadGate.checkFormatVersion(
                "sample.cjmp",
                CjmpCommonPartLoadGate.supportedVersion.copy(patch = UByte.MAX_VALUE),
            ),
            "the official format gate compares major/minor and ignores patch",
        )
    }

    @Test
    fun `package name gate reports mismatch`() {
        assertNull(CjmpCommonPartLoadGate.checkPackageName("sample.cjmp", "sample.cjmp"))
        val mismatch = CjmpCommonPartLoadGate.checkPackageName("sample.cjmp", "other.pkg")
        assertNotNull(mismatch)
        assertEquals(org.cangnova.cangjie.cfir.session.CfirCjmpLoadDiagnosticKind.WRONG_PACKAGE, mismatch.kind)
    }

    @Test
    fun `format compatibility starts at alpha five for ordinary and explicit common CJO inputs`() {
        val packageName = "sample.cjmp"
        val root = Files.createTempDirectory("cjo-format-version-boundary")
        try {
            val bytes = CjoPackageWriter.toByteArray(
                CjoPackageMetadata(
                    fullPackageName = packageName,
                    moduleName = "sample",
                    cjoVersion = CjoFormatVersion(
                        major = CjmpCommonPartLoadGate.supportedVersion.major,
                        minor = (CjmpCommonPartLoadGate.supportedVersion.minor.toInt() + 1).toUByte(),
                        patch = CjmpCommonPartLoadGate.supportedVersion.patch,
                    ),
                ),
            )
            val ordinaryPath = root.resolve("ordinary").resolve(CjoConstants.packageNameToPath(packageName))
            ordinaryPath.parent.createDirectories()
            Files.write(ordinaryPath, bytes)
            val commonPath = root.resolve("explicit-common.cjo")
            Files.write(commonPath, bytes)

            fun manager(languageVersion: LanguageVersion, explicitCommon: Boolean): CjoManager = CjoManager(
                searchPath = CjoSearchPath { key -> if (key == "CANGJIE_LIBRARY") root.resolve("ordinary").toString() else null },
                formatVersionPolicy = CjoFormatVersionPolicy.Compilation(
                    LanguageVersionSettingsImpl(languageVersion),
                ),
                explicitCommonPartPaths = if (explicitCommon) listOf(commonPath) else emptyList(),
            )

            val oldCommonCompiler = manager(LanguageVersion.CANGJIE_1_3_0_ALPHA_04, explicitCommon = true)
            assertNotNull(oldCommonCompiler.loadPackageSnapshot(packageName), "alpha.04 keeps the legacy load behavior")
            assertTrue(oldCommonCompiler.loadDiagnostics(packageName).isEmpty())

            val oldOrdinaryCompiler = manager(LanguageVersion.CANGJIE_1_3_0_ALPHA_04, explicitCommon = false)
            assertNotNull(oldOrdinaryCompiler.loadPackageSnapshot(packageName), "alpha.04 also keeps legacy ordinary CJO loading")
            assertTrue(oldOrdinaryCompiler.loadDiagnostics(packageName).isEmpty())

            val newOrdinaryCompiler = manager(LanguageVersion.CANGJIE_1_3_0_ALPHA_05, explicitCommon = false)
            assertNull(newOrdinaryCompiler.loadPackageSnapshot(packageName), "alpha.05 checks ordinary CJO format compatibility")
            assertEquals(
                org.cangnova.cangjie.cfir.session.CfirCjmpLoadDiagnosticKind.CJO_VERSION,
                newOrdinaryCompiler.loadDiagnostics(packageName).single().kind,
            )

            val newCommonCompiler = manager(LanguageVersion.CANGJIE_1_3_0_ALPHA_05, explicitCommon = true)
            assertNull(newCommonCompiler.loadPackageSnapshot(packageName), "alpha.05 rejects a newer common-part CJO format")
            assertEquals(
                org.cangnova.cangjie.cfir.session.CfirCjmpLoadDiagnosticKind.CJO_VERSION,
                newCommonCompiler.loadDiagnostics(packageName).single().kind,
            )
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `binary library defers common CJO format compatibility to its consumer session`() {
        val packageName = "sample.cjmp"
        val root = Files.createTempDirectory("cjo-format-version-consumer")
        try {
            val commonPath = root.resolve("explicit-common.cjo")
            Files.write(
                commonPath,
                CjoPackageWriter.toByteArray(
                    cjmpMetadata(packageName).copy(
                        cjoVersion = CjoFormatVersion(
                            major = CjmpCommonPartLoadGate.supportedVersion.major,
                            minor = (CjmpCommonPartLoadGate.supportedVersion.minor.toInt() + 1).toUByte(),
                            patch = CjmpCommonPartLoadGate.supportedVersion.patch,
                        ),
                    ),
                ),
            )
            val manager = CjoManager(
                searchPath = CjoSearchPath { null },
                formatVersionPolicy = CjoFormatVersionPolicy.DeferredToConsumerSession,
                explicitCommonPartPaths = listOf(commonPath),
            )

            assertNotNull(manager.loadPackageSnapshot(packageName))
            assertTrue(manager.loadDiagnostics(packageName).isEmpty())
            assertNull(
                CjoFormatVersionPolicy.Compilation(
                    LanguageVersionSettingsImpl(LanguageVersion.CANGJIE_1_3_0_ALPHA_04),
                ).checkFormatVersion(packageName, CjmpCommonPartLoadGate.supportedVersion.copy(minor = 2u.toUByte())),
                "alpha.04 preserves the legacy consumer behavior",
            )
            assertNotNull(
                CjoFormatVersionPolicy.Compilation(
                    LanguageVersionSettingsImpl(LanguageVersion.CANGJIE_1_3_0_ALPHA_05),
                ).checkFormatVersion(
                    packageName,
                    CjmpCommonPartLoadGate.supportedVersion.copy(minor = 2u.toUByte()),
                ),
                "alpha.05 applies the compatibility gate in the consuming compilation",
            )
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    /** 格式约束来自官方 reader；ordinary 输入不因缺少 CJMP 属性而跳过格式检查。 */
    @Test
    fun `ordinary CJO format loading applies major minor missing and patch rules at the language boundary`() {
        val supported = CjmpCommonPartLoadGate.supportedVersion
        val cases =
            listOf(
                null to false,
                supported.copy(major = (supported.major.toInt() + 1).toUByte()) to false,
                supported.copy(minor = (supported.minor.toInt() + 1).toUByte()) to false,
                supported.copy(minor = 0u) to true,
                supported.copy(patch = UByte.MAX_VALUE) to true,
            )
        val root = Files.createTempDirectory("ordinary-cjo-format-rules")
        try {
            for ((index, case) in cases.withIndex()) {
                val (version, acceptedByCurrentReader) = case
                val packageName = "ordinary.version$index"
                val target = root.resolve(CjoConstants.packageNameToPath(packageName))
                target.parent.createDirectories()
                val bytes =
                    if (version == null) {
                        // 高层 writer 默认补当前版本；缺字段负例直接保存实际省略 cjoVersion 的 wire。
                        val builder = FlatBufferBuilder()
                        val name = builder.createString(packageName)
                        Package.startPackage(builder)
                        Package.addFullPkgName(builder, name)
                        Package.addModuleName(builder, name)
                        Package.finishPackageBuffer(builder, Package.endPackage(builder))
                        builder.sizedByteArray().also {
                            assertNull(Package.getRootAsPackage(ByteBuffer.wrap(it)).cjoVersion)
                        }
                    } else {
                        CjoPackageWriter.toByteArray(
                            CjoPackageMetadata(
                                fullPackageName = packageName,
                                moduleName = packageName,
                                cjoVersion = CjoFormatVersion(version.major, version.minor, version.patch),
                            ),
                        )
                    }
                Files.write(target, bytes)
                for (language in listOf(LanguageVersion.CANGJIE_1_1_3, LanguageVersion.CANGJIE_1_3_0_ALPHA_04)) {
                    val legacy =
                        CjoManager(
                            CjoSearchPath { key -> if (key == "CANGJIE_LIBRARY") root.toString() else null },
                            CjoFormatVersionPolicy.Compilation(LanguageVersionSettingsImpl(language)),
                        )
                    assertNotNull(legacy.loadPackageSnapshot(packageName), "$language does not enable the format gate")
                    assertTrue(legacy.loadDiagnostics(packageName).isEmpty())
                }
                val current =
                    CjoManager(
                        CjoSearchPath { key -> if (key == "CANGJIE_LIBRARY") root.toString() else null },
                        CjoFormatVersionPolicy.Compilation(
                            LanguageVersionSettingsImpl(LanguageVersion.CANGJIE_1_3_0_ALPHA_05),
                        ),
                    )
                val loaded = current.loadPackageSnapshot(packageName)
                if (acceptedByCurrentReader) {
                    assertNotNull(loaded, "same major and an older minor or different patch are compatible: $version")
                    assertTrue(current.loadDiagnostics(packageName).isEmpty())
                } else {
                    assertNull(loaded, "missing version, different major and newer minor are incompatible: $version")
                    val diagnostic = current.loadDiagnostics(packageName).single() as CfirCjmpLoadDiagnostic.CjoVersion
                    assertEquals(version?.toString(), diagnostic.actualVersion)
                    assertEquals(supported.major.toInt(), diagnostic.supportedMajor)
                    assertEquals(supported.minor.toInt(), diagnostic.supportedMinor)
                }
            }
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    /** 库 session 的 Deferred 策略不缓存某个消费者的拒绝，三种编译模式都使用实际语言版本。 */
    @Test
    fun `deferred ordinary CJO format facts stay independent for legacy and current consumer sessions`() {
        val packageName = "ordinary.sharedversion"
        val version = CjmpCommonPartLoadGate.supportedVersion.copy(minor = 2u, patch = 7u)
        val root = Files.createTempDirectory("ordinary-cjo-deferred-consumers")
        try {
            val target = root.resolve(CjoConstants.packageNameToPath(packageName))
            target.parent.createDirectories()
            Files.write(
                target,
                CjoPackageWriter.toByteArray(
                    CjoPackageMetadata(
                        fullPackageName = packageName,
                        moduleName = packageName,
                        cjoVersion = CjoFormatVersion(version.major, version.minor, version.patch),
                    ),
                ),
            )
            val manager =
                CjoManager(
                    CjoSearchPath { key -> if (key == "CANGJIE_LIBRARY") root.toString() else null },
                    CjoFormatVersionPolicy.DeferredToConsumerSession,
                )
            val snapshot = assertNotNull(manager.loadPackageSnapshot(packageName))
            val librarySession =
                object : CfirSession(CfirSession.Kind.Library) {}.also {
                    it.registerCliCompilerAndCommonComponents(LanguageVersionSettingsImpl.DEFAULT)
                }
            val libraryModule =
                CfirBinaryDependenciesModuleData(Name.special("<ordinary-cjo-version-library>")).apply {
                    bindSession(librarySession)
                }
            val provider =
                CfirDeserializedSymbolProvider(
                    librarySession,
                    manager,
                    CfirCangJieScopeProvider(),
                    libraryModule,
                    moduleDataProvider = cjoFixtureModuleDataProvider(libraryModule, setOf(target)),
                )

            fun consumer(
                language: LanguageVersion,
                mode: CfirCjmpMode,
            ): CfirSession =
                object : CfirSession(CfirSession.Kind.Source) {}.also { session ->
                    session.registerCliCompilerAndCommonComponents(LanguageVersionSettingsImpl(language))
                    session.register(CfirCjmpSettingsComponent::class, CfirCjmpSettingsComponent(explicitMode = mode))
                }

            for (mode in CfirCjmpMode.entries) {
                val legacy = consumer(LanguageVersion.CANGJIE_1_3_0_ALPHA_04, mode)
                val current = consumer(LanguageVersion.CANGJIE_1_3_0_ALPHA_05, mode)
                assertTrue(provider.getCjmpLoadDiagnostics(FqName(packageName), legacy).isEmpty(), "$mode legacy consumer")
                val diagnostic =
                    provider
                        .getCjmpLoadDiagnostics(FqName(packageName), current)
                        .single() as CfirCjmpLoadDiagnostic.CjoVersion
                assertEquals(version.toString(), diagnostic.actualVersion)
                assertTrue(provider.getCjmpLoadDiagnostics(FqName(packageName), legacy).isEmpty(), "$mode legacy retry")
                assertSame(snapshot, manager.loadPackageSnapshot(packageName), "consumer checks preserve the shared snapshot")
                assertTrue(manager.loadDiagnostics(packageName).isEmpty(), "consumer diagnostics do not poison the shared manager")
            }
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `module format versions render their actual numeric fields in load diagnostics`() {
        assertEquals("12.34.56", CjoModuleVersion(12u, 34u, 56u).toString())
        val unsupported = CjmpCommonPartLoadGate.supportedVersion.copy(minor = 2u, patch = 7u)
        val diagnostic =
            CjmpCommonPartLoadGate.checkFormatVersion("ordinary.version", unsupported) as CfirCjmpLoadDiagnostic.CjoVersion
        assertEquals("${unsupported.major}.${unsupported.minor}.${unsupported.patch}", diagnostic.actualVersion)
    }

    @Test
    fun `features gate requires common features to be a subset of the child set`() {
        val commonFileFeatures = mapOf("common.cj" to listOf(listOf("Foo"), listOf("Bar", "Baz")))
        assertTrue(
            CjmpCommonPartLoadGate.checkFeaturesSubset(
                packageName = "sample.cjmp",
                commonFileFeatures = commonFileFeatures,
                specificFeatures = setOf("Foo", "Bar.Baz", "Extra"),
            ).isEmpty(),
        )
        val notSubset = CjmpCommonPartLoadGate.checkFeaturesSubset(
            packageName = "sample.cjmp",
            commonFileFeatures = commonFileFeatures,
            specificFeatures = setOf("Foo"),
        ).single() as CfirCjmpLoadDiagnostic.FeaturesNotSubset
        assertEquals(
            org.cangnova.cangjie.cfir.session.CfirCjmpLoadDiagnosticKind.FEATURE_NOT_SUBSET,
            notSubset.kind,
        )
        assertEquals(listOf("Bar.Baz"), notSubset.extraFeatures)
    }

    @Test
    fun `options gate reports missing and mismatched compile options`() {
        val missing = CjmpCommonPartLoadGate.checkOptions(
            packageName = "sample.cjmp",
            options = null,
            debug = false,
            optLevel = CfirCjmpOptimizationLevel.O0,
        )
        assertEquals(1, missing.size)
        assertTrue(!missing.single().isError, "missing options is a warning (module_common_cjo_no_options)")

        val mismatched = CjmpCommonPartLoadGate.checkOptions(
            packageName = "sample.cjmp",
            options = CjoModuleOptionInfo(debug = true, optLevel = 2u),
            debug = false,
            optLevel = CfirCjmpOptimizationLevel.O1,
        )
        assertEquals(2, mismatched.size)

        assertTrue(
            CjmpCommonPartLoadGate.checkOptions(
                packageName = "sample.cjmp",
                options = CjoModuleOptionInfo(debug = false, optLevel = 1u),
                debug = false,
                optLevel = CfirCjmpOptimizationLevel.O1,
            ).isEmpty(),
        )

        for (unsupportedLevel in listOf(6u.toUByte(), UByte.MAX_VALUE)) {
            val unsupported = CjmpCommonPartLoadGate.checkOptions(
                packageName = "sample.cjmp",
                options = CjoModuleOptionInfo(debug = false, optLevel = unsupportedLevel),
                debug = false,
                optLevel = CfirCjmpOptimizationLevel.O1,
            )
            assertEquals(1, unsupported.size, "unknown CJO level $unsupportedLevel is rejected without throwing")
            assertEquals(
                org.cangnova.cangjie.cfir.session.CfirCjmpLoadDiagnosticKind.OPT_LEVEL_MISMATCH,
                unsupported.single().kind,
            )
            assertEquals(
                "unsupported CJO optimization-level value $unsupportedLevel",
                (unsupported.single() as org.cangnova.cangjie.cfir.session.CfirCjmpLoadDiagnostic.OptLevelMismatch)
                    .commonOptLevel,
            )
        }
    }

    @Test
    fun `cjo manager refuses a cjo whose package name does not match the request`() {
        val root = Files.createTempDirectory("cjmp-cjo-gate")
        try {
            // 旧路径约定：`sample/cjmp.cjo` 对应包 `sample.cjmp`，但包头写的是别的包名。
            val target: Path = root.resolve(CjoConstants.packageNameToPath("sample.cjmp"))
            target.parent.createDirectories()
            Files.write(
                target,
                CjoPackageWriter.toByteArray(cjmpMetadata(packageName = "other.pkg")),
            )

            val manager = CjoManager(
                CjoSearchPath { name -> if (name == "CANGJIE_LIBRARY") root.toString() else null },
                CjoFormatVersionPolicy.Compilation(org.cangnova.cangjie.LanguageVersionSettingsImpl.DEFAULT),
            )
            assertNull(manager.loadPackageSnapshot("sample.cjmp"), "mismatched package must be refused")

            val diagnostics = manager.loadDiagnostics("sample.cjmp")
            assertEquals(1, diagnostics.size)
            assertEquals(
                org.cangnova.cangjie.cfir.session.CfirCjmpLoadDiagnosticKind.WRONG_PACKAGE,
                diagnostics.single().kind,
            )
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `cjo manager accepts a cjmp cjo with a matching package name`() {
        val root = Files.createTempDirectory("cjmp-cjo-ok")
        try {
            val target: Path = root.resolve(CjoConstants.packageNameToPath("sample.cjmp"))
            target.parent.createDirectories()
            Files.write(target, CjoPackageWriter.toByteArray(cjmpMetadata()))

            val manager = CjoManager(
                CjoSearchPath { name -> if (name == "CANGJIE_LIBRARY") root.toString() else null },
                CjoFormatVersionPolicy.Compilation(org.cangnova.cangjie.LanguageVersionSettingsImpl.DEFAULT),
            )
            val loaded = assertNotNull(manager.loadPackageSnapshot("sample.cjmp"))
            assertTrue(loaded.header.isCjmpCommonPart)
            assertEquals(CjoModuleOptionInfo(debug = true, optLevel = 2u), loaded.header.options)
            assertTrue(manager.loadDiagnostics("sample.cjmp").isEmpty())
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `missing explicit common input rejects its preload without blocking ordinary package loading`() {
        val root = Files.createTempDirectory("cjmp-cjo-explicit-missing")
        try {
            val fallback = root.resolve(CjoConstants.packageNameToPath("sample.cjmp"))
            fallback.parent.createDirectories()
            Files.write(fallback, CjoPackageWriter.toByteArray(cjmpMetadata()))
            val missingExplicitPath = root.resolve("missing-common.cjo")

            val manager = CjoManager(
                searchPath = CjoSearchPath { name -> if (name == "CANGJIE_LIBRARY") root.toString() else null },
                formatVersionPolicy = CjoFormatVersionPolicy.Compilation(
                    org.cangnova.cangjie.LanguageVersionSettingsImpl.DEFAULT,
                ),
                explicitCommonPartPaths = listOf(missingExplicitPath),
            )
            val common = manager.preloadCommonPart("sample.cjmp", listOf(missingExplicitPath))
            assertTrue(common.packages.isEmpty(), "common source 准入不能回退到同名 ordinary CJO。")

            val diagnostic = common.diagnostics.single() as CfirCjmpLoadDiagnostic.InputFileInvalid
            assertEquals(
                org.cangnova.cangjie.cfir.session.CfirCjmpLoadDiagnosticKind.INPUT_FILE_INVALID,
                diagnostic.kind,
            )
            assertEquals(missingExplicitPath.toAbsolutePath().normalize().toString(), diagnostic.path)
            assertTrue(manager.loadDiagnostics("sample.cjmp").isEmpty(), "缺失 common 路径只属于该消费者的 preload。")
            assertNotNull(manager.loadPackageSnapshot("sample.cjmp"), "ordinary import 仍使用自己的包名与搜索根。")
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    /** 显式参数选中真实文件，包名来自该文件 header，与文件名或扩展名无关。 */
    @Test
    fun `common preload accepts an arbitrary file name and reuses its normalized selected path`() {
        val root = Files.createTempDirectory("common-arbitrary-file-name")
        try {
            val path = root.resolve("opaque-parent.input")
            Files.write(path, CjoPackageWriter.toByteArray(cjmpMetadata()))
            val manager =
                CjoManager(
                    CjoSearchPath { null },
                    CjoFormatVersionPolicy.Compilation(LanguageVersionSettingsImpl.DEFAULT),
                    explicitCommonPartPaths = listOf(path),
                )
            val result = manager.preloadCommonPart("sample.cjmp", listOf(path))
            assertTrue(result.diagnostics.isEmpty())
            val loaded = result.packages.single()
            assertEquals("sample.cjmp", loaded.header.fullPkgName)
            assertEquals(path.toAbsolutePath().normalize(), loaded.sourcePath)
            assertSame(
                result,
                manager.preloadCommonPart("sample.cjmp", listOf(path.parent.resolve(".").resolve(path.fileName))),
                "等价规范路径必须复用同一选择结果。",
            )
            assertSame(loaded, manager.loadedPackageSnapshot(path))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    /** 任意文件名的错包诊断归属于 expected source package，不影响同一 header 的合法 ordinary 查询。 */
    @Test
    fun `wrong package common preload diagnostics stay scoped to the requesting source package`() {
        val root = Files.createTempDirectory("common-arbitrary-wrong-package")
        try {
            val actualPackage = "actual.parent"
            val path = root.resolve("parent-with-unrelated-name.bin")
            Files.write(path, CjoPackageWriter.toByteArray(cjmpMetadata(actualPackage)))
            val manager =
                CjoManager(
                    CjoSearchPath { null },
                    CjoFormatVersionPolicy.Compilation(LanguageVersionSettingsImpl.DEFAULT),
                    explicitCommonPartPaths = listOf(path),
                )
            val wrong = manager.preloadCommonPart("expected.source", listOf(path))
            assertTrue(wrong.packages.isEmpty())
            val diagnostic = wrong.diagnostics.single() as CfirCjmpLoadDiagnostic.WrongPackage
            assertEquals("expected.source", diagnostic.requestedPackageName)
            assertEquals(actualPackage, diagnostic.actualPackageName)
            assertTrue(manager.loadDiagnostics("expected.source").isEmpty())
            assertTrue(manager.loadDiagnostics(actualPackage).isEmpty())

            val accepted = manager.preloadCommonPart(actualPackage, listOf(path))
            assertTrue(accepted.diagnostics.isEmpty())
            val ordinary = assertNotNull(manager.loadPackageSnapshot(actualPackage))
            assertSame(accepted.packages.single(), ordinary)
            assertSame(wrong, manager.preloadCommonPart("expected.source", listOf(path)))
            assertSame(accepted, manager.preloadCommonPart(actualPackage, listOf(path)))
            assertTrue(manager.loadDiagnostics(actualPackage).isEmpty())
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    /** 每个消费者的路径集合及顺序都是选择键，不能按包名合并或让先前错包结果污染其他 parent。 */
    @Test
    fun `different common selected path sets preserve independent package order and scoped failures`() {
        val root = Files.createTempDirectory("common-selected-parent-sets")
        try {
            val first = root.resolve("first-parent.data")
            val second = root.resolve("second-parent.data")
            val wrong = root.resolve("wrong-parent.data")
            Files.write(first, CjoPackageWriter.toByteArray(cjmpMetadata().copy(moduleName = "first-parent")))
            Files.write(second, CjoPackageWriter.toByteArray(cjmpMetadata().copy(moduleName = "second-parent")))
            Files.write(wrong, CjoPackageWriter.toByteArray(cjmpMetadata("other.package")))
            val manager =
                CjoManager(
                    CjoSearchPath { null },
                    CjoFormatVersionPolicy.Compilation(LanguageVersionSettingsImpl.DEFAULT),
                    explicitCommonPartPaths = listOf(first, second, wrong),
                )
            val rejected = manager.preloadCommonPart("sample.cjmp", listOf(first, wrong, second))
            assertEquals(1, rejected.diagnostics.size)
            assertEquals("other.package", (rejected.diagnostics.single() as CfirCjmpLoadDiagnostic.WrongPackage).actualPackageName)
            assertTrue(rejected.packages.all { it.header.fullPkgName == "sample.cjmp" })

            val forward = manager.preloadCommonPart("sample.cjmp", listOf(first, second))
            val reverse = manager.preloadCommonPart("sample.cjmp", listOf(second, first))
            val firstOnly = manager.preloadCommonPart("sample.cjmp", listOf(first))
            val secondOnly = manager.preloadCommonPart("sample.cjmp", listOf(second))
            assertTrue(forward.diagnostics.isEmpty())
            assertTrue(reverse.diagnostics.isEmpty())
            assertTrue(firstOnly.diagnostics.isEmpty())
            assertTrue(secondOnly.diagnostics.isEmpty())
            assertEquals(listOf(first, second).map { it.toAbsolutePath().normalize() }, forward.packages.map { it.sourcePath })
            assertEquals(listOf(second, first).map { it.toAbsolutePath().normalize() }, reverse.packages.map { it.sourcePath })
            assertSame(forward.packages[0], firstOnly.packages.single())
            assertSame(forward.packages[1], secondOnly.packages.single())
            assertSame(forward.packages[0], reverse.packages[1])
            assertSame(forward.packages[1], reverse.packages[0])
            assertSame(forward, manager.preloadCommonPart("sample.cjmp", listOf(first, second)))
            assertSame(rejected, manager.preloadCommonPart("sample.cjmp", listOf(first, wrong, second)))
            assertTrue(manager.loadDiagnostics("sample.cjmp").isEmpty())
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    /** 失效 common source 准入不改变普通包的加载域，显式路径目录也不变成普通 import 根。 */
    @Test
    fun `missing common preload does not block ordinary standard library and other import packages`() {
        val root = Files.createTempDirectory("common-preload-ordinary-isolation")
        try {
            val ordinaryRoot = root.resolve("ordinary").createDirectories()
            for (packageName in listOf("std.core", "ordinary.library")) {
                val target = ordinaryRoot.resolve(CjoConstants.packageNameToPath(packageName))
                target.parent.createDirectories()
                Files.write(target, CjoPackageWriter.toByteArray(CjoPackageMetadata(packageName, packageName)))
            }
            val missing = root.resolve("common-only-directory").resolve("missing-parent.cjo")
            val manager =
                CjoManager(
                    CjoSearchPath { key -> if (key == "CANGJIE_LIBRARY") ordinaryRoot.toString() else null },
                    CjoFormatVersionPolicy.Compilation(LanguageVersionSettingsImpl.DEFAULT),
                    explicitCommonPartPaths = listOf(missing),
                )
            val result = manager.preloadCommonPart("source.withmissingparent", listOf(missing))
            assertTrue(result.packages.isEmpty())
            assertEquals(
                missing.toAbsolutePath().normalize().toString(),
                (result.diagnostics.single() as CfirCjmpLoadDiagnostic.InputFileInvalid).path,
            )
            for (packageName in listOf("std.core", "ordinary.library")) {
                val ordinary = assertNotNull(manager.loadPackageSnapshot(packageName))
                assertEquals(packageName, ordinary.header.fullPkgName)
                assertTrue(manager.loadDiagnostics(packageName).isEmpty())
            }
            assertTrue(manager.loadDiagnostics("source.withmissingparent").isEmpty())
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
