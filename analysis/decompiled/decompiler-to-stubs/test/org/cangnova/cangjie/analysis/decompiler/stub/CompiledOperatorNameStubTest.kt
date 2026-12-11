package org.cangnova.cangjie.analysis.decompiler.stub

import com.intellij.openapi.application.ApplicationManager
import com.intellij.psi.stubs.ObjectStubSerializer
import com.intellij.psi.stubs.PsiFileStub
import com.intellij.psi.stubs.StubElement
import com.intellij.psi.stubs.StubInputStream
import com.intellij.psi.stubs.StubOutputStream
import com.intellij.util.AstLoadingFilter
import com.intellij.util.io.AbstractStringEnumerator
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.common.CfirPlatform
import org.cangnova.cangjie.cfir.common.CfirSourceModuleData
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.builder.buildClass
import org.cangnova.cangjie.cfir.declarations.builder.buildNamedFunction
import org.cangnova.cangjie.cfir.declarations.builder.buildValueParameter
import org.cangnova.cangjie.cfir.declarations.impl.CfirDeclarationStatusImpl
import org.cangnova.cangjie.cfir.scopes.CfirCangJieScopeProvider
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.symbols.CfirClassSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirValueParameterSymbol
import org.cangnova.cangjie.cfir.toCfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.descriptors.Modality
import org.cangnova.cangjie.descriptors.Visibilities
import org.cangnova.cangjie.lang.declarations.CangJieDeclarationFileType
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.name.OperatorNameConventions
import org.cangnova.cangjie.parsing.CangJieParserDefinition
import org.cangnova.cangjie.platform.CangJiePlatforms
import org.cangnova.cangjie.psi.stubs.CangJieFileStub
import org.cangnova.cangjie.psi.stubs.CangJieNamedFunctionStub
import org.cangnova.cangjie.psi.stubs.impl.CangJieFileStubImpl
import org.cangnova.cangjie.psi.stubs.impl.deepCopy
import org.cangnova.cangjie.test.testFramework.CjParsingTestCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/** 正式 CJO stub dispatcher 接收完成 header；canonical 运算符名不能迫使反编译 PSI 加载 AST。 */
class CompiledOperatorNameStubTest : CjParsingTestCase("", "cj.d", CangJieDeclarationFileType, CangJieParserDefinition()) {
    @BeforeEach
    fun setupFixture() {
        setUp()
    }

    @AfterEach
    fun cleanupFixture() {
        tearDown()
    }

    @Test
    fun compiledOperatorStubsReadCanonicalNamesWithoutAst() {
        ApplicationManager.getApplication().runReadAction {
            val root = compiledStub()
            AstLoadingFilter.disallowTreeLoading<Unit, Nothing> { assertNames(root) }
            assertNull(root.psi)
        }
    }

    @Test
    fun copiedCompiledOperatorStubsReadCanonicalNamesWithoutAst() {
        ApplicationManager.getApplication().runReadAction {
            val root = compiledStub().deepCopy()
            AstLoadingFilter.disallowTreeLoading<Unit, Nothing> { assertNames(root) }
            assertNull(root.psi)
        }
    }

    @Test
    fun serializedCompiledOperatorStubsReadCanonicalNamesWithoutAst() {
        ApplicationManager.getApplication().runReadAction {
            val root = roundTrip(compiledStub()) as CangJieFileStub
            AstLoadingFilter.disallowTreeLoading<Unit, Nothing> { assertNames(root) }
            assertNull(root.psi)
        }
    }

    private fun compiledStub(): CangJieFileStubImpl {
        val packageName = FqName("compiled.operators")
        val session = object : CfirSession(CfirSession.Kind.Library) {}
        val module: CfirModuleData =
            CfirSourceModuleData(
                Name.identifier("compiled-operator-stubs"),
                emptyList(),
                emptyList(),
                CangJiePlatforms.defaultCangJiePlatform,
                CfirPlatform.DEFAULT,
            ).also { it.bindSession(session) }
        val classId = ClassId(packageName, Name.identifier("Operators"))
        val classSymbol = CfirClassSymbol(classId)
        val declaration =
            buildClass {
                moduleData = module
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                origin = CfirDeclarationOrigin.Library
                attributes = CfirDeclarationAttributes.EMPTY
                scopeProvider = CfirCangJieScopeProvider()
                status = CfirDeclarationStatusImpl(Visibilities.Public, Modality.FINAL)
                symbol = classSymbol
                name = classId.shortClassName
                declarations += EXPECTED.map { function(module, classSymbol, it) }
            }
        return CangJieFileStubImpl.forFile(packageName).also { root ->
            createDeclarationStub(root, declaration, CjoStubBuilderContext(packageName))
        }
    }

    private fun function(
        module: CfirModuleData,
        owner: CfirClassSymbol,
        expected: ExpectedName,
    ): CfirNamedFunction =
        buildNamedFunction {
            moduleData = module
            resolvePhase = CfirResolvePhase.BODY_RESOLVE
            origin = CfirDeclarationOrigin.Library
            attributes = CfirDeclarationAttributes.EMPTY
            status = CfirDeclarationStatusImpl(Visibilities.Public, Modality.FINAL).apply { isOperator = true }
            isLocal = false
            isMut = false
            name = expected.normalizedName
            symbol = CfirNamedFunctionSymbol(CallableId(owner.classId, name))
            val subscript = expected.normalizedName == OperatorNameConventions.GET || expected.normalizedName == OperatorNameConventions.SET
            val ownerType = ConeClassLikeType(owner.toLookupTag())
            returnTypeRef =
                when {
                    expected.isSetter -> ConePrimitiveType.UNIT.toCfirResolvedTypeRef(null)
                    subscript -> ConePrimitiveType.INT64.toCfirResolvedTypeRef(null)
                    else -> ownerType.toCfirResolvedTypeRef(null)
                }
            val functionSymbol = symbol
            repeat(expected.parameterCount) { index ->
                valueParameters +=
                    buildValueParameter {
                        moduleData = module
                        resolvePhase = CfirResolvePhase.BODY_RESOLVE
                        origin = CfirDeclarationOrigin.Library
                        attributes = CfirDeclarationAttributes.EMPTY
                        isLocal = true
                        isNamed = expected.isSetter && index == expected.parameterCount - 1
                        name = Name.identifier(if (isNamed) "value" else "argument$index")
                        symbol = CfirValueParameterSymbol(CallableId(name, functionSymbol.callableId.asSingleFqName()))
                        containingDeclarationSymbol = functionSymbol
                        returnTypeRef =
                            if (subscript) {
                                ConePrimitiveType.INT64.toCfirResolvedTypeRef(null)
                            } else {
                                ownerType.toCfirResolvedTypeRef(null)
                            }
                    }
            }
        }

    private fun assertNames(root: StubElement<*>) {
        val functions = descendants(root).filterIsInstance<CangJieNamedFunctionStub>()
        assertEquals(EXPECTED.size, functions.size)
        for ((stub, expected) in functions.zip(EXPECTED)) {
            val function = stub.psi
            assertSame(stub, function.stub)
            assertEquals(expected.normalizedName.asString(), function.name)
            assertEquals(expected.parameterCount, function.valueParameters.size)
            assertEquals(expected.isSetter, function.isSetFunc)
            assertEquals(expected.normalizedName, function.nameAsName)
            assertEquals(expected.normalizedName, function.nameAsSafeName)
            assertSame(stub, function.stub)
        }
    }

    private fun descendants(root: StubElement<*>): List<StubElement<*>> = root.childrenStubs.flatMap { listOf(it) + descendants(it) }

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
        val parameterCount: Int,
        val isSetter: Boolean,
        val normalizedName: Name,
    )

    companion object {
        private val EXPECTED =
            listOf(
                ExpectedName(0, false, OperatorNameConventions.UNARY_PLUS),
                ExpectedName(1, false, OperatorNameConventions.PLUS),
                ExpectedName(0, false, OperatorNameConventions.UNARY_MINUS),
                ExpectedName(1, false, OperatorNameConventions.MINUS),
                ExpectedName(1, false, OperatorNameConventions.GET),
                ExpectedName(2, true, OperatorNameConventions.SET),
                ExpectedName(0, false, OperatorNameConventions.UNARY_PLUS),
                ExpectedName(0, false, OperatorNameConventions.UNARY_MINUS),
            )
    }
}
