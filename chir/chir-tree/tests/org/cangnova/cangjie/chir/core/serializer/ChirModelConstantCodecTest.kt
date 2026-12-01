package org.cangnova.cangjie.chir.core.serializer

import PackageFormat.CHIRPackage
import PackageFormat.ModelConstantKind
import PackageFormat.ModelConstantValue
import PackageFormat.ValueElem
import org.cangnova.cangjie.chir.core.attribute.ChirBooleanAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.type.ChirCPointerType
import org.cangnova.cangjie.chir.core.type.ChirFunctionType
import org.cangnova.cangjie.chir.core.type.ChirNamedType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirRawArrayType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirTupleType
import org.cangnova.cangjie.chir.core.type.ChirTypeRef
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantSymbolKind
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirTypedConstant
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigInteger
import java.nio.ByteBuffer

@OptIn(ExperimentalUnsignedTypes::class)
class ChirModelConstantCodecTest {
    private val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
    private val uint = ChirResolvedTypeRef(ChirPrimitiveType.UINT64)
    private val half = ChirResolvedTypeRef(ChirPrimitiveType.FLOAT16)
    private val float = ChirResolvedTypeRef(ChirPrimitiveType.FLOAT32)
    private val double = ChirResolvedTypeRef(ChirPrimitiveType.FLOAT64)
    private val pointer = ChirResolvedTypeRef(ChirCPointerType(int))

    private fun typed(
        type: ChirTypeRef,
        constant: ChirConstant,
    ) = ChirTypedConstant(type, constant)

    private fun number(n: Long) = typed(int, ChirConstant.Integer(BigInteger.valueOf(n)))

    private fun root(bytes: ByteArray) = CHIRPackage.getRootAsCHIRPackage(ByteBuffer.wrap(bytes))

    @Test
    fun `constant pool round trips integer boundaries floating bits text nested constants and symbol identities`() {
        val one = number(1)
        val array = ChirResolvedTypeRef(ChirRawArrayType(int, 2))
        val nested = typed(array, ChirConstant.Aggregate(listOf(one, one)))
        val signature = ChirResolvedTypeRef(ChirFunctionType(emptyList(), int))
        val constants =
            listOf(
                one,
                one,
                number(Int.MIN_VALUE.toLong()),
                number(Int.MAX_VALUE.toLong()),
                typed(uint, ChirConstant.Integer(BigInteger.ONE.shiftLeft(64).subtract(BigInteger.ONE))),
                typed(half, ChirConstant.Float16(0x8000u)),
                typed(half, ChirConstant.Float16(0x7e12u)),
                typed(float, ChirConstant.Float32(Int.MIN_VALUE)),
                typed(float, ChirConstant.Float32(0x7fc01234)),
                typed(double, ChirConstant.Float64(Long.MIN_VALUE)),
                typed(double, ChirConstant.Float64(0x7ff8000000001234L)),
                typed(ChirResolvedTypeRef(ChirPrimitiveType.BOOL), ChirConstant.Bool(true)),
                typed(ChirResolvedTypeRef(ChirPrimitiveType.RUNE), ChirConstant.Rune(0x1f600)),
                typed(ChirResolvedTypeRef(ChirNamedType("std.core.String")), ChirConstant.Text("仓颉\u0000😀")),
                typed(pointer, ChirConstant.Null),
                typed(array, ChirConstant.Zero),
                nested,
                typed(
                    ChirResolvedTypeRef(ChirTupleType(listOf(array, double))),
                    ChirConstant.Aggregate(
                        listOf(
                            nested,
                            typed(double, ChirConstant.Float64(Long.MIN_VALUE)),
                        ),
                    ),
                ),
                typed(signature, ChirConstant.SymbolAddress(ChirSemanticId("fn:0"), ChirConstantSymbolKind.FUNCTION)),
                // This tests the address record; global declarations are migrated separately in C1-D.
                typed(pointer, ChirConstant.SymbolAddress(ChirSemanticId("global:stable"), ChirConstantSymbolKind.GLOBAL)),
            )
        val pkg = fixture(constants)
        val bytes = ChirPackageCodec.serialize(pkg)
        val table = root(bytes)
        assertEquals(ChirSerializationSchema.CURRENT_VERSION.toUInt(), table.schemaVersion)
        val values =
            (0 until table.valuesLength)
                .filter { table.valuesType(it) == ValueElem.ModelConstantValue }
                .map { table.values(ModelConstantValue(), it) as ModelConstantValue }
        assertEquals(values[0].constantId, values[1].constantId)
        assertTrue(table.modelConstantsLength < constants.size)
        val restored = ChirPackageCodec.deserialize(bytes)
        assertEquals(pkg, restored)
        ChirRoundTripAssert.assertSemanticallyEquivalent(pkg, restored)
        assertArrayEquals(bytes, ChirPackageCodec.serialize(restored))
    }

    @Test
    fun `rejects forward references unknown types invalid scalar bits and wrong value references`() {
        val array = ChirResolvedTypeRef(ChirRawArrayType(int, 2))
        val pkg =
            fixture(
                listOf(
                    typed(array, ChirConstant.Aggregate(listOf(number(1), number(2)))),
                    typed(half, ChirConstant.Float16(0x7e12u)),
                    typed(float, ChirConstant.Float32(0x7fc00001)),
                ),
            )

        fun corrupt(mutation: (CHIRPackage) -> Boolean) {
            val bytes = ChirPackageCodec.serialize(pkg)
            assertTrue(mutation(root(bytes)))
            assertThrows(ChirSerializationException::class.java) { ChirPackageCodec.deserialize(bytes) }
        }
        corrupt { t ->
            val aggregate =
                (0 until t.modelConstantsLength)
                    .map {
                        t.modelConstants(
                            it,
                        )!!
                    }.single { it.kind == ModelConstantKind.AGGREGATE }
            aggregate.mutateChildren(0, aggregate.constantId)
        }
        corrupt { t ->
            (0 until t.modelConstantsLength)
                .map {
                    t.modelConstants(
                        it,
                    )!!
                }.single { it.kind == ModelConstantKind.FLOAT16 }
                .mutateBits(0x10000uL)
        }
        corrupt { t -> t.modelConstants(0)!!.mutateTypeId(UInt.MAX_VALUE) }
        corrupt { t -> t.modelConstants(1)!!.mutateConstantId(1u) }
        corrupt { t ->
            (0 until t.modelConstantsLength)
                .map {
                    t.modelConstants(
                        it,
                    )!!
                }.single { it.kind == ModelConstantKind.FLOAT32 }
                .mutateBits(1uL shl 40)
        }
        corrupt { t ->
            val record = (0 until t.valuesLength).first { t.valuesType(it) == ValueElem.ModelConstantValue }
            (t.values(ModelConstantValue(), record) as ModelConstantValue).mutateConstantId(UInt.MAX_VALUE)
        }
    }

    @Test
    fun `new codec rejects old string payloads and old schema versions`() {
        assertThrows(ChirSerializationException::class.java) {
            ChirPackageCodec.serialize(fixture(listOf(typed(int, ChirConstant.LegacyText("42")))))
        }
        val bytes = ChirPackageCodec.serialize(fixture(listOf(number(1))))
        assertTrue(root(bytes).mutateSchemaVersion(2u))
        assertThrows(ChirSerializationException::class.java) { ChirPackageCodec.deserialize(bytes) }
    }

    private fun fixture(constants: List<ChirTypedConstant>): ChirPackage {
        val functions =
            constants.mapIndexed { index, value ->
                val literal =
                    ChirConstantValue(
                        ChirSemanticId("const:$index"),
                        value.type,
                        value.constant,
                        attributes = setOf(ChirBooleanAttribute("test", true), ChirStringAttribute("label", "value:$index")),
                        annotations = listOf("annotation"),
                        userIds = setOf(ChirSemanticId("term:$index")),
                    )
                val block =
                    ChirBlock(
                        ChirSemanticId("block:$index"),
                        "entry",
                        emptyList(),
                        ChirReturnTerminator(ChirSemanticId("term:$index"), literal),
                    )
                DefaultChirFunctionDeclaration(
                    ChirSemanticId("fn:$index"),
                    "value$index",
                    value.type,
                    emptyList(),
                    listOf(block),
                    block.semanticId,
                )
            }
        return ChirPackage(
            ChirSemanticId("pkg:constant"),
            "constant",
            listOf(ChirModule(ChirSemanticId("mod:constant"), "constant", functions)),
        )
    }
}
