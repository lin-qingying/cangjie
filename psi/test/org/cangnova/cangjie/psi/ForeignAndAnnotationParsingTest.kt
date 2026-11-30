package org.cangnova.cangjie.psi

import com.intellij.psi.PsiErrorElement
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.annotations.BuiltInAnnotationRegistry
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.lexer.CjTokens
import org.cangnova.cangjie.parsing.CangJieParserDefinition
import org.cangnova.cangjie.parsing.collectParsingDiagnostics
import org.cangnova.cangjie.psi.stubs.CangJieFeaturesDirectiveStub
import org.cangnova.cangjie.psi.stubs.CangJieFileStub
import org.cangnova.cangjie.psi.stubs.elements.CjFileStubBuilder
import org.cangnova.cangjie.test.testFramework.CjParsingTestCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * FFI 声明容器及注解语法结构契约。
 *
 * 语法依据官方 v1.0.0 的 ParseAnnotations.cpp；
 * 这里断言 token、参数和归属，合法声明目标由 FFI 双路语义矩阵另行验证。
 */
class ForeignAndAnnotationParsingTest : CjParsingTestCase(
    dataPath = "",
    fileExt = "cj",
    fileType = CangJieFileType.INSTANCE,
    CangJieParserDefinition(),
) {
    @BeforeEach
    fun setUpFixture() {
        setUp()
    }

    @AfterEach
    fun tearDownFixture() {
        tearDown()
    }

    /** foreign block 保留自己的函数容器，后续顶层声明不能被其吞入。 */
    @Test
    fun foreignBlockPreservesFunctionOwnershipAndForeignToken() {
        val file = parse(
            "foreignOwnership",
            """
            foreign {
                func readNative(value: CPointer<Int32>): Int32
                func writeNative(value: CPointer<Int32>, replacement: Int32): Unit
            }
            foreign func directNative(): Unit
            func ordinary(): Unit {}
            """.trimIndent(),
        )
        val directive = PsiTreeUtil.getChildrenOfTypeAsList(file, CjForeignDirective::class.java).single()
        assertNotNull(directive.node.findChildByType(CjTokens.FOREIGN_KEYWORD))
        val body = checkNotNull(directive.body)
        val members = body.declarations.filterIsInstance<CjNamedFunction>()
        assertEquals(listOf("readNative", "writeNative"), members.map { it.name })
        members.forEach { assertSame(body, it.parent) }

        val topLevelFunctions = PsiTreeUtil.getChildrenOfTypeAsList(file, CjNamedFunction::class.java)
        assertEquals(listOf("directNative", "ordinary"), topLevelFunctions.map { it.name })
        assertTrue(topLevelFunctions.first().hasModifier(CjTokens.FOREIGN_KEYWORD))
        assertFalse(topLevelFunctions.last().hasModifier(CjTokens.FOREIGN_KEYWORD))
    }

    /** foreign C 的变长参数保留为签名标记，不伪造参数名或参数类型。 */
    @Test
    fun foreignVariadicParameterPreservesEllipsisMarker() {
        val file = parse(
            "foreignVariadicParameter",
            "foreign func printf(format: CPointer<UInt8>, ...): Int32",
        )
        val function = file.declarations.filterIsInstance<CjNamedFunction>().single()
        assertEquals(listOf("format: CPointer<UInt8>", "..."), function.valueParameterList?.parameters?.map { it.text.trim() })
    }

    /** 专用参数语法必须各自保留完整注解节点，不被解析成调用或宏输入碎片。 */
    @Test
    fun builtInArgumentFormsPreserveTheirAnnotationNodes() {
        val annotationForms = listOf(
            "C" to "@C",
            "CallingConv" to "@CallingConv[CDECL]",
            "Attribute" to "@Attribute[customFlag, \"backendFlag\"]",
            "Intrinsic" to "@Intrinsic",
            "OverflowThrowing" to "@OverflowThrowing",
            "OverflowWrapping" to "@OverflowWrapping[wrapping]",
            "OverflowSaturating" to "@OverflowSaturating",
            "FastNative" to "@FastNative",
            "ConstSafe" to "@ConstSafe",
            "Annotation" to "@Annotation[target: [Type, GlobalFunction, Extension]]",
            "Deprecated" to "@Deprecated[message: \"old\", since: \"1.1\", strict: true]",
            "Frozen" to "@Frozen",
        )
        for ((name, form) in annotationForms) {
            val descriptor = BuiltInAnnotationRegistry.findLanguageBuiltIn(name)
            assertNotNull(descriptor, name)
            val packageHeader = if (descriptor?.standardLibraryOnly == true) "package std.annotation_forms\n\n" else ""
            val file = parse("annotation$name", "$packageHeader$form\nfunc annotated(): Unit {}")
            val annotation = annotations(file).singleOrNull()
            assertNotNull(annotation, "no annotation PSI for $name: $form")
            assertEquals(
                expected = name,
                actual = annotation.shortName?.asString(),
                message = "$form; type=${annotation.typeReference?.text}; short=${annotation.shortName?.asString()?.toList()}",
            )
            assertEquals(expected = form, actual = annotation.text, message = form)
            assertFalse(annotation.isCompileTimeVisible, form)
            assertEquals(descriptor != null, annotation.isBuiltInAnnotation, form)
            if (name == "CallingConv") {
                assertEquals(CallingConvention.CDECL, annotation.callingConvention, form)
            }
        }
    }

    /**
     * 1.1.x 平台注解在 parser 层保留普通 annotation 结构，不降级为宏；
     * 其语言 builtin 身份按官方 parser 目录判定，不由 PSI 层凭短名投影出平台 kind。
     *
     * 官方 `IsBuiltinAnnotation`（`external/cangjie_compiler/src/Parse/ParseAnnotations.cpp`）
     * 只看 `@` 后的**第一个标识符**是否命中 `NAME_TO_ANNO_KIND`
     * （`include/cangjie/Parse/Parser.h`，其中含 `JavaMirror`）：因此未限定 `@JavaMirror`
     * 属于语言 builtin 身份，限定形式 `@interoplib.interop.JavaMirror` 的首个标识符
     * `interoplib` 不命中、只是普通 annotation。`cjc 1.0.5` 探针同形源码对未限定形式零诊断，
     * 对限定形式报 `macro_undefined_pkg_name`。
     */
    @Test
    fun javaMirrorBuiltinIdentityDistinguishesBareAndQualifiedNames() {
        val file = parse(
            "platformAnnotationSurface",
            """
            @JavaMirror["java.lang.Object"]
            public class JObject {}

            @interoplib.interop.JavaMirror["java.lang.Object"]
            public class QualifiedJObject {}
            """.trimIndent(),
        )
        val entries = annotations(file)
        assertEquals(listOf("JavaMirror", "JavaMirror"), entries.map { it.shortName?.asString() })
        assertEquals("@JavaMirror[\"java.lang.Object\"]", entries[0].text)
        assertEquals("@interoplib.interop.JavaMirror[\"java.lang.Object\"]", entries[1].text)
        assertEquals(
            listOf(true, false),
            entries.map { it.isBuiltInAnnotation },
            "未限定 spelling 命中官方 NAME_TO_ANNO_KIND；限定形式的首个标识符不命中",
        )
    }

    /** @ 与 @! 的区别属于语法来源，不能从名称或声明类型推断。 */
    @Test
    fun systemAnnotationsPreserveCompileTimeVisibilityAndNamedArguments() {
        val file = parse(
            "compileTimeVisibility",
            """
            @Deprecated[message: "runtime"]
            @!APILevel[since: "1.1", syscap: "SystemCapability.Test"]
            @!Hide[isChecked: true]
            func platformFunction(): Unit {}
            """.trimIndent(),
        )
        val annotations = annotations(file)
        assertEquals(listOf("Deprecated", "APILevel", "Hide"), annotations.map { it.shortName?.asString() })
        assertEquals(listOf(false, true, true), annotations.map { it.isCompileTimeVisible })
        val apiLevel = annotations[1]
        assertEquals(listOf("since", "syscap"), apiLevel.valueArguments.map { it.getArgumentName()?.asName?.asString() })
        assertEquals(listOf("\"1.1\"", "\"SystemCapability.Test\""), apiLevel.valueArguments.map { it.getArgumentExpression()?.text })
        assertEquals(listOf("isChecked"), annotations[2].valueArguments.map { it.getArgumentName()?.asName?.asString() })
    }

    /** 官方保留字内置注解不允许用 @! 转成自定义注解。 */
    @Test
    fun compileTimePrefixRejectsReservedBuiltInSpellings() {
        for (name in listOf("C", "Deprecated", "CallingConv")) {
            val source = "@!$name\nfunc rejected(): Unit {}"
            val file = createPsiFile("reservedCompileTime$name", source) as CjFile
            assertTrue(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java).isNotEmpty(), source)
        }
    }

    /** 注解化 lambda 保留独立注解身份，mock 的 test mode 限制属于后续语义阶段。 */
    @Test
    fun lambdaAnnotationsKeepTheirExpressionOwnership() {
        val file = parse(
            "annotationLambdas",
            """
            func expressions(): Unit {
                let mockable = @EnsurePreparedToMock { => () }
                let wrapping = { => 1 }
            }
            """.trimIndent(),
        )
        val annotatedExpressions = PsiTreeUtil.findChildrenOfType(file, CjAnnotatedExpression::class.java)
        assertEquals(listOf("EnsurePreparedToMock"),
            annotatedExpressions.flatMap { it.annotationEntries }.map { it.shortName?.asString() })
        assertEquals(2, PsiTreeUtil.findChildrenOfType(file, CjLambdaExpression::class.java).size)
    }

    /** NonProduct 属于 features directive，不能漂移成后续函数的声明注解。 */
    @Test
    fun nonProductStaysOnFeaturesDirective() {
        val file = parse(
            "nonProductFeatures",
            """
            @NonProduct
            features { sample.api, sample.detail }

            package feature_contract

            func following(): Unit {}
            """.trimIndent(),
        )
        assertEquals(listOf("NonProduct"), file.featuresDirective?.annotationEntries?.map { it.shortName?.asString() })
        assertEquals(listOf("sample.api", "sample.detail"), file.featuresDirective?.featureIds)
        val following = PsiTreeUtil.findChildrenOfType(file, CjNamedFunction::class.java).single()
        assertEquals("following", following.name)
        assertTrue(PsiTreeUtil.findChildrenOfType(following, CjAnnotation::class.java).isEmpty())
    }

    /** features header 在 source PSI 与 file stub 之间保留同一组 feature id。 */
    @Test
    fun featuresDirectiveIsAvailableFromFileStub() {
        val file = parse(
            "featuresStub",
            """
            @NonProduct
            features { sample.api, sample.detail }
            package feature_contract
            func following(): Unit {}
            """.trimIndent(),
        )
        val stub = (CjFileStubBuilder().buildStubTree(file) as CangJieFileStub)
            .childrenStubs
            .filterIsInstance<CangJieFeaturesDirectiveStub>()
            .single()
        assertEquals(listOf("sample.api", "sample.detail"), stub.featureIds)
        assertEquals(stub.featureIds, stub.psi.featureIds)
        assertEquals(listOf("NonProduct"), stub.psi.annotationEntries.map { it.shortName?.asString() })
    }

    /** 原始源码中的 IfAvailable 是普通宏；只有宏展开后的特定入口生成专用表达式。 */
    @Test
    fun ifAvailableKeepsItsExpressionForm() {
        val file = parse(
            "ifAvailableExpression",
            """
            func available(): Unit {
                @IfAvailable(level: 19, { => () }, { => () })
            }
            """.trimIndent(),
        )
        assertTrue(annotations(file).none { it.shortName?.asString() == "IfAvailable" })
        val expressions = PsiTreeUtil.findChildrenOfType(file, CjMacroExpression::class.java)
        assertEquals(1, expressions.size)
        assertEquals("IfAvailable", expressions.single().text.substringBefore('(').removePrefix("@"))
        assertTrue(PsiTreeUtil.findChildrenOfType(file, CjIfAvailableExpression::class.java).isEmpty())
    }

    @Test
    fun unattachedBuiltInAnnotationKeepsFollowingReturn() {
        for (prefix in listOf("@Deprecated", "@Deprecated[\"reason\"]", "@When[os == \"Linux\"]")) {
            val source = "func verify() {\n    $prefix\n    return\n}"
            val file = createPsiFile("unattachedAnnotation", source) as CjFile
            val function = file.declarations.filterIsInstance<CjNamedFunction>().single()
            val block = checkNotNull(function.bodyBlockExpression)

            val invalid = block.statements.filterIsInstance<CjInvalidDeclaration>().single()
            assertEquals(prefix, invalid.text.trimEnd())
            assertSame(block, invalid.parent)
            val returnExpression = block.statements.filterIsInstance<CjReturnExpression>().single()
            assertEquals("return", returnExpression.text)
            assertSame(block, returnExpression.parent)

            val diagnostic = file.collectParsingDiagnostics().single()
            val returnOffset = source.indexOf("return")
            assertTrue(diagnostic.isError)
            assertEquals(returnOffset, diagnostic.startOffset)
            assertEquals(returnOffset + "return".length, diagnostic.endOffset)
            assertEquals("expected declaration, found keyword 'return'", diagnostic.message)
        }
    }

    @Test
    fun unattachedBuiltInAnnotationKeepsClosingBrace() {
        val source = "func verify() {\n    @Deprecated\n}\nfunc following() {}"
        val file = createPsiFile("annotationBeforeBrace", source) as CjFile
        val functions = file.declarations.filterIsInstance<CjNamedFunction>()
        assertEquals(listOf("verify", "following"), functions.map { it.name })
        val block = checkNotNull(functions.first().bodyBlockExpression)
        assertEquals("@Deprecated", block.statements.filterIsInstance<CjInvalidDeclaration>().single().text.trimEnd())

        val diagnostic = file.collectParsingDiagnostics().single()
        assertTrue(diagnostic.isError)
        assertEquals(source.indexOf('}'), diagnostic.startOffset)
        assertEquals(source.indexOf('}') + 1, diagnostic.endOffset)
        assertEquals("expected declaration, found '}'", diagnostic.message)
    }

    private fun parse(name: String, source: String): CjFile {
        val file = createPsiFile(name, source) as CjFile
        val errors = PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java)
        assertTrue(errors.isEmpty(), "$name: ${errors.joinToString { it.errorDescription }}\n$source")
        return file
    }

    private fun annotations(file: CjFile): List<CjAnnotation> =
        file.declarations
            .filterIsInstance<CjAnnotated>()
            .flatMap { it.annotationEntries }
            .sortedBy { it.textOffset }
}
