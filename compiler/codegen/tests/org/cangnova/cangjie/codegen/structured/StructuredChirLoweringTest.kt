package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.cangnova.cangjie.codegen.context.CGContext
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
import org.cangnova.cangjie.llvm.api.plan.PlanOpcode
import org.cangnova.cangjie.llvm.api.plan.PlanOperand
import org.cangnova.cangjie.llvm.api.plan.PlanValueId
import org.cangnova.cangjie.llvm.jni.StructuredLlvmNative
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test

class StructuredChirLoweringTest {
    @Test
    fun `lowers parameter and integer constant by semantic identity`() {
        val plan = lower(createPackage("+"))
        val function = plan.functions.single()
        val instructions = function.blocks.single().instructions
        assertEquals(listOf(PlanOpcode.INTEGER_CONSTANT, PlanOpcode.ADD, PlanOpcode.RETURN), instructions.map { it.opcode })
        assertEquals(PlanOperand.Value(PlanValueId(0)), instructions[1].operands.first())
        assertEquals(PlanOperand.Value(instructions[1].result!!), instructions.last().operands.single())
        assertEquals(plan, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(plan)))
    }

    @Test
    fun `rejects unsupported operator instead of falling back to text`() {
        val failure = assertThrows(CodegenLoweringException::class.java) { lower(createPackage("div")) }
        assertEquals(ChirSemanticId("expr:add"), failure.semanticId)
    }

    @Test
    fun `materializes CHIR arithmetic through real native LLVM builder`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val plan = lower(createPackage("+"))
        val result = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))
        val ir = result[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("define i32 @increment(i32 %x)"), ir)
        assertTrue(ir.contains("add i32 %x, 1"), ir)
        assertEquals(listOf(0x42, 0x43, 0xc0, 0xde), result[1].take(4).map { it.toInt() and 0xff })
    }

    private fun lower(pkg: ChirPackage) =
        StructuredChirLowering(
            CGContext(pkg, CodegenOptions(emitRuntimeDeclarations = false)),
        ).lower(pkg.modules.single())

    private fun createPackage(operator: String): ChirPackage {
        val type = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val fnId = ChirSemanticId("fn:increment")
        val parameterId = ChirSemanticId("param:x")
        val exprId = ChirSemanticId("expr:add")
        val blockId = ChirSemanticId("block:entry")
        val parameter = DefaultChirVariableDeclaration(parameterId, "x", type, false)
        val expression =
            ChirBinaryExpression(
                semanticId = exprId,
                operator = operator,
                left = ChirParameterValue(parameterId, type, "different-display-name", fnId),
                right = ChirConstantValue(ChirSemanticId("const:one"), type, "1"),
                resultType = type,
            )
        val block =
            ChirBlock(
                semanticId = blockId,
                name = "entry",
                expressions = listOf(expression),
                terminator =
                    ChirReturnTerminator(
                        ChirSemanticId("term:return"),
                        ChirLocalValue(exprId, type, "another-display-name"),
                    ),
            )
        val function = DefaultChirFunctionDeclaration(fnId, "increment", type, listOf(parameter), listOf(block), blockId)
        val module = ChirModule(ChirSemanticId("mod:test"), "test", listOf(function))
        return ChirPackage(ChirSemanticId("pkg:test"), "test", listOf(module))
    }
}
