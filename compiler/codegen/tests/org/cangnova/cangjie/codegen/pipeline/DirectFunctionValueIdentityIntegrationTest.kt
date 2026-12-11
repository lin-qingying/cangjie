package org.cangnova.cangjie.codegen.pipeline

import org.cangnova.cangjie.codegen.resolveLlvmExecutable

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirCallExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.type.ChirFunctionType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirFunctionValue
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

class DirectFunctionValueIdentityIntegrationTest {
    // 官方 CodeGen/Base/ApplyImpl.cpp 的 GenerateApply 用 cgMod | apply.GetCallee() 获取 CHIR 值身份。
    @ParameterizedTest(name = "direct callee display name: {0}")
    @ValueSource(strings = ["other", "undefined_alias", "target"])
    fun `direct call resolves the emitted function by semantic ID`(displayName: String) {
        val input = callsTargetInput(displayName)
        val plan = StructuredChirLowering(CGContext(input.chirPackage, input.options))
            .lower(input.chirPackage.modules.single())
        val targetIndex = plan.functions.indexOfFirst { it.name == "target" }
        val otherIndex = plan.functions.indexOfFirst { it.name == "other" }
        assertTrue(targetIndex >= 0, plan.functions.toString())
        assertTrue(otherIndex >= 0, plan.functions.toString())
        val main = plan.functions.single { it.name == "main" }
        val call = main.blocks.flatMap { it.instructions }.single { it.opcode == PlanOpcode.CALL }
        assertEquals(PlanOperand.Function(targetIndex), call.operands.first())
        assertTrue(targetIndex != otherIndex)
    }

    @ParameterizedTest(name = "LLVM O0/O2, direct callee display name: {0}")
    @ValueSource(strings = ["other", "undefined_alias", "target"])
    fun `LLVM calls the target at O0 and O2 regardless of display name`(displayName: String) {
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank(), "set LLVM_DIR to run LLVM execution regressions")
        val opt = Path.of(llvmDir, "bin").resolveLlvmExecutable("opt")
        val lli = Path.of(llvmDir, "bin").resolveLlvmExecutable("lli")
        assertTrue(Files.isExecutable(opt) && Files.isExecutable(lli), "LLVM_DIR must contain executable opt and lli")

        val ir = generateCallsTarget(displayName)
        val directory = Files.createTempDirectory("cangjie-direct-function-identity-")
        val source = directory.resolve("O0.ll")
        val optimized = directory.resolve("O2.ll")
        try {
            Files.writeString(source, ir)
            runTool(opt, "-passes=verify", "-disable-output", source.toString(), detail = ir)
            runTool(opt, "-passes=default<O2>", "-verify-each", "-S", source.toString(), "-o", optimized.toString(), detail = ir)
            // 目标返回 42，另一个实际定义返回 123；错误调用不能蒙混通过。
            assertAll(
                "direct callee display name: $displayName",
                { runTool(lli, "-O0", source.toString(), expectedExitCode = 42, detail = ir) },
                { runTool(lli, "-O2", optimized.toString(), expectedExitCode = 42, detail = ir) },
            )
        } finally {
            Files.deleteIfExists(source)
            Files.deleteIfExists(optimized)
            Files.deleteIfExists(directory)
        }
    }

    private fun generateCallsTarget(displayName: String): String =
        DefaultChirToLlvmCodeGenerator().generate(callsTargetInput(displayName)).modules.single().ir

    private fun callsTargetInput(displayName: String): ChirCodegenInput {
        val intType = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        fun constantFunction(name: String, result: Int): DefaultChirFunctionDeclaration = DefaultChirFunctionDeclaration(
            semanticId = ChirSemanticId("fn:$name"),
            name = name,
            returnType = intType,
            parameters = emptyList(),
            blocks = listOf(
                ChirBlock(
                    semanticId = ChirSemanticId("block:$name:entry"),
                    name = "entry",
                    expressions = emptyList(),
                    terminator = ChirReturnTerminator(
                        semanticId = ChirSemanticId("term:$name:return"),
                        returnValue = ChirConstantValue(ChirSemanticId("const:$name:return"), intType, ChirConstant.Integer(java.math.BigInteger.valueOf(result.toLong()))),
                    ),
                ),
            ),
            entryBlockId = ChirSemanticId("block:$name:entry"),
        )

        val target = constantFunction("target", 42)
        val other = constantFunction("other", 123)
        val call = ChirCallExpression(
            semanticId = ChirSemanticId("call_target"),
            callee = ChirFunctionValue(
                semanticId = target.semanticId,
                type = ChirResolvedTypeRef(ChirFunctionType(parameterTypes = emptyList(), returnType = intType)),
                name = displayName,
            ),
            arguments = emptyList(),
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
                    expressions = listOf(call),
                    terminator = ChirReturnTerminator(
                        semanticId = ChirSemanticId("term:main:return"),
                        returnValue = ChirLocalValue(call.semanticId, intType, "call_target"),
                    ),
                ),
            ),
            entryBlockId = ChirSemanticId("block:main:entry"),
        )
        return ChirCodegenInput(
                chirPackage = ChirPackage(
                    semanticId = ChirSemanticId("pkg:direct_identity"),
                    name = "direct_identity",
                    modules = listOf(ChirModule(ChirSemanticId("mod:direct_identity"), "direct_identity", listOf(other, main))),
                    // SINGLE_MODULE 将包级目标函数和普通模块函数实际发射到同一 LLVM module。
                    members = ChirPackageMembers(globalFunctions = listOf(target)),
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
