package org.cangnova.cangjie.llvm.api.plan

import org.cangnova.cangjie.llvm.api.LlvmCodeGenOptimizationLevel
import org.cangnova.cangjie.llvm.api.LlvmCodeModel
import org.cangnova.cangjie.llvm.api.LlvmPassPipeline
import org.cangnova.cangjie.llvm.api.LlvmRelocationMode
import org.cangnova.cangjie.llvm.api.LlvmStructuredModuleArtifacts
import org.cangnova.cangjie.llvm.api.LlvmStructuredModuleEmissionOptions
import org.cangnova.cangjie.llvm.api.LlvmTargetMachineOptions
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class LlvmEmissionOptionsCodecTest {
    @Test
    fun `emission requests preserve target settings and artifact choices deterministically`() {
        for (optimization in LlvmCodeGenOptimizationLevel.entries) {
            for (relocation in LlvmRelocationMode.entries) {
                for (codeModel in LlvmCodeModel.entries) {
                    val request =
                        LlvmStructuredModuleEmissionOptions(
                            14,
                            LlvmTargetMachineOptions(
                                "x86_64-unknown-linux-gnu",
                                "x86-64",
                                "+sse2",
                                optimization,
                                relocation,
                                codeModel,
                            ),
                            LlvmPassPipeline.defaultOptimization(optimization),
                            emitObjectCode = true,
                        )
                    val bytes = LlvmEmissionOptionsCodec.encode(request)
                    assertEquals(request, LlvmEmissionOptionsCodec.decode(bytes))
                    assertArrayEquals(bytes, LlvmEmissionOptionsCodec.encode(LlvmEmissionOptionsCodec.decode(bytes)))
                }
            }
        }
        for (request in listOf(
            LlvmStructuredModuleEmissionOptions(19),
            LlvmStructuredModuleEmissionOptions(19, pipeline = LlvmPassPipeline("default<Os>"), emitBitcode = false),
            LlvmStructuredModuleEmissionOptions(19, verifyEach = false),
        )) {
            assertEquals(request, LlvmEmissionOptionsCodec.decode(LlvmEmissionOptionsCodec.encode(request)))
        }
    }

    @Test
    fun `emission decoder rejects corruption instead of inferring missing settings`() {
        val encoded = LlvmEmissionOptionsCodec.encode(LlvmStructuredModuleEmissionOptions(14))
        for (size in encoded.indices) {
            assertThrows(IllegalArgumentException::class.java) { LlvmEmissionOptionsCodec.decode(encoded.copyOf(size)) }
        }
        for (index in listOf(0, 7, 12, 13, 14, 15, 16)) {
            val bad = encoded.copyOf()
            bad[index] = 2
            assertThrows(IllegalArgumentException::class.java) { LlvmEmissionOptionsCodec.decode(bad) }
        }
        assertThrows(IllegalArgumentException::class.java) { LlvmEmissionOptionsCodec.decode(encoded + byteArrayOf(0)) }
        val target =
            LlvmEmissionOptionsCodec.encode(
                LlvmStructuredModuleEmissionOptions(
                    14,
                    target = LlvmTargetMachineOptions("x86_64-unknown-linux-gnu"),
                ),
            )
        for (offset in listOf(4, 8, 12)) {
            val bad = target.copyOf()
            bad[bad.size - offset] = 0x7f
            assertThrows(IllegalArgumentException::class.java) { LlvmEmissionOptionsCodec.decode(bad) }
        }
        val invalidUtf8 = target.copyOf()
        invalidUtf8[21] = 0xff.toByte()
        assertThrows(IllegalArgumentException::class.java) { LlvmEmissionOptionsCodec.decode(invalidUtf8) }
    }

    @Test
    fun `emission options require real version and target contracts`() {
        assertThrows(IllegalArgumentException::class.java) { LlvmStructuredModuleEmissionOptions(0) }
        assertThrows(IllegalArgumentException::class.java) { LlvmStructuredModuleEmissionOptions(14, emitObjectCode = true) }
        assertThrows(IllegalArgumentException::class.java) {
            LlvmStructuredModuleEmissionOptions(14, target = LlvmTargetMachineOptions(" "))
        }
        assertThrows(IllegalArgumentException::class.java) {
            LlvmStructuredModuleEmissionOptions(14, pipeline = LlvmPassPipeline("verify\u0000"))
        }
    }

    @Test
    fun `artifact storage survives caller mutation without shared buffers`() {
        val bitcode = byteArrayOf(1, 2)
        val objectCode = byteArrayOf(3, 4)
        val artifacts = LlvmStructuredModuleArtifacts("IR", bitcode, objectCode)
        bitcode[0] = 0
        objectCode[0] = 0
        artifacts.bitcode!![1] = 0
        artifacts.objectCode!![1] = 0
        assertArrayEquals(byteArrayOf(1, 2), artifacts.bitcode)
        assertArrayEquals(byteArrayOf(3, 4), artifacts.objectCode)
    }
}
