package org.cangnova.cangjie.cfir.analysis.tests

import com.intellij.lang.PsiBuilderFactory
import com.intellij.openapi.util.TextRange
import org.cangnova.cangjie.CjInMemoryTextSourceFile
import org.cangnova.cangjie.LanguageVersionSettingsImpl
import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors
import org.cangnova.cangjie.cfir.builder.PsiRawCfirBuilder
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticBaseContext
import org.cangnova.cangjie.cfir.diagnostics.InternalDiagnosticFactoryMethod
import org.cangnova.cangjie.cfir.diagnostics.Severity
import org.cangnova.cangjie.cfir.diagnostics.impl.DiagnosticsCollectorImpl
import org.cangnova.cangjie.cfir.lightTree.LightTree2Cfir
import org.cangnova.cangjie.cfir.pipeline.runCheckers
import org.cangnova.cangjie.cfir.resolve.providers.CfirProviderImpl
import org.cangnova.cangjie.cfir.resolve.providers.cfirProvider
import org.cangnova.cangjie.cfir.resolve.providers.macro.CfirAnnotationMetadataBuilder
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroConstructionResult
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroConstructionService
import org.cangnova.cangjie.cfir.resolve.providers.macro.buildPreMacroRawFiles
import org.cangnova.cangjie.cfir.resolve.providers.macro.expandWithDefaultContext
import org.cangnova.cangjie.cfir.resolve.providers.macro.recordExpandedRawFilesOnce
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.cangjieScopeProvider
import org.cangnova.cangjie.cfir.types.CfirErrorTypeRef
import org.cangnova.cangjie.cfir.types.CfirParenthesizedTypeRef
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.CfirUserTypeRef
import org.cangnova.cangjie.lexer.CangJieLexer
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.parsing.CangJieLightParser
import org.cangnova.cangjie.parsing.CangJieParserDefinition
import org.cangnova.cangjie.source.toSourceLinesMapping
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class CfirParenthesizedTypeDiagnosticsTest : AbstractCfirParenthesizedTypeDiagnosticsTest(false)

class CfirParenthesizedTypeDiagnosticsLightTreeTest : AbstractCfirParenthesizedTypeDiagnosticsTest(true)

/** 两个 raw 入口保留括号原型；解析错误和名称范围由真实内层引用承担，不能依赖渲染层合并重复诊断。 */
abstract class AbstractCfirParenthesizedTypeDiagnosticsTest(
    private val useLightTree: Boolean,
) : AbstractCfirAnalysisResolveTest() {
    @BeforeEach
    fun setUpFixture() = setUp()

    @AfterEach
    fun tearDownFixture() = tearDown()

    @Test
    @OptIn(InternalDiagnosticFactoryMethod::class)
    fun referencePositioningKeepsTransparentTypeBoundaries() {
        val cases =
            listOf(
                "(Box)" to "Box",
                "(((Box<Int64>)))" to "Box",
                "((Core.Array<Int64>))" to "Array",
                "((Box<Int64>, Box<Int64>))" to null,
                "((Int64) -> Box<Int64>)" to null,
                "(?Box<Int64>)" to null,
            )
        for ((type, name) in cases) {
            val source =
                """
                package type_positioning
                import std.core as Core
                class Box<T> {}
                func probe(value: $type) {}
                """.trimIndent()
            val file = buildFile(createTestSession(withStdlib = false), source)
            val typeRef = probe(file).valueParameters.single().returnTypeRef
            assertInstanceOf(CfirParenthesizedTypeRef::class.java, typeRef)
            val typeStart = source.indexOf("value: ") + "value: ".length
            val expected =
                if (name == null) {
                    TextRange(typeStart, typeStart + type.length)
                } else {
                    val nameStart = typeStart + type.indexOf(name)
                    TextRange(nameStart, nameStart + name.length)
                }
            val diagnostic =
                checkNotNull(
                    CfirErrors.GENERIC_TYPE_SHOULD_BE_USED_WITH_TYPE_ARGUMENT.on(
                        checkNotNull(typeRef.source),
                        Name.identifier("Box"),
                        null,
                        object : DiagnosticBaseContext {
                            override val languageVersionSettings = LanguageVersionSettingsImpl.DEFAULT
                        },
                    ),
                )
            assertEquals(expected, diagnostic.firstRange, type)
        }
    }

    /** 官方六处裸泛型恰好六条错误；完整收集器验证真实数量，外层原型保留而错误来源不扩到括号。 */
    @Test
    fun bareGenericDiagnosticsUseInnerSourcesOnce() {
        val source =
            """
            package type_positioning
            import std.core as Core
            class Box<T> {}
            func probe(
                plain: Array,
                single: (Array),
                nested: ((Array)),
                range: (((Range))),
                own: (Box),
                qualified: ((Core.Array))
            ) {}
            main() {}
            """.trimIndent()
        val session = createTestSession()
        val file = buildFile(session, source)
        val parameters = probe(file).valueParameters
        val originals = parameters.map { it.returnTypeRef }
        val innerSources = originals.map { checkNotNull(it.innerUserType().source) }
        val nameRanges =
            originals.map {
                val userType = it.innerUserType()
                val qualifier = userType.qualifier.last()
                val name = checkNotNull(qualifier.source)
                TextRange(name.startOffset, name.endOffset)
            }
        resolveToPhase(file, session, CfirResolvePhase.TYPES)
        parameters.forEachIndexed { index, parameter ->
            val error = assertInstanceOf(CfirErrorTypeRef::class.java, parameter.returnTypeRef)
            assertSame(originals[index], error.delegatedTypeRef)
            assertEquals(innerSources[index].startOffset, checkNotNull(error.source).startOffset)
            assertEquals(innerSources[index].endOffset, checkNotNull(error.source).endOffset)
        }
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        val genericErrors = diagnostics.diagnostics.filter { it.factoryName == "CFIR_GENERIC_TYPE_SHOULD_BE_USED_WITH_TYPE_ARGUMENT" }
        assertEquals(6, genericErrors.size)
        assertEquals(nameRanges.sortedBy { it.startOffset }, genericErrors.map { it.firstRange }.sortedBy { it.startOffset })
    }

    /** 泛型实参、多层括号、元组和函数类型均保留合法语义，不因名称定位而制造裸泛型错误。 */
    @Test
    fun validGenericTypesProduceNoErrors() {
        val source =
            """
            package type_positioning
            import std.core as Core
            class Box<T> {}
            func probe(
                plain: Array<Int64>,
                single: (Array<Int64>),
                nested: ((Array<Int64>)),
                range: (((Range<Int64>))),
                own: (Box<Int64>),
                qualified: ((Core.Array<Int64>)),
                pair: (Array<Int64>, Range<Int64>),
                callable: ((Int64) -> Int64)
            ) {}
            main() {}
            """.trimIndent()
        val session = createTestSession()
        val file = buildFile(session, source)
        resolveToPhase(file, session, CfirResolvePhase.TYPES)
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        assertEquals(emptyList<String>(), diagnostics.diagnostics.filter { it.severity == Severity.ERROR }.map { it.renderMessage() })
    }

    private fun CfirTypeRef.innerUserType(): CfirUserTypeRef {
        var reference = this
        while (reference is CfirParenthesizedTypeRef) reference = reference.innerTypeRef
        return assertInstanceOf(CfirUserTypeRef::class.java, reference)
    }

    private fun probe(file: CfirFile): CfirNamedFunction =
        file.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "probe" }

    private fun buildFile(
        session: CfirSession,
        text: String,
    ): CfirFile {
        val preMacroFile =
            if (useLightTree) {
                val builder = PsiBuilderFactory.getInstance().createBuilder(CangJieParserDefinition(), CangJieLexer(), text)
                LightTree2Cfir(session, session.cangjieScopeProvider).buildPreMacroCfirFile(
                    CangJieLightParser.parse(builder, languageModuleName = ""),
                    CjInMemoryTextSourceFile("typePositioning.cj", null, text),
                    text.toSourceLinesMapping(),
                )
            } else {
                PsiRawCfirBuilder(session, annotationMetadata = CfirAnnotationMetadataBuilder())
                    .buildPreMacroCfirFile(createCjFile("typePositioning", text))
            }
        val result =
            assertInstanceOf(
                MacroConstructionResult.Success::class.java,
                MacroConstructionService.Identity.expandWithDefaultContext(
                    pre = buildPreMacroRawFiles(session, listOf(preMacroFile)),
                    mode = MacroConstructionService.Mode.STRICT,
                ),
            )
        recordExpandedRawFilesOnce(session.cfirProvider as CfirProviderImpl, result.recordableFiles, result.registry)
        return result.recordableFiles.files.single()
    }
}
