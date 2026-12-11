package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.codegen.resolveLlvmExecutable

import org.cangnova.cangjie.chir.core.checker.DefaultChirValidator
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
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
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.cangnova.cangjie.codegen.context.CGContext
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
import org.cangnova.cangjie.llvm.jni.StructuredLlvmNative
import org.junit.jupiter.api.Assertions.assertArrayEquals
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

class StructuredRuntimeInitializationTest {
    private val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
    private val unit = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)

    private fun id(name: String) = ChirSemanticId(name)

    private fun number(n: Long) = ChirConstant.Integer(BigInteger.valueOf(n))

    @Test
    fun `runtime initialized immutable globals retain ordered stores through serialization and native execution`() {
        val original = fixture()
        assertFalse(DefaultChirValidator().validatePackage(original).hasErrors)
        val pkg = ChirPackageCodec.deserialize(ChirPackageCodec.serialize(original))
        assertEquals(original, pkg)
        assertArrayEquals(ChirPackageCodec.serialize(original), ChirPackageCodec.serialize(pkg))
        val plan = lower(pkg).copy(targetTriple = "", dataLayout = "")
        assertTrue(plan.globals.filter { it.name in setOf("first", "second") }.all { it.mutable && it.initializerBits == 0L })
        val encoded = LlvmModulePlanCodec.encode(plan)
        assertEquals(plan, LlvmModulePlanCodec.decode(encoded))
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank())
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(encoded)
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("@first = global i32 0"), ir)
        assertTrue(ir.contains("@second = global i32 0"), ir)
        assertTrue(ir.contains("@llvm.global_ctors"), ir)
        assertTrue(ir.contains("store i32") && ir.contains("ptr @first"), ir)
        val directory = Files.createTempDirectory("cangjie-runtime-init-")
        try {
            val input = directory.resolve("input.bc")
            val harness = directory.resolve("harness.ll")
            val linked = directory.resolve("linked.bc")
            val optimized = directory.resolve("optimized.bc")
            Files.write(input, artifacts[1])
            Files.writeString(
                harness,
                """
                @first = external global i32
                @second = external global i32
                define i32 @main() {
                  %a = load i32, ptr @first
                  %b = load i32, ptr @second
                  %x = icmp eq i32 %a, 41
                  %y = icmp eq i32 %b, 42
                  %ok = and i1 %x, %y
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
    fun `rejects duplicate missing imported conflicting and wrong-owner runtime initialization`() {
        val pkg = fixture()
        val init = pkg.members.globalFunctions.single() as DefaultChirFunctionDeclaration
        val block = init.blocks.single()
        val first = block.expressions.filterIsInstance<ChirGlobalInitializeExpression>().first()
        val global = pkg.members.globalVariables.first() as DefaultChirVariableDeclaration

        fun changed(expression: ChirGlobalInitializeExpression): ChirPackage =
            pkg.copy(
                members =
                    pkg.members.copy(
                        globalFunctions =
                            listOf(
                                init.copy(
                                    blocks =
                                        listOf(
                                            block.copy(expressions = listOf(expression) + block.expressions.drop(1)),
                                        ),
                                ),
                            ),
                    ),
            )
        val invalid =
            listOf(
                changed(first.copy(target = id("global:missing"))),
                changed(
                    first.copy(
                        value = ChirConstantValue(id("const:wrong"), ChirResolvedTypeRef(ChirPrimitiveType.BOOL), ChirConstant.Bool(true)),
                    ),
                ),
                pkg.copy(packageInitFunctionId = null),
                pkg.copy(
                    members =
                        pkg.members.copy(
                            globalVariables =
                                listOf(global.copy(initializer = ChirTypedConstant(int, number(5)))) +
                                    pkg.members.globalVariables.drop(1),
                        ),
                ),
                pkg.copy(
                    members = pkg.members.copy(globalVariables = pkg.members.globalVariables.drop(1), importedVariables = listOf(global)),
                ),
                pkg.copy(
                    members =
                        pkg.members.copy(
                            globalFunctions =
                                listOf(
                                    init.copy(
                                        blocks =
                                            listOf(
                                                block.copy(
                                                    expressions = block.expressions + first.copy(semanticId = id("expr:duplicate")),
                                                ),
                                            ),
                                    ),
                                ),
                        ),
                ),
            )
        invalid.forEach {
            assertTrue(DefaultChirValidator().validatePackage(it).issues.any { issue -> issue.code == "INVALID_GLOBAL_INITIALIZATION" })
            assertThrows(CodegenLoweringException::class.java) { lower(it) }
        }
    }

    private fun lower(pkg: ChirPackage) =
        StructuredChirLowering(CGContext(pkg, CodegenOptions())).lower(pkg.modules.single())

    private fun fixture(): ChirPackage {
        val first = DefaultChirVariableDeclaration(id("global:first"), "first", int, false)
        val second = DefaultChirVariableDeclaration(id("global:second"), "second", int, false)
        val address = ChirGlobalValue(first.semanticId, ChirResolvedTypeRef(ChirRefType(int, false)), first.name)
        val initFirst =
            ChirGlobalInitializeExpression(
                id("expr:init:first"),
                first.semanticId,
                ChirConstantValue(id("const:forty-one"), int, number(41)),
            )
        val load = ChirMemoryExpression(id("expr:load"), "load", address, resultType = int)
        val sum =
            ChirBinaryExpression(
                id("expr:sum"),
                "+",
                ChirLocalValue(load.semanticId, int, "load"),
                ChirConstantValue(id("const:one"), int, number(1)),
                int,
            )
        val initSecond =
            ChirGlobalInitializeExpression(id("expr:init:second"), second.semanticId, ChirLocalValue(sum.semanticId, int, "sum"))
        val block =
            ChirBlock(
                id("block:entry"),
                "entry",
                listOf(initFirst, load, sum, initSecond),
                ChirReturnTerminator(id("term:return")),
            )
        val init = DefaultChirFunctionDeclaration(id("fn:init"), "pkg_init", unit, emptyList(), listOf(block), block.semanticId)
        return ChirPackage(
            id("pkg:runtime"),
            "runtime",
            listOf(ChirModule(id("mod:runtime"), "runtime", emptyList())),
            ChirPackageMembers(globalVariables = listOf(first, second), globalFunctions = listOf(init)),
            packageInitFunctionId = init.semanticId,
        )
    }
}
