package org.cangnova.cangjie.chir.core.checker

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirInstanceInitializeExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.serializer.ChirPackageCodec
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigInteger

class ChirInstanceInitializationValidatorTest {
    private val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
    private val unit = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
    private val ownerId = ChirSemanticId("type:Record")
    private val field = DefaultChirVariableDeclaration(ChirSemanticId("field:value"), "value", int, false)
    private val value = ChirConstantValue(ChirSemanticId("const:value"), int, ChirConstant.Integer(BigInteger.ONE))
    private val init = ChirInstanceInitializeExpression(ChirSemanticId("expr:init"), field.semanticId, value)
    private val block = ChirBlock(ChirSemanticId("block:entry"), "entry", listOf(init), ChirReturnTerminator(ChirSemanticId("term:return")))
    private val constructor = DefaultChirFunctionDeclaration(
        ChirSemanticId("fn:construct"), "construct", unit, emptyList(), listOf(block), block.semanticId,
        constructedTypeId = ownerId,
    )

    private fun pkg(fn: DefaultChirFunctionDeclaration = constructor): ChirPackage {
        val owner = DefaultChirClassDeclaration(ownerId, "Record", memberDeclarations = listOf(field, fn))
        return ChirPackage(ChirSemanticId("pkg:test"), "test", listOf(ChirModule(ChirSemanticId("mod:test"), "test", listOf(owner))))
    }

    @Test
    fun `immutable instance initialization survives serialization`() {
        val original = pkg()
        val restored = ChirPackageCodec.deserialize(ChirPackageCodec.serialize(original))
        assertEquals(original, restored)
        assertFalse(DefaultChirValidator().validatePackage(restored).hasErrors)
    }

    @Test
    fun `rejects initialization outside the owning constructor`() {
        val invalid = listOf(
            constructor.copy(constructedTypeId = null),
            constructor.copy(constructedTypeId = ChirSemanticId("type:Missing")),
            constructor.copy(blocks = listOf(block.copy(expressions = listOf(init.copy(target = ChirSemanticId("field:missing")))))),
        )
        invalid.forEach { fn ->
            assertTrue(DefaultChirValidator().validatePackage(pkg(fn)).issues.any { it.code == "INVALID_INSTANCE_INITIALIZATION" })
        }
    }
}
