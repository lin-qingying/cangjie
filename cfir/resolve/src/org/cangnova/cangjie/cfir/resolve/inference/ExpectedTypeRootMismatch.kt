package org.cangnova.cangjie.cfir.resolve.inference

import org.cangnova.cangjie.cfir.diagnostic.ArgumentTypeMismatch
import org.cangnova.cangjie.cfir.diagnostic.ConeConstraintSystemHasContradiction
import org.cangnova.cangjie.cfir.diagnostic.ConeInapplicableCandidateError
import org.cangnova.cangjie.cfir.semantics.ErrorTypeInArguments
import org.cangnova.cangjie.cfir.diagnostic.InapplicableCandidateByExpectedReturnType
import org.cangnova.cangjie.cfir.diagnostic.InferenceConstraintError
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CfirErrorReferenceWithCandidate
import org.cangnova.cangjie.cfir.resolve.calls.candidate.Candidate
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CfirNamedReferenceWithCandidate
import org.cangnova.cangjie.cfir.resolve.inference.model.ConeExpectedTypeConstraintPosition
import org.cangnova.cangjie.cfir.resolve.transformers.body.resolve.BodyResolveContext
import org.cangnova.cangjie.resolve.calls.inference.model.ConstraintMismatch
import org.cangnova.cangjie.cfir.types.ConeTypeVariableType
import org.cangnova.cangjie.cfir.types.contains
import org.cangnova.cangjie.cfir.types.containsErrorType

/**
 * 判断不可适用候选是否仅由显式目标类型消费点的根约束造成。
 *
 * 调用解析会在 completion 前把不成功候选包装成错误引用。只有候选唯一的失败来源是
 * [InapplicableCandidateByExpectedReturnType]，调用完成才可保留已解析的 callee；随后由
 * 目标类型 owner 将实际类型与目标类型比较并报告 TYPE_MISMATCH。
 */
internal fun CfirNamedReferenceWithCandidate.isExpectedTypeRootMismatchOnly(
    expression: CfirExpression,
    context: BodyResolveContext,
): Boolean {
    // 用户 operator invoke 的解糖失败归原调用 no-match，不取得函数值的根返回恢复权限。
    if (candidate.isUserDefinedOperatorInvoke) return false
    // 显式 return 的结果在 resolve 阶段通过 ResolutionMode.WithExpectedType 携带函数返回
    // 类型，但不会建立 assignment/initializer 专用 root frame。expected-return filter
    // 产生的候选失败仍必须保留为已解析调用，让 CfirReturnTypeMismatchChecker 在统一的
    // return owner 上报告 RETURN_TYPE_MISMATCH；否则 error-call writer 会把该候选降为
    // UNRESOLVED_REFERENCE，丢失真实的返回类型不匹配语义。
    val hasExpectedTypeRoot = context.expectedTypeForRoot(expression) != null
    if (!hasExpectedTypeRoot && !context.isInsideExplicitReturnResult) return false
    if (this is CfirErrorReferenceWithCandidate &&
        diagnostic !is ConeInapplicableCandidateError &&
        diagnostic !is ConeConstraintSystemHasContradiction
    ) return false

    val expectedReturnFilterMismatch = candidate.diagnostics.singleOrNull() === InapplicableCandidateByExpectedReturnType &&
        candidate.errors.isEmpty()
    return (
        expectedReturnFilterMismatch ||
            candidate.hasExplicitTypeArgumentExpectedTypeMismatch() ||
            candidate.hasProperResultExpectedTypeMismatch()
    ) &&
        candidate.argumentMappingOutcome?.hasMappingFailure != true
}

/**
 * receiver 的实例化也可以确定返回类型，不能只把源码类型实参当作确定结果的凭据。
 * 只有已确定结果、全部 CS 错误均属于根目标、且不存在实参失败时，消费点才拥有该不匹配。
 */
private fun Candidate.hasProperResultExpectedTypeMismatch(): Boolean {
    if (errors.isEmpty() ||
        errors.any { it !is ConstraintMismatch || it.position.from !is ConeExpectedTypeConstraintPosition }
    ) {
        return false
    }
    if (!diagnostics.all {
            it === InapplicableCandidateByExpectedReturnType || it is InferenceConstraintError
        }
    ) {
        return false
    }
    // FULL writer 消费 frozen 存储；不能为了检查结果资格重新进入 mutable CS。
    val resultType = substitutedReturnTypeFromCalculator()
    val registeredVariables = system.asReadOnlyStorage().allTypeVariables.keys
    return !resultType.containsErrorType() &&
        !resultType.contains { it is ConeTypeVariableType && it.typeConstructor in registeredVariables }
}

/**
 * 显式类型实参已经唯一确定调用的名义结果类型；若唯一的矛盾来自根 expected type，
 * 这是赋值/初始化不匹配而非泛型实参推断失败。普通隐式泛型调用仍由推断诊断负责，
 * 因而不能把它们的同类约束冲突归为根类型不匹配。
 */
private fun Candidate.hasExplicitTypeArgumentExpectedTypeMismatch(): Boolean =
    callInfo.hasExplicitTypeArguments &&
        errors.any { error ->
            error is ConstraintMismatch && error.position.from is ConeExpectedTypeConstraintPosition
        } &&
        (
            diagnostics.isEmpty() ||
                diagnostics.any { diagnostic ->
                    diagnostic is ArgumentTypeMismatch || diagnostic == ErrorTypeInArguments
                }
            )
