package org.cangnova.cangjie.cfir.analysis.tests

import com.intellij.lang.PsiBuilderFactory
import com.intellij.openapi.util.TextRange
import org.cangnova.cangjie.CjInMemoryTextSourceFile
import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithSource
import org.cangnova.cangjie.cfir.diagnostics.impl.DiagnosticsCollectorImpl
import org.cangnova.cangjie.cfir.lightTree.LightTree2Cfir
import org.cangnova.cangjie.cfir.pipeline.runCheckers
import org.cangnova.cangjie.cfir.resolve.providers.CfirProviderImpl
import org.cangnova.cangjie.cfir.resolve.providers.cfirProvider
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroConstructionResult
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroConstructionService
import org.cangnova.cangjie.cfir.resolve.providers.macro.buildPreMacroRawFiles
import org.cangnova.cangjie.cfir.resolve.providers.macro.expandWithDefaultContext
import org.cangnova.cangjie.cfir.resolve.providers.macro.recordExpandedRawFilesOnce
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.cangjieScopeProvider
import org.cangnova.cangjie.lexer.CangJieLexer
import org.cangnova.cangjie.parsing.CangJieLightParser
import org.cangnova.cangjie.parsing.CangJieParserDefinition
import org.cangnova.cangjie.source.CjBinarySourceElement
import org.cangnova.cangjie.source.CjLightSourceElement
import org.cangnova.cangjie.source.toSourceLinesMapping
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File
import org.junit.jupiter.api.Assertions as JupiterAssertions

/**
 * 依赖库函数的返回不变性诊断保留真实二进制来源；源码接口仅作为 related information。
 * 二进制 0 offset 属于不可绘制的来源协议，不能成为当前 LightTree 文件的 inline marker。
 */
class CfirBinaryInheritanceDiagnosticsLightTreeTest : AbstractCfirAnalysisResolveTest() {
    @BeforeEach
    fun setUpFixture() = setUp()

    @AfterEach
    fun tearDownFixture() = tearDown()

    @Test
    fun stringBuilderAppendInvarianceKeepsTheLibrarySourceAndSourceInterfaceNote() {
        assertBinaryReturnInvariance(
            fixtureName = "invariant_override_returntype_03.cj",
            interfaceName = "I",
            functionName = "append",
            libraryFileName = "string_builder.cj",
            libraryLine = 155,
        )
    }

    @Test
    fun stringCloneInvarianceKeepsTheLibrarySourceAndSourceInterfaceNote() {
        assertBinaryReturnInvariance(
            fixtureName = "invariant_override_returntype_04.cj",
            interfaceName = "LiteralValue",
            functionName = "clone",
            libraryFileName = "string.cj",
            libraryLine = 238,
        )
    }

    private fun assertBinaryReturnInvariance(
        fixtureName: String,
        interfaceName: String,
        functionName: String,
        libraryFileName: String,
        libraryLine: Int,
    ) {
        val fixture = resolveTestDataPath("cfir/analysis-tests/testData/binaryInheritanceDiagnostics/$fixtureName")
        val text =
            fixture
                .readText(Charsets.UTF_8)
                .replace("\r\n", "\n")
                .replace(Regex("<![^>]*!>|<!>"), "")
        val session = createTestSession()
        val file = buildFile(session, fixture, text)
        resolveToPhase(file, session, targetPhase)
        val sourceInterface =
            file.declarations.filterIsInstance<CfirInterface>().single {
                it.name.asString() == interfaceName
            }
        val sourceFunction =
            sourceInterface.declarations.filterIsInstance<CfirNamedFunction>().single {
                it.name.asString() == functionName
            }
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        val errors = diagnostics.diagnostics.filter { it.severity.isError }
        val description = diagnostics.diagnostics.joinToString { "${it.factoryName}: ${it.renderMessage()}" }
        assertEquals(listOf("CFIR_RETURN_TYPE_INVARIANCE"), errors.map { it.factoryName }, description)

        val diagnostic = assertInstanceOf(CjDiagnosticWithSource::class.java, errors.single())
        val source = assertInstanceOf(CjBinarySourceElement::class.java, diagnostic.element)
        assertEquals(0, source.startOffset)
        assertEquals(0, source.endOffset)
        assertEquals(TextRange(0, 0), diagnostic.firstRange)
        JupiterAssertions.assertNotNull(source.binaryFilePath, "主诊断必须来自真实库声明")
        val location = checkNotNull(source.sourceLocation) { "库诊断必须保留序列化的原始源码位置" }
        assertTrue(location.filePath.replace('\\', '/').endsWith(libraryFileName), location.filePath)
        assertEquals(libraryLine, location.line, location.toString())
        // 主诊断使用 CJO 的 identifierPos（成员名）；声明起点的 public 列不是这个 source。
        assertEquals(17, location.column, location.toString())

        val note = diagnostic.relatedInformation.single()
        assertEquals("cannot override/implement the following function", note.message)
        assertNull(note.sourceLocation, "源码接口说明不能借用库声明的位置")
        val noteSource = assertInstanceOf(CjLightSourceElement::class.java, note.element)
        val declarationSource = checkNotNull(sourceFunction.source)
        assertTrue(
            noteSource.startOffset >= declarationSource.startOffset &&
                noteSource.endOffset <= declarationSource.endOffset,
            "相关说明必须属于当前接口的真实声明：${noteSource.startOffset}..${noteSource.endOffset}",
        )
        JupiterAssertions.assertEquals(
            functionName,
            text.substring(noteSource.startOffset, noteSource.endOffset),
            "相关说明必须保留源码接口成员的完整名称 token",
        )
    }

    private fun buildFile(
        session: CfirSession,
        source: File,
        text: String,
    ): CfirFile {
        val builder = PsiBuilderFactory.getInstance().createBuilder(CangJieParserDefinition(), CangJieLexer(), text)
        val preMacroFile =
            LightTree2Cfir(session, session.cangjieScopeProvider).buildPreMacroCfirFile(
                CangJieLightParser.parse(builder, languageModuleName = ""),
                CjInMemoryTextSourceFile(source.name, source.invariantSeparatorsPath, text),
                text.toSourceLinesMapping(),
            )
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
