package org.cangnova.cangjie.chir.core.serializer

import PackageFormat.ModelReferenceValue
import PackageFormat.Value
import PackageFormat.ValueKind
import com.google.flatbuffers.FlatBufferBuilder
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.type.ChirTypeRef
import org.cangnova.cangjie.chir.core.value.ChirBlockGroupValue
import org.cangnova.cangjie.chir.core.value.ChirBlockValue
import org.cangnova.cangjie.chir.core.value.ChirFunctionValue
import org.cangnova.cangjie.chir.core.value.ChirGlobalValue
import org.cangnova.cangjie.chir.core.value.ChirImportedFunctionValue
import org.cangnova.cangjie.chir.core.value.ChirImportedVariableValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.chir.core.value.ChirValue

/** Keeps use-site metadata independent of declaration identity. */
internal object ChirModelReferenceCodec {
    fun encode(b: FlatBufferBuilder, id: UInt, value: ChirValue, typeIdOf: (ChirTypeRef) -> UInt): Int {
        val (kind, owner) = when (value) {
            is ChirLocalValue -> ValueKind.LOCALVAR to null
            is ChirParameterValue -> ValueKind.PARAMETER to value.ownerFunctionId
            is ChirGlobalValue -> ValueKind.GLOBALVAR to null
            is ChirFunctionValue -> ValueKind.FUNC to null
            is ChirImportedFunctionValue -> ValueKind.IMPORTED_FUNC to null
            is ChirImportedVariableValue -> ValueKind.IMPORTED_VAR to null
            is ChirBlockValue -> ValueKind.BLOCK to value.ownerFunctionId
            is ChirBlockGroupValue -> ValueKind.BLOCK_GROUP to null
            else -> fail("non-reference operand")
        }
        val base = Value.createValue(b, 0, typeIdOf(value.type), b.createString(value.semanticId.value), kind, id, 0uL, 0)
        return ModelReferenceValue.createModelReferenceValue(
            b, base, b.createString(value.displayName ?: fail("missing reference name")),
            owner?.let { b.createString(it.value) } ?: 0,
            ModelReferenceValue.createAttributesVector(b, ChirModelDeclarationCodec.encodeAttributes(b, value.attributes)),
            ModelReferenceValue.createAnnotationsVector(b, value.annotations.map(b::createString).toIntArray()),
            ModelReferenceValue.createUserIdsVector(b, value.userIds.map { b.createString(it.value) }.toIntArray()),
        )
    }

    fun decode(record: ModelReferenceValue, types: Map<UInt, ChirTypeRef>): ChirValue {
        val base = record.base ?: fail("missing reference base")
        val id = semantic(base.identifier)
        val type = types[base.type] ?: fail("unknown reference type")
        val name = record.name ?: fail("missing reference name")
        val attributes = ChirModelDeclarationCodec.decodeAttributes(record.attributesLength, record::attributes)
        val annotations = List(count(record.annotationsLength)) { record.annotations(it) ?: fail("missing reference annotation") }
        val users = List(count(record.userIdsLength)) { semantic(record.userIds(it)) }
        if (users.distinct().size != users.size) fail("duplicate reference user")
        val userIds = users.toSet()
        val owner = record.ownerFunction
        if ((base.kind == ValueKind.PARAMETER || base.kind == ValueKind.BLOCK) != (owner != null)) {
            fail("invalid reference owner")
        }
        return when (base.kind) {
            ValueKind.LOCALVAR -> ChirLocalValue(id, type, name, attributes, annotations, userIds)
            ValueKind.PARAMETER -> ChirParameterValue(id, type, name, semantic(owner), attributes, annotations, userIds)
            ValueKind.GLOBALVAR -> ChirGlobalValue(id, type, name, attributes, annotations, userIds)
            ValueKind.FUNC -> ChirFunctionValue(id, type, name, attributes, annotations, userIds)
            ValueKind.IMPORTED_FUNC -> ChirImportedFunctionValue(id, type, name, attributes, annotations, userIds)
            ValueKind.IMPORTED_VAR -> ChirImportedVariableValue(id, type, name, attributes, annotations, userIds)
            ValueKind.BLOCK -> ChirBlockValue(id, type, name, semantic(owner), attributes, annotations, userIds)
            ValueKind.BLOCK_GROUP -> ChirBlockGroupValue(id, type, name, attributes, annotations, userIds)
            else -> fail("unsupported reference kind")
        }
    }

    private fun count(n: Int): Int = n.also { if (it !in 0..1_000_000) fail("invalid reference vector length") }
    private fun semantic(text: String?): ChirSemanticId = ChirSemanticId(text?.takeIf { it.isNotBlank() } ?: fail("missing reference identity"))
    private fun fail(message: String): Nothing = throw ChirSerializationException(message)
}
