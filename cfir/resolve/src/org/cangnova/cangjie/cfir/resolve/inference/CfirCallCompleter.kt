package org.cangnova.cangjie.cfir.resolve.inference

import org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.references.CfirResolvedBuiltinOperatorReference
import org.cangnova.cangjie.cfir.resolve.expandedArrayLiteralElementType
import org.cangnova.cangjie.cfir.resolvedTypeFromPrototype
import org.cangnova.cangjie.cfir.CfirLookupTrackerComponent
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.SessionHolder
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction
import org.cangnova.cangjie.cfir.declarations.CfirEnumConstructor
import org.cangnova.cangjie.cfir.declarations.CfirErrorFunction
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirValueParameter
import org.cangnova.cangjie.cfir.declarations.hasOmittedLambdaParameterType
import org.cangnova.cangjie.cfir.resolve.calls.CfirLambdaParameterTypingFailure
import org.cangnova.cangjie.cfir.resolve.calls.lambdaParameterTypingFailure
import org.cangnova.cangjie.cfir.diagnostic.ConeCannotInferValueParameterType
import org.cangnova.cangjie.cfir.diagnostic.ConePointerUnknowGenericTypeError
import org.cangnova.cangjie.cfir.diagnostic.ConeUnableToInferExpressionTypeError
import org.cangnova.cangjie.cfir.expressions.CfirAnnotationCall
import org.cangnova.cangjie.cfir.expressions.CfirAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCallOrigin
import org.cangnova.cangjie.cfir.expressions.CfirQualifiedAccessExpression
import org.cangnova.cangjie.cfir.expressions.CfirResolvable
import org.cangnova.cangjie.cfir.expressions.CfirSpawnExpression
import org.cangnova.cangjie.cfir.lookupTracker
import org.cangnova.cangjie.cfir.resolve.ResolutionMode
import org.cangnova.cangjie.cfir.resolve.body.CfirAbstractBodyResolveTransformer
import org.cangnova.cangjie.cfir.resolve.body.CfirAbstractBodyResolveTransformerDispatcher
import org.cangnova.cangjie.cfir.resolve.calls.ConeAtomWithCandidate
import org.cangnova.cangjie.cfir.resolve.calls.ConeResolutionAtom
import org.cangnova.cangjie.cfir.resolve.calls.ConeResolvedLambdaAtom
import org.cangnova.cangjie.cfir.resolve.calls.ConeSimpleLeafResolutionAtom
import org.cangnova.cangjie.cfir.resolve.calls.ResolutionContext
import org.cangnova.cangjie.cfir.resolve.calls.shouldUseExpectedTypeForEnumConstructor
import org.cangnova.cangjie.cfir.resolve.calls.shouldUseExpectedTypeForBuiltinPointerConstructor
import org.cangnova.cangjie.cfir.resolve.calls.builtinPointerExpectedTypeArgument
import org.cangnova.cangjie.cfir.resolve.calls.addExpectedEnumOwnerConstraints
import org.cangnova.cangjie.cfir.resolve.calls.candidate.Candidate
import org.cangnova.cangjie.cfir.resolve.calls.canUseOperatorExpectedReturnType
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CallKind
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CfirErrorReferenceWithCandidate
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CfirNamedReferenceWithCandidate
import org.cangnova.cangjie.cfir.resolve.calls.candidate.processCandidatesAndPostponedAtoms
import org.cangnova.cangjie.cfir.resolve.calls.stages.TypeArgumentMapping
import org.cangnova.cangjie.cfir.resolve.calls.substituteExplicitTypeArgumentConstraints
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.declarations.instantiatedQualifierOwnerType
import org.cangnova.cangjie.cfir.resolve.inference.model.ConeDeclaredUpperBoundConstraintPosition
import org.cangnova.cangjie.cfir.resolve.inference.model.ConeExplicitTypeParameterConstraintPosition
import org.cangnova.cangjie.cfir.resolve.inference.model.ConeArgumentConstraintPosition
import org.cangnova.cangjie.cfir.resolve.inference.model.ConeExpectedTypeConstraintPosition
import org.cangnova.cangjie.cfir.resolve.initialTypeOfCandidate
import org.cangnova.cangjie.cfir.resolve.toSymbol
import org.cangnova.cangjie.cfir.resolve.toErrorReference
import org.cangnova.cangjie.cfir.resolve.transformers.body.resolve.resultType
import org.cangnova.cangjie.cfir.resolve.typeFromCallee
import org.cangnova.cangjie.cfir.resovle.calls.ConeTypeVariableForLambdaReturnType
import org.cangnova.cangjie.cfir.scopes.impl.typeAliasConstructorInfo
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.resolve.providers.cfirProvider
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirValueParameterSymbol
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterType
import org.cangnova.cangjie.cfir.types.CfirImplicitTypeRef
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.ConeAnyType
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.ConeClassifierType
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeEnumType
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.ConeStubType
import org.cangnova.cangjie.cfir.types.ConeFunctionType
import org.cangnova.cangjie.cfir.types.ConeLookupTagBasedType
import org.cangnova.cangjie.cfir.types.ConePointerType
import org.cangnova.cangjie.cfir.types.ConeRigidType
import org.cangnova.cangjie.cfir.types.ConeSimpleCangJieType
import org.cangnova.cangjie.cfir.types.ConeTupleType
import org.cangnova.cangjie.cfir.types.ConeTypeAliasType
import org.cangnova.cangjie.cfir.types.ConeTypeVariableType
import org.cangnova.cangjie.cfir.types.ConeVArrayType
import org.cangnova.cangjie.cfir.types.ConeUnreportedDuplicateDiagnostic
import org.cangnova.cangjie.cfir.types.StdlibClassIds
import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor
import org.cangnova.cangjie.cfir.resolve.substitution.asCone
import org.cangnova.cangjie.cfir.types.builder.buildErrorTypeRef
import org.cangnova.cangjie.cfir.types.builder.buildResolvedTypeRef
import org.cangnova.cangjie.cfir.types.classId
import org.cangnova.cangjie.cfir.types.asCone
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.coneTypeSafe
import org.cangnova.cangjie.cfir.types.contains
import org.cangnova.cangjie.cfir.types.arrayLiteralElementType
import org.cangnova.cangjie.cfir.types.isOption
import org.cangnova.cangjie.cfir.types.optionElementType
import org.cangnova.cangjie.cfir.resolve.substitution.createTypeSubstitutorByTypeConstructor
import org.cangnova.cangjie.cfir.types.expandedClassIdOrPrimitiveClassId
import org.cangnova.cangjie.cfir.types.type
import org.cangnova.cangjie.cfir.types.typeApproximator
import org.cangnova.cangjie.cfir.types.typeContext
import org.cangnova.cangjie.cfir.visitors.transformSingle
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.resolve.calls.inference.addEqualityConstraintIfCompatible
import org.cangnova.cangjie.resolve.calls.inference.addSubtypeConstraintIfCompatible
import org.cangnova.cangjie.resolve.calls.inference.buildAbstractResultingSubstitutor
import org.cangnova.cangjie.resolve.calls.inference.buildCurrentSubstitutor
import org.cangnova.cangjie.resolve.calls.inference.components.ConstraintSystemCompletionMode
import org.cangnova.cangjie.resolve.calls.inference.components.PostponedArgumentInputTypesResolver
import org.cangnova.cangjie.resolve.calls.inference.model.ConstraintMismatch
import org.cangnova.cangjie.resolve.calls.inference.model.ConstraintStorage
import org.cangnova.cangjie.source.CjFakeSourceElementKind
import org.cangnova.cangjie.source.CjSourceElement
import org.cangnova.cangjie.source.fakeElement
import org.cangnova.cangjie.type.AbstractTypeChecker
import org.cangnova.cangjie.type.model.TypeConstructorMarker
import org.cangnova.cangjie.type.model.safeSubstitute
import org.cangnova.cangjie.types.TypeApproximatorConfiguration
import org.cangnova.cangjie.utils.runIf

/** 仅真实 FULL completion 返回后产生的 authority；普通 factory 的非空 CS 不授予 receipt。 */
internal sealed interface CfirFullCompletionAuthority {
    val candidate: Candidate
    val root: CfirExpression
    val system: org.cangnova.cangjie.resolve.calls.inference.model.ConstraintSystemImpl
    val generation: Any
    val writerEpoch: Any
}

/**
 * CFIR 调用完成器。
 *
 * 该组件位于函数体解析与约束系统之间，负责把候选调用在 tower resolve 阶段收集到的约束
 * 推进到完整或部分完成状态，并把最终替换结果写回调用表达式、lambda 参数、返回类型以及 lookup tracker。
 */
class CfirCallCompleter(
    /** 当前函数体解析调度器，用于访问 body resolve 上下文、声明转换器和当前推断会话。 */
    private val transformer: CfirAbstractBodyResolveTransformerDispatcher,
    /** 调用完成所依赖的 body resolve 组件集合，包括 session、scope、数据流分析器与类型近似器。 */
    private val components: CfirAbstractBodyResolveTransformer.BodyResolveTransformerComponents,
) : SessionHolder {
    /** 当前 CFIR 会话，作为类型上下文、provider、lookup tracker 和推断组件的统一入口。 */
    override val session: CfirSession = components.session

    /** 当前 body resolve 上下文中的推断会话，用于处理 PCLA 与部分完成调用。 */
    private val inferenceSession
        get() = transformer.context.inferenceSession

    /** 约束系统完成器，执行固定类型变量、分析 postponed atom 与构造最终 substitutor 的核心流程。 */
    val completer: ConstraintSystemCompleter = ConstraintSystemCompleter(components)

    /**
     * 完成一个已经选出候选的 CFIR 调用表达式。
     *
     * 方法会先写入候选初始返回类型，再根据期望类型、enum sugar、typealias 构造器、
     * synthetic function 和 PCLA 场景补充约束；随后按候选计算出的完成模式执行完整或部分完成。
     * 返回值保持原表达式类型，必要时通过 completion writer 原地替换其中的类型引用。
     */
    fun <T> completeCall(
        call: T,
        resolutionMode: ResolutionMode,
        skipEvenPartialCompletion: Boolean = false,
    ): T where T : CfirResolvable, T : CfirExpression {
        if (call.calleeReference is org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder) {
            transformer.context.implicitTypeComputationScope?.let { scope -> scope.graph.recordRejectedSourceCall(scope, call) }
        }
        return completeCallImpl(call, resolutionMode, skipEvenPartialCompletion)
    }

    /**
     * 迟到 source operand 的 completion 准入。实际 BUILDING/frame/selection 才进入正常推断；
     * 已完成值只消费原 terminal 或 FULL receipt，未获准的 frozen/foreign 引用原样保留。
     */
    internal fun <T> tryCompletePendingSourceCall(call: T, resolutionMode: ResolutionMode): Boolean
        where T : CfirExpression, T : CfirResolvable {
        val reference = call.calleeReference
        if (reference !is CfirNamedReferenceWithCandidate) {
            if (reference is CfirDiagnosticHolder ||
                reference !is CfirResolvedNamedReference && reference !is CfirResolvedBuiltinOperatorReference
            ) return false
            val scope = transformer.context.implicitTypeComputationScope
            return scope?.graph?.hasCompletedSourceCallResult(call) == true ||
                (inferenceSession as? CfirPCLAInferenceSession)?.hasCompletedSourceCallResult(call) == true
        }
        val candidate = reference.candidate
        val context = transformer.context
        if (!candidate.isInSourceCompletionFrame(context)) return false
        val scope = candidate.implicitTypeComputationScope
        if (scope == null && candidate.callInfo.callSite !== call) return false
        val admitted = candidate.withExistingConstraintSystemForCompletionResults { system ->
            if (!system.canStartCallCompletion) return@withExistingConstraintSystemForCompletionResults false
            if (scope != null) {
                if (!scope.graph.isMutableSourceCallSelected(scope, candidate, call)) {
                    return@withExistingConstraintSystemForCompletionResults false
                }
            } else if (system.usesOuterCs &&
                (inferenceSession as? CfirPCLAInferenceSession)?.ownsMutableSourceCall(candidate, call) != true
            ) return@withExistingConstraintSystemForCompletionResults false
            val storage = system.captureStorage()
            candidate.freshVariables.all { storage.allTypeVariables[it.typeConstructor] === it }
        } == true
        if (!admitted) return false
        // 已离开只读借用。原入口按当前 infer owner 同步 parent、计算模式并执行真正的完成。
        completeCall(call, resolutionMode)
        return true
    }

    /** FULL 与 partial 的最终存储都由外层入口登记；完成算法自身保持普通调用流程。 */
    private fun <T> completeCallImpl(
        call: T,
        resolutionMode: ResolutionMode,
        skipEvenPartialCompletion: Boolean,
    ): T where T : CfirResolvable, T : CfirExpression {
        val reference = call.calleeReference as? CfirNamedReferenceWithCandidate ?: return call
        val candidate = reference.candidate
        if (candidate.isSourceCompletionWithdrawn) return call
        fun attempt(outcome: CfirRetainedCallOutcome) {
            candidate.implicitTypeComputationScope?.let { scope -> scope.graph.recordCallAttempt(scope, candidate, outcome) }
        }
        // 先登记真实尝试；只有下面最终 writer 才能将其提升为 COMPLETED。
        attempt(if (reference.isError) CfirRetainedCallOutcome.REJECTED else CfirRetainedCallOutcome.SKIPPED)
        val initialType = components.typeFromCallee(call).initialTypeOfCandidate(candidate)

        // Annotation types are resolved during type resolution, and generic arguments aren't inferred.
        // Updating the type of an annotation call is a no-op, it only checks if it's the same as the type of the annotation type ref.
        // In the case of a generic annotation, we would set it to a type containing type variable types which would cause an exception.
        // Delegated constructor calls always have type Unit but typeFromCallee returns the type of the superclass.
        if (call !is CfirAnnotationCall && call !is CfirAnonymousFunctionExpression) {
            call.resultType = initialType
        }

        /*
         * 无参 enum 值以同 owner 的完整目标参与正式推断。只有成功候选可以完成；
         * 含未固定变量的目标保留原 candidate，由父调用合入子系统后共同收敛。
         * 错误引用保持原出口，不能由 target typing 发布成成功 constructor。
         */
        when (val completion = if (reference.isError) null else
            candidate.noArgEnumConstructorTargetCompletion(initialType, resolutionMode)
        ) {
            is NoArgEnumConstructorCompletion.Resolved -> {
                // 目标 owner 的实际推断映射必须进入正式 CS，不能仅靠外部替换器宣称完成。
                for (variable in candidate.freshVariables) {
                    val type = completion.substitutor.substituteOrSelf(variable.defaultType)
                    val system = candidate.system
                    val previous = system.fixedTypeVariables[variable.typeConstructor]
                    if (previous == null) {
                        system.fixVariable(variable, type,
                            org.cangnova.cangjie.cfir.resolve.inference.model.ConeFixVariableConstraintPosition(variable))
                    } else {
                        check(org.cangnova.cangjie.type.AbstractTypeChecker.equalTypes(session.typeContext,
                            completion.substitutor.substituteOrSelf(previous as ConeCangJieType), type))
                    }
                }
                if (candidate.usedOuterCs) {
                    inferenceSession.processPartiallyResolvedCall(call, resolutionMode, ConstraintSystemCompletionMode.PCLA_POSTPONED_CALL)
                }
                val completedCall = call.transformSingle(createCompletionResultsWriter(completion.substitutor, completionSystem = candidate.system, completionRoot = call, completionCandidate = candidate), null)
                completedCall.replaceConeTypeOrNull(completion.targetType)
                return completedCall
            }

            NoArgEnumConstructorCompletion.UnableToInferExpectedOwner -> {
                val diagnostic = ConeUnableToInferExpressionTypeError()
                call.replaceCalleeReference(reference.toErrorReference(diagnostic))
                call.resultType = ConeErrorType(
                    ConeUnreportedDuplicateDiagnostic(diagnostic),
                    delegatedType = initialType,
                )
                return call
            }

            null -> Unit
        }

        /*
         * error reference 的完成策略由结构化参数映射结果决定：
         * - mapping failure 不运行约束完成，只经过 error-call writer 保留根错误并标记
         *   实参不可检查；
         * - mapping 尚未完成的错误候选没有可靠目标形状，维持早退；
         * - mapping 成功的错误候选仍拥有完整 formal/argument 对应关系，必须继续完成
         *   postponed lambda 和 body。writer 会保留原 error reference，因此外层参数形状
         *   TYPE_MISMATCH 不会被完成结果覆盖，内层 lambda 同时可以获得 mapped expected type。
         */
        if (reference.isError) {
            if (reference.isExpectedTypeRootMismatchOnly(call, transformer.context)) {
                return call.transformSingle(createCompletionResultsWriter(ConeSubstitutor.Empty), null)
            }
            when (candidate.argumentMappingOutcome?.hasMappingFailure) {
                true -> {
                    return call.transformSingle(createCompletionResultsWriter(ConeSubstitutor.Empty), null)
                }

                null -> {
                    if (candidate.symbol.cfir !is CfirErrorFunction ||
                        candidate.callInfo.origin != CfirFunctionCallOrigin.Operator
                    ) {
                        return call
                    }
                }

                false -> {
                    Unit
                }
            }
        }

        session.lookupTracker?.recordTypeResolveAsLookup(initialType, call.source, components.context.file.source)
        if (resolutionMode.forceFullCompletion &&
            candidate.shouldKeepNoArgEnumConstructorForBareGenericDiagnostic(initialType)
        ) {
            return call.transformSingle(createCompletionResultsWriter(ConeSubstitutor.Empty), null)
        }
        addConstraintFromExpectedType(candidate, initialType, resolutionMode)
        val completionReference = if (!transformer.context.isInsideCallArgumentResolution &&
            candidate.shouldReportBuiltinPointerInferenceFailure(resolutionMode)
        ) {
            // 完成阶段仍需同一个候选解析实参并写回错误类型，最终引用由 writer 发布。
            CfirErrorReferenceWithCandidate(
                reference.source,
                reference.name,
                candidate,
                ConePointerUnknowGenericTypeError(),
            ).also(call::replaceCalleeReference)
        } else {
            reference
        }
        candidate.addSameClassifierArgumentTypeConstraints()
        if (skipEvenPartialCompletion) return call

        val computedCompletionMode = candidate.computeCompletionMode(
            session.inferenceComponents,
            resolutionMode,
            initialType,
        )
        val completionMode = when (computedCompletionMode) {
            ConstraintSystemCompletionMode.FULL -> {
                if (candidate.requiresIndependentLambdaSynthesis()) {
                    ConstraintSystemCompletionMode.FULL
                } else {
                    inferenceSession.customCompletionModeInsteadOfFull(call) ?: ConstraintSystemCompletionMode.FULL
                }
            }

            else -> {
                computedCompletionMode
            }
        }
        val analyzer = createPostponedArgumentsAnalyzer(transformer.resolutionContext)
        return when (completionMode) {
            ConstraintSystemCompletionMode.FULL -> {
                val authority = runFullCompletionForCall(candidate, call, initialType, analyzer)
                val finalSubstitutor = candidate.system.asReadOnlyStorage()
                    .buildAbstractResultingSubstitutor(session.typeContext)
                    .asCone()
                call.transformSingle(createCompletionResultsWriterForFullCompletion(authority, finalSubstitutor), null)
            }

            ConstraintSystemCompletionMode.PARTIAL,
            ConstraintSystemCompletionMode.PCLA_POSTPONED_CALL -> {
                // PARTIAL 的顶层类型必须保留候选返回签名中的结构化 owner 变量。
                // 使用已写回表达式类型会把 enum constructor 的 owner 提前物化，
                // 使外层 expected type 无法继续反向约束当前候选。
                val completionTopLevelType = candidate.substitutedReturnTypeFromCalculator()
                runCompletionForCall(candidate, completionMode, call, completionTopLevelType, analyzer)
                call.updatePartiallyCompletedResultType(candidate)
                inferenceSession.processPartiallyResolvedCall(call, resolutionMode, completionMode)
                attempt(if (completionReference.isError || !candidate.isSuccessful) CfirRetainedCallOutcome.REJECTED else CfirRetainedCallOutcome.PARTIAL)
                if (candidate.isSyntheticCallForTopLevelLambda()) {
                    val finalSubstitutor = candidate.system.currentStorage()
                        .buildCurrentSubstitutor(session.typeContext, emptyMap())
                        .asCone()
                    call.transformSingle(
                        createCompletionResultsWriter(
                            finalSubstitutor,
                            CfirCallCompletionResultsWriterTransformer.Mode.TopLevelSyntheticCallInPclaCompletion,
                        ),
                        null,
                    )
                } else {
                    call
                }
            }

            @OptIn(ConstraintSystemCompletionMode.ExclusiveForOverloadResolutionByLambdaReturnType::class)
            ConstraintSystemCompletionMode.UNTIL_FIRST_LAMBDA -> error("Unexpected completion mode")
        }
    }

    /**
     * 嵌套调用在部分完成后只需要把当前可确定的返回类型暴露给外层候选。
     *
     * 这里不运行完整 completion writer：候选引用、实参树和 postponed atom 仍由最终选中
     * 候选的完成阶段写回；当前步骤只修正 `foo(id(1))` 这类外层实参检查读取到的
     * 返回类型，避免把内层 fresh type variable 当成普通实参类型。
     */
    private fun CfirExpression.updatePartiallyCompletedResultType(candidate: Candidate) {
        if (this is CfirAnnotationCall || this is CfirAnonymousFunctionExpression) return
        val currentType = candidate.substitutedReturnTypeFromCalculator()
        val substitutor = candidate.system.currentStorage()
            .buildCurrentSubstitutor(session.typeContext, emptyMap())
            .asCone()
        val updatedType = substitutor.substituteOrNull(currentType) ?: return
        replaceConeTypeOrNull(updatedType)
    }

    /**
     * 判断候选是否是承载顶层 lambda 语义的 synthetic call。
     *
     * 这类调用在仓颉中用于让无上下文 lambda 通过成员访问和体内调用反推参数类型，
     * 因此部分完成后也需要写回当前 substitutor。
     */
    private fun Candidate.isSyntheticCallForTopLevelLambda(): Boolean =
        callInfo.callSite is CfirAnonymousFunctionExpression

    /** Native SynLamExpr 的自身参数 TyVarScope 必须在无函数目标的定义点求解，不能等另一返回分支。 */
    private fun Candidate.requiresIndependentLambdaSynthesis(): Boolean {
        val expression = callInfo.callSite as? CfirAnonymousFunctionExpression ?: return false
        val function = symbol.cfir as? org.cangnova.cangjie.cfir.declarations.CfirNamedFunction ?: return false
        return function.origin == CfirDeclarationOrigin.Synthetic.FakeFunction &&
            function.valueParameters
                .singleOrNull()
                ?.returnTypeRef
                ?.coneTypeOrNull == ConeAnyType &&
            expression.anonymousFunction.valueParameters.any { it.hasOmittedLambdaParameterType() }
    }

    /**
     * 从解析模式中的期望类型向候选约束系统注入外层上下文约束。
     *
     * 这里统一处理普通 subtype 约束、cast 语境、synthetic function 的 equality 约束、
     * 最后一条 Unit 语句、内建数组/指针构造器、enum constructor 以及 typealias 构造器的错误抑制边界。
     */
    private fun addConstraintFromExpectedType(
        candidate: Candidate,
        initialType: ConeCangJieType,
        resolutionMode: ResolutionMode,
    ) {
        if (resolutionMode !is ResolutionMode.WithExpectedType) return
        val expectedType = resolutionMode.expectedType.fullyExpandedType()
        if (!candidate.shouldUseExpectedTypeForCompletion(expectedType)) return
        if (resolutionMode.isOperatorOperandInference &&
            (candidate.system.isProperType(initialType) ||
                !candidate.canUseOperatorExpectedReturnType(initialType, expectedType, session))
        ) return
        if (
            resolutionMode.lastStatementInBlock &&
            candidate.system.isProperType(initialType)
        ) {
            // 声明体尾表达式的确定返回类型由 body 类型检查与声明返回类型比较，不能再反向写入
            // 已经合法解析的调用候选。否则 `print(value): Unit` 会因外层 `main(): Int64`
            // 注入矛盾约束并退化成 NEW_INFERENCE_ERROR，而不是在完整调用上报告 TYPE_MISMATCH。
            // 返回类型含未固定变量（例如 `make<T>(): T`）时仍使用 expected type 完成推断；
            // 数组、enum 等依赖目标类型的构造调用同样保留原有推断路径。
            return
        }
        if (
            candidate.hasTypeAliasConstructorExpansionUpperBoundViolation() ||
            candidate.hasTypeAliasConstructorUpperBoundMismatchBeforeExpectedType()
        ) {
            return
        }
        val system = candidate.system

        if (candidate.addBuiltinArrayConstructorExpectedElementConstraint(initialType, expectedType)) return
        if (candidate.addBuiltinPointerConstructorExpectedPointeeConstraint(initialType, expectedType)) return
        if (candidate.addExpectedEnumOwnerConstraints(initialType, expectedType, session)) return

        when {
            candidate.callInfo.callSite is CfirSpawnExpression -> {
                // 与首轮 task 候选使用同一 ChkSpawnExpr 资格；无法提供 Future 目标时
                // 保留自然综合结果，整体不匹配由原表达式的初始化/返回检查负责。
                system.addSubtypeConstraintIfCompatible(initialType, expectedType, ConeExpectedTypeConstraintPosition)
            }

            resolutionMode.fromCast -> {
                if (candidate.isFunctionForExpectTypeFromCastFeature()) {
                    system.addSubtypeConstraint(initialType, expectedType, ConeExpectedTypeConstraintPosition)
                }
            }

            resolutionMode.forceFullCompletion &&
                    candidate.isSyntheticFunctionCallThatShouldUseEqualityConstraint(expectedType) -> {
                system.addEqualityConstraintIfCompatible(initialType, expectedType, ConeExpectedTypeConstraintPosition)
                candidate.markWasExpectedTypeAddedAsEqualityForSyntheticCall()
            }

            with(session.typeContext) { expectedType.isUnit() } && resolutionMode.lastStatementInBlock -> {
                if (system.notFixedTypeVariables.isEmpty()) return
                system.addEqualityConstraintIfCompatible(initialType, expectedType, ConeExpectedTypeConstraintPosition)
            }

            else -> {
                system.addSubtypeConstraint(initialType, expectedType, ConeExpectedTypeConstraintPosition)
            }
        }
    }

    /**
     * 官方内建数组构造在无显式类型实参时会用左侧目标数组的元素类型约束构造器泛型 `T`。
     *
     * 显式 `Array<T>(...)` / `VArray<T, $N>(...)` 已经由类型实参固定元素类型；此时左侧期望类型属于
     * 初始化表达式整体检查，不能再反向制造调用推断错误。
     */
    private fun Candidate.addBuiltinArrayConstructorExpectedElementConstraint(
        initialType: ConeCangJieType,
        expectedType: ConeCangJieType,
    ): Boolean {
        val callable = symbol.takeIf { it.isBound }?.cfir as? CfirFunction ?: return false
        if (callable.origin != CfirDeclarationOrigin.Synthetic.BuiltinArrayConstructor) return false
        if (hasSourceTypeArguments()) return false

        var arrayTarget = expectedType.fullyExpandedType()
        while (arrayTarget.isOption) {
            arrayTarget = arrayTarget.optionElementType ?: return false
        }
        if (arrayTarget.arrayLiteralElementType == null) return false
        // Array/VArray 的名义目标保留元素不变性与容量关系；单独的 T 上界会丢失嵌套 Option 装箱目标。
        system.addSubtypeConstraint(initialType, arrayTarget, ConeExpectedTypeConstraintPosition)
        return true
    }

    /**
     * 官方 `CPointer()` 从去掉 Option 外壳后目标的首个有效类型实参推断 pointee，
     * 因而 pointee `T` 与目标实参 `U` 是精确相等关系，而不是 `T <: U` 的普通返回类型约束。
     * 前置 resolution stage 已经把该约束加入当前系统；完成器必须使用同一精确关系，
     * 不能随后再注入 `CPointer<T> <: CPointer<U>`。
     *
     * 显式类型实参已经通过等式约束固定 synthetic `T`，这里比较替换后的 pointee 与
     * 目标实参是否相同；不相同时返回 false，交给通用 expected-type 检查保留
     * 调用级类型不匹配诊断。无显式类型实参时补充 pointee 约束，兼容非标准调用入口。
     */
    private fun Candidate.addBuiltinPointerConstructorExpectedPointeeConstraint(
        initialType: ConeCangJieType,
        expectedType: ConeCangJieType,
    ): Boolean {
        val callable = symbol.takeIf { it.isBound }?.cfir as? CfirFunction ?: return false
        if (callable.origin != CfirDeclarationOrigin.Synthetic.BuiltinPointerConstructor) return false

        val expectedPointeeType = expectedType.builtinPointerExpectedTypeArgument(session) ?: return false
        if (callInfo.hasExplicitTypeArguments) {
            val explicitInitialType = system
                .buildCurrentSubstitutor()
                .asCone()
                .substituteOrSelf(initialType)
                .let(::substituteExplicitTypeArgumentConstraints)
            val explicitPointerType = explicitInitialType.fullyExpandedType() as? ConePointerType ?: return false
            return AbstractTypeChecker.equalTypes(session.typeContext, explicitPointerType.pointeeType, expectedPointeeType)
        }

        val pointeeVariableType = freshVariables.singleOrNull()?.defaultType as? ConeCangJieType ?: return false
        system.addEqualityConstraint(
            pointeeVariableType,
            expectedPointeeType,
            ConeExpectedTypeConstraintPosition,
        )
        return true
    }

    /**
     * 判断 `CPointer<T>` 是否只有声明上界而没有任何官方允许的推断来源。
     *
     * 官方 `ChkPointerExpr` 不把 `T <: CType` 的声明上界当作 `T` 的推断结果；
     * 如果目标类型没有有效类型实参，或指针转换的输入没有建立元素类型约束，
     * 必须保留 `sema_pointer_unknow_generic_type`，不能让通用完成器把 `T` 默认
     * 固定成 `CType` 后再由外层赋值检查伪造 `TYPE_MISMATCH`。
     */
    private fun Candidate.shouldReportBuiltinPointerInferenceFailure(
        resolutionMode: ResolutionMode,
    ): Boolean {
        val callable = symbol.takeIf { it.isBound }?.cfir as? CfirFunction ?: return false
        if (callable.origin != CfirDeclarationOrigin.Synthetic.BuiltinPointerConstructor) return false
        if (callInfo.hasExplicitTypeArguments) return false

        val expectedType = (resolutionMode as? ResolutionMode.WithExpectedType)?.expectedType
        if (expectedType?.builtinPointerExpectedTypeArgument(session) != null) return false

        val freshVariable = freshVariables.singleOrNull() ?: return false
        val constraints = system.currentStorage().notFixedTypeVariables[freshVariable.typeConstructor]
            ?.constraints
            ?: return false
        return constraints.isNotEmpty() && constraints.all { constraint ->
            constraint.position.from is ConeDeclaredUpperBoundConstraintPosition
        }
    }

    /**
     * CallInfo 在 nested probe 重建时可能只保留候选内部的类型参数映射；调用树上的
     * source type arguments 才是“用户显式写出类型实参”的稳定事实来源。
     */
    private fun Candidate.hasSourceTypeArguments(): Boolean =
        callInfo.hasExplicitTypeArguments ||
                (callInfo.callSite as? CfirQualifiedAccessExpression)
                    ?.typeArguments
                    ?.any { typeArgument -> typeArgument.source != null } == true

    /**
     * 检测 typealias 构造器展开后的真实 class 类型实参是否已经违反声明上界。
     *
     * 显式类型实参先映射到 typealias 暴露的参数，再展开到真实构造器 owner；
     * 该检查用于在 expected-type 约束进入前识别已经由显式类型实参 checker 负责的上界错误。
     */
    private fun Candidate.hasTypeAliasConstructorExpansionUpperBoundViolation(): Boolean {
        val constructorSymbol = symbol as? CfirConstructorSymbol ?: return false
        val typeAliasConstructorInfo = constructorSymbol.typeAliasConstructorInfo ?: return false
        if (typeArgumentMapping == TypeArgumentMapping.NoExplicitArguments) return false

        val typeAlias = typeAliasConstructorInfo.typeAliasSymbol.cfir
        val typeArguments = typeAlias.typeParameters.indices.map { index ->
            typeArgumentMapping[index]
        }
        if (typeArguments.isEmpty()) return false

        val expandedType = ConeTypeAliasType(
            classId = typeAliasConstructorInfo.typeAliasSymbol.classId,
            expandedType = typeAlias.expandedTypeRef.coneTypeSafe<ConeCangJieType>(),
            typeArguments = typeArguments,
        ).fullyExpandedType(session) as? ConeClassifierType ?: return false
        if (expandedType.typeArguments.isEmpty()) return false

        val expandedSymbol = expandedType.toSymbol(session) as? CfirClassLikeSymbol<*> ?: return false
        val typeParameters = expandedSymbol.cfir.typeParameters
        if (typeParameters.isEmpty()) return false

        val substitutor = createTypeSubstitutorByTypeConstructor(
            map = typeParameters
                .zip(expandedType.typeArguments.map { it.type })
                .associate { (typeParameter, argument) ->
                    typeParameter.symbol.toLookupTag() as TypeConstructorMarker to argument
                },
            context = session.typeContext,
            approximateIntegerLiterals = false,
        )

        val count = minOf(typeParameters.size, expandedType.typeArguments.size)
        for (index in 0 until count) {
            val argumentType = expandedType.typeArguments[index].type
            if (argumentType is ConeErrorType) continue

            val upperBounds = typeParameters[index].symbol.resolvedBounds
                .map { it.coneType }
                .filterNot { it is ConeErrorType }
            if (upperBounds.isEmpty()) continue

            val upperBound = substitutor.substituteOrSelf(
                session.typeContext.intersectTypes(upperBounds) as ConeCangJieType,
            )
            if (upperBound !is ConeErrorType &&
                !AbstractTypeChecker.isSubtypeOfWithoutOptionBoxing(
                    session.typeContext,
                    argumentType,
                    upperBound,
                )
            ) {
                return true
            }
        }
        return false
    }

    /**
     * typealias 构造器的展开上界错误已经由显式类型实参 checker 报告在别名名处。
     * 此时继续加入 expected-type 约束只会把同一错误级联成外层 TYPE_MISMATCH。
     */
    private fun Candidate.hasTypeAliasConstructorUpperBoundMismatchBeforeExpectedType(): Boolean {
        val constructorSymbol = symbol as? CfirConstructorSymbol ?: return false
        if (constructorSymbol.typeAliasConstructorInfo == null) return false
        if (!callInfo.hasExplicitTypeArguments) return false

        return system.errors.any { error ->
            error is ConstraintMismatch &&
                when (error.position.from) {
                    is ConeExplicitTypeParameterConstraintPosition,
                    is ConeDeclaredUpperBoundConstraintPosition,
                    -> true

                    else -> false
                }
        }
    }

    /**
     * 从已完成实参映射中提取同构泛型类型实参约束。
     *
     * 这一步属于 LocalTypeArgumentSynthesis 的 completion 输入：`Array<Int64>` 对 `Array<T>`
     * 不只是整体 subtype 检查，还要把 `T == Int64` 写入候选约束系统。它必须发生在
     * 固定类型变量之前，才能让 enum constructor receiver owner、普通泛型函数和返回类型
     * 使用同一组最终 substitutor。
     */
    private fun Candidate.addSameClassifierArgumentTypeConstraints() {
        if (!argumentMappingInitialized) return
        for ((atom, parameter) in argumentMapping) {
            val argumentType = atom.expression.coneTypeOrNull ?: continue
            val expectedType = parameter.returnTypeRef.coneTypeOrNull
                ?.let(substitutor::substituteOrSelf)
                ?.let(::substituteExplicitTypeArgumentConstraints)
                ?: continue
            addSameClassifierTypeArgumentConstraints(
                argumentType = argumentType,
                expectedType = expectedType,
                position = ConeArgumentConstraintPosition(atom.expression),
            )
        }
    }

    /** 对同一个 classifier 的类型实参递归登记 equality 约束。 */
    private fun Candidate.addSameClassifierTypeArgumentConstraints(
        argumentType: ConeCangJieType,
        expectedType: ConeCangJieType,
        position: ConeArgumentConstraintPosition,
    ) {
        val currentStorage = system.currentStorage()
        val currentSubstitutor = currentStorage
            .buildCurrentSubstitutor(session.typeContext, emptyMap())
            .asCone()
        val substitutedArgumentType = currentSubstitutor.substituteOrNull(argumentType) ?: argumentType
        val substitutedExpectedType = currentSubstitutor.substituteOrNull(expectedType) ?: expectedType
        val actualClassifier = substitutedArgumentType.fullyExpandedType(session) as? ConeLookupTagBasedType ?: return
        val expectedClassifier = substitutedExpectedType.fullyExpandedType(session) as? ConeLookupTagBasedType ?: return
        if (actualClassifier.expandedClassIdOrPrimitiveClassId != expectedClassifier.expandedClassIdOrPrimitiveClassId) {
            return
        }
        if (actualClassifier.typeArguments.size != expectedClassifier.typeArguments.size) return
        val ownedNotFixedConstructors = currentStorage.notFixedTypeVariables.keys

        for ((actualArgument, expectedArgument) in actualClassifier.typeArguments.zip(expectedClassifier.typeArguments)) {
            val actualArgumentType = actualArgument.type
            val expectedArgumentType = expectedArgument.type
            if (!containsSystemNotFixedVariable(expectedArgumentType)) continue
            /*
             * 同构分解只能约束当前 candidate storage 拥有的 fresh constructors。
             * 嵌套调用/subcandidate 的变量会随 atom subsystem 合并或最终 substitutor 物化；
             * 在此之前把 foreign constructor 送入当前 ConstraintInjector 会破坏系统所有权不变量。
             */
            if (actualArgumentType.containsForeignInferenceVariable(ownedNotFixedConstructors) ||
                expectedArgumentType.containsForeignInferenceVariable(ownedNotFixedConstructors)
            ) {
                continue
            }
            system.addEqualityConstraintIfCompatible(actualArgumentType, expectedArgumentType, position)
            addSameClassifierTypeArgumentConstraints(actualArgumentType, expectedArgumentType, position)
        }
    }

    /** 判断类型树是否含不属于当前候选 storage 的 inference variable。 */
    private fun ConeCangJieType.containsForeignInferenceVariable(
        ownedNotFixedConstructors: Set<TypeConstructorMarker>,
    ): Boolean = when (this) {
        is ConeTypeVariableType -> typeConstructor !in ownedNotFixedConstructors
        is ConeLookupTagBasedType -> typeArguments.any { it.type.containsForeignInferenceVariable(ownedNotFixedConstructors) }
        is ConeFunctionType -> parameterTypes.any { it.containsForeignInferenceVariable(ownedNotFixedConstructors) } ||
                returnType.containsForeignInferenceVariable(ownedNotFixedConstructors)
        is ConeTupleType -> elementTypes.any { it.containsForeignInferenceVariable(ownedNotFixedConstructors) }
        is ConeVArrayType -> elementType.containsForeignInferenceVariable(ownedNotFixedConstructors)
        is ConePointerType -> pointeeType.containsForeignInferenceVariable(ownedNotFixedConstructors)
        is ConeTypeAliasType -> typeArguments.any { it.type.containsForeignInferenceVariable(ownedNotFixedConstructors) } ||
                expandedType?.containsForeignInferenceVariable(ownedNotFixedConstructors) == true
        else -> false
    }

    /** 判断类型树是否含当前候选的 fresh type variable。 */
    private fun Candidate.containsCandidateFreshVariable(type: ConeCangJieType): Boolean = when (type) {
        is ConeTypeVariableType -> freshVariables.any { it.typeConstructor == type.typeConstructor }
        is ConeLookupTagBasedType -> type.typeArguments.any { containsCandidateFreshVariable(it.type) }
        is ConeFunctionType -> type.parameterTypes.any { containsCandidateFreshVariable(it) } ||
                containsCandidateFreshVariable(type.returnType)
        is ConeTupleType -> type.elementTypes.any { containsCandidateFreshVariable(it) }
        is ConeVArrayType -> containsCandidateFreshVariable(type.elementType)
        is ConePointerType -> containsCandidateFreshVariable(type.pointeeType)
        is ConeTypeAliasType -> type.typeArguments.any { containsCandidateFreshVariable(it.type) } ||
                type.expandedType?.let { containsCandidateFreshVariable(it) } == true
        else -> false
    }

    /** 判断类型树是否含当前候选系统中尚未固定的变量。 */
    private fun Candidate.containsSystemNotFixedVariable(type: ConeCangJieType): Boolean {
        val notFixedTypeVariables = system.currentStorage().notFixedTypeVariables.keys
        return when (type) {
            is ConeTypeVariableType -> type.typeConstructor in notFixedTypeVariables
            is ConeLookupTagBasedType -> type.typeArguments.any { containsSystemNotFixedVariable(it.type) }
            is ConeFunctionType -> type.parameterTypes.any { containsSystemNotFixedVariable(it) } ||
                    containsSystemNotFixedVariable(type.returnType)
            is ConeTupleType -> type.elementTypes.any { containsSystemNotFixedVariable(it) }
            is ConeVArrayType -> containsSystemNotFixedVariable(type.elementType)
            is ConePointerType -> containsSystemNotFixedVariable(type.pointeeType)
            is ConeTypeAliasType -> type.typeArguments.any { containsSystemNotFixedVariable(it.type) } ||
                    type.expandedType?.let { containsSystemNotFixedVariable(it) } == true
            else -> false
        }
    }

    /**
     * 无参 enum constructor 的官方语义是目标类型直接定型。
     *
     * 普通约束求解不适合 `None` -> `Option<T>` 这种目标类型仍含声明类型参数的场景，
     * 因为 fresh owner 变量会被当作“未能推断”处理；官方前端在这里直接把表达式
     * 类型设置为目标 enum 类型。
     */
    private fun Candidate.noArgEnumConstructorTargetCompletion(
        initialType: ConeCangJieType,
        resolutionMode: ResolutionMode,
    ): NoArgEnumConstructorCompletion? {
        if (!isSuccessful || isSourceCompletionWithdrawn) return null
        val enumConstructor = symbol.takeIf { it.isBound }?.cfir as? CfirEnumConstructor ?: return null
        if (enumConstructor.valueParameters.isNotEmpty()) return null
        if (callInfo.hasExplicitTypeArguments) return null

        val enumConstructorSymbol = symbol as? CfirEnumConstructorSymbol ?: return null
        val ownerClassId = session.cfirProvider.getContainingClass(enumConstructorSymbol)?.classId ?: return null
        val initialEnumClassId = initialType.fullyExpandedType().enumConstructorOwnerClassIdOrNull() ?: return null
        if (initialEnumClassId != ownerClassId) return null

        val targetType = when (val target = enumConstructorTargetType(initialType, ownerClassId, resolutionMode)) {
            is EnumConstructorTargetTypeResult.Resolved -> target.type
            EnumConstructorTargetTypeResult.UnableToInferExpectedOwner ->
                return NoArgEnumConstructorCompletion.UnableToInferExpectedOwner
            EnumConstructorTargetTypeResult.NotApplicable -> return null
        }
        // 父/子推断变量、stub 和错误均不是可发布的完整目标，交正常 PARTIAL/FULL 求解。
        if (targetType.contains { it is ConeTypeVariableType || it is ConeStubType || it is ConeErrorType }) return null
        if (freshVariables.isEmpty()) {
            return NoArgEnumConstructorCompletion.Resolved(targetType, ConeSubstitutor.Empty)
        }

        val targetSubstitution = createNoArgEnumConstructorTargetSubstitution(
            initialType = initialType,
            targetType = targetType,
            ownerClassId = ownerClassId,
        ) ?: return null
        val freshTypeConstructors = freshVariables.mapTo(mutableSetOf()) { it.typeConstructor }
        if (!freshTypeConstructors.all { it in targetSubstitution }) return null

        return NoArgEnumConstructorCompletion.Resolved(targetType, createTypeSubstitutorByTypeConstructor(targetSubstitution, session.typeContext, false))
    }

    /** 无参 enum constructor 的目标完成结果。 */
    private sealed interface NoArgEnumConstructorCompletion {
        /** owner 已完整定型。 */
        data class Resolved(
            val targetType: ConeCangJieType,
            val substitutor: ConeSubstitutor,
        ) : NoArgEnumConstructorCompletion

        /** expected supertype 无法反推出全部 owner 参数。 */
        data object UnableToInferExpectedOwner : NoArgEnumConstructorCompletion
    }

    /**
     * 无目标类型的无参 enum constructor 不是“泛型函数推断失败”，而是裸泛型 owner
     * 缺少类型实参。这里保留已经解析出的 enum constructor 引用和带 fresh owner 变量的
     * 返回类型，让后续裸泛型访问 checker 统一报告 `GENERIC_TYPE_SHOULD_BE_USED_WITH_TYPE_ARGUMENT`。
     * 仅独立 FULL 边界写回；ContextDependent 保留原候选/子系统，接受父调用的形参约束。
     */
    private fun Candidate.shouldKeepNoArgEnumConstructorForBareGenericDiagnostic(
        initialType: ConeCangJieType,
    ): Boolean {
        val enumConstructor = symbol.takeIf { it.isBound }?.cfir as? CfirEnumConstructor ?: return false
        if (enumConstructor.valueParameters.isNotEmpty()) return false
        if (callInfo.hasExplicitTypeArguments) return false
        return containsCandidateFreshVariable(initialType)
    }

    /**
     * 根据 enum constructor 初始类型与目标类型构造 fresh 变量到目标 owner 实参的替换表。
     *
     * 返回 `null` 表示初始 owner 与目标 owner 无法按同一个 enum 结构匹配，调用完成应继续走普通约束路径。
     */
    private fun Candidate.createNoArgEnumConstructorTargetSubstitution(
        initialType: ConeCangJieType,
        targetType: ConeCangJieType,
        ownerClassId: ClassId,
    ): Map<TypeConstructorMarker, ConeCangJieType>? {
        val initialTypeArguments = initialType
            .fullyExpandedType(session)
            .enumTypeArgumentsForClassId(ownerClassId)
            ?: return null
        val targetTypeArguments = targetType
            .fullyExpandedType(session)
            .enumTypeArgumentsForClassId(ownerClassId)
            ?: return null
        if (initialTypeArguments.size != targetTypeArguments.size) return null

        val freshTypeConstructors = freshVariables.mapTo(mutableSetOf()) { it.typeConstructor }
        val substitution = linkedMapOf<TypeConstructorMarker, ConeCangJieType>()
        for ((initialArgument, targetArgument) in initialTypeArguments.zip(targetTypeArguments)) {
            if (!collectTargetSubstitutionFromMatchingTypes(
                    initialArgument,
                    targetArgument,
                    freshTypeConstructors,
                    substitution,
                )
            ) {
                return null
            }
        }
        return substitution
    }

    /**
     * 无参 enum constructor 的 target type 定型需要从 owner 返回类型中抽取 fresh 变量绑定。
     *
     * `type X<K> = E<Int32, K>` 中，调用 `X.EEE` 时参与推断的 fresh 变量只有别名暴露的 `K`，
     * 而目标 enum owner 类型仍是完整的 `E<Int32, Int8>`；因此这里按同形 owner 类型参数递归匹配，
     * 只为 fresh 变量生成替代项。
     */
    private fun collectTargetSubstitutionFromMatchingTypes(
        initialType: ConeCangJieType,
        targetType: ConeCangJieType,
        freshTypeConstructors: Set<TypeConstructorMarker>,
        substitution: MutableMap<TypeConstructorMarker, ConeCangJieType>,
    ): Boolean {
        if (initialType is ConeTypeVariableType && initialType.typeConstructor in freshTypeConstructors) {
            val previous = substitution.putIfAbsent(initialType.typeConstructor, targetType)
            return previous == null || previous == targetType
        }

        if (initialType == targetType) return true

        if (initialType is ConeLookupTagBasedType && targetType is ConeLookupTagBasedType) {
            if (initialType.expandedClassIdOrPrimitiveClassId != targetType.expandedClassIdOrPrimitiveClassId) {
                return false
            }
            if (initialType.typeArguments.size != targetType.typeArguments.size) return false
            return initialType.typeArguments.zip(targetType.typeArguments).all { (initialArgument, targetArgument) ->
                collectTargetSubstitutionFromMatchingTypes(
                    initialArgument.type,
                    targetArgument.type,
                    freshTypeConstructors,
                    substitution,
                )
            }
        }

        return false
    }

    /**
     * enum constructor 既可以由外层 expected type 定型，也可以由
     * `Option<Int>.None` 这类 member access 的显式 enum owner 类型定型。
     * 后者是仓颉 enum sugar 的真实语义，不属于调用解析兜底。
     */
    private fun Candidate.enumConstructorTargetType(
        initialType: ConeCangJieType,
        ownerClassId: ClassId,
        resolutionMode: ResolutionMode,
    ): EnumConstructorTargetTypeResult {
        (symbol as? CfirEnumConstructorSymbol)
            ?.instantiatedQualifierOwnerType(callInfo.explicitReceiver, session)
            ?.let { return EnumConstructorTargetTypeResult.Resolved(it) }
        val expectedType = (resolutionMode as? ResolutionMode.WithExpectedType)
            ?.expectedType
            ?.fullyExpandedType()
            ?.takeIf { it.enumConstructorOwnerClassIdOrNull() == ownerClassId }
        if (expectedType != null) return EnumConstructorTargetTypeResult.Resolved(expectedType)

        val expectedInterfaceType = (resolutionMode as? ResolutionMode.WithExpectedType)
            ?.expectedType
            ?.fullyExpandedType()
            ?: return EnumConstructorTargetTypeResult.NotApplicable

        val initialOwnerType = initialType.fullyExpandedType() as? ConeRigidType
            ?: return EnumConstructorTargetTypeResult.NotApplicable
        val expectedRigidType = expectedInterfaceType as? ConeRigidType
            ?: return EnumConstructorTargetTypeResult.NotApplicable
        val expectedConstructor = with(session.typeContext) { expectedRigidType.typeConstructor() }
        val typeCheckerState = session.typeContext.newTypeCheckerState(
            errorTypesEqualToAnything = false,
            stubTypesEqualToAnything = false,
        )
        val correspondingSupertypes = AbstractTypeChecker.findCorrespondingSupertypes(
            typeCheckerState,
            initialOwnerType,
            expectedConstructor,
        )
        for (correspondingSupertype in correspondingSupertypes) {
            val current = correspondingSupertype as? ConeCangJieType ?: continue
            val substitution = linkedMapOf<TypeConstructorMarker, ConeCangJieType>()
            if (collectOwnerSubstitution(current, expectedInterfaceType, substitution)) {
                val targetType = createTypeSubstitutorByTypeConstructor(substitution, session.typeContext, false).substituteOrSelf(initialOwnerType)
                if (targetType.enumConstructorOwnerClassIdOrNull() == ownerClassId &&
                    !containsCandidateFreshVariable(targetType)
                ) {
                    return EnumConstructorTargetTypeResult.Resolved(targetType)
                }
            }
        }

        return if (correspondingSupertypes.isNotEmpty()) {
            EnumConstructorTargetTypeResult.UnableToInferExpectedOwner
        } else {
            EnumConstructorTargetTypeResult.NotApplicable
        }
    }

    /** expected type 到 enum owner 的反向推断结果。 */
    private sealed interface EnumConstructorTargetTypeResult {
        data class Resolved(val type: ConeCangJieType) : EnumConstructorTargetTypeResult
        data object UnableToInferExpectedOwner : EnumConstructorTargetTypeResult
        data object NotApplicable : EnumConstructorTargetTypeResult
    }

    /** 从已实例化的 enum supertype 与 expected interface 反向收集 owner fresh 变量替换。 */
    private fun collectOwnerSubstitution(
        actualType: ConeCangJieType,
        expectedType: ConeCangJieType,
        substitution: MutableMap<TypeConstructorMarker, ConeCangJieType>,
    ): Boolean {
        if (actualType is ConeTypeVariableType) {
            val previous = substitution.putIfAbsent(actualType.typeConstructor, expectedType)
            return previous == null || previous == expectedType
        }
        if (actualType is ConeLookupTagBasedType && expectedType is ConeLookupTagBasedType) {
            if (actualType.expandedClassIdOrPrimitiveClassId != expectedType.expandedClassIdOrPrimitiveClassId) {
                return false
            }
            if (actualType.typeArguments.size != expectedType.typeArguments.size) return false
            return actualType.typeArguments.zip(expectedType.typeArguments).all { (actualArgument, expectedArgument) ->
                collectOwnerSubstitution(actualArgument.type, expectedArgument.type, substitution)
            }
        }
        return actualType == expectedType
    }

    /**
     * 构造器只消费其语法允许的返回目标：enum 使用同一个 owner，CPointer 使用
     * 带类型实参的目标。其余期望类型由完成后的表达式检查负责，不能反向补全泛型。
     */
    private fun Candidate.shouldUseExpectedTypeForCompletion(
        expectedType: ConeCangJieType,
    ): Boolean {
        // 官方 typealias 构造调用先经 alias target 替换生成构造器候选；
        // expected type 属于外层初始化/赋值检查，不能反向补全该候选并吞掉真实不匹配。
        if ((symbol as? CfirConstructorSymbol)?.typeAliasConstructorInfo != null &&
            typeArgumentMapping != TypeArgumentMapping.NoExplicitArguments
        ) {
            return false
        }
        return shouldUseExpectedTypeForEnumConstructor(expectedType, session) &&
                shouldUseExpectedTypeForBuiltinPointerConstructor(expectedType, session)
    }

    /**
     * 返回能够作为 enum constructor owner 的 class id。
     *
     * 普通 enum 使用自身 class id；标准库 `Option` 作为 enum sugar 的 class-like 载体在此被统一识别。
     */
    private fun ConeCangJieType.enumConstructorOwnerClassIdOrNull(): ClassId? = when (this) {
        is ConeEnumType -> classId
        is ConeClassLikeType -> classId.takeIf { it == StdlibClassIds.Option }
        else -> null
    }

    /**
     * 在类型确实代表指定 enum owner 时抽取 owner 的类型实参。
     *
     * 该函数同时支持 `ConeEnumType` 和用于 `Option` sugar 的 class-like 类型表示。
     */
    private fun ConeCangJieType.enumTypeArgumentsForClassId(classId: ClassId): List<ConeCangJieType>? = when (this) {
        is ConeEnumType -> typeArguments.map { it.type }.takeIf { this.classId == classId }
        is ConeClassLikeType -> typeArguments.map { it.type }.takeIf { this.classId == classId }
        else -> null
    }

    /**
     * 判断 synthetic fake function 是否应把期望类型作为 equality 约束参与完成。
     *
     * 赋值右侧和显式类型初始化器保留表达式自己的类型检查路径；其他场景下 fake function 需要 equality
     * 来避免把目标类型仅作为宽松 subtype 约束而丢失表达式精确类型。
     */
    private fun Candidate.isSyntheticFunctionCallThatShouldUseEqualityConstraint(
        expectedType: ConeCangJieType,
    ): Boolean {
        // 官方 ChkIfExpr/ChkMatchExpr/ChkTryExpr 对已确定的 value target 逐分支检查；Any 也是合法 target。
        // 只对正式 select 的确定目标加 equality，未固定 lambda R/T 不因此获得任意 Any 解。
        if (callInfo.callKind == CallKind.SyntheticSelect && !expectedType.isUnit &&
            !expectedType.contains { it is ConeTypeVariableType || it is ConeErrorType }
        ) return true
        if (components.context.isInsideAssignmentOrInitializerValue) return false
        val symbol = symbol as? CfirCallableSymbol ?: return false
        return symbol.origin == CfirDeclarationOrigin.Synthetic.FakeFunction && !expectedType.isUnitOrAny()
    }

    /**
     * 判断类型是否为不应驱动 synthetic fake function equality 约束的顶层类型。
     */
    private fun ConeCangJieType.isUnitOrAny(): Boolean {
        return with(session.typeContext) {
            this@isUnitOrAny.isUnit() || this@isUnitOrAny == ConeAnyType
        }
    }

    /**
     * 对指定候选执行约束系统完成。
     *
     * 调用方可复用已创建的 postponed analyzer；未提供时会基于当前 resolution context 创建新的 analyzer。
     * 完成期间发现的 postponed atom 会回调 analyzer 解析 lambda、callable reference 等上下文依赖表达式。
     */
    fun <T> runCompletionForCall(
        candidate: Candidate,
        completionMode: ConstraintSystemCompletionMode,
        call: T,
        initialType: ConeCangJieType,
        analyzer: PostponedArgumentsAnalyzer? = null,
    ) where T : CfirExpression, T : CfirResolvable {
        val actualAnalyzer = analyzer ?: createPostponedArgumentsAnalyzer(transformer.resolutionContext)
        completer.complete(
            candidate.system.asConstraintSystemCompleterContext(),
            completionMode,
            listOf(ConeAtomWithCandidate(call, candidate)),
            initialType,
            transformer.resolutionContext,
        ) { atom, withPCLASession ->
            val privateGraphs = candidate.retainedChildSessions.filter { it.ownsPrivateElement(atom.expression) }
            check(privateGraphs.size <= 1) { "A postponed atom belongs to multiple retained private graphs" }
            val privateGraph = privateGraphs.singleOrNull()
            if (privateGraph == null) actualAnalyzer.analyze(candidate.system, atom, candidate, withPCLASession)
            else checkNotNull(privateGraph.analyzePostponedAtom)(candidate.system, atom, candidate, withPCLASession)
        }
    }

    /**
     * 为 factory pattern 场景把 lambda 的返回类型替换为新的返回类型变量。
     *
     * 该类型变量作为 lambda 返回值和外层候选之间的桥接约束，允许 lambda body 的返回表达式继续反推工厂调用。
     */
    fun prepareLambdaAtomForFactoryPattern(
        atom: ConeResolvedLambdaAtom,
        candidate: Candidate,
    ) {
        val expectedFunctionType = atom.expectedType as? ConeFunctionType ?: return
        val returnVariable = atom.candidateOfOuterCall.createInferenceVariable(
            atom.anonymousFunction, CfirInferenceVariableRole.FACTORY_LAMBDA_RETURN,
        ) {
            ConeTypeVariableForLambdaReturnType(
                atom.anonymousFunction,
                PostponedArgumentInputTypesResolver.TYPE_VARIABLE_NAME_FOR_LAMBDA_RETURN_TYPE,
            )
        }
        val csBuilder = candidate.system.getBuilder()
        val previous = csBuilder.currentStorage().allTypeVariables[returnVariable.typeConstructor]
        if (previous == null) csBuilder.registerVariable(returnVariable)
        else check(previous === returnVariable)

        val revisedExpectedType = ConeFunctionType(
            parameterTypes = expectedFunctionType.parameterTypes,
            returnType = returnVariable.defaultType,
            isCFunc = expectedFunctionType.isCFunc,
            isClosureType = expectedFunctionType.isClosureType,
            hasVariableLenArg = expectedFunctionType.hasVariableLenArg,
            attributes = expectedFunctionType.attributes,
        )

        csBuilder.addSubtypeConstraint(
            revisedExpectedType,
            expectedFunctionType,
            ConeArgumentConstraintPosition(atom.anonymousFunction),
        )
        atom.replaceExpectedType(revisedExpectedType, returnVariable.defaultType)
        atom.replaceTypeVariableForLambdaReturnType(returnVariable)
    }

    /**
     * 创建把完成结果写回 CFIR 树的 transformer。
     *
     * writer 会应用最终 substitutor，并同步处理 return type 计算、数据流分析结果、
     * 整数字面量/操作符近似以及 body resolve 上下文中的完成模式。
     */
    private class FullCompletionAuthority(
        override val candidate: Candidate,
        override val root: CfirExpression,
        override val system: org.cangnova.cangjie.resolve.calls.inference.model.ConstraintSystemImpl,
    ) : CfirFullCompletionAuthority {
        override val generation: Any = candidate.unscopedCompletionGeneration
        override val writerEpoch: Any = candidate.unscopedWriterEpoch
    }

    /**
     * 标准 completeCall 的实际 FULL producer；正常返回后才创建 provenance。
     * internal 仅供协议测试直接驱动相同生产方法，不从已闭合 CS 推断 FULL。
     */
    internal fun <T> runFullCompletionForCall(
        candidate: Candidate,
        call: T,
        initialType: ConeCangJieType = candidate.substitutedReturnTypeFromCalculator(),
        analyzer: PostponedArgumentsAnalyzer = createPostponedArgumentsAnalyzer(transformer.resolutionContext),
    ): CfirFullCompletionAuthority where T : CfirExpression, T : CfirResolvable {
        check(!candidate.isSourceCompletionWithdrawn) { "Withdrawn source producer cannot run FULL completion" }
        val reference = call.calleeReference
        val scope = candidate.implicitTypeComputationScope
        check((reference is CfirNamedReferenceWithCandidate && reference.candidate === candidate) ||
            (scope != null && scope.graph.matchesResolvedCompletionReference(scope, candidate, call, reference))) {
            "FULL receipt preparation changed its actual root candidate"
        }
        runCompletionForCall(candidate, ConstraintSystemCompletionMode.FULL, call, initialType, analyzer)
        check(!candidate.isSourceCompletionWithdrawn) { "Source producer was withdrawn during FULL completion" }
        if (candidate.requiresIndependentLambdaSynthesis() && candidate.usedOuterCs && candidate.isSuccessful) {
            // 成功的 native 定义将捕获变量约束交回实际 parent；失败产品留在自身候选，不能污染另一分支。
            // 移交发生在 FULL 凭据创建前，之后的 writer 使用同一候选与已同步的系统。
            inferenceSession.processPartiallyResolvedCall(
                call,
                candidate.callInfo.resolutionMode,
                ConstraintSystemCompletionMode.FULL,
            )
        }
        return FullCompletionAuthority(candidate, call, candidate.system)
    }

    /** 标准 FULL 分支在 asReadOnlyStorage 后的实际 factory 接线；唯一输入是上述 producer 的凭证。 */
    internal fun createCompletionResultsWriterForFullCompletion(
        authority: CfirFullCompletionAuthority,
        substitutor: ConeSubstitutor,
    ): CfirCallCompletionResultsWriterTransformer {
        check(!authority.candidate.isSourceCompletionWithdrawn && authority.system === authority.candidate.system &&
            authority.generation === authority.candidate.unscopedCompletionGeneration &&
            authority.writerEpoch === authority.candidate.unscopedWriterEpoch) {
            "FULL producer authority was revoked before writer creation"
        }
        return createCompletionResultsWriter(substitutor, CfirCallCompletionResultsWriterTransformer.Mode.Normal,
            authority.system, authority.root, authority.candidate, authority)
    }

    fun createCompletionResultsWriter(
        substitutor: ConeSubstitutor,
        mode: CfirCallCompletionResultsWriterTransformer.Mode = CfirCallCompletionResultsWriterTransformer.Mode.Normal,
        completionSystem: org.cangnova.cangjie.resolve.calls.inference.model.ConstraintSystemImpl? = null,
        completionRoot: CfirExpression? = null,
        completionCandidate: Candidate? = null,
    ): CfirCallCompletionResultsWriterTransformer =
        createCompletionResultsWriter(substitutor, mode, completionSystem, completionRoot, completionCandidate, null)

    /** 显式 FULL producer 私有通道；普通公开 factory 不能 mint 或消费 unscoped receipt。 */
    private fun createCompletionResultsWriter(
        substitutor: ConeSubstitutor,
        mode: CfirCallCompletionResultsWriterTransformer.Mode,
        completionSystem: org.cangnova.cangjie.resolve.calls.inference.model.ConstraintSystemImpl?,
        completionRoot: CfirExpression?,
        completionCandidate: Candidate?,
        fullAuthority: CfirFullCompletionAuthority?,
    ): CfirCallCompletionResultsWriterTransformer {
        check(completionCandidate?.isSourceCompletionWithdrawn != true) { "Final writer source producer was withdrawn" }
        if (completionSystem != null && completionCandidate != null &&
            components.context.implicitTypeComputationScope?.privateTreeScope() == null &&
            completionCandidate.implicitTypeComputationScope?.privateTreeScope() == null
        ) {
            // PRIVATE 任务用其真实 lexical/DFA writer 执行；退出生产阶段后再创建本次 FORMAL lease。
            val owners = java.util.Collections.newSetFromMap(
                java.util.IdentityHashMap<CfirPCLAInferenceSession, Boolean>(),
            )
            completionCandidate.retainedChildSessions.toList().forEach { graph ->
                val hasPrivateProducers = graph.needsPrivateAdditionalResultsCompletion(completionCandidate, completionSystem) ||
                        completionCandidate.postponedPCLACalls.any { call ->
                    val actual = (call as? ConeAtomWithCandidate)?.candidate ?: return@any false
                    val scope = actual.implicitTypeComputationScope
                    scope?.graph === graph && scope.mode == CfirImplicitTypeComputationMode.PRIVATE &&
                        !graph.isCandidateWithdrawn(actual) && graph.ownCalls.any { it === call }
                }
                if (!hasPrivateProducers) return@forEach
                check(graph.completionOwnerCandidate === completionCandidate) {
                    "Retained PRIVATE producer changed its actual candidate owner"
                }
                val owner = checkNotNull(graph.inferenceOwner)
                if (owners.add(owner)) {
                    owner.completeRetainedPrivateCallProducers(completionCandidate, completionSystem, substitutor)
                }
            }
        }
        val leases = java.util.IdentityHashMap<CfirImplicitTypeComputation, CfirRetainedCompletionLease>()
        val candidates = java.util.IdentityHashMap<CfirElement, Candidate>()
        val argumentReplacements = java.util.IdentityHashMap<CfirElement, Pair<Candidate, CfirExpression>>()
        val completionOwners = mutableListOf<Candidate>()
        if (completionSystem != null) {
            val root = checkNotNull(completionRoot) { "Final writer requires its actual completion root" }
            val scopes = java.util.IdentityHashMap<CfirImplicitTypeComputation, CfirImplicitTypeComputationScope>()
            components.context.implicitTypeComputationScope?.let { scopes[it.graph] = it }
            val collector = object : org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid() {
                private val visitedElements = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<CfirElement, Boolean>())
                private val visitedCandidates = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Candidate, Boolean>())
                private val pendingCandidates = ArrayDeque<Candidate>()
                private val queuedAtoms = mutableListOf<Pair<Candidate, ConeAtomWithCandidate>>()
                private val acceptedCandidateAliases = mutableListOf<ConeAtomWithCandidate>()
                private val acceptedAtoms = java.util.Collections.newSetFromMap(
                    java.util.IdentityHashMap<ConeResolutionAtom, Boolean>(),
                )
                private val retainedGraphs = java.util.Collections.newSetFromMap(
                    java.util.IdentityHashMap<CfirImplicitTypeComputation, Boolean>(),
                )

                private fun remember(candidate: Candidate) {
                    if (candidate.isSourceCompletionWithdrawn) return
                    if (visitedCandidates.add(candidate)) {
                        pendingCandidates.addLast(candidate)
                        completionOwners += candidate
                    }
                }

                /** 实际 AST 引用先行选择；队列绑定验证全部别名后才登记选择，队列顺序不决定 winner。 */
                fun bindCandidate(expression: CfirElement, candidate: Candidate) {
                    if (candidate.isSourceCompletionWithdrawn ||
                        candidate.implicitTypeComputationScope?.graph?.isCandidateWithdrawn(candidate) == true
                    ) return
                    val previous = candidates[expression]
                    check(previous == null || previous === candidate || previous.isSourceCompletionWithdrawn ||
                        previous.implicitTypeComputationScope?.graph?.isCandidateWithdrawn(previous) == true
                    ) { "Completion carrier has conflicting actual candidates" }
                    candidates[expression] = candidate
                    // 先收集真实 carrier；replacement/return atom 闭合之前不能撤销同槽的 accepted successor。
                    candidate.implicitTypeComputationScope?.let { scopes[it.graph] = it }
                    remember(candidate)
                }

                /** return atoms 和 replacements 属于实际已接受 Candidate，不能只遍历尚未采用它们的原 AST。 */
                private fun collectAcceptedAtom(atom: ConeResolutionAtom) {
                    if (!acceptedAtoms.add(atom)) return
                    atom.expression.accept(this)
                    when (atom) {
                        is ConeAtomWithCandidate -> {
                            remember(atom.candidate)
                            val reference = (atom.expression as? CfirResolvable)?.calleeReference as? CfirNamedReferenceWithCandidate
                            if (reference == null || reference.candidate === atom.candidate) {
                                bindCandidate(atom.expression, atom.candidate)
                            } else acceptedCandidateAliases += atom
                        }
                        is ConeResolvedLambdaAtom -> if (atom.analyzed) atom.returnStatements.forEach(::collectAcceptedAtom)
                        is org.cangnova.cangjie.cfir.resolve.calls.ConeResolutionAtomWithPostponedChild ->
                            atom.subAtom?.let(::collectAcceptedAtom)
                        is org.cangnova.cangjie.cfir.resolve.calls.ConeResolutionAtomWithSingleChild ->
                            atom.subAtom?.let(::collectAcceptedAtom)
                        else -> atom.processCandidatesAndPostponedAtoms(::remember, {})
                    }
                }

                private fun collectAcceptedReplacements(owner: Candidate) {
                    owner.argumentReplacements.orEmpty().forEach { (original, replacement) ->
                        if (original === replacement) return@forEach
                        val previous = argumentReplacements[original]
                        check(previous == null || previous.first === owner && previous.second === replacement) {
                            "Completion replacement has conflicting actual owners or carriers"
                        }
                        argumentReplacements[original] = owner to replacement
                        replacement.accept(this)
                    }
                    owner.postponedAtoms.forEach(::collectAcceptedAtom)
                }

                fun collectQueuedBindings() {
                    // 先读 root 及所有真实 carrier 的当前引用，不用旧 queued candidate 撤销当前 AST。
                    do {
                        while (pendingCandidates.isNotEmpty()) {
                            val owner = pendingCandidates.removeFirst()
                            if (owner.isSourceCompletionWithdrawn || owner.implicitTypeComputationScope?.graph?.isCandidateWithdrawn(owner) == true) continue
                            if (owner.callInfo.callSite in argumentReplacements) continue
                            collectAcceptedReplacements(owner)
                            retainedGraphs.addAll(owner.retainedChildSessions)
                            for (atom in owner.postponedPCLACalls.toList()) {
                                val registeredWriter = owner.pclaCallWriters[atom]
                                if (registeredWriter != null) {
                                    continue
                                }
                                atom.expression.accept(this)
                                if (atom is ConeAtomWithCandidate) {
                                    queuedAtoms += owner to atom
                                    remember(atom.candidate)
                                }
                            }
                        }
                        if (components.context.implicitTypeComputationScope?.privateTreeScope() == null &&
                            completionCandidate?.implicitTypeComputationScope?.privateTreeScope() == null
                        ) {
                            retainedGraphs.addAll(scopes.keys)
                            for (graph in retainedGraphs.toList()) {
                                graph.collectCompletedFormalCallCarriers(visitedElements) { carrier, candidate ->
                                    if (carrier !in argumentReplacements && candidates[carrier] == null) {
                                        bindCandidate(carrier, candidate)
                                    }
                                }
                            }
                        }
                        // 完成 carrier 自身仍可持有真实 child 队列，按原身份集合遍历到闭合。
                    } while (pendingCandidates.isNotEmpty())
                    // accepted replacement 闭合后先选择实际 carrier，再按原 guard 检验 queued aliases。
                    // owning Candidate 已接受的 predecessor -> successor 关系是当前写回树，不以遍历顺序选 winner。
                    argumentReplacements.keys.forEach { original ->
                        val seen = java.util.Collections.newSetFromMap(
                            java.util.IdentityHashMap<CfirElement, Boolean>(),
                        )
                        var current = original
                        while (current in argumentReplacements) {
                            check(seen.add(current)) { "Completion replacement contains an owning cycle" }
                            current = checkNotNull(argumentReplacements[current]).second
                        }
                        candidates.remove(original)
                    }
                    val selected = java.util.Collections.newSetFromMap(
                        java.util.IdentityHashMap<Candidate, Boolean>(),
                    )
                    fun selectActualCandidate(actual: Candidate) {
                        check(!actual.isSourceCompletionWithdrawn) { "Withdrawn source producer cannot be selected for completion" }
                        if (selected.add(actual)) actual.implicitTypeComputationScope?.let { scope ->
                            check(!scope.graph.isCandidateWithdrawn(actual)) {
                                "Accepted completion carrier belongs to a withdrawn candidate"
                            }
                            scope.graph.selectCompletionCandidate(scope, actual)
                        }
                    }
                    candidates.values.forEach(::selectActualCandidate)
                    // return atom 的旧别名与 queued 别名遵循相同的 actual AST-first 规则。
                    for (atom in acceptedCandidateAliases) {
                        if (atom.expression in argumentReplacements) continue
                        bindCandidate(atom.expression, atom.candidate)
                    }
                    candidates.values.forEach(::selectActualCandidate)
                    for ((owner, atom) in queuedAtoms) {
                        if (owner.isSourceCompletionWithdrawn || atom.candidate.isSourceCompletionWithdrawn) continue
                        if (atom.expression in argumentReplacements) continue
                        // 在 forward graph 的 resolved carrier collector 闭合之后判断；不能提前遮住 FORMAL binding。
                        if (fullAuthority != null && atom.candidate.implicitTypeComputationScope == null &&
                            candidates[atom.expression]?.implicitTypeComputationScope == null
                        ) {
                            val system = checkNotNull(completionSystem)
                            val receipt = owner.unscopedCompletionReceipt(atom, system)
                            if (receipt?.canConsume(owner, system) == true) continue
                            val previousResult = owner.postponedPCLACalls.filterIsInstance<ConeAtomWithCandidate>().any { previous ->
                                previous !== atom && previous.expression === atom.expression &&
                                    owner.unscopedCompletionReceipt(previous, system)?.matchesCurrentResult() == true
                            }
                            val actual = ((atom.expression as? CfirResolvable)?.calleeReference as? CfirNamedReferenceWithCandidate)?.candidate
                            check(!previousResult || actual === atom.candidate) {
                                "Unscoped queued replacement has no actual candidate reference"
                            }
                        }
                        bindCandidate(atom.expression, atom.candidate)
                    }
                    candidates.values.forEach(::selectActualCandidate)
                    completionOwners.removeAll { it !in selected }
                }

                override fun visitElement(element: CfirElement) {
                    if (!visitedElements.add(element)) return
                    val candidate = ((element as? CfirResolvable)?.calleeReference as? CfirNamedReferenceWithCandidate)?.candidate
                    if (candidate != null) bindCandidate(element, candidate)
                    element.acceptChildren(this)
                }
            }
            root.accept(collector)
            completionCandidate?.let { collector.bindCandidate(root, it) }
            collector.collectQueuedBindings()
            scopes.forEach { (graph, scope) -> leases[graph] = graph.captureCompletionLease(scope, root, completionSystem) }
        }
        return CfirCallCompletionResultsWriterTransformer(
            components.session,
            components.scopeSession,
            substitutor,
            components.returnTypeCalculator,
            components.session.typeApproximator,
            components.dataFlowAnalyzer,
            components.integerLiteralAndOperatorApproximationTransformer,
            components.context,
            transformer.declarationsTransformer,
            mode,
            completionSystem = completionSystem,
        ).also {
            it.bindCompletionAuthority(leases, candidates, argumentReplacements)
            it.bindSourceCompletionRoot(completionCandidate)
            it.bindUnscopedCompletionOwners(completionOwners)
            if (fullAuthority != null) it.activateUnscopedFullCompletion(fullAuthority)
        }
    }

    /**
     * 返回候选在当前替换状态下的完成后结果类型。
     */
    fun completedResultType(candidate: Candidate): ConeCangJieType = candidate.substitutedReturnTypeFromCalculator()

    /**
     * 为当前调用上下文创建 postponed argument 分析器。
     *
     * analyzer 将 lambda 分析器、推断组件和 call resolver 组合起来，供约束完成器在需要时解析延迟表达式。
     */
    fun createPostponedArgumentsAnalyzer(context: ResolutionContext): PostponedArgumentsAnalyzer {
        return PostponedArgumentsAnalyzer(
            context,
            LambdaAnalyzerImpl(),
            session.inferenceComponents,
            transformer.components.callResolver,
        )
    }

    /** 首遍与重查共用 CFG 返回集合；有目标时正文已完成子 lambda，不能重新登记 postponed 输入。 */
    private fun collectLambdaReturnArguments(
        lambda: CfirAnonymousFunction,
        expectedReturnType: ConeCangJieType?,
    ): List<ConeResolutionAtom> =
        components.dataFlowAnalyzer.returnExpressionsOfAnonymousFunction(lambda).map { returnInfo ->
            val rawAtom = ConeResolutionAtom.createRawAtom(returnInfo.expression)
            when {
                expectedReturnType == null -> rawAtom
                rawAtom is ConeAtomWithCandidate -> rawAtom
                else -> ConeSimpleLeafResolutionAtom(returnInfo.expression, allowUnresolvedExpression = false)
            }
        }

    /** 重查只替换原 atom 的返回产品，复用正式约束提交入口与原返回变量，不另建完成 owner。 */
    internal fun applyReanalyzedLambdaBody(
        candidate: Candidate,
        lambda: CfirAnonymousFunction,
    ) {
        val atom =
            candidate.postponedAtoms.filterIsInstance<ConeResolvedLambdaAtom>().single {
                it.anonymousFunction === lambda
            }
        val system = candidate.system
        val substitutor = system.buildCurrentSubstitutor()
        createPostponedArgumentsAnalyzer(transformer.resolutionContext)
            .applyResultsOfAnalyzedLambdaToCandidateSystem(
                system,
                atom,
                candidate,
                ReturnArgumentsAnalysisResult(collectLambdaReturnArguments(lambda, null), additionalConstraints = null),
            ) { type ->
                substitutor.safeSubstitute(system, type).asCone()
            }
    }

    /**
     * 约束系统完成期间使用的 lambda 分析器实现。
     *
     * 它负责按推断出的函数类型重写 lambda 参数、返回类型引用，解析 lambda body，
     * 并把返回表达式重新包装成可继续进入约束系统的 resolution atom。
     */
    private inner class LambdaAnalyzerImpl : LambdaAnalyzer {
        /**
         * 分析 lambda body 并返回可作为返回值约束来源的 atom 集合。
         *
         * 当 PCLA 会话启用时，lambda body 在独立的 PCLA inference session 中解析；
         * 否则解析期间产生的额外约束会被收集并返回给外层约束系统。
         */
        override fun analyzeAndGetLambdaReturnArguments(
            lambdaAtom: ConeResolvedLambdaAtom,
            parameters: List<ConeCangJieType>,
            expectedReturnType: ConeCangJieType?,
            candidate: Candidate,
            withPCLASession: Boolean,
            forOverloadByLambdaReturnType: Boolean,
        ): ReturnArgumentsAnalysisResult {
            val lambda = lambdaAtom.anonymousFunction
            val expectedFunctionType = lambdaAtom.expectedType
                ?.let { candidate.system.buildCurrentSubstitutor().asCone().substituteOrSelf(it) }
                ?.fullyExpandedType(session) as? ConeFunctionType
            lambda.replaceMatchingParameterFunctionType(expectedFunctionType)
            val parameterTypingFailure = expectedFunctionType?.let { lambda.lambdaParameterTypingFailure(session, it) }
            rewriteLambdaParameterTypes(lambda.valueParameters, parameters, candidate, withPCLASession, parameterTypingFailure)

            val expectedReturnTypeRef = expectedReturnType?.let { returnType ->
                lambda.returnTypeRef.resolvedTypeFromPrototype(
                    returnType,
                    lambda.source?.fakeElement(CjFakeSourceElementKind.ImplicitTypeRef),
                )
            }
            // 对位 Kotlin LambdaAnalyzer：每轮安装本轮目标；没有目标时清除旧输出引用。
            lambda.replaceReturnTypeRef(expectedReturnTypeRef ?: components.noExpectedType)

            /**
             * 只有当 lambda 返回类型已经被当前约束系统定到“可用 expected type”时，
             * 才把整个函数类型下传给 lambda body。
             *
             * 若这里把尚未固定的 `lambdaAtom.returnType` 也强行塞进 expected type，
             * builder-inference 场景会过早把 lambda body 压成
             * `ARGUMENT_TYPE_MISMATCH` / `CANNOT_INFER_PARAMETER_TYPE`，
             * 而不是继续让返回值约束反向流回外层调用。
             */
            val resolutionMode = expectedReturnType
                ?.let { returnType ->
                    org.cangnova.cangjie.cfir.resolve.withExpectedType(
                        ConeFunctionType(
                            parameterTypes = parameters,
                            returnType = returnType,
                            isCFunc = expectedFunctionType?.isCFunc ?: false,
                            isClosureType = expectedFunctionType?.isClosureType ?: false,
                            hasVariableLenArg = expectedFunctionType?.hasVariableLenArg ?: false,
                            attributes = expectedFunctionType?.attributes ?: org.cangnova.cangjie.cfir.types.ConeAttributes.Empty,
                        ),
                    )
                }
                ?: ResolutionMode.ContextDependent
            var additionalConstraints: ConstraintStorage? = null

            transformer.context.withAnonymousFunctionTowerDataContext(lambda.symbol) {
                val lambdaExpression = lambdaAtom.expression as CfirAnonymousFunctionExpression
                val declarationsTransformer = transformer.declarationsTransformer
                val enclosingPclaSession = transformer.context.inferenceSession as? CfirPCLAInferenceSession
                // synthetic body 会按同一 Candidate 的 AST/cache 边界重查；即使输入已经确定，
                // 首轮任务也必须归该 Candidate，不能写入随后不会被其 reset 清理的 enclosing 队列。
                // 归属由真实 callSite/body 身份和 enclosing 的 exact outerCandidate 判定，不由名字或目标类型推导。
                val needsOwnedSyntheticSession = candidate.callInfo.callSite === lambdaExpression &&
                    (enclosingPclaSession == null || !enclosingPclaSession.isOuterCandidate(candidate))
                val pclaInferenceSession = runIf(withPCLASession || needsOwnedSyntheticSession) {
                    candidate.lambdasAnalyzedWithPCLA += lambda
                    /*
                     * 仅 synthetic 顶层 lambda 启用逐语句 postponed 处理：
                     * 这类 lambda 的形参在首轮 body resolve 时仍是 fresh 占位，
                     * 必须按官方 ChkLambda 在语句边界立即固定唯一解，否则后续语句的
                     * fresh-receiver 代表候选会把错误侧 owner 约束反向写入共享系统。
                     * 普通 expected-type lambda 的形参已有具体类型，保持既有批处理语义。
                     */
                    val statementProcessingOwnerLambda =
                        if (candidate.callInfo.callSite is CfirAnonymousFunctionExpression) lambda else null
                    if (enclosingPclaSession != null) {
                        enclosingPclaSession.createChildSession(candidate, statementProcessingOwnerLambda)
                    } else {
                        CfirPCLAInferenceSession(
                            candidate,
                            session.inferenceComponents,
                            statementProcessingOwnerLambda = statementProcessingOwnerLambda,
                        )
                    }
                }

                if (pclaInferenceSession != null) {
                    transformer.context.withInferenceSession(pclaInferenceSession) {
                        declarationsTransformer.doTransformAnonymousFunctionBodyFromCallCompletion(
                            lambdaExpression,
                            expectedReturnTypeRef,
                            resolutionMode,
                        )
                    }
                    /*
                     * PCLA 会话在 lambda body 中使用 common constraint system 解析嵌套调用。
                     * 顶层无上下文 lambda 的参数 placeholder 约束也产生在这个系统中；
                     * body 完成后必须提交回当前候选，后续 completion 才能固定并写回函数类型。
                     */
                    pclaInferenceSession.applyResultsToMainCandidate()
                } else {
                    additionalConstraints = transformer.context.inferenceSession.runLambdaCompletion(
                        candidate,
                        forOverloadByLambdaReturnType,
                    ) {
                        declarationsTransformer.doTransformAnonymousFunctionBodyFromCallCompletion(
                            lambdaExpression,
                            expectedReturnTypeRef,
                            resolutionMode,
                        )
                    }
                }
            }
            transformer.context.dropContextForAnonymousFunction(lambda)

            val returnArguments = collectLambdaReturnArguments(lambda, expectedReturnType)

            return ReturnArgumentsAnalysisResult(returnArguments, additionalConstraints)
        }

        /**
         * 用推断出的输入类型填写省略标注的 lambda 形参。
         *
         * 显式参数已按源码解析并作为约束输入，不能被目标类型覆盖。省略参数的输入类型先按
         * lambda 输入位点近似；缺失的输入类型写入 `ConeCannotInferValueParameterType`。
         */
        private fun rewriteLambdaParameterTypes(
            parameters: List<CfirValueParameter>,
            inferredTypes: List<ConeCangJieType>,
            candidate: Candidate,
            withPCLASession: Boolean,
            parameterTypingFailure: CfirLambdaParameterTypingFailure?,
        ) {
            parameters.forEachIndexed { index, parameter ->
                // 官方ChkFuncParam对显式标注始终保留fp.type->ty；目标类型只填充省略参数。
                // 外层推断失败属于调用，不能把该错误写入合法的源码参数类型。
                if (!parameter.hasOmittedLambdaParameterType()) return@forEachIndexed
                if (parameterTypingFailure != null && index >= parameterTypingFailure.firstUncheckedParameterIndex) {
                    parameter.replaceReturnTypeRef(
                        parameter.returnTypeRef.resolvedTypeFromPrototype(
                            parameterTypingFailure.parameterErrorType, parameter.returnTypeRef.source,
                        ),
                    )
                    return@forEachIndexed
                }
                if (index >= inferredTypes.size) {
                    parameter.replaceReturnTypeRef(
                        buildErrorTypeRef {
                            diagnostic = ConeCannotInferValueParameterType(
                                parameter.symbol,
                                "Lambda or anonymous function has more parameters than expected",
                            )
                            source = parameter.source
                        },
                    )
                    return@forEachIndexed
                }

                val approximated = inferredTypes[index].approximateLambdaInputType(
                    parameter.symbol,
                    withPCLASession,
                    candidate,
                )
                val newTypeRef = if (parameter.returnTypeRef is CfirImplicitTypeRef) {
                    val source =
                        parameter.source?.fakeElement(CjFakeSourceElementKind.ImplicitReturnTypeOfLambdaValueParameter)
                    approximated.toResolvedTypeRef(source)
                } else {
                    val source = parameter.returnTypeRef.source
                    parameter.returnTypeRef.resolvedTypeFromPrototype(approximated, source)
                }
                parameter.replaceReturnTypeRef(newTypeRef)
            }
        }
    }

    /**
     * 将 lambda 输入类型近似为可安全写回形参声明的类型。
     *
     * 如果输入仍是不可报告为真实参数类型的 fresh type variable，则转成错误类型；
     * 否则使用类型近似器向上近似，避免把内部推断变量泄漏到 CFIR 形参类型引用。
     */
    private fun ConeCangJieType.approximateLambdaInputType(
        valueParameter: CfirValueParameterSymbol?,
        isRootLambdaForPCLASession: Boolean,
        containingCandidate: Candidate,
    ): ConeCangJieType {
        if (useErrorTypeInsteadOfTypeVariableForParameterType(isRootLambdaForPCLASession, containingCandidate)) {
            val diagnostic = valueParameter?.let {
                ConeCannotInferValueParameterType(
                    it,
                    isTopLevelLambda = containingCandidate.isSyntheticCallForTopLevelLambda(),
                )
            } ?: ConeCannotInferValueParameterType(null, "Cannot infer parameter type")
            return ConeErrorType(diagnostic)
        }
        if (containingCandidate.isSyntheticCallForTopLevelLambda() &&
            containsSyntheticTopLevelLambdaBoundaryVariable(containingCandidate)
        ) {
            return this
        }

        return session.typeApproximator.approximateToSuperType(
            this,
            TypeApproximatorConfiguration.IntermediateApproximationToSupertypeAfterCompletionInK2,
        ) ?: this
    }

    /**
     * 顶层无上下文 lambda 的参数类型可能由成员访问反推出复合边界，
     * 例如 `l.iterator()` 会得到 `Array<Tfresh>`。该 fresh variable 属于
     * synthetic accept 候选的约束系统，必须保留到函数体约束收集与重查结束，
     * 再在定义点的最终 completion 中统一消除内部推断变量。
     */
    private fun ConeCangJieType.containsSyntheticTopLevelLambdaBoundaryVariable(
        containingCandidate: Candidate,
    ): Boolean {
        val availableVariables = containingCandidate.system.currentStorage().allTypeVariables.keys
        if (availableVariables.isEmpty()) return false
        return contains { type ->
            type is org.cangnova.cangjie.cfir.types.ConeTypeVariableType &&
                    type.typeConstructor in availableVariables
        }
    }

    /**
     * 判断 lambda 形参类型中的 fresh type variable 是否应立即错误化。
     *
     * 普通无上下文 lambda 不应把内部推断变量暴露给形参类型；PCLA 根 lambda 和当前 PCLA 会话只错误化
     * 没有关联源码类型参数的变量。synthetic 顶层 lambda 按仓颉官方语义延后到 completion 阶段统一处理。
     */
    private fun ConeCangJieType.useErrorTypeInsteadOfTypeVariableForParameterType(
        isRootLambdaForPCLASession: Boolean,
        containingCandidate: Candidate,
    ): Boolean {
        if (this !is org.cangnova.cangjie.cfir.types.ConeTypeVariableType) return false

        /*
         * 仓颉官方 `SynLamExpr` 会为无上下文 lambda 参数创建 placeholder type variable，
         * 再由成员访问语法（MemSig/Mem2Decls）反推出接收者候选类型。synthetic 顶层
         * lambda 正是 CFIR 承载该语义的入口，因此这里不能沿用 Kotlin 对普通无上下文
         * lambda 的立即错误化策略；仍无法推断的变量会在后续 completion 阶段统一报错。
         */
        if (containingCandidate.isSyntheticCallForTopLevelLambda() && typeConstructor.originalTypeParameter == null) {
            return false
        }

        if (isRootLambdaForPCLASession || inferenceSession is CfirPCLAInferenceSession) {
            return false
        }
        return true
    }
}

/**
 * 判断候选函数是否属于 cast 期望类型特性可使用的简单泛型函数。
 *
 * 该函数要求无显式类型实参、唯一类型参数直接作为返回类型，并且该类型参数不出现在任何值参数类型中。
 */
private fun Candidate.isFunctionForExpectTypeFromCastFeature(): Boolean {
    if (typeArgumentMapping != TypeArgumentMapping.NoExplicitArguments) return false
    val cfir = symbol.cfir as? CfirFunction ?: return false
    return cfir.isFunctionForExpectTypeFromCastFeature()
}

/**
 * 判断函数声明是否符合 cast 期望类型驱动返回类型推断的结构条件。
 *
 * 条件成立时，调用完成可以把 cast 目标类型作为返回类型 subtype 约束加入，而不会反向污染入参类型。
 */
internal fun CfirFunction.isFunctionForExpectTypeFromCastFeature(): Boolean {
    val typeParameter = typeParameters.singleOrNull() ?: return false
    val returnType = returnTypeRef.coneTypeSafe<ConeCangJieType>() ?: return false

    if ((returnType.unwrap() as? ConeTypeParameterType)?.lookupTag != typeParameter.symbol.toLookupTag()) {
        return false
    }

    fun CfirTypeRef.isBadType(): Boolean {
        return coneTypeSafe<ConeCangJieType>()
            ?.contains {
                (it.unwrap() as? ConeTypeParameterType)?.lookupTag == typeParameter.symbol.toLookupTag()
            } != false
    }

    return valueParameters.none { it.returnTypeRef.isBadType() }
}

/**
 * 记录 class-like 类型解析 lookup。
 *
 * 当前实现保留接口入口，实际记录逻辑仍等待基本类型过滤策略收敛后启用。
 */
fun CfirLookupTrackerComponent.recordClassLikeLookup(classId: ClassId, source: CjSourceElement?, fileSource: CjSourceElement?) {
//TODO 排除基本类型
//    if ( classId !in StandardClassIds.allBuiltinTypes) {
//        val classFqName = classId.asSingleFqName()
//        recordLookup(classFqName.shortName().asString(), classFqName.parent().asString(), source, fileSource)
//    }
}

/**
 * 递归记录类型解析产生的 class-like lookup。
 *
 * 错误类型和缺失 source 的类型不会记录；普通类型会记录自身 class id，并继续递归记录所有类型实参。
 */
fun CfirLookupTrackerComponent.recordTypeResolveAsLookup(
    type: ConeCangJieType?,
    source: CjSourceElement?,
    fileSource: CjSourceElement?,
) {
    if (type == null) return
    if (source == null && fileSource == null) return // TODO: investigate all cases
    if (type is ConeErrorType) return // TODO: investigate whether some cases should be recorded, e.g. unresolved
    type.classId?.let { classId ->
        recordClassLikeLookup(classId, source, fileSource)
    }
    type.typeArguments.forEach {
        recordTypeResolveAsLookup(it.type, source, fileSource)
    }
}


/**
 * 将 Cone 类型直接包装为新的 resolved/error type ref。
 *
 * 该路径用于隐式 lambda 形参等没有可复用原型引用的位置。
 */
private fun ConeCangJieType.toResolvedTypeRef(source: CjSourceElement?): CfirResolvedTypeRef {
    return when (this) {
        is ConeErrorType -> buildErrorTypeRef {
            this.source = source
            coneType = this@toResolvedTypeRef
            diagnostic = this@toResolvedTypeRef.diagnostic
        }

        else -> buildResolvedTypeRef {
            this.source = source
            coneType = this@toResolvedTypeRef
        }
    }
}

/**
 * 将当前类型断言为简单 Cone 类型。
 *
 * 调用点已经限定在类型参数包装判定路径，若结构不满足说明上游类型模型不符合该路径的不变量。
 */
private fun ConeCangJieType.unwrap(): ConeSimpleCangJieType = this as ConeSimpleCangJieType
