package org.cangnova.cangjie.chir.core.checker

import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId

import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirConditionalBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirGlobalInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirInstanceInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirMemoryExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.serializer.ChirPackageCodec
import org.cangnova.cangjie.chir.core.type.ChirCPointerType
import org.cangnova.cangjie.chir.core.type.ChirEnumCaseType
import org.cangnova.cangjie.chir.core.type.ChirEnumType
import org.cangnova.cangjie.chir.core.type.ChirFunctionType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirVArrayType
import org.cangnova.cangjie.chir.core.type.ChirRefType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirStructType
import org.cangnova.cangjie.chir.core.type.ChirTupleType
import org.cangnova.cangjie.chir.core.type.ChirTypeRef
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantSymbolKind
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirGlobalValue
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
    fun `enum aggregate tags must identify an existing payload free case`() {
        val cases = listOf(ChirEnumCaseType("First"), ChirEnumCaseType("Last"))
        val enum = ChirResolvedTypeRef(ChirEnumType(ChirTypeDeclarationId("test", "Choice"), cases))
        fun errors(tag: Long): Boolean {
            val value = typed(enum, ChirConstant.Aggregate(listOf(typed(int, integer(tag)))))
            return DefaultChirValidator().validatePackage(pkg(value)).hasErrors
        }
        assertFalse(errors(0))
        assertFalse(errors(1))
        assertTrue(errors(-1))
        assertTrue(errors(2))
    }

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
        val array = ChirResolvedTypeRef(ChirVArrayType(int, 2))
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
    fun `resolves aggregate fields by package-qualified declaration identity`() {
        val leftId = ChirTypeDeclarationId("left", "Record")
        val rightId = ChirTypeDeclarationId("right", "Record")
        val left = DefaultChirStructDeclaration(
            ChirSemanticId("type:left"), "Record", leftId,
            fieldDeclarations = listOf(DefaultChirVariableDeclaration(ChirSemanticId("field:left"), "value", int, false)),
        )
        val right = DefaultChirStructDeclaration(
            ChirSemanticId("type:right"), "Record", rightId,
            fieldDeclarations = listOf(DefaultChirVariableDeclaration(ChirSemanticId("field:right"), "value", double, false)),
        )
        val valid = typed(ChirResolvedTypeRef(ChirStructType(leftId)), ChirConstant.Aggregate(listOf(typed(int, integer(42)))))
        val validPackage = pkg(valid).copy(typeDefinitions = listOf(left, right))
        assertTrue(ChirConstantValidator.validate(validPackage).isEmpty())
        val invalid = valid.copy(type = ChirResolvedTypeRef(ChirStructType(rightId)))
        val invalidPackage = pkg(invalid).copy(typeDefinitions = listOf(left, right))
        assertTrue(ChirConstantValidator.validate(invalidPackage).any { it.code == "INVALID_TYPED_CONSTANT" })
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

    private val staticOwner = ChirSemanticId("type:owner")
    private val staticField = DefaultChirVariableDeclaration(
        target, "shared", int, false, staticOwnerId = staticOwner,
    )

    private fun staticPackage(vararg blocks: ChirBlock): ChirPackage {
        val owner = DefaultChirClassDeclaration(staticOwner, "Owner", ChirTypeDeclarationId("", "Owner"), memberDeclarations = listOf(staticField),
        )
        val init = DefaultChirFunctionDeclaration(
            ChirSemanticId("fn:static_init"), "initialize", ChirResolvedTypeRef(ChirPrimitiveType.UNIT),
            emptyList(), blocks.toList(), blocks.first().semanticId,
        )
        return ChirPackage(
            ChirSemanticId("pkg:static"), "static",
            listOf(ChirModule(ChirSemanticId("mod:static"), "static", listOf(owner))),
            ChirPackageMembers(globalFunctions = listOf(init)),
            packageInitFunctionId = init.semanticId,
        )
    }

    private fun staticWrite(site: String) = ChirGlobalInitializeExpression(
        ChirSemanticId("expr:write:$site"), staticField.semanticId,
        ChirConstantValue(ChirSemanticId("const:write:$site"), int, integer(42)),
    )

    @Test
    fun `validates canonical static field ownership and excludes instance initialization`() {
        val entry = ChirSemanticId("block:entry")
        val original = staticPackage(ChirBlock(
            entry, "entry", listOf(staticWrite("entry")), ChirReturnTerminator(ChirSemanticId("term:return")),
        ))
        assertFalse(DefaultChirValidator().validatePackage(original).hasErrors)
        assertEquals(original, ChirPackageCodec.deserialize(ChirPackageCodec.serialize(original)))
        val owner = original.modules.single().declarations.single() as DefaultChirClassDeclaration
        fun withOwner(fieldOwner: org.cangnova.cangjie.chir.core.declaration.ChirDeclaration) =
            original.copy(modules = listOf(original.modules.single().copy(declarations = listOf(fieldOwner))))

        assertInvalid(
            withOwner(owner.copy(memberDeclarations = listOf(staticField.copy(staticOwnerId = ChirSemanticId("type:missing"))))),
            "INVALID_STATIC_FIELD_OWNER",
        )
        assertInvalid(original.copy(members = original.members.copy(globalVariables = listOf(staticField))), "INVALID_STATIC_FIELD_OWNER")
        assertInvalid(
            withOwner(DefaultChirStructDeclaration(staticOwner, "Owner", ChirTypeDeclarationId("", "Owner"), fieldDeclarations = listOf(staticField), memberDeclarations = listOf(staticField))),
            "INVALID_STATIC_FIELD_OWNER",
        )
        assertInvalid(
            original.copy(
                modules = listOf(original.modules.single().copy(declarations = emptyList())),
                importedTypeDefinitions = listOf(owner),
            ),
            "INVALID_STATIC_FIELD_OWNER",
        )
        val constructorBlock = ChirBlock(
            ChirSemanticId("block:ctor"), "entry",
            listOf(ChirInstanceInitializeExpression(ChirSemanticId("expr:ctor_write"), target, staticWrite("ctor").value)),
            ChirReturnTerminator(ChirSemanticId("term:ctor")),
        )
        val constructor = DefaultChirFunctionDeclaration(
            ChirSemanticId("fn:ctor"), "init", ChirResolvedTypeRef(ChirPrimitiveType.UNIT),
            emptyList(), listOf(constructorBlock), constructorBlock.semanticId, constructedTypeId = staticOwner,
        )
        assertInvalid(withOwner(owner.copy(memberDeclarations = listOf(staticField, constructor))), "INVALID_INSTANCE_INITIALIZATION")
    }

    @Test
    fun `allows alternative initializer sites but rejects skipped and repeated execution`() {
        val entry = ChirSemanticId("block:entry")
        val left = ChirSemanticId("block:left")
        val right = ChirSemanticId("block:right")
        val exit = ChirSemanticId("block:exit")
        val condition = ChirConstantValue(
            ChirSemanticId("const:condition"), ChirResolvedTypeRef(ChirPrimitiveType.BOOL), ChirConstant.Bool(true),
        )
        val start = ChirBlock(
            entry, "entry", emptyList(), ChirConditionalBranchTerminator(ChirSemanticId("term:branch"), condition, left, right),
        )
        val a = ChirBlock(left, "left", listOf(staticWrite("left")), ChirBranchTerminator(ChirSemanticId("term:left"), exit))
        val b = ChirBlock(right, "right", listOf(staticWrite("right")), ChirBranchTerminator(ChirSemanticId("term:right"), exit))
        val end = ChirBlock(exit, "exit", emptyList(), ChirReturnTerminator(ChirSemanticId("term:return")))
        val valid = staticPackage(start, a, b, end)
        assertFalse(DefaultChirValidator().validatePackage(valid).hasErrors)
        assertEquals(valid, ChirPackageCodec.deserialize(ChirPackageCodec.serialize(valid)))
        assertInvalid(staticPackage(start, a, b.copy(expressions = emptyList()), end), "INVALID_GLOBAL_INITIALIZATION")
        assertInvalid(staticPackage(start, a, b, end.copy(expressions = listOf(staticWrite("exit")))), "INVALID_GLOBAL_INITIALIZATION")
        assertInvalid(
            staticPackage(start, a.copy(terminator = ChirBranchTerminator(ChirSemanticId("term:loop"), left)), b, end),
            "INVALID_GLOBAL_INITIALIZATION",
        )
        val read = ChirMemoryExpression(
            ChirSemanticId("expr:read"), "load",
            ChirGlobalValue(target, ChirResolvedTypeRef(ChirRefType(int, false)), "shared"),
            resultType = int,
        )
        assertInvalid(staticPackage(start.copy(expressions = listOf(read)), a, b, end), "INVALID_GLOBAL_INITIALIZATION")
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
