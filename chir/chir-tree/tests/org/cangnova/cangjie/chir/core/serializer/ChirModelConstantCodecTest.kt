package org.cangnova.cangjie.chir.core.serializer

import org.cangnova.cangjie.chir.core.attribute.ChirBooleanAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.type.ChirCPointerType
import org.cangnova.cangjie.chir.core.type.ChirCStringType
import org.cangnova.cangjie.chir.core.type.ChirFunctionType
import org.cangnova.cangjie.chir.core.type.ChirNamedType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirVArrayType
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

    @Test
    fun `nested aggregates materialize as official Tuple and VArray expressions`() {
        val array = ChirResolvedTypeRef(ChirVArrayType(int, 2))
        val pair = ChirResolvedTypeRef(ChirTupleType(listOf(array, double)))
        val arrayConstant = typed(array, ChirConstant.Aggregate(listOf(number(7), number(-9))))
        val constant = typed(pair, ChirConstant.Aggregate(listOf(arrayConstant,
            typed(double, ChirConstant.Float64(Long.MIN_VALUE)))))
        fun makePackage(value: ChirTypedConstant): ChirPackage {
            val literal = ChirConstantValue(ChirSemanticId("const:aggregate"), value.type, value.constant)
            val block = ChirBlock(ChirSemanticId("block:aggregate"), "entry", emptyList(),
                ChirReturnTerminator(ChirSemanticId("return:aggregate"), literal))
            val function = DefaultChirFunctionDeclaration(ChirSemanticId("fn:aggregate"), "aggregate", value.type,
                emptyList(), listOf(block), block.semanticId)
            return ChirPackage(ChirSemanticId("pkg:aggregate"), "aggregate",
                listOf(ChirModule(ChirSemanticId("mod:aggregate"), "aggregate", listOf(function))))
        }
        val original = makePackage(constant)
        val bytes = ChirPackageCodec.serialize(original)
        val restored = ChirPackageCodec.deserialize(bytes)
        assertEquals(original, restored)
        assertArrayEquals(bytes, ChirPackageCodec.serialize(restored))
        val graph = OfficialStdxChirSemanticPackageDecoder.decode(bytes)
        assertEquals(3, graph.expressions.size)
        assertThrows(ChirSerializationException::class.java) {
            ChirPackageCodec.serialize(makePackage(typed(pair, ChirConstant.Aggregate(listOf(number(1), number(2))))))
        }
        assertThrows(ChirSerializationException::class.java) {
            ChirPackageCodec.serialize(makePackage(typed(array, ChirConstant.Aggregate(listOf(number(1))))))
        }
    }

    @Test
    fun `constant pool round trips integer boundaries floating bits text nested constants and symbol identities`() {
        val one = number(1)
        val array = ChirResolvedTypeRef(ChirVArrayType(int, 2))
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
                typed(ChirResolvedTypeRef(ChirCStringType), ChirConstant.Text("仓颉\u0000😀")),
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
                // The symbol address must resolve to a declared global with a matching pointee type.
                typed(pointer, ChirConstant.SymbolAddress(ChirSemanticId("global:stable"), ChirConstantSymbolKind.GLOBAL)),
            )
        val pkg = fixture(constants)
        val bytes = ChirPackageCodec.serialize(pkg)
        val restored = ChirPackageCodec.deserialize(bytes)
        assertEquals(pkg, restored)
        ChirRoundTripAssert.assertSemanticallyEquivalent(pkg, restored)
        assertArrayEquals(bytes, ChirPackageCodec.serialize(restored))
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
            ChirPackageMembers(globalVariables = listOf(DefaultChirVariableDeclaration(ChirSemanticId("global:stable"), "stable", int, true))),
        )
    }
}
