package org.cangnova.cangjie.parsing

import com.intellij.lang.PsiBuilderFactory
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.lexer.CangJieLexer
import org.cangnova.cangjie.messages.CangJieParsingBundle
import org.cangnova.cangjie.messages.ParsingDiagnostic
import org.cangnova.cangjie.messages.ParsingDiagnosticHint
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.test.testFramework.CjParsingTestCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import kotlin.test.Test

/** 包修饰符由共享 parser 校验；语法错误场景不放入 CFIR 语义诊断夹具。 */
class PackageModifierParsingTest :
    CjParsingTestCase(
        dataPath = "",
        fileExt = "cj",
        fileType = CangJieFileType.INSTANCE,
        CangJieParserDefinition(),
    ) {
    @BeforeEach
    fun setUpFixture() = setUp()

    @AfterEach
    fun tearDownFixture() = tearDown()

    @Test
    fun privatePackagePreservesDeclarationAndReportsModifier() {
        val text = "private package pkgmodprivate\n\nclass PrivatePkgMarked {\n}"
        val expected =
            ParsingDiagnostic(
                0,
                "private".length,
                CangJieParsingBundle.message("parsing.error.modifier.in.scope", "private", "package declaration", ""),
                hints =
                    listOf(
                        ParsingDiagnosticHint(
                            "private ".length,
                            "private package".length,
                            CangJieParsingBundle.message("parsing.error.hint.on", "package declaration"),
                        ),
                    ),
            )
        assertBoth(text, listOf(expected))
    }

    @Test
    fun supportedPackageVisibilitiesAreLegal() {
        for (modifier in listOf("public", "protected", "internal")) {
            assertBoth("$modifier package pkgmod\n\nclass Marked {}", emptyList())
        }
    }

    private fun assertBoth(
        text: String,
        expected: List<ParsingDiagnostic>,
    ) {
        val file = createPsiFile("packageModifiers", text) as CjFile
        val psi = file.collectParsingDiagnosticPublication().diagnostics
        val builder = PsiBuilderFactory.getInstance().createBuilder(CangJieParserDefinition(), CangJieLexer(), text)
        builder.setDebugMode(true)
        val light = parseLightWithPsiInput(file, builder).diagnostics
        val context = checkNotNull(publishedParserSeed(file).sourceContext)
        assertLegacyParsingDiagnostics(expected, psi, context, "PSI: $text")
        assertLegacyParsingDiagnostics(expected, light, context, "LightTree: $text")
        assertPublishedParsingDiagnosticParity(psi, light, context, text)
    }
}
