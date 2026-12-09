package org.cangnova.cangjie.chir.core.expression

/**
 * 按表达式语义域分发的处理器接口。
 */
interface ChirExpressionDomainHandler<T> {
    /**
     * 处理一元表达式。
     */
    fun handleUnary(expression: ChirUnaryExpression): T

    /**
     * 处理二元表达式。
     */
    fun handleBinary(expression: ChirBinaryExpression): T

    /**
     * 处理内存表达式。
     */
    fun handleMemory(expression: ChirMemoryExpression): T

    fun handleGlobalInitialize(expression: ChirGlobalInitializeExpression): T

    fun handleInstanceInitialize(expression: ChirInstanceInitializeExpression): T

    fun handleThisConstructorCall(expression: ChirThisConstructorCallExpression): T

    fun handleSuperConstructorCall(expression: ChirSuperConstructorCallExpression): T

    fun handleObjectAllocate(expression: ChirObjectAllocateExpression): T

    fun handleObjectConstruct(expression: ChirObjectConstructExpression): T

    /**
     * 处理调用表达式。
     */
    fun handleCall(expression: ChirCallExpression): T

    /**
     * 处理按结果类型布局的聚合表达式。
     */
    fun handleTuple(expression: ChirTupleExpression): T

    /**
     * 处理值字段投影。
     */
    fun handleField(expression: ChirFieldExpression): T

    /**
     * 处理将字面量物化为局部值的常量表达式。
     */
    fun handleConstant(expression: ChirConstantExpression): T

    /**
     * 处理其他表达式。
     */
    fun handleOthers(expression: ChirOtherExpression): T
}

/**
 * CHIR 表达式分发器。
 */
object ChirExpressionDispatcher {
    /**
     * 按 [expression] 具体类型调用 [handler] 中对应处理方法。
     */
    fun <T> dispatch(
        expression: ChirExpression,
        handler: ChirExpressionDomainHandler<T>,
    ): T {
        return when (expression) {
            is ChirUnaryExpression -> handler.handleUnary(expression)
            is ChirBinaryExpression -> handler.handleBinary(expression)
            is ChirMemoryExpression -> handler.handleMemory(expression)
            is ChirGlobalInitializeExpression -> handler.handleGlobalInitialize(expression)
            is ChirInstanceInitializeExpression -> handler.handleInstanceInitialize(expression)
            is ChirThisConstructorCallExpression -> handler.handleThisConstructorCall(expression)
            is ChirSuperConstructorCallExpression -> handler.handleSuperConstructorCall(expression)
            is ChirObjectAllocateExpression -> handler.handleObjectAllocate(expression)
            is ChirObjectConstructExpression -> handler.handleObjectConstruct(expression)
            is ChirCallExpression -> handler.handleCall(expression)
            is ChirTupleExpression -> handler.handleTuple(expression)
            is ChirFieldExpression -> handler.handleField(expression)
            is ChirConstantExpression -> handler.handleConstant(expression)
            is ChirOtherExpression -> handler.handleOthers(expression)
            else -> error("unsupported expression type: ${expression::class.qualifiedName}")
        }
    }
}
