package org.cangnova.cangjie.lsp.server

import org.cangnova.cangjie.lsp.analysis.CangjieLspDiagnosticData
import org.cangnova.cangjie.lsp.framework.AbstractLspIntegrationTest
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.eclipse.lsp4j.Diagnostic
import org.eclipse.lsp4j.DiagnosticSeverity
import org.eclipse.lsp4j.DiagnosticTag
import org.eclipse.lsp4j.Position
import org.eclipse.lsp4j.PublishDiagnosticsParams
import org.eclipse.lsp4j.Range
import org.eclipse.lsp4j.TextDocumentIdentifier
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 诊断报告覆盖矩阵：字段完整性、严重级别、诊断码族、push/pull 一致性与空文档。
 *
 * 既有用例主要验证「错误落在正确行」；这里补齐客户端实际消费的字段
 * （severity/source/code/message/range/data）与多诊断类型。
 */
class CangjieRealSemanticsDiagnosticsCoverageTest : AbstractLspIntegrationTest() {
    override val autoCreateDefaultSession: Boolean = false

    /**
     * 类型错误诊断必须带完整字段，且 data 携带可解析的稳定身份。
     */
    @Test
    fun `error diagnostic carries severity source code message range and stable data`() {
        val source = "package sample.diag\nfunc f(): Int64 { return \"text\" }"
        withPullDiagnostics(source) { uri, text, diagnostics ->
            val diagnostic = diagnostics.singleOrNull { it.code?.left == "RETURN_TYPE_MISMATCH" }
            assertNotNull(diagnostic, "必须报告 RETURN_TYPE_MISMATCH，实际=${describe(diagnostics)}")
            diagnostic!!
            assertEquals(DiagnosticSeverity.Error, diagnostic.severity)
            assertEquals("cangjie", diagnostic.source)
            assertTrue(
                diagnostic.message.left
                    .orEmpty()
                    .contains("expected 'Int64'") &&
                    diagnostic.message.left
                        .orEmpty()
                        .contains("String"),
                "消息应说明期望/实际类型，实际=${diagnostic.message.left}",
            )
            val doc = LspTextDocument(uri, "cangjie", 1, text)
            val textOffset = text.indexOf("\"text\"")
            assertEquals(doc.positionAt(textOffset), diagnostic.range.start, "诊断起点应落在字面量")
            assertEquals(doc.positionAt(textOffset + "\"text\"".length), diagnostic.range.end, "诊断终点应覆盖字面量")

            val data = CangjieLspDiagnosticData.parse(diagnostic.data)
            assertNotNull(data, "诊断 data 必须可解析，实际=${diagnostic.data}")
            data!!
            assertEquals(uri, data.documentUri)
            assertEquals(1, data.documentVersion)
            assertEquals("RETURN_TYPE_MISMATCH", data.factoryName)
            assertEquals("ERROR", data.severityName)
            assertTrue(data.psiStartOffset >= 0 && data.psiEndOffset > data.psiStartOffset, "PSI offset 区间无效：$data")
        }
    }

    /**
     * 警告级别（未使用变量）必须保持 Warning 与独立诊断码。
     */
    @Test
    fun `warning diagnostic maps severity code and message`() {
        val source = "package sample.diag\nfunc f(): Int64 { let unused = 1; return 2 }"
        withPullDiagnostics(source) { _, _, diagnostics ->
            val warning = diagnostics.singleOrNull { it.code?.left == "UNUSED_VARIABLE" }
            assertNotNull(warning, "必须报告 UNUSED_VARIABLE，实际=${describe(diagnostics)}")
            warning!!
            assertEquals(DiagnosticSeverity.Warning, warning.severity)
            assertEquals("cangjie", warning.source)
            assertTrue(
                warning.message.left
                    .orEmpty()
                    .contains("unused variable"),
                "消息=${warning.message.left}",
            )
            val data = CangjieLspDiagnosticData.parse(warning.data)
            assertEquals("WARNING", data?.severityName, "data 中严重级别应为 WARNING")
        }
    }

    /**
     * 语法错误必须以独立诊断码上报，而不是静默通过。
     */
    @Test
    fun `syntax error surfaces with code and message`() {
        val source = "package sample.diag\nfunc f(): Int64 { return 1"
        withPullDiagnostics(source) { _, _, diagnostics ->
            val syntax = diagnostics.firstOrNull { it.code?.left == "SYNTAX_ERROR" }
            assertNotNull(syntax, "缺少右括号时必须报告 SYNTAX_ERROR，实际=${describe(diagnostics)}")
            syntax!!
            assertEquals(DiagnosticSeverity.Error, syntax.severity)
            assertEquals("cangjie", syntax.source)
            assertTrue(
                syntax.message.left
                    .orEmpty()
                    .contains("Expecting"),
                "消息=${syntax.message.left}",
            )
            assertEquals(syntax.range.start, syntax.range.end, "缺失 token 诊断应为点范围，实际=${syntax.range}")
        }
    }

    /**
     * 缺失成员与未穷尽 match 各自保持独立诊断码与精确范围。
     */
    @Test
    fun `missing member and non exhaustive match keep distinct codes and ranges`() {
        val missingMemberSource =
            """
            package sample.diag
            class C { func a(): Int64 { return 1 } }
            func f(box: C): Int64 { return box.missing() }
            """.trimIndent()
        withPullDiagnostics(missingMemberSource) { uri, text, diagnostics ->
            val notMember = diagnostics.singleOrNull { it.code?.left == "NOT_MEMBER_OF" }
            assertNotNull(notMember, "必须报告 NOT_MEMBER_OF，实际=${describe(diagnostics)}")
            notMember!!
            assertTrue(
                notMember.message.left
                    .orEmpty()
                    .contains("missing"),
                "消息=${notMember.message.left}",
            )
            val doc = LspTextDocument(uri, "cangjie", 1, text)
            val missingOffset = text.indexOf("missing")
            assertEquals(doc.positionAt(missingOffset), notMember.range.start)
            assertEquals(doc.positionAt(missingOffset + "missing".length), notMember.range.end)
            assertEquals(DiagnosticSeverity.Error, notMember.severity)
        }

        val nonExhaustiveSource =
            """
            package sample.diag
            enum Color { | Red | Green }
            func pick(c: Color): Int64 {
                match (c) {
                    case Red => 1
                }
            }
            """.trimIndent()
        withPullDiagnostics(nonExhaustiveSource) { _, _, diagnostics ->
            val nonExhaustive = diagnostics.singleOrNull { it.code?.left == "NON_EXHAUSTIVE_MATCH" }
            assertNotNull(nonExhaustive, "必须报告 NON_EXHAUSTIVE_MATCH，实际=${describe(diagnostics)}")
            nonExhaustive!!
            assertTrue(
                nonExhaustive.message.left
                    .orEmpty()
                    .contains("Green"),
                "消息应列出缺失分支，实际=${nonExhaustive.message.left}",
            )
            assertEquals(DiagnosticSeverity.Error, nonExhaustive.severity)
        }
    }

    /**
     * 同一文档的 push 通知与 pull 报告必须给出同一组诊断。
     */
    @Test
    fun `push and pull diagnostics agree for the same document`() {
        val source = "package sample.diag\nfunc f(): Int64 { let unused = 1; return \"text\" }"
        LspWorkspaceFixtureBuilder().source("main.cj", source).build().use { fixture ->
            createSession(fixture.initializeParams()).use { session ->
                val uri = fixture.uri("src/main.cj")
                session.openDocument(uri, fixture.text("src/main.cj"))
                val published: PublishDiagnosticsParams =
                    session.awaitPublishedDiagnostics(uri) { params ->
                        params.diagnostics.any { it.code?.left == "RETURN_TYPE_MISMATCH" } &&
                            params.diagnostics.any { it.code?.left == "UNUSED_VARIABLE" }
                    }
                val pull =
                    session
                        .documentDiagnostic(session.documentDiagnosticParams(uri))
                        .relatedFullDocumentDiagnosticReport.items

                assertEquals(
                    published.diagnostics.map(::view).toSet(),
                    pull.map(::view).toSet(),
                    "push 与 pull 诊断集合不一致；push=${describe(published.diagnostics)} pull=${describe(pull)}",
                )
            }
        }
    }

    /**
     * 空文档不产生诊断，避免新建文件即红。
     */
    @Test
    fun `empty document reports no diagnostics`() {
        withPullDiagnostics("") { _, _, diagnostics ->
            assertTrue(diagnostics.isEmpty(), "空文档不应有诊断，实际=${describe(diagnostics)}")
        }
    }

    /**
     * 多个未解析引用各自报告且按文档顺序排列，范围不重复。
     */
    @Test
    fun `multiple diagnostics are ordered and distinct`() {
        val source = "package sample.diag\nfunc f(): Int64 { return missingA() + missingB() }"
        withPullDiagnostics(source) { _, _, diagnostics ->
            val unresolved = diagnostics.filter { it.code?.left == "UNRESOLVED_REFERENCE" }
            assertEquals(2, unresolved.size, "两个未解析引用都应报告，实际=${describe(diagnostics)}")
            val starts = unresolved.map { it.range.start.line to it.range.start.character }
            assertEquals(starts.sortedWith(compareBy({ it.first }, { it.second })), starts, "诊断应按文档位置排序")
            assertEquals(starts.toSet().size, starts.size, "诊断范围不得重复：$starts")
            assertTrue(
                unresolved[0].range.end.character == unresolved[0].range.start.character + "missingA".length,
                "第一个诊断范围应覆盖 missingA，实际=${unresolved[0].range}",
            )
        }
    }

    /**
     * CRLF 文档的诊断坐标必须按客户端原始行文本换算，不能因规范化偏移错行。
     */
    @Test
    fun `crlf document keeps diagnostic ranges on client coordinates`() {
        val source = "package sample.diag\r\nfunc f(): Int64 {\r\n    return \"text\"\r\n}\r\n"
        withPullDiagnostics(source) { uri, text, diagnostics ->
            val diagnostic = diagnostics.singleOrNull { it.code?.left == "RETURN_TYPE_MISMATCH" }
            assertNotNull(diagnostic, "必须报告 RETURN_TYPE_MISMATCH，实际=${describe(diagnostics)}")
            val doc = LspTextDocument(uri, "cangjie", 1, text)
            val offset = text.indexOf("\"text\"")
            assertEquals(Position(2, 11), diagnostic!!.range.start, "CRLF 文档错误行应为第 3 行（0 基 2）")
            assertEquals(doc.positionAt(offset), diagnostic.range.start)
            assertEquals(doc.positionAt(offset + "\"text\"".length), diagnostic.range.end)
        }
    }

    /**
     * 警告族：未使用 import 与弃用调用必须保持 Warning 级别与独立诊断码。
     */
    @Test
    fun `unused import and deprecated usage are warnings`() {
        val deprecated =
            """
            package sample.diag
            @Deprecated[message: "old"]
            func oldTwice(v: Int64): Int64 { return v * 2 }
            func use(): Int64 { return oldTwice(1) }
            """.trimIndent()
        withPullDiagnostics(deprecated) { _, _, diagnostics ->
            val warning = diagnostics.singleOrNull { it.code?.left == "DEPRECATED_WARNING" }
            assertNotNull(warning, "必须报告 DEPRECATED_WARNING，实际=${describe(diagnostics)}")
            assertEquals(DiagnosticSeverity.Warning, warning!!.severity)
            assertTrue(
                warning.message.left
                    .orEmpty()
                    .contains("deprecated"),
                "消息=${warning.message.left}",
            )
            assertTrue(warning.data != null, "弃用诊断应携带可解析 data")
            assertEquals(
                listOf(DiagnosticTag.Deprecated),
                warning.tags,
                "弃用使用点应带 LSP Deprecated 标签",
            )
        }

        val lib = "package sample.lib\npublic func helper(): Int64 { return 1 }"
        val unusedImport = "package sample.app\nimport sample.lib.helper\nfunc use(): Int64 { return 1 }"
        val fixture =
            LspWorkspaceFixtureBuilder()
                .source("lib.cj", lib)
                .source("main.cj", unusedImport)
                .build()
        fixture.use {
            createSession(fixture.initializeParams()).use { session ->
                val uri = fixture.uri("src/main.cj")
                session.openDocument(uri, fixture.text("src/main.cj"))
                val diagnostics =
                    session
                        .documentDiagnostic(session.documentDiagnosticParams(uri))
                        .relatedFullDocumentDiagnosticReport.items
                val warning = diagnostics.singleOrNull { it.code?.left == "UNUSED_IMPORT" }
                assertNotNull(warning, "必须报告 UNUSED_IMPORT，实际=${describe(diagnostics)}")
                assertEquals(DiagnosticSeverity.Warning, warning!!.severity)
                assertEquals("cangjie", warning.source)
                val data = CangjieLspDiagnosticData.parse(warning.data)
                assertEquals("WARNING", data?.severityName, "data 中严重级别应为 WARNING")
                assertTrue(warning.tags.isNullOrEmpty(), "普通警告不应带 Deprecated 标签：${warning.tags}")
            }
        }
    }

    /**
     * 错误族：类型不匹配、字面量转换、修饰符冲突、重载冲突、import 未解析都要保持独立诊断码。
     */
    @Test
    fun `additional error codes map distinct diagnostics`() {
        val cases =
            listOf(
                Triple("package sample.diag\nfunc f(): Int64 { let x: Int64 = \"text\"; return 1 }", "TYPE_MISMATCH", "inferred type is"),
                Triple("package sample.diag\nfunc f(): Int64 { return 1.5 }", "CANNOT_CONVERT_LITERAL", "cannot convert"),
                Triple(
                    "package sample.diag\nprivate public func f(): Int64 { return 1 }",
                    "INCOMPATIBLE_MODIFIERS",
                    "Incompatible modifiers",
                ),
                Triple(
                    "package sample.diag\nfunc f(): Int64 { return 1 }\nfunc f(): Int64 { return 2 }",
                    "CONFLICTING_OVERLOADS",
                    "Conflicting overloads",
                ),
                Triple("package sample.diag\nfunc f(): Int64 { let x = 1 }", "TYPE_MISMATCH", "Unit"),
            )
        cases.forEach { (source, expectedCode, messagePart) ->
            withPullDiagnostics(source) { _, _, diagnostics ->
                val diagnostic = diagnostics.firstOrNull { it.code?.left == expectedCode }
                assertNotNull(diagnostic, "缺少 $expectedCode，实际=${describe(diagnostics)}")
                diagnostic!!
                assertEquals(DiagnosticSeverity.Error, diagnostic.severity, "$expectedCode 应为 Error")
                assertEquals("cangjie", diagnostic.source)
                assertTrue(
                    diagnostic.message.left
                        .orEmpty()
                        .contains(messagePart),
                    "$expectedCode 消息应包含 `$messagePart`，实际=${diagnostic.message.left}",
                )
            }
        }

        val lib = "package sample.lib\npublic func helper(): Int64 { return 1 }"
        val unresolvedImport = "package sample.app\nimport sample.lib.Missing\nfunc use(): Int64 { return 1 }"
        val fixture =
            LspWorkspaceFixtureBuilder()
                .source("lib.cj", lib)
                .source("main.cj", unresolvedImport)
                .build()
        fixture.use {
            createSession(fixture.initializeParams()).use { session ->
                val uri = fixture.uri("src/main.cj")
                session.openDocument(uri, fixture.text("src/main.cj"))
                val diagnostics =
                    session
                        .documentDiagnostic(session.documentDiagnosticParams(uri))
                        .relatedFullDocumentDiagnosticReport.items
                val diagnostic = diagnostics.singleOrNull { it.code?.left == "UNRESOLVED_IMPORT" }
                assertNotNull(diagnostic, "必须报告 UNRESOLVED_IMPORT，实际=${describe(diagnostics)}")
                assertEquals(DiagnosticSeverity.Error, diagnostic!!.severity)
                assertTrue(
                    diagnostic.message.left
                        .orEmpty()
                        .contains("Missing"),
                    "消息=${diagnostic.message.left}",
                )
            }
        }
    }

    /**
     * 命名参数缺失前缀：诊断必须落在实参上并给出缺失前缀的说明。
     */
    @Test
    fun `missing named argument prefix points at the argument`() {
        val source =
            """
            package sample.diag
            func build(name!: String): Int64 { return 1 }
            func use(): Int64 { return build("x") }
            """.trimIndent()
        withPullDiagnostics(source) { uri, text, diagnostics ->
            val diagnostic = diagnostics.singleOrNull { it.code?.left == "NEED_NAMED_ARGUMENT" }
            assertNotNull(diagnostic, "必须报告 NEED_NAMED_ARGUMENT，实际=${describe(diagnostics)}")
            diagnostic!!
            assertEquals(DiagnosticSeverity.Error, diagnostic.severity)
            assertTrue(
                diagnostic.message.left
                    .orEmpty()
                    .contains("name"),
                "消息应指出缺失前缀的参数名 name，实际=${diagnostic.message.left}",
            )
            val doc = LspTextDocument(uri, "cangjie", 1, text)
            val argument = text.indexOf("\"x\"")
            assertEquals(doc.positionAt(argument), diagnostic.range.start, "诊断起点应落在实参")
            assertEquals(doc.positionAt(argument + "\"x\"".length), diagnostic.range.end, "诊断终点应覆盖实参")
        }
    }

    /**
     * 未使用变量警告：范围必须精确覆盖声明名，data 中严重级别为 WARNING。
     */
    @Test
    fun `unused variable warning covers the declaration name`() {
        val source = "package sample.diag\nfunc use(): Int64 { let unused = 1; return 2 }"
        withPullDiagnostics(source) { uri, text, diagnostics ->
            val diagnostic = diagnostics.singleOrNull { it.code?.left == "UNUSED_VARIABLE" }
            assertNotNull(diagnostic, "必须报告 UNUSED_VARIABLE，实际=${describe(diagnostics)}")
            diagnostic!!
            assertEquals(DiagnosticSeverity.Warning, diagnostic.severity)
            assertEquals("cangjie", diagnostic.source)
            val doc = LspTextDocument(uri, "cangjie", 1, text)
            val nameOffset = text.indexOf("unused")
            assertEquals(doc.positionAt(nameOffset), diagnostic.range.start, "警告起点应落在变量名")
            assertEquals(
                doc.positionAt(nameOffset + "unused".length),
                diagnostic.range.end,
                "警告终点应覆盖变量名",
            )
            val data = CangjieLspDiagnosticData.parse(diagnostic.data)
            assertNotNull(data, "警告 data 必须可解析，实际=${diagnostic.data}")
            assertEquals("WARNING", data!!.severityName)
            assertEquals("UNUSED_VARIABLE", data.factoryName)
        }
    }

    // ---------------------------------------------------------------- 夹具与断言辅助

    /**
     * 打开单文件工作区并取 pull 诊断。
     */
    private inline fun withPullDiagnostics(
        source: String,
        block: (uri: String, text: String, diagnostics: List<Diagnostic>) -> Unit,
    ) {
        LspWorkspaceFixtureBuilder().source("main.cj", source).build().use { fixture ->
            createSession(fixture.initializeParams()).use { session ->
                val uri = fixture.uri("src/main.cj")
                val text = fixture.text("src/main.cj")
                session.openDocument(uri, text)
                val diagnostics =
                    session
                        .documentDiagnostic(session.documentDiagnosticParams(uri))
                        .relatedFullDocumentDiagnosticReport.items
                block(uri, text, diagnostics)
            }
        }
    }

    /**
     * 诊断归一化视图，用于 push/pull 对比。
     */
    private fun view(diagnostic: Diagnostic): String =
        listOf(
            diagnostic.range.start.line,
            diagnostic.range.start.character,
            diagnostic.range.end.line,
            diagnostic.range.end.character,
            diagnostic.severity,
            diagnostic.code?.left,
            diagnostic.source,
            diagnostic.message.left,
        ).joinToString("|")

    /**
     * 可读诊断列表，失败时定位缺失项。
     */
    private fun describe(diagnostics: List<Diagnostic>): List<String> =
        diagnostics.map { "${it.code?.left}@${it.range.start.line}:${it.range.start.character} ${it.message.left}" }

    /**
     * 构造点范围（供范围断言复用）。
     */
    @Suppress("unused")
    private fun point(
        line: Int,
        character: Int,
    ): Range = Range(Position(line, character), Position(line, character))
}
