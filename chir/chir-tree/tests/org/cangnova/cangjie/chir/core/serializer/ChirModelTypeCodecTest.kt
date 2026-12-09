package org.cangnova.cangjie.chir.core.serializer

import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.ChirFunctionDeclaration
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
import org.cangnova.cangjie.chir.core.type.ChirEnumType
import org.cangnova.cangjie.chir.core.type.ChirFunctionType
import org.cangnova.cangjie.chir.core.type.ChirGenericType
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
        val generic = ChirResolvedTypeRef(ChirGenericType("T", listOf(int), 0, semanticIdentity = "types:T:0"))
        val otherGeneric = ChirResolvedTypeRef(ChirGenericType("T", listOf(bool), 1, semanticIdentity = "types:T:1"))
        val array = ChirResolvedTypeRef(ChirRawArrayType(int, 2u))
        val otherArray = ChirResolvedTypeRef(ChirRawArrayType(int, 3u))
        val struct = ChirResolvedTypeRef(ChirStructType(ChirTypeDeclarationId("", "Node"), listOf(array), listOf(generic)))
        val otherStruct = ChirResolvedTypeRef(ChirStructType(ChirTypeDeclarationId("", "Node"), listOf(otherArray), listOf(otherGeneric)))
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
                    ChirResolvedTypeRef(ChirCPointerType(ChirResolvedTypeRef(ChirStructType(ChirTypeDeclarationId("", "Node"))))),
                    ChirResolvedTypeRef(ChirRefType(array, true)),
                    ChirResolvedTypeRef(ChirRefType(array, false)),
                    ChirResolvedTypeRef(ChirBoxType(generic)),
                    ChirResolvedTypeRef(ChirClassType(ChirTypeDeclarationId("", "Node"), listOf(int), listOf(struct), listOf(generic))),
                    ChirResolvedTypeRef(
                        ChirEnumType(ChirTypeDeclarationId("", "Node"), listOf(ChirEnumCaseType("Empty"), ChirEnumCaseType("Some", listOf(array))), listOf(generic)),
                    ),
                    ChirResolvedTypeRef(ChirFunctionType(listOf(array, generic), otherArray, receiverType = struct, throws = true)),
                    ChirResolvedTypeRef(ChirNamedType("Node", listOf(otherGeneric))),
                    ChirResolvedTypeRef(ChirNamedType("T")),
                    ChirResolvedTypeRef(ChirThisType("Node")),
                    ChirResolvedTypeRef(ChirCStringType),
                    ChirUnresolvedTypeRef("T"),
                )
        val bytes = ChirPackageCodec.serialize(fixture(types))
        val decoded = ChirPackageCodec.deserialize(bytes)
        val fn =
            decoded.modules
                .single()
                .declarations
                .single() as ChirFunctionDeclaration
        assertEquals(types, fn.parameters.map { it.type })
        assertArrayEquals(bytes, ChirPackageCodec.serialize(decoded))
    }

    private fun fixture(types: List<ChirTypeRef>): ChirPackage {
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
        return ChirPackage(ChirSemanticId("pkg:types"), "types", listOf(ChirModule(ChirSemanticId("mod:types"), "types", listOf(fn))))
    }
}
