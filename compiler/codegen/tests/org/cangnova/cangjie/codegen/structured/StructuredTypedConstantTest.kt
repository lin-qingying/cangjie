package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.serializer.ChirPackageCodec
import org.cangnova.cangjie.chir.core.type.ChirCPointerType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirTupleType
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantSymbolKind
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirTypedConstant
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.cangnova.cangjie.codegen.context.CGContext
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
import org.cangnova.cangjie.llvm.api.plan.PlanConstantKind
import org.cangnova.cangjie.llvm.jni.StructuredLlvmNative
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.math.BigInteger

class StructuredTypedConstantTest {
    @Test
    fun `typed globals and values lower without literal parsing`() {
        val pkg = fixture()
        val plan = lower(pkg)
        val root = plan.globals.first()
        val constant = plan.constants[root.initializerConstantIndex!!]
        assertEquals(PlanConstantKind.AGGREGATE, constant.kind)
        assertEquals(42L, plan.constants[constant.references[0]].bits)
        assertEquals(Long.MIN_VALUE, plan.constants[constant.references[1]].bits)
        assertEquals(PlanConstantKind.GLOBAL_ADDRESS, plan.constants[constant.references[2]].kind)
        assertEquals(listOf(1), plan.constants[constant.references[2]].references)
        assertEquals(1, plan.constants.count { it.kind == PlanConstantKind.AGGREGATE })
        val encoded = LlvmModulePlanCodec.encode(plan)
        assertEquals(plan, LlvmModulePlanCodec.decode(encoded))
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val ir = StructuredLlvmNative.buildModuleFromPlan(encoded)[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("@root = global { i32, double, ptr } { i32 42, double -0.000000e+00, ptr @renamed_global }"), ir)
        assertTrue(ir.contains("ret { i32, double, ptr } { i32 42, double -0.000000e+00, ptr @renamed_global }"), ir)
    }

    @Test
    fun `invalid typed children and missing symbol identity are rejected`() {
        assertThrows(CodegenLoweringException::class.java) { lower(fixture(wrongType = true)) }
        assertThrows(CodegenLoweringException::class.java) { lower(fixture(missingSymbol = true)) }
    }

    @Test
    fun `typed declaration initializers survive CHIR round trip and native lowering`() {
        val original = fixture()
        val restored = ChirPackageCodec.deserialize(ChirPackageCodec.serialize(original))
        assertEquals(original, restored)
        assertEquals(lower(original), lower(restored))
    }

    private fun lower(pkg: ChirPackage) =
        StructuredChirLowering(CGContext(pkg, CodegenOptions(emitRuntimeDeclarations = false))).lower(pkg.modules.single())

    private fun fixture(
        wrongType: Boolean = false,
        missingSymbol: Boolean = false,
    ): ChirPackage {
        val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val double = ChirResolvedTypeRef(ChirPrimitiveType.FLOAT64)
        val pointer = ChirResolvedTypeRef(ChirCPointerType(int))
        val type = ChirResolvedTypeRef(ChirTupleType(listOf(int, double, pointer)))
        val target = ChirSemanticId("global:stable-id")
        val aggregate =
            ChirConstant.Aggregate(
                listOf(
                    ChirTypedConstant(int, ChirConstant.Integer(BigInteger.valueOf(42))),
                    ChirTypedConstant(if (wrongType) int else double, ChirConstant.Float64(Long.MIN_VALUE)),
                    ChirTypedConstant(
                        pointer,
                        ChirConstant.SymbolAddress(
                            if (missingSymbol) ChirSemanticId("global:missing") else target,
                            ChirConstantSymbolKind.GLOBAL,
                        ),
                    ),
                ),
            )
        val global =
            DefaultChirVariableDeclaration(
                ChirSemanticId("global:root"),
                "root",
                type,
                true,
                initializer = ChirTypedConstant(type, aggregate),
            )
        val later =
            DefaultChirVariableDeclaration(
                target,
                "renamed_global",
                int,
                true,
                initializer = ChirTypedConstant(int, ChirConstant.Integer(BigInteger.valueOf(17))),
            )
        val value = ChirConstantValue(ChirSemanticId("const:aggregate"), type, aggregate)
        val block =
            ChirBlock(
                ChirSemanticId("block:entry"),
                "entry",
                emptyList(),
                ChirReturnTerminator(ChirSemanticId("term:return"), value),
            )
        val function =
            DefaultChirFunctionDeclaration(
                ChirSemanticId("fn:value"),
                "value",
                type,
                emptyList(),
                listOf(block),
                block.semanticId,
            )
        return ChirPackage(
            ChirSemanticId("pkg:typed"),
            "typed",
            listOf(ChirModule(ChirSemanticId("mod:typed"), "typed", listOf(function))),
            ChirPackageMembers(globalVariables = listOf(global, later)),
        )
    }
}
