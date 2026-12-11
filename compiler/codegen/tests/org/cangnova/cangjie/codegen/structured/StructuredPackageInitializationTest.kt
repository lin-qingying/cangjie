package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.codegen.resolveLlvmExecutable

import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId

import org.cangnova.cangjie.chir.core.checker.DefaultChirValidator
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirExpression
import org.cangnova.cangjie.chir.core.expression.ChirGlobalInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirMemoryExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.serializer.ChirPackageCodec
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirRefType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirGlobalValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirTypedConstant
import org.cangnova.cangjie.chir.core.value.ChirValue
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.cangnova.cangjie.codegen.context.CGContext
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlan
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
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

class StructuredPackageInitializationTest {
    private val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
    private val unit = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)

    private fun id(name: String) = ChirSemanticId(name)

    @Test
    fun `merged module defines static storage independently of instance layout and executes ordered initializers`() {
        val pkg = fixture()
        val plan = lowering(pkg).lower(pkg.modules.single())
        assertEquals(plan, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(plan)))
        assertEquals(listOf("literal_init", "pkg_init"), plan.initializerFunctions.map { plan.functions[it].name })
        assertEquals(2, plan.globals.size)
        assertTrue(plan.globals.all { it.name.startsWith("cangjie.static.") })
        assertEquals(2, plan.globals.map { it.name }.distinct().size)
        assertTrue(plan.globals.all { it.mutable })
        assertEquals(1, plan.globals.count { it.initializerConstantIndex != null })
        assertEquals(1, plan.globals.count { it.initializerBits == 0L })
        assertTrue(plan.types.filter { it.kind == PlanTypeKind.STRUCT }.all { it.elements.size == 1 })
        requireNative()
        val artifacts = materialize(plan)
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("@llvm.global_ctors = appending global [1 x"), ir)
        val dispatcher = ir.substringAfter("define internal void @cangjie.module.initialize()").substringBefore("}")
        val literalCall = dispatcher.indexOf("call void @literal_init()")
        val dynamicCall = dispatcher.indexOf("call void @pkg_init()")
        assertTrue(literalCall >= 0 && dynamicCall > literalCall, dispatcher)
        assertTrue(ir.contains("define internal void @literal_init()"), ir)
        assertTrue(ir.contains("define internal void @pkg_init()"), ir)
        execute(listOf(artifacts[1]))
    }

    @Test
    fun `split module declares static storage and links without duplicate initialization`() {
        val pkg = fixture()
        val packageModule = ChirModule(id("mod:package"), "package", emptyList())
        val lower = lowering(pkg)
        val packagePlan = lower.lower(packageModule)
        val modulePlan = lower.lower(pkg.modules.single(), emitPackageDefinitions = false)
        assertEquals(listOf("literal_init", "pkg_init"), packagePlan.initializerFunctions.map { packagePlan.functions[it].name })
        assertTrue(packagePlan.functions.single { it.name == "literal_init" }.blocks.isEmpty())
        assertTrue(modulePlan.functions.single { it.name == "literal_init" }.blocks.isNotEmpty())
        assertTrue(modulePlan.initializerFunctions.isEmpty())
        assertEquals(packagePlan.globals.map { it.name }, modulePlan.globals.map { it.name })
        assertTrue(modulePlan.globals.all { it.initializerBits == null && it.initializerConstantIndex == null })
        requireNative()
        val packageArtifacts = materialize(packagePlan)
        val moduleArtifacts = materialize(modulePlan)
        val packageIr = packageArtifacts[0].toString(Charsets.UTF_8)
        assertTrue(packageIr.contains("declare void @literal_init()"), packageIr)
        assertTrue(packageIr.contains("@llvm.global_ctors = appending global [1 x"), packageIr)
        assertFalse(moduleArtifacts[0].toString(Charsets.UTF_8).contains("@llvm.global_ctors"))
        execute(listOf(packageArtifacts[1], moduleArtifacts[1]))
    }

    @Test
    fun `rejects absent duplicate and non void initializer functions`() {
        val pkg = fixture()
        val broken = pkg.copy(packageInitFunctionId = id("fn:missing"))
        assertThrows(CodegenLoweringException::class.java) { lowering(broken).lower(broken.modules.single()) }
        val plan = lowering(pkg).lower(pkg.modules.single())
        assertThrows(IllegalArgumentException::class.java) { plan.copy(initializerFunctions = listOf(plan.functions.size)).validate() }
        assertThrows(IllegalArgumentException::class.java) { plan.copy(initializerFunctions = List(2) { plan.initializerFunctions.first() }).validate() }
        assertThrows(IllegalArgumentException::class.java) {
            plan.copy(initializerFunctions = listOf(plan.functions.indexOfFirst { it.name == "main" })).validate()
        }
    }

    private fun requireNative() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        assumeTrue(!System.getenv("LLVM_DIR").isNullOrBlank())
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
    }

    private fun materialize(plan: LlvmModulePlan) =
        StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan.copy(targetTriple = "", dataLayout = "")))

    private fun execute(bitcode: List<ByteArray>) {
        val directory = Files.createTempDirectory("cangjie-static-init-")
        try {
            val inputs = bitcode.mapIndexed { index, bytes ->
                directory.resolve("input-$index.bc").also { Files.write(it, bytes) }.toString()
            }
            val linked = directory.resolve("linked.bc")
            val optimized = directory.resolve("optimized.bc")
            val bin = Path.of(System.getenv("LLVM_DIR"), "bin")
            val version = ProcessBuilder(bin.resolveLlvmExecutable("llvm-config").toString(), "--version").start()
            assertTrue(version.waitFor(10, TimeUnit.SECONDS))
            assertEquals(0, version.exitValue())
            val major = version.inputStream.bufferedReader().use { it.readText() }.trim().substringBefore('.').toInt()
            val pointerMode = if (major == 14) listOf("-opaque-pointers") else emptyList()

            fun run(tool: String, expected: Int = 0, vararg args: String) {
                val log = directory.resolve("tool.log")
                val process = ProcessBuilder(listOf(bin.resolveLlvmExecutable(tool).toString()) + pointerMode + args)
                    .redirectErrorStream(true).redirectOutput(log.toFile()).start()
                try {
                    assertTrue(process.waitFor(30, TimeUnit.SECONDS), "$tool timed out")
                    assertEquals(expected, process.exitValue(), "$tool: ${Files.readString(log)}")
                } finally {
                    if (process.isAlive) process.destroyForcibly()
                }
            }

            run("llvm-link", 0, *(inputs + listOf("-o", linked.toString())).toTypedArray())
            run("opt", 0, "-passes=default<O2>", linked.toString(), "-o", optimized.toString())
            // The first phase increments 40 to 41, and the second initializes a
            // different field to 42. Reversed or repeated initialization changes
            // the result, including when the initialization function is in another module.
            run("lli", 83, linked.toString())
            run("lli", 83, optimized.toString())
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    private fun lowering(pkg: ChirPackage) =
        StructuredChirLowering(CGContext(pkg, CodegenOptions()))

    private fun constant(name: String, n: Long) =
        ChirConstantValue(id("const:$name"), int, ChirConstant.Integer(BigInteger.valueOf(n)))

    private fun address(variable: DefaultChirVariableDeclaration) =
        ChirGlobalValue(variable.semanticId, ChirResolvedTypeRef(ChirRefType(variable.type, variable.mutable)), variable.name)

    private fun load(name: String, variable: DefaultChirVariableDeclaration) =
        ChirMemoryExpression(id("expr:$name"), "load", address(variable), resultType = int)

    private fun value(expression: ChirExpression) = ChirLocalValue(expression.semanticId, int, expression.semanticId.value)

    private fun function(name: String, expressions: List<ChirExpression>, result: ChirValue? = null): DefaultChirFunctionDeclaration {
        val block = ChirBlock(id("block:$name"), "entry", expressions, ChirReturnTerminator(id("term:$name"), result))
        return DefaultChirFunctionDeclaration(id("fn:$name"), name, result?.type ?: unit, emptyList(), listOf(block), block.semanticId)
    }

    private fun fixture(): ChirPackage {
        val firstOwner = id("type:First")
        val secondOwner = id("type:Second")
        val first = DefaultChirVariableDeclaration(
            id("field:First.shared"), "shared", int, true,
            initializer = ChirTypedConstant(int, ChirConstant.Integer(BigInteger.valueOf(40))),
            staticOwnerId = firstOwner,
        )
        val second = DefaultChirVariableDeclaration(id("field:Second.shared"), "shared", int, false, staticOwnerId = secondOwner)
        val instance = DefaultChirVariableDeclaration(id("field:Second.instance"), "instance", int, true)
        val firstClass = DefaultChirClassDeclaration(firstOwner, "First", ChirTypeDeclarationId("sample", "First"), memberDeclarations = listOf(first))
        val secondStruct = DefaultChirStructDeclaration(secondOwner, "Second", ChirTypeDeclarationId("sample", "Second"), fieldDeclarations = listOf(instance), memberDeclarations = listOf(instance, second),
        )
        val before = load("literal_load", first)
        val increment = ChirBinaryExpression(id("expr:increment"), "+", value(before), constant("literal_one", 1), int)
        val literal = function("literal_init", listOf(
            before, increment, ChirMemoryExpression(id("expr:literal_store"), "store", address(first), value(increment)),
        ))
        val after = load("dynamic_load", first)
        val computed = ChirBinaryExpression(id("expr:computed"), "+", value(after), constant("dynamic_one", 1), int)
        val init = function("pkg_init", listOf(after, computed, ChirGlobalInitializeExpression(id("expr:initialize"), second.semanticId, value(computed))))
        val a = load("main_first", first)
        val b = load("main_second", second)
        val sum = ChirBinaryExpression(id("expr:sum"), "+", value(a), value(b), int)
        val main = function("main", listOf(a, b, sum), value(sum))
        val pkg = ChirPackage(
            id("pkg:entries"), "entries",
            listOf(ChirModule(id("mod:entries"), "entries", listOf(firstClass, secondStruct, literal, main))),
            ChirPackageMembers(globalFunctions = listOf(init)),
            packageInitFunctionId = init.semanticId,
            packageLiteralInitFunctionId = literal.semanticId,
        )
        val report = DefaultChirValidator().validatePackage(pkg)
        assertFalse(report.hasErrors, report.issues.toString())
        return ChirPackageCodec.deserialize(ChirPackageCodec.serialize(pkg)).also { assertEquals(pkg, it) }
    }
}
