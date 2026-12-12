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
    fun `function ABI and call site flags survive encoding and reject invalid indices or alignment`() {
        val ptr = PlanType(PlanTypeId(1), PlanTypeKind.POINTER)
        val parameter = PlanParameter("p", ptr.id, PlanValueId(0), noUndef = true, alignment = 8)
        val target = PlanFunction("target", PlanTypeId(0), listOf(parameter), emptyList(),
            callingConvention = PlanCallingConvention.FAST, noUnwind = true)
        val call = PlanInstruction(PlanValueId(1), PlanTypeId(0), PlanOpcode.CALL,
            listOf(PlanOperand.Function(0), PlanOperand.Value(parameter.value)), tailCall = true, noUndefArguments = listOf(0))
        val ret = PlanInstruction(null, null, PlanOpcode.RETURN, listOf(PlanOperand.Value(PlanValueId(1))))
        fun module(declaration: PlanFunction, instruction: PlanInstruction): LlvmModulePlan {
            val caller = target.copy(name = "caller", internalLinkage = true, dsoLocal = true,
                blocks = listOf(PlanBlock(PlanBlockId(0), "entry", listOf(instruction, ret))))
            return plan.copy(types = plan.types + ptr, functions = listOf(declaration, caller))
        }
        val valid = module(target, call)
        assertEquals(valid, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(valid)))
        for (indices in listOf(listOf(-1), listOf(1), listOf(0, 0))) {
            assertThrows(IllegalArgumentException::class.java) { module(target, call.copy(noUndefArguments = indices)).validate() }
        }
        for (invalid in listOf(parameter.copy(type = PlanTypeId(0)), parameter.copy(alignment = 3))) {
            assertThrows(IllegalArgumentException::class.java) { module(target.copy(parameters = listOf(invalid)), call).validate() }
        }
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
        val gep =
            PlanInstruction(
                PlanValueId(2),
                managed.id,
                PlanOpcode.GEP,
                listOf(PlanOperand.Type(int.id), PlanOperand.Value(PlanValueId(0)), PlanOperand.Value(index.result!!)),
            )
        val ret = PlanInstruction(null, null, PlanOpcode.RETURN, listOf(PlanOperand.Value(gep.result!!)))
        val fn =
            PlanFunction(
                "field",
                managed.id,
                listOf(PlanParameter("object", managed.id, PlanValueId(0))),
                listOf(PlanBlock(PlanBlockId(0), "entry", listOf(index, gep, ret))),
            )
        val valid = plan.copy(types = listOf(int, raw, managed), functions = listOf(fn))
        assertEquals(valid, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(valid)))

        fun withInstruction(instruction: PlanInstruction): LlvmModulePlan =
            valid.copy(
                functions =
                    listOf(
                        fn.copy(
                            returnType = raw.id,
                            blocks = listOf(fn.blocks.single().copy(instructions = listOf(index, instruction, ret))),
                        ),
                    ),
            )
        assertThrows(IllegalArgumentException::class.java) { withInstruction(gep.copy(resultType = raw.id)).validate() }
        assertThrows(IllegalArgumentException::class.java) {
            withInstruction(
                gep.copy(
                    resultType = raw.id,
                    opcode = PlanOpcode.BITCAST,
                    operands = listOf(PlanOperand.Value(PlanValueId(0))),
                ),
            ).validate()
        }
        val alloca =
            gep.copy(
                opcode = PlanOpcode.ALLOCA,
                operands =
                    listOf(PlanOperand.Type(int.id), PlanOperand.Value(index.result!!), PlanOperand.SignedInteger(0)),
            )
        assertThrows(IllegalArgumentException::class.java) {
            valid
                .copy(
                    functions = listOf(fn.copy(blocks = listOf(fn.blocks.single().copy(instructions = listOf(index, alloca, ret))))),
                ).validate()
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

    @Test
    fun `global attributes related types and short GC tags round trip with strict validation`() {
        val i32 = PlanType(PlanTypeId(0), PlanTypeKind.INTEGER, 32)
        val ptr = PlanType(PlanTypeId(1), PlanTypeKind.POINTER)
        val managed = PlanType(PlanTypeId(2), PlanTypeKind.POINTER, addressSpace = 1)
        val payload =
            PlanType(
                PlanTypeId(3),
                PlanTypeKind.STRUCT,
                name = "ObjLayout.sample:Node",
                elements = listOf(i32.id, managed.id),
            )
        val tag = PlanConstant(ptr.id, PlanConstantKind.TAGGED_NATIVE_POINTER, Long.MIN_VALUE + 2)
        val attributes = listOf(PlanGlobalAttribute("CFileGCTib"), PlanGlobalAttribute("example", "value"))
        val global =
            PlanGlobal(
                "tag",
                ptr.id,
                false,
                null,
                linkage = PlanGlobalLinkage.LINK_ONCE_ODR,
                visibility = PlanGlobalVisibility.HIDDEN,
                initializerConstantIndex = 0,
                attributes = attributes,
                relatedType = payload.id,
                unnamedAddress = true,
            )
        val valid =
            LlvmModulePlan(
                moduleName = "metadata",
                targetTriple = "x86_64-unknown-linux-gnu",
                dataLayout = "e-p:64:64-p1:64:64",
                types = listOf(i32, ptr, managed, payload),
                functions = emptyList(),
                globals = listOf(global),
                constants = listOf(tag),
            )
        assertEquals(valid, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(valid)))
        for (bad in listOf(tag.copy(type = managed.id), tag.copy(bits = 2), tag.copy(references = listOf(0)))) {
            assertThrows(IllegalArgumentException::class.java) { valid.copy(constants = listOf(bad)).validate() }
        }
        assertThrows(IllegalArgumentException::class.java) { valid.copy(dataLayout = "").validate() }
        for (bad in listOf(
            global.copy(attributes = attributes + attributes.first()),
            global.copy(attributes = listOf(PlanGlobalAttribute(""))),
            global.copy(relatedType = i32.id),
            global.copy(relatedType = PlanTypeId(99)),
            global.copy(linkage = PlanGlobalLinkage.PRIVATE),
            global.copy(initializerConstantIndex = null),
            global.copy(name = "llvm.used"),
        )) {
            assertThrows(IllegalArgumentException::class.java) { valid.copy(globals = listOf(bad)).validate() }
        }
        assertThrows(IllegalArgumentException::class.java) {
            valid.copy(types = valid.types.dropLast(1) + payload.copy(name = null)).validate()
        }
    }

    @Test
    fun `global array element addresses and inherited metadata preserve forward references`() {
        val ptr = PlanType(PlanTypeId(0), PlanTypeKind.POINTER)
        val array = PlanType(PlanTypeId(1), PlanTypeKind.ARRAY, elements = listOf(ptr.id), arrayLength = 2)
        val address = PlanConstant(ptr.id, PlanConstantKind.GLOBAL_ARRAY_ELEMENT_ADDRESS, 1, listOf(1))
        val zero = PlanConstant(ptr.id, PlanConstantKind.BITS)
        val values = PlanConstant(array.id, PlanConstantKind.AGGREGATE, references = listOf(1, 1))
        val global =
            PlanGlobal(
                "slice",
                ptr.id,
                true,
                null,
                initializerConstantIndex = 0,
                metadata = listOf(PlanMetadataAttachment("inheritedType", PlanMetadataId(1))),
            )
        val table = PlanGlobal("table", array.id, true, null, initializerConstantIndex = 2)
        val valid =
            LlvmModulePlan(
                moduleName = "extension-addresses",
                targetTriple = "",
                dataLayout = "e-p:64:64",
                types = listOf(ptr, array),
                functions = emptyList(),
                globals = listOf(global, table),
                constants = listOf(address, zero, values),
                metadata = listOf(PlanMetadata.StringValue("com::sample:Base.ti"), PlanMetadata.Tuple(listOf(PlanMetadataId(0)))),
            )
        assertEquals(valid, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(valid)))
        for (bad in listOf(
            address.copy(bits = -1),
            address.copy(bits = 2),
            address.copy(bits = Long.MAX_VALUE),
            address.copy(references = emptyList()),
            address.copy(references = listOf(0)),
            address.copy(references = listOf(2)),
            address.copy(type = array.id),
        )) {
            assertThrows(IllegalArgumentException::class.java) {
                valid.copy(constants = listOf(bad, zero, values)).validate()
            }
        }
        for (metadata in listOf(
            listOf(PlanMetadataAttachment("", PlanMetadataId(1))),
            listOf(PlanMetadataAttachment("RelatedType", PlanMetadataId(1))),
            listOf(PlanMetadataAttachment("inheritedType", PlanMetadataId(99))),
            listOf(PlanMetadataAttachment("inheritedType", PlanMetadataId(0))),
            listOf(PlanMetadataAttachment("inheritedType\u0000", PlanMetadataId(1))),
            listOf(PlanMetadataAttachment("inheritedType", PlanMetadataId(-1))),
        )) {
            assertThrows(IllegalArgumentException::class.java) {
                valid.copy(globals = listOf(global.copy(metadata = metadata), table)).validate()
            }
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
