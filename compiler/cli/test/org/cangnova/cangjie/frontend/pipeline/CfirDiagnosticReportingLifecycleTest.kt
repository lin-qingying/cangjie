package org.cangnova.cangjie.frontend.pipeline

import com.intellij.openapi.Disposable
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.TextRange
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.parsingSourceContext
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnostic
import org.cangnova.cangjie.cfir.diagnostics.Severity
import org.cangnova.cangjie.cfir.diagnostics.impl.DiagnosticsCollectorImpl
import org.cangnova.cangjie.config.CompilerConfiguration
import org.cangnova.cangjie.config.addCangJieSourceRoot
import org.cangnova.cangjie.config.addClasspathRoot
import org.cangnova.cangjie.config.diagnosticsCollector
import org.cangnova.cangjie.config.messageCollector
import org.cangnova.cangjie.config.moduleName
import org.cangnova.cangjie.config.useLightTree
import org.cangnova.cangjie.frontend.arguments.CommonCompilerArguments
import org.cangnova.cangjie.frontend.arguments.Freezable
import org.cangnova.cangjie.frontend.common.cfir.CfirDiagnosticsCompilerResultsReporter
import org.cangnova.cangjie.frontend.common.cfir.cfirDiagnosticReportingContext
import org.cangnova.cangjie.frontend.common.cfir.resetCfirDiagnosticReportingContext
import org.cangnova.cangjie.messages.CompilerMessageLocationWithRelatedLocations
import org.cangnova.cangjie.messages.CompilerMessageSeverity
import org.cangnova.cangjie.messages.CompilerMessageSourceLocation
import org.cangnova.cangjie.messages.MessageCollector
import org.cangnova.cangjie.messages.ParsingDiagnostic
import org.cangnova.cangjie.phaser.CompilerPhase
import org.cangnova.cangjie.phaser.PhaseConfig
import org.cangnova.cangjie.phaser.PhaserState
import org.cangnova.cangjie.source.CjOffsetsOnlySourceElement
import org.cangnova.cangjie.test.services.resolveStdlibRoots
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * 真实 source frontend → driver → MessageCollector 的诊断发布生命周期。
 *
 * 语义依据：Native 14276740ffec1262b81b6b5236b1d840af270b37 的
 * TypeCheckReference.cpp / DiagnosticSema.def（未声明引用），CalcConstExpr.cpp /
 * DiagRefactor/DiagnosticSema.def（Float32 舍入到零仍是 WARNING），以及
 * ParseModifiers.cpp / ParserDiag.cpp / DiagnosticParser.def（open interface 的 parser WARNING）。
 * 普通语义错误阻断后续阶段对位 CompilerInstance::Compile / PerformSema；
 * finally 发布对位 Kotlin 3c7a5041f238102285764d370665f56f587f9dc4 的 AbstractCliPipeline。
 *
 * 测试只输入真实源码，不创建诊断、CFIR 或 parser publication；不调用 CJO / 后端阶段。
 * 消息期望保留完整多重集，位置由实际捕获输入独立计算 UTF-8 字节列，不能重读磁盘。
 */
@OptIn(CompilerConfiguration.Internals::class)
class CfirDiagnosticReportingLifecycleTest {
    @TempDir
    lateinit var tempDir: Path

    @ParameterizedTest(name = "semantic errors, lightTree={0}")
    @ValueSource(booleans = [false, true])
    fun ordinarySemanticErrorsReachCollectorAndStopFollowingPhase(lightTree: Boolean) {
        withFrontend("semantic-errors", lightTree, ERROR_INPUTS) { run ->
            val result =
                run.execute { observed ->
                    assertUnresolvedDiagnostics(observed)
                    assertTrue(run.messages.entries.isEmpty(), "source phase 只收集普通语义诊断")
                    assertNotNull(observed.artifact, "语义诊断不应阻止 source phase 保存实际分析产物")
                }

            assertFailedBeforeFollowingPhase(result, run)
            assertSemanticMessages(run)
            assertEquals(2, run.messages.entries.size, "两个文件的同正文错误都必须发送")
            assertTrue(run.messages.hasErrors())
        }
    }

    @ParameterizedTest(name = "syntax publication, lightTree={0}")
    @ValueSource(booleans = [false, true])
    fun syntaxFailureKeepsAlreadyPublishedParserWarningAndErrorsExactlyOnce(lightTree: Boolean) {
        withFrontend("syntax-failure", lightTree, listOf(SourceInput("syntax.cj", SYNTAX_ERROR_SOURCE))) { run ->
            var published = emptyList<MessageKey>()
            val result =
                run.execute { observed ->
                    assertNull(observed.artifact, "实际 parser 错误必须在 resolve 前中止")
                    val typed = observed.configuration.diagnosticsCollector.diagnostics
                    assertEquals(listOf("CFIR_REDUNDANT_MODIFIER_FOR_TARGET"), typed.map { it.factoryName })
                    assertNotNull(typed.single().parsingDiagnostic, "必须覆盖已发送且进入 typed collector 的 parser 身份")
                    assertEquals(1, run.messages.entries.count { it.severity == CompilerMessageSeverity.WARNING })
                    val errors = run.messages.entries.filter { it.severity.isError }
                    assertTrue(errors.isNotEmpty(), run.messages.entries.toString())
                    assertTrue(
                        errors.all {
                            val location = it.location as? CompilerMessageLocationWithRelatedLocations
                            location?.diagnosticCategory == ParsingDiagnostic.Category.PARSE
                        },
                        errors.toString(),
                    )
                    published = run.messages.keys()
                }

            assertFailedBeforeFollowingPhase(result, run)
            assertEquals(multiset(published), multiset(run.messages.keys()), "finally 不能再次发送 syntaxListener 的报告")
            val typed =
                run.pipeline.configuration.diagnosticsCollector.diagnostics
                    .single()
            assertEquals(1, run.messages.entries.count { it.message == typed.renderMessage() })
        }
    }

    @ParameterizedTest(name = "semantic warning, lightTree={0}")
    @ValueSource(booleans = [false, true])
    fun successfulFrontendPublishesSemanticWarningInFinally(lightTree: Boolean) {
        withFrontend("semantic-warning", lightTree, listOf(SourceInput("tiny.cj", SEMANTIC_WARNING_SOURCE))) { run ->
            val result =
                run.execute { observed ->
                    val diagnostic =
                        observed.configuration.diagnosticsCollector.diagnostics
                            .single()
                    assertEquals("CFIR_FLOAT_LITERAL_TOO_SMALL", diagnostic.factoryName)
                    assertEquals(Severity.WARNING, diagnostic.severity)
                    assertNull(diagnostic.parsingDiagnostic, "Float32 下溢来自 Sema，不能以 parser WARNING 替代")
                    assertEquals("1.0e-50", capturedText(observed.files.single(), diagnostic.firstRange))
                    assertTrue(
                        diagnostic.renderMessage().startsWith(
                            "magnitude of floating-point literal too small for type 'Float32', minimum is ",
                        ),
                    )
                    assertTrue(run.messages.entries.isEmpty(), "语义 WARNING 也必须由 driver 收口")
                }

            assertTrue(result.succeeded)
            assertSame(run.pipeline.artifact, result.artifact)
            assertEquals(1, run.pipeline.followingPhaseExecutions)
            assertSemanticMessages(run)
            assertEquals(
                CompilerMessageSeverity.WARNING,
                run.messages.entries
                    .single()
                    .severity,
            )
            assertFalse(run.messages.hasErrors())
        }
    }

    @ParameterizedTest(name = "parser warning success, lightTree={0}")
    @ValueSource(booleans = [false, true])
    fun successfulFrontendDoesNotRepeatAlreadyPublishedParserWarning(lightTree: Boolean) {
        withFrontend("parser-warning", lightTree, listOf(SourceInput("warning.cj", PARSER_WARNING_SOURCE))) { run ->
            var published = emptyList<MessageKey>()
            val result =
                run.execute { observed ->
                    val diagnostic =
                        observed.configuration.diagnosticsCollector.diagnostics
                            .single()
                    assertEquals("CFIR_REDUNDANT_MODIFIER_FOR_TARGET", diagnostic.factoryName)
                    assertEquals(Severity.WARNING, diagnostic.severity)
                    val parsing = checkNotNull(diagnostic.parsingDiagnostic)
                    assertEquals("redundant modifier: 'open'", parsing.message)
                    assertEquals(1, run.messages.entries.size)
                    val sent = run.messages.entries.single()
                    assertEquals(CompilerMessageSeverity.WARNING, sent.severity)
                    assertEquals(parsing.message, sent.message)
                    val range = checkNotNull(parsing.mainRange)
                    val location = checkNotNull(sent.location)
                    assertEquals(range.begin, location.line to location.column)
                    assertEquals(range.end, location.lineEnd to location.columnEnd)
                    assertEquals(range.source.lineContent(range.begin.first), location.lineContent)
                    published = run.messages.keys()
                }

            assertTrue(result.succeeded)
            assertEquals(1, run.pipeline.followingPhaseExecutions)
            assertEquals(multiset(published), multiset(run.messages.keys()))
            assertFalse(run.messages.hasErrors())
        }
    }

    @ParameterizedTest(name = "early full report, lightTree={0}")
    @ValueSource(booleans = [false, true])
    fun earlyReportAndFinallyShareIdentityStateWithoutCollapsingEqualMessages(lightTree: Boolean) {
        withFrontend("early-report", lightTree, ERROR_INPUTS) { run ->
            var published = emptyList<MessageKey>()
            val result =
                run.execute { observed ->
                    assertUnresolvedDiagnostics(observed)
                    assertTrue(report(observed.configuration))
                    assertSemanticMessages(run)
                    assertEquals(2, run.messages.entries.size)
                    assertEquals(
                        1,
                        run.messages.entries
                            .map { it.message }
                            .distinct()
                            .size,
                    )
                    published = run.messages.keys()
                    assertTrue(report(observed.configuration), "无待发送消息时仍须返回实际 hasErrors")
                    assertEquals(published, run.messages.keys())
                }

            assertFailedBeforeFollowingPhase(result, run)
            assertEquals(multiset(published), multiset(run.messages.keys()))
        }
    }

    @ParameterizedTest(name = "error action report, lightTree={0}")
    @ValueSource(booleans = [false, true])
    fun explicitErrorCheckDelegatesToTheSameReporterAsFinally(lightTree: Boolean) {
        withFrontend("error-action", lightTree, ERROR_INPUTS) { run ->
            var published = emptyList<MessageKey>()
            val result =
                run.execute { observed ->
                    assertUnresolvedDiagnostics(observed)
                    assertTrue(
                        CheckCompilationErrors.CheckDiagnosticCollector
                            .checkHasErrorsAndReportToMessageCollector(observed.configuration),
                    )
                    assertSemanticMessages(run)
                    published = run.messages.keys()
                    CheckCompilationErrors.CheckDiagnosticCollector.reportToMessageCollector(observed.configuration)
                    assertEquals(published, run.messages.keys())
                }

            assertFailedBeforeFollowingPhase(result, run)
            assertEquals(multiset(published), multiset(run.messages.keys()))
        }
    }

    @ParameterizedTest(name = "selective identity report, lightTree={0}")
    @ValueSource(booleans = [false, true])
    fun reportingOneIdentityLeavesAnotherEqualMessagePendingForFinally(lightTree: Boolean) {
        withFrontend("selective-report", lightTree, ERROR_INPUTS) { run ->
            var firstPublished = emptyList<MessageKey>()
            val result =
                run.execute { observed ->
                    assertUnresolvedDiagnostics(observed)
                    val diagnostics = observed.configuration.diagnosticsCollector
                    val first = diagnostics.diagnostics.first()
                    val second = diagnostics.diagnostics.last()
                    assertNotSame(first, second)
                    assertEquals(first.renderMessage(), second.renderMessage())
                    val accepted = mutableListOf<CjDiagnostic>()
                    assertTrue(
                        CfirDiagnosticsCompilerResultsReporter.reportByFile(
                            diagnostics,
                            observed.configuration.cfirDiagnosticReportingContext,
                            select = { it === first },
                        ) { diagnostic, location ->
                            accepted += diagnostic
                            CfirDiagnosticsCompilerResultsReporter.reportDiagnosticToMessageCollector(
                                diagnostic,
                                location,
                                run.messages,
                                false,
                            )
                        },
                    )
                    assertEquals(1, accepted.size)
                    assertSame(first, accepted.single())
                    assertEquals(1, run.messages.entries.size)
                    firstPublished = run.messages.keys()
                }

            assertFailedBeforeFollowingPhase(result, run)
            assertSemanticMessages(run)
            assertEquals(2, run.messages.entries.size)
            assertEquals(1, run.messages.keys().count { it == firstPublished.single() })
        }
    }

    @ParameterizedTest(name = "captured CRLF UTF8 input, lightTree={0}")
    @ValueSource(booleans = [false, true])
    fun replacingPhysicalSourceAfterFrontendKeepsCapturedCrLfAndUtf8Ranges(lightTree: Boolean) {
        withFrontend("replace-input", lightTree, listOf(SourceInput("范围.cj", UTF8_CRLF_SOURCE))) { run ->
            var captured = ""
            val result =
                run.execute { observed ->
                    assertUnresolvedDiagnostics(observed)
                    captured = checkNotNull(observed.files.single().parsingSourceContext).snapshot.text
                    // PSI 可以规范化 CRLF；诊断偏移属于实际捕获文本，而不是物理文件字节。
                    assertEquals(UTF8_CRLF_SOURCE.replace("\r\n", "\n"), captured.replace("\r\n", "\n"))
                    assertTrue(captured.contains("中文😀"))
                    Files.writeString(run.paths.single(), "func changed(): Int64 { return 0 }\n", StandardCharsets.UTF_8)
                    assertTrue(run.messages.entries.isEmpty())
                }

            assertFailedBeforeFollowingPhase(result, run)
            assertSemanticMessages(run)
            val location =
                checkNotNull(
                    run.messages.entries
                        .first()
                        .location,
                )
            val line = captured.split('\n')[location.line - 1].removeSuffix("\r")
            val prefix = line.substringBefore("missing")
            assertEquals(prefix.toByteArray(StandardCharsets.UTF_8).size + 1, location.column)
            assertTrue(location.column > prefix.length + 1, "列必须计 UTF-8 字节，不能计 UTF-16 字符")
            assertEquals(location.column + "missing".length, location.columnEnd)
            assertEquals(line, location.lineContent)
            assertTrue(Files.readString(run.paths.single(), StandardCharsets.UTF_8).contains("changed"))
        }
    }

    @ParameterizedTest(name = "deleted physical input, lightTree={0}")
    @ValueSource(booleans = [false, true])
    fun deletingPhysicalSourcesAfterFrontendStillReportsEveryCapturedDiagnostic(lightTree: Boolean) {
        withFrontend("delete-input", lightTree, ERROR_INPUTS) { run ->
            val result =
                run.execute { observed ->
                    assertUnresolvedDiagnostics(observed)
                    assertEquals(2, observed.files.size)
                    run.paths.forEach(Files::delete)
                    assertTrue(run.paths.none { Files.exists(it) })
                    assertTrue(run.messages.entries.isEmpty())
                }

            assertFailedBeforeFollowingPhase(result, run)
            assertSemanticMessages(run)
            assertTrue(run.paths.none { Files.exists(it) })
            assertEquals(2, run.messages.entries.size)
            assertTrue(run.messages.entries.all { checkNotNull(it.location).lineContent?.contains("missing") == true })
        }
    }

    @ParameterizedTest(name = "explicit reporting reset, lightTree={0}")
    @ValueSource(booleans = [false, true])
    fun resetAllowsTheActualDiagnosticsToBeReportedInANewContext(lightTree: Boolean) {
        withFrontend("reset-context", lightTree, ERROR_INPUTS) { run ->
            val result = run.execute()
            assertFailedBeforeFollowingPhase(result, run)
            assertUnresolvedDiagnostics(run.pipeline)
            assertSemanticMessages(run)
            val configuration = run.pipeline.configuration
            val oldContext = configuration.cfirDiagnosticReportingContext
            val published = run.messages.keys()
            assertTrue(report(configuration))
            assertEquals(published, run.messages.keys(), "同一上下文中重复调用不应发送")

            configuration.resetCfirDiagnosticReportingContext()
            val newContext = configuration.cfirDiagnosticReportingContext
            assertNotSame(oldContext, newContext)
            run.pipeline.files.forEach(newContext::registerSource)
            assertTrue(report(configuration))
            assertEquals(multiset(published + published), multiset(run.messages.keys()), "新上下文必须重新交付真实诊断")
            assertTrue(report(configuration))
            assertEquals(4, run.messages.entries.size)
        }
    }

    @ParameterizedTest(name = "same configuration new source invocation, lightTree={0}")
    @ValueSource(booleans = [false, true])
    fun reusingCallerConfigurationAfterReplacingSourceDoesNotReplayOldWarning(lightTree: Boolean) {
        withFrontend("repeat-invocation", lightTree, listOf(SourceInput("same.cj", SEMANTIC_WARNING_SOURCE))) { run ->
            val caller = run.callerConfiguration
            val aggregate = caller.diagnosticsCollector
            val firstResult = run.execute()
            assertTrue(firstResult.succeeded)
            assertSemanticMessages(run)
            val firstConfiguration = run.pipeline.configuration
            val firstCollector = firstConfiguration.diagnosticsCollector
            val firstDiagnostic = firstCollector.diagnostics.single()
            val firstContext = firstConfiguration.cfirDiagnosticReportingContext
            val firstSnapshot =
                checkNotNull(
                    run.pipeline.files
                        .single()
                        .parsingSourceContext,
                ).snapshot
            assertEquals("CFIR_FLOAT_LITERAL_TOO_SMALL", firstDiagnostic.factoryName)
            assertEquals(Severity.WARNING, firstDiagnostic.severity)
            assertNull(firstDiagnostic.parsingDiagnostic)
            assertNotSame(caller, firstConfiguration)
            assertNotSame(aggregate, firstCollector, "本轮检查与发布必须消费 invocation collector")
            assertSame(firstDiagnostic, aggregate.diagnostics.single(), "调用者 sink 累计真实诊断身份")
            assertEquals(
                CompilerMessageSeverity.WARNING,
                run.messages.entries
                    .single()
                    .severity,
            )

            run.messages.clear()
            Files.writeString(run.paths.single(), RECOMPILED_SOURCE, StandardCharsets.UTF_8)
            val secondResult =
                run.execute { observed ->
                    val secondConfiguration = observed.configuration
                    val secondCollector = secondConfiguration.diagnosticsCollector
                    val secondSnapshot = checkNotNull(observed.files.single().parsingSourceContext).snapshot
                    assertNotSame(firstConfiguration, secondConfiguration)
                    assertNotSame(firstCollector, secondCollector)
                    assertNotSame(aggregate, secondCollector)
                    assertNotSame(firstContext, secondConfiguration.cfirDiagnosticReportingContext)
                    assertNotSame(firstSnapshot, secondSnapshot)
                    assertEquals(RECOMPILED_SOURCE, secondSnapshot.text, "同路径第二轮必须捕获新输入")
                    assertTrue(secondCollector.diagnostics.isEmpty(), "本轮 collector 不能继承 caller sink 的旧 WARNING")
                    assertFalse(secondCollector.hasErrors)
                    assertFalse(secondCollector.hasWarningsForWError)
                    assertTrue(run.messages.entries.isEmpty())
                }

            assertTrue(secondResult.succeeded)
            assertSame(run.pipeline.artifact, secondResult.artifact)
            assertEquals(2, run.pipeline.followingPhaseExecutions)
            assertTrue(
                run.pipeline.configuration.diagnosticsCollector.diagnostics
                    .isEmpty(),
            )
            assertFalse(report(run.pipeline.configuration))
            assertTrue(run.messages.entries.isEmpty(), "第二轮 finally 与显式 report 均不得重放旧诊断")
            assertSame(aggregate, caller.diagnosticsCollector)
            assertSame(firstDiagnostic, aggregate.diagnostics.single(), "无需删除外部 sink 的历史记录")
            assertSame(firstDiagnostic, firstCollector.diagnostics.single())
        }
    }

    @ParameterizedTest(name = "cross file inheritance note anchor, lightTree={0}")
    @ValueSource(booleans = [false, true])
    fun missingInterfaceImplementationReportsNoteAtTheOtherActualSourceFile(lightTree: Boolean) {
        withFrontend("inheritance-note", lightTree, INHERITANCE_INPUTS) { run ->
            val result =
                run.execute { observed ->
                    val diagnostic =
                        observed.configuration.diagnosticsCollector.diagnostics
                            .single()
                    assertEquals("CFIR_NEED_MEMBER_IMPLEMENTATION", diagnostic.factoryName)
                    assertEquals(Severity.ERROR, diagnostic.severity)
                    assertNull(diagnostic.parsingDiagnostic)
                    val files = observed.files.associateBy { Path.of(checkNotNull(it.sourceFile?.path)).fileName.toString() }
                    val contract = files.getValue("contract.cj")
                    val implementation = files.getValue("implementation.cj")
                    val contractText = checkNotNull(contract.parsingSourceContext).snapshot.text
                    val implementationText = checkNotNull(implementation.parsingSourceContext).snapshot.text
                    val primaryStart = implementationText.indexOf("extend Host")
                    assertTrue(primaryStart >= 0)
                    assertEquals(TextRange(primaryStart, primaryStart + 1), diagnostic.firstRange)
                    val note = diagnostic.relatedInformation.single()
                    assertEquals("unimplemented interface function 'required'", note.message)
                    assertNull(note.sourceLocation, "两个输入都是实际 SOURCE，不应以 CJO 位置代替")
                    val noteSource = assertInstanceOf(CjOffsetsOnlySourceElement::class.java, note.element)
                    assertNotNull(noteSource.sourceAnchor, "跨文件 first-character note 必须保留实际 parser 文件或树身份")
                    val noteStart = contractText.indexOf("func required")
                    assertTrue(noteStart >= 0)
                    assertEquals(noteStart, noteSource.startOffset)
                    assertEquals(noteStart + 1, noteSource.endOffset)
                    assertTrue(run.messages.entries.isEmpty(), "普通继承诊断由真实 driver finally 报告")
                    Files.delete(run.paths.single { it.fileName.toString() == "contract.cj" })
                }

            assertFailedBeforeFollowingPhase(result, run)
            assertSemanticMessages(run)
            val message = run.messages.entries.single()
            assertEquals(
                "implementation of function or property is needed in 'extend Host'\n" +
                    "  note: unimplemented interface function 'required'",
                message.message,
            )
            val primary = checkNotNull(message.location)
            val contractPath = run.paths.single { it.fileName.toString() == "contract.cj" }
            val implementationPath = run.paths.single { it.fileName.toString() == "implementation.cj" }
            assertEquals(normalize(implementationPath.toString()), normalize(primary.path))
            val related =
                assertInstanceOf(CompilerMessageLocationWithRelatedLocations::class.java, primary)
                    .relatedLocations
                    .single()
            assertEquals("unimplemented interface function 'required'", related.message)
            assertEquals(normalize(contractPath.toString()), normalize(related.location.path))
            assertNotEquals(normalize(primary.path), normalize(related.location.path))
            assertEquals(3 to 5, related.location.line to related.location.column)
            assertEquals(3 to 6, related.location.lineEnd to related.location.columnEnd)
            assertEquals("    func required(): Int64", related.location.lineContent)
            assertFalse(Files.exists(contractPath), "note 的范围和正文必须来自已捕获输入")
        }
    }

    private fun withFrontend(
        caseName: String,
        lightTree: Boolean,
        inputs: List<SourceInput>,
        test: (FrontendRun) -> Unit,
    ) {
        val directory = Files.createDirectories(tempDir.resolve("$caseName-${if (lightTree) "light-tree" else "psi"}"))
        val paths =
            inputs.map { input ->
                directory.resolve(input.name).also { Files.writeString(it, input.text, StandardCharsets.UTF_8) }
            }
        val disposable = Disposer.newDisposable("cfir-diagnostic-reporting-$caseName")
        try {
            val messages = RecordingMessageCollector()
            val configuration =
                CompilerConfiguration().apply {
                    moduleName = "diagnostic_lifecycle"
                    useLightTree = lightTree
                    messageCollector = messages
                    diagnosticsCollector = DiagnosticsCollectorImpl()
                    // 真实语义诊断依赖标准库；与 Analysis 测试共用唯一 SDK fixture。
                    resolveStdlibRoots().forEach { addClasspathRoot(it.path) }
                    paths.forEach { addCangJieSourceRoot(it.toString()) }
                }
            test(FrontendRun(configuration, messages, paths, ReportingPipeline(disposable)))
        } finally {
            Disposer.dispose(disposable)
        }
    }

    private fun assertFailedBeforeFollowingPhase(
        result: FrontendPipelineExecutionResult,
        run: FrontendRun,
    ) {
        assertFalse(result.succeeded, run.messages.entries.toString())
        assertNull(result.artifact)
        assertEquals(0, run.pipeline.followingPhaseExecutions, "真实错误检查动作必须中止后续 consumer")
        assertTrue(run.messages.hasErrors())
    }

    /** 独立语义期望：完整 collector 只有两个未解析引用，不能丢掉某文件或接受额外级联错误。 */
    private fun assertUnresolvedDiagnostics(observed: ReportingPipeline) {
        val diagnostics = observed.configuration.diagnosticsCollector.diagnostics
        assertEquals(listOf("CFIR_UNRESOLVED_REFERENCE", "CFIR_UNRESOLVED_REFERENCE"), diagnostics.map { it.factoryName })
        assertTrue(diagnostics.all { it.severity == Severity.ERROR && it.parsingDiagnostic == null })
        assertEquals(
            listOf("Unresolved reference: 'missing'.", "Unresolved reference: 'missing'."),
            diagnostics.map { it.renderMessage() },
        )
        val expected =
            observed.files.flatMap { file ->
                val text = checkNotNull(file.parsingSourceContext).snapshot.text
                Regex("\\bmissing\\b")
                    .findAll(text)
                    .map { match ->
                        normalize(checkNotNull(file.sourceFile?.path)) to TextRange(match.range.first, match.range.last + 1)
                    }.toList()
            }
        val actual =
            observed.configuration.diagnosticsCollector.diagnosticsByFilePath.flatMap { (path, values) ->
                values.map { normalize(checkNotNull(path)) to it.firstRange }
            }
        assertEquals(multiset(expected), multiset(actual), "firstRange 必须覆盖实际引用名")
    }

    /** 将真实 collector 全量投影为期望消息；不创建或重新发布任何诊断对象。 */
    private fun assertSemanticMessages(run: FrontendRun) {
        val files = run.pipeline.files.associateBy { normalize(checkNotNull(it.sourceFile?.path)) }
        val expected =
            run.pipeline.configuration.diagnosticsCollector.diagnosticsByFilePath.flatMap { (path, values) ->
                val sourcePath = normalize(checkNotNull(path))
                val text = checkNotNull(files.getValue(sourcePath).parsingSourceContext).snapshot.text
                values.map { diagnostic ->
                    assertNull(diagnostic.parsingDiagnostic, "parser 报告另按其真实发布身份验证")
                    val range = diagnostic.firstRange
                    val start = expectedPosition(text, range.startOffset)
                    val end = expectedPosition(text, range.endOffset)
                    MessageKey(
                        diagnostic.severity.toCompilerMessageSeverity(),
                        diagnostic.renderMessage(),
                        sourcePath,
                        start.first,
                        start.second,
                        end.first,
                        end.second,
                        text.split('\n')[start.first - 1].removeSuffix("\r"),
                    )
                }
            }
        assertEquals(multiset(expected), multiset(run.messages.keys()), "所有消息、严重级别和范围必须保持完整多重集")
    }

    /** 行按实际输入 LF 分隔，列独立计 UTF-8 字节，不能调用 reporter / snapshot 的位置计算。 */
    private fun expectedPosition(
        text: String,
        offset: Int,
    ): Pair<Int, Int> {
        require(offset in 0..text.length)
        val before = text.substring(0, offset)
        return before.count { it == '\n' } + 1 to
            before.substringAfterLast('\n').toByteArray(StandardCharsets.UTF_8).size + 1
    }

    private fun capturedText(
        file: CfirFile,
        range: TextRange,
    ): String = checkNotNull(file.parsingSourceContext).snapshot.text.substring(range.startOffset, range.endOffset)

    private fun report(configuration: CompilerConfiguration): Boolean =
        CfirDiagnosticsCompilerResultsReporter.reportToMessageCollector(configuration.diagnosticsCollector, configuration)

    private fun normalize(path: String): String =
        Path
            .of(path)
            .toAbsolutePath()
            .normalize()
            .toString()
            .replace('\\', '/')

    private fun <T> multiset(values: List<T>): Map<T, Int> = values.groupingBy { it }.eachCount()

    private data class SourceInput(
        val name: String,
        val text: String,
    )

    private class DiagnosticArguments : CommonCompilerArguments() {
        init {
            languageVersion = "1.1.3"
            noPrelude = true
        }

        override fun copyOf(): Freezable = DiagnosticArguments()
    }

    private class FrontendRun(
        val callerConfiguration: CompilerConfiguration,
        val messages: RecordingMessageCollector,
        val paths: List<Path>,
        val pipeline: ReportingPipeline,
    ) {
        fun execute(afterFrontend: (ReportingPipeline) -> Unit = {}): FrontendPipelineExecutionResult {
            pipeline.afterFrontend = afterFrontend
            return pipeline.executeWithArtifact(DiagnosticArguments(), callerConfiguration)
        }
    }

    /**
     * 沿现有 AbstractFrontendPipeline 子类样式适配参数产物。
     * source wrapper 只在真实 executePhase 后观察产物，仍使用正式 CheckDiagnosticCollector 后置动作；
     * 随后的计数 consumer 没有后端行为，用来证明错误是否已经阻断后续阶段。
     */
    private class ReportingPipeline(
        private val disposable: Disposable,
    ) : AbstractFrontendPipeline<DiagnosticArguments>() {
        private var invocationConfiguration: CompilerConfiguration? = null
        val configuration: CompilerConfiguration get() = checkNotNull(invocationConfiguration)
        var artifact: DefaultCfirFrontendPipelineArtifact? = null
            private set
        val files: List<CfirFile> get() = checkNotNull(artifact).frontendOutput.outputs.flatMap { it.fir }
        var followingPhaseExecutions: Int = 0
            private set
        var afterFrontend: (ReportingPipeline) -> Unit = {}

        override fun createCompoundPhase(
            arguments: DiagnosticArguments,
        ): CompilerPhase<PipelineContext, ArgumentsPipelineArtifact<DiagnosticArguments>, *> {
            val source =
                object : PipelinePhase<ConfigurationPipelineArtifact, DefaultCfirFrontendPipelineArtifact>(
                    name = "ObservedCfirFrontendPipelinePhase",
                    postActions = setOf(CheckCompilationErrors.CheckDiagnosticCollector),
                ) {
                    override fun executePhase(input: ConfigurationPipelineArtifact): DefaultCfirFrontendPipelineArtifact? {
                        invocationConfiguration = input.configuration
                        artifact = CfirFrontendPipelinePhase.executePhase(input)
                        afterFrontend(this@ReportingPipeline)
                        return artifact
                    }
                }
            val following =
                object : PipelinePhase<DefaultCfirFrontendPipelineArtifact, DefaultCfirFrontendPipelineArtifact>(
                    name = "FollowingFrontendConsumer",
                ) {
                    override fun executePhase(input: DefaultCfirFrontendPipelineArtifact): DefaultCfirFrontendPipelineArtifact {
                        followingPhaseExecutions++
                        return input
                    }
                }
            val phases = source then following
            return object : CompilerPhase<
                PipelineContext,
                ArgumentsPipelineArtifact<DiagnosticArguments>,
                DefaultCfirFrontendPipelineArtifact,
            > {
                override fun invoke(
                    phaseConfig: PhaseConfig,
                    phaserState: PhaserState,
                    context: PipelineContext,
                    input: ArgumentsPipelineArtifact<DiagnosticArguments>,
                ): DefaultCfirFrontendPipelineArtifact =
                    phases.invoke(
                        phaseConfig,
                        phaserState,
                        context,
                        ConfigurationPipelineArtifact(input.configuration, disposable),
                    )

                override fun getNamedSubphases(startDepth: Int) = phases.getNamedSubphases(startDepth)
            }
        }
    }

    private data class RecordedMessage(
        val severity: CompilerMessageSeverity,
        val message: String,
        val location: CompilerMessageSourceLocation?,
    )

    /** 原样保存 collector 实际接受的严重级别、完整正文与位置对象，不按正文或路径去重。 */
    private class RecordingMessageCollector : MessageCollector {
        val entries = mutableListOf<RecordedMessage>()

        override fun clear() = entries.clear()

        override fun report(
            severity: CompilerMessageSeverity,
            message: String,
            location: CompilerMessageSourceLocation?,
        ) {
            entries += RecordedMessage(severity, message, location)
        }

        override fun hasErrors(): Boolean = entries.any { it.severity.isError }

        fun keys(): List<MessageKey> =
            entries.map { entry ->
                val location = checkNotNull(entry.location) { "源码诊断必须带实际捕获范围：$entry" }
                MessageKey(
                    entry.severity,
                    entry.message,
                    Path
                        .of(location.path)
                        .toAbsolutePath()
                        .normalize()
                        .toString()
                        .replace('\\', '/'),
                    location.line,
                    location.column,
                    location.lineEnd,
                    location.columnEnd,
                    location.lineContent,
                )
            }
    }

    private data class MessageKey(
        val severity: CompilerMessageSeverity,
        val message: String,
        val path: String,
        val line: Int,
        val column: Int,
        val lineEnd: Int,
        val columnEnd: Int,
        val lineContent: String?,
    )

    companion object {
        private val ERROR_INPUTS =
            listOf(
                SourceInput("first.cj", "package diagnostic_lifecycle\nfunc first(): Int64 { return missing }\n"),
                SourceInput("second.cj", "package diagnostic_lifecycle\nfunc second(): Int64 { return missing }\n"),
            )
        private const val PARSER_WARNING_SOURCE = "package diagnostic_lifecycle\nopen interface I{}\n"
        private const val SYNTAX_ERROR_SOURCE = PARSER_WARNING_SOURCE + "func broken(): Int64 { let value = }\n"
        private const val SEMANTIC_WARNING_SOURCE = "package diagnostic_lifecycle\nfunc tiny(): Float32 { return 1.0e-50 }\n"
        private const val RECOMPILED_SOURCE = "package diagnostic_lifecycle\nfunc healthy(): Int64 { return 1 }\n"
        private val INHERITANCE_INPUTS =
            listOf(
                SourceInput("contract.cj", "package diagnostic_lifecycle\ninterface Contract {\n    func required(): Int64\n}\n"),
                SourceInput("implementation.cj", "package diagnostic_lifecycle\nstruct Host {}\nextend Host <: Contract {}\n"),
            )
        private const val UTF8_CRLF_SOURCE =
            "package diagnostic_lifecycle\r\n" +
                "func first(): Int64 {\r\n    /* 中文😀 */ return missing\r\n}\r\n" +
                "func second(): Int64 {\r\n    /* β */ return missing\r\n}\r\n"
    }
}
