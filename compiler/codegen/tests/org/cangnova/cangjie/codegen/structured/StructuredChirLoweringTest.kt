package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.chir.core.value.ChirTypedConstant

import org.cangnova.cangjie.chir.core.value.ChirConstant

import org.cangnova.cangjie.codegen.resolveLlvmExecutable

import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirConditionalBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirConstantExpression
import org.cangnova.cangjie.chir.core.expression.ChirFieldExpression
import org.cangnova.cangjie.chir.core.expression.ChirTupleExpression
import org.cangnova.cangjie.chir.core.expression.ChirMemoryExpression
import org.cangnova.cangjie.chir.core.expression.ChirOtherExpression
import org.cangnova.cangjie.chir.core.expression.ChirUnaryExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.type.ChirCPointerType
import org.cangnova.cangjie.chir.core.type.ChirFunctionType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirRefType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirType
import org.cangnova.cangjie.chir.core.type.ChirTupleType
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirFunctionValue
import org.cangnova.cangjie.chir.core.value.ChirGlobalValue
import org.cangnova.cangjie.chir.core.value.ChirImportedFunctionValue
import org.cangnova.cangjie.chir.core.value.ChirImportedVariableValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.cangnova.cangjie.codegen.context.CGContext
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
import org.cangnova.cangjie.llvm.api.plan.PlanOpcode
import org.cangnova.cangjie.llvm.api.plan.PlanOperand
import org.cangnova.cangjie.llvm.api.plan.PlanValueId
import org.cangnova.cangjie.llvm.jni.StructuredLlvmNative
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

class StructuredChirLoweringTest {
    @Test
    fun `lowers official constant and aggregate expressions by distinct value identity`() {
        val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val pair = ChirResolvedTypeRef(ChirTupleType(listOf(int, int)))
        val constantResult = ChirLocalValue(ChirSemanticId("value:constant"), int, "constant")
        val pairResult = ChirLocalValue(ChirSemanticId("value:pair"), pair, "pair")
        val fieldResult = ChirLocalValue(ChirSemanticId("value:field"), int, "field")
        val literal = ChirConstantValue(ChirSemanticId("literal:42"), int, ChirConstant.Integer(java.math.BigInteger.valueOf(42)))
        val constant = ChirConstantExpression(ChirSemanticId("expr:constant"), literal, int, constantResult)
        val tuple = ChirTupleExpression(ChirSemanticId("expr:pair"), listOf(constantResult, constantResult), pair, pairResult)
        val field = ChirFieldExpression(ChirSemanticId("expr:field"), pairResult, listOf(1uL), int, fieldResult)
        val block = ChirBlock(
            ChirSemanticId("block:entry"), "entry", listOf(constant, tuple, field),
            ChirReturnTerminator(ChirSemanticId("term:return"), fieldResult),
        )
        val function = DefaultChirFunctionDeclaration(
            ChirSemanticId("fn:project"), "project", int, emptyList(), listOf(block), block.semanticId,
        )
        val module = ChirModule(ChirSemanticId("mod:test"), "test", listOf(function))
        val pkg = ChirPackage(ChirSemanticId("pkg:test"), "test", listOf(module))
        val plan = lower(pkg)
        val instructions = plan.functions.single().blocks.single().instructions
        assertEquals(
            listOf(PlanOpcode.CONSTANT, PlanOpcode.ZERO_AGGREGATE, PlanOpcode.INSERT_VALUE,
                PlanOpcode.INSERT_VALUE, PlanOpcode.EXTRACT_VALUE, PlanOpcode.RETURN),
            instructions.map { it.opcode },
        )
        assertEquals(PlanOperand.Value(instructions[4].result!!), instructions.last().operands.single())
        assertEquals(plan, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(plan)))
        val invalidBlock = block.copy(expressions = listOf(constant, tuple, field.copy(path = listOf(2uL))))
        val invalidModule = module.copy(declarations = listOf(function.copy(blocks = listOf(invalidBlock))))
        assertThrows(CodegenLoweringException::class.java) { lower(pkg.copy(modules = listOf(invalidModule))) }
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue("i32 42, 0" in ir && "i32 42, 1" in ir, ir)
        val projection = ir.lineSequence().single { " = extractvalue " in it && it.endsWith(", 1") }
        assertTrue("ret i32 " + projection.trim().substringBefore(" =") in ir, ir)
    }

    @Test
    fun `lowers parameter and integer constant by semantic identity`() {
        val plan = lower(createPackage("+"))
        val function = plan.functions.single()
        val instructions = function.blocks.single().instructions
        assertEquals(listOf(PlanOpcode.CONSTANT, PlanOpcode.ADD, PlanOpcode.RETURN), instructions.map { it.opcode })
        assertEquals(PlanOperand.Value(PlanValueId(0)), instructions[1].operands.first())
        assertEquals(PlanOperand.Value(instructions[1].result!!), instructions.last().operands.single())
        assertEquals(plan, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(plan)))
    }

    @Test
    fun `rejects unsupported operator instead of falling back to text`() {
        val failure = assertThrows(CodegenLoweringException::class.java) { lower(createPackage("unsupported-operator")) }
        assertEquals(ChirSemanticId("expr:add"), failure.semanticId)
    }

    @Test
    fun `materializes CHIR arithmetic through real native LLVM builder`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val plan = lower(createPackage("+"))
        val result = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))
        val ir = result[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("define i32 @increment(i32 %x)"), ir)
        assertTrue(ir.contains("add i32 %x, 1"), ir)
        assertEquals(listOf(0x42, 0x43, 0xc0, 0xde), result[1].take(4).map { it.toInt() and 0xff })
    }

    @Test
    fun `integer operations preserve signedness and materialize all native opcodes`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val cases =
            listOf(
                Triple("-", "sub", false),
                Triple("*", "mul", false),
                Triple("and", "and", false),
                Triple("or", "or", false),
                Triple("xor", "xor", false),
                Triple("shl", "shl", false),
                Triple("ashr", "ashr", false),
                Triple("lshr", "lshr", false),
                Triple("eq", "icmp eq", true),
                Triple("ne", "icmp ne", true),
                Triple("lt", "icmp slt", true),
                Triple("le", "icmp sle", true),
                Triple("gt", "icmp sgt", true),
                Triple("ge", "icmp sge", true),
                Triple("ult", "icmp ult", true),
                Triple("ule", "icmp ule", true),
                Triple("ugt", "icmp ugt", true),
                Triple("uge", "icmp uge", true),
            )
        for ((operator, mnemonic, comparison) in cases) {
            val plan = lower(createPackage(operator, comparison = comparison))
            val encoded = LlvmModulePlanCodec.encode(plan)
            assertEquals(plan, LlvmModulePlanCodec.decode(encoded))
            val ir = StructuredLlvmNative.buildModuleFromPlan(encoded)[0].toString(Charsets.UTF_8)
            assertTrue(ir.contains("$mnemonic i32 %x, 1"), ir)
        }
        val unsigned = lower(createPackage("lt", ChirPrimitiveType.UINT32, comparison = true))
        assertEquals(
            PlanOpcode.ICMP_ULT,
            unsigned.functions
                .single()
                .blocks
                .single()
                .instructions[1]
                .opcode,
        )
        val ir = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(unsigned))[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("icmp ult i32 %x, 1"), ir)
    }

    @Test
    fun `rejects comparisons with non boolean result`() {
        val failure = assertThrows(CodegenLoweringException::class.java) { lower(createPackage("eq")) }
        assertEquals(ChirSemanticId("expr:add"), failure.semanticId)
    }

    @Test
    fun `lowers unordered blocks and verifies conditional and unconditional branches`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val pkg = createBranchPackage()
        val plan = lower(pkg)
        assertEquals(
            "entry",
            plan.functions
                .single()
                .blocks
                .first()
                .name,
        )
        assertEquals(plan, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(plan)))
        val ir = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("br i1 %condition, label %left, label %right"), ir)
        assertTrue(ir.contains("br label %exit"), ir)
        assertTrue(ir.contains("ret i32 1"), ir)
    }

    @Test
    fun `rejects non-dominating SSA use at a join`() {
        val pkg = createBranchPackage(nonDominating = true)
        assertThrows(IllegalArgumentException::class.java) { lower(pkg) }
    }

    private fun createBranchPackage(nonDominating: Boolean = false): ChirPackage {
        val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val bool = ChirResolvedTypeRef(ChirPrimitiveType.BOOL)
        val fn = ChirSemanticId("fn:branch")
        val parameter = DefaultChirVariableDeclaration(ChirSemanticId("param:condition"), "condition", bool, false)
        val entryId = ChirSemanticId("block:entry")
        val leftId = ChirSemanticId("block:left")
        val rightId = ChirSemanticId("block:right")
        val exitId = ChirSemanticId("block:exit")
        val exprId = ChirSemanticId("expr:left")
        val one = ChirConstantValue(ChirSemanticId("const:one"), int, ChirConstant.Integer(java.math.BigInteger.valueOf(1L)))
        val entry =
            ChirBlock(
                entryId,
                "entry",
                emptyList(),
                ChirConditionalBranchTerminator(
                    ChirSemanticId("term:entry"),
                    ChirParameterValue(parameter.semanticId, bool, "condition", fn),
                    leftId,
                    rightId,
                ),
            )
        val left =
            ChirBlock(
                leftId,
                "left",
                listOf(ChirBinaryExpression(exprId, "+", one, one, int)),
                ChirBranchTerminator(ChirSemanticId("term:left"), exitId),
            )
        val right =
            ChirBlock(
                rightId,
                "right",
                emptyList(),
                ChirBranchTerminator(ChirSemanticId("term:right"), exitId),
            )
        val exit =
            ChirBlock(
                exitId,
                "exit",
                emptyList(),
                ChirReturnTerminator(
                    ChirSemanticId("term:exit"),
                    if (nonDominating) ChirLocalValue(exprId, int, "left") else one,
                ),
            )
        val function =
            DefaultChirFunctionDeclaration(
                fn,
                "branch",
                int,
                listOf(parameter),
                listOf(exit, right, left, entry),
                entryId,
            )
        val module = ChirModule(ChirSemanticId("mod:branch"), "branch", listOf(function))
        return ChirPackage(ChirSemanticId("pkg:branch"), "branch", listOf(module))
    }

    @Test
    fun `loop PHI resolves forward SSA references and emits native bitcode`() {
        val plan = lower(createLoopPackage())
        assertEquals(plan, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(plan)))
        val function = plan.functions.single()
        val header = function.blocks.single { it.name == "header" }
        val phi = header.instructions.first()
        assertEquals(PlanOpcode.PHI, phi.opcode)
        val body = function.blocks.single { it.name == "body" }
        val increment = body.instructions.single { it.opcode == PlanOpcode.ADD }
        assertEquals(PlanOperand.Value(increment.result!!), phi.operands[2])
        assertEquals(PlanOperand.Block(body.id), phi.operands[3])
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val result = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))
        val ir = result[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("phi i32 [ 0, %entry ], [ %v${increment.result!!.value}, %body ]"), ir)
        assertTrue(ir.contains("br label %header"), ir)
        assertTrue(result[1].isNotEmpty())
    }

    @Test
    fun `rejects PHI whose incoming blocks do not match the CFG`() {
        assertThrows(IllegalArgumentException::class.java) { lower(createLoopPackage(invalidPred = true)) }
    }

    @Test
    fun `rejects a PHI incoming value unavailable on its predecessor edge`() {
        assertThrows(IllegalArgumentException::class.java) { lower(createLoopPackage(invalidValue = true)) }
    }

    @Test
    fun `floating PHI loop executes through native builder before and after optimization`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank())
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val directory = Files.createTempDirectory("cangjie-structured-float-phi-")
        try {
            for ((primitive, llvmType) in listOf(ChirPrimitiveType.FLOAT32 to "float", ChirPrimitiveType.FLOAT64 to "double")) {
                val plan = lower(createLoopPackage(primitive = primitive)).copy(targetTriple = "", dataLayout = "")
                val encoded = LlvmModulePlanCodec.encode(plan)
                assertEquals(plan, LlvmModulePlanCodec.decode(encoded))
                val artifacts = StructuredLlvmNative.buildModuleFromPlan(encoded)
                val ir = artifacts[0].toString(Charsets.UTF_8)
                assertTrue(ir.contains("phi $llvmType"), ir)
                val input = directory.resolve("input.bc")
                val harness = directory.resolve("harness.ll")
                val linked = directory.resolve("linked.bc")
                val optimized = directory.resolve("optimized.bc")
                Files.write(input, artifacts[1])
                Files.writeString(
                    harness,
                    """
                    declare $llvmType @loop()
                    define i32 @main() {
                      %actual = call $llvmType @loop()
                      %ok = fcmp oeq $llvmType %actual, 4.0
                      %status = select i1 %ok, i32 0, i32 1
                      ret i32 %status
                    }
                    """.trimIndent(),
                )
                runLlvmTool(llvmDir, directory, "llvm-link", input.toString(), harness.toString(), "-o", linked.toString())
                runLlvmTool(llvmDir, directory, "opt", "-passes=default<O2>", linked.toString(), "-o", optimized.toString())
                runLlvmTool(llvmDir, directory, "lli", linked.toString())
                runLlvmTool(llvmDir, directory, "lli", optimized.toString())
            }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    private fun createLoopPackage(
        invalidPred: Boolean = false,
        invalidValue: Boolean = false,
        primitive: ChirPrimitiveType = ChirPrimitiveType.INT32,
    ): ChirPackage {
        val int = ChirResolvedTypeRef(primitive)
        val bool = ChirResolvedTypeRef(ChirPrimitiveType.BOOL)
        val entryId = ChirSemanticId("block:entry")
        val headerId = ChirSemanticId("block:header")
        val bodyId = ChirSemanticId("block:body")
        val exitId = ChirSemanticId("block:exit")
        val phiId = ChirSemanticId("expr:phi")
        val nextId = ChirSemanticId("expr:next")
        val cmpId = ChirSemanticId("expr:cmp")
        val current = ChirLocalValue(phiId, int, "current")
        val zero = ChirConstantValue(ChirSemanticId("const:zero"), int, numberForType(primitive, 0L))
        val one = ChirConstantValue(ChirSemanticId("const:one"), int, numberForType(primitive, 1L))
        val limit = ChirConstantValue(ChirSemanticId("const:limit"), int, numberForType(primitive, 4L))
        val initial =
            if (invalidValue) {
                ChirLocalValue(nextId, int, "next", attributes = setOf(ChirStringAttribute("pred", entryId.value)))
            } else {
                zero.copy(attributes = setOf(ChirStringAttribute("pred", entryId.value)))
            }
        val next =
            ChirLocalValue(
                nextId,
                int,
                "next",
                attributes = setOf(ChirStringAttribute("pred", if (invalidPred) exitId.value else bodyId.value)),
            )
        val phi = ChirOtherExpression(phiId, "phi", listOf(initial, next), int)
        val comparison = ChirBinaryExpression(cmpId, "lt", current, limit, bool)
        val entry = ChirBlock(entryId, "entry", emptyList(), ChirBranchTerminator(ChirSemanticId("term:entry"), headerId))
        val header =
            ChirBlock(
                headerId,
                "header",
                listOf(phi, comparison),
                ChirConditionalBranchTerminator(
                    ChirSemanticId("term:header"),
                    ChirLocalValue(cmpId, bool, "condition"),
                    bodyId,
                    exitId,
                ),
            )
        val body =
            ChirBlock(
                bodyId,
                "body",
                listOf(ChirBinaryExpression(nextId, "+", current, one, int)),
                ChirBranchTerminator(ChirSemanticId("term:body"), headerId),
            )
        val exit = ChirBlock(exitId, "exit", emptyList(), ChirReturnTerminator(ChirSemanticId("term:exit"), current))
        val function =
            DefaultChirFunctionDeclaration(
                ChirSemanticId("fn:loop"),
                "loop",
                int,
                emptyList(),
                listOf(exit, body, header, entry),
                entryId,
            )
        val module = ChirModule(ChirSemanticId("mod:loop"), "loop", listOf(function))
        return ChirPackage(ChirSemanticId("pkg:loop"), "loop", listOf(module))
    }

    @Test
    fun `division and remainder select the correct signedness`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val cases =
            listOf(
                Triple(ChirPrimitiveType.INT32, "/", PlanOpcode.SDIV),
                Triple(ChirPrimitiveType.INT32, "%", PlanOpcode.SREM),
                Triple(ChirPrimitiveType.UINT32, "/", PlanOpcode.UDIV),
                Triple(ChirPrimitiveType.UINT32, "%", PlanOpcode.UREM),
                Triple(ChirPrimitiveType.UINT32, "udiv", PlanOpcode.UDIV),
                Triple(ChirPrimitiveType.UINT32, "urem", PlanOpcode.UREM),
            )
        for ((primitive, operator, opcode) in cases) {
            val plan = lower(createPackage(operator, primitive, rightParameter = true))
            assertEquals(
                opcode,
                plan.functions
                    .single()
                    .blocks
                    .single()
                    .instructions
                    .first()
                    .opcode,
            )
            val ir = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))[0].toString(Charsets.UTF_8)
            assertTrue(ir.contains("${opcode.name.lowercase()} i32 %x,"), ir)
            if (opcode == PlanOpcode.SREM) {
                assertTrue(ir.contains("icmp eq i32 %y, -1"), ir)
                assertTrue(ir.contains("select i1"), ir)
            }
        }
    }

    @Test
    fun `executes structured signed minimum remainder before and after LLVM optimization`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank(), "set LLVM_DIR to run LLVM execution regressions")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)

        val directory = Files.createTempDirectory("cangjie-structured-remainder-")
        try {
            val cases =
                listOf(
                    Triple(ChirPrimitiveType.INT8, 8, "-128"),
                    Triple(ChirPrimitiveType.INT16, 16, "-32768"),
                    Triple(ChirPrimitiveType.INT32, 32, "-2147483648"),
                    Triple(ChirPrimitiveType.INT64, 64, "-9223372036854775808"),
                )
            val input = directory.resolve("input.bc")
            val harness = directory.resolve("harness.ll")
            val linked = directory.resolve("linked.bc")
            val optimized = directory.resolve("optimized.bc")
            for ((primitive, width, minimum) in cases) {
                val plan = lower(createPackage("%", primitive, rightParameter = true)).copy(targetTriple = "", dataLayout = "")
                val bitcode = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))[1]
                Files.write(input, bitcode)
                // The harness is test-only. The arithmetic function comes exclusively from native IRBuilder.
                Files.writeString(
                    harness,
                    """
                    declare i$width @increment(i$width, i$width)
                    define i32 @main() {
                    entry:
                      %actual = call i$width @increment(i$width $minimum, i$width -1)
                      %ordinary = call i$width @increment(i$width -7, i$width 2)
                      %correct = icmp eq i$width %actual, 0
                      %ordinary_ok = icmp eq i$width %ordinary, -1
                      %ok = and i1 %correct, %ordinary_ok
                      %status = select i1 %ok, i32 0, i32 1
                      ret i32 %status
                    }
                    """.trimIndent(),
                )
                runLlvmTool(llvmDir, directory, "llvm-link", input.toString(), harness.toString(), "-o", linked.toString())
                runLlvmTool(llvmDir, directory, "opt", "-passes=default<O2>", linked.toString(), "-o", optimized.toString())
                runLlvmTool(llvmDir, directory, "lli", linked.toString())
                runLlvmTool(llvmDir, directory, "lli", optimized.toString())
            }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    private fun runLlvmTool(
        llvmDir: String,
        directory: Path,
        tool: String,
        vararg args: String,
    ) {
        val executable = Path.of(llvmDir, "bin").resolveLlvmExecutable(tool)
        assertTrue(Files.isExecutable(executable), "missing LLVM tool: $executable")
        val log = directory.resolve("tool.log")
        val versionProcess = ProcessBuilder(Path.of(llvmDir, "bin").resolveLlvmExecutable("llvm-config").toString(), "--version").start()
        assertTrue(versionProcess.waitFor(10, TimeUnit.SECONDS), "llvm-config timed out")
        assertEquals(0, versionProcess.exitValue())
        val major =
            versionProcess.inputStream
                .bufferedReader()
                .use { it.readText() }
                .trim()
                .substringBefore('.')
                .toInt()
        val pointerMode = if (major == 14) listOf("-opaque-pointers") else emptyList()
        val process =
            ProcessBuilder(listOf(executable.toString()) + pointerMode + args)
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start()
        try {
            assertTrue(process.waitFor(30, TimeUnit.SECONDS), "$tool timed out")
            assertEquals(0, process.exitValue(), "$tool ${args.joinToString(" ")}: ${Files.readString(log)}")
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
    }

    @Test
    fun `integer casts materialize native truncation and extensions`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val cases =
            listOf(
                Triple("trunc", ChirPrimitiveType.INT32, ChirPrimitiveType.INT8),
                Triple("zext", ChirPrimitiveType.UINT8, ChirPrimitiveType.UINT32),
                Triple("sext", ChirPrimitiveType.INT8, ChirPrimitiveType.INT32),
                Triple("bitcast", ChirPrimitiveType.INT32, ChirPrimitiveType.UINT32),
            )
        for ((operator, source, target) in cases) {
            val plan = lower(createOtherPackage(operator, source, target))
            assertEquals(plan, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(plan)))
            val ir = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))[0].toString(Charsets.UTF_8)
            // Equal-width integer bitcasts are folded into the original SSA value by LLVM.
            if (operator == "bitcast") {
                assertTrue(ir.contains("ret i32 %x"), ir)
            } else {
                assertTrue(ir.contains("$operator i"), ir)
            }
        }
    }

    @Test
    fun `select uses an i1 condition and matching integer arms`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val plan = lower(createOtherPackage("select", ChirPrimitiveType.BOOL, ChirPrimitiveType.INT32))
        val ir = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("select i1 %x, i32 7, i32 11"), ir)
    }

    @Test
    fun `rejects invalid cast widths and non boolean select conditions`() {
        assertThrows(IllegalArgumentException::class.java) {
            lower(createOtherPackage("trunc", ChirPrimitiveType.INT8, ChirPrimitiveType.INT32))
        }
        assertThrows(IllegalArgumentException::class.java) {
            lower(createOtherPackage("sext", ChirPrimitiveType.INT32, ChirPrimitiveType.INT8))
        }
        assertThrows(IllegalArgumentException::class.java) {
            lower(createOtherPackage("select", ChirPrimitiveType.INT32, ChirPrimitiveType.INT32))
        }
    }

    @Test
    fun `integer unary operations use native builder without identity instructions`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val cases =
            listOf(
                Triple("neg", ChirPrimitiveType.INT32, "sub i32 0, %x"),
                Triple("bitnot", ChirPrimitiveType.INT32, "xor i32 %x, -1"),
                Triple("lnot", ChirPrimitiveType.BOOL, "xor i1 %x, true"),
                Triple("identity", ChirPrimitiveType.INT32, "ret i32 %x"),
            )
        for ((operator, type, mnemonic) in cases) {
            val plan = lower(createOtherPackage(operator, type, type, unary = true))
            assertEquals(plan, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(plan)))
            val ir = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))[0].toString(Charsets.UTF_8)
            assertTrue(ir.contains(mnemonic), ir)
        }
    }

    @Test
    fun `rejects mismatched unary types and non boolean logical not`() {
        assertThrows(CodegenLoweringException::class.java) {
            lower(createOtherPackage("neg", ChirPrimitiveType.INT8, ChirPrimitiveType.INT32, unary = true))
        }
        assertThrows(CodegenLoweringException::class.java) {
            lower(createOtherPackage("lnot", ChirPrimitiveType.INT32, ChirPrimitiveType.INT32, unary = true))
        }
    }

    @Test
    fun `floating arithmetic and comparisons materialize both LLVM floating types`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val cases =
            listOf(
                Triple("+", "fadd", false),
                Triple("-", "fsub", false),
                Triple("*", "fmul", false),
                Triple("/", "fdiv", false),
                Triple("%", "frem", false),
                Triple("eq", "fcmp oeq", true),
                Triple("ne", "fcmp une", true),
                Triple("flt", "fcmp olt", true),
                Triple("le", "fcmp ole", true),
                Triple("fgt", "fcmp ogt", true),
                Triple("ge", "fcmp oge", true),
            )
        for ((primitive, llvmType) in listOf(ChirPrimitiveType.FLOAT32 to "float", ChirPrimitiveType.FLOAT64 to "double")) {
            for ((operator, mnemonic, comparison) in cases) {
                val plan = lower(createPackage(operator, primitive, comparison, rightParameter = true))
                val encoded = LlvmModulePlanCodec.encode(plan)
                assertEquals(plan, LlvmModulePlanCodec.decode(encoded))
                val ir = StructuredLlvmNative.buildModuleFromPlan(encoded)[0].toString(Charsets.UTF_8)
                assertTrue(ir.contains("$mnemonic $llvmType %x, %y"), ir)
            }
            val neg = lower(createOtherPackage("fneg", primitive, primitive, unary = true))
            val ir = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(neg))[0].toString(Charsets.UTF_8)
            assertTrue(ir.contains("fneg $llvmType %x"), ir)
        }
    }

    @Test
    fun `floating constants retain negative zero and special values in protocol bits`() {
        val cases =
            mapOf(
                ChirPrimitiveType.FLOAT32 to
                    listOf(
                        ChirConstant.Float32(0x80000000.toInt()) to 0x80000000L,
                        ChirConstant.Float32(0x7f800000) to 0x7f800000L,
                        ChirConstant.Float32(0x7fc00000) to 0x7fc00000L,
                    ),
                ChirPrimitiveType.FLOAT64 to
                    listOf(
                        ChirConstant.Float64(Long.MIN_VALUE) to Long.MIN_VALUE,
                        ChirConstant.Float64(0x7ff0000000000000L) to 0x7ff0000000000000L,
                        ChirConstant.Float64(0x7ff8000000000000L) to 0x7ff8000000000000L,
                    ),
            )
        for ((primitive, literals) in cases) {
            for ((literal, expected) in literals) {
                val plan = lower(createPackage("+", primitive, rightConstant = literal))
                val constant =
                    plan.functions
                        .single()
                        .blocks
                        .single()
                        .instructions
                        .first()
                assertEquals(PlanOpcode.CONSTANT, constant.opcode)
                val index = (constant.operands.single() as PlanOperand.Constant).index
                assertEquals(expected, plan.constants[index].bits)
                assertEquals(plan, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(plan)))
            }
        }
    }

    @Test
    fun `native floating constants preserve IEEE special values`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        for ((primitive, llvmType) in listOf(ChirPrimitiveType.FLOAT32 to "float", ChirPrimitiveType.FLOAT64 to "double")) {
            val constants = if (primitive == ChirPrimitiveType.FLOAT32) {
                listOf(ChirConstant.Float32(0x80000000.toInt()), ChirConstant.Float32(0x7f800000), ChirConstant.Float32(0x7fc00000))
            } else {
                listOf(ChirConstant.Float64(Long.MIN_VALUE), ChirConstant.Float64(0x7ff0000000000000L), ChirConstant.Float64(0x7ff8000000000000L))
            }
            for ((literal, irLiteral) in constants.zip(listOf("-0.000000e+00", "0x7FF0000000000000", "0x7FF8000000000000"))) {
                val plan = lower(createPackage("+", primitive, rightConstant = literal))
                val ir = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))[0].toString(Charsets.UTF_8)
                assertTrue(ir.contains("fadd $llvmType %x, $irLiteral"), ir)
            }
            val select = lower(createOtherPackage("select", ChirPrimitiveType.BOOL, primitive))
            val ir = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(select))[0].toString(Charsets.UTF_8)
            assertTrue(ir.contains("select i1 %x, $llvmType"), ir)
        }
    }

    @Test
    fun `native floating comparisons execute NaN and signed zero correctly before and after optimization`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank())
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val directory = Files.createTempDirectory("cangjie-structured-float-")
        try {
            for ((primitive, llvmType) in listOf(ChirPrimitiveType.FLOAT32 to "float", ChirPrimitiveType.FLOAT64 to "double")) {
                for ((operator, nanExpected, zeroExpected) in listOf(Triple("eq", false, true), Triple("ne", true, false))) {
                    val plan =
                        lower(createPackage(operator, primitive, comparison = true, rightParameter = true))
                            .copy(targetTriple = "", dataLayout = "")
                    val input = directory.resolve("input.bc")
                    val harness = directory.resolve("harness.ll")
                    val linked = directory.resolve("linked.bc")
                    val optimized = directory.resolve("optimized.bc")
                    Files.write(input, StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))[1])
                    Files.writeString(
                        harness,
                        """
                        declare i1 @increment($llvmType, $llvmType)
                        define i32 @main() {
                          %nan = call i1 @increment($llvmType 0x7FF8000000000000, $llvmType 1.0)
                          %zero = call i1 @increment($llvmType -0.0, $llvmType 0.0)
                          %a = icmp eq i1 %nan, $nanExpected
                          %b = icmp eq i1 %zero, $zeroExpected
                          %ok = and i1 %a, %b
                          %status = select i1 %ok, i32 0, i32 1
                          ret i32 %status
                        }
                        """.trimIndent(),
                    )
                    runLlvmTool(llvmDir, directory, "llvm-link", input.toString(), harness.toString(), "-o", linked.toString())
                    runLlvmTool(llvmDir, directory, "opt", "-passes=default<O2>", linked.toString(), "-o", optimized.toString())
                    runLlvmTool(llvmDir, directory, "lli", linked.toString())
                    runLlvmTool(llvmDir, directory, "lli", optimized.toString())
                }
            }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `floating casts materialize LLVM numeric conversions and bitcasts`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val cases =
            listOf(
                Triple("fptrunc", ChirPrimitiveType.FLOAT64, ChirPrimitiveType.FLOAT32),
                Triple("fpext", ChirPrimitiveType.FLOAT32, ChirPrimitiveType.FLOAT64),
                Triple("sitofp", ChirPrimitiveType.INT32, ChirPrimitiveType.FLOAT32),
                Triple("uitofp", ChirPrimitiveType.UINT32, ChirPrimitiveType.FLOAT64),
                Triple("fptosi", ChirPrimitiveType.FLOAT32, ChirPrimitiveType.INT32),
                Triple("fptoui", ChirPrimitiveType.FLOAT64, ChirPrimitiveType.UINT64),
                Triple("bitcast", ChirPrimitiveType.FLOAT32, ChirPrimitiveType.UINT32),
                Triple("bitcast", ChirPrimitiveType.UINT64, ChirPrimitiveType.FLOAT64),
            )
        for ((operator, source, target) in cases) {
            val plan = lower(createOtherPackage(operator, source, target))
            val encoded = LlvmModulePlanCodec.encode(plan)
            assertEquals(plan, LlvmModulePlanCodec.decode(encoded))
            val ir = StructuredLlvmNative.buildModuleFromPlan(encoded)[0].toString(Charsets.UTF_8)
            assertTrue(ir.contains("$operator "), ir)
        }
    }

    @Test
    fun `rejects floating casts with invalid source or result kinds and widths`() {
        val cases =
            listOf(
                Triple("fptrunc", ChirPrimitiveType.FLOAT32, ChirPrimitiveType.FLOAT64),
                Triple("fpext", ChirPrimitiveType.FLOAT64, ChirPrimitiveType.FLOAT32),
                Triple("sitofp", ChirPrimitiveType.FLOAT32, ChirPrimitiveType.FLOAT64),
                Triple("fptosi", ChirPrimitiveType.INT32, ChirPrimitiveType.INT64),
                Triple("bitcast", ChirPrimitiveType.FLOAT64, ChirPrimitiveType.INT32),
            )
        for ((operator, source, target) in cases) {
            assertThrows(IllegalArgumentException::class.java) {
                lower(createOtherPackage(operator, source, target))
            }
        }
    }

    @Test
    fun `semantic numeric casts use typed signedness and overflow rules`() {
        val cases = listOf(
            Triple("cangjie.typecast.na", ChirPrimitiveType.INT32, ChirPrimitiveType.UINT32) to PlanOpcode.BITCAST,
            Triple("cangjie.typecast.na", ChirPrimitiveType.BOOL, ChirPrimitiveType.INT64) to PlanOpcode.ZEXT,
            Triple("cangjie.typecast.throwing", ChirPrimitiveType.UINT32, ChirPrimitiveType.INT64) to PlanOpcode.ZEXT,
            Triple("cangjie.typecast.wrapping", ChirPrimitiveType.INT64, ChirPrimitiveType.INT8) to PlanOpcode.TRUNC,
            Triple("cangjie.typecast.na", ChirPrimitiveType.INT8, ChirPrimitiveType.INT64) to PlanOpcode.SEXT,
            Triple("cangjie.typecast.na", ChirPrimitiveType.FLOAT64, ChirPrimitiveType.INT32) to PlanOpcode.FPTOSI_SAT,
            Triple("cangjie.typecast.saturating", ChirPrimitiveType.FLOAT32, ChirPrimitiveType.UINT8) to PlanOpcode.FPTOUI_SAT,
            Triple("cangjie.typecast.na", ChirPrimitiveType.FLOAT64, ChirPrimitiveType.BOOL) to PlanOpcode.FCMP_UNE,
            Triple("cangjie.typecast.na", ChirPrimitiveType.INT32, ChirPrimitiveType.BOOL) to PlanOpcode.ICMP_NE,
            Triple("cangjie.typecast.na", ChirPrimitiveType.FLOAT64, ChirPrimitiveType.FLOAT64) to PlanOpcode.BITCAST,
        )
        for ((cast, opcode) in cases) {
            val (operator, source, target) = cast
            val plan = lower(createOtherPackage(operator, source, target))
            val ops = plan.functions.single().blocks.single().instructions.map { it.opcode }
            assertEquals(opcode, ops[ops.size - 2], "$cast")
            assertEquals(plan, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(plan)))
        }
        val saturated = lower(createOtherPackage("cangjie.typecast.saturating", ChirPrimitiveType.INT64, ChirPrimitiveType.UINT8))
        val opcodes = saturated.functions.single().blocks.single().instructions.map { it.opcode }
        assertTrue(PlanOpcode.ICMP_SLT in opcodes && PlanOpcode.ICMP_SGT in opcodes)
        assertEquals(2, opcodes.count { it == PlanOpcode.SELECT })
        val checked = lower(createOtherPackage("cangjie.typecast.throwing", ChirPrimitiveType.INT64, ChirPrimitiveType.UINT32))
        val blocks = checked.functions.single { it.blocks.isNotEmpty() }.blocks
        assertEquals(2, blocks.count { it.instructions.last().opcode == PlanOpcode.UNREACHABLE })
        assertEquals(2, blocks.count { it.instructions.last().opcode == PlanOpcode.CONDITIONAL_BRANCH })
        assertEquals(checked, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(checked)))
        assertThrows(CodegenLoweringException::class.java) {
            lower(createOtherPackage("cangjie.typecast.throwing", ChirPrimitiveType.FLOAT64, ChirPrimitiveType.INT32))
        }
        assertThrows(CodegenLoweringException::class.java) {
            lower(createOtherPackage("cangjie.typecast.na", ChirPrimitiveType.UINT32, ChirPrimitiveType.RUNE))
        }
    }

    @Test
    fun `native scalar casts execute signed unsigned and negative zero cases`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank())
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val directory = Files.createTempDirectory("cangjie-structured-casts-")
        try {
            val cases =
                listOf(
                    Triple("sitofp", ChirPrimitiveType.INT32, ChirPrimitiveType.FLOAT64) to "i32 -1|double|-1.0",
                    Triple("uitofp", ChirPrimitiveType.UINT32, ChirPrimitiveType.FLOAT64) to "i32 -1|double|4294967295.0",
                    Triple("fptosi", ChirPrimitiveType.FLOAT64, ChirPrimitiveType.INT32) to "double -7.75|i32|-7",
                    Triple("fptoui", ChirPrimitiveType.FLOAT64, ChirPrimitiveType.UINT32) to "double 4294967295.0|i32|-1",
                    Triple("bitcast", ChirPrimitiveType.FLOAT32, ChirPrimitiveType.UINT32) to "float -0.0|i32|-2147483648",
                    Triple("cangjie.typecast.na", ChirPrimitiveType.BOOL, ChirPrimitiveType.INT64) to "i1 true|i64|1",
                    Triple("cangjie.typecast.throwing", ChirPrimitiveType.UINT32, ChirPrimitiveType.INT64) to "i32 -1|i64|4294967295",
                    Triple("cangjie.typecast.saturating", ChirPrimitiveType.INT64, ChirPrimitiveType.UINT8) to "i64 -1|i8|0",
                    Triple("cangjie.typecast.saturating", ChirPrimitiveType.INT64, ChirPrimitiveType.UINT8) to "i64 256|i8|255",
                    Triple("cangjie.typecast.saturating", ChirPrimitiveType.INT64, ChirPrimitiveType.INT8) to "i64 -129|i8|-128",
                    Triple("cangjie.typecast.saturating", ChirPrimitiveType.UINT64, ChirPrimitiveType.INT64) to "i64 -1|i64|9223372036854775807",
                    Triple("cangjie.typecast.saturating", ChirPrimitiveType.INT16, ChirPrimitiveType.UINT8) to "i16 42|i8|42",
                    Triple("cangjie.typecast.na", ChirPrimitiveType.FLOAT64, ChirPrimitiveType.INT32) to "double 0x7FF8000000000000|i32|0",
                    Triple("cangjie.typecast.na", ChirPrimitiveType.FLOAT64, ChirPrimitiveType.INT32) to "double 0x7FF0000000000000|i32|2147483647",
                    Triple("cangjie.typecast.na", ChirPrimitiveType.FLOAT64, ChirPrimitiveType.INT32) to "double 0xFFF0000000000000|i32|-2147483648",
                    Triple("cangjie.typecast.saturating", ChirPrimitiveType.FLOAT64, ChirPrimitiveType.UINT8) to "double -7.75|i8|0",
                    Triple("cangjie.typecast.saturating", ChirPrimitiveType.FLOAT64, ChirPrimitiveType.UINT8) to "double 255.75|i8|255",
                    Triple("cangjie.typecast.na", ChirPrimitiveType.FLOAT64, ChirPrimitiveType.BOOL) to "double 0x7FF8000000000000|i1|1",
                    Triple("cangjie.typecast.na", ChirPrimitiveType.FLOAT64, ChirPrimitiveType.BOOL) to "double -0.0|i1|0",
                )
            for ((cast, signature) in cases) {
                val (operator, source, target) = cast
                val (argument, llvmResult, expected) = signature.split('|')
                val llvmSource = argument.substringBefore(' ')
                val predicate = if (llvmResult == "double" || llvmResult == "float") "fcmp oeq" else "icmp eq"
                val plan = lower(createOtherPackage(operator, source, target)).copy(targetTriple = "", dataLayout = "")
                val input = directory.resolve("input.bc")
                val harness = directory.resolve("harness.ll")
                val linked = directory.resolve("linked.bc")
                val optimized = directory.resolve("optimized.bc")
                Files.write(input, StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))[1])
                Files.writeString(
                    harness,
                    """
                    declare $llvmResult @other($llvmSource)
                    define i32 @main() {
                      %actual = call $llvmResult @other($argument)
                      %ok = $predicate $llvmResult %actual, $expected
                      %status = select i1 %ok, i32 0, i32 1
                      ret i32 %status
                    }
                    """.trimIndent(),
                )
                runLlvmTool(llvmDir, directory, "llvm-link", input.toString(), harness.toString(), "-o", linked.toString())
                runLlvmTool(llvmDir, directory, "opt", "-passes=default<O2>", linked.toString(), "-o", optimized.toString())
                runLlvmTool(llvmDir, directory, "lli", linked.toString())
                runLlvmTool(llvmDir, directory, "lli", optimized.toString())
            }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `opaque pointer conversions materialize native types`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val integer = ChirPrimitiveType.UINT64
        val pointer = ChirCPointerType(ChirResolvedTypeRef(integer))
        val cases =
            listOf(
                Triple("ptrtoint", pointer, integer) to "ptrtoint ptr %x to i64",
                Triple("inttoptr", integer, pointer) to "inttoptr i64 %x to ptr",
                Triple("bitcast", pointer, pointer) to "ret ptr %x",
            )
        for ((cast, expected) in cases) {
            val (operator, source, target) = cast
            val plan = lower(createOtherPackage(operator, source, target))
            val encoded = LlvmModulePlanCodec.encode(plan)
            assertEquals(plan, LlvmModulePlanCodec.decode(encoded))
            val ir = StructuredLlvmNative.buildModuleFromPlan(encoded)[0].toString(Charsets.UTF_8)
            assertTrue(ir.contains(expected), ir)
        }
    }

    @Test
    fun `opaque pointer PHI and select accept null constants`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val pointer = ChirResolvedTypeRef(ChirCPointerType(ChirResolvedTypeRef(ChirPrimitiveType.INT32)))
        val bool = ChirResolvedTypeRef(ChirPrimitiveType.BOOL)
        val fn = ChirSemanticId("fn:choose")
        val p = DefaultChirVariableDeclaration(ChirSemanticId("param:p"), "p", pointer, false)
        val c = DefaultChirVariableDeclaration(ChirSemanticId("param:c"), "c", bool, false)
        val value = ChirParameterValue(p.semanticId, pointer, "p", fn)
        val condition = ChirParameterValue(c.semanticId, bool, "c", fn)
        val entry = ChirSemanticId("block:entry")
        val left = ChirSemanticId("block:left")
        val right = ChirSemanticId("block:right")
        val exit = ChirSemanticId("block:exit")
        val nil = ChirConstantValue(ChirSemanticId("const:nil"), pointer, ChirConstant.Null)
        val phi =
            ChirOtherExpression(
                ChirSemanticId("expr:phi"),
                "phi",
                listOf(
                    value.copy(attributes = setOf(ChirStringAttribute("pred", left.value))),
                    nil.copy(attributes = setOf(ChirStringAttribute("pred", right.value))),
                ),
                pointer,
            )
        val select =
            ChirOtherExpression(
                ChirSemanticId("expr:select"),
                "select",
                listOf(condition, ChirLocalValue(phi.semanticId, pointer, "merged"), nil),
                pointer,
            )
        val blocks =
            listOf(
                ChirBlock(
                    entry,
                    "entry",
                    emptyList(),
                    ChirConditionalBranchTerminator(ChirSemanticId("term:entry"), condition, left, right),
                ),
                ChirBlock(left, "left", emptyList(), ChirBranchTerminator(ChirSemanticId("term:left"), exit)),
                ChirBlock(right, "right", emptyList(), ChirBranchTerminator(ChirSemanticId("term:right"), exit)),
                ChirBlock(
                    exit,
                    "exit",
                    listOf(phi, select),
                    ChirReturnTerminator(ChirSemanticId("term:exit"), ChirLocalValue(select.semanticId, pointer, "result")),
                ),
            )
        val function = DefaultChirFunctionDeclaration(fn, "choose", pointer, listOf(p, c), blocks, entry)
        val module = ChirModule(ChirSemanticId("mod:choose"), "choose", listOf(function))
        val plan = lower(ChirPackage(ChirSemanticId("pkg:choose"), "choose", listOf(module)))
        val encoded = LlvmModulePlanCodec.encode(plan)
        assertEquals(plan, LlvmModulePlanCodec.decode(encoded))
        val ir = StructuredLlvmNative.buildModuleFromPlan(encoded)[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("phi ptr [ %p, %left ], [ null, %right ]"), ir)
        assertTrue(ir.contains("select i1 %c, ptr"), ir)
    }

    @Test
    fun `scalar memory operations preserve alignment and execute through native LLVM`() {
        val plan = lower(createMemoryPackage()).copy(targetTriple = "", dataLayout = "")
        val encoded = LlvmModulePlanCodec.encode(plan)
        assertEquals(plan, LlvmModulePlanCodec.decode(encoded))
        val instructions =
            plan.functions
                .single()
                .blocks
                .single()
                .instructions
        assertEquals(
            listOf(PlanOpcode.ALLOCA, PlanOpcode.GEP, PlanOpcode.INBOUNDS_GEP, PlanOpcode.STORE, PlanOpcode.LOAD),
            instructions.map { it.opcode }.filter { it in PlanOpcode.ALLOCA..PlanOpcode.INBOUNDS_GEP },
        )
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val result = StructuredLlvmNative.buildModuleFromPlan(encoded)
        val ir = result[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("alloca i32, i64 2, align 16"), ir)
        assertTrue(ir.contains("getelementptr i32, ptr"), ir)
        assertTrue(ir.contains("getelementptr inbounds i32, ptr"), ir)
        assertTrue(ir.contains("store i32 42, ptr") && ir.contains("align 4"), ir)
        assertTrue(ir.contains("load i32, ptr"), ir)
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank())
        val directory = Files.createTempDirectory("cangjie-structured-memory-")
        try {
            val input = directory.resolve("input.bc")
            val harness = directory.resolve("harness.ll")
            val linked = directory.resolve("linked.bc")
            val optimized = directory.resolve("optimized.bc")
            Files.write(input, result[1])
            Files.writeString(
                harness,
                """
                declare i32 @memory()
                define i32 @main() {
                  %actual = call i32 @memory()
                  %ok = icmp eq i32 %actual, 42
                  %status = select i1 %ok, i32 0, i32 1
                  ret i32 %status
                }
                """.trimIndent(),
            )
            runLlvmTool(llvmDir, directory, "llvm-link", input.toString(), harness.toString(), "-o", linked.toString())
            runLlvmTool(llvmDir, directory, "opt", "-passes=default<O2>", linked.toString(), "-o", optimized.toString())
            runLlvmTool(llvmDir, directory, "lli", linked.toString())
            runLlvmTool(llvmDir, directory, "lli", optimized.toString())
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `rejects invalid memory alignment and mismatched store types`() {
        assertThrows(CodegenLoweringException::class.java) { lower(createMemoryPackage(alignment = "3")) }
        assertThrows(CodegenLoweringException::class.java) { lower(createMemoryPackage(wrongType = true)) }
    }

    private fun createMemoryPackage(
        alignment: String = "16",
        wrongType: Boolean = false,
    ): ChirPackage {
        val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val long = ChirResolvedTypeRef(ChirPrimitiveType.INT64)
        val pointer = ChirResolvedTypeRef(ChirCPointerType(int))
        val alloc =
            ChirMemoryExpression(
                ChirSemanticId("expr:alloc"),
                "alloca",
                ChirConstantValue(ChirSemanticId("const:count"), long, ChirConstant.Integer(java.math.BigInteger.valueOf(2L)), setOf(ChirStringAttribute("align", alignment))),
                resultType = pointer,
            )
        val first =
            ChirMemoryExpression(
                ChirSemanticId("expr:first"),
                "gep",
                ChirLocalValue(alloc.semanticId, pointer, "alloc"),
                ChirConstantValue(ChirSemanticId("const:zero"), int, ChirConstant.Integer(java.math.BigInteger.valueOf(0L))),
                pointer,
            )
        val second =
            ChirMemoryExpression(
                ChirSemanticId("expr:second"),
                "getelementptr.inbounds",
                ChirLocalValue(first.semanticId, pointer, "first"),
                ChirConstantValue(ChirSemanticId("const:one"), int, ChirConstant.Integer(java.math.BigInteger.valueOf(1L))),
                pointer,
            )
        val address =
            ChirLocalValue(
                second.semanticId,
                pointer,
                "second",
                attributes = setOf(ChirStringAttribute("align", "4")),
            )
        val store =
            ChirMemoryExpression(
                ChirSemanticId("expr:store"),
                "store",
                address,
                ChirConstantValue(ChirSemanticId("const:value"), if (wrongType) long else int, ChirConstant.Integer(java.math.BigInteger.valueOf(42L))),
            )
        val load = ChirMemoryExpression(ChirSemanticId("expr:load"), "load", address, resultType = int)
        val block =
            ChirBlock(
                ChirSemanticId("block:entry"),
                "entry",
                listOf(alloc, first, second, store, load),
                ChirReturnTerminator(ChirSemanticId("term:return"), ChirLocalValue(load.semanticId, int, "loaded")),
            )
        val function =
            DefaultChirFunctionDeclaration(
                ChirSemanticId("fn:memory"),
                "memory",
                int,
                emptyList(),
                listOf(block),
                block.semanticId,
            )
        val module = ChirModule(ChirSemanticId("mod:memory"), "memory", listOf(function))
        return ChirPackage(ChirSemanticId("pkg:memory"), "memory", listOf(module))
    }

    @Test
    fun `direct calls resolve by identity and execute forward recursion with imported void call`() {
        val plan = lower(createCallPackage()).copy(targetTriple = "", dataLayout = "")
        val encoded = LlvmModulePlanCodec.encode(plan)
        assertEquals(plan, LlvmModulePlanCodec.decode(encoded))
        assertEquals(listOf("entry_function", "countdown", "sink"), plan.functions.map { it.name })
        assertTrue(
            plan.functions
                .last()
                .blocks
                .isEmpty(),
        )
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(encoded)
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("call i32 @countdown(i32 4)"), ir)
        assertTrue(ir.contains("call void @sink(i32"), ir)
        assertTrue(ir.contains("declare void @sink(i32)"), ir)
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank())
        val directory = Files.createTempDirectory("cangjie-structured-calls-")
        try {
            val input = directory.resolve("input.bc")
            val harness = directory.resolve("harness.ll")
            val linked = directory.resolve("linked.bc")
            val optimized = directory.resolve("optimized.bc")
            Files.write(input, artifacts[1])
            Files.writeString(
                harness,
                """
                @seen = global i32 -1
                define void @sink(i32 %value) {
                  store i32 %value, ptr @seen
                  ret void
                }
                declare i32 @entry_function()
                define i32 @main() {
                  %actual = call i32 @entry_function()
                  %seen_value = load i32, ptr @seen
                  %a = icmp eq i32 %actual, 4
                  %b = icmp eq i32 %seen_value, 4
                  %ok = and i1 %a, %b
                  %status = select i1 %ok, i32 0, i32 1
                  ret i32 %status
                }
                """.trimIndent(),
            )
            runLlvmTool(llvmDir, directory, "llvm-link", input.toString(), harness.toString(), "-o", linked.toString())
            runLlvmTool(llvmDir, directory, "opt", "-passes=default<O2>", linked.toString(), "-o", optimized.toString())
            runLlvmTool(llvmDir, directory, "lli", linked.toString())
            runLlvmTool(llvmDir, directory, "lli", optimized.toString())
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `rejects incorrect call signature and unknown semantic target`() {
        assertThrows(CodegenLoweringException::class.java) { lower(createCallPackage(wrongType = true)) }
        assertThrows(CodegenLoweringException::class.java) { lower(createCallPackage(unknown = true)) }
    }

    private fun createCallPackage(
        wrongType: Boolean = false,
        unknown: Boolean = false,
    ): ChirPackage {
        val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val bool = ChirResolvedTypeRef(ChirPrimitiveType.BOOL)
        val void = ChirResolvedTypeRef(ChirPrimitiveType.VOID)
        val targetId = ChirSemanticId("fn:countdown")
        val sinkId = ChirSemanticId("fn:sink")
        val signature = ChirResolvedTypeRef(ChirFunctionType(listOf(int), int))
        val sinkSignature = ChirResolvedTypeRef(ChirFunctionType(listOf(int), void))
        val parameter = DefaultChirVariableDeclaration(ChirSemanticId("param:n"), "n", int, false)
        val n = ChirParameterValue(parameter.semanticId, int, "n", targetId)
        val zero = ChirConstantValue(ChirSemanticId("const:zero"), int, ChirConstant.Integer(java.math.BigInteger.valueOf(0L)))
        val one = ChirConstantValue(ChirSemanticId("const:one"), int, ChirConstant.Integer(java.math.BigInteger.valueOf(1L)))
        val entryId = ChirSemanticId("block:entry")
        val baseId = ChirSemanticId("block:base")
        val recurseId = ChirSemanticId("block:recurse")
        val cmp = ChirBinaryExpression(ChirSemanticId("expr:cmp"), "eq", n, zero, bool)
        val sub = ChirBinaryExpression(ChirSemanticId("expr:sub"), "-", n, one, int)
        val recursiveCall =
            ChirCallExpression(
                ChirSemanticId("expr:recursive"),
                ChirFunctionValue(targetId, signature, "wrong_display_name"),
                listOf(ChirLocalValue(sub.semanticId, int, "next")),
                int,
            )
        val add =
            ChirBinaryExpression(
                ChirSemanticId("expr:add"),
                "+",
                ChirLocalValue(recursiveCall.semanticId, int, "recursive"),
                one,
                int,
            )
        val targetBlocks =
            listOf(
                ChirBlock(
                    entryId,
                    "entry",
                    listOf(cmp),
                    ChirConditionalBranchTerminator(
                        ChirSemanticId("term:branch"),
                        ChirLocalValue(cmp.semanticId, bool, "cmp"),
                        baseId,
                        recurseId,
                    ),
                ),
                ChirBlock(baseId, "base", emptyList(), ChirReturnTerminator(ChirSemanticId("term:base"), zero)),
                ChirBlock(
                    recurseId,
                    "recurse",
                    listOf(sub, recursiveCall, add),
                    ChirReturnTerminator(ChirSemanticId("term:recurse"), ChirLocalValue(add.semanticId, int, "result")),
                ),
            )
        val target = DefaultChirFunctionDeclaration(targetId, "countdown", int, listOf(parameter), targetBlocks, entryId)
        val sink =
            DefaultChirFunctionDeclaration(
                sinkId,
                "sink",
                void,
                listOf(parameter),
                emptyList(),
                ChirSemanticId("block:external"),
            )
        val call =
            ChirCallExpression(
                ChirSemanticId("expr:call"),
                ChirFunctionValue(if (unknown) ChirSemanticId("fn:missing") else targetId, signature, "not_the_symbol"),
                listOf(ChirConstantValue(ChirSemanticId("const:four"), if (wrongType) bool else int, ChirConstant.Integer(java.math.BigInteger.valueOf(4L)))),
                int,
            )
        val result = ChirLocalValue(call.semanticId, int, "call")
        val notify =
            ChirCallExpression(
                ChirSemanticId("expr:notify"),
                ChirImportedFunctionValue(sinkId, sinkSignature, "sink"),
                listOf(result),
                void,
            )
        val mainBlock =
            ChirBlock(
                ChirSemanticId("block:main"),
                "entry",
                listOf(call, notify),
                ChirReturnTerminator(ChirSemanticId("term:main"), result),
            )
        val main =
            DefaultChirFunctionDeclaration(
                ChirSemanticId("fn:main"),
                "entry_function",
                int,
                emptyList(),
                listOf(mainBlock),
                mainBlock.semanticId,
            )
        val module = ChirModule(ChirSemanticId("mod:calls"), "calls", listOf(main, target))
        return ChirPackage(ChirSemanticId("pkg:calls"), "calls", listOf(module), ChirPackageMembers(importedFunctions = listOf(sink)))
    }

    @Test
    fun `function address and indirect invocation execute through opaque pointers`() {
        val plan = lower(createIndirectPackage()).copy(targetTriple = "", dataLayout = "")
        val encoded = LlvmModulePlanCodec.encode(plan)
        assertEquals(plan, LlvmModulePlanCodec.decode(encoded))
        val instructions = plan.functions.flatMap { it.blocks }.flatMap { it.instructions }
        assertTrue(instructions.any { it.opcode == PlanOpcode.FUNCTION_ADDRESS })
        assertEquals(2, instructions.count { it.opcode == PlanOpcode.INDIRECT_CALL })
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(encoded)
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("call i32 %callback(i32"), ir)
        assertTrue(ir.contains("call void %notify(i32"), ir)
        assertTrue(ir.contains("ptr @increment") && ir.contains("ptr @sink"), ir)
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank())
        val directory = Files.createTempDirectory("cangjie-structured-indirect-")
        try {
            val input = directory.resolve("input.bc")
            val harness = directory.resolve("harness.ll")
            val linked = directory.resolve("linked.bc")
            val optimized = directory.resolve("optimized.bc")
            Files.write(input, artifacts[1])
            Files.writeString(
                harness,
                """
                @seen = global i32 -1
                define void @sink(i32 %v) {
                  store i32 %v, ptr @seen
                  ret void
                }
                declare i32 @entry_function()
                define i32 @main() {
                  %actual = call i32 @entry_function()
                  %seen_value = load i32, ptr @seen
                  %a = icmp eq i32 %actual, 42
                  %b = icmp eq i32 %seen_value, 42
                  %ok = and i1 %a, %b
                  %status = select i1 %ok, i32 0, i32 1
                  ret i32 %status
                }
                """.trimIndent(),
            )
            runLlvmTool(llvmDir, directory, "llvm-link", input.toString(), harness.toString(), "-o", linked.toString())
            runLlvmTool(llvmDir, directory, "opt", "-passes=default<O2>", linked.toString(), "-o", optimized.toString())
            runLlvmTool(llvmDir, directory, "lli", linked.toString())
            runLlvmTool(llvmDir, directory, "lli", optimized.toString())
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `rejects incompatible indirect signatures and malformed plan operands`() {
        assertThrows(CodegenLoweringException::class.java) { lower(createIndirectPackage(wrongSignature = true)) }
        val plan = lower(createIndirectPackage())
        val functions =
            plan.functions.map { function ->
                function.copy(
                    blocks =
                        function.blocks.map { block ->
                            block.copy(
                                instructions =
                                    block.instructions.map { instruction ->
                                        if (instruction.opcode == PlanOpcode.INDIRECT_CALL) {
                                            instruction.copy(operands = instruction.operands.dropLast(1))
                                        } else {
                                            instruction
                                        }
                                    },
                            )
                        },
                )
            }
        assertThrows(IllegalArgumentException::class.java) { plan.copy(functions = functions).validate() }
    }

    private fun createIndirectPackage(wrongSignature: Boolean = false): ChirPackage {
        val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val void = ChirResolvedTypeRef(ChirPrimitiveType.VOID)
        val callbackType = ChirResolvedTypeRef(ChirFunctionType(listOf(int), int))
        val notifyType = ChirResolvedTypeRef(ChirFunctionType(listOf(int), void))
        val invokeType = ChirResolvedTypeRef(ChirFunctionType(listOf(callbackType, notifyType), int))
        val incrementId = ChirSemanticId("fn:increment")
        val sinkId = ChirSemanticId("fn:sink")
        val invokeId = ChirSemanticId("fn:invoke")
        val incrementParam = DefaultChirVariableDeclaration(ChirSemanticId("param:x"), "x", int, false)
        val incrementValue = ChirParameterValue(incrementParam.semanticId, int, "x", incrementId)
        val add =
            ChirBinaryExpression(
                ChirSemanticId("expr:add"),
                "+",
                incrementValue,
                ChirConstantValue(ChirSemanticId("const:one"), int, ChirConstant.Integer(java.math.BigInteger.valueOf(1L))),
                int,
            )
        val incrementBlock =
            ChirBlock(
                ChirSemanticId("block:increment"),
                "entry",
                listOf(add),
                ChirReturnTerminator(ChirSemanticId("term:increment"), ChirLocalValue(add.semanticId, int, "result")),
            )
        val increment =
            DefaultChirFunctionDeclaration(
                incrementId,
                "increment",
                int,
                listOf(incrementParam),
                listOf(incrementBlock),
                incrementBlock.semanticId,
            )
        val sink =
            DefaultChirFunctionDeclaration(
                sinkId,
                "sink",
                void,
                listOf(incrementParam),
                emptyList(),
                ChirSemanticId("block:external"),
            )
        val callback = DefaultChirVariableDeclaration(ChirSemanticId("param:callback"), "callback", callbackType, false)
        val notify = DefaultChirVariableDeclaration(ChirSemanticId("param:notify"), "notify", notifyType, false)
        val call =
            ChirCallExpression(
                ChirSemanticId("expr:indirect"),
                ChirParameterValue(callback.semanticId, if (wrongSignature) notifyType else callbackType, "callback", invokeId),
                listOf(ChirConstantValue(ChirSemanticId("const:41"), int, ChirConstant.Integer(java.math.BigInteger.valueOf(41L)))),
                if (wrongSignature) void else int,
            )
        val result = ChirLocalValue(call.semanticId, int, "result")
        val notification =
            ChirCallExpression(
                ChirSemanticId("expr:notify"),
                ChirParameterValue(notify.semanticId, notifyType, "notify", invokeId),
                listOf(result),
                void,
            )
        val invokeBlock =
            ChirBlock(
                ChirSemanticId("block:invoke"),
                "entry",
                listOf(call, notification),
                ChirReturnTerminator(ChirSemanticId("term:invoke"), result),
            )
        val invoke =
            DefaultChirFunctionDeclaration(
                invokeId,
                "invoke",
                int,
                listOf(callback, notify),
                listOf(invokeBlock),
                invokeBlock.semanticId,
            )
        val entryCall =
            ChirCallExpression(
                ChirSemanticId("expr:entry"),
                ChirFunctionValue(invokeId, invokeType, "invoke"),
                listOf(
                    ChirFunctionValue(incrementId, callbackType, "not_the_symbol"),
                    ChirImportedFunctionValue(sinkId, notifyType, "not_sink"),
                ),
                int,
            )
        val entry =
            ChirBlock(
                ChirSemanticId("block:main"),
                "entry",
                listOf(entryCall),
                ChirReturnTerminator(ChirSemanticId("term:main"), ChirLocalValue(entryCall.semanticId, int, "result")),
            )
        val main =
            DefaultChirFunctionDeclaration(
                ChirSemanticId("fn:main"),
                "entry_function",
                int,
                emptyList(),
                listOf(entry),
                entry.semanticId,
            )
        val module = ChirModule(ChirSemanticId("mod:indirect"), "indirect", listOf(main, invoke, increment))
        return ChirPackage(ChirSemanticId("pkg:indirect"), "indirect", listOf(module), ChirPackageMembers(importedFunctions = listOf(sink)))
    }

    @Test
    fun `global definitions and external declarations execute native loads and stores`() {
        val plan = lower(createGlobalPackage()).copy(targetTriple = "", dataLayout = "")
        val encoded = LlvmModulePlanCodec.encode(plan)
        assertEquals(plan, LlvmModulePlanCodec.decode(encoded))
        assertEquals(listOf(40L, 1L, 0L, Long.MIN_VALUE, null), plan.globals.map { it.initializerConstantIndex?.let { index -> plan.constants[index].bits } ?: it.initializerBits })
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(encoded)
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("@counter = internal global i32 40, align 8"), ir)
        assertTrue(ir.contains("@step = private constant i32 1"), ir)
        assertTrue(ir.contains("@zero = hidden global ptr null"), ir)
        assertTrue(ir.contains("@negative_zero = constant double -0.000000e+00"), ir)
        assertTrue(ir.contains("@external_counter = external global i32"), ir)
        assertTrue(ir.contains("load i32, ptr @counter"), ir)
        assertTrue(ir.contains("store i32") && ir.contains("ptr @external_counter"), ir)
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank())
        val directory = Files.createTempDirectory("cangjie-structured-globals-")
        try {
            val input = directory.resolve("input.bc")
            val harness = directory.resolve("harness.ll")
            val linked = directory.resolve("linked.bc")
            val optimized = directory.resolve("optimized.bc")
            Files.write(input, artifacts[1])
            Files.writeString(
                harness,
                """
                @external_counter = global i32 1
                declare i32 @update_counter()
                define i32 @main() {
                  %actual = call i32 @update_counter()
                  %seen = load i32, ptr @external_counter
                  %a = icmp eq i32 %actual, 42
                  %b = icmp eq i32 %seen, 42
                  %ok = and i1 %a, %b
                  %status = select i1 %ok, i32 0, i32 1
                  ret i32 %status
                }
                """.trimIndent(),
            )
            runLlvmTool(llvmDir, directory, "llvm-link", input.toString(), harness.toString(), "-o", linked.toString())
            runLlvmTool(llvmDir, directory, "opt", "-passes=default<O2>", linked.toString(), "-o", optimized.toString())
            runLlvmTool(llvmDir, directory, "lli", linked.toString())
            runLlvmTool(llvmDir, directory, "lli", optimized.toString())
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `rejects unknown global identity invalid initializer and invalid alignment`() {
        assertThrows(CodegenLoweringException::class.java) { lower(createGlobalPackage(unknown = true)) }
        assertThrows(CodegenLoweringException::class.java) { lower(createGlobalPackage(initializer = ChirConstant.Text("not_a_constant"))) }
        assertThrows(IllegalArgumentException::class.java) { lower(createGlobalPackage(alignment = "3")) }
        val plan = lower(createGlobalPackage())
        assertThrows(IllegalArgumentException::class.java) { plan.copy(globals = plan.globals + plan.globals.first()).validate() }
    }

    private fun createGlobalPackage(
        unknown: Boolean = false,
        initializer: ChirConstant = ChirConstant.Integer(java.math.BigInteger.valueOf(40)),
        alignment: String = "8",
    ): ChirPackage {
        val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val ref = ChirResolvedTypeRef(ChirRefType(int, mutable = true))
        val pointer = ChirResolvedTypeRef(ChirCPointerType(int))
        val double = ChirResolvedTypeRef(ChirPrimitiveType.FLOAT64)
        val counter =
            DefaultChirVariableDeclaration(
                ChirSemanticId("global:counter"),
                "counter",
                int,
                true,
                setOf(
                    ChirStringAttribute("linkage", "internal"),
                    ChirStringAttribute("align", alignment),
                ),
                initializer = ChirTypedConstant(int, initializer),
            )
        val step =
            DefaultChirVariableDeclaration(
                ChirSemanticId("global:step"),
                "step",
                int,
                false,
                setOf(ChirStringAttribute("linkage", "private")),
                initializer = ChirTypedConstant(int, ChirConstant.Integer(java.math.BigInteger.ONE)),
            )
        val zero =
            DefaultChirVariableDeclaration(
                ChirSemanticId("global:zero"),
                "zero",
                pointer,
                true,
                setOf(ChirStringAttribute("visibility", "hidden")),
            )
        val negativeZero =
            DefaultChirVariableDeclaration(
                ChirSemanticId("global:negative_zero"),
                "negative_zero",
                double,
                false,
                initializer = ChirTypedConstant(double, ChirConstant.Float64((-0.0).toRawBits())),
            )
        val external = DefaultChirVariableDeclaration(ChirSemanticId("global:external"), "external_counter", int, true)
        val counterAddress = ChirGlobalValue(if (unknown) ChirSemanticId("global:missing") else counter.semanticId, ref, "wrong_counter")
        val stepAddress = ChirGlobalValue(step.semanticId, ref, "wrong_step")
        val externalAddress = ChirImportedVariableValue(external.semanticId, ref, "wrong_external")
        val a = ChirMemoryExpression(ChirSemanticId("expr:a"), "load", counterAddress, resultType = int)
        val b = ChirMemoryExpression(ChirSemanticId("expr:b"), "load", stepAddress, resultType = int)
        val c = ChirMemoryExpression(ChirSemanticId("expr:c"), "load", externalAddress, resultType = int)
        val sum =
            ChirBinaryExpression(
                ChirSemanticId("expr:sum"),
                "+",
                ChirLocalValue(a.semanticId, int, "a"),
                ChirLocalValue(b.semanticId, int, "b"),
                int,
            )
        val total =
            ChirBinaryExpression(
                ChirSemanticId("expr:total"),
                "+",
                ChirLocalValue(sum.semanticId, int, "sum"),
                ChirLocalValue(c.semanticId, int, "c"),
                int,
            )
        val value = ChirLocalValue(total.semanticId, int, "total")
        val store = ChirMemoryExpression(ChirSemanticId("expr:store"), "store", externalAddress, value)
        val block =
            ChirBlock(
                ChirSemanticId("block:entry"),
                "entry",
                listOf(a, b, c, sum, total, store),
                ChirReturnTerminator(ChirSemanticId("term:return"), value),
            )
        val function =
            DefaultChirFunctionDeclaration(
                ChirSemanticId("fn:update"),
                "update_counter",
                int,
                emptyList(),
                listOf(block),
                block.semanticId,
            )
        val module = ChirModule(ChirSemanticId("mod:globals"), "globals", listOf(function))
        return ChirPackage(
            ChirSemanticId("pkg:globals"),
            "globals",
            listOf(module),
            ChirPackageMembers(globalVariables = listOf(counter, step, zero, negativeZero), importedVariables = listOf(external)),
        )
    }

    private fun createOtherPackage(
        operator: String,
        source: ChirType,
        target: ChirType,
        unary: Boolean = false,
    ): ChirPackage {
        val fn = ChirSemanticId("fn:other")
        val parameterId = ChirSemanticId("param:x")
        val exprId = ChirSemanticId("expr:other")
        val entry = ChirSemanticId("block:entry")
        val sourceType = ChirResolvedTypeRef(source)
        val targetType = ChirResolvedTypeRef(target)
        val parameter = DefaultChirVariableDeclaration(parameterId, "x", sourceType, false)
        val value = ChirParameterValue(parameterId, sourceType, "x", fn)
        val operands =
            if (operator == "select") {
                listOf(
                    value,
                    ChirConstantValue(ChirSemanticId("const:left"), targetType, numberForType(target, 7L)),
                    ChirConstantValue(ChirSemanticId("const:right"), targetType, numberForType(target, 11L)),
                )
            } else {
                listOf(value)
            }
        val expression =
            if (unary) {
                ChirUnaryExpression(exprId, operator, value, targetType)
            } else {
                ChirOtherExpression(exprId, operator, operands, targetType)
            }
        val block =
            ChirBlock(
                entry,
                "entry",
                listOf(expression),
                ChirReturnTerminator(ChirSemanticId("term:return"), ChirLocalValue(exprId, targetType, "result")),
            )
        val function = DefaultChirFunctionDeclaration(fn, "other", targetType, listOf(parameter), listOf(block), entry)
        val module = ChirModule(ChirSemanticId("mod:other"), "other", listOf(function))
        return ChirPackage(ChirSemanticId("pkg:other"), "other", listOf(module))
    }

    private fun lower(pkg: ChirPackage, options: CodegenOptions = CodegenOptions()) =
        StructuredChirLowering(
            CGContext(pkg, options),
        ).lower(pkg.modules.single())

    @Test
    fun `native integers follow the selected CJNative target width and signedness`() {
        val targets = listOf(
            Triple("x86_64-pc-windows-msvc", "e-p:64:64", 64),
            Triple("aarch64-unknown-linux-gnu", "e-p:64:64", 64),
            Triple("armv7-unknown-linux-gnueabihf", "e-p:32:32", 32),
        )
        for ((triple, layout, width) in targets) {
            val options = CodegenOptions(targetTriple = triple, targetDataLayout = layout)
            for ((primitive, opcode) in listOf(
                ChirPrimitiveType.INT_NATIVE to PlanOpcode.SDIV,
                ChirPrimitiveType.UINT_NATIVE to PlanOpcode.UDIV,
            )) {
                val plan = lower(createPackage("/", primitive, rightParameter = true), options)
                val fn = plan.functions.single()
                assertEquals(width, plan.types.single { it.id == fn.returnType }.bitWidth)
                assertEquals(opcode, fn.blocks.single().instructions.first().opcode)
                assertEquals(plan, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(plan)))
            }
        }
        val arm = CodegenOptions(targetTriple = "armv7-unknown-linux-gnueabihf", targetDataLayout = "e-p:32:32")
        val tooLarge = ChirConstant.Integer(java.math.BigInteger.ONE.shiftLeft(31))
        assertThrows(CodegenLoweringException::class.java) {
            lower(createPackage("+", ChirPrimitiveType.INT_NATIVE, rightConstant = tooLarge), arm)
        }
        assertEquals(32, lower(createPackage("+", ChirPrimitiveType.UINT_NATIVE, rightConstant = tooLarge), arm)
            .types.single { it.kind == org.cangnova.cangjie.llvm.api.plan.PlanTypeKind.INTEGER }.bitWidth)
        assertThrows(CodegenLoweringException::class.java) {
            lower(createPackage("+", ChirPrimitiveType.INT_NATIVE), arm.copy(targetDataLayout = "e-p:64:64"))
        }
    }

    @Test
    fun `rejects text constants instead of decoding them in LLVM lowering`() {
        val failure = assertThrows(CodegenLoweringException::class.java) {
            lower(createPackage("+", rightConstant = ChirConstant.LegacyText("1")))
        }
        assertTrue(failure.message.orEmpty().contains("legacy payload"))
    }

    private fun numberForType(type: ChirType, number: Long): ChirConstant = when (type) {
        ChirPrimitiveType.FLOAT32 -> ChirConstant.Float32(number.toFloat().toRawBits())
        ChirPrimitiveType.FLOAT64 -> ChirConstant.Float64(number.toDouble().toRawBits())
        else -> ChirConstant.Integer(java.math.BigInteger.valueOf(number))
    }

    private fun createPackage(
        operator: String,
        primitive: ChirPrimitiveType = ChirPrimitiveType.INT32,
        comparison: Boolean = false,
        rightParameter: Boolean = false,
        rightConstant: ChirConstant = numberForType(primitive, 1),
    ): ChirPackage {
        val type = ChirResolvedTypeRef(primitive)
        val resultType = if (comparison) ChirResolvedTypeRef(ChirPrimitiveType.BOOL) else type
        val fnId = ChirSemanticId("fn:increment")
        val parameterId = ChirSemanticId("param:x")
        val exprId = ChirSemanticId("expr:add")
        val blockId = ChirSemanticId("block:entry")
        val parameter = DefaultChirVariableDeclaration(parameterId, "x", type, false)
        val rhsId = ChirSemanticId("param:y")
        val rhs = DefaultChirVariableDeclaration(rhsId, "y", type, false)
        val expression =
            ChirBinaryExpression(
                semanticId = exprId,
                operator = operator,
                left = ChirParameterValue(parameterId, type, "different-display-name", fnId),
                right =
                    if (rightParameter) {
                        ChirParameterValue(rhsId, type, "y", fnId)
                    } else {
                        ChirConstantValue(ChirSemanticId("const:one"), type, rightConstant)
                    },
                resultType = resultType,
            )
        val block =
            ChirBlock(
                semanticId = blockId,
                name = "entry",
                expressions = listOf(expression),
                terminator =
                    ChirReturnTerminator(
                        ChirSemanticId("term:return"),
                        ChirLocalValue(exprId, resultType, "another-display-name"),
                    ),
            )
        val params = if (rightParameter) listOf(parameter, rhs) else listOf(parameter)
        val function = DefaultChirFunctionDeclaration(fnId, "increment", resultType, params, listOf(block), blockId)
        val module = ChirModule(ChirSemanticId("mod:test"), "test", listOf(function))
        return ChirPackage(ChirSemanticId("pkg:test"), "test", listOf(module))
    }
}
