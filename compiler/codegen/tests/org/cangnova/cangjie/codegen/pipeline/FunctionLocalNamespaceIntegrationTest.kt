package org.cangnova.cangjie.codegen.pipeline

import org.cangnova.cangjie.codegen.resolveLlvmExecutable

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirCallExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.type.ChirFunctionType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirFunctionValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.codegen.api.ChirCodegenInput
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.junit.jupiter.api.Assertions.assertAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.nio.file.Files
import java.nio.file.Path

class FunctionLocalNamespaceIntegrationTest {
    // LLVM parameters, block labels and SSA results share one function-local namespace.
    @ParameterizedTest(name = "LLVM local namespace: {0}")
    @ValueSource(strings = ["parameter-result", "label-result", "sanitized-results", "natural-suffix", "control"])
    fun `distinct CHIR identities verify and execute at O0 and O2`(scenario: String) {
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank(), "set LLVM_DIR to run LLVM execution regressions")
        val opt = Path.of(llvmDir, "bin").resolveLlvmExecutable("opt")
        val lli = Path.of(llvmDir, "bin").resolveLlvmExecutable("lli")
        assertTrue(Files.isExecutable(opt) && Files.isExecutable(lli), "LLVM_DIR must contain executable opt and lli")

        val ir = generateModule(scenario)
        val directory = Files.createTempDirectory("cangjie-function-local-namespace-")
        val source = directory.resolve("O0.ll")
        val optimized = directory.resolve("O2.ll")
        val detail = "$scenario\n$ir"
        try {
            Files.writeString(source, ir)
            runTool(opt, "-passes=verify", "-disable-output", source.toString(), detail = detail)
            runTool(opt, "-passes=default<O2>", "-verify-each", "-S", source.toString(), "-o", optimized.toString(), detail = detail)
            // Both producers are used after their definitions: 42 + 123 = 165.
            assertAll(
                scenario,
                { runTool(lli, source.toString(), expectedExitCode = 165, detail = detail) },
                { runTool(lli, optimized.toString(), expectedExitCode = 165, detail = detail) },
            )
        } finally {
            Files.deleteIfExists(source)
            Files.deleteIfExists(optimized)
            Files.deleteIfExists(directory)
        }
    }

    private fun generateModule(scenario: String): String {
        val type = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val functionId = ChirSemanticId("fn:probe")
        val entryId = ChirSemanticId("block:probe:entry")
        val bodyId = ChirSemanticId("block:probe:body")
        val parameter = DefaultChirVariableDeclaration(
            semanticId = ChirSemanticId("arg:probe:input"),
            name = if (scenario == "parameter-result" || scenario == "natural-suffix") "expr_first" else "input",
            type = type,
            mutable = false,
        )
        fun constant(id: String, value: Int) = ChirConstantValue(ChirSemanticId(id), type, ChirConstant.Integer(java.math.BigInteger.valueOf(value.toLong())))
        fun local(id: ChirSemanticId) = ChirLocalValue(id, type, "display_alias")

        val first = ChirBinaryExpression(
            semanticId = ChirSemanticId("expr:first"),
            operator = "+",
            left = ChirParameterValue(parameter.semanticId, type, parameter.name, functionId),
            right = constant("const:twenty-five", 25),
            resultType = type,
        )
        val second = ChirBinaryExpression(
            // Distinct semantic IDs expr:first and expr/first both sanitize to expr_first.
            semanticId = ChirSemanticId(
                when (scenario) {
                    "sanitized-results" -> "expr/first"
                    "natural-suffix" -> "expr:first_1"
                    else -> "expr:second"
                },
            ),
            operator = "+",
            left = constant("const:hundred", 100),
            right = constant("const:twenty-three", 23),
            resultType = type,
        )
        val sum = ChirBinaryExpression(
            semanticId = ChirSemanticId("expr:sum"),
            operator = "+",
            left = local(first.semanticId),
            right = local(second.semanticId),
            resultType = type,
        )
        val probe = DefaultChirFunctionDeclaration(
            semanticId = functionId,
            name = "probe",
            returnType = type,
            parameters = listOf(parameter),
            blocks = listOf(
                ChirBlock(
                    semanticId = entryId,
                    name = "entry",
                    expressions = emptyList(),
                    terminator = ChirBranchTerminator(ChirSemanticId("term:probe:branch"), bodyId),
                ),
                ChirBlock(
                    semanticId = bodyId,
                    name = if (scenario == "label-result") "expr_first" else "body",
                    expressions = listOf(first, second, sum),
                    terminator = ChirReturnTerminator(ChirSemanticId("term:probe:return"), local(sum.semanticId)),
                ),
            ),
            entryBlockId = entryId,
        )
        val call = ChirCallExpression(
            semanticId = ChirSemanticId("expr:main:call"),
            callee = ChirFunctionValue(
                semanticId = functionId,
                type = ChirResolvedTypeRef(ChirFunctionType(parameterTypes = listOf(type), returnType = type)),
                name = "probe",
            ),
            arguments = listOf(constant("const:seventeen", 17)),
            resultType = type,
        )
        val mainEntryId = ChirSemanticId("block:main:entry")
        val main = DefaultChirFunctionDeclaration(
            semanticId = ChirSemanticId("fn:main"),
            name = "main",
            returnType = type,
            parameters = emptyList(),
            blocks = listOf(
                ChirBlock(
                    semanticId = mainEntryId,
                    name = "entry",
                    expressions = listOf(call),
                    terminator = ChirReturnTerminator(ChirSemanticId("term:main:return"), local(call.semanticId)),
                ),
            ),
            entryBlockId = mainEntryId,
        )
        return DefaultChirToLlvmCodeGenerator().generate(
            ChirCodegenInput(
                chirPackage = ChirPackage(
                    semanticId = ChirSemanticId("pkg:namespace"),
                    name = "namespace",
                    modules = listOf(ChirModule(ChirSemanticId("mod:namespace"), "namespace", listOf(probe, main))),
                ),
                options = CodegenOptions(
                    emitBitcode = false,
                ),
            ),
        ).modules.single().ir
    }

    private fun runTool(tool: Path, vararg arguments: String, expectedExitCode: Int = 0, detail: String) {
        val process = ProcessBuilder(listOf(tool.toString()) + arguments).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        assertEquals(expectedExitCode, process.waitFor(), "$tool ${arguments.joinToString(" ")}\n$detail\n$output")
    }
}
