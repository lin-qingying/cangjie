package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.type.ChirTypeRef
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlan
import org.cangnova.cangjie.llvm.api.plan.PlanConstant
import org.cangnova.cangjie.llvm.api.plan.PlanConstantKind
import org.cangnova.cangjie.llvm.api.plan.PlanGlobal
import org.cangnova.cangjie.llvm.api.plan.PlanGlobalLinkage
import org.cangnova.cangjie.llvm.api.plan.PlanType
import org.cangnova.cangjie.llvm.api.plan.PlanTypeId
import org.cangnova.cangjie.llvm.api.plan.PlanTypeKind
import org.cangnova.cangjie.llvm.jni.StructuredLlvmNative

/** TypeInfo field order confirmed in the SDK 1.2.1 Linux x64 IR. */
internal enum class CjNative64TypeInfoField {
    NAME, KIND, FLAGS, FIELD_COUNT, INSTANCE_SIZE, GC_TIB, UUID, ALIGNMENT,
    TYPE_ARGUMENT_COUNT, INHERIT_COUNT, FIELD_OFFSETS, SOURCE_GENERIC_OR_FINALIZER,
    TYPE_ARGUMENTS, FIELD_TYPES, SUPER_TYPE, EXTENSION_DEFINITIONS, METHOD_TABLE, REFLECTION,
}

/** References into the support plan, not runtime pointers. */
internal sealed interface ClassGcTibSupport {
    data class Inline(val taggedWord: ULong) : ClassGcTibSupport
    data class Standard(val addressConstantIndex: Int) : ClassGcTibSupport
}

/** Constants intended for incorporation into a future complete TypeInfo initializer. */
internal data class ClassTypeInfoSupport(
    val ownerId: ChirSemanticId,
    val typeInfoSymbol: String,
    val typeInfoGlobalIndex: Int,
    val namePointer: Int,
    val fieldOffsetsPointer: Int,
    val fieldTypesPointer: Int,
    val gcTib: ClassGcTibSupport,
)

internal data class ClassTypeInfoSupportPlan(
    val plan: LlvmModulePlan,
    val typeInfoType: PlanTypeId,
    val classes: Map<ChirSemanticId, ClassTypeInfoSupport>,
)

/**
 * Prepare immutable TypeInfo support tables in an isolated module plan.
 * TypeInfo itself remains an external declaration; no object allocation or
 * runtime registration is emitted. All names must be supplied explicitly.
 */
internal object CjNative64TypeInfoSupportGlobals {
    fun build(
        metadata: ClassTypeInfoCandidateSet,
        moduleName: String,
        targetTriple: String,
        runtimeNames: Map<ChirSemanticId, String>,
        fieldTypeSymbols: Map<ChirTypeRef, String>,
    ): ClassTypeInfoSupportPlan {
        require(targetTriple == "x86_64-unknown-linux-gnu") {
            "TypeInfo support emission currently requires the audited Linux x64 target"
        }
        require(runtimeNames.keys == metadata.candidates.keys) { "every class requires an explicit runtime type name" }
        require(runtimeNames.values.distinct().size == runtimeNames.size) { "duplicate runtime type name" }
        require(runtimeNames.values.all { it.isNotBlank() && it.none { c -> c.code == 0 } && !it.endsWith(".ti") }) {
            "invalid runtime type name"
        }
        require(fieldTypeSymbols.values.all { it.isNotBlank() && it.none { c -> c.code == 0 } && it.endsWith(".ti") }) {
            "invalid TypeInfo symbol"
        }
        val types = mutableListOf<PlanType>()
        fun type(
            kind: PlanTypeKind,
            bits: Int = 0,
            name: String? = null,
            elements: List<PlanTypeId> = emptyList(),
            count: Int = 0,
        ): PlanTypeId {
            val existing = types.firstOrNull {
                it.kind == kind && it.bitWidth == bits && it.name == name &&
                    it.elements == elements && it.arrayLength == count
            }
            if (existing != null) return existing.id
            val id = PlanTypeId(types.size)
            types += PlanType(id, kind, bits, name, elements, count)
            return id
        }

        val i8 = type(PlanTypeKind.INTEGER, 8)
        val i16 = type(PlanTypeKind.INTEGER, 16)
        val i32 = type(PlanTypeKind.INTEGER, 32)
        val ptr = type(PlanTypeKind.POINTER)
        val typeInfoFields = CjNative64TypeInfoField.entries.map {
            when (it) {
                CjNative64TypeInfoField.KIND, CjNative64TypeInfoField.FLAGS,
                CjNative64TypeInfoField.ALIGNMENT, CjNative64TypeInfoField.TYPE_ARGUMENT_COUNT -> i8
                CjNative64TypeInfoField.FIELD_COUNT, CjNative64TypeInfoField.INHERIT_COUNT -> i16
                CjNative64TypeInfoField.INSTANCE_SIZE, CjNative64TypeInfoField.UUID -> i32
                else -> ptr
            }
        }
        val tiType = type(PlanTypeKind.STRUCT, name = "TypeInfo", elements = typeInfoFields)
        val globals = mutableListOf<PlanGlobal>()
        val constants = mutableListOf<PlanConstant>()
        val constantIndices = linkedMapOf<PlanConstant, Int>()
        val declarations = linkedMapOf<String, Int>()

        fun constant(value: PlanConstant): Int = constantIndices.getOrPut(value) {
            constants.size.also { constants += value }
        }
        fun bits(t: PlanTypeId, value: Long): Int = constant(PlanConstant(t, PlanConstantKind.BITS, value))
        fun aggregate(t: PlanTypeId, children: List<Int>): Int =
            constant(PlanConstant(t, PlanConstantKind.AGGREGATE, references = children))
        fun address(index: Int): Int =
            constant(PlanConstant(ptr, PlanConstantKind.GLOBAL_ADDRESS, references = listOf(index)))
        fun declareTypeInfo(symbol: String): Int = declarations.getOrPut(symbol) {
            globals.size.also { globals += PlanGlobal(symbol, tiType, true, null) }
        }
        fun defineTable(name: String, t: PlanTypeId, initializer: Int): Int {
            val index = globals.size
            globals += PlanGlobal(name, t, false, null, linkage = PlanGlobalLinkage.PRIVATE,
                initializerConstantIndex = initializer)
            return address(index)
        }
        fun arrayTable(name: String, element: PlanTypeId, values: List<Int>): Int {
            if (values.isEmpty()) return bits(ptr, 0)
            val array = type(PlanTypeKind.ARRAY, elements = listOf(element), count = values.size)
            return defineTable(name, array, aggregate(array, values))
        }

        // Canonical order prevents declaration traversal from changing symbol indices.
        val ordered = metadata.candidates.values.sortedBy { it.ownerId.value }
        val ownerSymbols = runtimeNames.mapValues { "${it.value}.ti" }
        ordered.forEach { declareTypeInfo(ownerSymbols.getValue(it.ownerId)) }
        val classes = linkedMapOf<ChirSemanticId, ClassTypeInfoSupport>()
        for (candidate in ordered) {
            val runtimeName = runtimeNames.getValue(candidate.ownerId)
            val symbol = ownerSymbols.getValue(candidate.ownerId)
            val fieldPointers = candidate.fields.map { field ->
                val fieldSymbol = fieldTypeSymbols[field.fieldType]
                    ?: throw CodegenLoweringException("missing TypeInfo symbol for field ${field.fieldId}", candidate.ownerId)
                address(declareTypeInfo(fieldSymbol))
            }
            val namePointer = arrayTable("$runtimeName.name", i8,
                (runtimeName.encodeToByteArray() + byteArrayOf(0)).map { bits(i8, it.toLong() and 255) })
            val offsets = arrayTable("$symbol.offsets", i32,
                candidate.fields.map { bits(i32, it.payloadOffset.toLong()) })
            val fieldTypes = arrayTable("$symbol.fields", ptr, fieldPointers)
            val gcTib = when (val tib = candidate.gcTib) {
                is CjNative64GcTib.Inline -> ClassGcTibSupport.Inline(tib.taggedWord)
                is CjNative64GcTib.Standard -> {
                    val bitmap = tib.bitmapWords()
                    val bytesType = type(PlanTypeKind.ARRAY, elements = listOf(i8), count = bitmap.size)
                    val bitmapType = type(PlanTypeKind.STRUCT, elements = listOf(i32, bytesType))
                    val bytes = aggregate(bytesType, bitmap.map { bits(i8, it.toLong() and 255) })
                    ClassGcTibSupport.Standard(defineTable("$symbol.bitmap", bitmapType,
                        aggregate(bitmapType, listOf(bits(i32, tib.wordCount.toLong()), bytes))))
                }
            }
            classes[candidate.ownerId] = ClassTypeInfoSupport(candidate.ownerId, symbol, declarations.getValue(symbol),
                namePointer, offsets, fieldTypes, gcTib)
        }
        val plan = LlvmModulePlan(moduleName = moduleName, targetTriple = targetTriple,
            dataLayout = metadata.payloads.dataLayout, types = types, functions = emptyList(),
            globals = globals, constants = constants)
        plan.validate()
        // Confirm the exact storage shape including padding using native LLVM.
        val layout = StructuredLlvmNative.queryTypeLayouts(plan.dataLayout, types).getValue(tiType)
        require(layout.allocationSize == 96L && layout.abiAlignment == 8L &&
            layout.fieldOffsets == listOf(0L, 8L, 9L, 10L, 12L, 16L, 24L, 28L, 29L, 30L,
                32L, 40L, 48L, 56L, 64L, 72L, 80L, 88L)
        ) { "target TypeInfo layout differs from the audited SDK 1.2.1 Linux x64 ABI" }
        return ClassTypeInfoSupportPlan(plan, tiType, classes)
    }
}
