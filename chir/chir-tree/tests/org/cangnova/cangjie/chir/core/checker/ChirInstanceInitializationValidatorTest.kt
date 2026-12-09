package org.cangnova.cangjie.chir.core.checker

import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirConditionalBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirInstanceInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirThisConstructorCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirSuperConstructorCallExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.serializer.ChirPackageCodec
import org.cangnova.cangjie.chir.core.type.ChirClassType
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
        val owner = DefaultChirClassDeclaration(ownerId, "Record", ChirTypeDeclarationId("", "Record"), memberDeclarations = listOf(field, fn))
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
        val owner = DefaultChirClassDeclaration(ownerId, "Record", ChirTypeDeclarationId("", "Record"), memberDeclarations = listOf(field) + functions)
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


    private val parentId = ChirSemanticId("type:Parent")
    private val parentBlock = ChirBlock(
        ChirSemanticId("block:parent"), "entry", emptyList(),
        ChirReturnTerminator(ChirSemanticId("term:parent")),
    )
    private val parentCtor = constructor.copy(
        semanticId = ChirSemanticId("fn:parent"), name = "parent",
        constructedTypeId = parentId, blocks = listOf(parentBlock), entryBlockId = parentBlock.semanticId,
        parameters = listOf(DefaultChirVariableDeclaration(ChirSemanticId("param:parent"), "x", int, false)),
    )
    private val superCall = ChirSuperConstructorCallExpression(
        ChirSemanticId("expr:super"), parentCtor.semanticId, listOf(value),
    )

    private fun superPackage(
        child: DefaultChirFunctionDeclaration,
        parent: DefaultChirFunctionDeclaration = parentCtor,
        directParent: ChirSemanticId? = parentId,
        extra: List<DefaultChirFunctionDeclaration> = emptyList(),
    ): ChirPackage {
        val base = DefaultChirClassDeclaration(parentId, "Parent", ChirTypeDeclarationId("", "Parent"), memberDeclarations = listOf(parent))
        val derived = DefaultChirClassDeclaration(ownerId, "Record", ChirTypeDeclarationId("", "Record"), superTypes = listOf(ChirResolvedTypeRef(ChirClassType(ChirTypeDeclarationId("", "Parent")))),
            memberDeclarations = listOf(field, child) + extra, directSuperclassId = directParent,
        )
        return ChirPackage(ChirSemanticId("pkg:test"), "test", listOf(ChirModule(ChirSemanticId("mod:test"), "test", listOf(base, derived))))
    }

    @Test
    fun `super delegation and direct parent identity survive serialization`() {
        val child = constructor.copy(blocks = listOf(block.copy(expressions = listOf(superCall, init))))
        val original = superPackage(child)
        val restored = ChirPackageCodec.deserialize(ChirPackageCodec.serialize(original))
        assertEquals(original, restored)
        assertFalse(DefaultChirValidator().validatePackage(restored).hasErrors)
    }

    @Test
    fun `rejects missing wrong or repeated super delegation and early field initialization`() {
        fun child(vararg expressions: org.cangnova.cangjie.chir.core.expression.ChirExpression) =
            constructor.copy(blocks = listOf(block.copy(expressions = expressions.toList())))
        val invalid = listOf(
            superPackage(child(init)),
            superPackage(child(init, superCall)),
            superPackage(child(superCall.copy(arguments = emptyList()), init)),
            superPackage(child(superCall.copy(constructor = constructor.semanticId), init)),
            superPackage(child(superCall, init), directParent = null),
            superPackage(child(superCall, init), directParent = ownerId),
            superPackage(child(superCall, superCall.copy(semanticId = ChirSemanticId("expr:super:again")), init)),
            superPackage(child(superCall, call.copy(semanticId = ChirSemanticId("expr:mixed"), constructor = delegateId)), extra = listOf(delegate)),
        )
        invalid.forEach { pkg ->
            assertTrue(DefaultChirValidator().validatePackage(pkg).issues.any { it.code == "INVALID_INSTANCE_INITIALIZATION" })
        }
    }

    @Test
    fun `super delegation must dominate field initialization and normal returns`() {
        val exit = block.copy(expressions = listOf(init))
        val delegated = ChirBlock(
            ChirSemanticId("block:super"), "super", listOf(superCall),
            ChirBranchTerminator(ChirSemanticId("term:super"), exit.semanticId),
        )
        val cond = ChirConstantValue(ChirSemanticId("const:branch"), ChirResolvedTypeRef(ChirPrimitiveType.BOOL), ChirConstant.Bool(true))
        val entry = ChirBlock(ChirSemanticId("block:super-entry"), "entry", emptyList(),
            ChirConditionalBranchTerminator(ChirSemanticId("term:super-entry"), cond, delegated.semanticId, exit.semanticId))
        val child = constructor.copy(entryBlockId = entry.semanticId, blocks = listOf(entry, delegated, exit))
        assertTrue(DefaultChirValidator().validatePackage(superPackage(child)).issues.any { it.code == "INVALID_INSTANCE_INITIALIZATION" })
        val root = constructor.copy(blocks = listOf(block.copy(expressions = listOf(superCall, init))))
        assertFalse(DefaultChirValidator().validatePackage(superPackage(root, extra = listOf(delegate))).hasErrors)
    }

}
