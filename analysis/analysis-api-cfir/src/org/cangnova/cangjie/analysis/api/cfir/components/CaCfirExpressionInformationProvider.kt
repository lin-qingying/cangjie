package org.cangnova.cangjie.analysis.api.cfir.components

import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.api.CaImplementationDetail
import org.cangnova.cangjie.analysis.api.cfir.CaCfirSession
import org.cangnova.cangjie.analysis.api.components.CaExpressionInformationProvider
import org.cangnova.cangjie.analysis.api.impl.base.components.CaBaseSessionComponent
import org.cangnova.cangjie.analysis.api.lifetime.withValidityAssertion
import org.cangnova.cangjie.analysis.api.symbols.CaCallableSymbol
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfir
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.CfirFunctionBodyOwner
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.expressions.CfirAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.CfirBlock
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirIfExpression
import org.cangnova.cangjie.cfir.expressions.CfirMatchExpression
import org.cangnova.cangjie.cfir.expressions.CfirReturnExpression
import org.cangnova.cangjie.cfir.expressions.CfirSynchronizedExpression
import org.cangnova.cangjie.cfir.expressions.CfirTryExpression
import org.cangnova.cangjie.cfir.expressions.CfirTupleLiteral
import org.cangnova.cangjie.cfir.expressions.CfirWrappedExpression
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.visitors.CfirDefaultVisitorVoid
import org.cangnova.cangjie.psi.CjDeclarationWithBody
import org.cangnova.cangjie.psi.CjElement
import org.cangnova.cangjie.psi.CjExpression

/**
 * 表达式结构与编译期常量信息入口。
 */
@OptIn(CaImplementationDetail::class)
internal class CaCfirExpressionInformationProvider(
    /**
     * 延迟取得当前 CFIR Analysis session。
     */
    override val analysisSessionProvider: () -> CaCfirSession,
) : CaBaseSessionComponent<CaCfirSession>(),
    CaExpressionInformationProvider {
    override val CjExpression.returnTargetSymbol: CaCallableSymbol?
        get() =
            withValidityAssertion {
                val element =
                    this@returnTargetSymbol.getOrBuildCfir(analysisSession.resolutionFacade)
                        ?: return@withValidityAssertion null
                if (element is CfirReturnExpression) {
                    return@withValidityAssertion analysisSession.cfirSymbolBuilder.buildSymbol(
                        element.target.labeledElement.symbol,
                    ) as? CaCallableSymbol
                }
                val psiContainer =
                    PsiTreeUtil.getParentOfType(this@returnTargetSymbol, CjDeclarationWithBody::class.java)
                        as? CjElement ?: return@withValidityAssertion null
                val container = psiContainer.getOrBuildCfir(analysisSession.resolutionFacade)
                val function =
                    when (container) {
                        is CfirFunction -> container
                        is CfirAnonymousFunctionExpression -> container.anonymousFunction
                        else -> return@withValidityAssertion null
                    }
                var target: CfirFunctionBodyOwner? = null
                function.body?.accept(
                    object : CfirDefaultVisitorVoid() {
                        override fun visitElement(child: CfirElement) {
                            if (target == null) child.acceptChildren(this)
                        }

                        override fun visitReturnExpression(returnExpression: CfirReturnExpression) {
                            if (returnExpression.result?.containsReturnValue(element) ==
                                true
                            ) {
                                target = returnExpression.target.labeledElement
                            }
                        }

                        override fun visitAnonymousFunctionExpression(anonymousFunctionExpression: CfirAnonymousFunctionExpression) = Unit

                        override fun visitFunction(function: CfirFunction) = Unit
                    },
                )
                // 仓颉的正文尾值不要求 CFIR 树已经插入 synthetic return。
                // 与 FunctionBodyTypeMismatchChecker 一致，以真实最外 body 的结果路径裁决 owner。
                val body = function.body
                if (target == null && function !is CfirConstructor &&
                    function.returnTypeRef.coneTypeOrNull != ConePrimitiveType.UNIT &&
                    body != null && body.statements.dropLast(1).none { it is CfirReturnExpression } &&
                    body.containsReturnValue(element)
                ) {
                    target = function
                }
                target?.let { analysisSession.cfirSymbolBuilder.buildSymbol(it.symbol) as? CaCallableSymbol }
            }

    /** 按真实结果位置寻找同一 CFIR 对象，排除条件、调用实参及嵌套函数正文。 */
    private fun CfirExpression.containsReturnValue(element: CfirElement): Boolean =
        when {
            this === element -> {
                true
            }

            this is CfirWrappedExpression -> {
                expression.containsReturnValue(element)
            }

            this is CfirBlock -> {
                (statements.lastOrNull() as? CfirExpression)?.containsReturnValue(element) == true
            }

            this is CfirIfExpression -> {
                elseBranch != null &&
                    (thenBranch.containsReturnValue(element) || elseBranch?.containsReturnValue(element) == true)
            }

            this is CfirMatchExpression -> {
                branches.any { it.body.containsReturnValue(element) }
            }

            this is CfirTryExpression -> {
                resources.isEmpty() &&
                    (
                        tryBlock.containsReturnValue(element) || catches.any { it.body.containsReturnValue(element) } ||
                            handlers.any { it.body.containsReturnValue(element) }
                    )
            }

            this is CfirSynchronizedExpression -> {
                body.containsReturnValue(element)
            }

            this is CfirTupleLiteral -> {
                elements.any { it.containsReturnValue(element) }
            }

            else -> {
                false
            }
        }

    /**
     * 判断表达式在当前位置是否以语句形态参与语义。
     */
    override val CjExpression.isStatementLike: Boolean
        get() =
            withValidityAssertion {
                this@isStatementLike.isStatementLikeExpression()
            }

    /**
     * 判断表达式是否可以稳定求得编译期常量值。
     */
    override val CjExpression.isCompileTimeConstant: Boolean
        get() =
            withValidityAssertion {
                analysisSession.evaluateCompileTimeValue(this@isCompileTimeConstant) != null
            }
}
