package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.cangnova.cangjie.codegen.context.CGContext
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlan
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
import org.cangnova.cangjie.llvm.api.plan.PlanBlock
import org.cangnova.cangjie.llvm.api.plan.PlanBlockId
import org.cangnova.cangjie.llvm.api.plan.PlanFunction
import org.cangnova.cangjie.llvm.api.plan.PlanGlobalLinkage
import org.cangnova.cangjie.llvm.api.plan.PlanInstruction
import org.cangnova.cangjie.llvm.api.plan.PlanOpcode
import org.cangnova.cangjie.llvm.api.plan.PlanOperand
import org.cangnova.cangjie.llvm.api.plan.PlanValueId
import org.cangnova.cangjie.llvm.jni.StructuredLlvmNative
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

class StructuredPackageInitializationTest {
    @Test
    fun `merged module maps both initialization entries to native function addresses`() {
        val pkg = createPackage()
        val plan = lowering(pkg).lower(pkg.modules.single())
        assertEquals(plan, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(plan)))
        assertEquals(listOf("pkg_init", "literal_init"), plan.globals.map { plan.functions[it.initializerFunctionIndex!!].name })
        assertTrue(plan.globals.all { !it.mutable && it.linkage == PlanGlobalLinkage.INTERNAL && it.initializerBits == null })
        requireNative()
        val ir = materialize(plan)[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("@cangjie.package.init = internal constant ptr @pkg_init"), ir)
        assertTrue(ir.contains("@cangjie.package.literal_init = internal constant ptr @literal_init"), ir)
    }

    @Test
    fun `split module declares external entry targets and links without duplicate definitions`() {
        val pkg = createPackage()
        val packageModule = ChirModule(ChirSemanticId("mod:package"), "package", emptyList())
        val lower = lowering(pkg)
        val packagePlan = lower.lower(packageModule).copy(targetTriple = "", dataLayout = "")
        val modulePlan = lower.lower(pkg.modules.single(), emitPackageDefinitions = false).copy(targetTriple = "", dataLayout = "")
        assertTrue(
            packagePlan.functions
                .single { it.name == "literal_init" }
                .blocks
                .isEmpty(),
        )
        assertTrue(
            modulePlan.functions
                .single { it.name == "literal_init" }
                .blocks
                .isNotEmpty(),
        )
        assertTrue(modulePlan.globals.isEmpty())
        requireNative()
        val packageArtifacts = materialize(withEntryReader(packagePlan))
        val moduleArtifacts = materialize(modulePlan)
        val packageIr = packageArtifacts[0].toString(Charsets.UTF_8)
        assertTrue(packageIr.contains("declare i32 @literal_init()"), packageIr)
        assertFalse(moduleArtifacts[0].toString(Charsets.UTF_8).contains("@cangjie.package.init"))
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank())
        val directory = Files.createTempDirectory("cangjie-package-init-")
        try {
            val a = directory.resolve("package.bc")
            val b = directory.resolve("module.bc")
            val linked = directory.resolve("linked.ll")
            Files.write(a, packageArtifacts[1])
            Files.write(b, moduleArtifacts[1])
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
            val log = directory.resolve("link.log")
            val process =
                ProcessBuilder(
                    listOf(bin.resolve("llvm-link").toString()) + pointerMode +
                        listOf(a.toString(), b.toString(), "-S", "-o", linked.toString()),
                ).redirectErrorStream(true).redirectOutput(log.toFile()).start()
            try {
                assertTrue(process.waitFor(30, TimeUnit.SECONDS), "llvm-link timed out")
                assertEquals(0, process.exitValue(), Files.readString(log))
            } finally {
                if (process.isAlive) process.destroyForcibly()
            }
            val ir = Files.readString(linked)
            assertTrue(ir.contains("@cangjie.package.literal_init = internal constant ptr @literal_init"), ir)
            assertTrue(ir.contains("define i32 @literal_init()"), ir)
            assertFalse(ir.contains("declare i32 @literal_init()"), ir)
            val execution =
                ProcessBuilder(
                    listOf(bin.resolve("lli").toString()) + pointerMode + listOf(linked.toString()),
                ).redirectErrorStream(true).redirectOutput(log.toFile()).start()
            try {
                assertTrue(execution.waitFor(30, TimeUnit.SECONDS), "lli timed out")
                assertEquals(11, execution.exitValue(), Files.readString(log))
            } finally {
                if (execution.isAlive) execution.destroyForcibly()
            }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `rejects absent entry targets and invalid function initializer index`() {
        val pkg = createPackage()
        val broken = pkg.copy(packageInitFunctionId = ChirSemanticId("fn:missing"))
        assertThrows(CodegenLoweringException::class.java) { lowering(broken).lower(broken.modules.single()) }
        val plan = lowering(pkg).lower(pkg.modules.single())
        val invalid = plan.globals.first().copy(initializerFunctionIndex = plan.functions.size)
        assertThrows(IllegalArgumentException::class.java) { plan.copy(globals = listOf(invalid)).validate() }
        val conflicting = plan.globals.first().copy(initializerBits = 0)
        assertThrows(IllegalArgumentException::class.java) { plan.copy(globals = listOf(conflicting)).validate() }
    }

    // Test-only consumer: keep the internal mapping alive through linking and invoke its address.
    private fun withEntryReader(plan: LlvmModulePlan): LlvmModulePlan {
        val index = plan.globals.indexOfFirst { it.name == "cangjie.package.literal_init" }
        val pointer = plan.globals[index].type
        val result = plan.functions[plan.globals[index].initializerFunctionIndex!!].returnType
        val address = PlanValueId(0)
        val callee = PlanValueId(1)
        val value = PlanValueId(2)
        val instructions =
            listOf(
                PlanInstruction(address, pointer, PlanOpcode.GLOBAL_ADDRESS, listOf(PlanOperand.Global(index))),
                PlanInstruction(callee, pointer, PlanOpcode.LOAD, listOf(PlanOperand.Value(address), PlanOperand.SignedInteger(0))),
                PlanInstruction(value, result, PlanOpcode.INDIRECT_CALL, listOf(PlanOperand.Value(callee), PlanOperand.Type(result))),
                PlanInstruction(null, null, PlanOpcode.RETURN, listOf(PlanOperand.Value(value))),
            )
        val main = PlanFunction("main", result, emptyList(), listOf(PlanBlock(PlanBlockId(0), "entry", instructions)))
        return plan.copy(functions = plan.functions + main)
    }

    private fun requireNative() {
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
    }

    private fun materialize(plan: LlvmModulePlan) = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))

    private fun lowering(pkg: ChirPackage) = StructuredChirLowering(CGContext(pkg, CodegenOptions(emitRuntimeDeclarations = false)))

    private fun createPackage(): ChirPackage {
        val init = function("pkg_init", "7")
        val literal = function("literal_init", "11")
        return ChirPackage(
            ChirSemanticId("pkg:entries"),
            "entries",
            listOf(ChirModule(ChirSemanticId("mod:entries"), "entries", listOf(literal))),
            ChirPackageMembers(globalFunctions = listOf(init)),
            packageInitFunctionId = init.semanticId,
            packageLiteralInitFunctionId = literal.semanticId,
        )
    }

    private fun function(
        name: String,
        literal: String,
    ): DefaultChirFunctionDeclaration {
        val type = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val block =
            ChirBlock(
                ChirSemanticId("block:$name"),
                "entry",
                emptyList(),
                ChirReturnTerminator(ChirSemanticId("term:$name"), ChirConstantValue(ChirSemanticId("const:$name"), type, literal)),
            )
        return DefaultChirFunctionDeclaration(ChirSemanticId("fn:$name"), name, type, emptyList(), listOf(block), block.semanticId)
    }
}
