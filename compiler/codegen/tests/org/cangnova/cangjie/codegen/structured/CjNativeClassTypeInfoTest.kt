package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.codegen.resolveLlvmExecutable

import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId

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
import org.cangnova.cangjie.chir.core.type.ChirTypeRef
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.cangnova.cangjie.codegen.context.CGContext
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
import org.cangnova.cangjie.llvm.api.plan.PlanConstantKind
import org.cangnova.cangjie.llvm.api.plan.PlanGlobalLinkage
import org.cangnova.cangjie.llvm.api.plan.PlanGlobalVisibility
import org.cangnova.cangjie.llvm.api.plan.PlanMetadata
import org.cangnova.cangjie.llvm.jni.StructuredLlvmNative
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

class CjNativeClassTypeInfoTest {
    private fun id(text: String) = ChirSemanticId(text)

    private fun encode(
        size: Long,
        vararg offsets: Long,
    ) = CjNative64GcTib.encode(size, offsets.toList())

    /** Mirror the pinned runtime's bit visitation independently of the encoder. */
    private fun visit(tib: CjNative64GcTib): List<Long> =
        buildList {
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
    private val baseRef = ChirResolvedTypeRef(ChirClassType(ChirTypeDeclarationId("sample", "Base")))
    private val derivedRef = ChirResolvedTypeRef(ChirClassType(ChirTypeDeclarationId("sample", "Derived")))

    private fun field(
        owner: String,
        name: String,
        type: ChirResolvedTypeRef,
        static: Boolean = false,
    ) = DefaultChirVariableDeclaration(
        id("field:$owner.$name"),
        name,
        type,
        false,
        staticOwnerId = if (static) id("type:$owner") else null,
    )

    private fun fixture(): ChirPackage {
        val base =
            DefaultChirClassDeclaration(baseId, "Base", ChirTypeDeclarationId("sample", "Base"),
                memberDeclarations =
                    listOf(
                        field("Base", "number", int),
                        field("Base", "reference", baseRef),
                        field("Base", "shared", int, static = true),
                    ),
            )
        val holder =
            DefaultChirStructDeclaration(id("type:Holder"), "Holder", ChirTypeDeclarationId("sample", "Holder"),
                fieldDeclarations =
                    listOf(
                        field("Holder", "pair", ChirResolvedTypeRef(ChirTupleType(listOf(int, derivedRef)))),
                    ),
            )
        val derived =
            DefaultChirClassDeclaration(derivedId, "Derived", ChirTypeDeclarationId("sample", "Derived"),
                superTypes = listOf(baseRef),
                directSuperclassId = baseId,
                memberDeclarations =
                    listOf(
                        field("Derived", "nested", ChirResolvedTypeRef(ChirStructType(ChirTypeDeclarationId("sample", "Holder")))),
                    ),
            )
        val wide =
            DefaultChirClassDeclaration(wideId, "Wide", ChirTypeDeclarationId("sample", "Wide"),
                memberDeclarations =
                    (0 until 63).map { field("Wide", "scalar$it", long) } + field("Wide", "reference", derivedRef),
            )
        return ChirPackage(
            id("pkg:sample"),
            "sample",
            listOf(
                ChirModule(
                    id("mod:types"),
                    "types",
                    listOf(derived, holder, wide, base, DefaultChirClassDeclaration(emptyId, "Empty", ChirTypeDeclarationId("sample", "Empty"))),
                ),
            ),
        )
    }

    private fun calculate(
        pkg: ChirPackage,
        dataLayout: String,
    ) = StructuredChirLowering(CGContext(pkg, CodegenOptions(targetDataLayout = dataLayout)))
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
    fun `materializes real TypeInfo support tables without emitting incomplete TypeInfo definitions`() {
        requireNative()
        val pkg = fixture()
        // This layout and triple were observed in cjc 1.2.1 Linux x64 output.
        val target = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-f80:128-n8:16:32:64-S128"
        val names =
            mapOf(
                baseId to "sample:Base",
                derivedId to "sample:Derived",
                emptyId to "sample:Empty",
                wideId to "sample:Wide",
            )
        val fieldSymbols: Map<ChirTypeRef, String> =
            mapOf(
                int to "Int32.ti",
                long to "Int64.ti",
                baseRef to "sample:Base.ti",
                derivedRef to "sample:Derived.ti",
                ChirResolvedTypeRef(ChirStructType(ChirTypeDeclarationId("sample", "Holder"))) to "sample:Holder.ti",
            )
        val options =
            CodegenOptions(
                targetDataLayout = target,
                targetTriple = "x86_64-unknown-linux-gnu",
            )
        val support =
            StructuredChirLowering(CGContext(pkg, options)).buildClassTypeInfoSupportPlan(
                names,
                fieldSymbols,
                rootObjectTypeInfoSymbol = "std.core:Object.ti",
            )
        val plan = support.plan
        assertEquals(plan, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(plan)))
        assertEquals(
            18,
            plan.types
                .single { it.id == support.typeInfoType }
                .elements.size,
        )
        val declared = plan.globals.filter { it.initializerConstantIndex == null }
        assertEquals(
            setOf(
                "Int32.ti",
                "Int64.ti",
                "sample:Base.ti",
                "sample:Derived.ti",
                "sample:Empty.ti",
                "sample:Wide.ti",
                "sample:Holder.ti",
                "std.core:Object.ti",
            ),
            declared.map { it.name }.toSet(),
        )
        assertTrue(declared.all { it.type == support.typeInfoType && it.linkage == PlanGlobalLinkage.EXTERNAL })
        val tables = plan.globals.filterNot { it in declared }
        assertTrue(
            tables
                .filter { it.attributes.any { attr -> attr.name in setOf("CJTypeName", "CJTIOffsets", "CJTIFields") } }
                .all { !it.mutable && it.linkage == PlanGlobalLinkage.PRIVATE && it.unnamedAddress },
        )
        assertTrue(
            tables
                .filter { it.attributes.any { attr -> attr.name == "CFileMTable" } }
                .all { it.mutable && it.linkage == PlanGlobalLinkage.PRIVATE && it.metadata.single().name == "inheritedType" },
        )
        val extensionArray = plan.globals.single { it.name == "NonExternalExtensionDefs" }
        assertTrue(extensionArray.mutable && extensionArray.linkage == PlanGlobalLinkage.PRIVATE)
        assertEquals("InnerTypeExtensions", extensionArray.attributes.single().name)
        val marked = declared.filter { it.relatedType != null }
        assertEquals(4, marked.size)
        assertTrue(marked.all { it.attributes.single().name == "CFileKlass" })
        assertTrue(plan.functions.isEmpty() && plan.initializerFunctions.isEmpty())

        fun tableChildren(address: Int): List<Int> {
            val pointer = plan.constants[address]
            assertEquals(PlanConstantKind.GLOBAL_ADDRESS, pointer.kind)
            val global = plan.globals[pointer.references.single()]
            return plan.constants[requireNotNull(global.initializerConstantIndex)].references
        }
        val derived = support.classes.getValue(derivedId)
        assertEquals(listOf(0L, 8L, 16L), tableChildren(derived.fieldOffsetsPointer).map { plan.constants[it].bits })
        assertEquals(
            listOf("Int32.ti", "sample:Base.ti", "sample:Holder.ti"),
            tableChildren(derived.fieldTypesPointer).map { plan.globals[plan.constants[it].references.single()].name },
        )
        val name = tableChildren(derived.namePointer).map { plan.constants[it].bits.toByte() }.toByteArray()
        assertArrayEquals("sample:Derived".encodeToByteArray() + byteArrayOf(0), name)
        val tag = plan.constants[derived.gcTibPointer]
        assertEquals(PlanConstantKind.TAGGED_NATIVE_POINTER, tag.kind)
        assertEquals(0x800000000000000auL.toLong(), tag.bits)
        val superPointer = plan.constants[derived.superTypePointer]
        assertEquals(PlanConstantKind.GLOBAL_ADDRESS, superPointer.kind)
        assertEquals("sample:Base.ti", plan.globals[superPointer.references.single()].name)
        assertEquals(0x8002.toUShort(), support.classes.getValue(baseId).inheritedClassCount)
        assertEquals(0x8003.toUShort(), derived.inheritedClassCount)
        assertEquals(2, derived.extensionDefStartIndex)
        assertEquals(3, derived.extensionDefCount)
        val derivedExtPointer = plan.constants[derived.extensionDefsPointer]
        assertEquals(PlanConstantKind.GLOBAL_ARRAY_ELEMENT_ADDRESS, derivedExtPointer.kind)
        assertEquals(support.extensionDefsGlobalIndex, derivedExtPointer.references.single())
        assertEquals(2L, derivedExtPointer.bits)
        val baseRecords = support.extensionDefs.filter { it.targetOwnerId == baseId }
        assertEquals(listOf("std.core:Object", "sample:Base"), baseRecords.map { it.inheritedTypeName })
        assertEquals(listOf(0x81, 0x07), baseRecords.map { it.flags.toInt() })
        val derivedRecords = support.extensionDefs.filter { it.targetOwnerId == derivedId }
        assertEquals(
            listOf("std.core:Object", "sample:Base", "sample:Derived"),
            derivedRecords.map { it.inheritedTypeName },
        )
        assertEquals(listOf(0x01, 0x87, 0x07), derivedRecords.map { it.flags.toInt() })
        for (record in derivedRecords) {
            val global = plan.globals[record.globalIndex]
            assertEquals("CFileMTable", global.attributes.single().name)
            val attachment = global.metadata.single()
            assertEquals("inheritedType", attachment.name)
            val tuple = plan.metadata[attachment.node.value] as PlanMetadata.Tuple
            assertEquals(
                listOf(record.inheritedTypeName + ".ti"),
                tuple.operands.map {
                    (plan.metadata[requireNotNull(it).value] as PlanMetadata.StringValue).value
                },
            )
            assertEquals(PlanConstantKind.AGGREGATE, plan.constants[requireNotNull(global.initializerConstantIndex)].kind)
        }
        val arrayType = plan.types.single { it.id == extensionArray.type }
        assertEquals(10, arrayType.arrayLength)
        val arrayInit = plan.constants[requireNotNull(extensionArray.initializerConstantIndex)]
        assertEquals(10, arrayInit.references.size)
        assertEquals(0L, plan.constants[arrayInit.references.last()].bits)
        val empty = support.classes.getValue(emptyId)
        for (index in listOf(empty.fieldOffsetsPointer, empty.fieldTypesPointer)) {
            assertEquals(PlanConstantKind.BITS, plan.constants[index].kind)
            assertEquals(0L, plan.constants[index].bits)
        }
        assertFalse(plan.globals.any { it.name.startsWith("sample:Empty.ti.") })
        val record = tableChildren(support.classes.getValue(wideId).gcTibPointer)
        assertEquals(8L, plan.constants[record[0]].bits)
        assertEquals(List(7) { 0L } + 128L, record.drop(1).map { plan.constants[it].bits })
        val layout = StructuredLlvmNative.queryTypeLayouts(target, plan.types)
        val ti = layout.getValue(support.typeInfoType)
        assertEquals(96L, ti.allocationSize)
        assertEquals(8L, ti.abiAlignment)
        val bitmapGlobal = plan.globals.single { it.name == "sample:Wide.ti.bitmap" }
        assertEquals(12L, layout.getValue(bitmapGlobal.type).allocationSize)
        assertEquals(listOf(0L) + (4L..11L).toList(), layout.getValue(bitmapGlobal.type).fieldOffsets)
        assertEquals(PlanGlobalLinkage.LINK_ONCE_ODR, bitmapGlobal.linkage)
        assertEquals(PlanGlobalVisibility.HIDDEN, bitmapGlobal.visibility)
        assertTrue(bitmapGlobal.mutable)
        assertEquals("CFileGCTib", bitmapGlobal.attributes.single().name)
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue(
            ir.contains("%TypeInfo = type { ptr, i8, i8, i16, i32, ptr, i32, i8, i8, i16, ptr, ptr, ptr, ptr, ptr, ptr, ptr, ptr }"),
            ir,
        )
        assertTrue(ir.contains("""@"sample:Derived.ti" = external global %TypeInfo"""), ir)
        assertTrue(ir.contains("""@"sample:Derived.ti.offsets" = private unnamed_addr constant [3 x i32] [i32 0, i32 8, i32 16]"""), ir)
        assertTrue(ir.contains("""@"sample:Derived.ti.fields" = private unnamed_addr constant [3 x ptr]"""), ir)
        assertTrue(ir.contains("""@"sample:Wide.ti.bitmap" = linkonce_odr hidden global { i32, i8, i8, i8, i8, i8, i8, i8, i8 }"""), ir)

        assertTrue(ir.contains("!RelatedType") && ir.contains("ObjLayout.sample:Derived"), ir)
        assertTrue(ir.contains("CJTypeName") && ir.contains("CJTIOffsets") && ir.contains("CJTIFields"), ir)
        assertTrue(ir.contains("CFileGCTib") && ir.contains("CFileKlass"), ir)
        assertTrue(ir.contains("@llvm.used") && ir.contains("define private void @cangjie.related_types"), ir)
        // Read the emitted bitcode rather than relying only on the builder's IR printout.
        val directory = Files.createTempDirectory("typeinfo-support-")
        try {
            val bc = directory.resolve("support.bc")
            Files.write(bc, artifacts[1])

            fun verify(vararg command: String) {
                val output = directory.resolve("tool.log")
                val process =
                    ProcessBuilder(command.toList())
                        .redirectErrorStream(true)
                        .redirectOutput(output.toFile())
                        .start()
                try {
                    assertTrue(process.waitFor(30, TimeUnit.SECONDS), "LLVM disassembly timed out")
                    val text = Files.readString(output)
                    assertEquals(0, process.exitValue(), text)
                    assertTrue(
                        text.contains("ObjLayout.sample:Derived") && text.contains("!RelatedType") &&
                            text.contains("CFileGCTib") && text.contains("@llvm.used"),
                        text,
                    )
                } finally {
                    if (process.isAlive) process.destroyForcibly()
                }
            }
            // JNI 物化库的 LLVM 14 工具链与执行回归使用的 LLVM 19 分开配置。
            System.getenv("CANGJIE_LLVM_JNI_TOOLCHAIN_HOME")?.takeIf { it.isNotBlank() }?.let {
                val major = requireNotNull(System.getenv("CANGJIE_LLVM_JNI_EXPECTED_MAJOR_VERSION")).toInt()
                val flags = if (major == 14) listOf("-opaque-pointers") else emptyList()
                val command = listOf(Path.of(it, "bin").resolveLlvmExecutable("llvm-dis").toString()) + flags + listOf(bc.toString(), "-o", "-")
                verify(*command.toTypedArray())
            }
            System.getenv("CANGJIE_SDK_ABI_PROBE_HOME")?.takeIf { it.isNotBlank() }?.let {
                val sdk = Path.of(it).toAbsolutePath()
                verify(
                    "bash",
                    "-c",
                    """source "$1/envsetup.sh" >/dev/null && shift && exec "$@"""",
                    "sdk-dis",
                    sdk.toString(),
                    sdk.resolve("third_party/llvm/bin/llvm-dis").toString(),
                    "-opaque-pointers",
                    bc.toString(),
                    "-o",
                    "-",
                )
            }
        } finally {
            directory.toFile().deleteRecursively()
        }

        val reverse =
            pkg.copy(
                modules =
                    listOf(
                        pkg.modules.single().copy(
                            declarations =
                                pkg.modules
                                    .single()
                                    .declarations
                                    .reversed(),
                        ),
                    ),
            )
        val again = StructuredChirLowering(CGContext(reverse, options)).buildClassTypeInfoSupportPlan(names, fieldSymbols)
        assertEquals(support, again)
        val lower = StructuredChirLowering(CGContext(pkg, options))
        assertThrows(CodegenLoweringException::class.java) { lower.buildClassTypeInfoSupportPlan(names, fieldSymbols - int) }
        assertThrows(IllegalArgumentException::class.java) { lower.buildClassTypeInfoSupportPlan(names - emptyId, fieldSymbols) }
        val withInterface =
            pkg.copy(
                modules =
                    listOf(
                        pkg.modules.single().copy(
                            declarations =
                                pkg.modules.single().declarations.map {
                                    if (it ==
                                        pkg.modules
                                            .single()
                                            .declarations
                                            .first { d -> d.semanticId == baseId }
                                    ) {
                                        (it as DefaultChirClassDeclaration).copy(implementedTypes = listOf(derivedRef))
                                    } else {
                                        it
                                    }
                                },
                        ),
                    ),
            )
        assertThrows(CodegenLoweringException::class.java) {
            StructuredChirLowering(CGContext(withInterface, options)).buildClassTypeInfoSupportPlan(names, fieldSymbols)
        }
        assertThrows(IllegalArgumentException::class.java) {
            StructuredChirLowering(CGContext(pkg, options.copy(targetTriple = "aarch64-unknown-linux-gnu")))
                .buildClassTypeInfoSupportPlan(names, fieldSymbols)
        }
    }

    @Test
    fun `extension flags preserve organization and root package boundaries`() {
        requireNative()
        val base = DefaultChirClassDeclaration(baseId, "Base", ChirTypeDeclarationId("sample", "Base"))
        val child = DefaultChirClassDeclaration(derivedId, "Derived", ChirTypeDeclarationId("sample", "Derived"), directSuperclassId = baseId)
        val pkg =
            ChirPackage(
                id("pkg:organization"),
                "organization",
                listOf(ChirModule(id("mod:organization"), "organization", listOf(child, base))),
            )
        val options =
            CodegenOptions(
                targetDataLayout = "e-p:64:64-p1:64:64-i64:64",
                targetTriple = "x86_64-unknown-linux-gnu",
            )
        val lowering = StructuredChirLowering(CGContext(pkg, options))

        fun parentFlag(childName: String): UByte {
            val plan =
                lowering.buildClassTypeInfoSupportPlan(mapOf(baseId to "com::package:Base", derivedId to childName), emptyMap())
            return plan.extensionDefs
                .single {
                    it.targetOwnerId == derivedId &&
                        it.inheritedTypeName == "com::package:Base"
                }.flags
        }
        assertEquals(0x87.toUByte(), parentFlag("com::package.child:Derived"))
        assertEquals(0x81.toUByte(), parentFlag("com::different:Derived"))
        assertEquals(0x81.toUByte(), parentFlag("another::package:Derived"))
    }

    @Test
    fun `empty packages do not emit a phantom extension table or root declaration`() {
        requireNative()
        val pkg = ChirPackage(id("pkg:empty"), "empty", emptyList())
        val options =
            CodegenOptions(
                targetDataLayout = "e-p:64:64-p1:64:64-i64:64",
                targetTriple = "x86_64-unknown-linux-gnu",
            )
        val support =
            StructuredChirLowering(CGContext(pkg, options))
                .buildClassTypeInfoSupportPlan(emptyMap(), emptyMap())
        assertEquals(null, support.extensionDefsGlobalIndex)
        assertTrue(support.extensionDefs.isEmpty() && support.classes.isEmpty())
        assertTrue(support.plan.globals.isEmpty() && support.plan.constants.isEmpty())
        assertEquals(support.plan, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(support.plan)))
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(support.plan))
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertFalse(ir.contains("NonExternalExtensionDefs") || ir.contains("std.core:Object"))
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
