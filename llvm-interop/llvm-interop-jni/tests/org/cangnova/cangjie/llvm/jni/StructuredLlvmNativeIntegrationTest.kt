package org.cangnova.cangjie.llvm.jni

import org.cangnova.cangjie.llvm.api.LlvmException
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlan
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
import org.cangnova.cangjie.llvm.api.plan.PlanBlock
import org.cangnova.cangjie.llvm.api.plan.PlanBlockId
import org.cangnova.cangjie.llvm.api.plan.PlanConstant
import org.cangnova.cangjie.llvm.api.plan.PlanConstantKind
import org.cangnova.cangjie.llvm.api.plan.PlanFunction
import org.cangnova.cangjie.llvm.api.plan.PlanGlobal
import org.cangnova.cangjie.llvm.api.plan.PlanGlobalAttribute
import org.cangnova.cangjie.llvm.api.plan.PlanGlobalLinkage
import org.cangnova.cangjie.llvm.api.plan.PlanGlobalVisibility
import org.cangnova.cangjie.llvm.api.plan.PlanInstruction
import org.cangnova.cangjie.llvm.api.plan.PlanMetadata
import org.cangnova.cangjie.llvm.api.plan.PlanMetadataAttachment
import org.cangnova.cangjie.llvm.api.plan.PlanMetadataId
import org.cangnova.cangjie.llvm.api.plan.PlanOpcode
import org.cangnova.cangjie.llvm.api.plan.PlanOperand
import org.cangnova.cangjie.llvm.api.plan.PlanParameter
import org.cangnova.cangjie.llvm.api.plan.PlanType
import org.cangnova.cangjie.llvm.api.plan.PlanTypeId
import org.cangnova.cangjie.llvm.api.plan.PlanTypeKind
import org.cangnova.cangjie.llvm.api.plan.PlanValueId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test

class StructuredLlvmNativeIntegrationTest {
    @Test
    fun `builds a module from a structured plan without parsing LLVM assembly`() {
        assumeTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)

        val plan = createPlan()
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))
        assertEquals(2, artifacts.size)
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("define i32 @sum(i32 %lhs, i32 %rhs)"), ir)
        assertTrue(ir.contains("add i32 %lhs, %rhs"), ir)
        assertTrue(ir.contains("ret i32 %v2"), ir)
        assertTrue(artifacts[1].isNotEmpty())
    }

    @Test
    fun `reports malformed module plans as LLVM exceptions`() {
        assumeTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)
        assertThrows(LlvmException::class.java) {
            StructuredLlvmNative.buildModuleFromPlan(byteArrayOf(0))
        }
    }

    @Test
    fun `materializes address space preserving pointers and GEP`() {
        assumeTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)
        val int = PlanType(PlanTypeId(0), PlanTypeKind.INTEGER, 32)
        val native = PlanType(PlanTypeId(1), PlanTypeKind.POINTER)
        val managed = PlanType(PlanTypeId(2), PlanTypeKind.POINTER, addressSpace = 1)
        val result = PlanValueId(2)
        val index = PlanValueId(1)
        val fn =
            PlanFunction(
                "field",
                managed.id,
                listOf(PlanParameter("object", managed.id, PlanValueId(0))),
                listOf(
                    PlanBlock(
                        PlanBlockId(0),
                        "entry",
                        listOf(
                            PlanInstruction(index, int.id, PlanOpcode.INTEGER_CONSTANT, listOf(PlanOperand.SignedInteger(2))),
                            PlanInstruction(
                                result,
                                managed.id,
                                PlanOpcode.GEP,
                                listOf(PlanOperand.Type(int.id), PlanOperand.Value(PlanValueId(0)), PlanOperand.Value(index)),
                            ),
                            PlanInstruction(null, null, PlanOpcode.RETURN, listOf(PlanOperand.Value(result))),
                        ),
                    ),
                ),
            )
        val plan =
            LlvmModulePlan(
                moduleName = "address_spaces",
                targetTriple = "",
                dataLayout = "e-p:64:64-p1:64:64",
                types = listOf(int, native, managed),
                functions = listOf(fn),
            )
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("define ptr addrspace(1) @field(ptr addrspace(1)"), ir)
        assertTrue(ir.contains("getelementptr i32, ptr addrspace(1)"), ir)
        assertTrue(ir.contains("ret ptr addrspace(1)"), ir)
    }

    @Test
    fun `queries target allocation size alignment and struct offsets without constructing a module`() {
        assumeTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)
        val byte = PlanType(PlanTypeId(0), PlanTypeKind.INTEGER, 8)
        val int = PlanType(PlanTypeId(1), PlanTypeKind.INTEGER, 32)
        val raw = PlanType(PlanTypeId(2), PlanTypeKind.POINTER)
        val managed = PlanType(PlanTypeId(3), PlanTypeKind.POINTER, addressSpace = 1)
        val structure =
            PlanType(
                PlanTypeId(4),
                PlanTypeKind.STRUCT,
                elements = listOf(byte.id, managed.id, int.id, raw.id),
            )
        val array = PlanType(PlanTypeId(5), PlanTypeKind.ARRAY, elements = listOf(structure.id), arrayLength = 3)
        val void = PlanType(PlanTypeId(6), PlanTypeKind.VOID)
        val types = listOf(byte, int, raw, managed, structure, array, void)
        val wide = StructuredLlvmNative.queryTypeLayouts("e-p:64:64-p1:64:64-i64:64", types)
        assertEquals(32L, wide.getValue(structure.id).allocationSize)
        assertEquals(8L, wide.getValue(structure.id).abiAlignment)
        assertEquals(listOf(0L, 8L, 16L, 24L), wide.getValue(structure.id).fieldOffsets)
        assertEquals(96L, wide.getValue(array.id).allocationSize)
        assertTrue(void.id !in wide)
        val narrow = StructuredLlvmNative.queryTypeLayouts("e-p:32:32-p1:32:32-i64:64", types)
        assertEquals(16L, narrow.getValue(structure.id).allocationSize)
        assertEquals(4L, narrow.getValue(structure.id).abiAlignment)
        assertEquals(listOf(0L, 4L, 8L, 12L), narrow.getValue(structure.id).fieldOffsets)
        assertEquals(48L, narrow.getValue(array.id).allocationSize)
        val mixed = StructuredLlvmNative.queryTypeLayouts("e-p:64:64-p1:32:32-i64:64", types)
        assertEquals(8L, mixed.getValue(raw.id).allocationSize)
        assertEquals(4L, mixed.getValue(managed.id).allocationSize)
        assertEquals(listOf(0L, 4L, 8L, 16L), mixed.getValue(structure.id).fieldOffsets)
        assertEquals(24L, mixed.getValue(structure.id).allocationSize)
    }

    @Test
    fun `layout queries reject invalid target layouts and oversized aggregates`() {
        assumeTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)
        val integer = PlanType(PlanTypeId(0), PlanTypeKind.INTEGER, 32)
        val huge = PlanType(PlanTypeId(1), PlanTypeKind.ARRAY, elements = listOf(integer.id), arrayLength = Int.MAX_VALUE)
        assertThrows(IllegalArgumentException::class.java) {
            StructuredLlvmNative.queryTypeLayouts("", listOf(integer))
        }
        assertThrows(LlvmException::class.java) {
            StructuredLlvmNative.queryTypeLayouts("invalid-layout", listOf(integer))
        }
        assertThrows(LlvmException::class.java) {
            StructuredLlvmNative.queryTypeLayouts("e-p:64:64", listOf(integer, huge))
        }
    }

    @Test
    fun `builds native bitmap tags and retains related layout types through bitcode`() {
        assumeTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)
        val integer = PlanType(PlanTypeId(0), PlanTypeKind.INTEGER, 32)
        val ptr = PlanType(PlanTypeId(1), PlanTypeKind.POINTER)
        val managed = PlanType(PlanTypeId(2), PlanTypeKind.POINTER, addressSpace = 1)
        val payload =
            PlanType(
                PlanTypeId(3),
                PlanTypeKind.STRUCT,
                name = "ObjLayout.sample:Node",
                elements = listOf(integer.id, managed.id),
            )
        val plan =
            LlvmModulePlan(
                moduleName = "metadata",
                targetTriple = "x86_64-unknown-linux-gnu",
                dataLayout = "e-p:64:64-p1:64:64",
                types = listOf(integer, ptr, managed, payload),
                functions = emptyList(),
                globals =
                    listOf(
                        PlanGlobal(
                            "tag",
                            ptr.id,
                            false,
                            null,
                            linkage = PlanGlobalLinkage.LINK_ONCE_ODR,
                            visibility = PlanGlobalVisibility.HIDDEN,
                            initializerConstantIndex = 0,
                            attributes = listOf(PlanGlobalAttribute("CFileGCTib"), PlanGlobalAttribute("example", "value")),
                            unnamedAddress = true,
                        ),
                        PlanGlobal(
                            "related",
                            ptr.id,
                            true,
                            null,
                            attributes = listOf(PlanGlobalAttribute("CFileKlass")),
                            relatedType = payload.id,
                        ),
                    ),
                constants = listOf(PlanConstant(ptr.id, PlanConstantKind.TAGGED_NATIVE_POINTER, Long.MIN_VALUE + 2)),
            )
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("linkonce_odr hidden unnamed_addr constant ptr inttoptr (i64 -9223372036854775806 to ptr)"), ir)
        assertTrue(ir.contains("CFileGCTib") && ir.contains("CFileKlass") && ir.contains("example"), ir)
        assertTrue(ir.contains("!RelatedType") && ir.contains("ObjLayout.sample:Node"), ir)
        assertTrue(ir.contains("= type { i32, ptr addrspace(1) }"), ir)
        assertTrue(ir.contains("define private void @cangjie.related_types") && ir.contains("@llvm.used"), ir)
        assertTrue(artifacts[1].isNotEmpty())
        assertThrows(LlvmException::class.java) {
            StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan.copy(dataLayout = "e-p:32:32")))
        }
        assertThrows(LlvmException::class.java) {
            StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan.copy(dataLayout = "invalid-layout")))
        }
    }

    @Test
    fun `global array slices and inherited type metadata survive native materialization`() {
        assumeTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)
        val ptr = PlanType(PlanTypeId(0), PlanTypeKind.POINTER)
        val array = PlanType(PlanTypeId(1), PlanTypeKind.ARRAY, elements = listOf(ptr.id), arrayLength = 3)
        val plan =
            LlvmModulePlan(
                moduleName = "extension-slices",
                targetTriple = "x86_64-unknown-linux-gnu",
                dataLayout = "e-p:64:64",
                types = listOf(ptr, array),
                functions = emptyList(),
                globals =
                    listOf(
                        PlanGlobal(
                            "slice",
                            ptr.id,
                            false,
                            null,
                            initializerConstantIndex = 0,
                            metadata = listOf(PlanMetadataAttachment("inheritedType", PlanMetadataId(1))),
                        ),
                        PlanGlobal(
                            "NonExternalExtensionDefs",
                            array.id,
                            true,
                            null,
                            linkage = PlanGlobalLinkage.PRIVATE,
                            initializerConstantIndex = 2,
                            attributes = listOf(PlanGlobalAttribute("InnerTypeExtensions")),
                        ),
                    ),
                constants =
                    listOf(
                        PlanConstant(ptr.id, PlanConstantKind.GLOBAL_ARRAY_ELEMENT_ADDRESS, 2, listOf(1)),
                        PlanConstant(ptr.id, PlanConstantKind.BITS),
                        PlanConstant(array.id, PlanConstantKind.AGGREGATE, references = listOf(1, 1, 1)),
                    ),
                metadata =
                    listOf(
                        PlanMetadata.StringValue("sample:Parent.ti"),
                        PlanMetadata.Tuple(listOf(PlanMetadataId(0))),
                    ),
            )
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("getelementptr inbounds ([3 x ptr], ptr @NonExternalExtensionDefs, i32 0, i32 2)"), ir)
        assertTrue(ir.contains("!inheritedType") && ir.contains("!{!\"sample:Parent.ti\"}"), ir)
        assertTrue(ir.contains("@llvm.used") && ir.contains("InnerTypeExtensions"), ir)
        assertTrue(artifacts[1].isNotEmpty())
    }

    @Test
    fun `loaded native library reports its actual LLVM build version`() {
        assumeTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)
        val version = LlvmNative.llvmVersion()
        assertTrue(Regex("\\d+\\.\\d+\\.\\d+.*").matches(version), version)
        val expected = System.getenv("CANGJIE_LLVM_JNI_EXPECTED_MAJOR_VERSION")
        if (expected != null) assertEquals(expected.toInt(), version.substringBefore('.').toInt())
    }

    private fun createPlan(): LlvmModulePlan {
        val integerType = PlanType(PlanTypeId(0), PlanTypeKind.INTEGER, 32)
        val parameters =
            listOf(
                PlanParameter("lhs", PlanTypeId(0), PlanValueId(0)),
                PlanParameter("rhs", PlanTypeId(0), PlanValueId(1)),
            )
        val addition =
            PlanInstruction(
                PlanValueId(2),
                PlanTypeId(0),
                PlanOpcode.ADD,
                listOf(
                    PlanOperand.Value(PlanValueId(0)),
                    PlanOperand.Value(PlanValueId(1)),
                ),
            )
        val returnInstruction =
            PlanInstruction(
                null,
                null,
                PlanOpcode.RETURN,
                listOf(PlanOperand.Value(PlanValueId(2))),
            )
        val block =
            PlanBlock(
                PlanBlockId(0),
                "entry",
                listOf(addition, returnInstruction),
            )
        val function =
            PlanFunction(
                "sum",
                PlanTypeId(0),
                parameters,
                listOf(block),
            )
        return LlvmModulePlan(
            moduleName = "structured_builder_module",
            targetTriple = "",
            dataLayout = "",
            types = listOf(integerType),
            functions = listOf(function),
        )
    }
}
