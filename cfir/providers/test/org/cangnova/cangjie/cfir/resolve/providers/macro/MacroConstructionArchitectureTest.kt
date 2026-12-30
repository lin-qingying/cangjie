package org.cangnova.cangjie.cfir.resolve.providers.macro

import org.cangnova.cangjie.annotations.BuiltInAnnotationRegistry
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.common.CfirPlatform
import org.cangnova.cangjie.cfir.common.CfirSourceModuleData
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirMacroDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.builder.buildFile
import org.cangnova.cangjie.cfir.declarations.builder.buildImport
import org.cangnova.cangjie.cfir.declarations.builder.buildMacroDeclaration
import org.cangnova.cangjie.cfir.declarations.builder.buildPackageDirective
import org.cangnova.cangjie.cfir.declarations.builder.buildValueParameter
import org.cangnova.cangjie.cfir.declarations.impl.CfirDeclarationStatusImpl
import org.cangnova.cangjie.cfir.resolve.providers.CfirProviderImpl
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.symbols.CfirFileSymbol
import org.cangnova.cangjie.cfir.symbols.CfirMacroDeclarationSymbol
import org.cangnova.cangjie.cfir.symbols.CfirValueParameterSymbol
import org.cangnova.cangjie.cfir.symbols.ConeClassLikeLookupTagImpl
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.builder.buildImplicitTypeRef
import org.cangnova.cangjie.cfir.types.builder.buildResolvedTypeRef
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.platform.CangJiePlatforms
import org.cangnova.cangjie.source.CjOffsetsOnlySourceElement
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/**
 * 验证宏构造架构中的符号索引、导入绑定、provider 记录和展开来源注册行为。
 */
class MacroConstructionArchitectureTest {
    /**
     * 验证源宏包 public 宏会进入同包保护索引，并作为其它包可导入的合法宏 API。
     */
    @Test
    fun `symbol index records same-package source macro and exposes it for external lookup`() {
        val fixture = Fixture()
        val macro = fixture.macroDeclaration("LocalMacro", "test.pkg")
        val file = fixture.file(packageName = "test.pkg", declarations = listOf(macro), isMacroPackage = true)
        val provider = CfirProviderImpl(fixture.session)
        val pre = buildPreMacroRawFiles(
            fixture.session,
            listOf(PreMacroCfirFile(file, annotationMetadata = CfirAnnotationMetadataBuilder())),
        )

        val index = buildMacroSymbolIndex(pre)

        val samePackage = index.samePackageMacroDef(FqName("test.pkg"), Name.identifier("LocalMacro"))
        assertNotNull(samePackage)
        assertSame(macro, samePackage!!.declaration)
        assertEquals(MacroDefinitionEntry.Source.SOURCE_PACKAGE, samePackage.source)
        assertSame(samePackage, index.lookupByFqName(FqName("test.pkg.LocalMacro")))
        assertTrue(index.lookupByShortName(Name.identifier("LocalMacro")).contains(samePackage))
        assertTrue(provider.isEmpty)
        assertTrue(provider.getAllFiles().isEmpty())
    }

    /**
     * 验证显式别名、通配导入、默认导入和内建宏查找都能绑定到对应宏定义。
     */
    @Test
    fun `bindMacroImports resolves explicit alias wildcard default and builtin macro lookups`() {
        val fixture = Fixture()
        val explicit = macroEntry("lib.macros.Trace", MacroDefinitionEntry.Source.LIBRARY)
        val wildcard = macroEntry("lib.all.Wild", MacroDefinitionEntry.Source.MACRO_ARTIFACT)
        val default = macroEntry("default.macros.Defaulted", MacroDefinitionEntry.Source.SHARED_BUILTIN)
        val file = fixture.file(
            packageName = "test.pkg",
            imports = listOf(
                fixture.import("lib.macros.Trace", alias = "Log"),
                fixture.import("lib.all", isAllUnder = true),
            ),
        )
        val pre = buildPreMacroRawFiles(
            fixture.session,
            listOf(PreMacroCfirFile(file, annotationMetadata = CfirAnnotationMetadataBuilder())),
        )
        val index = buildMacroSymbolIndex(
            pre = pre,
            libraryDefinitions = listOf(explicit),
            macroArtifactDefinitions = listOf(wildcard),
            sharedBuiltinDefinitions = listOf(default),
        )

        val context = bindMacroImports(
            pre = pre,
            symbolIndex = index,
            defaultMacroImports = listOf(FqName("default.macros")),
        )

        assertSame(
            explicit,
            (context.resolveMacroCall(
                FqName("test.pkg"), null, Name.identifier("Log"),
                sourceModuleName = BuiltInAnnotationRegistry.sourceModuleName(FqName("test.pkg")),
            ) as MacroResolution.Resolved).entry,
        )
        assertSame(
            wildcard,
            (context.resolveMacroCall(
                FqName("test.pkg"), null, Name.identifier("Wild"),
                sourceModuleName = BuiltInAnnotationRegistry.sourceModuleName(FqName("test.pkg")),
            ) as MacroResolution.Resolved).entry,
        )
        assertSame(
            default,
            (context.resolveMacroCall(
                FqName("test.pkg"), null, Name.identifier("Defaulted"),
                sourceModuleName = BuiltInAnnotationRegistry.sourceModuleName(FqName("test.pkg")),
            ) as MacroResolution.Resolved).entry,
        )
        val builtin = context.resolveMacroCall(
            FqName("test.pkg"), null, Name.identifier("sourceFile"),
            sourceModuleName = BuiltInAnnotationRegistry.sourceModuleName(FqName("test.pkg")),
        )
        assertTrue(builtin is MacroResolution.Builtin)
        assertEquals(MacroDefinitionEntry.Source.BUILTIN_MACRO, (builtin as MacroResolution.Builtin).entry.source)
    }

    /**
     * 验证同包源码宏解析优先于默认导入或外部库中的同名宏。
     */
    @Test
    fun `same-package source macro resolution wins before foreign lookup`() {
        val fixture = Fixture()
        val file = fixture.file(
            packageName = "test.pkg",
            declarations = listOf(fixture.macroDeclaration("Conflict", "test.pkg")),
            isMacroPackage = true,
        )
        val pre = buildPreMacroRawFiles(
            fixture.session,
            listOf(PreMacroCfirFile(file, annotationMetadata = CfirAnnotationMetadataBuilder())),
        )
        val index = buildMacroSymbolIndex(
            pre = pre,
            libraryDefinitions = listOf(macroEntry("lib.macros.Conflict", MacroDefinitionEntry.Source.LIBRARY)),
        )
        val context = bindMacroImports(pre, index, defaultMacroImports = listOf(FqName("lib.macros")))

        val resolution = context.resolveMacroCall(
            FqName("test.pkg"), null, Name.identifier("Conflict"),
            sourceModuleName = BuiltInAnnotationRegistry.sourceModuleName(FqName("test.pkg")),
        )

        assertTrue(resolution is MacroResolution.SamePackage)
        assertEquals(MacroDefinitionEntry.Source.SOURCE_PACKAGE, (resolution as MacroResolution.SamePackage).sourceEntry.source)
    }

    /**
     * 验证内建但不需要宏执行器的 surface 不会被误当作外部执行宏。
     */
    @Test
    fun `builtin non-macro surface is not treated as executor macro`() {
        val fixture = Fixture()
        val pre = buildPreMacroRawFiles(
            fixture.session,
            listOf(PreMacroCfirFile(fixture.file(packageName = "test.pkg"), annotationMetadata = CfirAnnotationMetadataBuilder())),
        )
        val context = bindMacroImports(pre, buildMacroSymbolIndex(pre))

        val resolution = context.resolveMacroCall(
            FqName("test.pkg"), null, Name.identifier("IfAvailable"),
            sourceModuleName = BuiltInAnnotationRegistry.sourceModuleName(FqName("test.pkg")),
        )
        val forcedResolution = context.resolveMacroCall(
            FqName("test.pkg"), null, Name.identifier("IfAvailable"),
            sourceModuleName = BuiltInAnnotationRegistry.sourceModuleName(FqName("test.pkg")),
            kind = MacroSurface.Kind.FORCED,
        )

        assertTrue(resolution is MacroResolution.BuiltinNonMacro)
        assertTrue(forcedResolution is MacroResolution.Unresolved)
    }

    /** ConstSafe 的裸名称只在 std 包身份下走内置注解路由。 */
    @Test
    fun `bare ConstSafe follows package identity instead of promoted surface name`() {
        for (packageName in listOf("std.annotation_contract", "std", "example", "stdish.annotation_contract")) {
            val fixture = Fixture()
            val surface = declarationRoutingSurface(1L, "ConstSafe", packageName)
            val pre = buildPreMacroRawFiles(
                fixture.session,
                listOf(PreMacroCfirFile(fixture.file(packageName), listOf(surface), CfirAnnotationMetadataBuilder())),
            )
            assertEquals(FqName("$packageName.ConstSafe"), surface.qualifiedName)
            assertFalse(surface.isQualifiedName)

            val decision = MacroDemandClassification.create(pre).freezeFinal().single()
            if (packageName == "std.annotation_contract") {
                assertTrue(decision.resolution is MacroResolution.BuiltinAnnotation)
            } else {
                assertTrue(decision.resolution is MacroResolution.Unresolved)
            }
            assertFalse(decision.executorRequired)
        }
    }

    /** 同包补全后的 FQN 相同，源码显式限定仍必须排除内置注解识别。 */
    @Test
    fun `explicit current-package ConstSafe does not become the bare builtin`() {
        val fixture = Fixture()
        val packageName = "std.annotation_contract"
        val bare = declarationRoutingSurface(1L, "ConstSafe", packageName)
        val qualified = declarationRoutingSurface(2L, "$packageName.ConstSafe", packageName)
        assertEquals(bare.qualifiedName, qualified.qualifiedName)
        assertFalse(bare.isQualifiedName)
        assertTrue(qualified.isQualifiedName)
        val pre = buildPreMacroRawFiles(
            fixture.session,
            listOf(PreMacroCfirFile(fixture.file(packageName), listOf(bare, qualified), CfirAnnotationMetadataBuilder())),
        )

        val decisions = MacroDemandClassification.create(pre).freezeFinal()
        assertTrue(decisions[0].resolution is MacroResolution.BuiltinAnnotation)
        assertTrue(decisions[1].resolution is MacroResolution.Unresolved)
        assertFalse(decisions[1].executorRequired)
    }

    /** 不存在的限定目标不能在 explicit、wildcard 或 default 导入中继续寻找同名宏。 */
    @Test
    fun `missing qualified macro never falls through to an unqualified import`() {
        for (importKind in listOf("explicit", "wildcard", "default")) {
            val fixture = Fixture()
            val target = macroEntry("library.macros.Trace", MacroDefinitionEntry.Source.LIBRARY)
            val imports = when (importKind) {
                "explicit" -> listOf(fixture.import("library.macros.Trace"))
                "wildcard" -> listOf(fixture.import("library.macros", isAllUnder = true))
                else -> emptyList()
            }
            val defaultImports = if (importKind == "default") listOf(FqName("library.macros")) else emptyList()
            val surfaces = listOf(
                expressionRoutingSurface(1L, "Trace", "app"),
                expressionRoutingSurface(2L, "missing.macros.Trace", "app"),
            )
            val pre = buildPreMacroRawFiles(
                fixture.session,
                listOf(PreMacroCfirFile(fixture.file("app", imports = imports), surfaces, CfirAnnotationMetadataBuilder())),
            )
            val decisions = MacroDemandClassification.create(pre, defaultMacroImports = defaultImports)
                .freezeFinal(libraryDefinitions = listOf(target))

            assertSame(target, (decisions[0].resolution as MacroResolution.Resolved).entry)
            assertTrue(decisions[0].executorRequired)
            assertTrue(decisions[1].resolution is MacroResolution.Unresolved, importKind)
            assertFalse(decisions[1].executorRequired)
        }
    }

    /** IfAvailable 的 builtin non-macro 身份仅来自裸名称，预判与最终解析必须一致。 */
    @Test
    fun `qualified IfAvailable uses exact macro lookup rather than builtin non-macro routing`() {
        val fixture = Fixture()
        val target = macroEntry("library.macros.IfAvailable", MacroDefinitionEntry.Source.LIBRARY)
        val surfaces = listOf(
            expressionRoutingSurface(1L, "IfAvailable", "app"),
            expressionRoutingSurface(2L, "library.macros.IfAvailable", "app"),
            expressionRoutingSurface(3L, "app.IfAvailable", "app"),
        )
        val pre = buildPreMacroRawFiles(
            fixture.session,
            listOf(PreMacroCfirFile(fixture.file("app"), surfaces, CfirAnnotationMetadataBuilder())),
        )
        val classification = MacroDemandClassification.create(pre)
        assertEquals(
            listOf(Name.identifier("IfAvailable"), null, null),
            classification.preArtifactSnapshot.decisions.map { it.builtinNonMacroResult },
        )

        val decisions = classification.freezeFinal(libraryDefinitions = listOf(target))
        assertTrue(decisions[0].resolution is MacroResolution.BuiltinNonMacro)
        assertFalse(decisions[0].executorRequired)
        assertSame(target, (decisions[1].resolution as MacroResolution.Resolved).entry)
        assertTrue(decisions[1].executorRequired)
        assertTrue(decisions[2].resolution is MacroResolution.Unresolved)
        assertFalse(decisions[2].executorRequired)
    }

    /** 官方未声明调用豁免只接受未限定的普通调用，不应吞掉 @! 宏调用。 */
    @Test
    fun `IfAvailable builtin non-macro routing is limited to unqualified plain surfaces`() {
        val fixture = Fixture()
        val expression = expressionRoutingSurface(1L, "IfAvailable", "app")
        val forcedExpression = expressionRoutingSurface(2L, "IfAvailable", "app")
            .copy(kind = MacroSurface.Kind.FORCED)
        val declaration = declarationRoutingSurface(3L, "IfAvailable", "app")
        val pre = buildPreMacroRawFiles(
            fixture.session,
            listOf(PreMacroCfirFile(fixture.file("app"), listOf(expression, forcedExpression, declaration), CfirAnnotationMetadataBuilder())),
        )

        val classification = MacroDemandClassification.create(pre)
        assertEquals(
            listOf(Name.identifier("IfAvailable"), null, Name.identifier("IfAvailable")),
            classification.preArtifactSnapshot.decisions.map { it.builtinNonMacroResult },
        )

        val decisions = classification.freezeFinal()
        assertTrue(decisions[0].resolution is MacroResolution.BuiltinNonMacro)
        assertTrue(decisions[1].resolution is MacroResolution.Unresolved)
        assertTrue(decisions[2].resolution is MacroResolution.BuiltinNonMacro)
    }

    /**
     * 验证两个宏导入共享同一个别名时会记录所有冲突目标。
     */
    @Test
    fun `alias conflict records all conflicting import targets`() {
        val fixture = Fixture()
        val file = fixture.file(
            packageName = "test.pkg",
            imports = listOf(
                fixture.import("lib.one.Trace", alias = "Log"),
                fixture.import("lib.two.Trace", alias = "Log"),
            ),
        )
        val pre = buildPreMacroRawFiles(
            fixture.session,
            listOf(PreMacroCfirFile(file, annotationMetadata = CfirAnnotationMetadataBuilder())),
        )
        val index = buildMacroSymbolIndex(
            pre = pre,
            libraryDefinitions = listOf(
                macroEntry("lib.one.Trace", MacroDefinitionEntry.Source.LIBRARY),
                macroEntry("lib.two.Trace", MacroDefinitionEntry.Source.LIBRARY),
            ),
        )

        val context = bindMacroImports(pre, index)

        assertEquals(1, context.aliasConflicts.size)
        assertEquals(Name.identifier("Log"), context.aliasConflicts.single().alias)
        assertEquals(
            setOf(FqName("lib.one.Trace"), FqName("lib.two.Trace")),
            context.aliasConflicts.single().targets.toSet(),
        )
    }

    /**
     * 验证普通非宏导入的别名冲突不会污染宏别名冲突集合。
     */
    @Test
    fun `ordinary import aliases do not become macro alias conflicts`() {
        val fixture = Fixture()
        val file = fixture.file(
            packageName = "test.pkg",
            imports = listOf(
                fixture.import("lib.one.Left", alias = "Clash"),
                fixture.import("lib.two.Right", alias = "Clash"),
            ),
        )
        val pre = buildPreMacroRawFiles(
            fixture.session,
            listOf(PreMacroCfirFile(file, annotationMetadata = CfirAnnotationMetadataBuilder())),
        )
        val context = bindMacroImports(pre, buildMacroSymbolIndex(pre))

        assertTrue(context.aliasConflicts.isEmpty())
        assertTrue(context.importBindings.all { it.resolvedTargets.isEmpty() })
    }

    /**
     * 验证宏展开文件只能记录一次，记录后 provider 会完成 finalize。
     */
    @Test
    fun `recordExpandedRawFilesOnce finalizes provider and rejects duplicate record`() {
        val fixture = Fixture()
        val provider = CfirProviderImpl(fixture.session)
        val pre = buildPreMacroRawFiles(
            fixture.session,
            listOf(PreMacroCfirFile(fixture.file(packageName = "test.pkg"), annotationMetadata = CfirAnnotationMetadataBuilder())),
        )
        val result = MacroConstructionService.successOf(
            pre = pre,
            files = pre.files.map { it.cfirFile },
            registry = MacroExpansionRegistry.EMPTY,
        )

        recordExpandedRawFilesOnce(provider, result.recordableFiles, result.registry)

        assertFalse(provider.isEmpty)
        assertTrue(provider.isFinalized)
        assertEquals(1, provider.getAllFiles().size)
        val failure = assertThrows<IllegalStateException> {
            recordExpandedRawFilesOnce(provider, result.recordableFiles, result.registry)
        }
        assertTrue(failure.message!!.contains("Source CfirProviderImpl is not empty"))
    }

    /**
     * 验证只有构造服务产出 recordableFiles 后才会把展开文件记录进 provider。
     */
    @Test
    fun `recordExpandedRawFilesOnce records surfaces only after construction result becomes recordable`() {
        val fixture = Fixture()
        val provider = CfirProviderImpl(fixture.session)
        val surface = surface(id = 1, name = "Imported", packageName = "test.pkg")
        val file = fixture.file(packageName = "test.pkg")
        val pre = buildPreMacroRawFiles(
            session = fixture.session,
            files = listOf(PreMacroCfirFile(file, listOf(surface), CfirAnnotationMetadataBuilder())),
        )

        assertEquals(listOf(surface), pre.allSurfaces)
        assertTrue(provider.isEmpty)

        val result = MacroConstructionService.Identity.expandWithDefaultContext(
            pre = pre,
            mode = MacroConstructionService.Mode.STRICT,
        ) as MacroConstructionResult.Success
        recordExpandedRawFilesOnce(provider, result.recordableFiles, result.registry)

        assertTrue(provider.isFinalized)
        assertEquals(listOf(file), provider.getAllFiles())
    }

    /**
     * 验证展开注册表会保存生成源码元素到原始宏 surfaceId 的映射。
     */
    @Test
    fun `registry records generated source origin for ordinary checker remap`() {
        val generatedSource = CjOffsetsOnlySourceElement(startOffset = 10, endOffset = 20)
        val registry = MacroExpansionRegistry()

        registry.registerGeneratedSource(generatedSource, originSurfaceId = 42L)

        assertEquals(42L, registry.generatedSourceOriginById[generatedSource])
    }

    /** 验证偏移相同但对象身份不同的生成 source 不会被宏来源索引合并。 */
    @Test
    fun `registry preserves generated source identity for equal source ranges`() {
        val firstSource = CjOffsetsOnlySourceElement(startOffset = 10, endOffset = 20)
        val secondSource = CjOffsetsOnlySourceElement(startOffset = 10, endOffset = 20)
        assertEquals(firstSource, secondSource, "该用例必须覆盖 source 元素按偏移相等的情形。")

        val registry = MacroExpansionRegistry()
        registry.registerGeneratedSource(firstSource, originSurfaceId = 42L)
        registry.registerGeneratedSource(secondSource, originSurfaceId = 43L)

        assertTrue(registry.isGeneratedSource(firstSource))
        assertTrue(registry.isGeneratedSource(secondSource))
        assertEquals(2, registry.generatedSources.size)
        assertEquals(42L, registry.generatedSourceOriginById[firstSource])
        assertEquals(43L, registry.generatedSourceOriginById[secondSource])

        val originsBySource = registry.generatedSourceOriginsBySource
        assertEquals(2, originsBySource.size)
        assertEquals(setOf(42L), originsBySource[firstSource])
        assertEquals(setOf(43L), originsBySource[secondSource])

        val snapshot = registry.snapshotGeneratedSourceOrigins {}
        assertEquals(2, snapshot.originsBySource.size)
        assertEquals(setOf(42L), snapshot.originsBySource[firstSource])
        assertEquals(setOf(43L), snapshot.originsBySource[secondSource])
    }

    /** 验证 Analysis API raw surface 使用事实覆盖表达式与声明宏，并按 CFIR/source identity 隔离。 */
    @Test
    fun `raw macro surfaces are stored per cfir file and source identity`() {
        val fixture = Fixture()
        val file = fixture.file("test.pkg")
        val unrelatedFile = fixture.file("unrelated.pkg")
        val expressionSurface = expressionRoutingSurface(id = 901L, sourceName = "a11", packageName = "test.pkg")
        val declarationSurface = declarationRoutingSurface(id = 902L, sourceName = "decl", packageName = "test.pkg")
        val surfaces = listOf(expressionSurface, declarationSurface)
        val store = CfirRawMacroSurfaceUsageStore(fixture.session)
        val sourceIdentity = Any()

        store.recordSurfaces(file, sourceIdentity, surfaces)

        assertEquals(surfaces, store.surfaces(file))
        assertEquals(surfaces, store.surfacesForSourceFile(sourceIdentity))
        assertEquals(listOf(expressionSurface), store.expressionSurfaces(file))
        assertTrue(store.surfaces(unrelatedFile).isEmpty())
    }

    /**
     * 验证 `import std.collection.*` 排在宏包通配导入之前时，表达式宏 demand 不会误命中 `std.collection`，
     * 而是稳定定位到真实宏包，且与导入顺序无关。
     */
    @Test
    fun `wildcard stdlib import before macro package does not hijack expression macro demand`() {
        val fixture = Fixture()
        val macroFile =
            fixture.file(
                packageName = "cjprobe526live.macros",
                declarations = listOf(fixture.macroDeclaration("EmitMarker", "cjprobe526live.macros")),
                isMacroPackage = true,
            )
        val callerFile =
            fixture.file(
                packageName = "cjprobe526live",
                imports =
                    listOf(
                        fixture.import("std.collection", isAllUnder = true),
                        fixture.import("cjprobe526live.macros", isAllUnder = true),
                    ),
            )
        val callSurface = expressionRoutingSurface(id = 1001L, sourceName = "EmitMarker", packageName = "cjprobe526live")
        val pre =
            buildPreMacroRawFiles(
                fixture.session,
                listOf(
                    PreMacroCfirFile(macroFile, annotationMetadata = CfirAnnotationMetadataBuilder()),
                    PreMacroCfirFile(callerFile, surfaces = listOf(callSurface), annotationMetadata = CfirAnnotationMetadataBuilder()),
                ),
            )

        val classification = MacroDemandClassification.create(pre)
        val demandedPackages = classification.preArtifactSnapshot.externalPackageDemandSurfaces.keys

        assertEquals(setOf(FqName("cjprobe526live.macros")), demandedPackages)
        assertEquals(
            FqName("cjprobe526live.macros"),
            classification.preArtifactSnapshot.decisions
                .single()
                .externalPackageDemand,
        )
    }

    /**
     * 验证未提前登记的外部预编译宏包与非宏标准库通配导入并存时，跳过 `std.collection` 仅请求外部候选包；
     * 多个已知宏包通配导入并存时，全部宏包都会进入 demand 以避免顺序依赖。
     */
    @Test
    fun `wildcard demand skips non-macro stdlib packages and preserves multiple known macro packages`() {
        val fixture = Fixture()
        val callerWithExternal =
            fixture.file(
                packageName = "app",
                imports =
                    listOf(
                        fixture.import("std.collection", isAllUnder = true),
                        fixture.import("ext.precompiled.macros", isAllUnder = true),
                    ),
            )
        val externalCall = expressionRoutingSurface(id = 1002L, sourceName = "Gen", packageName = "app")
        val preExternal =
            buildPreMacroRawFiles(
                fixture.session,
                listOf(
                    PreMacroCfirFile(
                        callerWithExternal,
                        surfaces = listOf(externalCall),
                        annotationMetadata = CfirAnnotationMetadataBuilder(),
                    ),
                ),
            )
        assertEquals(
            setOf(FqName("ext.precompiled.macros")),
            MacroDemandClassification
                .create(preExternal)
                .preArtifactSnapshot.externalPackageDemandSurfaces.keys,
        )

        val callerWithTwoMacros =
            fixture.file(
                packageName = "app",
                imports =
                    listOf(
                        fixture.import("std.collection", isAllUnder = true),
                        fixture.import("mod.macrosA", isAllUnder = true),
                        fixture.import("mod.macrosB", isAllUnder = true),
                    ),
            )
        val macroCall = expressionRoutingSurface(id = 1003L, sourceName = "FromB", packageName = "app")
        val preMulti =
            buildPreMacroRawFiles(
                fixture.session,
                listOf(
                    PreMacroCfirFile(
                        callerWithTwoMacros,
                        surfaces = listOf(macroCall),
                        annotationMetadata = CfirAnnotationMetadataBuilder(),
                    ),
                ),
            )
        val multiClassification =
            MacroDemandClassification.create(
                preMulti,
                externalMacroPackages = setOf(FqName("mod.macrosA"), FqName("mod.macrosB")),
            )
        assertEquals(
            setOf(FqName("mod.macrosA"), FqName("mod.macrosB")),
            multiClassification.preArtifactSnapshot.externalPackageDemandSurfaces.keys,
        )
    }

    /** 已知宏包不应遮蔽尚未登记的外部通配候选；最终来源由实际导出名称决定。 */
    @Test
    fun `known wildcard macro package preserves unknown external candidates in either import order`() {
        val knownPackage = FqName("known.macros")
        val externalPackage = FqName("external.macros")
        for (importedPackages in listOf(
            listOf(knownPackage, externalPackage),
            listOf(externalPackage, knownPackage),
        )) {
            val fixture = Fixture()
            val caller =
                fixture.file(
                    packageName = "app",
                    imports =
                        listOf(fixture.import("std.collection", isAllUnder = true)) +
                            importedPackages.map { fixture.import(it.asString(), isAllUnder = true) },
                )
            val call = expressionRoutingSurface(1004L, "Wanted", "app")
            val pre =
                buildPreMacroRawFiles(
                    fixture.session,
                    listOf(PreMacroCfirFile(caller, surfaces = listOf(call), annotationMetadata = CfirAnnotationMetadataBuilder())),
                )
            val classification = MacroDemandClassification.create(pre, externalMacroPackages = setOf(knownPackage))

            assertEquals(
                setOf(knownPackage, externalPackage),
                classification.preArtifactSnapshot.externalPackageDemandSurfaces.keys,
            )
            assertTrue(
                classification.preArtifactSnapshot.decisions
                    .single()
                    .explicitPackageDemands
                    .isEmpty(),
            )

            val resolved =
                classification
                    .freezeFinal(
                        macroArtifactDefinitions =
                            listOf(
                                macroEntry("known.macros.Other", MacroDefinitionEntry.Source.MACRO_ARTIFACT),
                                macroEntry("external.macros.Wanted", MacroDefinitionEntry.Source.MACRO_ARTIFACT),
                            ),
                    ).single()
            assertTrue(resolved.resolution is MacroResolution.Resolved)
            assertEquals(externalPackage, (resolved.resolution as MacroResolution.Resolved).entry.packageFqName)
            assertEquals(externalPackage, resolved.externalPackageDemand)
        }
    }

    /** 命名导入和写出的包限定是严格需求，不能与通配候选混为一谈。 */
    @Test
    fun `named import and qualified call retain explicit package demand`() {
        val fixture = Fixture()
        val caller =
            fixture.file(
                packageName = "app",
                imports =
                    listOf(
                        fixture.import("unrelated.macros", isAllUnder = true),
                        fixture.import("required.macros.Wanted"),
                    ),
            )
        val namedCall = expressionRoutingSurface(1005L, "Wanted", "app")
        val qualifiedCall = expressionRoutingSurface(1006L, "qualified.macros.Wanted", "app")
        val pre =
            buildPreMacroRawFiles(
                fixture.session,
                listOf(
                    PreMacroCfirFile(
                        caller,
                        surfaces = listOf(namedCall, qualifiedCall),
                        annotationMetadata = CfirAnnotationMetadataBuilder(),
                    ),
                ),
            )
        val decisions = MacroDemandClassification.create(pre).preArtifactSnapshot.decisions

        assertEquals(setOf(FqName("required.macros")), decisions[0].explicitPackageDemands)
        assertEquals(setOf(FqName("qualified.macros")), decisions[1].explicitPackageDemands)
        assertEquals(listOf(FqName("required.macros")), decisions[0].externalPackageDemands)
        assertEquals(listOf(FqName("qualified.macros")), decisions[1].externalPackageDemands)
    }

    /** 同包文件的导入与别名各自绑定，其他文件的显式导入不能泄漏到当前调用。 */
    @Test
    fun `same-package files keep independent macro aliases and imports`() {
        val fixture = Fixture()
        val first = macroEntry("first.macros.First", MacroDefinitionEntry.Source.MACRO_ARTIFACT)
        val hidden = macroEntry("first.macros.Hidden", MacroDefinitionEntry.Source.MACRO_ARTIFACT)
        val second = macroEntry("second.macros.Second", MacroDefinitionEntry.Source.MACRO_ARTIFACT)
        val firstCall = expressionRoutingSurface(1101L, "Run", "app")
        val secondCall = expressionRoutingSurface(1102L, "Run", "app")
        val secondHiddenCall = expressionRoutingSurface(1103L, "Hidden", "app")
        val unimportedCall = expressionRoutingSurface(1104L, "Run", "app")
        val firstFile =
            fixture.file(
                packageName = "app",
                fileName = "first.cj",
                imports =
                    listOf(
                        fixture.import("first.macros.First", alias = "Run"),
                        fixture.import("first.macros.Hidden"),
                    ),
            )
        val secondFile =
            fixture.file(
                packageName = "app",
                fileName = "second.cj",
                imports = listOf(fixture.import("second.macros.Second", alias = "Run")),
            )
        val unimportedFile = fixture.file(packageName = "app", fileName = "unimported.cj")
        val pre =
            buildPreMacroRawFiles(
                fixture.session,
                listOf(
                    PreMacroCfirFile(firstFile, surfaces = listOf(firstCall), annotationMetadata = CfirAnnotationMetadataBuilder()),
                    PreMacroCfirFile(
                        secondFile,
                        surfaces = listOf(secondCall, secondHiddenCall),
                        annotationMetadata = CfirAnnotationMetadataBuilder(),
                    ),
                    PreMacroCfirFile(
                        unimportedFile,
                        surfaces = listOf(unimportedCall),
                        annotationMetadata = CfirAnnotationMetadataBuilder(),
                    ),
                ),
            )
        val definitions = listOf(first, hidden, second)
        val context = bindMacroImports(pre, buildMacroSymbolIndex(pre, macroArtifactDefinitions = definitions))

        fun resolve(
            file: CfirFile,
            name: String,
        ): MacroResolution =
            context.forFile(file).resolveMacroCall(
                callPackage = FqName("app"),
                qualifier = null,
                name = Name.identifier(name),
                sourceModuleName = BuiltInAnnotationRegistry.sourceModuleName(FqName("app")),
            )

        assertSame(first, (resolve(firstFile, "Run") as MacroResolution.Resolved).entry)
        assertSame(second, (resolve(secondFile, "Run") as MacroResolution.Resolved).entry)
        assertTrue(resolve(secondFile, "Hidden") is MacroResolution.Unresolved)
        assertTrue(resolve(unimportedFile, "Run") is MacroResolution.Unresolved)
        assertTrue(context.forFile(firstFile).aliasConflicts.isEmpty())
        assertTrue(context.forFile(secondFile).aliasConflicts.isEmpty())
        assertTrue(context.resolvesUniquelyTo(firstCall, first))
        assertFalse(context.resolvesUniquelyTo(firstCall, second))

        val decisions =
            MacroDemandClassification
                .create(pre)
                .freezeFinal(macroArtifactDefinitions = definitions)
                .associateBy { it.surface.surfaceId }
        assertSame(first, (decisions.getValue(1101L).resolution as MacroResolution.Resolved).entry)
        assertSame(second, (decisions.getValue(1102L).resolution as MacroResolution.Resolved).entry)
        assertTrue(decisions.getValue(1103L).resolution is MacroResolution.Unresolved)
        assertTrue(decisions.getValue(1104L).resolution is MacroResolution.Unresolved)
    }

    /** 多个真实执行声明适用时报告歧义，语义高亮与 executor 都不能选取首项。 */
    @Test
    fun `different executable macro declarations remain ambiguous and are not unique highlighting targets`() {
        val fixture = Fixture()
        val first = macroEntry("first.macros.Wanted", MacroDefinitionEntry.Source.MACRO_ARTIFACT)
        val second = macroEntry("second.macros.Wanted", MacroDefinitionEntry.Source.MACRO_ARTIFACT)
        val call = expressionRoutingSurface(1105L, "Wanted", "app")
        val caller =
            fixture.file(
                packageName = "app",
                imports =
                    listOf(
                        fixture.import("first.macros", isAllUnder = true),
                        fixture.import("second.macros", isAllUnder = true),
                    ),
            )
        val pre =
            buildPreMacroRawFiles(
                fixture.session,
                listOf(PreMacroCfirFile(caller, surfaces = listOf(call), annotationMetadata = CfirAnnotationMetadataBuilder())),
            )
        val definitions = listOf(first, second)
        val context = bindMacroImports(pre, buildMacroSymbolIndex(pre, macroArtifactDefinitions = definitions))
        val resolution =
            context.forSurface(call).resolveMacroCall(
                callPackage = FqName("app"),
                qualifier = null,
                name = Name.identifier("Wanted"),
                sourceModuleName = BuiltInAnnotationRegistry.sourceModuleName(FqName("app")),
            )

        assertTrue(resolution is MacroResolution.Ambiguous)
        assertEquals(Name.identifier("Wanted"), (resolution as MacroResolution.Ambiguous).name)
        assertEquals(
            setOf(first.executableFqName, second.executableFqName),
            resolution.candidates.mapTo(linkedSetOf()) { it.executableFqName },
        )
        assertFalse(context.resolvesUniquelyTo(call, first))
        assertFalse(context.resolvesUniquelyTo(call, second))

        val decision = MacroDemandClassification.create(pre).freezeFinal(macroArtifactDefinitions = definitions).single()
        assertTrue(decision.resolution is MacroResolution.Ambiguous)
        assertFalse(decision.executorRequired)
    }

    /** 两条 public import 可见路径指向同一实际执行声明时应去重为唯一目标。 */
    @Test
    fun `named and wildcard imports both contribute matching macro declarations`() {
        val fixture = Fixture()
        val definitions =
            listOf(
                macroEntry("first.macros.Wanted", MacroDefinitionEntry.Source.MACRO_ARTIFACT),
                macroEntry("second.macros.Wanted", MacroDefinitionEntry.Source.MACRO_ARTIFACT),
            )
        val imports = listOf(fixture.import("first.macros.Wanted"), fixture.import("second.macros", isAllUnder = true))
        for (orderedImports in listOf(imports, imports.reversed())) {
            val caller = fixture.file("app", imports = orderedImports)
            val call = expressionRoutingSurface(1190L, "Wanted", "app")
            val pre =
                buildPreMacroRawFiles(
                    fixture.session,
                    listOf(
                        PreMacroCfirFile(caller, surfaces = listOf(call), annotationMetadata = CfirAnnotationMetadataBuilder()),
                    ),
                )
            val decision = MacroDemandClassification.create(pre).freezeFinal(macroArtifactDefinitions = definitions).single()
            val resolution = decision.resolution
            assertTrue(resolution is MacroResolution.Ambiguous)
            assertEquals(
                definitions.mapTo(linkedSetOf()) { it.executableFqName },
                (resolution as MacroResolution.Ambiguous).candidates.mapTo(linkedSetOf()) { it.executableFqName },
            )
            assertFalse(decision.executorRequired)
        }
    }

    /** 两条 public import 可见路径指向同一实际执行声明时应去重为唯一目标。 */
    @Test
    fun `public reexport paths to one executable macro resolve uniquely`() {
        val fixture = Fixture()
        val first =
            MacroDefinitionEntry(
                packageFqName = FqName("first.facade"),
                name = Name.identifier("Wanted"),
                executablePackageFqName = FqName("upstream.macros"),
                executableName = Name.identifier("Execute"),
                source = MacroDefinitionEntry.Source.MACRO_ARTIFACT,
            )
        val second = first.copy(packageFqName = FqName("second.facade"))
        val call = expressionRoutingSurface(1106L, "Wanted", "app")
        val caller =
            fixture.file(
                packageName = "app",
                imports =
                    listOf(
                        fixture.import("first.facade", isAllUnder = true),
                        fixture.import("second.facade", isAllUnder = true),
                    ),
            )
        val pre =
            buildPreMacroRawFiles(
                fixture.session,
                listOf(PreMacroCfirFile(caller, surfaces = listOf(call), annotationMetadata = CfirAnnotationMetadataBuilder())),
            )
        val definitions = listOf(first, second)
        val context = bindMacroImports(pre, buildMacroSymbolIndex(pre, macroArtifactDefinitions = definitions))
        val resolution =
            context.forSurface(call).resolveMacroCall(
                callPackage = FqName("app"),
                qualifier = null,
                name = Name.identifier("Wanted"),
                sourceModuleName = BuiltInAnnotationRegistry.sourceModuleName(FqName("app")),
            )

        assertTrue(resolution is MacroResolution.Resolved)
        assertEquals(FqName("upstream.macros.Execute"), (resolution as MacroResolution.Resolved).entry.executableFqName)
        assertTrue(context.resolvesUniquelyTo(call, first))
        assertTrue(context.resolvesUniquelyTo(call, second))

        val decision = MacroDemandClassification.create(pre).freezeFinal(macroArtifactDefinitions = definitions).single()
        assertTrue(decision.resolution is MacroResolution.Resolved)
        assertEquals(FqName("upstream.macros.Execute"), (decision.resolution as MacroResolution.Resolved).entry.executableFqName)
        assertTrue(decision.executorRequired)
    }

    /** 合法宏导入绑定独立于宏使用；别名按原始 FQN 绑定，缺失成员不能因同包宏已使用而放行。 */
    @Test
    fun `construction registry preserves exact macro import bindings independently of usage`() {
        val fixture = Fixture()
        val trace = macroEntry("lib.macros.Trace", MacroDefinitionEntry.Source.MACRO_ARTIFACT)
        val keep = macroEntry("lib.macros.Keep", MacroDefinitionEntry.Source.MACRO_ARTIFACT)
        val definitions = listOf(trace, keep)
        val explicit = fixture.import("lib.macros.Trace")
        val alias = fixture.import("lib.macros.Trace", alias = "Log")
        val unused = fixture.import("lib.macros.Keep")
        val wildcard = fixture.import("lib.macros", isAllUnder = true)
        val packageImport = fixture.import("lib.macros")
        val packageAlias = fixture.import("lib.macros", alias = "m")
        val missing = fixture.import("lib.macros.Missing")
        val missingAlias = fixture.import("lib.macros.Missing", alias = "Keep")
        val imports = listOf(explicit, alias, unused, wildcard, packageImport, packageAlias, missing, missingAlias)
        val calls =
            listOf(
                expressionRoutingSurface(1201L, "Trace", "app"),
                expressionRoutingSurface(1202L, "Log", "app"),
                expressionRoutingSurface(1203L, "m.Trace", "app"),
            )
        val caller = fixture.file("app", imports = imports)
        val pre =
            buildPreMacroRawFiles(
                fixture.session,
                listOf(
                    PreMacroCfirFile(caller, surfaces = calls, annotationMetadata = CfirAnnotationMetadataBuilder()),
                ),
            )
        val context = bindMacroImports(pre, buildMacroSymbolIndex(pre, macroArtifactDefinitions = definitions))
        val classification = MacroDemandClassification.create(pre)
        val decisions = classification.freezeFinal(macroArtifactDefinitions = definitions)
        assertEquals(3, decisions.size)
        decisions.forEach { decision ->
            assertTrue(decision.resolution is MacroResolution.Resolved)
            assertSame(trace, (decision.resolution as MacroResolution.Resolved).entry)
        }

        val result =
            MacroConstructionService.Identity.expand(
                pre,
                context,
                classification,
                MacroConstructionService.Mode.STRICT,
            ) as MacroConstructionResult.Success
        val registry = result.registry
        assertEquals(setOf(Name.identifier("Trace")), registry.usedMacroNames(caller, FqName("lib.macros")))
        assertFalse(Name.identifier("Keep") in registry.usedMacroNames(caller), "没有 Keep surface，合法未使用导入仍必须绑定")
        listOf(explicit, alias, unused, wildcard, packageImport, packageAlias).forEach { import ->
            assertTrue(registry.isResolvedMacroImport(import), "合法实际导入应保留 construction 绑定：${import.importedFqName}")
        }
        assertFalse(registry.isResolvedMacroImport(missing))
        assertFalse(registry.isResolvedMacroImport(missingAlias), "alias 短名不能代替原始 Missing 目标进行绑定")
        assertSame(
            explicit,
            context
                .forFile(caller)
                .importBindings
                .single { it.import === explicit }
                .import,
        )
        assertSame(
            trace,
            context
                .forFile(caller)
                .importBindings
                .single { it.import === alias }
                .resolvedTargets
                .single(),
        )
        assertSame(
            keep,
            context
                .forFile(caller)
                .importBindings
                .single { it.import === unused }
                .resolvedTargets
                .single(),
        )
        assertEquals(FqName("lib.macros"), context.forFile(caller).packageAliases[Name.identifier("m")])
        assertFalse(registry.isResolvedMacroImport(fixture.import("lib.macros.Trace")), "等文本的新 import 不是本次 construction 的实际实体")

        // Identity 的正式 construction usage 登记消费了 Trace；Keep 和 Missing 必须仍保留各自绑定结论。
        assertEquals(setOf(Name.identifier("Trace")), registry.usedMacroNames(caller, FqName("lib.macros")))
        assertTrue(registry.isResolvedMacroImport(unused))
        assertFalse(registry.isResolvedMacroImport(missing))
        assertFalse(registry.isResolvedMacroImport(missingAlias))
    }

    /** 两个同包文件的 private import/alias 各自绑定；注册结果必须保存实际 import 身份。 */
    @Test
    fun `construction registry keeps private macro bindings separate between same package files`() {
        val fixture = Fixture()
        val trace = macroEntry("lib.macros.Trace", MacroDefinitionEntry.Source.MACRO_ARTIFACT)
        val firstImport = fixture.import("lib.macros.Trace", alias = "Log")
        val secondImport = fixture.import("lib.macros.Missing", alias = "Log")
        val firstCall = expressionRoutingSurface(1211L, "Log", "app")
        val secondCall = expressionRoutingSurface(1212L, "Log", "app")
        val first = fixture.file("app", imports = listOf(firstImport), fileName = "First.cj")
        val second = fixture.file("app", imports = listOf(secondImport), fileName = "Second.cj")
        val pre =
            buildPreMacroRawFiles(
                fixture.session,
                listOf(
                    PreMacroCfirFile(first, surfaces = listOf(firstCall), annotationMetadata = CfirAnnotationMetadataBuilder()),
                    PreMacroCfirFile(second, surfaces = listOf(secondCall), annotationMetadata = CfirAnnotationMetadataBuilder()),
                ),
            )
        val context = bindMacroImports(pre, buildMacroSymbolIndex(pre, macroArtifactDefinitions = listOf(trace)))
        assertEquals(listOf(firstImport), context.forFile(first).importBindings.map { it.import })
        assertEquals(listOf(secondImport), context.forFile(second).importBindings.map { it.import })
        assertSame(
            firstImport,
            context
                .forFile(first)
                .importBindings
                .single()
                .import,
        )
        assertSame(
            secondImport,
            context
                .forFile(second)
                .importBindings
                .single()
                .import,
        )
        assertSame(
            trace,
            context
                .forFile(first)
                .importBindings
                .single()
                .resolvedTargets
                .single(),
        )
        assertTrue(
            context
                .forFile(second)
                .importBindings
                .single()
                .resolvedTargets
                .isEmpty(),
        )
        val classification = MacroDemandClassification.create(pre)
        val decisions = classification.freezeFinal(macroArtifactDefinitions = listOf(trace)).associateBy { it.surface.surfaceId }
        assertTrue(decisions.getValue(firstCall.surfaceId).resolution is MacroResolution.Resolved)
        assertTrue(decisions.getValue(secondCall.surfaceId).resolution is MacroResolution.Unresolved)

        val registry =
            (
                MacroConstructionService.Identity.expand(
                    pre,
                    context,
                    classification,
                    MacroConstructionService.Mode.STRICT,
                ) as MacroConstructionResult.Success
            ).registry
        assertTrue(registry.isResolvedMacroImport(firstImport))
        assertFalse(registry.isResolvedMacroImport(secondImport), "第一文件的合法 Log 不能替第二文件的 Missing 绑定")
        assertEquals(setOf(Name.identifier("Trace")), registry.usedMacroNames(first, FqName("lib.macros")))
        assertTrue(registry.usedMacroNames(second, FqName("lib.macros")).isEmpty(), "第一文件的已解析 private 宏目标不得污染同包另一文件")
    }

    /**
     * 宏构造测试使用的最小 CFIR session、moduleData 和文件/导入/声明构造器。
     */
    private class Fixture {
        /**
         * 测试用源码 session。
         */
        val session: CfirSession = object : CfirSession(Kind.Source) {}
        /**
         * 绑定到测试 session 的源码模块数据。
         */
        val moduleData: CfirModuleData = CfirSourceModuleData(
            name = Name.identifier("<macro-test>"),
            dependencies = emptyList(),
            refinementDependencies = emptyList(),
            targetPlatform = CangJiePlatforms.defaultCangJiePlatform,
            platform = CfirPlatform.DEFAULT,
        ).also {
            it.bindSession(session)
            session.register(CfirModuleData::class, it)
        }

        /**
         * 构造带包指令、导入和声明的测试 CFIR 文件。
         */
        fun file(
            packageName: String,
            imports: List<org.cangnova.cangjie.cfir.declarations.CfirImport> = emptyList(),
            declarations: List<CfirDeclaration> = emptyList(),
            isMacroPackage: Boolean = false,
            fileName: String = "${packageName.replace('.', '_')}.cj",
        ): CfirFile =
            buildFile {
                source = null
                moduleData = this@Fixture.moduleData
                resolvePhase = CfirResolvePhase.RAW_CFIR
                origin = CfirDeclarationOrigin.Library
                attributes = CfirDeclarationAttributes.EMPTY
                symbol = CfirFileSymbol()
                name = fileName
                sourceFile = null
                packageDirective =
                    buildPackageDirective {
                        source = null
                        packageFqName = FqName(packageName)
                        this.isMacroPackage = isMacroPackage
                    }
                this.imports += imports
                sourceFileLinesMapping = null
                this.declarations += declarations
            }

        /**
         * 构造测试导入指令。
         */
        fun import(
            fqName: String,
            isAllUnder: Boolean = false,
            alias: String? = null,
        ) = buildImport {
            source = null
            importedFqName = FqName(fqName)
            this.isAllUnder = isAllUnder
            aliasName = alias?.let(Name::identifier)
            aliasSource = null
        }

        /**
         * 构造测试宏声明。
         */
        fun macroDeclaration(
            name: String,
            packageName: String,
        ): CfirMacroDeclaration {
            val macroSymbol = CfirMacroDeclarationSymbol(CallableId(FqName(packageName), Name.identifier(name)))
            val tokensType = ConeClassLikeType(ConeClassLikeLookupTagImpl(ClassId.topLevel(FqName("std.ast.Tokens"))))
            return buildMacroDeclaration {
                source = null
                moduleData = this@Fixture.moduleData
                resolvePhase = CfirResolvePhase.RAW_CFIR
                origin = CfirDeclarationOrigin.Library
                attributes = CfirDeclarationAttributes.EMPTY
                isLocal = false
                status = CfirDeclarationStatusImpl.DEFAULT
                returnTypeRef = buildResolvedTypeRef { coneType = tokensType }
                body = null
                symbol = macroSymbol
                this.name = Name.identifier(name)
                valueParameters +=
                    buildValueParameter {
                        moduleData = this@Fixture.moduleData
                        resolvePhase = CfirResolvePhase.RAW_CFIR
                        origin = CfirDeclarationOrigin.Library
                        attributes = CfirDeclarationAttributes.EMPTY
                        isLocal = false
                        isNamed = false
                        this.name = Name.identifier("input")
                        symbol = CfirValueParameterSymbol(CallableId(Name.identifier("input")))
                        containingDeclarationSymbol = macroSymbol
                        returnTypeRef = buildResolvedTypeRef { coneType = tokensType }
                    }
            }
        }
    }

    private companion object {
        /**
         * 根据完全限定名构造宏定义索引项。
         */
        fun macroEntry(
            fqName: String,
            source: MacroDefinitionEntry.Source,
        ): MacroDefinitionEntry {
            val full = FqName(fqName)
            return MacroDefinitionEntry(
                packageFqName = full.parent(),
                name = full.shortName(),
                source = source,
            )
        }

        /** 模拟 Raw builder 的包名补全，显式限定位只读取传入的源码名称。 */
        fun expressionRoutingSurface(id: Long, sourceName: String, packageName: String): MacroSurfaceExpr {
            val spelledName = FqName(sourceName)
            val explicitlyQualified = '.' in sourceName
            return surface(id, sourceName, packageName).copy(
                qualifiedName = if (explicitlyQualified) spelledName else FqName(packageName).child(spelledName.shortName()),
                isQualifiedName = explicitlyQualified,
                capturedRawSyntax = "@$sourceName(arg)",
            )
        }

        /** 裸内置注解与显式限定的声明宏使用不同源码身份，即使补全后的 FQN 相同。 */
        fun declarationRoutingSurface(id: Long, sourceName: String, packageName: String): MacroSurfaceDecl {
            val spelledName = FqName(sourceName)
            val explicitlyQualified = '.' in sourceName
            return MacroSurfaceDecl(
                surfaceId = id,
                qualifiedName = if (explicitlyQualified) spelledName else FqName(packageName).child(spelledName.shortName()),
                isQualifiedName = explicitlyQualified,
                kind = MacroSurface.Kind.PLAIN,
                parsingFacts = org.cangnova.cangjie.parsing.MacroParsingFacts(
                    org.cangnova.cangjie.parsing.MacroParsingScope.Declaration(
                        org.cangnova.cangjie.parsing.CjScopeKind.TOPLEVEL,
                    ),
                    org.cangnova.cangjie.parsing.CjMacroFragmentParent.OTHER,
                    null,
                ),
                hasParenthesis = false,
                attrTokens = emptyList(),
                hasAttr = false,
                inputTokens = emptyList(),
                sourceRange = null,
                scopeContext = MacroSurfaceScopeContext(
                    packageFqName = FqName(packageName),
                    sourceModuleName = BuiltInAnnotationRegistry.sourceModuleName(FqName(packageName)),
                    enclosingClassFqName = null,
                    enclosingFunctionName = null,
                ),
                modifiers = emptyList(),
                carriedAnnotations = emptyList(),
                capturedRawSyntax = "@$sourceName const value: Int64 = 1",
                containerContext = MacroSurfaceContainerContext(
                    outerDeclarationKind = MacroSurfaceContainerContext.OuterDeclarationKind.TOP_LEVEL,
                    isInsidePrimaryConstructor = false,
                    isInsideEnumBody = false,
                    isInsideBlock = false,
                ),
                replaceHandle = CfirReplaceHandle(id, topLevelMacroOwnerSnapshot(FqName(packageName))),
            )
        }

        /**
         * 构造带标准上下文的宏 surface。
         */
        fun surface(id: Long, name: String, packageName: String): MacroSurfaceExpr {
            return MacroSurfaceExpr(
                surfaceId = id,
                qualifiedName = FqName(name),
                isQualifiedName = '.' in name,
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
                inputTokens = emptyList(),
                sourceRange = MacroSurfaceSourceRange(
                    source = null,
                    startOffset = 0,
                    endOffset = name.length,
                ),
                scopeContext = MacroSurfaceScopeContext(
                    packageFqName = FqName(packageName),
                    sourceModuleName = BuiltInAnnotationRegistry.sourceModuleName(FqName(packageName)),
                    enclosingClassFqName = null,
                    enclosingFunctionName = null,
                ),
                modifiers = emptyList(),
                carriedAnnotations = emptyList(),
                capturedRawSyntax = null,
                containerContext = MacroSurfaceContainerContext(
                    outerDeclarationKind = MacroSurfaceContainerContext.OuterDeclarationKind.FUNCTION_BODY,
                    isInsidePrimaryConstructor = false,
                    isInsideEnumBody = false,
                    isInsideBlock = true,
                ),
                replaceHandle = CfirReplaceHandle(id, topLevelMacroOwnerSnapshot(FqName(packageName))),
            )
        }
    }
}
