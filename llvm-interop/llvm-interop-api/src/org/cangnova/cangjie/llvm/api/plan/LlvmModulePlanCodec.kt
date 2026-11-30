package org.cangnova.cangjie.llvm.api.plan

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

/** Deterministic, length-delimited binary encoding for one module-level JNI transfer. */
object LlvmModulePlanCodec {
    const val CURRENT_VERSION = 1
    private const val MAGIC = 0x434A4C50 // CJLP
    private const val MAX_COLLECTION_SIZE = 1_000_000
    private const val MAX_STRING_BYTES = 16 * 1024 * 1024

    fun encode(plan: LlvmModulePlan): ByteArray {
        plan.validate()
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeInt(MAGIC)
            out.writeInt(plan.protocolVersion)
            out.writeUtf8(plan.moduleName)
            out.writeUtf8(plan.targetTriple)
            out.writeUtf8(plan.dataLayout)
            out.writeInt(plan.types.size)
            plan.types.forEach { type ->
                out.writeInt(type.id.value)
                out.writeInt(type.kind.ordinal)
                out.writeInt(type.bitWidth)
            }
            out.writeInt(plan.functions.size)
            plan.functions.forEach { function ->
                out.writeUtf8(function.name)
                out.writeInt(function.returnType.value)
                out.writeInt(function.parameters.size)
                function.parameters.forEach { parameter ->
                    out.writeUtf8(parameter.name)
                    out.writeInt(parameter.type.value)
                    out.writeInt(parameter.value.value)
                }
                out.writeInt(function.blocks.size)
                function.blocks.forEach { block ->
                    out.writeInt(block.id.value)
                    out.writeUtf8(block.name)
                    out.writeInt(block.instructions.size)
                    block.instructions.forEach { instruction ->
                        out.writeInt(instruction.result?.value ?: -1)
                        out.writeInt(instruction.resultType?.value ?: -1)
                        out.writeInt(instruction.opcode.ordinal)
                        out.writeInt(instruction.operands.size)
                        instruction.operands.forEach { operand ->
                            when (operand) {
                                is PlanOperand.Value -> { out.writeByte(0); out.writeInt(operand.id.value) }
                                is PlanOperand.SignedInteger -> { out.writeByte(1); out.writeLong(operand.value) }
                            }
                        }
                    }
                }
            }
        }
        return bytes.toByteArray()
    }

    fun decode(bytes: ByteArray): LlvmModulePlan {
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            require(input.readInt() == MAGIC) { "invalid LLVM module plan magic" }
            val version = input.readInt()
            require(version == CURRENT_VERSION) { "unsupported LLVM module plan version: $version" }
            val moduleName = input.readUtf8()
            val triple = input.readUtf8()
            val layout = input.readUtf8()
            val types = List(input.readCount("types")) {
                val id = PlanTypeId(input.readInt())
                val kind = PlanTypeKind.entries.getOrNull(input.readInt()) ?: error("unknown LLVM plan type kind")
                PlanType(id, kind, input.readInt())
            }
            val functions = List(input.readCount("functions")) {
                val name = input.readUtf8()
                val returnType = PlanTypeId(input.readInt())
                val parameters = List(input.readCount("parameters")) {
                    PlanParameter(input.readUtf8(), PlanTypeId(input.readInt()), PlanValueId(input.readInt()))
                }
                val blocks = List(input.readCount("blocks")) {
                    val id = PlanBlockId(input.readInt())
                    val blockName = input.readUtf8()
                    val instructions = List(input.readCount("instructions")) {
                        val resultRaw = input.readInt()
                        val typeRaw = input.readInt()
                        val opcode = PlanOpcode.entries.getOrNull(input.readInt()) ?: error("unknown LLVM plan opcode")
                        val operands = List(input.readCount("operands")) {
                            when (input.readUnsignedByte()) {
                                0 -> PlanOperand.Value(PlanValueId(input.readInt()))
                                1 -> PlanOperand.SignedInteger(input.readLong())
                                else -> error("unknown LLVM plan operand kind")
                            }
                        }
                        PlanInstruction(resultRaw.takeIf { it >= 0 }?.let(::PlanValueId), typeRaw.takeIf { it >= 0 }?.let(::PlanTypeId), opcode, operands)
                    }
                    PlanBlock(id, blockName, instructions)
                }
                PlanFunction(name, returnType, parameters, blocks)
            }
            require(input.available() == 0) { "trailing bytes after LLVM module plan" }
            return LlvmModulePlan(version, moduleName, triple, layout, types, functions).also { it.validate() }
        }
    }

    private fun DataOutputStream.writeUtf8(value: String) {
        val encoded = value.toByteArray(Charsets.UTF_8)
        writeInt(encoded.size)
        write(encoded)
    }

    private fun DataInputStream.readUtf8(): String {
        val size = readInt()
        require(size in 0..MAX_STRING_BYTES) { "invalid LLVM plan string length: $size" }
        val bytes = ByteArray(size)
        readFully(bytes)
        return bytes.toString(Charsets.UTF_8)
    }

    private fun DataInputStream.readCount(label: String): Int = readInt().also {
        require(it in 0..MAX_COLLECTION_SIZE) { "invalid LLVM plan $label count: $it" }
    }
}
