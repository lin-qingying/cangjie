package org.cangnova.cangjie.llvm.api.plan

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class LlvmModulePlanCodecTest {
    private val plan = createPlan()

    @Test
    fun `encoding is deterministic and round trips`() {
        val first = LlvmModulePlanCodec.encode(plan)
        val second = LlvmModulePlanCodec.encode(plan)
        assertArrayEquals(first, second)
        assertEquals(plan, LlvmModulePlanCodec.decode(first))
    }

    @Test
    fun `decoder rejects unknown protocol version`() {
        val encoded = LlvmModulePlanCodec.encode(plan).copyOf()
        encoded[7] = 127
        assertThrows(IllegalArgumentException::class.java) {
            LlvmModulePlanCodec.decode(encoded)
        }
    }

    @Test
    fun `validator rejects undefined SSA values`() {
        val instructions =
            plan.functions
                .single()
                .blocks
                .single()
                .instructions
        val invalidInstructions =
            instructions.mapIndexed { index, instruction ->
                if (index == 2) {
                    instruction.copy(
                        operands =
                            listOf(
                                PlanOperand.Value(PlanValueId(99)),
                                PlanOperand.Value(PlanValueId(1)),
                            ),
                    )
                } else {
                    instruction
                }
            }
        val invalidBlock =
            plan.functions
                .single()
                .blocks
                .single()
                .copy(instructions = invalidInstructions)
        val invalidFunction = plan.functions.single().copy(blocks = listOf(invalidBlock))
        val invalid = plan.copy(functions = listOf(invalidFunction))

        assertThrows(IllegalArgumentException::class.java) {
            LlvmModulePlanCodec.encode(invalid)
        }
    }

    @Test
    fun `decoder rejects trailing bytes`() {
        val encoded = LlvmModulePlanCodec.encode(plan) + byteArrayOf(1)
        assertThrows(IllegalArgumentException::class.java) {
            LlvmModulePlanCodec.decode(encoded)
        }
    }

    private fun createPlan(): LlvmModulePlan {
        val integerType = PlanType(PlanTypeId(0), PlanTypeKind.INTEGER, 32)

        fun integerConstant(
            id: Int,
            value: Long,
        ): PlanInstruction =
            PlanInstruction(
                PlanValueId(id),
                PlanTypeId(0),
                PlanOpcode.INTEGER_CONSTANT,
                listOf(PlanOperand.SignedInteger(value)),
            )

        val firstConstant = integerConstant(0, 20)
        val secondConstant = integerConstant(1, 22)
        val additionOperands =
            listOf(
                PlanOperand.Value(PlanValueId(0)),
                PlanOperand.Value(PlanValueId(1)),
            )
        val addition = PlanInstruction(PlanValueId(2), PlanTypeId(0), PlanOpcode.ADD, additionOperands)
        val returnInstruction = PlanInstruction(null, null, PlanOpcode.RETURN, listOf(PlanOperand.Value(PlanValueId(2))))
        val block = PlanBlock(PlanBlockId(0), "entry", listOf(firstConstant, secondConstant, addition, returnInstruction))
        val function = PlanFunction("answer", PlanTypeId(0), emptyList(), listOf(block))
        return LlvmModulePlan(
            moduleName = "arithmetic",
            targetTriple = "x86_64-unknown-linux-gnu",
            dataLayout = "",
            types = listOf(integerType),
            functions = listOf(function),
        )
    }
}
