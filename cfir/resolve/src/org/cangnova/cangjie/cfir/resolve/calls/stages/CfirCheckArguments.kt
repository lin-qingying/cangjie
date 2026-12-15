/*
 * Copyright 2026 LinQingYing. and contributors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * The use of this source code is governed by the Apache License 2.0,
 * which allows users to freely use, modify, and distribute the code,
 * provided they adhere to the terms of the license.
 *
 * The software is provided "as-is", and the authors are not responsible for
 * any damages or issues arising from its use.
 *
 */

package org.cangnova.cangjie.cfir.resolve.calls.stages

import org.cangnova.cangjie.cfir.types.asCone

import org.cangnova.cangjie.cfir.declarations.CfirValueParameter
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.interopInfo
import org.cangnova.cangjie.cfir.diagnostic.InapplicableCandidate
import org.cangnova.cangjie.cfir.diagnostic.ArgumentTypeMismatch
import org.cangnova.cangjie.cfir.diagnostic.NonGenericFunctionWithTypeArguments
import org.cangnova.cangjie.cfir.expressions.CfirAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.CfirArrayLiteral
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.resolve.calls.ConeResolutionAtom
import org.cangnova.cangjie.cfir.resolve.calls.ResolutionContext
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CallInfo
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CallKind
import org.cangnova.cangjie.cfir.resolve.calls.candidate.Candidate
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CheckerSink
import org.cangnova.cangjie.cfir.resolve.calls.candidate.yieldDiagnostic
import org.cangnova.cangjie.cfir.resolve.calls.getExpectedType
import org.cangnova.cangjie.cfir.resolve.calls.contextualArrayLiteralTypeOrNull
import org.cangnova.cangjie.cfir.resolve.calls.inoutExpectedTypeOrNull
import org.cangnova.cangjie.cfir.resolve.calls.inoutArgumentTargetOrNull
import org.cangnova.cangjie.cfir.resolve.calls.prepareArgumentType
import org.cangnova.cangjie.cfir.resolve.calls.substituteExplicitTypeArgumentConstraints
import org.cangnova.cangjie.cfir.resolve.transformers.ensureResolvedTypeDeclaration
import org.cangnova.cangjie.cfir.semantics.isSuccess
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.CfirCTypeSemantics
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.resolve.substitution.asCone
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.contains
import org.cangnova.cangjie.resolve.calls.inference.isSubtypeConstraintCompatible
import org.cangnova.cangjie.type.model.safeSubstitute

/**
 * 候选解析阶段中的实参适用性检查。
 *
 * 该阶段根据候选的参数映射为每个实参计算期望类型，并把实参表达式交给
 * [ArgumentCheckingProcessor] 推进子表达式解析和约束写入。
 */
object CfirCheckArguments : ResolutionStage() {
    /**
     * 检查候选的所有普通实参。
     */
    context(sink: CheckerSink, context: ResolutionContext)
    override suspend fun check(candidate: Candidate) {
        if (!candidate.argumentMappingInitialized) return
        // 参数映射失败已经终结当前候选的实参语义。fullyProcessCandidate 会为了
        // 错误引用写回继续运行剩余 stage，因此这里必须消费结构化 outcome，不能
        // 再让 partial mapping 或未映射实参进入类型检查和约束系统。
        if (candidate.argumentMappingOutcome?.hasMappingFailure == true) return
        // 实例化已失败；错误候选的完整重放也不能继续产生实参类型不匹配。
        if (NonGenericFunctionWithTypeArguments in candidate.diagnostics) return

        val function = candidate.symbol.takeIf { it.isBound }?.cfir as? CfirFunction
        if (!candidate.isCallableValueCall && function?.interopInfo?.resolvedAbi?.isCFunction == true) {
            candidate.requireCompletedCFunctionArgumentCheck()
        }

        val contextArgumentsOfInvoke = candidate.expectedContextParameterCountForInvoke ?: 0
        val argumentMapping = candidate.argumentMapping

        for ((index, argument) in candidate.arguments.withIndex()) {
            if (index < contextArgumentsOfInvoke) continue

            val expression = argument.expression
//            if (expression.isInaccessibleAndInapplicable()) {
//                sink.reportDiagnostic(expression.toInaccessibleReceiverDiagnostic())
//            }

            val parameter = argumentMapping[argument]
            candidate.resolveArgument(
                candidate.callInfo,
                argument,
                parameter,
                // 对齐 Kotlin CheckArguments：普通实参不能按 receiver 适用性降级。
                // 当前仓颉函数类型没有 Kotlin extension-function-type receiver 语义。
                isReceiver = false,
            )
        }

        when {
            candidate.system.hasContradiction && candidate.callInfo.arguments.isNotEmpty() -> {
                sink.yieldDiagnostic(InapplicableCandidate)
            }
        }
    }

    /**
     * 解析单个实参表达式并写入候选约束系统。
     */
    context(sink: CheckerSink, context: ResolutionContext)
    private fun Candidate.resolveArgument(
        callInfo: CallInfo,
        atom: ConeResolutionAtom,
        parameter: CfirValueParameter?,
        isReceiver: Boolean,
    ) {
        // Lambdas and callable references can be unresolved at this point
        val argument = atom.expression
        argument.coneTypeOrNull.ensureResolvedTypeDeclaration(context.session)
        val expectedType =
            prepareExpectedType(context.session, callInfo, atom, argument, parameter)
        if (
            callInfo.callKind == CallKind.DelegatingConstructorCall &&
            expectedType?.contains { type -> type is ConeErrorType } == true
        ) {
            /*
             * 普通调用必须保留错误签名候选并继续进入 ArgumentCheckingProcessor：
             * ConeErrorType 与任意类型兼容，用于阻止声明错误继续级联成调用错误。
             * 委托构造调用不同，其目标决定类初始化链；含错误形参类型的父构造器
             * 不能成为有效委托目标，因此仅在该调用种类上淘汰候选。
             */
            sink.reportDiagnostic(InapplicableCandidate)
            return
        }
        ArgumentCheckingProcessor.resolveArgumentExpression(
            system.getBuilder(),
            this,
            atom,
            expectedType,
            sink,
            context,
            isReceiver,
            false,
            isInoutArgument = argument.inoutArgumentTargetOrNull() != null,
            isCVariadicExtra = isCVariadicExtra(atom),
        )
    }
}

/**
 * 为隐式整数转换预留的期望类型调整扩展点。
 *
 * 仓颉当前实参检查不启用该转换时返回空，调用侧会继续使用基础期望类型。
 */
private fun getExpectedTypeWithImplicitIntegerCoercion(
    session: CfirSession,
    argument: CfirExpression,
    parameter: CfirValueParameter,
    candidateExpectedType: ConeCangJieType
): ConeCangJieType? {
    return null
//    if (!session.languageVersionSettings.supportsFeature(LanguageFeature.ImplicitSignedToUnsignedIntegerConversion)) return null

}

/**
 * 计算候选参数位置上的最终期望类型。
 *
 * 该过程会处理仓颉变长参数、显式类型实参约束和候选 substitutor。
 */
context(context: ResolutionContext)
private fun Candidate.prepareExpectedType(
    session: CfirSession,
    callInfo: CallInfo,
    atom: ConeResolutionAtom,
    argument: CfirExpression,
    parameter: CfirValueParameter?,
): ConeCangJieType? {
    if (isCVariadicExtra(atom)) {
        val declared = substitutor.substituteOrSelf(CfirCTypeSemantics.constraintType(session))
        return substituteExplicitTypeArgumentConstraints(system.buildCurrentSubstitutor().safeSubstitute(system, declared).asCone())
    }
    if (parameter == null) return null
    /*
     * 形参类型引用可能尚未解析——lazy resolve 期间它仍是非解析的 `CfirBasicTypeRefImpl`，
     * 而 `getExpectedType` 消费的是严格视图 `CfirTypeRef.coneType`，读到未解析引用会抛内部
     * 错误而不是给出正常结论。
     *
     * 这里就地判定该位置是否还有期望类型可消费，不推进任何阶段：在调用解析入口强制推进相位
     * 会让惰性解析的分步观测失效（低层 API 按阶段探测解析进度的用例依赖这一点）。
     */
    if (parameter.returnTypeRef.coneTypeOrNull == null) return null
    val declaredExpectedType = argument.getExpectedType(
        session,
        parameter,
        unwrapCangjieVariadicParameter = false,
    )
    val basicExpectedType = argument.inoutExpectedTypeOrNull(declaredExpectedType, session)
        ?: selectVariadicExpectedType(session, atom, argument, parameter)
        ?: declaredExpectedType

    // 仓颉没有 SAM 转换，直接跳过那一步
    val expectedType =
        getExpectedTypeWithImplicitIntegerCoercion(session, argument, parameter, basicExpectedType)
            ?: basicExpectedType

    val substitutedExpectedType = this.substitutor.substituteOrSelf(expectedType)
    val currentExpectedType = system.buildCurrentSubstitutor()
        .safeSubstitute(system, substitutedExpectedType)
        .asCone()
    return substituteExplicitTypeArgumentConstraints(currentExpectedType)
}

/**
 * 根据仓颉变长参数规则选择当前实参的期望类型。
 */
context(context: ResolutionContext)
private fun Candidate.selectVariadicExpectedType(
    session: CfirSession,
    atom: ConeResolutionAtom,
    argument: CfirExpression,
    parameter: CfirValueParameter,
): ConeCangJieType? {
    variadicExpectedTypeForArgument(atom)?.let { return it }
    if (!canUseVariadicArgument(atom)) return null
    val variadicFixedPositionalArity = variadicFixedPositionalArity ?: return null
    val argumentIndex = arguments.indexOf(atom)
    if (argumentIndex < variadicFixedPositionalArity) return null

    // closure 必须先获得函数元素类型才能完成形状解析；它不可能直接构成 Array 实参，
    // 因此这里是普通数组形参检查失败后的结构化变参重试入口。
    if (argument is CfirAnonymousFunctionExpression) return markVariadicArgument(atom)

    val argumentType = argument.coneTypeOrNull ?: return null
    val normalExpectedType = this.substitutor.substituteOrSelf(argument.getExpectedType(session, parameter))
    if (argumentType is ConeErrorType || normalExpectedType is ConeErrorType) return null
    // 数组字面量还可按普通形参的元素类型构造；不能用无上下文的 Array<Int64>
    // 直接否定 Array<I>，否则尚未检查普通调用就错误地选成了变参元素 I。
    val contextualArgumentType = (argument as? CfirArrayLiteral)
        ?.contextualArrayLiteralTypeOrNull(normalExpectedType, session)
    val preparedArgumentType = prepareArgumentType(contextualArgumentType ?: argumentType, session)
    // 普通调用路径必须先按完整参数类型判断是否可用。特别是数组字面量也可能是
    // 变参元素：`f(Array<Array<Int64>>)` 的 `f([1])` 在官方实现中会先尝试普通
    // Array<Array<Int64>> 参数，失败后再把原实参作为合成 ArrayLit 的一个元素。
    // 仅比较两侧“都是 Array”会把 Array<Int64> 错当成 Array<Array<Int64>>，从而
    // 永远不会进入该恢复路径；完整 subtype 检查同时保留 `Array<T>` 的推断变量语义。
    val matchesNormalArrayParameter = system.getBuilder().isSubtypeConstraintCompatible(
        preparedArgumentType,
        normalExpectedType,
    )
    if (matchesNormalArrayParameter) return null

    // 正常类型检查失败的诊断与解糖尝试分别保存。变参候选失败时，官方回放正常调用诊断。
    // 固定前缀已经失败时，不再把最后一个实参激活成变参并覆盖前缀的根错误。
    if (diagnostics.any { !it.isSuccess }) return null
    if (cangjieVariadicRegularCallDiagnostics.isEmpty()) {
        initializeCangjieVariadicRegularCallDiagnostics(
            listOf(ArgumentTypeMismatch(normalExpectedType, preparedArgumentType, argument, false))
        )
    }
    // 官方 cjc 会在普通调用匹配失败后把这部分位置实参收束成 ArrayLit。
    return markVariadicArgument(atom)
}
