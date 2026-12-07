package org.cangnova.cangjie.psi

import com.intellij.psi.stubs.ObjectStubSerializer
import com.intellij.psi.stubs.PsiFileStub
import com.intellij.psi.stubs.StubElement
import com.intellij.psi.stubs.StubInputStream
import com.intellij.psi.stubs.StubOutputStream
import com.intellij.util.AstLoadingFilter
import com.intellij.util.io.AbstractStringEnumerator
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.name.OperatorNameConventions
import org.cangnova.cangjie.parsing.CangJieParserDefinition
import org.cangnova.cangjie.psi.stubs.CangJieFileStub
import org.cangnova.cangjie.psi.stubs.CangJieNamedFunctionStub
import org.cangnova.cangjie.psi.stubs.elements.CjFileStubBuilder
import org.cangnova.cangjie.psi.stubs.impl.CangJieFileStubImpl
import org.cangnova.cangjie.psi.stubs.impl.deepCopy
import org.cangnova.cangjie.test.testFramework.CjParsingTestCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/** 名称、参数个数和下标 setter 形状均来自真实 stub，复制或反序列化后不能加载 AST。 */
class OperatorFunctionNameStubTest :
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
    fun sourceOperatorStubsRetainRawSpellingAndNormalizedNames() {
        assertOperatorNames(sourceStub())
    }

    @Test
    fun copiedOperatorNamesDoNotLoadTheSourceAst() {
        val copy = sourceStub().deepCopy()
        assertNull(copy.psi, "复制根没有源文件 PSI，名称查询必须使用 stub。")
        AstLoadingFilter.disallowTreeLoading<Unit, Nothing> { assertOperatorNames(copy) }
        assertNull(copy.psi, "名称查询不能为复制根建立 AST。")
    }

    @Test
    fun serializedOperatorNamesDoNotLoadTheSourceAst() {
        val restored = roundTrip(sourceStub()) as CangJieFileStub
        assertNull(restored.psi, "反序列化根没有源文件 PSI。")
        AstLoadingFilter.disallowTreeLoading<Unit, Nothing> { assertOperatorNames(restored) }
        assertNull(restored.psi, "名称查询不能物化反序列化根的 AST。")
    }

    private fun sourceStub(): CangJieFileStubImpl =
        CjFileStubBuilder().buildStubTree(createPsiFile("operatorNames.cj", SOURCE) as CjFile) as CangJieFileStubImpl

    private fun assertOperatorNames(root: StubElement<*>) {
        val functions = allStubs(root).filterIsInstance<CangJieNamedFunctionStub>()
        assertEquals(EXPECTED.size, functions.size)
        for ((stub, expected) in functions.zip(EXPECTED)) {
            val function = stub.psi
            assertSame(stub, function.stub)
            assertEquals(expected.rawName, function.name)
            assertEquals(expected.parameterCount, function.valueParameters.size)
            assertEquals(expected.isSetter, function.isSetFunc)
            assertEquals(expected.normalizedName, function.nameAsName)
            assertEquals(expected.normalizedName, function.nameAsSafeName)
            assertSame(stub, function.stub, "所有名称入口读取后仍须关联同一个 stub。")
        }
    }

    private fun allStubs(root: StubElement<*>): List<StubElement<*>> = root.childrenStubs.flatMap { listOf(it) + allStubs(it) }

    /** 整棵树使用各节点的生产 serializer，保留 modifier、参数列表和具名参数事实。 */
    private fun roundTrip(
        original: StubElement<*>,
        parent: StubElement<*>? = null,
        strings: AbstractStringEnumerator = TestStrings(),
    ): StubElement<*> {
        @Suppress("DEPRECATION")
        val serializer = if (original is PsiFileStub<*>) original.type else original.stubType
        @Suppress("UNCHECKED_CAST")
        serializer as ObjectStubSerializer<StubElement<*>, StubElement<*>>
        val bytes = ByteArrayOutputStream()
        StubOutputStream(bytes, strings).use { serializer.serialize(original, it) }
        val restored =
            StubInputStream(ByteArrayInputStream(bytes.toByteArray()), strings).use { input ->
                serializer.deserialize(input, parent).also { assertEquals(-1, input.read()) }
            }
        original.childrenStubs.forEach { roundTrip(it, restored, strings) }
        return restored
    }

    private class TestStrings : AbstractStringEnumerator {
        private val ids = HashMap<String, Int>()
        private val strings = mutableListOf<String>()

        override fun enumerate(value: String?): Int =
            if (value == null) {
                0
            } else {
                ids.getOrPut(value) {
                    strings += value
                    strings.size
                }
            }

        override fun valueOf(idx: Int): String? = if (idx == 0) null else strings[idx - 1]

        override fun markCorrupted(): Unit = error("Unexpected persistent storage operation")

        override fun close(): Unit = error("Unexpected persistent storage operation")

        override fun isDirty(): Boolean = error("Unexpected persistent storage operation")

        override fun force(): Unit = error("Unexpected persistent storage operation")
    }

    private data class ExpectedName(
        val rawName: String,
        val parameterCount: Int,
        val isSetter: Boolean,
        val normalizedName: Name,
    )

    companion object {
        private val EXPECTED =
            listOf(
                ExpectedName("+", 0, false, OperatorNameConventions.UNARY_PLUS),
                ExpectedName("+", 1, false, OperatorNameConventions.PLUS),
                ExpectedName("-", 0, false, OperatorNameConventions.UNARY_MINUS),
                ExpectedName("-", 1, false, OperatorNameConventions.MINUS),
                ExpectedName("[]", 1, false, OperatorNameConventions.GET),
                ExpectedName("[]", 2, true, OperatorNameConventions.SET),
            )

        private val SOURCE =
            """
            class Operators {
                public operator func +(): Operators { this }
                public operator func +(rhs: Operators): Operators { this }
                public operator func -(): Operators { this }
                public operator func -(rhs: Operators): Operators { this }
                public operator func [](index: Int64): Int64 { 0 }
                public operator func [](index: Int64, value!: Int64): Unit {}
            }
            """.trimIndent()
    }
}
