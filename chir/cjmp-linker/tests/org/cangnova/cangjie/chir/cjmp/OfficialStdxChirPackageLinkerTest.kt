package org.cangnova.cangjie.chir.cjmp

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirNominalTypeDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageAccessLevel
import org.cangnova.cangjie.chir.core.serializer.ChirPackageCodec
import org.cangnova.cangjie.chir.core.serializer.DefaultOfficialStdxChirPackageImporter
import org.cangnova.cangjie.chir.core.serializer.OfficialStdxChirNominalTypeIdentity
import org.cangnova.cangjie.chir.core.serializer.OfficialStdxChirSemanticPackageDecoder
import org.cangnova.cangjie.chir.core.declaration.ChirTypeDefinitionKind
import org.cangnova.cangjie.chir.core.type.ChirGenericType
import org.cangnova.cangjie.chir.core.type.ChirClassType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OfficialStdxChirPackageLinkerTest {
    @Test
    fun `links a function imported through the current Stdx schema`() {
        val functionId = ChirSemanticId("@stdx.test.Value")
        val common = packageWithValue(bodyLiteral = "0")
        val specific = packageWithValue(bodyLiteral = "314", moduleName = "specific")
        val semanticPackage = OfficialStdxChirSemanticPackageDecoder.decode(ChirPackageCodec.serialize(common))

        assertEquals("cjmp_raw_chir_stdx", semanticPackage.metadata.name)
        val decodedFunction = DefaultOfficialStdxChirPackageImporter()
            .importPackage(semanticPackage, common.semanticId)
            .modules
            .flatMap { it.declarations }
            .filterIsInstance<DefaultChirFunctionDeclaration>()
            .single()
        assertEquals(functionId, decodedFunction.semanticId)

        val linked = DefaultCjmpLegacyChirPackageLinker().link(
            commonSemanticPackage = semanticPackage,
            specificPackage = specific,
            plan = CjmpChirActualizationPlan(setOf(functionId)),
        )
        val actualized = linked.modules.flatMap { it.declarations }
            .filterIsInstance<DefaultChirFunctionDeclaration>()
            .single { it.semanticId == functionId }
        assertTrue(actualized.hasBody)
        assertFalse(actualized.isImported)
        assertEquals(
            "314",
            ((actualized.blocks.single().terminator as ChirReturnTerminator).returnValue as ChirConstantValue).literal,
        )
    }

    @Test
    fun `imports the complete current package before linking`() {
        val common = packageWithValue(bodyLiteral = "7")
        val semanticPackage = OfficialStdxChirSemanticPackageDecoder.decode(ChirPackageCodec.serialize(common))
        val imported = DefaultOfficialStdxChirPackageImporter().importPackage(semanticPackage, common.semanticId)

        assertEquals(common.name, imported.name)
        assertEquals(common.accessLevel, imported.accessLevel)
        assertEquals(1, imported.modules.single().declarations.filterIsInstance<DefaultChirFunctionDeclaration>().size)
        assertTrue(semanticPackage.types.isNotEmpty())
        assertTrue(semanticPackage.values.isNotEmpty())
        assertTrue(semanticPackage.expressions.isNotEmpty())
    }

    @Test
    fun `links generic nominal identities from current Stdx definitions`() {
        val typeDeclarationId = ChirTypeDeclarationId("cjmp_stdx_generic", "Box")
        val commonTypeParameterId = "common:Box:type-parameter:0"
        val specificTypeParameterId = "specific:Box:type-parameter:0"
        val commonTypeParameter = ChirResolvedTypeRef(
            ChirGenericType("T", declarationIndex = 0, semanticIdentity = commonTypeParameterId),
        )
        val specificTypeParameter = ChirResolvedTypeRef(
            ChirGenericType("U", declarationIndex = 0, semanticIdentity = specificTypeParameterId),
        )
        val commonBoxId = ChirSemanticId("common:Box")
        val specificBoxId = ChirSemanticId("specific:Box")
        val matcherBoxId = ChirSemanticId("matcher:Box")
        val commonBox = DefaultChirClassDeclaration(
            semanticId = commonBoxId,
            name = "Box",
            typeDeclarationId = typeDeclarationId,
            typeParameters = listOf("T"),
            typeParameterTypes = listOf(commonTypeParameter),
            isInterface = true,
        )
        val specificBox = DefaultChirClassDeclaration(
            semanticId = specificBoxId,
            name = "Box",
            typeDeclarationId = typeDeclarationId,
            typeParameters = listOf("U"),
            typeParameterTypes = listOf(specificTypeParameter),
            isInterface = true,
        )
        val genericBoxType = ChirResolvedTypeRef(
            ChirClassType(typeDeclarationId, typeArguments = listOf(commonTypeParameter)),
        )
        val valuePackage = packageWithValue(bodyLiteral = "0")
        val valueModule = valuePackage.modules.single()
        val valueFunction = valueModule.declarations.single() as DefaultChirFunctionDeclaration
        val common = valuePackage.copy(
            semanticId = ChirSemanticId("package:cjmp_stdx_generic"),
            name = "cjmp_stdx_generic",
            modules = listOf(
                valueModule.copy(
                    declarations = listOf(
                        valueFunction.copy(
                            parameters = valueFunction.parameters + DefaultChirVariableDeclaration(
                                semanticId = ChirSemanticId("common:Box:parameter"),
                                name = "box",
                                type = genericBoxType,
                                mutable = false,
                            ),
                        ),
                    ),
                ),
            ),
            typeDefinitions = listOf(commonBox),
        )
        val semanticPackage = OfficialStdxChirSemanticPackageDecoder.decode(ChirPackageCodec.serialize(common))
        val specific = ChirPackage(
            semanticId = common.semanticId,
            name = common.name,
            modules = emptyList(),
            typeDefinitions = listOf(specificBox),
            accessLevel = ChirPackageAccessLevel.PUBLIC,
        )

        val linked = DefaultCjmpLegacyChirPackageLinker().link(
            commonSemanticPackage = semanticPackage,
            specificPackage = specific,
            plan = CjmpChirActualizationPlan(
                declarationPairs = setOf(CjmpChirDeclarationPair(matcherBoxId, specificBoxId)),
                typeParameterPairs = setOf(CjmpChirTypeParameterPair(matcherBoxId, 0, specificBoxId, 0)),
                commonNominalTypeIdentities = mapOf(
                    matcherBoxId to OfficialStdxChirNominalTypeIdentity(
                        typeDeclarationId,
                        ChirTypeDefinitionKind.CLASS,
                    ),
                ),
            ),
        )

        val linkedBox = linked.typeDefinitions.filterIsInstance<ChirNominalTypeDeclaration>().single()
        assertEquals(specificBoxId, linkedBox.semanticId)
        assertEquals(listOf("U"), linkedBox.typeParameters)
        val linkedTypeParameter = (linkedBox.typeParameterTypes.single() as ChirResolvedTypeRef).type as ChirGenericType
        assertEquals(specificTypeParameterId, linkedTypeParameter.semanticIdentity)
    }

    private fun packageWithValue(bodyLiteral: String, moduleName: String = "common"): ChirPackage {
        val packageName = "cjmp_raw_chir_stdx"
        val functionId = ChirSemanticId("@stdx.test.Value")
        val parameterId = ChirSemanticId("${functionId.value}:parameter:0")
        val blockId = ChirSemanticId("${functionId.value}:entry")
        val int64Type = ChirResolvedTypeRef(ChirPrimitiveType.INT64)
        val function = DefaultChirFunctionDeclaration(
            semanticId = functionId,
            name = "Value",
            returnType = int64Type,
            parameters = listOf(
                DefaultChirVariableDeclaration(
                    semanticId = parameterId,
                    name = "input",
                    type = int64Type,
                    mutable = false,
                ),
            ),
            blocks = listOf(
                ChirBlock(
                    semanticId = blockId,
                    name = "entry",
                    expressions = emptyList(),
                    terminator = ChirReturnTerminator(
                        semanticId = ChirSemanticId("${functionId.value}:return"),
                        returnValue = ChirConstantValue(
                            semanticId = ChirSemanticId("${functionId.value}:result"),
                            type = int64Type,
                            literal = bodyLiteral,
                        ),
                    ),
                ),
            ),
            entryBlockId = blockId,
        )
        return ChirPackage(
            semanticId = ChirSemanticId("package:$packageName"),
            name = packageName,
            modules = listOf(
                ChirModule(
                    semanticId = ChirSemanticId("module:$moduleName"),
                    name = moduleName,
                    declarations = listOf(function),
                ),
            ),
            accessLevel = ChirPackageAccessLevel.PUBLIC,
        )
    }
}
