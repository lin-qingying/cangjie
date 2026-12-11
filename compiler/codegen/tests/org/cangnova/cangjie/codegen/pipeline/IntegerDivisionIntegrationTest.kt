package org.cangnova.cangjie.codegen.pipeline

import org.cangnova.cangjie.codegen.resolveLlvmExecutable

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.serializer.ChirPackageCodec
import org.cangnova.cangjie.chir.core.serializer.DefaultOfficialStdxChirPackageImporter
import org.cangnova.cangjie.chir.core.serializer.OfficialStdxChirSemanticPackageDecoder
import org.cangnova.cangjie.chir.core.serializer.ChirSerializationException
import org.junit.jupiter.api.Assertions.assertThrows
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.codegen.api.ChirCodegenInput
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.math.BigInteger
import java.nio.file.Files
import java.nio.file.Path

class IntegerDivisionIntegrationTest {
    @Test
    fun `Stdx refuses a right shift whose opcode contradicts its operand signedness`() {
        assertThrows(ChirSerializationException::class.java) {
            generateArithmetic(ChirPrimitiveType.UINT8, "ashr", withoutOperationMetadata = false)
        }
        assertThrows(ChirSerializationException::class.java) {
            generateArithmetic(ChirPrimitiveType.INT8, "lshr", withoutOperationMetadata = false)
        }
    }

    // 官方 02b59bc7：GenerateArithmeticOperation / GenerateDivLikeCheck 按 IntType::IsSigned 选择 div/rem。
    @ParameterizedTest(name = "{0} {2}")
    @MethodSource("integerCases")
    fun `division and remainder preserve CHIR integer signedness`(
        primitive: ChirPrimitiveType,
        width: Int,
        operator: String,
        mnemonic: String,
    ) {
        val ir = generateArithmetic(primitive, operator)
        if (mnemonic == "srem") {
            assertTrue(Regex("srem i$width %left, %[^,\\s]+").containsMatchIn(ir), ir)
            assertTrue(ir.contains("icmp eq i$width %right, -1"), ir)
            assertTrue(ir.contains(", i$width 1, i$width %right"), ir)
        } else {
            assertTrue(ir.contains(" = $mnemonic i$width %left, %right"), ir)
        }
    }

    @Test
    fun `floating division and remainder keep floating instructions`() {
        listOf(ChirPrimitiveType.FLOAT32 to "float", ChirPrimitiveType.FLOAT64 to "double").forEach { (primitive, type) ->
            operators.forEach { (operator, isDivision) ->
                val ir = generateArithmetic(primitive, operator)
                val mnemonic = if (isDivision) "fdiv" else "frem"
                assertTrue(ir.contains(" = $mnemonic $type %left, %right"), ir)
            }
        }
    }

    @Test
    fun `LLVM executes integer boundary cases before and after optimization`() {
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank(), "set LLVM_DIR to run LLVM execution regressions")
        val opt = Path.of(llvmDir, "bin").resolveLlvmExecutable("opt")
        val lli = Path.of(llvmDir, "bin").resolveLlvmExecutable("lli")
        assertTrue(Files.isExecutable(opt) && Files.isExecutable(lli), "LLVM_DIR must contain opt and lli")
        val directory = Files.createTempDirectory("cangjie-integer-division-")
        try {
            integerTypes.forEach { (primitive, width, unsigned) ->
                operators.forEach { (operator, isDivision) ->
                    val left = if (unsigned) BigInteger.ONE.shiftLeft(width).subtract(BigInteger.ONE) else BigInteger.valueOf(-7)
                    val right = BigInteger.TWO
                    val expected = if (isDivision) left.divide(right) else left.remainder(right)
                    val ir = generateArithmetic(primitive, operator) + "\n" + """
                        define i32 @main() {
                        entry:
                          %actual = call i$width @arithmetic(i$width $left, i$width $right)
                          %correct = icmp eq i$width %actual, $expected
                          %status = select i1 %correct, i32 0, i32 1
                          ret i32 %status
                        }
                    """.trimIndent()
                    val source = directory.resolve("input.ll")
                    val optimized = directory.resolve("optimized.ll")
                    Files.writeString(source, ir)
                    runTool(opt, "-passes=verify", "-disable-output", source.toString())
                    runTool(opt, "-passes=default<O2>", "-S", source.toString(), "-o", optimized.toString())
                    listOf(source, optimized).forEach { input ->
                        runTool(lli, input.toString(), detail = "$primitive $left $operator $right must equal $expected (${input.fileName})\n$ir")
                    }
                }
            }
        } finally {
            Files.deleteIfExists(directory.resolve("input.ll"))
            Files.deleteIfExists(directory.resolve("optimized.ll"))
            Files.deleteIfExists(directory)
        }
    }

    @Test
    fun `signed minimum remainder uses a defined LLVM operation`() {
        integerTypes.filterNot { it.third }.forEach { (primitive, width, _) ->
            val ir = generateArithmetic(primitive, "%")
            assertTrue(!ir.contains("srem i$width %left, %right"), ir)
        }
    }

    @Test
    fun `signed minimum remainder by negative one is zero with and without optimization`() {
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank(), "set LLVM_DIR to run LLVM execution regressions")
        val opt = Path.of(llvmDir, "bin").resolveLlvmExecutable("opt")
        val lli = Path.of(llvmDir, "bin").resolveLlvmExecutable("lli")
        assertTrue(Files.isExecutable(opt) && Files.isExecutable(lli), "LLVM_DIR must contain opt and lli")
        val directory = Files.createTempDirectory("cangjie-signed-remainder-")
        val source = directory.resolve("input.ll")
        val optimized = directory.resolve("optimized.ll")
        try {
            integerTypes.filterNot { it.third }.forEach { (primitive, width, _) ->
                val minimum = BigInteger.ONE.shiftLeft(width - 1).negate()
                val ir = generateArithmetic(primitive, "%") + "\n" + """
                    define i32 @main() {
                    entry:
                      %actual = call i$width @arithmetic(i$width $minimum, i$width -1)
                      %correct = icmp eq i$width %actual, 0
                      %status = select i1 %correct, i32 0, i32 1
                      ret i32 %status
                    }
                """.trimIndent()
                Files.writeString(source, ir)
                runTool(opt, "-passes=default<O2>", "-S", source.toString(), "-o", optimized.toString())
                listOf(source, optimized).forEach { input ->
                    runTool(lli, input.toString(), detail = "$primitive $minimum % -1 must equal 0 (${input.fileName})\n$ir")
                }
            }
        } finally {
            Files.deleteIfExists(source)
            Files.deleteIfExists(optimized)
            Files.deleteIfExists(directory)
        }
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("relationalCases")
    fun `generic integer comparisons preserve CHIR operand signedness`(
        primitive: ChirPrimitiveType,
        operator: String,
        predicate: String,
    ) {
        val ir = generateArithmetic(primitive, operator, ChirPrimitiveType.BOOL)
        assertTrue(ir.contains(" = icmp $predicate i8 %left, %right"), ir)
    }

    @Test
    fun `LLVM compares unsigned high bit values before and after optimization`() {
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank(), "set LLVM_DIR to run LLVM execution regressions")
        val opt = Path.of(llvmDir, "bin").resolveLlvmExecutable("opt")
        val lli = Path.of(llvmDir, "bin").resolveLlvmExecutable("lli")
        assertTrue(Files.isExecutable(opt) && Files.isExecutable(lli), "LLVM_DIR must contain opt and lli")
        val directory = Files.createTempDirectory("cangjie-unsigned-comparison-")
        val source = directory.resolve("input.ll")
        val optimized = directory.resolve("optimized.ll")
        try {
            for ((operator, highBitResult, equalResult) in comparisonResults) {
                val ir = generateArithmetic(ChirPrimitiveType.UINT8, operator, ChirPrimitiveType.BOOL)
                Files.writeString(source, ir + "\n" + """
                    define i32 @main() {
                    entry:
                      %ordering = call i1 @arithmetic(i8 255, i8 1)
                      %equal = call i1 @arithmetic(i8 255, i8 255)
                      %ordering_ok = icmp eq i1 %ordering, $highBitResult
                      %equal_ok = icmp eq i1 %equal, $equalResult
                      %correct = and i1 %ordering_ok, %equal_ok
                      %status = select i1 %correct, i32 0, i32 1
                      ret i32 %status
                    }
                """.trimIndent())
                runTool(opt, "-passes=default<O2>", "-S", source.toString(), "-o", optimized.toString())
                listOf(source, optimized).forEach { input ->
                    runTool(lli, input.toString(), detail = "UInt8 comparison $operator (${input.fileName})\n$ir")
                }
            }
        } finally {
            Files.deleteIfExists(source)
            Files.deleteIfExists(optimized)
            Files.deleteIfExists(directory)
        }
    }


    // Official compiler 02b59bc7, LogicalOpImpl.cpp: NOTEQUAL uses FCmpUNE.
    @ParameterizedTest(name = "{0} {2}")
    @MethodSource("floatingComparisonCases")
    fun `floating comparisons match the official LLVM predicates`(
        primitive: ChirPrimitiveType,
        type: String,
        operator: String,
        predicate: String,
    ) {
        val ir = generateArithmetic(primitive, operator, ChirPrimitiveType.BOOL)
        assertTrue(ir.contains(" = fcmp $predicate $type %left, %right"), ir)
    }

    @ParameterizedTest(name = "LLVM {0} {2}")
    @MethodSource("floatingComparisonCases")
    fun `LLVM floating equality and inequality handle NaN before and after optimization`(
        primitive: ChirPrimitiveType,
        type: String,
        operator: String,
        predicate: String,
    ) {
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank(), "set LLVM_DIR to run LLVM execution regressions")
        val opt = Path.of(llvmDir, "bin").resolveLlvmExecutable("opt")
        val lli = Path.of(llvmDir, "bin").resolveLlvmExecutable("lli")
        assertTrue(Files.isExecutable(opt) && Files.isExecutable(lli), "LLVM_DIR must contain opt and lli")
        val directory = Files.createTempDirectory("cangjie-floating-comparison-")
        val source = directory.resolve("input.ll")
        val optimized = directory.resolve("optimized.ll")
        val unequal = predicate == "une"
        val ir = generateArithmetic(primitive, operator, ChirPrimitiveType.BOOL)
        try {
            Files.writeString(source, ir + "\n" + """
                define i32 @main() {
                entry:
                  %nan_left = call i1 @arithmetic($type 0x7FF8000000000000, $type 1.0)
                  %nan_right = call i1 @arithmetic($type 1.0, $type 0x7FF8000000000000)
                  %nan_both = call i1 @arithmetic($type 0x7FF8000000000000, $type 0x7FF8000000000000)
                  %equal = call i1 @arithmetic($type 1.0, $type 1.0)
                  %different = call i1 @arithmetic($type 1.0, $type 2.0)
                  %left_ok = icmp eq i1 %nan_left, $unequal
                  %right_ok = icmp eq i1 %nan_right, $unequal
                  %both_ok = icmp eq i1 %nan_both, $unequal
                  %equal_ok = icmp eq i1 %equal, ${!unequal}
                  %different_ok = icmp eq i1 %different, $unequal
                  %one_nan_ok = and i1 %left_ok, %right_ok
                  %all_nan_ok = and i1 %one_nan_ok, %both_ok
                  %finite_ok = and i1 %equal_ok, %different_ok
                  %correct = and i1 %all_nan_ok, %finite_ok
                  %status = select i1 %correct, i32 0, i32 1
                  ret i32 %status
                }
            """.trimIndent())
            runTool(opt, "-passes=verify", "-disable-output", source.toString())
            runTool(opt, "-passes=default<O2>", "-S", source.toString(), "-o", optimized.toString())
            listOf(source, optimized).forEach { input ->
                runTool(lli, input.toString(), detail = "$primitive $operator ($predicate, ${input.fileName})\n$ir")
            }
        } finally {
            Files.deleteIfExists(source)
            Files.deleteIfExists(optimized)
            Files.deleteIfExists(directory)
        }
    }


    @ParameterizedTest(name = "{0}, codec identity metadata omitted: {1}, expected {3}")
    @MethodSource("serializedShiftCases")
    fun `serialized right shifts preserve intended signedness`(
        primitive: ChirPrimitiveType,
        withoutOperationMetadata: Boolean,
        operator: String,
        mnemonic: String,
        expected: Int,
    ) {
        val ir = generateArithmetic(primitive, operator, withoutOperationMetadata = withoutOperationMetadata)
        assertTrue(ir.contains("$mnemonic i8"), "$expected: $ir")
    }

    @ParameterizedTest(name = "LLVM {0}, codec identity metadata omitted: {1}, expected {3}")
    @MethodSource("serializedShiftCases")
    fun `LLVM executes right shifts decoded from CHIR before and after optimization`(
        primitive: ChirPrimitiveType,
        withoutOperationMetadata: Boolean,
        operator: String,
        mnemonic: String,
        expected: Int,
    ) {
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank(), "set LLVM_DIR to run LLVM execution regressions")
        val opt = Path.of(llvmDir, "bin").resolveLlvmExecutable("opt")
        val lli = Path.of(llvmDir, "bin").resolveLlvmExecutable("lli")
        assertTrue(Files.isExecutable(opt) && Files.isExecutable(lli), "LLVM_DIR must contain opt and lli")
        val directory = Files.createTempDirectory("cangjie-serialized-shift-")
        val source = directory.resolve("input.ll")
        val optimized = directory.resolve("optimized.ll")
        val ir = generateArithmetic(primitive, operator, withoutOperationMetadata = withoutOperationMetadata)
        try {
            Files.writeString(source, ir + "\n" + """
                define i32 @main() {
                entry:
                  %actual = call i8 @arithmetic(i8 128, i64 1)
                  %correct = icmp eq i8 %actual, $expected
                  %status = select i1 %correct, i32 0, i32 1
                  ret i32 %status
                }
            """.trimIndent())
            runTool(opt, "-passes=verify", "-disable-output", source.toString())
            runTool(opt, "-passes=default<O2>", "-S", source.toString(), "-o", optimized.toString())
            listOf(source, optimized).forEach { input ->
                runTool(lli, input.toString(), detail = "$primitive must shift with $mnemonic to $expected (${input.fileName})\n$ir")
            }
        } finally {
            Files.deleteIfExists(source)
            Files.deleteIfExists(optimized)
            Files.deleteIfExists(directory)
        }
    }

    private fun runTool(tool: Path, vararg arguments: String, detail: String = "") {
        val process = ProcessBuilder(listOf(tool.toString()) + arguments).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        assertEquals(0, process.waitFor(), "$tool ${arguments.joinToString(" ")}\n$detail\n$output")
    }

    private fun generateArithmetic(
        primitive: ChirPrimitiveType,
        operator: String,
        resultPrimitive: ChirPrimitiveType = primitive,
        withoutOperationMetadata: Boolean? = null,
    ): String {
        val type = ChirResolvedTypeRef(primitive)
        val resultType = ChirResolvedTypeRef(resultPrimitive)
        val shift = operator in setOf("shl", "ashr", "lshr", "<<", ">>")
        val rightType = if (shift) ChirResolvedTypeRef(ChirPrimitiveType.INT64) else type
        val parameters = listOf("left", "right").map { name ->
            DefaultChirVariableDeclaration(
                semanticId = ChirSemanticId("arg:$name"),
                name = name,
                type = if (name == "right") rightType else type,
                mutable = false,
            )
        }
        val expression = ChirBinaryExpression(
            semanticId = ChirSemanticId("expr:result"),
            operator = operator,
            left = ChirParameterValue(parameters[0].semanticId, type, "left", ChirSemanticId("fn:arithmetic")),
            right = ChirParameterValue(parameters[1].semanticId, rightType, "right", ChirSemanticId("fn:arithmetic")),
            resultType = resultType,
        )
        val function = DefaultChirFunctionDeclaration(
            semanticId = ChirSemanticId("fn:arithmetic"),
            name = "arithmetic",
            returnType = resultType,
            parameters = parameters,
            blocks = listOf(
                ChirBlock(
                    semanticId = ChirSemanticId("block:entry"),
                    name = "entry",
                    expressions = listOf(expression),
                    terminator = ChirReturnTerminator(
                        semanticId = ChirSemanticId("term:return"),
                        returnValue = ChirLocalValue(expression.semanticId, resultType, "expr_result"),
                    ),
                ),
            ),
            entryBlockId = ChirSemanticId("block:entry"),
        )
        val input = ChirCodegenInput(
            chirPackage = ChirPackage(
                semanticId = ChirSemanticId("pkg:division"),
                name = "division",
                modules = listOf(ChirModule(ChirSemanticId("mod:division"), "division", listOf(function))),
            ),
            options = CodegenOptions(
                emitBitcode = false,
            ),
        )
        val codegenInput = if (withoutOperationMetadata == null) {
            input
        } else {
            val encoded = ChirPackageCodec.serialize(input.chirPackage)
            val decoded = if (withoutOperationMetadata) {
                DefaultOfficialStdxChirPackageImporter().importPackage(
                    OfficialStdxChirSemanticPackageDecoder.decode(encoded), input.chirPackage.semanticId,
                )
            } else {
                ChirPackageCodec.deserialize(encoded)
            }
            input.copy(chirPackage = decoded)
        }
        return DefaultChirToLlvmCodeGenerator().generate(codegenInput).modules.single().ir
    }

    companion object {
        private val integerTypes = listOf(
            Triple(ChirPrimitiveType.UINT8, 8, true),
            Triple(ChirPrimitiveType.UINT16, 16, true),
            Triple(ChirPrimitiveType.UINT32, 32, true),
            Triple(ChirPrimitiveType.UINT64, 64, true),
            Triple(ChirPrimitiveType.UINT_NATIVE, 64, true),
            Triple(ChirPrimitiveType.INT8, 8, false),
            Triple(ChirPrimitiveType.INT16, 16, false),
            Triple(ChirPrimitiveType.INT32, 32, false),
            Triple(ChirPrimitiveType.INT64, 64, false),
            Triple(ChirPrimitiveType.INT_NATIVE, 64, false),
        )
        private val operators = listOf("/" to true, "div" to true, "%" to false, "rem" to false)

        private val comparisonResults = listOf(
            Triple("<", false, false),
            Triple("<=", false, true),
            Triple(">", true, false),
            Triple(">=", true, true),
        )



        @JvmStatic
        fun serializedShiftCases(): List<Arguments> = listOf(
            Arguments.of(ChirPrimitiveType.UINT8, true, "lshr", "lshr", 64),
            Arguments.of(ChirPrimitiveType.INT8, true, "ashr", "ashr", -64),
            Arguments.of(ChirPrimitiveType.INT8, false, "ashr", "ashr", -64),
            Arguments.of(ChirPrimitiveType.UINT8, false, "lshr", "lshr", 64),
        )

        @JvmStatic
        fun floatingComparisonCases(): List<Arguments> =
            listOf(ChirPrimitiveType.FLOAT32 to "float", ChirPrimitiveType.FLOAT64 to "double").flatMap { (primitive, type) ->
                listOf("!=" to "une", "ne" to "une", "fne" to "une", "==" to "oeq").map { (operator, predicate) ->
                    Arguments.of(primitive, type, operator, predicate)
                }
            }

        @JvmStatic
        fun relationalCases(): List<Arguments> {
            val canonical = listOf("lt", "le", "gt", "ge")
            return listOf(ChirPrimitiveType.UINT8 to "u", ChirPrimitiveType.INT8 to "s").flatMap { (primitive, prefix) ->
                canonical.zip(comparisonResults).flatMap { (predicate, operation) ->
                    listOf(Arguments.of(primitive, operation.first, prefix + predicate), Arguments.of(primitive, predicate, prefix + predicate))
                }
            }
        }

        @JvmStatic
        fun integerCases(): List<Arguments> = integerTypes.flatMap { (primitive, width, unsigned) ->
            operators.map { (operator, isDivision) ->
                val mnemonic = (if (unsigned) "u" else "s") + (if (isDivision) "div" else "rem")
                Arguments.of(primitive, width, operator, mnemonic)
            }
        }
    }
}
