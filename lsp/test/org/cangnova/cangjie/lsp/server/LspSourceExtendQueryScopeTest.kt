package org.cangnova.cangjie.lsp.server

import com.intellij.openapi.application.ReadAction
import org.cangnova.cangjie.analysis.api.projectStructure.CaSourceModule
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getResolutionFacade
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirResolvableModuleSession
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.expressions.CfirLazyBlock
import org.cangnova.cangjie.cfir.session.extendProviderOrNull
import org.cangnova.cangjie.cfir.session.ownExtendProvider
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
import org.cangnova.cangjie.cfir.types.PrimitiveTypeKind
import org.cangnova.cangjie.lsp.framework.AbstractLspIntegrationTest
import org.cangnova.cangjie.lsp.testkit.LspIntegrationTestConnection
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.psi.CjFile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 初始化真实 LSP source 模块后直接查询 LL extend provider，避免 didOpen 高亮预先解析正文掩盖查询边界。 */
class LspSourceExtendQueryScopeTest : AbstractLspIntegrationTest() {
    override val autoCreateDefaultSession = false

    /** 具体 Int8/UInt8 各自定向准备，IdealInt 的规范族联合仍完整，非 primitive extend 保持惰性。 */
    @Test
    fun builtinQueriesPrepareOnlyCanonicalFamilyAndPreserveOtherExtendBodies() {
        val builder =
            LspWorkspaceFixtureBuilder()
                .source(
                    "Signed.cj",
                    """
                    package sample.builtinquery.signed
                    extend Int8 {
                        public func signedValue(): Int64 { return 1 }
                    }
                    """.trimIndent(),
                ).source(
                    "Unsigned.cj",
                    """
                    package sample.builtinquery.unsigned
                    extend UInt8 {
                        public func unsignedValue(): Int64 { return 2 }
                    }
                    """.trimIndent(),
                ).source(
                    "Custom.cj",
                    """
                    package sample.builtinquery.custom
                    public class CustomReceiver {}
                    extend CustomReceiver {
                        public func customValue(): Int64 { return 3 }
                    }
                    """.trimIndent(),
                )
        withSourceQueryFixture(builder) { session, files ->
            assertEquals(3, files.size)
            val byName = files.associateBy { it.name }
            val signed =
                byName
                    .getValue("Signed.cj")
                    .declarations
                    .filterIsInstance<CfirExtend>()
                    .single()
            val unsigned =
                byName
                    .getValue("Unsigned.cj")
                    .declarations
                    .filterIsInstance<CfirExtend>()
                    .single()
            val custom =
                byName
                    .getValue("Custom.cj")
                    .declarations
                    .filterIsInstance<CfirExtend>()
                    .single()
            val sources = listOf(signed, unsigned, custom)
            assertTrue(sources.all { it.resolvePhase < CfirResolvePhase.TYPES })
            val provider = requireNotNull(session.extendProviderOrNull)

            assertEquals(listOf(signed), sourceResults(provider.getExtendsForBuiltinType(PrimitiveTypeKind.INT8), sources))
            assertTrue(signed.resolvePhase >= CfirResolvePhase.TYPES)
            assertTrue(unsigned.resolvePhase < CfirResolvePhase.TYPES, "Int8 查询不能预先完成 UInt8 extend")
            assertTrue(custom.resolvePhase < CfirResolvePhase.TYPES)
            assertEquals(listOf(unsigned), sourceResults(provider.getExtendsForBuiltinType(PrimitiveTypeKind.UINT8), sources))
            assertTrue(unsigned.resolvePhase >= CfirResolvePhase.TYPES)
            assertEquals(
                setOf(signed.symbol, unsigned.symbol),
                sourceResults(provider.getExtendsForBuiltinType(PrimitiveTypeKind.IDEAL_INT), sources).map { it.symbol }.toSet(),
                "IdealInt 必须按主干规范族联合 Int8/UInt8 结果",
            )
            val familyVersion = session.ownExtendProvider.modificationCount
            repeat(5) {
                assertEquals(
                    setOf(signed.symbol, unsigned.symbol),
                    sourceResults(provider.getExtendsForBuiltinType(PrimitiveTypeKind.IDEAL_INT), sources).map { it.symbol }.toSet(),
                )
                assertEquals(familyVersion, session.ownExtendProvider.modificationCount, "同版本规范族命中不能重复发布 source 索引")
                assertTrue(custom.resolvePhase < CfirResolvePhase.TYPES, "规范族查询不能强推自定义目标 extend")
            }
            assertBodiesRemainLazy(sources)
            assertEquals(sources.map { it.symbol }.toSet(), sourceResults(provider.getAllExtends(), sources).map { it.symbol }.toSet())
            assertTrue(sources.all { it.resolvePhase >= CfirResolvePhase.TYPES }, "显式全量查询仍须补齐所有 extend，不能省略检查输入")
            assertBodiesRemainLazy(sources)
        }
    }

    /** 包级查询只完成实际声明包，保留同目标其它包的 raw 结构归属，负结果与重复命中都不重复发布。 */
    @Test
    fun packageQueriesKeepUnrelatedExtendsUnresolvedAndFullEnumerationCompletesThem() {
        val builder =
            LspWorkspaceFixtureBuilder()
                .source(
                    "Selected.cj",
                    """
                    package sample.packagequery.selected
                    public class SelectedReceiver {}
                    extend SelectedReceiver {
                        public func selectedValue(): Int64 { return 1 }
                    }
                    extend Int8 {
                        public func selectedPrimitive(): Int64 { return 2 }
                    }
                    """.trimIndent(),
                ).source(
                    "Other.cj",
                    """
                    package sample.packagequery.other
                    private import sample.packagequery.selected.SelectedReceiver
                    public class OtherReceiver {}
                    extend OtherReceiver {
                        public func otherValue(): Int64 { return 3 }
                    }
                    extend SelectedReceiver {
                        public func sameTargetOtherPackage(): Int64 { return 4 }
                    }
                    """.trimIndent(),
                )
        withSourceQueryFixture(builder) { session, files ->
            assertEquals(2, files.size)
            val selected = files.single { it.name == "Selected.cj" }.declarations.filterIsInstance<CfirExtend>()
            val others = files.single { it.name == "Other.cj" }.declarations.filterIsInstance<CfirExtend>()
            val sources = selected + others
            assertEquals(4, sources.size)
            assertTrue(sources.all { it.resolvePhase < CfirResolvePhase.TYPES })
            val provider = requireNotNull(session.extendProviderOrNull)
            val missingPackage = FqName("sample.packagequery.missing")
            assertTrue(provider.getExtendsInPackage(missingPackage).isEmpty())
            val negativeVersion = session.ownExtendProvider.modificationCount
            repeat(5) {
                assertTrue(provider.getExtendsInPackage(missingPackage).isEmpty())
                assertEquals(negativeVersion, session.ownExtendProvider.modificationCount)
                assertTrue(sources.all { it.resolvePhase < CfirResolvePhase.TYPES }, "负包查询不能完成任意目标的类型头")
            }
            // 未命中声明也有实际结构 owner 记录；这些查询不要求把其类型头解析到 TYPES。
            for (file in files) {
                for (extend in file.declarations.filterIsInstance<CfirExtend>()) {
                    assertEquals(file.packageDirective.packageFqName, provider.getPackageFqName(extend))
                    assertSame(
                        extend,
                        provider.getContainingExtend(
                            extend.declarations
                                .filterIsInstance<CfirNamedFunction>()
                                .single()
                                .symbol,
                        ),
                    )
                    assertTrue(extend.resolvePhase < CfirResolvePhase.TYPES)
                }
            }

            val selectedPackage = FqName("sample.packagequery.selected")
            assertEquals(
                selected
                    .map {
                        it.symbol
                    }.toSet(),
                sourceResults(provider.getExtendsInPackage(selectedPackage), sources).map { it.symbol }.toSet(),
            )
            val selectedVersion = session.ownExtendProvider.modificationCount
            assertTrue(selected.all { it.resolvePhase >= CfirResolvePhase.TYPES })
            assertTrue(others.all { it.resolvePhase < CfirResolvePhase.TYPES }, "相同目标或不同目标的其它包 extend 均不能被包查询预热")
            repeat(5) {
                assertEquals(
                    selected
                        .map {
                            it.symbol
                        }.toSet(),
                    sourceResults(provider.getExtendsInPackage(selectedPackage), sources).map { it.symbol }.toSet(),
                )
                assertEquals(selectedVersion, session.ownExtendProvider.modificationCount, "同版本包命中不能重复发布索引")
                assertTrue(others.all { it.resolvePhase < CfirResolvePhase.TYPES })
            }
            assertBodiesRemainLazy(sources)
            assertEquals(sources.map { it.symbol }.toSet(), sourceResults(provider.getAllExtends(), sources).map { it.symbol }.toSet())
            assertTrue(sources.all { it.resolvePhase >= CfirResolvePhase.TYPES })
            assertBodiesRemainLazy(sources)
            val fullVersion = session.ownExtendProvider.modificationCount
            repeat(5) {
                assertEquals(sources.map { it.symbol }.toSet(), sourceResults(provider.getAllExtends(), sources).map { it.symbol }.toSet())
                assertEquals(fullVersion, session.ownExtendProvider.modificationCount)
            }
        }
    }

    /** 冷包查询不构建其它包的 raw 文件；全量发现换代后原包根仍保留规范身份和稳定完成结果。 */
    @Test
    @Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE") // 仅只读实际 LL cache 观察值，不开放生产 API 或反射私有状态。
    fun coldPackageQueryMaterializesOnlyItsOwnFilesUntilExplicitFullEnumeration() {
        LspWorkspaceFixtureBuilder()
            .source(
                "A.cj",
                """
                package sample.coldpackage.a
                public class AReceiver {}
                extend AReceiver {
                    public func aValue(): Int64 { return 1 }
                }
                """.trimIndent(),
            ).source(
                "B.cj",
                """
                package sample.coldpackage.b
                public class BReceiver {}
                extend BReceiver {
                    public func bValue(): Int64 { return 2 }
                }
                """.trimIndent(),
            ).build()
            .use { fixture ->
                LspIntegrationTestConnection.create(defaultServerOptions()).use { connection ->
                    connection.initialize(fixture.initializeParams())
                    connection.initialized()
                    ReadAction.run<RuntimeException> {
                        val context = connection.server.context
                        val module =
                            context.projectStructureState.allSourceLikeModules
                                .filterIsInstance<CaSourceModule>()
                                .single()
                        val facade = module.getResolutionFacade(context.environment.project)
                        val session = facade.sessionProvider.getResolvableSession(module)
                        val cache = session.moduleComponents.cache
                        val psiFiles = module.psiRoots.filterIsInstance<CjFile>()
                        val aPsi = psiFiles.single { it.name == "A.cj" }
                        val bPsi = psiFiles.single { it.name == "B.cj" }
                        assertNull(cache.getCachedCfirFile(bPsi), "冷态不能预构建 B 的 raw CFIR")
                        assertTrue(cache.getAllCachedCfirFilesForResolution().all { it.name == "A.cj" }, "查询前 cache 只能为空或包含 A")
                        val provider = requireNotNull(session.extendProviderOrNull)
                        val aPackage = FqName("sample.coldpackage.a")
                        val first = provider.getExtendsInPackage(aPackage).single()
                        val aRaw = requireNotNull(cache.getCachedCfirFile(aPsi))
                        val aExtend = aRaw.declarations.filterIsInstance<CfirExtend>().single()
                        assertSame(aExtend, first, "包命中必须使用 A 的正式规范 CFIR 声明")
                        assertEquals(
                            setOf("A.cj"),
                            cache.getAllCachedCfirFilesForResolution().map { it.name }.toSet(),
                            "包过滤必须在 raw 文件材料化之前生效",
                        )
                        assertNull(cache.getCachedCfirFile(bPsi), "A 命中后 B 仍不能拥有 raw CFIR")
                        val aFilesVersion = cache.getFileSetVersion()
                        val aExtendVersion = cache.getExtendSourcesVersion()
                        val aIndexVersion = session.ownExtendProvider.modificationCount
                        repeat(5) {
                            assertSame(aExtend, provider.getExtendsInPackage(aPackage).single())
                            assertEquals(aFilesVersion, cache.getFileSetVersion())
                            assertEquals(aExtendVersion, cache.getExtendSourcesVersion())
                            assertEquals(aIndexVersion, session.ownExtendProvider.modificationCount)
                            assertNull(cache.getCachedCfirFile(bPsi))
                        }
                        assertBodiesRemainLazy(listOf(aExtend))

                        val all = provider.getAllExtends()
                        val bRaw = requireNotNull(cache.getCachedCfirFile(bPsi))
                        val bExtend = bRaw.declarations.filterIsInstance<CfirExtend>().single()
                        assertEquals(setOf("A.cj", "B.cj"), cache.getAllCachedCfirFilesForResolution().map { it.name }.toSet())
                        val fullFilesVersion = cache.getFileSetVersion()
                        val fullExtendVersion = cache.getExtendSourcesVersion()
                        assertNotEquals(aFilesVersion, fullFilesVersion, "显式全量发现必须真实推进文件集合版本")
                        assertNotEquals(aExtendVersion, fullExtendVersion, "新增含 extend 的 B 文件必须真实推进专用来源版本")
                        assertSame(aRaw, cache.getCachedCfirFile(aPsi), "发现 B 不能重建 A 的规范文件")
                        assertEquals(
                            setOf(aExtend.symbol, bExtend.symbol),
                            sourceResults(all, listOf(aExtend, bExtend)).map { it.symbol }.toSet(),
                        )
                        assertTrue(listOf(aExtend, bExtend).all { it.resolvePhase >= CfirResolvePhase.TYPES })
                        assertSame(aExtend, provider.getExtendsInPackage(aPackage).single(), "跨 file-set 版本不能复用错包或重建旧声明")
                        val revisitedIndexVersion = session.ownExtendProvider.modificationCount
                        repeat(5) {
                            assertSame(aExtend, provider.getExtendsInPackage(aPackage).single())
                            assertEquals(fullFilesVersion, cache.getFileSetVersion())
                            assertEquals(fullExtendVersion, cache.getExtendSourcesVersion())
                            assertEquals(
                                revisitedIndexVersion,
                                session.ownExtendProvider.modificationCount,
                                "新文件集合代次的 A 包完成键必须保持稳定",
                            )
                        }
                        assertBodiesRemainLazy(listOf(aExtend, bExtend))
                    }
                }
            }
    }

    /** 无 extend 的 Helper 初次构建只改变通用文件集，不清除已完成的正/负目标及包查询。 */
    @Test
    @Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")
    fun loadingAHelperWithoutExtendsPreservesCompletedTargetAndPackageQueries() {
        LspWorkspaceFixtureBuilder()
            .source("Signed.cj", "package sample.extendversion.signed\nextend Int8 { public func signedValue(): Int64 { return 1 } }\n")
            .source(
                "Unsigned.cj",
                "package sample.extendversion.unsigned\nextend UInt8 { public func unsignedValue(): Int64 { return 2 } }\n",
            ).source("Helper.cj", "package sample.extendversion.helper\nfunc helperValue(): Int64 { return 3 }\n")
            .build()
            .use { fixture ->
                LspIntegrationTestConnection.create(defaultServerOptions()).use { connection ->
                    connection.initialize(fixture.initializeParams())
                    connection.initialized()
                    ReadAction.run<RuntimeException> {
                        val context = connection.server.context
                        val module =
                            context.projectStructureState.allSourceLikeModules
                                .filterIsInstance<CaSourceModule>()
                                .single()
                        val facade = module.getResolutionFacade(context.environment.project)
                        val session = facade.sessionProvider.getResolvableSession(module)
                        val cache = session.moduleComponents.cache
                        val psiFiles = module.psiRoots.filterIsInstance<CjFile>()
                        val signedPsi = psiFiles.single { it.name == "Signed.cj" }
                        val unsignedPsi = psiFiles.single { it.name == "Unsigned.cj" }
                        val helperPsi = psiFiles.single { it.name == "Helper.cj" }
                        val provider = requireNotNull(session.extendProviderOrNull)
                        provider.getExtendsForBuiltinType(PrimitiveTypeKind.INT8)
                        val signed = requireNotNull(cache.getCachedCfirFile(signedPsi)).declarations.filterIsInstance<CfirExtend>().single()
                        val unsigned =
                            requireNotNull(
                                cache.getCachedCfirFile(unsignedPsi),
                            ).declarations.filterIsInstance<CfirExtend>().single()
                        val sources = listOf(signed, unsigned)
                        assertEquals(setOf("Signed.cj", "Unsigned.cj"), cache.getAllCachedCfirFilesForResolution().map { it.name }.toSet())
                        assertNull(cache.getCachedCfirFile(helperPsi))
                        assertEquals(listOf(signed), sourceResults(provider.getExtendsForBuiltinType(PrimitiveTypeKind.INT8), sources))
                        assertTrue(sourceResults(provider.getExtendsForBuiltinType(PrimitiveTypeKind.FLOAT64), sources).isEmpty())
                        val signedPackage = FqName("sample.extendversion.signed")
                        assertEquals(listOf(signed), provider.getExtendsInPackage(signedPackage))
                        val generalVersion = cache.getFileSetVersion()
                        val extendVersion = cache.getExtendSourcesVersion()
                        val indexVersion = session.ownExtendProvider.modificationCount
                        assertTrue(unsigned.resolvePhase < CfirResolvePhase.TYPES, "Int8/Float64/其它包查询均不能预先完成 UInt8")

                        val helper = helperPsi.getOrBuildCfirFile(facade)
                        assertTrue(helper.declarations.filterIsInstance<CfirExtend>().isEmpty())
                        assertNotEquals(generalVersion, cache.getFileSetVersion(), "首次 Helper raw 构建必须进入通用来源表")
                        assertEquals(extendVersion, cache.getExtendSourcesVersion(), "不含 extend 的文件不能改变专用来源版本")
                        assertEquals(indexVersion, session.ownExtendProvider.modificationCount)
                        assertEquals(
                            setOf("Signed.cj", "Unsigned.cj"),
                            cache
                                .getExtendSourcesSnapshot()
                                .files
                                .map { it.name }
                                .toSet(),
                        )
                        repeat(5) {
                            assertEquals(listOf(signed), sourceResults(provider.getExtendsForBuiltinType(PrimitiveTypeKind.INT8), sources))
                            assertTrue(sourceResults(provider.getExtendsForBuiltinType(PrimitiveTypeKind.FLOAT64), sources).isEmpty())
                            assertEquals(listOf(signed), provider.getExtendsInPackage(signedPackage))
                            assertEquals(extendVersion, cache.getExtendSourcesVersion())
                            assertEquals(indexVersion, session.ownExtendProvider.modificationCount, "Helper 不能使已完成查询重建语义索引")
                            assertTrue(unsigned.resolvePhase < CfirResolvePhase.TYPES)
                        }
                        assertBodiesRemainLazy(sources)
                        assertEquals(
                            sources.map { it.symbol }.toSet(),
                            sourceResults(provider.getAllExtends(), sources).map { it.symbol }.toSet(),
                        )
                        assertTrue(unsigned.resolvePhase >= CfirResolvePhase.TYPES)
                        val fullIndexVersion = session.ownExtendProvider.modificationCount
                        assertTrue(fullIndexVersion > indexVersion, "首次 All 补齐 UInt8 类型头属于合法语义发布")
                        assertEquals(extendVersion, cache.getExtendSourcesVersion(), "阶段补齐没有新增 source 产品")
                        repeat(5) {
                            assertEquals(
                                sources.map { it.symbol }.toSet(),
                                sourceResults(provider.getAllExtends(), sources).map { it.symbol }.toSet(),
                            )
                            assertEquals(fullIndexVersion, session.ownExtendProvider.modificationCount)
                        }
                        assertBodiesRemainLazy(sources)
                    }
                }
            }
    }

    /** raw 失效即使作用于空缓存也推进专用版本，随后真实查询重建新规范根并补齐完整类型头。 */
    @Test
    @Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")
    fun rawInvalidationAdvancesExtendVersionEvenWhenEmptyAndRebuildsCanonicalExtends() {
        LspWorkspaceFixtureBuilder()
            .source("Signed.cj", "package sample.extendinvalidation\nextend Int8 { public func signedValue(): Int64 { return 1 } }\n")
            .source("Unsigned.cj", "package sample.extendinvalidation\nextend UInt8 { public func unsignedValue(): Int64 { return 2 } }\n")
            .build()
            .use { fixture ->
                LspIntegrationTestConnection.create(defaultServerOptions()).use { connection ->
                    connection.initialize(fixture.initializeParams())
                    connection.initialized()
                    ReadAction.run<RuntimeException> {
                        val context = connection.server.context
                        val module =
                            context.projectStructureState.allSourceLikeModules
                                .filterIsInstance<CaSourceModule>()
                                .single()
                        val facade = module.getResolutionFacade(context.environment.project)
                        val session = facade.sessionProvider.getResolvableSession(module)
                        val cache = session.moduleComponents.cache
                        val signedPsi = module.psiRoots.filterIsInstance<CjFile>().single { it.name == "Signed.cj" }
                        val unsignedPsi = module.psiRoots.filterIsInstance<CjFile>().single { it.name == "Unsigned.cj" }
                        val provider = requireNotNull(session.extendProviderOrNull)
                        provider.getAllExtends()
                        val oldSigned =
                            requireNotNull(
                                cache.getCachedCfirFile(signedPsi),
                            ).declarations.filterIsInstance<CfirExtend>().single()
                        val oldUnsigned =
                            requireNotNull(
                                cache.getCachedCfirFile(unsignedPsi),
                            ).declarations.filterIsInstance<CfirExtend>().single()
                        assertBodiesRemainLazy(listOf(oldSigned, oldUnsigned))
                        val originalVersion = cache.getExtendSourcesVersion()
                        cache.invalidateRawCfirFiles()
                        val clearedVersion = cache.getExtendSourcesVersion()
                        assertNotEquals(originalVersion, clearedVersion)
                        assertTrue(cache.getAllCachedCfirFilesForResolution().isEmpty())
                        cache.invalidateRawCfirFiles()
                        assertNotEquals(clearedVersion, cache.getExtendSourcesVersion(), "空缓存失效也必须撤销旧查询完成代次")
                        assertTrue(cache.getAllCachedCfirFilesForResolution().isEmpty())

                        val signedResults = provider.getExtendsForBuiltinType(PrimitiveTypeKind.INT8)
                        val newSigned =
                            requireNotNull(
                                cache.getCachedCfirFile(signedPsi),
                            ).declarations.filterIsInstance<CfirExtend>().single()
                        val newUnsigned =
                            requireNotNull(
                                cache.getCachedCfirFile(unsignedPsi),
                            ).declarations.filterIsInstance<CfirExtend>().single()
                        assertNotSame(oldSigned, newSigned)
                        assertNotSame(oldUnsigned, newUnsigned)
                        assertEquals(listOf(newSigned), sourceResults(signedResults, listOf(newSigned, newUnsigned)))
                        val all = provider.getAllExtends()
                        assertEquals(
                            setOf(newSigned.symbol, newUnsigned.symbol),
                            sourceResults(all, listOf(newSigned, newUnsigned)).map { it.symbol }.toSet(),
                        )
                        assertTrue(listOf(newSigned, newUnsigned).all { it.resolvePhase >= CfirResolvePhase.TYPES })
                        assertBodiesRemainLazy(listOf(newSigned, newUnsigned))
                        val rebuiltVersion = cache.getExtendSourcesVersion()
                        val indexVersion = session.ownExtendProvider.modificationCount
                        repeat(5) {
                            assertEquals(
                                setOf(
                                    newSigned.symbol,
                                    newUnsigned.symbol,
                                ),
                                sourceResults(provider.getAllExtends(), listOf(newSigned, newUnsigned))
                                    .map {
                                        it.symbol
                                    }.toSet(),
                            )
                            assertEquals(rebuiltVersion, cache.getExtendSourcesVersion())
                            assertEquals(indexVersion, session.ownExtendProvider.modificationCount)
                        }
                    }
                }
            }
    }

    /** 独立 resolver 已完成的全部头在首次 rebuild 中一并登记，随后另一个目标或 All 不得伪造新输入发布。 */
    @Test
    fun independentlyCompletedPrimitiveHeadsAreIndexedTogetherWithoutRepeatedPublication() {
        val builder =
            LspWorkspaceFixtureBuilder().source(
                "Extends.cj",
                """
                package sample.completedheads
                extend Int8 {
                    public func signedValue(): Int64 { return 1 }
                }
                extend UInt8 {
                    public func unsignedValue(): Int64 { return 2 }
                }
                """.trimIndent(),
            )
        withSourceQueryFixture(builder) { session, files ->
            val sources = files.single().declarations.filterIsInstance<CfirExtend>()
            assertEquals(2, sources.size)
            val signed =
                sources.single { extend ->
                    extend.declarations
                        .filterIsInstance<CfirNamedFunction>()
                        .single()
                        .name
                        .asString() ==
                        "signedValue"
                }
            val unsigned =
                sources.single { extend ->
                    extend.declarations
                        .filterIsInstance<CfirNamedFunction>()
                        .single()
                        .name
                        .asString() ==
                        "unsignedValue"
                }
            sources.forEach { it.lazyResolveToPhase(CfirResolvePhase.TYPES) }
            assertTrue(sources.all { it.resolvePhase >= CfirResolvePhase.TYPES }, "头必须由正式 lazy resolver 先独立完成")
            assertBodiesRemainLazy(sources)
            val provider = session.ownExtendProvider
            val before = provider.modificationCount
            assertSame(signed, provider.getExtendsForBuiltinType(PrimitiveTypeKind.INT8).single())
            val published = provider.modificationCount
            assertTrue(published > before, "首个目标查询必须发布当前所有已完成的实际模型")
            assertSame(unsigned, provider.getExtendsForBuiltinType(PrimitiveTypeKind.UINT8).single())
            assertEquals(published, provider.modificationCount, "UInt8 头已在首次 rebuild 中入库，不能因它不是首查询目标而重复发布")
            assertTrue(provider.getExtendsForBuiltinType(PrimitiveTypeKind.FLOAT64).isEmpty())
            assertEquals(published, provider.modificationCount)
            val all = provider.getAllExtends()
            assertEquals(sources, all, "同一原文件的全部 extend 保留声明顺序与身份")
            sources.zip(all).forEach { (original, indexed) -> assertSame(original, indexed) }
            assertEquals(published, provider.modificationCount, "All 仍完整查询，但已完成全集不能再次发布相同模型")
            repeat(5) {
                assertSame(signed, provider.getExtendsForBuiltinType(PrimitiveTypeKind.INT8).single())
                assertSame(unsigned, provider.getExtendsForBuiltinType(PrimitiveTypeKind.UINT8).single())
                assertTrue(provider.getExtendsForBuiltinType(PrimitiveTypeKind.FLOAT64).isEmpty())
                assertEquals(all, provider.getAllExtends())
                assertEquals(published, provider.modificationCount)
                assertTrue(sources.all { it.resolvePhase >= CfirResolvePhase.TYPES })
                assertBodiesRemainLazy(sources)
            }
        }
    }

    private fun sourceResults(
        results: List<CfirExtend>,
        sources: List<CfirExtend>,
    ): List<CfirExtend> = results.filter { result -> sources.any { it === result } }

    private fun assertBodiesRemainLazy(extends: List<CfirExtend>) {
        extends.flatMap { it.declarations.filterIsInstance<CfirNamedFunction>() }.forEach { function ->
            assertTrue(function.body is CfirLazyBlock, "索引查询不能提前解析 ${function.name} 的正文")
            assertTrue(function.resolvePhase < CfirResolvePhase.BODY_RESOLVE)
        }
    }

    /** 仅 initialize/initialized；真实 source PSI roots 通过正式 raw-file 入口构建，不打开文档。 */
    private fun withSourceQueryFixture(
        builder: LspWorkspaceFixtureBuilder,
        action: (LLCfirResolvableModuleSession, List<CfirFile>) -> Unit,
    ) {
        builder.build().use { fixture ->
            LspIntegrationTestConnection.create(defaultServerOptions()).use { connection ->
                connection.initialize(fixture.initializeParams())
                connection.initialized()
                ReadAction.run<RuntimeException> {
                    val context = connection.server.context
                    val module =
                        context.projectStructureState.allSourceLikeModules
                            .filterIsInstance<CaSourceModule>()
                            .single()
                    val facade = module.getResolutionFacade(context.environment.project)
                    val session = facade.sessionProvider.getResolvableSession(module)
                    val files = module.psiRoots.filterIsInstance<CjFile>().map { it.getOrBuildCfirFile(facade) }
                    action(session, files)
                }
            }
        }
    }
}
