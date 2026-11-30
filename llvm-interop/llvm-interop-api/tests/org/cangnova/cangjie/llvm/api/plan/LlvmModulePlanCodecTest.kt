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

    @Test
    fun `pointer address spaces round trip and cannot be confused by bitcast or GEP`() {
        val raw = PlanType(PlanTypeId(1), PlanTypeKind.POINTER)
        val managed = PlanType(PlanTypeId(2), PlanTypeKind.POINTER, addressSpace = 1)
        val int = plan.types.single()
        val index = PlanInstruction(PlanValueId(1), int.id, PlanOpcode.INTEGER_CONSTANT, listOf(PlanOperand.SignedInteger(0)))
        val gep = PlanInstruction(
            PlanValueId(2), managed.id, PlanOpcode.GEP,
            listOf(PlanOperand.Type(int.id), PlanOperand.Value(PlanValueId(0)), PlanOperand.Value(index.result!!)),
        )
        val ret = PlanInstruction(null, null, PlanOpcode.RETURN, listOf(PlanOperand.Value(gep.result!!)))
        val fn = PlanFunction("field", managed.id, listOf(PlanParameter("object", managed.id, PlanValueId(0))),
            listOf(PlanBlock(PlanBlockId(0), "entry", listOf(index, gep, ret))))
        val valid = plan.copy(types = listOf(int, raw, managed), functions = listOf(fn))
        assertEquals(valid, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(valid)))
        fun withInstruction(instruction: PlanInstruction): LlvmModulePlan =
            valid.copy(functions = listOf(fn.copy(returnType = raw.id,
                blocks = listOf(fn.blocks.single().copy(instructions = listOf(index, instruction, ret))))))
        assertThrows(IllegalArgumentException::class.java) { withInstruction(gep.copy(resultType = raw.id)).validate() }
        assertThrows(IllegalArgumentException::class.java) {
            withInstruction(gep.copy(resultType = raw.id, opcode = PlanOpcode.BITCAST,
                operands = listOf(PlanOperand.Value(PlanValueId(0))))).validate()
        }
        val alloca = gep.copy(opcode = PlanOpcode.ALLOCA, operands =
            listOf(PlanOperand.Type(int.id), PlanOperand.Value(index.result!!), PlanOperand.SignedInteger(0)))
        assertThrows(IllegalArgumentException::class.java) {
            valid.copy(functions = listOf(fn.copy(blocks = listOf(fn.blocks.single().copy(instructions = listOf(index, alloca, ret)))))).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            valid.copy(types = listOf(int.copy(addressSpace = 1), raw, managed)).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            valid.copy(types = listOf(int, raw, managed.copy(addressSpace = -1))).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            valid.copy(types = listOf(int, raw, managed.copy(addressSpace = 0x1000000))).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            valid.copy(globals = listOf(PlanGlobal("bad_function", managed.id, false, null, initializerFunctionIndex = 0))).validate()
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
