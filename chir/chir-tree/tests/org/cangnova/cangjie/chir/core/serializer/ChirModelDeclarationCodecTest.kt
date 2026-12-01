package org.cangnova.cangjie.chir.core.serializer

import PackageFormat.CHIRPackage
import PackageFormat.ModelDeclarationKind
import org.cangnova.cangjie.chir.core.attribute.ChirBooleanAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirEnumDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirExtendDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirInterfaceDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirPropertyDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirTypeDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageAccessLevel
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.type.ChirCPointerType
import org.cangnova.cangjie.chir.core.type.ChirFunctionType
import org.cangnova.cangjie.chir.core.type.ChirNamedType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirTupleType
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantSymbolKind
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.chir.core.value.ChirTypedConstant
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigInteger
import java.nio.ByteBuffer

@OptIn(ExperimentalUnsignedTypes::class)
class ChirModelDeclarationCodecTest {
    private val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
    private val unit = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
    private val attrs = setOf(ChirBooleanAttribute("public", true), ChirStringAttribute("doc", "typed"))

    private fun id(value: String) = ChirSemanticId(value)

    private fun number(n: Long) = ChirTypedConstant(int, ChirConstant.Integer(BigInteger.valueOf(n)))

    @Test
    fun `all declaration categories and module ownership round trip without losing initializers`() {
        val original = fixture()
        val encoded = ChirPackageCodec.serialize(original)
        val restored = ChirPackageCodec.deserialize(encoded)
        assertEquals(original, restored)
        assertArrayEquals(encoded, ChirPackageCodec.serialize(restored))
        assertEquals(
            original.members.globalFunctions
                .single()
                .semanticId,
            restored.packageInitFunctionId,
        )
        assertEquals(
            original.modules
                .first()
                .declarations
                .first()
                .semanticId,
            restored.packageLiteralInitFunctionId,
        )
    }

    @Test
    fun `package with only globals and empty modules round trips`() {
        val pkg =
            ChirPackage(
                id("pkg:globals"),
                "globals",
                listOf(ChirModule(id("mod:empty"), "empty", emptyList())),
                ChirPackageMembers(
                    globalVariables =
                        listOf(
                            DefaultChirVariableDeclaration(
                                id("global:n"),
                                "n",
                                int,
                                true,
                                initializer = number(42),
                            ),
                        ),
                ),
            )
        assertEquals(pkg, ChirPackageCodec.deserialize(ChirPackageCodec.serialize(pkg)))
        val empty = pkg.copy(modules = emptyList(), members = ChirPackageMembers())
        assertEquals(empty, ChirPackageCodec.deserialize(ChirPackageCodec.serialize(empty)))
    }

    @Test
    fun `rejects invalid declaration references and initializer references`() {
        fun corrupt(mutation: (PackageFormat.ModelPackageLayout) -> Boolean) {
            val bytes = ChirPackageCodec.serialize(fixture())
            val layout = CHIRPackage.getRootAsCHIRPackage(ByteBuffer.wrap(bytes)).modelLayout!!
            assertTrue(mutation(layout))
            assertThrows(ChirSerializationException::class.java) { ChirPackageCodec.deserialize(bytes) }
        }
        corrupt { it.mutateGlobalVariables(0, UInt.MAX_VALUE) }
        corrupt { it.mutateGlobalVariables(0, it.globalFunctions(0)) }
        corrupt { it.declarations(0)!!.mutateInitializer(UInt.MAX_VALUE) }
        corrupt { layout ->
            val record =
                (0 until layout.declarationsLength)
                    .map { layout.declarations(it)!! }
                    .first { it.kind == ModelDeclarationKind.STRUCT }
            record.mutateFields(0, record.declarationId)
        }
    }

    @Test
    fun `rejects legacy initializer attributes imported initializers and conflicting identities`() {
        val pkg = fixture()
        val root = pkg.members.globalVariables.first() as DefaultChirVariableDeclaration
        assertThrows(ChirSerializationException::class.java) {
            ChirPackageCodec.serialize(
                pkg.copy(
                    members =
                        pkg.members.copy(globalVariables = listOf(root.copy(attributes = setOf(ChirStringAttribute("initializer", "1"))))),
                ),
            )
        }
        assertThrows(ChirSerializationException::class.java) {
            ChirPackageCodec.serialize(pkg.copy(members = pkg.members.copy(importedVariables = listOf(root))))
        }
        assertThrows(ChirSerializationException::class.java) {
            ChirPackageCodec.serialize(pkg.copy(members = pkg.members.copy(globalVariables = listOf(root, root.copy(name = "conflict")))))
        }
    }

    private fun function(name: String): DefaultChirFunctionDeclaration {
        val semantic = id("fn:$name")
        val p = DefaultChirVariableDeclaration(id("param:$name"), "param", int, false, attrs)
        val block =
            ChirBlock(
                id("block:$name"),
                "entry",
                emptyList(),
                ChirReturnTerminator(id("return:$name"), ChirParameterValue(p.semanticId, int, p.name, semantic)),
            )
        return DefaultChirFunctionDeclaration(semantic, name, int, listOf(p), listOf(block), block.semanticId, attrs)
    }

    private fun fixture(): ChirPackage {
        val target = DefaultChirVariableDeclaration(id("global:target"), "target", int, true, attrs, number(42))
        val ptr = ChirResolvedTypeRef(ChirCPointerType(int))
        val pair = ChirResolvedTypeRef(ChirTupleType(listOf(int, ptr)))
        val aggregate =
            ChirTypedConstant(
                pair,
                ChirConstant.Aggregate(
                    listOf(
                        number(7),
                        ChirTypedConstant(ptr, ChirConstant.SymbolAddress(target.semanticId, ChirConstantSymbolKind.GLOBAL)),
                    ),
                ),
            )
        val root = DefaultChirVariableDeclaration(id("global:root"), "root", pair, false, attrs, aggregate)
        val init = function("init")
        val signature = ChirResolvedTypeRef(ChirFunctionType(listOf(int), int))
        val callback =
            DefaultChirVariableDeclaration(
                id("global:callback"),
                "callback",
                signature,
                false,
                initializer = ChirTypedConstant(signature, ChirConstant.SymbolAddress(init.semanticId, ChirConstantSymbolKind.FUNCTION)),
            )
        val external =
            DefaultChirFunctionDeclaration(id("fn:external"), "external", unit, emptyList(), emptyList(), id("entry:external"), attrs)
        val field = DefaultChirPropertyDeclaration(id("field:value"), "value", int, true, attrs, number(9))
        val struct =
            DefaultChirStructDeclaration(
                id("type:struct"),
                "Record",
                listOf("T"),
                listOf(field),
                listOf(field, function("method")),
                attrs,
            )
        val iface =
            DefaultChirInterfaceDeclaration(
                id("type:iface"),
                "Interface",
                memberDeclarations =
                    listOf(external.copy(semanticId = id("fn:abstract"), name = "abstract")),
                attributes = attrs,
            )
        val ifaceType = ChirResolvedTypeRef(ChirNamedType("Interface"))
        val clazz =
            DefaultChirClassDeclaration(
                id("type:class"),
                "Class",
                listOf("T"),
                listOf(ChirResolvedTypeRef(ChirNamedType("Base"))),
                listOf(ifaceType),
                listOf(function("member")),
                attrs,
            )
        val enum = DefaultChirEnumDeclaration(id("type:enum"), "Choice", cases = listOf("A", "B"), attributes = attrs)
        val extend =
            DefaultChirExtendDeclaration(
                id("type:extend"),
                "Extension",
                ifaceType,
                listOf(ifaceType),
                memberDeclarations = listOf(function("extension")),
                attributes = attrs,
            )
        val moduleFunction = function("literal_init")
        val block =
            ChirBlock(
                id("block:constant"),
                "entry",
                emptyList(),
                ChirReturnTerminator(id("return:constant"), ChirConstantValue(id("value:constant"), pair, aggregate.constant)),
            )
        val constantFunction =
            DefaultChirFunctionDeclaration(
                id("fn:constant"),
                "constant",
                pair,
                emptyList(),
                listOf(block),
                block.semanticId,
            )
        return ChirPackage(
            id("pkg:declarations"),
            "declarations",
            listOf(
                ChirModule(id("mod:main"), "main", listOf(moduleFunction, clazz, enum, constantFunction)),
                ChirModule(id("mod:empty"), "empty", emptyList()),
            ),
            ChirPackageMembers(
                listOf(root, target, callback),
                listOf(init),
                listOf(DefaultChirVariableDeclaration(id("global:external"), "external", int, false)),
                listOf(external),
            ),
            listOf(struct, iface, extend),
            listOf(DefaultChirTypeDeclaration(id("type:base"), "Base", listOf("U"), attrs)),
            init.semanticId,
            moduleFunction.semanticId,
            ChirPackageAccessLevel.PUBLIC,
        )
    }
}
