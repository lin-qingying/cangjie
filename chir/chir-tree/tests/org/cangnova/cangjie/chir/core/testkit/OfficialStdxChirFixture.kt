package org.cangnova.cangjie.chir.core.testkit

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirStructType
import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId

/** Current Stdx CHIR fixture covering all four independent table ID domains. */
object OfficialStdxChirFixture {
    fun packageModel(): ChirPackage {
        val intType = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val unitType = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
        val typeDeclarationId = ChirTypeDeclarationId("stdx.fixture", "Record")
        val recordType = ChirResolvedTypeRef(
            ChirStructType(typeDeclarationId, fieldTypes = listOf(intType)),
        )
        val field = DefaultChirVariableDeclaration(
            semanticId = ChirSemanticId("stdx.fixture:Record:value"),
            name = "value",
            type = intType,
            mutable = false,
        )
        val struct = DefaultChirStructDeclaration(
            semanticId = ChirSemanticId("stdx.fixture:Record"),
            name = "Record",
            typeDeclarationId = typeDeclarationId,
            fieldDeclarations = listOf(field),
        )
        val blockId = ChirSemanticId("stdx.fixture:main:block")
        val function = DefaultChirFunctionDeclaration(
            semanticId = ChirSemanticId("stdx.fixture:main"),
            name = "main",
            returnType = unitType,
            parameters = listOf(
                DefaultChirVariableDeclaration(
                    semanticId = ChirSemanticId("stdx.fixture:main:record"),
                    name = "record",
                    type = recordType,
                    mutable = false,
                ),
            ),
            blocks = listOf(
                ChirBlock(
                    semanticId = blockId,
                    name = "entry",
                    expressions = emptyList(),
                    terminator = ChirReturnTerminator(ChirSemanticId("stdx.fixture:main:return")),
                ),
            ),
            entryBlockId = blockId,
        )
        return ChirPackage(
            semanticId = ChirSemanticId("stdx.fixture:package"),
            name = "stdx.fixture",
            modules = listOf(
                ChirModule(
                    semanticId = ChirSemanticId("stdx.fixture:module"),
                    name = "stdx.fixture.module",
                    declarations = listOf(function),
                ),
            ),
            typeDefinitions = listOf(struct),
            packageInitFunctionId = function.semanticId,
        )
    }
}
