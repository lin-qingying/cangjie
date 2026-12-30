package org.cangnova.cangjie.lsp.server

import org.cangnova.cangjie.lsp.framework.AbstractLspIntegrationTest
import org.cangnova.cangjie.lsp.framework.LspIntegrationTestSession
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixture
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.eclipse.lsp4j.DefinitionParams
import org.eclipse.lsp4j.DocumentSymbol
import org.eclipse.lsp4j.DocumentSymbolParams
import org.eclipse.lsp4j.HoverParams
import org.eclipse.lsp4j.Position
import org.eclipse.lsp4j.SymbolInformation
import org.eclipse.lsp4j.SymbolKind
import org.eclipse.lsp4j.TextDocumentIdentifier
import org.eclipse.lsp4j.jsonrpc.messages.Either
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 语法/语义矩阵：enum、struct、interface、class、extend、type alias、泛型、match 模式，
 * 以及 prop/operator/init/static/where 约束/带 payload 枚举/扩展方法等进阶构造。
 *
 * 验证这些构造在真实 Analysis 下：无诊断误报、定义跳转落到真实声明、hover 有内容、
 * 文档符号覆盖声明树。
 */
class CangjieRealSemanticsSyntaxMatrixTest : AbstractLspIntegrationTest() {
    override val autoCreateDefaultSession: Boolean = false

    /**
     * 合法语法矩阵不应产生任何错误诊断。
     */
    @Test
    fun `valid syntax matrix produces no error diagnostics`() {
        withFixture { fixture, session ->
            val uri = fixture.uri("src/syntaxMatrix.cj")
            val text = fixture.text("src/syntaxMatrix.cj")
            session.openDocument(uri, text)
            val diagnostics =
                session
                    .documentDiagnostic(session.documentDiagnosticParams(uri))
                    .relatedFullDocumentDiagnosticReport.items
                    .filter { it.severity == org.eclipse.lsp4j.DiagnosticSeverity.Error }

            assertTrue(
                diagnostics.isEmpty(),
                "合法语法矩阵不应有错误诊断，实际=${diagnostics.map { "${it.code?.left}:${it.message.left}" }}",
            )
        }
    }

    /**
     * 枚举项、扩展方法、泛型函数的定义跳转必须落在各自真实声明行。
     */
    @Test
    fun `definition resolves enum entries extension functions and generic calls`() {
        withFixture { fixture, session ->
            val uri = fixture.uri("src/syntaxMatrix.cj")
            val text = fixture.text("src/syntaxMatrix.cj")
            session.openDocument(uri, text)
            val doc = LspTextDocument(uri, "cangjie", 1, text)

            assertDefinitionAt(doc, session, uri, text, "Color.Red", "Color.".length, "| Red")
            assertDefinitionAt(doc, session, uri, text, "alias.sum()", "alias.".length, "func sum")
            assertDefinitionAt(doc, session, uri, text, "generic<Int64>", 0, "func generic")
            assertDefinitionAt(doc, session, uri, text, "matchColor(Color.Red)", 0, "func matchColor")
        }
    }

    /**
     * hover 必须描述扩展方法与枚举项，而不是空壳。
     */
    @Test
    fun `hover describes syntax matrix declarations`() {
        withFixture { fixture, session ->
            val uri = fixture.uri("src/syntaxMatrix.cj")
            val text = fixture.text("src/syntaxMatrix.cj")
            session.openDocument(uri, text)
            val doc = LspTextDocument(uri, "cangjie", 1, text)

            val sumPosition = doc.positionAt(text.indexOf("alias.sum()") + "alias.".length)
            val sumHover = session.hover(HoverParams(TextDocumentIdentifier(uri), sumPosition))
            val sumText = hoverText(sumHover)
            assertTrue(sumText.contains("sum"), "扩展方法 hover 应包含 sum，实际=$sumText")
            assertTrue(sumText.contains("Int64"), "扩展方法 hover 应包含返回类型 Int64，实际=$sumText")

            val enumPosition = doc.positionAt(text.indexOf("Color.Red") + "Color.".length)
            val enumHover = session.hover(HoverParams(TextDocumentIdentifier(uri), enumPosition))
            val enumText = hoverText(enumHover)
            assertTrue(enumText.contains("Red"), "枚举项 hover 应包含 Red，实际=$enumText")
        }
    }

    /**
     * 文档符号必须覆盖类型、接口、枚举与函数声明。
     */
    @Test
    fun `document symbols cover syntax matrix declarations`() {
        withFixture { fixture, session ->
            val uri = fixture.uri("src/syntaxMatrix.cj")
            val text = fixture.text("src/syntaxMatrix.cj")
            session.openDocument(uri, text)
            val symbols = session.documentSymbol(DocumentSymbolParams(TextDocumentIdentifier(uri)))
            val names = flattenNames(symbols)

            listOf("Color", "Point", "Shape", "Square", "generic", "matchColor", "use").forEach { expected ->
                assertTrue(names.contains(expected), "documentSymbol 缺少 $expected，实际=$names")
            }
            val point = findSymbol(symbols, "Point")
            assertNotNull(point, "必须包含 Point 符号，实际=$names")
            assertTrue(
                point!!.children.orEmpty().any { it.name == "x" } &&
                    point.children.orEmpty().any { it.name == "y" },
                "Point 子符号应包含 x/y，实际=${point.children.orEmpty().map { it.name }}",
            )
        }
    }

    /**
     * 进阶语法矩阵（prop/operator/init/static/where/enum payload/extend）不应产生错误诊断。
     */
    @Test
    fun `advanced syntax matrix produces no error diagnostics`() {
        withAdvancedFixture { fixture, session ->
            val uri = fixture.uri("src/syntaxAdvanced.cj")
            val text = fixture.text("src/syntaxAdvanced.cj")
            session.openDocument(uri, text)
            val diagnostics =
                session
                    .documentDiagnostic(session.documentDiagnosticParams(uri))
                    .relatedFullDocumentDiagnosticReport.items
                    .filter { it.severity == org.eclipse.lsp4j.DiagnosticSeverity.Error }

            assertTrue(
                diagnostics.isEmpty(),
                "进阶语法矩阵不应有错误诊断，实际=${diagnostics.map { "${it.code?.left}:${it.message.left}" }}",
            )
        }
    }

    /**
     * 运算符重载、静态方法、属性、约束泛型与扩展方法的 definition/hover 必须来自真实声明。
     */
    @Test
    fun `advanced declarations resolve definitions and hover`() {
        withAdvancedFixture { fixture, session ->
            val uri = fixture.uri("src/syntaxAdvanced.cj")
            val text = fixture.text("src/syntaxAdvanced.cj")
            session.openDocument(uri, text)
            val doc = LspTextDocument(uri, "cangjie", 1, text)

            assertDefinitionAt(doc, session, uri, text, "Gauge.zero()", "Gauge.".length, "func zero")
            assertDefinitionAt(doc, session, uri, text, "alias.doubled()", "alias.".length, "func doubled")
            assertDefinitionAt(doc, session, uri, text, "box.get()", "box.".length, "func get")
            assertDefinitionAt(doc, session, uri, text, "gauge.value = 2", "gauge.".length, "mut prop value")
            assertDefinitionAt(doc, session, uri, text, "maxOf<Gauge>", 0, "func maxOf")

            val valueHover =
                session.hover(
                    HoverParams(TextDocumentIdentifier(uri), doc.positionAt(text.indexOf("gauge.value") + "gauge.".length)),
                )
            val valueText = hoverText(valueHover)
            assertTrue(valueText.contains("value"), "属性 hover 应包含 value，实际=$valueText")
            assertTrue(valueText.contains("Int64"), "属性 hover 应包含类型 Int64，实际=$valueText")

            val zeroHover =
                session.hover(
                    HoverParams(TextDocumentIdentifier(uri), doc.positionAt(text.indexOf("Gauge.zero()") + "Gauge.".length)),
                )
            val zeroText = hoverText(zeroHover)
            assertTrue(zeroText.contains("zero"), "静态方法 hover 应包含 zero，实际=$zeroText")
            assertTrue(zeroText.contains("Int64"), "静态方法 hover 应包含返回类型 Int64，实际=$zeroText")
        }
    }

    /**
     * 文档符号必须把枚举项映射为 EnumMember、构造器映射为 Constructor、运算符映射为 Method。
     */
    @Test
    fun `advanced document symbols map enum entries constructors operators and properties`() {
        withAdvancedFixture { fixture, session ->
            val uri = fixture.uri("src/syntaxAdvanced.cj")
            val text = fixture.text("src/syntaxAdvanced.cj")
            session.openDocument(uri, text)
            val symbols = session.documentSymbol(DocumentSymbolParams(TextDocumentIdentifier(uri)))

            val gauge = findSymbol(symbols, "Gauge")
            assertNotNull(gauge, "必须包含 Gauge 符号")
            val gaugeChildren = gauge!!.children.orEmpty().associate { it.name to it.kind }
            assertEquals(SymbolKind.Field, gaugeChildren["store"], "字段 store 应为 Field")
            assertEquals(SymbolKind.Constructor, gaugeChildren["Gauge"], "主构造器应为 Constructor")
            assertEquals(SymbolKind.Property, gaugeChildren["value"], "属性 value 应为 Property")
            assertEquals(SymbolKind.Method, gaugeChildren["=="], "运算符 == 应为 Method")
            assertEquals(SymbolKind.Method, gaugeChildren["<"], "运算符 < 应为 Method")
            assertEquals(SymbolKind.Method, gaugeChildren["zero"], "静态方法 zero 应为 Method，实际=$gaugeChildren")

            val shape = findSymbol(symbols, "Shape")
            assertNotNull(shape, "必须包含 Shape 符号")
            val shapeChildren = shape!!.children.orEmpty().associate { it.name to it.kind }
            assertEquals(SymbolKind.EnumMember, shapeChildren["Circle"], "枚举项 Circle 应为 EnumMember")
            assertEquals(SymbolKind.EnumMember, shapeChildren["Rectangle"], "枚举项 Rectangle 应为 EnumMember")

            val box = findSymbol(symbols, "Box")
            assertNotNull(box, "必须包含 Box 符号")
            val boxChildren = box!!.children.orEmpty().associate { it.name to it.kind }
            assertEquals(SymbolKind.Constructor, boxChildren["Box"], "Box 构造器应为 Constructor")
            assertEquals(SymbolKind.Method, boxChildren["get"], "Box.get 应为 Method")
        }
    }

    // ---------------------------------------------------------------- 夹具与断言辅助

    private inline fun withFixture(block: (LspWorkspaceFixture, LspIntegrationTestSession) -> Unit) {
        val fixture =
            LspWorkspaceFixtureBuilder()
                .sourceFromTestData("syntaxMatrix.cj", "editorCoverage/syntaxMatrix.cj")
                .build()
        fixture.use {
            createSession(fixture.initializeParams()).use { session ->
                block(fixture, session)
            }
        }
    }

    private inline fun withAdvancedFixture(block: (LspWorkspaceFixture, LspIntegrationTestSession) -> Unit) {
        val fixture =
            LspWorkspaceFixtureBuilder()
                .sourceFromTestData("syntaxAdvanced.cj", "editorCoverage/syntaxAdvanced.cj")
                .build()
        fixture.use {
            createSession(fixture.initializeParams()).use { session ->
                block(fixture, session)
            }
        }
    }

    /** 在指定位置请求 definition，断言落到包含目标行文本的声明行。 */
    private fun assertDefinitionAt(
        doc: LspTextDocument,
        session: LspIntegrationTestSession,
        uri: String,
        text: String,
        marker: String,
        delta: Int,
        expectedDeclarationToken: String,
    ) {
        val offset = text.indexOf(marker)
        check(offset >= 0) { "找不到标记 `$marker`" }
        val position: Position = doc.positionAt(offset + delta)
        val result = session.definition(DefinitionParams(TextDocumentIdentifier(uri), position))
        val locations = if (result.isLeft) result.left.orEmpty() else emptyList()
        assertFalse(locations.isEmpty(), "`$marker` 的 definition 不应为空")
        val lines = text.lines()
        val expectedLine = lines.indexOfFirst { expectedDeclarationToken in it }
        check(expectedLine >= 0) { "找不到声明行 `$expectedDeclarationToken`" }
        assertTrue(
            locations.any { it.uri == uri && it.range.start.line == expectedLine },
            "`$marker` 应跳到第 $expectedLine 行（含 `$expectedDeclarationToken`），实际=${locations.map { it.range.start.line }}",
        )
    }

    private fun hoverText(hover: org.eclipse.lsp4j.Hover): String =
        when {
            hover.contents == null -> {
                ""
            }

            hover.contents.isLeft -> {
                hover.contents.left.orEmpty().joinToString("\n") { markup ->
                    if (markup.isLeft) markup.left.orEmpty() else markup.right?.value.orEmpty()
                }
            }

            else -> {
                hover.contents.right
                    ?.value
                    .orEmpty()
            }
        }

    private fun flattenNames(symbols: List<Either<SymbolInformation, DocumentSymbol>>): List<String> {
        val names = mutableListOf<String>()

        fun collect(symbol: DocumentSymbol?) {
            if (symbol == null) return
            names += symbol.name
            symbol.children.orEmpty().forEach(::collect)
        }
        symbols.forEach { if (it.isRight) collect(it.right) else names += it.left?.name.orEmpty() }
        return names
    }

    private fun findSymbol(
        symbols: List<Either<SymbolInformation, DocumentSymbol>>,
        name: String,
    ): DocumentSymbol? {
        symbols.forEach { symbol ->
            if (symbol.isRight) findSymbol(symbol.right, name)?.let { return it }
        }
        return null
    }

    private fun findSymbol(
        symbol: DocumentSymbol?,
        name: String,
    ): DocumentSymbol? {
        if (symbol == null) return null
        if (symbol.name == name) return symbol
        symbol.children.orEmpty().forEach { child -> findSymbol(child, name)?.let { return it } }
        return null
    }
}
