package org.cangnova.cangjie.frontend.pipeline

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.util.text.StringUtil
import org.cangnova.cangjie.cfir.CfirImplementationDetail
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.parsingDiagnosticPublication
import org.cangnova.cangjie.cfir.declarations.parsingSourceContext
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnostic
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithParameters1
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithParameters2
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithParameters3
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithParameters4
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithSource
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithoutSource
import org.cangnova.cangjie.cfir.diagnostics.CjSimpleDiagnostic
import org.cangnova.cangjie.cfir.diagnostics.Severity
import org.cangnova.cangjie.cfir.diagnostics.impl.DiagnosticsCollectorImpl
import org.cangnova.cangjie.cfir.resolve.providers.cfirProvider
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.config.CompilerConfiguration
import org.cangnova.cangjie.config.addCangJieSourceRoot
import org.cangnova.cangjie.config.configureLanguageVersionSettings
import org.cangnova.cangjie.config.diagnosticsCollector
import org.cangnova.cangjie.config.messageCollector
import org.cangnova.cangjie.config.moduleName
import org.cangnova.cangjie.config.useLightTree
import org.cangnova.cangjie.messages.CompilerMessageSeverity
import org.cangnova.cangjie.messages.CompilerMessageSourceLocation
import org.cangnova.cangjie.messages.MessageCollector
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.junit.jupiter.api.Assertions.assertAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.stream.Stream

/**
 * 八组实际 cjc 输入的普通 SOURCE 生命周期；PSI 与 LightTree 直接读取同一份 native 原 cj。
 *
 * 权威为 validation/cjmp-resume-20261205/forward-initialization/native/EVIDENCE.md、
 * 原 diagnostics.json、manifest.json 和固定 N=14276740ffec1262b81b6b5236b1d840af270b37 源码。
 * GlobalVarChecker 558–577 的 G 只标记引用首字节；工厂采用 DEFAULT，producer 提供
 * 显式首字符 offset sourceAnchor。InitializationChecker 的 U/I 独立存在。
 * I 保留本仓 REFERENCED_NAME_BY_QUALIFIED 合同，原 native point 另行完整核对，不能混成同一范围。
 * 05 只有无位置 CHIR 文件环错误，前端应为零诊断；本测试不推进后端或制造 Sema 错误。
 *
 * 期望工厂、完整参数、原文及范围独立写定，再核对 native JSON，绝不从实际 CFIR 反推期望。
 * U 使用 CFIR_UNDEFINED_VARIABLE(Name used)，G 使用
 * CFIR_GLOBAL_VAR_USED_BEFORE_INITIALIZATION(Name used, Name owner)，均保持 native 正文。
 * I 同样要求 native 的小写正文且无句号；工厂、参数或正文缺失应暴露为生产能力失败，
 * 不更改 native、跳过病例或注入 graph。
 */
@OptIn(CompilerConfiguration.Internals::class, CfirImplementationDetail::class)
class CfirForwardInitializationSourceLifecycleTest {
    @ParameterizedTest(name = "{0}, lightTree={1}")
    @MethodSource("sourceCases")
    fun sourceDiagnosticsRetainNativeSemantics(
        id: String,
        lightTree: Boolean,
    ) {
        val fixture = FIXTURES.single { it.id == id }
        val inputs = readNativeEvidence(fixture)
        val expected = fixture.diagnostics.map { it.frontendKey(inputs) }
        val disposable = Disposer.newDisposable("forward-initialization-$id-$lightTree")
        try {
            val messages = RecordingMessageCollector()
            val configuration =
                CompilerConfiguration().apply {
                    moduleName = fixture.packageName
                    messageCollector = messages
                    diagnosticsCollector = DiagnosticsCollectorImpl()
                    useLightTree = lightTree
                    assertTrue(configureLanguageVersionSettings("1.1.3"))
                    MacroSdkSelector.select(macroSdkHome).requireSelected()
                    addHostSdkStdlibRoot()
                    inputs.values.forEach { addCangJieSourceRoot(it.path.toString()) }
                }
            val artifact =
                checkNotNull(
                    CfirFrontendPipelinePhase.executePhase(ConfigurationPipelineArtifact(configuration, disposable)),
                ) {
                    "普通 frontend 未保留真实产物：$id；diagnostics=" +
                        configuration.diagnosticsCollector.diagnostics.map { it.factoryName to it.renderMessage() } +
                        "; messages=${messages.entries}"
                }
            val actualConfiguration = artifact.configuration
            assertSame(configuration, actualConfiguration)
            assertSame(messages, actualConfiguration.messageCollector)
            assertSourceInputs(fixture, inputs, artifact)
            val collector = actualConfiguration.diagnosticsCollector
            // 不过滤诊断级别、工厂或来源；额外的 Sema warning/error 都进入完整多重集。
            val actual =
                collector.diagnosticsByFilePath.flatMap { (file, diagnostics) ->
                    diagnostics.map { diagnostic -> diagnosticKey(file, diagnostic) }
                }
            val identities = collector.diagnostics.toList()
            CheckCompilationErrors.CheckDiagnosticCollector.reportToMessageCollector(actualConfiguration)
            val published = messages.entries.toList()
            val expectedMessages = fixture.diagnostics.map { it.messageKey(inputs) }
            assertAll(
                "$id / lightTree=$lightTree",
                {
                    assertEquals(multiset(expected), multiset(actual), "完整 factory/参数类型/原文/range 多重集")
                },
                {
                    for (factory in (expected + actual).map { it.factory }.distinct()) {
                        assertEquals(
                            multiset(expected.filter { it.factory == factory }),
                            multiset(actual.filter { it.factory == factory }),
                            "逐工厂完整诊断：$factory",
                        )
                    }
                },
                {
                    assertEquals(
                        multiset(expectedMessages),
                        multiset(messages.semanticKeys()),
                        "正式消息发布必须保留原文、全部警告/错误和独立 LF 行列范围",
                    )
                },
                {
                    assertEquals(expected.isNotEmpty(), collector.hasErrors)
                    assertEquals(expected.isNotEmpty(), messages.hasErrors())
                    assertEquals(
                        expected.isNotEmpty(),
                        CheckCompilationErrors.CheckDiagnosticCollector.checkHasErrors(actualConfiguration),
                    )
                },
                {
                    CheckCompilationErrors.CheckDiagnosticCollector.reportToMessageCollector(actualConfiguration)
                    assertEquals(published, messages.entries, "重复正式发布不得丢失或重复诊断")
                    assertEquals(identities.size, collector.diagnostics.size)
                    identities.zip(collector.diagnostics).forEach { (before, after) -> assertSame(before, after) }
                    assertSourceInputs(fixture, inputs, artifact)
                },
            )
        } finally {
            Disposer.dispose(disposable)
        }
    }

    /** 只读真实 artifact、会话和 parser；oracle 是原 cj 的独立 LF 文本，不使用生产坐标映射。 */
    private fun assertSourceInputs(
        fixture: Fixture,
        inputs: Map<String, SourceInput>,
        artifact: DefaultCfirFrontendPipelineArtifact,
    ) {
        assertEquals(inputs.values.map { it.path }, artifact.sourceFiles.map { normalize(Path.of(checkNotNull(it.path))) })
        val output = artifact.frontendOutput.outputs.single()
        assertEquals(CfirSession.Kind.Source, output.session.kind)
        val files = output.fir.associateBy { normalize(Path.of(checkNotNull(checkNotNull(it.sourceFile).path))) }
        assertEquals(inputs.values.map { it.path }.toSet(), files.keys)
        for ((name, input) in inputs) {
            val file = files.getValue(input.path)
            assertTrue(file.origin.fromSource)
            assertSame(output.session, file.moduleData.session)
            assertNotNull(file.sourceFileLinesMapping)
            val parser = checkNotNull(file.parsingSourceContext)
            assertEquals(input.text, parser.snapshot.text, "两 parser 必须保留相同原 cj 的 LF 输入")
            assertEquals(0, parser.inputStart)
            assertEquals(input.text.length, parser.inputEnd)
            parser.requireInput(input.text)
            assertTrue(checkNotNull(file.parsingDiagnosticPublication).diagnostics.isEmpty(), "原输入没有 parser 诊断")
            val owners = file.declarations.filterIsInstance<CfirClass>()
            val expectedIds =
                if (name == fixture.holderFile) {
                    listOf(ClassId(FqName(fixture.packageName), Name.identifier("Holder")))
                } else {
                    emptyList()
                }
            assertEquals(expectedIds, owners.map { it.symbol.classId }, "保留原 package/Holder 的 classId")
            owners.forEach { owner ->
                assertTrue(owner.origin.fromSource)
                assertTrue(owner.resolvePhase >= CfirResolvePhase.BODY_RESOLVE)
                assertSame(file.moduleData, owner.moduleData)
                assertSame(file, output.session.cfirProvider.getCfirClassifierContainerFileIfAny(owner.symbol))
            }
        }
    }

    /** 原 JSON、计数与 manifest 相互核对，再与独立手写 native 多重集核对；不接受静默额外诊断。 */
    private fun readNativeEvidence(fixture: Fixture): Map<String, SourceInput> {
        val manifest = JsonParser.parseString(Files.readString(ROOT.resolve("manifest.json"), UTF_8)).asJsonObject
        assertEquals("14276740ffec1262b81b6b5236b1d840af270b37", manifest.string("fixedNativeObject"))
        val cases = manifest.getAsJsonArray("cases").map { it.asJsonObject }
        assertEquals(FIXTURES.map { it.id }, cases.map { it.string("case") })
        val evidence = cases.single { it.string("case") == fixture.id }
        val sources = evidence.getAsJsonArray("sources").map { it.asJsonObject }
        assertEquals(fixture.sourceNames, sources.map { it.string("file") })
        val inputs =
            sources.associate { source ->
                val name = source.string("file")
                val path = normalize(ROOT.resolve(fixture.id).resolve(name))
                val bytes = Files.readAllBytes(path)
                assertEquals(source.string("sha256"), sha256(bytes), "fixture 必须是 native 实测原字节：$path")
                name to SourceInput(path, StringUtil.convertLineSeparators(String(bytes, UTF_8)))
            }
        val raw = Files.readAllBytes(ROOT.resolve(fixture.id).resolve(evidence.string("rawOutput")))
        assertEquals("diagnostics.json", evidence.string("rawOutput"))
        assertEquals(evidence.integer("rawOutputBytes"), raw.size)
        assertEquals(evidence.string("rawOutputSha256"), sha256(raw))
        if (fixture.id == "03-cross-file-dag") {
            assertEquals(0, evidence.integer("exitCode"))
            assertFalse(evidence.get("nativeJsonEmitted").asBoolean)
            assertTrue(evidence.get("nativeCounts").isJsonNull)
            assertTrue(evidence.getAsJsonArray("diagnosticMultiset").isEmpty())
            assertEquals(0, raw.size, "native 成功时没有 JSON，不能伪造输出")
            return inputs
        }
        assertEquals(1, evidence.integer("exitCode"))
        assertTrue(evidence.get("nativeJsonEmitted").asBoolean)
        val json = JsonParser.parseString(String(raw, UTF_8)).asJsonObject
        val diagnostics = json.getAsJsonArray("Diags")
        assertEquals(evidence.getAsJsonArray("diagnosticMultiset"), diagnostics)
        assertEquals(evidence.getAsJsonObject("nativeCounts"), json.getAsJsonObject("Num"))
        val expectedNative =
            fixture.diagnostics.map { it.nativeKey() } +
                if (fixture.backendOnlyCycle) {
                    listOf(
                        NativeKey(
                            "chir_file_might_circular_dependency",
                            "error",
                            "",
                            null,
                            "a.cj and b.cj might have file circular dependency",
                        ),
                    )
                } else {
                    emptyList()
                }
        val counts = json.getAsJsonObject("Num")
        assertEquals(expectedNative.size, counts.integer("Errors"))
        assertEquals(expectedNative.size, counts.integer("PrintedErrors"))
        assertEquals(0, counts.integer("Warnings"))
        assertEquals(0, counts.integer("PrintedWarnings"))
        val actualNative =
            diagnostics.map { element ->
                val diagnostic = element.asJsonObject
                assertEquals("none", diagnostic.string("WarnGroup"))
                assertEquals(if (fixture.backendOnlyCycle) "other" else "sema", diagnostic.string("DiagCategory"))
                listOf("OtherHints", "Notes", "Helps").forEach { assertTrue(diagnostic.getAsJsonArray(it).isEmpty()) }
                val location = diagnostic.getAsJsonObject("Location")
                val hint = diagnostic.get("MainHint")
                val span =
                    if (fixture.backendOnlyCycle) {
                        assertEquals("", location.string("File"))
                        assertEquals(-1, location.integer("Line"))
                        assertEquals(-1, location.integer("Column"))
                        assertTrue(hint.isJsonNull, "CHIR 假边没有真实引用位置")
                        null
                    } else {
                        assertEquals("", hint.asJsonObject.string("Content"))
                        val range = hint.asJsonObject.getAsJsonObject("Range")
                        val begin = range.getAsJsonObject("Begin")
                        val end = range.getAsJsonObject("End")
                        assertEquals(location, begin)
                        assertEquals(location.string("File"), end.string("File"))
                        assertEquals(begin.integer("Line"), end.integer("Line"))
                        val fileName = fileName(location.string("File"))
                        assertTrue(location.string("File").replace('\\', '/').endsWith("/${fixture.id}/$fileName"))
                        Span(begin.integer("Line"), begin.integer("Column"), end.integer("Column"))
                    }
                NativeKey(
                    diagnostic.string("DiagKind"),
                    diagnostic.string("Severity"),
                    fileName(location.string("File")),
                    span,
                    diagnostic.string("Message"),
                )
            }
        assertEquals(multiset(expectedNative), multiset(actualNative), "完整 native 诊断及原 point 范围")
        fixture.diagnostics.forEach { it.frontendKey(inputs) }
        return inputs
    }

    /** 记录全部参数，保持 Name 与 String 的真实类型；不按工厂名替实际诊断生成参数。 */
    private fun diagnosticKey(
        file: String?,
        diagnostic: CjDiagnostic,
    ): DiagnosticKey {
        assertTrue(diagnostic.isValid, "无效诊断：${diagnostic.factoryName}")
        val parameters =
            when (diagnostic) {
                is CjSimpleDiagnostic, is CjDiagnosticWithoutSource -> emptyList()
                is CjDiagnosticWithParameters1<*> -> listOf(diagnostic.a)
                is CjDiagnosticWithParameters2<*, *> -> listOf(diagnostic.a, diagnostic.b)
                is CjDiagnosticWithParameters3<*, *, *> -> listOf(diagnostic.a, diagnostic.b, diagnostic.c)
                is CjDiagnosticWithParameters4<*, *, *, *> -> listOf(diagnostic.a, diagnostic.b, diagnostic.c, diagnostic.d)
            }
        val ranges = if (diagnostic is CjDiagnosticWithSource) diagnostic.textRanges else emptyList()
        return DiagnosticKey(
            diagnostic.factoryName,
            diagnostic.severity,
            file?.let { normalize(Path.of(it)) },
            ranges,
            diagnostic.firstRange,
            parameters,
            diagnostic.renderMessage(),
        )
    }

    private data class SourceInput(
        val path: Path,
        val text: String,
    ) {
        /** LF 字符串的独立坐标 oracle，不调用 parser snapshot 或 sourceFileLinesMapping。 */
        fun offset(
            line: Int,
            column: Int,
        ): Int {
            val lines = text.split('\n')
            require(line in 1..lines.size && column in 1..lines[line - 1].length + 1)
            return lines.take(line - 1).sumOf { it.length + 1 } + column - 1
        }
    }

    private data class Span(
        val line: Int,
        val column: Int,
        val endColumn: Int,
    )

    private data class NativeKey(
        val kind: String,
        val severity: String,
        val file: String,
        val span: Span?,
        val message: String,
    )

    private data class DiagnosticKey(
        val factory: String,
        val severity: Severity,
        val file: Path?,
        val ranges: List<TextRange>,
        val firstRange: TextRange,
        val parameters: List<Any?>,
        val message: String,
    )

    private data class MessageKey(
        val severity: CompilerMessageSeverity,
        val message: String,
        val file: Path?,
        val line: Int?,
        val column: Int?,
        val lineEnd: Int?,
        val columnEnd: Int?,
        val lineContent: String?,
    )

    private data class RecordedMessage(
        val severity: CompilerMessageSeverity,
        val message: String,
        val location: CompilerMessageSourceLocation?,
    )

    /** 保存完整接收记录；比对时只排除 INFO/LOGGING/OUTPUT，所有 warning/error 均保留。 */
    private class RecordingMessageCollector : MessageCollector {
        val entries = mutableListOf<RecordedMessage>()

        override fun clear() = entries.clear()

        override fun hasErrors(): Boolean = entries.any { it.severity.isError }

        override fun report(
            severity: CompilerMessageSeverity,
            message: String,
            location: CompilerMessageSourceLocation?,
        ) {
            entries += RecordedMessage(severity, message, location)
        }

        fun semanticKeys(): List<MessageKey> =
            entries.filter { it.severity.isError || it.severity.isWarning }.map {
                val location = it.location
                MessageKey(
                    it.severity,
                    it.message,
                    location?.let { source -> normalize(Path.of(source.path)) },
                    location?.line,
                    location?.column,
                    location?.lineEnd,
                    location?.columnEnd,
                    location?.lineContent,
                )
            }
    }

    private enum class Kind(
        val nativeName: String,
        val factory: String,
    ) {
        U("sema_undefined_variable", "CFIR_UNDEFINED_VARIABLE"),
        I("sema_used_before_initialization", "CFIR_USED_BEFORE_INITIALIZATION"),
        G("sema_global_var_used_before_initialization", "CFIR_GLOBAL_VAR_USED_BEFORE_INITIALIZATION"),
    }

    private data class ExpectedDiagnostic(
        val kind: Kind,
        val used: String,
        val owner: String?,
        val file: String,
        val nativeSpan: Span,
        val referenceColumn: Int,
    ) {
        val message: String get() =
            when (kind) {
                Kind.U -> "variable '$used' is used before being defined"
                Kind.I -> "variable '$used' is used before initialization"
                Kind.G -> "global/static variable '$used' is used before initialization during initializing '${checkNotNull(owner)}'"
            }
        val frontendSpan: Span get() =
            Span(
                nativeSpan.line,
                referenceColumn,
                referenceColumn + if (kind == Kind.G) 1 else used.length,
            )

        fun nativeKey(): NativeKey = NativeKey(kind.nativeName, "error", file, nativeSpan, message)

        fun frontendKey(inputs: Map<String, SourceInput>): DiagnosticKey {
            val input = inputs.getValue(file)
            val start = input.offset(frontendSpan.line, referenceColumn)
            assertEquals(used, input.text.substring(start, start + used.length), "独立引用名定位：$this")
            val nativeStart = input.offset(nativeSpan.line, nativeSpan.column)
            val nativeEnd = input.offset(nativeSpan.line, nativeSpan.endColumn)
            val nativeToken = if (kind == Kind.I && nativeSpan.column != referenceColumn) "Holder.$used" else used
            assertTrue(input.text.startsWith(nativeToken, nativeStart))
            assertEquals(if (kind == Kind.U) used else nativeToken.take(1), input.text.substring(nativeStart, nativeEnd))
            val parameters =
                when (kind) {
                    Kind.U -> listOf(Name.identifier(used))
                    Kind.I -> listOf(Name.identifier(used))
                    Kind.G -> listOf(Name.identifier(used), Name.identifier(checkNotNull(owner)))
                }
            val range = TextRange(start, input.offset(frontendSpan.line, frontendSpan.endColumn))
            return DiagnosticKey(
                kind.factory,
                Severity.ERROR,
                input.path,
                listOf(range),
                range,
                parameters,
                message,
            )
        }

        fun messageKey(inputs: Map<String, SourceInput>): MessageKey {
            val input = inputs.getValue(file)
            return MessageKey(
                CompilerMessageSeverity.ERROR,
                message,
                input.path,
                frontendSpan.line,
                frontendSpan.column,
                frontendSpan.line,
                frontendSpan.endColumn,
                input.text.split('\n')[frontendSpan.line - 1],
            )
        }
    }

    private data class Fixture(
        val id: String,
        val sourceNames: List<String>,
        val holderFile: String?,
        val diagnostics: List<ExpectedDiagnostic>,
        val backendOnlyCycle: Boolean = false,
    ) {
        val packageName: String get() = "forward${id.take(2)}"
    }

    companion object {
        private val ROOT =
            normalize(
                Path
                    .of(checkNotNull(System.getProperty("cangjie.test.project.root")))
                    .resolve("validation/cjmp-resume-20261205/forward-initialization/native"),
            )

        private fun normalize(path: Path): Path = path.toAbsolutePath().normalize()

        private fun fileName(path: String): String = path.replace('\\', '/').substringAfterLast('/')

        private fun JsonObject.string(name: String): String = get(name).asString

        private fun JsonObject.integer(name: String): Int = get(name).asInt

        private fun sha256(bytes: ByteArray): String =
            MessageDigest
                .getInstance("SHA-256")
                .digest(bytes)
                .joinToString("") { "%02X".format(it.toInt() and 0xff) }

        private fun <T> multiset(values: List<T>): Map<T, Int> = values.groupingBy { it }.eachCount()

        private fun u(
            file: String,
            line: Int,
            column: Int,
            used: String,
        ): ExpectedDiagnostic = ExpectedDiagnostic(Kind.U, used, null, file, Span(line, column, column + used.length), column)

        private fun i(
            file: String,
            line: Int,
            nativeColumn: Int,
            referenceColumn: Int,
            used: String,
        ): ExpectedDiagnostic = ExpectedDiagnostic(Kind.I, used, null, file, Span(line, nativeColumn, nativeColumn + 1), referenceColumn)

        private fun g(
            file: String,
            line: Int,
            column: Int,
            used: String,
            owner: String,
        ): ExpectedDiagnostic = ExpectedDiagnostic(Kind.G, used, owner, file, Span(line, column, column + 1), column)

        private val FIXTURES =
            listOf(
                Fixture(
                    "01-same-file-direct",
                    listOf("a.cj"),
                    "a.cj",
                    listOf(
                        u("a.cj", 3, 20, "second"),
                        i("a.cj", 7, 38, 45, "second"),
                        g("a.cj", 3, 20, "second", "first"),
                        g("a.cj", 7, 45, "second", "first"),
                    ),
                ),
                Fixture(
                    "02-function-reference",
                    listOf("a.cj"),
                    null,
                    listOf(
                        g("a.cj", 6, 12, "second", "first"),
                        g("a.cj", 11, 12, "fourth", "storedFunction"),
                    ),
                ),
                Fixture("03-cross-file-dag", listOf("a.cj", "b.cj"), "b.cj", emptyList()),
                Fixture(
                    "04-pure-cross-cycle",
                    listOf("a.cj", "b.cj"),
                    "b.cj",
                    listOf(
                        i("b.cj", 4, 38, 38, "left"),
                    ),
                ),
                Fixture("05-order-edge-cycle", listOf("a.cj", "b.cj"), null, emptyList(), backendOnlyCycle = true),
                Fixture(
                    "06-same-file-suppresses-cycle",
                    listOf("a.cj", "b.cj"),
                    null,
                    listOf(
                        u("a.cj", 3, 20, "second"),
                        g("a.cj", 3, 20, "second", "first"),
                    ),
                ),
                Fixture(
                    "07-immediate-lambda",
                    listOf("a.cj"),
                    "a.cj",
                    listOf(
                        u("a.cj", 3, 30, "later"),
                        i("a.cj", 7, 48, 55, "later"),
                        u("a.cj", 11, 38, "last"),
                        g("a.cj", 3, 30, "later", "immediate"),
                        g("a.cj", 7, 55, "later", "immediate"),
                        g("a.cj", 11, 38, "last", "viaArgument"),
                    ),
                ),
                Fixture(
                    "08-stored-lambda-write-target",
                    listOf("a.cj"),
                    "a.cj",
                    listOf(
                        u("a.cj", 3, 32, "later"),
                        i("a.cj", 20, 50, 57, "later"),
                    ),
                ),
            )

        @JvmStatic
        fun sourceCases(): Stream<Arguments> =
            FIXTURES
                .flatMap { fixture ->
                    listOf(false, true).map { lightTree -> Arguments.of(fixture.id, lightTree) }
                }.stream()
    }
}
