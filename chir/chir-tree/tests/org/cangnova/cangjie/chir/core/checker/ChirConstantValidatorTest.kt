package org.cangnova.cangjie.chir.core.checker

import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirGlobalInitializeExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.serializer.ChirPackageCodec
import org.cangnova.cangjie.chir.core.type.ChirCPointerType
import org.cangnova.cangjie.chir.core.type.ChirFunctionType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirRawArrayType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirTupleType
import org.cangnova.cangjie.chir.core.type.ChirTypeRef
import org.cangnova.cangjie.chir.core.type.ChirVArrayType
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantSymbolKind
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirTypedConstant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigInteger

class ChirConstantValidatorTest {
    private val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
    private val double = ChirResolvedTypeRef(ChirPrimitiveType.FLOAT64)
    private val uint64 = ChirResolvedTypeRef(ChirPrimitiveType.UINT64)
    private val target = ChirSemanticId("global:target")
    private val pointer = ChirResolvedTypeRef(ChirCPointerType(int))

    @Test
    fun `accepts integer boundaries and preserves typed floating constants`() {
        val values =
            listOf(
                typed(int, integer(Int.MIN_VALUE.toLong())),
                typed(int, integer(Int.MAX_VALUE.toLong())),
                typed(uint64, ChirConstant.Integer(BigInteger.ONE.shiftLeft(64).subtract(BigInteger.ONE))),
                typed(ChirResolvedTypeRef(ChirPrimitiveType.FLOAT16), ChirConstant.Float16(0x8000u)),
                typed(double, ChirConstant.Float64(Long.MIN_VALUE)),
                typed(double, ChirConstant.Float64(0x7ff8000000001234L)),
            )
        values.forEach { assertFalse(DefaultChirValidator().validatePackage(pkg(it)).hasErrors, it.toString()) }
    }

    @Test
    fun `rejects signed and unsigned overflow and wrong scalar payload`() {
        val values =
            listOf(
                typed(int, integer(Int.MAX_VALUE.toLong() + 1)),
                typed(int, integer(Int.MIN_VALUE.toLong() - 1)),
                typed(uint64, integer(-1)),
                typed(uint64, ChirConstant.Integer(BigInteger.ONE.shiftLeft(64))),
                typed(int, ChirConstant.Float16(0u)),
                typed(int, ChirConstant.Float64(0)),
                typed(int, ChirConstant.Bool(true)),
                typed(int, ChirConstant.Null),
            )
        values.forEach { assertInvalid(pkg(it), "INVALID_TYPED_CONSTANT") }
    }

    @Test
    fun `validates nested typed children and fixed array length`() {
        val array = ChirResolvedTypeRef(ChirRawArrayType(int, 2))
        val tuple = ChirResolvedTypeRef(ChirTupleType(listOf(array, pointer)))
        val validArray = typed(array, ChirConstant.Aggregate(listOf(typed(int, integer(1)), typed(int, integer(2)))))
        val address = typed(pointer, ChirConstant.SymbolAddress(target, ChirConstantSymbolKind.GLOBAL))
        val valid = typed(tuple, ChirConstant.Aggregate(listOf(validArray, address)))
        assertFalse(DefaultChirValidator().validatePackage(pkg(valid)).hasErrors)
        val wrongLength = typed(array, ChirConstant.Aggregate(listOf(typed(int, integer(1)))))
        assertInvalid(pkg(wrongLength), "INVALID_TYPED_CONSTANT")
        val wrongType = typed(tuple, ChirConstant.Aggregate(listOf(validArray, typed(int, integer(0)))))
        assertInvalid(pkg(wrongType), "INVALID_TYPED_CONSTANT")
        val legacyChild = typed(array, ChirConstant.Aggregate(listOf(typed(int, ChirConstant.LegacyText("1")), typed(int, integer(2)))))
        assertInvalid(pkg(legacyChild), "INVALID_TYPED_CONSTANT")
    }

    @Test
    fun `validates fixed VArray length including zero and nested aggregates`() {
        val row = ChirResolvedTypeRef(ChirVArrayType(int, 2))
        val matrix = ChirResolvedTypeRef(ChirVArrayType(row, 1))
        val values = listOf(typed(int, integer(1)), typed(int, integer(2)))
        val rowValue = typed(row, ChirConstant.Aggregate(values))
        val valid = typed(matrix, ChirConstant.Aggregate(listOf(rowValue)))
        assertFalse(DefaultChirValidator().validatePackage(pkg(valid)).hasErrors)
        val empty = typed(ChirResolvedTypeRef(ChirVArrayType(int, 0)), ChirConstant.Aggregate(emptyList()))
        assertFalse(DefaultChirValidator().validatePackage(pkg(empty)).hasErrors)
        assertInvalid(pkg(typed(row, ChirConstant.Aggregate(values.take(1)))), "INVALID_TYPED_CONSTANT")
        assertInvalid(
            pkg(typed(row, ChirConstant.Aggregate(listOf(values.first(), typed(double, ChirConstant.Float64(0)))))),
            "INVALID_TYPED_CONSTANT",
        )
    }

    @Test
    fun `checks symbol identity and declaration signature rather than display name`() {
        val good = typed(pointer, ChirConstant.SymbolAddress(target, ChirConstantSymbolKind.GLOBAL))
        assertFalse(DefaultChirValidator().validatePackage(pkg(good)).hasErrors)
        val missing = typed(pointer, ChirConstant.SymbolAddress(ChirSemanticId("global:missing"), ChirConstantSymbolKind.GLOBAL))
        assertInvalid(pkg(missing), "INVALID_TYPED_CONSTANT")
        val wrongPointer = ChirResolvedTypeRef(ChirCPointerType(double))
        assertInvalid(pkg(typed(wrongPointer, good.constant)), "INVALID_TYPED_CONSTANT")
        val signature = ChirResolvedTypeRef(ChirFunctionType(emptyList(), int))
        val functionAddress = typed(signature, ChirConstant.SymbolAddress(ChirSemanticId("fn:target"), ChirConstantSymbolKind.FUNCTION))
        assertFalse(DefaultChirValidator().validatePackage(pkg(functionAddress)).hasErrors)
        val wrongSignature = ChirResolvedTypeRef(ChirFunctionType(listOf(int), int))
        assertInvalid(pkg(typed(wrongSignature, functionAddress.constant)), "INVALID_TYPED_CONSTANT")
    }

    @Test
    fun `rejects conflicting and imported static initializers and typed return operands`() {
        val value = typed(int, integer(42))
        val original = pkg(value)
        val global = original.members.globalVariables.first() as DefaultChirVariableDeclaration
        val conflict = global.copy(attributes = setOf(ChirStringAttribute("initializer", "42")))
        assertInvalid(original.copy(members = original.members.copy(globalVariables = listOf(conflict))), "INVALID_STATIC_INITIALIZER")
        assertInvalid(
            original.copy(members = original.members.copy(globalVariables = emptyList(), importedVariables = listOf(global))),
            "INVALID_STATIC_INITIALIZER",
        )
        assertInvalid(
            original.copy(members = original.members.copy(globalVariables = listOf(global.copy(type = double)))),
            "INVALID_STATIC_INITIALIZER",
        )
        val invalidReturn = function(ChirConstantValue(ChirSemanticId("const:return"), int, ChirConstant.Float64(0)))
        assertInvalid(
            original.copy(modules = listOf(ChirModule(ChirSemanticId("mod:test"), "test", listOf(invalidReturn)))),
            "INVALID_TYPED_CONSTANT",
        )
    }

    @Test
    fun `executable initialization preserves package storage identity across serialization`() {
        val global = DefaultChirVariableDeclaration(target, "target", int, false)
        val write = ChirGlobalInitializeExpression(
            ChirSemanticId("expr:initialize"),
            target,
            ChirConstantValue(ChirSemanticId("const:initialize"), int, integer(42)),
        )
        val block = ChirBlock(
            ChirSemanticId("block:initialize"),
            "entry",
            listOf(write),
            ChirReturnTerminator(ChirSemanticId("term:initialize")),
        )
        val init = DefaultChirFunctionDeclaration(
            ChirSemanticId("fn:initialize"),
            "initialize",
            ChirResolvedTypeRef(ChirPrimitiveType.UNIT),
            emptyList(),
            listOf(block),
            block.semanticId,
        )
        val pkg = ChirPackage(
            ChirSemanticId("pkg:initialize"),
            "initialize",
            listOf(ChirModule(ChirSemanticId("mod:initialize"), "initialize", emptyList())),
            ChirPackageMembers(globalVariables = listOf(global), globalFunctions = listOf(init)),
            packageInitFunctionId = init.semanticId,
        )
        val restored = ChirPackageCodec.deserialize(ChirPackageCodec.serialize(pkg))
        assertEquals(pkg, restored)
        assertFalse(DefaultChirValidator().validatePackage(restored).hasErrors)

        val moduleOwned = pkg.copy(
            modules = listOf(pkg.modules.single().copy(declarations = listOf(global))),
            members = pkg.members.copy(globalVariables = emptyList()),
        )
        assertInvalid(moduleOwned, "INVALID_GLOBAL_INITIALIZATION")
        assertInvalid(
            pkg.copy(members = pkg.members.copy(globalVariables = listOf(global.copy(initializer = typed(int, integer(1)))))),
            "INVALID_GLOBAL_INITIALIZATION",
        )
        assertInvalid(pkg.copy(packageInitFunctionId = null), "INVALID_GLOBAL_INITIALIZATION")
        val repeated = init.copy(blocks = listOf(block.copy(expressions = listOf(write, write.copy(
            semanticId = ChirSemanticId("expr:initialize:again"),
        )))))
        assertInvalid(
            pkg.copy(members = pkg.members.copy(globalFunctions = listOf(repeated))),
            "INVALID_GLOBAL_INITIALIZATION",
        )
    }

    private fun assertInvalid(
        pkg: ChirPackage,
        code: String,
    ) {
        val report = DefaultChirValidator().validatePackage(pkg)
        assertTrue(report.issues.any { it.code == code }, ChirValidationReportFormatter.render(report))
    }

    private fun integer(value: Long) = ChirConstant.Integer(BigInteger.valueOf(value))

    private fun typed(
        type: ChirTypeRef,
        constant: ChirConstant,
    ) = ChirTypedConstant(type, constant)

    private fun function(value: ChirConstantValue): DefaultChirFunctionDeclaration {
        val block =
            ChirBlock(
                ChirSemanticId("block:entry"),
                "entry",
                emptyList(),
                ChirReturnTerminator(ChirSemanticId("term:return"), value),
            )
        return DefaultChirFunctionDeclaration(
            ChirSemanticId("fn:target"),
            "renamed_function",
            int,
            emptyList(),
            listOf(block),
            block.semanticId,
        )
    }

    private fun pkg(initializer: ChirTypedConstant): ChirPackage {
        val fn = function(ChirConstantValue(ChirSemanticId("const:one"), int, integer(1)))
        val globals =
            listOf(
                DefaultChirVariableDeclaration(ChirSemanticId("global:value"), "value", initializer.type, false, initializer = initializer),
                DefaultChirVariableDeclaration(target, "renamed_target", int, true),
            )
        return ChirPackage(
            ChirSemanticId("pkg:typed"),
            "typed",
            listOf(ChirModule(ChirSemanticId("mod:test"), "test", listOf(fn))),
            ChirPackageMembers(globalVariables = globals),
        )
    }
}
