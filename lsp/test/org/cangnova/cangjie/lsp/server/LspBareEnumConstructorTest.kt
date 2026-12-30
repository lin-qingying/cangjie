package org.cangnova.cangjie.lsp.server

import org.cangnova.cangjie.lsp.framework.AbstractLspIntegrationTest
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.cangnova.cangjie.lsp.testkit.LspIntegrationTestConnection
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.eclipse.lsp4j.DefinitionParams
import org.eclipse.lsp4j.Location
import org.eclipse.lsp4j.Range
import org.eclipse.lsp4j.ReferenceContext
import org.eclipse.lsp4j.ReferenceParams
import org.eclipse.lsp4j.TextDocumentIdentifier
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 与 IDEA 的真实 indexed fixture 使用相同两文件场景，保留完整正文诊断并验证包级 enum constructor。 */
class LspBareEnumConstructorTest : AbstractLspIntegrationTest() {
    override val autoCreateDefaultSession = false

    @Test
    fun protectedPackageConstructorResolvesInMemberArgumentsAndPreservesFullBodyDiagnostics() {
        LspWorkspaceFixtureBuilder().source("EnumFiles.cj", ENUM_SOURCE).source("Main.cj", MAIN_SOURCE).build().use { fixture ->
            LspIntegrationTestConnection.create(defaultServerOptions()).use { connection ->
                connection.initialize(fixture.initializeParams())
                connection.initialized()
                val uri = fixture.uri("src/Main.cj")
                connection.openDocument(uri, MAIN_SOURCE)
                val published =
                    connection.awaitPublishedDiagnostics(uri) { report ->
                        report.version == 1 && report.diagnostics.any { it.code?.left == "RETURN_TYPE_MISMATCH" }
                    }
                assertFalse(published.diagnostics.any { it.code?.left?.startsWith("UNRESOLVED") == true }, published.diagnostics.toString())
                assertEquals(1, published.diagnostics.count { it.code?.left == "RETURN_TYPE_MISMATCH" }, "独立 badReturn 必须保持完整正文检查")
                val pull = connection.documentDiagnostic(connection.documentDiagnosticParams(uri))
                assertTrue(pull.isRelatedFullDocumentDiagnosticReport)
                assertFalse(pull.relatedFullDocumentDiagnosticReport.items.any { it.code?.left?.startsWith("UNRESOLVED") == true })
                assertEquals(1, pull.relatedFullDocumentDiagnosticReport.items.count { it.code?.left == "RETURN_TYPE_MISMATCH" })
                val main = LspTextDocument(uri, "cangjie", 1, MAIN_SOURCE)
                val enumUri = fixture.uri("src/EnumFiles.cj")
                val enums = LspTextDocument(enumUri, "cangjie", 0, ENUM_SOURCE)
                val target =
                    Location(
                        enumUri,
                        Range(
                            enums.positionAt(ENUM_SOURCE.indexOf("Unsigned")),
                            enums.positionAt(ENUM_SOURCE.indexOf("Unsigned") + "Unsigned".length),
                        ),
                    )
                val argumentOffset = MAIN_SOURCE.lastIndexOf("Unsigned")
                val definition = connection.definition(DefinitionParams(TextDocumentIdentifier(uri), main.positionAt(argumentOffset + 1)))
                val locations = if (definition.isLeft) definition.left else definition.right.map { Location(it.targetUri, it.targetRange) }
                assertEquals(listOf(target), locations)
                val expectedUses =
                    listOf(MAIN_SOURCE.indexOf("Unsigned"), argumentOffset).map { offset ->
                        Location(uri, Range(main.positionAt(offset), main.positionAt(offset + "Unsigned".length)))
                    }
                for (includeDeclaration in listOf(false, true)) {
                    val references =
                        connection.references(
                            ReferenceParams(
                                TextDocumentIdentifier(uri),
                                main.positionAt(argumentOffset + 1),
                                ReferenceContext(includeDeclaration),
                            ),
                        )
                    val expected = if (includeDeclaration) expectedUses + target else expectedUses
                    assertEquals(expected.size, references.size)
                    assertEquals(expected.toSet(), references.toSet())
                }
            }
        }
    }

    private companion object {
        val ENUM_SOURCE =
            """
            protected package enumprobe
            protected enum ColumnFlag {
                | Unsigned
            }
            """.trimIndent()
        val MAIN_SOURCE =
            """
            protected package enumprobe
            protected class ColumnDefinition {
                public func hasFlag(flag: ColumnFlag): Bool {
                    match (flag) { case Unsigned => true }
                }
            }
            protected func use(definition: ColumnDefinition): Bool {
                return definition.hasFlag(Unsigned)
            }
            protected func badReturn(value: Bool): Int64 { return value }
            """.trimIndent()
    }
}
