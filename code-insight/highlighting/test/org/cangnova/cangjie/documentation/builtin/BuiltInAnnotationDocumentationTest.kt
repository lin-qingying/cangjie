package org.cangnova.cangjie.documentation.builtin

import org.cangnova.cangjie.annotations.BuiltInAnnotationRegistry
import org.cangnova.cangjie.documentation.api.DeclarationsSection
import org.cangnova.cangjie.documentation.api.DocumentationBody
import org.cangnova.cangjie.documentation.api.DocumentationContent
import org.cangnova.cangjie.documentation.api.DocumentationLink
import org.cangnova.cangjie.documentation.api.LinkEntry
import org.cangnova.cangjie.documentation.api.SubpackagesSection
import org.cangnova.cangjie.documentation.html.HtmlDocumentationRenderer
import org.cangnova.cangjie.documentation.markdown.MarkdownDocumentationRenderer
import org.cangnova.cangjie.documentation.resolve.DocumentationMode
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.parsing.CangJieParserDefinition
import org.cangnova.cangjie.rendering.CangJieSemanticKind
import org.cangnova.cangjie.test.testFramework.CjParsingTestCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BuiltInAnnotationDocumentationTest :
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
    fun `every registered built-in annotation has full and hint documentation`() {
        for (sourceName in BuiltInAnnotationRegistry.bySourceName.keys) {
            val full = BuiltInAnnotationDocumentation.content(sourceName, DocumentationMode.FULL)
            assertNotNull(full, "内置注解 @$sourceName 必须提供 FULL 快速文档")
            assertTrue(full.definition.startsWith("@$sourceName"), "定义头应以 @$sourceName 开头，实际 ${full.definition}")
            assertTrue(!full.body?.description.isNullOrBlank(), "内置注解 @$sourceName 必须有非空文档正文")

            val hint = BuiltInAnnotationDocumentation.content(sourceName, DocumentationMode.HINT)
            assertNotNull(hint, "内置注解 @$sourceName 必须提供 HINT 文档")
            assertNull(hint.body, "HINT 模式不应包含文档正文")
        }
    }

    @Test
    fun `Frozen and Deprecated render exact signature and semantic annotations`() {
        val frozen = requireNotNull(BuiltInAnnotationDocumentation.content("Frozen", DocumentationMode.FULL))
        assertEquals("@Frozen", frozen.definition)
        assertTrue(!frozen.body?.description.isNullOrBlank())

        val deprecated = requireNotNull(BuiltInAnnotationDocumentation.content("Deprecated", DocumentationMode.FULL))
        assertContains(deprecated.definition, "@Deprecated[")
        assertContains(deprecated.definition, "message: String = \"\"")
        assertContains(deprecated.definition, "since!: String")
        assertContains(deprecated.definition, "strict!: Bool = false")
        assertTrue(
            deprecated.definitionAnnotations.any { it.kind == CangJieSemanticKind.PARAMETER },
            "内置注解参数名应带 PARAMETER 语义标注",
        )
    }

    @Test
    fun `unknown annotation name returns null`() {
        assertNull(BuiltInAnnotationDocumentation.content("CustomUserAnnotation", DocumentationMode.FULL))
        assertNull(BuiltInAnnotationDocumentation.content(null, DocumentationMode.FULL))
    }

    @Test
    fun `HTML and Markdown render package declarations and subpackages sections`() {
        val body =
            DocumentationBody(
                sections =
                    listOf(
                        DeclarationsSection(
                            entries =
                                listOf(
                                    LinkEntry("EmitMarker", "", DocumentationLink("EmitMarker", "demo.macros.EmitMarker")),
                                    LinkEntry("Helper", "", DocumentationLink("Helper", "demo.macros.Helper")),
                                ),
                            overflowCount = 3,
                        ),
                        SubpackagesSection(
                            entries =
                                listOf(
                                    LinkEntry("core", "", DocumentationLink("core", "std.core")),
                                ),
                        ),
                    ),
            )
        val html = HtmlDocumentationRenderer(project).renderBody(body)
        assertContains(html, "EmitMarker")
        assertContains(html, "Helper")
        assertContains(html, "core")
        assertContains(html, "3")

        val markdown =
            MarkdownDocumentationRenderer().render(
                DocumentationContent(
                    definition = "macro package demo.macros",
                    body = body,
                    container = null,
                ),
            )
        assertContains(markdown, "`EmitMarker`")
        assertContains(markdown, "`Helper`")
        assertContains(markdown, "`core`")
    }
}
