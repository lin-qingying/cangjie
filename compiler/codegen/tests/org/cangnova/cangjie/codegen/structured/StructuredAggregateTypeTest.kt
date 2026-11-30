package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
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
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.cangnova.cangjie.codegen.context.CGContext
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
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
        val node = plan.types.single { it.name == "struct.Node" }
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
        assertTrue(ir.contains("%struct.Node = type { i32, ptr, [3 x { i8, double }] }"), ir)
        assertTrue(ir.contains("@root = global %struct.Node zeroinitializer"), ir)
        assertTrue(ir.contains("alloca %struct.Node"), ir)
        assertTrue(ir.contains("store %struct.Node zeroinitializer"), ir)
        assertTrue(ir.contains("load %struct.Node"), ir)
        assertTrue(ir.contains("ret %struct.Node"), ir)
        assertTrue(artifacts[1].isNotEmpty())
    }

    @Test
    fun `rejects dynamic arrays recursive by-value structs and forward by-value plan dependencies`() {
        assertThrows(CodegenLoweringException::class.java) { lower(createPackage(length = null)) }
        assertThrows(CodegenLoweringException::class.java) { lower(createPackage(byValue = true)) }
        val plan = lower(createPackage())
        assertThrows(IllegalArgumentException::class.java) { plan.copy(types = plan.types.reversed()).validate() }
        val struct = plan.types.single { it.name == "struct.Node" }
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
                %struct.Node = type { i32, ptr, [3 x { i8, double }] }
                declare %struct.Node @make_zero()
                define i32 @main() {
                  %node = call %struct.Node @make_zero()
                  %number = extractvalue %struct.Node %node, 0
                  %next = extractvalue %struct.Node %node, 1
                  %nested = extractvalue %struct.Node %node, 2, 2, 1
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
            val version = ProcessBuilder(bin.resolve("llvm-config").toString(), "--version").start()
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
                    ProcessBuilder(listOf(bin.resolve(tool).toString()) + pointerMode + args)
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
            val version = ProcessBuilder(bin.resolve("llvm-config").toString(), "--version").start()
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
                    ProcessBuilder(listOf(bin.resolve(tool).toString()) + pointerMode + args)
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
        val array = ChirResolvedTypeRef(ChirRawArrayType(pair, 2))
        val record = ChirResolvedTypeRef(ChirTupleType(listOf(int, array)))
        val pointer = ChirResolvedTypeRef(ChirCPointerType(record))
        val intPointer = ChirResolvedTypeRef(ChirCPointerType(int))
        val fn = ChirSemanticId("fn:indexed")
        val valueParam = DefaultChirVariableDeclaration(ChirSemanticId("param:value"), "value", int, false)
        val indexParam = DefaultChirVariableDeclaration(ChirSemanticId("param:index"), "index", int, false)
        val value = ChirParameterValue(valueParam.semanticId, int, "value", fn)
        val dynamic = ChirParameterValue(indexParam.semanticId, int, "index", fn)

        fun c(n: Int) = ChirConstantValue(ChirSemanticId("const:$n"), int, n.toString())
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
                    ChirConstantValue(ChirSemanticId("const:zero"), record, "zeroinitializer"),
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

    private fun lower(pkg: ChirPackage) =
        StructuredChirLowering(CGContext(pkg, CodegenOptions(emitRuntimeDeclarations = false))).lower(pkg.modules.single())

    private fun createPackage(
        length: Int? = 3,
        byValue: Boolean = false,
    ): ChirPackage {
        val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val byte = ChirResolvedTypeRef(ChirPrimitiveType.INT8)
        val double = ChirResolvedTypeRef(ChirPrimitiveType.FLOAT64)
        val node = ChirResolvedTypeRef(ChirStructType("Node"))
        val ptr = ChirResolvedTypeRef(ChirCPointerType(node))
        val array = ChirResolvedTypeRef(ChirRawArrayType(ChirResolvedTypeRef(ChirTupleType(listOf(byte, double))), length))
        val fields =
            listOf(int, if (byValue) node else ptr, array).mapIndexed { index, type ->
                DefaultChirVariableDeclaration(ChirSemanticId("field:$index"), "field$index", type, true)
            }
        val declaration = DefaultChirStructDeclaration(ChirSemanticId("type:Node"), "Node", fieldDeclarations = fields)
        val root =
            DefaultChirVariableDeclaration(
                ChirSemanticId("global:root"),
                "root",
                node,
                true,
                setOf(ChirStringAttribute("initializer", "zeroinitializer")),
            )
        val alloc =
            ChirMemoryExpression(
                ChirSemanticId("expr:alloc"),
                "alloca",
                ChirConstantValue(ChirSemanticId("const:count"), int, "1"),
                resultType = ptr,
            )
        val address = ChirLocalValue(alloc.semanticId, ptr, "allocation")
        val store =
            ChirMemoryExpression(
                ChirSemanticId("expr:store"),
                "store",
                address,
                ChirConstantValue(ChirSemanticId("const:zero"), node, "zeroinitializer"),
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
