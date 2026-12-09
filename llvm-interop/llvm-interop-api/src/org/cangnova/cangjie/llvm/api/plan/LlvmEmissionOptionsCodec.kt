package org.cangnova.cangjie.llvm.api.plan

import org.cangnova.cangjie.llvm.api.LlvmCodeGenOptimizationLevel
import org.cangnova.cangjie.llvm.api.LlvmCodeModel
import org.cangnova.cangjie.llvm.api.LlvmPassPipeline
import org.cangnova.cangjie.llvm.api.LlvmRelocationMode
import org.cangnova.cangjie.llvm.api.LlvmStructuredModuleEmissionOptions
import org.cangnova.cangjie.llvm.api.LlvmTargetMachineOptions
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/** 发射选项的独立版本化批量协议，与语义 Module Plan 分离。 */
object LlvmEmissionOptionsCodec {
    const val CURRENT_VERSION: Int = 1
    private const val MAGIC = 0x434A454D // CJEM
    private const val MAX_STRING_BYTES = 16 * 1024 * 1024

    fun encode(options: LlvmStructuredModuleEmissionOptions): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { output ->
            output.writeInt(MAGIC)
            output.writeInt(CURRENT_VERSION)
            output.writeInt(options.requiredLlvmMajorVersion)
            output.writeBoolean(options.emitBitcode)
            output.writeBoolean(options.emitObjectCode)
            output.writeBoolean(options.verifyEach)
            output.writeBoolean(options.pipeline != null)
            options.pipeline?.let { output.writeUtf8(it.pipelineText) }
            output.writeBoolean(options.target != null)
            options.target?.let {
                output.writeUtf8(it.targetTriple)
                output.writeUtf8(it.cpu)
                output.writeUtf8(it.features)
                output.writeInt(it.optimizationLevel.ordinal)
                output.writeInt(it.relocationMode.ordinal)
                output.writeInt(it.codeModel.ordinal)
            }
        }
        return bytes.toByteArray()
    }

    fun decode(bytes: ByteArray): LlvmStructuredModuleEmissionOptions {
        try {
            return DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                require(input.readInt() == MAGIC) { "invalid LLVM emission options magic" }
                require(input.readInt() == CURRENT_VERSION) { "unsupported LLVM emission options version" }
                val major = input.readInt()
                val bitcode = input.readFlag()
                val objectCode = input.readFlag()
                val verifyEach = input.readFlag()
                val pipeline = if (input.readFlag()) LlvmPassPipeline(input.readUtf8()) else null
                val target =
                    if (input.readFlag()) {
                        LlvmTargetMachineOptions(
                            targetTriple = input.readUtf8(),
                            cpu = input.readUtf8(),
                            features = input.readUtf8(),
                            optimizationLevel =
                                LlvmCodeGenOptimizationLevel.entries.getOrNull(input.readInt())
                                    ?: throw IllegalArgumentException("invalid target optimization level"),
                            relocationMode =
                                LlvmRelocationMode.entries.getOrNull(input.readInt())
                                    ?: throw IllegalArgumentException("invalid target relocation mode"),
                            codeModel =
                                LlvmCodeModel.entries.getOrNull(input.readInt())
                                    ?: throw IllegalArgumentException("invalid target code model"),
                        )
                    } else {
                        null
                    }
                require(input.available() == 0) { "trailing LLVM emission options data" }
                LlvmStructuredModuleEmissionOptions(major, target, pipeline, verifyEach, bitcode, objectCode)
            }
        } catch (error: EOFException) {
            throw IllegalArgumentException("truncated LLVM emission options", error)
        }
    }

    private fun DataOutputStream.writeUtf8(value: String) {
        val encoded = value.encodeToByteArray(throwOnInvalidSequence = true)
        require(encoded.size <= MAX_STRING_BYTES) { "emission option string exceeds size limit" }
        writeInt(encoded.size)
        write(encoded)
    }

    private fun DataInputStream.readFlag(): Boolean {
        val value = readUnsignedByte()
        require(value in 0..1) { "invalid emission option flag" }
        return value == 1
    }

    private fun DataInputStream.readUtf8(): String {
        val length = readInt()
        require(length in 0..MAX_STRING_BYTES && length <= available()) { "invalid emission option string length" }
        val encoded = ByteArray(length)
        readFully(encoded)
        try {
            return Charsets.UTF_8
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(encoded))
                .toString()
        } catch (error: CharacterCodingException) {
            throw IllegalArgumentException("invalid UTF-8 emission option string", error)
        }
    }
}
