package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.codegen.resolveLlvmExecutable

import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId

import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.checker.DefaultChirValidator
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirConditionalBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirInstanceInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectAllocateExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectConstructExpression
import org.cangnova.cangjie.chir.core.expression.ChirOtherExpression
import org.cangnova.cangjie.chir.core.expression.ChirThisConstructorCallExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.serializer.ChirPackageCodec
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirStructType
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.cangnova.cangjie.codegen.context.CGContext
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlan
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
import org.cangnova.cangjie.llvm.api.plan.PlanOpcode
import org.cangnova.cangjie.llvm.api.plan.PlanTypeKind
import org.cangnova.cangjie.llvm.jni.StructuredLlvmNative
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.math.BigInteger
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

class StructuredStructConstructionTest {
    private val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
    private val bool = ChirResolvedTypeRef(ChirPrimitiveType.BOOL)
    private val unit = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
    private val pair = ChirResolvedTypeRef(ChirStructType(ChirTypeDeclarationId("sample", "Pair")))
    private val ownerId = id("type:Pair")
    private val rootId = id("fn:Pair:root")
    private val delegatedId = id("fn:Pair:delegated")

    private fun id(name: String) = ChirSemanticId(name)
    private fun number(name: String, n: Long) = ChirConstantValue(id("const:$name"), int, ChirConstant.Integer(BigInteger.valueOf(n)))
    private fun local(name: String, type: ChirResolvedTypeRef = int) = ChirLocalValue(id("expr:$name"), type, name)

    @Test
    fun `constructs values in a loop with overloaded constructors and one reusable stack slot`() {
        val pkg = fixture()
        val module = ChirModule(id("mod:merged"), "merged", pkg.modules.flatMap { it.declarations })
        val plan = lower(pkg, module)
        assertEquals(plan, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(plan)))
        val constructors = plan.functions.filter { it.name.startsWith("cangjie.constructor.") }
        assertEquals(2, constructors.map { it.name }.distinct().size)
        assertEquals(listOf(2, 3), constructors.map { it.parameters.size }.sorted())
        constructors.forEach { fn ->
            assertEquals(PlanTypeKind.POINTER, plan.types.single { it.id == fn.parameters.first().type }.kind)
        }
        assertEquals(2, plan.types.single { it.kind == PlanTypeKind.STRUCT }.elements.size)
        val main = plan.functions.single { it.name == "main" }
        assertEquals(1, main.blocks.first().instructions.count { it.opcode == PlanOpcode.ALLOCA })
        assertTrue(main.blocks.drop(1).none { block -> block.instructions.any { it.opcode == PlanOpcode.ALLOCA } })
        assertEquals(2, constructors.flatMap { it.blocks }.flatMap { it.instructions }.count { it.opcode == PlanOpcode.INBOUNDS_GEP })
        assertEquals(2, constructors.flatMap { it.blocks }.flatMap { it.instructions }.count { it.opcode == PlanOpcode.STORE })
        assertEquals(1, constructors.flatMap { it.blocks }.flatMap { it.instructions }.count { it.opcode == PlanOpcode.CALL })
        requireNative()
        execute(listOf(plan))
    }

    @Test
    fun `links struct constructor definitions and declarations across modules`() {
        val pkg = fixture()
        val definition = lower(pkg, pkg.modules.first(), false)
        val consumer = lower(pkg, pkg.modules.last(), false)
        val definitions = definition.functions.filter { it.name.startsWith("cangjie.constructor.") }
        val declarations = consumer.functions.filter { it.name.startsWith("cangjie.constructor.") }
        assertTrue(definitions.all { it.blocks.isNotEmpty() })
        assertTrue(declarations.all { it.blocks.isEmpty() })
        assertEquals(definitions.map { it.name }.toSet(), declarations.map { it.name }.toSet())
        requireNative()
        execute(listOf(definition, consumer))
    }

    @Test
    fun `rejects missing field initialization and wrong nominal allocation type`() {
        val missing = fixture(missingField = true)
        val error = assertThrows(CodegenLoweringException::class.java) { lower(missing, missing.modules.first()) }
        assertTrue(error.message.orEmpty().contains("without initializing field"))
        val wrong = fixture(wrongType = true)
        assertThrows(CodegenLoweringException::class.java) { lower(wrong, wrong.modules.last()) }
    }

    private fun lower(pkg: ChirPackage, module: ChirModule, definitions: Boolean = true): LlvmModulePlan =
        StructuredChirLowering(CGContext(pkg, CodegenOptions()))
            .lower(module, definitions)

    private fun fixture(missingField: Boolean = false, wrongType: Boolean = false): ChirPackage {
        val x = DefaultChirVariableDeclaration(id("field:x"), "x", int, false)
        val y = DefaultChirVariableDeclaration(id("field:y"), "y", int, false)
        val a = DefaultChirVariableDeclaration(id("param:a"), "a", int, false)
        val b = DefaultChirVariableDeclaration(id("param:b"), "b", int, false)
        val n = DefaultChirVariableDeclaration(id("param:n"), "n", int, false)
        val rootBlock = ChirBlock(
            id("block:root"), "entry",
            listOf(
                ChirInstanceInitializeExpression(id("expr:init_x"), x.semanticId, ChirParameterValue(a.semanticId, int, a.name, rootId)),
                ChirInstanceInitializeExpression(id("expr:init_y"), y.semanticId, ChirParameterValue(b.semanticId, int, b.name, rootId)),
            ).let { if (missingField) it.take(1) else it },
            ChirReturnTerminator(id("term:root")),
        )
        val root = DefaultChirFunctionDeclaration(rootId, "init", unit, listOf(a, b), listOf(rootBlock), rootBlock.semanticId, constructedTypeId = ownerId)
        val arg = ChirParameterValue(n.semanticId, int, n.name, delegatedId)
        val plus = ChirBinaryExpression(id("expr:plus"), "+", arg, number("one", 1), int)
        val delegatedBlock = ChirBlock(
            id("block:delegated"), "entry",
            listOf(plus, ChirThisConstructorCallExpression(id("expr:delegate"), rootId, listOf(arg, local("plus")))),
            ChirReturnTerminator(id("term:delegated")),
        )
        val delegated = DefaultChirFunctionDeclaration(
            delegatedId, "init", unit, listOf(n), listOf(delegatedBlock), delegatedBlock.semanticId, constructedTypeId = ownerId,
        )
        val owner = DefaultChirStructDeclaration(ownerId, "Pair", ChirTypeDeclarationId("sample", "Pair"), fieldDeclarations = listOf(x, y), memberDeclarations = listOf(x, y, root, delegated))
        val entry = id("block:entry")
        val header = id("block:header")
        val body = id("block:body")
        val exit = id("block:exit")
        fun phi(name: String, next: String) = ChirOtherExpression(
            id("expr:$name"), "phi",
            listOf(
                number("initial_$name", 0).copy(attributes = setOf(ChirStringAttribute("pred", entry.value))),
                local(next).copy(attributes = setOf(ChirStringAttribute("pred", body.value))),
            ), int,
        )
        val type = if (wrongType) ChirResolvedTypeRef(ChirStructType(ChirTypeDeclarationId("sample", "Other"), listOf(int, int))) else pair
        val allocation = ChirObjectAllocateExpression(id("expr:alloc"), ownerId, type)
        val construction = ChirObjectConstructExpression(id("expr:construct"), allocation.semanticId, delegatedId, listOf(local("i")), type)
        val first = ChirOtherExpression(id("expr:first"), "extractvalue", listOf(local("construct", type), number("index_x", 0)), int)
        val second = ChirOtherExpression(id("expr:second"), "extractvalue", listOf(local("construct", type), number("index_y", 1)), int)
        val blocks = listOf(
            ChirBlock(entry, "entry", emptyList(), ChirBranchTerminator(id("term:entry"), header)),
            ChirBlock(
                header, "header",
                listOf(phi("i", "next_i"), phi("sum", "next_sum"), ChirBinaryExpression(id("expr:cmp"), "lt", local("i"), number("limit", 4), bool)),
                ChirConditionalBranchTerminator(id("term:header"), local("cmp", bool), body, exit),
            ),
            ChirBlock(
                body, "body",
                listOf(
                    allocation, construction, first, second,
                    ChirBinaryExpression(id("expr:pair_sum"), "+", local("first"), local("second"), int),
                    ChirBinaryExpression(id("expr:next_sum"), "+", local("sum"), local("pair_sum"), int),
                    ChirBinaryExpression(id("expr:next_i"), "+", local("i"), number("step", 1), int),
                ),
                ChirBranchTerminator(id("term:body"), header),
            ),
            ChirBlock(exit, "exit", emptyList(), ChirReturnTerminator(id("term:exit"), local("sum"))),
        )
        val main = DefaultChirFunctionDeclaration(id("fn:main"), "main", int, emptyList(), blocks, entry)
        val declarations = listOf(owner) + if (wrongType) listOf(
            DefaultChirStructDeclaration(
                id("type:Other"), "Other", ChirTypeDeclarationId("sample", "Other"),
                fieldDeclarations = listOf(
                    DefaultChirVariableDeclaration(id("field:Other:x"), "x", int, false),
                    DefaultChirVariableDeclaration(id("field:Other:y"), "y", int, false),
                ),
            ),
        ) else emptyList()
        val pkg = ChirPackage(
            id("pkg:sample"), "sample",
            listOf(ChirModule(id("mod:types"), "types", declarations), ChirModule(id("mod:main"), "main", listOf(main))),
        )
        if (!missingField && !wrongType) {
            val report = DefaultChirValidator().validatePackage(pkg)
            assertFalse(report.hasErrors, report.issues.toString())
        }
        if (wrongType) return pkg
        return ChirPackageCodec.deserialize(ChirPackageCodec.serialize(pkg)).also { assertEquals(pkg, it) }
    }

    private fun requireNative() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        assumeTrue(!System.getenv("LLVM_DIR").isNullOrBlank())
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
    }

    private fun execute(plans: List<LlvmModulePlan>) {
        val directory = Files.createTempDirectory("cangjie-struct-construction-")
        try {
            val inputs = plans.mapIndexed { index, plan ->
                val artifacts = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan.copy(targetTriple = "", dataLayout = "")))
                directory.resolve("input-$index.bc").also { Files.write(it, artifacts[1]) }.toString()
            }
            val bin = Path.of(System.getenv("LLVM_DIR"), "bin")
            val version = ProcessBuilder(bin.resolveLlvmExecutable("llvm-config").toString(), "--version").start()
            assertTrue(version.waitFor(10, TimeUnit.SECONDS))
            assertEquals(0, version.exitValue())
            val major = version.inputStream.bufferedReader().use { it.readText() }.trim().substringBefore('.').toInt()
            val flags = if (major == 14) listOf("-opaque-pointers") else emptyList()
            fun run(tool: String, expected: Int, vararg args: String) {
                val log = directory.resolve("tool.log")
                val process = ProcessBuilder(listOf(bin.resolveLlvmExecutable(tool).toString()) + flags + args)
                    .redirectErrorStream(true).redirectOutput(log.toFile()).start()
                try {
                    assertTrue(process.waitFor(30, TimeUnit.SECONDS), "$tool timed out")
                    assertEquals(expected, process.exitValue(), "$tool: ${Files.readString(log)}")
                } finally {
                    if (process.isAlive) process.destroyForcibly()
                }
            }
            val linked = directory.resolve("linked.bc")
            val optimized = directory.resolve("optimized.bc")
            run("llvm-link", 0, *(inputs + listOf("-o", linked.toString())).toTypedArray())
            run("opt", 0, "-passes=default<O2>", linked.toString(), "-o", optimized.toString())
            // Four constructed pairs: (0,1), (1,2), (2,3), (3,4).
            run("lli", 16, linked.toString())
            run("lli", 16, optimized.toString())
        } finally {
            directory.toFile().deleteRecursively()
        }
    }
}
