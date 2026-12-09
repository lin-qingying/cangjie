package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.chir.core.declaration.ChirClassDeclaration

import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.llvm.api.plan.PlanType
import org.cangnova.cangjie.llvm.api.plan.PlanTypeId
import org.cangnova.cangjie.llvm.api.plan.PlanTypeKind
import org.cangnova.cangjie.llvm.api.plan.PlanTypeLayout
import org.cangnova.cangjie.llvm.jni.StructuredLlvmNative

internal data class ClassPayloadShape(
    val logical: ClassFieldLayout,
    val type: PlanTypeId,
)

internal data class ClassPayloadField(
    val slot: ClassFieldSlot,
    val type: PlanTypeId,
    val offset: Long,
    val size: Long,
    val alignment: Long,
)

/** Compile-time fixed payload layout; offsets deliberately exclude the runtime object header. */
internal data class ClassPayloadLayout(
    val ownerId: ChirSemanticId,
    val declaration: ChirClassDeclaration,
    val parentId: ChirSemanticId?,
    val type: PlanTypeId,
    val size: Long,
    val alignment: Long,
    val fields: List<ClassPayloadField>,
    /** Byte offsets of managed reference storage, not an encoded GCTib. */
    val managedReferenceOffsets: List<Long>,
)

internal data class ClassPayloadLayoutSet(
    val dataLayout: String,
    val types: List<PlanType>,
    val layouts: Map<ChirSemanticId, ClassPayloadLayout>,
    val typeLayouts: Map<PlanTypeId, PlanTypeLayout>,
)

/** Materialize the candidate payload shapes using LLVM, never JVM/host pointer sizes. */
internal object ClassPayloadLayouts {
    fun calculate(
        dataLayout: String,
        types: List<PlanType>,
        shapes: List<ClassPayloadShape>,
    ): ClassPayloadLayoutSet {
        val native = StructuredLlvmNative.queryTypeLayouts(dataLayout, types)
        val typeById = types.associateBy { it.id }

        fun references(id: PlanTypeId, base: Long, offsets: MutableList<Long>) {
            val type = typeById.getValue(id)
            when (type.kind) {
                PlanTypeKind.POINTER -> if (type.addressSpace == 1) offsets += base
                PlanTypeKind.STRUCT -> type.elements.forEachIndexed { index, field ->
                    references(field, Math.addExact(base, native.getValue(id).fieldOffsets[index]), offsets)
                }
                // No fixed-array payload mapping is enabled yet. Do not silently
                // omit managed references if a future caller adds an array.
                PlanTypeKind.ARRAY -> error("array payload storage requires explicit CJNative layout support")
                else -> Unit
            }
        }

        val result = shapes.associate { shape ->
            val owner = shape.logical.declaration.semanticId
            val type = typeById.getValue(shape.type)
            check(type.kind == PlanTypeKind.STRUCT && type.elements.size == shape.logical.slots.size)
            val layout = native.getValue(shape.type)
            val fields = shape.logical.slots.mapIndexed { index, slot ->
                val fieldType = type.elements[index]
                val field = native.getValue(fieldType)
                ClassPayloadField(slot, fieldType, layout.fieldOffsets[index], field.allocationSize, field.abiAlignment)
            }
            val offsets = mutableListOf<Long>()
            references(shape.type, 0, offsets)
            owner to ClassPayloadLayout(
                owner, shape.logical.declaration, shape.logical.parentId, shape.type, layout.allocationSize, layout.abiAlignment,
                fields, offsets.distinct().sorted(),
            )
        }
        check(result.size == shapes.size) { "duplicate payload owner" }
        for (layout in result.values) {
            val parent = layout.parentId?.let(result::getValue) ?: continue
            val prefix = layout.fields.take(parent.fields.size)
            if (prefix != parent.fields) {
                throw CodegenLoweringException("inherited payload offsets differ from superclass layout", layout.ownerId)
            }
        }
        return ClassPayloadLayoutSet(dataLayout, types, result, native)
    }
}
