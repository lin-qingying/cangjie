package org.cangnova.cangjie.chir.core.serializer

import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirConditionalBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirOtherExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.math.BigInteger

class ChirPhiCodecTest {
    private val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
    private val bool = ChirResolvedTypeRef(ChirPrimitiveType.BOOL)
    private fun id(name: String) = ChirSemanticId(name)

    @Test
    fun `predecessors belong to operand uses and survive repeated value identities`() {
        val pkg = fixture()
        val bytes = ChirPackageCodec.serialize(pkg)
        val restored = ChirPackageCodec.deserialize(bytes)
        assertEquals(pkg, restored)
        assertArrayEquals(bytes, ChirPackageCodec.serialize(restored))
    }

    @Test
    fun `ordinary references preserve independent metadata for the same identity`() {
        val pkg = fixture()
        val module = pkg.modules.single()
        val fn = module.declarations.single() as DefaultChirFunctionDeclaration
        val entry = fn.blocks.first()
        val first = entry.expressions.single() as ChirBinaryExpression
        val parameter = first.left as ChirParameterValue
        val p = parameter.copy(
            attributes = setOf(ChirStringAttribute("use", "entry")),
            annotations = listOf("parameter use"),
            userIds = setOf(first.semanticId),
        )
        val join = fn.blocks.last()
        val result = join.expressions.last() as ChirBinaryExpression
        val local = result.right as ChirLocalValue
        val use = local.copy(
            attributes = setOf(ChirStringAttribute("use", "return")),
            annotations = listOf("local use"),
            userIds = setOf(result.semanticId),
        )
        val updated = fn.copy(
            blocks = listOf(entry.copy(expressions = listOf(first.copy(left = p)))) +
                fn.blocks.drop(1).dropLast(1) +
                join.copy(expressions = join.expressions.dropLast(1) + result.copy(right = use)),
        )
        val decorated = pkg.copy(modules = listOf(module.copy(declarations = listOf(updated))))
        val encoded = ChirPackageCodec.serialize(decorated)
        val decoded = ChirPackageCodec.deserialize(encoded)
        assertEquals(decorated, decoded)
        assertArrayEquals(encoded, ChirPackageCodec.serialize(decoded))
    }

    @Test
    fun `rejects missing or duplicate predecessor references`() {
        for (pred in listOf(null, id("block:left"), id("block:unknown"))) {
            assertThrows(ChirSerializationException::class.java) { ChirPackageCodec.serialize(fixture(pred, invalid = true)) }
        }
    }

    private fun fixture(overrideRight: ChirSemanticId? = null, invalid: Boolean = false): ChirPackage {
        val fn = id("fn:phi")
        val entry = id("block:entry")
        val left = id("block:left")
        val right = id("block:right")
        val join = id("block:join")
        val p = DefaultChirVariableDeclaration(id("param:p"), "p", int, false)
        val parameter = ChirParameterValue(p.semanticId, int, p.name, fn)
        val one = ChirConstantValue(id("const:one"), int, ChirConstant.Integer(BigInteger.ONE))
        val condition = ChirConstantValue(id("const:condition"), bool, ChirConstant.Bool(true))
        fun pred(block: ChirSemanticId?) = block?.let { setOf(ChirStringAttribute("pred", it.value)) }.orEmpty()
        val x = ChirBinaryExpression(id("expr:x"), "+", parameter, one, int)
        val local = ChirLocalValue(x.semanticId, int, "x")
        val rightPred = if (invalid) overrideRight else right
        val phi1 = ChirOtherExpression(id("expr:phi1"), "phi", listOf(one.copy(attributes = pred(left)), one.copy(attributes = pred(rightPred))), int)
        val phi2 = ChirOtherExpression(id("expr:phi2"), "phi", listOf(parameter.copy(attributes = pred(left)), local.copy(attributes = pred(right))), int)
        val result = ChirBinaryExpression(id("expr:result"), "+", ChirLocalValue(phi1.semanticId, int, "phi1"), local, int)
        val blocks = listOf(
            ChirBlock(entry, "entry", listOf(x), ChirConditionalBranchTerminator(id("term:entry"), condition, left, right)),
            ChirBlock(left, "left", emptyList(), ChirBranchTerminator(id("term:left"), join)),
            ChirBlock(right, "right", emptyList(), ChirBranchTerminator(id("term:right"), join)),
            ChirBlock(join, "join", listOf(phi1, phi2, result), ChirReturnTerminator(id("term:return"), ChirLocalValue(result.semanticId, int, "result"))),
        )
        val function = DefaultChirFunctionDeclaration(fn, "phi", int, listOf(p), blocks, entry)
        return ChirPackage(id("pkg:phi"), "phi", listOf(ChirModule(id("mod:phi"), "phi", listOf(function))))
    }
}
