package org.cangnova.cangjie.cfir.copy

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.CfirFunctionTarget
import org.cangnova.cangjie.cfir.common.CfirPlatform
import org.cangnova.cangjie.cfir.common.CfirSourceModuleData
import org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.builder.buildAnonymousFunction
import org.cangnova.cangjie.cfir.declarations.builder.buildNamedFunction
import org.cangnova.cangjie.cfir.declarations.impl.CfirDeclarationStatusImpl
import org.cangnova.cangjie.cfir.expressions.CfirBlock
import org.cangnova.cangjie.cfir.expressions.CfirLiteralKind
import org.cangnova.cangjie.cfir.expressions.builder.buildAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildBlock
import org.cangnova.cangjie.cfir.expressions.builder.buildLiteralExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildReturnExpression
import org.cangnova.cangjie.cfir.scopes.CfirScope
import org.cangnova.cangjie.cfir.symbols.CfirAnonymousFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.builder.buildImplicitTypeRef
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.platform.CangJiePlatforms
import org.cangnova.cangjie.source.CjBinarySourceElement
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CfirFunctionTargetCopyTest {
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

    private val typeRemapper =
        object : CfirTypeRefRemapper {
            override fun remapType(
                type: ConeCangJieType,
                context: CfirOwnedGraphCopyContext,
            ): ConeCangJieType = type

            // 当前 fixture 没有包含 scope 的 candidate；同 session 的域外 scope 显式借用。
            override fun remapScope(
                scope: CfirScope,
                context: CfirOwnedGraphCopyContext,
            ): CfirScope = scope
        }

    @Test
    fun ordinaryFunctionTargetIsCopiedAndReboundWithoutLambdaRole() {
        val target = CfirFunctionTarget(isLambda = false)
        val returned =
            buildReturnExpression {
                this.target = target
                result = literal()
            }
        val function = function(buildBlock { statements += returned })
        target.bind(function)

        val result = deepCopyOwnedGraphs(listOf(function), typeRemapper, attributes)
        val copiedFunction = result.getCopied(function)
        val copiedTarget = result.getCopied(returned).target as CfirFunctionTarget

        assertNotSame(target, copiedTarget)
        assertFalse(target.isLambda)
        assertFalse(copiedTarget.isLambda)
        assertSame(function, target.labeledElement)
        assertSame(copiedFunction, copiedTarget.labeledElement)
    }

    @Test
    fun lambdaTargetIsCopiedAndReboundWithLambdaRole() {
        val target = CfirFunctionTarget(isLambda = true)
        val returned =
            buildReturnExpression {
                this.target = target
                result = literal()
            }
        val lambda =
            buildAnonymousFunction {
                source = source("lambda")
                moduleData = module
                resolvePhase = CfirResolvePhase.RAW_CFIR
                origin = CfirDeclarationOrigin.Source
                this.attributes = CfirDeclarationAttributes.EMPTY
                isLocal = true
                status = CfirDeclarationStatusImpl()
                returnTypeRef = buildImplicitTypeRef()
                typeRef = buildImplicitTypeRef()
                symbol = CfirAnonymousFunctionSymbol()
                isLambda = true
                hasExplicitParameterList = false
                body = buildBlock { statements += returned }
            }
        target.bind(lambda)
        val wrapper =
            buildAnonymousFunctionExpression {
                anonymousFunction = lambda
                isTrailingLambda = false
            }

        val result = deepCopyOwnedGraphs(listOf(wrapper), typeRemapper, attributes)
        val copiedLambda = result.getCopied(lambda)
        val copiedTarget = result.getCopied(returned).target as CfirFunctionTarget

        assertNotSame(target, copiedTarget)
        assertTrue(target.isLambda)
        assertTrue(copiedTarget.isLambda)
        assertSame(lambda, target.labeledElement)
        assertSame(copiedLambda, copiedTarget.labeledElement)
    }

    private fun function(body: CfirBlock): CfirNamedFunction =
        buildNamedFunction {
            source = source("function")
            moduleData = module
            resolvePhase = CfirResolvePhase.RAW_CFIR
            origin = CfirDeclarationOrigin.Source
            this.attributes = CfirDeclarationAttributes.EMPTY
            isLocal = true
            status = CfirDeclarationStatusImpl()
            returnTypeRef = buildImplicitTypeRef()
            symbol = CfirNamedFunctionSymbol(CallableId(Name.identifier("function")))
            name = Name.identifier("function")
            this.body = body
            isMut = false
        }

    private fun literal() =
        buildLiteralExpression {
            kind = CfirLiteralKind.INT
            value = "1"
        }

    private fun source(name: String) = object : CjBinarySourceElement(name, null, name) {}
}
