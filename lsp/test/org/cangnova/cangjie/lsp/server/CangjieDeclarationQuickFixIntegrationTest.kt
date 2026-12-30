package org.cangnova.cangjie.lsp.server

import org.cangnova.cangjie.lsp.framework.AbstractLspIntegrationTest
import org.cangnova.cangjie.lsp.framework.LspIntegrationTestSession
import org.cangnova.cangjie.lsp.testkit.LspEditApplicator
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.eclipse.lsp4j.CodeAction
import org.eclipse.lsp4j.CodeActionContext
import org.eclipse.lsp4j.CodeActionKind
import org.eclipse.lsp4j.CodeActionParams
import org.eclipse.lsp4j.Diagnostic
import org.eclipse.lsp4j.DiagnosticSeverity
import org.eclipse.lsp4j.TextDocumentIdentifier
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 声明修复的真实协议回归：诊断定位 → 注册工厂 → ModCommand → WorkspaceEdit → 重新诊断。
 * 核心语义已用官方 cjc 1.1.3 和 DeclAttributeChecker/StructInheritanceChecker 确认。
 */
class CangjieDeclarationQuickFixIntegrationTest : AbstractLspIntegrationTest() {
    override val autoCreateDefaultSession: Boolean = false

    @Test
    fun `missing override target removes override and preserves function`() {
        val source =
            """
            package sample.fix
            open class Base {}
            class Child <: Base {
                public override func absent(): Int64 { return 1 }
            }
            """.trimIndent()
        assertAppliedFix(source, "NOTHING_TO_OVERRIDE", "Remove modifier 'override'") { applied ->
            assertTrue(applied.contains("public func absent(): Int64 { return 1 }"), applied)
            assertFalse(applied.contains("override"), applied)
        }
    }

    @Test
    fun `missing static redefine target removes redef and preserves static`() {
        val source =
            """
            package sample.fix
            open class Base {}
            class Child <: Base {
                public static redef func absent(): Int64 { return 1 }
            }
            """.trimIndent()
        assertAppliedFix(source, "NOTHING_TO_OVERRIDE", "Remove modifier 'redef'") { applied ->
            assertTrue(applied.contains("static func absent(): Int64 { return 1 }"), applied)
            assertFalse(applied.contains("redef"), applied)
        }
    }

    @Test
    fun `ignored open member removes only open`() {
        val source =
            """
            package sample.fix
            class FinalOwner {
                public open func calculate(): Int64 { return 1 }
            }
            """.trimIndent()
        assertAppliedFix(source, "IGNORE_OPEN", "Remove modifier 'open'") { applied ->
            assertTrue(applied.contains("public func calculate(): Int64 { return 1 }"), applied)
        }
    }

    @Test
    fun `private interface implementation becomes public`() {
        val source =
            """
            package sample.fix
            interface Contract { func calculate(): Int64 }
            class Implementation <: Contract {
                private func calculate(): Int64 { return 1 }
            }
            """.trimIndent()
        assertAppliedFix(source, "CANNOT_WEAKEN_ACCESS_PRIVILEGE", "Change visibility to 'public'") { applied ->
            assertTrue(applied.contains("public func calculate(): Int64 { return 1 }"), applied)
            assertFalse(applied.contains("private func"), applied)
        }
    }

    @Test
    fun `private override uses protected base visibility`() {
        val source =
            """
            package sample.fix
            open class Base {
                protected open func calculate(): Int64 { return 1 }
            }
            class Implementation <: Base {
                private override func calculate(): Int64 { return 2 }
            }
            """.trimIndent()
        assertAppliedFix(source, "CANNOT_WEAKEN_ACCESS_PRIVILEGE", "Change visibility to 'protected'") { applied ->
            assertTrue(applied.contains("protected override func calculate(): Int64 { return 2 }"), applied)
            assertFalse(applied.contains("private override"), applied)
        }
    }

    @Test
    fun `private extend implementation becomes public`() {
        val source =
            """
            package sample.fix
            interface Contract { func calculate(): Int64 }
            class Meter {}
            extend Meter <: Contract {
                private func calculate(): Int64 { return 1 }
            }
            """.trimIndent()
        assertAppliedFix(source, "WEAK_VISIBILITY", "Change visibility to 'public'") { applied ->
            assertTrue(applied.contains("extend Meter <: Contract"), applied)
            assertTrue(applied.contains("public func calculate(): Int64 { return 1 }"), applied)
        }
    }

    @Test
    fun `immutable property can become mutable without changing accessors`() {
        val source =
            """
            package sample.fix
            class Meter {
                private var stored: Int64 = 0
                public prop value: Int64 {
                    get() { return stored }
                    // Keep the setter implementation.
                    set(next) { stored = next }
                }
            }
            """.trimIndent()
        assertAppliedFix(source, "IMMUTABLE_PROPERTY_WITH_SETTER", "Make property mutable") { applied ->
            assertTrue(applied.contains("mut prop value: Int64"), applied)
            assertTrue(applied.contains("get() { return stored }"), applied)
            assertTrue(applied.contains("// Keep the setter implementation."), applied)
            assertTrue(applied.contains("set(next) { stored = next }"), applied)
        }
    }

    /** 不可变父属性禁止 mut 子属性；修复只能保留 getter 并移除非法 setter。 */
    @Test
    fun `immutable inherited property does not offer incompatible mut modifier`() {
        val source =
            """
            package sample.fix
            open class Base {
                public open prop value: Int64 { get() { return 1 } }
            }
            class Meter <: Base {
                public override prop value: Int64 {
                    get() { return 2 }
                    set(next) { }
                }
            }
            """.trimIndent()
        withActions(source, "IMMUTABLE_PROPERTY_WITH_SETTER") { session, uri, text, actions ->
            assertFalse(actions.any { it.title == "Make property mutable" }, actions.map { it.title }.toString())
            val applied = applyAndCheck(session, uri, text, actions, "IMMUTABLE_PROPERTY_WITH_SETTER", "Remove property setter")
            assertTrue(applied.contains("override prop value: Int64"), applied)
            assertTrue(applied.contains("get() { return 2 }"), applied)
            assertFalse(applied.contains("set(next)"), applied)
        }
    }

    /** enum 不允许 mut 属性，不能为了清除 setter 诊断引入非法 mut 修饰符。 */
    @Test
    fun `immutable enum property offers only removing setter`() {
        val source =
            """
            package sample.fix
            enum Choice {
                A | B
                public prop value: Int64 {
                    get() { return 1 }
                    set(next) { }
                }
            }
            """.trimIndent()
        withActions(source, "IMMUTABLE_PROPERTY_WITH_SETTER") { session, uri, text, actions ->
            assertEquals(listOf("Remove property setter"), actions.map { it.title })
            val applied = applyAndCheck(session, uri, text, actions, "IMMUTABLE_PROPERTY_WITH_SETTER", "Remove property setter")
            assertTrue(applied.contains("get() { return 1 }"), applied)
            assertFalse(applied.contains("mut prop"), applied)
        }
    }

    @Test
    fun `missing setter preserves getter and comment`() {
        val source =
            """
            package sample.fix
            class Meter {
                public mut prop value: Int64 {
                    // Keep the getter implementation.
                    get() { return 42 }
                }
            }
            """.trimIndent()
        assertAppliedFix(source, "PROPERTY_MUST_HAVE_ACCESSORS", "Add missing property accessors") { applied ->
            assertTrue(applied.contains("get() { return 42 }"), applied)
            assertTrue(applied.contains("// Keep the getter implementation."), applied)
            assertEquals(1, Regex("get\\(\\)").findAll(applied).count(), applied)
            assertEquals(1, Regex("set\\(value\\)").findAll(applied).count(), applied)
        }
    }

    @Test
    fun `missing getter preserves setter implementation`() {
        val source =
            """
            package sample.fix
            class Meter {
                private var stored: Int64 = 0
                public mut prop value: Int64 {
                    set(next) { stored = next }
                }
            }
            """.trimIndent()
        assertAppliedFix(source, "PROPERTY_MUST_HAVE_ACCESSORS", "Add missing property accessors") { applied ->
            assertTrue(applied.contains("set(next) { stored = next }"), applied)
            assertEquals(1, Regex("get\\(\\)").findAll(applied).count(), applied)
            assertEquals(1, Regex("set\\(next\\)").findAll(applied).count(), applied)
        }
    }

    @Test
    fun `empty immutable property body gains only getter`() {
        val source = "package sample.fix\nclass Meter { public prop value: Int64 {} }"
        assertAppliedFix(source, "PROPERTY_MUST_HAVE_ACCESSORS", "Add missing property accessors") { applied ->
            assertTrue(applied.contains("get()"), applied)
            assertTrue(applied.contains("throw Exception(\"Not yet implemented\")"), applied)
            assertFalse(applied.contains("set("), applied)
        }
    }

    @Test
    fun `empty mutable property body gains both accessors in one edit`() {
        val source = "package sample.fix\nclass Meter { public mut prop value: Int64 {} }"
        assertAppliedFix(source, "PROPERTY_MUST_HAVE_ACCESSORS", "Add missing property accessors") { applied ->
            assertEquals(1, Regex("get\\(\\)").findAll(applied).count(), applied)
            assertEquals(1, Regex("set\\(value\\)").findAll(applied).count(), applied)
        }
    }

    @Test
    fun `conflicting alias removes selected import and keeps the other alias`() {
        val source =
            """
            package sample.fix
            import sample.lib.First as Shared
            import sample.lib.Second as Shared
            func use(): Int64 { return 1 }
            """.trimIndent()
        val library = "package sample.lib\npublic class First {}\npublic class Second {}"
        withActions(source, "IMPORT_ALIAS_CONFLICT", mapOf("library.cj" to library)) { session, uri, text, actions ->
            val applied =
                applyAndCheck(
                    session,
                    uri,
                    text,
                    actions,
                    "IMPORT_ALIAS_CONFLICT",
                    "Remove conflicting import 'sample.lib.Second as Shared'",
                )
            assertTrue(applied.contains("import sample.lib.First as Shared"), applied)
            assertFalse(applied.contains("import sample.lib.Second"), applied)
            assertTrue(applied.contains("func use(): Int64 { return 1 }"), applied)
        }
    }

    @Test
    fun `conflicting grouped alias keeps remaining imports and call binding`() {
        val source =
            """
            package sample.fix
            import sample.lib.{First as Shared, Second as Shared, helper}
            func use(): Int64 { return helper() }
            """.trimIndent()
        val library =
            """
            package sample.lib
            public class First {}
            public class Second {}
            public func helper(): Int64 { return 7 }
            """.trimIndent()
        withActions(source, "IMPORT_ALIAS_CONFLICT", mapOf("library.cj" to library)) { session, uri, text, actions ->
            val applied =
                applyAndCheck(
                    session,
                    uri,
                    text,
                    actions,
                    "IMPORT_ALIAS_CONFLICT",
                    "Remove conflicting import 'sample.lib.Second as Shared'",
                )
            assertTrue(applied.contains("First as Shared"), applied)
            assertTrue(applied.contains("helper}"), applied)
            assertFalse(applied.contains("Second"), applied)
            assertTrue(applied.contains("return helper()"), applied)
        }
    }

    private fun assertAppliedFix(
        source: String,
        code: String,
        title: String,
        assertText: (String) -> Unit,
    ) {
        withActions(source, code) { session, uri, text, actions ->
            assertText(applyAndCheck(session, uri, text, actions, code, title))
        }
    }

    /** 编辑应用后发送真实 didChange，确认触发诊断消失且不引入新的语义错误。 */
    private fun applyAndCheck(
        session: LspIntegrationTestSession,
        uri: String,
        text: String,
        actions: List<CodeAction>,
        code: String,
        title: String,
    ): String {
        val action =
            actions.singleOrNull { it.title == title }
                ?: error("缺少唯一修复 '$title'，实际=${actions.map { it.title }}")
        assertEquals(CodeActionKind.QuickFix, action.kind)
        assertEquals(
            code,
            action.diagnostics
                ?.single()
                ?.code
                ?.left,
        )
        val resolved = session.resolveCodeAction(action)
        val edits =
            resolved.edit
                ?.changes
                ?.get(uri)
                .orEmpty()
        assertFalse(edits.isEmpty(), "修复必须产出实际编辑")
        val applied = LspEditApplicator.apply(text, edits, uri)
        session.changeDocument(uri, applied, version = 2)
        val after = diagnostics(session, uri)
        assertFalse(after.any { it.code?.left == code }, "应用后诊断应消失：$after\n$applied")
        assertTrue(after.none { it.severity == DiagnosticSeverity.Error }, "应用后不得产生语义错误：$after\n$applied")
        return applied
    }

    /** 从当前快照选择具体诊断范围，避免文件中其它诊断影响 codeAction 的范围过滤。 */
    private fun withActions(
        source: String,
        code: String,
        additionalSources: Map<String, String> = emptyMap(),
        block: (LspIntegrationTestSession, String, String, List<CodeAction>) -> Unit,
    ) {
        val builder = LspWorkspaceFixtureBuilder().source("main.cj", source)
        additionalSources.forEach { (path, content) -> builder.source(path, content) }
        builder.build().use { fixture ->
            createSession(fixture.initializeParams()).use { session ->
                val uri = fixture.uri("src/main.cj")
                val text = fixture.text("src/main.cj")
                session.openDocument(uri, text)
                val diagnostic =
                    diagnostics(session, uri).firstOrNull { it.code?.left == code }
                        ?: error("夹具必须产生 $code：${diagnostics(session, uri)}")
                val context = CodeActionContext(listOf(diagnostic)).apply { only = listOf(CodeActionKind.QuickFix) }
                val actions =
                    session
                        .codeAction(CodeActionParams(TextDocumentIdentifier(uri), diagnostic.range, context))
                        .mapNotNull { it.right }
                block(session, uri, text, actions)
            }
        }
    }

    private fun diagnostics(
        session: LspIntegrationTestSession,
        uri: String,
    ): List<Diagnostic> = session.documentDiagnostic(session.documentDiagnosticParams(uri)).relatedFullDocumentDiagnosticReport.items
}
