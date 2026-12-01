package org.cangnova.cangjie.chir.core.serializer

import PackageFormat.Block
import PackageFormat.CHIRExprKind
import PackageFormat.CHIRPackage
import PackageFormat.CHIRTypeKind
import PackageFormat.Exit
import PackageFormat.Expression
import PackageFormat.ExpressionElem
import PackageFormat.Func
import PackageFormat.FuncKind
import PackageFormat.ModelType
import PackageFormat.ModelTypeKind
import PackageFormat.Terminator
import PackageFormat.Type
import PackageFormat.TypeElem
import PackageFormat.UnitType
import PackageFormat.Value
import PackageFormat.ValueElem
import PackageFormat.ValueKind
import com.google.flatbuffers.FlatBufferBuilder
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
import java.nio.ByteBuffer

@OptIn(ExperimentalUnsignedTypes::class)
class ChirModelTypeCodecTest {
    private val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
    private val bool = ChirResolvedTypeRef(ChirPrimitiveType.BOOL)
    private val unit = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)

    @Test
    fun `all model type variants round trip without display name collisions`() {
        val generic = ChirResolvedTypeRef(ChirGenericType("T", listOf(int), 0))
        val otherGeneric = ChirResolvedTypeRef(ChirGenericType("T", listOf(bool), 1))
        val array = ChirResolvedTypeRef(ChirRawArrayType(int, 2))
        val otherArray = ChirResolvedTypeRef(ChirRawArrayType(int, 3))
        val struct = ChirResolvedTypeRef(ChirStructType("Node", listOf(array), listOf(generic)))
        val otherStruct = ChirResolvedTypeRef(ChirStructType("Node", listOf(otherArray), listOf(otherGeneric)))
        assertEquals(array.renderName, otherArray.renderName)
        assertEquals(struct.renderName, otherStruct.renderName)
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
                    ChirResolvedTypeRef(ChirRawArrayType(int, null)),
                    ChirResolvedTypeRef(ChirRawArrayType(int, 0)),
                    ChirResolvedTypeRef(ChirVArrayType(int, 2)),
                    ChirResolvedTypeRef(ChirVArrayType(int, 0)),
                    ChirResolvedTypeRef(ChirVArrayType(int, Long.MAX_VALUE)),
                    ChirResolvedTypeRef(ChirVArrayType(ChirResolvedTypeRef(ChirVArrayType(int, 3)), 2)),
                    ChirResolvedTypeRef(ChirTupleType(listOf(struct, otherStruct))),
                    ChirResolvedTypeRef(ChirCPointerType(ChirResolvedTypeRef(ChirStructType("Node")))),
                    ChirResolvedTypeRef(ChirRefType(array, true)),
                    ChirResolvedTypeRef(ChirRefType(array, false)),
                    ChirResolvedTypeRef(ChirBoxType(generic)),
                    ChirResolvedTypeRef(ChirClassType("Node", listOf(int), listOf(struct), listOf(generic))),
                    ChirResolvedTypeRef(
                        ChirEnumType("Node", listOf(ChirEnumCaseType("Empty"), ChirEnumCaseType("Some", listOf(array))), listOf(generic)),
                    ),
                    ChirResolvedTypeRef(ChirFunctionType(listOf(array, generic), otherArray, receiverType = struct, throws = true)),
                    ChirResolvedTypeRef(ChirNamedType("Node", listOf(otherGeneric))),
                    ChirResolvedTypeRef(ChirNamedType("T")),
                    ChirResolvedTypeRef(ChirThisType("Node")),
                    ChirResolvedTypeRef(ChirCStringType),
                    ChirUnresolvedTypeRef("T"),
                )
        val bytes = ChirPackageCodec.serialize(fixture(types))
        val root = CHIRPackage.getRootAsCHIRPackage(ByteBuffer.wrap(bytes))
        assertEquals(ChirSerializationSchema.CURRENT_VERSION.toUInt(), root.schemaVersion)
        assertTrue((0 until root.typesLength).all { root.typesType(it) == TypeElem.ModelType })
        val decoded = ChirPackageCodec.deserialize(bytes)
        val fn =
            decoded.modules
                .single()
                .declarations
                .single() as ChirFunctionDeclaration
        assertEquals(types, fn.parameters.map { it.type })
        assertArrayEquals(bytes, ChirPackageCodec.serialize(decoded))
    }

    @Test
    fun `rejects invalid references duplicate ids and incompatible metadata`() {
        fun corrupt(
            kind: UByte,
            mutate: (ModelType) -> Boolean,
        ) {
            val bytes = ChirPackageCodec.serialize(fixture(listOf(ChirResolvedTypeRef(ChirRawArrayType(int, 2)))))
            val root = CHIRPackage.getRootAsCHIRPackage(ByteBuffer.wrap(bytes))
            val type = (0 until root.typesLength).map { root.types(ModelType(), it) as ModelType }.single { it.kind == kind }
            assertTrue(mutate(type))
            assertThrows(ChirSerializationException::class.java) { ChirPackageCodec.deserialize(bytes) }
        }
        corrupt(ModelTypeKind.RAW_ARRAY) { it.mutateElements(0, it.typeId) }
        corrupt(ModelTypeKind.RAW_ARRAY) { it.mutateElements(0, UInt.MAX_VALUE) }
        corrupt(ModelTypeKind.RAW_ARRAY) { it.mutateTypeId(1u) }
        corrupt(ModelTypeKind.RAW_ARRAY) { it.mutateSize(-2) }
        corrupt(ModelTypeKind.RAW_ARRAY) { it.mutateKind(ModelTypeKind.INT32) }
    }

    @Test
    fun `rejects an actual old v1 payload without attempting migration`() {
        val b = FlatBufferBuilder(512)
        val unitType = UnitType.createUnitType(b, Type.createType(b, CHIRTypeKind.UNIT, 1u, 0, 0u), 0)
        val fbase = Value.createValue(b, 0, 1u, b.createString("legacy"), ValueKind.FUNC, 1u, 0uL, 0)
        val fn =
            Func.createFunc(
                b,
                fbase,
                b.createString("fn:legacy"),
                b.createString("legacy"),
                b.createString("legacy"),
                0u,
                0u,
                FuncKind.DEFAULT,
                false,
                false,
                0u,
                0,
                0,
                0u,
                2u,
                0,
                0u,
                b.createString("mod:legacy"),
                0,
                0uL,
                0uL,
                0uL,
            )
        val blockBase = Value.createValue(b, 0, 1u, b.createString("block:entry|entry"), ValueKind.BLOCK, 2u, 0uL, 0)
        val block = Block.createBlock(b, blockBase, 1u, Block.createExprsVector(b, uintArrayOf(1u)), 0, false, 0)
        val expr = Expression.createExpression(b, 0, CHIRExprKind.EXIT, 1u, 0, 0, 2u, 0u, 0u)
        val exit = Exit.createExit(b, Terminator.createTerminator(b, expr, 0))
        val offset =
            CHIRPackage.createCHIRPackage(
                b,
                b.createString("legacy"),
                b.createString("pkg:legacy|1=term:return"),
                0u,
                CHIRPackage.createTypesTypeVector(b, ubyteArrayOf(TypeElem.UnitType)),
                CHIRPackage.createTypesVector(b, intArrayOf(unitType)),
                CHIRPackage.createValuesTypeVector(b, ubyteArrayOf(ValueElem.Func, ValueElem.Block)),
                CHIRPackage.createValuesVector(b, intArrayOf(fn, block)),
                CHIRPackage.createExprsTypeVector(b, ubyteArrayOf(ExpressionElem.Exit)),
                CHIRPackage.createExprsVector(b, intArrayOf(exit)),
                0,
                0,
                0u,
                1u,
                0u,
                0u,
                0u,
                0u,
                0u,
                0u,
                0,
                0u,
                0,
            )
        CHIRPackage.finishCHIRPackageBuffer(b, offset)
        assertThrows(ChirSerializationException::class.java) { ChirPackageCodec.deserialize(b.sizedByteArray()) }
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
