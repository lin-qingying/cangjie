package org.cangnova.cangjie.llvm.jni

import org.cangnova.cangjie.llvm.api.LlvmException
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlan
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
import org.cangnova.cangjie.llvm.api.plan.PlanConstant
import org.cangnova.cangjie.llvm.api.plan.PlanConstantKind
import org.cangnova.cangjie.llvm.api.plan.PlanFunction
import org.cangnova.cangjie.llvm.api.plan.PlanGlobal
import org.cangnova.cangjie.llvm.api.plan.PlanMetadataAttachment
import org.cangnova.cangjie.llvm.api.plan.PlanMetadataTableBuilder
import org.cangnova.cangjie.llvm.api.plan.PlanNamedMetadata
import org.cangnova.cangjie.llvm.api.plan.PlanType
import org.cangnova.cangjie.llvm.api.plan.PlanTypeId
import org.cangnova.cangjie.llvm.api.plan.PlanTypeKind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

class StructuredLlvmMetadataIntegrationTest {
    @Test
    fun `typed metadata survives LLVM construction bitcode and independent disassembly`(
        @TempDir dir: Path,
    ) {
        assumeTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)
        val integer = PlanType(PlanTypeId(0), PlanTypeKind.INTEGER, 32)
        val table = PlanMetadataTableBuilder()
        val empty = table.tuple(emptyList())
        val shared = table.tuple(listOf(table.string("utf8\u0000value"), table.constant(0), null, empty))
        val first = table.tuple(listOf(shared), true)
        val second = table.tuple(listOf(shared), true)
        val plan =
            LlvmModulePlan(
                moduleName = "metadata",
                targetTriple = "",
                dataLayout = "",
                types = listOf(integer),
                functions =
                    listOf(
                        PlanFunction(
                            "decl",
                            integer.id,
                            emptyList(),
                            emptyList(),
                            metadata = listOf(PlanMetadataAttachment("custom.func", first)),
                        ),
                    ),
                globals =
                    listOf(
                        PlanGlobal(
                            "flags",
                            integer.id,
                            true,
                            null,
                            initializerConstantIndex = 0,
                            metadata = listOf(PlanMetadataAttachment("custom", shared), PlanMetadataAttachment("custom", first)),
                        ),
                    ),
                constants = listOf(PlanConstant(integer.id, PlanConstantKind.BITS, 7)),
                metadata = table.build(),
                namedMetadata =
                    listOf(
                        PlanNamedMetadata("types", listOf(shared, shared, first, second)),
                        PlanNamedMetadata("empty", emptyList()),
                    ),
            )
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))
        val ir = artifacts[0].toString(Charsets.UTF_8)
        checkIr(ir)
        val bitcode = dir.resolve("metadata.bc")
        Files.write(bitcode, artifacts[1])
        val llvm = Path.of(requireNotNull(System.getenv("CANGJIE_LLVM_JNI_TOOLCHAIN_HOME")), "bin").resolveLlvmExecutable("llvm-dis")
        val major = requireNotNull(System.getenv("CANGJIE_LLVM_JNI_EXPECTED_MAJOR_VERSION")).toInt()
        val command =
            listOf(llvm.toString()) + (if (major == 14) listOf("-opaque-pointers") else emptyList()) +
                listOf(bitcode.toString(), "-o", "-")
        val log = dir.resolve("disassembly.log")
        val process = ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()).start()
        try {
            assertTrue(process.waitFor(30, TimeUnit.SECONDS))
            val output = Files.readString(log)
            assertEquals(0, process.exitValue(), output)
            checkIr(output)
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
    }

    private fun checkIr(ir: String) {
        assertTrue(ir.contains("!empty = !{}"), ir)
        assertTrue(ir.contains("i32 7, null") && ir.contains("utf8\\00value"), ir)
        assertTrue(ir.contains("!custom.func") && ir.contains("distinct !{"), ir)
        val global = ir.lineSequence().single { it.startsWith("@flags =") }
        assertEquals(2, Regex("!custom !").findAll(global).count(), global)
        val named = ir.lineSequence().single { it.startsWith("!types =") }
        val ids = Regex("!(\\d+)").findAll(named).map { it.groupValues[1] }.toList()
        assertEquals(4, ids.size, named)
        assertEquals(ids[0], ids[1], named)
        assertTrue(ids[2] != ids[3], named)
    }

    @Test
    fun `native decoder rejects malformed metadata before LLVM sees invalid nodes`() {
        assumeTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)
        val table = PlanMetadataTableBuilder()
        val text = "typed-metadata-anchor"
        val tuple = table.tuple(listOf(table.string(text)))
        val named = "metadata-anchor-registry"
        val plan =
            LlvmModulePlan(
                moduleName = "bad-metadata",
                targetTriple = "",
                dataLayout = "",
                types = emptyList(),
                functions = emptyList(),
                metadata = table.build(),
                namedMetadata = listOf(PlanNamedMetadata(named, listOf(tuple))),
            )
        val encoded = LlvmModulePlanCodec.encode(plan)

        fun locate(value: String): Int {
            val needle = value.encodeToByteArray()
            return encoded.indices.first { start ->
                start + needle.size <= encoded.size &&
                    needle.indices.all { encoded[start + it] == needle[it] }
            }
        }
        val stringOffset = locate(text)
        val tupleOffset = stringOffset + text.length
        assertEquals(2.toByte(), encoded[tupleOffset])
        val operandOffset = tupleOffset + 6
        val namedOperandOffset = locate(named) + named.length + 4
        for (mutate in listOf<(ByteArray) -> Unit>(
            { it[stringOffset] = 0xff.toByte() },
            { it[tupleOffset] = 9 },
            { it[tupleOffset + 1] = 2 },
            { ByteBuffer.wrap(it).putInt(operandOffset, 1) },
            { ByteBuffer.wrap(it).putInt(operandOffset, -2) },
            { ByteBuffer.wrap(it).putInt(namedOperandOffset, 0) },
        )) {
            val bad = encoded.copyOf().also(mutate)
            assertThrows(LlvmException::class.java) { StructuredLlvmNative.buildModuleFromPlan(bad) }
        }
        assertTrue(StructuredLlvmNative.buildModuleFromPlan(encoded)[0].toString(Charsets.UTF_8).contains(named))
    }
}
