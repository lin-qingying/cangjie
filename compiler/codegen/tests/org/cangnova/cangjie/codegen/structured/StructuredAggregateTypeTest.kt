package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.codegen.resolveLlvmExecutable

import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId

import org.cangnova.cangjie.chir.core.type.ChirVArrayType

import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirConditionalBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirMemoryExpression
import org.cangnova.cangjie.chir.core.expression.ChirOtherExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.type.ChirCPointerType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirRawArrayType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirStructType
import org.cangnova.cangjie.chir.core.type.ChirTupleType
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirTypedConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantSymbolKind
import org.cangnova.cangjie.chir.core.type.ChirFunctionType
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.cangnova.cangjie.codegen.context.CGContext
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
import org.cangnova.cangjie.llvm.api.plan.PlanConstantKind
import org.cangnova.cangjie.llvm.api.plan.PlanOpcode
import org.cangnova.cangjie.llvm.api.plan.PlanOperand
import org.cangnova.cangjie.llvm.api.plan.PlanTypeKind
import org.cangnova.cangjie.llvm.jni.StructuredLlvmNative
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

class StructuredAggregateTypeTest {
    @Test
    fun `native aggregate types preserve nested layouts and recursive pointer fields`() {
        val pkg = createPackage()
        val plan = lower(pkg)
        val node = plan.types.single { it.name == "struct.sample_Node" }
        assertEquals(PlanTypeKind.STRUCT, node.kind)
        val fields = node.elements.map { id -> plan.types.single { it.id == id } }
        assertEquals(listOf(PlanTypeKind.INTEGER, PlanTypeKind.POINTER, PlanTypeKind.ARRAY), fields.map { it.kind })
        assertEquals(3, fields.last().arrayLength)
        val arrayElement = plan.types.single { it.id == fields.last().elements.single() }
        assertEquals(PlanTypeKind.STRUCT, arrayElement.kind)
        assertEquals(null, arrayElement.name)
        val encoded = LlvmModulePlanCodec.encode(plan)
        assertEquals(plan, LlvmModulePlanCodec.decode(encoded))
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(encoded)
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("%struct.sample_Node = type { i32, ptr, [3 x { i8, double }] }"), ir)
        assertTrue(ir.contains("@root = global %struct.sample_Node zeroinitializer"), ir)
        assertTrue(ir.contains("alloca %struct.sample_Node"), ir)
        assertTrue(ir.contains("store %struct.sample_Node zeroinitializer"), ir)
        assertTrue(ir.contains("load %struct.sample_Node"), ir)
        assertTrue(ir.contains("ret %struct.sample_Node"), ir)
        assertTrue(artifacts[1].isNotEmpty())
    }

    @Test
    fun `raw arrays use pointer storage while recursive and forward by-value dependencies are rejected`() {
        val dynamic = lower(createPackage(length = null))
        val field = dynamic.types.single { it.name == "struct.sample_Node" }.elements.last()
        assertEquals(PlanTypeKind.POINTER, dynamic.types.single { it.id == field }.kind)
        assertThrows(CodegenLoweringException::class.java) { lower(createPackage(byValue = true)) }
        val plan = lower(createPackage())
        assertThrows(IllegalArgumentException::class.java) { plan.copy(types = plan.types.reversed()).validate() }
        val struct = plan.types.single { it.name == "struct.sample_Node" }
        assertThrows(IllegalArgumentException::class.java) {
            plan.copy(types = plan.types.map { if (it.id == struct.id) it.copy(elements = listOf(it.id)) else it }).validate()
        }
    }

    @Test
    fun `aggregate zero value executes with nested fields before and after optimization`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank())
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val plan = lower(createPackage()).copy(targetTriple = "", dataLayout = "")
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))
        val directory = Files.createTempDirectory("cangjie-aggregate-")
        try {
            val input = directory.resolve("input.bc")
            val harness = directory.resolve("harness.ll")
            val linked = directory.resolve("linked.bc")
            val optimized = directory.resolve("optimized.bc")
            Files.write(input, artifacts[1])
            // Test-only LLVM consumer validates the aggregate returned by the native builder.
            Files.writeString(
                harness,
                """
                %struct.sample_Node = type { i32, ptr, [3 x { i8, double }] }
                declare %struct.sample_Node @make_zero()
                define i32 @main() {
                  %node = call %struct.sample_Node @make_zero()
                  %number = extractvalue %struct.sample_Node %node, 0
                  %next = extractvalue %struct.sample_Node %node, 1
                  %nested = extractvalue %struct.sample_Node %node, 2, 2, 1
                  %a = icmp eq i32 %number, 0
                  %b = icmp eq ptr %next, null
                  %c = fcmp oeq double %nested, 0.0
                  %ab = and i1 %a, %b
                  %ok = and i1 %ab, %c
                  %status = select i1 %ok, i32 0, i32 1
                  ret i32 %status
                }
                """.trimIndent(),
            )
            val bin = Path.of(llvmDir, "bin")
            val version = ProcessBuilder(bin.resolveLlvmExecutable("llvm-config").toString(), "--version").start()
            assertTrue(version.waitFor(10, TimeUnit.SECONDS))
            assertEquals(0, version.exitValue())
            val major =
                version.inputStream
                    .bufferedReader()
                    .use { it.readText() }
                    .trim()
                    .substringBefore('.')
                    .toInt()
            val pointerMode = if (major == 14) listOf("-opaque-pointers") else emptyList()

            fun run(
                tool: String,
                vararg args: String,
            ) {
                val log = directory.resolve("tool.log")
                val process =
                    ProcessBuilder(listOf(bin.resolveLlvmExecutable(tool).toString()) + pointerMode + args)
                        .redirectErrorStream(true)
                        .redirectOutput(log.toFile())
                        .start()
                try {
                    assertTrue(process.waitFor(30, TimeUnit.SECONDS), "$tool timed out")
                    assertEquals(0, process.exitValue(), "$tool: ${Files.readString(log)}")
                } finally {
                    if (process.isAlive) process.destroyForcibly()
                }
            }
            run("llvm-link", input.toString(), harness.toString(), "-o", linked.toString())
            run("opt", "-passes=default<O2>", linked.toString(), "-o", optimized.toString())
            run("lli", linked.toString())
            run("lli", optimized.toString())
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `native tuple operations and nested indexed GEP execute with dynamic array index`() {
        val plan = lower(createIndexedPackage()).copy(targetTriple = "", dataLayout = "")
        val encoded = LlvmModulePlanCodec.encode(plan)
        assertEquals(plan, LlvmModulePlanCodec.decode(encoded))
        val instructions =
            plan.functions
                .single()
                .blocks
                .single()
                .instructions
        assertTrue(instructions.any { it.opcode == PlanOpcode.INSERT_VALUE && it.operands.size == 5 })
        assertTrue(instructions.any { it.opcode == PlanOpcode.EXTRACT_VALUE && it.operands.size == 4 })
        val gep = instructions.single { it.opcode == PlanOpcode.INBOUNDS_GEP }
        assertEquals(6, gep.operands.size)
        assertEquals(PlanOperand.SignedInteger(1), gep.operands[3])
        assertTrue(gep.operands[4] is PlanOperand.Value)
        assertEquals(PlanOperand.SignedInteger(0), gep.operands[5])
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank())
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(encoded)
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("insertvalue"), ir)
        assertTrue(ir.contains("extractvalue"), ir)
        assertTrue(ir.contains("getelementptr inbounds"), ir)
        val directory = Files.createTempDirectory("cangjie-indexed-aggregate-")
        try {
            val input = directory.resolve("input.bc")
            val harness = directory.resolve("harness.ll")
            val linked = directory.resolve("linked.bc")
            val optimized = directory.resolve("optimized.bc")
            Files.write(input, artifacts[1])
            Files.writeString(
                harness,
                """
                declare i32 @indexed(i32, i32)
                define i32 @main() {
                  %a = call i32 @indexed(i32 42, i32 1)
                  %b = call i32 @indexed(i32 17, i32 0)
                  %c = icmp eq i32 %a, 84
                  %d = icmp eq i32 %b, 17
                  %ok = and i1 %c, %d
                  %status = select i1 %ok, i32 0, i32 1
                  ret i32 %status
                }
                """.trimIndent(),
            )
            val bin = Path.of(llvmDir, "bin")
            val version = ProcessBuilder(bin.resolveLlvmExecutable("llvm-config").toString(), "--version").start()
            assertTrue(version.waitFor(10, TimeUnit.SECONDS))
            assertEquals(0, version.exitValue())
            val major =
                version.inputStream
                    .bufferedReader()
                    .use { it.readText() }
                    .trim()
                    .substringBefore('.')
                    .toInt()
            val pointerMode = if (major == 14) listOf("-opaque-pointers") else emptyList()

            fun run(
                tool: String,
                vararg args: String,
            ) {
                val log = directory.resolve("tool.log")
                val process =
                    ProcessBuilder(listOf(bin.resolveLlvmExecutable(tool).toString()) + pointerMode + args)
                        .redirectErrorStream(true)
                        .redirectOutput(log.toFile())
                        .start()
                try {
                    assertTrue(process.waitFor(30, TimeUnit.SECONDS), "$tool timed out")
                    assertEquals(0, process.exitValue(), "$tool: ${Files.readString(log)}")
                } finally {
                    if (process.isAlive) process.destroyForcibly()
                }
            }
            run("llvm-link", input.toString(), harness.toString(), "-o", linked.toString())
            run("opt", "-passes=default<O2>", linked.toString(), "-o", optimized.toString())
            run("lli", linked.toString())
            run("lli", optimized.toString())
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `rejects out of range aggregate indices and dynamic struct fields`() {
        assertThrows(IllegalArgumentException::class.java) { lower(createIndexedPackage(badExtract = true)) }
        assertThrows(CodegenLoweringException::class.java) { lower(createIndexedPackage(dynamicField = true)) }
        val plan = lower(createIndexedPackage())
        val broken =
            plan.functions.map { function ->
                function.copy(
                    blocks =
                        function.blocks.map { block ->
                            block.copy(
                                instructions =
                                    block.instructions.map { instruction ->
                                        if (instruction.opcode == PlanOpcode.INBOUNDS_GEP) {
                                            instruction.copy(
                                                operands =
                                                    instruction.operands.toMutableList().apply {
                                                        this[3] =
                                                            PlanOperand.SignedInteger(99)
                                                    },
                                            )
                                        } else {
                                            instruction
                                        }
                                    },
                            )
                        },
                )
            }
        assertThrows(IllegalArgumentException::class.java) { plan.copy(functions = broken).validate() }
    }

    private fun createIndexedPackage(
        badExtract: Boolean = false,
        dynamicField: Boolean = false,
    ): ChirPackage {
        val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val pair = ChirResolvedTypeRef(ChirTupleType(listOf(int, int)))
        val array = ChirResolvedTypeRef(ChirVArrayType(pair, 2))
        val record = ChirResolvedTypeRef(ChirTupleType(listOf(int, array)))
        val pointer = ChirResolvedTypeRef(ChirCPointerType(record))
        val intPointer = ChirResolvedTypeRef(ChirCPointerType(int))
        val fn = ChirSemanticId("fn:indexed")
        val valueParam = DefaultChirVariableDeclaration(ChirSemanticId("param:value"), "value", int, false)
        val indexParam = DefaultChirVariableDeclaration(ChirSemanticId("param:index"), "index", int, false)
        val value = ChirParameterValue(valueParam.semanticId, int, "value", fn)
        val dynamic = ChirParameterValue(indexParam.semanticId, int, "index", fn)

        fun c(n: Int) = ChirConstantValue(ChirSemanticId("const:$n"), int, ChirConstant.Integer(java.math.BigInteger.valueOf(n.toLong())))
        val pack = ChirOtherExpression(ChirSemanticId("expr:pack"), "chir.tuple_pack", listOf(value, c(0)), pair)
        val extract =
            ChirOtherExpression(
                ChirSemanticId("expr:extract"),
                "chir.tuple_extract",
                listOf(ChirLocalValue(pack.semanticId, pair, "packed"), c(0)),
                int,
            )
        val insert =
            ChirOtherExpression(
                ChirSemanticId("expr:insert"),
                "insertvalue",
                listOf(
                    ChirConstantValue(ChirSemanticId("const:zero"), record, ChirConstant.Zero),
                    ChirLocalValue(extract.semanticId, int, "extracted"),
                    c(1),
                    c(0),
                    c(0),
                ),
                record,
            )
        val nested =
            ChirOtherExpression(
                ChirSemanticId("expr:nested"),
                "extractvalue",
                listOf(ChirLocalValue(insert.semanticId, record, "inserted"), c(1), c(if (badExtract) 2 else 0), c(0)),
                int,
            )
        val alloc = ChirMemoryExpression(ChirSemanticId("expr:alloc"), "alloca", c(1), resultType = pointer)
        val address = ChirLocalValue(alloc.semanticId, pointer, "alloc")
        val init =
            ChirMemoryExpression(ChirSemanticId("expr:init"), "store", address, ChirLocalValue(insert.semanticId, record, "inserted"))
        val gep =
            ChirOtherExpression(
                ChirSemanticId("expr:gep"),
                "gep.indices.inbounds",
                listOf(address, c(0), if (dynamicField) dynamic else c(1), dynamic, c(0)),
                intPointer,
            )
        val field = ChirLocalValue(gep.semanticId, intPointer, "field")
        val write = ChirMemoryExpression(ChirSemanticId("expr:write"), "store", field, ChirLocalValue(nested.semanticId, int, "nested"))
        val read = ChirMemoryExpression(ChirSemanticId("expr:read"), "load", field, resultType = int)
        val whole = ChirMemoryExpression(ChirSemanticId("expr:whole"), "load", address, resultType = record)
        val fixed =
            ChirOtherExpression(
                ChirSemanticId("expr:fixed"),
                "extractvalue",
                listOf(ChirLocalValue(whole.semanticId, record, "whole"), c(1), c(1), c(0)),
                int,
            )
        val sum =
            ChirBinaryExpression(
                ChirSemanticId("expr:sum"),
                "+",
                ChirLocalValue(read.semanticId, int, "read"),
                ChirLocalValue(fixed.semanticId, int, "fixed"),
                int,
            )
        val block =
            ChirBlock(
                ChirSemanticId("block:entry"),
                "entry",
                listOf(pack, extract, insert, nested, alloc, init, gep, write, read, whole, fixed, sum),
                ChirReturnTerminator(ChirSemanticId("term:return"), ChirLocalValue(sum.semanticId, int, "sum")),
            )
        val function = DefaultChirFunctionDeclaration(fn, "indexed", int, listOf(valueParam, indexParam), listOf(block), block.semanticId)
        return ChirPackage(
            ChirSemanticId("pkg:indexed"),
            "indexed",
            listOf(ChirModule(ChirSemanticId("mod:indexed"), "indexed", listOf(function))),
        )
    }

    @Test
    fun `aggregate PHI and select merge array and tuple values and execute correctly`() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank())
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        for (array in listOf(false, true)) {
            val plan = lower(createMergePackage(array)).copy(targetTriple = "", dataLayout = "")
            val encoded = LlvmModulePlanCodec.encode(plan)
            assertEquals(plan, LlvmModulePlanCodec.decode(encoded))
            val artifacts = StructuredLlvmNative.buildModuleFromPlan(encoded)
            val ir = artifacts[0].toString(Charsets.UTF_8)
            val type = if (array) "[2 x i32]" else "{ i32, i32 }"
            assertTrue(ir.contains("phi $type"), ir)
            assertTrue(ir.contains("select i1") && ir.contains("$type zeroinitializer"), ir)
            val directory = Files.createTempDirectory("cangjie-aggregate-merge-")
            try {
                val input = directory.resolve("input.bc")
                val harness = directory.resolve("harness.ll")
                val linked = directory.resolve("linked.bc")
                val optimized = directory.resolve("optimized.bc")
                Files.write(input, artifacts[1])
                Files.writeString(
                    harness,
                    """
                    declare i32 @merge(i1, i1, i32)
                    define i32 @main() {
                      %a = call i32 @merge(i1 true, i1 true, i32 42)
                      %b = call i32 @merge(i1 false, i1 true, i32 42)
                      %c = call i32 @merge(i1 true, i1 false, i32 42)
                      %d = call i32 @merge(i1 false, i1 false, i32 42)
                      %x = icmp eq i32 %a, 42
                      %y = icmp eq i32 %b, 0
                      %z = icmp eq i32 %c, 0
                      %w = icmp eq i32 %d, 0
                      %xy = and i1 %x, %y
                      %zw = and i1 %z, %w
                      %ok = and i1 %xy, %zw
                      %status = select i1 %ok, i32 0, i32 1
                      ret i32 %status
                    }
                    """.trimIndent(),
                )
                val bin = Path.of(llvmDir, "bin")
                val version = ProcessBuilder(bin.resolveLlvmExecutable("llvm-config").toString(), "--version").start()
                assertTrue(version.waitFor(10, TimeUnit.SECONDS))
                assertEquals(0, version.exitValue())
                val major =
                    version.inputStream
                        .bufferedReader()
                        .use { it.readText() }
                        .trim()
                        .substringBefore('.')
                        .toInt()
                val pointerMode = if (major == 14) listOf("-opaque-pointers") else emptyList()

                fun run(
                    tool: String,
                    vararg args: String,
                ) {
                    val log = directory.resolve("tool.log")
                    val process =
                        ProcessBuilder(listOf(bin.resolveLlvmExecutable(tool).toString()) + pointerMode + args)
                            .redirectErrorStream(true)
                            .redirectOutput(log.toFile())
                            .start()
                    try {
                        assertTrue(process.waitFor(30, TimeUnit.SECONDS), "$tool timed out")
                        assertEquals(0, process.exitValue(), "$tool: ${Files.readString(log)}")
                    } finally {
                        if (process.isAlive) process.destroyForcibly()
                    }
                }
                run("llvm-link", input.toString(), harness.toString(), "-o", linked.toString())
                run("opt", "-passes=default<O2>", linked.toString(), "-o", optimized.toString())
                run("lli", linked.toString())
                run("lli", optimized.toString())
            } finally {
                directory.toFile().deleteRecursively()
            }
        }
    }

    @Test
    fun `rejects invalid aggregate PHI literals and incompatible select arms`() {
        val plan = lower(createMergePackage(false))

        fun modified(
            opcode: PlanOpcode,
            change: (List<PlanOperand>) -> List<PlanOperand>,
        ) = plan.copy(
            functions =
                plan.functions.map { fn ->
                    fn.copy(
                        blocks =
                            fn.blocks.map { block ->
                                block.copy(
                                    instructions =
                                        block.instructions.map { ins ->
                                            if (ins.opcode == opcode) ins.copy(operands = change(ins.operands)) else ins
                                        },
                                )
                            },
                    )
                },
        )
        val invalid =
            modified(PlanOpcode.PHI) { operands ->
                operands.map { if (it is PlanOperand.Constant) PlanOperand.SignedInteger(1) else it }
            }
        assertThrows(IllegalArgumentException::class.java) { invalid.validate() }
        val wrongArm =
            modified(PlanOpcode.SELECT) { operands ->
                listOf(operands[0], operands[0], operands[2])
            }
        assertThrows(IllegalArgumentException::class.java) { wrongArm.validate() }
    }

    private fun createMergePackage(array: Boolean): ChirPackage {
        val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val bool = ChirResolvedTypeRef(ChirPrimitiveType.BOOL)
        val aggregate = ChirResolvedTypeRef(if (array) ChirVArrayType(int, 2) else ChirTupleType(listOf(int, int)))
        val fn = ChirSemanticId("fn:merge")
        val branch = DefaultChirVariableDeclaration(ChirSemanticId("param:branch"), "branch", bool, false)
        val choose = DefaultChirVariableDeclaration(ChirSemanticId("param:choose"), "choose", bool, false)
        val number = DefaultChirVariableDeclaration(ChirSemanticId("param:number"), "number", int, false)
        val branchValue = ChirParameterValue(branch.semanticId, bool, "branch", fn)
        val chooseValue = ChirParameterValue(choose.semanticId, bool, "choose", fn)
        val numberValue = ChirParameterValue(number.semanticId, int, "number", fn)
        val entry = ChirSemanticId("block:entry")
        val yes = ChirSemanticId("block:yes")
        val no = ChirSemanticId("block:no")
        val join = ChirSemanticId("block:join")
        val zero = ChirConstantValue(ChirSemanticId("const:zero"), aggregate, ChirConstant.Zero)
        val index = ChirConstantValue(ChirSemanticId("const:index"), int, ChirConstant.Integer(java.math.BigInteger.valueOf(0L)))
        val insert = ChirOtherExpression(ChirSemanticId("expr:insert"), "insertvalue", listOf(zero, numberValue, index), aggregate)
        val phi =
            ChirOtherExpression(
                ChirSemanticId("expr:phi"),
                "phi",
                listOf(
                    ChirLocalValue(insert.semanticId, aggregate, "inserted", attributes = setOf(ChirStringAttribute("pred", yes.value))),
                    zero.copy(attributes = setOf(ChirStringAttribute("pred", no.value))),
                ),
                aggregate,
            )
        val select =
            ChirOtherExpression(
                ChirSemanticId("expr:select"),
                "select",
                listOf(chooseValue, ChirLocalValue(phi.semanticId, aggregate, "merged"), zero),
                aggregate,
            )
        val extract =
            ChirOtherExpression(
                ChirSemanticId("expr:extract"),
                "extractvalue",
                listOf(ChirLocalValue(select.semanticId, aggregate, "selected"), index),
                int,
            )
        val blocks =
            listOf(
                ChirBlock(entry, "entry", emptyList(), ChirConditionalBranchTerminator(ChirSemanticId("term:entry"), branchValue, yes, no)),
                ChirBlock(yes, "yes", listOf(insert), ChirBranchTerminator(ChirSemanticId("term:yes"), join)),
                ChirBlock(no, "no", emptyList(), ChirBranchTerminator(ChirSemanticId("term:no"), join)),
                ChirBlock(
                    join,
                    "join",
                    listOf(phi, select, extract),
                    ChirReturnTerminator(ChirSemanticId("term:return"), ChirLocalValue(extract.semanticId, int, "result")),
                ),
            )
        val function = DefaultChirFunctionDeclaration(fn, "merge", int, listOf(branch, choose, number), blocks, entry)
        return ChirPackage(
            ChirSemanticId("pkg:merge"),
            "merge",
            listOf(ChirModule(ChirSemanticId("mod:merge"), "merge", listOf(function))),
        )
    }

    @Test
    fun `nonzero nested aggregate and symbol initializers execute native bitcode`() {
        val pkg = createConstantPackage()
        val plan = lower(pkg).copy(targetTriple = "", dataLayout = "")
        val encoded = LlvmModulePlanCodec.encode(plan)
        assertEquals(plan, LlvmModulePlanCodec.decode(encoded))
        assertTrue(plan.constants.any { it.kind == PlanConstantKind.GLOBAL_ADDRESS })
        assertTrue(plan.constants.any { it.kind == PlanConstantKind.FUNCTION_ADDRESS })
        assertTrue(plan.constants.any { it.kind == PlanConstantKind.AGGREGATE })
        assertTrue(plan.globals.first().initializerConstantIndex != null)
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank())
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(encoded)
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("@root = global %struct.sample_Node { i32 42, ptr @later"), ir)
        assertTrue(ir.contains("@callback = constant ptr @make_zero"), ir)
        assertTrue(ir.contains("double -0.000000e+00"), ir)
        val directory = Files.createTempDirectory("cangjie-constant-table-")
        try {
            val input = directory.resolve("input.bc")
            val harness = directory.resolve("harness.ll")
            val linked = directory.resolve("linked.bc")
            val optimized = directory.resolve("optimized.bc")
            Files.write(input, artifacts[1])
            Files.writeString(
                harness,
                """
                %struct.sample_Node = type { i32, ptr, [3 x { i8, double }] }
                @root = external global %struct.sample_Node
                @callback = external constant ptr
                define i32 @main() {
                  %node = load %struct.sample_Node, ptr @root
                  %v = extractvalue %struct.sample_Node %node, 0
                  %p = extractvalue %struct.sample_Node %node, 1
                  %later = load i32, ptr %p
                  %f = extractvalue %struct.sample_Node %node, 2, 2, 1
                  %zero = extractvalue %struct.sample_Node %node, 2, 0, 1
                  %bits = bitcast double %zero to i64
                  %fn = load ptr, ptr @callback
                  %result = call %struct.sample_Node %fn()
                  %field = extractvalue %struct.sample_Node %result, 0
                  %a = icmp eq i32 %v, 42
                  %b = icmp eq i32 %later, 17
                  %c = fcmp oeq double %f, 2.5
                  %d = icmp eq i64 %bits, -9223372036854775808
                  %e = icmp eq i32 %field, 42
                  %ab = and i1 %a, %b
                  %cd = and i1 %c, %d
                  %abcd = and i1 %ab, %cd
                  %ok = and i1 %abcd, %e
                  %status = select i1 %ok, i32 0, i32 1
                  ret i32 %status
                }
                """.trimIndent(),
            )
            val bin = Path.of(llvmDir, "bin")
            val version = ProcessBuilder(bin.resolveLlvmExecutable("llvm-config").toString(), "--version").start()
            assertTrue(version.waitFor(10, TimeUnit.SECONDS))
            assertEquals(0, version.exitValue())
            val major =
                version.inputStream
                    .bufferedReader()
                    .use { it.readText() }
                    .trim()
                    .substringBefore('.')
                    .toInt()
            val pointerMode = if (major == 14) listOf("-opaque-pointers") else emptyList()

            fun run(
                tool: String,
                vararg args: String,
            ) {
                val log = directory.resolve("tool.log")
                val process =
                    ProcessBuilder(listOf(bin.resolveLlvmExecutable(tool).toString()) + pointerMode + args)
                        .redirectErrorStream(true)
                        .redirectOutput(log.toFile())
                        .start()
                try {
                    assertTrue(process.waitFor(30, TimeUnit.SECONDS), "$tool timed out")
                    assertEquals(0, process.exitValue(), "$tool: ${Files.readString(log)}")
                } finally {
                    if (process.isAlive) process.destroyForcibly()
                }
            }
            run("llvm-link", input.toString(), harness.toString(), "-o", linked.toString())
            run("opt", "-passes=default<O2>", linked.toString(), "-o", optimized.toString())
            run("lli", linked.toString())
            run("lli", optimized.toString())
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `rejects malformed aggregate literals and invalid constant dependencies`() {
        assertThrows(CodegenLoweringException::class.java) { lower(createConstantPackage(malformed = true)) }
        assertThrows(CodegenLoweringException::class.java) {
            lower(createConstantPackage(target = ChirSemanticId("global:missing")))
        }
        val plan = lower(createConstantPackage())
        val root = plan.globals.first().initializerConstantIndex!!
        val broken =
            plan.constants.mapIndexed { index, constant ->
                if (index == root) constant.copy(references = listOf(root) + constant.references.drop(1)) else constant
            }
        assertThrows(IllegalArgumentException::class.java) { plan.copy(constants = broken).validate() }
    }

    private fun createConstantPackage(
        target: ChirSemanticId = ChirSemanticId("global:later"),
        malformed: Boolean = false,
    ): ChirPackage {
        val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val byte = ChirResolvedTypeRef(ChirPrimitiveType.INT8)
        val double = ChirResolvedTypeRef(ChirPrimitiveType.FLOAT64)
        val node = ChirResolvedTypeRef(ChirStructType(ChirTypeDeclarationId("sample", "Node")))
        val pointer = ChirResolvedTypeRef(ChirCPointerType(int))
        val tuple = ChirResolvedTypeRef(ChirTupleType(listOf(byte, double)))
        val array = ChirResolvedTypeRef(ChirVArrayType(tuple, 3L))
        val callbackType = ChirResolvedTypeRef(ChirFunctionType(emptyList(), node))
        fun integer(n: Long) = ChirConstant.Integer(java.math.BigInteger.valueOf(n))
        fun pair(n: Long, f: Double) = ChirTypedConstant(tuple, ChirConstant.Aggregate(listOf(
            ChirTypedConstant(byte, integer(n)),
            ChirTypedConstant(double, ChirConstant.Float64(f.toRawBits())),
        )))
        val members = listOf(
            ChirTypedConstant(int, integer(42)),
            ChirTypedConstant(pointer, ChirConstant.SymbolAddress(target, ChirConstantSymbolKind.GLOBAL)),
            ChirTypedConstant(array, ChirConstant.Aggregate(listOf(pair(7, -0.0), ChirTypedConstant(tuple, ChirConstant.Zero), pair(9, 2.5)))),
        )
        val pkg = createPackage(initializer = ChirConstant.Aggregate(if (malformed) members.take(1) else members), pointerFieldToInt = true)
        val callback =
            DefaultChirVariableDeclaration(
                ChirSemanticId("global:callback"),
                "callback",
                callbackType,
                false,
                initializer = ChirTypedConstant(callbackType, ChirConstant.SymbolAddress(ChirSemanticId("fn:zero"), ChirConstantSymbolKind.FUNCTION)),
            )
        val later =
            DefaultChirVariableDeclaration(
                ChirSemanticId("global:later"),
                "later",
                int,
                true,
                initializer = ChirTypedConstant(int, integer(17)),
            )
        return pkg.copy(members = pkg.members.copy(globalVariables = pkg.members.globalVariables + listOf(callback, later)))
    }

    private fun lower(pkg: ChirPackage) =
        StructuredChirLowering(CGContext(pkg, CodegenOptions())).lower(pkg.modules.single())

    private fun createPackage(
        length: Int? = 3,
        byValue: Boolean = false,
        initializer: ChirConstant = ChirConstant.Zero,
        pointerFieldToInt: Boolean = false,
    ): ChirPackage {
        val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val byte = ChirResolvedTypeRef(ChirPrimitiveType.INT8)
        val double = ChirResolvedTypeRef(ChirPrimitiveType.FLOAT64)
        val node = ChirResolvedTypeRef(ChirStructType(ChirTypeDeclarationId("sample", "Node")))
        val ptr = ChirResolvedTypeRef(ChirCPointerType(node))
        val array = ChirResolvedTypeRef(if (length == null) ChirRawArrayType(ChirResolvedTypeRef(ChirTupleType(listOf(byte, double)))) else ChirVArrayType(ChirResolvedTypeRef(ChirTupleType(listOf(byte, double))), length.toLong()))
        val fields =
            listOf(int, if (byValue) node else if (pointerFieldToInt) ChirResolvedTypeRef(ChirCPointerType(int)) else ptr, array).mapIndexed { index, type ->
                DefaultChirVariableDeclaration(ChirSemanticId("field:$index"), "field$index", type, true)
            }
        val declaration = DefaultChirStructDeclaration(ChirSemanticId("type:Node"), "Node", ChirTypeDeclarationId("sample", "Node"), fieldDeclarations = fields)
        val root =
            DefaultChirVariableDeclaration(
                ChirSemanticId("global:root"),
                "root",
                node,
                true,
                initializer = ChirTypedConstant(node, initializer),
            )
        val alloc =
            ChirMemoryExpression(
                ChirSemanticId("expr:alloc"),
                "alloca",
                ChirConstantValue(ChirSemanticId("const:count"), int, ChirConstant.Integer(java.math.BigInteger.valueOf(1L))),
                resultType = ptr,
            )
        val address = ChirLocalValue(alloc.semanticId, ptr, "allocation")
        val store =
            ChirMemoryExpression(
                ChirSemanticId("expr:store"),
                "store",
                address,
                ChirConstantValue(ChirSemanticId("const:zero"), node, initializer),
            )
        val load = ChirMemoryExpression(ChirSemanticId("expr:load"), "load", address, resultType = node)
        val block =
            ChirBlock(
                ChirSemanticId("block:entry"),
                "entry",
                listOf(alloc, store, load),
                ChirReturnTerminator(ChirSemanticId("term:return"), ChirLocalValue(load.semanticId, node, "result")),
            )
        val function =
            DefaultChirFunctionDeclaration(
                ChirSemanticId("fn:zero"),
                "make_zero",
                node,
                emptyList(),
                listOf(block),
                block.semanticId,
            )
        return ChirPackage(
            ChirSemanticId("pkg:aggregate"),
            "aggregate",
            listOf(ChirModule(ChirSemanticId("mod:aggregate"), "aggregate", listOf(function))),
            ChirPackageMembers(globalVariables = listOf(root)),
            typeDefinitions = listOf(declaration),
        )
    }
}
