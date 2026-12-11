package org.cangnova.cangjie.llvm.jni

import org.cangnova.cangjie.llvm.api.LlvmCodeGenOptimizationLevel
import org.cangnova.cangjie.llvm.api.LlvmCodeModel
import org.cangnova.cangjie.llvm.api.LlvmException
import org.cangnova.cangjie.llvm.api.LlvmPassPipeline
import org.cangnova.cangjie.llvm.api.LlvmRelocationMode
import org.cangnova.cangjie.llvm.api.LlvmStructuredModuleEmissionOptions
import org.cangnova.cangjie.llvm.api.LlvmTargetMachineOptions
import org.cangnova.cangjie.llvm.api.plan.LlvmEmissionOptionsCodec
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlan
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
import org.cangnova.cangjie.llvm.api.plan.PlanBlock
import org.cangnova.cangjie.llvm.api.plan.PlanBlockId
import org.cangnova.cangjie.llvm.api.plan.PlanFunction
import org.cangnova.cangjie.llvm.api.plan.PlanInstruction
import org.cangnova.cangjie.llvm.api.plan.PlanOpcode
import org.cangnova.cangjie.llvm.api.plan.PlanOperand
import org.cangnova.cangjie.llvm.api.plan.PlanParameter
import org.cangnova.cangjie.llvm.api.plan.PlanType
import org.cangnova.cangjie.llvm.api.plan.PlanTypeId
import org.cangnova.cangjie.llvm.api.plan.PlanTypeKind
import org.cangnova.cangjie.llvm.api.plan.PlanValueId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import java.lang.reflect.InvocationTargetException
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class StructuredLlvmEmissionIntegrationTest {
    private fun requireNative(): Int {
        assumeTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)
        return requireNotNull(System.getenv("CANGJIE_LLVM_JNI_EXPECTED_MAJOR_VERSION")) {
            "set CANGJIE_LLVM_JNI_EXPECTED_MAJOR_VERSION for native emission tests"
        }.toInt()
    }

    private val windows = System.getProperty("os.name").startsWith("Windows", ignoreCase = true)
    private val hostTriple: String get() = LlvmNative.targetDefaultTriple()

    private fun linkAndRun(dir: Path, objectFile: Path) {
        val driver = dir.resolve("driver.c")
        Files.writeString(driver, "int sum(int, int); int main(void) { return sum(17, 25); }\n")
        val exe = dir.resolve(if (windows) "program.exe" else "program")
        val sdkBin = Path.of(requireNotNull(System.getenv("CANGJIE_LLVM_JNI_TOOLCHAIN_HOME")), "bin")
        val compiler = System.getenv("CANGJIE_LLVM_HOST_CC")?.takeIf(String::isNotBlank)
            ?: if (windows) sdkBin.resolveLlvmExecutable("clang").toString() else "cc"
        run(dir, 0, compiler, driver.toString(), objectFile.toString(), "-o", exe.toString())
        run(dir, 42, exe.toString())
    }

    private fun plan(): LlvmModulePlan {
        val type = PlanType(PlanTypeId(0), PlanTypeKind.INTEGER, 32)
        val instructions =
            listOf(
                PlanInstruction(
                    PlanValueId(2),
                    type.id,
                    PlanOpcode.ADD,
                    listOf(PlanOperand.Value(PlanValueId(0)), PlanOperand.Value(PlanValueId(1))),
                ),
                PlanInstruction(PlanValueId(3), type.id, PlanOpcode.INTEGER_CONSTANT, listOf(PlanOperand.SignedInteger(0))),
                PlanInstruction(
                    PlanValueId(4),
                    type.id,
                    PlanOpcode.ADD,
                    listOf(PlanOperand.Value(PlanValueId(2)), PlanOperand.Value(PlanValueId(3))),
                ),
                PlanInstruction(null, null, PlanOpcode.RETURN, listOf(PlanOperand.Value(PlanValueId(4)))),
            )
        val function =
            PlanFunction(
                "sum",
                type.id,
                listOf(PlanParameter("left", type.id, PlanValueId(0)), PlanParameter("right", type.id, PlanValueId(1))),
                listOf(PlanBlock(PlanBlockId(0), "entry", instructions)),
            )
        return LlvmModulePlan(
            moduleName = "emission",
            targetTriple = "",
            dataLayout = "",
            types = listOf(type),
            functions = listOf(function),
        )
    }

    private fun run(
        dir: Path,
        expected: Int,
        vararg command: String,
    ): String {
        val log = Files.createTempFile(dir, "tool-", ".log")
        val process =
            ProcessBuilder(command.toList())
                .directory(dir.toFile())
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start()
        try {
            assertTrue(process.waitFor(45, TimeUnit.SECONDS), command.joinToString(" "))
            val output = Files.readString(log)
            assertEquals(expected, process.exitValue(), output)
            return output
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
    }

    @ParameterizedTest
    @EnumSource(LlvmCodeGenOptimizationLevel::class)
    fun `native optimization and object emission preserve execution at every level`(
        level: LlvmCodeGenOptimizationLevel,
        @TempDir dir: Path,
    ) {
        val major = requireNative()
        val target =
            LlvmTargetMachineOptions(
                hostTriple,
                cpu = "generic",
                features = "",
                optimizationLevel = level,
                relocationMode = LlvmRelocationMode.PIC,
                codeModel = LlvmCodeModel.SMALL,
            )
        val artifacts =
            StructuredLlvmNative.emitModule(
                plan(),
                LlvmStructuredModuleEmissionOptions(major, target, LlvmPassPipeline.defaultOptimization(level), emitObjectCode = true),
            )
        assertTrue(artifacts.ir.contains("target datalayout =") && artifacts.ir.contains(target.targetTriple), artifacts.ir)
        if (level == LlvmCodeGenOptimizationLevel.NONE) {
            assertTrue(artifacts.ir.contains("add i32 %v2, 0"), artifacts.ir)
        } else {
            assertFalse(artifacts.ir.contains("add i32 %v2, 0"), artifacts.ir)
        }
        val bc = dir.resolve("module.bc")
        val obj = dir.resolve("module.o")
        artifacts.writeBitcodeFile(bc)
        artifacts.writeObjectFile(obj)
        val llvm = Path.of(requireNotNull(System.getenv("CANGJIE_LLVM_JNI_TOOLCHAIN_HOME")), "bin")
        val version = run(dir, 0, llvm.resolveLlvmExecutable("llvm-dis").toString(), "--version")
        assertTrue(version.contains("LLVM version $major."), version)
        // LLVM 14 的 bitcode 读取器需要显式启用 opaque pointer；LLVM 19 已移除此开关。
        val disCommand =
            listOf(llvm.resolveLlvmExecutable("llvm-dis").toString()) +
                (if (major == 14) listOf("-opaque-pointers") else emptyList()) + listOf(bc.toString(), "-o", "-")
        val ir = run(dir, 0, *disCommand.toTypedArray())
        assertTrue(ir.contains("define i32 @sum"), ir)
        val objectInfo = run(dir, 0, llvm.resolveLlvmExecutable("llvm-readobj").toString(), "--file-headers", "--symbols", obj.toString())
        val objectKind = when {
            windows -> "COFF-"
            hostTriple.contains("apple") -> "Mach-O"
            else -> "elf"
        }
        assertTrue(
            objectInfo.contains(objectKind, ignoreCase = true) &&
                (objectInfo.contains("Name: sum") || objectInfo.contains("Name: _sum")),
            objectInfo,
        )
        linkAndRun(dir, obj)
    }

    @Test
    fun `cross targets emit independent ELF COFF and MachO objects`(
        @TempDir dir: Path,
    ) {
        val major = requireNative()
        val readobj = Path.of(requireNotNull(System.getenv("CANGJIE_LLVM_JNI_TOOLCHAIN_HOME")), "bin").resolveLlvmExecutable("llvm-readobj")
        for ((triple, format, symbol) in listOf(
            Triple("aarch64-unknown-linux-gnu", "elf64-littleaarch64", "sum"),
            Triple("x86_64-pc-windows-msvc", "COFF-x86-64", "sum"),
            Triple("x86_64-apple-darwin", "Mach-O 64-bit x86-64", "_sum"),
        )) {
            val artifacts =
                StructuredLlvmNative.emitModule(
                    plan(),
                    LlvmStructuredModuleEmissionOptions(
                        major,
                        LlvmTargetMachineOptions(triple),
                        LlvmPassPipeline("default<O2>"),
                        emitBitcode = false,
                        emitObjectCode = true,
                    ),
                )
            assertEquals(null, artifacts.bitcode)
            val obj = dir.resolve("$triple.o")
            artifacts.writeObjectFile(obj)
            val info = run(dir, 0, readobj.toString(), "--file-headers", "--symbols", obj.toString())
            assertTrue(info.contains(format) && info.contains("Name: $symbol"), info)
        }
    }

    @Test
    fun `failed requests report context and leave later native sessions usable`() {
        val major = requireNative()
        val options = LlvmStructuredModuleEmissionOptions(major)
        for (bad in listOf(
            options.copy(requiredLlvmMajorVersion = major + 1),
            options.copy(pipeline = LlvmPassPipeline("missing-cangjie-pass")),
            options.copy(target = LlvmTargetMachineOptions("invalid-target"), emitObjectCode = true),
            options.copy(target = LlvmTargetMachineOptions("x86_64-unknown-linux-gnu", cpu = "missing-cpu"), emitObjectCode = true),
            options.copy(
                target = LlvmTargetMachineOptions("x86_64-unknown-linux-gnu", codeModel = LlvmCodeModel.TINY),
                emitObjectCode = true,
            ),
            options.copy(
                target = LlvmTargetMachineOptions("aarch64-unknown-linux-gnu", codeModel = LlvmCodeModel.MEDIUM),
                emitObjectCode = true,
            ),
            options.copy(target = LlvmTargetMachineOptions("aarch64-apple-darwin", codeModel = LlvmCodeModel.TINY), emitObjectCode = true),
            options.copy(
                target = LlvmTargetMachineOptions("x86_64-apple-darwin", relocationMode = LlvmRelocationMode.STATIC),
                emitObjectCode = true,
            ),
            options.copy(
                target = LlvmTargetMachineOptions("x86_64-unknown-linux-gnu", relocationMode = LlvmRelocationMode.DYNAMIC_NO_PIC),
                emitObjectCode = true,
            ),
            options.copy(
                target = LlvmTargetMachineOptions("x86_64-unknown-linux-gnu", relocationMode = LlvmRelocationMode.ROPI),
                emitObjectCode = true,
            ),
        )) {
            assertThrows(LlvmException::class.java) { StructuredLlvmNative.emitModule(plan(), bad) }
        }
        val target = options.copy(target = LlvmTargetMachineOptions("x86_64-unknown-linux-gnu"), emitObjectCode = true)
        assertThrows(LlvmException::class.java) {
            StructuredLlvmNative.emitModule(plan().copy(targetTriple = "aarch64-unknown-linux-gnu"), target)
        }
        assertThrows(LlvmException::class.java) {
            StructuredLlvmNative.emitModule(plan().copy(dataLayout = "e-p:32:32"), target)
        }
        val native =
            StructuredLlvmNative::class.java
                .getDeclaredMethod(
                    "emitModuleFromPlanNative",
                    ByteArray::class.java,
                    ByteArray::class.java,
                ).apply { isAccessible = true }
        val encodedPlan = LlvmModulePlanCodec.encode(plan())
        val encodedOptions = LlvmEmissionOptionsCodec.encode(options)
        for (bad in listOf(
            encodedOptions.copyOf(7),
            encodedOptions + byteArrayOf(0),
            encodedOptions.copyOf().also { it[12] = 2 },
        )) {
            val error = assertThrows(InvocationTargetException::class.java) { native.invoke(null, encodedPlan, bad) }
            assertTrue(error.cause is LlvmException, error.toString())
        }
        val valid = StructuredLlvmNative.emitModule(plan(), options.copy(emitBitcode = false))
        assertTrue(valid.ir.contains("define i32 @sum"))
        assertEquals(null, valid.bitcode)
        assertEquals(null, valid.objectCode)
    }

    @Test
    fun `parallel requests own independent contexts modules and target machines`() {
        val major = requireNative()
        val executor = Executors.newFixedThreadPool(4)
        try {
            val tasks =
                (0 until 12).map { index ->
                    executor.submit<Boolean> {
                        val triple = if (index % 2 == 0) "x86_64-unknown-linux-gnu" else "aarch64-unknown-linux-gnu"
                        val artifact =
                            StructuredLlvmNative.emitModule(
                                plan().copy(moduleName = "module-$index"),
                                LlvmStructuredModuleEmissionOptions(
                                    major,
                                    LlvmTargetMachineOptions(triple),
                                    LlvmPassPipeline("default<O2>"),
                                    emitObjectCode = true,
                                ),
                            )
                        artifact.ir.contains(triple) && artifact.bitcode!!.isNotEmpty() && artifact.objectCode!!.isNotEmpty()
                    }
                }
            tasks.forEach { assertTrue(it.get(45, TimeUnit.SECONDS)) }
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `target DataLayout is installed before automatic stack alignment`() {
        val major = requireNative()
        val integer = PlanType(PlanTypeId(0), PlanTypeKind.INTEGER, 32)
        val wide = PlanType(PlanTypeId(1), PlanTypeKind.INTEGER, 128)
        val pointer = PlanType(PlanTypeId(2), PlanTypeKind.POINTER)
        val void = PlanType(PlanTypeId(3), PlanTypeKind.VOID)
        val block =
            PlanBlock(
                PlanBlockId(0),
                "entry",
                listOf(
                    PlanInstruction(PlanValueId(0), integer.id, PlanOpcode.INTEGER_CONSTANT, listOf(PlanOperand.SignedInteger(1))),
                    PlanInstruction(
                        PlanValueId(1),
                        pointer.id,
                        PlanOpcode.ALLOCA,
                        listOf(PlanOperand.Type(wide.id), PlanOperand.Value(PlanValueId(0)), PlanOperand.SignedInteger(0)),
                    ),
                    PlanInstruction(null, null, PlanOpcode.RETURN_VOID, emptyList()),
                ),
            )
        val allocation =
            LlvmModulePlan(
                moduleName = "stack-layout",
                targetTriple = "",
                dataLayout = "",
                types = listOf(integer, wide, pointer, void),
                functions =
                    listOf(PlanFunction("allocate", void.id, emptyList(), listOf(block))),
            )
        val artifacts =
            StructuredLlvmNative.emitModule(
                allocation,
                LlvmStructuredModuleEmissionOptions(major, LlvmTargetMachineOptions("aarch64-unknown-linux-gnu"), emitObjectCode = true),
            )
        val line = artifacts.ir.lineSequence().single { it.contains("alloca i128") }
        assertTrue(line.endsWith("align 16"), line)
    }

    @ParameterizedTest
    @EnumSource(LlvmCodeModel::class, names = ["DEFAULT", "JIT_DEFAULT", "SMALL", "KERNEL", "MEDIUM", "LARGE"])
    fun `X86 code models retain the requested target contract`(
        model: LlvmCodeModel,
        @TempDir dir: Path,
    ) {
        val major = requireNative()
        val artifacts =
            StructuredLlvmNative.emitModule(
                plan(),
                LlvmStructuredModuleEmissionOptions(
                    major,
                    LlvmTargetMachineOptions(
                        hostTriple,
                        relocationMode = LlvmRelocationMode.STATIC,
                        codeModel = model,
                    ),
                    LlvmPassPipeline("default<O2>"),
                    emitObjectCode = true,
                ),
            )
        val objectFile = dir.resolve("model.o")
        artifacts.writeObjectFile(objectFile)
        linkAndRun(dir, objectFile)
    }

    @ParameterizedTest
    @EnumSource(LlvmCodeModel::class, names = ["TINY", "SMALL", "LARGE"])
    fun `AArch64 ELF code models emit valid native objects`(
        model: LlvmCodeModel,
        @TempDir dir: Path,
    ) {
        val major = requireNative()
        val artifacts =
            StructuredLlvmNative.emitModule(
                plan(),
                LlvmStructuredModuleEmissionOptions(
                    major,
                    LlvmTargetMachineOptions(
                        "aarch64-unknown-linux-gnu",
                        relocationMode = LlvmRelocationMode.PIC,
                        codeModel = model,
                    ),
                    LlvmPassPipeline("default<O2>"),
                    emitObjectCode = true,
                ),
            )
        val objectFile = dir.resolve("aarch64.o")
        artifacts.writeObjectFile(objectFile)
        val readobj = Path.of(requireNotNull(System.getenv("CANGJIE_LLVM_JNI_TOOLCHAIN_HOME")), "bin").resolveLlvmExecutable("llvm-readobj")
        val info = run(dir, 0, readobj.toString(), "--file-headers", "--symbols", objectFile.toString())
        assertTrue(info.contains("elf64-littleaarch64") && info.contains("Name: sum"), info)
    }
}
