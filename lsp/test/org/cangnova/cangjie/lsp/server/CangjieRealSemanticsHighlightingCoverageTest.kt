package org.cangnova.cangjie.lsp.server

import org.cangnova.cangjie.lsp.framework.AbstractLspIntegrationTest
import org.cangnova.cangjie.lsp.framework.LspIntegrationTestSession
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixture
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.eclipse.lsp4j.DocumentHighlightKind
import org.eclipse.lsp4j.DocumentHighlightParams
import org.eclipse.lsp4j.Position
import org.eclipse.lsp4j.Range
import org.eclipse.lsp4j.ReferenceContext
import org.eclipse.lsp4j.ReferenceParams
import org.eclipse.lsp4j.SemanticTokensParams
import org.eclipse.lsp4j.TextDocumentIdentifier
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 高亮覆盖矩阵：语义 token 的完整类别/修饰符与 documentHighlight 的多符号种类。
 *
 * 既有用例覆盖了多数分析型 token，本类补齐词法类别（keyword/comment/string/number）、
 * 声明类别（enum/enumMember/typeParameter）与文档/可变/自定义属性修饰符，
 * 并把 documentHighlight 从字段扩展到局部变量、形参、方法、类、顶层函数。
 */
class CangjieRealSemanticsHighlightingCoverageTest : AbstractLspIntegrationTest() {
    override val autoCreateDefaultSession: Boolean = false

    /**
     * 词法 token 与声明 token 必须映射到对应语义类别，不能退化为空或统一类型。
     */
    @Test
    fun `semantic tokens cover lexical and declaration categories`() {
        withFixture("editorCoverage/highlighting.cj") { fixture, session ->
            val uri = fixture.uri("src/highlighting.cj")
            val text = fixture.text("src/highlighting.cj")
            session.openDocument(uri, text)
            val decoded = decode(session, uri, text)

            assertToken(decoded, "keyword", "package")
            assertToken(decoded, "keyword", "func")
            assertComment(decoded, "line comment")
            assertComment(decoded, "Doc comment.")
            assertToken(decoded, "string", "changed")
            assertToken(decoded, "number", "42")
            assertToken(decoded, "operator", "=")
            assertToken(decoded, "enum", "Color")
            assertToken(decoded, "enumMember", "Red")
            assertToken(decoded, "typeParameter", "T")
            assertToken(decoded, "class", "Base")
            assertToken(decoded, "struct", "Point")
            assertToken(decoded, "interface", "Named")
            assertToken(decoded, "function", "generic")
            assertToken(decoded, "method", "name")
            assertToken(decoded, "variable", "count")
            assertToken(decoded, "property", "label")
            assertToken(decoded, "parameter", "value")
        }
    }

    /**
     * 文档注释、可变字段与自定义属性必须携带对应 LSP 修饰符。
     */
    @Test
    fun `semantic tokens carry documentation mutable and customProperty modifiers`() {
        withFixture("editorCoverage/highlighting.cj") { fixture, session ->
            val uri = fixture.uri("src/highlighting.cj")
            val text = fixture.text("src/highlighting.cj")
            session.openDocument(uri, text)
            val decoded = decode(session, uri, text)

            assertTrue(
                decoded.any { it.typeName == "comment" && it.text.contains("Doc comment.") && "documentation" in it.modifiers },
                "文档注释必须带 documentation 修饰符，实际=${decoded.filter { it.typeName == "comment" }}",
            )
            assertHasModifiers(decoded, "variable", "count", setOf("mutable", "field"))
            assertHasModifiers(decoded, "property", "label", setOf("mutable", "customProperty"))
            assertTrue(
                decoded.any { it.typeName == "property" && it.text == "label" && "customProperty" in it.modifiers },
                "属性引用应保留 customProperty 修饰符",
            )
        }
    }

    /**
     * 字段：声明与赋值是 Write，读取是 Read。
     */
    @Test
    fun `field highlight distinguishes declaration assignment and reads`() {
        withFixture("editorCoverage/highlights.cj") { fixture, session ->
            val uri = fixture.uri("src/highlights.cj")
            val text = fixture.text("src/highlights.cj")
            session.openDocument(uri, text)
            val position = positionOf(text, "var field", "var ".length)

            val highlights = session.documentHighlight(DocumentHighlightParams(TextDocumentIdentifier(uri), position))

            assertEquals(4, highlights.size, "字段应有声明、赋值与两处读取，实际 $highlights")
            assertEquals(2, highlights.count { it.kind == DocumentHighlightKind.Write }, "声明与赋值应为 Write，实际 $highlights")
            assertEquals(2, highlights.count { it.kind == DocumentHighlightKind.Read }, "两处读取应为 Read，实际 $highlights")
        }
    }

    /**
     * 局部变量：声明是 Write，读取是 Read，全部范围都落在该标识符上。
     */
    @Test
    fun `local variable highlight distinguishes declaration and read`() {
        withFixture("editorCoverage/highlights.cj") { fixture, session ->
            val uri = fixture.uri("src/highlights.cj")
            val text = fixture.text("src/highlights.cj")
            session.openDocument(uri, text)
            val position = positionOf(text, "let local", "let ".length)

            val highlights = session.documentHighlight(DocumentHighlightParams(TextDocumentIdentifier(uri), position))

            assertEquals(2, highlights.size, "局部变量应有声明与读取，实际 $highlights")
            assertEquals(1, highlights.count { it.kind == DocumentHighlightKind.Write })
            assertEquals(1, highlights.count { it.kind == DocumentHighlightKind.Read })
            assertTrue(highlights.all { rangeText(text, it.range) == "local" }, "高亮范围必须紧贴 local，实际 $highlights")
        }
    }

    /**
     * 形参：声明是 Write，使用是 Read。
     */
    @Test
    fun `parameter highlight distinguishes declaration and use`() {
        withFixture("editorCoverage/highlights.cj") { fixture, session ->
            val uri = fixture.uri("src/highlights.cj")
            val text = fixture.text("src/highlights.cj")
            session.openDocument(uri, text)
            val position = positionOf(text, "value: Int64", 0)

            val highlights = session.documentHighlight(DocumentHighlightParams(TextDocumentIdentifier(uri), position))

            assertEquals(2, highlights.size, "形参应有声明与使用，实际 $highlights")
            assertEquals(1, highlights.count { it.kind == DocumentHighlightKind.Write })
            assertEquals(1, highlights.count { it.kind == DocumentHighlightKind.Read })
            assertTrue(highlights.all { rangeText(text, it.range) == "value" }, "高亮范围必须紧贴 value，实际 $highlights")
        }
    }

    /**
     * 方法与类：声明是 Write，引用/调用点是 Read。
     */
    @Test
    fun `method and class highlight include declaration and references`() {
        withFixture("editorCoverage/highlights.cj") { fixture, session ->
            val uri = fixture.uri("src/highlights.cj")
            val text = fixture.text("src/highlights.cj")
            session.openDocument(uri, text)

            val methodName = positionOf(text, "func update", "func ".length)
            val classType = positionOf(text, "box: Box", "box: ".length)
            val methodHighlights = session.documentHighlight(DocumentHighlightParams(TextDocumentIdentifier(uri), methodName))
            val classHighlights = session.documentHighlight(DocumentHighlightParams(TextDocumentIdentifier(uri), classType))

            assertEquals(2, methodHighlights.size, "方法应有声明与调用点，实际 $methodHighlights")
            assertTrue(methodHighlights.any { it.kind == DocumentHighlightKind.Write }, "方法声明应为 Write")
            assertTrue(methodHighlights.any { it.kind == DocumentHighlightKind.Read }, "方法调用应为 Read")

            assertEquals(2, classHighlights.size, "类应有声明与类型引用，实际 $classHighlights")
            assertTrue(classHighlights.any { it.kind == DocumentHighlightKind.Write }, "类声明应为 Write")
            assertTrue(classHighlights.any { it.kind == DocumentHighlightKind.Read }, "类类型引用应为 Read")
            assertTrue(classHighlights.all { rangeText(text, it.range) == "Box" }, "类高亮范围必须紧贴 Box")
        }
    }

    /**
     * 属性、枚举、枚举项、类型别名、接口与泛型函数的声明/引用必须全部高亮，并区分 Read/Write。
     */
    @Test
    fun `document highlights cover properties enums aliases interfaces and functions`() {
        withFixture("editorCoverage/highlighting.cj") { fixture, session ->
            val uri = fixture.uri("src/highlighting.cj")
            val text = fixture.text("src/highlighting.cj")
            session.openDocument(uri, text)

            data class Expectation(
                val label: String,
                val token: String,
                val delta: Int,
                val text: String,
                val size: Int,
            )

            val expectations =
                listOf(
                    Expectation("property", "mut prop label", "mut prop ".length, "label", 3),
                    Expectation("enum", "enum Color", "enum ".length, "Color", 2),
                    Expectation("enumMember", "| Red", 2, "Red", 2),
                    Expectation("typeAlias", "type Alias", "type ".length, "Alias", 2),
                    Expectation("interface", "interface Named", "interface ".length, "Named", 3),
                    Expectation("genericFunction", "func generic", "func ".length, "generic", 2),
                )
            expectations.forEach { expectation ->
                val position = positionOf(text, expectation.token, expectation.delta)
                val highlights =
                    session.documentHighlight(
                        DocumentHighlightParams(TextDocumentIdentifier(uri), position),
                    )
                assertEquals(
                    expectation.size,
                    highlights.size,
                    "${expectation.label} 高亮数量不符：$highlights",
                )
                assertTrue(
                    highlights.any { it.kind == DocumentHighlightKind.Write },
                    "${expectation.label} 必须包含声明 Write：$highlights",
                )
                assertTrue(
                    highlights.any { it.kind == DocumentHighlightKind.Read },
                    "${expectation.label} 必须包含引用 Read：$highlights",
                )
                assertTrue(
                    highlights.all { rangeText(text, it.range) == expectation.text },
                    "${expectation.label} 高亮范围必须紧贴 `${expectation.text}`：$highlights",
                )
            }
        }
    }

    /**
     * struct 声明与构造引用应互相关联：在声明处请求高亮必须同时返回声明与 `Point()` 引用。
     */
    @Test
    fun `struct declaration highlight links constructor reference`() {
        withFixture("editorCoverage/highlighting.cj") { fixture, session ->
            val uri = fixture.uri("src/highlighting.cj")
            val text = fixture.text("src/highlighting.cj")
            session.openDocument(uri, text)
            val position = positionOf(text, "struct Point", "struct ".length)

            val highlights = session.documentHighlight(DocumentHighlightParams(TextDocumentIdentifier(uri), position))

            assertEquals(2, highlights.size, "struct Point 应有声明与构造引用两处高亮，实际 $highlights")
            assertTrue(highlights.any { it.kind == DocumentHighlightKind.Write }, "声明应为 Write")
            assertTrue(highlights.any { it.kind == DocumentHighlightKind.Read }, "构造引用应为 Read")
        }
    }

    /**
     * 字符串插值、文档注释与未解析引用：嵌入表达式按变量着色，文档注释带 documentation，
     * 未解析标识符不得被伪装成已分类 token。
     */
    @Test
    fun `string interpolation doc comments and unresolved references are classified precisely`() {
        withFixture("editorCoverage/tokenEdge.cj") { fixture, session ->
            val uri = fixture.uri("src/tokenEdge.cj")
            val text = fixture.text("src/tokenEdge.cj")
            session.openDocument(uri, text)
            val decoded = decode(session, uri, text)

            // 文档注释必须带 documentation 修饰符。
            assertHasModifiers(decoded, "comment", "/**", setOf("documentation"))
            assertComment(decoded, "Doc comment for compute.")

            // 字符串字面量保持 string；插值表达式里的标识符必须按真实符号分类（此处 value 是形参）。
            val interpolationLine = text.lines().indexOfFirst { "hello" in it }
            assertTrue(interpolationLine >= 0, "夹具必须包含字符串插值行")
            assertTrue(
                decoded.any { it.line == interpolationLine && it.typeName == "string" && it.text.contains("hello") },
                "字符串字面量部分应保持 string：${decoded.filter { it.line == interpolationLine }}",
            )
            assertTrue(
                decoded.any {
                    it.line == interpolationLine && it.typeName == "parameter" && it.text == "value"
                },
                "插值表达式里的 value 应按其形参身份着色为 parameter：${decoded.filter { it.line == interpolationLine }}",
            )

            // 未解析引用：不得产生语义 token，且诊断必须指向它。
            assertTrue(
                decoded.none { it.text == "unknownName" },
                "未解析标识符不得被着色为已分类 token：${decoded.filter { it.text == "unknownName" }}",
            )
            val diagnostics =
                session
                    .documentDiagnostic(session.documentDiagnosticParams(uri))
                    .relatedFullDocumentDiagnosticReport.items
            val unresolved = diagnostics.singleOrNull { it.code?.left == "UNRESOLVED_REFERENCE" }
            assertTrue(unresolved != null, "必须报告 UNRESOLVED_REFERENCE，实际=${diagnostics.map { it.code?.left }}")
            assertTrue(
                unresolved!!
                    .message.left
                    .orEmpty()
                    .contains("unknownName"),
                "诊断消息应包含未解析标识符：${unresolved.message.left}",
            )
        }
    }

    /**
     * struct 声明与构造引用在 `textDocument/references` 中必须互相包含。
     */
    @Test
    fun `references link struct declaration and constructor use`() {
        withFixture("editorCoverage/highlighting.cj") { fixture, session ->
            val uri = fixture.uri("src/highlighting.cj")
            val text = fixture.text("src/highlighting.cj")
            session.openDocument(uri, text)

            val declarationPosition = positionOf(text, "struct Point", "struct ".length)
            val fromDeclaration =
                session.references(
                    ReferenceParams(
                        TextDocumentIdentifier(uri),
                        declarationPosition,
                        ReferenceContext(true),
                    ),
                )
            val constructorLine = text.lines().indexOfFirst { "Point()" in it }
            assertTrue(
                fromDeclaration.any { it.range.start.line == constructorLine },
                "从 struct 声明查引用必须包含 Point() 构造调用，实际=${fromDeclaration.map { it.range.start.line }}",
            )
            val declarationLine = text.lines().indexOfFirst { "struct Point" in it }
            assertTrue(
                fromDeclaration.any { it.range.start.line == declarationLine },
                "includeDeclaration=true 必须包含声明行，实际=${fromDeclaration.map { it.range.start.line }}",
            )

            val usePosition = positionOf(text, "Point()", 0)
            val fromUse =
                session.references(
                    ReferenceParams(TextDocumentIdentifier(uri), usePosition, ReferenceContext(true)),
                )
            assertTrue(
                fromUse.any { it.range.start.line == declarationLine },
                "从 Point() 查引用必须回到 struct 声明，实际=${fromUse.map { it.range.start.line }}",
            )
        }
    }

    // ---------------------------------------------------------------- 夹具与断言辅助

    /**
     * 打开 testData 单文件工作区并执行断言。
     */
    private inline fun withFixture(
        testDataPath: String,
        block: (LspWorkspaceFixture, LspIntegrationTestSession) -> Unit,
    ) {
        val fixture =
            LspWorkspaceFixtureBuilder()
                .sourceFromTestData(testDataPath.substringAfterLast('/'), testDataPath)
                .build()
        fixture.use {
            createSession(fixture.initializeParams()).use { session ->
                block(fixture, session)
            }
        }
    }

    /**
     * 解码当前文档的语义 token。
     */
    private fun decode(
        session: LspIntegrationTestSession,
        uri: String,
        text: String,
    ): List<DecodedToken> {
        val legend =
            requireNotNull(
                session
                    .initializeResult()
                    .capabilities.semanticTokensProvider
                    ?.legend,
            )
        val data = session.semanticTokensFull(SemanticTokensParams(TextDocumentIdentifier(uri))).data
        val lines = text.lines()
        var line = 0
        var start = 0
        return data.chunked(5).map { group ->
            line += group[0]
            start = if (group[0] == 0) start + group[1] else group[1]
            val source = lines.getOrElse(line) { "" }
            val tokenText =
                source.substring(
                    start.coerceIn(0, source.length),
                    (start + group[2]).coerceIn(0, source.length),
                )
            val modifiers = legend.tokenModifiers.filterIndexed { index, _ -> ((group[4] shr index) and 1) == 1 }
            DecodedToken(
                line = line,
                start = start,
                length = group[2],
                typeName = legend.tokenTypes[group[3]],
                modifiers = modifiers,
                text = tokenText,
            )
        }
    }

    /** 断言存在指定类型的 token 文本。 */
    private fun assertToken(
        decoded: List<DecodedToken>,
        type: String,
        text: String,
    ) {
        assertTrue(
            decoded.any { it.typeName == type && it.text == text },
            "缺少 $type 类型 token `$text`；候选=${decoded.filter { it.text == text }.map { it.typeName to it.modifiers }}",
        )
    }

    /** 注释 token 可能按词法片段切分，按包含关系断言。 */
    private fun assertComment(
        decoded: List<DecodedToken>,
        text: String,
    ) {
        assertTrue(
            decoded.any { it.typeName == "comment" && it.text.contains(text) },
            "缺少 comment token `$text`，实际注释=${decoded.filter { it.typeName == "comment" }.map { it.text }}",
        )
    }

    /** 断言指定文本的 token 同时具备全部修饰符。 */
    private fun assertHasModifiers(
        decoded: List<DecodedToken>,
        type: String,
        text: String,
        modifiers: Set<String>,
    ) {
        assertTrue(
            decoded.any { it.typeName == type && it.text == text && it.modifiers.containsAll(modifiers) },
            "`$text` 需要 $type + $modifiers，实际=${decoded.filter { it.text == text }.map { it.typeName to it.modifiers }}",
        )
    }

    /** 计算 token 首次出现位置（可加偏移）。 */
    private fun positionOf(
        text: String,
        token: String,
        delta: Int,
    ): Position {
        val offset = text.indexOf(token)
        check(offset >= 0) { "找不到 token `$token`" }
        return LspTextDocument("file:///highlight.cj", "cangjie", 1, text).positionAt(offset + delta)
    }

    /** 取范围覆盖的源文本。 */
    private fun rangeText(
        text: String,
        range: Range,
    ): String {
        val doc = LspTextDocument("file:///highlight.cj", "cangjie", 1, text)
        return text.substring(doc.offsetAt(range.start), doc.offsetAt(range.end))
    }

    /** 解码后的语义 token。 */
    private data class DecodedToken(
        val line: Int,
        val start: Int,
        val length: Int,
        val typeName: String,
        val modifiers: List<String>,
        val text: String,
    )
}
