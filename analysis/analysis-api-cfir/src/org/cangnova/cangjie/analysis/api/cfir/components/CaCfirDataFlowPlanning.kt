package org.cangnova.cangjie.analysis.api.cfir.components

import org.cangnova.cangjie.analysis.api.cfir.CaCfirSession
import org.cangnova.cangjie.analysis.api.cfir.utils.asCaType
import org.cangnova.cangjie.analysis.api.dataFlow.CaDataFlowInfo
import org.cangnova.cangjie.analysis.api.dataFlow.CaDataFlowStability
import org.cangnova.cangjie.analysis.api.evaluation.CaCompileTimeValue
import org.cangnova.cangjie.analysis.api.lifetime.CaLifetimeToken
import org.cangnova.cangjie.analysis.api.types.CaType
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfir
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.ContextCollector
import org.cangnova.cangjie.cfir.declarations.CfirProperty
import org.cangnova.cangjie.cfir.declarations.CfirVariable
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirResolvable
import org.cangnova.cangjie.cfir.expressions.CfirSmartcastStability
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.resolve.dfa.ExpressionCompletion
import org.cangnova.cangjie.cfir.types.resolvedType
import org.cangnova.cangjie.psi.CjCallExpression
import org.cangnova.cangjie.psi.CjDotQualifiedExpression
import org.cangnova.cangjie.psi.CjExpression
import org.cangnova.cangjie.psi.CjParenthesizedExpression
import org.cangnova.cangjie.psi.CjReferenceExpression

/**
 * CFIR 数据流快照实现。
 *
 * 表达式完成类型、编译期值、纯引用形状和当前 CFG 位置的真实 binding 稳定性。
 */
internal class CaCfirDataFlowInfoImpl(
    /**
     * 表达式当前解析出的公开类型。
     */
    override val expressionType: CaType?,
    /**
     * 表达式可求出的编译期值。
     */
    override val compileTimeValue: CaCompileTimeValue?,
    /**
     * 表达式是否只由引用、括号和限定访问组成。
     */
    override val isPureReference: Boolean,
    /**
     * 表达式结果在数据流分析中的稳定性分类。
     */
    override val stability: CaDataFlowStability,
    /**
     * 约束数据流快照生命周期的会话 token。
     */
    override val token: CaLifetimeToken,
) : CaDataFlowInfo

/**
 * 计算表达式在当前 use-site session 下的数据流快照。
 */
internal fun CaCfirSession.getDataFlowInfo(expression: CjExpression): CaDataFlowInfo {
    val compileTimeValue = evaluateCompileTimeValue(expression)
    val file = expression.containingCjFile
    val context = ContextCollector.process(resolutionFacade, file.getOrBuildCfirFile(resolutionFacade), expression)
    // 正式位置查询完成 BODY 后再取得节点，不能沿用查询前的 raw/unbuilt 结果。
    val cfir = expression.getOrBuildCfir(resolutionFacade)
    val isPureReference = expression.isPureReferenceExpression()
    return CaCfirDataFlowInfoImpl(
        expressionType = (cfir as? CfirExpression)?.resolvedType?.asCaType(this),
        compileTimeValue = compileTimeValue,
        isPureReference = isPureReference,
        stability =
            computeDataFlowStability(
                cfir = cfir,
                compileTimeValue = compileTimeValue,
                positionStability = context?.expressionStability,
                expressionCompletion = context?.expressionCompletion,
                isPureReference = isPureReference,
            ),
        token = token,
    )
}

/**
 * 发布真实位置能力；缺少 CFG/binding 时保持 UNKNOWN，不从 PSI let/var 语法伪造结果。
 */
private fun CaCfirSession.computeDataFlowStability(
    cfir: org.cangnova.cangjie.cfir.CfirElement?,
    compileTimeValue: CaCompileTimeValue?,
    positionStability: CfirSmartcastStability?,
    expressionCompletion: ExpressionCompletion?,
    isPureReference: Boolean,
): CaDataFlowStability {
    if (cfir == null) return CaDataFlowStability.UNKNOWN
    when (positionStability) {
        CfirSmartcastStability.STABLE_VALUE -> {
            return CaDataFlowStability.STABLE_VALUE
        }

        CfirSmartcastStability.UNSTABLE_VALUE -> {
            val target = ((cfir as? CfirResolvable)?.calleeReference as? CfirResolvedNamedReference)?.resolvedSymbol?.cfir
            return when (target) {
                is CfirVariable -> if (target.isVar) CaDataFlowStability.MUTABLE_VALUE else CaDataFlowStability.UNKNOWN
                is CfirProperty -> CaDataFlowStability.COMPUTED_VALUE
                else -> CaDataFlowStability.UNKNOWN
            }
        }

        null -> {
            Unit
        }
    }
    if (compileTimeValue != null) return CaDataFlowStability.STABLE_VALUE
    return if (!isPureReference && expressionCompletion != null) CaDataFlowStability.COMPUTED_VALUE else CaDataFlowStability.UNKNOWN
}

/**
 * 判断表达式是否只表达引用链而不引入调用、字面量或计算。
 */
private fun CjExpression.isPureReferenceExpression(): Boolean =
    when (this) {
        // CallExpression 也实现 ReferenceExpression；调用具有独立求值，须先排除。
        is CjCallExpression -> {
            false
        }

        is CjReferenceExpression -> {
            true
        }

        is CjParenthesizedExpression -> {
            expression?.isPureReferenceExpression() == true
        }

        is CjDotQualifiedExpression -> {
            receiverExpression.isPureReferenceExpression() &&
                selectorExpression?.isPureReferenceExpression() == true
        }

        else -> {
            false
        }
    }
