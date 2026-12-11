package org.cangnova.cangjie.codegen.pipeline

import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirConditionalBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirOtherExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.codegen.api.ChirCodegenInput
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.cangnova.cangjie.codegen.context.CGContext
import org.cangnova.cangjie.codegen.structured.StructuredChirLowering
import org.cangnova.cangjie.llvm.api.plan.PlanOpcode
import org.cangnova.cangjie.llvm.api.plan.PlanOperand
import org.cangnova.cangjie.llvm.api.plan.PlanTypeKind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * LLVM phi lowering 的集成测试。
 */
class PhiIntegrationTest {
    /**
     * 验证 phi 节点会携带正确前驱 block 映射。
     */
    @Test
    fun `emits phi node with predecessor mapping`() {
        val intType = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val i1Type = ChirResolvedTypeRef(ChirPrimitiveType.BOOL)
        val mergeBlockId = ChirSemanticId("block:merge")
        val thenBlockId = ChirSemanticId("block:then")
        val elseBlockId = ChirSemanticId("block:else")

        val function = DefaultChirFunctionDeclaration(
            semanticId = ChirSemanticId("fn:phi"),
            name = "phi",
            returnType = intType,
            parameters = emptyList(),
            blocks = listOf(
                ChirBlock(
                    semanticId = ChirSemanticId("block:entry"),
                    name = "entry",
                    expressions = emptyList(),
                    terminator = ChirConditionalBranchTerminator(
                        semanticId = ChirSemanticId("term:entry:br"),
                        condition = ChirConstantValue(
                            semanticId = ChirSemanticId("const:cond"),
                            type = i1Type,
                            constant = ChirConstant.Bool(true),
                        ),
                        trueTargetBlockId = thenBlockId,
                        falseTargetBlockId = elseBlockId,
                    ),
                ),
                ChirBlock(
                    semanticId = thenBlockId,
                    name = "then",
                    expressions = emptyList(),
                    terminator = ChirBranchTerminator(
                        semanticId = ChirSemanticId("term:then:br"),
                        targetBlockId = mergeBlockId,
                    ),
                ),
                ChirBlock(
                    semanticId = elseBlockId,
                    name = "else",
                    expressions = emptyList(),
                    terminator = ChirBranchTerminator(
                        semanticId = ChirSemanticId("term:else:br"),
                        targetBlockId = mergeBlockId,
                    ),
                ),
                ChirBlock(
                    semanticId = mergeBlockId,
                    name = "merge",
                    expressions = listOf(
                        ChirOtherExpression(
                            semanticId = ChirSemanticId("expr:phi"),
                            operation = "phi",
                            operands = listOf(
                                ChirConstantValue(
                                    semanticId = ChirSemanticId("const:then"),
                                    type = intType,
                                    constant = ChirConstant.Integer(java.math.BigInteger.valueOf(1L)),
                                    attributes = setOf(ChirStringAttribute("pred", thenBlockId.value)),
                                ),
                                ChirConstantValue(
                                    semanticId = ChirSemanticId("const:else"),
                                    type = intType,
                                    constant = ChirConstant.Integer(java.math.BigInteger.valueOf(2L)),
                                    attributes = setOf(ChirStringAttribute("pred", elseBlockId.value)),
                                ),
                            ),
                            resultType = intType,
                        ),
                    ),
                    terminator = ChirReturnTerminator(
                        semanticId = ChirSemanticId("term:merge:return"),
                        returnValue = ChirLocalValue(
                            semanticId = ChirSemanticId("expr:phi"),
                            type = intType,
                            name = "expr_phi",
                        ),
                    ),
                ),
            ),
            entryBlockId = ChirSemanticId("block:entry"),
        )

        val pkg = ChirPackage(
            semanticId = ChirSemanticId("pkg:phi"),
            name = "phi",
            modules = listOf(
                ChirModule(
                    semanticId = ChirSemanticId("mod:phi"),
                    name = "phi",
                    declarations = listOf(function),
                ),
            ),
        )
        val options = CodegenOptions(
            enabled = true,
            validateChirBeforeLowering = true,
            emitBitcode = false,
        )
        val plan = StructuredChirLowering(CGContext(pkg, options)).lower(pkg.modules.single())
        val lowered = plan.functions.single { it.name == "phi" }
        val merge = lowered.blocks.single { it.name == "merge" }
        val phi = merge.instructions.single { it.opcode == PlanOpcode.PHI }
        val thenBlock = lowered.blocks.single { it.name == "then" }
        val elseBlock = lowered.blocks.single { it.name == "else" }
        val int32Type = plan.types.single { it.kind == PlanTypeKind.INTEGER && it.bitWidth == 32 }.id
        val one = plan.constants.indexOfFirst { it.type == int32Type && it.bits == 1L }
        val two = plan.constants.indexOfFirst { it.type == int32Type && it.bits == 2L }
        assertTrue(one >= 0 && two >= 0, plan.constants.toString())
        assertEquals(
            listOf(
                PlanOperand.Constant(one), PlanOperand.Block(thenBlock.id),
                PlanOperand.Constant(two), PlanOperand.Block(elseBlock.id),
            ),
            phi.operands,
        )
        val returned = merge.instructions.single { it.opcode == PlanOpcode.RETURN }
        assertEquals(PlanOperand.Value(checkNotNull(phi.result)), returned.operands.single())
    }
}
