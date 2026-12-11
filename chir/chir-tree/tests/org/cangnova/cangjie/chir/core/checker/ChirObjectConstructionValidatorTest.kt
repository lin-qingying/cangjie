package org.cangnova.cangjie.chir.core.checker

import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirStructDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectAllocateExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectConstructExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.serializer.ChirPackageCodec
import org.cangnova.cangjie.chir.core.type.ChirClassType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirRefType
import org.cangnova.cangjie.chir.core.type.ChirStructType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ChirObjectConstructionValidatorTest {
    private fun id(s: String) = ChirSemanticId(s)
    private val type = ChirResolvedTypeRef(ChirRefType(ChirResolvedTypeRef(ChirClassType(ChirTypeDeclarationId("", "Record"))), true))
    private val unit = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
    private val ctorBlock = ChirBlock(id("block:ctor"), "entry", emptyList(), ChirReturnTerminator(id("return:ctor")))
    private val ctor = DefaultChirFunctionDeclaration(id("fn:ctor"), "init", unit, emptyList(), listOf(ctorBlock),
        ctorBlock.semanticId, constructedTypeId = id("type:Record"))
    private val owner = DefaultChirClassDeclaration(id("type:Record"), "Record", ChirTypeDeclarationId("", "Record"), memberDeclarations = listOf(ctor))
    private val alloc = ChirObjectAllocateExpression(id("expr:alloc"), owner.semanticId, type)
    private val construct = ChirObjectConstructExpression(id("expr:construct"), alloc.semanticId, ctor.semanticId, emptyList(), type)

    private fun pkg(expressions: List<ChirExpression>, raw: Boolean = false): ChirPackage {
        val result = if (raw) ChirLocalValue(alloc.semanticId, type, "object") else requireNotNull(construct.resultLocalValue)
        val block = ChirBlock(id("block:main"), "entry", expressions, ChirReturnTerminator(id("return:main"), result))
        val fn = DefaultChirFunctionDeclaration(id("fn:main"), "main", type, emptyList(), listOf(block), block.semanticId)
        return ChirPackage(id("pkg:test"), "test", listOf(ChirModule(id("mod:test"), "test", listOf(owner, fn))))
    }

    @Test
    fun `allocation and construction survive serialization`() {
        val original = pkg(listOf(alloc, construct))
        val restored = ChirPackageCodec.deserialize(ChirPackageCodec.serialize(original))
        assertEquals(original, restored)
        assertFalse(DefaultChirValidator().validatePackage(restored).hasErrors)
    }

    @Test
    fun `struct construction retains value semantics after constructor Apply`() {
        val nominal = ChirTypeDeclarationId("test", "Pair")
        val structType = ChirResolvedTypeRef(ChirStructType(nominal))
        val owner = DefaultChirStructDeclaration(id("type:Pair"), "Pair", nominal,
            memberDeclarations = listOf(ctor.copy(constructedTypeId = id("type:Pair"))))
        val allocation = alloc.copy(allocatedTypeId = owner.semanticId, instanceType = structType)
        val construction = construct.copy(resultType = structType)
        val entry = ChirBlock(id("block:main"), "entry", listOf(allocation, construction),
            ChirReturnTerminator(id("return:main"), requireNotNull(construction.resultLocalValue)))
        val maker = DefaultChirFunctionDeclaration(id("fn:main"), "main", structType, emptyList(), listOf(entry), entry.semanticId)
        val original = ChirPackage(id("pkg:test"), "test", listOf(ChirModule(id("mod:test"), "test", listOf(owner, maker))))
        val encoded = ChirPackageCodec.serialize(original)
        val restored = ChirPackageCodec.deserialize(encoded)
        assertEquals(original, restored)
        assertTrue(encoded.contentEquals(ChirPackageCodec.serialize(restored)))
        assertFalse(DefaultChirValidator().validatePackage(restored).hasErrors)
    }

    @Test
    fun `rejects invalid consumption and raw handle escape`() {
        val invalid = listOf(
            pkg(listOf(construct, alloc)),
            pkg(listOf(alloc, construct, construct.copy(semanticId = id("expr:again")))),
            pkg(listOf(alloc, construct.copy(constructor = id("fn:missing")))),
            pkg(listOf(alloc, construct.copy(allocation = id("expr:missing")))),
            pkg(listOf(alloc, construct), raw = true),
            pkg(listOf(alloc.copy(instanceType = ChirResolvedTypeRef(ChirRefType(ChirResolvedTypeRef(ChirClassType(ChirTypeDeclarationId("other", "Record"))), true))), construct)),
            pkg(listOf(alloc)),
        )
        invalid.forEach {
            assertTrue(DefaultChirValidator().validatePackage(it).issues.any { it.code == "INVALID_OBJECT_CONSTRUCTION" })
        }
    }
}
