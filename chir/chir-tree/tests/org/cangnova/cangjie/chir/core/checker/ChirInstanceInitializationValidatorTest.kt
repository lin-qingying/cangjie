package org.cangnova.cangjie.chir.core.checker

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirConditionalBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirInstanceInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirThisConstructorCallExpression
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

    private val delegateId = ChirSemanticId("fn:delegate")
    private val call = ChirThisConstructorCallExpression(
        ChirSemanticId("expr:delegate"), constructor.semanticId, emptyList(),
    )
    private val delegateBlock = ChirBlock(
        ChirSemanticId("block:delegate"), "entry", listOf(call),
        ChirReturnTerminator(ChirSemanticId("term:delegate")),
    )
    private val delegate = constructor.copy(
        semanticId = delegateId, name = "delegate", blocks = listOf(delegateBlock),
        entryBlockId = delegateBlock.semanticId,
    )

    private fun delegationPackage(vararg functions: DefaultChirFunctionDeclaration): ChirPackage {
        val owner = DefaultChirClassDeclaration(ownerId, "Record", memberDeclarations = listOf(field) + functions)
        return ChirPackage(ChirSemanticId("pkg:test"), "test", listOf(ChirModule(ChirSemanticId("mod:test"), "test", listOf(owner))))
    }

    @Test
    fun `this delegation preserves target identity and arguments through serialization`() {
        val param = DefaultChirVariableDeclaration(ChirSemanticId("param:value"), "value", int, false)
        val target = constructor.copy(parameters = listOf(param))
        val withArgument = delegate.copy(blocks = listOf(delegateBlock.copy(expressions = listOf(call.copy(arguments = listOf(value))))))
        val original = delegationPackage(target, withArgument)
        val restored = ChirPackageCodec.deserialize(ChirPackageCodec.serialize(original))
        assertEquals(original, restored)
        assertFalse(DefaultChirValidator().validatePackage(restored).hasErrors)
    }

    @Test
    fun `rejects cycles repeated delegation and incompatible targets`() {
        val invalid = listOf(
            delegationPackage(constructor, delegate.copy(blocks = listOf(delegateBlock.copy(expressions = listOf(call.copy(constructor = delegateId)))))),
            delegationPackage(constructor.copy(blocks = listOf(block.copy(expressions = listOf(call.copy(semanticId = ChirSemanticId("expr:cycle"), constructor = delegateId))))), delegate),
            delegationPackage(constructor, delegate.copy(blocks = listOf(delegateBlock.copy(expressions = listOf(call, call.copy(semanticId = ChirSemanticId("expr:again"))))))),
            delegationPackage(constructor, delegate.copy(blocks = listOf(delegateBlock.copy(expressions = listOf(call.copy(arguments = listOf(value))))))),
            delegationPackage(constructor, delegate.copy(blocks = listOf(delegateBlock.copy(expressions = listOf(call, init.copy(semanticId = ChirSemanticId("expr:again-init"))))))),
            delegationPackage(constructor, delegate.copy(constructedTypeId = null)),
        )
        invalid.forEach { pkg ->
            assertTrue(DefaultChirValidator().validatePackage(pkg).issues.any { it.code == "INVALID_INSTANCE_INITIALIZATION" })
        }
    }

    @Test
    fun `rejects delegation bypass and repeated execution on control flow paths`() {
        val loop = delegateBlock.copy(terminator = ChirBranchTerminator(ChirSemanticId("term:loop"), delegateBlock.semanticId))
        assertTrue(DefaultChirValidator().validatePackage(delegationPackage(constructor, delegate.copy(blocks = listOf(loop))))
            .issues.any { it.code == "INVALID_INSTANCE_INITIALIZATION" })
        val exit = ChirBlock(ChirSemanticId("block:exit"), "exit", emptyList(), ChirReturnTerminator(ChirSemanticId("term:exit")))
        val cond = ChirConstantValue(ChirSemanticId("const:bool"), ChirResolvedTypeRef(ChirPrimitiveType.BOOL), ChirConstant.Bool(true))
        val entry = ChirBlock(ChirSemanticId("block:branch"), "branch", emptyList(),
            ChirConditionalBranchTerminator(ChirSemanticId("term:branch"), cond, delegateBlock.semanticId, exit.semanticId))
        val bypass = delegate.copy(entryBlockId = entry.semanticId, blocks = listOf(entry, delegateBlock, exit))
        assertTrue(DefaultChirValidator().validatePackage(delegationPackage(constructor, bypass))
            .issues.any { it.code == "INVALID_INSTANCE_INITIALIZATION" })
        val repeatField = constructor.copy(blocks = listOf(block.copy(terminator = ChirBranchTerminator(ChirSemanticId("term:repeat"), block.semanticId))))
        assertTrue(DefaultChirValidator().validatePackage(delegationPackage(repeatField))
            .issues.any { it.code == "INVALID_INSTANCE_INITIALIZATION" })
    }

}
