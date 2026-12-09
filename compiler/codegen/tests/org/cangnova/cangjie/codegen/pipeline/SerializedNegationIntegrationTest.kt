package org.cangnova.cangjie.codegen.pipeline

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.ChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirUnaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirUnaryOperator
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.serializer.ChirPackageCodec
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.codegen.api.ChirCodegenInput
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.nio.file.Files
import java.nio.file.Path

class SerializedNegationIntegrationTest {
    // 官方 UnaryExprDispatcher.cpp 的 HandleNegExpression：原生 NEG 按操作数类型选择 FNeg / Neg。
    @ParameterizedTest(name = "{0}, metadata omitted: {2}")
    @MethodSource("negationCases")
    fun `serialized native NEG lowers to floating or integer negation`(
        primitive: ChirPrimitiveType,
        llvmType: String,
        withoutOperationMetadata: Boolean,
    ) {
        val ir = generateNegation(primitive, withoutOperationMetadata)
        val instruction = if (primitive == ChirPrimitiveType.INT32) "sub i32 0," else "fneg $llvmType"
        assertTrue(ir.contains("%expr_result = $instruction %operand"), ir)
    }

    @ParameterizedTest(name = "LLVM19 {0}, metadata omitted: {2}")
    @MethodSource("negationCases")
    fun `LLVM19 executes decoded negation at O0 and O2 preserving signed zero`(
        primitive: ChirPrimitiveType,
        llvmType: String,
        withoutOperationMetadata: Boolean,
    ) {
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank(), "set LLVM_DIR to run LLVM19 execution regressions")
        val opt = Path.of(llvmDir, "bin", "opt")
        val lli = Path.of(llvmDir, "bin", "lli")
        listOf(opt, lli).forEach { tool ->
            assertTrue(Files.isExecutable(tool), "LLVM_DIR must contain executable opt and lli")
        }

        val ir = generateNegation(primitive, withoutOperationMetadata) + "\n" +
            if (primitive == ChirPrimitiveType.INT32) integerMain() else floatingMain(llvmType)
        val directory = Files.createTempDirectory("cangjie-serialized-negation-")
        val source = directory.resolve("O0.ll")
        val optimized = directory.resolve("O2.ll")
        try {
            Files.writeString(source, ir)
            runTool(opt, "-passes=verify", "-disable-output", source.toString())
            runTool(opt, "-passes=default<O2>", "-verify-each", "-S", source.toString(), "-o", optimized.toString())
            listOf(source, optimized).forEach { input ->
                runTool(lli, input.toString(), detail = "$primitive, metadata omitted: $withoutOperationMetadata (${input.fileName})\n$ir")
            }
        } finally {
            Files.deleteIfExists(source)
            Files.deleteIfExists(optimized)
            Files.deleteIfExists(directory)
        }
    }

    private fun floatingMain(type: String): String {
        val width = if (type == "float") 32 else 64
        val signBit = if (width == 32) Int.MIN_VALUE.toString() else Long.MIN_VALUE.toString()
        // 浮点相等无法区分正负零，必须检查 bitcast 后的符号位。
        return """
            define i32 @main() {
            entry:
              %positive_zero = call $type @negate($type 0.0)
              %negative_zero = call $type @negate($type -0.0)
              %positive_zero_bits = bitcast $type %positive_zero to i$width
              %negative_zero_bits = bitcast $type %negative_zero to i$width
              %positive_zero_ok = icmp eq i$width %positive_zero_bits, $signBit
              %negative_zero_ok = icmp eq i$width %negative_zero_bits, 0
              %positive = call $type @negate($type 3.5)
              %negative = call $type @negate($type -3.5)
              %positive_ok = fcmp oeq $type %positive, -3.5
              %negative_ok = fcmp oeq $type %negative, 3.5
              %zeros_ok = and i1 %positive_zero_ok, %negative_zero_ok
              %finite_ok = and i1 %positive_ok, %negative_ok
              %correct = and i1 %zeros_ok, %finite_ok
              %status = select i1 %correct, i32 0, i32 1
              ret i32 %status
            }
        """.trimIndent()
    }

    private fun integerMain(): String = """
        define i32 @main() {
        entry:
          %zero = call i32 @negate(i32 0)
          %positive = call i32 @negate(i32 7)
          %negative = call i32 @negate(i32 -7)
          %zero_ok = icmp eq i32 %zero, 0
          %positive_ok = icmp eq i32 %positive, -7
          %negative_ok = icmp eq i32 %negative, 7
          %finite_ok = and i1 %positive_ok, %negative_ok
          %correct = and i1 %zero_ok, %finite_ok
          %status = select i1 %correct, i32 0, i32 1
          ret i32 %status
        }
    """.trimIndent()

    private fun generateNegation(primitive: ChirPrimitiveType, withoutOperationMetadata: Boolean): String {
        val type = ChirResolvedTypeRef(primitive)
        val operator = if (primitive == ChirPrimitiveType.INT32) ChirUnaryOperator.INT_NEG else ChirUnaryOperator.FLOAT_NEG
        val parameter = DefaultChirVariableDeclaration(
            semanticId = ChirSemanticId("arg:operand"),
            name = "operand",
            type = type,
            mutable = false,
        )
        val expression = ChirUnaryExpression(
            semanticId = ChirSemanticId("expr:result"),
            operator = operator.canonicalName,
            operand = ChirParameterValue(parameter.semanticId, type, "operand", ChirSemanticId("fn:negate")),
            resultType = type,
        )
        val function = DefaultChirFunctionDeclaration(
            semanticId = ChirSemanticId("fn:negate"),
            name = "negate",
            returnType = type,
            parameters = listOf(parameter),
            blocks = listOf(
                ChirBlock(
                    semanticId = ChirSemanticId("block:entry"),
                    name = "entry",
                    expressions = listOf(expression),
                    terminator = ChirReturnTerminator(
                        semanticId = ChirSemanticId("term:return"),
                        returnValue = ChirLocalValue(expression.semanticId, type, "expr_result"),
                    ),
                ),
            ),
            entryBlockId = ChirSemanticId("block:entry"),
        )
        val chirPackage = ChirPackage(
            semanticId = ChirSemanticId("pkg:negation"),
            name = "negation",
            modules = listOf(ChirModule(ChirSemanticId("mod:negation"), "negation", listOf(function))),
        )
        // 两种有效操作都会序列化为原生 NEG；对照用例保留显式 neg / fneg metadata。
        val encoded = ChirPackageCodec.serialize(chirPackage)
        assertTrue(encoded.toString(Charsets.ISO_8859_1).contains(",op:${operator.canonicalName}"))
        val payload = if (withoutOperationMetadata) withoutOperatorMetadata(encoded, operator.canonicalName) else encoded
        if (withoutOperationMetadata) assertFalse(payload.toString(Charsets.ISO_8859_1).contains(",op:"))
        val decoded = ChirPackageCodec.deserialize(payload)
        val decodedFunction = decoded.modules.single().declarations.single() as ChirFunctionDeclaration
        val decodedBlock = decodedFunction.blocks.single()
        val decodedExpression = decodedBlock.expressions.single() as ChirUnaryExpression
        assertEquals(expression.semanticId, decodedExpression.semanticId)
        assertEquals(type, decodedExpression.resultType)
        assertEquals(type, decodedExpression.operand.type)
        assertEquals(parameter.semanticId, decodedExpression.operand.semanticId)
        assertEquals(expression.semanticId, (decodedBlock.terminator as ChirReturnTerminator).returnValue?.semanticId)
        if (!withoutOperationMetadata) assertEquals(operator.canonicalName, decodedExpression.operator)
        return DefaultChirToLlvmCodeGenerator().generate(
            ChirCodegenInput(
                chirPackage = decoded,
                options = CodegenOptions(
                    emitBitcode = false,
                    emitComments = false,
                    emitModuleHeader = false,
                    emitRuntimeDeclarations = false,
                ),
            ),
        ).modules.single().ir
    }

    // 沿用右移回归的移除方式：保持 FlatBuffer 长度、offset、NEG kind 和表达式 ID，只填充包 ID。
    private fun withoutOperatorMetadata(bytes: ByteArray, operator: String): ByteArray {
        val marker = ",op:$operator".encodeToByteArray()
        val index = (0..bytes.size - marker.size).single { offset ->
            marker.indices.all { i -> bytes[offset + i] == marker[i] }
        }
        val prefix = "pkg:negation|".encodeToByteArray()
        val pathStart = (0..index - prefix.size).single { offset ->
            prefix.indices.all { i -> bytes[offset + i] == prefix[i] }
        }
        bytes.copyInto(bytes, pathStart + marker.size, pathStart, index)
        bytes.fill('x'.code.toByte(), pathStart, pathStart + marker.size)
        return bytes
    }

    private fun runTool(tool: Path, vararg arguments: String, detail: String = ""): String {
        val process = ProcessBuilder(listOf(tool.toString()) + arguments).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        assertEquals(0, process.waitFor(), "$tool ${arguments.joinToString(" ")}\n$detail\n$output")
        return output
    }

    companion object {
        @JvmStatic
        fun negationCases(): List<Arguments> = listOf(
            ChirPrimitiveType.FLOAT32 to "float",
            ChirPrimitiveType.FLOAT64 to "double",
            ChirPrimitiveType.INT32 to "i32",
        ).flatMap { (primitive, llvmType) ->
            listOf(true, false).map { withoutOperationMetadata ->
                Arguments.of(primitive, llvmType, withoutOperationMetadata)
            }
        }
    }
}
