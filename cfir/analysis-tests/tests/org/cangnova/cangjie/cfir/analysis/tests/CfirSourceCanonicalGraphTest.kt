package org.cangnova.cangjie.cfir.analysis.tests

import com.intellij.openapi.util.Disposer
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.analysis.tests.runners.AbstractCfirDiagnosticTestBase
import org.cangnova.cangjie.cfir.containingClassLookupTag
import org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirEnum
import org.cangnova.cangjie.cfir.declarations.CfirEnumConstructor
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirProperty
import org.cangnova.cangjie.cfir.declarations.CfirPropertyAccessor
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.CfirVariable
import org.cangnova.cangjie.cfir.declarations.interopInfo
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.diagnostics.impl.DiagnosticsCollectorImpl
import org.cangnova.cangjie.cfir.entrypoint.configuration.cjmpMode
import org.cangnova.cangjie.cfir.expressions.CfirAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.CfirAssignment
import org.cangnova.cangjie.cfir.expressions.CfirBreakExpression
import org.cangnova.cangjie.cfir.expressions.CfirErrorExpression
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirForInExpression
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCall
import org.cangnova.cangjie.cfir.expressions.CfirIncrementDecrementExpression
import org.cangnova.cangjie.cfir.expressions.CfirJump
import org.cangnova.cangjie.cfir.expressions.CfirLiteralKind
import org.cangnova.cangjie.cfir.expressions.CfirLoopJump
import org.cangnova.cangjie.cfir.expressions.CfirRangeExpression
import org.cangnova.cangjie.cfir.expressions.CfirResolvedArgumentList
import org.cangnova.cangjie.cfir.expressions.CfirReturnExpression
import org.cangnova.cangjie.cfir.expressions.CfirSpawnExpression
import org.cangnova.cangjie.cfir.expressions.CfirSubscriptExpression
import org.cangnova.cangjie.cfir.expressions.CfirTryExpression
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.references.CfirResolvedBuiltinOperatorReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.resolve.dfa.CfirControlFlowGraphReferenceImpl
import org.cangnova.cangjie.cfir.resolve.providers.CfirDeclarationExportAnalysis
import org.cangnova.cangjie.cfir.resolve.providers.CfirExportAnalysis
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.resolve.source.CfirSourceGraphProducer
import org.cangnova.cangjie.cfir.serialization.CjoConstants
import org.cangnova.cangjie.cfir.session.CfirCjmpMode
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.source.CfirSourceCallKind
import org.cangnova.cangjie.cfir.source.CfirSourceExpressionIdentity
import org.cangnova.cangjie.cfir.source.CfirSourceForInKind
import org.cangnova.cangjie.cfir.source.CfirSourceGraph
import org.cangnova.cangjie.cfir.source.CfirSourceOperator
import org.cangnova.cangjie.cfir.source.CfirSourcePattern
import org.cangnova.cangjie.cfir.source.CfirSourcePatternKind
import org.cangnova.cangjie.cfir.source.CfirSourceReferenceTarget
import org.cangnova.cangjie.cfir.source.CfirSourceSlot
import org.cangnova.cangjie.cfir.source.expressionChildren
import org.cangnova.cangjie.cfir.source.patterns
import org.cangnova.cangjie.cfir.types.BuiltinPrimitiveOperators
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.ConeEnumType
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.ConeFunctionType
import org.cangnova.cangjie.cfir.types.ConePointerType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.ConeStructType
import org.cangnova.cangjie.cfir.types.StdlibClassIds
import org.cangnova.cangjie.cfir.types.classId
import org.cangnova.cangjie.cfir.types.coneType
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.types.isBoolean
import org.cangnova.cangjie.cfir.types.isInt64
import org.cangnova.cangjie.cfir.types.type
import org.cangnova.cangjie.cfir.types.typeContext
import org.cangnova.cangjie.cfir.unwrapSubstitutionOverrides
import org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid
import org.cangnova.cangjie.config.CompilerConfiguration
import org.cangnova.cangjie.config.addCangJieSourceRoot
import org.cangnova.cangjie.config.addClasspathRoot
import org.cangnova.cangjie.config.cjoOutputDirectory
import org.cangnova.cangjie.config.classpathRoots
import org.cangnova.cangjie.config.diagnosticsCollector
import org.cangnova.cangjie.config.languageVersionSettings
import org.cangnova.cangjie.config.messageCollector
import org.cangnova.cangjie.config.moduleName
import org.cangnova.cangjie.config.useLightTree
import org.cangnova.cangjie.frontend.pipeline.ConfigurationPipelineArtifact
import org.cangnova.cangjie.frontend.pipeline.cfirFrontendPipeline
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.OperatorNameConventions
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
import org.cangnova.cangjie.type.AbstractTypeChecker
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.Collections
import java.util.HexFormat
import java.util.IdentityHashMap
import org.cangnova.cangjie.cfir.source.CfirSourceExpressionPayload as SourcePayload

/** PSI：真实 normal BODY 后的独立 SOURCE 产品验收。 */
class CfirSourceCanonicalGraphTest : AbstractCfirSourceCanonicalGraphTest(CfirParser.Psi)

/** LightTree 与 PSI 使用同一批官方合法源码和同一组语义断言。 */
class CfirSourceCanonicalGraphLightTreeTest : AbstractCfirSourceCanonicalGraphTest(CfirParser.LightTree)

/**
 * 既有 SOURCE fixture 的语义来自官方 v113 Git 对象 14276740ffec1262b81b6b5236b1d840af270b37：
 * src/Sema/Desugar/AfterTypeCheck/{Package,ForInExpr,IsExpr,AsExpr,TryExpr,Create}.cpp，
 * src/Sema/Desugar/DesugarBeforeTypeCheck.cpp 和 src/Modules/ASTSerialization/ExprWriter.cpp。
 * 具体见 build/source-expression-codec-audit-v113/source-canonical-codec-native-continuation-20261117.md
 * 及原 source-expression-export/FIXTURE.md；原四份输入的 SDK 1.1.3 编译均成功。
 * 后续回归 fixture 的额外语义来源与证据边界见同目录 FIXTURE.md。
 *
 * 框架对应 Kotlin 3c7a5041f238102285764d370665f56f587f9dc4 的
 * compiler/jvm.tests/testFixtures/.../runners/AbstractFirDiagnosticTest.kt 与
 * compiler/tests-common-new/testFixtures/.../frontend/fir/handlers/FirAnalysisHandler.kt。
 * 保留正常诊断 handler；此 handler 只消费同一正常 frontend 的完成文件，不建立孤立 session。
 */
abstract class AbstractCfirSourceCanonicalGraphTest(parser: CfirParser) : AbstractCfirDiagnosticTestBase(parser) {
    private lateinit var fixture: CanonicalFixture

    override fun configure(builder: TestConfigurationBuilder) {
        super.configure(builder)
        builder.defaultDirectives {
            LANGUAGE_VERSION with "1.1.3"
            CJMP_MODE with CfirCjmpMode.NONE
            RUN_PIPELINE_TILL with TestPhase.FRONTEND
            +WITH_STDLIB
        }
        builder.firHandlersStep {
            useHandlers({ services: TestServices -> SourceCanonicalGraphHandler(services, parser, fixture) })
        }
    }

    @Test
    fun declarationsCalls() = runCase(CanonicalFixture.DECLARATIONS_CALLS)

    @Test
    fun controlFlow() = runCase(CanonicalFixture.CONTROL_FLOW)

    @Test
    fun inclusiveForIn() = runCase(CanonicalFixture.INCLUSIVE_FOR_IN)

    @Test
    fun openRangeSlices() = runCase(CanonicalFixture.OPEN_RANGE_SLICES)

    @Test
    fun descendingRangeForIn() = runCase(CanonicalFixture.DESCENDING_RANGE_FOR_IN)

    @Test
    fun stringForInUsesNativeCanonicalShape() = runCase(CanonicalFixture.STRING_FOR_IN)

    @Test
    fun operatorsConversions() = runCase(CanonicalFixture.OPERATORS_CONVERSIONS)

    @Test
    fun compoundAssignments() = runCase(CanonicalFixture.COMPOUND_ASSIGNMENTS)

    @Test
    fun nothingTypeOperations() = runCase(CanonicalFixture.NOTHING_TYPE_OPERATIONS)

    @Test
    fun exceptionsResources() = runCase(CanonicalFixture.EXCEPTIONS_RESOURCES)

    @Test
    fun performUsesNativeCanonicalCall() = runCase(CanonicalFixture.PERFORM)

    @Test
    fun spawnUsesNativeFutureTask() = runCase(CanonicalFixture.SPAWN)

    @Test
    fun spawnUsesNativeSchedulerArgument() = runCase(CanonicalFixture.SCHEDULED_SPAWN)

    private fun runCase(case: CanonicalFixture) {
        fixture = case
        val path = Path.of("cfir/analysis-tests/testData/diagnostics2/common-specific/source-expression-export/${case.fileName}.cj")
        val digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)))
        assertEquals(case.sha256, digest, "输入必须与 FIXTURE.md 中固定的 SHA 一致")
        runTest(path.toString())
    }
}

private enum class CanonicalFixture(val fileName: String, val owner: String, val sha256: String) {
    DECLARATIONS_CALLS("declarationsCalls", "DeclarationsCalls", "bf8f88e2398ba1f562f848ab0814f68cef90c7803b96c3b1bc6394d145ad9002"),
    CONTROL_FLOW("controlFlow", "ControlFlow", "1d83b1b49f11f98adcb5c5a9e025dc1993ae396436633983624b5960c811930d"),
    INCLUSIVE_FOR_IN("inclusiveForIn", "InclusiveForIn", "0489d31ded8679034c2a230afccd30382e0c0ef8958db3bdcc14bef0846bf594"),
    OPEN_RANGE_SLICES("openRangeSlices", "OpenRangeSlices", "49b74ce736c3e363fd59d486e99790613dcb836b6a46378ef7a98cc5f42f0720"),
    DESCENDING_RANGE_FOR_IN(
        "descendingRangeForIn",
        "DescendingRangeForIn",
        "059f62b0391bb48febfba6f19b969ebaf9548a6ba92aeacc59574a00fcf0668d",
    ),
    STRING_FOR_IN("stringForIn", "StringForIn", "c62ce25ee784d582062e28ee46af502026d1282691ef45372d7066cb3bd961ec"),
    OPERATORS_CONVERSIONS("operatorsConversions", "OperatorsConversions", "5b237eb7082ec4d061f9cff7c341dfc8c39ee0af81018db489f0d5be0d2acb98"),
    COMPOUND_ASSIGNMENTS(
        "compoundAssignments",
        "CompoundAssignments",
        "cb945fc90a0eb7ada3bd3d6805fcc426097227ea124c120cb20bd57ba81f259c",
    ),
    NOTHING_TYPE_OPERATIONS(
        "nothingTypeOperations",
        "NothingTypeOperations",
        "a915fa1a4169ebc438b84538c233a84307236dfa7fea75be180e75e36fb6dd8f",
    ),
    EXCEPTIONS_RESOURCES("exceptionsResources", "ExceptionsResources", "4a017a550e5cd25d828c2750872bf2c1053746bd5e064a0252f7de4cc49d4858"),
    PERFORM("perf", "EffectPerform", "241ba8dcf416b3db53d040f83d7829cfbf2ec71ddd34c5a6a292bbc11e280011"),
    SPAWN("spawn", "SpawnGraph", "bcd5a6326624b2e56e5b0998eecd8f9b9d0a9c66938f3445cd5ae18538d38d1a"),
    SCHEDULED_SPAWN("spawnScheduled", "ScheduledSpawnGraph", "5ab593bd2d938703074c81b757432349beae8fcfad3a5d6cd846e78100cc4c0d"),
}

/** normal BODY/canonical 验收后，继续由正式 SAVE_CJO 和新 consumer 完成同一输入的加载闭环。 */
@OptIn(CompilerConfiguration.Internals::class)
private class SourceCanonicalGraphHandler(
    testServices: TestServices,
    private val parser: CfirParser,
    private val fixture: CanonicalFixture,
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
        assertTrue(testServices.globalMetadataInfoHandler.getExistingMetaInfosForFile(input).isEmpty(), "官方正例没有错误或警告")
        assertEquals(
            Files.readString(input.originalFile.toPath(), Charsets.UTF_8),
            testServices.sourceFileProvider.getContentOfSourceFile(input),
        )
        // 与正式SOURCE→CJO验收共用公开frontend工厂；测试phase-checking resolver在handler
        // 结束后禁止新的scope请求，不能伪造currentPhase或放宽它的解析锁/阶段合同。
        val disposable = Disposer.newDisposable("source-canonical-capture")
        val libraryRoot = Files.createTempDirectory("source-canonical-cjo-")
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
                    cjoOutputDirectory = libraryRoot.toString()
                    moduleConfiguration.classpathRoots.forEach { addClasspathRoot(it.path) }
                    addCangJieSourceRoot(
                        input.originalFile
                            .toPath()
                            .toAbsolutePath()
                            .normalize()
                            .toString(),
                    )
                }
            val produced = cfirFrontendPipeline().executePhase(ConfigurationPipelineArtifact(configuration, disposable))
            assertTrue(messages.entries.none { it.first.isWarning || it.first.isError }, messages.entries.toString())
            val artifact = checkNotNull(produced) { "正式 frontend/SAVE_CJO 必须完成：${messages.entries}" }
            assertTrue(
                diagnostics.diagnostics.isEmpty(),
                diagnostics.diagnostics.joinToString("\n") { "${it.factoryName}: ${it.renderMessage()}" },
            )
            val output = artifact.frontendOutput.outputs.single()
            assertNotSame(part.session, output.session)
            val file = output.fir.single()
            val functions = normalElements(file).filterIsInstance<CfirFunction>().filter { it.body != null }
            assertTrue(functions.isNotEmpty())
            functions.forEach { function ->
                assertEquals(CfirResolvePhase.BODY_RESOLVE, function.resolvePhase, "producer 只能消费 normal BODY 完成的声明")
                val cfg = function.controlFlowGraphReference as CfirControlFlowGraphReferenceImpl
                assertSame(function, cfg.controlFlowGraph.declaration)
            }
            val unchanged = NormalSourceSnapshot(file)
            val graph = CfirSourceGraphProducer.produce(listOf(file))
            unchanged.assertUnchanged()
            val export = CfirExportAnalysis.analyze(listOf(file), canonicalSources = listOf(graph))
            assertTrue(export.hasCanonicalSource)
            assertSame(graph, export.canonicalSourceGraphs().single())
            graph.generatedDeclarations.forEach { (declaration, context) ->
                assertTrue(export.isSourceDeclaration(declaration), "SOURCE生成声明必须进入同代来源域")
                assertSame(context.owner, export.ownerOf(declaration))
                assertSame(context.file, export.sourceFileOf(declaration))
                val exportedType = checkNotNull(export.declarationTypeOf(declaration))
                if (declaration is CfirFunction) {
                    val signature = assertInstanceOf(ConeFunctionType::class.java, exportedType)
                    assertEquals(declaration.valueParameters.map { it.returnTypeRef.coneType }, signature.parameterTypes)
                    assertEquals(declaration.returnTypeRef.coneType, signature.returnType)
                    assertEquals(declaration.interopInfo?.resolvedAbi?.isCFunction == true, signature.isCFunc)
                    assertEquals(declaration.hasVariableLenArg, signature.hasVariableLenArg)
                } else {
                    assertEquals((declaration as CfirCallableDeclaration).returnTypeRef.coneType, exportedType)
                }
                if (declaration is CfirVariable) {
                    assertNull(export.nativeOuterOf(declaration), "SOURCE局部变量没有native outerDecl")
                }
            }
            graph.expressions.values.forEach { record -> export.typeElement(record.type, record.context) }
            export.validateSourceUnchanged()
            CanonicalGraphAssertions(file, graph, output.session, export).assertFixture(fixture)
            unchanged.assertUnchanged()
            val packageName = file.packageDirective.packageFqName.asString()
            val sourceOwner: CfirInterface =
                file.declarations
                    .filterIsInstance<CfirInterface>()
                    .single { it.name.asString() == fixture.owner }
            val methodNames = sourceOwner.declarations.filterIsInstance<CfirNamedFunction>().map { it.name.asString() }
            val cjo = libraryRoot.resolve(CjoConstants.packageNameToPath(packageName))
            assertTrue(Files.isRegularFile(cjo), "canonical fixture 必须由正式 writer 产出 CJO")
            val cjoBytes = Files.readAllBytes(cjo)
            // 原 Spawn 输入的接口是包内可见；普通 CJO consumer 必须在同包使用它，不改原 fixture。
            val samePackageConsumer = fixture == CanonicalFixture.SPAWN || fixture == CanonicalFixture.SCHEDULED_SPAWN
            val consumerPackage = if (samePackageConsumer) packageName else "${packageName}_consumer"
            val importDirective = if (samePackageConsumer) "" else "import $packageName.*\n\n"
            CjoSourceGraphConsumptionAssertions.assertConsumed(
                configuration,
                disposable,
                libraryRoot,
                cjo,
                sourceOwner,
                methodNames,
                CjoSourceConsumerCase(
                    "package $consumerPackage\n\n${importDirective}func consumeSourceGraphOwner(value: ${fixture.owner}): ${fixture.owner} { return value }\n",
                    consumerPackage,
                    emptyList(),
                    refinesCommonPackage = false,
                    unitBodyMethodNames =
                        if (fixture == CanonicalFixture.COMPOUND_ASSIGNMENTS) compoundUnitBodyMethodNames else emptySet(),
                ),
            )
            assertArrayEquals(cjoBytes, Files.readAllBytes(cjo), "consumer 不能改写 producer 的 CJO")
            unchanged.assertUnchanged()
            checkedModules++
        } finally {
            Disposer.dispose(disposable)
            libraryRoot.toFile().deleteRecursively()
        }
    }

    override fun processAfterAllModules(someAssertionWasFailed: Boolean) {
        assertEquals(1, checkedModules, "每个官方输入必须实际进入公开 producer 并完成语义断言")
    }
}

/** 只读 SOURCE 拥有闭包；回边单独验身份，不把 ref target 的普通方法正文当成导出选择。 */
private class CanonicalGraphAssertions(
    private val file: CfirFile,
    private val graph: CfirSourceGraph,
    private val session: CfirSession,
    private val export: CfirDeclarationExportAnalysis,
) {
    private val normal = normalElements(file)

    fun assertFixture(fixture: CanonicalFixture) {
        val owner = file.declarations.filterIsInstance<CfirInterface>().single { it.name.asString() == fixture.owner }
        assertTrue(owner.declarations.filterIsInstance<CfirNamedFunction>().all { it.status.isDefault })
        assertTrue(graph.expressions.isNotEmpty())
        graph.expressions.forEach { (identity, record) ->
            assertSame(record, graph.expression(identity), "同一身份只能查询到同一完成记录")
            assertFalse(record.type is ConeErrorType)
            record.payload.expressionChildren().forEach { graph.expression(it) }
            record.mapExpression?.let { graph.expression(it) }
            when (val payload = record.payload) {
                is SourcePayload.Return -> {
                    assertTrue(record.type.isNothing)
                    assertTrue(graph.functionBodies.containsKey(payload.function))
                }
                is SourcePayload.Jump -> {
                    assertTrue(record.type.isNothing)
                    assertTrue(graph.expression(payload.loop).payload.let { it is SourcePayload.Loop || it is SourcePayload.ForIn })
                }
                is SourcePayload.Call -> assertAppliedCall(identity)
                is SourcePayload.Try -> assertEquals(payload.patterns.size, payload.catches.size)
                else -> Unit
            }
        }
        graph.generatedDeclarations.forEach { (declaration, context) ->
            assertTrue(declaration.symbol.isBound)
            assertSame(declaration, declaration.symbol.cfir)
            assertTrue(normal.none { it === declaration }, "合成声明不能冒用 normal 声明身份")
            assertSame(file, context.file)
        }
        when (fixture) {
            CanonicalFixture.DECLARATIONS_CALLS -> declarationsCalls(owner)
            CanonicalFixture.CONTROL_FLOW -> controlFlow(owner)
            CanonicalFixture.INCLUSIVE_FOR_IN -> inclusiveForIn(owner)
            CanonicalFixture.OPEN_RANGE_SLICES -> openRangeSlices(owner)
            CanonicalFixture.DESCENDING_RANGE_FOR_IN -> descendingRangeForIn(owner)
            CanonicalFixture.STRING_FOR_IN -> stringForIn(owner)
            CanonicalFixture.OPERATORS_CONVERSIONS -> operatorsConversions(owner)
            CanonicalFixture.COMPOUND_ASSIGNMENTS -> assertCompound(owner)
            CanonicalFixture.NOTHING_TYPE_OPERATIONS -> nothingTypeOperations(owner)
            CanonicalFixture.EXCEPTIONS_RESOURCES -> exceptionsResources(owner)
            CanonicalFixture.PERFORM -> perform(owner)
            CanonicalFixture.SPAWN -> spawn(owner)
            CanonicalFixture.SCHEDULED_SPAWN -> spawnWithScheduler(owner)
        }
    }

    /** 官方 AssignExpr.cpp 与 AfterTypeCheck.cpp：完成后的运算、访问器和单次求值映射共同验收。 */
    private fun assertCompound(owner: CfirInterface) {
        val methods = owner.declarations.filterIsInstance<CfirNamedFunction>()
        assertEquals(13, methods.size)
        assertFalse(owner.status.isCommon)
        assertFalse(owner.status.isCommonWithDefault)
        assertTrue(methods.all { it.status.isDefault && !it.status.isCommon && !it.status.isCommonWithDefault })
        val intOperations =
            listOf(
                CfirSourceOperator.ADD_ASSIGN to "2",
                CfirSourceOperator.SUBTRACT_ASSIGN to "1",
                CfirSourceOperator.MULTIPLY_ASSIGN to "3",
                CfirSourceOperator.DIVIDE_ASSIGN to "2",
                CfirSourceOperator.REMAINDER_ASSIGN to "5",
            )
        assertCompoundNumeric(method(owner, "numericInt"), ConePrimitiveType.INT64, intOperations, CfirLiteralKind.INT)
        assertCompoundNumeric(
            method(owner, "numericFloat"),
            ConePrimitiveType.FLOAT64,
            intOperations.take(4).map { (operation, text) -> operation to "$text.0" },
            CfirLiteralKind.FLOAT,
        )

        val postfix = method(owner, "integerPostfix")
        val postfixSlots = block(body(postfix)).statements
        val local = variable(postfix, "value")
        assertEquals(4, postfixSlots.size)
        assertSame(local, (postfixSlots.first() as CfirSourceSlot.Declaration).declaration)
        reference(initializer(local), postfix.valueParameters.single())
        val increments = normalElements(postfix).filterIsInstance<CfirIncrementDecrementExpression>()
        assertEquals(2, increments.size)
        increments
            .zip(listOf(CfirSourceOperator.ADD_ASSIGN, CfirSourceOperator.SUBTRACT_ASSIGN))
            .forEachIndexed { index, (increment, operation) ->
                val identity = expressionSlot(postfixSlots[index + 1])
                val assignment = assertCompoundIncrement(increment, identity)
                assertEquals(operation, assignment.operation)
                assertCompoundBuiltin(assignment, operation, ConePrimitiveType.INT64)
                nativeAssign(identity, local, operation, "1")
            }
        reference(returned(body(postfix), postfix).value, local)

        val counter = file.declarations.filterIsInstance<CfirClassDeclaration>().single { it.name.asString() == "Counter" }
        val counterPlus = counter.declarations.filterIsInstance<CfirNamedFunction>().single { it.name == OperatorNameConventions.PLUS }
        val string = checkNotNull(session.symbolProvider.getClassLikeSymbolByClassId(StdlibClassIds.String)).cfir
        check(string is CfirClassDeclaration) { "std.core.String must own its operator declarations" }
        val stringPlus =
            string.declarations.filterIsInstance<CfirNamedFunction>().single {
                it.name == OperatorNameConventions.PLUS &&
                    it.valueParameters.map { parameter -> parameter.returnTypeRef.coneType.classId } == listOf(StdlibClassIds.String)
            }
        for ((name, operator) in listOf("stringVariable" to stringPlus, "counterVariable" to counterPlus)) {
            val function = method(owner, name)
            val value = variable(function, "value")
            val slots = block(body(function)).statements
            assertEquals(3, slots.size)
            assertSame(value, (slots.first() as CfirSourceSlot.Declaration).declaration)
            assertTrue(value.isVar)
            reference(initializer(value), function.valueParameters.first())
            val normalAssignment = normalElements(function).filterIsInstance<CfirAssignment>().single()
            val identity = expressionSlot(slots[1])
            assertSame(graph.expressionOf(normalAssignment), identity)
            val assignment = payload<SourcePayload.Assignment>(identity)
            assertEquals(CfirSourceOperator.ASSIGN, normalAssignment.operation)
            assertFalse(normalAssignment.isCompound)
            assertEquals(CfirSourceOperator.ASSIGN, assignment.operator)
            assertFalse(assignment.isCompound)
            assertEquals(ConePrimitiveType.UNIT, graph.expression(identity).type)
            reference(assignment.left, value)
            val operatorReceiver = assertCompoundOperator(assignment.right, normalAssignment.rValue as CfirFunctionCall, operator)
            reference(operatorReceiver, value)
            assertCompoundBorrow(operatorReceiver, assignment.left)
            reference(argument(payload<SourcePayload.Call>(assignment.right).arguments.single()), function.valueParameters[1])
            reference(returned(body(function), function).value, value)
        }

        val receiver = file.declarations.filterIsInstance<CfirClass>().single { it.name.asString() == "CompoundReceiver" }
        val receiverFunction = receiver.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "receiver" }
        for ((name, fieldName) in listOf("numericFieldReceiver" to "number", "counterFieldReceiver" to "field")) {
            val function = method(owner, name)
            val identity = compoundUnitStatement(function)
            val normalAssignment = normalElements(function).filterIsInstance<CfirAssignment>().single()
            assertSame(graph.expressionOf(normalAssignment), identity)
            val assignment = payload<SourcePayload.Assignment>(identity)
            val field = receiver.declarations.filterIsInstance<CfirVariable>().single { it.symbol.name.asString() == fieldName }
            val left = payload<SourcePayload.Member>(assignment.left)
            assertSame(field, target(assignment.left))
            assertEquals(field.returnTypeRef.coneType, graph.expression(assignment.left).type)
            assertEquals(ConePrimitiveType.UNIT, graph.expression(identity).type)
            assertAppliedCall(left.receiver)
            assertSame(receiverFunction, target(payload<SourcePayload.Call>(left.receiver).base))
            val receiverBase = payload<SourcePayload.Member>(payload<SourcePayload.Call>(left.receiver).base)
            reference(receiverBase.receiver, function.valueParameters.first())
            assertTrue(payload<SourcePayload.Call>(left.receiver).arguments.isEmpty())
            if (fieldName == "number") {
                assertCompoundBuiltin(normalAssignment, CfirSourceOperator.ADD_ASSIGN, ConePrimitiveType.INT64)
                assertEquals(CfirSourceOperator.ADD_ASSIGN, assignment.operator)
                assertTrue(assignment.isCompound)
                reference(assignment.right, function.valueParameters[1])
                assertNull(graph.expression(left.receiver).mapExpression, "内建字段 compound 直接拥有唯一 receiver")
            } else {
                assertEquals(CfirSourceOperator.ASSIGN, normalAssignment.operation)
                assertFalse(normalAssignment.isCompound)
                assertEquals(CfirSourceOperator.ASSIGN, assignment.operator)
                assertFalse(assignment.isCompound)
                val operatorReceiver = assertCompoundOperator(assignment.right, normalAssignment.rValue as CfirFunctionCall, counterPlus)
                assertSame(field, target(operatorReceiver))
                assertCompoundBorrow(operatorReceiver, assignment.left)
                assertNotSame(left.receiver, payload<SourcePayload.Member>(operatorReceiver).receiver, "克隆字段引用保留独立 receiver 子图")
                reference(argument(payload<SourcePayload.Call>(assignment.right).arguments.single()), function.valueParameters[1])
            }
        }

        assertCompoundProperty(method(owner, "propertyAssignment"), receiver, "value", null, isCompound = false)
        assertCompoundProperty(method(owner, "propertyReceiver"), receiver, "value", null)
        assertCompoundProperty(method(owner, "counterPropertyReceiver"), receiver, "counter", counterPlus)
        assertCompoundProperty(method(owner, "propertyPostfix"), receiver, "value", null)
        assertCompoundSubscript(method(owner, "arrayIndex"), "CompoundArray", StdlibClassIds.Array)
        assertCompoundSubscript(method(owner, "subscriptPostfix"), "CompoundSubscript", null)
    }

    private fun assertCompoundNumeric(
        function: CfirNamedFunction,
        type: ConePrimitiveType,
        operations: List<Pair<CfirSourceOperator, String>>,
        kind: CfirLiteralKind,
    ) {
        val slots = block(body(function)).statements
        val value = variable(function, "value")
        assertEquals(operations.size + 2, slots.size)
        assertSame(value, (slots.first() as CfirSourceSlot.Declaration).declaration)
        assertTrue(value.isVar)
        assertEquals(type, value.returnTypeRef.coneType)
        reference(initializer(value), function.valueParameters.single())
        val assignments = normalElements(function).filterIsInstance<CfirAssignment>()
        assertEquals(operations.size, assignments.size)
        assignments.zip(operations).forEachIndexed { index, (normalAssignment, expected) ->
            val (operation, text) = expected
            val identity = expressionSlot(slots[index + 1])
            assertSame(graph.expressionOf(normalAssignment), identity)
            assertCompoundBuiltin(normalAssignment, operation, type)
            val assignment = payload<SourcePayload.Assignment>(identity)
            assertEquals(operation, assignment.operator)
            assertTrue(assignment.isCompound)
            assertEquals(ConePrimitiveType.UNIT, graph.expression(identity).type)
            reference(assignment.left, value)
            val literal = payload<SourcePayload.Literal>(assignment.right)
            assertEquals(kind, literal.kind)
            assertEquals(text, literal.text)
            assertEquals(type, graph.expression(assignment.right).type)
            assertSame(graph.expressionOf((normalAssignment.rValue as CfirFunctionCall).argumentList.arguments.single()), assignment.right)
        }
        reference(returned(body(function), function).value, value)
    }

    /** 语法的 augmentedOperation、正式内建签名与完成后的 compound op 必须一致。 */
    private fun assertCompoundBuiltin(
        assignment: CfirAssignment,
        operation: CfirSourceOperator,
        type: ConePrimitiveType,
    ) {
        val name =
            when (operation) {
                CfirSourceOperator.ADD_ASSIGN -> OperatorNameConventions.PLUS
                CfirSourceOperator.SUBTRACT_ASSIGN -> OperatorNameConventions.MINUS
                CfirSourceOperator.MULTIPLY_ASSIGN -> OperatorNameConventions.TIMES
                CfirSourceOperator.DIVIDE_ASSIGN -> OperatorNameConventions.DIV
                CfirSourceOperator.REMAINDER_ASSIGN -> OperatorNameConventions.REM
                else -> error("fixture 未声明的数值 compound: $operation")
            }
        assertEquals(name, assignment.augmentedOperation)
        assertEquals(operation, assignment.operation)
        assertTrue(assignment.isCompound)
        val call = assertInstanceOf(CfirFunctionCall::class.java, assignment.rValue)
        val signature = checkNotNull(BuiltinPrimitiveOperators.resolve(name, type, listOf(type))).signature
        assertEquals(type, call.coneTypeOrNull)
        assertEquals(type, checkNotNull(call.explicitReceiver ?: call.dispatchReceiver).coneTypeOrNull)
        assertEquals(listOf(type), call.argumentList.arguments.map { it.coneTypeOrNull })
        assertEquals(name, (call.calleeReference as CfirNamedReference).name)
        when (val reference = call.calleeReference) {
            is CfirResolvedBuiltinOperatorReference -> {
                assertEquals(signature, reference.signature)
            }

            is CfirResolvedNamedReference -> {
                val declaration = assertInstanceOf(CfirNamedFunction::class.java, reference.resolvedSymbol.cfir)
                assertTrue(declaration.status.isOperator)
                assertEquals(name, declaration.name)
                assertEquals(listOf(type), declaration.valueParameters.map { it.returnTypeRef.coneType })
                assertEquals(type, declaration.returnTypeRef.coneType)
                assertSame(declaration, declaration.symbol.cfir)
            }

            else -> {
                fail<Unit>("compound 需要真实完成的内建运算绑定: $reference")
            }
        }
    }

    /** 官方 GetRealExpr 沿降糖链发布；postfix 与完成赋值共享最终身份，结果只能是 Unit。 */
    private fun assertCompoundIncrement(
        increment: CfirIncrementDecrementExpression,
        identity: CfirSourceExpressionIdentity,
    ): CfirAssignment {
        assertFalse(increment.isPrefix)
        assertEquals(ConePrimitiveType.UNIT, increment.coneTypeOrNull)
        val assignment = assertInstanceOf(CfirAssignment::class.java, checkNotNull(increment.resolvedAssignment))
        assertSame(graph.expressionOf(increment), identity)
        assertSame(graph.expressionOf(assignment), identity)
        assertEquals(ConePrimitiveType.UNIT, graph.expression(identity).type)
        assertFalse(graph.expression(identity).payload is SourcePayload.Increment)
        return assignment
    }

    private fun assertCompoundOperator(
        identity: CfirSourceExpressionIdentity,
        completed: CfirFunctionCall,
        operator: CfirNamedFunction,
    ): CfirSourceExpressionIdentity {
        assertTrue(operator.status.isOperator)
        assertEquals(OperatorNameConventions.PLUS, operator.name)
        assertCompoundCall(identity, completed, operator)
        val call = payload<SourcePayload.Call>(identity)
        assertFalse(call.hasSideEffect, "二元 operator call 不继承写回 setter 的 SIDE_EFFECT 标志")
        assertEquals(operator.returnTypeRef.coneType, graph.expression(identity).type)
        assertEquals(1, call.arguments.size)
        val receiver = payload<SourcePayload.Member>(call.base).receiver
        assertEquals(graph.expression(identity).type, graph.expression(receiver).type)
        assertEquals(graph.expression(identity).type, graph.expression(argument(call.arguments.single())).type)
        return receiver
    }

    /** 普通赋值直接写入 delta；复合赋值先读取 getter，均使用同一属性的正式 setter 路径。 */
    private fun assertCompoundProperty(
        function: CfirNamedFunction,
        holder: CfirClass,
        propertyName: String,
        operator: CfirNamedFunction?,
        isCompound: Boolean = true,
    ) {
        val identity = compoundUnitStatement(function)
        val increments = normalElements(function).filterIsInstance<CfirIncrementDecrementExpression>()
        val assignment =
            if (function.name.asString() == "propertyPostfix") {
                assertCompoundIncrement(increments.single(), identity)
            } else {
                assertTrue(increments.isEmpty())
                normalElements(function).filterIsInstance<CfirAssignment>().single().also {
                    assertSame(graph.expressionOf(it), identity)
                }
            }
        val property = holder.declarations.filterIsInstance<CfirProperty>().single { it.name.asString() == propertyName }
        val setter = checkNotNull(property.setter)
        val getter = checkNotNull(property.getter)
        assertFalse(setter.isGetter)
        assertTrue(getter.isGetter)
        assertSame(property.symbol, setter.propertySymbol)
        assertSame(property.symbol, getter.propertySymbol)
        assertSame(setter, setter.symbol.cfir)
        assertSame(getter, getter.symbol.cfir)
        val completedSetter = checkNotNull(assignment.resolvedSetterCall)
        assertEquals(isCompound, completedSetter.sourceCallHasSideEffect, "只有 compound 属性写回携带 native SIDE_EFFECT")
        assertCompoundCall(identity, completedSetter, setter)
        val setterCall = payload<SourcePayload.Call>(identity)
        assertEquals(isCompound, setterCall.hasSideEffect)
        assertEquals(ConePrimitiveType.UNIT, graph.expression(identity).type)
        val setterReceiver = payload<SourcePayload.Member>(setterCall.base).receiver
        val value = argument(setterCall.arguments.single())
        assertEquals(property.returnTypeRef.coneType, graph.expression(value).type)
        val receiverFunction = holder.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "receiver" }
        assertAppliedCall(setterReceiver)
        val setterReceiverCall = payload<SourcePayload.Call>(setterReceiver)
        assertSame(receiverFunction, target(setterReceiverCall.base))
        assertTrue(setterReceiverCall.arguments.isEmpty())
        reference(payload<SourcePayload.Member>(setterReceiverCall.base).receiver, function.valueParameters.first())
        if (!isCompound) {
            assertNull(assignment.augmentedOperation)
            assertEquals(CfirSourceOperator.ASSIGN, assignment.operation)
            assertFalse(assignment.isCompound)
            assertTrue(increments.isEmpty())
            reference(value, function.valueParameters[1])
            val calls = owned(identity).filter { graph.expression(it).payload is SourcePayload.Call }
            assertEquals(2, calls.size, "普通属性写入只执行 receiver 和 setter")
            assertEquals(1, calls.count { target(payload<SourcePayload.Call>(it).base) === receiverFunction })
            assertEquals(1, calls.count { target(payload<SourcePayload.Call>(it).base) === setter })
            assertFalse(calls.any { target(payload<SourcePayload.Call>(it).base) === getter }, "普通赋值不得执行 getter")
            return
        }
        val getterIdentity =
            if (operator == null) {
                assertCompoundBuiltin(assignment, CfirSourceOperator.ADD_ASSIGN, ConePrimitiveType.INT64)
                val binary = payload<SourcePayload.Binary>(value)
                assertEquals(CfirSourceOperator.ADD, binary.operator)
                assertEquals(ConePrimitiveType.INT64, graph.expression(binary.left).type)
                assertEquals(ConePrimitiveType.INT64, graph.expression(binary.right).type)
                if (increments.isEmpty()) {
                    reference(binary.right, function.valueParameters[1])
                } else {
                    val literal = payload<SourcePayload.Literal>(binary.right)
                    assertEquals(CfirLiteralKind.INT, literal.kind)
                    assertEquals("1", literal.text)
                }
                binary.left
            } else {
                assertEquals(CfirSourceOperator.ASSIGN, assignment.operation)
                assertFalse(assignment.isCompound)
                val receiver = assertCompoundOperator(value, assignment.rValue as CfirFunctionCall, operator)
                reference(argument(payload<SourcePayload.Call>(value).arguments.single()), function.valueParameters[1])
                assertNull(graph.expression(receiver).mapExpression, "非数值属性的旧左值映射必须迁移到 getter receiver")
                receiver
            }
        val getterCall = payload<SourcePayload.Call>(getterIdentity)
        assertEquals(CfirSourceCallKind.DECLARED, getterCall.kind)
        assertSame(getter, target(getterCall.base))
        assertTrue(getterCall.arguments.isEmpty())
        assertFalse(getterCall.hasSideEffect)
        assertAppliedCall(getterIdentity)
        assertEquals(property.returnTypeRef.coneType, graph.expression(getterIdentity).type)
        val getterReceiver = payload<SourcePayload.Member>(getterCall.base).receiver
        assertCompoundBorrow(getterReceiver, setterReceiver)
        assertAppliedCall(getterReceiver)
        val getterReceiverCall = payload<SourcePayload.Call>(getterReceiver)
        assertSame(receiverFunction, target(getterReceiverCall.base))
        assertTrue(getterReceiverCall.arguments.isEmpty())
        reference(payload<SourcePayload.Member>(getterReceiverCall.base).receiver, function.valueParameters.first())
    }

    /** 官方下标降糖分别映射 receiver/index；相同结构或同一节点均不能代替克隆节点的 mapExpr。 */
    private fun assertCompoundSubscript(
        function: CfirNamedFunction,
        holderName: String,
        builtinClassId: ClassId?,
    ) {
        val identity = compoundUnitStatement(function)
        val increments = normalElements(function).filterIsInstance<CfirIncrementDecrementExpression>()
        val assignment =
            if (function.name.asString() == "subscriptPostfix") {
                assertCompoundIncrement(increments.single(), identity)
            } else {
                assertTrue(increments.isEmpty())
                normalElements(function).filterIsInstance<CfirAssignment>().single().also {
                    assertSame(graph.expressionOf(it), identity)
                }
            }
        val subscript = assertInstanceOf(CfirSubscriptExpression::class.java, assignment.lValue)
        val completedSetter = checkNotNull(subscript.resolvedSetCall)
        val completedGetter = checkNotNull(subscript.resolvedGetCall)
        val holder = file.declarations.filterIsInstance<CfirClass>().single { it.name.asString() == holderName }
        val subscriptOwner =
            if (builtinClassId == null) {
                holder
            } else {
                checkNotNull(session.symbolProvider.getClassLikeSymbolByClassId(builtinClassId)).cfir as CfirClassDeclaration
            }
        val getter =
            subscriptOwner.declarations.filterIsInstance<CfirNamedFunction>().single {
                it.name == OperatorNameConventions.GET &&
                    it.valueParameters.map { parameter -> parameter.returnTypeRef.coneType } == listOf(ConePrimitiveType.INT64)
            }
        val setter =
            subscriptOwner.declarations.filterIsInstance<CfirNamedFunction>().single {
                it.name == OperatorNameConventions.SET && it.valueParameters.size == 2 &&
                    it.valueParameters[0].returnTypeRef.coneType == ConePrimitiveType.INT64
            }
        assertTrue(getter.status.isOperator)
        assertTrue(setter.status.isOperator)
        assertNotSame(getter, setter)
        assertCompoundCall(identity, completedSetter, setter)
        assertTrue(completedSetter.sourceCallHasSideEffect)
        val setterCall = payload<SourcePayload.Call>(identity)
        assertTrue(setterCall.hasSideEffect)
        assertEquals(ConePrimitiveType.UNIT, graph.expression(identity).type)
        val setterReceiver = payload<SourcePayload.Member>(setterCall.base).receiver
        val setterIndex = argument(setterCall.arguments.first())
        val value = argument(setterCall.arguments[1])
        val binary = payload<SourcePayload.Binary>(value)
        assertEquals(CfirSourceOperator.ADD, binary.operator)
        assertEquals(ConePrimitiveType.INT64, graph.expression(value).type)
        assertEquals(ConePrimitiveType.INT64, graph.expression(binary.right).type)
        if (increments.isEmpty()) {
            reference(binary.right, function.valueParameters[1])
        } else {
            val literal = payload<SourcePayload.Literal>(binary.right)
            assertEquals(CfirLiteralKind.INT, literal.kind)
            assertEquals("1", literal.text)
        }
        assertCompoundCall(binary.left, completedGetter, getter)
        assertEquals(ConePrimitiveType.INT64, graph.expression(binary.left).type)
        val getterCall = payload<SourcePayload.Call>(binary.left)
        assertFalse(getterCall.hasSideEffect)
        val getterReceiver = payload<SourcePayload.Member>(getterCall.base).receiver
        val getterIndex = argument(getterCall.arguments.single())
        assertCompoundBorrow(getterReceiver, setterReceiver)
        assertCompoundBorrow(getterIndex, setterIndex)
        val receiverAndIndex =
            listOf(
                "receiver" to listOf(setterReceiver, getterReceiver),
                "index" to listOf(setterIndex, getterIndex),
            )
        for ((name, identities) in receiverAndIndex) {
            val declaration = holder.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == name }
            for (id in identities) {
                assertAppliedCall(id)
                val call = payload<SourcePayload.Call>(id)
                assertSame(declaration, target(call.base))
                assertTrue(call.arguments.isEmpty())
                reference(payload<SourcePayload.Member>(call.base).receiver, function.valueParameters.first())
            }
        }
    }

    /** 官方 Package.cpp 为显式 Unit 正文保留写入语句，并追加 return ()。 */
    private fun compoundUnitStatement(function: CfirNamedFunction): CfirSourceExpressionIdentity {
        val statements = block(body(function)).statements
        assertEquals(2, statements.size, "Unit 写入正文必须由原写入和规范 return () 组成")
        val tail = returned(body(function), function)
        val unit = payload<SourcePayload.Literal>(tail.value)
        assertEquals(CfirLiteralKind.UNIT, unit.kind)
        assertEquals("()", unit.text)
        assertEquals(ConePrimitiveType.UNIT, graph.expression(tail.value).type)
        return expressionSlot(statements.first())
    }

    /** 图中的 callee 和实参位置对应同一次正常解析完成的正式声明及参数绑定。 */
    private fun assertCompoundCall(
        identity: CfirSourceExpressionIdentity,
        completed: CfirFunctionCall,
        declaration: CfirFunction,
    ) {
        val call = payload<SourcePayload.Call>(identity)
        val reference = assertInstanceOf(CfirResolvedNamedReference::class.java, completed.calleeReference)
        assertTrue(reference.resolvedSymbol.isBound)
        val appliedDeclaration = assertInstanceOf(CfirFunction::class.java, reference.resolvedSymbol.cfir)
        assertSame(declaration, appliedDeclaration.unwrapSubstitutionOverrides(), "正常调用保留替换签名及原声明来源")
        assertSame(declaration, target(call.base))
        assertSame(declaration, declaration.symbol.cfir)
        assertEquals(CfirSourceCallKind.DECLARED, call.kind)
        assertEquals(completed.sourceCallHasSideEffect, call.hasSideEffect)
        assertEquals(completed.coneTypeOrNull, graph.expression(identity).type)
        val arguments = assertInstanceOf(CfirResolvedArgumentList::class.java, completed.argumentList)
        assertEquals(appliedDeclaration.valueParameters.size, arguments.mapping.size)
        arguments.mapping.values
            .zip(appliedDeclaration.valueParameters)
            .forEach { (actual, formal) -> assertSame(formal, actual) }
        assertAppliedCall(identity)
    }

    private fun assertCompoundBorrow(
        borrowed: CfirSourceExpressionIdentity,
        evaluated: CfirSourceExpressionIdentity,
    ) {
        assertNotSame(evaluated, borrowed, "native 克隆节点保留独立身份")
        assertSame(evaluated, graph.expression(evaluated).mapExpression, "写入侧 mapExpr 标识唯一求值节点")
        assertSame(evaluated, graph.expression(borrowed).mapExpression, "读取侧克隆借用写入侧同一次求值")
        assertEquals(graph.expression(evaluated).type, graph.expression(borrowed).type)
    }

    /** 官方 SpawnExpr.cpp：白名单上下文降为零参句柄调用，原 task 只进入真实 Future 构造一次。 */
    private fun spawnWithScheduler(owner: CfirInterface) {
        val function = method(owner, "submit")
        val originalSpawn = normalElements(function).filterIsInstance<CfirSpawnExpression>().single()
        val originalArgument = checkNotNull(originalSpawn.threadContextArgument)
        val spawnId = graph.expressionOf(originalSpawn)
        val spawn = payload<SourcePayload.Spawn>(spawnId)
        val schedulerId = checkNotNull(spawn.argument)
        val schedulerCall = payload<SourcePayload.Call>(schedulerId)
        assertEquals(CfirSourceCallKind.DECLARED, schedulerCall.kind)
        assertTrue(schedulerCall.arguments.isEmpty(), "getSchedulerHandle 是零参调用")
        assertAppliedCall(schedulerId)
        val pointerType = assertInstanceOf(ConePointerType::class.java, graph.expression(schedulerId).type)
        assertEquals(ConePrimitiveType.UNIT, pointerType.pointeeType)

        val contextClass = file.declarations.filterIsInstance<CfirClass>().single { it.name.asString() == "MainThreadContext" }
        assertEquals(
            "ohos.base.MainThreadContext",
            contextClass.symbol.classId
                .asSingleFqName()
                .asString(),
        )
        val schedulerDeclaration =
            contextClass.declarations
                .filterIsInstance<CfirNamedFunction>()
                .single { it.name.asString() == "getSchedulerHandle" }
        assertTrue(schedulerDeclaration.valueParameters.isEmpty())
        assertEquals(schedulerDeclaration.returnTypeRef.coneType, pointerType)
        val schedulerMember = payload<SourcePayload.Member>(schedulerCall.base)
        assertEquals("getSchedulerHandle", schedulerMember.reference.name.asString())
        assertSame(
            schedulerDeclaration,
            assertInstanceOf(CfirSourceReferenceTarget.Declaration::class.java, schedulerMember.reference.target).declaration,
            "句柄调用绑定上下文类的真实成员声明",
        )
        assertTrue(schedulerDeclaration.symbol.isBound)
        assertSame(schedulerDeclaration, schedulerDeclaration.symbol.cfir)
        assertSame(graph.expressionOf(originalArgument), schedulerMember.receiver, "Member 保留原 scheduler receiver 身份")
        val receiverCall = payload<SourcePayload.Call>(schedulerMember.receiver)
        assertEquals(CfirSourceCallKind.OBJECT_CREATION, receiverCall.kind)
        assertTrue(receiverCall.arguments.isEmpty())
        assertAppliedCall(schedulerMember.receiver)
        assertSame(contextClass.declarations.filterIsInstance<CfirConstructor>().single(), target(receiverCall.base))

        val futureType = assertInstanceOf(ConeClassLikeType::class.java, graph.expression(spawnId).type)
        assertEquals(StdlibClassIds.Future, futureType.lookupTag.classId)
        assertEquals(ConePrimitiveType.UNIT, futureType.typeArguments.single().type)
        assertEquals(function.returnTypeRef.coneType, futureType)
        val future = assertInstanceOf(CfirVariable::class.java, spawn.future)
        generated(future, function)
        assertEquals(futureType, future.returnTypeRef.coneType)
        val futureInitializerId = initializer(future)
        val futureCall = payload<SourcePayload.Call>(futureInitializerId)
        assertEquals(CfirSourceCallKind.OBJECT_CREATION, futureCall.kind)
        assertAppliedCall(futureInitializerId)
        val futureClass = checkNotNull(session.symbolProvider.getClassLikeSymbolByClassId(StdlibClassIds.Future)).cfir as CfirClass
        val futureConstructor = futureClass.declarations.filterIsInstance<CfirConstructor>().single()
        assertSame(futureConstructor, target(futureCall.base), "Future 调用必须绑定 std.core 的真实构造声明")
        assertTrue(futureConstructor.symbol.isBound)
        assertSame(futureConstructor, futureConstructor.symbol.cfir)
        assertEquals(listOf(ConePrimitiveType.UNIT), payload<SourcePayload.Reference>(futureCall.base).instantiatedTypes)

        val taskArgumentId = futureCall.arguments.single()
        val taskLambdaId = argument(taskArgumentId)
        val lambda = payload<SourcePayload.Lambda>(taskLambdaId)
        val task = assertInstanceOf(CfirAnonymousFunction::class.java, lambda.function.owner)
        assertSame(originalSpawn.task.anonymousFunction, task, "读侧直接消费 RAW/BODY 的真实 task")
        assertSame(function, graph.functionContexts.getValue(task).outerFunction, "task 的词法外层是原 submit 函数")
        assertSame(function, export.nativeOuterOf(task))
        assertTrue(task.valueParameters.isEmpty())
        assertTrue(lambda.function.parameters.isEmpty())
        assertSame(originalSpawn.body, task.body, "task callable 借用原始 body，不替换 normal CFIR")
        val taskBodyId = checkNotNull(lambda.function.body)
        assertSame(graph.expressionOf(originalSpawn.body), taskBodyId)
        assertSame(body(task), taskBodyId)
        assertSame(task, graph.expression(taskBodyId).context, "原 task body 在独立 callable 的词法语境中发布")
        assertEquals(originalSpawn.body.statements.size, block(taskBodyId).statements.size)
        val taskType = assertInstanceOf(ConeFunctionType::class.java, graph.expression(taskLambdaId).type)
        assertEquals(taskType, graph.expression(taskArgumentId).type, "FuncArg 保留 Lambda 的实际类型")
        assertTrue(taskType.parameterTypes.isEmpty())
        assertEquals(ConePrimitiveType.UNIT, taskType.returnType)
        assertFalse(taskType.isClosureType, "SOURCE AST task 不携带 CHIR closure 类型标志")
        val formalTaskType =
            assertInstanceOf(
                ConeFunctionType::class.java,
                (graph.expression(futureCall.base).type as ConeFunctionType)
                    .parameterTypes
                    .single(),
            )
        assertFalse(formalTaskType.isClosureType)
        assertEquals(formalTaskType.parameterTypes, taskType.parameterTypes)
        assertEquals(formalTaskType.returnType, taskType.returnType)
        assertEquals(formalTaskType.isCFunc, taskType.isCFunc)
        assertEquals(formalTaskType.hasVariableLenArg, taskType.hasVariableLenArg)
        assertEquals(
            1,
            graph.expressions.values.count { (it.payload as? SourcePayload.Lambda)?.function?.owner === task },
            "Future 只拥有一次 task Lambda",
        )
        val seed = function.valueParameters.single()
        val seedReference = owned(taskBodyId).single { graph.expression(it).payload is SourcePayload.Reference && target(it) === seed }
        reference(seedReference, seed)
        assertSame(task, graph.expression(seedReference).context, "原 seed 引用保留声明身份与 task 词法 owner")
    }

    /** Native SpawnExpr.cpp moves its task lambda into Future; this fixture covers the no-scheduler form. */
    private fun spawn(owner: CfirInterface) {
        val function = method(owner, "submit")
        val originalSpawns = normalElements(function).filterIsInstance<CfirSpawnExpression>()
        assertEquals(2, originalSpawns.size)
        assertTrue(originalSpawns.all { it.threadContextArgument == null }, "fixture uses the default scheduler")
        assertTrue(
            originalSpawns
                .first()
                .body
                .statements
                .size > 1,
            "task body remains a multi-statement block",
        )
        assertEquals(
            1,
            normalElements(originalSpawns.first().body).filterIsInstance<CfirReturnExpression>().size,
            "spawn task's explicit return belongs to its Future",
        )
        val enclosingLambdaExpression =
            normalElements(function)
                .filterIsInstance<CfirAnonymousFunctionExpression>()
                .single { expression -> originalSpawns.none { it.task === expression } }
        val enclosingLambda =
            payload<SourcePayload.Lambda>(graph.expressionOf(enclosingLambdaExpression)).function
        val enclosingFunction = assertInstanceOf(CfirFunction::class.java, enclosingLambda.owner)
        assertEquals(
            0,
            enclosingLambda.captureKind,
            "task-local mutable variables do not become captures of the enclosing function",
        )

        for (sourceSpawn in originalSpawns) {
            val spawnId = graph.expressionOf(sourceSpawn)
            val spawn = payload<SourcePayload.Spawn>(spawnId)
            val future = assertInstanceOf(CfirVariable::class.java, spawn.future)
            generated(future, enclosingFunction)
            val initializerId = initializer(future)
            val futureCall = payload<SourcePayload.Call>(initializerId)
            assertEquals(CfirSourceCallKind.OBJECT_CREATION, futureCall.kind)
            assertAppliedCall(initializerId)
            val taskArgumentId = futureCall.arguments.single()
            val taskLambdaId = argument(taskArgumentId)
            val lambda = payload<SourcePayload.Lambda>(taskLambdaId)
            val formalTaskType =
                assertInstanceOf(
                    ConeFunctionType::class.java,
                    (graph.expression(futureCall.base).type as ConeFunctionType).parameterTypes.single(),
                )
            val argumentTaskType = assertInstanceOf(ConeFunctionType::class.java, graph.expression(taskArgumentId).type)
            val lambdaType = assertInstanceOf(ConeFunctionType::class.java, graph.expression(taskLambdaId).type)
            assertEquals(lambdaType, argumentTaskType, "FuncArg preserves the task Lambda's actual expression type")
            assertFalse(formalTaskType.isClosureType, "Future's constructor signature uses its formal function parameter type")
            assertFalse(lambdaType.isClosureType, "SOURCE task Lambda 与 Future 实参共用普通 native AST 函数类型")
            assertEquals(formalTaskType.parameterTypes, lambdaType.parameterTypes)
            assertEquals(formalTaskType.returnType, lambdaType.returnType)
            assertEquals(formalTaskType.isCFunc, lambdaType.isCFunc)
            assertEquals(formalTaskType.hasVariableLenArg, lambdaType.hasVariableLenArg)
            val task = assertInstanceOf(CfirAnonymousFunction::class.java, lambda.function.owner)
            assertSame(sourceSpawn.task.anonymousFunction, task, "嵌套 task 不在读侧重新制造 owner")
            assertSame(
                function,
                export.nativeOuterOf(task),
                "task lambda native outer skips its lexical lambda owner",
            )
            assertEquals(0, lambda.function.captureKind, "task-local mutable variables remain task-owned")
            assertSame(graph.expressionOf(sourceSpawn.body), lambda.function.body)
            assertEquals(sourceSpawn.body.statements.size, block(checkNotNull(lambda.function.body)).statements.size)
            assertEquals(
                1,
                graph.expressions.values.count {
                    (it.payload as? SourcePayload.Lambda)?.function?.owner === task
                },
                "Future owns exactly one task lambda record",
            )
            assertEquals(1, futureCall.arguments.size, "Future receives the moved task once")
            owned(checkNotNull(lambda.function.body))
                .filter { graph.expression(it).payload is SourcePayload.Return }
                .forEach { returnId ->
                    assertSame(
                        task,
                        payload<SourcePayload.Return>(returnId).function,
                        "every task return targets the generated task callable",
                    )
                }
            normalElements(sourceSpawn.body).filterIsInstance<CfirReturnExpression>().forEach { sourceReturn ->
                val canonicalReturn = payload<SourcePayload.Return>(graph.expressionOf(sourceReturn))
                assertSame(task, canonicalReturn.function, "SOURCE rebinds the spawn task return without mutating raw CFIR")
                assertSame(graph.expressionOf(sourceReturn.result), canonicalReturn.value)
            }

            val seedParameter = function.valueParameters.first { it.name.asString() == "seed" }
            val taskBodyReferences =
                owned(checkNotNull(lambda.function.body))
                    .filter { graph.expression(it).payload is SourcePayload.Reference }
                    .filter { target(it) === seedParameter }
            assertTrue(taskBodyReferences.isNotEmpty(), "task block is canonicalized under its synthetic callable owner")

            assertNull(spawn.argument)
        }
        assertEquals(2, originalSpawns.count { it.threadContextArgument == null })
    }
    /** v113 Package.cpp:25–60、75–134；ExprWriter.cpp:113–122、510–548。 */
    private fun declarationsCalls(owner: CfirInterface) {
        val evaluate = method(owner, "evaluate")
        val slots = block(body(evaluate)).statements
        assertEquals(6, slots.size)
        val step = variable(evaluate, "step")
        val local = variable(evaluate, "local")
        assertTrue(local.isVar)
        assertFalse(step.isVar)
        val nested = normalElements(evaluate).filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "nested" }
        val transform = variable(evaluate, "transform")
        assertEquals(listOf(step, local, nested, transform), slots.take(4).map { (it as CfirSourceSlot.Declaration).declaration })
        slots.take(4).zip(listOf(step, local, nested, transform)).forEach { (slot, declaration) ->
            assertSame(declaration, (slot as CfirSourceSlot.Declaration).declaration)
        }
        val privateStep = file.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "privateStep" }
        reference(initializer(step), privateStep)
        reference(initializer(local), evaluate.valueParameters[1])
        assertSame(graph.expressionOf(step.initializer!!), initializer(step))
        assertSame(graph.expressionOf(local.initializer!!), initializer(local))

        val lambda = payload<SourcePayload.Lambda>(initializer(transform))
        val originalLambda = (transform.initializer as CfirAnonymousFunctionExpression).anonymousFunction
        assertSame(originalLambda, lambda.function.owner)
        assertEquals(originalLambda.valueParameters.size, lambda.function.parameters.size)
        originalLambda.valueParameters.zip(lambda.function.parameters).forEach { (original, saved) -> assertSame(original, saved) }
        assertSame(body(originalLambda), lambda.function.body)
        assertEquals(originalLambda.returnTypeRef.coneType,
            assertInstanceOf(org.cangnova.cangjie.cfir.source.CfirSourceCallableSignature.Resolved::class.java,
                lambda.function.signature).returnType)
        val lambdaReturn = returned(checkNotNull(lambda.function.body), originalLambda)
        val nestedCall = payload<SourcePayload.Call>(lambdaReturn.value)
        assertEquals(CfirSourceCallKind.DECLARED, nestedCall.kind)
        reference(nestedCall.base, nested)
        reference(argument(nestedCall.arguments.single()), originalLambda.valueParameters.single())
        val nestedReturn = returned(body(nested), nested)
        val nestedResult = payload<SourcePayload.Binary>(nestedReturn.value)
        reference(nestedResult.left, nested.valueParameters.single())
        reference(nestedResult.right, evaluate.valueParameters[1])

        val assignment = payload<SourcePayload.Assignment>(expressionSlot(slots[4]))
        assertEquals(CfirSourceOperator.ASSIGN, assignment.operator)
        assertFalse(assignment.isCompound)
        reference(assignment.left, local)
        val stepCall = payload<SourcePayload.Call>(assignment.right)
        assertEquals(CfirSourceCallKind.STRUCT_CREATION, stepCall.kind, "v113 函数值调用的 CallStructCreation")
        reference(stepCall.base, step)
        reference(argument(stepCall.arguments.single()), local)

        val returned = returned(body(evaluate), evaluate)
        val originalReturn = evaluate.body!!.statements.last() as CfirReturnExpression
        assertSame(graph.expressionOf(originalReturn), expressionSlot(slots.last()), "直接 Return 不重复包装")
        assertSame(graph.expressionOf(originalReturn.result), returned.value)
        val memberCall = payload<SourcePayload.Call>(returned.value)
        val member = payload<SourcePayload.Member>(memberCall.base)
        val receiverClass = file.declarations.filterIsInstance<CfirClass>().single { it.name.asString() == "SourceReceiver" }
        val add = receiverClass.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "add" }
        assertSame(add, assertInstanceOf(CfirSourceReferenceTarget.Declaration::class.java, member.reference.target).declaration)
        reference(member.receiver, evaluate.valueParameters[0])
        val transformCall = payload<SourcePayload.Call>(argument(memberCall.arguments.single()))
        assertEquals(CfirSourceCallKind.STRUCT_CREATION, transformCall.kind)
        reference(transformCall.base, transform)
        reference(argument(transformCall.arguments.single()), local)

        val implicit = method(owner, "implicitValue")
        val copy = variable(implicit, "copy")
        val implicitSlots = block(body(implicit)).statements
        assertSame(copy, (implicitSlots.first() as CfirSourceSlot.Declaration).declaration)
        val implicitReturn = returned(body(implicit), implicit)
        assertTrue(graph.expression(body(implicit)).type.isNothing)
        assertSame(graph.expressionOf(implicit.body!!.statements.last() as CfirExpression), implicitReturn.value, "值尾保留原表达式身份")
        reference(implicitReturn.value, copy)
        assertEquals(implicit.returnTypeRef.coneType, graph.expression(implicitReturn.value).type)
        val explicit = method(owner, "explicitUnit")
        assertEquals(1, block(body(explicit)).statements.size)
        val unitReturn = returned(body(explicit), explicit)
        assertTrue(graph.expression(unitReturn.value).type.isUnit)
        assertEquals(CfirLiteralKind.UNIT, payload<SourcePayload.Literal>(unitReturn.value).kind)
        assertSame(graph.expressionOf(explicit.body!!.statements.single() as CfirReturnExpression), expressionSlot(block(body(explicit)).statements.single()))
    }

    /** v113 ForInExpr.cpp:23–94、133–150、462–507；DesugarBeforeTypeCheck.cpp:284–310。 */
    private fun controlFlow(owner: CfirInterface) {
        val walk = method(owner, "walk")
        val slots = block(body(walk)).statements
        assertEquals(6, slots.size)
        val total = variable(walk, "total")
        val index = variable(walk, "index")
        assertSame(total, (slots[0] as CfirSourceSlot.Declaration).declaration)
        assertSame(index, (slots[1] as CfirSourceSlot.Declaration).declaration)
        val whileId = expressionSlot(slots[2])
        val whileLoop = payload<SourcePayload.Loop>(whileId)
        assertFalse(whileLoop.isDoWhile)
        assertTrue(graph.expression(whileLoop.condition).type.isBoolean)
        val whileSlots = block(whileLoop.body).statements
        nativeAssign(expressionSlot(whileSlots.first()), index, CfirSourceOperator.ADD_ASSIGN, "1")
        val compounds = owned(whileLoop.body).filter { graph.expression(it).payload is SourcePayload.Assignment }
        val totalAdd = compounds.single { payload<SourcePayload.Assignment>(it).operator == CfirSourceOperator.ADD_ASSIGN && target(payload<SourcePayload.Assignment>(it).left) === total }
        reference(payload<SourcePayload.Assignment>(totalAdd).right, index)
        assertTrue(payload<SourcePayload.Assignment>(totalAdd).isCompound)
        assertTrue(graph.expression(totalAdd).type.isUnit)
        val doLoop = payload<SourcePayload.Loop>(expressionSlot(slots[3]))
        assertTrue(doLoop.isDoWhile)
        assertTrue(graph.expression(doLoop.condition).type.isBoolean)
        nativeAssign(expressionSlot(block(doLoop.body).statements.single()), total, CfirSourceOperator.SUBTRACT_ASSIGN, "1")

        val forId = expressionSlot(slots[4])
        val forLoop = payload<SourcePayload.ForIn>(forId)
        val original = normalElements(walk).filterIsInstance<CfirForInExpression>().single()
        assertSame(graph.expressionOf(original), forId)
        assertEquals(CfirSourceForInKind.RANGE, forLoop.kind)
        assertNull(forLoop.guard)
        assertSame(graph.expressionOf(original.body), forLoop.body)
        val mixed = block(forLoop.iterable)
        assertFalse(mixed.isUnsafe)
        assertTrue(graph.expression(forLoop.iterable).type.isUnit)
        assertEquals(4, mixed.statements.size, "原生顺序 iter d / stop d / update e / condition e")
        val iter = (mixed.statements[0] as CfirSourceSlot.Declaration).declaration as CfirVariable
        val stop = (mixed.statements[1] as CfirSourceSlot.Declaration).declaration as CfirVariable
        assertNotSame(iter, stop)
        generated(iter, walk)
        generated(stop, walk)
        assertTrue(iter.isVar)
        assertFalse(stop.isVar)
        assertTrue(iter.returnTypeRef.coneType.isInt64)
        assertEquals(iter.returnTypeRef.coneType, stop.returnTypeRef.coneType)
        assertEquals("0", payload<SourcePayload.Literal>(initializer(iter)).text)
        reference(initializer(stop), walk.valueParameters.single())
        nativeAssign(expressionSlot(mixed.statements[2]), iter, CfirSourceOperator.ADD_ASSIGN, "1")
        val condition = payload<SourcePayload.Binary>(expressionSlot(mixed.statements[3]))
        assertEquals(CfirSourceOperator.LESS, condition.operator, "0..limit 是半开递增区间")
        assertTrue(graph.expression(expressionSlot(mixed.statements[3])).type.isBoolean)
        reference(condition.left, iter)
        reference(condition.right, stop)
        val element = variable(walk, "element")
        assertSame(element, binding(forLoop.pattern))
        reference(initializer(element), iter, "用户模式声明保持原身份，SOURCE initializer 指同一 iter")
        assertNotSame(element, iter)
        val whileJumps = owned(whileLoop.body).filter { graph.expression(it).payload is SourcePayload.Jump }
        val forJumps = owned(forLoop.body).filter { graph.expression(it).payload is SourcePayload.Jump }
        for ((loopId, jumps) in listOf(whileId to whileJumps, forId to forJumps)) {
            assertEquals(2, jumps.size)
            assertEquals(setOf(false, true), jumps.map { payload<SourcePayload.Jump>(it).isBreak }.toSet())
            jumps.forEach { assertSame(loopId, payload<SourcePayload.Jump>(it).loop) }
        }
        normalElements(walk).filterIsInstance<CfirLoopJump>().forEach { jump ->
            val sourceJump = payload<SourcePayload.Jump>(graph.expressionOf(jump))
            assertSame(graph.expressionOf(jump.target.labeledElement), sourceJump.loop)
            assertEquals(jump is CfirBreakExpression, sourceJump.isBreak)
        }
        val choose = method(owner, "choose")
        val chosen = returned(body(choose), choose)
        assertSame(graph.expressionOf(choose.body!!.statements.last() as CfirExpression), chosen.value)
        val branches = payload<SourcePayload.Conditional>(chosen.value)
        assertTrue(graph.expression(body(choose)).type.isNothing)
        assertTrue(graph.expression(chosen.value).type.isInt64)
        assertEquals("1", payload<SourcePayload.Literal>(onlyExpression(branches.thenBranch)).text)
        assertEquals("2", payload<SourcePayload.Literal>(onlyExpression(checkNotNull(branches.elseBranch))).text)
        assertTrue(owned(chosen.value).none { graph.expression(it).payload is SourcePayload.Return }, "普通 if Block 不套函数尾规则")
    }

    /** A signed negative unit step follows native RANGE iter/stop/update lowering. */
    private fun descendingRangeForIn(owner: CfirInterface) {
        val function = method(owner, "sumDescending")
        val original = normalElements(function).filterIsInstance<CfirForInExpression>().single()
        val loopId = graph.expressionOf(original)
        val loop = payload<SourcePayload.ForIn>(loopId)
        assertEquals(CfirSourceForInKind.RANGE, loop.kind)
        assertSame(graph.expressionOf(original.body), loop.body)
        val range = block(loop.iterable)
        assertEquals(4, range.statements.size)

        val index = (range.statements[0] as CfirSourceSlot.Declaration).declaration as CfirVariable
        val stop = (range.statements[1] as CfirSourceSlot.Declaration).declaration as CfirVariable
        generated(index, function)
        generated(stop, function)
        assertTrue(index.isVar)
        assertFalse(stop.isVar)
        assertTrue(index.returnTypeRef.coneType.isInt64)
        assertEquals(index.returnTypeRef.coneType, stop.returnTypeRef.coneType)
        assertEquals(index.returnTypeRef.coneType, graph.expression(initializer(index)).type)
        assertEquals(stop.returnTypeRef.coneType, graph.expression(initializer(stop)).type)
        assertEquals("3", payload<SourcePayload.Literal>(initializer(index)).text)
        assertEquals("0", payload<SourcePayload.Literal>(initializer(stop)).text)

        val updateId = expressionSlot(range.statements[2])
        val update = payload<SourcePayload.Assignment>(updateId)
        assertEquals(CfirSourceOperator.ADD_ASSIGN, update.operator)
        assertTrue(update.isCompound)
        reference(update.left, index)
        assertEquals(index.returnTypeRef.coneType, graph.expression(update.right).type)
        val negativeStep = payload<SourcePayload.Literal>(update.right)
        assertEquals(CfirLiteralKind.INT, negativeStep.kind)
        assertEquals("-1", negativeStep.text)
        assertTrue(graph.expression(updateId).type.isUnit)

        val conditionId = expressionSlot(range.statements[3])
        val condition = payload<SourcePayload.Binary>(conditionId)
        assertEquals(CfirSourceOperator.GREATER, condition.operator)
        assertTrue(graph.expression(conditionId).type.isBoolean)
        reference(condition.left, index)
        reference(condition.right, stop)
    }

    /** The native String path retains its source loop and emits iter/tmp/end declarations plus [] binding. */
    private fun stringForIn(owner: CfirInterface) {
        val function = method(owner, "countBytes")
        val original = normalElements(function).filterIsInstance<CfirForInExpression>().single()
        val loopId = graph.expressionOf(original)
        val loop = payload<SourcePayload.ForIn>(loopId)
        assertEquals(CfirSourceForInKind.STRING, loop.kind)
        assertNull(loop.guard)
        assertSame(graph.expressionOf(original.body), loop.body)

        val setup = block(loop.iterable)
        assertFalse(setup.isUnsafe)
        assertEquals(3, setup.statements.size, "native STRING order is iter, tmp, end")
        val index = (setup.statements[0] as CfirSourceSlot.Declaration).declaration as CfirVariable
        val value = (setup.statements[1] as CfirSourceSlot.Declaration).declaration as CfirVariable
        val end = (setup.statements[2] as CfirSourceSlot.Declaration).declaration as CfirVariable
        generated(index, function)
        generated(value, function)
        generated(end, function)
        assertTrue(index.isVar)
        assertFalse(value.isVar)
        assertFalse(end.isVar)
        assertTrue(index.returnTypeRef.coneType.isInt64)
        assertInstanceOf(ConeStructType::class.java, value.returnTypeRef.coneType)
        assertEquals(StdlibClassIds.String, value.returnTypeRef.coneType.classId)
        assertTrue(end.returnTypeRef.coneType.isInt64)
        assertEquals("0", payload<SourcePayload.Literal>(initializer(index)).text)
        assertEquals(graph.expressionOf(original.iterable), initializer(value))

        val stringDeclaration =
            checkNotNull(session.symbolProvider.getClassLikeSymbolByClassId(StdlibClassIds.String)).cfir as CfirClassDeclaration
        val sizeCall = payload<SourcePayload.Call>(initializer(end))
        assertEquals(CfirSourceCallKind.DECLARED, sizeCall.kind)
        assertTrue(sizeCall.arguments.isEmpty())
        val sizeMember = payload<SourcePayload.Member>(sizeCall.base)
        assertEquals("get", sizeMember.reference.name.asString())
        val sizeGetter = assertInstanceOf(CfirPropertyAccessor::class.java, target(sizeCall.base))
        assertTrue(sizeGetter.isGetter)
        assertEquals("size", sizeGetter.propertySymbol.name.asString())
        assertTrue(stringDeclaration.declarations.any { it === sizeGetter.propertySymbol.cfir })
        reference(sizeMember.receiver, value)
        assertTrue(graph.expression(initializer(end)).type.isInt64)

        val element = binding(loop.pattern)
        val elementInitializer = initializer(element)
        val subscript = payload<SourcePayload.Call>(elementInitializer)
        assertEquals(CfirSourceCallKind.DECLARED, subscript.kind)
        val subscriptMember = payload<SourcePayload.Member>(subscript.base)
        assertEquals("[]", subscriptMember.reference.name.asString())
        val subscriptFunction = assertInstanceOf(CfirNamedFunction::class.java, target(subscript.base))
        assertEquals(OperatorNameConventions.GET, subscriptFunction.name)
        assertTrue(stringDeclaration.declarations.any { it === subscriptFunction }, "[] must target the native String member")
        reference(subscriptMember.receiver, value)
        assertEquals(1, subscript.arguments.size)
        reference(argument(subscript.arguments.single()), index)
        val elementClassId = subscriptFunction.returnTypeRef.coneType.classId
        assertEquals("std/core/Byte", elementClassId?.asString())
        assertTrue(
            AbstractTypeChecker.equalTypes(
                session.typeContext,
                element.returnTypeRef.coneType.fullyExpandedType(session),
                graph.expression(elementInitializer).type.fullyExpandedType(session),
            ),
            "String 的原始 [] 保留 Byte 签名，生成循环元素使用其展开后的同一类型",
        )
    }

    /** Native ForInExpr::IsClosedRangeOne preserves a closed integer unit-step loop as DIRECT. */
    private fun inclusiveForIn(owner: CfirInterface) {
        val function = method(owner, "sumInclusive")
        val original = normalElements(function).filterIsInstance<CfirForInExpression>().single()
        val originalRange = original.iterable as CfirRangeExpression
        assertTrue(originalRange.isInclusive)
        assertNull(originalRange.step, "省略 step 表示原生 unit step")

        val loopId = graph.expressionOf(original)
        val sourceLoop = payload<SourcePayload.ForIn>(loopId)
        assertEquals(CfirSourceForInKind.DIRECT, sourceLoop.kind)
        assertNull(sourceLoop.guard)
        assertSame(graph.expressionOf(originalRange), sourceLoop.iterable)
        assertSame(graph.expressionOf(original.body), sourceLoop.body)

        val rangeCall = payload<SourcePayload.Call>(sourceLoop.iterable)
        assertEquals(CfirSourceCallKind.OBJECT_CREATION, rangeCall.kind)
        assertFalse(rangeCall.hasSideEffect)
        assertEquals(6, rangeCall.arguments.size)
        val values = rangeCall.arguments.map(::argument)
        assertEquals(listOf("1", "3", "1"), values.take(3).map { payload<SourcePayload.Literal>(it).text })
        assertTrue(values.take(3).all { graph.expression(it).type.isInt64 })
        assertEquals(listOf("true", "true", "true"), values.drop(3).map { payload<SourcePayload.Literal>(it).text })
        assertTrue(values.drop(3).all { graph.expression(it).type.isBoolean })

        val index = variable(function, "index")
        assertSame(index, binding(sourceLoop.pattern))
        val generatedNames =
            graph.generatedDeclarations.keys
                .filterIsInstance<CfirVariable>()
                .map { it.symbol.name.asString() }
        assertFalse(
            generatedNames.any { it.startsWith("\$iter-") || it.startsWith("\$stop-") },
            "DIRECT closed range does not synthesize range-loop index or stop declarations",
        )
    }

    /** RangeExpr::CreateRangeExprArgs uses typed defaults and presence flags for omitted slice endpoints. */
    private fun openRangeSlices(owner: CfirInterface) {
        fun assertRange(
            methodName: String,
            expectedValues: List<String>,
            expectedPresence: List<String>,
        ) {
            val function = method(owner, methodName)
            val range = normalElements(function).filterIsInstance<CfirRangeExpression>().single()
            val rangeCall = payload<SourcePayload.Call>(graph.expressionOf(range))
            assertEquals(CfirSourceCallKind.OBJECT_CREATION, rangeCall.kind)
            assertEquals(6, rangeCall.arguments.size)
            val values = rangeCall.arguments.map(::argument)
            assertEquals(expectedValues, values.take(3).map { payload<SourcePayload.Literal>(it).text })
            assertTrue(values.take(3).all { graph.expression(it).type.isInt64 })
            assertEquals(expectedPresence, values.drop(3).map { payload<SourcePayload.Literal>(it).text })
            assertTrue(values.drop(3).all { graph.expression(it).type.isBoolean })
        }

        assertRange(
            methodName = "fromStart",
            expectedValues = listOf("2", "9223372036854775807", "1"),
            expectedPresence = listOf("true", "false", "false"),
        )
        assertRange(
            methodName = "toEnd",
            expectedValues = listOf("0", "4", "1"),
            expectedPresence = listOf("false", "true", "false"),
        )
    }

    /** v113 IsExpr.cpp:28–54、AsExpr.cpp:19–97、Create.cpp:16–23；固定 inspect flags=false/true。 */
    private fun operatorsConversions(owner: CfirInterface) {
        val calculate = method(owner, "calculate")
        val calculation = owned(body(calculate))
        val accumulator = variable(calculate, "accumulator")
        val assignments = calculation.filter { graph.expression(it).payload is SourcePayload.Assignment }
        val ordinary = assignments.single { payload<SourcePayload.Assignment>(it).operator == CfirSourceOperator.ASSIGN }
        assertFalse(payload<SourcePayload.Assignment>(ordinary).isCompound)
        reference(payload<SourcePayload.Assignment>(ordinary).left, accumulator)
        val compound = assignments.single { payload<SourcePayload.Assignment>(it).operator == CfirSourceOperator.ADD_ASSIGN }
        nativeAssign(compound, accumulator, CfirSourceOperator.ADD_ASSIGN, "2")
        assertTrue(calculation.any { graph.expression(it).payload is SourcePayload.Subscript })
        calculation.map { graph.expression(it).payload }.filterIsInstance<SourcePayload.Subscript>().forEach { assertTrue(it.isTupleAccess) }
        assertEquals(2, calculation.count { graph.expression(it).payload is SourcePayload.TypeConversion })

        val inspect = method(owner, "inspect")
        val inspectReturn = returned(body(inspect), inspect)
        val tuple = payload<SourcePayload.Tuple>(inspectReturn.value)
        assertEquals(2, tuple.elements.size)
        assertNotSame(tuple.elements[0], tuple.elements[1], "is/as 是两个独立拥有节点")
        assertNotSame(payload<SourcePayload.Match>(tuple.elements[0]).selector, payload<SourcePayload.Match>(tuple.elements[1]).selector)
        val leaf = file.declarations.filterIsInstance<CfirClass>().single { it.name.asString() == "ConversionLeaf" }
        for ((position, matchId) in tuple.elements.withIndex()) {
            val match = payload<SourcePayload.Match>(matchId)
            val selector = checkNotNull(match.selector)
            reference(selector, inspect.valueParameters.single())
            assertEquals(2, match.cases.size)
            val success = payload<SourcePayload.MatchCase>(match.cases[0])
            val failure = payload<SourcePayload.MatchCase>(match.cases[1])
            match.cases.forEach { assertEquals(graph.expression(matchId).type, graph.expression(it).type) }
            assertNull(success.guard)
            assertNull(failure.guard)
            val typed = success.patterns.single()
            assertEquals(CfirSourcePatternKind.TYPE, typed.kind)
            assertTrue(typed.slots.isEmpty())
            assertFalse(typed.matchBeforeRuntime)
            assertTrue(typed.needRuntimeTypeCheck)
            val inner = typed.patterns.single()
            assertEquals(typed.types.single(), inner.types.single())
            assertEquals(leaf.symbol.toLookupTag(), (typed.types.single() as ConeClassLikeType).lookupTag)
            assertEquals(CfirSourcePatternKind.WILDCARD, failure.patterns.single().kind)
            assertEquals(graph.expression(selector).type, failure.patterns.single().types.single())
            assertTrue(failure.patterns.single().slots.isEmpty())
            assertTrue(failure.patterns.single().patterns.isEmpty())
            listOf(success.body, failure.body).forEach { caseBody ->
                assertEquals(graph.expression(matchId).type, graph.expression(caseBody).type)
                assertTrue(owned(caseBody).none { graph.expression(it).payload is SourcePayload.Return })
            }
            if (position == 0) {
                assertTrue(graph.expression(matchId).type.isBoolean)
                assertEquals(CfirSourcePatternKind.WILDCARD, inner.kind)
                assertTrue(inner.slots.isEmpty())
                assertTrue(inner.patterns.isEmpty())
                assertEquals("true", payload<SourcePayload.Literal>(onlyExpression(success.body)).text)
                assertEquals("false", payload<SourcePayload.Literal>(onlyExpression(failure.body)).text)
            } else {
                val bound = binding(inner)
                generated(bound, inspect)
                assertEquals(typed.types.single(), bound.returnTypeRef.coneType)
                some(onlyExpression(success.body), bound, graph.expression(matchId).type)
                val noneId = onlyExpression(failure.body)
                val none = payload<SourcePayload.Reference>(noneId)
                val noneTarget = assertInstanceOf(CfirSourceReferenceTarget.Declaration::class.java, none.target).declaration
                assertEquals("None", (noneTarget as CfirCallableDeclaration).symbol.name.asString())
                assertSame(coreConstructor("None"), noneTarget)
                assertEquals(listOf(typed.types.single()), none.instantiatedTypes)
                assertEquals(graph.expression(matchId).type, graph.expression(noneId).type)
                assertNotSame(inspect.valueParameters.single(), bound)
                val option = graph.expression(matchId).type as ConeEnumType
                assertEquals("Option", option.lookupTag.classId.shortClassName.asString())
                assertEquals(typed.types.single(), option.typeArguments.single().type)
            }
            assertNotSame(match.cases[0], match.cases[1])
            assertEquals(1, owned(matchId).count { graph.expression(it).payload is SourcePayload.Reference && target(it) === inspect.valueParameters.single() }, "selector 只求值一次")
        }
        val select = returned(body(method(owner, "select")), method(owner, "select"))
        val selected = payload<SourcePayload.Match>(select.value)
        assertNotNull(selected.selector)
        assertEquals(2, selected.cases.size)
        selected.cases.forEach { assertNull(payload<SourcePayload.MatchCase>(it).guard) }
        val predicate = method(owner, "predicate")
        val withoutSelector = payload<SourcePayload.Match>(returned(body(predicate), predicate).value)
        assertNull(withoutSelector.selector)
        assertEquals(2, withoutSelector.cases.size)
        withoutSelector.cases.forEach { payload<SourcePayload.MatchCaseOther>(it) }
    }

    /** Native IsNeedRuntimeCheck returns false for every type-pattern targeting Nothing. */
    private fun nothingTypeOperations(owner: CfirInterface) {
        for (name in listOf("checkIsNothing", "checkAsNothing")) {
            val function = method(owner, name)
            val matchId = returned(body(function), function).value
            val match = payload<SourcePayload.Match>(matchId)
            assertEquals(2, match.cases.size)
            val success = payload<SourcePayload.MatchCase>(match.cases.first())
            val failure = payload<SourcePayload.MatchCase>(match.cases.last())
            val typePattern = success.patterns.single()
            assertEquals(CfirSourcePatternKind.TYPE, typePattern.kind)
            assertEquals(ConePrimitiveType.NOTHING, typePattern.types.single())
            assertFalse(typePattern.matchBeforeRuntime)
            assertFalse(typePattern.needRuntimeTypeCheck)

            if (name == "checkIsNothing") {
                assertTrue(graph.expression(matchId).type.isBoolean)
                assertEquals("true", payload<SourcePayload.Literal>(onlyExpression(success.body)).text)
                assertEquals("false", payload<SourcePayload.Literal>(onlyExpression(failure.body)).text)
                assertEquals(
                    ConePrimitiveType.NOTHING,
                    typePattern
                        .patterns
                        .single()
                        .types
                        .single(),
                )
            } else {
                val resultType = graph.expression(matchId).type as ConeEnumType
                assertEquals(
                    "Option",
                    resultType
                        .lookupTag
                        .classId
                        .shortClassName
                        .asString(),
                )
                assertEquals(ConePrimitiveType.NOTHING, resultType.typeArguments.single().type)
                val bound =
                    binding(
                        typePattern
                            .patterns
                            .single(),
                    )
                generated(bound, function)
                assertEquals(
                    ConePrimitiveType.NOTHING,
                    bound.returnTypeRef.coneType,
                )
                some(onlyExpression(success.body), bound, resultType)
                val noneId = onlyExpression(failure.body)
                val none = payload<SourcePayload.Reference>(noneId)
                val noneTarget = assertInstanceOf(CfirSourceReferenceTarget.Declaration::class.java, none.target).declaration
                assertSame(coreConstructor("None"), noneTarget)
                assertEquals(listOf(ConePrimitiveType.NOTHING), none.instantiatedTypes)
            }
        }
    }

    /** Native DesugarPerform + ExprWriter::GetRealExpr serialize HandlerFrame.perf, not PerformExpr. */
    private fun perform(owner: CfirInterface) {
        val function = method(owner, "run")
        val sourceReturn = returned(body(function), function)
        val call = payload<SourcePayload.Call>(sourceReturn.value)
        assertEquals(CfirSourceCallKind.DECLARED, call.kind)
        assertFalse(call.hasSideEffect)
        assertEquals(1, call.arguments.size)

        val callee = payload<SourcePayload.Member>(call.base)
        assertEquals("perf", callee.reference.name.asString())
        assertEquals(2, callee.reference.instantiatedTypes.size)
        assertEquals(graph.expression(argument(call.arguments.single())).type, callee.reference.instantiatedTypes[0])
        assertEquals(graph.expression(sourceReturn.value).type, callee.reference.instantiatedTypes[1])
        val handlerFrame = target(callee.receiver)
        assertEquals("HandlerFrame", (handlerFrame as CfirClassLikeDeclaration).name.asString())
        val targetFunction = target(call.base) as CfirFunction
        assertEquals("perf", targetFunction.symbol.name.asString())
        val ownerClassId = targetFunction.containingClassLookupTag()?.classId
        val ownerClassFqName = ownerClassId?.asSingleFqName()?.asString()
        assertEquals(
            "stdx.effect.HandlerFrame",
            ownerClassFqName,
        )

        val signature = graph.expression(call.base).type as ConeFunctionType
        assertEquals(listOf(graph.expression(argument(call.arguments.single())).type), signature.parameterTypes)
        assertEquals(graph.expression(sourceReturn.value).type, signature.returnType)
        reference(argument(call.arguments.single()), function.valueParameters.single())
    }

    /** v113 TryExpr.cpp:63–81、112–224、266–306；普通 Try 最后可空槽见 ExprWriter.cpp:444–474。 */
    private fun exceptionsResources(owner: CfirInterface) {
        val recover = method(owner, "recover")
        val ordinary = payload<SourcePayload.Try>(expressionSlot(block(body(recover)).statements[1]))
        assertTrue(ordinary.resources.isEmpty())
        assertEquals(1, ordinary.catches.size)
        assertNotNull(ordinary.finallyBlock)
        assertEquals(CfirSourcePatternKind.EXCEPTION_TYPE, ordinary.patterns.single().kind)
        assertSame(variable(recover, "error"), binding(ordinary.patterns.single().patterns.single()))
        val without = method(owner, "withoutFinally")
        val withoutReturn = returned(body(without), without)
        val withoutTry = payload<SourcePayload.Try>(withoutReturn.value)
        assertEquals(1, withoutTry.catches.size)
        assertNull(withoutTry.finallyBlock, "普通 try/catch 的末槽是真实缺失，不能造空 finally")
        assertTrue(withoutTry.resources.isEmpty())
        assertEquals("4", payload<SourcePayload.Literal>(onlyExpression(withoutTry.body)).text)
        assertEquals("5", payload<SourcePayload.Literal>(onlyExpression(withoutTry.catches.single())).text)

        val with = method(owner, "withResources")
        val originalTry = normalElements(with).filterIsInstance<CfirTryExpression>().single()
        val outerId = graph.expressionOf(originalTry)
        val outer = payload<SourcePayload.Try>(outerId)
        assertTrue(graph.expression(outerId).type.isUnit)
        assertTrue(outer.resources.isEmpty())
        assertSame(graph.expressionOf(originalTry.catches.single().body), outer.catches.single())
        assertSame(graph.expressionOf(originalTry.finallyBlock!!), outer.finallyBlock)
        val first = originalTry.resources[0]
        val second = originalTry.resources[1]
        assertEquals(listOf("first", "second"), listOf(first, second).map { it.name.asString() })
        val firstLayer = resourceLayer(outer.body, first, with)
        val secondLayer = resourceLayer(firstLayer.second.body, second, with)
        assertNotSame(firstLayer.first, secondLayer.first, "每层独立 freshExc，不能按同名合并")
        val resourceClass = file.declarations.filterIsInstance<CfirClass>().single { it.name.asString() == "SourceResource" }
        for ((resource, layer) in listOf(first to firstLayer, second to secondLayer)) {
            assertSame(graph.expressionOf(resource.initializer!!), initializer(resource), "资源 initializer 只进入 SOURCE 一次")
            val resourceCall = payload<SourcePayload.Call>(initializer(resource))
            assertEquals(CfirSourceCallKind.OBJECT_CREATION, resourceCall.kind)
            val initializerTarget = target(resourceCall.base)
            assertTrue(resourceClass.declarations.any { it === initializerTarget }, "必须保留真实 constructor 身份")
            assertResourceFinally(layer.second, layer.first, resource, resourceClass)
        }
        val all = owned(body(with))
        val tries = all.filter { graph.expression(it).payload is SourcePayload.Try }
        assertEquals(5, tries.size, "本函数为外 Try + 每资源保护 Try/close Try；整个官方文件共七个")
        tries.forEach { assertTrue(payload<SourcePayload.Try>(it).resources.isEmpty()) }
        assertTrue(owned(secondLayer.second.body).none { graph.expression(it).payload is SourcePayload.Return }, "资源正文只需 Unit，不生成函数 Return")
        assertTrue(graph.expression(secondLayer.second.body).type.isUnit)

        // 原 fixture 的精确 Unit 注解 + 赋值尾：选择 InsertUnit，不能把 Block 改成 Nothing。
        // 此 normal 方法的 SOURCE 产品存在，不等于 CJO 选择应导出其普通成员正文。
        val close = resourceClass.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "close" }
        val closeBody = body(close)
        val closeSlots = block(closeBody).statements
        assertEquals(2, closeSlots.size)
        assertTrue(graph.expression(closeBody).type.isUnit)
        payload<SourcePayload.Assignment>(expressionSlot(closeSlots[0]))
        val closeReturn = returned(closeBody, close)
        assertTrue(graph.expression(closeReturn.value).type.isUnit)
        assertEquals(CfirLiteralKind.UNIT, payload<SourcePayload.Literal>(closeReturn.value).kind)
        assertTrue(close.returnTypeRef.coneType.isUnit)
    }

    /** 每层顺序 freshExc / 原资源声明 / 保护 Try；catch 保存的 Some 必须借用该 catch binding。 */
    private fun resourceLayer(blockId: CfirSourceExpressionIdentity, resource: CfirVariable, owner: CfirFunction): Pair<CfirVariable, SourcePayload.Try> {
        val slots = block(blockId).statements
        assertEquals(3, slots.size)
        val fresh = (slots[0] as CfirSourceSlot.Declaration).declaration as CfirVariable
        generated(fresh, owner)
        assertTrue(fresh.isVar)
        assertSame(resource, (slots[1] as CfirSourceSlot.Declaration).declaration)
        val noneId = initializer(fresh)
        val none = payload<SourcePayload.Reference>(noneId)
        val noneTarget = assertInstanceOf(CfirSourceReferenceTarget.Declaration::class.java, none.target).declaration
        assertEquals("None", (noneTarget as CfirCallableDeclaration).symbol.name.asString())
        assertSame(coreConstructor("None"), noneTarget)
        assertEquals(fresh.returnTypeRef.coneType, graph.expression(noneId).type)
        val option = fresh.returnTypeRef.coneType as ConeEnumType
        assertEquals(StdlibClassIds.Option, option.lookupTag.classId)
        val exception = option.typeArguments.single().type as ConeClassLikeType
        assertEquals(StdlibClassIds.Exception, exception.lookupTag.classId)
        assertEquals(listOf(exception), none.instantiatedTypes)
        val protected = payload<SourcePayload.Try>(expressionSlot(slots[2]))
        assertEquals(1, protected.catches.size)
        assertEquals(CfirSourcePatternKind.EXCEPTION_TYPE, protected.patterns.single().kind)
        val caught = binding(protected.patterns.single().patterns.single())
        generated(caught, owner)
        val saveId = onlyExpression(protected.catches.single())
        val save = payload<SourcePayload.Assignment>(saveId)
        assertEquals(CfirSourceOperator.ASSIGN, save.operator)
        assertFalse(save.isCompound)
        reference(save.left, fresh)
        some(save.right, caught, fresh.returnTypeRef.coneType)
        assertTrue(graph.expression(saveId).type.isUnit)
        return fresh to protected
    }

    /** close 失败：Some 分支抛 saved，None 分支抛 closeExc；两个 match 的 saved 是不同声明。 */
    private fun assertResourceFinally(protected: SourcePayload.Try, fresh: CfirVariable, resource: CfirVariable, resourceClass: CfirClass) {
        val finallyId = checkNotNull(protected.finallyBlock)
        val finalSlots = block(finallyId).statements
        assertEquals(2, finalSlots.size)
        val closeTry = payload<SourcePayload.Try>(expressionSlot(finalSlots[0]))
        assertNull(closeTry.finallyBlock)
        val conditional = payload<SourcePayload.Conditional>(onlyExpression(closeTry.body))
        assertNull(conditional.elseBranch)
        val not = payload<SourcePayload.Unary>(conditional.condition)
        assertEquals(CfirSourceOperator.NOT, not.operator)
        assertResourceCall(not.operand, resource, resourceClass, "isClosed")
        assertResourceCall(onlyExpression(conditional.thenBranch), resource, resourceClass, "close")
        val closeException = binding(closeTry.patterns.single().patterns.single())
        assertTrue(graph.generatedDeclarations.containsKey(closeException))
        val savedOnClose = resourceMatch(onlyExpression(closeTry.catches.single()), fresh, closeException)
        val savedAfterClose = resourceMatch(expressionSlot(finalSlots[1]), fresh, null)
        val caught = binding(protected.patterns.single().patterns.single())
        val bindings = listOf(caught, closeException, savedOnClose, savedAfterClose)
        assertEquals(bindings.size, identitySet<CfirVariable>().apply { addAll(bindings) }.size, "正文异常、close 异常、两个 saved binding 均独立")
    }

    private fun resourceMatch(identity: CfirSourceExpressionIdentity, fresh: CfirVariable, closeException: CfirVariable?): CfirVariable {
        val match = payload<SourcePayload.Match>(identity)
        reference(checkNotNull(match.selector), fresh)
        assertEquals(2, match.cases.size)
        val someCase = payload<SourcePayload.MatchCase>(match.cases[0])
        val noneCase = payload<SourcePayload.MatchCase>(match.cases[1])
        assertNull(someCase.guard)
        assertNull(noneCase.guard)
        val somePattern = someCase.patterns.single()
        val nonePattern = noneCase.patterns.single()
        assertEquals(CfirSourcePatternKind.ENUM, somePattern.kind)
        assertEquals(CfirSourcePatternKind.ENUM, nonePattern.kind)
        val someRef = payload<SourcePayload.Reference>(expressionSlot(somePattern.slots.single()))
        val noneRef = payload<SourcePayload.Reference>(expressionSlot(nonePattern.slots.single()))
        val someTarget = assertInstanceOf(CfirSourceReferenceTarget.Declaration::class.java, someRef.target).declaration
        val noneTarget = assertInstanceOf(CfirSourceReferenceTarget.Declaration::class.java, noneRef.target).declaration
        assertEquals("Some", (someTarget as CfirCallableDeclaration).symbol.name.asString())
        assertEquals("None", (noneTarget as CfirCallableDeclaration).symbol.name.asString())
        assertSame(coreConstructor("Some"), someTarget)
        assertSame(coreConstructor("None"), noneTarget)
        assertTrue(nonePattern.patterns.isEmpty())
        val saved = binding(somePattern.patterns.single())
        assertTrue(graph.generatedDeclarations.containsKey(saved))
        assertEquals(listOf(saved.returnTypeRef.coneType), someRef.instantiatedTypes)
        assertEquals(someRef.instantiatedTypes, noneRef.instantiatedTypes)
        val constructorType = graph.expression(expressionSlot(somePattern.slots.single())).type as ConeFunctionType
        assertEquals(listOf(saved.returnTypeRef.coneType), constructorType.parameterTypes)
        assertEquals(fresh.returnTypeRef.coneType, constructorType.returnType)
        assertEquals(fresh.returnTypeRef.coneType, graph.expression(expressionSlot(nonePattern.slots.single())).type)
        val thrown = onlyExpression(someCase.body)
        assertTrue(graph.expression(thrown).type.isNothing)
        reference(payload<SourcePayload.Throw>(thrown).exception, saved)
        val noneBody = onlyExpression(noneCase.body)
        if (closeException != null) {
            assertTrue(graph.expression(noneBody).type.isNothing)
            reference(payload<SourcePayload.Throw>(noneBody).exception, closeException)
        } else {
            assertTrue(graph.expression(noneBody).type.isUnit)
            assertEquals(CfirLiteralKind.UNIT, payload<SourcePayload.Literal>(noneBody).kind)
        }
        return saved
    }

    private fun assertResourceCall(identity: CfirSourceExpressionIdentity, resource: CfirVariable, owner: CfirClass, name: String) {
        val call = payload<SourcePayload.Call>(identity)
        assertTrue(call.arguments.isEmpty())
        assertEquals(CfirSourceCallKind.DECLARED, call.kind)
        val member = payload<SourcePayload.Member>(call.base)
        assertSame(owner.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == name },
            assertInstanceOf(CfirSourceReferenceTarget.Declaration::class.java, member.reference.target).declaration)
        reference(member.receiver, resource)
        if (name == "close") assertTrue(graph.expression(identity).type.isUnit)
        else assertTrue(graph.expression(identity).type.isBoolean)
    }

    private fun some(identity: CfirSourceExpressionIdentity, bound: CfirVariable, resultType: ConeCangJieType) {
        val call = payload<SourcePayload.Call>(identity)
        assertEquals(CfirSourceCallKind.DECLARED, call.kind)
        val ref = payload<SourcePayload.Reference>(call.base)
        val referenceTarget = assertInstanceOf(CfirSourceReferenceTarget.Declaration::class.java, ref.target).declaration
        assertEquals("Some", (referenceTarget as CfirCallableDeclaration).symbol.name.asString())
        assertSame(coreConstructor("Some"), referenceTarget)
        assertTrue(referenceTarget.symbol.isBound)
        assertEquals(listOf(bound.returnTypeRef.coneType), ref.instantiatedTypes)
        assertEquals(resultType, graph.expression(identity).type)
        reference(argument(call.arguments.single()), bound)
    }

    /** Call 保留正式签名；每个独立 FuncArg wrapper 保留 value 表达式的实际类型。 */
    private fun assertAppliedCall(identity: CfirSourceExpressionIdentity) {
        val call = payload<SourcePayload.Call>(identity)
        val signature = graph.expression(call.base).type as ConeFunctionType
        assertEquals(signature.returnType, graph.expression(identity).type,
            "SOURCE call kind=${call.kind}, context=${graph.expression(identity).context.symbol}, " +
                "span=${graph.expression(identity).span}, base=${graph.expression(call.base).payload}")
        assertEquals(signature.parameterTypes.size, call.arguments.size)
        call.arguments.forEachIndexed { index, id ->
            val wrapper = payload<SourcePayload.Argument>(id)
            assertFalse(wrapper.isDefaultValue)
            assertFalse(wrapper.withInout)
            val value = checkNotNull(wrapper.value)
            assertNotSame(id, value, "FuncArg wrapper 保留独立身份")
            val actualType = graph.expression(value).type
            assertEquals(actualType, graph.expression(id).type, "FuncArg 保存 value 的实际类型")
            assertTrue(
                AbstractTypeChecker.isSubtypeOf(session.typeContext, actualType, signature.parameterTypes[index]) == true,
                "实参实际类型必须兼容 applied formal parameter: actual=$actualType, " +
                    "formal=${signature.parameterTypes[index]}, call=${graph.expression(identity).payload}",
            )
        }
    }

    private fun nativeAssign(identity: CfirSourceExpressionIdentity, variable: CfirVariable, op: CfirSourceOperator, rhs: String) {
        val assign = payload<SourcePayload.Assignment>(identity)
        assertEquals(op, assign.operator)
        assertTrue(assign.isCompound)
        assertTrue(graph.expression(identity).type.isUnit)
        reference(assign.left, variable)
        val literal = payload<SourcePayload.Literal>(assign.right)
        assertEquals(CfirLiteralKind.INT, literal.kind)
        assertEquals(rhs, literal.text)
        assertEquals(variable.returnTypeRef.coneType, graph.expression(assign.right).type)
    }

    private fun generated(declaration: CfirDeclaration, owner: CfirFunction) {
        val context = graph.generatedDeclarations.getValue(declaration)
        assertSame(owner, context.owner)
        assertSame(file, context.file)
        assertSame(declaration, declaration.symbol.cfir)
    }

    private fun reference(identity: CfirSourceExpressionIdentity, declaration: CfirDeclaration, message: String = "解析引用必须保留正式声明身份") {
        val referenceTarget = payload<SourcePayload.Reference>(identity).target
        assertSame(declaration, assertInstanceOf(CfirSourceReferenceTarget.Declaration::class.java, referenceTarget).declaration, message)
        if (declaration is CfirVariable) assertEquals(declaration.returnTypeRef.coneType, graph.expression(identity).type)
        assertSame(declaration, declaration.symbol.cfir)
    }

    private fun target(identity: CfirSourceExpressionIdentity): CfirDeclaration = when (val value = graph.expression(identity).payload) {
        is SourcePayload.Reference -> {
            val referenceTarget = value.target
            assertInstanceOf(CfirSourceReferenceTarget.Declaration::class.java, referenceTarget).declaration
        }
        is SourcePayload.Member -> {
            val referenceTarget = value.reference.target
            assertInstanceOf(CfirSourceReferenceTarget.Declaration::class.java, referenceTarget).declaration
        }
        else -> error("应为已解析 Reference/Member，实际为 $value")
    }

    private fun binding(pattern: CfirSourcePattern): CfirVariable {
        assertEquals(CfirSourcePatternKind.VARIABLE, pattern.kind)
        assertTrue(pattern.patterns.isEmpty())
        val variable = (pattern.slots.single() as CfirSourceSlot.Declaration).declaration as CfirVariable
        assertEquals(pattern.types.first(), variable.returnTypeRef.coneType)
        return variable
    }

    private fun method(owner: CfirInterface, name: String): CfirNamedFunction = owner.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == name }
    private fun variable(owner: CfirFunction, name: String): CfirVariable = normalElements(owner).filterIsInstance<CfirVariable>().single { it.symbol.name.asString() == name }
    private fun body(function: CfirFunction): CfirSourceExpressionIdentity = graph.functionBodies.getValue(function).also {
        assertSame(graph.expressionOf(checkNotNull(function.body)), it, "函数根与原 body 的 SOURCE 身份一致")
    }
    private fun initializer(variable: CfirVariable): CfirSourceExpressionIdentity = graph.initializers.getValue(variable)
    private fun block(identity: CfirSourceExpressionIdentity): SourcePayload.Block = payload(identity)
    private fun onlyExpression(blockId: CfirSourceExpressionIdentity): CfirSourceExpressionIdentity = expressionSlot(block(blockId).statements.single())
    private fun expressionSlot(slot: CfirSourceSlot): CfirSourceExpressionIdentity = (slot as CfirSourceSlot.Expression).identity
    private fun argument(identity: CfirSourceExpressionIdentity): CfirSourceExpressionIdentity = checkNotNull(payload<SourcePayload.Argument>(identity).value)
    private fun returned(blockId: CfirSourceExpressionIdentity, function: CfirFunction): SourcePayload.Return =
        payload<SourcePayload.Return>(expressionSlot(block(blockId).statements.last())).also { assertSame(function, it.function) }

    /** 查正常 harness 加载的真实 std.core 符号，不能仅凭名字接受伪造 Some/None。 */
    private fun coreConstructor(name: String): CfirEnumConstructor {
        val option = checkNotNull(session.symbolProvider.getClassLikeSymbolByClassId(StdlibClassIds.Option)).cfir as CfirEnum
        return option.declarations.filterIsInstance<CfirEnumConstructor>().single { it.name.asString() == name }
    }

    private inline fun <reified T : SourcePayload> payload(identity: CfirSourceExpressionIdentity): T {
        val value = graph.expression(identity).payload
        assertTrue(value is T, "应为 ${T::class.simpleName}，实际为 $value")
        return value as T
    }

    /** 混合声明、initializer、lambda body、模式表达式均可达；Jump.loop/map 不作为拥有边递归。 */
    private fun owned(root: CfirSourceExpressionIdentity): List<CfirSourceExpressionIdentity> {
        val visited = identitySet<CfirSourceExpressionIdentity>()
        val result = mutableListOf<CfirSourceExpressionIdentity>()
        fun visitDeclaration(declaration: CfirDeclaration, visit: (CfirSourceExpressionIdentity) -> Unit) {
            if (declaration is CfirVariable) graph.initializers[declaration]?.let(visit)
            if (declaration is CfirFunction) graph.functionBodies[declaration]?.let(visit)
        }
        fun patternDeclarations(pattern: CfirSourcePattern): List<CfirDeclaration> =
            pattern.slots.filterIsInstance<CfirSourceSlot.Declaration>().map { it.declaration } + pattern.patterns.flatMap(::patternDeclarations)
        fun visit(identity: CfirSourceExpressionIdentity) {
            if (!visited.add(identity)) return
            result += identity
            val payload = graph.expression(identity).payload
            payload.expressionChildren().forEach(::visit)
            if (payload is SourcePayload.Block) payload.statements.filterIsInstance<CfirSourceSlot.Declaration>().forEach { visitDeclaration(it.declaration, ::visit) }
            payload.patterns().flatMap(::patternDeclarations).forEach { visitDeclaration(it, ::visit) }
        }
        visit(root)
        return result
    }
}

/**
 * 验证独立 SOURCE 不改变正常分析域：全部 owned 节点/边、类型对象、声明 phase、函数 body/CFG、
 * 参数签名、initializer、resource 列表与 Return/Jump/ref 目标在生产及只读验收后保持身份。
 */
private class NormalSourceSnapshot(private val file: CfirFile) {
    private val elements = normalElements(file)
    private val checks = buildList<() -> Unit> {
        for (element in elements) {
            val source = element.source
            val children = directChildren(element)
            add {
                assertSame(source, element.source)
                val actual = directChildren(element)
                assertEquals(children.size, actual.size)
                children.zip(actual).forEach { (before, after) -> assertSame(before, after, "normal owned 子边不得被 canonical 改写") }
            }
            if (element is CfirExpression && !element.hasSyntheticFallbackConeTypeForSnapshot()) {
                val type = element.stableConeTypeOrNullForSnapshot()
                add { assertSame(type, element.stableConeTypeOrNullForSnapshot(), "normal type 对象保持身份") }
            }
            if (element is CfirDeclaration) {
                val phase = element.resolvePhase
                val symbol = element.symbol
                add {
                    assertEquals(phase, element.resolvePhase)
                    assertSame(symbol, element.symbol)
                }
            }
            if (element is CfirCallableDeclaration) {
                val typeRef = element.returnTypeRef
                val status = element.status
                add {
                    assertSame(typeRef, element.returnTypeRef)
                    assertSame(status, element.status)
                }
            }
            if (element is CfirFunction) {
                val body = element.body
                val cfg = element.controlFlowGraphReference
                val graph = (cfg as? CfirControlFlowGraphReferenceImpl)?.controlFlowGraph
                val nodes = graph?.nodes?.toList()
                val nodeElements = nodes?.map { it.fir }
                add {
                    assertSame(body, element.body)
                    assertSame(cfg, element.controlFlowGraphReference)
                    if (graph != null) {
                        val actual = graph.nodes.toList()
                        assertEquals(nodes!!.size, actual.size)
                        nodes.zip(actual).forEach { (before, after) -> assertSame(before, after) }
                        nodeElements!!.zip(actual).forEach { (before, after) -> assertSame(before, after.fir) }
                    }
                }
            }
            if (element is CfirVariable) {
                val initializer = element.initializer
                add { assertSame(initializer, element.initializer) }
            }
            if (element is CfirJump<*>) {
                val target = element.target
                val labeled = target.labeledElement
                add {
                    assertSame(target, element.target)
                    assertSame(labeled, element.target.labeledElement)
                }
            }
            if (element is CfirResolvedNamedReference) {
                val target = element.resolvedSymbol
                add { assertSame(target, element.resolvedSymbol) }
            }
            if (element is CfirTryExpression) {
                val resources = element.resources.toList()
                add {
                    assertEquals(resources.size, element.resources.size)
                    resources.zip(element.resources).forEach { (before, after) -> assertSame(before, after) }
                }
            }
        }
    }

    fun assertUnchanged() {
        val actual = normalElements(file)
        assertEquals(elements.size, actual.size)
        elements.zip(actual).forEach { (before, after) -> assertSame(before, after) }
        checks.forEach { it() }
    }
}

/** True for error-expression chains whose type comes from a fresh fallback object. */
private fun CfirExpression.hasSyntheticFallbackConeTypeForSnapshot(): Boolean =
    when (this) {
        is CfirErrorExpression -> expression?.hasSyntheticFallbackConeTypeForSnapshot() ?: true
        else -> false
    }

private fun CfirExpression.stableConeTypeOrNullForSnapshot(): ConeCangJieType? =
    when (this) {
        is CfirErrorExpression -> expression?.stableConeTypeOrNullForSnapshot()
        else -> coneTypeOrNull
    }

private fun directChildren(element: CfirElement): List<CfirElement> = buildList {
    element.acceptChildren(object : CfirVisitorVoid() {
        override fun visitElement(element: CfirElement) { add(element) }
    })
}

private fun normalElements(root: CfirElement): List<CfirElement> {
    val seen = identitySet<CfirElement>()
    val result = mutableListOf<CfirElement>()
    root.accept(object : CfirVisitorVoid() {
        override fun visitElement(element: CfirElement) {
            if (!seen.add(element)) return
            result += element
            element.acceptChildren(this)
        }
    })
    return result
}

private fun <T : Any> identitySet(): MutableSet<T> = Collections.newSetFromMap(IdentityHashMap<T, Boolean>())
