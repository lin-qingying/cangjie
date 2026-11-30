package org.cangnova.cangjie.llvm.jni

import org.cangnova.cangjie.llvm.api.LlvmContext
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlan
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
import org.cangnova.cangjie.llvm.api.plan.PlanBlock
import org.cangnova.cangjie.llvm.api.plan.PlanBlockId
import org.cangnova.cangjie.llvm.api.plan.PlanFunction
import org.cangnova.cangjie.llvm.api.plan.PlanInstruction
import org.cangnova.cangjie.llvm.api.plan.PlanOpcode
import org.cangnova.cangjie.llvm.api.plan.PlanOperand
import org.cangnova.cangjie.llvm.api.plan.PlanType
import org.cangnova.cangjie.llvm.api.plan.PlanTypeId
import org.cangnova.cangjie.llvm.api.plan.PlanTypeKind
import org.cangnova.cangjie.llvm.api.plan.PlanValueId
import org.cangnova.cangjie.llvm.api.LlvmCodeGenOptimizationLevel
import org.cangnova.cangjie.llvm.api.LlvmPassPipeline
import org.cangnova.cangjie.llvm.api.LlvmPassManagers
import org.cangnova.cangjie.llvm.api.LlvmTargetMachineOptions
import org.cangnova.cangjie.llvm.api.LlvmTargetMachines
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import java.nio.file.Files

/**
 * LLVM JNI 集成测试。
 */
class LlvmNativeIntegrationTest {
    companion object {
        /**
         * 启用 JNI 集成测试的环境变量。
         */
        private const val ENABLE_FLAG = "CANGJIE_LLVM_JNI_INTEGRATION"
        /**
         * 指定单个 JNI 动态库路径的环境变量。
         */
        private const val LIB_PATH_FLAG = "CANGJIE_LLVM_JNI_LIBRARY_PATH"
        /**
         * 指定 native home 的环境变量。
         */
        private const val NATIVE_HOME_FLAG = "CANGJIE_NATIVE_HOME"
        /**
         * 启用 JNI 集成测试的系统属性。
         */
        private const val ENABLE_PROP = "cangjie.llvm.jni.integration"
        /**
         * 指定 native home 的系统属性。
         */
        private const val NATIVE_HOME_PROP = "cangjie.native.home"

        /**
         * 根据环境变量或系统属性配置 JNI 原生库加载路径。
         */
        @JvmStatic
        @BeforeAll
        fun setupNativePath() {
            assumeTrue(
                System.getenv(ENABLE_FLAG).equals("true", ignoreCase = true)
                    || System.getProperty(ENABLE_PROP).equals("true", ignoreCase = true),
                "integration test disabled, set $ENABLE_FLAG=true or -D$ENABLE_PROP=true",
            )
            val libraryPath = System.getenv(LIB_PATH_FLAG).orEmpty()
            if (libraryPath.isNotBlank()) {
                System.setProperty("cangjie.llvm.native.library.path", libraryPath)
                return
            }

            val nativeHome = System.getenv(NATIVE_HOME_FLAG)
                ?: System.getProperty(NATIVE_HOME_PROP).orEmpty()
            assumeTrue(
                nativeHome.isNotBlank(),
                "missing $LIB_PATH_FLAG or $NATIVE_HOME_FLAG or -D$NATIVE_HOME_PROP",
            )
            System.setProperty(NATIVE_HOME_PROP, nativeHome)
        }
    }

    /**
     * 验证公开 LLVM API 绑定可以构造函数体并生成 bitcode。
     */
    @Test
    fun `can build function body through public llvm api binding`() {
        assertTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)
        LlvmNative.installBindings()

        LlvmContext().use { context ->
            val module = context.createModule("api_binding_module")
            val int32Type = context.int32Type
            val functionType = context.functionType(int32Type, emptyList())
            val function = module.addFunction("main", functionType)
            val entry = module.appendBasicBlock(function, "entry")

            context.createBuilder().use { builder ->
                builder.positionAtEnd(entry)
                builder.buildRet(context.constInt(int32Type, 42))
            }

            module.verifyFunction(function)
            module.verify()
            val ir = module.irText()
            assertTrue(ir.contains("define i32 @main()"), ir)
            assertTrue(ir.contains("ret i32 42"), ir)
            assertEquals("main", module.valueName(function))

            val bitcode = module.bitcodeBytes()
            assertFalse(bitcode.isEmpty())
        }
    }


    /**
     * 验证模块级结构化 JNI 协议直接通过 LLVM C++ IRBuilder 构建 Module。
     */
    @Test
    fun `can build module from structured plan without parsing llvm assembly`() {
        assertTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)
        val plan = LlvmModulePlan(
            moduleName = "structured_builder_module",
            targetTriple = "",
            dataLayout = "",
            types = listOf(PlanType(PlanTypeId(0), PlanTypeKind.INTEGER, 32)),
            functions = listOf(
                PlanFunction(
                    name = "main",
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

        val artifacts = LlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))
        assertEquals(2, artifacts.size)
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("define i32 @main()"), ir)
        assertTrue(ir.contains("add i32 20, 22"), ir)
        assertTrue(ir.contains("ret i32"), ir)
        assertTrue(artifacts[1].isNotEmpty())
    }

    /**
     * 验证公开目标机器 API 可以生成目标文件和目标文件字节。
     */
    @Test
    fun `can emit object file through public target machine binding`() {
        assertTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)
        LlvmNative.installBindings()
        LlvmTargetMachines.initializeAll()
        val targetTriple = LlvmTargetMachines.defaultTriple()
        assertTrue(targetTriple.isNotBlank())

        LlvmContext().use { context ->
            val module = context.createModule("object_emission_module")
            module.setTargetTriple(targetTriple)
            val int32Type = context.int32Type
            val function = module.addFunction("main", context.functionType(int32Type, emptyList()))
            val entry = module.appendBasicBlock(function, "entry")
            context.createBuilder().use { builder ->
                builder.positionAtEnd(entry)
                builder.buildRet(context.constInt(int32Type, 42))
            }
            module.verify()

            val output = Files.createTempFile("llvm-jni-object-", ".o")
            LlvmTargetMachines.create(LlvmTargetMachineOptions(targetTriple = targetTriple)).use { targetMachine ->
                targetMachine.emitObjectFile(module, output.toString())
                val objectBytes = targetMachine.emitObjectBytes(module)
                assertTrue(objectBytes.isNotEmpty())
            }

            assertTrue(Files.exists(output))
            assertTrue(Files.size(output) > 0)
        }
    }

    /**
     * 验证公开 pass manager API 可以运行模块 pass pipeline。
     */
    @Test
    fun `can run module pass pipeline through public llvm api binding`() {
        assertTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)
        LlvmNative.installBindings()

        LlvmContext().use { context ->
            val module = context.createModule("pass_pipeline_module")
            val int32Type = context.int32Type
            val function = module.addFunction("main", context.functionType(int32Type, emptyList()))
            val entry = module.appendBasicBlock(function, "entry")
            context.createBuilder().use { builder ->
                builder.positionAtEnd(entry)
                builder.buildRet(context.constInt(int32Type, 42))
            }

            module.verify()
            LlvmPassManagers.createModulePassManager(
                LlvmPassPipeline.defaultOptimization(LlvmCodeGenOptimizationLevel.LESS),
            ).use { passManager ->
                passManager.run(module)
            }
            module.verify()
            assertTrue(module.bitcodeBytes().isNotEmpty())
        }
    }

    /**
     * 验证直接 JNI 桥接可以创建并校验模块。
     */
    @Test
    fun `can create and verify module through JNI bridge`() {
        assertTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)
        var context = 0L
        var module = 0L
        try {
            context = LlvmNative.contextCreate()
            assertNotEquals(0L, context)

            module = LlvmNative.moduleCreateInContext("integration_test_module", context)
            assertNotEquals(0L, module)

            val int32Type = LlvmNative.intTypeInContext(context, 32)
            val fnType = LlvmNative.functionType(int32Type, longArrayOf(), false)
            val function = LlvmNative.moduleAddFunction(module, "main", fnType)
            assertNotEquals(0L, function)

            LlvmNative.moduleVerify(module)
            val ir = LlvmNative.modulePrintToString(module)
            assertTrue(ir.contains("@main"))

            val bitcode = LlvmNative.writeBitcodeToMemoryBuffer(module)
            assertFalse(bitcode.isEmpty())
            assertEquals("main", LlvmNative.valueGetName(function))
        } finally {
            if (module != 0L) {
                LlvmNative.moduleDispose(module)
            }
            if (context != 0L) {
                LlvmNative.contextDispose(context)
            }
        }
    }

    /**
     * 验证直接 JNI 桥接可以生成 LLVM IR 文件。
     */
    @Test
    fun `can generate llvm ir file through JNI bridge`() {
        assertTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)
        var context = 0L
        var module = 0L
        try {
            context = LlvmNative.contextCreate()
            assertNotEquals(0L, context)

            module = LlvmNative.moduleCreateInContext("ir_file_generation_module", context)
            assertNotEquals(0L, module)

            val int32Type = LlvmNative.intTypeInContext(context, 32)
            val fnType = LlvmNative.functionType(int32Type, longArrayOf(), false)
            LlvmNative.moduleAddFunction(module, "main", fnType)

            LlvmNative.moduleVerify(module)
            val ir = LlvmNative.modulePrintToString(module)
            val output = Files.createTempFile("llvm-jni-", ".ll")
            Files.writeString(output, ir)

            assertTrue(Files.exists(output))
            assertTrue(Files.size(output) > 0)
        } finally {
            if (module != 0L) {
                LlvmNative.moduleDispose(module)
            }
            if (context != 0L) {
                LlvmNative.contextDispose(context)
            }
        }
    }

    /**
     * 验证直接 JNI 桥接可以解析 LLVM assembly 并生成 bitcode。
     */
    @Test
    fun `can parse llvm assembly and emit bitcode`() {
        assertTrue(LlvmNative.isAvailable, LlvmNative.loadDiagnostics)
        var context = 0L
        var module = 0L
        try {
            context = LlvmNative.contextCreate()
            val llvmIr = """
                define i32 @main() {
                entry:
                  ret i32 42
                }
            """.trimIndent()
            module = LlvmNative.moduleParseAssemblyInContext("parse_test", llvmIr, context)
            assertNotEquals(0L, module)
            LlvmNative.moduleVerify(module)
            val bitcode = LlvmNative.writeBitcodeToMemoryBuffer(module)
            assertTrue(bitcode.size >= 4)
        } finally {
            if (module != 0L) {
                LlvmNative.moduleDispose(module)
            }
            if (context != 0L) {
                LlvmNative.contextDispose(context)
            }
        }
    }
}
{��֭��