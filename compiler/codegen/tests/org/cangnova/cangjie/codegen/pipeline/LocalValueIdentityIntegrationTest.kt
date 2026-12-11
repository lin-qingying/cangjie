package org.cangnova.cangjie.codegen.pipeline

import org.cangnova.cangjie.codegen.resolveLlvmExecutable

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.codegen.api.ChirCodegenInput
import org.cangnova.cangjie.codegen.api.CodegenOptions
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

class LocalValueIdentityIntegrationTest {
    // 官方 TerminatorExprDispatcher.cpp 通过 cgMod | ret 按 CHIR value 身份获取返回值。
    @ParameterizedTest(name = "return display name: {0}")
    @ValueSource(strings = ["expr_second", "undefined_alias", "expr_first"])
    fun `return operand resolves its producer by semantic ID`(displayName: String) {
        val input = returnsFirstInput(displayName)
        val plan = StructuredChirLowering(CGContext(input.chirPackage, input.options))
            .lower(input.chirPackage.modules.single())
        val main = plan.functions.single { it.name == "main" }
        val instructions = main.blocks.flatMap { it.instructions }
        val additions = instructions.filter { it.opcode == PlanOpcode.ADD }
        assertEquals(2, additions.size)
        val returned = instructions.single { it.opcode == PlanOpcode.RETURN }
        assertEquals(PlanOperand.Value(checkNotNull(additions.first().result)), returned.operands.single())
    }

    @ParameterizedTest(name = "LLVM O0/O2, return display name: {0}")
    @ValueSource(strings = ["expr_second", "undefined_alias", "expr_first"])
    fun `LLVM returns the first producer at O0 and O2 regardless of display name`(displayName: String) {
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank(), "set LLVM_DIR to run LLVM execution regressions")
        val opt = Path.of(llvmDir, "bin").resolveLlvmExecutable("opt")
        val lli = Path.of(llvmDir, "bin").resolveLlvmExecutable("lli")
        assertTrue(Files.isExecutable(opt) && Files.isExecutable(lli), "LLVM_DIR must contain executable opt and lli")

        val ir = generateReturnsFirst(displayName)
        val directory = Files.createTempDirectory("cangjie-local-value-identity-")
        val source = directory.resolve("O0.ll")
        val optimized = directory.resolve("O2.ll")
        try {
            Files.writeString(source, ir)
            runTool(opt, "-passes=verify", "-disable-output", source.toString(), detail = ir)
            runTool(opt, "-passes=default<O2>", "-verify-each", "-S", source.toString(), "-o", optimized.toString(), detail = ir)
            // 两个定义分别为 42 和 123，均可作为进程退出码，避免错误引用仍返回成功。
            assertAll(
                "return display name: $displayName",
                { runTool(lli, source.toString(), expectedExitCode = 42, detail = ir) },
                { runTool(lli, optimized.toString(), expectedExitCode = 42, detail = ir) },
            )
        } finally {
            Files.deleteIfExists(source)
            Files.deleteIfExists(optimized)
            Files.deleteIfExists(directory)
        }
    }

    private fun generateReturnsFirst(displayName: String): String =
        DefaultChirToLlvmCodeGenerator().generate(returnsFirstInput(displayName)).modules.single().ir

    private fun returnsFirstInput(displayName: String): ChirCodegenInput {
        val type = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        fun add(name: String, left: Int, right: Int): ChirBinaryExpression = ChirBinaryExpression(
            semanticId = ChirSemanticId("expr:$name"),
            operator = "+",
            left = ChirConstantValue(ChirSemanticId("const:$name:left"), type, ChirConstant.Integer(java.math.BigInteger.valueOf(left.toLong()))),
            right = ChirConstantValue(ChirSemanticId("const:$name:right"), type, ChirConstant.Integer(java.math.BigInteger.valueOf(right.toLong()))),
            resultType = type,
        )

        val first = add("first", 17, 25)
        val second = add("second", 100, 23)
        val function = DefaultChirFunctionDeclaration(
            semanticId = ChirSemanticId("fn:main"),
            name = "main",
            returnType = type,
            parameters = emptyList(),
            blocks = listOf(
                ChirBlock(
                    semanticId = ChirSemanticId("block:entry"),
                    name = "entry",
                    expressions = listOf(first, second),
                    terminator = ChirReturnTerminator(
                        semanticId = ChirSemanticId("term:return"),
                        returnValue = ChirLocalValue(first.semanticId, type, displayName),
                    ),
                ),
            ),
            entryBlockId = ChirSemanticId("block:entry"),
        )
        return ChirCodegenInput(
                chirPackage = ChirPackage(
                    semanticId = ChirSemanticId("pkg:identity"),
                    name = "identity",
                    modules = listOf(ChirModule(ChirSemanticId("mod:identity"), "identity", listOf(function))),
                ),
                options = CodegenOptions(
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
