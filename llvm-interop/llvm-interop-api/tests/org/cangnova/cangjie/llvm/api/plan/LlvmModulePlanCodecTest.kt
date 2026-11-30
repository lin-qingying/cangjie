package org.cangnova.cangjie.llvm.api.plan

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class LlvmModulePlanCodecTest {
    private val plan = LlvmModulePlan(
        moduleName = "arithmetic",
        targetTriple = "x86_64-unknown-linux-gnu",
        dataLayout = "",
        types = listOf(
            PlanType(
                PlanTypeId(0),
                PlanTypeKind.INTEGER,
                32,
            ),
        ),
        functions = listOf(
            PlanFunction(
                name = "answer",
                returnType = PlanTypeId(0),
                parameters = emptyList(),
                blocks = listOf(
                    PlanBlock(
                        PlanBlockId(0),
                        "entry",
                        listOf(
                            PlanInstruction(
                                PlanValueId(0),
                                PlanTypeId(0),
                                PlanOpcode.INTEGER_CONSTANT,
                                listOf(PlanOperand.SignedInteger(20)),
                            ),
                            PlanInstruction(
                                PlanValueId(1),
                                PlanTypeId(0),
                                PlanOpcode.INTEGER_CONSTANT,
                                listOf(PlanOperand.SignedInteger(22)),
                            ),
                            PlanInstruction(
                                PlanValueId(2),
                                PlanTypeId(0),
                                PlanOpcode.ADD,
                                listOf(
                                    PlanOperand.Value(PlanValueId(0)),
                                    PlanOperand.Value(PlanValueId(1)),
                                ),
                            ),
                            PlanInstruction(
                                null,
                                null,
                                PlanOpcode.RETURN,
                                listOf(PlanOperand.Value(PlanValueId(2))),
                            ),
                        ),
                    ),
                ),
            ),
        ),
    )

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
        encoded[7] = 2
        assertThrows(IllegalArgumentException::class.java) {
            LlvmModulePlanCodec.decode(encoded)
        }
    }

    @Test
    fun `validator rejects undefined SSA values`() {
        val invalid = plan.copy(
            functions = plan.functions.map { function ->
                function.copy(
                    blocks = function.blocks.map { block ->
                        block.copy(
                            instructions = block.instructions.mapIndexed { index, instruction ->
                                if (index == 2) {
                                    instruction.copy(
                                        operands = listOf(
                                            PlanOperand.Value(PlanValueId(99)),
                                            PlanOperand.Value(PlanValueId(1)),
                                        ),
                                    )
                                } else {
                                    instruction
                                }
                            },
                        )
                    },
                )
            },
        )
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
}
{­²Ö­ºÍ