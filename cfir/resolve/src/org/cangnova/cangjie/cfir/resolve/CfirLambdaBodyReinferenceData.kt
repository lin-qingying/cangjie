package org.cangnova.cangjie.cfir.resolve

import org.cangnova.cangjie.cfir.expressions.CfirAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.resolve.body.CfirImplicitBodyResolveComputationSessionSnapshot
import org.cangnova.cangjie.cfir.resolve.body.ImplicitBodyResolveComputationSession
import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor
import org.cangnova.cangjie.cfir.resolve.substitution.asCone
import org.cangnova.cangjie.cfir.resovle.calls.ConeTypeVariableForLambdaReturnType
import org.cangnova.cangjie.cfir.toCfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.ConeFunctionType
import org.cangnova.cangjie.cfir.types.ConeStubType
import org.cangnova.cangjie.cfir.types.ConeTypeVariableType
import org.cangnova.cangjie.cfir.types.IdealTypeResolver
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.contains

/**
 * 无上下文 lambda 在定义点重查 body 所需的树快照。
 *
 * 对应官方 ResetLambdaForReinfer：先从当前约束解构造签名，再恢复 body 并用该签名重查。
 * 此对象仅存活于 synthetic accept 的完成过程，不发布到变量，也不接收后续调用的实参。
 */
internal class CfirLambdaBodyReinferenceData(
    val lambdaExpression: CfirAnonymousFunctionExpression,
    private val preBodyResolveSnapshot: CfirResolutionSnapshot,
    private val implicitBodyResolveComputationSession: ImplicitBodyResolveComputationSession?,
    private val preImplicitBodyResolveSnapshot: CfirImplicitBodyResolveComputationSessionSnapshot?,
    private val preRetainedSnapshot: org.cangnova.cangjie.cfir.resolve.inference.CfirImplicitTypeReplaySnapshot?,
    /** 原 postponed atom 持有的返回变量；重综合保持其来源身份，不采用首轮的 body 错误结果。 */
    private val returnTypeVariable: ConeTypeVariableForLambdaReturnType?,
) {
    init {
        check((implicitBodyResolveComputationSession == null) == (preImplicitBodyResolveSnapshot == null))
        returnTypeVariable?.let { check(it.argument === lambdaExpression.anonymousFunction) }
    }

    /** 在恢复树之前计算签名，确保参数 placeholder 仍可由当前 substitutor 替换。 */
    fun applyCompletionResult(
        substitutor: ConeSubstitutor,
        restoreBodyResolveState: Boolean = false,
        cacheOwner: ImplicitBodyResolveComputationSession?,
        actualSystem: org.cangnova.cangjie.resolve.calls.inference.model.ConstraintSystemImpl,
    ): Boolean {
        check(cacheOwner === implicitBodyResolveComputationSession) { "Lambda reinference changed cache owner" }
        val lambda = lambdaExpression.anonymousFunction
        val previousType = lambda.typeRef.coneTypeOrNull as? ConeFunctionType ?: return false
        val parameterTypes = lambda.valueParameters.map { parameter ->
            parameter.returnTypeRef.coneTypeOrNull?.substituteForDeclaration(substitutor) ?: return false
        }
        if (restoreBodyResolveState) {
            // SolveLamExprParamTys 只在全部输入有完整解后恢复正文；失败时保留首遍的树与完成产品。
            if (parameterTypes.any { type ->
                    type.contains { it is ConeTypeVariableType || it is ConeStubType || it is ConeErrorType }
                }
            ) {
                return false
            }
            preBodyResolveSnapshot.restoreWithImplicitBodyCache(preImplicitBodyResolveSnapshot, cacheOwner)
            preRetainedSnapshot?.restoreForReinference(actualSystem)
        }
        lambda.valueParameters.zip(parameterTypes).forEach { (parameter, type) ->
            parameter.replaceReturnTypeRef(type.toCfirResolvedTypeRef(parameter.returnTypeRef.source, parameter.returnTypeRef))
        }
        // 对位 ResetLambdaForReinfer：综合路径只采用已解出的参数，返回槽继续使用原 atom 的变量。
        // 首轮 body 的结果（包括成员歧义的 InvalidTy）不能变成第二轮的输入返回契约。
        if (restoreBodyResolveState && returnTypeVariable != null) {
            val inputReturnType = actualSystem.buildCurrentSubstitutor().asCone().substituteOrSelf(returnTypeVariable.defaultType)
            lambda.replaceReturnTypeRef(
                inputReturnType.toCfirResolvedTypeRef(lambda.returnTypeRef.source, lambda.returnTypeRef),
            )
        }

        val returnType =
            if (restoreBodyResolveState) {
                lambda.returnTypeRef.coneTypeOrNull ?: return false
            } else {
                lambda.returnTypeRef.coneTypeOrNull?.substituteForDeclaration(substitutor) ?: return false
            }
        val functionType = ConeFunctionType(
            parameterTypes = parameterTypes,
            returnType = returnType,
            isCFunc = previousType.isCFunc,
            isClosureType = previousType.isClosureType,
            hasVariableLenArg = previousType.hasVariableLenArg,
            attributes = previousType.attributes,
        )
        lambda.replaceReturnTypeRef(returnType.toCfirResolvedTypeRef(lambda.returnTypeRef.source, lambda.returnTypeRef))
        // 期待字段属于真实调用位置；快照已保留它们，当前自推断输出不能覆盖输入契约。
        lambda.replaceTypeRef(functionType.toCfirResolvedTypeRef(lambda.typeRef.source, lambda.typeRef))
        lambdaExpression.replaceConeTypeOrNull(functionType)
        return true
    }

    private fun ConeCangJieType.substituteForDeclaration(substitutor: ConeSubstitutor): ConeCangJieType =
        IdealTypeResolver.resolveIfIdeal(substitutor.substituteOrSelf(this))
}
