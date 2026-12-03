package org.cangnova.cangjie.cfir.resolve.source

import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.expressions.CfirSpawnExpression
import org.cangnova.cangjie.cfir.source.CfirSourceExpressionPayload
import org.cangnova.cangjie.cfir.source.CfirSourceSpan

/** 固定 SpawnExpr.cpp：task 只移入 Future initializer 一次，SOURCE Spawn 只保留 future 和 scheduler。 */
internal class CfirSourceSpawnCanonicalizer(
    private val context: CfirSourceGraphProducer.Context,
) {
    fun produce(
        spawn: CfirSpawnExpression,
        owner: CfirDeclaration,
    ): CfirSourceExpressionPayload.Spawn {
        val task = context.spawnTaskFunction(spawn)
        val taskIdentity =
            context.generated(
                owner,
                context.typeOf(task.typeRef),
                CfirSourceExpressionPayload.Lambda(context.functionBody(task), supportMock = false),
                CfirSourceSpan.capture(spawn.body.source),
            )
        val futureType = context.typeOf(spawn)
        val future = context.freshVariable("futureObj", futureType, false, owner, spawn.body)
        val initializer =
            context.generated(
                owner,
                futureType,
                context.constructorCall(
                    futureType,
                    listOf(taskIdentity),
                    owner,
                    actualArgumentTypes = listOf(context.typeOf(task.typeRef)),
                ),
                CfirSourceSpan.capture(spawn.body.source),
            )
        context.builder.initializer(future, initializer)
        val scheduler =
            spawn.threadContextArgument?.let {
                context.memberCall(context.expression(it, owner), context.typeOf(it), "getSchedulerHandle", emptyList(), owner)
            }
        return CfirSourceExpressionPayload.Spawn(scheduler, future)
    }
}
