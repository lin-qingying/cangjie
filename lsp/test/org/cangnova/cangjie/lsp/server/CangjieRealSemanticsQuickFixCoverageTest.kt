package org.cangnova.cangjie.lsp.server

import org.cangnova.cangjie.lsp.framework.AbstractLspIntegrationTest
import org.cangnova.cangjie.lsp.framework.LspIntegrationTestSession
import org.cangnova.cangjie.lsp.quickfix.LspQuickFixCommands
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.cangnova.cangjie.lsp.testkit.LspEditApplicator
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixture
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.eclipse.lsp4j.CodeAction
import org.eclipse.lsp4j.CodeActionContext
import org.eclipse.lsp4j.CodeActionKind
import org.eclipse.lsp4j.CodeActionParams
import org.eclipse.lsp4j.Diagnostic
import org.eclipse.lsp4j.Range
import org.eclipse.lsp4j.TextDocumentIdentifier
import org.eclipse.lsp4j.TextEdit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 快速修复覆盖矩阵：未解析引用重命名、重复修饰符删除、返回类型修改、补 import。
 *
 * 均为已确认可用的真实语义修复链路：诊断 → codeAction 列表 → resolve → 应用编辑后的文本。
 * 新增修复类型时在对应场景补测试，而不是只依赖「实现缺失成员」一种。
 */
class CangjieRealSemanticsQuickFixCoverageTest : AbstractLspIntegrationTest() {
    override val autoCreateDefaultSession: Boolean = false

    /**
     * 未解析引用：列表给出重命名建议，resolve 产出替换编辑，应用后调用名改正。
     */
    @Test
    fun `unresolved reference produces rename fix and resolve applies edit`() {
        val source =
            """
            package sample.fix
            func twice(v: Int64): Int64 { return v * 2 }
            func use(): Int64 { return twise(1) }
            """.trimIndent()
        withCodeActions(mapOf("main.cj" to source)) { fixture, session, uri, text, actions ->
            val action = actions.firstOrNull { it.title.contains("Rename reference to 'twice'") }
            assertNotNull(action, "缺少重命名修复，实际=${actions.map { it.title }}")
            action!!
            assertEquals(CodeActionKind.QuickFix, action.kind)
            assertEquals(LspQuickFixCommands.APPLY_MOD_COMMAND, action.command?.command)
            assertEquals(
                "UNRESOLVED_REFERENCE",
                action.diagnostics
                    .orEmpty()
                    .firstOrNull()
                    ?.code
                    ?.left,
                "动作必须携带触发它的诊断",
            )

            val resolved = session.resolveCodeAction(action)
            val edits =
                resolved.edit
                    ?.changes
                    ?.get(uri)
                    .orEmpty()
            assertFalse(edits.isEmpty(), "resolve 必须补出编辑")
            val applied = LspEditApplicator.apply(text, edits, uri)
            assertFalse(applied.contains("twise"), "旧引用名必须消失：$applied")
            assertTrue(applied.contains("twice(1)"), "引用必须被重命名：$applied")
        }
    }

    /**
     * 重复修饰符：删除多余修饰符，应用后只保留一个 public。
     */
    @Test
    fun `repeated modifier produces remove modifier fix`() {
        val source = "package sample.fix\npublic public func f(): Int64 { return 1 }"
        withCodeActions(mapOf("main.cj" to source)) { _, session, uri, text, actions ->
            val action = actions.firstOrNull { it.title == "Remove modifier 'public'" }
            assertNotNull(action, "缺少删除重复修饰符修复，实际=${actions.map { it.title }}")
            action!!
            assertEquals(
                "REPEATED_MODIFIER",
                action.diagnostics
                    .orEmpty()
                    .firstOrNull()
                    ?.code
                    ?.left,
            )
            val resolved = session.resolveCodeAction(action)
            val edits =
                resolved.edit
                    ?.changes
                    ?.get(uri)
                    .orEmpty()
            val applied = LspEditApplicator.apply(text, edits, uri)
            assertEquals(
                "package sample.fix\npublic func f(): Int64 { return 1 }",
                applied,
                "应用后应只删除重复的 public",
            )
        }
    }

    /**
     * 返回类型不匹配：提供修改返回类型修复，应用后返回类型与字面量一致。
     */
    @Test
    fun `return type mismatch produces change return type fix`() {
        val source = "package sample.fix\nfunc f(): Int64 {\n    return \"text\"\n}"
        withCodeActions(mapOf("main.cj" to source)) { _, session, uri, text, actions ->
            val action = actions.firstOrNull { it.title.startsWith("Change return type to") }
            assertNotNull(action, "缺少返回类型修改修复，实际=${actions.map { it.title }}")
            action!!
            assertEquals(
                "RETURN_TYPE_MISMATCH",
                action.diagnostics
                    .orEmpty()
                    .firstOrNull()
                    ?.code
                    ?.left,
            )

            val resolved = session.resolveCodeAction(action)
            val edits =
                resolved.edit
                    ?.changes
                    ?.get(uri)
                    .orEmpty()
            assertFalse(edits.isEmpty(), "resolve 必须补出类型修改编辑")
            val applied = LspEditApplicator.apply(text, edits, uri)
            assertTrue(applied.contains("String"), "返回类型必须改为 String：$applied")
            assertFalse(applied.contains("func f(): Int64"), "旧返回类型必须被替换：$applied")
        }
    }

    /**
     * 跨包调用：未导入目标包时提供 Add import 修复，应用后在 package 之后插入 import 语句。
     */
    @Test
    fun `missing import produces add import fix across packages`() {
        val lib = "package sample.lib\npublic func helper(): Int64 { return 1 }"
        val main = "package sample.app\nfunc use(): Int64 { return helper() }"
        withCodeActions(mapOf("lib.cj" to lib, "main.cj" to main)) { fixture, session, uri, text, actions ->
            val action = actions.firstOrNull { it.title == "Add import 'sample.lib.helper'" }
            assertNotNull(action, "缺少 Add import 修复，实际=${actions.map { it.title }}")
            action!!
            assertEquals(codeOf(action), "UNRESOLVED_REFERENCE")
            val resolved = session.resolveCodeAction(action)
            val edits =
                resolved.edit
                    ?.changes
                    ?.get(uri)
                    .orEmpty()
            assertFalse(edits.isEmpty(), "resolve 必须补出 import 编辑")
            val applied = LspEditApplicator.apply(text, edits, uri)
            assertTrue(
                applied.contains("import sample.lib.helper"),
                "应用后必须出现 import 语句：$applied",
            )
            assertTrue(
                applied.indexOf("import sample.lib.helper") > applied.indexOf("package sample.app"),
                "应用后 import 应位于 package 之后：$applied；edits=$edits",
            )
        }
    }

    /**
     * 只请求 quickfix 时返回动作且 kind 均为 QuickFix；动作带稳定 data 与可执行命令。
     */
    @Test
    fun `quickfix only requests return quickfix actions with protocol payload`() {
        val source = "package sample.fix\npublic public func f(): Int64 { return 1 }"
        withCodeActions(
            mapOf("main.cj" to source),
            onlyKinds = listOf(CodeActionKind.QuickFix),
        ) { _, _, _, _, actions ->
            assertFalse(actions.isEmpty(), "only=quickfix 时必须返回修复")
            assertTrue(actions.all { it.kind == CodeActionKind.QuickFix }, "所有动作 kind 必须是 quickfix")
            actions.forEach { action ->
                assertNotNull(action.command, "quick fix 必须带可执行命令")
                assertNotNull(action.data, "quick fix 必须带匹配用的 data")
                assertNotNull(action.diagnostics?.firstOrNull(), "quick fix 必须携带触发诊断")
            }
        }
    }

    /**
     * 非成员引用：提供成员重命名修复，应用后调用点改为真实成员名。
     */
    @Test
    fun `missing member reference produces rename member fix`() {
        val source =
            """
            package sample.fix
            class C { func a(): Int64 { return 1 } }
            func f(c: C): Int64 { return c.missing() }
            """.trimIndent()
        withCodeActions(mapOf("main.cj" to source)) { _, session, uri, text, actions ->
            val action = actions.firstOrNull { it.title.contains("Rename reference to 'a'") }
            assertNotNull(action, "缺少成员重命名修复，实际=${actions.map { it.title }}")
            action!!
            assertEquals("NOT_MEMBER_OF", codeOf(action))
            val applied =
                LspEditApplicator.apply(
                    text,
                    session
                        .resolveCodeAction(action)
                        .edit
                        ?.changes
                        ?.get(uri)
                        .orEmpty(),
                    uri,
                )
            assertTrue(applied.contains("c.a()"), "应用后应改为调用真实成员 a：$applied")
            assertFalse(applied.contains("c.missing()"), "旧成员名应消失：$applied")
        }
    }

    /**
     * 浮点字面量不能转 Int64：提供修改返回类型修复。
     */
    @Test
    fun `floating point literal mismatch produces change return type fix`() {
        val source = "package sample.fix\nfunc f(): Int64 { return 1.5 }"
        withCodeActions(mapOf("main.cj" to source)) { _, session, uri, text, actions ->
            val action = actions.firstOrNull { it.title.startsWith("Change return type to 'Float64'") }
            assertNotNull(action, "缺少 Float64 返回类型修改修复，实际=${actions.map { it.title }}")
            action!!
            assertEquals("CANNOT_CONVERT_LITERAL", codeOf(action))
            val applied =
                LspEditApplicator.apply(
                    text,
                    session
                        .resolveCodeAction(action)
                        .edit
                        ?.changes
                        ?.get(uri)
                        .orEmpty(),
                    uri,
                )
            assertTrue(applied.contains("Float64"), "返回类型应改为 Float64：$applied")
            assertFalse(applied.contains("func f(): Int64"), "旧返回类型应被替换：$applied")
        }
    }

    /**
     * 变量声明类型不匹配：提供修改变量类型修复。
     */
    @Test
    fun `variable type mismatch produces change type fix`() {
        val source = "package sample.fix\nfunc f(): Int64 { let x: Int64 = \"text\"; return 1 }"
        withCodeActions(mapOf("main.cj" to source)) { _, session, uri, text, actions ->
            val action = actions.firstOrNull { it.title.startsWith("Change type to 'String'") }
            assertNotNull(action, "缺少变量类型修改修复，实际=${actions.map { it.title }}")
            action!!
            assertEquals("TYPE_MISMATCH", codeOf(action))
            val applied =
                LspEditApplicator.apply(
                    text,
                    session
                        .resolveCodeAction(action)
                        .edit
                        ?.changes
                        ?.get(uri)
                        .orEmpty(),
                    uri,
                )
            assertTrue(applied.contains("String"), "变量类型应改为 String：$applied")
            assertTrue(applied.contains("let x: "), "变量声明应保留：$applied")
        }
    }

    /**
     * 冲突修饰符：为每个冲突修饰符各给出删除修复。
     */
    @Test
    fun `incompatible modifiers produce remove modifier fixes for each side`() {
        val source = "package sample.fix\nprivate public func f(): Int64 { return 1 }"
        withCodeActions(mapOf("main.cj" to source)) { _, session, uri, text, actions ->
            val titles = actions.map { it.title }
            assertTrue(titles.contains("Remove modifier 'private'"), "缺少删除 private 修复，实际=$titles")
            assertTrue(titles.contains("Remove modifier 'public'"), "缺少删除 public 修复，实际=$titles")
            assertTrue(
                actions.all { codeOf(it) == "INCOMPATIBLE_MODIFIERS" },
                "动作应挂载 INCOMPATIBLE_MODIFIERS 诊断，实际=${actions.map { codeOf(it) }}",
            )
            val action = actions.first { it.title == "Remove modifier 'private'" }
            val applied =
                LspEditApplicator.apply(
                    text,
                    session
                        .resolveCodeAction(action)
                        .edit
                        ?.changes
                        ?.get(uri)
                        .orEmpty(),
                    uri,
                )
            assertTrue(applied.contains("public func f()"), "删除 private 后应保留 public：$applied")
            assertFalse(applied.contains("private"), "private 应被移除：$applied")
        }
    }

    /**
     * 未使用 import：提供移除修复，应用后该 import 行被删除且其余代码保留。
     */
    @Test
    fun `unused import produces remove import fix`() {
        val lib = "package sample.lib\npublic func helper(): Int64 { return 1 }"
        val main = "package sample.app\nimport sample.lib.helper\nfunc use(): Int64 { return 1 }"
        withCodeActions(mapOf("lib.cj" to lib, "main.cj" to main)) { _, session, uri, text, actions ->
            val action = actions.firstOrNull { it.title == "Remove unused import" }
            assertNotNull(action, "缺少移除未使用 import 修复，实际=${actions.map { it.title }}")
            action!!
            assertEquals("UNUSED_IMPORT", codeOf(action))
            val applied =
                LspEditApplicator.apply(
                    text,
                    session
                        .resolveCodeAction(action)
                        .edit
                        ?.changes
                        ?.get(uri)
                        .orEmpty(),
                    uri,
                )
            assertFalse(applied.contains("import sample.lib.helper"), "未使用 import 应被移除：$applied")
            assertTrue(applied.contains("package sample.app"), "package 声明必须保留：$applied")
            assertTrue(applied.contains("func use(): Int64 { return 1 }"), "其余代码必须保留：$applied")
        }
    }

    /**
     * 未解析 import：提供移除修复，应用后该 import 行被删除且诊断消失。
     */
    @Test
    fun `unresolved import produces remove import fix`() {
        val lib = "package sample.lib\npublic func helper(): Int64 { return 1 }"
        val main = "package sample.app\nimport sample.lib.Missing\nfunc use(): Int64 { return 1 }"
        withCodeActions(mapOf("lib.cj" to lib, "main.cj" to main)) { _, session, uri, text, actions ->
            val action = actions.firstOrNull { it.title == "Remove unresolved import" }
            assertNotNull(action, "缺少移除未解析 import 修复，实际=${actions.map { it.title }}")
            action!!
            assertEquals("UNRESOLVED_IMPORT", codeOf(action))
            val applied =
                LspEditApplicator.apply(
                    text,
                    session
                        .resolveCodeAction(action)
                        .edit
                        ?.changes
                        ?.get(uri)
                        .orEmpty(),
                    uri,
                )
            assertFalse(applied.contains("import sample.lib.Missing"), "未解析 import 应被移除：$applied")
            assertTrue(applied.contains("package sample.app"), "package 声明必须保留：$applied")
            assertTrue(applied.contains("func use(): Int64 { return 1 }"), "其余代码必须保留：$applied")
        }
    }

    // ---------------------------------------------------------------- 夹具与断言辅助

    /**
     * 在诊断位置请求 codeAction 并解析为 [CodeAction] 列表。
     */
    private inline fun withCodeActions(
        sources: Map<String, String>,
        onlyKinds: List<String>? = null,
        block: (
            fixture: LspWorkspaceFixture,
            session: LspIntegrationTestSession,
            uri: String,
            text: String,
            actions: List<CodeAction>,
        ) -> Unit,
    ) {
        val builder = LspWorkspaceFixtureBuilder()
        sources.forEach { (path, content) -> builder.source(path, content) }
        builder.build().use { fixture ->
            createSession(fixture.initializeParams()).use { session ->
                val uri = fixture.uri("src/main.cj")
                val text = fixture.text("src/main.cj")
                session.openDocument(uri, text)
                val diagnostics: List<Diagnostic> =
                    session
                        .documentDiagnostic(session.documentDiagnosticParams(uri))
                        .relatedFullDocumentDiagnosticReport.items
                val range: Range =
                    diagnostics.firstOrNull()?.range ?: Range(org.eclipse.lsp4j.Position(0, 0), org.eclipse.lsp4j.Position(0, 0))
                val context = CodeActionContext(diagnostics).apply { only = onlyKinds }
                val actions =
                    session
                        .codeAction(CodeActionParams(TextDocumentIdentifier(uri), range, context))
                        .mapNotNull { either -> either.right }
                block(fixture, session, uri, text, actions)
            }
        }
    }

    /** 动作携带的第一个诊断码。 */
    private fun codeOf(action: CodeAction): String? =
        action.diagnostics
            ?.firstOrNull()
            ?.code
            ?.left
}
