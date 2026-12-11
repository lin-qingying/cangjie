package org.cangnova.cangjie.chir.core.serializer

import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.ChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirTypeDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirEnumDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.type.ChirBoxType
import org.cangnova.cangjie.chir.core.type.ChirCPointerType
import org.cangnova.cangjie.chir.core.type.ChirCStringType
import org.cangnova.cangjie.chir.core.type.ChirClassType
import org.cangnova.cangjie.chir.core.type.ChirEnumCaseType
import org.cangnova.cangjie.chir.core.type.ChirGenericType
import org.cangnova.cangjie.chir.core.type.ChirEnumType
import org.cangnova.cangjie.chir.core.type.ChirFunctionType
import org.cangnova.cangjie.chir.core.type.ChirNamedType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirRawArrayType
import org.cangnova.cangjie.chir.core.type.ChirRefType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirStructType
import org.cangnova.cangjie.chir.core.type.ChirThisType
import org.cangnova.cangjie.chir.core.type.ChirTupleType
import org.cangnova.cangjie.chir.core.type.ChirTypeRef
import org.cangnova.cangjie.chir.core.type.ChirUnresolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirVArrayType
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalUnsignedTypes::class)
class ChirModelTypeCodecTest {
    private val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
    private val bool = ChirResolvedTypeRef(ChirPrimitiveType.BOOL)
    private val unit = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)

    @Test
    fun `all model type variants round trip without display name collisions`() {
        val generic = ChirResolvedTypeRef(ChirGenericType("T", listOf(int), semanticIdentity = "types:T:0"))
        val otherGeneric = ChirResolvedTypeRef(ChirGenericType("T", listOf(bool), semanticIdentity = "types:T:1"))
        val array = ChirResolvedTypeRef(ChirRawArrayType(int, 2u))
        val otherArray = ChirResolvedTypeRef(ChirRawArrayType(int, 3u))
        val structId = ChirTypeDeclarationId("types", "NodeStruct")
        val classId = ChirTypeDeclarationId("types", "NodeClass")
        val enumId = ChirTypeDeclarationId("types", "NodeEnum")
        val struct = ChirResolvedTypeRef(ChirStructType(structId, listOf(array), listOf(generic)))
        val otherStruct = ChirResolvedTypeRef(ChirStructType(structId, listOf(array), listOf(otherGeneric)))
        val classType = ChirResolvedTypeRef(ChirClassType(classId, listOf(int), emptyList(), listOf(generic)))
        val enumCases = listOf(ChirEnumCaseType("Empty"), ChirEnumCaseType("Some", listOf(array)))
        val enumType = ChirResolvedTypeRef(ChirEnumType(enumId, enumCases, listOf(generic)))
        val selfBlock = ChirBlock(ChirSemanticId("block:NodeClass:self"), "entry", emptyList(), ChirReturnTerminator(ChirSemanticId("term:NodeClass:self")))
        val selfMethod = DefaultChirFunctionDeclaration(
            ChirSemanticId("method:NodeClass:self"), "self", unit,
            listOf(DefaultChirVariableDeclaration(ChirSemanticId("param:NodeClass:self"), "self", ChirResolvedTypeRef(ChirThisType("types.NodeClass")), false)),
            listOf(selfBlock), selfBlock.semanticId,
        )
        val declarations: List<ChirTypeDeclaration> = listOf(
            DefaultChirStructDeclaration(
                ChirSemanticId("type:NodeStruct"), "NodeStruct", structId,
                typeParameters = listOf("T"),
                fieldDeclarations = listOf(DefaultChirVariableDeclaration(ChirSemanticId("field:NodeStruct:items"), "items", array, false)),
                typeParameterTypes = listOf(generic),
            ),
            DefaultChirClassDeclaration(
                ChirSemanticId("type:NodeClass"), "NodeClass", classId,
                typeParameters = listOf("T"),
                superTypes = emptyList(),
                memberDeclarations = listOf(
                    DefaultChirVariableDeclaration(ChirSemanticId("field:NodeClass:value"), "value", int, false),
                    selfMethod,
                ),
                typeParameterTypes = listOf(generic),
            ),
            DefaultChirEnumDeclaration(
                ChirSemanticId("type:NodeEnum"), "NodeEnum", enumId,
                typeParameters = listOf("T"),
                cases = listOf("Empty", "Some"),
                typeParameterTypes = listOf(generic),
                caseTypes = enumCases,
            ),
        )
        assertNotEquals(array.renderName, otherArray.renderName)
        assertNotEquals(struct, otherStruct)
        val types =
            ChirPrimitiveType.entries.map(::ChirResolvedTypeRef) +
                listOf(
                    generic,
                    otherGeneric,
                    array,
                    otherArray,
                    struct,
                    otherStruct,
                    ChirResolvedTypeRef(ChirVArrayType(int, 2)),
                    ChirResolvedTypeRef(ChirVArrayType(int, 0)),
                    ChirResolvedTypeRef(ChirVArrayType(int, Long.MAX_VALUE)),
                    ChirResolvedTypeRef(ChirVArrayType(ChirResolvedTypeRef(ChirVArrayType(int, 3)), 2)),
                    ChirResolvedTypeRef(ChirTupleType(listOf(struct, otherStruct))),
                    ChirResolvedTypeRef(ChirCPointerType(ChirResolvedTypeRef(ChirStructType(structId)))),
                    ChirResolvedTypeRef(ChirRefType(array, true)),
                    ChirResolvedTypeRef(ChirRefType(int, true)),
                    ChirResolvedTypeRef(ChirBoxType(generic)),
                    classType,
                    enumType,
                    ChirResolvedTypeRef(ChirFunctionType(listOf(array, generic), otherArray)),
                    ChirResolvedTypeRef(ChirCStringType),
                    ChirUnresolvedTypeRef("T"),
                )
        val bytes = ChirPackageCodec.serialize(fixture(types, declarations))
        val decoded = ChirPackageCodec.deserialize(bytes)
        val fn =
            decoded.modules
                .single()
                .declarations
                .single() as ChirFunctionDeclaration
        val expectedTypes = types.dropLast(1) + ChirResolvedTypeRef(ChirGenericType("T", semanticIdentity = "T"))
        assertEquals(expectedTypes, fn.parameters.map { it.type })
        val decodedClass = decoded.typeDefinitions.filterIsInstance<DefaultChirClassDeclaration>().single()
        val decodedSelf = decodedClass.memberDeclarations.filterIsInstance<ChirFunctionDeclaration>().single()
        assertEquals(ChirResolvedTypeRef(ChirThisType("types.NodeClass")), decodedSelf.parameters.single().type)
        val canonicalBytes = ChirPackageCodec.serialize(decoded)
        assertArrayEquals(canonicalBytes, ChirPackageCodec.serialize(ChirPackageCodec.deserialize(canonicalBytes)))
    }

    @Test
    fun rejectsNamedTypesWithoutAnOfficialStdxRepresentation() {
        assertThrows(ChirSerializationException::class.java) {
            ChirPackageCodec.serialize(fixture(listOf(ChirResolvedTypeRef(ChirNamedType("Node")))))
        }
    }

    private fun fixture(types: List<ChirTypeRef>, typeDefinitions: List<ChirTypeDeclaration> = emptyList()): ChirPackage {
        val block = ChirBlock(ChirSemanticId("block:entry"), "entry", emptyList(), ChirReturnTerminator(ChirSemanticId("term:return")))
        val fn =
            DefaultChirFunctionDeclaration(
                ChirSemanticId("fn:types"),
                "types",
                unit,
                types.mapIndexed { i, t -> DefaultChirVariableDeclaration(ChirSemanticId("param:$i"), "p$i", t, false) },
                listOf(block),
                block.semanticId,
            )
        return ChirPackage(
            ChirSemanticId("pkg:types"), "types",
            listOf(ChirModule(ChirSemanticId("mod:types"), "types", listOf(fn))),
            typeDefinitions = typeDefinitions,
        )
    }
}
