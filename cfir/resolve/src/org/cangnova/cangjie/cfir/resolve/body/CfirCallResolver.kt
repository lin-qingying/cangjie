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

package org.cangnova.cangjie.cfir.resolve.body

import org.cangnova.cangjie.cfir.resolve.substitution.asCone

import org.cangnova.cangjie.builtins.StandardNames
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.SessionHolder
import org.cangnova.cangjie.cfir.calls.qualifierScopeOrNull
import org.cangnova.cangjie.cfir.calls.resolvedQualifierClassifier
import org.cangnova.cangjie.cfir.common.moduleData
import org.cangnova.cangjie.cfir.declarations.*
import org.cangnova.cangjie.cfir.declarations.builder.buildProperty
import org.cangnova.cangjie.cfir.declarations.impl.CfirDeclarationStatusImpl
import org.cangnova.cangjie.cfir.declarations.utils.ownTypeParameters
import org.cangnova.cangjie.cfir.diagnostic.*
import org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder
import org.cangnova.cangjie.cfir.diagnostics.ConeSimpleDiagnostic
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticKind
import org.cangnova.cangjie.cfir.expressions.*
import org.cangnova.cangjie.cfir.expressions.builder.buildResolvedQualifier
import org.cangnova.cangjie.cfir.expressions.builder.buildFunctionCallCopy
import org.cangnova.cangjie.cfir.expressions.builder.buildNamedAccessExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildNamedAccessExpressionCopy
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.references.CfirErrorNamedReference
import org.cangnova.cangjie.cfir.references.CfirReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.references.impl.CfirResolvedAppliedCallableReference
import org.cangnova.cangjie.cfir.references.builder.buildErrorNamedReference
import org.cangnova.cangjie.cfir.references.builder.buildNamedReference
import org.cangnova.cangjie.cfir.references.builder.buildResolvedNamedReference
import org.cangnova.cangjie.cfir.references.builder.buildResolvedErrorReference
import org.cangnova.cangjie.cfir.resolve.*
import org.cangnova.cangjie.cfir.resolve.calls.ConeResolvedCallableReferenceAtom
import org.cangnova.cangjie.cfir.resolve.calls.CandidateProcessingMode
import org.cangnova.cangjie.cfir.resolve.calls.ResolutionContext
import org.cangnova.cangjie.cfir.resolve.calls.cangjieVariadicParameterForMapping
import org.cangnova.cangjie.cfir.resolve.calls.hasUncertainExpectedTypeCompatibilityShape
import org.cangnova.cangjie.cfir.resolve.calls.prefilterConstructorVisibilityBeforeCreateCandidate
import org.cangnova.cangjie.cfir.resolve.calls.substituteExplicitTypeArgumentConstraints
import org.cangnova.cangjie.cfir.resolve.calls.CfirMemberAccessFormError
import org.cangnova.cangjie.cfir.resolve.calls.memberAccessFormError
import org.cangnova.cangjie.cfir.resolve.calls.candidate.*
import org.cangnova.cangjie.cfir.resolve.calls.overloads.CfirOverloadByLambdaBodyResolver
import org.cangnova.cangjie.cfir.resolve.calls.overloads.ConeCallConflictResolver
import org.cangnova.cangjie.cfir.resolve.calls.overloads.callConflictResolverFactory
import org.cangnova.cangjie.cfir.resolve.calls.stages.CfirCreateFreshTypeVariableSubstitutorStage
import org.cangnova.cangjie.cfir.resolve.calls.stages.ResolutionStageRunner
import org.cangnova.cangjie.cfir.resolve.calls.stages.fullyProcessCandidate
import org.cangnova.cangjie.cfir.resolve.calls.tower.CfirTowerGroup
import org.cangnova.cangjie.cfir.resolve.inference.CfirPCLAInferenceSession
import org.cangnova.cangjie.cfir.resolve.inference.FreshReceiverMemberAccessShape
import org.cangnova.cangjie.cfir.resolve.providers.findExtendDeclarationSubstitution
import org.cangnova.cangjie.cfir.resolve.findCorrespondingClassLikeSupertype
import org.cangnova.cangjie.cfir.resolve.providers.CfirAccessContext
import org.cangnova.cangjie.cfir.resolve.providers.CfirAccessKind
import org.cangnova.cangjie.cfir.resolve.providers.CfirAccessibilityResult
import org.cangnova.cangjie.cfir.resolve.providers.getContainingClass
import org.cangnova.cangjie.cfir.resolve.providers.getContainingExtend
import org.cangnova.cangjie.cfir.resolve.providers.getContainingFile
import org.cangnova.cangjie.cfir.resolve.withExpectedType
import org.cangnova.cangjie.cfir.resolve.constants.CfirIntConstantEvalUtils
import org.cangnova.cangjie.cfir.resolve.inference.inferenceComponents
import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor
import org.cangnova.cangjie.cfir.resovle.calls.ConeTypeParameterBasedTypeVariable
import org.cangnova.cangjie.cfir.scopes.CfirScope
import org.cangnova.cangjie.cfir.scopes.impl.CfirCjmpActualizingScope
import org.cangnova.cangjie.cfir.scopes.impl.CfirClassMemberScopeKind
import org.cangnova.cangjie.cfir.scopes.impl.CfirClassSubstitutionScope
import org.cangnova.cangjie.cfir.semantics.AbstractCallCandidate
import org.cangnova.cangjie.cfir.semantics.AbstractCandidate
import org.cangnova.cangjie.cfir.semantics.ErrorTypeInArguments
import org.cangnova.cangjie.cfir.semantics.InvalidCallableReturnTypeInOverloadSet
import org.cangnova.cangjie.cfir.semantics.ResolutionDiagnostic
import org.cangnova.cangjie.cfir.semantics.isSuccess
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.cangjieScopeProvider
import org.cangnova.cangjie.cfir.session.languageVersionSettings
import org.cangnova.cangjie.cfir.session.builtinTypes
import org.cangnova.cangjie.cfir.session.accessibilityChecker
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.symbols.*
import org.cangnova.cangjie.cfir.types.*
import org.cangnova.cangjie.cfir.types.builder.buildResolvedTypeRef
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.name.OperatorNameConventions
import org.cangnova.cangjie.resolve.calls.inference.buildCurrentSubstitutor
import org.cangnova.cangjie.resolve.calls.inference.buildAbstractResultingSubstitutor
import org.cangnova.cangjie.resolve.calls.inference.components.ConstraintSystemCompletionMode
import org.cangnova.cangjie.resolve.calls.inference.model.ConstraintKind
import org.cangnova.cangjie.resolve.calls.inference.model.ConstraintStorage
import org.cangnova.cangjie.resolve.calls.inference.model.ReceiverConstraintPosition
import org.cangnova.cangjie.resolve.calls.tower.ApplicabilityDetail
import org.cangnova.cangjie.resolve.calls.tower.CandidateApplicability
import org.cangnova.cangjie.resolve.calls.tower.isSuccess
import org.cangnova.cangjie.source.CjFakeSourceElementKind
import org.cangnova.cangjie.source.fakeElement
import org.cangnova.cangjie.source.psi
import org.cangnova.cangjie.type.AbstractTypeChecker
import org.cangnova.cangjie.type.model.TypeConstructorMarker
import org.cangnova.cangjie.type.model.safeSubstitute
import org.cangnova.cangjie.utils.runIf
import java.util.IdentityHashMap

/**
 * callable reference 实参解析结果。
 *
 * `POSTPONED` 表示首轮重载歧义仍可能在外层约束完成后收敛，调用方不能把外层候选判为失败。
 */
internal enum class CallableReferenceResolutionResult {
    RESOLVED,
    POSTPONED,
    /** 候选能形成有效函数类型，但该类型与上下文目标类型不兼容。 */
    TYPE_MISMATCH,
    FAILURE,
}

/** 实参值解析前已经确定的失败；两种失败均保留实参中的独立类型引用检查。 */
internal sealed interface CallArgumentPrecheckFailure {
    val resolvedCall: CfirFunctionCall
    val arguments: List<CfirExpression>

    /** 命名实参映射失败，继续使用既有映射结果完成错误调用。 */
    data class NamedArguments(
        override val resolvedCall: CfirFunctionCall,
        val failures: List<NeedNamedArgument>,
    ) : CallArgumentPrecheckFailure {
        override val arguments: List<CfirExpression> get() = failures.map { it.argument }
    }

    /** callee 值的声明类型已经无效，实参值不存在可检查的调用上下文。 */
    data class ErroneousCallee(
        override val resolvedCall: CfirFunctionCall,
        val errorType: ConeErrorType,
    ) : CallArgumentPrecheckFailure {
        override val arguments: List<CfirExpression> get() = resolvedCall.argumentList.arguments
    }
}

/** 命名值访问在当前解析步骤中的结构用途。 */
enum class NamedValueAccessPurpose {
    /** 普通源码值访问，解析结果会直接进入最终 CFIR。 */
    Regular,

    /** 隐式 `invoke` 改写中只用于构造临时 receiver 的值访问。 */
    ImplicitInvokeReceiver,
}

/**
 * CFIR body resolve 阶段的统一调用解析入口。
 *
 * 该 resolver 负责把函数调用、命名值访问、构造调用、内建 Array/VArray/Pointer/CString
 * 构造形式和 callable reference 候选都规整到同一套 tower resolve、candidate stage、
 * overload reduction 和错误引用构造流程中。
 */
class CfirCallResolver(
    /** Body resolve 阶段共享组件，提供 session、scope、候选阶段运行器和上下文状态。 */
    private val components: CfirAbstractBodyResolveTransformer.BodyResolveTransformerComponents,
    /** 负责按 tower scope 收集候选的底层解析器，默认使用当前组件创建。 */
    private val towerResolver: CfirTowerResolver =
        CfirTowerResolver(components, components.resolutionStageRunner),
) : SessionHolder {
    /**
     * 函数调用节点到其不可变 tower discovery 的映射。
     *
     * completion 会把携带 Candidate 的引用改写成 applied reference，因此 discovery 不能只挂在
     * 可变 Candidate 上；调用节点对象在同一 body resolve 生命周期内保持稳定，适合作为 identity key。
     */
    private val expectedTypeRefinementDiscoveries =
        IdentityHashMap<CfirFunctionCall, List<CfirCallableCandidateDiscovery>>()

    /**
     * 清理当前 body-resolve 事务中暂存的 expected-return discovery。
     *
     * discovery 只服务于同一调用树内的 expected type 二次规约；它不是 session
     * 级缓存。显式在事务边界清理，避免候选描述中的 scope、symbol 和表达式图把
     * 已完成解析的文件长期保留。
     */
    fun clearExpectedTypeRefinementDiscoveries() {
        expectedTypeRefinementDiscoveries.clear()
    }

    /** 当前解析 session。 */
    override val session: CfirSession get() = components.session

    /** 表达式 transformer 由外部在构造后注入，用于递归解析 receiver、实参和局部表达式。 */
    private lateinit var transformer: CfirExpressionsResolveTransformer

    /** 内建 classifier/call 语义的统一解析器。 */
    private lateinit var builtinCallResolver: CfirBuiltInCallResolver

    /** 初始化与当前调用解析器互相递归依赖的表达式 transformer。 */
    fun initTransformer(transformer: CfirExpressionsResolveTransformer) {
        this.transformer = transformer
        this.builtinCallResolver = CfirBuiltInCallResolver(
            components = components,
            transformer = transformer,
            conflictResolver = conflictResolver,
        )
    }

    /** 负责候选冲突规约和最具体候选选择的语义组件。 */
    val conflictResolver: ConeCallConflictResolver =
        session.callConflictResolverFactory.create(session.inferenceComponents, components)

    /** 仅在需要根据 lambda body 进一步规约重载时延迟创建。 */
    private val overloadByLambdaBodyResolver: CfirOverloadByLambdaBodyResolver by lazy(LazyThreadSafetyMode.NONE) {
        CfirOverloadByLambdaBodyResolver(components, conflictResolver)
    }

    /** 将 [ResolutionResult] 的适用性规约为候选收集是否成功。 */
    @ApplicabilityDetail
    private val ResolutionResult.isSuccess: Boolean
        get() = applicability.isSuccess

    /**
     * 解析函数调用并把最终候选或错误诊断写回 callee reference。
     *
     * 该入口覆盖普通函数、enum constructor、class constructor、
     * 内建 Array/VArray/Pointer/CString 构造以及 collection literal 外层候选语境。
     */
    fun resolveCallAndSelectCandidate(
        functionCall: CfirFunctionCall,
        resolutionMode: ResolutionMode,
        collectionLiteralContext: CollectionLiteralOuterCandidateContext? = null,
    ): CfirFunctionCall {
        val callee = functionCall.calleeReference as? CfirNamedReference ?: return functionCall
        val collected = collectFunctionCallCandidates(functionCall, callee, resolutionMode, collectionLiteralContext)
        return writeFunctionCallResolution(functionCall, callee, collected)
    }

    /**
     * 在实参值解析前识别确定的 callee 值错误或命名实参错误。
     *
     * 形态探测仅收集候选及参数映射，不构造最终引用，也不消费 fresh 类型变量。
     * 确认所有最佳候选均因命名形态失败后，才推进错误候选的其余阶段并写回引用；
     * 参数检查阶段依据 mapping outcome 跳过实参值，保持官方 CheckArgsWithParamName 的边界。
     */
    internal fun resolveCallArgumentPrecheckFailure(
        functionCall: CfirFunctionCall,
        resolutionMode: ResolutionMode,
    ): CallArgumentPrecheckFailure? {
        if (functionCall.origin == CfirFunctionCallOrigin.Operator) return null
        val originalCallee = functionCall.calleeReference as? CfirNamedReference ?: return null
        if (!mightHaveCallArgumentPrecheckFailure(functionCall, originalCallee)) return null
        val probe = buildFunctionCallCopy(functionCall) {}
        transformer.context.implicitTypeComputationScope?.registerDerivedElement(functionCall, probe)
        val callee = probe.calleeReference as? CfirNamedReference ?: return null
        val collected =
            transformer.resolutionContext.withArgumentShapeProbe(probe) {
                collectFunctionCallCandidates(probe, callee, resolutionMode, collectionLiteralContext = null)
            }
        val valueCandidate = if (collected.expectedCallKind == CallKind.NamedValueAccess) {
            collected.expectedCandidates?.singleOrNull()
        } else {
            collected.result.candidates.singleOrNull()?.callInfo?.candidateForCommonInvokeReceiver
        }
        val valueType = (valueCandidate?.symbol?.takeIf { it.isBound }?.cfir
            ?.takeIf { it is CfirVariable || it is CfirProperty } as? CfirCallableDeclaration)
            ?.returnTypeRef
            ?.coneTypeOrNull
        if (valueCandidate?.isSuccessful == true && valueType is ConeErrorType) {
            // 官方 ChkCallBaseExpr 先判定 callee 有效性；既有声明错误不能等实参分析后
            // 再由隐式 invoke 恢复路径发现。保留符号，供 IDE 错误引用导航使用。
            val diagnostic = ConeUnreportedDuplicateDiagnostic(valueType.diagnostic)
            val errorType = ConeErrorType(diagnostic)
            probe.replaceCalleeReference(buildResolvedErrorReference {
                source = callee.source
                name = callee.name
                resolvedSymbol = valueCandidate.symbol
                this.diagnostic = diagnostic
            })
            probe.replaceConeTypeOrNull(errorType)
            return CallArgumentPrecheckFailure.ErroneousCallee(probe, errorType)
        }
        val candidates = collected.result.candidates
        if (candidates.isEmpty()) return null
        val failures = mutableListOf<NeedNamedArgument>()
        for (candidate in candidates) {
            if (candidate.diagnostics.isEmpty() || candidate.errors.isNotEmpty()) return null
            for (diagnostic in candidate.diagnostics) {
                failures += diagnostic as? NeedNamedArgument ?: return null
            }
        }

        for (candidate in candidates) {
            components.resolutionStageRunner.fullyProcessCandidate(candidate, transformer.resolutionContext)
        }
        return CallArgumentPrecheckFailure.NamedArguments(writeFunctionCallResolution(probe, callee, collected), failures)
    }

    /**
     * 廉价预筛：只有存在错误变量/属性 callee，或在含位置实参时存在具名形参/分类器/可调用值候选，
     * 才需要复制调用节点并执行 ARGUMENT_SHAPE 探测；普通函数与方法调用直接跳过首次候选收集。
     */
    private fun mightHaveCallArgumentPrecheckFailure(
        functionCall: CfirFunctionCall,
        callee: CfirNamedReference,
    ): Boolean {
        val hasPositionalArguments = functionCall.argumentList.arguments.any { it !is CfirNamedArgumentExpression }
        val name = callee.name
        val explicitReceiver = functionCall.explicitReceiver
        if (explicitReceiver == null) {
            if (hasPositionalArguments && (
                    name == org.cangnova.cangjie.builtins.StandardNames.CPOINTER ||
                        name == org.cangnova.cangjie.builtins.StandardNames.CSTRING ||
                        name == org.cangnova.cangjie.builtins.StandardNames.ARRAY ||
                        name == org.cangnova.cangjie.builtins.StandardNames.VARRAY ||
                        name == org.cangnova.cangjie.builtins.StandardNames.CFUNC
                )
            ) {
                return true
            }
            val elements = components.towerDataContext.towerDataElements
            for (index in elements.lastIndex downTo 0) {
                for (scope in elements[index].getAvailableScopes()) {
                    if (scopeMayNeedPrecheck(scope, name, hasPositionalArguments, checkClassifiers = hasPositionalArguments)) {
                        return true
                    }
                }
            }
            return false
        }

        val unwrapped = explicitReceiver.unwrapSmartcastExpression()
        val packageScope = unwrapped.importedPackageQualifierScopeOrNull(components.file, session)
        val qualifierScope = unwrapped.qualifierScopeOrNull(session, components.scopeSession)
        if (packageScope != null || qualifierScope != null) {
            if (packageScope != null &&
                scopeMayNeedPrecheck(packageScope, name, hasPositionalArguments, checkClassifiers = hasPositionalArguments)
            ) {
                return true
            }
            if (qualifierScope != null &&
                scopeMayNeedPrecheck(qualifierScope, name, hasPositionalArguments, checkClassifiers = hasPositionalArguments)
            ) {
                return true
            }
            return false
        }

        val receiverType = explicitReceiver.coneTypeOrNull ?: return true
        if (receiverType !is ConeClassLikeType &&
            receiverType !is ConeStructType &&
            receiverType !is ConeEnumType &&
            receiverType !is ConePrimitiveType
        ) {
            return true
        }
        val memberScope =
            org.cangnova.cangjie.cfir.calls
                .ExpressionReceiverValue(explicitReceiver)
                .scope(components) ?: return true
        return scopeMayNeedPrecheck(memberScope, name, hasPositionalArguments, checkClassifiers = false)
    }

    private fun scopeMayNeedPrecheck(
        scope: CfirScope,
        name: Name,
        hasPositionalArguments: Boolean,
        checkClassifiers: Boolean,
    ): Boolean {
        if (!scope.mayContainName(name)) return false
        var needsProbe = false

        fun inspectCallable(symbol: CfirCallableSymbol<*>) {
            if (needsProbe) return
            when (symbol) {
                is CfirVariableSymbol<*>, is CfirPropertySymbol -> {
                    if (hasPositionalArguments) {
                        needsProbe = true
                        return
                    }
                    val returnRef = (symbol.takeIf { it.isBound }?.cfir as? CfirCallableDeclaration)?.returnTypeRef
                    if (returnRef !is CfirResolvedTypeRef || returnRef.coneType is ConeErrorType) {
                        needsProbe = true
                    }
                }

                is CfirFunctionSymbol<*> -> {
                    if (hasPositionalArguments && symbol.isBound && symbol.cfir.valueParameters.any { it.isNamed }) {
                        needsProbe = true
                    }
                }

                else -> {
                    Unit
                }
            }
        }
        scope.processCallablesByName(name, ::inspectCallable)
        if (needsProbe) return true
        scope.processFunctionsByName(name, ::inspectCallable)
        if (needsProbe) return true
        scope.processPropertiesByName(name, ::inspectCallable)
        if (needsProbe) return true
        scope.processVariablesByName(name, ::inspectCallable)
        if (needsProbe) return true
        if (checkClassifiers) {
            scope.processClassifiersByName(name) { needsProbe = true }
            if (needsProbe) return true
        }
        return false
    }

    /** 普通调用与参数形态探测共享名字查找、调用种类选择和候选收集。 */
    private fun collectFunctionCallCandidates(
        functionCall: CfirFunctionCall,
        callee: CfirNamedReference,
        resolutionMode: ResolutionMode,
        collectionLiteralContext: CollectionLiteralOuterCandidateContext?,
    ): FunctionCallCandidates {
        // 导入包限定符只参与静态包成员查找；函数调用路径同样不能把它保留为 dispatch receiver。
        if (functionCall.explicitReceiver?.importedPackageQualifierOrNull(components.file, session) != null) {
            functionCall.replaceDispatchReceiver(null)
        }
        val isCollectionLiteralCall = collectionLiteralContext != null
        /*
         * `~>` 产生的 `composition` 不是用户源码名字查找：官方通过
         * `CreateRefExprInCore("composition")` 直接引用 core 声明。当前 LLT 使用的
         * std.core cjo 没有导出这项内部声明，因此不能把它交给普通 tower，也不能让
         * 当前文件的同名声明参与候选。其余调用仍保持统一的 scope-based discovery。
         */
        val compilerCoreIntrinsicResult = functionCall.compilerCoreIntrinsicResultOrNull(callee.name, resolutionMode)
        val result = compilerCoreIntrinsicResult ?: collectCandidates(
            qualifiedAccess = functionCall,
            name = callee.name,
            origin = functionCall.origin,
            resolutionMode = resolutionMode,
            collectionLiteralContext = collectionLiteralContext,
        )
        var effectiveResult = result
        var expectedCallKind: CallKind? = null
        var expectedCandidates: Collection<Candidate>? = null
        var matchedClassifier: CfirClassLikeSymbol<*>? = null
        var classLikeCallResolved = compilerCoreIntrinsicResult != null
        if (!classLikeCallResolved && !isCollectionLiteralCall && !result.hasExcludedCallableLookup) {
            val builtinResult = builtinCallResolver.tryResolveDirect(
                functionCall = functionCall,
                name = callee.name,
                resolutionMode = resolutionMode,
                hasNoCallableCandidates = result.candidates.isEmpty(),
                findClassifier = ::findClassifierForCall,
            )
            if (builtinResult != null) {
                effectiveResult = builtinResult.toResolutionResult(functionCall)
                classLikeCallResolved = true
            }
        }
        if (
            !classLikeCallResolved &&
            functionCall.origin != CfirFunctionCallOrigin.Operator &&
            result.candidates.isNotEmpty() &&
            !result.hasExcludedCallableLookup &&
            !isCollectionLiteralCall
        ) {
            val explicitReceiver = functionCall.explicitReceiver
            val classifierAtCurrentTowerPriority =
                if (explicitReceiver != null) {
                    findClassifierInQualifierScope(explicitReceiver, callee.name)
                } else {
                    towerResolver.findClassifierWithPriorityOver(
                        name = callee.name,
                        candidates = result.candidates,
                    )
                }
            val constructorResult =
                classifierAtCurrentTowerPriority?.let { matchedClassifier ->
                    builtinCallResolver
                        .tryResolveClassConstructor(
                            functionCall = functionCall,
                            classifier = matchedClassifier,
                            resolutionMode = resolutionMode,
                        )?.toResolutionResult(functionCall)
                        ?: collectClassConstructorCandidates(
                            functionCall = functionCall,
                            classifier = matchedClassifier,
                            resolutionMode = resolutionMode,
                        )
                }
            if (constructorResult != null && constructorResult.candidates.isNotEmpty()) {
                // 同一 Tower scope 中的 class/function 非法重名仍按仓颉 class-constructor 解析；
                // 来自更内层 scope 的普通 callable 则已由优先级比较保留。
                effectiveResult = constructorResult
                classLikeCallResolved = true
            }
        }
        if (
            !classLikeCallResolved &&
            result.candidates.isEmpty() &&
            !result.hasExcludedCallableLookup &&
            !isCollectionLiteralCall
        ) {
            // 对齐官方 NameReferenceExpr.cpp:579-595：
            // 1. 若位于 enum/extend-enum 词法体内，当前 enum 自身构造器属于内层成员作用域，先于外层类型/变量；
            // 2. 其余场景先走常规值与类型（class/struct/typealias 构造器、函数值 invoke）查找；
            // 3. 仅当常规查找无任何命中时，再回退到无限定枚举构造器糖（EnumSugarChecker）或限定枚举构造器。
            val lexicalEnumOwnerClassId =
                org.cangnova.cangjie.cfir.resolve.calls.tower.lexicalEnumOwnerClassId(
                    session = session,
                    explicitReceiver = functionCall.explicitReceiver,
                    containingDeclarations = components.containingDeclarations,
                )
            val lexicalEnumResult =
                if (lexicalEnumOwnerClassId != null) {
                    val enumResult =
                        collectCandidates(
                            functionCall,
                            callee.name,
                            CallKind.EnumConstructorCall,
                            origin = functionCall.origin,
                            resolutionMode = resolutionMode,
                        )
                    val lexicalCandidates =
                        enumResult.candidates.filter { candidate ->
                            (candidate.symbol as? CfirEnumConstructorSymbol)?.callableId?.classId == lexicalEnumOwnerClassId
                        }
                    if (lexicalCandidates.isNotEmpty()) {
                        enumResult.withCandidates(lexicalCandidates)
                    } else if (enumResult.hasExcludedCallableLookup) {
                        enumResult
                    } else {
                        null
                    }
                } else {
                    null
                }
            if (lexicalEnumResult != null) {
                effectiveResult = lexicalEnumResult
            } else {
                val valueAccess = buildCalleeValueAccess(functionCall, callee)
                val variableAccessResult = collectCandidates(
                    valueAccess,
                    callee.name,
                    CallKind.NamedValueAccess,
                    origin = functionCall.origin,
                    callSite = functionCall,
                    resolutionMode = resolutionMode,
                )
                if (variableAccessResult.hasExcludedCallableLookup) {
                    effectiveResult = variableAccessResult
                } else {
                    matchedClassifier = findClassifierForCall(functionCall, callee.name)
                    val constructorResult = matchedClassifier?.let { classifier ->
                        builtinCallResolver.tryResolveClassConstructor(
                            functionCall = functionCall,
                            classifier = classifier,
                            resolutionMode = resolutionMode,
                        )?.toResolutionResult(functionCall)
                            ?: collectClassConstructorCandidates(
                                functionCall = functionCall,
                                classifier = classifier,
                                resolutionMode = resolutionMode,
                            )
                    }
                    if (constructorResult != null && constructorResult.candidates.isNotEmpty()) {
                        effectiveResult = constructorResult
                        matchedClassifier = null
                    } else {
                        val callableValueInvokeResult = collectCallableValueInvokeCandidates(
                            functionCall = functionCall,
                            name = callee.name,
                            valueAccess = valueAccess,
                            valueAccessResult = variableAccessResult,
                        )
                        if (callableValueInvokeResult != null) {
                            effectiveResult = callableValueInvokeResult
                        } else if (variableAccessResult.candidates.isNotEmpty()) {
                            expectedCallKind = CallKind.NamedValueAccess
                            expectedCandidates = variableAccessResult.candidates
                        } else if (matchedClassifier == null) {
                            val enumResult =
                                collectCandidates(
                                    functionCall,
                                    callee.name,
                                    CallKind.EnumConstructorCall,
                                    origin = functionCall.origin,
                                    resolutionMode = resolutionMode,
                                )
                            if (enumResult.candidates.isNotEmpty() || enumResult.hasExcludedCallableLookup) {
                                effectiveResult = enumResult
                            }
                        }
                    }
                }
            }
        }

        if (
            matchedClassifier == null &&
            effectiveResult.candidates.isEmpty() &&
            !effectiveResult.hasExcludedCallableLookup &&
            expectedCandidates == null
        ) {
            matchedClassifier = findClassifierForCall(functionCall, callee.name)
        }


        return FunctionCallCandidates(effectiveResult, matchedClassifier, expectedCallKind, expectedCandidates)
    }

    /** 只在候选阶段已完成后构造调用引用，统一处理诊断、receiver 与 lambda body 错误归属。 */
    private fun writeFunctionCallResolution(
        functionCall: CfirFunctionCall,
        callee: CfirNamedReference,
        collected: FunctionCallCandidates,
    ): CfirFunctionCall {
        val result = collected.result
        val nameReference = createResolvedNamedReference(
            callee,
            callee.name,
            result.info,
            result.candidates,
            result.applicability,
            functionCall.explicitReceiver,
            matchedClassifier = collected.matchedClassifier,
            expectedCallKind = collected.expectedCallKind,
            expectedCandidates = collected.expectedCandidates,
            forwardedDiagnostics = result.forwardedDiagnostics,
            callableLookupOutcomes = result.callableLookupOutcomes,
        )
        functionCall.replaceCalleeReference(nameReference)
        val candidate = (nameReference as? CfirNamedReferenceWithCandidate)?.candidate
        reportBodyResolutionErrorToOverloadByLambdaCandidate(nameReference, candidate)
        candidate?.updateSourcesOfReceivers()
        return functionCall
    }

    /** 调用种类发现结果；候选收集与最终引用写回之间不发布尚未完成的表达式。 */
    private data class FunctionCallCandidates(
        val result: ResolutionResult,
        val matchedClassifier: CfirClassLikeSymbol<*>?,
        val expectedCallKind: CallKind?,
        val expectedCandidates: Collection<Candidate>?,
    )

    /**
     * 为已有对应 CFIR 调用来源的 compiler-core intrinsic 建立候选。
     *
     * 这里不把缺失的 core 实现回退到普通 import/provider 查询；每个分支都必须有
     * 官方解糖代码和固定签名作为依据。未知 intrinsic 返回 null，由调用者保留既有解析路径，
     * 直到它拥有自己的语义模型。
     */
    private fun CfirFunctionCall.compilerCoreIntrinsicResultOrNull(
        name: Name,
        resolutionMode: ResolutionMode,
    ): ResolutionResult? {
        if (origin != CfirFunctionCallOrigin.CompilerCoreIntrinsic) return null
        return when (name.asString()) {
            "composition" -> collectCompilerCoreCompositionCandidates(this, name, resolutionMode)
            else -> null
        }
    }

    /**
     * 在不重复 tower discovery 的前提下，用已发现重载集合和新的 expected type 重建候选。
     *
     * 官方调用检查先发现声明集合，再在候选局部 checkpoint 中按目标返回类型检查。
     * 普通返回类型细化先筛出唯一 survivor；primitive operand check-mode 则保留发现的整个集合，
     * 用新目标重跑共享适用性与最具体规约。两种路径均创建 fresh candidate，不复用旧约束和诊断。
     */
    /**
     * 自定义注解沿普通构造器 scope、候选阶段和参数映射解析。
     * 内置注解由 Registry owner 处理，不向 source symbol provider 注入伪造的注解类。
     */
    fun resolveAnnotationCall(annotation: CfirAnnotationCall): CfirAnnotationCall {
        val reference = annotation.calleeReference as? CfirNamedReference ?: return annotation
        val annotationType = annotation.typeRef.coneTypeOrNull ?: return annotation
        val expandedType = annotationType.fullyExpandedType(session)
        val classId = expandedType.classId ?: return annotation
        val annotationClass =
            session.symbolProvider.getClassLikeSymbolByClassId(classId) as? CfirClassDeclarationSymbol<*>
                ?: return annotation
        annotationClass.lazyResolveToPhase(CfirResolvePhase.STATUS)
        annotation.replaceAnnotationClassId(classId)
        annotation.replaceConeTypeOrNull(annotationType)
        val declarationScope = session.cangjieScopeProvider.getUseSiteMemberScope(
            scopeSession = components.scopeSession,
            useSiteSession = session,
            classSymbol = annotationClass,
            symbolProvider = session.symbolProvider,
            ownerType = expandedType,
            dispatchReceiverType = expandedType,
            scopeKind = CfirClassMemberScopeKind.DECLARATION_SITE,
            extendProvider = null,
            directSupertypeProvider = null,
            memberRequiredPhase = CfirResolvePhase.STATUS,
        )
        val constructorScope = CfirClassSubstitutionScope(
            session = session, useSiteMemberScope = declarationScope, dispatchReceiverType = expandedType,
        )
        val info = CallInfo(
            callSite = annotation,
            callKind = CallKind.Function,
            name = reference.name,
            explicitReceiver = null,
            arguments = annotation.argumentList.arguments,
            isUsedAsGetClassReceiver = false,
            typeArguments = emptyList(),
            session = session,
            containingFile = components.file,
            containingDeclarations = transformer.components.containingDeclarations,
            resolutionMode = ResolutionMode.ContextIndependent,
        )
        val factory = CandidateFactory(transformer.resolutionContext, info)
        val constructors = buildList<CfirConstructorSymbol> { constructorScope.processDeclaredConstructors(::add) }
        val candidates = constructors.mapNotNull { constructor ->
            if (constructor.cfir.exportFacts.hasUnexportedSignature) return@mapNotNull null
            val accessibility = prefilterConstructorVisibilityBeforeCreateCandidate(
                session = session, callInfo = info, constructorSymbol = constructor, originScope = constructorScope,
            ) ?: return@mapNotNull null
            factory.createCandidate(info, constructor, constructorScope, accessibilityResult = accessibility)
        }
        val (selected, applicability) = reduceCandidateSet(candidates, info, CandidateApplicability.HIDDEN)
        annotation.replaceCalleeReference(createResolvedNamedReference(
            reference = reference, name = reference.name, callInfo = info, candidates = selected,
            applicability = applicability, explicitReceiver = null,
            createResolvedReferenceWithoutCandidateForLocalVariables = false, matchedClassifier = annotationClass,
        ))
        return annotation
    }

    fun resolveCallFromPrecollectedCandidates(
        functionCall: CfirFunctionCall,
        resolutionMode: ResolutionMode,
        discoveries: List<CfirCallableCandidateDiscovery>,
    ): Pair<Candidate, CfirFunctionCall>? {
        val callableDiscoveries =
            CfirCjmpActualizingScope
                .actualizeCandidates(discoveries, session) { it.symbol }
                .filterNot { it.symbol.cfir.exportFacts.hasUnexportedSignature }
        if (callableDiscoveries.isEmpty() || callableDiscoveries.size == 1 && !resolutionMode.isOperatorOperandInference) return null
        val callee = functionCall.calleeReference as? CfirNamedReference ?: return null
        val callKind = when {
            callableDiscoveries.all { discovery ->
                discovery.symbol.takeIf { it.isBound }?.cfir is CfirEnumConstructor
            } -> CallKind.EnumConstructorCall

            callableDiscoveries.all { discovery ->
                discovery.symbol.takeIf { it.isBound }?.cfir is CfirFunction
            } -> CallKind.Function

            else -> return null
        }
        val info = buildCallInfo(
            qualifiedAccess = functionCall,
            name = callee.name,
            forceCallKind = callKind,
            origin = functionCall.origin,
            resolutionMode = resolutionMode,
        )
        val selectedDiscoveries = if (resolutionMode.isOperatorOperandInference) {
            callableDiscoveries
        } else {
            listOf(uniquePrecollectedCandidateByExpectedReturnType(info, callableDiscoveries) ?: return null)
        }
        val factory = CandidateFactory(transformer.resolutionContext, info)
        val freshCandidates = selectedDiscoveries.map { discovery ->
            factory.createCandidateFromDiscovery(callInfo = info, discovery = discovery)
        }
        val (reducedCandidates, applicability) = reduceCandidateSet(
            candidates = freshCandidates,
            info = info,
            collectorApplicability = CandidateApplicability.HIDDEN,
        )
        val reference = createResolvedNamedReference(
            reference = callee,
            name = callee.name,
            callInfo = info,
            candidates = reducedCandidates,
            applicability = applicability,
            explicitReceiver = functionCall.explicitReceiver,
        )
        functionCall.replaceCalleeReference(reference)
        val selectedCandidate = (reference as? CfirNamedReferenceWithCandidate)?.candidate ?: return null
        reportBodyResolutionErrorToOverloadByLambdaCandidate(reference, selectedCandidate)
        selectedCandidate.updateSourcesOfReceivers()
        return selectedCandidate to functionCall
    }

    /** 返回调用初次名字查找保存的不可变候选描述集合。 */
    fun expectedTypeRefinementDiscovery(
        functionCall: CfirFunctionCall,
    ): List<CfirCallableCandidateDiscovery>? = expectedTypeRefinementDiscoveries[functionCall]

    /**
     * 对已发现候选做无副作用的 expected-return 分类，并仅返回唯一确定 survivor。
     */
    private fun uniquePrecollectedCandidateByExpectedReturnType(
        info: CallInfo,
        discoveries: List<CfirCallableCandidateDiscovery>,
    ): CfirCallableCandidateDiscovery? {
        if (info.resolutionMode.isOperatorOperandInference) return null
        val expectedType = info.resolutionMode.expectedType
            ?.fullyExpandedType(session)
            ?: return null
        if (expectedType.hasUncertainExpectedTypeCompatibilityShape()) return null

        var matchingDiscovery: CfirCallableCandidateDiscovery? = null
        for (discovery in discoveries) {
            val candidateReturnType = discovery.deterministicReturnType ?: return null
            if (!AbstractTypeChecker.isSubtypeOf(session.typeContext, candidateReturnType, expectedType)) continue
            if (matchingDiscovery != null) return null
            matchingDiscovery = discovery
        }
        return matchingDiscovery
    }

    /**
     * 解析 `this(...)` / `super(...)` 委托构造调用。
     *
     * 目标 class-like 声明先 lazy resolve 到 STATUS，然后只从目标声明的构造器集合创建候选；
     * 构造器候选的可见性与模态依赖 STATUS 阶段补全，不能停在 TYPES。
     * 最终候选或构造器诊断会写回调用 callee。
     */
    fun resolveDelegatingConstructorCallAndSelectCandidate(
        functionCall: CfirFunctionCall,
        targetDeclaration: CfirClassDeclaration,
        constructedTargetType: ConeCangJieType,
        resolutionMode: ResolutionMode,
    ): CfirFunctionCall {
        val callee = functionCall.calleeReference as? CfirNamedReference ?: return functionCall
        targetDeclaration.symbol.lazyResolveToPhase(CfirResolvePhase.CJMP_MATCHING)
        val actualTarget = targetDeclaration.symbol.cfir
        val callInfo = createDelegatingConstructorCallInfo(functionCall, actualTarget, resolutionMode)
        val declaredMemberScope = session.cangjieScopeProvider.getUseSiteMemberScope(
            classSymbol = actualTarget.symbol,
            useSiteSession = session,
            scopeSession = components.scopeSession,
            ownerType = constructedTargetType,
            dispatchReceiverType = constructedTargetType,
            scopeKind = CfirClassMemberScopeKind.DECLARATION_SITE,
            memberRequiredPhase = CfirResolvePhase.CJMP_MATCHING,
        )
        val constructorScope = CfirClassSubstitutionScope(
            session = session,
            useSiteMemberScope = declaredMemberScope,
            dispatchReceiverType = constructedTargetType,
        )
        val constructorSymbols = buildList {
            constructorScope.processDeclaredConstructors(::add)
        }
        val candidateFactory = CandidateFactory(transformer.resolutionContext, callInfo)
        val constructorCandidates = constructorSymbols.mapNotNull { constructorSymbol ->
            if (constructorSymbol.cfir.exportFacts.hasUnexportedSignature) return@mapNotNull null
            val precheck = prefilterConstructorVisibilityBeforeCreateCandidate(
                session = session,
                callInfo = callInfo,
                constructorSymbol = constructorSymbol,
                originScope = constructorScope,
            ) ?: return@mapNotNull null
            candidateFactory.createCandidate(
                callInfo = callInfo,
                symbol = constructorSymbol,
                originScope = constructorScope,
                accessibilityResult = precheck,
            )
        }
        val (reducedCandidates, applicability) = reduceCollectedCandidates(
            candidates = constructorCandidates,
            collectorApplicability = CandidateApplicability.HIDDEN,
            isCandidateSuccessful = Candidate::isSuccessful,
            candidateApplicability = Candidate::lowestApplicability,
            fullyProcessCandidate = { candidate ->
                components.resolutionStageRunner.fullyProcessCandidate(candidate, transformer.resolutionContext)
            },
            chooseMostSpecific = { currentCandidates ->
                if (transformer.resolutionContext.candidateProcessingModeFor(callInfo.callSite) == CandidateProcessingMode.ARGUMENT_SHAPE) {
                    return@reduceCollectedCandidates currentCandidates
                }
                val syntaxFilteredCandidates = reduceLambdaCandidatesByParameterType(callInfo, currentCandidates)
                reduceArityOnlyErrorCandidates(functionCall, syntaxFilteredCandidates)
                    ?: syntaxFilteredCandidates.singleOrNull()?.let(::setOf)
                    ?: conflictResolver.chooseMaximallySpecificCandidates(syntaxFilteredCandidates)
            },
        )
        val reducedResult = ResolutionResult(
            info = callInfo,
            applicability = applicability,
            candidates = reducedCandidates,
            forwardedDiagnostics = emptyList(),
        ).reduceCandidatesByLambdaBody(functionCall)

        if (functionCall.origin == CfirFunctionCallOrigin.ImplicitConstructorDelegationSuper &&
            reducedResult.candidates.none { it.isSuccessful } &&
            (constructorCandidates.isEmpty() || reducedResult.candidates.isNotEmpty() && reducedResult.candidates.all { it.hasOnlyArityMappingErrors() })) {
            // 失败来自同一完整候选解析；隐式 super 的无参/访问失败属于专用构造器诊断。
            functionCall.replaceCalleeReference(buildErrorNamedReference {
                source = functionCall.source
                name = callee.name
                diagnostic = ConeSimpleDiagnostic("no accessible non-parameter constructor in super class", DiagnosticKind.NoNonParamConstructorInSuperClass)
            })
            return functionCall
        }

        val nameReference = createResolvedNamedReference(
            callee,
            actualTarget.name,
            reducedResult.info,
            reducedResult.candidates,
            reducedResult.applicability,
            explicitReceiver = null,
            createResolvedReferenceWithoutCandidateForLocalVariables = false,
        )

        functionCall.replaceCalleeReference(nameReference)
        val candidate = (nameReference as? CfirNamedReferenceWithCandidate)?.candidate
        reportBodyResolutionErrorToOverloadByLambdaCandidate(nameReference, candidate)
        candidate?.updateSourcesOfReceivers()
        return functionCall
    }

    /**
     * 为普通函数、构造器和 enum constructor 选择最有解释力的纯参数数量失败候选。
     *
     * 该排序只参与失败诊断恢复，不参与任何成功 overload resolution。调用解析阶段已经
     * 完整处理候选后，若当前最优失败组的每个候选都只包含 missing/extra 参数诊断，
     * 则按调用实参数量到候选真实可接受 arity 区间的距离选择；距离相同时优先上界更小
     * 的区间，使同等距离的 extra-argument 诊断稳定优先于 missing-argument 诊断。
     * 默认参数与本次参数映射实际采用的仓颉变参形状都计入区间。
     */
    private fun reduceArityOnlyErrorCandidates(
        functionCall: CfirFunctionCall,
        candidates: Set<Candidate>,
    ): Set<Candidate>? {
        if (candidates.size <= 1) return null
        if (candidates.any { candidate ->
                val declaration = candidate.symbol.takeIf { it.isBound }?.cfir
                declaration !is CfirFunction && declaration !is CfirConstructor && declaration !is CfirEnumConstructor
            }
        ) return null
        if (candidates.any { candidate -> !candidate.hasOnlyArityMappingErrors() }) return null

        val argumentCount = functionCall.argumentList.arguments.size
        val selected = candidates.minWithOrNull(
            compareBy<Candidate> { candidate -> candidate.arityDistance(argumentCount) }
                .thenBy { candidate -> candidate.maximumAcceptedArity() },
        ) ?: return null
        return setOf(selected)
    }

    /**
     * 属性命名访问已经选定唯一声明；访问器复用该声明和接收者进入正式候选完成流水线。
     * 不再次按 get/set 名字走 tower，也不把属性访问器当作用户可命名的独立成员。
     */
    fun resolvePropertyAccessorCallAndSelectCandidate(
        functionCall: CfirFunctionCall,
        propertyAccess: CfirQualifiedAccessExpression,
        accessor: CfirPropertyAccessor,
        resolutionMode: ResolutionMode,
    ): CfirFunctionCall {
        val candidate = (propertyAccess.calleeReference as? CfirNamedReferenceWithCandidate)?.candidate
        val propertyReference = propertyAccess.calleeReference as? CfirResolvedAppliedCallableReference
        val propertySymbol = (candidate?.symbol ?: checkNotNull(propertyReference).resolvedSymbol) as CfirPropertySymbol
        check(accessor.propertySymbol === propertySymbol)
        val reference = functionCall.calleeReference as CfirNamedReference
        val callInfo = buildCallInfo(functionCall, reference.name, resolutionMode = resolutionMode)
        val sourceDiscovery =
            candidate?.let {
                CfirCallableCandidateDiscovery(
                    propertySymbol,
                    it.dispatchReceiver?.expression,
                    it.givenExtensionReceiver?.expression,
                    it.explicitReceiverKind,
                    it.originScope,
                    it.discoveryAccessibilityResult,
                    it.lookupProvenance,
                    it.isFromCompanionObjectTypeScope,
                    it.isFromOriginalTypeInPresenceOfSmartCast,
                    null,
                )
            } ?: checkNotNull(checkNotNull(propertyReference).callableDiscovery)
        val discovery =
            sourceDiscovery.copy(
                symbol = accessor.symbol,
                dispatchReceiverExpression =
                    if (candidate != null) {
                        sourceDiscovery.dispatchReceiverExpression
                    } else {
                        propertyAccess.dispatchReceiver.takeIf { sourceDiscovery.dispatchReceiverExpression != null }
                    },
                givenExtensionReceiverExpression =
                    if (candidate != null) {
                        sourceDiscovery.givenExtensionReceiverExpression
                    } else {
                        propertyAccess.dispatchReceiver.takeIf { sourceDiscovery.givenExtensionReceiverExpression != null }
                    },
                deterministicReturnType = null,
            )
        val factory =
            if (candidate != null) {
                CandidateFactory.createForPropertyAccessor(transformer.resolutionContext, candidate, callInfo)
            } else {
                CandidateFactory(transformer.resolutionContext, callInfo)
            }
        val accessorCandidate = factory.createCandidateFromDiscovery(callInfo, discovery)
        val applicability = components.resolutionStageRunner.processCandidate(accessorCandidate, transformer.resolutionContext)
        functionCall.replaceCalleeReference(
            createResolvedNamedReference(
                reference,
                reference.name,
                callInfo,
                listOf(accessorCandidate),
                applicability,
                explicitReceiver = functionCall.explicitReceiver,
                createResolvedReferenceWithoutCandidateForLocalVariables = false,
            ),
        )
        return functionCall
    }

    /** 判断候选失败是否完全由缺失或多余实参构成。 */
    private fun Candidate.hasOnlyArityMappingErrors(): Boolean =
        diagnostics.isNotEmpty() && diagnostics.all { diagnostic ->
            // 仓颉普通/委托构造与函数值映射使用原生数量诊断，和参数级缺失/多余
            // 诊断同属纯 arity 失败；其它可见性、类型或约束错误不能进入该分类。
            diagnostic is NoValueForParameter || diagnostic is TooManyArguments ||
                diagnostic is org.cangnova.cangjie.cfir.diagnostic.WrongNumberOfArguments ||
                diagnostic is org.cangnova.cangjie.cfir.diagnostic.WrongArgumentCount
        }

    /** 计算实参数量到候选真实可接受 arity 区间的距离。 */
    private fun Candidate.arityDistance(argumentCount: Int): Int {
        val requiredArity = requiredAcceptedArity()
        val maximumArity = maximumAcceptedArity()
        return when {
            argumentCount < requiredArity -> requiredArity - argumentCount
            argumentCount > maximumArity -> argumentCount - maximumArity
            else -> 0
        }
    }

    /**
     * 计算本次参数映射形状下的最小可接受实参数量。
     *
     * 只有映射器实际选择了仓颉变参路径时才排除变参形参，避免把普通 `Array<T>` 参数
     * 无条件当作可省略参数。
     */
    private fun Candidate.requiredAcceptedArity(): Int {
        cVariadicArguments?.let { return it.fixedParameterCount }
        val variadicParameter = cangjieVariadicParameterForCall
        val parameters = declaredParametersForMapping()
        val defaultParameterStates = defaultParameterStates(parameters)
        return parameters.count { parameter ->
            parameter != variadicParameter && !defaultParameterStates.hasDefaultValue(parameter)
        }
    }

    /** 计算本次参数映射形状下的最大可接受实参数量；仓颉变参路径没有有限上界。 */
    private fun Candidate.maximumAcceptedArity(): Int =
        if (cVariadicArguments != null || cangjieVariadicParameterForCall != null) Int.MAX_VALUE else declaredParametersForMapping().size

    /**
     * 解析命名值访问并选择候选。
     *
     * 该入口用于变量、属性、enum value、classifier 作为 receiver、package qualifier
     * 以及函数名作为值的访问场景；返回值可能是原访问节点或带诊断的访问表达式。
     */
    fun resolveNamedValueAccessAndSelectCandidate(
        qualifiedAccess: CfirQualifiedAccessExpression,
        isUsedAsReceiver: Boolean,
        isUsedAsGetClassReceiver: Boolean,
        callSite: CfirElement,
        resolutionMode: ResolutionMode,
        purpose: NamedValueAccessPurpose = NamedValueAccessPurpose.Regular,
    ): CfirExpression {
        return resolveNamedValueAccessAndSelectCandidateImpl(
            qualifiedAccess = qualifiedAccess,
            isUsedAsReceiver = isUsedAsReceiver,
            resolutionMode = resolutionMode,
            isUsedAsGetClassReceiver = isUsedAsGetClassReceiver,
            callSite = callSite,
            purpose = purpose,
        ) { true }
    }

    /**
     * 将包限定符的唯一、歧义或未解析结果一次性物化到访问节点。
     *
     * receiver 解析和普通命名值解析共享此边界，避免先写入普通引用错误后再清除错误并重跑名称解析。
     */
    internal fun resolveImportedPackageQualifier(
        qualifiedAccess: CfirQualifiedAccessExpression,
        qualifier: CfirImportedPackageQualifier,
    ): CfirExpression {
        val callee = qualifiedAccess.calleeReference as CfirNamedReference
        check(callee.name == qualifier.name) {
            "Imported package qualifier `${qualifier.name}` does not match access `${callee.name}`"
        }

        when (qualifier) {
            is CfirImportedPackageQualifier.AmbiguousPackages -> {
                val diagnostic = ConePackageNameConflictError(qualifier.name)
                qualifiedAccess.replaceCalleeReference(
                    buildErrorNamedReference {
                        source = callee.source
                        name = qualifier.name
                        this.diagnostic = diagnostic
                    }
                )
                qualifiedAccess.replaceConeTypeOrNull(components.typeFromCallee(qualifiedAccess))
            }

            is CfirImportedPackageQualifier.UnresolvedImport -> {
                val diagnostic = ConeUnreportedDuplicateDiagnostic(ConeUnresolvedNameError(qualifier.name))
                qualifiedAccess.replaceCalleeReference(
                    buildErrorNamedReference {
                        source = callee.source?.fakeElement(CjFakeSourceElementKind.UnresolvedImportQualifier)
                        name = qualifier.name
                        this.diagnostic = diagnostic
                    }
                )
                qualifiedAccess.replaceConeTypeOrNull(ConeErrorType(diagnostic))
            }

            is CfirImportedPackageQualifier.UniquePackage -> {
                return buildResolvedQualifier {
                    source = qualifiedAccess.source
                    packageFqName = qualifier.target.fqName
                    organizationName = qualifier.target.organizationName
                    referenceName = qualifier.name
                    explicitParent = qualifiedAccess.explicitReceiver as? CfirResolvedQualifier
                    coneTypeOrNull = session.builtinTypes.unitType
                }
            }
        }
        return qualifiedAccess
    }

    @Deprecated(
        message = "Use resolveNamedValueAccessAndSelectCandidate instead",
        replaceWith = ReplaceWith(
            "resolveNamedValueAccessAndSelectCandidate(qualifiedAccess, isUsedAsReceiver, isUsedAsGetClassReceiver, callSite, resolutionMode)"
        ),
    )
            /** 兼容旧命名的变量访问解析入口，实际委托到 [resolveNamedValueAccessAndSelectCandidate]。 */
    fun resolveVariableAccessAndSelectCandidate(
        qualifiedAccess: CfirQualifiedAccessExpression,
        isUsedAsReceiver: Boolean,
        isUsedAsGetClassReceiver: Boolean,
        callSite: CfirElement,
        resolutionMode: ResolutionMode,
    ): CfirExpression =
        resolveNamedValueAccessAndSelectCandidate(
            qualifiedAccess = qualifiedAccess,
            isUsedAsReceiver = isUsedAsReceiver,
            isUsedAsGetClassReceiver = isUsedAsGetClassReceiver,
            callSite = callSite,
            resolutionMode = resolutionMode,
            purpose = NamedValueAccessPurpose.Regular,
        )

    /**
     * 裸名字模式的 enum constructor 分类探测。
     *
     * 对齐官方 `ASTContext::IsEnumConstructor`（`external/cangjie_compiler/src/AST/ASTContext.cpp`，
     * 由 `ChkVarOrEnumPattern` 调用）：只回答「当前作用域里有哪些名为 [patternName] 的
     * enum constructor」。它不是一次值访问解析：
     * - 同名局部变量、形参、顶层变量或函数不遮蔽 constructor，普通值查找不参与；
     * - 多个 enum 声明同名 constructor、或同一 enum 按 payload 个数重载，都不构成歧义。
     *
     * 探测只经 tower 的 [CallKind.EnumConstructorCall] 入口收集候选，不创建 callee reference，
     * 因此不会向 body 诊断写入任何结果。返回空表示该名字是绑定变量；非空时 pattern 的构造器目标
     * 由调用方按 subject enum 定位，这里的候选只承担分类（以及 subject 不是 enum 时的导航目标）。
     */
    fun collectEnumConstructorsForBareNamePattern(
        patternName: Name,
        patternSource: org.cangnova.cangjie.source.CjSourceElement?,
    ): List<CfirEnumConstructorSymbol> {
        val probe = buildNamedAccessExpression {
            source = patternSource
            calleeReference = buildNamedReference {
                source = patternSource
                name = patternName
            }
        }
        val result = collectCandidates(
            qualifiedAccess = probe,
            name = patternName,
            forceCallKind = CallKind.EnumConstructorCall,
            callSite = probe,
            resolutionMode = ResolutionMode.ContextIndependent,
        )
        return result.candidates.mapNotNullTo(linkedSetOf()) { candidate ->
            (candidate.symbol as? CfirEnumConstructorSymbol)?.takeIf { symbol -> symbol.isBound }
        }.toList()
    }

    /**
     * 命名值访问解析的实际实现。
     *
     * 这里统一处理显式 receiver、package qualifier、VArray.size、classifier/type parameter
     * fallback、enum value fallback、候选过滤回调、错误引用构造和结果类型写回。
     */
    @OptIn(ApplicabilityDetail::class)
    private fun resolveNamedValueAccessAndSelectCandidateImpl(
        qualifiedAccess: CfirQualifiedAccessExpression,
        isUsedAsReceiver: Boolean,
        resolutionMode: ResolutionMode,
        isUsedAsGetClassReceiver: Boolean,
        callSite: CfirElement = qualifiedAccess,
        purpose: NamedValueAccessPurpose = NamedValueAccessPurpose.Regular,
        acceptCandidates: (Collection<Candidate>) -> Boolean,
    ): CfirExpression {
        val callee = qualifiedAccess.calleeReference as? CfirNamedReference ?: return qualifiedAccess
        val transformedAccess = transformer.transformExplicitReceiverOf(qualifiedAccess)
        // 导入包限定符对齐 Kotlin FirResolvedQualifier / PackageQualifierReceiver：
        // 它只提供静态成员查找作用域，不是运行期值接收者，不能继续保留为 dispatch receiver。
        if (transformedAccess.explicitReceiver?.importedPackageQualifierOrNull(components.file, session) != null) {
            transformedAccess.replaceDispatchReceiver(null)
        }
        tryResolveVArraySizeAccess(transformedAccess, callee)?.let { return it }

        val basicResult by lazy(LazyThreadSafetyMode.NONE) {
            collectCandidates(
                qualifiedAccess = transformedAccess,
                name = callee.name,
                isUsedAsGetClassReceiver = isUsedAsGetClassReceiver,
                callSite = callSite,
                resolutionMode = resolutionMode,
            )
        }

        if (isUsedAsReceiver && transformedAccess.explicitReceiver == null) {
            val importedPackageQualifier = components.file.resolveImportedPackageQualifier(callee.name, session)
            if (importedPackageQualifier != null) {
                return resolveImportedPackageQualifier(transformedAccess, importedPackageQualifier)
            }
        }

        if (isUsedAsReceiver || !basicResult.isSuccess) {
            val classifierFromQualifier = transformedAccess.explicitReceiver?.let {
                findClassifierInQualifierScope(it, callee.name)
            }
            if (classifierFromQualifier != null) {
                transformedAccess.replaceCalleeReference(
                    buildResolvedNamedReference {
                        source = callee.source
                        name = callee.name
                        resolvedSymbol = classifierFromQualifier
                    }
                )
                return transformedAccess
            }
        }

        var result = basicResult

        if (transformedAccess.explicitReceiver == null) {
            // 类型参数在值位置仍应保留其 classifier 身份与真实类型，后置 checker 再报告非法值使用。
            if (!basicResult.isSuccess) {
                val typeParameter = towerResolver.findTypeParameters(callee.name).firstOrNull()
                if (typeParameter != null) {
                    transformedAccess.replaceCalleeReference(
                        buildResolvedNamedReference {
                            source = callee.source
                            name = callee.name
                            resolvedSymbol = typeParameter
                        }
                    )
                    transformedAccess.replaceConeTypeOrNull(typeParameter.constructType())
                    return transformedAccess
                }
            }

            val hasLexicalEnumConstructorValue = result.candidates.any { candidate ->
                candidate.symbol is CfirEnumConstructorSymbol
            }
            if (
                (!result.isSuccess && !hasLexicalEnumConstructorValue) ||
                (isUsedAsReceiver && result.candidates.all { it.symbol is CfirClassLikeSymbol<*> })
            ) {
                val classifier = towerResolver.findClassifiers(callee.name)
                    .firstOrNull { it.isValidClassifierExpression(isUsedAsReceiver) }
                if (classifier != null) {
                    transformedAccess.replaceCalleeReference(
                        buildResolvedNamedReference {
                            source = callee.source
                            name = callee.name
                            resolvedSymbol = classifier
                        }
                    )
                    return transformedAccess
                }
            }

            if (isUsedAsReceiver && !result.isSuccess) {
                tryResolveSpecialBuiltinTypeQualifier(transformedAccess, callee)?.let { return it }
            }
        }

        val shouldTryEnumValueAccess =
            transformedAccess !is CfirFunctionCall &&
                    (result.candidates.isEmpty() || result.candidates.all { it.symbol is CfirEnumConstructorSymbol })

        var functionCallExpected = false
        if (shouldTryEnumValueAccess) {
            // 先尝试枚举构造器值表达式；它后续仍可作为 member access receiver。
            val enumResult = collectCandidates(
                qualifiedAccess = transformedAccess,
                name = callee.name,
                forceCallKind = CallKind.EnumConstructorCall,
                isUsedAsGetClassReceiver = isUsedAsGetClassReceiver,
                // implicit invoke 必须先取得 enum 值本身。若沿用外层 `Entry(args)`
                // 作为 callSite，参数映射会把 `args` 错当成 enum constructor 的 payload，
                // 无 payload entry 因而永远不能进入后续 `operator ()` 解析。
                callSite = if (purpose == NamedValueAccessPurpose.ImplicitInvokeReceiver) {
                    transformedAccess
                } else {
                    callSite
                },
                resolutionMode = resolutionMode,
            )
            val enumConstructorCandidates = enumResult.candidates.filter { candidate ->
                candidate.symbol.takeIf { it.isBound }?.cfir is CfirEnumConstructor
            }
            val enumValueCandidates = when (purpose) {
                NamedValueAccessPurpose.Regular -> {
                    /*
                     * 非调用形式的 `E.a` 是 enum value access。若同名 overload 中存在
                     * 零 payload constructor，它就是可直接取得的 enum 值；带 payload
                     * constructor 只能经 `E.a(...)` 构造。没有零 payload 候选时保留全部
                     * constructor，交由统一 legality 路径报告 bare constructor 的错误。
                     */
                    enumConstructorCandidates.filter { candidate ->
                        (candidate.symbol.takeIf { it.isBound }?.cfir as? CfirEnumConstructor)
                            ?.valueParameters
                            ?.isEmpty() == true
                    }.ifEmpty { enumConstructorCandidates }
                }

                NamedValueAccessPurpose.ImplicitInvokeReceiver ->
                    enumConstructorCandidates.filter { candidate ->
                        (candidate.symbol.takeIf { it.isBound }?.cfir as? CfirEnumConstructor)
                            ?.valueParameters
                            ?.isEmpty() == true
                    }
            }
            if (enumValueCandidates.isNotEmpty()) {
                result = enumResult.withCandidates(enumValueCandidates)
            } else if (result.candidates.isEmpty()) {
                val newResult = collectCandidates(
                    qualifiedAccess = transformedAccess,
                    name = callee.name,
                    forceCallKind = CallKind.Function,
                    isUsedAsGetClassReceiver = isUsedAsGetClassReceiver,
                    callSite = callSite,
                    resolutionMode = resolutionMode,
                )
                if (newResult.candidates.isNotEmpty()) {
                    result = newResult
                    functionCallExpected = newResult.applicability > CandidateApplicability.INAPPLICABLE_WRONG_RECEIVER
                }
            }
        }

        val reducedCandidates = result.candidates
        if (isUsedAsReceiver && reducedCandidates.isEmpty()) {
            tryResolveUnimportedPackageQualifier(transformedAccess, callee)?.let { return it }
        }
        transformedAccess
            .resolveEnumConstructorAsImplicitInvokeReceiver(
                callee = callee,
                candidates = reducedCandidates,
                purpose = purpose,
            )?.let { return it }
        if (!acceptCandidates(reducedCandidates)) return transformedAccess

        // 具有后续函数类型上下文的命名函数值只完成发现阶段；多候选尚不是最终歧义。
        // 变量、属性、无效接收者及不可访问成员仍走下方普通解析并保留各自的根诊断。
        if (resolutionMode == ResolutionMode.ContextDependent.ForCallableReference &&
            result.isSuccess && reducedCandidates.isNotEmpty() &&
            reducedCandidates.all { candidate -> candidate.symbol.cfir is CfirFunction }
        ) {
            transformedAccess.replaceCalleeReference(
                CfirContextDependentNamedReference(callee.source, callee.name, reducedCandidates.toList())
            )
            return transformedAccess
        }

        val nameReference = createResolvedNamedReference(
            reference = callee,
            name = callee.name,
            callInfo = result.info,
            candidates = reducedCandidates,
            applicability = result.applicability,
            explicitReceiver = transformedAccess.explicitReceiver,
            expectedCallKind = if (functionCallExpected) CallKind.Function else null,
            forwardedDiagnostics = result.forwardedDiagnostics,
        )

        transformedAccess.replaceCalleeReference(nameReference)
        if (reducedCandidates.size == 1) {
            val candidate = reducedCandidates.single()
            if (purpose == NamedValueAccessPurpose.Regular) {
                reportBodyResolutionErrorToOverloadByLambdaCandidate(nameReference, candidate)
            }
            candidate.updateSourcesOfReceivers()
            // 与固定 K 的命名值 fast path 一致：符号与对象在同一次候选选择中发布。
            // local/parameter 的候选没有 dispatch，不能从其 callableId 推造实例。
            transformedAccess.replaceCandidateReceivers(candidate.selectedInstanceReceiverExpression(), candidate)
        } else if (purpose == NamedValueAccessPurpose.Regular) {
            reportBodyResolutionErrorToOverloadByLambdaCandidate(nameReference, null)
        }
        transformer.storeTypeFromCallee(transformedAccess)
        return transformedAccess
    }

    /**
     * 对表达式接收者位置上未导入的裸包限定符链（如 `std.core.println`）做恢复解析。
     *
     * 对齐类型位置的 `CfirTypeResolver` 裸包恢复策略：
     * - 仓颉语言要求先 `import std.core` 再使用 `core.xxx`，直接写 `std.core.xxx` 时首段 `std`
     *   必须报告官方口径的 `UNRESOLVED_REFERENCE`（通过 `nonFatalDiagnostics` 挂在根限定符上）；
     * - 同时将后续包段恢复为 `CfirResolvedQualifier`，保留 `std.core` 与其成员的解析结果，
     *   供 IDE 高亮、跳转、快速文档与补全正常消费；若成员也不存在，则抑制级联 `NOT_MEMBER_OF`。
     */
    private fun isKnownTopLevelPackageNamespace(name: Name): Boolean {
        val packageFqName =
            org.cangnova.cangjie.name.FqName
                .topLevel(name)
        return session.symbolProvider
            .getImportNamespace(
                org.cangnova.cangjie.cfir.resolve.providers
                    .CfirImportNamespaceContext(packageFqName, organizationName = null),
            ).hasPackage(includeSubpackages = true)
    }

    private fun tryResolveUnimportedPackageQualifier(
        qualifiedAccess: CfirQualifiedAccessExpression,
        callee: CfirNamedReference,
    ): CfirResolvedQualifier? {
        val explicitReceiver = qualifiedAccess.explicitReceiver
        if (explicitReceiver == null) {
            if (components.file.hasExplicitSimpleImportBinding(callee.name, session)) return null
            if (!isKnownTopLevelPackageNamespace(callee.name)) return null
            val packageFqName =
                org.cangnova.cangjie.name.FqName
                    .topLevel(callee.name)
            return buildResolvedQualifier {
                source = qualifiedAccess.source
                this.packageFqName = packageFqName
                organizationName = null
                referenceName = callee.name
                explicitParent = null
                nonFatalDiagnostics.add(ConeUnresolvedNameError(callee.name))
                coneTypeOrNull = session.builtinTypes.unitType
            }
        }

        val parentQualifier = explicitReceiver as? CfirResolvedQualifier ?: return null
        if (parentQualifier.qualifierSymbol != null || !parentQualifier.hasUnimportedPackageRoot()) return null
        val childPackageFqName = parentQualifier.packageFqName.child(callee.name)
        val namespace =
            session.symbolProvider.getImportNamespace(
                org.cangnova.cangjie.cfir.resolve.providers.CfirImportNamespaceContext(
                    childPackageFqName,
                    organizationName = parentQualifier.organizationName,
                ),
            )
        if (!namespace.hasPackage(includeSubpackages = true)) return null
        return buildResolvedQualifier {
            source = qualifiedAccess.source
            packageFqName = childPackageFqName
            organizationName = parentQualifier.organizationName
            referenceName = callee.name
            explicitParent = parentQualifier
            coneTypeOrNull = session.builtinTypes.unitType
        }
    }

    /**
     * 将没有 class-like symbol 的官方内建类型名解析为 qualifier carrier。
     *
     * `CString` 与 `CPointer<T>` 的 extend 成员由 built-in type key 查询；
     * 若同名普通值、类型参数或 class-like 声明已解析成功，则调用方不会进入这里。
     */
    private fun tryResolveSpecialBuiltinTypeQualifier(
        access: CfirQualifiedAccessExpression,
        callee: CfirNamedReference,
    ): CfirQualifiedAccessExpression? {
        if (access.explicitReceiver != null) return null
        val builtinType = when (callee.name) {
            StandardNames.CSTRING -> {
                if (access.typeArguments.isNotEmpty()) return null
                ConeCStringType()
            }

            StandardNames.CPOINTER -> {
                val pointeeTypeRef = access.typeArguments.singleOrNull() as? CfirResolvedTypeRef ?: return null
                ConePointerType(pointeeTypeRef.coneType)
            }

            else -> return null
        }
        // 内建类型没有可写入 CfirResolvedNamedReference 的 classifier symbol；若保留
        // 普通查找留下的 error reference，限定符已经携带正确的内建类型仍会渲染为未解析。
        // 恢复为无诊断的名称引用，让后续 qualifier scope 统一提供静态 extend 成员。
        access.replaceCalleeReference(
            buildNamedReference {
                source = callee.source
                name = callee.name
            }
        )
        access.replaceConeTypeOrNull(builtinType)
        return access
    }

    /**
     * 将 body resolve 阶段的调用错误同步给 overload-by-lambda 上下文。
     *
     * 当 callee 已经是错误引用或选中候选未成功时，lambda body 规约需要知道当前候选含错误参数，
     * 以避免后续把错误候选当成可继续推断的正常候选。
     */
    private fun reportBodyResolutionErrorToOverloadByLambdaCandidate(
        reference: CfirReference,
        selectedCandidate: Candidate?,
    ) {
        if (reference is CfirErrorNamedReference || selectedCandidate?.isSuccessful == false) {
            components.context.reportOverloadByLambdaCandidateDiagnostic(ErrorTypeInArguments)
        }
    }

    /**
     * 收集一个访问表达式的全部候选，并标记哪些候选属于当前最佳候选集合。
     *
     * 该入口用于 IDE/分析 API 等需要展示完整 overload set 的场景；普通值访问无结果时，
     * 会额外尝试函数调用 kind 以覆盖函数名作为值的候选。
     */
    fun collectAllCandidates(
        qualifiedAccess: CfirQualifiedAccessExpression,
        name: Name,
        containingDeclarations: List<CfirDeclaration> = transformer.components.containingDeclarations,
        resolutionContext: ResolutionContext = transformer.resolutionContext,
        resolutionMode: ResolutionMode,
    ): List<OverloadCandidate> {
        val collector = AllCandidatesCollector(components, components.resolutionStageRunner)
        var result = collectCandidates(
            qualifiedAccess = qualifiedAccess,
            name = name,
            containingDeclarations = containingDeclarations,
            resolutionContext = resolutionContext,
            collector = collector,
            resolutionMode = resolutionMode,
        )

        if (result.candidates.isEmpty() && qualifiedAccess !is CfirFunctionCall) {
            val functionResult = collectCandidates(
                qualifiedAccess = qualifiedAccess,
                name = name,
                forceCallKind = CallKind.Function,
                containingDeclarations = containingDeclarations,
                resolutionContext = resolutionContext,
                collector = collector,
                resolutionMode = resolutionMode,
            )
            if (functionResult.candidates.isNotEmpty()) {
                result = functionResult
            }
        }

        val bestCandidateIdentities = result.candidates.mapTo(linkedSetOf()) { candidate ->
            candidate.lookupIdentity()
        }
        return collector.allCandidates.map { candidate ->
            OverloadCandidate(
                candidate,
                isInBestCandidates = candidate.lookupIdentity() in bestCandidateIdentities,
            )
        }
    }

    /**
     * 在外层调用候选的约束系统中解析 postponed callable reference 参数。
     *
     * 每个 callable reference atom 可能有多种候选选择；这里逐 atom 扩展约束系统快照，
     * 只有最终唯一组合成功时才把约束系统和表达式 callee reference 正式回写。
     */
    internal fun resolveCallableReferenceArguments(
        containingCallCandidate: Candidate,
        atoms: List<ConeResolvedCallableReferenceAtom>,
    ): CallableReferenceResolutionResult {
        /** 一条 callable reference 部分解析路径的约束系统快照与已选候选。 */
        data class PartialResolution(
            val storage: ConstraintStorage,
            val choices: List<CallableReferenceChoice>,
        )

        var partials = listOf(
            PartialResolution(
                storage = containingCallCandidate.system.currentStorage(),
                choices = emptyList(),
            )
        )

        /** 把唯一解析路径的约束与函数引用结果提交到外层候选。 */
        fun commitResolution(resolution: PartialResolution) {
            containingCallCandidate.system.replaceContentWith(resolution.storage)
            for (choice in resolution.choices) {
                containingCallCandidate.additionalCompletionVariables +=
                    choice.candidate.freshVariables.map { variable -> variable.typeConstructor }
                containingCallCandidate.additionalCompletionVariables +=
                    choice.candidate.additionalCompletionVariables
                choice.candidate.system.replaceContentWith(resolution.storage)
                choice.apply()
            }
        }

        for (atom in atoms) {
            /** 当前 atom 展开后形成的下一批部分解析路径。 */
            val nextPartials = mutableListOf<PartialResolution>()
            /** 没有兼容路径时，用于保留官方 `validCandidateTy` 分类的路径。 */
            val expectedTypeMismatchPartials = mutableListOf<PartialResolution>()
            for ((storage, choices1) in partials) {
                val choiceSet = callableReferenceChoices(atom, storage)
                for (choice in choiceSet.compatibleChoices) {
                    nextPartials += PartialResolution(
                        storage = choice.candidate.system.currentStorage(),
                        choices = choices1 + choice,
                    )
                }
                for (choice in choiceSet.expectedTypeMismatchChoices) {
                    expectedTypeMismatchPartials += PartialResolution(
                        storage = choice.candidate.system.currentStorage(),
                        choices = choices1 + choice,
                    )
                }
            }
            if (nextPartials.isEmpty()) {
                expectedTypeMismatchPartials.firstOrNull()?.let { mismatchResolution ->
                    commitResolution(mismatchResolution)
                    return CallableReferenceResolutionResult.TYPE_MISMATCH
                }
                if (atom.failureKind == null) {
                    atom.markNoMatchingFunctionReference(containingCallCandidate)
                }
                return CallableReferenceResolutionResult.FAILURE
            }
            partials = nextPartials
        }

        if (partials.size != 1) {
            if (atoms.any { atom -> atom.isPostponedBecauseOfAmbiguity }) {
                val choicesByAtom = atoms.associateWith { atom ->
                    partials
                        .asSequence()
                        .flatMap { partial -> partial.choices.asSequence() }
                        .filter { choice -> choice.atom === atom }
                        .distinctBy { choice -> choice.candidate }
                        .toList()
                }
                val ambiguousArgumentAtom = choicesByAtom.entries.firstOrNull { (_, choices) ->
                    choices.distinctResultingTypes().size > 1
                }
                if (ambiguousArgumentAtom != null) {
                    val choices = ambiguousArgumentAtom.value
                    val expectedFunctionType = ambiguousArgumentAtom.key.expectedType
                        ?.fullyExpandedType(session) as? ConeFunctionType
                    if (expectedFunctionType != null) {
                        /*
                         * 目标函数类型下仍有多个可行声明时，歧义属于函数引用本身。
                         * 只有 expected type 仍是待推断的普通类型（例如泛型 enum
                         * constructor 的 payload）时，多个结果函数类型才表示外层参数类型
                         * 无法确定，才使用 AMBIGUOUS_ARGUMENT_TYPE。
                         */
                        ambiguousArgumentAtom.key.markAmbiguousFunctionReference(choices)
                        return CallableReferenceResolutionResult.FAILURE
                    }
                    val representative = ambiguousArgumentAtom.value.firstOrNull()
                    if (representative != null) {
                        containingCallCandidate.system.replaceContentWith(representative.candidate.system.currentStorage())
                        containingCallCandidate.additionalCompletionVariables +=
                            representative.candidate.freshVariables.map { variable -> variable.typeConstructor }
                        containingCallCandidate.additionalCompletionVariables +=
                            representative.candidate.additionalCompletionVariables
                        representative.apply()
                        ambiguousArgumentAtom.key.commitResultingCallableReference()
                    }
                    ambiguousArgumentAtom.key.failureKind = CallableReferenceFailureKind.AMBIGUOUS_ARGUMENT_TYPE
                    return CallableReferenceResolutionResult.FAILURE
                }
                atoms.forEach { atom ->
                    val choices = choicesByAtom.getValue(atom)
                    atom.markAmbiguousFunctionReference(choices)
                }
                return CallableReferenceResolutionResult.FAILURE
            }

            atoms.forEach { atom -> atom.postponeBecauseOfAmbiguity() }
            return CallableReferenceResolutionResult.POSTPONED
        }

        val resolved = partials.single()
        commitResolution(resolved)
        return CallableReferenceResolutionResult.RESOLVED
    }

    /** 将 completion 后仍有多个匹配项的 callable reference 写回为专用歧义诊断。 */
    private fun ConeResolvedCallableReferenceAtom.markAmbiguousFunctionReference(
        choices: List<CallableReferenceChoice>,
    ) {
        val expression = expression as? CfirNamedAccessExpression
        val reference = expression?.calleeReference as? CfirNamedReference
        if (expression == null || reference == null || choices.isEmpty()) {
            markResolved()
            return
        }

        val diagnostic = ConeAmbiguousFunctionReferenceError(
            name = reference.name,
            candidatesWithErrors = choices.associate { choice -> choice.candidate to null },
        )
        resultingReference = buildErrorNamedReference {
            source = reference.source
            name = reference.name
            this.diagnostic = diagnostic
        }
        resultingTypeForCallableReference = ConeErrorType(diagnostic, delegatedType = expectedType)
        failureKind = CallableReferenceFailureKind.AMBIGUITY
        markResolved()
    }

    /**
     * 将目标函数类型下没有可用声明的 callable reference 物化为错误引用。
     *
     * Eager resolve 会同时把失败记到外层候选，使该候选退出 overload 集；但错误诊断
     * 的源码归属属于函数引用自身。必须在 postponed atom 上写回错误引用，completion
     * 和 checker 才能保留该锚点，而不会把它降级为外层 synthetic invoke 的失败。
     */
    private fun ConeResolvedCallableReferenceAtom.markNoMatchingFunctionReference(
        containingCallCandidate: Candidate,
    ) {
        val expression = expression as? CfirNamedAccessExpression
        val reference = expression?.calleeReference as? CfirNamedReference
        if (expression == null || reference == null) {
            failureKind = CallableReferenceFailureKind.NO_MATCH
            markResolved()
            return
        }

        val diagnostic = ConeNoMatchingFunctionReferenceError(reference.name, containingCallCandidate)
        resultingReference = buildErrorNamedReference {
            source = reference.source
            name = reference.name
            this.diagnostic = diagnostic
        }
        resultingTypeForCallableReference = ConeErrorType(diagnostic, delegatedType = expectedType)
        failureKind = CallableReferenceFailureKind.NO_MATCH
        markResolved()
        commitResultingCallableReference()
    }

    /**
     * 单个 callable reference atom 的候选选择结果。
     *
     * 该结构保存临时候选、表达式节点和结果函数类型，只有整组 callable reference 唯一成功后才会 apply。
     */
    private data class CallableReferenceChoice(
        /** 被解析的 callable reference atom。 */
        val atom: ConeResolvedCallableReferenceAtom,
        /** 对应的命名访问表达式。 */
        val expression: CfirNamedAccessExpression,
        /** 当前选择的候选。 */
        val candidate: Candidate,
        /** callable reference 解析后的函数类型。 */
        val resultingType: ConeCangJieType,
        /** 类型有效但不兼容时保存的上下文目标类型；兼容候选为 `null`。 */
        val expectedTypeMismatch: ConeCangJieType? = null,
    ) {
        /** 将 callable reference 候选正式写回表达式和 atom 状态。 */
        fun apply() {
            val reference = expression.calleeReference as? CfirNamedReference ?: return
            candidate.updateSourcesOfReceivers()
            atom.resultingReference = if (expectedTypeMismatch != null) {
                // 官方 `validCandidateTy` 已经确定声明目标；失败只属于该函数类型与上下文
                // 目标类型的关系。保留 resolved reference，避免把同一节点再派生为 unresolved。
                buildResolvedNamedReference {
                    source = reference.source
                    name = reference.name
                    resolvedSymbol = candidate.symbol
                }
            } else {
                CfirNamedReferenceWithCandidate(
                    reference.source,
                    reference.name,
                    candidate,
                )
            }
            atom.resultingTypeForCallableReference = resultingType
            atom.expectedTypeForCallableReferenceMismatch = expectedTypeMismatch
            atom.failureKind = null
            atom.markResolved()
        }
    }

    /** 一个函数引用在当前外层约束快照下的兼容候选与有效但不兼容候选。 */
    private data class CallableReferenceChoiceSet(
        val compatibleChoices: List<CallableReferenceChoice>,
        val expectedTypeMismatchChoices: List<CallableReferenceChoice>,
    )

    /**
     * 为一个 callable reference atom 枚举在当前约束系统快照下可成功的候选选择。
     *
     * expected type 会先按外层候选约束系统替换，再在该分支的 base system 上运行局部 tower resolve。
     * 普通 collector 只保留当前最佳 tower group，避免把被遮蔽或低优先级声明引入函数引用歧义。
     */
    private fun callableReferenceChoices(
        atom: ConeResolvedCallableReferenceAtom,
        baseSystem: ConstraintStorage,
    ): CallableReferenceChoiceSet {
        fun emptyChoiceSet(): CallableReferenceChoiceSet =
            CallableReferenceChoiceSet(emptyList(), emptyList())

        val expression = atom.expression as? CfirNamedAccessExpression ?: return emptyChoiceSet()
        val expectedType = atom.expectedTypeForCallableReference(baseSystem) ?: return emptyChoiceSet()
        val callInfo = expression.callableReferenceCallInfo(expectedType)
        val collector = CfirCandidateCollector(components, components.resolutionStageRunner)
        val resultCollector = towerResolver.runResolver(
            info = callInfo,
            context = transformer.resolutionContext,
            externalCollector = collector,
            candidateFactory = CandidateFactory(transformer.resolutionContext, baseSystem),
        )
        val (reducedCandidates, _) = reduceCandidates(resultCollector, callInfo)
        val functionCandidates = reducedCandidates.filter { candidate ->
            candidate.symbol.takeIf { it.isBound }?.cfir is CfirFunction
        }
        /*
         * 函数引用没有可用于推断泛型 class 限定符的值。即使 `test` 本身不是泛型函数，
         * 官方检查器也会拒绝裸泛型 class 上的 `A.test`。这里把它保留为 postponed atom
         * 的结构化失败；否则把候选中新建的 owner 类型变量导入外层调用后，会把限定符
         * 诊断错误地转换成外层调用上无关的 `UNABLE_TO_INFER_GENERIC_FUNC`。
         */
        if (functionCandidates.any { candidate -> candidate.hasBareGenericStaticCallableReferenceQualifier() }) {
            atom.failureKind = CallableReferenceFailureKind.GENERIC_TYPE_ARGUMENT_REQUIRED
            return emptyChoiceSet()
        }
        val hasExplicitTypeArguments = expression.typeArguments.isNotEmpty() || callInfo.hasExplicitTypeArguments
        val originalCandidates = if (hasExplicitTypeArguments) {
            functionCandidates
        } else {
            functionCandidates.filter { candidate ->
                val function = candidate.symbol.takeIf { it.isBound }?.cfir as? CfirFunction
                function?.typeParameters.isNullOrEmpty()
            }
        }
        if (!hasExplicitTypeArguments && originalCandidates.isEmpty() && functionCandidates.isNotEmpty()) {
            atom.markGenericTypeArgumentRequired()
            return emptyChoiceSet()
        }
        if (originalCandidates.isEmpty()) return emptyChoiceSet()

        val compatibleChoices = originalCandidates.mapNotNull { candidate ->
            val resultingType = candidate.currentFunctionReferenceType() ?: return@mapNotNull null
            CallableReferenceChoice(atom, expression, candidate, resultingType)
        }
        if (compatibleChoices.isNotEmpty()) {
            return CallableReferenceChoiceSet(compatibleChoices, emptyList())
        }
        val expectedTypeMismatchChoices = originalCandidates.mapNotNull { candidate ->
            val resultingType = candidate.currentFunctionReferenceTypeForExpectedTypeMismatch()
                ?: return@mapNotNull null
            CallableReferenceChoice(
                atom = atom,
                expression = expression,
                candidate = candidate,
                resultingType = resultingType,
                expectedTypeMismatch = expectedType,
            )
        }
        /*
         * 函数引用的目标类型只负责筛掉不兼容候选；多个候选仍然是引用歧义。
         * 官方 `ChkRefExpr` 在 `matched > 1` 时直接报告 `sema_ambiguous_func_ref`，
         * 不使用调用重载阶段的“最具体候选”规则。后者会把例如 `g(Base)` 与
         * `g(Sub)` 在目标 `(Sub) -> R` 下错误压成一个候选，导致外层调用误选函数。
         */
        return CallableReferenceChoiceSet(emptyList(), expectedTypeMismatchChoices)
    }

    /** 判断 callable reference 的静态成员是否由裸泛型类型限定符接收。 */
    private fun Candidate.hasBareGenericStaticCallableReferenceQualifier(): Boolean {
        val function = symbol.takeIf { it.isBound }?.cfir as? CfirFunction ?: return false
        if (!function.status.isStatic || callInfo.hasExplicitTypeArguments) return false
        val receiver = callInfo.explicitReceiver as? CfirQualifiedAccessExpression ?: return false
        if (receiver.typeArguments.isNotEmpty()) return false
        return receiver.staticQualifierOwnerTypeParameterSymbols().isNotEmpty()
    }

    /**
     * 完成函数引用候选并用约束系统最终 substitutor 构造对外函数类型。
     */
    private fun Candidate.currentFunctionReferenceType(): ConeCangJieType? {
        val rawResultingType = resultingTypeForCallableReference ?: return null
        if (!isSuccessful || system.hasContradiction) return null
        val resultingSubstitutor = system.currentStorage()
            .buildCurrentSubstitutor(session.typeContext, emptyMap())
            .asCone()
        return substituteExplicitTypeArgumentConstraints(
            resultingSubstitutor.substituteOrSelf(rawResultingType),
        )
    }

    /** 按类型系统相等性对 callable-reference 结果函数类型去重。 */
    private fun List<CallableReferenceChoice>.distinctResultingTypes(): List<ConeCangJieType> {
        val result = mutableListOf<ConeCangJieType>()
        for ((_, _, _, resultingType) in this) {
            if (result.none { type -> AbstractTypeChecker.equalTypes(session.typeContext, type, resultingType) }) {
                result += resultingType
            }
        }
        return result
    }

    /** 将只有泛型候选的裸函数引用写回为缺少显式类型实参。 */
    private fun ConeResolvedCallableReferenceAtom.markGenericTypeArgumentRequired() {
        val expression = expression as? CfirNamedAccessExpression ?: return
        val reference = expression.calleeReference as? CfirNamedReference ?: return
        val diagnostic = ConeSimpleDiagnostic(
            "generic function reference should be used with type argument",
            DiagnosticKind.GenericTypeWithoutTypeArgument,
        )
        resultingReference = buildErrorNamedReference {
            source = reference.source
            name = reference.name
            this.diagnostic = diagnostic
        }
        resultingTypeForCallableReference = ConeErrorType(diagnostic, delegatedType = expectedType)
        failureKind = CallableReferenceFailureKind.GENERIC_TYPE_ARGUMENT_REQUIRED
        markResolved()
        commitResultingCallableReference()
    }

    /** 失败候选已确定专用诊断时，将 atom 的局部结果提交到对应实参表达式。 */
    private fun ConeResolvedCallableReferenceAtom.commitResultingCallableReference() {
        val expression = expression as? CfirNamedAccessExpression ?: return
        resultingReference?.let(expression::replaceCalleeReference)
        resultingTypeForCallableReference?.let(expression::replaceConeTypeOrNull)
    }

    /**
     * 计算 callable reference 的当前 expected type。
     *
     * revised expected type 优先于原始 expected type，并会通过外层约束系统当前 substitutor 替换。
     */
    private fun ConeResolvedCallableReferenceAtom.expectedTypeForCallableReference(
        baseSystem: ConstraintStorage,
    ): ConeCangJieType? {
        val rawExpectedType = revisedExpectedType?.asCone() ?: expectedType ?: return null
        val substitutor = baseSystem
            .buildCurrentSubstitutor(session.typeContext, emptyMap())
            .asCone()
        return substitutor.substituteOrSelf(rawExpectedType)
    }

    /**
     * 为 callable reference 候选重跑构造 call info。
     *
     * callable reference 在这里按 named value access 处理，实参为空，expected type 作为解析模式传入。
     */
    private fun CfirNamedAccessExpression.callableReferenceCallInfo(
        expectedType: ConeCangJieType,
    ): CallInfo {
        val reference = calleeReference as? CfirNamedReference
        return CallInfo(
            callSite = this,
            callKind = CallKind.NamedValueAccess,
            name = reference?.name ?: Name.special("<callable-reference>"),
            explicitReceiver = explicitReceiver,
            arguments = emptyList(),
            isUsedAsGetClassReceiver = false,
            typeArguments = typeArguments,
            session = session,
            containingFile = components.file,
            containingDeclarations = components.containingDeclarations,
            resolutionMode = withExpectedType(expectedType),
        )
    }

    /**
     * 从 CFIR 访问表达式构造 [CallInfo] 并收集候选。
     *
     * call kind 可由调用节点、强制参数或 collection literal 外层上下文决定；
     * 该函数只负责构造解析输入，实际 tower resolve 与候选规约委托给另一个 overload。
     */
    private fun collectCandidates(
        qualifiedAccess: CfirQualifiedAccessExpression,
        name: Name,
        forceCallKind: CallKind? = null,
        isUsedAsGetClassReceiver: Boolean = false,
        origin: CfirFunctionCallOrigin = CfirFunctionCallOrigin.Regular,
        containingDeclarations: List<CfirDeclaration> = transformer.components.containingDeclarations,
        resolutionContext: ResolutionContext = transformer.resolutionContext,
        collector: CfirCandidateCollector? = null,
        callSite: CfirElement = qualifiedAccess,
        resolutionMode: ResolutionMode,
        collectionLiteralContext: CollectionLiteralOuterCandidateContext? = null,
    ): ResolutionResult {
        val info = buildCallInfo(
            qualifiedAccess = qualifiedAccess,
            name = name,
            forceCallKind = forceCallKind,
            isUsedAsGetClassReceiver = isUsedAsGetClassReceiver,
            origin = origin,
            containingDeclarations = containingDeclarations,
            callSite = callSite,
            resolutionMode = resolutionMode,
            collectionLiteralContext = collectionLiteralContext,
        )

        return collectCandidates(info = info, resolutionContext = resolutionContext, collector = collector)
    }

    /**
     * 为 tower discovery 与已发现候选的 expected-return 细化构造同一份调用信息。
     *
     * 两条路径必须共享实参、receiver、call kind 与外层 collection-literal 语境；否则 fresh
     * candidate 会在与原始名字查找不同的调用模型上执行 stages。
     */
    private fun buildCallInfo(
        qualifiedAccess: CfirQualifiedAccessExpression,
        name: Name,
        forceCallKind: CallKind? = null,
        isUsedAsGetClassReceiver: Boolean = false,
        origin: CfirFunctionCallOrigin = CfirFunctionCallOrigin.Regular,
        containingDeclarations: List<CfirDeclaration> = transformer.components.containingDeclarations,
        callSite: CfirElement = qualifiedAccess,
        resolutionMode: ResolutionMode,
        collectionLiteralContext: CollectionLiteralOuterCandidateContext? = null,
    ): CallInfo {
        val explicitReceiver = qualifiedAccess.explicitReceiver
        val arguments = (qualifiedAccess as? CfirFunctionCall)?.argumentList?.arguments ?: emptyList()
        val typeArguments = qualifiedAccess.typeArguments

        val callKind = when {
            forceCallKind != null -> forceCallKind
            collectionLiteralContext != null -> CallKind.Function
            qualifiedAccess is CfirFunctionCall -> CallKind.Function
            else -> CallKind.NamedValueAccess
        }

        return CallInfo(
            callSite = callSite,
            callKind = callKind,
            name = name,
            origin = origin,
            explicitReceiver = explicitReceiver,
            arguments = arguments,
            isUsedAsGetClassReceiver = isUsedAsGetClassReceiver,
            typeArguments = typeArguments,
            session = session,
            containingFile = components.file,
            containingDeclarations = containingDeclarations,
            resolutionMode = resolutionMode,
            containingCandidateForCollectionLiteral = collectionLiteralContext?.containingCandidate,
        )
    }

    /**
     * 运行 tower resolver 并规约候选集合。
     *
     * 规约顺序为 tower 收集、适用性分组、函数值 expected type 过滤、
     * overload-by-lambda 过滤，最终返回候选集合、适用性与转发诊断。
     */
    private fun collectCandidates(
        info: CallInfo,
        resolutionContext: ResolutionContext,
        collector: CfirCandidateCollector? = null,
    ): ResolutionResult {
        val resultCollector = towerResolver.runResolver(info, resolutionContext, collector)
        var (reducedCandidates, applicability) = reduceCandidates(resultCollector, info = info)
        reducedCandidates = reduceFunctionValueCandidatesByExpectedType(info, reducedCandidates)
        val callSite = info.callSite
        var result = ResolutionResult(
            info = info,
            applicability = applicability,
            candidates = reducedCandidates,
            forwardedDiagnostics = resultCollector.forwardedDiagnostics(),
            callableLookupOutcomes = resultCollector.excludedCallableLookupOutcomes(),
        )
        // 参数形态阶段尚未创建 fresh substitutor；不能继续读取推断返回类型、解析 lambda
        // body 或登记 expected-return 细化结果。这些步骤属于实参解析后的完整候选阶段。
        if (resolutionContext.candidateProcessingModeFor(info.callSite) == CandidateProcessingMode.ARGUMENT_SHAPE) return result
        if (callSite is CfirQualifiedAccessExpression) {
            result = result.reduceCandidatesByLambdaBody(callSite)
        }

        val expectedTypeRefinementDiscovery = buildExpectedTypeRefinementDiscovery(
            info = info,
            candidates = resultCollector.candidatesDiscoveredInBestGroup(),
        )
        val functionCall = info.callSite as? CfirFunctionCall
        if (functionCall != null && (info.callKind == CallKind.Function || info.callKind == CallKind.EnumConstructorCall)) {
            if (expectedTypeRefinementDiscovery.isEmpty()) {
                expectedTypeRefinementDiscoveries.remove(functionCall)
            } else {
                expectedTypeRefinementDiscoveries[functionCall] = expectedTypeRefinementDiscovery
            }
        }

        return result
    }

    /**
     * 把初次 tower 名字查找的词法候选集冻结成 expected-return 细化描述。
     *
     * 这里只读取已确定的声明类型，不为落选候选启动隐式返回类型计算；否则保存信息就会
     * 重入当前函数并发布伪递归错误。未确定的类型保留为空，由需要目标细化的调用走完整解析。
     */
    private fun buildExpectedTypeRefinementDiscovery(
        info: CallInfo,
        candidates: Collection<Candidate>,
    ): List<CfirCallableCandidateDiscovery> {
        if (info.callKind != CallKind.Function && info.callKind != CallKind.EnumConstructorCall) return emptyList()
        if (candidates.isEmpty()) return emptyList()
        // discovery 保存词法查找身份；实参和返回目标的适用性由重检时的 fresh candidate 决定。

        val discoveries = ArrayList<CfirCallableCandidateDiscovery>(candidates.size)
        for (candidate in candidates) {
            val symbol = candidate.symbol as? CfirCallableSymbol<*> ?: return emptyList()
            val declaration = symbol.cfir
            val returnType = if (
                declaration.returnTypeRef is CfirResolvedTypeRef && candidate.typeParameterSubstitutorOrNull != null &&
                (declaration is CfirFunction || declaration is CfirEnumConstructor)
            ) {
                // 只读声明实例化及 This 投影；discovery 不消费旧候选的 CS 或 invoke 依赖。
                candidate.substitutedReturnType().fullyExpandedType(session)
            } else {
                null
            }
            val deterministicReturnType = returnType?.takeIf {
                !it.hasUncertainExpectedTypeCompatibilityShape()
            }
            discoveries += CfirCallableCandidateDiscovery(
                symbol = symbol,
                dispatchReceiverExpression = candidate.dispatchReceiver?.expression,
                givenExtensionReceiverExpression = candidate.givenExtensionReceiver?.expression,
                explicitReceiverKind = candidate.explicitReceiverKind,
                originScope = candidate.originScope,
                accessibilityResult = candidate.discoveryAccessibilityResult,
                lookupProvenance = candidate.lookupProvenance,
                isFromCompanionObjectTypeScope = candidate.isFromCompanionObjectTypeScope,
                isFromOriginalTypeInPresenceOfSmartCast = candidate.isFromOriginalTypeInPresenceOfSmartCast,
                deterministicReturnType = deterministicReturnType,
            )
        }
        return discoveries.distinctBy { discovery -> discovery.refinementIdentityKey() }
    }

    /**
     * 同一声明可能同时经文件 scope 与 package scope 被发现；expected-return 细化按真实调用目标去重，
     * 但保留 receiver 身份与 smart-cast 来源不同的候选，因为它们携带不同的调用约束。
     */
    private fun CfirCallableCandidateDiscovery.refinementIdentityKey(): ExpectedTypeRefinementDiscoveryKey =
        ExpectedTypeRefinementDiscoveryKey(
            symbol = symbol,
            dispatchReceiverExpression = dispatchReceiverExpression,
            givenExtensionReceiverExpression = givenExtensionReceiverExpression,
            explicitReceiverKind = explicitReceiverKind,
            isFromCompanionObjectTypeScope = isFromCompanionObjectTypeScope,
            isFromOriginalTypeInPresenceOfSmartCast = isFromOriginalTypeInPresenceOfSmartCast,
        )

    /** expected-return discovery 的语义调用身份；origin scope 不参与同声明重复发现的区分。 */
    private data class ExpectedTypeRefinementDiscoveryKey(
        val symbol: CfirCallableSymbol<*>,
        val dispatchReceiverExpression: CfirExpression?,
        val givenExtensionReceiverExpression: CfirExpression?,
        val explicitReceiverKind: org.cangnova.cangjie.resolve.calls.tasks.ExplicitReceiverKind,
        val isFromCompanionObjectTypeScope: Boolean,
        val isFromOriginalTypeInPresenceOfSmartCast: Boolean,
    )

    /**
     * 将函数调用 callee 单独解析成值访问。
     *
     * `f(x)` 的 fallback 不能把 `x` 作为 `NamedValueAccess` 的实参收集，否则函数值变量
     * 会先得到 `TooManyArguments`，无法再进入函数值调用推断。
     */
    private fun buildCalleeValueAccess(
        functionCall: CfirFunctionCall,
        callee: CfirNamedReference,
    ): CfirNamedAccessExpression =
        buildNamedAccessExpression {
            source = functionCall.source
            calleeReference = buildNamedReference {
                source = callee.source
                name = callee.name
            }
            explicitReceiver = functionCall.explicitReceiver
            typeArguments.addAll(functionCall.typeArguments)
        }.also { access ->
            transformer.context.implicitTypeComputationScope?.registerDerivedElement(functionCall, access)
        }

    /**
     * 从已解析的 callee 值候选创建函数值调用候选。
     *
     * 这对齐 Kotlin FIR 的 common invoke receiver 结构：callee 值候选作为
     * [CallInfo.candidateForCommonInvokeReceiver] 保留，原始调用实参参与函数值候选的
     * 参数映射、约束完成和 completion 写回。
     */
    private fun collectCallableValueInvokeCandidates(
        functionCall: CfirFunctionCall,
        name: Name,
        valueAccess: CfirNamedAccessExpression,
        valueAccessResult: ResolutionResult,
    ): ResolutionResult? {
        val callableValueCandidates = valueAccessResult.candidates
            .filter { candidate -> candidate.isCallableValueCandidate() }
        if (callableValueCandidates.isEmpty()) return null

        val invokeInfo = valueAccessResult.info.copy(
            callKind = CallKind.Function,
            arguments = functionCall.argumentList.arguments,
            // 源码类型实参属于被调用的函数值表达式；函数类型 synthetic invoke
            // 自身没有声明类型参数，不能继承 receiver 的类型实参。
            typeArguments = emptyList(),
            name = name,
            implicitInvokeMode = ImplicitInvokeMode.Regular,
        )
        val candidateFactory = CandidateFactory(transformer.resolutionContext, invokeInfo)
        val invokeCandidates = callableValueCandidates.map { valueCandidate ->
            val valueDeclaration = valueCandidate.symbol.takeIf { it.isBound }?.cfir
                ?.takeIf { it is CfirVariable || it is CfirProperty }
                as? CfirCallableDeclaration
            val valueReceiver = buildNamedAccessExpressionCopy(valueAccess) {
                coneTypeOrNull = valueDeclaration?.returnTypeRef?.coneTypeOrNull
            }.also { receiver ->
                transformer.context.implicitTypeComputationScope?.registerDerivedElement(functionCall, receiver)
            }
            // common invoke 的内层值访问是独立选定产品，必须先完成自己的 receiver 来源。
            // 外层 D 是携带该 candidate 的非 leaf atom，外层更新不会代做内层更新。
            valueCandidate.updateSourcesOfReceivers()
            candidateFactory.createCallableValueInvokeCandidate(
                callInfo = invokeInfo.copy(candidateForCommonInvokeReceiver = valueCandidate),
                callableValueCandidate = valueCandidate,
                callableValueReceiver = valueReceiver,
            )
        }
        val (reducedCandidates, applicability) = reduceCandidateSet(
            candidates = invokeCandidates,
            info = invokeInfo,
            // synthetic invoke 候选由本入口即时创建，必须完整执行 visibility/type-argument/
            // argument-mapping/type-check stages，不能借 collector success 快路径跳过。
            collectorApplicability = CandidateApplicability.HIDDEN,
        )

        return ResolutionResult(
            info = invokeInfo,
            applicability = applicability,
            candidates = reducedCandidates,
            forwardedDiagnostics = valueAccessResult.forwardedDiagnostics,
        )
    }

    /**
     * 判断值访问候选是否可作为函数值调用。
     */
    private fun Candidate.isCallableValueCandidate(): Boolean {
        val declaration = symbol.takeIf { it.isBound }?.cfir
            ?.takeIf { it is CfirVariable || it is CfirProperty }
            as? CfirCallableDeclaration ?: return false
        val rawType = declaration.returnTypeRef.coneTypeOrNull ?: return false
        if (declaration is CfirVariable && isFreshLambdaValueParameterCallableCandidate(declaration, rawType)) return true
        return when (val type = rawType.fullyExpandedType(session)) {
            is ConeFunctionType -> true
            is ConeErrorType -> type.delegatedType?.fullyExpandedType(session) is ConeFunctionType
            else -> false
        }
    }

    /**
     * PCLA 中无上下文 lambda 形参可通过调用语法反推为函数值。
     *
     * 这里只承认当前候选约束系统中的 fresh 变量；声明类型参数或普通未解析类型不能
     * 通过该入口伪装成函数类型，仍交给常规调用诊断处理。
     */
    private fun Candidate.isFreshLambdaValueParameterCallableCandidate(
        variable: CfirVariable,
        type: ConeCangJieType,
    ): Boolean {
        if (components.context.inferenceSession !is CfirPCLAInferenceSession) return false
        if (variable !is CfirValueParameter) return false
        val variableType = type as? ConeTypeVariableType ?: return false
        if (variableType.typeConstructor.originalTypeParameter != null) return false
        return variableType.typeConstructor in system.currentStorage().allTypeVariables
    }

    /**
     * 按仓颉官方 `SyntaxFilterCandidates` 的 lambda 形状规则预筛选候选。
     *
     * 该规则不只适用于 trailing closure：普通括号中的 lambda 也要求对应形参是
     * 函数类型、`Any` 或尚未定型的泛型。若候选集中存在至少一个形状可接受的候选，
     * 形状不可能匹配的候选必须在 most-specific 之前移除。否则像
     * `this({ => cond })` 同时面对 `() -> Bool` 与 `Bool` 构造器时，后者会因为
     * lambda 仍处于 postponed 状态而伪装成成功候选，最终错误地产生构造器歧义。
     * 当所有候选都不满足形状时保留原集合，让参数检查阶段负责产生完整诊断。
     */
    private fun reduceLambdaCandidatesByParameterType(
        info: CallInfo,
        candidates: Set<Candidate>,
    ): Set<Candidate> {
        if (candidates.size <= 1) return candidates
        if (candidates.any { candidate -> !candidate.argumentMappingInitialized }) return candidates

        if (info.hasTrailingLambdaArgument()) {
            val matchingCandidates = candidates.filterTo(linkedSetOf()) { candidate ->
                candidate.declaredParametersForMapping()
                    .lastOrNull()
                    ?.returnTypeRef
                    ?.coneTypeOrNull
                    ?.let(candidate.substitutor::substituteOrSelf)
                    ?.fullyExpandedType(session) is ConeFunctionType
            }
            return matchingCandidates.ifEmpty { candidates }
        }

        val matchingCandidates = candidates.filterTo(linkedSetOf()) { candidate ->
            candidate.arguments.all { argument ->
                val lambda = (argument.expression as? CfirNamedArgumentExpression)?.expression
                    ?: argument.expression
                if (lambda !is CfirAnonymousFunctionExpression) return@all true

                val parameter = candidate.argumentMapping[argument] ?: return@all true
                val parameterType = candidate.substitutor
                    .substituteOrSelf(parameter.returnTypeRef.coneType)
                    .fullyExpandedType(session)
                parameterType.isPotentialLambdaParameterType(session)
            }
        }
        return matchingCandidates.ifEmpty { candidates }
    }

    /** 判断调用信息中是否包含尾随 lambda 实参。 */
    private fun CallInfo.hasTrailingLambdaArgument(): Boolean {
        return (callSite as? CfirFunctionCall)?.hasTrailingLambda == true ||
                arguments.any { argument ->
                    (argument as? CfirAnonymousFunctionExpression)?.isTrailingLambda == true
                }
    }

    /** 判断形参类型是否仍可能承接 lambda 实参。 */
    private fun ConeCangJieType.isPotentialLambdaParameterType(session: CfirSession): Boolean {
        val expanded = fullyExpandedType(session)
        if (expanded is ConeFunctionType || expanded is ConeTypeParameterType || expanded is ConeErrorType) {
            return true
        }
        if (expanded === ConeAnyType) return true
        return when (expanded) {
            is ConeClassLikeType -> expanded.classId == StdlibClassIds.Any ||
                    expanded.classId == StdlibClassIds.Option &&
                    expanded.typeArguments.singleOrNull()?.type?.isPotentialLambdaParameterType(session) == true

            is ConeEnumType -> expanded.classId == StdlibClassIds.Option &&
                    expanded.typeArguments.singleOrNull()?.type?.isPotentialLambdaParameterType(session) == true

            else -> false
        }
    }

    /**
     * 有目标函数类型时，函数名作为值的重载引用按完整函数类型过滤。
     *
     * 官方 Sema 在 `ChkRefExpr` 中会把目标类型传给 `CollectValidFuncTys`，
     * 只有候选函数类型可作为目标函数类型的子类型时才保留；没有目标类型时才继续报告歧义。
     */
    private fun reduceFunctionValueCandidatesByExpectedType(
        info: CallInfo,
        candidates: Set<Candidate>,
    ): Set<Candidate> {
        if (transformer.resolutionContext.candidateProcessingModeFor(info.callSite) == CandidateProcessingMode.ARGUMENT_SHAPE) {
            return candidates
        }
        if (candidates.size <= 1 || info.callKind != CallKind.NamedValueAccess) return candidates
        val expectedFunctionType = info.resolutionMode.expectedType
            ?.fullyExpandedType() as? ConeFunctionType ?: return candidates

        val functionCandidates = candidates.filter { candidate ->
            candidate.symbol.takeIf { it.isBound }?.cfir is CfirFunction
        }
        if (functionCandidates.size != candidates.size) return candidates
        val expression = info.callSite as? CfirNamedAccessExpression ?: return candidates

        val matchingCandidates = functionCandidates.filterTo(linkedSetOf()) { candidate ->
            candidate.completedFunctionReferenceType(expression, expectedFunctionType) != null
        }
        return when (matchingCandidates.size) {
            0 -> candidates
            1 -> matchingCandidates
            else -> matchingCandidates
        }
    }

    /**
     * 将函数值 overload set 在完整目标类型下归类为成功、类型不匹配、无匹配或函数引用歧义。
     *
     * 官方 `ChkRefExpr` 对任意目标类型执行 `IsSubtype(fdTy, target)`，而不只处理函数目标类型。
     * 因此 `let x: Int32 = f` 也必须保留有效函数类型并报告类型不匹配，不能因候选约束已经
     * 事务回滚而退化成未解析引用。含未固定类型变量的目标仍由 postponed completion 处理。
     */
    private fun functionReferenceTargetDiagnostic(
        info: CallInfo,
        candidates: Collection<Candidate>,
    ): ConeDiagnostic? {
        if (info.callKind != CallKind.NamedValueAccess || candidates.isEmpty()) return null
        val expectedType = info.resolutionMode.expectedType?.fullyExpandedType() ?: return null
        if (expectedType is ConeErrorType || expectedType.contains { type -> type is ConeTypeVariableType }) return null
        if (candidates.any { candidate -> candidate.symbol.takeIf { it.isBound }?.cfir !is CfirFunction }) return null
        val expression = info.callSite as? CfirNamedAccessExpression ?: return null
        val expectedFunctionType = expectedType as? ConeFunctionType

        val hasExplicitTypeArguments = info.hasExplicitTypeArguments
        val genericCandidatesIgnored = !hasExplicitTypeArguments && candidates.any { candidate ->
            val function = candidate.symbol.takeIf { it.isBound }?.cfir as? CfirFunction
            function?.typeParameters?.isNotEmpty() == true
        }
        val matchingCandidates = candidates.filter { candidate ->
            val function = candidate.symbol.takeIf { it.isBound }?.cfir as? CfirFunction
            if (!hasExplicitTypeArguments && function?.typeParameters?.isNotEmpty() == true) {
                return@filter false
            }
            if (expectedFunctionType != null) {
                candidate.completedFunctionReferenceType(expression, expectedFunctionType) != null
            } else {
                candidate.functionReferenceTypeForDiagnostic()?.let { functionType ->
                    AbstractTypeChecker.isSubtypeOf(session.typeContext, functionType, expectedType)
                } == true
            }
        }
        val validCandidateType = candidates.asSequence()
            .filter { candidate ->
                val function = candidate.symbol.takeIf { it.isBound }?.cfir as? CfirFunction
                hasExplicitTypeArguments || function?.typeParameters?.isNullOrEmpty() == true
            }
            .mapNotNull { candidate -> candidate.functionReferenceTypeForDiagnostic() }
            .firstOrNull()
        return when (matchingCandidates.size) {
            0 -> if (genericCandidatesIgnored) {
                ConeGenericFunctionReferenceWithoutTypeArgumentsError(info.name)
            } else if (validCandidateType != null) {
                // 官方 ChkRefExpr 会保留一个可确定的函数声明类型，并把它与目标
                // 类型的冲突报告为 mismatched_types，而不是把“声明存在但类型不兼容”
                // 误归类为 no_match_function_declaration_for_ref。
                ConeTypeMismatchError(expectedType, validCandidateType)
            } else {
                ConeNoMatchingFunctionReferenceError(info.name)
            }
            1 -> null
            else -> ConeAmbiguousFunctionReferenceError(
                name = info.name,
                candidatesWithErrors = matchingCandidates.associateWith { null },
            )
        }
    }

    /**
     * 在已确定的目标函数类型下独立完成一个函数值候选，并返回完成后的函数类型。
     *
     * 该探测只服务于普通 named-value access 的最终重载规约：目标类型不含外层待固定变量，
     * 因而可以在隔离的候选约束系统中完成泛型函数实例化。postponed callable-reference
     * 实参使用外层调用的分支约束系统，不经过此入口，避免提前固定外层类型变量。
     * 隔离候选上的可见性、receiver 等解析诊断不参与函数类型兼容性；本入口只依据参数形状、
     * resulting type、约束一致性和最终函数类型子类型关系作出判断，原候选继续拥有并报告这些错误。
     */
    private fun Candidate.completedFunctionReferenceType(
        expression: CfirNamedAccessExpression,
        expectedFunctionType: ConeFunctionType,
    ): ConeCangJieType? {
        if (!hasCompatibleCallableReferenceParameterShape(expectedFunctionType, session.typeContext)) return null

        val callInfo = expression.callableReferenceCallInfo(expectedFunctionType)
        val probeCandidate = CandidateFactory(transformer.resolutionContext, callInfo)
            .createCallableReferenceCandidate(callInfo, this)
        components.resolutionStageRunner.fullyProcessCandidate(
            probeCandidate,
            transformer.resolutionContext,
        )
        val rawResultingType = probeCandidate.resultingTypeForCallableReference ?: return null
        if (probeCandidate.system.hasContradiction) return null

        components.callCompleter.runCompletionForCall(
            candidate = probeCandidate,
            completionMode = ConstraintSystemCompletionMode.FULL,
            call = expression,
            initialType = rawResultingType,
        )
        if (probeCandidate.system.hasContradiction) return null

        val resultingType = probeCandidate.system.currentStorage()
            .buildAbstractResultingSubstitutor(session.typeContext)
            .asCone()
            .substituteOrSelf(rawResultingType)
        return resultingType.takeIf { type ->
            AbstractTypeChecker.isSubtypeOfForFunctionReference(
                session.typeContext,
                type,
                expectedFunctionType,
            )
        }
    }

    /**
     * 返回类型不兼容时仍保留声明本身的函数类型，供 ChkRefExpr 风格的类型不匹配诊断使用。
     *
     * 该读取只消费 callable-reference stage 已经构造的结果类型，不重新运行候选阶段，
     * 因而不会把 expected type 冲突再次转换成 `InapplicableCandidate`。
     */
    private fun Candidate.functionReferenceTypeForDiagnostic(): ConeCangJieType? {
        val rawResultingType = resultingTypeForCallableReference ?: return null
        val resultingSubstitutor = system.currentStorage()
            .buildCurrentSubstitutor(session.typeContext, emptyMap())
            .asCone()
        return substituteExplicitTypeArgumentConstraints(
            resultingSubstitutor.substituteOrSelf(rawResultingType),
        )
    }

    /**
     * 提取“函数类型有效、仅目标类型不兼容”的候选结果。
     *
     * 约束添加必须已经事务回滚，因此这里不会把失败的目标类型约束导入外层系统；
     * 其它可见性、receiver、参数形状或返回类型错误仍会拒绝该候选。
     */
    private fun Candidate.currentFunctionReferenceTypeForExpectedTypeMismatch(): ConeCangJieType? {
        val rawResultingType = resultingTypeForCallableReference ?: return null
        if (system.hasContradiction) return null
        val unsuccessfulDiagnostics = diagnostics.filterNot { diagnostic ->
            diagnostic.isSuccess
        }
        if (unsuccessfulDiagnostics.isEmpty() ||
            unsuccessfulDiagnostics.any { diagnostic ->
                diagnostic !== InapplicableCandidateByCallableReferenceExpectedType
            }
        ) return null
        val resultingSubstitutor = system.currentStorage()
            .buildCurrentSubstitutor(session.typeContext, emptyMap())
            .asCone()
        return substituteExplicitTypeArgumentConstraints(
            resultingSubstitutor.substituteOrSelf(rawResultingType),
        )
    }

    /**
     * 对 tower collector 的最佳候选进行完整 stage 处理和最具体候选规约。
     *
     * 带 expected type 的独立函数值保留同组完整 discovery 供函数类型选择；无 expected type
     * 默认先按 accessibility 过滤，并由 static qualifier 专用策略决定是否保留可见性前的歧义集合。
     * 其他路径继续按适用性、尾随 lambda、expected return type 和 fresh receiver 规则逐步收窄。
     */
    private fun reduceCandidates(
        collector: CfirCandidateCollector,
        info: CallInfo,
        resolutionContext: ResolutionContext = transformer.resolutionContext,
    ): Pair<Set<Candidate>, CandidateApplicability> {
        val discoveredFunctionValueCandidates = collector.functionValueCandidates()
        val functionValueCandidates = when {
            !info.isStandaloneFunctionValueAccess() -> discoveredFunctionValueCandidates
            else -> {
                val accessibleFunctionValueCandidates = discoveredFunctionValueCandidates.filter { candidate ->
                    candidate.isSuccessful
                }
                val preVisibilityStaticQualifierOverloadSet =
                    info.preVisibilityStaticQualifierOverloadSet(discoveredFunctionValueCandidates)
                val selectableFunctionValueCandidates =
                    preVisibilityStaticQualifierOverloadSet ?: accessibleFunctionValueCandidates
                when {
                    info.resolutionMode.expectedType != null ->
                        discoveredFunctionValueCandidates

                    info.hasExplicitTypeArguments ->
                        // 显式类型实参不会把函数名值引用变成普通调用。官方 ChkRefExpr
                        // 仍保留同一 tower group 中的全部函数目标；其中某个泛型目标的
                        // 约束失败不能提前抹掉另一个目标，否则 `foo<T>` 会从真实歧义
                        // 错误地退化成唯一成功引用。调用路径仍通过普通 candidate
                        // applicability 规约，不受此函数值引用集合影响。
                        discoveredFunctionValueCandidates

                    else -> {
                        val nonGenericCandidates = selectableFunctionValueCandidates.filter { candidate ->
                            val function = candidate.symbol.takeIf { it.isBound }?.cfir as? CfirFunction
                            function?.typeParameters.isNullOrEmpty()
                        }
                        nonGenericCandidates.ifEmpty { selectableFunctionValueCandidates }
                    }
                }
            }
        }
        val bestCandidates = collector.bestCandidates()
        val upperBoundCandidates = if (info.callKind == CallKind.NamedValueAccess && info.hasUpperBoundMemberReceiver()) {
            collector.candidatesDiscoveredInBestGroup()
        } else {
            emptyList()
        }
        val upperBoundFunctionCount = upperBoundCandidates.count { candidate ->
            candidate.symbol.takeIf { it.isBound }?.cfir is CfirFunction
        }
        // 上界成员种类冲突属于名称发现阶段；expected type 不能先排掉函数而留下同名属性。
        val preserveUpperBoundMemberKinds = upperBoundFunctionCount in 1 until upperBoundCandidates.size
        val bestFunctionCandidateCount = bestCandidates.count { candidate ->
            candidate.symbol.takeIf { it.isBound }?.cfir is CfirFunction
        }
        val hasStandaloneFunctionValueTarget =
            info.isStandaloneFunctionValueAccess() && info.resolutionMode.expectedType != null &&
                    !info.hasUpperBoundMemberReceiver()
        val preserveFunctionValueOverloadSet =
            info.callKind == CallKind.NamedValueAccess &&
                    functionValueCandidates.isNotEmpty() &&
                    bestCandidates.isNotEmpty() &&
                    collector.functionValueCandidatesGroup() == collector.bestGroup &&
                    (
                            hasStandaloneFunctionValueTarget ||
                                    (functionValueCandidates.size > 1 && bestFunctionCandidateCount == bestCandidates.size)
                            )
        // 官方 FilterAndGetTargetsOfObjAccess 在无目标类型时按名称查找顺序取首个可访问声明；
        // 只有纯函数集合才进入函数引用歧义。带目标类型则使用 ma.targets 的函数集合，
        // 即使同名属性类型与目标相同，也不能把函数引用改选成属性。
        val hasMixedStandaloneValueCandidates = info.isStandaloneFunctionValueAccess() &&
                info.resolutionMode.expectedType == null &&
                !info.hasUpperBoundMemberReceiver() &&
                bestFunctionCandidateCount in 1 until bestCandidates.size
        val namedValueCandidates = when {
            preserveUpperBoundMemberKinds -> upperBoundCandidates
            preserveFunctionValueOverloadSet -> functionValueCandidates
            hasMixedStandaloneValueCandidates -> bestCandidates.take(1)
            else -> bestCandidates
        }
        val overloadCandidates = when (info.callKind) {
            CallKind.Function -> collector.candidatesDiscoveredInBestGroup()
            else -> namedValueCandidates
        }
        val preserveNamedValueCandidateSet = preserveUpperBoundMemberKinds || preserveFunctionValueOverloadSet

        return reduceCandidateSet(
            candidates = namedValueCandidates,
            overloadCandidates = overloadCandidates,
            collectorApplicability = if (preserveNamedValueCandidateSet) {
                CandidateApplicability.RESOLVED
            } else {
                collector.currentApplicability
            },
            info = info,
            preserveNamedValueCandidateSet = preserveNamedValueCandidateSet,
            resolutionContext = resolutionContext,
        )
    }

    /**
     * 对已经构造好的候选集合执行统一 stage 处理和最具体规约。
     */
    private fun reduceCandidateSet(
        candidates: Collection<Candidate>,
        info: CallInfo,
        collectorApplicability: CandidateApplicability,
        overloadCandidates: Collection<Candidate> = candidates,
        preserveNamedValueCandidateSet: Boolean = false,
        resolutionContext: ResolutionContext = transformer.resolutionContext,
    ): Pair<Set<Candidate>, CandidateApplicability> {
        val returnTypeReduction = reduceInvalidReturnTypeOverloads(
            selectedCandidates = candidates,
            overloadCandidates = overloadCandidates,
            info = info,
            collectorApplicability = collectorApplicability,
        )
        return reduceCollectedCandidates(
            candidates = returnTypeReduction.candidates,
            collectorApplicability = returnTypeReduction.collectorApplicability,
            isCandidateSuccessful = Candidate::isSuccessful,
            candidateApplicability = Candidate::lowestApplicability,
            fullyProcessCandidate = { candidate ->
                components.resolutionStageRunner.fullyProcessCandidate(candidate, resolutionContext)
            },
            chooseMostSpecific = { candidates ->
                if (resolutionContext.candidateProcessingModeFor(info.callSite) == CandidateProcessingMode.ARGUMENT_SHAPE) {
                    return@reduceCollectedCandidates candidates
                }
                if (preserveNamedValueCandidateSet) {
                    return@reduceCollectedCandidates candidates
                }
                val arityFilteredCandidates = reduceCandidatesByArgumentCount(info, candidates)
                val syntaxFilteredCandidates =
                    reduceLambdaCandidatesByParameterType(info, arityFilteredCandidates)
                val expectedTypeFilteredCandidates =
                    reduceCandidatesByExpectedReturnType(info, syntaxFilteredCandidates)
                val callSite = info.callSite as? CfirFunctionCall
                if (callSite != null) {
                    reduceArityOnlyErrorCandidates(callSite, expectedTypeFilteredCandidates)?.let {
                        return@reduceCollectedCandidates it
                    }
                }
                reduceFreshTypeVariableReceiverCandidates(expectedTypeFilteredCandidates)?.let {
                    return@reduceCollectedCandidates it
                }
                reduceConstructorCandidatesByOwnerTypeInference(
                    candidates = expectedTypeFilteredCandidates,
                    hasExplicitTypeArguments = info.hasExplicitTypeArguments,
                )?.let {
                    return@reduceCollectedCandidates it
                }
                // 官方对多个合法 enum constructor 不执行普通函数的 most-specific 规约。
                // payload 必须留在各候选分支中按 expected type 检查，否则会提前提交某个
                // owner，并错误丢失泛型/非泛型 constructor 之间的真实歧义。
                if (info.resolutionMode.expectedType == null &&
                    expectedTypeFilteredCandidates.size > 1 &&
                    expectedTypeFilteredCandidates.all { candidate ->
                        candidate.symbol.takeIf { it.isBound }?.cfir is CfirEnumConstructor
                    }
                ) {
                    return@reduceCollectedCandidates expectedTypeFilteredCandidates
                }
                expectedTypeFilteredCandidates.singleOrNull()?.let(::setOf)
                    ?: conflictResolver.chooseMaximallySpecificCandidates(expectedTypeFilteredCandidates)
            },
        )
    }

    /**
     * 在候选适用性规约前排除返回类型已经失效的 overload。
     *
     * 单候选保留函数体根错误，不制造调用级级联；多候选中若仍有合法返回类型，只让合法候选
     * 继续参与规约；若所有候选均失效，则附加结构化诊断并强制进入不可适用分组。
     */
    private fun reduceInvalidReturnTypeOverloads(
        selectedCandidates: Collection<Candidate>,
        overloadCandidates: Collection<Candidate>,
        info: CallInfo,
        collectorApplicability: CandidateApplicability,
    ): InvalidReturnTypeOverloadReduction {
        if (info.callKind != CallKind.Function) {
            return InvalidReturnTypeOverloadReduction(selectedCandidates, collectorApplicability)
        }
        /*
         * 同一声明可能通过文件 scope 与包 scope 各发现一次，并形成不同的 candidate
         * 快照；它们不是语言级 overload。官方在返回类型候选检查前按 Decl 去重，因此
         * 此处只用唯一 symbol 数量判断“多声明 overload”，但保留原候选集合给后续
         * applicability 与 most-specific 规约，避免改变其它候选选择语义。
         */
        val overloadDeclarationCount = overloadCandidates
            .mapTo(linkedSetOf()) { candidate -> candidate.symbol }
            .size
        if (overloadDeclarationCount <= 1) {
            return InvalidReturnTypeOverloadReduction(selectedCandidates, collectorApplicability)
        }
        val functions = overloadCandidates.map { candidate ->
            candidate to (candidate.symbol.takeIf { it.isBound }?.cfir as? CfirFunction
                ?: return InvalidReturnTypeOverloadReduction(selectedCandidates, collectorApplicability))
        }
        val candidatesWithResolvedReturnTypes = functions.map { (candidate, function) ->
            candidate to (function.returnTypeRef as? CfirResolvedTypeRef)?.coneType
        }
        if (candidatesWithResolvedReturnTypes.any { (_, returnType) -> returnType == null }) {
            return InvalidReturnTypeOverloadReduction(selectedCandidates, collectorApplicability)
        }
        val validCandidates = candidatesWithResolvedReturnTypes
            .filterTo(linkedSetOf()) { (_, returnType) -> returnType !is ConeErrorType }
            .mapTo(linkedSetOf()) { (candidate, _) -> candidate }
        if (validCandidates.size == overloadCandidates.size) {
            return InvalidReturnTypeOverloadReduction(selectedCandidates, collectorApplicability)
        }
        if (validCandidates.isNotEmpty()) {
            return InvalidReturnTypeOverloadReduction(validCandidates, CandidateApplicability.HIDDEN)
        }

        selectedCandidates.forEach { candidate -> candidate.addDiagnostic(InvalidCallableReturnTypeInOverloadSet) }
        return InvalidReturnTypeOverloadReduction(selectedCandidates, CandidateApplicability.INAPPLICABLE)
    }

    /** 错误返回类型 overload 规约后的候选集合与 collector 适用性。 */
    private data class InvalidReturnTypeOverloadReduction(
        val candidates: Collection<Candidate>,
        val collectorApplicability: CandidateApplicability,
    )

    /**
     * 按仓颉 callable 参数数量形状预筛选 overload 候选。
     *
     * 官方 `FuncDeclsGroupByFixedPositionalArity` 会在最终候选比较前优先保留
     * 能接受当前实参数量的声明。这里同时考虑默认参数和仓颉 Array 变参；若没有
     * 任何候选满足数量范围，则保留原集合，让参数映射阶段产生真实 arity 诊断。
     */
    private fun reduceCandidatesByArgumentCount(
        info: CallInfo,
        candidates: Set<Candidate>,
    ): Set<Candidate> {
        if (candidates.size <= 1 || info.callKind != CallKind.Function) return candidates
        val argumentCount = info.arguments.size
        val matchingCandidates = candidates.filterTo(linkedSetOf()) { candidate ->
            val parameters = candidate.declaredParametersForMapping()
            val declaration = candidate.symbol.takeIf { it.isBound }?.cfir
            if (declaration is CfirVariable || declaration is CfirProperty) {
                return@filterTo argumentCount == parameters.size
            }

            val variadicParameter = candidate.cangjieVariadicParameterForMapping(parameters)
            val defaultParameterStates = candidate.defaultParameterStates(parameters)
            val requiredCount = parameters.count { parameter ->
                parameter != variadicParameter && !defaultParameterStates.hasDefaultValue(parameter)
            }
            argumentCount >= requiredCount &&
                    (variadicParameter != null || argumentCount <= parameters.size)
        }
        return matchingCandidates.ifEmpty { candidates }
    }

    /**
     * 仓颉 check-mode 会让表达式目标类型参与重载选择。这里在候选已经完成参数适用性检查后，
     * 用候选返回类型过滤 expected type 不可能满足的重载，避免后续 completion 才发现返回类型不匹配。
     */
    private fun reduceCandidatesByExpectedReturnType(
        info: CallInfo,
        candidates: Set<Candidate>,
    ): Set<Candidate> {
        if (info.resolutionMode.isOperatorOperandInference) return candidates
        if (candidates.size <= 1) return candidates
        val expectedType = info.resolutionMode.expectedType?.fullyExpandedType() ?: return candidates
        val matchingCandidates = candidates.filterTo(linkedSetOf()) { candidate ->
            val candidateReturnType = components.initialTypeOfCandidate(candidate).fullyExpandedType()
            AbstractTypeChecker.isSubtypeOf(session.typeContext, candidateReturnType, expectedType)
        }
        return matchingCandidates.ifEmpty { candidates }
    }

    /**
     * fresh lambda receiver 的成员访问对应官方 `TryInitializeBaseSum` / `FilterSumUpperbound`。
     *
     * 当 receiver 仍是 lambda 参数 placeholder 时，多个 owner 声明只是在为同一个
     * callable shape 提供接收者类型约束；若参数检查后所有候选的可调用签名完全等价，
     * 该集合不应退化为普通重载歧义。签名不等价时保留收窄后的集合，不能用普通重载的
     * 数值偏好猜测尚未确定的接收者类型；后续源码约束才能决定 owner 与成员签名。
     */
    private fun reduceFreshTypeVariableReceiverCandidates(candidates: Set<Candidate>): Set<Candidate>? {
        if (candidates.size <= 1) return null

        val receiverTypeConstructor = candidates.first().freshTypeVariableReceiverConstructor() ?: return null
        if (candidates.any { it.freshTypeVariableReceiverConstructor() != receiverTypeConstructor }) return null
        if (candidates.any { !it.isSuccessful }) return null

        val receiverExpression = candidates.first().freshTypeVariableReceiverExpression() ?: return null
        val knownConstraintFilteredCandidates =
            reduceFreshReceiverCandidatesByKnownConstraints(candidates, receiverTypeConstructor, receiverExpression)
                ?: candidates
        val ownerFilteredCandidates =
            reduceFreshReceiverCandidatesByOwnerSum(knownConstraintFilteredCandidates, receiverTypeConstructor)
                ?: knownConstraintFilteredCandidates

        val shapes = ownerFilteredCandidates.map { candidate ->
            candidate.freshReceiverCallableShape() ?: return null
        }
        val firstShape = shapes.first()
        if (shapes.drop(1).all { it.isEquivalentTo(firstShape) }) {
            firstShape.candidate.freshReceiverConstraintToDrop = if (ownerFilteredCandidates.size > 1) {
                FreshReceiverConstraintToDrop(
                    receiverTypeConstructor = receiverTypeConstructor,
                    receiverExpression = receiverExpression,
                )
            } else null
            return setOf(firstShape.candidate)
        }

        return ownerFilteredCandidates
    }

    /**
     * 使用同一 fresh receiver 已有的非当前 receiver 约束过滤 owner 候选。
     *
     * 例如 `getB19(x); x.foo19(y)` 中 `getB19(x)` 已产生 `x <: B19`，
     * 因此 `foo19` 的 owner 只能保留 `B19` 可作为子类型的候选 owner。
     *
     * 推不出声明 owner 的候选（内建原始类型操作符签名没有声明 owner）同样淘汰：官方对
     * fresh receiver 的成员/操作符查找按**声明**候选播种 sum，`{a => !-a}` 正是靠它把
     * 一元 `-` 的 19 个候选收窄到唯一声明者 A 并定型 `a := A`。
     */
    private fun reduceFreshReceiverCandidatesByKnownConstraints(
        candidates: Set<Candidate>,
        receiverTypeConstructor: TypeConstructorMarker,
        receiverExpression: CfirExpression,
    ): Set<Candidate>? {
        val knownBounds = components.context.inferenceSession.knownBoundsForFreshReceiver(receiverTypeConstructor)
        val filtered = candidates.filterTo(linkedSetOf()) { candidate ->
            val ownerType = candidate.freshReceiverExpectedOwnerType() ?: return@filterTo false
            candidate.isFreshReceiverOwnerCompatibleWithKnownConstraints(
                receiverTypeConstructor,
                receiverExpression,
                ownerType,
                knownBounds,
            )
        }
        return filtered.takeIf { it.isNotEmpty() && it.size < candidates.size }
    }

    /**
     * 使用 PCLA 会话维护的 owner 候选集合过滤 fresh receiver 候选。
     *
     * 该集合对应官方 `SynLamExpr` 的成员语法候选交集；集合尚未收窄到单个 owner 时，
     * resolver 仍可选择等价签名代表，但稍后会丢弃该代表候选的 receiver 约束。
     */
    private fun reduceFreshReceiverCandidatesByOwnerSum(
        candidates: Set<Candidate>,
        receiverTypeConstructor: TypeConstructorMarker,
    ): Set<Candidate>? {
        val allOwnerTypesByCandidate = candidates.mapNotNull { candidate ->
            val ownerType = candidate.freshReceiverExpectedOwnerType() ?: return@mapNotNull null
            candidate to ownerType
        }
        if (allOwnerTypesByCandidate.size != candidates.size) return null

        // 官方 TryEnforceCandidate 先选择唯一最一般声明，再建立 receiver 约束。
        // 例如 ToString 与其多个实现同时可见时，形参应取接口，而非任意一个实现类型。
        val mostGeneralOwner = allOwnerTypesByCandidate.firstOrNull { (_, possibleSupertype) ->
            allOwnerTypesByCandidate.all { (_, ownerType) ->
                ownerType.isCoveredByFreshReceiverOwner(possibleSupertype)
            }
        }?.second
        val ownerTypesByCandidate = if (mostGeneralOwner != null) {
            allOwnerTypesByCandidate.filter { (_, ownerType) -> ownerType.isSameTypeAs(mostGeneralOwner) }
        } else {
            allOwnerTypesByCandidate
        }

        // 官方 TryInitializeBaseSum 播种候选 owner 集时同时保留每个 owner 下的成员签名；
        // 这里把本次访问的「owner -> 成员返回类型」形状交给会话，供语句边界实参侧
        // FilterSumUpperbound（如 g29(x.v) 用形参 String 淘汰 A29）逐 owner 过滤。
        components.context.inferenceSession.recordFreshReceiverMemberAccessShapes(
            receiverTypeConstructor,
            ownerTypesByCandidate.mapNotNull { (candidate, ownerType) ->
                val memberShape = candidate.freshReceiverCallableShape() ?: return@mapNotNull null
                val callableSymbol = candidate.symbol as? CfirCallableSymbol<*> ?: return@mapNotNull null
                FreshReceiverMemberAccessShape(
                    memberName = callableSymbol.name,
                    ownerType = ownerType,
                    returnType = memberShape.returnType,
                )
            },
        )

        val refinedOwnerTypes = components.context.inferenceSession.refineFreshReceiverCandidateOwners(
            receiverTypeConstructor,
            ownerTypesByCandidate.map { it.second },
        ) ?: return null
        val filtered = ownerTypesByCandidate.mapNotNullTo(linkedSetOf()) { (candidate, ownerType) ->
            candidate.takeIf {
                refinedOwnerTypes.any { refinedOwnerType -> ownerType.isSameTypeAs(refinedOwnerType) }
            }
        }
        return filtered.takeIf { it.isNotEmpty() && it.size < candidates.size }
    }

    /**
     * 泛型 owner 在这里表示待实例化的声明构造器，不是某一次调用中已确定的类型实参。
     * 对齐 TryEnforceCandidate 的 Promotion：先比较声明继承关系，选择后再由候选自身
     * 的 fresh 变量求出类型实参；已确定的 owner 仍按完整 subtype 关系比较。
     */
    private fun ConeCangJieType.isCoveredByFreshReceiverOwner(owner: ConeCangJieType): Boolean {
        if (!owner.contains { it is ConeTypeVariableType || it is ConeTypeParameterType }) {
            return AbstractTypeChecker.isSubtypeOf(session.typeContext, this, owner)
        }
        val ownerClassId = (owner as? ConeClassifierType)?.lookupTag?.classId ?: return false
        if ((this as? ConeClassifierType)?.lookupTag?.classId == ownerClassId) return true
        return findCorrespondingClassLikeSupertype(session, ownerClassId) != null
    }

    /**
     * fresh receiver 候选的可调用形状。
     *
     * 当多个候选只是在为同一个 fresh receiver 类型变量提供约束时，
     * 用值参数类型和返回类型判断这些候选是否语义等价。
     */
    private data class FreshReceiverCallableShape(
        /** 代表该形状的原始候选。 */
        val candidate: Candidate,
        /** 经过当前约束系统归一化后的值参数类型。 */
        val valueParameterTypes: List<ConeCangJieType>,
        /** 经过当前约束系统归一化后的返回类型。 */
        val returnType: ConeCangJieType,
    )

    /** 判断两个 fresh receiver callable shape 是否有完全相同的参数和返回类型。 */
    private fun FreshReceiverCallableShape.isEquivalentTo(other: FreshReceiverCallableShape): Boolean {
        if (valueParameterTypes.size != other.valueParameterTypes.size) return false
        if (!returnType.isSameTypeAs(other.returnType)) return false
        return valueParameterTypes.zip(other.valueParameterTypes).all { (left, right) ->
            left.isSameTypeAs(right)
        }
    }

    /** 使用当前 session type context 判断两个 Cone 类型是否相等。 */
    private fun ConeCangJieType.isSameTypeAs(other: ConeCangJieType): Boolean =
        AbstractTypeChecker.equalTypes(session.typeContext, this, other)

    /**
     * 从候选中抽取 fresh receiver 规约需要比较的 callable shape。
     *
     * 参数类型来自已完成的 argument mapping，返回类型来自 return type calculator，
     * 两者都会按候选 substitutor 和约束系统当前状态归一化。
     */
    private fun Candidate.freshReceiverCallableShape(): FreshReceiverCallableShape? {
        if (!symbol.isBound) return null
        val declaration = symbol.cfir as? CfirCallableDeclaration ?: return null

        val valueParameterTypes = when {
            argumentMappingInitialized -> buildList<ConeCangJieType> {
                for (parameter in argumentMapping.values) {
                    val parameterType = parameter.returnTypeRef.coneTypeOrNull ?: return null
                    add(normalizeFreshReceiverShapeType(parameterType))
                }
            }

            declaration is CfirProperty -> emptyList()
            declaration is CfirFunction && declaration.valueParameters.isEmpty() -> emptyList()
            else -> return null
        }
        val returnType = components.returnTypeCalculator
            .tryCalculateReturnType(declaration)
            .coneType
            .let { returnType -> normalizeFreshReceiverShapeType(returnType) }

        return FreshReceiverCallableShape(this, valueParameterTypes, returnType)
    }

    /** 返回 fresh receiver 候选的声明 owner 类型。 */
    private fun Candidate.freshReceiverExpectedOwnerType(): ConeCangJieType? {
        val callableSymbol = symbol as? CfirCallableSymbol<*> ?: return null
        val receiverExpression = freshTypeVariableReceiverExpression() ?: return null
        val receiverType = when (receiverExpression) {
            dispatchReceiverExpression() -> callableSymbol.dispatchReceiverType
            givenExtensionReceiver?.expression -> expectedExtensionReceiverType(session)
            else -> null
        } ?: return null
        return normalizeFreshReceiverShapeType(receiverType)
    }

    /**
     * 将候选签名类型归一化到 fresh receiver 规约可比较的代表类型。
     *
     * 先应用候选 substitutor，再应用约束系统当前 substitutor，最后把未固定类型变量替换为代表约束类型。
     */
    private fun Candidate.normalizeFreshReceiverShapeType(type: ConeCangJieType): ConeCangJieType {
        val substituted = substitutor.substituteOrSelf(type)
        val currentSubstitutor = system.buildCurrentSubstitutor()
        val currentType = currentSubstitutor.safeSubstitute(system, substituted).asCone()
        return normalizeFreshReceiverTypeArguments(representativeConstraintType(currentType))
    }

    /** 递归归一化 owner/callable shape 中嵌套的 fresh 类型变量。 */
    private fun Candidate.normalizeFreshReceiverTypeArguments(type: ConeCangJieType): ConeCangJieType {
        val representative = representativeConstraintType(type)
        if (representative !== type) {
            return normalizeFreshReceiverTypeArguments(representative)
        }

        fun List<ConeTypeProjection>.normalizeProjections(): List<ConeTypeProjection> =
            map { projection -> normalizeFreshReceiverTypeArguments(projection.type) }

        return when (type) {
            is ConeClassLikeType -> type.withArguments(type.typeArguments.normalizeProjections())

            is ConeStructType -> ConeStructType(
                lookupTag = type.lookupTag,
                typeArguments = type.typeArguments.normalizeProjections(),
                attributes = type.attributes,
            )

            is ConeEnumType -> ConeEnumType(
                lookupTag = type.lookupTag,
                typeArguments = type.typeArguments.normalizeProjections(),
                attributes = type.attributes,
                isRefEnum = type.isRefEnum,
            )

            is ConeTypeAliasType -> ConeTypeAliasType(
                classId = type.classId,
                expandedType = type.expandedType?.let { expandedType ->
                    normalizeFreshReceiverTypeArguments(expandedType)
                },
                typeArguments = type.typeArguments.normalizeProjections(),
                attributes = type.attributes,
            )

            is ConeFunctionType -> ConeFunctionType(
                parameterTypes = type.parameterTypes.map { parameterType ->
                    normalizeFreshReceiverTypeArguments(parameterType)
                },
                returnType = normalizeFreshReceiverTypeArguments(type.returnType),
                isCFunc = type.isCFunc,
                isClosureType = type.isClosureType,
                hasVariableLenArg = type.hasVariableLenArg,
                attributes = type.attributes,
            )

            is ConeTupleType -> ConeTupleType(
                elementTypes = type.elementTypes.map { elementType ->
                    normalizeFreshReceiverTypeArguments(elementType)
                },
                attributes = type.attributes,
            )

            is ConeVArrayType -> ConeVArrayType(
                elementType = normalizeFreshReceiverTypeArguments(type.elementType),
                size = type.size,
                attributes = type.attributes,
            )

            is ConePointerType -> ConePointerType(
                pointeeType = normalizeFreshReceiverTypeArguments(type.pointeeType),
                attributes = type.attributes,
            )

            else -> type
        }
    }

    /**
     * 判断 owner 候选是否与 fresh receiver 已有约束兼容。
     *
     * 当前成员访问自身产生的 receiver 约束只说明“若选择该候选则需要满足该 owner”，
     * 不能反过来作为该候选可行的证据；其它实参、expected type 和前序成员访问约束才参与过滤。
     */
    private fun Candidate.isFreshReceiverOwnerCompatibleWithKnownConstraints(
        receiverTypeConstructor: TypeConstructorMarker,
        receiverExpression: CfirExpression,
        ownerType: ConeCangJieType,
        knownBounds: List<ConeCangJieType>,
    ): Boolean {
        // 前序语句经 postponed 参数映射给出的已知界（如 `getB19(x)` 携带 `x -> B19`）。
        // x 的真实类型必须同时是 bound 的子类型且落在 owner 内，因此 owner 与每个
        // bound 之间必须存在子类型方向的可达性；互不为子类型的 owner（如 A19 对
        // bound B19）不可行，直接淘汰。
        for (bound in knownBounds) {
            val boundToOwner = AbstractTypeChecker.isSubtypeOf(session.typeContext, bound, ownerType)
            val ownerToBound = AbstractTypeChecker.isSubtypeOf(session.typeContext, ownerType, bound)
            if (!boundToOwner && !ownerToBound) return false
        }

        val constraints = system.currentStorage()
            .notFixedTypeVariables[receiverTypeConstructor]
            ?.constraints
            .orEmpty()
            .filterNot { constraint ->
                val position = constraint.position.from
                position is ReceiverConstraintPosition<*> && position.argument === receiverExpression
            }
            .filter { constraint ->
                constraint.kind == ConstraintKind.LOWER ||
                        constraint.kind == ConstraintKind.UPPER ||
                        constraint.kind == ConstraintKind.EQUALITY
            }
            .mapNotNull { constraint -> constraint.type as? ConeCangJieType }
            .filterNot { constraintType -> constraintType is ConeErrorType }

        // 前序语句的完成可能已经把形参变量固定（如 `getB19(x)` 解出 x := B19）。
        // 固定后的变量从 notFixedTypeVariables 移入 fixedTypeVariables，但它的解同样
        // 约束 owner 选择——官方逐语句分析在后续成员访问前会按当前替换结果查看
        // receiver 类型，这里保持同一语义。
        val receiverVariableType = receiverExpression.coneTypeOrNull as? ConeTypeVariableType
        if (receiverVariableType != null) {
            val storage = system.currentStorage()
            val fixedType = (storage.fixedTypeVariables[receiverTypeConstructor] ?:
                    storage.buildCurrentSubstitutor(session.typeContext, emptyMap())
                        .asCone()
                        .substituteOrNull(receiverVariableType)
                        ?.takeIf { it != receiverVariableType }) as? ConeCangJieType
            if (fixedType != null && fixedType !is ConeTypeVariableType && fixedType !is ConeErrorType) {
                return AbstractTypeChecker.isSubtypeOf(session.typeContext, fixedType, ownerType)
            }
        }

        if (constraints.isEmpty()) return true
        return constraints.all { constraintType ->
            AbstractTypeChecker.isSubtypeOf(session.typeContext, constraintType, ownerType)
        }
    }

    /**
     * 为未固定类型变量选择可比较的代表约束类型。
     *
     * 没有下界/等式约束时保留类型变量；单个约束直接使用；多个约束取交集以表达共同要求。
     */
    private fun Candidate.representativeConstraintType(type: ConeCangJieType): ConeCangJieType {
        if (type !is ConeTypeVariableType) return type

        val lowerOrEqualConstraints = system.currentStorage()
            .notFixedTypeVariables[type.typeConstructor]
            ?.constraints
            .orEmpty()
            .filter { constraint ->
                constraint.kind == ConstraintKind.LOWER || constraint.kind == ConstraintKind.EQUALITY
            }
            .mapNotNull { constraint -> constraint.type as? ConeCangJieType }
            .filterNot { constraintType -> constraintType is ConeErrorType }

        return when (lowerOrEqualConstraints.size) {
            0 -> type
            1 -> lowerOrEqualConstraints.single()
            else -> ConeTypeIntersector.intersectTypes(session.typeContext, lowerOrEqualConstraints)
        }
    }

    /**
     * 返回候选 dispatch receiver 上的 fresh type variable constructor。
     *
     * 只接受非声明类型参数产生的 fresh 变量，用于识别 lambda receiver placeholder 的成员访问。
     */
    private fun Candidate.freshTypeVariableReceiverConstructor(): org.cangnova.cangjie.type.model.TypeConstructorMarker? {
        val receiverType = freshTypeVariableReceiverExpression()?.coneTypeOrNull as? ConeTypeVariableType ?: return null
        if (receiverType.typeConstructor.originalTypeParameter != null) return null
        return receiverType.typeConstructor
    }

    /** 返回 fresh lambda placeholder 对应的 dispatch 或 extension receiver 表达式。 */
    private fun Candidate.freshTypeVariableReceiverExpression(): CfirExpression? {
        dispatchReceiverExpression()?.takeIf { receiverExpression ->
            receiverExpression.coneTypeOrNull.isFreshLambdaReceiverTypeVariable()
        }?.let { return it }
        return givenExtensionReceiver?.expression?.takeIf { receiverExpression ->
            receiverExpression.coneTypeOrNull.isFreshLambdaReceiverTypeVariable()
        }
    }

    /** 判断类型是否为无上下文 lambda receiver 使用的 fresh type variable。 */
    private fun ConeCangJieType?.isFreshLambdaReceiverTypeVariable(): Boolean =
        this is ConeTypeVariableType && typeConstructor.originalTypeParameter == null

    /**
     * 根据候选规约结果构造最终 callee reference。
     *
     * 该函数集中处理未解析、候选错误、歧义、classifier 被当成函数调用、
     * 命名值成功引用和需要保留 candidate 的调用引用。
     */
    private fun createResolvedNamedReference(
        reference: CfirReference,
        name: Name,
        callInfo: CallInfo,
        candidates: Collection<Candidate>,
        applicability: CandidateApplicability,
        explicitReceiver: CfirExpression? = null,
        createResolvedReferenceWithoutCandidateForLocalVariables: Boolean = true,
        matchedClassifier: CfirClassLikeSymbol<*>? = null,
        expectedCallKind: CallKind? = null,
        expectedCandidates: Collection<Candidate>? = null,
        forwardedDiagnostics: List<ResolutionDiagnostic> = emptyList(),
        callableLookupOutcomes: List<CfirCallableLookupOutcome.Excluded> = emptyList(),
    ): CfirNamedReference {
        val source = reference.source
        val operatorToken = runIf(callInfo.origin == CfirFunctionCallOrigin.Operator) {
            OperatorNameConventions.TOKENS_BY_OPERATOR_NAME[name]
        }
        if (operatorToken != null && candidates.none { it.isSuccessful }) {
            completeFailedOperatorLiteralInputs(callInfo, candidates)
        }
        val argumentTypes = callInfo.arguments.mapNotNull { it.coneTypeOrNull }
        val hasInvalidTypeParameterUpperBoundReceiver =
            operatorToken == null &&
                candidates.none { it.isSuccessful } &&
                explicitReceiver?.coneTypeOrNull?.isTypeParameterWithInvalidDeclaredUpperBounds(session) == true
        val memberLookupDominatingDiagnostic =
            if (candidates.isEmpty()) {
                explicitReceiver?.receiverErrorRootDiagnosticOrNull()
                    ?: forwardedDiagnostics.memberLookupDominatingDiagnostic(callInfo, source)
            } else {
                null
            }
        val functionReferenceTargetDiagnostic = functionReferenceTargetDiagnostic(callInfo, candidates)
        val allExcludedCallablesAreConstructors =
            callableLookupOutcomes.isNotEmpty() &&
                callableLookupOutcomes.all { outcome ->
                    outcome.symbol.takeIf { it.isBound }?.cfir is CfirConstructor
                }
        // 根据期望的调用种类生成诊断
        val diagnostic =
            when {
                hasInvalidTypeParameterUpperBoundReceiver -> {
                    ConeUnreportedDuplicateDiagnostic(ConeSimpleDiagnostic("type parameter upper bound is already invalid"))
                }

                memberLookupDominatingDiagnostic != null -> {
                    ConeUnreportedDuplicateDiagnostic(memberLookupDominatingDiagnostic)
                }

                functionReferenceTargetDiagnostic != null -> {
                    functionReferenceTargetDiagnostic
                }

                candidates.isEmpty() && forwardedDiagnostics.any { it is org.cangnova.cangjie.cfir.diagnostic.MacroLookupIncomplete } -> {
                    forwardedDiagnostics.filterIsInstance<org.cangnova.cangjie.cfir.diagnostic.MacroLookupIncomplete>().first().diagnostic
                }

                callInfo.isStandaloneGenericFunctionValueSet(candidates) -> {
                    ConeGenericFunctionReferenceWithoutTypeArgumentsError(name)
                }

                expectedCallKind != null -> {
                    when (expectedCallKind) {
                        CallKind.Function,
                        CallKind.DelegatingConstructorCall,
                        -> {
                            val hasValueParameters =
                                candidates.any {
                                    (it.symbol as? CfirFunctionSymbol<*>)?.valueParameterSymbols?.isNotEmpty() == true
                                }
                            ConeFunctionCallExpectedError(
                                name,
                                hasValueParameters,
                                candidates as Collection<AbstractCallCandidate<*>>,
                            )
                        }

                        else -> {
                            val singleExpectedCandidate = expectedCandidates?.singleOrNull()
                            var symbol = singleExpectedCandidate?.symbol
                            if (symbol is CfirTypeAliasSymbol) {
                                symbol = symbol.fullyExpandedClass(session) ?: symbol
                            }

                            when (symbol) {
                                is CfirClassLikeSymbol<*> -> {
                                    ConeResolutionToClassifierError(singleExpectedCandidate!!, symbol)
                                }

                                else -> {
                                    val receiverType = explicitReceiver?.coneTypeOrNull
                                    val declarationErrorType =
                                        (
                                            symbol
                                                ?.takeIf { it.isBound }
                                                ?.cfir
                                                ?.takeIf { it is CfirVariable || it is CfirProperty } as? CfirCallableDeclaration
                                        )?.returnTypeRef
                                            ?.coneTypeOrNull as? ConeErrorType
                                    when {
                                        declarationErrorType != null -> {
                                            ConeUnreportedDuplicateDiagnostic(declarationErrorType.diagnostic)
                                        }

                                        // receiver 本身是错误类型（如类型名未声明）时，根诊断已在
                                        // receiver 上报告（官方口径 undeclared identifier），
                                        // 成员访问不应再叠加 called object is not a function。
                                        receiverType is ConeErrorType -> {
                                            ConeUnreportedDuplicateDiagnostic(receiverType.diagnostic.unwrapUnreportedDuplicateDiagnostic())
                                        }

                                        receiverType != null && !receiverType.isUnit -> {
                                            val declarationType =
                                                (symbol as? CfirCallableSymbol<*>)?.let {
                                                    components.returnTypeCalculator.tryCalculateReturnType(it.cfir).coneType
                                                }

                                            if (singleExpectedCandidate?.isSuccessful == false && declarationType is ConeFunctionType) {
                                                createConeDiagnosticForCandidateWithError(
                                                    singleExpectedCandidate.lowestApplicability,
                                                    singleExpectedCandidate,
                                                )
                                            } else {
                                                ConeFunctionExpectedError(
                                                    name.asString(),
                                                    declarationType ?: receiverType,
                                                )
                                            }
                                        }

                                        singleExpectedCandidate != null && !singleExpectedCandidate.isSuccessful -> {
                                            createConeDiagnosticForCandidateWithError(
                                                singleExpectedCandidate.lowestApplicability,
                                                singleExpectedCandidate,
                                            )
                                        }

                                        else -> {
                                            ConeUnresolvedNameError(name, operatorToken, argumentTypes = argumentTypes)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                candidates.isEmpty() -> {
                    val enumConstructorOnValueReceiver =
                        explicitReceiver?.let { receiver ->
                            receiver.enumConstructorMemberOnValueReceiver(name)
                        }
                    when {
                        allExcludedCallablesAreConstructors && callInfo.callKind == CallKind.Function -> {
                            ConeNoConstructorError
                        }

                        callableLookupOutcomes.isNotEmpty() && operatorToken == null -> {
                            ConeNoMatchingFunctionCallError(name)
                        }

                        callableLookupOutcomes.isNotEmpty() -> {
                            ConeUnresolvedNameError(
                                name = name,
                                operator = operatorToken,
                                receiverType = explicitReceiver?.coneTypeOrNull,
                                argumentTypes = argumentTypes,
                            )
                        }

                        enumConstructorOnValueReceiver != null -> {
                            val receiverType =
                                explicitReceiver.coneTypeOrNull
                                    ?.fullyExpandedType(session)
                            if (receiverType == null) {
                                ConeUnresolvedNameError(name, operatorToken, argumentTypes = argumentTypes)
                            } else if (callInfo.callKind == CallKind.Function &&
                                enumConstructorOnValueReceiver.valueParameters.isEmpty()
                            ) {
                                ConeNoMatchingInvokeOperatorError(name, receiverType)
                            } else {
                                ConeNotMemberOfError(
                                    memberName = name,
                                    kind = "enum",
                                    typeName = receiverType.classIdOrPrimitiveClassId?.shortClassName ?: name,
                                )
                            }
                        }

                        callInfo.callKind == CallKind.DelegatingConstructorCall -> {
                            ConeNoConstructorError
                        }

                        explicitReceiver is CfirResolvedQualifier && explicitReceiver.hasUnimportedPackageRoot() -> {
                            ConeUnreportedDuplicateDiagnostic(
                                explicitReceiver.rootNonFatalDiagnosticOrNull()
                                    ?: ConeUnresolvedNameError(explicitReceiver.referenceName),
                            )
                        }

                        explicitReceiver?.importedPackageQualifierOrNull(components.file, session)?.packageFqName != null -> {
                            val packageFqName =
                                explicitReceiver
                                    .importedPackageQualifierOrNull(components.file, session)!!
                                    .packageFqName!!
                            ConeNotMemberOfError(
                                memberName = name,
                                kind = "package",
                                typeName = Name.identifier(packageFqName.asString()),
                            )
                        }

                        explicitReceiver?.diagnosticFromCalleeReference() != null -> {
                            ConeUnreportedDuplicateDiagnostic(explicitReceiver.diagnosticFromCalleeReference()!!)
                        }

                        matchedClassifier != null && callInfo.callKind == CallKind.Function -> {
                            val typeAliasExpandedType =
                                (matchedClassifier as? CfirTypeAliasSymbol)
                                    ?.takeIf { it.isBound }
                                    ?.cfir
                                    ?.expandedTypeRef
                                    ?.coneTypeOrNull
                                    ?.fullyExpandedType(session)
                            val actualClassifier =
                                (matchedClassifier as? CfirTypeAliasSymbol)?.fullyExpandedClass(session)
                                    ?: matchedClassifier
                            val actualDeclaration = actualClassifier.cfir as? CfirClassLikeDeclaration
                            when {
                                typeAliasExpandedType is ConeFunctionType -> {
                                    ConeFunctionExpectedError(name.asString(), typeAliasExpandedType)
                                }

                                actualDeclaration is CfirEnum -> {
                                    ConeNoMatchOperatorFunctionCallError
                                }

                                else -> {
                                    ConeNoConstructorError
                                }
                            }
                        }

                        name == OperatorNameConventions.INVOKE && explicitReceiver is CfirLiteralExpression -> {
                            ConeNoMatchOperatorFunctionCallError
                        }

                        else -> {
                            val receiverType = explicitReceiver?.coneTypeOrNull
                            val importedPackageFqName =
                                if (explicitReceiver == null) {
                                    components.file.resolveImportedPackageQualifier(name, session)?.packageFqName
                                } else {
                                    null
                                }
                            when {
                                receiverType is ConeClassLikeType && receiverType.isInterface -> {
                                    ConeNoConstructorError
                                }

                                // 只有当前文件的 simple import 将裸名唯一绑定到包时，
                                // 才能归类为“不能独立引用包名”。星号导入只把成员加入当前
                                // 查找作用域，不会把包的父级名称（例如 `std`）绑定为裸名。
                                importedPackageFqName != null -> {
                                    ConeCannotRefToPackageNameError(importedPackageFqName)
                                }

                                // 保留 unresolved 兜底分类；macro/finalizer 等 function-like 声明
                                // 的局部可见性由 BODY_RESOLVE 入口建立作用域，这里不再为其做补丁判定。
                                else -> {
                                    ConeUnresolvedNameError(name, operatorToken, receiverType, argumentTypes)
                                }
                            }
                        }
                    }
                }

                candidates.size > 1 -> {
                    val dominatedNestedDiagnostics = dominatedNestedAmbiguities(candidates, callInfo.arguments)
                    val candidatesWithErrors =
                        candidates.associateWith {
                            runIf(!it.isSuccessful) { createConeDiagnosticForCandidateWithError(it.applicability, it) }
                        }
                    ConeAmbiguityError(
                        name,
                        applicability,
                        candidatesWithErrors as Map<AbstractCandidate, ConeDiagnostic?>,
                        isCallLike =
                            callInfo.callKind == CallKind.Function ||
                                callInfo.callKind == CallKind.DelegatingConstructorCall ||
                                callInfo.callKind == CallKind.EnumConstructorCall,
                        dominatedNestedDiagnostics = dominatedNestedDiagnostics,
                        isErrorArgumentCascade = candidates.isErrorArgumentCascade(callInfo.arguments),
                    )
                }

                else -> {
                    val candidate = candidates.single()
                    val enumConstructorValueReceiverDiagnostic = candidate.enumConstructorValueReceiverDiagnostic()
                    val genericTypeInconsistentError = candidate.staticQualifierGenericTypeInconsistentError()
                    when {
                        enumConstructorValueReceiverDiagnostic != null -> {
                            enumConstructorValueReceiverDiagnostic
                        }

                        genericTypeInconsistentError != null -> {
                            genericTypeInconsistentError
                        }

                        candidate.isGenericFunctionReferenceWithoutTypeArguments() -> {
                            ConeGenericFunctionReferenceWithoutTypeArgumentsError(name)
                        }

                        candidate.hasUninferableBareStaticGenericQualifier() -> {
                            ConeUnableToInferGenericFuncError()
                        }

                        !candidate.isSuccessful -> {
                            createConeDiagnosticForCandidateWithError(applicability, candidate)
                        }

                        else -> {
                            null
                        }
                    }
                }
            }

        /*
         * 名字已发现、但所有目标都在候选创建前被访问控制排除时，诊断归属由官方成员发现阶段
         * 先做的「接收者形态 × 成员 static 属性」过滤决定：形态过滤后目标集为空则报告形态
         * 专用诊断（官方在 MemberAccess 节点上直接报告并 return，调用重载解析不再运行），
         * 只有形态过滤后仍有目标时才会退化为调用 no-match。
         */
        val dominatingMemberAccessFormError = if (candidates.isEmpty()) {
            callableLookupOutcomes.dominatingMemberAccessFormError(callInfo, transformer.resolutionContext)
        } else {
            null
        }
        if (dominatingMemberAccessFormError != null) {
            return createErrorReferenceForMemberAccessFormError(
                dominatingMemberAccessFormError,
                callInfo,
                source,
            )
        }

        if (diagnostic != null) {
            return createErrorReferenceForSingleCandidate(
                candidates.singleOrNull(),
                diagnostic as ConeDiagnostic,
                callInfo,
                source,
            )
        }

        // 成功的候选
        val candidate = candidates.single()

        // 优化：对于没有类型参数的局部变量或属性，直接创建已解析引用而不保留候选
        val symbol = candidate.symbol
        val canDropCandidateForNamedValueAccess = when (symbol) {
            is CfirPropertySymbol -> false
            is CfirVariableSymbol -> true
            else -> false
        }

        if (
            !candidate.usedOuterCs && callInfo.callKind == CallKind.NamedValueAccess && explicitReceiver?.coneTypeOrNull !is ConeIdealLiteralType && canDropCandidateForNamedValueAccess && createResolvedReferenceWithoutCandidateForLocalVariables && !candidate.doesResolutionResultOverrideOtherToPreserveCompatibility()
        ) {
            return buildResolvedNamedReference {
                this.source = source
                this.name = name
                resolvedSymbol = symbol
            }
        }

        return CfirNamedReferenceWithCandidate(source, name, candidate)
    }

    /**
     * 普通 operator lookup 失败后，按实际成员发现留下的 receiver 类型依次完成数值输入。
     * 负字面量自身的综合错误独立保留；左值默认化/值域检查失败则不继续默认化正 RHS。
     * 本步骤只写类型和结构化错误，不再次求值 receiver、实参或 CFG。
     */
    private fun completeFailedOperatorLiteralInputs(
        callInfo: CallInfo,
        candidates: Collection<Candidate>,
    ) {
        if (callInfo.callSite !is CfirFunctionCall || callInfo.arguments.size > 1) return
        // 值域失败属于实际 literal；候选已检查出的共同目标不能在失败调用恢复时被 ideal 默认化擦除。
        val failures = candidates.flatMap { it.diagnostics.filterIsInstance<LiteralNumericOverflow>() }.groupBy { it.literal }
        for ((literal, errors) in failures) {
            val targets = errors.map { it.targetType }.distinct()
            if (targets.size != 1) continue
            val failure = errors.first()
            // 共享 literal 只有在本组全部相关候选对同一目标给出相同值域失败时才可提交。
            // 仅失败子集中的数值 overload 不拥有其它候选的实参类型。
            if (candidates.any { candidate ->
                    candidate.diagnostics.none { diagnostic ->
                        diagnostic is LiteralNumericOverflow && diagnostic.literal === literal && diagnostic.targetType == targets.single()
                    }
                }
            ) {
                continue
            }
            literal.replaceConeTypeOrNull(
                ConeErrorType(
                    ConeNumericLiteralOverflowError(failure.literalText, targets.single()),
                    delegatedType = targets.single(),
                ),
            )
        }
        val receiver = callInfo.explicitReceiver ?: return
        val argument = callInfo.arguments.singleOrNull()
        if (argument == null) {
            // UnaryExpr 恢复先正规化真实叶子值；括号中的正 literal 仍承担自身值域失败。
            completeFailedOperatorLiteral(receiver)
            return
        }
        if (CfirIntConstantEvalUtils.parseSignedIntExpression(argument)?.value?.signum() == -1) {
            completeFailedOperatorLiteral(argument)
        }
        if (completeFailedOperatorLiteral(receiver)) completeFailedOperatorLiteral(argument)
    }

    /** 字面量的最终类型只来自已选 member owner 或普通 ideal 默认化，值域失败成为该 literal 的错误产品。 */
    private fun completeFailedOperatorLiteral(expression: CfirExpression): Boolean {
        if (expression.coneTypeOrNull is ConeErrorType) return false
        if (expression !is CfirLiteralExpression) return true
        val parsed = CfirIntConstantEvalUtils.parseIntLiteral(expression) ?: return true
        val actual = expression.coneTypeOrNull ?: return false
        val target = IdealTypeResolver.resolveIfIdeal(actual) as? ConePrimitiveType ?: return true
        expression.replaceConeTypeOrNull(target)
        if (CfirIntConstantEvalUtils.fitsIntegerLiteralTarget(expression, target)) return true
        expression.replaceConeTypeOrNull(
            ConeErrorType(
                ConeNumericLiteralOverflowError(parsed.originalText, target),
                delegatedType = target,
            ),
        )
        return false
    }

    /**
     * receiver 已经拥有错误类型时，selector 的空候选只是该根错误的级联。
     */
    private fun CfirExpression.receiverErrorRootDiagnosticOrNull(): ConeDiagnostic? {
        val diagnostic = (coneTypeOrNull as? ConeErrorType)?.diagnostic ?: return null
        return diagnostic.unwrapUnreportedDuplicateDiagnostic()
    }

    /** 递归展开不重复上报包装，保留真正的根诊断。 */
    private tailrec fun ConeDiagnostic.unwrapUnreportedDuplicateDiagnostic(): ConeDiagnostic =
        if (this is ConeUnreportedDuplicateDiagnostic) original.unwrapUnreportedDuplicateDiagnostic() else this

    /**
     * 选择同文件中位于访问之后的声明父类型 blocker。
     *
     * 声明已经位于访问之前时，lookup 结果是完整的最终结果，成员缺失仍应正常报告；
     * 只有访问先于声明时，后续声明的主错误才支配当前空候选。
     */
    private fun List<ResolutionDiagnostic>.memberLookupDominatingDiagnostic(
        callInfo: CallInfo,
        accessSource: org.cangnova.cangjie.source.AbstractCjSourceElement?,
    ): ConeDiagnostic? {
        val accessOffset = accessSource?.startOffset
            ?: callInfo.callSite.source?.startOffset
            ?: return null
        return asSequence()
            .filterIsInstance<MemberLookupBlockedByDeclaredSupertype>()
            .firstOrNull { blocker ->
                val declaration = blocker.ownerSymbol.cfir
                val declarationOffset = declaration.source?.startOffset ?: return@firstOrNull false
                blocker.ownerSymbol.getContainingFile() == callInfo.containingFile &&
                        declarationOffset > accessOffset
            }
            ?.rootDiagnostic
    }

    /**
     * 外层调用的全部成功候选都以候选局部 replacement 解释同一个原始实参时，
     * 原始实参上预解析遗留的歧义已被外层结构化歧义支配。
     *
     * 各候选 replacement 可能选择不同符号，因此这里只把原始节点的诊断标记为
     * 不重复上报，绝不提交任一分支的 replacement。
     */
    private fun dominatedNestedAmbiguities(
        outerCandidates: Collection<Candidate>,
        originalArguments: List<CfirExpression>,
    ): Set<ConeDiagnostic> {
        if (outerCandidates.isEmpty()) return emptySet()

        if (outerCandidates.any { !it.isSuccessful }) return emptySet()

        val dominated = linkedSetOf<ConeDiagnostic>()
        for (argument in originalArguments) {
            if (outerCandidates.any { candidate -> candidate.argumentReplacements?.containsKey(argument) != true }) {
                continue
            }
            val nestedCall = argument as? CfirFunctionCall ?: continue
            val reference = nestedCall.calleeReference as? CfirNamedReference ?: continue
            val diagnostic = (reference as? CfirDiagnosticHolder)?.diagnostic as? ConeAmbiguityError ?: continue
            dominated += diagnostic
        }
        return dominated
    }

    /**
     * 多构造候选继续共享同一个带 nested 根诊断的原始 error argument 时，构造歧义只是错误恢复级联。
     * 一旦某个候选按自己的 payload 类型生成局部实参替换，该候选拥有独立解析结果，
     * 外层歧义不能再按原始节点的 error type 被吞掉。
     */
    private fun Collection<Candidate>.isErrorArgumentCascade(arguments: List<CfirExpression>): Boolean {
        if (isEmpty() || any { candidate ->
                candidate.symbol.takeIf { it.isBound }?.cfir.let { declaration ->
                    declaration !is CfirConstructor && declaration !is CfirEnumConstructor
                }
            }
        ) {
            return false
        }
        return arguments.any { argument ->
            val errorType = argument.coneTypeOrNull as? ConeErrorType ?: return@any false
            errorType.diagnostic is ConeUnreportedDuplicateDiagnostic &&
                    // 共享原始节点上的 error type 不能代表候选局部解析状态。只要任一
                    // constructor 候选已按自身 payload 类型重解该实参，外层歧义就是
                    // 独立根诊断，必须保留。
                    none { candidate -> candidate.argumentReplacements?.containsKey(argument) == true }
        }
    }

    /** 从表达式 callee reference 中提取已携带的诊断，用于避免 receiver 错误重复上报。 */
    private fun CfirExpression.diagnosticFromCalleeReference(): ConeDiagnostic? =
        ((this as? CfirResolvable)?.calleeReference as? CfirDiagnosticHolder)?.diagnostic

    /**
     * 查找运行时 enum 值接收者上的同名构造器。
     *
     * enum constructor 只属于 enum 类型限定符的静态构造语法；当 receiver 已经是一个
     * enum 值时，官方语义把无参构造器视为不可调用的值，把有参构造器视为非法实例成员。
     * 该判定集中在候选为空的共享恢复路径，避免把 enum sugar 当成普通实例成员成功解析。
     */
    private fun CfirExpression.enumConstructorMemberOnValueReceiver(name: Name): CfirEnumConstructor? {
        if (qualifierScopeOrNull(session, components.scopeSession) != null) return null
        val receiverType = coneTypeOrNull?.fullyExpandedType(session) ?: return null
        val receiverClassId = receiverType.classIdOrPrimitiveClassId ?: return null
        val enumSymbol = session.symbolProvider.getClassLikeSymbolByClassId(receiverClassId)
            ?: return null
        val enumDeclaration = enumSymbol.cfir as? CfirEnum ?: return null
        return enumDeclaration.declarations
            .filterIsInstance<CfirEnumConstructor>()
            .firstOrNull { it.name == name }
    }

    /**
     * 将隐式 `invoke` 探测中的无参 enum constructor 临时访问规范化为 enum 值。
     *
     * 该节点不会作为独立成员访问提交；它只向后续统一的 `invoke` 查找暴露运行时
     * receiver 的真实实例化 enum 类型。普通实例成员候选始终优先，带 payload 的
     * constructor 也不会进入这条恢复路径。
     */
    private fun CfirQualifiedAccessExpression.resolveEnumConstructorAsImplicitInvokeReceiver(
        callee: CfirNamedReference,
        candidates: Collection<Candidate>,
        purpose: NamedValueAccessPurpose,
    ): CfirQualifiedAccessExpression? {
        if (purpose != NamedValueAccessPurpose.ImplicitInvokeReceiver) return null
        if (candidates.any { it.symbol !is CfirEnumConstructorSymbol }) return null

        val receiver = explicitReceiver ?: return null
        val constructor = receiver.enumConstructorMemberOnValueReceiver(callee.name) ?: return null
        if (constructor.valueParameters.isNotEmpty()) return null
        val receiverType = receiver.coneTypeOrNull?.fullyExpandedType(session) ?: return null

        replaceCalleeReference(
            buildResolvedNamedReference {
                source = callee.source
                name = callee.name
                resolvedSymbol = constructor.symbol
            }
        )
        replaceConeTypeOrNull(receiverType)
        return this
    }

    /** 判断运行时 enum receiver 上是否存在同名无参 constructor 值。 */
    fun isNoArgEnumConstructorOnValueReceiver(receiver: CfirExpression?, name: Name): Boolean =
        receiver?.enumConstructorMemberOnValueReceiver(name)?.valueParameters?.isEmpty() == true

    /**
     * 将成功进入 tower 的 enum constructor 候选重新按 receiver 语义分类。
     *
     * 成员 scope 为类型限定访问保留 enum constructor，但同一 scope 也可能被运行时 enum
     * receiver 复用；候选存在不代表实例访问合法。无参构造器在官方 AST 中是不可变值，
     * `value.C()` 因此进入 invoke 失败；有参构造器及普通值访问则属于非法 enum 实例成员。
     */
    private fun Candidate.enumConstructorValueReceiverDiagnostic(): ConeDiagnostic? {
        val constructorSymbol = symbol as? CfirEnumConstructorSymbol ?: return null
        val receiver = callInfo.explicitReceiver ?: return null
        val constructor = receiver.enumConstructorMemberOnValueReceiver(constructorSymbol.name) ?: return null
        val receiverType = receiver.coneTypeOrNull?.fullyExpandedType(session) ?: return null

        return if (callInfo.callKind == CallKind.Function && constructor.valueParameters.isEmpty()) {
            ConeNoMatchingInvokeOperatorError(constructorSymbol.name, receiverType)
        } else {
            ConeInvalidEnumMemberAccessError(
                memberName = constructorSymbol.name,
                typeName = receiverType.classIdOrPrimitiveClassId?.shortClassName ?: constructorSymbol.name,
            )
        }
    }

    /**
     * 泛型 static qualifier 经由继承或 extend 提升成员时，参数约束会先作用到
     * qualifier owner 的 fresh type variable。若同一个 owner 参数被实参推成多个
     * 不同类型，官方 `CheckAndGetMappingForTypeDecl` 报 generic-type-inconsistent，
     * 而不是普通参数不匹配或泛型推断失败。
     */
    private fun Candidate.staticQualifierGenericTypeInconsistentError(): ConeGenericTypeInconsistentError? {
        if (!symbol.isBound) return null
        val callable = symbol.cfir as? CfirCallableDeclaration ?: return null
        if (!callable.status.isStatic || callable is CfirConstructor || callable is CfirEnumConstructor) return null

        val receiver = callInfo.explicitReceiver as? CfirQualifiedAccessExpression ?: return null
        val qualifierOwnerTypeParameters = receiver.staticQualifierOwnerTypeParameterSymbols()
        if (qualifierOwnerTypeParameters.isEmpty()) return null

        val storage = system.currentStorage()
        for (freshVariable in freshVariables.filterIsInstance<ConeTypeParameterBasedTypeVariable>()) {
            if (freshVariable.typeParameterSymbol !in qualifierOwnerTypeParameters) continue

            val constrainedTypes = mutableListOf<ConeCangJieType>()
            fun addConstrainedType(type: ConeCangJieType?) {
                if (type == null || type is ConeErrorType) return
                if (constrainedTypes.none { existing -> existing.isSameTypeAs(type) }) {
                    constrainedTypes += type
                }
            }

            addConstrainedType(storage.fixedTypeVariables[freshVariable.typeConstructor] as? ConeCangJieType)
            storage.notFixedTypeVariables[freshVariable.typeConstructor]
                ?.constraints
                ?.filter { constraint ->
                    constraint.kind == ConstraintKind.LOWER || constraint.kind == ConstraintKind.EQUALITY
                }
                ?.forEach { constraint -> addConstrainedType(constraint.type as? ConeCangJieType) }

            if (constrainedTypes.size > 1) {
                return ConeGenericTypeInconsistentError(freshVariable.typeParameterSymbol.name, this)
            }
        }

        return null
    }

    /**
     * 返回 static qualifier 自身声明的泛型参数集合。
     *
     * 继承成员和 extend 成员的 callable owner 可能不是 qualifier class 本身；
     * 这里必须以源码中的 nominal base 为准，才能对齐官方 baseExpr 映射检查。
     */
    private fun CfirQualifiedAccessExpression.staticQualifierOwnerTypeParameterSymbols(): Set<CfirTypeParameterSymbol> {
        resolvedQualifierTypeAliasSymbol()?.cfir?.let { typeAlias ->
            val expandedType = typeAlias.expandedTypeRef.coneTypeOrNull ?: return emptySet()
            return typeAlias.typeParameters
                .filter { parameter -> expandedType.referencesTypeParameter(parameter.symbol) }
                .mapTo(linkedSetOf()) { parameter -> parameter.symbol }
        }

        val owner = unwrapSmartcastExpression().resolvedQualifierClassifier(session)?.cfir
                as? CfirTypeParameterRefsOwner
            ?: return emptySet()
        return owner.typeParameters.mapTo(linkedSetOf()) { parameter -> parameter.symbol }
    }

    /** 泛型函数作为值使用时必须显式提供函数自身的类型实参。 */
    private fun Candidate.isGenericFunctionReferenceWithoutTypeArguments(): Boolean {
        if (!callInfo.isStandaloneFunctionValueAccess() || callInfo.hasExplicitTypeArguments) return false
        val function = symbol.takeIf { it.isBound }?.cfir as? CfirFunction ?: return false
        return function.typeParameters.ownTypeParameters.isNotEmpty()
    }

    /**
     * 真正的独立函数值访问不属于函数调用 callee/implicit-invoke 的探测节点。
     * 后两者必须保留完整函数候选集，继续由 Function call stages 和静态 qualifier 推断处理。
     */
    private fun CallInfo.isStandaloneFunctionValueAccess(): Boolean =
        callKind == CallKind.NamedValueAccess && callSite !is CfirFunctionCall &&
                resolutionMode != ResolutionMode.ContextDependent.ForCallableReference

    /**
     * 官方 GetMemberAccessExposedTarget 在目标类型选择之前检查所有上界的成员种类。
     * 不同上界提供函数与属性时是真实歧义，不能使用具体对象成员的查找顺序消解。
     */
    private fun CallInfo.hasUpperBoundMemberReceiver(): Boolean =
        when (explicitReceiver?.coneTypeOrNull?.fullyExpandedType(session)) {
            is ConeTypeParameterType, is ConeTypeVariableType, is ConeIntersectionType -> true
            else -> false
        }

    /**
     * 返回类型限定符上、可见性过滤前的 static 函数重载集合。
     *
     * 官方语义只对无目标类型的独立命名函数值访问先做 static overload 歧义判断；
     * 本 helper 只决定该无目标类型特例。带目标类型的函数引用由独立 expected-type
     * 规约使用完整 discovery 选择声明并随后报告所选候选错误；显式类型实参、普通调用
     * 以及无目标类型的对象 receiver 仍先执行 accessibility 过滤。候选来源限定为
     * collector 已选中的同一最佳 tower group，并再次校验真实声明为 static 函数，
     * 避免把实例成员或其他 callable kind 引入该集合。
     */
    private fun CallInfo.preVisibilityStaticQualifierOverloadSet(
        discoveredFunctionValueCandidates: Collection<Candidate>,
    ): List<Candidate>? {
        if (!isStandaloneFunctionValueAccess() || resolutionMode.expectedType != null || hasExplicitTypeArguments) {
            return null
        }
        val receiver = explicitReceiver?.unwrapSmartcastExpression() ?: return null
        if (receiver.qualifierScopeOrNull(session, components.scopeSession) == null) return null

        val staticFunctionCandidates = discoveredFunctionValueCandidates.filter { candidate ->
            val function = candidate.symbol.takeIf { it.isBound }?.cfir as? CfirFunction
            function?.status?.isStatic == true
        }
        return staticFunctionCandidates.takeIf { candidates -> candidates.size > 1 }
    }

    /**
     * 无目标类型且没有显式类型实参时，若可访问的函数值候选全部是泛型函数，
     * 独立函数引用无法实例化其类型参数，应直接报告无法推断而不是重载歧义。
     */
    private fun CallInfo.isStandaloneGenericFunctionValueSet(candidates: Collection<Candidate>): Boolean {
        if (!isStandaloneFunctionValueAccess() || resolutionMode.expectedType != null || hasExplicitTypeArguments) {
            return false
        }
        if (candidates.isEmpty()) return false
        return candidates.all { candidate ->
            val function = candidate.symbol.takeIf { it.isBound }?.cfir as? CfirFunction
            function?.typeParameters?.isNotEmpty() == true
        }
    }

    /**
     * `Box.create()` 这类裸泛型类名静态成员调用属于调用推断错误。
     * 当 owner 泛型参数没有显式实参，且完全没有出现在可调用签名中时，
     * 调用上下文不可能为这些参数提供约束。
     * 构造器的 owner 类型参数由构造调用自身推断，不属于 static member qualifier 诊断。
     */
    private fun Candidate.hasUninferableBareStaticGenericQualifier(): Boolean {
        if (callInfo.callSite !is CfirFunctionCall) return false
        if (callInfo.callKind == CallKind.NamedValueAccess) return false
        val callable = symbol.cfir as? CfirCallableDeclaration ?: return false
        if (callable is CfirConstructor) return false
        if (callable is CfirEnumConstructor) return false
        // 属性值及其访问器属于成员查找/派生完成域，不是用户的裸泛型函数调用。
        if (callable is CfirProperty || callable is CfirPropertyAccessor) return false
        if (!callable.status.isStatic) return false

        val receiver = callInfo.explicitReceiver as? CfirQualifiedAccessExpression ?: return false
        if (receiver.typeArguments.isNotEmpty()) return false

        val owner = receiver.unwrapSmartcastExpression().resolvedQualifierClassifier(session)?.cfir
                as? CfirClassLikeDeclaration ?: return false
        val ownerTypeParameterSymbols = candidateBareStaticOuterTypeParameters(owner, receiver)
            .mapTo(linkedSetOf()) { it.symbol }
        if (ownerTypeParameterSymbols.isEmpty()) return false
        if (hasExplicitTypeArgumentsForBareStaticQualifier(ownerTypeParameterSymbols)) return false
        val expectedType = callInfo.resolutionMode.expectedType
        if (expectedType != null) {
            val returnType = components.returnTypeCalculator.tryCalculateReturnType(callable).coneType
            if (returnType.referencesAnyTypeParameter(ownerTypeParameterSymbols)) return false
        }

        val notFixedTypeVariables = system.currentStorage().notFixedTypeVariables
        if (notFixedTypeVariables.isEmpty()) return false

        // 这里必须以候选约束系统的最终状态为准。static extend/typealias/父类提升会在
        // fresh-variable 阶段把 qualifier owner 参数纳入同一个推断系统，重扫替换后的签名
        // 会把已经由实参或父类型映射固定的参数误判成不可推断。
        val storage = system.currentStorage()
        return freshVariables
            .asSequence()
            .filterIsInstance<ConeTypeParameterBasedTypeVariable>()
            .any { freshVariable ->
                if (freshVariable.typeParameterSymbol !in ownerTypeParameterSymbols) return@any false
                val fixedType = storage.fixedTypeVariables[freshVariable.typeConstructor] as? ConeCangJieType
                val variableWithConstraints = notFixedTypeVariables[freshVariable.typeConstructor]
                val lowerOrEqualTypes = fixedType?.let(::listOf)
                    ?: variableWithConstraints?.constraints
                        ?.filterNot { constraint -> constraint.kind.isUpper() }
                        ?.mapNotNull { constraint -> constraint.type as? ConeCangJieType }
                    ?: return@any false
                if (lowerOrEqualTypes.isEmpty()) return@any true

                val upperTypes = freshVariable.typeParameterSymbol.resolvedBounds
                    .map { bound -> substitutor.substituteOrSelf(bound.coneType) } +
                        variableWithConstraints?.constraints
                            ?.filter { constraint -> constraint.kind.isUpper() }
                            ?.mapNotNull { constraint -> constraint.type as? ConeCangJieType }
                            .orEmpty()
                upperTypes.isNotEmpty() && lowerOrEqualTypes.any { lowerType ->
                    upperTypes.any { upperType ->
                        !AbstractTypeChecker.isSubtypeOf(session.typeContext, lowerType, upperType)
                    }
                }
            }
    }

    /**
     * 显式类型实参已经按候选的 fresh-variable 参数序列绑定到裸 qualifier owner 时，
     * 该 qualifier 不再属于“泛型类型缺失类型实参”的场景。
     */
    private fun Candidate.hasExplicitTypeArgumentsForBareStaticQualifier(
        ownerTypeParameterSymbols: Set<CfirTypeParameterSymbol>,
    ): Boolean {
        val explicitCount = callInfo.typeArguments.count { it is CfirResolvedTypeRef }
        if (explicitCount == 0) return false

        val declaration = symbol.takeIf { it.isBound }?.cfir ?: return false
        val candidateTypeParameters = CfirCreateFreshTypeVariableSubstitutorStage
            .collectCandidateTypeParametersForFreshVariables(session, this, declaration)
        if (candidateTypeParameters.size != explicitCount) return false

        val explicitlyMappedSymbols = candidateTypeParameters.mapTo(linkedSetOf()) { it.symbol }
        return explicitlyMappedSymbols.containsAll(ownerTypeParameterSymbols)
    }

    /**
     * 官方 `GetAllGenericTys` 对 static member 使用 callable 的外层声明泛型。
     *
     * 普通 class static 成员的外层声明是 qualifier class；static extend 成员的外层
     * 声明是 owner extend，不能拿 qualifier class 的类型参数判断是否可推断。
     */
    private fun Candidate.candidateBareStaticOuterTypeParameters(
        owner: CfirClassLikeDeclaration,
        receiver: CfirQualifiedAccessExpression,
    ): List<CfirTypeParameterRef> {
        val callableSymbol = symbol as? CfirCallableSymbol<*> ?: return owner.typeParameters
        val ownerExtend = callableSymbol.getContainingExtend()
            ?.takeIf {
                session.accessibilityChecker.checkExtend(
                    it,
                    CfirAccessContext(
                        useSiteFile = components.file,
                        containingDeclarations = transformer.components.containingDeclarations,
                        kind = CfirAccessKind.EXTEND,
                    ),
                ) is CfirAccessibilityResult.Accessible
            }
        if (ownerExtend != null) return ownerExtend.typeParameters

        receiver.resolvedQualifierTypeAliasSymbol()?.cfir?.let { typeAlias ->
            val expandedType = typeAlias.expandedTypeRef.coneTypeOrNull ?: return emptyList()
            return typeAlias.typeParameters.filter { parameter ->
                expandedType.referencesTypeParameter(parameter.symbol)
            }
        }

        return owner.typeParameters
    }

    /** 若 qualifier 是已解析 typealias，则返回对应 typealias 符号。 */
    private fun CfirQualifiedAccessExpression.resolvedQualifierTypeAliasSymbol(): CfirTypeAliasSymbol? {
        val resolvedReference = calleeReference as? CfirResolvedNamedReference ?: return null
        return resolvedReference.resolvedSymbol as? CfirTypeAliasSymbol
    }

    /** 判断类型内部是否直接或间接引用指定类型参数符号。 */
    private fun ConeCangJieType.referencesTypeParameter(
        symbol: CfirTypeParameterSymbol,
    ): Boolean = contains { type ->
        type is ConeTypeParameterType && type.lookupTag.typeParameterSymbol == symbol
    }

    /** 判断类型内部是否引用给定类型参数符号集合中的任意一个。 */
    private fun ConeCangJieType.referencesAnyTypeParameter(
        symbols: Set<CfirTypeParameterSymbol>,
    ): Boolean = contains { type ->
        when (type) {
            is ConeTypeParameterType -> type.lookupTag.typeParameterSymbol in symbols
            is ConeTypeVariableType -> {
                val original = type.typeConstructor.originalTypeParameter as? ConeTypeParameterLookupTag
                original?.typeParameterSymbol in symbols
            }

            else -> false
        }
    }

    /**
     * 解析 `VArray` 实例的合成 `size` 属性访问。
     *
     * VArray size 是类型尺寸参数对应的内建只读属性，这里合成局部 property 符号并把访问类型写为 `Int64`。
     */
    private fun tryResolveVArraySizeAccess(
        qualifiedAccess: CfirQualifiedAccessExpression,
        callee: CfirNamedReference,
    ): CfirExpression? {
        if (callee.name.asString() != "size") return null
        qualifiedAccess.explicitReceiver
            ?.coneTypeOrNull
            ?.fullyExpandedType(session) as? ConeVArrayType ?: return null

        val propertySymbol = CfirPropertySymbol(CallableId(callee.name))
        val int64Type = ConePrimitiveType(PrimitiveTypeKind.INT64)
        buildProperty {
            source = callee.source ?: qualifiedAccess.source
            moduleData = session.moduleData
            resolvePhase = CfirResolvePhase.BODY_RESOLVE
            origin = CfirDeclarationOrigin.Synthetic.Default
            attributes = CfirDeclarationAttributes.EMPTY
            isLocal = true
            dispatchReceiverType = null
            symbol = propertySymbol
            status = CfirDeclarationStatusImpl()
            returnTypeRef = buildResolvedTypeRef {
                source = callee.source ?: qualifiedAccess.source
                coneType = int64Type
            }
            name = callee.name
            getter = null
            setter = null
        }
        qualifiedAccess.replaceCalleeReference(
            buildResolvedNamedReference {
                source = callee.source
                name = callee.name
                resolvedSymbol = propertySymbol
            }
        )
        qualifiedAccess.replaceConeTypeOrNull(int64Type)
        return qualifiedAccess
    }

    /**
     * 为 class-like 调用收集构造候选。
     *
     * 该入口先识别 typealias 到 VArray/Pointer/CString 的内建构造，再处理普通 class/typealias
     * 构造器 scope；enum 被当成函数调用时不创建构造候选，交由诊断路径报告。
     */
    private fun collectClassConstructorCandidates(
        functionCall: CfirFunctionCall,
        classifier: CfirClassLikeSymbol<*>,
        resolutionMode: ResolutionMode,
    ): ResolutionResult {
        val actualClassifier = (classifier as? CfirTypeAliasSymbol)?.fullyExpandedClass(session) ?: classifier
        actualClassifier.lazyResolveToPhase(CfirResolvePhase.CJMP_MATCHING)
        val actualDeclaration = actualClassifier.cfir
        if (actualDeclaration is CfirEnum) {
            return ResolutionResult(
                info = createClassifierCallInfo(functionCall, classifier, resolutionMode),
                applicability = CandidateApplicability.HIDDEN,
                candidates = emptyList(),
                forwardedDiagnostics = emptyList(),
            )
        }

        val constructorScope: CfirScope =
            if (classifier is CfirTypeAliasSymbol) {
                classifier.cfir.scopeProvider
                    .getTypealiasConstructorScope(classifier.cfir, session, components.scopeSession)
            } else {
                // 对位 K2 ConstructorProcessing.scopeForConstructors：名字发现使用声明模板与词法代换。
                // 源码实参属于 MapTypeArguments / Fresh 阶段；不能先在 scope 应用一次，
                // 再把调用处同身份的外层类型参数作为原 owner 参数进行第二次签名代换。
                val ownerTypeArguments = actualDeclaration.typeParameters.map { it.symbol.constructType() }
                val constructedType =
                    classifierSubstitutorForCall(functionCall, classifier)
                        .substituteOrSelf(actualClassifier.constructType(ownerTypeArguments))
                val declaredMemberScope =
                    session.cangjieScopeProvider.getUseSiteMemberScope(
                        classSymbol = actualClassifier as CfirClassDeclarationSymbol<*>,
                        useSiteSession = session,
                        scopeSession = components.scopeSession,
                        ownerType = constructedType,
                        dispatchReceiverType = constructedType,
                        scopeKind = CfirClassMemberScopeKind.DECLARATION_SITE,
                        memberRequiredPhase = CfirResolvePhase.CJMP_MATCHING,
                    )
                CfirClassSubstitutionScope(session, declaredMemberScope, constructedType)
            }
        val constructorSymbols = buildList {
            constructorScope.processDeclaredConstructors(::add)
        }
        if (constructorSymbols.isEmpty()) {
            return ResolutionResult(
                info = createClassifierCallInfo(functionCall, classifier, resolutionMode),
                applicability = CandidateApplicability.HIDDEN,
                candidates = emptyList(),
                forwardedDiagnostics = emptyList(),
            )
        }

        val callInfo = createClassifierCallInfo(functionCall, classifier, resolutionMode)
        val candidateFactory = CandidateFactory(transformer.resolutionContext, callInfo)
        val constructorCandidates = constructorSymbols.mapNotNull { constructorSymbol ->
            if (constructorSymbol.cfir.exportFacts.hasUnexportedSignature) return@mapNotNull null
            val precheck = prefilterConstructorVisibilityBeforeCreateCandidate(
                session = session,
                callInfo = callInfo,
                constructorSymbol = constructorSymbol,
                originScope = constructorScope,
            ) ?: return@mapNotNull null
            candidateFactory.createCandidate(
                callInfo = callInfo,
                symbol = constructorSymbol,
                originScope = constructorScope,
                accessibilityResult = precheck,
            )
        }
        val (reducedCandidates, applicability) = reduceCollectedCandidates(
            candidates = constructorCandidates,
            // 这些候选是当前函数内即时创建的，在构造 createCandidate 前已按
            // TowerLevelHandler 等价语义做了可见性预分派（prefilterConstructorVisibilityBeforeCreateCandidate）；
            // 余下步骤仍需先完整处理后再根据适用性做筛选。
            collectorApplicability = CandidateApplicability.HIDDEN,
            isCandidateSuccessful = Candidate::isSuccessful,
            candidateApplicability = Candidate::lowestApplicability,
            fullyProcessCandidate = { candidate ->
                components.resolutionStageRunner.fullyProcessCandidate(candidate, transformer.resolutionContext)
            },
            chooseMostSpecific = { currentCandidates ->
                if (transformer.resolutionContext.candidateProcessingModeFor(callInfo.callSite) == CandidateProcessingMode.ARGUMENT_SHAPE) {
                    return@reduceCollectedCandidates currentCandidates
                }
                reduceConstructorCandidatesByOwnerTypeInference(
                    candidates = currentCandidates,
                    ownerTypeParameters = actualDeclaration.typeParameters,
                    hasExplicitTypeArguments = functionCall.typeArguments.isNotEmpty(),
                )?.let { return@reduceCollectedCandidates it }
                currentCandidates.singleOrNull()?.let(::setOf)
                    ?: conflictResolver.chooseMaximallySpecificCandidates(currentCandidates)
            },
        )
        return ResolutionResult(
            info = callInfo,
            applicability = applicability,
            candidates = reducedCandidates,
            forwardedDiagnostics = emptyList(),
        ).reduceCandidatesByLambdaBody(functionCall)
    }

    /**
     * 裸泛型 owner 的构造调用需要优先保留能约束 owner 类型参数的候选。
     *
     * 官方实例化检查以构造出的 nominal 类型实参为事实来源，随后检查该实例化下
     * 所有成员签名是否冲突；因此 `A(0)` 这类调用不能让不含 `T` 的 `init(Int64)`
     * 抢走结果类型代表，否则 owner `T` 会在 completion 阶段退化成“无法推断”。
     */
    private fun reduceConstructorCandidatesByOwnerTypeInference(
        candidates: Set<Candidate>,
        hasExplicitTypeArguments: Boolean,
    ): Set<Candidate>? {
        if (hasExplicitTypeArguments || candidates.size <= 1) return null
        val ownerClassSymbols = candidates.map { candidate ->
            if (candidate.symbol.takeIf(CfirBasedSymbol<*>::isBound)?.cfir !is CfirConstructor) return null
            candidate.symbol.getContainingClass() ?: return null
        }
        val ownerClassIds = ownerClassSymbols.mapTo(linkedSetOf()) { it.classId }
        if (ownerClassIds.size != 1) return null
        val ownerDeclaration = ownerClassSymbols.first().cfir as? CfirClassLikeDeclaration ?: return null
        return reduceConstructorCandidatesByOwnerTypeInference(
            candidates = candidates,
            ownerTypeParameters = ownerDeclaration.typeParameters,
            hasExplicitTypeArguments = hasExplicitTypeArguments,
        )
    }

    private fun reduceConstructorCandidatesByOwnerTypeInference(
        candidates: Set<Candidate>,
        ownerTypeParameters: List<CfirTypeParameterRef>,
        hasExplicitTypeArguments: Boolean,
    ): Set<Candidate>? {
        if (hasExplicitTypeArguments || candidates.size <= 1 || ownerTypeParameters.isEmpty()) return null
        if (candidates.any { it.symbol.takeIf(CfirBasedSymbol<*>::isBound)?.cfir !is CfirConstructor }) return null

        val ownerTypeParameterSymbols = ownerTypeParameters.mapTo(linkedSetOf()) { it.symbol }
        val constrainingCandidates = candidates.filterTo(linkedSetOf()) { candidate ->
            val constructor = candidate.symbol.cfir as? CfirConstructor ?: return@filterTo false
            constructor.valueParameters.any { parameter ->
                parameter.returnTypeRef.coneTypeOrNull?.referencesAnyTypeParameter(ownerTypeParameterSymbols) == true
            }
        }
        return constrainingCandidates.takeIf { it.isNotEmpty() && it.size < candidates.size }
    }

    /**
     * 收集 `std.core.composition<T1, T2, T3>` 的 compiler-core 候选。
     *
     * 官方定义的固定形状是
     * `(T1 -> T2, T2 -> T3) -> T1 -> T3`。该声明是 `~>` 解糖的内部目标，
     * 不是用户可见的普通顶层函数；因此以合成声明承载统一的泛型推断、参数映射和
     * lambda 完成流程，而不依赖当前 std.core cjo 是否导出该内部符号。
     */
    private fun collectCompilerCoreCompositionCandidates(
        functionCall: CfirFunctionCall,
        name: Name,
        resolutionMode: ResolutionMode,
    ): ResolutionResult {
        val callInfo = createCompilerCoreIntrinsicCallInfo(functionCall, name, resolutionMode)
        val candidateFactory = CandidateFactory(transformer.resolutionContext, callInfo)
        val candidate = candidateFactory.createCompilerCoreCompositionCandidate(callInfo)
        val (reducedCandidates, applicability) = reduceCollectedCandidates(
            candidates = listOf(candidate),
            collectorApplicability = CandidateApplicability.HIDDEN,
            isCandidateSuccessful = Candidate::isSuccessful,
            candidateApplicability = Candidate::lowestApplicability,
            fullyProcessCandidate = { currentCandidate ->
                components.resolutionStageRunner.fullyProcessCandidate(currentCandidate, transformer.resolutionContext)
            },
            chooseMostSpecific = { currentCandidates -> currentCandidates },
        )
        return ResolutionResult(
            info = callInfo,
            applicability = applicability,
            candidates = reducedCandidates,
            forwardedDiagnostics = emptyList(),
        ).reduceCandidatesByLambdaBody(functionCall)
    }

    /** 为 class-like 构造调用创建统一 [CallInfo]。 */
    private fun createClassifierCallInfo(
        functionCall: CfirFunctionCall,
        classifier: CfirClassLikeSymbol<*>,
        resolutionMode: ResolutionMode,
    ): CallInfo = CallInfo(
        callSite = functionCall,
        callKind = CallKind.Function,
        name = classifier.name,
        origin = functionCall.origin,
        explicitReceiver = functionCall.explicitReceiver,
        arguments = functionCall.argumentList.arguments,
        isUsedAsGetClassReceiver = false,
        typeArguments = functionCall.typeArguments,
        session = session,
        containingFile = components.file,
        containingDeclarations = transformer.components.containingDeclarations,
        resolutionMode = resolutionMode,
    )

    /** 为 compiler-core intrinsic 创建与源码调用共享的 [CallInfo]。 */
    private fun createCompilerCoreIntrinsicCallInfo(
        functionCall: CfirFunctionCall,
        name: Name,
        resolutionMode: ResolutionMode,
    ): CallInfo = CallInfo(
        callSite = functionCall,
        callKind = CallKind.Function,
        name = name,
        origin = functionCall.origin,
        explicitReceiver = null,
        arguments = functionCall.argumentList.arguments,
        isUsedAsGetClassReceiver = false,
        typeArguments = functionCall.typeArguments,
        session = session,
        containingFile = components.file,
        containingDeclarations = transformer.components.containingDeclarations,
        resolutionMode = resolutionMode,
    )

    /** 为委托构造调用创建只面向目标声明构造器集合的 [CallInfo]。 */
    private fun createDelegatingConstructorCallInfo(
        functionCall: CfirFunctionCall,
        targetDeclaration: CfirClassDeclaration,
        resolutionMode: ResolutionMode,
    ): CallInfo = CallInfo(
        callSite = functionCall,
        callKind = CallKind.DelegatingConstructorCall,
        name = targetDeclaration.name,
        origin = functionCall.origin,
        explicitReceiver = null,
        arguments = functionCall.argumentList.arguments,
        isUsedAsGetClassReceiver = false,
        typeArguments = functionCall.typeArguments,
        session = session,
        containingFile = components.file,
        containingDeclarations = transformer.components.containingDeclarations,
        resolutionMode = resolutionMode,
    )

    /**
     * 判断显式 receiver 裸名访问是否需要延迟到外层成员调用共同完成。
     *
     * 无参 enum constructor 可写成 `T1.a16(arg)`，其中 enum owner 的类型实参要由外层成员
     * 调用实参反推，不能先按独立 receiver 完成。但类型参数、class-like qualifier 和导入包
     * qualifier 也具有同样的裸名语法，必须保留 `ReceiverResolution` 语义进入正常 qualifier
     * 解析；否则 `U.foo()` 这类泛型静态访问会在左侧 `U` 处退化为普通未解析名称。
     */
    fun isContextDependentBareEnumConstructorReceiverCandidate(expression: CfirExpression): Boolean {
        val access = expression as? CfirQualifiedAccessExpression ?: return false
        if (access is CfirFunctionCall) return false
        if (access.explicitReceiver != null) return false
        if (access.typeArguments.isNotEmpty()) return false
        val callee = access.calleeReference as? CfirNamedReference ?: return false
        val name = callee.name

        if (components.file.resolveImportedPackageQualifier(name, session) != null) return false
        if (towerResolver.findTypeParameters(name).isNotEmpty()) return false
        if (towerResolver
                .findClassifiers(name)
                .any { it.isValidClassifierExpression(isUsedAsReceiver = true) }
        ) {
            return false
        }
        if (!components.file.hasExplicitSimpleImportBinding(name, session) &&
            isKnownTopLevelPackageNamespace(name) &&
            collectEnumConstructorsForBareNamePattern(name, access.source).isEmpty()
        ) {
            return false
        }
        return true
    }

    /**
     * 查找可能被当前调用语法当成构造调用目标的 classifier。
     *
     * 有显式 receiver 时在 qualifier 的静态 scope 中查找；裸名调用统一走 tower 中已经
     * 安装的文件、包、显式 import 与默认 import scope。
     */
    private fun findClassifierForCall(
        qualifiedAccess: CfirQualifiedAccessExpression,
        name: Name,
    ): CfirClassLikeSymbol<*>? {
        val explicitReceiver = qualifiedAccess.explicitReceiver
        return if (explicitReceiver != null) {
            findClassifierInQualifierScope(explicitReceiver, name)
        } else {
            towerResolver.findClassifiers(name)
                .filterIsInstance<CfirClassLikeSymbol<*>>()
                .firstOrNull()
        }
    }

    /**
     * 在 qualifier 的静态作用域中按名称查找嵌套 classifier。
     *
     * receiver 会先去掉 smartcast 包装，再通过 qualifier scope 访问静态 class-like 成员。
     */
    private fun findClassifierInQualifierScope(
        receiver: CfirExpression,
        name: Name,
    ): CfirClassLikeSymbol<*>? = qualifierClassifierCandidates(receiver, name)
        .firstOrNull()
        ?.symbol as? CfirClassLikeSymbol<*>

    /** 通过统一 type candidate collector 查找 qualifier scope 中的 classifier。 */
    private fun qualifierClassifierCandidates(
        receiver: CfirExpression,
        name: Name,
    ): List<CfirTypeCandidateCollector.TypeCandidate> {
        val unwrappedReceiver = receiver.unwrapSmartcastExpression()
        val scopes = sequenceOf(
            unwrappedReceiver.importedPackageQualifierScopeOrNull(components.file, session),
            unwrappedReceiver.qualifierScopeOrNull(session, components.scopeSession),
        ).filterNotNull().toList()
        if (scopes.isEmpty()) return emptyList()
        return CfirTypeCandidateCollector(
            session = session,
            context = CfirAccessContext(
                useSiteFile = components.file,
                containingDeclarations = components.containingDeclarations,
                receiverType = unwrappedReceiver.coneTypeOrNull,
                qualifierSymbol = unwrappedReceiver.resolvedQualifierClassifier(session),
                kind = CfirAccessKind.TYPE,
            ),
        ).firstVisibleScopeCandidates(scopes, name)
    }

    /** 返回构造目标 classifier 在当前查找位置携带的 use-site substitutor。 */
    private fun classifierSubstitutorForCall(
        access: CfirQualifiedAccessExpression,
        classifier: CfirClassLikeSymbol<*>,
    ): ConeSubstitutor {
        val explicitReceiver =
            access.explicitReceiver ?: return towerResolver.findClassifierSubstitutor(classifier.name, classifier)
        return qualifierClassifierCandidates(explicitReceiver, classifier.name)
            .firstOrNull { it.symbol == classifier }
            ?.substitutor
            ?: ConeSubstitutor.Empty
    }

    /**
     * 保留候选收集阶段算出的适用性与诊断，只替换 enum 值访问可消费的候选集合。
     */
    private fun ResolutionResult.withCandidates(candidates: Collection<Candidate>): ResolutionResult =
        copy(candidates = candidates)

    /** 判断 classifier 是否能作为表达式出现；type parameter 只允许在 receiver 语境中使用。 */
    private fun CfirClassifierSymbol<*>.isValidClassifierExpression(isUsedAsReceiver: Boolean): Boolean =
        this is CfirClassLikeSymbol<*> || (isUsedAsReceiver && this is CfirTypeParameterSymbol)

    /**
     * 为单个候选或空候选构造错误 callee reference。
     *
     * 未解析/隐藏候选会创建错误候选以承载诊断；已有候选上的适用性错误则保留原候选，
     * 让后续阶段仍能读取候选信息。
     */
    private fun createErrorReferenceForSingleCandidate(
        candidate: Candidate?,
        diagnostic: ConeDiagnostic,
        callInfo: CallInfo,
        source: org.cangnova.cangjie.source.CjSourceElement?,
    ): CfirNamedReference {
        if (candidate == null) {
            return createErrorReferenceWithErrorCandidate(
                callInfo = callInfo,
                diagnostic = diagnostic,
                source = source,
                resolutionContext = transformer.resolutionContext,
                resolutionStageRunner = components.resolutionStageRunner,
            )
        } else {
            return when (diagnostic) {
                is ConeUnresolvedError,
                is ConeHiddenCandidateError,
                    -> createErrorReferenceWithErrorCandidate(
                    callInfo = callInfo,
                    diagnostic = diagnostic,
                    source = source,
                    resolutionContext = transformer.resolutionContext,
                    resolutionStageRunner = components.resolutionStageRunner,
                )

                else -> createErrorReferenceWithExistingCandidate(
                    candidate = candidate,
                    diagnostic = diagnostic,
                    source = source,
                    resolutionContext = transformer.resolutionContext,
                    resolutionStageRunner = components.resolutionStageRunner,
                )
            }
        }
    }

    /**
     * 名字已发现但全部目标被访问控制排除时，判定形态过滤是否已经决定了诊断。
     *
     * 官方按 `Attribute::STATIC` 逐个擦除目标，只有擦除后目标集为空才报告形态诊断；
     * 因此这里要求排除结果**全部**携带形态错误——任何一个形态合法的目标存活，都会让诊断
     * 回落到调用 no-match。
     */
    private fun List<CfirCallableLookupOutcome.Excluded>.dominatingMemberAccessFormError(
        callInfo: CallInfo,
        context: ResolutionContext,
    ): CfirMemberAccessFormError? {
        val formErrors = mapNotNull { outcome ->
            memberAccessFormError(outcome.symbol, callInfo, callInfo.explicitReceiver, context)
        }
        return formErrors.takeIf { it.size == size }?.firstOrNull()
    }

    /**
     * 构造成员访问形态错误的错误引用。
     *
     * 官方在成员发现阶段报告该诊断，此时没有任何候选能参与 overload 解析；但
     * [ConeObjectCannotAccessStaticMemberError] / [ConeIllegalAccessNonStaticMemberError]
     * 以候选作为结构化上下文，因此先用同一 [callInfo] 建立承载候选的错误引用。
     */
    private fun createErrorReferenceForMemberAccessFormError(
        error: CfirMemberAccessFormError,
        callInfo: CallInfo,
        source: org.cangnova.cangjie.source.CjSourceElement?,
    ): CfirNamedReference {
        val context = transformer.resolutionContext
        val candidate = components.resolutionStageRunner.createErrorCandidate(
            callInfo,
            context,
            ConeUnreportedDuplicateDiagnostic(ConeSimpleDiagnostic("member access form error")),
        )
        val diagnostic = when (error) {
            is CfirMemberAccessFormError.ObjectAccessedStaticMember ->
                ConeObjectCannotAccessStaticMemberError(error.memberName, candidate)

            is CfirMemberAccessFormError.TypeQualifierAccessedNonStaticMember ->
                ConeIllegalAccessNonStaticMemberError(error.memberName, candidate)
        }
        return CfirErrorReferenceWithCandidate(source, callInfo.name, candidate, diagnostic)
    }

    /** 调用候选收集与规约的结果包。 */
    private data class ResolutionResult(
        /** 当前调用的结构化解析输入。 */
        val info: CallInfo,
        /** 候选集合整体适用性。 */
        val applicability: CandidateApplicability,
        /** 已按适用性和最具体规则规约后的候选集合。 */
        val candidates: Collection<Candidate>,
        /** tower resolver 转发出的非候选诊断。 */
        val forwardedDiagnostics: List<ResolutionDiagnostic>,
        /** 名字已发现但未创建 Candidate 的结构化 callable 查找结果。 */
        val callableLookupOutcomes: List<CfirCallableLookupOutcome.Excluded> = emptyList(),
    ) {
        /** 当前名称已有被排除的结构性 callable，最终无可用候选时由它们产生 no-match。 */
        val hasExcludedCallableLookup: Boolean
            get() = callableLookupOutcomes.isNotEmpty()
    }

    /** 将内建 resolver 的结果接回普通调用 resolver 的 lambda 规约流程。 */
    private fun CfirBuiltInCallResolution.toResolutionResult(
        callSite: CfirFunctionCall,
    ): ResolutionResult = ResolutionResult(
        info = info,
        applicability = applicability,
        candidates = candidates,
        forwardedDiagnostics = emptyList(),
    ).reduceCandidatesByLambdaBody(callSite)

    /**
     * 对已规约候选集合继续执行 lambda body 重载缩减，并同步候选集合整体适用性。
     *
     * 普通 tower 候选、class constructor fallback 和内建 constructor 都会先各自完成
     * stage 规约；若候选仍只能由 lambda body 目标类型区分，就必须进入同一个
     * overload-by-lambda owner，而不能只让普通 tower 路径拥有该能力。
     */
    private fun ResolutionResult.reduceCandidatesByLambdaBody(
        callSite: CfirQualifiedAccessExpression,
    ): ResolutionResult {
        if (transformer.resolutionContext.candidateProcessingModeFor(info.callSite) == CandidateProcessingMode.ARGUMENT_SHAPE) {
            return this
        }
        if (!components.context.shouldReduceOverloadByLambdaCandidates()) return this

        val candidateSet = candidates.toSet()
        val reducedCandidates = overloadByLambdaBodyResolver.reduceCandidates(callSite, candidateSet)
        if (reducedCandidates == candidateSet) return this

        return copy(
            applicability = reducedCandidates.normalizedReductionApplicability(applicability),
            candidates = reducedCandidates,
        )
    }

    /** 由候选集合当前诊断状态重新计算整体规约适用性。 */
    private fun Collection<Candidate>.normalizedReductionApplicability(
        fallback: CandidateApplicability,
    ): CandidateApplicability =
        maxOfOrNull { candidate ->
            normalizeReductionApplicability(
                isSuccessful = candidate.isSuccessful,
                applicability = candidate.lowestApplicability,
            )
        } ?: fallback
}

/** overload candidate set 中的一个候选及其是否属于当前最佳候选集合。 */
data class OverloadCandidate(val candidate: Candidate, val isInBestCandidates: Boolean)

/**
 * 通用候选集合规约工具。
 *
 * 调用方提供候选成功判定、适用性读取、完整 stage 处理和最具体候选选择逻辑；
 * 本函数负责按 collector 适用性、候选适用性分组和错误成功状态返回最终集合。
 */
@OptIn(ApplicabilityDetail::class)
internal fun <T> reduceCollectedCandidates(
    candidates: Collection<T>,
    collectorApplicability: CandidateApplicability,
    isCandidateSuccessful: (T) -> Boolean,
    candidateApplicability: (T) -> CandidateApplicability,
    fullyProcessCandidate: (T) -> Unit,
    chooseMostSpecific: (Set<T>) -> Set<T>,
): Pair<Set<T>, CandidateApplicability> {
    if (candidates.isEmpty()) {
        return emptySet<T>() to collectorApplicability
    }

    val candidateSet = candidates.toSet()
    if (collectorApplicability.isSuccess) {
        return chooseMostSpecific(candidateSet) to collectorApplicability
    }

    if (candidateSet.size == 1) {
        val candidate = candidateSet.single()
        fullyProcessCandidate(candidate)
        return setOf(candidate) to normalizeReductionApplicability(
            isSuccessful = isCandidateSuccessful(candidate),
            applicability = candidateApplicability(candidate),
        )
    }

    val groupedByApplicability = candidateSet.groupBy { candidate ->
        fullyProcessCandidate(candidate)
        normalizeReductionApplicability(
            isSuccessful = isCandidateSuccessful(candidate),
            applicability = candidateApplicability(candidate),
        )
    }
    val selectedGroup = groupedByApplicability.maxBy { it.key }
    return chooseMostSpecific(selectedGroup.value.toSet()) to selectedGroup.key
}

/**
 * 归一化候选规约后的适用性。
 *
 * 候选 stage 报告成功或原适用性本身失败时保持原值；否则把“已解析但内部有错误”
 * 标记成 [CandidateApplicability.RESOLVED_WITH_ERROR]。
 */
@OptIn(ApplicabilityDetail::class)
private fun normalizeReductionApplicability(
    isSuccessful: Boolean,
    applicability: CandidateApplicability,
): CandidateApplicability {
    if (isSuccessful || !applicability.isSuccess) {
        return applicability
    }

    return CandidateApplicability.RESOLVED_WITH_ERROR
}

/**
 * 收集所有候选的 tower collector。
 *
 * 与普通 collector 不同，该 collector 不在某个 tower group 停止，而是把每个 symbol 的首个候选保存下来，
 * 供 IDE/分析 API 查看完整 overload set。
 */
class AllCandidatesCollector(
    components: BodyResolveComponents,
    resolutionStageRunner: ResolutionStageRunner
) : CfirAllCandidatesCollector(
    components as CfirAbstractBodyResolveTransformer.BodyResolveTransformerComponents,
    resolutionStageRunner
) {
    /** 按 symbol 与完整 lookup provenance 共同去重保存所有结构候选。 */
    private val allCandidatesMap = mutableMapOf<CfirCandidateLookupIdentity, Candidate>()

    /** 记录候选后继续执行普通 collector 的适用性处理。 */
    override fun consumeCandidate(
        group: CfirTowerGroup,
        candidate: Candidate,
        context: ResolutionContext
    ): CandidateApplicability {
        allCandidatesMap.getOrPut(candidate.lookupIdentity()) { candidate }
        return super.consumeCandidate(group, candidate, context)
    }

    /** 收集全部候选时永不在当前 tower group 提前停止。 */
    override fun shouldStopAtTheGroup(group: CfirTowerGroup): Boolean = false

    /** 返回按符号去重后的全部候选集合。 */
    val allCandidates: Collection<Candidate>
        get() = allCandidatesMap.values
}
