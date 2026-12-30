@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

package org.cangnova.cangjie.analysis.low.level.api.cfir.resolve

import com.intellij.openapi.command.WriteCommandAction
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieDeclarationProvider
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieDeclarationProviderFactory
import org.cangnova.cangjie.analysis.api.platform.modification.CaElementModificationType
import org.cangnova.cangjie.analysis.api.platform.modification.CaSourceModificationLocality
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.resolveToCfirSymbol
import org.cangnova.cangjie.analysis.low.level.api.cfir.file.structure.LLCfirDeclarationModificationService
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirResolvableModuleSession
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders.LLCangJieSourceSymbolProvider
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.configurators.analysisApiCfirModifiablePsiSourceTestConfigurator
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolutionFacadeForTest
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolvableSessionForTest
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.analysis.test.framework.projectStructure.CjTestModule
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.session.ownExtendProvider
import org.cangnova.cangjie.cfir.session.services.CfirExtendTargetKey
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.psi.CjExtend
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjPsiFactory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 源码 extend 发现按真实 session 缓存，不能让重复成员查询再次枚举整个模块的声明索引。
 *
 * 使用生产 provider 构造器注入真实平台声明 provider 的计数委托；raw 文件、修改事件和
 * session 失效仍走生产链路。跨文件 extend 可见性取自官方 TypeCheckExtend.cpp:438–472，
 * 显式类型正文的局部性取自官方 PollutionAnalyzer.cpp:563–566。
 */
class CfirSourceExtendDiscoveryCacheTest :
    AbstractAnalysisApiExecutionTest(
        "analysis/low-level-api-cfir/testData/sourceExtendDiscoveryCache",
    ) {
    override val configurator = analysisApiCfirModifiablePsiSourceTestConfigurator(analyseInDependentSession = false)

    /** 首次发现仍覆盖其他源文件，重复发现不能再次查询声明索引或改变文件集合版本。 */
    @Test
    fun repeatedDiscoveryKeepsOneDeclarationIndexEnumeration(mainFile: CjFile) {
        val session = mainFile.getResolvableSessionForTest()
        mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest())
        val discovery = CountingDiscovery(session)
        val before = session.moduleComponents.cache.getFileSetVersion()

        val files = discovery.materialize()
        assertEquals(listOf("extensions.cj"), files.map { it.name })
        assertEquals(
            1,
            files
                .single()
                .declarations
                .filterIsInstance<CfirExtend>()
                .size,
        )
        assertEquals(1, discovery.enumerations)
        val after = session.moduleComponents.cache.getFileSetVersion()
        assertTrue(before != after, "首次构建另一个真实源文件必须改变文件集合版本")

        repeat(5) {
            assertSame(files.single(), discovery.materialize().single())
            assertEquals(after, session.moduleComponents.cache.getFileSetVersion())
        }
        assertEquals(1, discovery.enumerations, "缓存命中不能再次枚举模块级声明索引")
    }

    /** 显式类型函数的正文修改保留 session 与 extend 源文件发现，不影响其他文件的结构索引。 */
    @Test
    fun inBlockReplacementRetainsDiscoveredExtendFiles(mainFile: CjFile) {
        val session = mainFile.getResolvableSessionForTest()
        val facade = mainFile.getResolutionFacadeForTest()
        val file = mainFile.getOrBuildCfirFile(facade)
        val compute = mainFile.declarations.filterIsInstance<CjNamedFunction>().single()
        val symbol = compute.resolveToCfirSymbol(facade, CfirResolvePhase.BODY_RESOLVE)
        val discovery = CountingDiscovery(session)
        val extendsFile = discovery.materialize().single()
        val version = session.moduleComponents.cache.getFileSetVersion()
        val modificationService = LLCfirDeclarationModificationService.getInstance(mainFile.project)

        WriteCommandAction.runWriteCommandAction(mainFile.project) {
            val replacement = CjPsiFactory(mainFile.project).createFunction("func replacement(): Int64 { 42000 }")
            val body = requireNotNull(compute.bodyExpression).replace(requireNotNull(replacement.bodyExpression))
            val locality = modificationService.detectLocality(body, CaElementModificationType.Unknown)
            assertTrue(locality is CaSourceModificationLocality.InBlock)
            modificationService.handleInvalidation(body, locality)
            modificationService.flushDeferredModifications()
        }

        assertSame(session, mainFile.getResolvableSessionForTest())
        assertSame(file, mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest()))
        assertSame(symbol, compute.resolveToCfirSymbol(mainFile.getResolutionFacadeForTest(), CfirResolvePhase.BODY_RESOLVE))
        assertSame(extendsFile, discovery.materialize().single())
        assertEquals(1, discovery.enumerations)
        assertEquals(version, session.moduleComponents.cache.getFileSetVersion())
    }

    /** extend 结构变化必须退役旧 session，新 session 的发现读取新声明，不能复用旧发现结果。 */
    @Test
    fun structuralModificationCreatesANewDiscoveryGeneration(
        mainFile: CjFile,
        mainModule: CjTestModule,
    ) {
        val session = mainFile.getResolvableSessionForTest()
        val discovery = CountingDiscovery(session)
        val oldFile = discovery.materialize().single()
        assertTrue(
            oldFile
                .declarations
                .filterIsInstance<CfirExtend>()
                .single()
                .declarations
                .isEmpty(),
        )
        val extensionsFile = mainModule.cjFiles.single { it.name == "extensions.cj" }
        val extend = extensionsFile.declarations.filterIsInstance<CjExtend>().single()
        val modificationService = LLCfirDeclarationModificationService.getInstance(mainFile.project)

        WriteCommandAction.runWriteCommandAction(mainFile.project) {
            val replacement =
                CjPsiFactory(mainFile.project).createDeclaration<CjExtend>(
                    "extend Receiver { public func value(): Int64 { 42 } }",
                )
            val changed = extend.replace(replacement)
            val locality = modificationService.detectLocality(changed, CaElementModificationType.Unknown)
            assertTrue(locality is CaSourceModificationLocality.OutOfBlock)
            modificationService.handleInvalidation(changed, locality)
            modificationService.flushDeferredModifications()
        }

        val newSession = mainFile.getResolvableSessionForTest()
        assertNotSame(session, newSession)
        val newDiscovery = CountingDiscovery(newSession)
        val newFile = newDiscovery.materialize().single()
        assertNotSame(oldFile, newFile)
        val newExtend = newFile.declarations.filterIsInstance<CfirExtend>().single()
        assertEquals(
            "value",
            newExtend
                .declarations
                .filterIsInstance<CfirNamedFunction>()
                .single()
                .name
                .asString(),
        )
        assertSame(newFile, newDiscovery.materialize().single())
        assertEquals(1, discovery.enumerations)
        assertEquals(1, newDiscovery.enumerations)
    }

    /** 生产查询覆盖负结果、目标结果和全量结果；无扩展 raw 文件的物化不改变扩展来源版本。 */
    @Test
    fun realSessionQueriesObserveFileSetChanges(
        mainFile: CjFile,
        mainModule: CjTestModule,
    ) {
        val session = mainFile.getResolvableSessionForTest()
        val cache = session.moduleComponents.cache
        val file = mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest())
        val receiver = file.declarations.filterIsInstance<CfirClass>().single { it.name.asString() == "Receiver" }
        val target = CfirExtendTargetKey.ClassLike(receiver.symbol.classId)
        val absent = CfirExtendTargetKey.ClassLike(ClassId.topLevel(FqName("sample.lowlevel.extenddiscovery.Absent")))
        val extensionsFile = mainModule.cjFiles.single { it.name == "extensions.cj" }
        val helperFile = mainModule.cjFiles.single { it.name == "helper.cj" }
        val provider = session.ownExtendProvider
        val initialIndexVersion = provider.modificationCount
        assertNull(cache.getCachedCfirFile(extensionsFile), "首轮查询不能预热另一个文件的 extend")
        assertNull(cache.getCachedCfirFile(helperFile), "没有 extend 的文件也不应被发现入口提前物化")

        assertTrue(provider.getExtendsForTarget(absent).isEmpty())
        val negativeIndexVersion = provider.modificationCount
        assertTrue(negativeIndexVersion > initialIndexVersion, "首次负结果仍需发布当前完整文件集合的索引")
        val discoveredFile = requireNotNull(cache.getCachedCfirFile(extensionsFile))
        val extend = discoveredFile.declarations.filterIsInstance<CfirExtend>().single()
        assertTrue(extend.resolvePhase < CfirResolvePhase.TYPES, "负目标查询不能推进不匹配的 extend")
        val discoveredFilesVersion = cache.getFileSetVersion()
        repeat(5) {
            assertTrue(provider.getExtendsForTarget(absent).isEmpty())
            assertEquals(negativeIndexVersion, provider.modificationCount)
            assertEquals(discoveredFilesVersion, cache.getFileSetVersion())
        }

        assertSame(extend, provider.getExtendsForTarget(target).single())
        val targetIndexVersion = provider.modificationCount
        assertTrue(targetIndexVersion > negativeIndexVersion, "首次命中必须发布真实完成的目标")
        repeat(5) {
            assertSame(extend, provider.getExtendsForTarget(target).single())
            assertEquals(targetIndexVersion, provider.modificationCount)
        }
        assertSame(extend, provider.getAllExtends().single())
        val completeIndexVersion = provider.modificationCount
        assertEquals(targetIndexVersion, completeIndexVersion, "全集与已完成目标包含相同模型时，不能重复发布")
        repeat(5) {
            assertSame(extend, provider.getAllExtends().single())
            assertSame(extend, provider.getExtendsForClass(receiver.symbol.classId).single())
            assertSame(extend, provider.getExtendsForTarget(target, file.packageDirective.packageFqName).single())
            assertTrue(provider.getExtendsForTarget(absent).isEmpty())
            assertEquals(completeIndexVersion, provider.modificationCount)
        }

        assertNull(cache.getCachedCfirFile(helperFile))
        val helper = helperFile.getOrBuildCfirFile(helperFile.getResolutionFacadeForTest())
        assertSame(helper, cache.getCachedCfirFile(helperFile))
        assertTrue(cache.getFileSetVersion() != discoveredFilesVersion, "新增 raw 文件必须使已有完成版本失效")
        assertSame(extend, provider.getAllExtends().single())
        val expandedIndexVersion = provider.modificationCount
        assertEquals(completeIndexVersion, expandedIndexVersion, "仅物化无扩展的 helper 不能撤销已经完成的扩展索引")
        val expandedFilesVersion = cache.getFileSetVersion()
        repeat(5) {
            assertSame(extend, provider.getAllExtends().single())
            assertSame(extend, provider.getExtendsForTarget(target).single())
            assertTrue(provider.getExtendsForTarget(absent).isEmpty())
            assertEquals(expandedIndexVersion, provider.modificationCount)
            assertEquals(expandedFilesVersion, cache.getFileSetVersion())
        }
    }

    /** 空文件集合也是完成结果，不能让每次空查询重新发现或保持未发布状态。 */
    @Test
    fun emptySessionQueriesPublishAStableCompletedIndex(mainFile: CjFile) {
        val session = mainFile.getResolvableSessionForTest()
        val cache = session.moduleComponents.cache
        val provider = session.ownExtendProvider
        val absent = CfirExtendTargetKey.ClassLike(ClassId.topLevel(FqName("sample.lowlevel.extenddiscovery.Absent")))
        assertTrue(cache.getFileSetSnapshot().files.isEmpty(), "测试从尚未构建 raw 文件的真实 session 开始")
        val initialIndexVersion = provider.modificationCount
        val filesVersion = cache.getFileSetVersion()

        assertTrue(provider.getAllExtends().isEmpty())
        val completeIndexVersion = provider.modificationCount
        assertTrue(completeIndexVersion > initialIndexVersion, "空集合也必须发布完成索引")
        repeat(5) {
            assertTrue(provider.getAllExtends().isEmpty())
            assertTrue(provider.getExtendsForTarget(absent).isEmpty())
            assertEquals(completeIndexVersion, provider.modificationCount)
            assertEquals(filesVersion, cache.getFileSetVersion())
            assertTrue(cache.getFileSetSnapshot().files.isEmpty())
        }
    }

    /** 只计数生产发现入口，其他声明查询与 CFIR 构建完全委托真实平台服务。 */
    private class CountingDiscovery(
        session: LLCfirResolvableModuleSession,
    ) {
        var enumerations: Int = 0
            private set

        private val provider =
            LLCangJieSourceSymbolProvider(session, session.moduleComponents) { scope ->
                val delegate =
                    CangJieDeclarationProviderFactory
                        .getInstance(session.project)
                        .createDeclarationProvider(scope, session.moduleComponents.module)
                object : CangJieDeclarationProvider by delegate {
                    override fun getTopLevelExtendFiles(): Collection<CjFile> {
                        enumerations++
                        return delegate.getTopLevelExtendFiles()
                    }
                }
            }

        fun materialize(): List<CfirFile> = provider.materializeTopLevelExtendFiles()
    }
}
