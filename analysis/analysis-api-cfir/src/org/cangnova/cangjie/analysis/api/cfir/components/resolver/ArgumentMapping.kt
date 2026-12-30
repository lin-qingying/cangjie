package org.cangnova.cangjie.analysis.api.cfir.components.resolver

import com.intellij.openapi.project.Project
import org.cangnova.cangjie.analysis.api.cfir.restoreCurrentCompiledPsi
import org.cangnova.cangjie.cfir.expressions.CfirArrayLiteral
import org.cangnova.cangjie.cfir.expressions.CfirBlock
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirInoutArgumentExpression
import org.cangnova.cangjie.cfir.expressions.CfirNamedArgumentExpression
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.psi.CjExpression
import org.cangnova.cangjie.psi.psiUtil.topParenthesizedParentOrMe
import org.cangnova.cangjie.source.CjFakeSourceElementKind
import org.cangnova.cangjie.source.CjRealSourceElementKind

/**
 * 对位 Kotlin argumentMapping 的统一实参来源投影。参数关联来自完成器，
 * 这里只把完成表达式的真实来源恢复到原编辑 PSI；合成变参数组保持一对多映射。
 */
internal fun <P> mapArgumentExpressionToParameter(
    argument: CfirExpression,
    parameter: P,
    mapping: MutableMap<CjExpression, P>,
    project: Project,
) {
    when (argument) {
        is CfirArrayLiteral -> {
            if (argument.source?.kind == CjFakeSourceElementKind.VarargArgument) {
                for (element in argument.elements) {
                    val expression = element.findSourceCjExpressionForCallArgument(project) ?: return
                    mapping[expression] = parameter
                }
            } else {
                argument.findSourceCjExpressionForCallArgument(project)?.let { mapping[it] = parameter }
            }
        }

        else -> {
            argument.findSourceCjExpressionForCallArgument(project)?.let { mapping[it] = parameter }
        }
    }
}

/** 普通实参要求真实源；脱糖 block 的整体表达式锚点保留，不越过 Option 等执行边界。 */
private fun CfirExpression.findSourceCjExpressionForCallArgument(project: Project): CjExpression? {
    when (this) {
        is CfirNamedArgumentExpression -> return expression.findSourceCjExpressionForCallArgument(project)
        is CfirInoutArgumentExpression -> return expression.findSourceCjExpressionForCallArgument(project)
        else -> Unit
    }
    val expression =
        when {
            this is CfirBlock -> psi as? CjExpression
            source?.kind == CjRealSourceElementKind -> psi as? CjExpression
            else -> null
        }
    return (expression?.restoreCurrentCompiledPsi(project) as? CjExpression)?.topParenthesizedParentOrMe()
}
