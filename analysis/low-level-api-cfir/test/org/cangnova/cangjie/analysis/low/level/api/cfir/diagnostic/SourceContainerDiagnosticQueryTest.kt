@file:OptIn(
    org.cangnova.cangjie.analysis.api.CaPlatformInterface::class,
    org.cangnova.cangjie.analysis.api.CaExperimentalApi::class,
)

package org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostic

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.api.projectStructure.CaDanglingFileModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaDanglingFileResolutionMode.PREFER_SELF
import org.cangnova.cangjie.analysis.api.projectStructure.copyOrigin
import org.cangnova.cangjie.analysis.api.projectStructure.withDanglingFileResolutionMode
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.DiagnosticCheckerFilter
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.LLResolutionFacade
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.collectDiagnosticsForFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getDiagnostics
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getModule
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.DiagnosticCollectionFailures
import org.cangnova.cangjie.analysis.low.level.api.cfir.element.builder.getNonLocalContainingOrThisDeclaration
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.TargetSourceTestSupport
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.configurators.analysisApiCfirSourceTestConfigurator
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolutionFacadeForTest
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.CfirElementFinder
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.analysis.test.framework.projectStructure.cjTestModuleStructure
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticFactoryN
import org.cangnova.cangjie.cfir.diagnostics.CjPsiDiagnostic
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.psi.CjClass
import org.cangnova.cangjie.psi.CjDeclaration
import org.cangnova.cangjie.psi.CjElement
import org.cangnova.cangjie.psi.CjExtend
import org.cangnova.cangjie.psi.CjFieldVariable
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjNameReferenceExpression
import org.cangnova.cangjie.psi.CjNamedDeclaration
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjPatternVariable
import org.cangnova.cangjie.psi.CjTypeStatement
import org.cangnova.cangjie.psi.stubs.elements.getAllBindings
import org.cangnova.cangjie.source.CjPsiSourceElement
import org.cangnova.cangjie.test.services.TestServices
import org.junit.jupiter.api.Assertions.assertAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.function.Executable
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/**
 * 真实源码引用的直接诊断必须聚合最近声明、外围容器和文件结构中的同一 PSI 诊断。
 *
 * Kotlin 固定对象 3c7a504 的 FileStructure.directDiagnostics 通过 containersOf 遍历祖先；
 * 本测试保持现有 getDiagnostics 的 Collection 合同，并在整文件收集前发起引用查询。
 * forward01/02/04 语义来自 validation/cjmp-resume-20261205/forward-initialization/native；
 * 原六份输入经官方 cjc 1.1.3 核证，共 13 errors；extendNestedDiagnostic 另核证 5 errors。
 * G 标记首字符，U/N/I/T 保留本仓全名范围合同，官方首字符高亮不覆盖该合同。
 * 每份输入分别从 origin/target 冷查；target 只取当前 Parsed 产品的精确对象对应。
 */
class SourceContainerDiagnosticQueryTest :
    AbstractAnalysisApiExecutionTest(
        "analysis/low-level-api-cfir/testData/diagnostics/containerQuery",
    ) {
    override val configurator = analysisApiCfirSourceTestConfigurator(analyseInDependentSession = false)

    /** 同一引用必须同时取得 U 和文件级 G，另一个引用及另一声明的错误不能混入。 */
    @ParameterizedTest(name = "target first: {0}")
    @ValueSource(booleans = [false, true])
    fun sameFileProperty(
        targetFirst: Boolean,
        mainFile: CjFile,
    ) {
        val first = reference(mainFile, "second + second", "second")
        val repeated = reference(mainFile, "second + second", "second", occurrence = 1)
        val unrelated = reference(mainFile, "return missingElsewhere", "missingElsewhere")
        assertQueries(
            listOf(
                Query(first, CjPatternVariable::class.java, "first"),
                Query(repeated, CjPatternVariable::class.java, "first"),
                Query(unrelated, CjNamedFunction::class.java, "unrelated"),
            ),
            mapOf(
                mainFile to
                    listOf(
                        ExpectedDiagnostic(first, CfirErrors.UNDEFINED_VARIABLE),
                        ExpectedDiagnostic(first, CfirErrors.GLOBAL_VAR_USED_BEFORE_INITIALIZATION, highlightLength = 1),
                        ExpectedDiagnostic(unrelated, CfirErrors.UNRESOLVED_REFERENCE),
                    ),
            ),
            targetFirst,
        )
    }

    /** 已调用函数和仅保存的命名函数都能在函数体引用处获得文件级 G，调用点没有该诊断。 */
    @ParameterizedTest(name = "target first: {0}")
    @ValueSource(booleans = [false, true])
    fun functionReference(
        targetFirst: Boolean,
        mainFile: CjFile,
    ) {
        val second = reference(mainFile, "return second + second", "second")
        val repeated = reference(mainFile, "return second + second", "second", occurrence = 1)
        val fourth = reference(mainFile, "return fourth", "fourth")
        val calledFunction = reference(mainFile, "= readSecond()", "readSecond")
        val storedFunction = reference(mainFile, "= readFourth", "readFourth")
        assertQueries(
            listOf(
                Query(second, CjNamedFunction::class.java, "readSecond"),
                Query(repeated, CjNamedFunction::class.java, "readSecond"),
                Query(fourth, CjNamedFunction::class.java, "readFourth"),
                Query(calledFunction, CjPatternVariable::class.java, "first"),
                Query(storedFunction, CjPatternVariable::class.java, "storedFunction"),
            ),
            mapOf(
                mainFile to
                    listOf(
                        ExpectedDiagnostic(second, CfirErrors.GLOBAL_VAR_USED_BEFORE_INITIALIZATION, highlightLength = 1),
                        ExpectedDiagnostic(fourth, CfirErrors.GLOBAL_VAR_USED_BEFORE_INITIALIZATION, highlightLength = 1),
                    ),
            ),
            targetFirst,
        )
    }

    /** 纯跨文件环只在 b.cj 的闭环引用处报告 I，不把另一文件的引用作为请求结果。 */
    @ParameterizedTest(name = "target first: {0}")
    @ValueSource(booleans = [false, true])
    fun crossFileCycle(
        targetFirst: Boolean,
        mainFile: CjFile,
        testServices: TestServices,
    ) {
        assertEquals("b.cj", mainFile.name)
        val otherFile = testServices.cjTestModuleStructure.allCjFiles.single { it.name == "a.cj" }
        val left = reference(mainFile, "= left", "left")
        val right = reference(otherFile, "= right", "right")
        assertQueries(
            listOf(
                Query(left, CjPatternVariable::class.java, "right"),
                Query(right, CjPatternVariable::class.java, "left"),
            ),
            mapOf(
                mainFile to listOf(ExpectedDiagnostic(left, CfirErrors.USED_BEFORE_INITIALIZATION)),
                otherFile to emptyList(),
            ),
            targetFirst,
        )
    }

    /** 局部变量属于外围函数结构；祖先查询不能复制 unresolved，也不能返回同函数的其它位置。 */
    @ParameterizedTest(name = "target first: {0}")
    @ValueSource(booleans = [false, true])
    fun localUnresolved(
        targetFirst: Boolean,
        mainFile: CjFile,
    ) {
        val missing = reference(mainFile, "= missingLocal", "missingLocal")
        val valid = reference(mainFile, "return value", "value")
        val unrelated = reference(mainFile, "return missingElsewhere", "missingElsewhere")
        assertQueries(
            listOf(
                Query(missing, CjNamedFunction::class.java, "query"),
                Query(valid, CjNamedFunction::class.java, "query"),
                Query(unrelated, CjNamedFunction::class.java, "unrelated"),
            ),
            mapOf(
                mainFile to
                    listOf(
                        ExpectedDiagnostic(missing, CfirErrors.UNRESOLVED_REFERENCE),
                        ExpectedDiagnostic(unrelated, CfirErrors.UNRESOLVED_REFERENCE),
                    ),
            ),
            targetFirst,
        )
    }

    /**
     * 官方生成 I/G 后按相同主范围保存一条；公有 API 的 I 全名与 G 首字符范围不同，保留两条。
     * 不把 CLI 保存层的合并误解为静态依赖边不存在。
     */
    @ParameterizedTest(name = "target first: {0}")
    @ValueSource(booleans = [false, true])
    fun staticProperty(
        targetFirst: Boolean,
        mainFile: CjFile,
    ) {
        val second = reference(mainFile, "= second", "second")
        assertQueries(
            listOf(Query(second, CjFieldVariable::class.java, "first")),
            mapOf(
                mainFile to
                    listOf(
                        ExpectedDiagnostic(second, CfirErrors.USED_BEFORE_INITIALIZATION),
                        ExpectedDiagnostic(second, CfirErrors.GLOBAL_VAR_USED_BEFORE_INITIALIZATION, highlightLength = 1),
                    ),
            ),
            targetFirst,
        )
    }

    /** 类头、字段和嵌套函数共享祖先链，但各请求只能取得自身 PSI 的诊断。 */
    @ParameterizedTest(name = "target first: {0}")
    @ValueSource(booleans = [false, true])
    fun privateClassNestedDiagnostic(
        targetFirst: Boolean,
        mainFile: CjFile,
    ) {
        val bound = reference(mainFile, "where T <: MissingBound", "MissingBound")
        val second = reference(mainFile, "= second", "second")
        val missing = reference(mainFile, "return missingNested", "missingNested")
        val valid = reference(mainFile, "return second", "second")
        val unrelated = reference(mainFile, "return missingElsewhere", "missingElsewhere")
        assertQueries(
            listOf(
                Query(bound, CjClass::class.java, "Holder"),
                Query(second, CjFieldVariable::class.java, "first"),
                Query(missing, CjNamedFunction::class.java, "query"),
                Query(valid, CjNamedFunction::class.java, "valid"),
                Query(unrelated, CjNamedFunction::class.java, "unrelated"),
            ),
            mapOf(
                mainFile to
                    listOf(
                        ExpectedDiagnostic(bound, CfirErrors.UNDECLARED_TYPE_NAME),
                        ExpectedDiagnostic(second, CfirErrors.USED_BEFORE_INITIALIZATION),
                        ExpectedDiagnostic(missing, CfirErrors.UNRESOLVED_REFERENCE),
                        ExpectedDiagnostic(unrelated, CfirErrors.UNRESOLVED_REFERENCE),
                    ),
            ),
            targetFirst,
        )
    }

    /**
     * 类字段、类函数、扩展约束与扩展函数均有真实归属，非物理原树也不能重复收集成员。
     * 官方 cjc 1.1.3：I 为 4:24，N 为 8:16、18:16、27:12，T 为 16:40，共 5 errors、0 warnings。
     * 类型和标识符的错误种类依据官方 DiagnosticSema.def、TypeCheckReference.cpp 与扩展文档核证。
     */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["origin", "target", "nonphysical-origin", "nonphysical-target"])
    fun extendNestedDiagnostic(
        order: String,
        mainFile: CjFile,
    ) = withQueryFile(mainFile, order) { file, targetFirst ->
        val second = reference(file, "= second", "second")
        val missingClass = reference(file, "return missingClass", "missingClass")
        val validClass = reference(file, "return second", "second")
        val bound = reference(file, "where T <: MissingExtendBound", "MissingExtendBound")
        val receiver = reference(file, "extend<T> ExtendedHolder<T>", "ExtendedHolder")
        val missingExtend = reference(file, "return missingExtend", "missingExtend")
        val unrelated = reference(file, "return missingElsewhere", "missingElsewhere")
        assertQueries(
            listOf(
                Query(second, CjFieldVariable::class.java, "first"),
                Query(missingClass, CjNamedFunction::class.java, "classQuery"),
                Query(validClass, CjNamedFunction::class.java, "classValid"),
                Query(bound, CjExtend::class.java, "ExtendedHolder"),
                Query(receiver, CjExtend::class.java, "ExtendedHolder"),
                Query(missingExtend, CjNamedFunction::class.java, "extendQuery"),
                Query(unrelated, CjNamedFunction::class.java, "unrelated"),
            ),
            mapOf(
                file to
                    listOf(
                        ExpectedDiagnostic(second, CfirErrors.USED_BEFORE_INITIALIZATION),
                        ExpectedDiagnostic(missingClass, CfirErrors.UNRESOLVED_REFERENCE),
                        ExpectedDiagnostic(bound, CfirErrors.UNDECLARED_TYPE_NAME),
                        ExpectedDiagnostic(missingExtend, CfirErrors.UNRESOLVED_REFERENCE),
                        ExpectedDiagnostic(unrelated, CfirErrors.UNRESOLVED_REFERENCE),
                    ),
            ),
            targetFirst,
        )
    }

    /** 坏约束仍须检查原声明对接口的实现，不能把自身接口误标为其它 extend 的成员。 */
    @ParameterizedTest(name = "target first: {0}")
    @ValueSource(booleans = [false, true])
    fun wrongReturn(
        targetFirst: Boolean,
        mainFile: CjFile,
    ) {
        assertInterfaceConstraintQueries(mainFile, targetFirst, incompatibleReturn = true)
    }

    /** 正确实现 control 仅报告坏上界，接口继承输入依然完整。 */
    @ParameterizedTest(name = "target first: {0}")
    @ValueSource(booleans = [false, true])
    fun matchingReturn(
        targetFirst: Boolean,
        mainFile: CjFile,
    ) {
        assertInterfaceConstraintQueries(mainFile, targetFirst, incompatibleReturn = false)
    }

    private fun assertInterfaceConstraintQueries(
        mainFile: CjFile,
        targetFirst: Boolean,
        incompatibleReturn: Boolean,
    ) {
        val bound = reference(mainFile, "where T <: MissingBound", "MissingBound")
        val extend = mainFile.declarations.filterIsInstance<CjExtend>().single()
        val value = requireNotNull(extend.body).declarations.filterIsInstance<CjNamedFunction>().single { it.name == "value" }
        val expected = mutableListOf(ExpectedDiagnostic(bound, CfirErrors.UNDECLARED_TYPE_NAME))
        if (incompatibleReturn) {
            // 原生函数名诊断的 source 是真实名称 token；直接函数查询不会递归认领 token 上的诊断。
            expected += ExpectedDiagnostic(requireNotNull(value.nameIdentifier), CfirErrors.RETURN_TYPE_INCOMPATIBLE)
        }
        assertQueries(
            listOf(Query(bound, CjExtend::class.java, "ExtendedHolder"), Query(value, CjNamedFunction::class.java, "value")),
            mapOf(mainFile to expected),
            targetFirst,
        )
    }

    /**
     * CjTestUtil.trySetupPsiForFile(..., true, false) 启用事件系统，mainFile 的 PSI 物理性为 true。
     * LightVirtualFile 的 viewProvider 物理性为 false，不能据此宣称原 PSI 已是非物理。
     * 非物理用例复用既有副本与作用域化 dangling 配置，当前 Parsed 的 origin 必须是副本自身。
     */
    private fun withQueryFile(
        mainFile: CjFile,
        order: String,
        action: (CjFile, Boolean) -> Unit,
    ) {
        assertTrue(mainFile.isPhysical, "Framework source PSI enables the event system")
        assertFalse(mainFile.viewProvider.isPhysical, "LightVirtualFile has a nonphysical view provider")
        when (order) {
            "origin" -> {
                action(mainFile, false)
            }

            "target" -> {
                action(mainFile, true)
            }

            "nonphysical-origin", "nonphysical-target" -> {
                val copy = mainFile.copy() as CjFile
                assertFalse(copy.isPhysical, "The original PSI of this compilation must be nonphysical")
                assertNotSame(mainFile, copy)
                assertSame(mainFile, copy.copyOrigin)
                withDanglingFileResolutionMode(copy, PREFER_SELF) {
                    val module = copy.getResolutionFacadeForTest().getModule(copy) as CaDanglingFileModule
                    assertEquals(PREFER_SELF, module.resolutionMode)
                    action(copy, order == "nonphysical-target")
                }
            }

            else -> {
                error("Unknown query order: $order")
            }
        }
    }

    /** 查询只使用解析器建立的真实原始 PSI，不构造 CFIR 或诊断对象。 */
    private fun reference(
        file: CjFile,
        fragment: String,
        name: String,
        occurrence: Int = 0,
    ): CjNameReferenceExpression {
        val fragmentOffset = file.text.indexOf(fragment)
        require(fragmentOffset >= 0 && file.text.lastIndexOf(fragment) == fragmentOffset) {
            "Fixture must contain exactly one fragment: $fragment"
        }
        var nameOffset = -1
        repeat(occurrence + 1) {
            nameOffset = fragment.indexOf(name, nameOffset + 1)
            require(nameOffset >= 0) { "Missing occurrence $occurrence of $name in $fragment" }
        }
        val range = TextRange(fragmentOffset + nameOffset, fragmentOffset + nameOffset + name.length)
        return PsiTreeUtil
            .collectElementsOfType(file, CjNameReferenceExpression::class.java)
            .single { it.textRange == range }
            .also { assertSame(file, it.containingFile) }
    }

    /**
     * 原树和目标树分别先发起冷查询；重复查询、整文件收集后仍须返回同一诊断对象。
     * target 由 getOrBuildCfirFile 所持有的本代 Parsed 精确对应，公开诊断 PSI 始终导航到 origin。
     * 完整多重集保留全部 factory、全部范围和 PSI 身份，不去重、不只筛选目标工厂。
     */
    private fun assertQueries(
        queries: List<Query>,
        expectedByFile: Map<CjFile, List<ExpectedDiagnostic>>,
        targetFirst: Boolean,
    ) {
        queries.forEach { query ->
            val container = query.reference.getNonLocalContainingOrThisDeclaration()
            assertTrue(query.containerType.isInstance(container), "Unexpected nearest container for ${query.reference.text}")
            // 模式声明拥有绑定集合，自身不是一个命名绑定；按真实模式叶子验收 owner。
            if (container is CjPatternVariable) {
                assertEquals(listOf(query.containerName), requireNotNull(container.pattern).getAllBindings().map { it.name })
            } else {
                assertEquals(query.containerName, (container as CjNamedDeclaration).name)
            }
        }
        val facades = expectedByFile.keys.associateWith { it.getResolutionFacadeForTest() }
        val cfirFiles = expectedByFile.keys.associateWith { it.getOrBuildCfirFile(facades.getValue(it)) }
        val sources =
            expectedByFile.keys.associateWith { file ->
                TargetSourceTestSupport(cfirFiles.getValue(file), file)
            }
        val targetReferences =
            queries.map { query ->
                val source = sources.getValue(query.reference.containingCjFile)
                val target = source.targetElement(query.reference) as CjElement
                val container = requireNotNull(query.reference.getNonLocalContainingOrThisDeclaration())
                assertSame(source.targetElement(container), target.getNonLocalContainingOrThisDeclaration())
                target
            }
        expectedByFile.keys.forEach { file ->
            val facade = facades.getValue(file)
            val cache =
                facade.sessionProvider
                    .getResolvableSession(facade.getModule(file))
                    .moduleComponents.fileStructureCache
            assertNull(cache.getCachedFileStructure(file), "The first diagnostic request must start without a cached structure")
        }

        fun collectQueries(useTarget: Boolean): List<List<CjPsiDiagnostic>> =
            queries.mapIndexed { index, query ->
                val file = query.reference.containingCjFile
                val requested = if (useTarget) targetReferences[index] else query.reference
                // 两棵树使用同一个 origin facade，不通过 target 的模块单独创建分析上下文。
                collectWithoutFailures { requested.getDiagnostics(facades.getValue(file), FILTER) }
            }

        fun collectFiles(useTarget: Boolean): Map<CjFile, List<CjPsiDiagnostic>> =
            expectedByFile.keys.associateWith { file ->
                val requested = if (useTarget) sources.getValue(file).targetFile else file
                collectWithoutFailures { requested.collectDiagnosticsForFile(facades.getValue(file), FILTER) }
            }

        val firstQueries = collectQueries(targetFirst)
        val repeatedQueries = collectQueries(targetFirst)
        val otherTreeQueries = collectQueries(!targetFirst)
        val wholeFiles = collectFiles(targetFirst)
        val afterFileQueries = collectQueries(targetFirst)
        val afterFileOtherTreeQueries = collectQueries(!targetFirst)
        val otherTreeWholeFiles = collectFiles(!targetFirst)
        val repeatedWholeFiles = collectFiles(targetFirst)
        val checks = mutableListOf<Executable>()
        for ((file, expected) in expectedByFile) {
            checks +=
                Executable {
                    assertEquals(
                        multiset(expected.map { it.key }),
                        multiset(wholeFiles.getValue(file).map { it.key() }),
                        "Complete file diagnostics: ${file.name}",
                    )
                }
            checks +=
                Executable {
                    assertSameDiagnostics(wholeFiles.getValue(file), repeatedWholeFiles.getValue(file))
                    assertSameDiagnostics(wholeFiles.getValue(file), otherTreeWholeFiles.getValue(file))
                    val facade = facades.getValue(file)
                    assertSame(cfirFiles.getValue(file), file.getOrBuildCfirFile(facade))
                    assertSame(cfirFiles.getValue(file), sources.getValue(file).targetFile.getOrBuildCfirFile(facade))
                    assertIndependentContainerStructures(file, sources.getValue(file), facade)
                }
        }
        queries.forEachIndexed { index, query ->
            val file = query.reference.containingCjFile
            val expected = expectedByFile.getValue(file).filter { it.reference === query.reference }.map { it.key }
            val wholeFileForReference = wholeFiles.getValue(file).filter { it.psiElement === query.reference }
            val results =
                listOf(
                    firstQueries[index],
                    repeatedQueries[index],
                    otherTreeQueries[index],
                    afterFileQueries[index],
                    afterFileOtherTreeQueries[index],
                )
            results.forEach { diagnostics ->
                checks +=
                    Executable {
                        assertEquals(multiset(expected), multiset(diagnostics.map { it.key() }), "Direct reference diagnostics")
                    }
                checks +=
                    Executable {
                        assertSameDiagnostics(wholeFileForReference, diagnostics)
                        diagnostics.forEach { diagnostic ->
                            assertSame(query.reference, diagnostic.psiElement)
                            assertSame(file, diagnostic.psiFile)
                            assertSame(query.reference, (diagnostic.element as CjPsiSourceElement).psi)
                            assertTrue(diagnostic.textRanges.all { query.reference.textRange.contains(it) })
                        }
                    }
            }
            checks += Executable { assertSameDiagnostics(firstQueries[index], repeatedQueries[index]) }
            checks += Executable { assertSameDiagnostics(firstQueries[index], otherTreeQueries[index]) }
            checks += Executable { assertSameDiagnostics(firstQueries[index], afterFileQueries[index]) }
            checks += Executable { assertSameDiagnostics(firstQueries[index], afterFileOtherTreeQueries[index]) }
        }
        assertAll("Direct and whole-file container diagnostics", checks)
    }

    /**
     * 类与扩展采用同一真实声明树核验：容器、字段和函数各有独立结构，且成员仍属于其真实 CFIR owner。
     * 精确结构数与完整诊断多重集共同防止根、容器、成员重复遍历；不按 isPhysical 跳过声明。
     */
    private fun assertIndependentContainerStructures(
        file: CjFile,
        sources: TargetSourceTestSupport,
        facade: LLResolutionFacade,
    ) {
        val containers = file.declarations.filterIsInstance<CjTypeStatement>()
        if (containers.isEmpty()) return
        val cfirFile = file.getOrBuildCfirFile(facade)
        val cache =
            facade.sessionProvider
                .getResolvableSession(facade.getModule(file))
                .moduleComponents.fileStructureCache
        val structure = cache.getFileStructure(file)
        assertSame(structure, cache.getFileStructure(sources.targetFile))
        val declarations = file.declarations + containers.flatMap { requireNotNull(it.body).declarations }
        val expectedStructures =
            declarations.map { declaration ->
                assertSame(file, declaration.containingFile)
                assertEquals(file.isPhysical, declaration.isPhysical)
                val cfirDeclaration = requireNotNull(CfirElementFinder.findDeclaration(cfirFile, declaration))
                val target = sources.targetElement(declaration) as CjDeclaration
                sources.assertTargetElement(declaration, cfirDeclaration.psi)
                structure.getStructureElementFor(declaration).also { element ->
                    assertSame(element, structure.getStructureElementFor(target))
                    assertSame(cfirDeclaration, element.declaration)
                    assertSame(cfirDeclaration, element.mappings.get(target))
                }
            } + structure.getStructureElementFor(file)
        val allStructures = structure.getAllStructureElements()
        assertEquals(expectedStructures.size, allStructures.size, "Every source declaration and the file have their own structure")
        expectedStructures.forEach { expected -> assertEquals(1, allStructures.count { it === expected }) }
        containers.forEach { container ->
            val owner = structure.getStructureElementFor(container)
            val members =
                when (val declaration = owner.declaration) {
                    is CfirClassDeclaration -> declaration.declarations
                    is CfirExtend -> declaration.declarations
                    else -> error("Expected an actual class or extend owner")
                }
            requireNotNull(container.body).declarations.forEach { member ->
                val memberStructure = structure.getStructureElementFor(member)
                assertNotSame(owner, memberStructure, "Members must have independent structures in ${container.name}")
                assertTrue(members.any { it === memberStructure.declaration }, "A member must belong to its exact CFIR owner")
            }
        }
    }

    /** 异常隔离不能把失败伪装成空诊断；每一次真实入口调用都独立验收。 */
    private fun collectWithoutFailures(action: () -> Collection<CjPsiDiagnostic>): List<CjPsiDiagnostic> {
        DiagnosticCollectionFailures.clear()
        try {
            return action().toList()
        } finally {
            val failures = DiagnosticCollectionFailures.drain()
            assertTrue(failures.isEmpty(), failures.joinToString("\n") { it.stackTraceToString() })
        }
    }

    /** 同一缓存诊断的源对象必须保持身份，不能仅用文本相等掩盖换树或重新制造 source。 */
    private fun assertSameDiagnostics(
        expected: List<CjPsiDiagnostic>,
        actual: List<CjPsiDiagnostic>,
    ) {
        assertEquals(multiset(expected.map { it.key() }), multiset(actual.map { it.key() }))
        actual.forEach { diagnostic ->
            val previous = expected.single { it.key() == diagnostic.key() }
            assertSame(previous.factory, diagnostic.factory)
            assertSame(previous.element, diagnostic.element)
            assertSame(previous.psiElement, diagnostic.psiElement)
            assertSame(previous, diagnostic)
        }
    }

    private fun CjPsiDiagnostic.key(): DiagnosticKey = DiagnosticKey(factoryName, psiElement, textRanges)

    private fun <T> multiset(values: List<T>): Map<T, Int> = values.groupingBy { it }.eachCount()

    private data class Query(
        val reference: CjElement,
        val containerType: Class<out CjDeclaration>,
        val containerName: String,
    )

    /** 独立期望只描述工厂和范围，不参与实际诊断收集。 */
    private data class ExpectedDiagnostic(
        val reference: PsiElement,
        val factory: CjDiagnosticFactoryN,
        val highlightLength: Int = reference.textLength,
        val range: TextRange = TextRange(reference.textRange.startOffset, reference.textRange.startOffset + highlightLength),
    ) {
        val key: DiagnosticKey
            get() =
                DiagnosticKey(
                    factory.name,
                    reference,
                    listOf(range),
                )
    }

    private data class DiagnosticKey(
        val factoryName: String,
        val psiElement: PsiElement,
        val ranges: List<TextRange>,
    )

    private companion object {
        val FILTER = DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS
    }
}
