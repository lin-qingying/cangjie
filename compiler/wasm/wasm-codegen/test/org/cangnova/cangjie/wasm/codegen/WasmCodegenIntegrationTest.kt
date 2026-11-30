package org.cangnova.cangjie.wasm.codegen

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirConditionalBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirThrowTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirBinaryOperator
import org.cangnova.cangjie.chir.core.expression.ChirMemoryExpression
import org.cangnova.cangjie.chir.core.expression.ChirMemoryOperation
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirRawArrayType
import org.cangnova.cangjie.chir.core.type.ChirRefType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirTupleType
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.wasm.codegen.api.DefaultWasmArtifactWriter
import org.cangnova.cangjie.wasm.codegen.api.WasmCodegenInput
import org.cangnova.cangjie.wasm.codegen.api.WasmCodegenOptions
import org.cangnova.cangjie.wasm.codegen.diagnostics.WasmCodegenException
import org.cangnova.cangjie.wasm.codegen.pipeline.DefaultChirToWasmCodeGenerator
import org.cangnova.cangjie.wasm.common.WasmTarget
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

class WasmCodegenIntegrationTest {
    private val int32 = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
    private val unit = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
    private val generator = DefaultChirToWasmCodeGenerator()

    @Test
    fun ignoresUnattachedUnterminatedBlock() {
        val main = constantMain()
        val openBlock =
            ChirBlock(
                ChirSemanticId("main:detached"),
                "detached",
                listOf(rawArrayAlloca()),
                terminator = null,
            )
        assertArrayEquals(generate(main).bytes, generate(main.copy(blocks = main.blocks + openBlock)).bytes)
    }

    @Test
    fun rejectsMissingEntryAndReachableUnterminatedBlock() {
        val main = constantMain()
        val missingEntry = assertThrows<WasmCodegenException> { generate(main.copy(entryBlockId = null)) }
        assertTrue("has no entry block" in missingEntry.message.orEmpty(), missingEntry.message)

        val target = ChirBlock(ChirSemanticId("main:open"), "open", emptyList(), terminator = null)
        val entry = main.blocks.single().copy(terminator = ChirBranchTerminator(ChirSemanticId("main:branch"), target.semanticId))
        val missingTerminator = assertThrows<WasmCodegenException> { generate(main.copy(blocks = listOf(entry, target))) }
        assertTrue("has no terminator" in missingTerminator.message.orEmpty(), missingTerminator.message)
    }

    @Test
    fun rejectsUnterminatedExceptionTarget() {
        val main = constantMain()
        val handler = ChirBlock(ChirSemanticId("main:handler"), "handler", emptyList(), terminator = null)
        val entry =
            main.blocks.single().copy(
                terminator =
                    ChirThrowTerminator(
                        ChirSemanticId("main:throw"),
                        intConstant("main:exception", "1"),
                        unwindTargetBlockId = handler.semanticId,
                    ),
            )
        val error = assertThrows<WasmCodegenException> { generate(main.copy(blocks = listOf(entry, handler))) }
        assertTrue("CHIR block main:handler has no terminator" in error.message.orEmpty(), error.message)
    }

    @Test
    fun rejectsUnsupportedPowerAndInlineRawArrayLayout() {
        val float64 = ChirResolvedTypeRef(ChirPrimitiveType.FLOAT64)
        val int64 = ChirResolvedTypeRef(ChirPrimitiveType.INT64)
        val power =
            ChirBinaryExpression(
                ChirSemanticId("main:pow"),
                ChirBinaryOperator.POWER.canonicalName,
                ChirConstantValue(ChirSemanticId("main:base"), float64, "2.0"),
                ChirConstantValue(ChirSemanticId("main:exponent"), int64, "3"),
                float64,
            )
        val powerFunction =
            constantMain().let { main ->
                main.copy(blocks = listOf(main.blocks.single().copy(expressions = listOf(power))))
            }
        val powerError = assertThrows<WasmCodegenException> { generate(powerFunction) }
        assertTrue("operator 'pow' has no Wasm Core lowering" in powerError.message.orEmpty(), powerError.message)

        val alloca = rawArrayAlloca()
        val allocaFunction =
            constantMain().let { main ->
                main.copy(blocks = listOf(main.blocks.single().copy(expressions = listOf(alloca))))
            }
        val layoutError = assertThrows<WasmCodegenException> { generate(allocaFunction) }
        assertTrue("has no fixed Wasm layout size" in layoutError.message.orEmpty(), layoutError.message)
    }

    @Test
    fun rejectsUnsupportedNamedMemoryOperations() {
        val main = constantMain()
        val tuple = ChirResolvedTypeRef(ChirTupleType(listOf(int32)))
        val reference = ChirResolvedTypeRef(ChirRefType(tuple, mutable = true))
        val parameter = DefaultChirVariableDeclaration(ChirSemanticId("main:ref"), "ref", reference, mutable = false)
        val address = ChirParameterValue(parameter.semanticId, reference, parameter.name, main.semanticId)
        val read =
            ChirMemoryExpression(
                ChirSemanticId("main:read"),
                ChirMemoryOperation.GET_ELEMENT_BY_NAME.canonicalName,
                address,
                resultType = int32,
                memberNames = listOf("field"),
            )
        val write =
            ChirMemoryExpression(
                ChirSemanticId("main:write"),
                ChirMemoryOperation.STORE_ELEMENT_BY_NAME.canonicalName,
                address,
                value = intConstant("main:value", "5"),
                resultType = unit,
                memberNames = listOf("field"),
            )
        for (expression in listOf(read, write)) {
            val function =
                main.copy(
                    parameters = listOf(parameter),
                    blocks = listOf(main.blocks.single().copy(expressions = listOf(expression))),
                )
            val error = assertThrows<WasmCodegenException> { generate(function) }
            assertTrue("memory operation '${expression.operation}' has no Wasm Core lowering" in error.message.orEmpty(), error.message)
        }
    }

    @Test
    fun executesCoreAndWasiArtifacts(
        @TempDir directory: Path,
    ) {
        val node = System.getProperty("cangjie.wasm.node")
        assumeTrue(node != null, "Set -Pcangjie.wasm.node to a Node.js executable to run emitted Wasm")
        val main = constantMain()
        val module = DefaultWasmArtifactWriter().write(generate(main, chooseFunction()), directory.resolve("core.wasm"))
        val wasi = DefaultWasmArtifactWriter().write(generate(main, target = WasmTarget.WASI), directory.resolve("wasi.wasm"))
        val script = directory.resolve("wasm-runtime.cjs")
        requireNotNull(javaClass.getResourceAsStream("/wasm-runtime.cjs")).use { Files.copy(it, script) }

        val output = directory.resolve("runtime.log")
        val process =
            ProcessBuilder(node, script.toString(), module.toString(), wasi.toString())
                .redirectErrorStream(true)
                .redirectOutput(output.toFile())
                .start()
        if (!process.waitFor(30, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            throw AssertionError("Wasm runtime smoke test timed out")
        }
        val runtimeLog = Files.readString(output)
        assertEquals(0, process.exitValue(), runtimeLog)
        println(runtimeLog.trim())
    }

    private fun constantMain(): DefaultChirFunctionDeclaration {
        val entry = returningBlock("main:entry", "42")
        return DefaultChirFunctionDeclaration(ChirSemanticId("fn:main"), "main", int32, emptyList(), listOf(entry), entry.semanticId)
    }

    private fun chooseFunction(): DefaultChirFunctionDeclaration {
        val functionId = ChirSemanticId("fn:choose")
        val bool = ChirResolvedTypeRef(ChirPrimitiveType.BOOL)
        val parameter = DefaultChirVariableDeclaration(ChirSemanticId("choose:flag"), "flag", bool, mutable = false)
        val yes = returningBlock("choose:yes", "7")
        val no = returningBlock("choose:no", "-3")
        val entry =
            ChirBlock(
                ChirSemanticId("choose:entry"),
                "entry",
                emptyList(),
                ChirConditionalBranchTerminator(
                    ChirSemanticId("choose:branch"),
                    ChirParameterValue(parameter.semanticId, bool, parameter.name, functionId),
                    yes.semanticId,
                    no.semanticId,
                ),
            )
        return DefaultChirFunctionDeclaration(functionId, "choose", int32, listOf(parameter), listOf(no, entry, yes), entry.semanticId)
    }

    private fun returningBlock(
        id: String,
        literal: String,
    ): ChirBlock =
        ChirBlock(
            ChirSemanticId(id),
            id,
            emptyList(),
            ChirReturnTerminator(ChirSemanticId("$id:return"), intConstant("$id:value", literal)),
        )

    private fun rawArrayAlloca(): ChirMemoryExpression {
        val array = ChirResolvedTypeRef(ChirRawArrayType(int32, dimensions = 2u))
        return ChirMemoryExpression(
            ChirSemanticId("main:alloca"),
            ChirMemoryOperation.ALLOCA.canonicalName,
            intConstant("main:size", "1"),
            resultType = ChirResolvedTypeRef(ChirRefType(array, mutable = true)),
        )
    }

    private fun intConstant(
        id: String,
        literal: String,
    ) = ChirConstantValue(ChirSemanticId(id), int32, literal)

    private fun generate(
        vararg functions: DefaultChirFunctionDeclaration,
        target: WasmTarget = WasmTarget.UNKNOWN_UNKNOWN,
    ) = generator.generate(
        WasmCodegenInput(
            ChirPackage(
                ChirSemanticId("pkg:wasm-integration"),
                "wasm_integration",
                listOf(ChirModule(ChirSemanticId("mod:wasm-integration"), "main", functions.toList())),
            ),
            WasmCodegenOptions(
                target = target,
                exportedFunctionNames = if (target == WasmTarget.UNKNOWN_UNKNOWN) functions.map { it.name }.toSet() else null,
            ),
        ),
    )
}
