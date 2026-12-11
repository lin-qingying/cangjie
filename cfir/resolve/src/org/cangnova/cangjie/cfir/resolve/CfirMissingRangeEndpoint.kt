package org.cangnova.cangjie.cfir.resolve

import org.cangnova.cangjie.cfir.expressions.CfirErrorExpression
import org.cangnova.cangjie.cfir.expressions.CfirExpression

/** Raw range builders use error expressions as placeholders for syntactically omitted endpoints. */
internal object CfirMissingRangeEndpoint {
    private const val MISSING_START_REASON = "Missing range start"
    private const val MISSING_END_REASON = "Missing range end"

    fun isStart(expression: CfirExpression): Boolean = (expression as? CfirErrorExpression)?.diagnostic?.reason == MISSING_START_REASON

    fun isEnd(expression: CfirExpression): Boolean = (expression as? CfirErrorExpression)?.diagnostic?.reason == MISSING_END_REASON
}
