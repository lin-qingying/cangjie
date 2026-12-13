package org.cangnova.cangjie.cfir.analysis.tests

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithSource
import org.cangnova.cangjie.cfir.diagnostics.impl.DiagnosticsCollectorImpl
import org.cangnova.cangjie.cfir.expressions.CfirResolvedQualifier
import org.cangnova.cangjie.cfir.pipeline.runCheckers
import org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** 包限定符改写后保留真实 lexical alias，unused-import 继续消费实际名称与类目标。 */
class CfirImportUsageProductsTest : AbstractCfirAnalysisResolveTest() {
    @BeforeEach
    fun setUpFixture() = setUp()

    @AfterEach
    fun tearDownFixture() = tearDown()

    @Test
    fun qualifiedPackageCallsKeepTheirLexicalNamesAndClassTargets() {
        for (packageAlias in listOf(false, true)) {
            val selected = if (packageAlias) "mycol" else "collection"
            val source =
                """
                import std.collection.ArrayList as mylist
                import std.collection.ArrayList
                import std.collection
                import std.collection as mycol
                main(): Int64 {
                    let values = $selected.ArrayList<Int64>(10)
                    return values.size
                }
                """.trimIndent()
            val session = createTestSession()
            val file = createCjFile("importUsage", source).toCfirFile(session)
            resolveToPhase(file, session, targetPhase)
            val qualifiers = mutableListOf<CfirResolvedQualifier>()
            file.accept(
                object : CfirVisitorVoid() {
                    override fun visitElement(element: CfirElement) {
                        if (element is CfirResolvedQualifier) qualifiers += element
                        element.acceptChildren(this)
                    }
                },
            )
            assertTrue(qualifiers.any { it.referenceName.asString() == selected && it.qualifierSymbol == null })
            val unused =
                file.imports.filter {
                    it.aliasName?.asString() == "mylist" ||
                        if (packageAlias) {
                            it.aliasName == null && it.importedFqName?.asString() == "std.collection"
                        } else {
                            it.aliasName?.asString() == "mycol"
                        }
                }
            val diagnostics = DiagnosticsCollectorImpl()
            session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
            val unusedDiagnostics = diagnostics.diagnostics.filter { it.factoryName == "CFIR_UNUSED_IMPORT" }
            assertEquals(
                unused.map { checkNotNull(it.source).startOffset }.sorted(),
                unusedDiagnostics.map { (it as CjDiagnosticWithSource).element.startOffset }.sorted(),
            )
        }
    }

    /** 单纯类型引用区分 alias；构造器或成员使用同时消费真实 outer declaration 名称。 */
    @Test
    fun aliasesAndOriginalNamesKeepDistinctSignatureUsage() {
        for (constructValue in listOf(false, true)) {
            val declaration =
                if (constructValue) {
                    "func probe(): Int64 { let values = Alias<Int64>(); return values.size }"
                } else {
                    "func probe(values: Alias<Int64>): Int64 { return 0 }"
                }
            val source =
                """
                import std.collection.ArrayList as Alias
                import std.collection.ArrayList
                $declaration
                main() {}
                """.trimIndent()
            val session = createTestSession()
            val file = createCjFile("aliasUsage", source).toCfirFile(session)
            resolveToPhase(file, session, targetPhase)
            val diagnostics = DiagnosticsCollectorImpl()
            session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
            val unused = diagnostics.diagnostics.filter { it.factoryName == "CFIR_UNUSED_IMPORT" }
            val expected =
                if (constructValue) {
                    emptyList()
                } else {
                    listOf(checkNotNull(file.imports.single { it.aliasName == null }.source).startOffset)
                }
            assertEquals(expected, unused.map { (it as CjDiagnosticWithSource).element.startOffset })
        }
    }
}
