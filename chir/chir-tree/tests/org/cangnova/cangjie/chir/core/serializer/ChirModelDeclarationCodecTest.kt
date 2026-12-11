package org.cangnova.cangjie.chir.core.serializer

import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId

import org.cangnova.cangjie.chir.core.attribute.ChirBooleanAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.expression.ChirGlobalInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirMemoryExpression
import org.cangnova.cangjie.chir.core.type.ChirRefType
import org.cangnova.cangjie.chir.core.value.ChirGlobalValue
import org.cangnova.cangjie.chir.core.declaration.DefaultChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirEnumDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirExtendDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirInterfaceDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirPropertyDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirTypeDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageAccessLevel
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.type.ChirCPointerType
import org.cangnova.cangjie.chir.core.type.ChirClassType
import org.cangnova.cangjie.chir.core.type.ChirFunctionType
import org.cangnova.cangjie.chir.core.type.ChirGenericType
import org.cangnova.cangjie.chir.core.type.ChirNamedType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirTupleType
import org.cangnova.cangjie.chir.core.type.ChirStructType
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantSymbolKind
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.chir.core.value.ChirTypedConstant
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigInteger

@OptIn(ExperimentalUnsignedTypes::class)
class ChirModelDeclarationCodecTest {
    private val int = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
    private val unit = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
    private val attrs = emptySet<org.cangnova.cangjie.chir.core.attribute.ChirAttribute>()

    private fun id(value: String) = ChirSemanticId(value)

    private fun number(n: Long) = ChirTypedConstant(int, ChirConstant.Integer(BigInteger.valueOf(n)))

    @Test
    fun `all declaration categories and module ownership round trip without losing initializers`() {
        val original = fixture()
        val encoded = ChirPackageCodec.serialize(original)
        val restored = ChirPackageCodec.deserialize(encoded)
        assertEquals(original, restored)
        assertArrayEquals(encoded, ChirPackageCodec.serialize(restored))
        assertEquals(
            original.members.globalFunctions
                .single()
                .semanticId,
            restored.packageInitFunctionId,
        )
        assertEquals(
            original.modules
                .first()
                .declarations
                .first()
                .semanticId,
            restored.packageLiteralInitFunctionId,
        )
    }

    @Test
    fun `package with only globals and empty modules round trips`() {
        val pkg =
            ChirPackage(
                id("pkg:globals"),
                "globals",
                listOf(ChirModule(id("mod:empty"), "empty", emptyList())),
                ChirPackageMembers(
                    globalVariables =
                        listOf(
                            DefaultChirVariableDeclaration(
                                id("global:n"),
                                "n",
                                int,
                                true,
                                initializer = number(42),
                            ),
                        ),
                ),
            )
        assertEquals(pkg, ChirPackageCodec.deserialize(ChirPackageCodec.serialize(pkg)))
        val empty = pkg.copy(modules = emptyList(), members = ChirPackageMembers())
        assertEquals(empty, ChirPackageCodec.deserialize(ChirPackageCodec.serialize(empty)))
    }

    @Test
    fun `package functions preserve initialization identity separately from ordinary stores`() {
        val target = DefaultChirVariableDeclaration(id("global:immutable"), "immutable", int, false)
        val writable = DefaultChirVariableDeclaration(id("global:mutable"), "mutable", int, true, initializer = number(0))
        val initId = id("fn:package-init")
        val entry = id("block:package-init")
        val init = ChirGlobalInitializeExpression(id("expr:init"), target.semanticId,
            ChirConstantValue(id("literal:init"), int, number(42).constant))
        val store = ChirMemoryExpression(
            semanticId = id("expr:store"), operation = "store",
            address = ChirGlobalValue(writable.semanticId, ChirResolvedTypeRef(ChirRefType(int, true)), writable.name),
            value = ChirConstantValue(id("literal:store"), int, number(7).constant),
            resultType = null,
            resultLocalValue = null,
        )
        val block = ChirBlock(entry, "entry", listOf(init, store), ChirReturnTerminator(id("term:return"), null))
        val function = DefaultChirFunctionDeclaration(initId, "packageInit", unit, emptyList(), listOf(block), entry)
        val helper = function("helper").copy(attributes = emptySet(), parameters = listOf(
            DefaultChirVariableDeclaration(id("param:helper"), "param", int, false),
        ))
        val pkg = ChirPackage(id("pkg:initializer"), "initializer", emptyList(),
            ChirPackageMembers(globalVariables = listOf(target, writable), globalFunctions = listOf(function, helper)),
            packageInitFunctionId = initId)
        val encoded = ChirPackageCodec.serialize(pkg)
        val restored = ChirPackageCodec.deserialize(encoded)
        assertEquals(pkg, restored)
        assertArrayEquals(encoded, ChirPackageCodec.serialize(restored))
        val metadata = OfficialStdxChirPackageEncoder.decodeCodecPath(
            OfficialStdxChirSemanticPackageDecoder.decode(encoded).metadata.path,
        )!!
        assertEquals(2, metadata.packageFunctions.size)
        assertEquals(1, metadata.globalInitializers.size)
        val bad = pkg.copy(members = pkg.members.copy(globalFunctions = listOf(function.copy(
            blocks = listOf(block.copy(expressions = listOf(init, init.copy(semanticId = id("expr:init-again"))))),
        ))))
        assertThrows(ChirSerializationException::class.java) {
            ChirPackageCodec.deserialize(ChirPackageCodec.serialize(bad))
        }
    }

    @Test
    fun `unreferenced module nominal definitions retain ordered members and static storage`() {
        val ownerId = id("def:Storage")
        val field = DefaultChirVariableDeclaration(id("field:storage"), "shared", int, false,
            initializer = number(42), staticOwnerId = ownerId)
        val instance = DefaultChirVariableDeclaration(id("field:instance"), "instance", int, true)
        val method = function("read").copy(attributes = emptySet(), parameters = listOf(
            DefaultChirVariableDeclaration(id("param:read"), "param", int, false),
        ))
        val owner = DefaultChirClassDeclaration(ownerId, "Storage", ChirTypeDeclarationId("ownership", "Storage"),
            memberDeclarations = listOf(method, field, instance))
        val top = function("top").copy(attributes = emptySet(), parameters = listOf(
            DefaultChirVariableDeclaration(id("param:top"), "param", int, false),
        ))
        val pair = DefaultChirStructDeclaration(id("def:Pair"), "Pair", ChirTypeDeclarationId("ownership", "Pair"),
            fieldDeclarations = listOf(DefaultChirVariableDeclaration(id("field:pair"), "value", int, false)))
        val pkg = ChirPackage(id("pkg:ownership"), "ownership",
            listOf(ChirModule(id("mod:ownership"), "ownership", listOf(owner, top, pair))))
        val encoded = ChirPackageCodec.serialize(pkg)
        val restored = ChirPackageCodec.deserialize(encoded)
        assertEquals(pkg, restored)
        assertArrayEquals(encoded, ChirPackageCodec.serialize(restored))
        val official = OfficialStdxChirSemanticPackageDecoder.decode(encoded)
        assertEquals(2, official.definitions.size)
        assertTrue(restored.members.globalVariables.isEmpty())
        assertTrue(restored.typeDefinitions.isEmpty())
        assertEquals(setOf(owner.typeDeclarationId, pair.typeDeclarationId), restored.nominalTypeDefinitionsById.keys)
    }

    @Test
    fun `functionless Stdx packages preserve typed scalar global initializers`() {
        val cases = listOf(
            ChirPrimitiveType.INT64 to ChirConstant.Integer(BigInteger.valueOf(Long.MIN_VALUE)),
            ChirPrimitiveType.UINT64 to ChirConstant.Integer(BigInteger.ONE.shiftLeft(64).subtract(BigInteger.ONE)),
            ChirPrimitiveType.BOOL to ChirConstant.Bool(true),
            ChirPrimitiveType.FLOAT64 to ChirConstant.Float64((-1.25).toRawBits()),
            ChirPrimitiveType.RUNE to ChirConstant.Rune(0x1f600),
        )
        val globals = cases.mapIndexed { index, (primitive, constant) ->
            val type = ChirResolvedTypeRef(primitive)
            DefaultChirVariableDeclaration(id("global:scalar:$index"), "scalar$index", type, index % 2 == 0,
                initializer = ChirTypedConstant(type, constant))
        }
        val imported = DefaultChirVariableDeclaration(id("global:external"), "external", int, true)
        val pkg = ChirPackage(id("pkg:scalars"), "scalars", emptyList(),
            ChirPackageMembers(globalVariables = globals, importedVariables = listOf(imported)))
        val encoded = ChirPackageCodec.serialize(pkg)
        assertEquals(pkg, ChirPackageCodec.deserialize(encoded))
        val official = OfficialStdxChirSemanticPackageDecoder.decode(encoded)
        val importedPackage = DefaultOfficialStdxChirPackageImporter().importPackage(official, pkg.semanticId)
        assertEquals(globals, importedPackage.members.globalVariables)
        assertEquals(listOf(imported), importedPackage.members.importedVariables)
        assertTrue(importedPackage.modules.isEmpty())
    }

    @Test
    fun `rejects legacy initializer attributes imported initializers and conflicting identities`() {
        val pkg = fixture()
        val root = pkg.members.globalVariables.first() as DefaultChirVariableDeclaration
        assertThrows(ChirSerializationException::class.java) {
            ChirPackageCodec.serialize(
                pkg.copy(
                    members =
                        pkg.members.copy(globalVariables = listOf(root.copy(attributes = setOf(ChirStringAttribute("initializer", "1"))))),
                ),
            )
        }
        assertThrows(ChirSerializationException::class.java) {
            ChirPackageCodec.serialize(pkg.copy(members = pkg.members.copy(importedVariables = listOf(root))))
        }
        assertThrows(ChirSerializationException::class.java) {
            ChirPackageCodec.serialize(pkg.copy(members = pkg.members.copy(globalVariables = listOf(root, root.copy(name = "conflict")))))
        }
    }

    private fun function(name: String): DefaultChirFunctionDeclaration {
        val semantic = id("fn:$name")
        val p = DefaultChirVariableDeclaration(id("param:$name"), "param", int, false, attrs)
        val block =
            ChirBlock(
                id("block:$name"),
                "entry",
                emptyList(),
                ChirReturnTerminator(id("return:$name"), ChirParameterValue(p.semanticId, int, p.name, semantic)),
            )
        return DefaultChirFunctionDeclaration(semantic, name, int, listOf(p), listOf(block), block.semanticId, attrs)
    }

    @Test
    fun nestedAggregateGlobalInitializersRoundTripThroughSyntheticPackageInit() {
        val structId = ChirTypeDeclarationId("nested", "Record")
        val structType = ChirResolvedTypeRef(ChirStructType(structId, listOf(int)))
        val structDeclaration = DefaultChirStructDeclaration(
            id("type:nested-record"),
            "Record",
            structId,
            fieldDeclarations = listOf(DefaultChirVariableDeclaration(id("field:nested-record:value"), "value", int, false)),
        )
        val tupleType = ChirResolvedTypeRef(ChirTupleType(listOf(int, structType)))
        val nestedStruct = ChirTypedConstant(
            structType,
            ChirConstant.Aggregate(listOf(number(7))),
        )
        val initializer = ChirTypedConstant(
            tupleType,
            ChirConstant.Aggregate(listOf(number(3), nestedStruct)),
        )
        val global = DefaultChirVariableDeclaration(
            id("global:nested-aggregate"),
            "nestedAggregate",
            tupleType,
            mutable = false,
            initializer = initializer,
        )
        val pkg = ChirPackage(
            id("pkg:nested-aggregate"),
            "nested-aggregate",
            modules = emptyList(),
            members = ChirPackageMembers(globalVariables = listOf(global)),
            typeDefinitions = listOf(structDeclaration),
        )

        val encoded = ChirPackageCodec.serialize(pkg)
        val metadata = OfficialStdxChirPackageEncoder.decodeCodecPath(
            OfficialStdxChirSemanticPackageDecoder.decode(encoded).metadata.path,
        )!!
        assertEquals(1, metadata.loweredGlobalInitializers.size)
        assertTrue(metadata.syntheticPackageInitializer != null)

        val restored = ChirPackageCodec.deserialize(encoded)
        assertEquals(pkg, restored)
        assertArrayEquals(encoded, ChirPackageCodec.serialize(restored))
    }

    @Test
    fun staticAggregateAndSymbolAddressInitializersRoundTripThroughPackageInit() {
        val target = DefaultChirVariableDeclaration(
            semanticId = id("global:static-target"),
            name = "staticTarget",
            type = int,
            mutable = false,
            attributes = attrs,
            initializer = number(11),
        )
        val pointerType = ChirResolvedTypeRef(ChirCPointerType(int))
        val pairType = ChirResolvedTypeRef(ChirTupleType(listOf(int, pointerType)))
        val initializer = ChirTypedConstant(
            pairType,
            ChirConstant.Aggregate(
                listOf(
                    number(7),
                    ChirTypedConstant(
                        pointerType,
                        ChirConstant.SymbolAddress(target.semanticId, ChirConstantSymbolKind.GLOBAL),
                    ),
                ),
            ),
        )
        val ownerId = id("type:Holder")
        val staticField = DefaultChirVariableDeclaration(
            semanticId = id("field:Holder:pair"),
            name = "pair",
            type = pairType,
            mutable = false,
            attributes = attrs,
            initializer = initializer,
            staticOwnerId = ownerId,
        )
        val owner = DefaultChirClassDeclaration(
            semanticId = ownerId,
            name = "Holder",
            typeDeclarationId = ChirTypeDeclarationId("static-init", "Holder"),
            memberDeclarations = listOf(staticField),
        )
        val pkg = ChirPackage(
            semanticId = id("pkg:static-aggregate"),
            name = "static-aggregate",
            modules = emptyList(),
            members = ChirPackageMembers(globalVariables = listOf(target)),
            typeDefinitions = listOf(owner),
        )

        val encoded = ChirPackageCodec.serialize(pkg)
        val metadata = OfficialStdxChirPackageEncoder.decodeCodecPath(
            OfficialStdxChirSemanticPackageDecoder.decode(encoded).metadata.path,
        )!!
        assertEquals(1, metadata.loweredGlobalInitializers.size)
        assertTrue(metadata.syntheticPackageInitializer != null)

        val restored = ChirPackageCodec.deserialize(encoded)
        assertEquals(pkg, restored)
        assertArrayEquals(encoded, ChirPackageCodec.serialize(restored))
    }
    private fun fixture(): ChirPackage {
        val target = DefaultChirVariableDeclaration(id("global:target"), "target", int, true, attrs, number(42))
        val ptr = ChirResolvedTypeRef(ChirCPointerType(int))
        val pair = ChirResolvedTypeRef(ChirTupleType(listOf(int, ptr)))
        val aggregate =
            ChirTypedConstant(
                pair,
                ChirConstant.Aggregate(
                    listOf(
                        number(7),
                        ChirTypedConstant(ptr, ChirConstant.SymbolAddress(target.semanticId, ChirConstantSymbolKind.GLOBAL)),
                    ),
                ),
            )
        val root = DefaultChirVariableDeclaration(id("global:root"), "root", pair, false, attrs, aggregate)
        val init = function("init")
        val signature = ChirResolvedTypeRef(ChirFunctionType(listOf(int), int))
        val callback =
            DefaultChirVariableDeclaration(
                id("global:callback"),
                "callback",
                signature,
                false,
                initializer = ChirTypedConstant(signature, ChirConstant.SymbolAddress(init.semanticId, ChirConstantSymbolKind.FUNCTION)),
            )
        val external =
            DefaultChirFunctionDeclaration(
                id("fn:external"), "external", unit, emptyList(), emptyList(), null, attrs,
                hasBody = false,
                isImported = true,
            )
        val field = DefaultChirVariableDeclaration(id("field:value"), "value", int, true, attrs)
        val recordTypeParameter = ChirResolvedTypeRef(ChirGenericType("T", semanticIdentity = "type:struct:T:0"))
        val struct =
            DefaultChirStructDeclaration(id("type:struct"), "Record", ChirTypeDeclarationId("", "Record"),
                listOf("T"),
                listOf(field),
                listOf(field, function("method")),
                attrs,
                typeParameterTypes = listOf(recordTypeParameter),
            )
        val ifaceTypeId = ChirTypeDeclarationId("", "InterfaceType")
        val ifaceType = ChirResolvedTypeRef(ChirClassType(ifaceTypeId))
        val ifaceTypeDefinition = DefaultChirClassDeclaration(
            id("type:iface-type"), "InterfaceType", ifaceTypeId,
            isInterface = true,
        )
        val classTypeParameter = ChirResolvedTypeRef(ChirGenericType("T", semanticIdentity = "type:class:T:0"))
        val clazz =
            DefaultChirClassDeclaration(id("type:class"), "Class", ChirTypeDeclarationId("", "Class"),
                listOf("T"),
                emptyList(),
                listOf(ifaceType),
                listOf(function("member")),
                attrs,
                typeParameterTypes = listOf(classTypeParameter),
            )
        val enum = DefaultChirEnumDeclaration(id("type:enum"), "Choice", ChirTypeDeclarationId("", "Choice"), cases = listOf("A", "B"), attributes = attrs)
        val moduleFunction = function("literal_init")
        val block =
            ChirBlock(
                id("block:constant"),
                "entry",
                emptyList(),
                ChirReturnTerminator(id("return:constant"), ChirConstantValue(id("value:constant"), pair, aggregate.constant)),
            )
        val constantFunction =
            DefaultChirFunctionDeclaration(
                id("fn:constant"),
                "constant",
                pair,
                emptyList(),
                listOf(block),
                block.semanticId,
            )
        return ChirPackage(
            id("pkg:declarations"),
            "declarations",
            listOf(
                ChirModule(id("mod:main"), "main", listOf(moduleFunction, clazz, enum, constantFunction)),
                ChirModule(id("mod:empty"), "empty", emptyList()),
            ),
            ChirPackageMembers(
                listOf(root, target, callback),
                listOf(init),
                listOf(DefaultChirVariableDeclaration(id("global:external"), "external", int, false)),
                listOf(external),
            ),
            listOf(struct, ifaceTypeDefinition),
            emptyList(),
            init.semanticId,
            moduleFunction.semanticId,
            ChirPackageAccessLevel.PUBLIC,
        )
    }
}
