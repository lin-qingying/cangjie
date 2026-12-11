package org.cangnova.cangjie.codegen.pipeline

import org.cangnova.cangjie.chir.core.value.ChirTypedConstant

import org.cangnova.cangjie.chir.core.value.ChirConstant

import org.cangnova.cangjie.codegen.resolveLlvmExecutable

import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirMemoryExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirRefType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.value.ChirGlobalValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.codegen.api.ChirCodegenInput
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.cangnova.cangjie.codegen.api.ModulePartitionMode
import org.cangnova.cangjie.codegen.context.CGContext
import org.cangnova.cangjie.codegen.structured.StructuredChirLowering
import org.cangnova.cangjie.llvm.api.plan.PlanOpcode
import org.cangnova.cangjie.llvm.api.plan.PlanOperand
import org.junit.jupiter.api.Assertions.assertAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.nio.file.Files
import java.nio.file.Path

class GlobalValueIdentityIntegrationTest {
    // 官方 CodeGen/Base/ExprDispatcher/MemoryExprDispatcher.cpp 的 HandleLoadExpr 用 cgMod | load.GetLocation() 获取 CHIR 值身份。
    @ParameterizedTest(name = "global load display name: {0}")
    @ValueSource(strings = ["other", "undefined_alias", "target"])
    fun `global load resolves the emitted global variable by semantic ID`(displayName: String) {
        val input = loadsTargetInput(displayName)
        val plan = StructuredChirLowering(CGContext(input.chirPackage, input.options))
            .lower(input.chirPackage.modules.single())
        val targetIndex = plan.globals.indexOfFirst { it.name == "target" }
        val otherIndex = plan.globals.indexOfFirst { it.name == "other" }
        assertTrue(targetIndex >= 0, plan.globals.toString())
        assertTrue(otherIndex >= 0, plan.globals.toString())
        val main = plan.functions.single { it.name == "main" }
        val instructions = main.blocks.flatMap { it.instructions }
        val globalAddress = instructions.single { it.opcode == PlanOpcode.GLOBAL_ADDRESS }
        assertEquals(PlanOperand.Global(targetIndex), globalAddress.operands.single())
        val load = instructions.single { it.opcode == PlanOpcode.LOAD }
        assertEquals(PlanOperand.Value(checkNotNull(globalAddress.result)), load.operands.first())
        assertTrue(targetIndex != otherIndex)
    }

    @ParameterizedTest(name = "LLVM O0/O2, global load display name: {0}")
    @ValueSource(strings = ["other", "undefined_alias", "target"])
    fun `LLVM loads the target global at O0 and O2 regardless of display name`(displayName: String) {
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank(), "set LLVM_DIR to run LLVM execution regressions")
        val opt = Path.of(llvmDir, "bin").resolveLlvmExecutable("opt")
        val lli = Path.of(llvmDir, "bin").resolveLlvmExecutable("lli")
        assertTrue(Files.isExecutable(opt) && Files.isExecutable(lli), "LLVM_DIR must contain executable opt and lli")

        val ir = generateLoadsTarget(displayName)
        val directory = Files.createTempDirectory("cangjie-global-value-identity-")
        val source = directory.resolve("O0.ll")
        val optimized = directory.resolve("O2.ll")
        try {
            Files.writeString(source, ir)
            runTool(opt, "-passes=verify", "-disable-output", source.toString(), detail = ir)
            runTool(opt, "-passes=default<O2>", "-verify-each", "-S", source.toString(), "-o", optimized.toString(), detail = ir)
            // 目标全局变量初始化为 42，另一个实际定义初始化为 123；错误读取不能蒙混通过。
            assertAll(
                "global load display name: $displayName",
                { runTool(lli, "-O0", source.toString(), expectedExitCode = 42, detail = ir) },
                { runTool(lli, "-O2", optimized.toString(), expectedExitCode = 42, detail = ir) },
            )
        } finally {
            Files.deleteIfExists(source)
            Files.deleteIfExists(optimized)
            Files.deleteIfExists(directory)
        }
    }

    private fun generateLoadsTarget(displayName: String): String =
        DefaultChirToLlvmCodeGenerator().generate(loadsTargetInput(displayName)).modules.single().ir

    private fun loadsTargetInput(displayName: String): ChirCodegenInput {
        val intType = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val intRefType = ChirResolvedTypeRef(ChirRefType(intType, mutable = true))
        fun globalVariable(name: String, initialValue: Int): DefaultChirVariableDeclaration = DefaultChirVariableDeclaration(
            semanticId = ChirSemanticId("global:$name"),
            name = name,
            type = intType,
            mutable = true,
            initializer = ChirTypedConstant(intType, ChirConstant.Integer(java.math.BigInteger.valueOf(initialValue.toLong()))),
        )

        val target = globalVariable("target", 42)
        val other = globalVariable("other", 123)
        val load = ChirMemoryExpression(
            semanticId = ChirSemanticId("load_target"),
            operation = "load",
            address = ChirGlobalValue(
                semanticId = target.semanticId,
                type = intRefType,
                name = displayName,
            ),
            resultType = intType,
        )
        val main = DefaultChirFunctionDeclaration(
            semanticId = ChirSemanticId("fn:main"),
            name = "main",
            returnType = intType,
            parameters = emptyList(),
            blocks = listOf(
                ChirBlock(
                    semanticId = ChirSemanticId("block:main:entry"),
                    name = "entry",
                    expressions = listOf(load),
                    terminator = ChirReturnTerminator(
                        semanticId = ChirSemanticId("term:main:return"),
                        returnValue = ChirLocalValue(load.semanticId, intType, "load_target"),
                    ),
                ),
            ),
            entryBlockId = ChirSemanticId("block:main:entry"),
        )
        return ChirCodegenInput(
                chirPackage = ChirPackage(
                    semanticId = ChirSemanticId("pkg:global_identity"),
                    name = "global_identity",
                    modules = listOf(ChirModule(ChirSemanticId("mod:global_identity"), "global_identity", listOf(main))),
                    // SINGLE_MODULE 将包级全局变量和 main 函数实际发射到同一 LLVM module。
                    members = ChirPackageMembers(globalVariables = listOf(target, other)),
                ),
                options = CodegenOptions(
                    partitionMode = ModulePartitionMode.SINGLE_MODULE,
                    emitBitcode = false,
                ),
            )
    }

    private fun runTool(tool: Path, vararg arguments: String, expectedExitCode: Int = 0, detail: String = "") {
        val process = ProcessBuilder(listOf(tool.toString()) + arguments).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        assertEquals(expectedExitCode, process.waitFor(), "$tool ${arguments.joinToString(" ")}\n$detail\n$output")
    }
}
