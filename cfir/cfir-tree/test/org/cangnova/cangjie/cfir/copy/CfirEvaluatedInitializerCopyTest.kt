package org.cangnova.cangjie.cfir.copy

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.CfirEvaluatorResult
import org.cangnova.cangjie.cfir.common.CfirPlatform
import org.cangnova.cangjie.cfir.common.CfirSourceModuleData
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.builder.buildFieldVariable
import org.cangnova.cangjie.cfir.declarations.impl.CfirDeclarationStatusImpl
import org.cangnova.cangjie.cfir.declarations.utils.evaluatedInitializer
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirLiteralExpression
import org.cangnova.cangjie.cfir.expressions.CfirLiteralKind
import org.cangnova.cangjie.cfir.expressions.builder.buildLiteralExpression
import org.cangnova.cangjie.cfir.scopes.CfirScope
import org.cangnova.cangjie.cfir.symbols.CfirFieldVariableSymbol
import org.cangnova.cangjie.cfir.types.CfirTypeRefOrigin
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.PrimitiveTypeKind
import org.cangnova.cangjie.cfir.types.builder.buildResolvedTypeRef
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.platform.CangJiePlatforms
import org.cangnova.cangjie.source.CjBinarySourceElement
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CfirEvaluatedInitializerCopyTest {
    private val module =
        CfirSourceModuleData(
            name = Name.identifier("owned-copy-test"),
            dependencies = emptyList(),
            refinementDependencies = emptyList(),
            targetPlatform = CangJiePlatforms.defaultCangJiePlatform,
            platform = CfirPlatform.DEFAULT,
        )

    private val attributes =
        object : CfirOwnedAttributeRemapper {
            override fun collectOwnedChildren(
                key: String,
                value: Any,
                visit: (CfirElement) -> Unit,
            ) {
                error("Test has no extension attribute: $key")
            }

            override fun copyAttribute(
                key: String,
                value: Any,
                context: CfirOwnedGraphCopyContext,
            ): Any = error("Test has no extension attribute: $key")
        }

    @Test
    fun evaluatedInitializerResultIsAnOwnedCopyChild() {
        val originalType = ConePrimitiveType(PrimitiveTypeKind.INT32)
        val remappedType = ConePrimitiveType(PrimitiveTypeKind.INT64)
        val initializer = literal(originalType)
        val evaluatedResult = literal(originalType)
        val aliasedResult = literal(originalType)
        assertNotSame(initializer, evaluatedResult)

        val field =
            savedField("evaluated", originalType, initializer).apply {
                evaluatedInitializer = CfirEvaluatorResult.Evaluated(evaluatedResult)
            }
        val aliasedField =
            savedField("evaluated-alias", originalType, aliasedResult).apply {
                evaluatedInitializer = CfirEvaluatorResult.Evaluated(aliasedResult)
            }
        val result =
            deepCopyOwnedGraphs(
                listOf(field, aliasedField),
                object : CfirTypeRefRemapper {
                    override fun remapType(
                        type: ConeCangJieType,
                        context: CfirOwnedGraphCopyContext,
                    ): ConeCangJieType = if (type === originalType) remappedType else type

                    // 当前 fixture 没有包含 scope 的 candidate；同 session 的域外 scope 显式借用。
                    override fun remapScope(
                        scope: CfirScope,
                        context: CfirOwnedGraphCopyContext,
                    ): CfirScope = scope
                },
                attributes,
            )

        val copiedField = result.getCopied(field)
        val copiedAliasedField = result.getCopied(aliasedField)
        val evaluatedCopy = copiedField.evaluatedInitializer
        assertTrue(evaluatedCopy is CfirEvaluatorResult.Evaluated)
        val copiedEvaluatedResult = (evaluatedCopy as CfirEvaluatorResult.Evaluated).result
        assertNotSame(initializer, copiedField.initializer)
        assertSame(result.getCopied(initializer), copiedField.initializer)
        assertNotSame(evaluatedResult, copiedEvaluatedResult)
        assertSame(result.getCopied(evaluatedResult), copiedEvaluatedResult)
        assertNotSame(copiedField.initializer, copiedEvaluatedResult)
        assertSame(remappedType, (copiedField.initializer as CfirExpression).coneTypeOrNull)
        assertSame(remappedType, (copiedEvaluatedResult as CfirExpression).coneTypeOrNull)
        assertSame(initializer, field.initializer)
        assertSame(evaluatedResult, (field.evaluatedInitializer as CfirEvaluatorResult.Evaluated).result)
        assertSame(originalType, initializer.coneTypeOrNull)
        assertSame(originalType, evaluatedResult.coneTypeOrNull)

        val copiedAliasedResult =
            (copiedAliasedField.evaluatedInitializer as CfirEvaluatorResult.Evaluated).result
        assertNotSame(aliasedResult, copiedAliasedResult)
        assertSame(result.getCopied(aliasedResult), copiedAliasedResult)
        assertSame(copiedAliasedField.initializer, copiedAliasedResult)
        assertSame(aliasedResult, aliasedField.initializer)
        assertSame(
            aliasedResult,
            (aliasedField.evaluatedInitializer as CfirEvaluatorResult.Evaluated).result,
        )
        assertSame(originalType, aliasedResult.coneTypeOrNull)
    }

    private fun savedField(
        name: String,
        type: ConeCangJieType,
        initializer: CfirExpression,
    ) = buildFieldVariable {
        source = source(name)
        moduleData = module
        resolvePhase = CfirResolvePhase.RAW_CFIR
        origin = CfirDeclarationOrigin.Source
        attributes = CfirDeclarationAttributes.EMPTY
        isLocal = true
        status = CfirDeclarationStatusImpl()
        isVar = false
        isTypeImplicit = false
        returnTypeRef =
            buildResolvedTypeRef {
                coneType = type
                typeUseOrigin = CfirTypeRefOrigin.COMPILER_ADDED
            }
        symbol = CfirFieldVariableSymbol(CallableId(Name.identifier(name)))
        this.name = Name.identifier(name)
        this.initializer = initializer
    }

    private fun literal(type: ConeCangJieType): CfirLiteralExpression =
        buildLiteralExpression {
            kind = CfirLiteralKind.INT
            value = "1"
            coneTypeOrNull = type
        }

    private fun source(name: String) = object : CjBinarySourceElement(name, null, name) {}
}
