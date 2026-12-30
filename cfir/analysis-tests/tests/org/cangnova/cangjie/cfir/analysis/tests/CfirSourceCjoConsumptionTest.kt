package org.cangnova.cangjie.cfir.analysis.tests

import com.intellij.openapi.util.Disposer
import org.cangnova.cangjie.cfir.analysis.tests.runners.AbstractCfirDiagnosticTestBase
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.diagnostics.impl.DiagnosticsCollectorImpl
import org.cangnova.cangjie.cfir.entrypoint.configuration.cjmpChirOutput
import org.cangnova.cangjie.cfir.entrypoint.configuration.cjmpMode
import org.cangnova.cangjie.cfir.serialization.CjoConstants
import org.cangnova.cangjie.cfir.session.CfirCjmpMode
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
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

/** PSI 的正式写出、普通 import 和 common-part consumer 调用矩阵。 */
class CfirSourceCjoConsumptionTest : AbstractCfirSourceCjoConsumptionTest(CfirParser.Psi)

/** LightTree 使用相同语义输入与加载断言，不制造库符号或 SOURCE 产品。 */
class CfirSourceCjoConsumptionLightTreeTest : AbstractCfirSourceCjoConsumptionTest(CfirParser.LightTree)

abstract class AbstractCfirSourceCjoConsumptionTest(
    parser: CfirParser,
) : AbstractCfirDiagnosticTestBase(parser) {
    private lateinit var fixture: SourceCjoConsumptionFixture

    override fun configure(builder: TestConfigurationBuilder) {
        super.configure(builder)
        builder.defaultDirectives {
            LANGUAGE_VERSION with "1.1.3"
            CJMP_MODE with fixture.producerMode
            RUN_PIPELINE_TILL with TestPhase.FRONTEND
            +WITH_STDLIB
        }
        builder.firHandlersStep {
            useHandlers({ services: TestServices -> SourceCjoConsumptionHandler(services, parser, fixture) })
        }
    }

    @Test
    fun ordinaryCompoundCalls() = runCase(SourceCjoConsumptionFixture.ORDINARY_COMPOUND)

    @Test
    fun commonLibraryCalls() = runCase(SourceCjoConsumptionFixture.COMMON_LIBRARY)

    @Test
    fun commonDependsOnCalls() = runCase(SourceCjoConsumptionFixture.COMMON_DEPENDS_ON)

    private fun runCase(case: SourceCjoConsumptionFixture) {
        fixture = case
        runTest(case.producerSource.toString())
    }
}

private const val CONSUMPTION_DATA = "cfir/analysis-tests/testData/source-cjo-consumption"

/** 调用序列来自独立 consumer 源码，不从 resolved CFIR 生成期望。 */
private enum class SourceCjoConsumptionFixture(
    val producerSource: Path,
    val producerMode: CfirCjmpMode,
    val ownerName: String,
    val methods: List<String>,
    val consumerFile: String,
    val consumerPackage: String,
    val refinesCommonPackage: Boolean,
) {
    ORDINARY_COMPOUND(
        Path.of("cfir/analysis-tests/testData/diagnostics2/common-specific/source-expression-export/compoundAssignments.cj"),
        CfirCjmpMode.NONE,
        "CompoundAssignments",
        listOf(
            "numericInt",
            "numericFloat",
            "integerPostfix",
            "stringVariable",
            "counterVariable",
            "numericFieldReceiver",
            "counterFieldReceiver",
            "propertyAssignment",
            "propertyReceiver",
            "counterPropertyReceiver",
            "propertyPostfix",
            "arrayIndex",
            "subscriptPostfix",
        ),
        "ordinaryCompoundConsumer.cj",
        "source_compound_assignments_consumer",
        false,
    ),
    COMMON_LIBRARY(
        Path.of("$CONSUMPTION_DATA/common.cj"),
        CfirCjmpMode.COMMON,
        "CommonSourceGraph",
        listOf("numeric", "walk", "arrayUpdate"),
        "commonImportConsumer.cj",
        "source_cjo_common_consumer",
        false,
    ),
    COMMON_DEPENDS_ON(
        Path.of("$CONSUMPTION_DATA/common.cj"),
        CfirCjmpMode.COMMON,
        "CommonSourceGraph",
        listOf("numeric", "walk", "arrayUpdate"),
        "commonDependsOnConsumer.cj",
        "source_cjo_common",
        true,
    ),
}

/** 每项从原源码重新建立 producer，再通过公开管线创建独立 consumer session。 */
@OptIn(CompilerConfiguration.Internals::class)
private class SourceCjoConsumptionHandler(
    testServices: TestServices,
    private val parser: CfirParser,
    private val fixture: SourceCjoConsumptionFixture,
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
        // TestFile 是拆分并处理标记后的编译输入，不能绕过正式 provider 读取原始 fixture 容器。
        val source =
            testServices.sourceFileProvider
                .getOrCreateRealFileForSourceFile(input)
                .toPath()
                .toAbsolutePath()
                .normalize()
        val sourceBytes = Files.readAllBytes(source)
        assertEquals(Files.readString(source, Charsets.UTF_8), testServices.sourceFileProvider.getContentOfSourceFile(input))
        val libraryRoot = Files.createTempDirectory("source-cjo-consumption-")
        val disposable = Disposer.newDisposable("source-cjo-consumption")
        try {
            val moduleConfiguration = testServices.compilerConfigurationProvider.getCompilerConfiguration(module)
            val diagnostics = DiagnosticsCollectorImpl()
            val messages = CjoSourceConsumptionMessages()
            val configuration =
                CompilerConfiguration().apply {
                    moduleName = module.name
                    languageVersionSettings = moduleConfiguration.languageVersionSettings
                    useLightTree = parser == CfirParser.LightTree
                    cjmpMode = fixture.producerMode
                    cjmpChirOutput = fixture.producerMode == CfirCjmpMode.COMMON
                    diagnosticsCollector = diagnostics
                    messageCollector = messages
                    moduleConfiguration.classpathRoots.forEach { addClasspathRoot(it.path) }
                    addCangJieSourceRoot(source.toString())
                    cjoOutputDirectory = libraryRoot.toString()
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
            val owner =
                output.fir
                    .single()
                    .declarations
                    .filterIsInstance<CfirInterface>()
                    .single { it.name.asString() == fixture.ownerName }
            assertEquals(fixture.methods, owner.declarations.filterIsInstance<CfirNamedFunction>().map { it.name.asString() })
            assertEquals(fixture.producerMode == CfirCjmpMode.COMMON, owner.status.isCommon)
            val cjo =
                libraryRoot.resolve(
                    CjoConstants.packageNameToPath(
                        owner.symbol.classId.packageFqName
                            .asString(),
                    ),
                )
            assertTrue(Files.isRegularFile(cjo), "必须读取本次正式 writer 的输出")
            val cjoBytes = Files.readAllBytes(cjo)
            val consumerCase =
                CjoSourceConsumerCase(
                    Files.readString(Path.of(CONSUMPTION_DATA, fixture.consumerFile), Charsets.UTF_8),
                    fixture.consumerPackage,
                    fixture.methods,
                    fixture.refinesCommonPackage,
                    if (fixture == SourceCjoConsumptionFixture.ORDINARY_COMPOUND) compoundUnitBodyMethodNames else emptySet(),
                )
            CjoSourceGraphConsumptionAssertions.assertConsumed(
                configuration,
                disposable,
                libraryRoot,
                cjo,
                owner,
                fixture.methods,
                consumerCase,
            )
            assertArrayEquals(cjoBytes, Files.readAllBytes(cjo))
            assertArrayEquals(sourceBytes, Files.readAllBytes(source))
            checkedModules++
        } finally {
            Disposer.dispose(disposable)
            libraryRoot.toFile().deleteRecursively()
        }
    }

    override fun processAfterAllModules(someAssertionWasFailed: Boolean) {
        assertEquals(1, checkedModules, "三条消费路径必须完成正式写出与真实调用验收")
    }
}
