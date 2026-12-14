package org.cangnova.cangjie.cfir.resolve.calls

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.SessionHolder
import org.cangnova.cangjie.cfir.resolve.BodyResolveComponents
import org.cangnova.cangjie.cfir.resolve.inference.InferenceComponents
import org.cangnova.cangjie.cfir.resolve.inference.inferenceComponents
import org.cangnova.cangjie.cfir.resolve.transformers.ReturnTypeCalculator
import org.cangnova.cangjie.cfir.resolve.transformers.body.resolve.BodyResolveContext
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.types.ConeInferenceContext
import org.cangnova.cangjie.cfir.types.typeContext

/** 候选阶段在一次解析中的执行边界。 */
internal enum class CandidateProcessingMode {
    /** 执行调用种类声明的完整候选阶段序列。 */
    FULL,

    /** 只执行到参数形态映射，用于在实参值解析前识别确定的绑定错误。 */
    ARGUMENT_SHAPE,
}

/** 单次调用解析使用的上下文对象。 */
class ResolutionContext(
    /** 当前 CFIR session。 */
    override val session: CfirSession,
    /** body resolve 共享组件。 */
    val bodyResolveComponents: BodyResolveComponents,
    /** 当前 body resolve 语句/声明上下文。 */
    val bodyResolveContext: BodyResolveContext,
) : SessionHolder {
    /** 探测资格属于当前调用节点；嵌套源码调用始终执行完整候选阶段。 */
    internal fun candidateProcessingModeFor(callSite: CfirElement): CandidateProcessingMode =
        if (bodyResolveContext.argumentShapeProbeCall === callSite) {
            CandidateProcessingMode.ARGUMENT_SHAPE
        } else {
            CandidateProcessingMode.FULL
        }

    /** 当前 session 的类型系统上下文。 */
    val typeContext: ConeInferenceContext
        get() = session.typeContext

    /** 当前 session 的类型推断组件集合。 */
    val inferenceComponents: InferenceComponents
        get() = session.inferenceComponents

    /** 当前 body resolve 使用的返回类型计算器。 */
    val returnTypeCalculator: ReturnTypeCalculator
        get() = bodyResolveComponents.returnTypeCalculator

    /** 临时安装形态探测的调用身份，不向保存的声明或 lambda 上下文传播资格。 */
    internal inline fun <T> withArgumentShapeProbe(
        callSite: CfirElement,
        action: () -> T,
    ): T {
        val previousCall = bodyResolveContext.argumentShapeProbeCall
        bodyResolveContext.argumentShapeProbeCall = callSite
        return try {
            action()
        } finally {
            bodyResolveContext.argumentShapeProbeCall = previousCall
        }
    }
}
