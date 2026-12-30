package org.cangnova.cangjie.lsp.server

import com.google.gson.JsonObject
import org.cangnova.cangjie.lsp.completion.LspCompletionCommands
import org.cangnova.cangjie.lsp.framework.AbstractLspIntegrationTest
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.eclipse.lsp4j.CompletionItem
import org.eclipse.lsp4j.CompletionParams
import org.eclipse.lsp4j.Position
import org.eclipse.lsp4j.TextDocumentIdentifier
import org.eclipse.lsp4j.jsonrpc.messages.Either
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 补全场景覆盖矩阵：成员、枚举项、类型位置、表达式位置与候选协议字段。
 *
 * 既有用例覆盖顶栏候选/接受候选/延迟文档；这里补齐编辑器里最常见的上下文分流：
 * 成员点号、枚举点号、类型注解、表达式位置，以及成员候选是否同样携带会话命令。
 */
class CangjieRealSemanticsCompletionCoverageTest : AbstractLspIntegrationTest() {
    override val autoCreateDefaultSession: Boolean = false

    /**
     * `widget.` 后必须列出字段/方法/属性，且不混入顶层声明。
     */
    @Test
    fun `member completion after dot lists fields methods and properties`() {
        withCompletionSession { fixture, session, text ->
            val uri = fixture.uri("src/main.cj")
            val labels = labelsAt(session, uri, text, "widget.render()", "widget.".length)

            assertTrue(labels.containsAll(listOf("size", "render", "color")), "成员补全缺项，实际=$labels")
            assertTrue("buildWidget" !in labels, "成员补全不得混入顶层函数，实际=$labels")
            assertTrue("Widget" !in labels, "成员补全不得混入类型名，实际=$labels")
        }
    }

    /**
     * `Mode.` 后只能出现枚举项，不能返回无关类型/函数。
     */
    @Test
    fun `enum member completion after dot lists only enum entries`() {
        withCompletionSession { fixture, session, text ->
            val uri = fixture.uri("src/main.cj")
            val labels = labelsAt(session, uri, text, "Mode.Fast", "Mode.".length)

            assertEquals(setOf("Fast", "Slow"), labels.toSet(), "枚举成员补全集合不符，实际=$labels")
        }
    }

    /**
     * 类型注解位置必须包含工作区内声明的类型与类型关键字。
     */
    @Test
    fun `type position completion contains declared types and keywords`() {
        withCompletionSession { fixture, session, text ->
            val uri = fixture.uri("src/main.cj")
            val labels = labelsAt(session, uri, text, "let typed: Widget", "let typed: ".length)

            assertTrue(
                labels.containsAll(listOf("Widget", "Drawable", "Point", "Mode", "WidgetAlias")),
                "类型位置缺少声明类型，实际=$labels",
            )
            assertTrue(
                labels.containsAll(listOf("class", "struct", "interface", "enum", "type", "func", "let", "var")),
                "类型位置缺少类型/声明关键字，实际=$labels",
            )
        }
    }

    /**
     * 表达式位置必须包含可见局部变量、顶层函数与类型。
     */
    @Test
    fun `expression position completion contains locals functions and types`() {
        withCompletionSession { fixture, session, text ->
            val uri = fixture.uri("src/main.cj")
            val labels = labelsAt(session, uri, text, "let expanded = ", "let expanded = ".length)

            assertTrue(labels.contains("widget"), "表达式补全缺少局部变量 widget，实际=$labels")
            assertTrue(labels.contains("buildWidget"), "表达式补全缺少顶层函数 buildWidget，实际=$labels")
            assertTrue(labels.contains("Widget"), "表达式补全缺少类型 Widget，实际=$labels")
        }
    }

    /**
     * 成员候选与顶层候选共享同一协议字段：空编辑 + applyCompletion 命令 + 会话数据。
     */
    @Test
    fun `member candidates carry apply command session data and resolve cleanly`() {
        withCompletionSession { fixture, session, text ->
            val uri = fixture.uri("src/main.cj")
            val items = itemsAt(session, uri, text, "widget.render()", "widget.".length)
            assertTrue(items.isNotEmpty(), "成员补全必须返回候选")

            items.forEach { item ->
                assertEquals(LspCompletionCommands.APPLY_COMPLETION, item.command?.command)
                assertNotNull(item.data, "候选必须携带会话数据")
                val data = item.data as JsonObject
                assertTrue(data.has(LspCompletionCommands.SESSION_KEY_FIELD), "data 缺少 sessionKey：$data")
                assertTrue(data.has(LspCompletionCommands.INDEX_FIELD), "data 缺少 index：$data")
            }
            val first = items.first()
            val resolved = session.resolveCompletionItem(first)
            assertEquals(first.label, resolved.label, "resolve 不得改动候选标签")
            assertEquals(first.sortText, resolved.sortText, "resolve 不得改动排序文本")
        }
    }

    /**
     * import 路径补全：点号之后只列出该包导出的成员。
     */
    @Test
    fun `import path completion lists exported package members`() {
        val lib = "package sample.lib\npublic func helper(): Int64 { return 1 }"
        val main =
            """
            package sample.app
            import sample.lib.
            func use(): Int64 { return 1 }
            """.trimIndent()
        val fixture =
            LspWorkspaceFixtureBuilder()
                .source("lib.cj", lib)
                .source("main.cj", main)
                .build()
        fixture.use {
            createSession(fixture.initializeParams()).use { session ->
                val uri = fixture.uri("src/main.cj")
                val text = fixture.text("src/main.cj")
                session.openDocument(uri, text)
                val labels = labelsAt(session, uri, text, "import sample.lib.", "import sample.lib.".length)

                assertEquals(listOf("helper"), labels, "import 路径补全应只列出目标包导出成员，实际=$labels")
            }
        }
    }

    /**
     * 成员补全包含继承成员与接口默认实现，类别映射为 Method/Field，排序号与列表顺序一致。
     */
    @Test
    fun `member completion includes inherited members and stable sort order`() {
        withKindsFixture { fixture, session, text ->
            val uri = fixture.uri("src/main.cj")
            val items = itemsAt(session, uri, text, "widget.render()", "widget.".length)
            val byLabel = items.associateBy { it.label }

            assertEquals(
                org.eclipse.lsp4j.CompletionItemKind.Method,
                byLabel["render"]?.kind,
                "成员方法应为 Method，实际=${byLabel["render"]?.kind}",
            )
            assertEquals(
                org.eclipse.lsp4j.CompletionItemKind.Method,
                byLabel["baseMethod"]?.kind,
                "继承自父类的方法应为 Method，实际=${byLabel["baseMethod"]?.kind}",
            )
            assertEquals(
                org.eclipse.lsp4j.CompletionItemKind.Method,
                byLabel["draw"]?.kind,
                "接口默认实现应为 Method，实际=${byLabel["draw"]?.kind}",
            )
            assertEquals(
                org.eclipse.lsp4j.CompletionItemKind.Field,
                byLabel["color"]?.kind,
                "属性候选非调用形态应为 Field",
            )
            assertEquals(
                org.eclipse.lsp4j.CompletionItemKind.Field,
                byLabel["size"]?.kind,
                "字段候选应为 Field",
            )

            val sortTexts = items.map { it.sortText }
            assertEquals(
                sortTexts.sorted(),
                sortTexts,
                "列表顺序必须与 sortText 字符串序一致：$sortTexts",
            )
            items.forEachIndexed { index, item ->
                assertEquals(
                    index.toString().padStart(6, '0'),
                    item.sortText,
                    "第 $index 个候选的 sortText 应为零填充下标，实际=${item.sortText}",
                )
            }
        }
    }

    /**
     * 可选链 `?.` 后的成员补全必须与普通点号一致。
     */
    @Test
    fun `optional chain completion lists the same members`() {
        withKindsFixture { fixture, session, text ->
            val uri = fixture.uri("src/main.cj")
            val normal = itemsAt(session, uri, text, "widget.render()", "widget.".length).map { it.label }.toSet()
            val optional = itemsAt(session, uri, text, "maybe?.render()", "maybe?.".length).map { it.label }.toSet()

            assertEquals(normal, optional, "可选链后的成员集合应与普通成员补全一致")
            assertTrue(optional.containsAll(listOf("render", "draw", "color", "size", "baseMethod")))
        }
    }

    /**
     * 真实候选的协议类别必须按身份/形状映射：局部变量、函数、类型与关键字各不相同。
     */
    @Test
    fun `completion item kinds reflect candidate identity`() {
        withCompletionSession { fixture, session, text ->
            val uri = fixture.uri("src/main.cj")
            val items = itemsAt(session, uri, text, "let typed: Widget", "let typed: ".length)
            val byLabel = items.associateBy { it.label }

            assertEquals(org.eclipse.lsp4j.CompletionItemKind.Variable, byLabel["widget"]?.kind, "局部变量应为 Variable")
            assertEquals(org.eclipse.lsp4j.CompletionItemKind.Function, byLabel["buildWidget"]?.kind, "顶层函数应为 Function")
            assertEquals(org.eclipse.lsp4j.CompletionItemKind.Class, byLabel["Widget"]?.kind, "class 候选应为 Class")
            assertEquals(org.eclipse.lsp4j.CompletionItemKind.Struct, byLabel["Point"]?.kind, "struct 候选应为 Struct")
            assertEquals(org.eclipse.lsp4j.CompletionItemKind.Interface, byLabel["Drawable"]?.kind, "interface 候选应为 Interface")
            assertEquals(org.eclipse.lsp4j.CompletionItemKind.Enum, byLabel["Mode"]?.kind, "enum 候选应为 Enum")
            assertEquals(org.eclipse.lsp4j.CompletionItemKind.Keyword, byLabel["func"]?.kind, "关键字候选应为 Keyword")
        }
    }

    /**
     * 前缀过滤大小写敏感，且注释/字符串内不得给出候选。
     */
    @Test
    fun `prefix completion filters case sensitively and stays silent in comments and strings`() {
        val source =
            """
            package sample.prefix
            public class Widget { public func render(): Int64 { return 1 } }
            public func buildWidget(name!: String): Widget { return Widget() }
            public func consume() {
                let widget = Widget()
                let a = bu
                let b = buildW
                let c = wid
                let d = WID
                // comment token
                let text = "string token"
            }
            """.trimIndent()
        val fixture = LspWorkspaceFixtureBuilder().source("main.cj", source).build()
        fixture.use {
            createSession(fixture.initializeParams()).use { session ->
                val uri = fixture.uri("src/main.cj")
                val text = fixture.text("src/main.cj")
                session.openDocument(uri, text)

                assertEquals(
                    listOf("buildWidget"),
                    labelsAt(session, uri, text, "let a = bu", "let a = bu".length),
                    "前缀 bu 只应命中 buildWidget",
                )
                assertEquals(
                    listOf("buildWidget"),
                    labelsAt(session, uri, text, "let b = buildW", "let b = buildW".length),
                    "前缀 buildW 只应命中 buildWidget",
                )
                assertEquals(
                    listOf("widget"),
                    labelsAt(session, uri, text, "let c = wid", "let c = wid".length),
                    "前缀 wid 只应命中局部变量 widget",
                )
                assertTrue(
                    labelsAt(session, uri, text, "let d = WID", "let d = WID".length).isEmpty(),
                    "前缀匹配区分大小写，WID 不应命中 widget/buildWidget",
                )
                assertTrue(
                    labelsAt(session, uri, text, "// comment token", "// comm".length).isEmpty(),
                    "行注释内不得给出候选",
                )
                assertTrue(
                    labelsAt(session, uri, text, "string token", "string tok".length).isEmpty(),
                    "字符串字面量内不得给出候选",
                )
            }
        }
    }

    /**
     * 表达式位置候选顺序必须是：局部变量 → 类型 → 函数 → 标准库类型，且 sortText 单调递增。
     */
    @Test
    fun `expression completion orders locals before types and functions`() {
        withCompletionSession { fixture, session, text ->
            val uri = fixture.uri("src/main.cj")
            val items = itemsAt(session, uri, text, "let text = ", "let text = ".length)
            val labels = items.map { it.label }

            assertTrue(items.size >= 20, "表达式位置应返回较完整候选集，实际 ${items.size}")

            val localIndex = labels.indexOf("widget")
            val typeIndex = labels.indexOf("Widget")
            val functionIndex = labels.indexOf("buildWidget")
            val stdlibIndex = labels.indexOf("Collection")
            assertTrue(localIndex >= 0, "局部变量 widget 必须在候选内")
            assertTrue(typeIndex > localIndex, "类型 Widget 应排在局部变量之后：$localIndex vs $typeIndex")
            assertTrue(functionIndex > localIndex, "函数 buildWidget 应排在局部变量之后：$localIndex vs $functionIndex")
            assertTrue(stdlibIndex > functionIndex, "标准库类型应排在工作区函数之后：$functionIndex vs $stdlibIndex")

            val sortTexts = items.map { it.sortText }
            assertEquals(
                sortTexts.sorted(),
                sortTexts,
                "sortText 必须与列表顺序一致",
            )
            assertEquals(
                (0 until items.size).map { it.toString().padStart(6, '0') },
                sortTexts,
                "sortText 必须是零填充的候选下标",
            )
        }
    }

    /**
     * `@` 后请求补全不得让请求失败（注解位置与表达式/宏调用位置）。
     *
     * 早期插入占位标识符会让解析器在 `parseBinaryExpression` 递归溢出（D14）；
     * 现在 LSP 侧对 `@` 前缀 token 短路为空候选，不再抛出协议错误。
     */
    @Test
    fun `completion at at sign answers without failing the request`() {
        val sources =
            listOf(
                "annotation" to
                    """
                    package sample.anno
                    @
                    public func fresh(): Int64 { return 1 }
                    """.trimIndent(),
                "expression" to
                    """
                    package sample.anno
                    public func use(): Int64 {
                        let b = @
                        return 1
                    }
                    """.trimIndent(),
            )
        sources.forEach { (label, source) ->
            val fixture = LspWorkspaceFixtureBuilder().source("main.cj", source).build()
            fixture.use {
                createSession(fixture.initializeParams()).use { session ->
                    val uri = fixture.uri("src/main.cj")
                    val text = fixture.text("src/main.cj")
                    session.openDocument(uri, text)
                    val marker = if (label == "annotation") "@\npublic" else "@\n"
                    val offset = text.indexOf('@') + 1
                    val position = LspTextDocument(uri, "cangjie", 1, text).positionAt(offset)
                    val result =
                        runCatching {
                            session.completion(CompletionParams(TextDocumentIdentifier(uri), position))
                        }
                    assertTrue(
                        result.isSuccess,
                        "$label 上下文的 `@` 补全不得失败（当前 StackOverflowError/Internal error）：${result.exceptionOrNull()}",
                    )
                }
            }
        }
    }

    /**
     * 枚举点号补全的候选类别应为 `EnumMember`，而不是普通成员的 `Field`。
     */
    @Test
    fun `enum entry completion uses EnumMember kind`() {
        withCompletionSession { fixture, session, text ->
            val uri = fixture.uri("src/main.cj")
            val items = itemsAt(session, uri, text, "Mode.Fast", "Mode.".length)
            val byLabel = items.associateBy { it.label }

            assertEquals(setOf("Fast", "Slow"), byLabel.keys, "枚举成员补全集合不符")
            byLabel.forEach { (label, item) ->
                assertEquals(
                    org.eclipse.lsp4j.CompletionItemKind.EnumMember,
                    item.kind,
                    "枚举项 $label 的类别应为 EnumMember，实际=${item.kind}",
                )
            }
        }
    }

    /**
     * 通过枚举类型的实例/形参接收者（`m.`）补全时，枚举项类别同样应为 `EnumMember`。
     */
    @Test
    fun `enum entry completion through instance receiver uses EnumMember kind`() {
        val source =
            """
            package sample.enumkind
            public enum Mode { | Fast | Slow }
            public func use(mode: Mode): Int64 {
                let value = mode.
                return 1
            }
            """.trimIndent()
        val fixture = LspWorkspaceFixtureBuilder().source("main.cj", source).build()
        fixture.use {
            createSession(fixture.initializeParams()).use { session ->
                val uri = fixture.uri("src/main.cj")
                val text = fixture.text("src/main.cj")
                session.openDocument(uri, text)
                val items = itemsAt(session, uri, text, "mode.", "mode.".length)
                val byLabel = items.associateBy { it.label }
                assertEquals(setOf("Fast", "Slow"), byLabel.keys, "实例接收者枚举补全集合不符")
                byLabel.forEach { (label, item) ->
                    assertEquals(
                        org.eclipse.lsp4j.CompletionItemKind.EnumMember,
                        item.kind,
                        "枚举项 $label 的类别应为 EnumMember，实际=${item.kind}",
                    )
                }
            }
        }
    }

    /**
     * 命名实参位置（`name:` 之后）必须给出被调用方形参名候选，类别为 Property。
     */
    @Test
    fun `named argument position offers parameter names`() {
        val source =
            """
            package sample.named
            public func buildWidget(name!: String, count!: Int64): Int64 { return count }
            public func consume(): Int64 {
                return buildWidget(name: )
            }
            """.trimIndent()
        val fixture = LspWorkspaceFixtureBuilder().source("main.cj", source).build()
        fixture.use {
            createSession(fixture.initializeParams()).use { session ->
                val uri = fixture.uri("src/main.cj")
                val text = fixture.text("src/main.cj")
                session.openDocument(uri, text)
                val items = itemsAt(session, uri, text, "buildWidget(name: )", "buildWidget(name: ".length)
                val named =
                    items.filter {
                        it.kind == org.eclipse.lsp4j.CompletionItemKind.Property &&
                            (it.label == "name" || it.label == "count")
                    }
                assertEquals(
                    setOf("name", "count"),
                    named.map { it.label }.toSet(),
                    "命名实参位置应给出形参名候选，实际=${items.take(10).map { it.label to it.kind }}",
                )
            }
        }
    }

    // ---------------------------------------------------------------- 夹具与断言辅助

    /**
     * 构造带继承与可选链接收者的补全夹具。
     */
    private inline fun withKindsFixture(
        block: (
            org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixture,
            org.cangnova.cangjie.lsp.framework.LspIntegrationTestSession,
            String,
        ) -> Unit,
    ) {
        val fixture = LspWorkspaceFixtureBuilder().source("main.cj", KIND_SOURCE).build()
        fixture.use {
            createSession(fixture.initializeParams()).use { session ->
                val uri = fixture.uri("src/main.cj")
                val text = fixture.text("src/main.cj")
                session.openDocument(uri, text)
                block(fixture, session, text)
            }
        }
    }

    /**
     * 构造统一补全夹具并打开文档。
     */
    private inline fun withCompletionSession(
        block: (
            org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixture,
            org.cangnova.cangjie.lsp.framework.LspIntegrationTestSession,
            String,
        ) -> Unit,
    ) {
        val fixture = LspWorkspaceFixtureBuilder().source("main.cj", COMPLETION_SOURCE).build()
        fixture.use {
            createSession(fixture.initializeParams()).use { session ->
                val uri = fixture.uri("src/main.cj")
                val text = fixture.text("src/main.cj")
                session.openDocument(uri, text)
                block(fixture, session, text)
            }
        }
    }

    /** 在标记 token 的偏移处请求补全并取标签。 */
    private fun labelsAt(
        session: org.cangnova.cangjie.lsp.framework.LspIntegrationTestSession,
        uri: String,
        text: String,
        marker: String,
        delta: Int,
    ): List<String> = itemsAt(session, uri, text, marker, delta).map { it.label }

    /** 在标记 token 的偏移处请求补全并取完整候选。 */
    private fun itemsAt(
        session: org.cangnova.cangjie.lsp.framework.LspIntegrationTestSession,
        uri: String,
        text: String,
        marker: String,
        delta: Int,
    ): List<CompletionItem> {
        val offset = text.indexOf(marker)
        check(offset >= 0) { "找不到标记 `$marker`" }
        val position = LspTextDocument(uri, "cangjie", 1, text).positionAt(offset + delta)
        val result: Either<List<CompletionItem>, org.eclipse.lsp4j.CompletionList> =
            session.completion(CompletionParams(TextDocumentIdentifier(uri), position))
        return if (result.isLeft) result.left.orEmpty() else result.right?.items.orEmpty()
    }

    private companion object {
        /** 带父类/接口与可选链接收者的成员补全源码。 */
        val KIND_SOURCE: String =
            """
            package sample.kinds

            public interface Drawable { func draw(): Unit }

            public class Base { public func baseMethod(): Int64 { return 1 } }

            public class Widget <: Base & Drawable {
                public var size: Int64 = 1
                public func render(): Int64 { return size }
                public prop color: String { get() { return "red" } }
                public override func draw(): Unit {}
            }

            public func consumeOptional(maybe: ?Widget) {
                let widget = Widget()
                let member = widget.render()
                let inherited = widget.baseMethod()
                let opt = maybe?.render()
            }
            """.trimIndent()

        /** 覆盖成员、枚举、类型、表达式四个补全上下文的单一源码。 */
        val COMPLETION_SOURCE: String =
            """
            package sample.comp

            public class Widget {
                public var size: Int64 = 1
                public func render(): Int64 { return size }
                public prop color: String { get() { return "red" } }
            }

            public interface Drawable {
                func draw(): Unit
            }

            public struct Point {
                public let x: Int64 = 1
            }

            public enum Mode { | Fast | Slow }

            public type WidgetAlias = Widget

            public func buildWidget(name!: String, count!: Int64): Widget {
                return Widget()
            }

            public func consume() {
                let widget = Widget()
                let member = widget.render()
                let named = buildWidget(name: "x", count: 1)
                let mode = Mode.Fast
                let typed: Widget = Widget()
                let expanded = 
                let text = "abc"
            }
            """.trimIndent()
    }
}
