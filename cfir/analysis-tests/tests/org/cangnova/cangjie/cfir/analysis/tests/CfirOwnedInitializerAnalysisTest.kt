package org.cangnova.cangjie.cfir.analysis.tests

import com.intellij.openapi.util.Disposer
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.CfirImplementationDetail
import org.cangnova.cangjie.cfir.analysis.tests.runners.AbstractCfirDiagnosticTestBase
import org.cangnova.cangjie.cfir.copy.CfirOwnedAttributeRemapper
import org.cangnova.cangjie.cfir.copy.CfirOwnedGraphCopyContext
import org.cangnova.cangjie.cfir.copy.CfirTypeRefRemapper
import org.cangnova.cangjie.cfir.copy.deepCopyOwnedGraphs
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirControlFlowGraphOwner
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirFieldVariable
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirOwnedGraphAnalysisState
import org.cangnova.cangjie.cfir.declarations.CfirPatternBindingVariable
import org.cangnova.cangjie.cfir.declarations.CfirPatternVariable
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.CfirVariable
import org.cangnova.cangjie.cfir.declarations.initializationDependencies
import org.cangnova.cangjie.cfir.declarations.ownedGraphAnalysisReadiness
import org.cangnova.cangjie.cfir.declarations.ownedGraphAnalysisState
import org.cangnova.cangjie.cfir.declarations.requireOwnedGraphAnalysisReady
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.diagnostics.impl.DiagnosticsCollectorImpl
import org.cangnova.cangjie.cfir.entrypoint.configuration.cjmpMode
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirLiteralExpression
import org.cangnova.cangjie.cfir.expressions.CfirLiteralKind
import org.cangnova.cangjie.cfir.expressions.CfirQualifiedAccessExpression
import org.cangnova.cangjie.cfir.patterns.simpleVariableBindingOrNull
import org.cangnova.cangjie.cfir.references.CfirControlFlowGraphReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.resolve.body.CfirResolvedGraphAnalysisRebuilder
import org.cangnova.cangjie.cfir.resolve.dfa.CfirControlFlowGraphReferenceImpl
import org.cangnova.cangjie.cfir.resolve.dfa.CfirResolvedGraphOwnerContext
import org.cangnova.cangjie.cfir.resolve.dfa.ExternalReadInitialization
import org.cangnova.cangjie.cfir.resolve.dfa.RealVariable
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.ControlFlowGraph
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.DataFlowAnalysisState
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.VariableDeclarationExitNode
import org.cangnova.cangjie.cfir.scopes.CfirScope
import org.cangnova.cangjie.cfir.session.CfirCjmpMode
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.coneType
import org.cangnova.cangjie.cfir.types.isInt64
import org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid
import org.cangnova.cangjie.config.CompilerConfiguration
import org.cangnova.cangjie.config.addCangJieSourceRoot
import org.cangnova.cangjie.config.addClasspathRoot
import org.cangnova.cangjie.config.classpathRoots
import org.cangnova.cangjie.config.diagnosticsCollector
import org.cangnova.cangjie.config.languageVersionSettings
import org.cangnova.cangjie.config.messageCollector
import org.cangnova.cangjie.config.moduleName
import org.cangnova.cangjie.config.useLightTree
import org.cangnova.cangjie.frontend.pipeline.CfirFrontendPipelinePhase
import org.cangnova.cangjie.frontend.pipeline.ConfigurationPipelineArtifact
import org.cangnova.cangjie.resolve.calls.mpp.CjmpInitializationDependencies
import org.cangnova.cangjie.test.CfirParser
import org.cangnova.cangjie.test.builders.TestConfigurationBuilder
import org.cangnova.cangjie.test.config.TestPhase
import org.cangnova.cangjie.test.config.TestPhaseDirectives.RUN_PIPELINE_TILL
import org.cangnova.cangjie.test.config.firHandlersStep
import org.cangnova.cangjie.test.directives.CangjieTestDirectives.WITH_STDLIB
import org.cangnova.cangjie.test.directives.CfirDiagnosticsDirectives.CJMP_MODE
import org.cangnova.cangjie.test.directives.LanguageSettingsDirectives.LANGUAGE_VERSION
import org.cangnova.cangjie.test.directives.model.DirectivesContainer
import org.cangnova.cangjie.test.frontend.CfirAnalysisHandler
import org.cangnova.cangjie.test.frontend.CfirOutputArtifact
import org.cangnova.cangjie.test.model.TestModule
import org.cangnova.cangjie.test.services.TestServices
import org.cangnova.cangjie.test.services.compilerConfigurationProvider
import org.cangnova.cangjie.test.services.globalMetadataInfoHandler
import org.cangnova.cangjie.test.services.sourceFileProvider
import org.junit.jupiter.api.Assertions.assertAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.util.Collections
import java.util.IdentityHashMap

/** PSI：普通 BODY 完成的变量初始化器必须独立取得拥有图分析能力。 */
class CfirOwnedInitializerAnalysisTest : AbstractCfirOwnedInitializerAnalysisTest(CfirParser.Psi)

/** LightTree 复用同一合法源码、宿主装配和全部缺陷揭露断言。 */
class CfirOwnedInitializerAnalysisLightTreeTest : AbstractCfirOwnedInitializerAnalysisTest(CfirParser.LightTree)

/**
 * harness 对位 Kotlin AbstractFirDiagnosticTestBase / FirAnalysisHandler，装配沿用
 * CfirSourceCanonicalGraphTest；不创建测试 session，也不手工推进声明阶段或拼装 CFG。
 * 仓颉语义依据：官方《程序结构》的变量/作用域和《类》的 class 定义，以及官方编译器
 * ParseDecl.cpp 的 ParseVarDecl / ParseTypeAndExpr 与 TypeCheckDecl.cpp 的
 * SynchronizeTypeAndInitializer；原始 initializers.cj 已用官方 SDK 1.1.3 静态库编译，无诊断。
 */
abstract class AbstractCfirOwnedInitializerAnalysisTest(
    parser: CfirParser,
) : AbstractCfirDiagnosticTestBase(parser) {
    private lateinit var initializerCase: OwnedInitializerCase

    override fun configure(builder: TestConfigurationBuilder) {
        super.configure(builder)
        builder.defaultDirectives {
            LANGUAGE_VERSION with "1.1.3"
            CJMP_MODE with CfirCjmpMode.NONE
            RUN_PIPELINE_TILL with TestPhase.FRONTEND
            +WITH_STDLIB
        }
        builder.firHandlersStep {
            useHandlers({ services: TestServices -> OwnedInitializerAnalysisHandler(services, parser, initializerCase) })
        }
    }

    @Test
    fun topLevelFieldInitializer() = runCase(OwnedInitializerCase.TOP_LEVEL_FIELD)

    @Test
    fun classFieldInitializer() = runCase(OwnedInitializerCase.CLASS_FIELD)

    @Test
    fun localInitializerBorrowsParameter() = runCase(OwnedInitializerCase.LOCAL_PARAMETER)

    @Test
    fun localInitializerBorrowsExternalField() = runCase(OwnedInitializerCase.LOCAL_FIELD)

    private fun runCase(case: OwnedInitializerCase) {
        initializerCase = case
        runTest("cfir/analysis-tests/testData/ownedGraphAnalysis/initializers.cj")
    }
}

private enum class OwnedInitializerCase {
    TOP_LEVEL_FIELD,
    CLASS_FIELD,
    LOCAL_PARAMETER,
    LOCAL_FIELD,
}

/**
 * 保留正常诊断 handler；随后用同一源码与公开 frontend 工厂产生可继续消费的真实完成产品。
 * 这是既有 SOURCE harness 的装配：测试 resolver 的阶段锁不被绕过或改写。
 */
@OptIn(CompilerConfiguration.Internals::class)
private class OwnedInitializerAnalysisHandler(
    testServices: TestServices,
    private val parser: CfirParser,
    private val initializerCase: OwnedInitializerCase,
) : CfirAnalysisHandler(testServices) {
    override val directiveContainers: List<DirectivesContainer> = emptyList()
    private var checkedModules = 0

    override fun processModule(
        module: TestModule,
        info: CfirOutputArtifact,
    ) {
        assertEquals(0, checkedModules)
        val part = info.partsForDependsOnModules.single { it.module === module }
        val input = part.firFilesByTestFile.keys.single { !it.isAdditional }
        assertTrue(testServices.globalMetadataInfoHandler.getExistingMetaInfosForFile(input).isEmpty())
        assertEquals(
            Files.readString(input.originalFile.toPath(), Charsets.UTF_8),
            testServices.sourceFileProvider.getContentOfSourceFile(input),
        )
        val disposable = Disposer.newDisposable("owned-initializer-analysis")
        try {
            val moduleConfiguration = testServices.compilerConfigurationProvider.getCompilerConfiguration(module)
            val diagnostics = DiagnosticsCollectorImpl()
            val messages = CjoSourceConsumptionMessages()
            val configuration =
                CompilerConfiguration().apply {
                    moduleName = module.name
                    languageVersionSettings = moduleConfiguration.languageVersionSettings
                    useLightTree = parser == CfirParser.LightTree
                    cjmpMode = module.directives[CJMP_MODE].single()
                    diagnosticsCollector = diagnostics
                    messageCollector = messages
                    moduleConfiguration.classpathRoots.forEach { addClasspathRoot(it.path) }
                    addCangJieSourceRoot(
                        input.originalFile
                            .toPath()
                            .toAbsolutePath()
                            .normalize()
                            .toString(),
                    )
                }
            val produced = CfirFrontendPipelinePhase.executePhase(ConfigurationPipelineArtifact(configuration, disposable))
            assertTrue(messages.entries.none { it.first.isWarning || it.first.isError }, messages.entries.toString())
            val artifact = checkNotNull(produced) { "正式 frontend 必须完成：${messages.entries}" }
            assertTrue(
                diagnostics.diagnostics.isEmpty(),
                diagnostics.diagnostics.joinToString("\n") { "${it.factoryName}: ${it.renderMessage()}" },
            )
            val output = artifact.frontendOutput.outputs.single()
            assertNotSame(part.session, output.session)
            val file = output.fir.single()
            assertSame(output.session, file.moduleData.session)
            assertInitializerCopy(file, part.session)
            checkedModules++
        } finally {
            Disposer.dispose(disposable)
        }
    }

    override fun processAfterAllModules(someAssertionWasFailed: Boolean) {
        if (!someAssertionWasFailed) assertEquals(1, checkedModules)
    }

    private fun assertInitializerCopy(
        file: CfirFile,
        otherRealSession: CfirSession,
    ) {
        val field = file.declarations.filterIsInstance<CfirVariable>().single { initializerName(it) == "topLevelField" }
        val owner = file.declarations.filterIsInstance<CfirClass>().single { it.name.asString() == "InitializerOwner" }
        val function = file.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "localInitializers" }
        val localName = if (initializerCase == OwnedInitializerCase.LOCAL_PARAMETER) "fromParameter" else "fromField"
        val original: CfirVariable =
            when (initializerCase) {
                OwnedInitializerCase.TOP_LEVEL_FIELD -> {
                    field
                }

                OwnedInitializerCase.CLASS_FIELD -> {
                    owner.declarations.filterIsInstance<CfirVariable>().single { initializerName(it) == "classField" }
                }

                OwnedInitializerCase.LOCAL_PARAMETER, OwnedInitializerCase.LOCAL_FIELD -> {
                    initializerElements(checkNotNull(function.body))
                        .filterIsInstance<CfirVariable>()
                        .filterNot { it is CfirPatternBindingVariable }
                        .single { initializerName(it) == localName }
                }
            }
        val local = initializerCase == OwnedInitializerCase.LOCAL_PARAMETER || initializerCase == OwnedInitializerCase.LOCAL_FIELD
        assertEquals(local, original.isLocal)
        assertInstanceOf(CfirControlFlowGraphOwner::class.java, original)
        val ownsGraph = !local
        val originalGraphOwner = if (ownsGraph) original else function
        if (local) assertNull((original as CfirControlFlowGraphOwner).controlFlowGraphReference)
        assertEquals(CfirResolvePhase.BODY_RESOLVE, original.resolvePhase)
        assertEquals(CfirResolvePhase.BODY_RESOLVE, function.resolvePhase)
        val originalInitializer = checkNotNull(original.initializer)
        assertTrue(original.returnTypeRef.coneType.isInt64)
        assertTrue(checkNotNull(originalInitializer.coneTypeOrNull).isInt64)
        assertNotNull(original.source)
        assertNotNull(originalInitializer.source)
        if (local) {
            val access = assertInstanceOf(CfirQualifiedAccessExpression::class.java, originalInitializer)
            val reference = assertInstanceOf(CfirResolvedNamedReference::class.java, access.calleeReference)
            val borrowed =
                if (initializerCase ==
                    OwnedInitializerCase.LOCAL_PARAMETER
                ) {
                    function.valueParameters.single().symbol
                } else {
                    if (field is CfirPatternVariable) checkNotNull(field.pattern.simpleVariableBindingOrNull()).symbol else field.symbol
                }
            assertSame(borrowed, reference.resolvedSymbol, "局部初始化器必须引用真实参数或外部字段")
        } else {
            val literal = assertInstanceOf(CfirLiteralExpression::class.java, originalInitializer)
            assertEquals(CfirLiteralKind.INT, literal.kind)
            assertEquals(if (initializerCase == OwnedInitializerCase.TOP_LEVEL_FIELD) "41" else "7", literal.value)
        }

        val oldGraphs = initializerGraphs(file)
        val oldGraph = oldGraphs.single { graph -> graph.nodes.any { it.fir === originalInitializer } }
        assertSame(originalGraphOwner, oldGraph.declaration)
        assertInitializerBinding(original, originalInitializer, oldGraph)
        // 普通 BODY 是复制输入；完整 DFA 能力由新拥有图的 rebuild 独立验收。
        val unchanged = InitializerAnalysisSnapshot(file, oldGraphs)
        val ownerContext = CfirResolvedGraphOwnerContext(listOf(file))
        assertSame(file, ownerContext.files.single())
        assertSame(file.moduleData.session, ownerContext.session)
        val copy = deepCopyOwnedGraphs(listOf(original), initializerTypes, initializerAttributes)
        val fresh = copy.getCopied(original)
        val freshInitializer = checkNotNull(fresh.initializer)
        assertSame(fresh, copy.roots.single())
        assertNotSame(original, fresh)
        assertNotSame(original.symbol, fresh.symbol)
        assertSame(fresh, fresh.symbol.cfir)
        assertSame(fresh.symbol, copy.getCopiedSymbol(original.symbol))
        assertNotSame(originalInitializer, freshInitializer)
        assertSame(freshInitializer, copy.getCopied(originalInitializer))
        assertSame(original.source, fresh.source)
        assertSame(originalInitializer.source, freshInitializer.source)
        assertEquals(original.resolvePhase, fresh.resolvePhase)
        assertSame(original.returnTypeRef.coneType, fresh.returnTypeRef.coneType)
        assertSame(originalInitializer.coneTypeOrNull, freshInitializer.coneTypeOrNull)
        assertSame(original.moduleData, fresh.moduleData)
        if (initializerCase == OwnedInitializerCase.CLASS_FIELD) {
            val oldDependencies =
                assertInstanceOf(CjmpInitializationDependencies.Collected::class.java, original.initializationDependencies)
            val newDependencies = assertInstanceOf(CjmpInitializationDependencies.Collected::class.java, fresh.initializationDependencies)
            assertTrue(oldDependencies.declarations.isEmpty(), "独立字面量初始化器已收集的空依赖不能退回 NotCollected")
            assertNotSame(oldDependencies, newDependencies)
            assertTrue(newDependencies.declarations.isEmpty())
        }
        assertEquals(listOf(fresh), copy.analysisOwners)
        assertEquals(if (ownsGraph) listOf(fresh) else emptyList(), copy.resolvedOwnersRequiringAnalysisRebuild)
        copy.forEachCopied { before, after ->
            assertSame(before.source, after.source)
            if (before is CfirExpression && after is CfirExpression) {
                assertNotSame(before, after)
                assertSame(before.coneTypeOrNull, after.coneTypeOrNull)
            }
            if (before is CfirDeclaration && after is CfirDeclaration) {
                assertEquals(before.resolvePhase, after.resolvePhase)
                assertNotSame(before.symbol, after.symbol)
                assertSame(after, after.symbol.cfir)
            }
            if (before is CfirResolvedNamedReference && after is CfirResolvedNamedReference) {
                assertSame(before.resolvedSymbol, after.resolvedSymbol, "独立变量复制域外的参数/字段符号只能借用")
                assertSame(before.resolvedSymbol, copy.getCopiedSymbol(before.resolvedSymbol))
            }
        }
        unchanged.assertUnchanged()

        // 保留直接揭露 S2 的断言：BODY/type 已完成不能让 non-CFG-owner 初始化器空通过。
        assertAll(
            "普通变量初始化器的分析义务与两个消费门",
            { assertThrows(IllegalStateException::class.java) { copy.requireAnalysisReady() } },
            { assertThrows(IllegalStateException::class.java) { fresh.requireOwnedGraphAnalysisReady() } },
            { assertEquals(listOf(fresh), copy.resolvedDeclarationsRequiringAnalysisRebuild) },
            { assertEquals(CfirOwnedGraphAnalysisState.PENDING, fresh.ownedGraphAnalysisState) },
            { assertNull(fresh.ownedGraphAnalysisReadiness) },
        )

        val copiedInput = InitializerAnalysisSnapshot(fresh, emptyList(), captureReadiness = false)
        val completed = CfirResolvedGraphAnalysisRebuilder.rebuild(copy, ownerContext)
        assertSame(fresh, completed.roots.single())
        assertEquals(if (ownsGraph) listOf(fresh) else emptyList(), completed.requiredOwners)
        assertEquals(CfirOwnedGraphAnalysisState.COMPLETE, fresh.ownedGraphAnalysisState)
        assertSame(completed, fresh.ownedGraphAnalysisReadiness)
        copy.requireAnalysisReady()
        fresh.requireOwnedGraphAnalysisReady()
        completed.requireReady(fresh, ownerContext.session)
        completed.requireReady(freshInitializer, ownerContext.session)
        assertThrows(IllegalStateException::class.java) { completed.requireReady(original, ownerContext.session) }
        assertThrows(IllegalStateException::class.java) { completed.requireReady(fresh, otherRealSession) }
        val newReference = assertInstanceOf(CfirControlFlowGraphReferenceImpl::class.java, completed.graphOf(fresh))
        assertSame(newReference, completed.graphOf(fresh), "同一个完成位置必须保持图引用身份")
        val newGraph = newReference.controlFlowGraph
        assertNotSame(oldGraph, newGraph)
        assertSame(if (ownsGraph) fresh else originalGraphOwner, newGraph.declaration)
        val initializerReference = assertInstanceOf(CfirControlFlowGraphReferenceImpl::class.java, completed.graphOf(freshInitializer))
        assertSame(newGraph, initializerReference.controlFlowGraph)
        assertSemanticReadiness(newGraph)
        assertInitializerBinding(fresh, freshInitializer, newGraph)
        if (local) assertNull((fresh as CfirControlFlowGraphOwner).controlFlowGraphReference)
        assertTrue(newGraph.nodes.any { it.fir === freshInitializer })
        assertTrue(newGraph.nodes.none { it.fir === original || it.fir === originalInitializer })
        val oldNodes = initializerIdentitySet<Any>().apply { addAll(oldGraph.nodes) }
        val oldFlows = initializerIdentitySet<Any>().apply { addAll(oldGraph.nodes.filter { it.flowInitialized }.map { it.flow }) }
        newGraph.nodes.forEach { node ->
            assertSame(newGraph, node.owner)
            assertFalse(node in oldNodes, "新图节点不能沿用旧图节点")
            assertFalse(node.flow in oldFlows, "新图 DFA flow 不能沿用旧图 flow")
        }
        copiedInput.assertUnchanged()
        unchanged.assertUnchanged()
    }
}

/** 同 session 的解析事实保持对象身份；此 fixture 没有需要迁移的域内 scope。 */
private val initializerTypes =
    object : CfirTypeRefRemapper {
        override fun remapType(
            type: ConeCangJieType,
            context: CfirOwnedGraphCopyContext,
        ): ConeCangJieType = type

        override fun remapScope(
            scope: CfirScope,
            context: CfirOwnedGraphCopyContext,
        ): CfirScope = scope
    }

/** 仿照现有 rebuilder 测试：未知扩展属性立即拒绝，不能在测试里浅复制生产缺口。 */
private val initializerAttributes =
    object : CfirOwnedAttributeRemapper {
        override fun collectOwnedChildren(
            key: String,
            value: Any,
            visit: (CfirElement) -> Unit,
        ) {
            error("Initializer fixture has no extension attribute: $key")
        }

        override fun copyAttribute(
            key: String,
            value: Any,
            context: CfirOwnedGraphCopyContext,
        ): Any = error("Initializer fixture has no extension attribute: $key")
    }

private fun assertSemanticReadiness(graph: ControlFlowGraph) {
    assertTrue(graph.nodes.isNotEmpty())
    assertFalse(graph.hasPendingSemanticTransfers)
    graph.nodes.forEach { node ->
        assertTrue(node.flowInitialized)
        assertTrue(node.hasCompletedRequiredAlternateFlows())
        assertEquals(DataFlowAnalysisState.SEMANTICS_READY, node.dataFlowAnalysisState)
    }
}

/** normal/replay 均在实际 owner 图的声明出口初始化真实 binding，不能只生成 RHS 节点。 */
private fun assertInitializerBinding(
    variable: CfirVariable,
    initializer: CfirExpression,
    graph: ControlFlowGraph,
) {
    val binding = if (variable is CfirPatternVariable) checkNotNull(variable.pattern.simpleVariableBindingOrNull()) else variable
    val exit = graph.nodes.filterIsInstance<VariableDeclarationExitNode>().single { it.fir === binding }
    assertSame(graph, exit.owner)
    if (!variable.isLocal) assertEquals(ControlFlowGraph.Kind.VariableInitializer, graph.kind)
    // knownVariables 是值类型事实投影；真实 storage 必须按声明原型只读查询。
    val prototype = RealVariable(binding.symbol, false, null, null, binding.returnTypeRef.coneType)
    val storage = checkNotNull(exit.flow.getVariableIfKnown(prototype))
    val initialized = checkNotNull(exit.flow.getValueBinding(storage))
    val value = checkNotNull(exit.flow.getExpressionCompletionOrNull(initializer))
    assertSame(storage, initialized.variable)
    assertSame(value.value, initialized.value, "RHS 的一次完成值必须初始化该真实存储")
    assertEquals(binding.returnTypeRef.coneType, storage.originalType)
    assertEquals(value.type, initialized.type)
    val globalProof = ExternalReadInitialization.GlobalInitializer.from(binding)
    if (variable.isLocal || binding.symbol.callableId.classId != null) {
        assertNull(globalProof, "局部/实例字段不能取得全局初始化证明")
    } else {
        assertNotNull(globalProof)
        checkNotNull(globalProof).requireCurrent()
    }
    exit.previousNodes.filter { it.owner === graph }.forEach { previous ->
        assertNull(previous.flow.getValueBinding(storage), "声明出口之前不能伪造初始化完成 binding")
    }
}

/** 拍下原拥有子图与所有实际 CFG 的节点/边/flow；重建不得改写旧产品。 */
private class InitializerAnalysisSnapshot(
    private val root: CfirElement,
    graphs: List<ControlFlowGraph>,
    captureReadiness: Boolean = true,
) {
    private val elements = initializerElements(root)
    private val checks =
        buildList<() -> Unit> {
            elements.forEach { element ->
                val source = element.source
                val children = initializerChildren(element)
                add {
                    assertSame(source, element.source)
                    assertInitializerIdentities(children, initializerChildren(element))
                }
                if (element is CfirExpression) {
                    val type = element.coneTypeOrNull
                    add { assertSame(type, element.coneTypeOrNull) }
                }
                if (element is CfirResolvedTypeRef) {
                    val type = element.coneType
                    add { assertSame(type, element.coneType) }
                }
                if (element is CfirDeclaration) {
                    val phase = element.resolvePhase
                    val symbol = element.symbol
                    val state = element.ownedGraphAnalysisState
                    val readiness = element.ownedGraphAnalysisReadiness
                    add {
                        assertEquals(phase, element.resolvePhase)
                        assertSame(symbol, element.symbol)
                        if (captureReadiness) {
                            assertEquals(state, element.ownedGraphAnalysisState)
                            assertSame(readiness, element.ownedGraphAnalysisReadiness)
                        }
                    }
                }
                if (element is CfirCallableDeclaration) {
                    val type = element.returnTypeRef
                    val status = element.status
                    add {
                        assertSame(type, element.returnTypeRef)
                        assertSame(status, element.status)
                    }
                }
                if (element is CfirVariable) {
                    val initializer = element.initializer
                    add { assertSame(initializer, element.initializer) }
                }
                if (captureReadiness && element is CfirControlFlowGraphOwner) {
                    val reference = element.controlFlowGraphReference
                    add { assertSame(reference, element.controlFlowGraphReference) }
                }
                if (element is CfirResolvedNamedReference) {
                    val symbol = element.resolvedSymbol
                    add { assertSame(symbol, element.resolvedSymbol) }
                }
            }
            graphs.forEach { graph ->
                val nodes = graph.nodes.toList()
                val subGraphs = graph.subGraphs.toList()
                val pending = graph.hasPendingSemanticTransfers
                add {
                    assertInitializerIdentities(nodes, graph.nodes)
                    assertInitializerIdentities(subGraphs, graph.subGraphs)
                    assertEquals(pending, graph.hasPendingSemanticTransfers)
                }
                nodes.forEach { node ->
                    val fir = node.fir
                    val flowInitialized = node.flowInitialized
                    val flow = if (flowInitialized) node.flow else null
                    val state = node.dataFlowAnalysisState
                    val alternateFlowsComplete = node.hasCompletedRequiredAlternateFlows()
                    val requiredPaths = node.requiredAlternateFlowPaths.toSet()
                    val alternatePaths = node.alternateFlowPaths.toSet()
                    val alternateFlows = alternatePaths.associateWith(node::getAlternateFlow)
                    val previous = node.previousNodes.toList()
                    val following = node.followingNodes.toList()
                    val incoming = previous.map { node.edgeFrom(it) }
                    val dead = node.isDead
                    add {
                        assertSame(graph, node.owner)
                        assertSame(fir, node.fir)
                        assertEquals(flowInitialized, node.flowInitialized)
                        if (flowInitialized) assertSame(flow, node.flow)
                        assertEquals(state, node.dataFlowAnalysisState)
                        assertEquals(alternateFlowsComplete, node.hasCompletedRequiredAlternateFlows())
                        assertEquals(requiredPaths, node.requiredAlternateFlowPaths)
                        assertEquals(alternatePaths, node.alternateFlowPaths)
                        alternateFlows.forEach { (path, flow) -> assertSame(flow, node.getAlternateFlow(path)) }
                        assertInitializerIdentities(previous, node.previousNodes)
                        assertInitializerIdentities(following, node.followingNodes)
                        assertEquals(incoming, node.previousNodes.map { node.edgeFrom(it) })
                        assertEquals(dead, node.isDead)
                    }
                }
            }
        }

    fun assertUnchanged() {
        assertInitializerIdentities(elements, initializerElements(root))
        checks.forEach { it() }
    }
}

@OptIn(CfirImplementationDetail::class)
private fun initializerChildren(element: CfirElement): List<CfirElement> =
    buildList {
        element.acceptSourceChildren(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element !is CfirControlFlowGraphReference) add(element)
                }
            },
        )
    }

private fun initializerElements(root: CfirElement): List<CfirElement> {
    val seen = initializerIdentitySet<CfirElement>()
    val result = mutableListOf<CfirElement>()

    fun visit(element: CfirElement) {
        if (!seen.add(element)) return
        result += element
        initializerChildren(element).forEach(::visit)
    }
    visit(root)
    return result
}

private fun initializerGraphs(file: CfirFile): List<ControlFlowGraph> {
    val seen = initializerIdentitySet<ControlFlowGraph>()
    val result = mutableListOf<ControlFlowGraph>()

    fun visit(graph: ControlFlowGraph) {
        if (!seen.add(graph)) return
        result += graph
        graph.subGraphs.forEach(::visit)
    }
    initializerElements(file).filterIsInstance<CfirControlFlowGraphOwner>().forEach { owner ->
        (owner.controlFlowGraphReference as? CfirControlFlowGraphReferenceImpl)?.controlFlowGraph?.let(::visit)
    }
    return result
}

private fun assertInitializerIdentities(
    expected: List<*>,
    actual: List<*>,
) {
    assertEquals(expected.size, actual.size)
    expected.zip(actual).forEach { (before, after) -> assertSame(before, after) }
}

private fun <T : Any> initializerIdentitySet(): MutableSet<T> = Collections.newSetFromMap(IdentityHashMap<T, Boolean>())

/** 普通 let 的真实名称由模式内 binding 承载，容器 symbol 仅标识语法拥有域。 */
private fun initializerName(variable: CfirVariable): String =
    if (variable is CfirPatternVariable) {
        checkNotNull(variable.pattern.simpleVariableBindingOrNull()).symbol.name.asString()
    } else {
        variable.symbol.name.asString()
    }
