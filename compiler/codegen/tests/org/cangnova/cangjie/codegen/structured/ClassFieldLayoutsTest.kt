package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirObjectAllocateExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectConstructExpression
import org.cangnova.cangjie.chir.core.expression.ChirOtherExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.serializer.ChirPackageCodec
import org.cangnova.cangjie.chir.core.type.ChirClassType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.cangnova.cangjie.codegen.context.CGContext
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
import org.cangnova.cangjie.llvm.api.plan.PlanTypeKind
import org.cangnova.cangjie.llvm.jni.StructuredLlvmNative
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.math.BigInteger

class ClassFieldLayoutsTest {
    private val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
    private val unit = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
    private fun id(value: String) = ChirSemanticId(value)
    private fun ref(name: String) = ChirResolvedTypeRef(ChirClassType("sample.$name"))
    private val baseId = id("type:Base")
    private val childId = id("type:Child")
    private val leafId = id("type:Leaf")
    private val baseField = DefaultChirVariableDeclaration(id("field:Base.value"), "value", int, true)
    private val shared = DefaultChirVariableDeclaration(id("field:Base.shared"), "shared", int, true, staticOwnerId = baseId)
    private val childField = DefaultChirVariableDeclaration(id("field:Child.value"), "value", ref("Child"), true)
    private val leafField = DefaultChirVariableDeclaration(id("field:Leaf.base"), "base", ref("Base"), false)
    private val base = DefaultChirClassDeclaration(baseId, "Base", memberDeclarations = listOf(baseField, shared))
    private val child = DefaultChirClassDeclaration(childId, "Child", superTypes = listOf(ref("Base")),
        memberDeclarations = listOf(childField), directSuperclassId = baseId)
    private val leaf = DefaultChirClassDeclaration(leafId, "Leaf", superTypes = listOf(ref("Child")),
        memberDeclarations = listOf(leafField), directSuperclassId = childId)

    @Test
    fun `inherited storage uses declaration identities and excludes static fields regardless of input order`() {
        val layouts = ClassFieldLayouts(listOf(leaf, child, base), "sample")
        val layout = layouts.layout(leafId)
        assertEquals(childId, layout.parentId)
        assertEquals(listOf(baseId, childId, leafId), layout.slots.map { it.ownerId })
        assertEquals(listOf(baseField, childField, leafField), layout.slots.map { it.field })
        assertEquals(listOf(0, 1, 2), layout.slots.map { it.ordinal })
        assertEquals(layouts.layout(baseId).slot(baseField.semanticId), layout.slot(baseField.semanticId))
        assertEquals(layouts.layout(childId).slot(childField.semanticId), layout.slot(childField.semanticId))
        assertEquals(1, layout.declaredSlots.size)
        assertNull(layout.slot(shared.semanticId))
        assertEquals(layout, layouts.resolve(ChirClassType("sample.Leaf"), leafId))
        assertEquals(layout, ClassFieldLayouts(listOf(base, child, leaf), "sample").layout(leafId))
    }

    @Test
    fun `rejects cycles missing parents conflicting superclass and duplicate field identities`() {
        assertThrows(CodegenLoweringException::class.java) { ClassFieldLayouts(listOf(child), "sample") }
        assertThrows(CodegenLoweringException::class.java) {
            ClassFieldLayouts(listOf(base.copy(directSuperclassId = childId), child), "sample")
        }
        assertThrows(CodegenLoweringException::class.java) {
            ClassFieldLayouts(listOf(base, child.copy(directSuperclassId = null)), "sample")
        }
        assertThrows(CodegenLoweringException::class.java) {
            ClassFieldLayouts(listOf(base, child.copy(memberDeclarations = listOf(baseField))), "sample")
        }
        val layouts = ClassFieldLayouts(listOf(base, child), "sample")
        assertThrows(CodegenLoweringException::class.java) {
            layouts.resolve(ChirClassType("sample.Child", fieldTypes = listOf(int)), childId)
        }
        assertThrows(CodegenLoweringException::class.java) {
            layouts.resolve(ChirClassType("sample.Missing"), childId)
        }
    }

    @Test
    fun `class reference transport is opaque and recursive fields are not by value aggregates`() {
        val fnId = id("fn:identity")
        val parameter = DefaultChirVariableDeclaration(id("param:object"), "object", ref("Leaf"), false)
        val block = ChirBlock(id("block:identity"), "entry", emptyList(), ChirReturnTerminator(
            id("term:identity"), ChirParameterValue(parameter.semanticId, parameter.type, parameter.name, fnId),
        ))
        val identity = DefaultChirFunctionDeclaration(fnId, "identity", parameter.type, listOf(parameter), listOf(block), block.semanticId)
        val holder = DefaultChirStructDeclaration(id("type:Holder"), "Holder",
            fieldDeclarations = listOf(DefaultChirVariableDeclaration(id("field:Holder.ref"), "ref", ref("Child"), false)))
        val pkg = ChirPackage(id("pkg:sample"), "sample", listOf(
            ChirModule(id("mod:types"), "types", listOf(leaf, child, base, holder)),
            ChirModule(id("mod:code"), "code", listOf(identity)),
        ))
        val restored = ChirPackageCodec.deserialize(ChirPackageCodec.serialize(pkg))
        assertEquals(pkg, restored)
        val plan = lower(restored, restored.modules.last())
        val signature = plan.functions.single { it.name == "identity" }
        assertEquals(signature.returnType, signature.parameters.single().type)
        assertEquals(PlanTypeKind.POINTER, plan.types.single { it.id == signature.returnType }.kind)
        assertEquals(1, plan.types.single { it.id == signature.returnType }.addressSpace)
        val storage = plan.types.single { it.kind == PlanTypeKind.STRUCT }
        assertEquals(signature.returnType, storage.elements.single())
        assertEquals(plan, LlvmModulePlanCodec.decode(LlvmModulePlanCodec.encode(plan)))
        assumeTrue(System.getenv("CANGJIE_LLVM_JNI_INTEGRATION") == "true")
        val library = System.getenv("CANGJIE_LLVM_JNI_LIBRARY_PATH")
        if (!library.isNullOrBlank()) System.setProperty("cangjie.llvm.native.library.path", library)
        val artifacts = StructuredLlvmNative.buildModuleFromPlan(LlvmModulePlanCodec.encode(plan))
        val ir = artifacts[0].toString(Charsets.UTF_8)
        assertTrue(ir.contains("define ptr addrspace(1) @identity(ptr addrspace(1)"), ir)
        assertTrue(ir.contains("ret ptr addrspace(1)"), ir)
        assertTrue(!ir.contains("%class."), ir)
    }

    @Test
    fun `rejects class aggregate access and allocation without runtime ABI`() {
        val fnId = id("fn:bad")
        val parameter = DefaultChirVariableDeclaration(id("param:object"), "object", ref("Base"), false)
        val extract = ChirOtherExpression(id("expr:extract"), "extractvalue", listOf(
            ChirParameterValue(parameter.semanticId, parameter.type, parameter.name, fnId),
            ChirConstantValue(id("const:index"), int, ChirConstant.Integer(BigInteger.ZERO)),
        ), int)
        val block = ChirBlock(id("block:bad"), "entry", listOf(extract),
            ChirReturnTerminator(id("term:bad"), ChirLocalValue(extract.semanticId, int, "field")))
        val fn = DefaultChirFunctionDeclaration(fnId, "bad", int, listOf(parameter), listOf(block), block.semanticId)
        val pkg = ChirPackage(id("pkg:sample"), "sample", listOf(ChirModule(id("mod:bad"), "bad", listOf(base, fn))))
        val error = assertThrows(CodegenLoweringException::class.java) { lower(pkg, pkg.modules.single()) }
        assertTrue(error.message.orEmpty().contains("class reference cannot be extracted"), error.message)
        val ctorBlock = ChirBlock(id("block:ctor"), "entry", emptyList(), ChirReturnTerminator(id("term:ctor")))
        val ctor = DefaultChirFunctionDeclaration(id("fn:ctor"), "init", unit, emptyList(),
            listOf(ctorBlock), ctorBlock.semanticId, constructedTypeId = baseId)
        val allocation = ChirObjectAllocateExpression(id("expr:alloc"), baseId, ref("Base"))
        val construction = ChirObjectConstructExpression(id("expr:construct"), allocation.semanticId, ctor.semanticId, emptyList(), ref("Base"))
        val makeBlock = ChirBlock(id("block:make"), "entry", listOf(allocation, construction),
            ChirReturnTerminator(id("term:make"), ChirLocalValue(construction.semanticId, ref("Base"), "object")))
        val make = DefaultChirFunctionDeclaration(id("fn:make"), "make", ref("Base"), emptyList(), listOf(makeBlock), makeBlock.semanticId)
        val managed = pkg.copy(modules = listOf(pkg.modules.single().copy(declarations = listOf(base.copy(memberDeclarations = base.memberDeclarations + ctor), make))))
        assertThrows(CodegenLoweringException::class.java) { lower(managed, managed.modules.single()) }
    }

    @Test
    fun `rejects managed storage and forged references without GC support`() {
        val module = ChirModule(id("mod:types"), "types", listOf(base))
        val global = DefaultChirVariableDeclaration(id("global:ref"), "root", ref("Base"), true)
        val pkg = ChirPackage(id("pkg:sample"), "sample", listOf(module),
            ChirPackageMembers(globalVariables = listOf(global)))
        val rootError = assertThrows(CodegenLoweringException::class.java) { lower(pkg, module) }
        assertTrue(rootError.message.orEmpty().contains("GC root metadata"), rootError.message)
        val cast = ChirOtherExpression(id("expr:forge"), "inttoptr",
            listOf(ChirConstantValue(id("const:zero"), int, ChirConstant.Integer(BigInteger.ZERO))), ref("Base"))
        val block = ChirBlock(id("block:forge"), "entry", listOf(cast),
            ChirReturnTerminator(id("term:forge"), ChirLocalValue(cast.semanticId, ref("Base"), "object")))
        val fn = DefaultChirFunctionDeclaration(id("fn:forge"), "forge", ref("Base"), emptyList(), listOf(block), block.semanticId)
        val forgedModule = module.copy(declarations = module.declarations + fn)
        val forged = pkg.copy(modules = listOf(forgedModule), members = ChirPackageMembers())
        val castError = assertThrows(CodegenLoweringException::class.java) { lower(forged, forgedModule) }
        assertTrue(castError.message.orEmpty().contains("managed reference casts"), castError.message)
    }

    private fun lower(pkg: ChirPackage, module: ChirModule) =
        StructuredChirLowering(CGContext(pkg, CodegenOptions(emitRuntimeDeclarations = false))).lower(module)
}
