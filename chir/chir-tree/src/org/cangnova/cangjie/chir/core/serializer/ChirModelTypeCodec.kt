package org.cangnova.cangjie.chir.core.serializer

import PackageFormat.CHIRPackage
import PackageFormat.ModelEnumCase
import PackageFormat.ModelType
import PackageFormat.ModelTypeKind
import PackageFormat.TypeElem
import com.google.flatbuffers.FlatBufferBuilder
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
import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId
import org.cangnova.cangjie.chir.core.type.ChirUnresolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirVArrayType

/** Lossless v2 type records; no type identity is inferred from a display name. */
@OptIn(ExperimentalUnsignedTypes::class)
internal object ChirModelTypeCodec {
    private val primitiveKinds =
        mapOf(
            ChirPrimitiveType.INT8 to ModelTypeKind.INT8,
            ChirPrimitiveType.INT16 to ModelTypeKind.INT16,
            ChirPrimitiveType.INT32 to ModelTypeKind.INT32,
            ChirPrimitiveType.INT64 to ModelTypeKind.INT64,
            ChirPrimitiveType.INT_NATIVE to ModelTypeKind.INT_NATIVE,
            ChirPrimitiveType.UINT8 to ModelTypeKind.UINT8,
            ChirPrimitiveType.UINT16 to ModelTypeKind.UINT16,
            ChirPrimitiveType.UINT32 to ModelTypeKind.UINT32,
            ChirPrimitiveType.UINT64 to ModelTypeKind.UINT64,
            ChirPrimitiveType.UINT_NATIVE to ModelTypeKind.UINT_NATIVE,
            ChirPrimitiveType.FLOAT16 to ModelTypeKind.FLOAT16,
            ChirPrimitiveType.FLOAT32 to ModelTypeKind.FLOAT32,
            ChirPrimitiveType.FLOAT64 to ModelTypeKind.FLOAT64,
            ChirPrimitiveType.RUNE to ModelTypeKind.RUNE,
            ChirPrimitiveType.BOOL to ModelTypeKind.BOOLEAN,
            ChirPrimitiveType.UNIT to ModelTypeKind.UNIT,
            ChirPrimitiveType.NOTHING to ModelTypeKind.NOTHING,
            ChirPrimitiveType.VOID to ModelTypeKind.VOID,
        )
    private val primitives = primitiveKinds.entries.associate { (type, kind) -> kind to type }

    private data class Record(
        val kind: UByte,
        val name: String? = null,
        val elements: List<ChirTypeRef> = emptyList(),
        val arguments: List<ChirTypeRef> = emptyList(),
        val supers: List<ChirTypeRef> = emptyList(),
        val result: ChirTypeRef? = null,
        val receiver: ChirTypeRef? = null,
        val size: Long = -1,
        val flag: Boolean = false,
        val cases: List<ChirEnumCaseType> = emptyList(),
    )

    private fun record(ref: ChirTypeRef): Record =
        when (ref) {
            is ChirUnresolvedTypeRef -> {
                Record(ModelTypeKind.UNRESOLVED, name = ref.symbol)
            }

            is ChirResolvedTypeRef -> {
                when (val type = ref.type) {
                    is ChirPrimitiveType -> {
                        Record(primitiveKinds.getValue(type))
                    }

                    is ChirNamedType -> {
                        Record(ModelTypeKind.NAMED, name = type.name, arguments = type.typeArguments)
                    }

                    is ChirTupleType -> {
                        Record(ModelTypeKind.TUPLE, elements = type.elementTypes)
                    }

                    is ChirFunctionType -> {
                        Record(
                            ModelTypeKind.FUNCTION,
                            elements = type.parameterTypes,
                            result = type.returnType,
                            receiver = type.receiverType,
                            flag = type.throws,
                        )
                    }

                    is ChirStructType -> {
                        Record(ModelTypeKind.STRUCT, name = type.declarationId.qualifiedName, elements = type.fieldTypes, arguments = type.typeArguments)
                    }

                    is ChirClassType -> {
                        Record(
                            ModelTypeKind.CLASS,
                            name = type.declarationId.qualifiedName,
                            elements = type.fieldTypes,
                            arguments = type.typeArguments,
                            supers = type.superTypes,
                        )
                    }

                    is ChirEnumType -> {
                        Record(ModelTypeKind.ENUM, name = type.declarationId.qualifiedName, arguments = type.typeArguments, cases = type.cases, flag = type.nonExhaustive)
                    }

                    is ChirRawArrayType -> {
                        Record(ModelTypeKind.RAW_ARRAY, elements = listOf(type.elementType), size = type.dimensions.toLong())
                    }

                    is ChirVArrayType -> {
                        Record(ModelTypeKind.VARRAY, elements = listOf(type.elementType), size = type.size)
                    }

                    is ChirCPointerType -> {
                        Record(ModelTypeKind.C_POINTER, elements = listOf(type.pointeeType))
                    }

                    ChirCStringType -> {
                        Record(ModelTypeKind.C_STRING)
                    }

                    is ChirGenericType -> {
                        Record(
                            ModelTypeKind.GENERIC,
                            name = type.identifier,
                            elements = type.upperBounds,
                            size = type.declarationIndex?.toLong() ?: -1,
                        )
                    }

                    is ChirRefType -> {
                        Record(ModelTypeKind.REF, elements = listOf(type.referencedType), flag = type.mutable)
                    }

                    is ChirBoxType -> {
                        Record(ModelTypeKind.BOX, elements = listOf(type.boxedType))
                    }

                    is ChirThisType -> {
                        Record(ModelTypeKind.THIS, name = type.ownerTypeName)
                    }
                }
            }
        }

    fun children(ref: ChirTypeRef): List<ChirTypeRef> =
        record(ref).let {
            it.elements + it.arguments + it.supers + listOfNotNull(it.result, it.receiver) + it.cases.flatMap { case -> case.payloadTypes }
        }

    fun encode(
        builder: FlatBufferBuilder,
        id: UInt,
        ref: ChirTypeRef,
        idOf: (ChirTypeRef) -> UInt,
    ): Int {
        val r = record(ref)
        if (r.size < -1 || (r.kind == ModelTypeKind.VARRAY && r.size < 0)) {
            throw ChirSerializationException("invalid type size or index: ${ref.renderName}")
        }
        val name = r.name?.let(builder::createString) ?: 0
        val elements = ModelType.createElementsVector(builder, r.elements.map(idOf).toUIntArray())
        val arguments = ModelType.createArgumentsVector(builder, r.arguments.map(idOf).toUIntArray())
        val supers = ModelType.createSuperTypesVector(builder, r.supers.map(idOf).toUIntArray())
        val cases =
            ModelType.createCasesVector(
                builder,
                r.cases
                    .map {
                        ModelEnumCase.createModelEnumCase(
                            builder,
                            builder.createString(it.name),
                            ModelEnumCase.createPayloadTypesVector(builder, it.payloadTypes.map(idOf).toUIntArray()),
                        )
                    }.toIntArray(),
            )
        return ModelType.createModelType(
            builder,
            id,
            r.kind,
            name,
            elements,
            arguments,
            supers,
            r.result?.let(idOf) ?: 0u,
            r.receiver?.let(idOf) ?: 0u,
            r.size,
            r.flag,
            cases,
        )
    }

    fun decode(root: CHIRPackage): Map<UInt, ChirTypeRef> {
        val result = linkedMapOf<UInt, ChirTypeRef>()

        fun child(id: UInt): ChirTypeRef =
            result[id]
                ?: throw ChirSerializationException("unknown or forward type dependency $id")

        fun count(value: Int): Int {
            if (value !in 0..1_000_000) throw ChirSerializationException("invalid type vector length $value")
            return value
        }
        for (i in 0 until count(root.typesLength)) {
            if (root.typesType(i) != TypeElem.ModelType) throw ChirSerializationException("expected structured type record")
            val t =
                root.types(ModelType(), i) as? ModelType
                    ?: throw ChirSerializationException("missing type record $i")
            if (t.typeId == 0u || t.typeId in result) throw ChirSerializationException("invalid or duplicate type id ${t.typeId}")
            val r =
                Record(
                    t.kind,
                    t.name,
                    List(count(t.elementsLength)) { child(t.elements(it)) },
                    List(count(t.argumentsLength)) { child(t.arguments(it)) },
                    List(count(t.superTypesLength)) { child(t.superTypes(it)) },
                    t.returnType.takeIf { it != 0u }?.let(::child),
                    t.receiverType.takeIf { it != 0u }?.let(::child),
                    t.size,
                    t.flag,
                    List(count(t.casesLength)) { index ->
                        val case = t.cases(index) ?: throw ChirSerializationException("missing enum case")
                        ChirEnumCaseType(
                            case.name ?: throw ChirSerializationException("missing enum case name"),
                            List(count(case.payloadTypesLength)) { child(case.payloadTypes(it)) },
                        )
                    },
                )

            fun name() = r.name ?: throw ChirSerializationException("missing type name")

            fun nominalId(): ChirTypeDeclarationId {
                val qualified = name()
                return ChirTypeDeclarationId(qualified.substringBeforeLast("/", ""), qualified.substringAfterLast("/"))
            }

            fun element() = r.elements.singleOrNull() ?: throw ChirSerializationException("expected exactly one element type")

            fun resolved(type: org.cangnova.cangjie.chir.core.type.ChirType) = ChirResolvedTypeRef(type)
            val ref =
                primitives[r.kind]?.let(::resolved) ?: when (r.kind) {
                    ModelTypeKind.UNRESOLVED -> {
                        ChirUnresolvedTypeRef(name())
                    }

                    ModelTypeKind.NAMED -> {
                        resolved(ChirNamedType(name(), r.arguments))
                    }

                    ModelTypeKind.TUPLE -> {
                        resolved(ChirTupleType(r.elements))
                    }

                    ModelTypeKind.FUNCTION -> {
                        resolved(
                            ChirFunctionType(
                                r.elements,
                                r.result ?: throw ChirSerializationException("missing function return type"),
                                r.receiver,
                                r.flag,
                            ),
                        )
                    }

                    ModelTypeKind.STRUCT -> {
                        resolved(ChirStructType(nominalId(), r.elements, r.arguments))
                    }

                    ModelTypeKind.CLASS -> {
                        resolved(ChirClassType(nominalId(), r.elements, r.supers, r.arguments))
                    }

                    ModelTypeKind.ENUM -> {
                        resolved(ChirEnumType(nominalId(), r.cases, r.arguments, r.flag))
                    }

                    ModelTypeKind.RAW_ARRAY -> {
                        if (r.size !in 1L..UInt.MAX_VALUE.toLong()) throw ChirSerializationException("invalid RawArray dimensions")
                        resolved(ChirRawArrayType(element(), r.size.toUInt()))
                    }

                    ModelTypeKind.VARRAY -> {
                        if (r.size < 0) throw ChirSerializationException("invalid VArray size")
                        resolved(ChirVArrayType(element(), r.size))
                    }

                    ModelTypeKind.C_POINTER -> {
                        resolved(ChirCPointerType(element()))
                    }

                    ModelTypeKind.C_STRING -> {
                        resolved(ChirCStringType)
                    }

                    ModelTypeKind.GENERIC -> {
                        if (r.size !in -1L..Int.MAX_VALUE.toLong()) throw ChirSerializationException("invalid generic parameter index")
                        resolved(ChirGenericType(name(), r.elements, r.size.takeIf { it >= 0 }?.toInt()))
                    }

                    ModelTypeKind.REF -> {
                        resolved(ChirRefType(element(), r.flag))
                    }

                    ModelTypeKind.BOX -> {
                        resolved(ChirBoxType(element()))
                    }

                    ModelTypeKind.THIS -> {
                        resolved(ChirThisType(name()))
                    }

                    else -> {
                        throw ChirSerializationException("unknown model type kind ${r.kind}")
                    }
                }
            // Reject fields inappropriate for the given kind instead of silently ignoring them.
            if (record(ref) != r) throw ChirSerializationException("invalid metadata for type ${t.typeId}")
            result[t.typeId] = ref
        }
        return result
    }
}
