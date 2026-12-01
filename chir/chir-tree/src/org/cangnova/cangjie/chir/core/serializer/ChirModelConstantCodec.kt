package org.cangnova.cangjie.chir.core.serializer

import PackageFormat.CHIRPackage
import PackageFormat.ModelAttribute
import PackageFormat.ModelAttributeKind
import PackageFormat.ModelConstant
import PackageFormat.ModelConstantKind
import PackageFormat.ModelConstantValue
import com.google.flatbuffers.FlatBufferBuilder
import org.cangnova.cangjie.chir.core.attribute.ChirBooleanAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.type.ChirTypeRef
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantSymbolKind
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirTypedConstant
import java.math.BigInteger
import java.util.IdentityHashMap

/** The constant pool is shared by executable values and (in the next stage) declaration initializers. */
@OptIn(ExperimentalUnsignedTypes::class)
internal object ChirModelConstantCodec {
    private const val MAX_COUNT = 1_000_000
    private const val MAX_INTEGER_BYTES = 1024
    private const val MAX_DEPTH = 64

    class Pool(
        private val typeIdOf: (ChirTypeRef) -> UInt,
    ) {
        private val ids = linkedMapOf<Pair<UInt, Payload>, UInt>()
        private val objectIds = IdentityHashMap<ChirTypedConstant, UInt>()
        private val entries = mutableListOf<ChirTypedConstant>()
        private val depths = mutableListOf<Int>()

        fun register(
            value: ChirTypedConstant,
            depth: Int = 0,
        ): UInt {
            if (depth > MAX_DEPTH) fail("constant nesting exceeds limit")
            objectIds[value]?.let {
                if (depth + depths[it.toInt() - 1] > MAX_DEPTH) fail("constant nesting exceeds limit")
                return it
            }
            val type = typeIdOf(value.type)
            val childIds =
                when (val constant = value.constant) {
                    is ChirConstant.LegacyText -> {
                        fail("string literal payload is not supported by the typed schema")
                    }

                    is ChirConstant.Aggregate -> {
                        count(constant.elements.size)
                        constant.elements.map { register(it, depth + 1) }
                    }

                    else -> {
                        emptyList()
                    }
                }
            val height = 1 + (childIds.maxOfOrNull { depths[it.toInt() - 1] } ?: -1)
            if (depth + height > MAX_DEPTH) fail("constant nesting exceeds limit")
            val key = type to payload(value.constant, ::idOf)
            val id =
                ids.getOrPut(key) {
                    if (entries.size >= MAX_COUNT) fail("too many constants")
                    entries.add(value)
                    depths.add(height)
                    entries.size.toUInt()
                }
            objectIds[value] = id
            return id
        }

        fun idOf(value: ChirTypedConstant): UInt =
            objectIds[value] ?: ids[typeIdOf(value.type) to payload(value.constant, ::idOf)] ?: fail("unregistered constant")

        fun encode(builder: FlatBufferBuilder): Int =
            CHIRPackage.createModelConstantsVector(
                builder,
                entries
                    .mapIndexed { index, value ->
                        val record = payload(value.constant, ::idOf)
                        val integer = ModelConstant.createIntegerBytesVector(builder, record.integer.toByteArray().asUByteArray())
                        val children = ModelConstant.createChildrenVector(builder, record.children.toUIntArray())
                        ModelConstant.createModelConstant(
                            builder,
                            (index + 1).toUInt(),
                            typeIdOf(value.type),
                            record.kind,
                            integer,
                            record.bits,
                            record.text?.let(builder::createString) ?: 0,
                            children,
                            record.target?.let(builder::createString) ?: 0,
                        )
                    }.toIntArray(),
            )
    }

    private data class Payload(
        val kind: UByte,
        val integer: List<Byte> = emptyList(),
        val bits: ULong = 0uL,
        val text: String? = null,
        val children: List<UInt> = emptyList(),
        val target: String? = null,
    )

    private fun payload(
        value: ChirConstant,
        childId: (ChirTypedConstant) -> UInt,
    ): Payload =
        when (value) {
            is ChirConstant.Integer -> {
                val bytes = value.value.toByteArray()
                if (bytes.size > MAX_INTEGER_BYTES) fail("integer payload exceeds limit")
                Payload(ModelConstantKind.INTEGER, integer = bytes.toList())
            }

            is ChirConstant.Float16 -> {
                Payload(ModelConstantKind.FLOAT16, bits = value.rawBits.toULong())
            }

            is ChirConstant.Float32 -> {
                Payload(ModelConstantKind.FLOAT32, bits = value.rawBits.toUInt().toULong())
            }

            is ChirConstant.Float64 -> {
                Payload(ModelConstantKind.FLOAT64, bits = value.rawBits.toULong())
            }

            is ChirConstant.Bool -> {
                Payload(ModelConstantKind.BOOL, bits = if (value.value) 1uL else 0uL)
            }

            is ChirConstant.Rune -> {
                Payload(ModelConstantKind.RUNE, bits = value.codePoint.toULong())
            }

            is ChirConstant.Text -> {
                Payload(ModelConstantKind.TEXT, text = value.value)
            }

            ChirConstant.Null -> {
                Payload(ModelConstantKind.NULL_VALUE)
            }

            ChirConstant.Zero -> {
                Payload(ModelConstantKind.ZERO)
            }

            is ChirConstant.Aggregate -> {
                Payload(ModelConstantKind.AGGREGATE, children = value.elements.map(childId))
            }

            is ChirConstant.SymbolAddress -> {
                Payload(
                    if (value.kind ==
                        ChirConstantSymbolKind.FUNCTION
                    ) {
                        ModelConstantKind.FUNCTION_ADDRESS
                    } else {
                        ModelConstantKind.GLOBAL_ADDRESS
                    },
                    target = value.target.value,
                )
            }

            is ChirConstant.LegacyText -> {
                fail("string literal payload is not supported by the typed schema")
            }
        }

    fun decode(
        root: CHIRPackage,
        types: Map<UInt, ChirTypeRef>,
    ): Map<UInt, ChirTypedConstant> {
        val values = linkedMapOf<UInt, ChirTypedConstant>()
        val depths = mutableMapOf<UInt, Int>()
        val ids = IdentityHashMap<ChirTypedConstant, UInt>()
        val keys = hashSetOf<Pair<UInt, Payload>>()
        for (index in 0 until count(root.modelConstantsLength)) {
            val t = root.modelConstants(index) ?: fail("missing constant record")
            if (t.constantId != (index + 1).toUInt()) fail("noncanonical constant id")
            val type = types[t.typeId] ?: fail("unknown constant type")
            if (t.integerBytesLength !in 0..MAX_INTEGER_BYTES) fail("invalid integer payload length")
            val r =
                Payload(
                    t.kind,
                    List(t.integerBytesLength) { t.integerBytes(it).toByte() },
                    t.bits,
                    t.text,
                    List(count(t.childrenLength)) { t.children(it) },
                    t.target,
                )
            val childDepth = r.children.maxOfOrNull { depths[it] ?: fail("unknown or forward constant dependency") } ?: -1
            val depth = 1 + childDepth
            if (depth > MAX_DEPTH) fail("constant nesting exceeds limit")
            val constant =
                when (r.kind) {
                    ModelConstantKind.INTEGER -> {
                        if (r.integer.isEmpty()) fail("empty integer payload")
                        ChirConstant.Integer(BigInteger(r.integer.toByteArray()))
                    }

                    ModelConstantKind.FLOAT16 -> {
                        ChirConstant.Float16(r.bits.toUShort())
                    }

                    ModelConstantKind.FLOAT32 -> {
                        ChirConstant.Float32(r.bits.toInt())
                    }

                    ModelConstantKind.FLOAT64 -> {
                        ChirConstant.Float64(r.bits.toLong())
                    }

                    ModelConstantKind.BOOL -> {
                        ChirConstant.Bool(r.bits == 1uL)
                    }

                    ModelConstantKind.RUNE -> {
                        if (r.bits > 0x10ffffuL || r.bits in 0xd800uL..0xdfffuL) fail("invalid Unicode scalar")
                        ChirConstant.Rune(r.bits.toInt())
                    }

                    ModelConstantKind.TEXT -> {
                        ChirConstant.Text(r.text ?: fail("missing string payload"))
                    }

                    ModelConstantKind.NULL_VALUE -> {
                        ChirConstant.Null
                    }

                    ModelConstantKind.ZERO -> {
                        ChirConstant.Zero
                    }

                    ModelConstantKind.AGGREGATE -> {
                        ChirConstant.Aggregate(r.children.map { values[it] ?: fail("unknown child") })
                    }

                    ModelConstantKind.FUNCTION_ADDRESS, ModelConstantKind.GLOBAL_ADDRESS -> {
                        ChirConstant.SymbolAddress(
                            semanticId(r.target),
                            if (r.kind ==
                                ModelConstantKind.FUNCTION_ADDRESS
                            ) {
                                ChirConstantSymbolKind.FUNCTION
                            } else {
                                ChirConstantSymbolKind.GLOBAL
                            },
                        )
                    }

                    else -> {
                        fail("unknown constant kind ${r.kind}")
                    }
                }
            if (payload(constant) { ids[it] ?: fail("unknown child") } != r) fail("invalid or noncanonical constant payload")
            val typed = ChirTypedConstant(type, constant)
            if (!keys.add(t.typeId to r)) fail("duplicate constant payload")
            ids[typed] = t.constantId
            values[t.constantId] = typed
            depths[t.constantId] = depth
        }
        return values
    }

    fun encodeValue(
        builder: FlatBufferBuilder,
        base: Int,
        id: UInt,
        value: ChirConstantValue,
    ): Int {
        val attributes =
            value.attributes.map { attribute ->
                when (attribute) {
                    is ChirBooleanAttribute -> {
                        ModelAttribute.createModelAttribute(
                            builder,
                            builder.createString(attribute.key),
                            ModelAttributeKind.BOOL,
                            attribute.enabled,
                            0,
                        )
                    }

                    is ChirStringAttribute -> {
                        ModelAttribute.createModelAttribute(
                            builder,
                            builder.createString(attribute.key),
                            ModelAttributeKind.STRING,
                            false,
                            builder.createString(attribute.value),
                        )
                    }
                }
            }
        return ModelConstantValue.createModelConstantValue(
            builder,
            base,
            id,
            ModelConstantValue.createAttributesVector(builder, attributes.toIntArray()),
            ModelConstantValue.createAnnotationsVector(builder, value.annotations.map(builder::createString).toIntArray()),
            ModelConstantValue.createUserIdsVector(builder, value.userIds.map { builder.createString(it.value) }.toIntArray()),
        )
    }

    fun decodeValue(
        record: ModelConstantValue,
        types: Map<UInt, ChirTypeRef>,
        constants: Map<UInt, ChirTypedConstant>,
    ): ChirConstantValue {
        val base = record.base ?: fail("missing constant value base")
        val typed = constants[record.constantId] ?: fail("unknown constant pool reference")
        if (types[base.type] != typed.type || base.kind != PackageFormat.ValueKind.LITERAL) fail("constant value type or kind mismatch")
        val attributes =
            List(count(record.attributesLength)) {
                val attr = record.attributes(it) ?: fail("missing attribute")
                val key = attr.key ?: fail("missing attribute key")
                when (attr.kind) {
                    ModelAttributeKind.BOOL -> {
                        if (attr.text != null) fail("unexpected boolean attribute text")
                        ChirBooleanAttribute(key, attr.enabled)
                    }

                    ModelAttributeKind.STRING -> {
                        if (attr.enabled) fail("unexpected string attribute flag")
                        ChirStringAttribute(key, attr.text ?: fail("missing attribute text"))
                    }

                    else -> {
                        fail("unknown attribute kind")
                    }
                }
            }
        val users = List(count(record.userIdsLength)) { semanticId(record.userIds(it)) }
        if (attributes.distinct().size != attributes.size || users.distinct().size != users.size) fail("duplicate constant value metadata")
        return ChirConstantValue(
            semanticId(base.identifier),
            typed.type,
            typed.constant,
            attributes.toSet(),
            List(count(record.annotationsLength)) { record.annotations(it) ?: fail("missing annotation") },
            users.toSet(),
        )
    }

    private fun semanticId(value: String?): ChirSemanticId =
        ChirSemanticId(value?.takeIf { it.isNotBlank() } ?: fail("missing semantic identity"))

    private fun count(value: Int): Int {
        if (value !in 0..MAX_COUNT) fail("invalid constant vector length")
        return value
    }

    private fun fail(message: String): Nothing = throw ChirSerializationException(message)
}
