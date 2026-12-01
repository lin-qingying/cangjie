package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.chir.core.declaration.ChirClassDeclaration

import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.type.ChirTypeRef
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.llvm.api.plan.PlanTypeId
import org.cangnova.cangjie.llvm.api.plan.PlanTypeKind

/**
 * GCTib encoding for the audited non-ARM32 runtime.
 *
 * Reference slots are eight bytes wide, relative to the payload (not the
 * object header). The high bit distinguishes an inline bitmap from a pointer
 * to StdGCTib. Standard bitmaps are logical records, never native addresses.
 */
internal sealed interface CjNative64GcTib {
    data class Inline(val taggedWord: ULong) : CjNative64GcTib {
        init {
            require(taggedWord and (1uL shl 63) != 0uL)
        }
    }

    class Standard(words: ByteArray) : CjNative64GcTib {
        private val storage = words.copyOf()
        val wordCount: UInt get() = storage.size.toUInt()
        fun bitmapWords(): ByteArray = storage.copyOf()

        override fun equals(other: Any?): Boolean =
            other is Standard && storage.contentEquals(other.storage)

        override fun hashCode(): Int = storage.contentHashCode()
        override fun toString(): String = "Standard(wordCount=$wordCount)"
    }

    companion object {
        private const val REFERENCE_BYTES = 8L
        private const val INLINE_SLOTS = 63L

        fun encode(payloadSize: Long, offsets: List<Long>): CjNative64GcTib {
            require(payloadSize in 0..UInt.MAX_VALUE.toLong()) { "payload size is outside runtime MSize" }
            require(offsets.zipWithNext().all { (a, b) -> a < b }) { "reference offsets must be sorted and unique" }
            require(offsets.all { it >= 0 && it % REFERENCE_BYTES == 0L && it <= payloadSize - REFERENCE_BYTES }) {
                "reference slot is unaligned or outside the payload"
            }

            val slots = (payloadSize + REFERENCE_BYTES - 1) / REFERENCE_BYTES
            // Use the full payload extent, not merely the highest set bit.
            // Range scanning must never shift an inline word by >= 64 bits.
            if (slots <= INLINE_SLOTS) {
                var bits = 1uL shl 63
                for (offset in offsets) {
                    bits = bits or (1uL shl (offset / REFERENCE_BYTES).toInt())
                }
                return Inline(bits)
            }

            // StdGCTib.nBitmapWords counts bytes, each covering eight slots.
            // Keep the payload coverage, including trailing scalar fields.
            val words = ByteArray(((slots + 7) / 8).toInt())
            for (offset in offsets) {
                val slot = offset / REFERENCE_BYTES
                val index = (slot / 8).toInt()
                words[index] = (words[index].toInt() or (1 shl (slot % 8).toInt())).toByte()
            }
            return Standard(words)
        }
    }
}

/** Retains semantic types, not only LLVM type IDs which erase class identity. */
internal data class ClassTypeInfoField(
    val ownerId: ChirSemanticId,
    val fieldId: ChirSemanticId,
    val fieldType: ChirTypeRef,
    val payloadOffset: UInt,
)

/**
 * The layout-derived portion of a future TypeInfo initializer. Linkage,
 * runtime type names, method tables, finalizers and registration are not
 * guessed or filled with dummy values.
 */
internal data class ClassTypeInfoCandidate(
    val ownerId: ChirSemanticId,
    val declaration: ChirClassDeclaration,
    val parentId: ChirSemanticId?,
    val payloadType: PlanTypeId,
    val instanceSize: UInt,
    val alignment: UByte,
    val fields: List<ClassTypeInfoField>,
    val gcTib: CjNative64GcTib,
    val hasReferenceFields: Boolean,
) {
    val fieldCount: UShort get() = fields.size.toUShort()
}

internal data class ClassTypeInfoCandidateSet(
    val payloads: ClassPayloadLayoutSet,
    val candidates: Map<ChirSemanticId, ClassTypeInfoCandidate>,
)

/** Fixed local class metadata for the 64-bit reference format in MClass.h. */
internal object CjNative64TypeInfoCandidates {
    fun calculate(payloads: ClassPayloadLayoutSet): ClassTypeInfoCandidateSet {
        // A 32-bit or compressed reference DataLayout is not this runtime ABI.
        // Check LLVM's actual allocation size and alignment, not layout text.
        for (addressSpace in listOf(0, 1)) {
            val pointer = payloads.types.singleOrNull {
                it.kind == PlanTypeKind.POINTER && it.addressSpace == addressSpace
            } ?: throw IllegalArgumentException("missing pointer layout for address space $addressSpace")
            val layout = payloads.typeLayouts.getValue(pointer.id)
            require(layout.allocationSize == 8L && layout.abiAlignment == 8L) {
                "audited CJNative64 metadata requires eight-byte aligned native and managed pointers"
            }
        }

        val candidates = payloads.layouts.mapValues { (id, layout) ->
            fun requireLayout(condition: Boolean, message: String) {
                if (!condition) throw CodegenLoweringException(message, id)
            }
            requireLayout(id == layout.ownerId, "inconsistent payload owner")
            requireLayout(layout.size in 0..UInt.MAX_VALUE.toLong(), "instance size exceeds runtime MSize")
            requireLayout(layout.alignment in 1..UByte.MAX_VALUE.toLong() &&
                layout.alignment and (layout.alignment - 1) == 0L,
                "instance alignment exceeds runtime TypeInfo field")
            requireLayout(layout.fields.size <= UShort.MAX_VALUE.toInt(), "field count exceeds runtime TypeInfo field")
            val fields = layout.fields.map { field ->
                requireLayout(field.offset in 0..UInt.MAX_VALUE.toLong() &&
                    field.size >= 0 && field.offset <= layout.size && field.size <= layout.size - field.offset,
                    "field offset or size exceeds payload")
                requireLayout(field.slot.field.staticOwnerId == null, "static storage is not an instance field")
                ClassTypeInfoField(field.slot.ownerId, field.slot.field.semanticId, field.slot.field.type, field.offset.toUInt())
            }
            requireLayout(fields.map { it.fieldId }.distinct().size == fields.size, "duplicate TypeInfo field identity")
            val offsets = layout.managedReferenceOffsets
            requireLayout(offsets.isEmpty() || layout.alignment >= 8, "payload with references requires eight-byte alignment")
            val tib = try {
                CjNative64GcTib.encode(layout.size, offsets)
            } catch (e: IllegalArgumentException) {
                throw CodegenLoweringException("invalid GC reference layout: ${e.message}", id)
            }
            ClassTypeInfoCandidate(id, layout.declaration, layout.parentId, layout.type, layout.size.toUInt(),
                layout.alignment.toUByte(), fields, tib, offsets.isNotEmpty())
        }
        for (candidate in candidates.values) {
            val parent = candidate.parentId?.let { candidates[it]
                ?: throw CodegenLoweringException("missing superclass TypeInfo candidate", candidate.ownerId) } ?: continue
            if (candidate.fields.take(parent.fields.size) != parent.fields) {
                throw CodegenLoweringException("inherited TypeInfo field metadata differs", candidate.ownerId)
            }
        }
        return ClassTypeInfoCandidateSet(payloads, candidates)
    }
}
