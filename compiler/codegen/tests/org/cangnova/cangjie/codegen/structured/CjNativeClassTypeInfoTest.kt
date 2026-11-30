package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.chir.core.declaration.DefaultChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.serializer.ChirPackageCodec
import org.cangnova.cangjie.chir.core.type.ChirClassType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirStructType
import org.cangnova.cangjie.chir.core.type.ChirTupleType
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.cangnova.cangjie.codegen.context.CGContext
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test

class CjNativeClassTypeInfoTest {
    private fun id(text: String) = ChirSemanticId(text)

    private fun encode(size: Long, vararg offsets: Long) = CjNative64GcTib.encode(size, offsets.toList())

    /** Mirror the pinned runtime's bit visitation independently of the encoder. */
    private fun visit(tib: CjNative64GcTib): List<Long> = buildList {
        when (tib) {
            is CjNative64GcTib.Inline -> {
                var bits = tib.taggedWord and (1uL shl 63).inv()
                var address = 0L
                while (bits != 0uL) {
                    if (bits and 1uL != 0uL) add(address)
                    bits = bits shr 1
                    address += 8
                }
            }

            is CjNative64GcTib.Standard -> {
                for ((index, byte) in tib.bitmapWords().withIndex()) {
                    var bits = byte.toInt() and 0xff
                    var address = index.toLong() * 64
                    while (bits != 0) {
                        if (bits and 1 != 0) add(address)
                        bits = bits ushr 1
                        address += 8
                    }
                }
            }
        }
    }

    @Test
    fun `inline bitmap reserves highest bit and covers empty and last valid reference slots`() {
        assertEquals(CjNative64GcTib.Inline(0x8000000000000000uL), encode(0))
        assertEquals(CjNative64GcTib.Inline(0x8000000000000000uL), encode(7))
        val tib = encode(504, 0, 56, 64, 496) as CjNative64GcTib.Inline
        assertEquals(0xc000000000000181uL, tib.taggedWord)
        assertEquals(listOf(0L, 56L, 64L, 496L), visit(tib))
    }

    @Test
    fun `standard bitmap preserves all bytes including trailing scalar slots`() {
        val tib = encode(648, 0, 56, 64, 496, 504, 512) as CjNative64GcTib.Standard
        assertEquals(11u, tib.wordCount)
        val expected = byteArrayOf(0x81.toByte(), 1, 0, 0, 0, 0, 0, 0xc0.toByte(), 1, 0, 0)
        assertArrayEquals(expected, tib.bitmapWords())
        assertEquals(listOf(0L, 56L, 64L, 496L, 504L, 512L), visit(tib))
        val external = tib.bitmapWords()
        external[0] = 0
        assertArrayEquals(expected, tib.bitmapWords())
        assertEquals(encode(648, 0, 56, 64, 496, 504, 512), tib)
        // A large scalar-only object must not use an inline word merely
        // because its final reference index would fit in the short format.
        val noRefs = encode(505) as CjNative64GcTib.Standard
        assertEquals(8u, noRefs.wordCount)
        assertTrue(visit(noRefs).isEmpty())
    }

    @Test
    fun `rejects malformed reference slots and sizes instead of truncating metadata`() {
        for ((size, offsets) in listOf(
            -1L to emptyList(),
            (UInt.MAX_VALUE.toLong() + 1) to emptyList(),
            7L to listOf(0L),
            16L to listOf(1L),
            16L to listOf(-8L),
            16L to listOf(16L),
            16L to listOf(0L, 0L),
            16L to listOf(8L, 0L),
        )) {
            assertThrows(IllegalArgumentException::class.java) { CjNative64GcTib.encode(size, offsets) }
        }
        assertThrows(IllegalArgumentException::class.java) { CjNative64GcTib.Inline(0uL) }
    }

    @Test
    fun `bitmap visitation reproduces references across short and standard boundary cases`() {
        for (size in listOf(0L, 8L, 64L, 496L, 504L, 505L, 512L, 520L, 4096L)) {
            val offsets = (0 until size / 8).filter { it % 3 == 0L || it % 11 == 0L }.map { it * 8 }
            assertEquals(offsets, visit(CjNative64GcTib.encode(size, offsets)), "size=$size")
        }
    }

    private val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
    private val long = ChirResolvedTypeRef(ChirPrimitiveType.INT64)
    private val baseId = id("type:Base")
    private val derivedId = id("type:Derived")
    private val emptyId = id("type:Empty")
    private val wideId = id("type:Wide")
    private val baseRef = ChirResolvedTypeRef(ChirClassType("sample.Base"))
    private val derivedRef = ChirResolvedTypeRef(ChirClassType("sample.Derived"))

    private fun field(owner: String, name: String, type: ChirResolvedTypeRef, static: Boolean = false) =
        DefaultChirVariableDeclaration(id("field:$owner.$name"), name, type, false,
            staticOwnerId = if (static) id("type:$owner") else null)

    private fun fixture(): ChirPackage {
        val base = DefaultChirClassDeclaration(baseId, "Base", memberDeclarations = listOf(
            field("Base", "number", int),
            field("Base", "reference", baseRef),
            field("Base", "shared", int, static = true),
        ))
        val holder = DefaultChirStructDeclaration(id("type:Holder"), "Holder", fieldDeclarations = listOf(
            field("Holder", "pair", ChirResolvedTypeRef(ChirTupleType(listOf(int, derivedRef)))),
        ))
        val derived = DefaultChirClassDeclaration(derivedId, "Derived", superTypes = listOf(baseRef),
            directSuperclassId = baseId, memberDeclarations = listOf(
                field("Derived", "nested", ChirResolvedTypeRef(ChirStructType("sample.Holder"))),
            ))
        val wide = DefaultChirClassDeclaration(wideId, "Wide", memberDeclarations =
            (0 until 63).map { field("Wide", "scalar$it", long) } + field("Wide", "reference", derivedRef))
        return ChirPackage(id("pkg:sample"), "sample", listOf(ChirModule(id("mod:types"), "types",
            listOf(derived, holder, wide, base, DefaultChirClassDeclaration(emptyId, "Empty")))))
    }

    private fun calculate(pkg: ChirPackage, dataLayout: String) =
        StructuredChirLowering(CGContext(pkg, CodegenOptions(emitRuntimeDeclarations = false, targetDataLayout = dataLayout)))
            .calculateClassTypeInfoCandidates()

    private fun requireNative() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
    }

    @Test
    fun `TypeInfo candidates preserve inherited identities and nested managed reference slots`() {
        requireNative()
        val pkg = fixture()
        val target = "e-p:64:64-p1:64:64-i64:64"
        val metadata = calculate(pkg, target)
        val base = metadata.candidates.getValue(baseId)
        val derived = metadata.candidates.getValue(derivedId)
        assertEquals(16u, base.instanceSize)
        assertEquals(32u, derived.instanceSize)
        assertEquals(8u.toUByte(), derived.alignment)
        assertEquals(3u.toUShort(), derived.fieldCount)
        assertEquals(baseId, derived.parentId)
        assertEquals(base.fields, derived.fields.take(2))
        assertEquals(listOf(0u, 8u, 16u), derived.fields.map { it.payloadOffset })
        assertEquals(baseRef, derived.fields[1].fieldType)
        assertEquals(listOf(8L, 24L), visit(derived.gcTib))
        assertTrue(derived.hasReferenceFields)
        val empty = metadata.candidates.getValue(emptyId)
        assertEquals(0u, empty.instanceSize)
        assertFalse(empty.hasReferenceFields)
        assertTrue(visit(empty.gcTib).isEmpty())
        val wide = metadata.candidates.getValue(wideId)
        assertEquals(512u, wide.instanceSize)
        assertEquals(64u.toUShort(), wide.fieldCount)
        assertTrue(wide.gcTib is CjNative64GcTib.Standard)
        assertEquals(listOf(504L), visit(wide.gcTib))
        assertEquals(metadata, calculate(ChirPackageCodec.deserialize(ChirPackageCodec.serialize(pkg)), target))
    }

    @Test
    fun `64 bit metadata refuses compressed reference and 32 bit targets and invalid candidate bounds`() {
        requireNative()
        val pkg = fixture()
        for (target in listOf("e-p:32:32-p1:32:32", "e-p:64:64-p1:32:32", "e-p:64:64-p1:64:32")) {
            assertThrows(IllegalArgumentException::class.java) { calculate(pkg, target) }
        }
        val payloads = calculate(pkg, "e-p:64:64-p1:64:64").payloads
        val base = payloads.layouts.getValue(baseId)
        for (bad in listOf(
            base.copy(size = UInt.MAX_VALUE.toLong() + 1),
            base.copy(alignment = 256),
            base.copy(managedReferenceOffsets = listOf(1)),
            base.copy(fields = List(65536) { base.fields.first() }),
        )) {
            assertThrows(CodegenLoweringException::class.java) {
                CjNative64TypeInfoCandidates.calculate(payloads.copy(layouts = payloads.layouts + (baseId to bad)))
            }
        }
    }
}
