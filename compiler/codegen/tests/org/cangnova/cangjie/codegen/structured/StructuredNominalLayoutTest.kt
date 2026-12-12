package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.codegen.resolveLlvmExecutable

import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId

import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirEnumDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirMemoryExpression
import org.cangnova.cangjie.chir.core.expression.ChirOtherExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.type.ChirBoxType
import org.cangnova.cangjie.chir.core.type.ChirStructType
import org.cangnova.cangjie.chir.core.type.ChirEnumCaseType
import org.cangnova.cangjie.chir.core.type.ChirEnumType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirRefType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirTypedConstant
import org.cangnova.cangjie.chir.core.value.ChirGlobalValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.cangnova.cangjie.codegen.context.CGContext
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
import org.cangnova.cangjie.llvm.jni.StructuredLlvmNative
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

class StructuredNominalLayoutTest {
    @Test
    fun `struct tag enum and box layouts execute without runtime declarations`() {
        val plan = lower(fixture()).copy(targetTriple = "", dataLayout = "")
        val encoded = LlvmModulePlanCodec.encode(plan)
        assertEquals(plan, LlvmModulePlanCodec.decode(encoded))
        val record = plan.types.single { it.name == "struct.sample_Record" }
        assertEquals(listOf("enum.sample_Choice", "box.int32"), record.elements.map { id -> plan.types.single { it.id == id }.name })
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val llvmDir = System.getenv("LLVM_DIR").orEmpty()
        assumeTrue(llvmDir.isNotBlank())
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(encoded)
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("%struct.sample_Record = type { %enum.sample_Choice, %box.int32 }"), ir)
        assertTrue(ir.contains("%enum.sample_Choice = type { i32 }"), ir)
        assertTrue(ir.contains("%box.int32 = type { i32 }"), ir)
        val directory = Files.createTempDirectory("cangjie-nominal-layout-")
        try {
            val input = directory.resolve("input.bc")
            val harness = directory.resolve("harness.ll")
            val linked = directory.resolve("linked.bc")
            val optimized = directory.resolve("optimized.bc")
            Files.write(input, artifacts[1])
            Files.writeString(
                harness,
                """
                declare i32 @get_value()
                define i32 @main() {
                  %actual = call i32 @get_value()
                  %ok = icmp eq i32 %actual, 43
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
    fun `rejects payload enums missing enum metadata and runtime attributes`() {
        assertThrows(CodegenLoweringException::class.java) { lower(fixture(payload = true)) }
        assertThrows(CodegenLoweringException::class.java) { lower(fixture(missingCases = true)) }
        assertThrows(CodegenLoweringException::class.java) { lower(fixture(runtime = true)) }
    }

    private fun lower(pkg: ChirPackage) =
        StructuredChirLowering(CGContext(pkg, CodegenOptions())).lower(pkg.modules.single())

    private fun fixture(
        payload: Boolean = false,
        missingCases: Boolean = false,
        runtime: Boolean = false,
    ): ChirPackage {
        val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val enum =
            ChirResolvedTypeRef(
                ChirEnumType(
                    ChirTypeDeclarationId("sample", "Choice"),
                    if (missingCases) {
                        emptyList()
                    } else {
                        listOf(
                            ChirEnumCaseType("A"),
                            ChirEnumCaseType("B", if (payload) listOf(int) else emptyList()),
                        )
                    },
                ),
            )
        val box = ChirResolvedTypeRef(ChirBoxType(int))
        val record = ChirResolvedTypeRef(ChirStructType(ChirTypeDeclarationId("sample", "Record")))
        val decl =
            DefaultChirStructDeclaration(ChirSemanticId("type:Record"), "Record", ChirTypeDeclarationId("sample", "Record"),
                fieldDeclarations =
                    listOf(
                        DefaultChirVariableDeclaration(ChirSemanticId("field:choice"), "choice", enum, true),
                        DefaultChirVariableDeclaration(ChirSemanticId("field:box"), "box", box, true),
                    ),
                attributes = if (runtime) setOf(ChirStringAttribute("runtime", "managed")) else emptySet(),
            )
        val choice = DefaultChirEnumDeclaration(ChirSemanticId("type:Choice"), "Choice", ChirTypeDeclarationId("sample", "Choice"), cases = listOf("A", "B"))

        fun c(n: Int) = ChirConstantValue(ChirSemanticId("const:$n"), int, ChirConstant.Integer(java.math.BigInteger.valueOf(n.toLong())))
        val global =
            DefaultChirVariableDeclaration(
                ChirSemanticId("global:record"),
                "record",
                record,
                true,
                initializer = ChirTypedConstant(record, ChirConstant.Aggregate(listOf(
                    ChirTypedConstant(enum, ChirConstant.Aggregate(listOf(ChirTypedConstant(int, c(1).constant)))),
                    ChirTypedConstant(box, ChirConstant.Aggregate(listOf(ChirTypedConstant(int, c(42).constant)))),
                ))),
            )
        val address = ChirGlobalValue(global.semanticId, ChirResolvedTypeRef(ChirRefType(record, mutable = true)), "record")
        val load = ChirMemoryExpression(ChirSemanticId("expr:load"), "load", address, resultType = record)
        val value = ChirLocalValue(load.semanticId, record, "loaded")
        val tag = ChirOtherExpression(ChirSemanticId("expr:tag"), "extractvalue", listOf(value, c(0), c(0)), int)
        val expr = ChirOtherExpression(ChirSemanticId("expr:extract"), "extractvalue", listOf(value, c(1), c(0)), int)
        val sum =
            ChirBinaryExpression(
                ChirSemanticId("expr:sum"),
                "+",
                ChirLocalValue(tag.semanticId, int, "tag"),
                ChirLocalValue(expr.semanticId, int, "value"),
                int,
            )
        val block =
            ChirBlock(
                ChirSemanticId("block:entry"),
                "entry",
                listOf(load, tag, expr, sum),
                ChirReturnTerminator(ChirSemanticId("term:return"), ChirLocalValue(sum.semanticId, int, "sum")),
            )
        val fn =
            DefaultChirFunctionDeclaration(
                ChirSemanticId("fn:value"),
                "get_value",
                int,
                emptyList(),
                listOf(block),
                block.semanticId,
            )
        return ChirPackage(
            ChirSemanticId("pkg:nominal"),
            "nominal",
            listOf(ChirModule(ChirSemanticId("mod:nominal"), "nominal", listOf(fn, decl, choice))),
            ChirPackageMembers(globalVariables = listOf(global)),
        )
    }
}
