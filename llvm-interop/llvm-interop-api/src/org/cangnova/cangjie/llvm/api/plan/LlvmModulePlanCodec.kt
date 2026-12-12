package org.cangnova.cangjie.llvm.api.plan

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

/** Deterministic, length-delimited binary encoding for one module-level JNI transfer. */
object LlvmModulePlanCodec {
    const val CURRENT_VERSION = 27

    private const val MAGIC = 0x434A4C50 // CJLP
    private const val MAX_COLLECTION_SIZE = 1_000_000
    private const val MAX_STRING_BYTES = 16 * 1024 * 1024

    fun encode(plan: LlvmModulePlan): ByteArray {
        plan.validate()
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { output ->
            output.writeInt(MAGIC)
            output.writeInt(plan.protocolVersion)
            output.writeUtf8(plan.moduleName)
            output.writeUtf8(plan.targetTriple)
            output.writeUtf8(plan.dataLayout)
            output.writeInt(plan.types.size)
            plan.types.forEach { type ->
                output.writeInt(type.id.value)
                output.writeInt(type.kind.ordinal)
                output.writeInt(type.bitWidth)
                output.writeUtf8(type.name.orEmpty())
                output.writeInt(type.arrayLength)
                output.writeInt(type.addressSpace)
                output.writeInt(type.elements.size)
                type.elements.forEach { output.writeInt(it.value) }
            }
            output.writeInt(plan.constants.size)
            plan.constants.forEach { constant ->
                output.writeInt(constant.type.value)
                output.writeInt(constant.kind.ordinal)
                output.writeLong(constant.bits)
                output.writeInt(constant.references.size)
                constant.references.forEach(output::writeInt)
            }
            output.writeInt(plan.metadata.size)
            plan.metadata.forEach { metadata ->
                when (metadata) {
                    is PlanMetadata.StringValue -> {
                        output.writeByte(0)
                        output.writeUtf8(metadata.value)
                    }

                    is PlanMetadata.ConstantValue -> {
                        output.writeByte(1)
                        output.writeInt(metadata.constantIndex)
                    }

                    is PlanMetadata.Tuple -> {
                        output.writeByte(2)
                        output.writeBoolean(metadata.distinct)
                        output.writeInt(metadata.operands.size)
                        metadata.operands.forEach { output.writeInt(it?.value ?: -1) }
                    }
                }
            }
            output.writeInt(plan.namedMetadata.size)
            plan.namedMetadata.forEach { named ->
                output.writeUtf8(named.name)
                output.writeInt(named.nodes.size)
                named.nodes.forEach { output.writeInt(it.value) }
            }
            output.writeInt(plan.globals.size)
            plan.globals.forEach { global ->
                output.writeUtf8(global.name)
                output.writeInt(global.type.value)
                output.writeBoolean(global.mutable)
                output.writeBoolean(global.initializerBits != null)
                global.initializerBits?.let(output::writeLong)
                output.writeInt(global.linkage.ordinal)
                output.writeInt(global.visibility.ordinal)
                output.writeLong(global.alignment)
                output.writeInt(global.initializerFunctionIndex ?: -1)
                output.writeInt(global.initializerConstantIndex ?: -1)
                output.writeInt(global.attributes.size)
                global.attributes.forEach { attribute ->
                    output.writeUtf8(attribute.name)
                    output.writeUtf8(attribute.value)
                }
                output.writeInt(global.relatedType?.value ?: -1)
                output.writeBoolean(global.unnamedAddress)
                output.writeAttachments(global.metadata)
            }
            output.writeInt(plan.functions.size)
            plan.functions.forEach { function ->
                output.writeUtf8(function.name)
                output.writeInt(function.returnType.value)
                output.writeInt(function.callingConvention.ordinal)
                output.writeBoolean(function.noUnwind)
                output.writeBoolean(function.dsoLocal)
                output.writeBoolean(function.internalLinkage)
                output.writeInt(function.parameters.size)
                function.parameters.forEach { parameter ->
                    output.writeUtf8(parameter.name)
                    output.writeInt(parameter.type.value)
                    output.writeInt(parameter.value.value)
                    output.writeBoolean(parameter.noUndef)
                    output.writeInt(parameter.alignment)
                }
                output.writeInt(function.blocks.size)
                function.blocks.forEach { block ->
                    output.writeInt(block.id.value)
                    output.writeUtf8(block.name)
                    output.writeInt(block.instructions.size)
                    block.instructions.forEach { instruction ->
                        output.writeInt(instruction.result?.value ?: -1)
                        output.writeInt(instruction.resultType?.value ?: -1)
                        output.writeInt(instruction.opcode.ordinal)
                        if (instruction.opcode == PlanOpcode.CALL) {
                            output.writeBoolean(instruction.tailCall)
                            output.writeInt(instruction.noUndefArguments.size)
                            instruction.noUndefArguments.forEach(output::writeInt)
                        }
                        output.writeInt(instruction.operands.size)
                        instruction.operands.forEach { operand ->
                            when (operand) {
                                is PlanOperand.Value -> {
                                    output.writeByte(0)
                                    output.writeInt(operand.id.value)
                                }

                                is PlanOperand.Constant -> {
                                    output.writeByte(6)
                                    output.writeInt(operand.index)
                                }

                                is PlanOperand.Global -> {
                                    output.writeByte(5)
                                    output.writeInt(operand.index)
                                }

                                is PlanOperand.Function -> {
                                    output.writeByte(4)
                                    output.writeInt(operand.index)
                                }

                                is PlanOperand.Type -> {
                                    output.writeByte(3)
                                    output.writeInt(operand.id.value)
                                }

                                is PlanOperand.Block -> {
                                    output.writeByte(2)
                                    output.writeInt(operand.id.value)
                                }

                                is PlanOperand.SignedInteger -> {
                                    output.writeByte(1)
                                    output.writeLong(operand.value)
                                }
                            }
                        }
                    }
                }
                output.writeAttachments(function.metadata)
            }
            output.writeInt(plan.initializerFunctions.size)
            plan.initializerFunctions.forEach(output::writeInt)
        }
        return bytes.toByteArray()
    }

    fun decode(bytes: ByteArray): LlvmModulePlan {
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            require(input.readInt() == MAGIC) {
                "invalid LLVM module plan magic"
            }
            val version = input.readInt()
            require(version == CURRENT_VERSION) {
                "unsupported LLVM module plan version: $version"
            }
            val moduleName = input.readUtf8()
            val triple = input.readUtf8()
            val layout = input.readUtf8()

            val types = mutableListOf<PlanType>()
            repeat(input.readCount("types")) {
                val id = PlanTypeId(input.readInt())
                val kind =
                    PlanTypeKind.entries.getOrNull(input.readInt())
                        ?: error("unknown LLVM plan type kind")
                val width = input.readInt()
                val name = input.readUtf8().ifEmpty { null }
                val length = input.readInt()
                val addressSpace = input.readInt()
                val elements = List(input.readCount("type elements")) { PlanTypeId(input.readInt()) }
                types += PlanType(id, kind, width, name, elements, length, addressSpace)
            }

            val constants =
                List(input.readCount("constants")) {
                    val type = PlanTypeId(input.readInt())
                    val kind =
                        PlanConstantKind.entries.getOrNull(input.readInt())
                            ?: throw IllegalArgumentException("unknown constant kind")
                    PlanConstant(type, kind, input.readLong(), List(input.readCount("constant references")) { input.readInt() })
                }
            val metadata =
                List(input.readCount("metadata entries")) {
                    when (input.readUnsignedByte()) {
                        0 -> {
                            PlanMetadata.StringValue(input.readUtf8())
                        }

                        1 -> {
                            PlanMetadata.ConstantValue(input.readInt())
                        }

                        2 -> {
                            val distinct = input.readUnsignedByte()
                            require(distinct in 0..1) { "invalid distinct metadata flag" }
                            PlanMetadata.Tuple(
                                List(input.readCount("metadata tuple operands")) {
                                    val index = input.readInt()
                                    require(index >= -1) { "invalid metadata operand index" }
                                    if (index == -1) null else PlanMetadataId(index)
                                },
                                distinct == 1,
                            )
                        }

                        else -> {
                            throw IllegalArgumentException("unknown metadata kind")
                        }
                    }
                }
            val namedMetadata =
                List(input.readCount("named metadata")) {
                    PlanNamedMetadata(input.readUtf8(), List(input.readCount("named metadata nodes")) { PlanMetadataId(input.readInt()) })
                }
            val globals = mutableListOf<PlanGlobal>()
            repeat(input.readCount("globals")) {
                val name = input.readUtf8()
                val type = PlanTypeId(input.readInt())
                val mutable = input.readFlag()
                val initializer = if (input.readFlag()) input.readLong() else null
                val linkage =
                    PlanGlobalLinkage.entries.getOrNull(input.readInt())
                        ?: throw IllegalArgumentException("invalid global linkage")
                val visibility =
                    PlanGlobalVisibility.entries.getOrNull(input.readInt())
                        ?: throw IllegalArgumentException("invalid global visibility")
                val alignment = input.readLong()
                val functionIndex = input.readInt()
                require(functionIndex >= -1) { "invalid global function initializer index" }
                val constantIndex = input.readInt()
                require(constantIndex >= -1) { "invalid global constant initializer index" }
                val attributes =
                    List(input.readCount("global attributes")) {
                        PlanGlobalAttribute(input.readUtf8(), input.readUtf8())
                    }
                val relatedType = input.readInt()
                require(relatedType >= -1) { "invalid related type ID" }
                val unnamedAddress = input.readUnsignedByte()
                require(unnamedAddress in 0..1) { "invalid unnamed address flag" }
                val attachments = input.readAttachments()
                globals +=
                    PlanGlobal(
                        name,
                        type,
                        mutable,
                        initializer,
                        linkage,
                        visibility,
                        alignment,
                        functionIndex.takeIf { it >= 0 },
                        constantIndex.takeIf { it >= 0 },
                        attributes,
                        relatedType.takeIf { it >= 0 }?.let(::PlanTypeId),
                        unnamedAddress == 1,
                        attachments,
                    )
            }
            val functions = mutableListOf<PlanFunction>()
            repeat(input.readCount("functions")) {
                val name = input.readUtf8()
                val returnType = PlanTypeId(input.readInt())
                val convention = requireNotNull(PlanCallingConvention.entries.getOrNull(input.readInt()))
                val noUnwind = input.readAbiFlag()
                val dsoLocal = input.readAbiFlag()
                val internalLinkage = input.readAbiFlag()
                val parameters = mutableListOf<PlanParameter>()
                repeat(input.readCount("parameters")) {
                    parameters +=
                        PlanParameter(
                            input.readUtf8(),
                            PlanTypeId(input.readInt()),
                            PlanValueId(input.readInt()),
                            input.readAbiFlag(),
                            input.readInt(),
                        )
                }

                val blocks = mutableListOf<PlanBlock>()
                repeat(input.readCount("blocks")) {
                    val id = PlanBlockId(input.readInt())
                    val blockName = input.readUtf8()
                    val instructions = mutableListOf<PlanInstruction>()
                    repeat(input.readCount("instructions")) {
                        val resultRaw = input.readInt()
                        val typeRaw = input.readInt()
                        require(resultRaw >= -1 && typeRaw >= -1) { "invalid optional instruction identity" }
                        val opcode =
                            PlanOpcode.entries.getOrNull(input.readInt())
                                ?: error("unknown LLVM plan opcode")
                        val tail = opcode == PlanOpcode.CALL && input.readAbiFlag()
                        val noUndef = if (opcode == PlanOpcode.CALL) {
                            List(input.readCount("noundef arguments")) { input.readInt() }
                        } else emptyList()
                        val operands = mutableListOf<PlanOperand>()
                        repeat(input.readCount("operands")) {
                            when (input.readUnsignedByte()) {
                                0 -> operands += PlanOperand.Value(PlanValueId(input.readInt()))
                                1 -> operands += PlanOperand.SignedInteger(input.readLong())
                                2 -> operands += PlanOperand.Block(PlanBlockId(input.readInt()))
                                3 -> operands += PlanOperand.Type(PlanTypeId(input.readInt()))
                                4 -> operands += PlanOperand.Function(input.readInt())
                                5 -> operands += PlanOperand.Global(input.readInt())
                                6 -> operands += PlanOperand.Constant(input.readInt())
                                else -> error("unknown LLVM plan operand kind")
                            }
                        }
                        instructions +=
                            PlanInstruction(
                                resultRaw.takeIf { it >= 0 }?.let(::PlanValueId),
                                typeRaw.takeIf { it >= 0 }?.let(::PlanTypeId),
                                opcode,
                                operands,
                                tail,
                                noUndef,
                            )
                    }
                    blocks += PlanBlock(id, blockName, instructions)
                }
                functions += PlanFunction(name, returnType, parameters, blocks, input.readAttachments(), convention, noUnwind, dsoLocal, internalLinkage)
            }

            val initializers = List(input.readCount("initializers")) { input.readInt() }
            require(input.available() == 0) {
                "trailing bytes after LLVM module plan"
            }
            return LlvmModulePlan(
                version,
                moduleName,
                triple,
                layout,
                types,
                functions,
                globals,
                constants,
                initializers,
                metadata,
                namedMetadata,
            ).also { it.validate() }
        }
    }

    private fun DataInputStream.readAbiFlag(): Boolean = when (readUnsignedByte()) {
        0 -> false
        1 -> true
        else -> error("invalid ABI flag")
    }

    private fun DataOutputStream.writeAttachments(attachments: List<PlanMetadataAttachment>) {
        writeInt(attachments.size)
        attachments.forEach {
            writeUtf8(it.name)
            writeInt(it.node.value)
        }
    }

    private fun DataInputStream.readAttachments(): List<PlanMetadataAttachment> =
        List(readCount("metadata attachments")) { PlanMetadataAttachment(readUtf8(), PlanMetadataId(readInt())) }

    private fun DataOutputStream.writeUtf8(value: String) {
        val encoded = value.encodeToByteArray(throwOnInvalidSequence = true)
        require(encoded.size <= MAX_STRING_BYTES) {
            "LLVM plan string exceeds size limit"
        }
        writeInt(encoded.size)
        write(encoded)
    }

    private fun DataInputStream.readUtf8(): String {
        val size = readInt()
        require(size in 0..MAX_STRING_BYTES && size <= available()) {
            "invalid LLVM plan string length: $size"
        }
        val bytes = ByteArray(size)
        readFully(bytes)
        return bytes.decodeToString(throwOnInvalidSequence = true)
    }

    private fun DataInputStream.readFlag(): Boolean {
        val flag = readUnsignedByte()
        require(flag in 0..1) { "invalid LLVM plan boolean flag" }
        return flag == 1
    }

    private fun DataInputStream.readCount(label: String): Int =
        readInt().also { count ->
            require(count in 0..MAX_COLLECTION_SIZE) {
                "invalid LLVM plan $label count: $count"
            }
        }
}
