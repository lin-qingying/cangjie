package org.cangnova.cangjie.llvm.jni

import org.cangnova.cangjie.llvm.api.LlvmException
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlan
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
import org.cangnova.cangjie.llvm.api.plan.PlanBlock
import org.cangnova.cangjie.llvm.api.plan.PlanBlockId
import org.cangnova.cangjie.llvm.api.plan.PlanFunction
import org.cangnova.cangjie.llvm.api.plan.PlanInstruction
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
        val fn = PlanFunction("field", managed.id, listOf(PlanParameter("object", managed.id, PlanValueId(0))),
            listOf(PlanBlock(PlanBlockId(0), "entry", listOf(
                PlanInstruction(index, int.id, PlanOpcode.INTEGER_CONSTANT, listOf(PlanOperand.SignedInteger(2))),
                PlanInstruction(result, managed.id, PlanOpcode.GEP,
                    listOf(PlanOperand.Type(int.id), PlanOperand.Value(PlanValueId(0)), PlanOperand.Value(index))),
                PlanInstruction(null, null, PlanOpcode.RETURN, listOf(PlanOperand.Value(result))),
            ))))
        val plan = LlvmModulePlan(moduleName = "address_spaces", targetTriple = "", dataLayout = "e-p:64:64-p1:64:64",
            types = listOf(int, native, managed), functions = listOf(fn))
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("define ptr addrspace(1) @field(ptr addrspace(1)"), ir)
        assertTrue(ir.contains("getelementptr i32, ptr addrspace(1)"), ir)
        assertTrue(ir.contains("ret ptr addrspace(1)"), ir)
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
