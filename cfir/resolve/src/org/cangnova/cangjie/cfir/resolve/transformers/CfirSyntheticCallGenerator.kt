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

package org.cangnova.cangjie.cfir.resolve.transformers

import org.cangnova.cangjie.cfir.types.asCone

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.toCfirResolvedTypeRef
import org.cangnova.cangjie.cfir.common.moduleData
import org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.DEFAULT_STATUS_FOR_STATUSLESS_DECLARATIONS
import org.cangnova.cangjie.cfir.declarations.builder.buildNamedFunction
import org.cangnova.cangjie.cfir.declarations.builder.buildTypeParameter
import org.cangnova.cangjie.cfir.declarations.builder.buildValueParameter
import org.cangnova.cangjie.cfir.declarations.impl.CfirDeclarationStatusImpl
import org.cangnova.cangjie.cfir.declarations.lambdaParameterShapeExpectedFunctionType
import org.cangnova.cangjie.cfir.diagnostic.ArgumentTypeMismatch
import org.cangnova.cangjie.cfir.diagnostic.ConeInapplicableCandidateError
import org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder
import org.cangnova.cangjie.cfir.expressions.CfirAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirIfExpression
import org.cangnova.cangjie.cfir.expressions.CfirMatchExpression
import org.cangnova.cangjie.cfir.expressions.CfirTryExpression
import org.cangnova.cangjie.cfir.expressions.CfirSpawnExpression
import org.cangnova.cangjie.cfir.references.CfirStubReference
import org.cangnova.cangjie.cfir.references.builder.buildErrorNamedReference
import org.cangnova.cangjie.cfir.diagnostics.ConeSimpleDiagnostic
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticKind
import org.cangnova.cangjie.cfir.expressions.builder.buildArgumentList
import org.cangnova.cangjie.cfir.expressions.builder.buildFunctionCall
import org.cangnova.cangjie.cfir.expressions.builder.buildFunctionCallCopy
import org.cangnova.cangjie.cfir.resolve.ResolutionMode
import org.cangnova.cangjie.cfir.resolve.CfirLambdaBodyReinferenceData
import org.cangnova.cangjie.cfir.resolve.CfirResolutionSnapshot
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.resolve.body.CfirAbstractBodyResolveTransformer
import org.cangnova.cangjie.cfir.resolve.calls.ResolutionContext
import org.cangnova.cangjie.cfir.resolve.calls.hasUninferredLambdaParameterType
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CallInfo
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CallKind
import org.cangnova.cangjie.cfir.resolve.calls.candidate.Candidate
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CandidateFactory
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CfirNamedReferenceWithCandidate
import org.cangnova.cangjie.cfir.resolve.calls.candidate.createErrorReferenceWithExistingCandidate
import org.cangnova.cangjie.cfir.resolve.calls.candidate.processCandidatesAndPostponedAtoms
import org.cangnova.cangjie.cfir.resolve.inference.inferenceComponents
import org.cangnova.cangjie.cfir.resolve.inference.CfirPCLAInferenceSession
import org.cangnova.cangjie.cfir.resolve.inference.CfirCallCompletionResultsWriterTransformer
import org.cangnova.cangjie.cfir.session.builtinTypes
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.symbols.constructType
import org.cangnova.cangjie.cfir.types.StdlibClassIds
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeParameterSymbol
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterTypeImpl
import org.cangnova.cangjie.cfir.symbols.CfirValueParameterSymbol
import org.cangnova.cangjie.cfir.types.ConeAnyType
import org.cangnova.cangjie.cfir.visitors.transformSingle
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeDiagnostic
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.ConeFunctionType
import org.cangnova.cangjie.cfir.types.ConeTypeVariableType
import org.cangnova.cangjie.cfir.resolve.substitution.asCone
import org.cangnova.cangjie.cfir.types.builder.buildResolvedTypeRef
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.contains
import org.cangnova.cangjie.cfir.types.typeContext
import org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.resolve.calls.inference.buildCurrentSubstitutor
import org.cangnova.cangjie.resolve.calls.inference.components.ConstraintSystemCompletionMode
import org.cangnova.cangjie.resolve.calls.tasks.ExplicitReceiverKind
import org.cangnova.cangjie.source.CjSourceElement

/**
 * 生成只参与解析流水线的合成调用。
 *
 * 对齐 Kotlin FIR `FirSyntheticCallGenerator`：顶层 lambda 的 accept 与控制流分支的 select
 * 都由真实函数签名、CandidateFactory、实参检查、postponed completion 和正式结果 writer 处理。
 * 控制流 select 由原表达式承载，不在运行时 CFG 中增加函数调用。
 */
class CfirSyntheticCallGenerator(
    /** body resolve transformer 共享组件。 */
    private val components: CfirAbstractBodyResolveTransformer.BodyResolveTransformerComponents,
) {
    /** 当前解析 session。 */
    private val session get() = components.session

    /**
     * 用合成外层调用解析匿名函数表达式。
     *
     * 匿名函数会作为单个实参传入 synthetic accept 函数，使普通调用完成逻辑负责 expected type 与 lambda body。
     */
    fun resolveAnonymousFunctionExpressionWithSyntheticOuterCall(
        anonymousFunctionExpression: CfirAnonymousFunctionExpression,
        expectedTypeData: ResolutionMode.WithExpectedType?,
        context: ResolutionContext,
    ): CfirExpression {
        val argumentList = buildArgumentList {
            arguments += anonymousFunctionExpression
        }
        val parameterType = expectedTypeData?.expectedType
            ?.takeUnless { it.isUnitOrAny() }
            ?: ConeAnyType
        parameterType.functionTypeForLambdaShape()?.let { expectedFunctionType ->
            val anonymousFunction = anonymousFunctionExpression.anonymousFunction
            anonymousFunction.lambdaParameterShapeExpectedFunctionType = expectedFunctionType
            anonymousFunction.replaceMatchingParameterFunctionType(expectedFunctionType)
        }
        val reference = generateCalleeReferenceToFunctionWithSingleParameterOfSpecifiedType(
            callSite = anonymousFunctionExpression,
            argument = anonymousFunctionExpression,
            parameterType = parameterType,
            context = context,
        )
        val fakeCall = buildFunctionCall {
            source = anonymousFunctionExpression.source
            calleeReference = reference
            this.argumentList = argumentList
        }
        // synthetic accept 的 carrier 由本构造入口登记；retained PRIVATE 队列不能把它当作外来调用。
        components.context.implicitTypeComputationScope?.registerDerivedElement(anonymousFunctionExpression, fakeCall)

        components.dataFlowAnalyzer.enterCallArguments(fakeCall, argumentList.arguments)
        components.dataFlowAnalyzer.enterAnonymousFunctionExpression(anonymousFunctionExpression)
        components.dataFlowAnalyzer.exitCallArguments()
        components.dataFlowAnalyzer.enterFunctionCall(fakeCall)

        val preBodyResolveSnapshot = CfirResolutionSnapshot.capture(anonymousFunctionExpression)
        val preRetainedSnapshot = components.context.implicitTypeComputationScope?.let { scope ->
            scope.graph.captureReplayState(scope, anonymousFunctionExpression, preservedCallSite = anonymousFunctionExpression)
        }
        val anonymousFunction = anonymousFunctionExpression.anonymousFunction
        if (parameterType == ConeAnyType &&
            (anonymousFunction.valueParameters.isNotEmpty() || !anonymousFunction.hasNestedAnonymousFunction())
        ) {
            val implicitBodyResolveComputationSession = components.transformer.implicitBodyResolveComputationSession
            val implicitBodyResolveSnapshot = preBodyResolveSnapshot.captureImplicitBodyCache(implicitBodyResolveComputationSession)
            // 官方 SynLamExpr 先收集函数体约束并重查，再在定义点决定未标注参数是否有解。
            // 无参数 lambda 只有在自身不含嵌套 lambda 时才需要这一步重查；嵌套 lambda
            // 的 body 已在首次 completion 中按其调用参数类型完成，恢复外层快照会把这些
            // 捕获引用一并恢复成原始 stub。含输入参数的 lambda 仍按输入推断规则重查。
            // 第一遍只固定已有充分约束的变量；最终 FULL completion 仍由普通调用完成器负责。
            components.callCompleter.runCompletionForCall(
                candidate = reference.candidate,
                completionMode = ConstraintSystemCompletionMode.PCLA_POSTPONED_CALL,
                call = fakeCall,
                initialType = components.callCompleter.completedResultType(reference.candidate),
            )
            val provisionalSubstitutor = reference.candidate.system.currentStorage()
                .buildCurrentSubstitutor(session.typeContext, emptyMap()).asCone()
            buildFunctionCallCopy(fakeCall) {}.transformSingle(
                components.callCompleter.createCompletionResultsWriter(
                    provisionalSubstitutor,
                    CfirCallCompletionResultsWriterTransformer.Mode.TopLevelSyntheticCallInPclaCompletion,
                ),
                null,
            )
            val inferenceData = CfirLambdaBodyReinferenceData(
                anonymousFunctionExpression,
                preBodyResolveSnapshot,
                implicitBodyResolveComputationSession,
                implicitBodyResolveSnapshot,
                preRetainedSnapshot,
                reference.candidate.postponedAtoms
                    .filterIsInstance<org.cangnova.cangjie.cfir.resolve.calls.ConeResolvedLambdaAtom>()
                    .single { it.anonymousFunction === anonymousFunction }
                    .typeVariableForLambdaReturnType,
            )
            inferenceData.reanalyzeTopLevelLambdaBodyIfPossible(reference)
        }
        val resultingCall = components.callCompleter.completeCall(fakeCall, ResolutionMode.ContextIndependent)
        (resultingCall.calleeReference as? CfirDiagnosticHolder)
            ?.diagnostic
            ?.let { diagnostic -> anonymousFunctionExpression.restoreActualTypeAfterSyntheticTypeMismatch(diagnostic) }

        components.dataFlowAnalyzer.exitFunctionCall(resultingCall, callCompleted = true)
        return resultingCall.argumentList.arguments.single()
    }

    /**
     * synthetic call 因 lambda 与非函数 expected type 不匹配时，恢复 lambda 的真实推断类型。
     *
     * completion writer 会在错误候选上把整个 lambda 暂时写成 expected type；该类型不能
     * 作为字段/局部声明初始化器的实际类型。只接受当前 lambda 整体对应的单一
     * [ArgumentTypeMismatch]，并沿候选约束系统替换其 actual type，避免吞掉形参/返回体等
     * 其他 lambda 诊断或重复生成错误。
     */
    private fun CfirAnonymousFunctionExpression.restoreActualTypeAfterSyntheticTypeMismatch(
        diagnostic: ConeDiagnostic,
    ) {
        if (diagnostic !is ConeInapplicableCandidateError) return
        val candidate = diagnostic.candidate as? Candidate ?: return
        val mismatch = candidate.diagnostics.singleOrNull { candidateDiagnostic ->
            candidateDiagnostic is ArgumentTypeMismatch && candidateDiagnostic.argument === this
        } as? ArgumentTypeMismatch ?: return

        // FULL 后只借用原 candidate 的只读完成快照，不能读取会触发 rebase 的 currentStorage。
        val substitutor = candidate.withConstraintSystemForCompletionResults { system ->
            system.captureStorage().buildCurrentSubstitutor(session.typeContext, emptyMap()).asCone()
        }
        val actualType = substitutor.substituteOrSelf(mismatch.actualType)
        anonymousFunction.replaceTypeRef(
            actualType.toCfirResolvedTypeRef(anonymousFunction.typeRef.source, anonymousFunction.typeRef),
        )
    }

    /**
     * synthetic accept 首轮 completion 后，若 lambda 参数类型已经能从 body 约束中确定，
     * 立即恢复首轮解析前的 body 并重算一次，清除同一 body 内早期成员访问/操作符解析留下的旧错误。
     */
    private fun CfirLambdaBodyReinferenceData.reanalyzeTopLevelLambdaBodyIfPossible(
        reference: CfirNamedReferenceWithCandidate,
    ) {
        val lambda = lambdaExpression.anonymousFunction
        // 首遍在 accept 自己的 PCLA 会话收集并求解。只有完整输入签名已解出，才执行
        // ResetLambdaForReinfer；部分参数的暂定解不能作为第二遍的源码输入。
        // 正文内模式绑定本轮变为确定类型时，下一遍消费该完整签名并清除旧成员发现产品。
        var remainingPasses = MAX_LAMBDA_REINFER_PASSES
        while (remainingPasses-- > 0) {
            val parameterTypesBeforePass = lambda.currentInferredBodyTypes()
            if (!runLambdaBodyReinferPass(reference)) return
            if (!lambda.currentInferredBodyTypes().newlyDeterminedComparedTo(parameterTypesBeforePass)) return
        }
    }

    /**
     * 执行一遍「恢复 body 前状态 + 按当前替换结果定型形参 + 重解 body」。
     *
     * 返回 false 表示当前替换结果还不足以写回 lambda 函数类型（[applyCompletionResult]
     * 拒绝），此时保持既有状态不再重试。
     */
    private fun CfirLambdaBodyReinferenceData.runLambdaBodyReinferPass(
        reference: CfirNamedReferenceWithCandidate,
    ): Boolean {
        val candidate = reference.candidate
        val storage = candidate.system.currentStorage()
        val substitutor = storage.buildCurrentSubstitutor(session.typeContext, emptyMap()).asCone()
        // returnStatements 会在恢复时变动，先冻结旧 body 的实际 AST 域；外部 receiver/实参不被撤权。
        val previousBodyElements = java.util.Collections.newSetFromMap(
            java.util.IdentityHashMap<CfirElement, Boolean>(),
        )
        lambdaExpression.anonymousFunction.body?.accept(object : CfirVisitorVoid() {
            override fun visitElement(element: CfirElement) {
                if (previousBodyElements.add(element)) element.acceptChildren(this)
            }
        })
        val previousBodyCandidates = java.util.Collections.newSetFromMap(
            java.util.IdentityHashMap<Candidate, Boolean>(),
        )
        (candidate.postponedPCLACalls.toList() + candidate.postponedAtoms.toList()).forEach { atom ->
            atom.processCandidatesAndPostponedAtoms(
                { previous ->
                    if (previous !== candidate && previous.callInfo.callSite in previousBodyElements) {
                        previousBodyCandidates += previous
                    }
                },
                {},
            )
        }
        val applied = applyCompletionResult(
            substitutor = substitutor,
            restoreBodyResolveState = true,
            cacheOwner = components.transformer.implicitBodyResolveComputationSession,
            actualSystem = candidate.system,
        )
        if (!applied) return false

        candidate.resetLambdaBodyResolutionResults(previousBodyCandidates)
        val expression = lambdaExpression
        val lambda = expression.anonymousFunction
        // 重查继续使用同一 synthetic Candidate 的队列，继承实际 enclosing 的类型变量 constructor authority；
        // 首轮和重查都不能把 body 调用提前移交给 enclosing Candidate。
        val enclosingPclaSession = components.context.inferenceSession as? CfirPCLAInferenceSession
        val pclaInferenceSession = if (enclosingPclaSession != null) {
            enclosingPclaSession.createChildSession(candidate, lambda)
        } else {
            CfirPCLAInferenceSession(
                candidate,
                session.inferenceComponents,
                statementProcessingOwnerLambda = lambda,
            )
        }
        components.context.withAnonymousFunctionTowerDataContext(lambda.symbol) {
            components.context.withInferenceSession(pclaInferenceSession) {
                components.transformer.declarationsTransformer.doTransformAnonymousFunctionBodyFromCallCompletion(
                    expression,
                    null,
                )
            }
            pclaInferenceSession.applyResultsToMainCandidate()
            // 恢复树后旧返回 atom 不再代表本次正文；按正式入口提交新集合，保留根 atom 与原 R。
            components.callCompleter.applyReanalyzedLambdaBody(candidate, lambda)
        }
        components.context.dropContextForAnonymousFunction(lambda)
        val completedStorage = candidate.system.currentStorage()
        val completedSubstitutor = completedStorage.buildCurrentSubstitutor(session.typeContext, emptyMap()).asCone()
        return applyCompletionResult(
            substitutor = completedSubstitutor,
            restoreBodyResolveState = false,
            cacheOwner = components.transformer.implicitBodyResolveComputationSession,
            actualSystem = candidate.system,
        )
    }

    /** lambda 各值形参当前的类型（未解析时为 null）。 */
    private fun org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction.currentInferredBodyTypes(): List<ConeCangJieType?> {
        val types = valueParameters.map { it.returnTypeRef.coneTypeOrNull }.toMutableList()
        body?.accept(object : org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid() {
            override fun visitElement(element: org.cangnova.cangjie.cfir.CfirElement) {
                if (element is org.cangnova.cangjie.cfir.declarations.CfirPatternBindingVariable) {
                    types += element.returnTypeRef.coneTypeOrNull
                }
                element.acceptChildren(this)
            }
        }, null)
        return types
    }

    /**
     * 是否有形参从「仍含未定推断变量」变成了完全确定的类型。
     *
     * 只有这种「本轮真的解出了新形参」才值得再重查一遍；形参始终未定或本来就确定时
     * 继续重查不会产生新信息，只会重复劳动甚至无法终止。
     */
    private fun List<ConeCangJieType?>.newlyDeterminedComparedTo(previous: List<ConeCangJieType?>): Boolean {
        if (size != previous.size) return true
        return indices.any { index ->
            val before = previous[index]
            val after = this[index]
            after != null && (before == null || before.contains { it is ConeTypeVariableType }) &&
                    !after.contains { it is ConeTypeVariableType }
        }
    }

    /**
     * 对位 Kotlin generateCalleeForWhenExpression；真实 if 持有 select 候选，分支保持原 AST。
     * 实参 atom 将各自候选系统接入真正父调用，select 不产生额外运行时 call exit。
     */
    fun generateCalleeForIfExpression(
        ifExpression: CfirIfExpression,
        context: ResolutionContext,
        resolutionMode: ResolutionMode,
    ): CfirIfExpression {
        check(ifExpression.calleeReference === CfirStubReference) { "If select was resolved twice" }
        val branches = listOf(ifExpression.thenBranch, checkNotNull(ifExpression.elseBranch))
        val name = Name.special("<synthetic-if-select>")
        val function = generateSyntheticSelectFunction(ifExpression, name, branches)
        ifExpression.replaceCalleeReference(generateCalleeReferenceWithCandidate(
            ifExpression, function, branches, name, context, resolutionMode,
            CallKind.SyntheticSelect,
            org.cangnova.cangjie.cfir.resolve.inference.CfirSyntheticCallRole.IF_SELECT,
        ))
        return ifExpression
    }

    /** 对位 Kotlin generateCalleeForWhenExpression：每个真实 match 分支体是 select 实参。 */
    fun generateCalleeForMatchExpression(
        matchExpression: CfirMatchExpression,
        context: ResolutionContext,
        resolutionMode: ResolutionMode,
    ): CfirMatchExpression {
        check(matchExpression.calleeReference === CfirStubReference) { "Match select was resolved twice" }
        val branches = matchExpression.branches.map { it.body }
        val name = Name.special("<synthetic-match-select>")
        val function = generateSyntheticSelectFunction(matchExpression, name, branches)
        matchExpression.replaceCalleeReference(generateCalleeReferenceWithCandidate(
            matchExpression, function, branches, name, context, resolutionMode,
            CallKind.SyntheticSelect,
            org.cangnova.cangjie.cfir.resolve.inference.CfirSyntheticCallRole.MATCH_SELECT,
        ))
        return matchExpression
    }

    /** 对位 Kotlin generateCalleeForTryExpression：finally 不参加 try/catch 的结果 select。 */
    fun generateCalleeForTryExpression(
        tryExpression: CfirTryExpression,
        context: ResolutionContext,
        resolutionMode: ResolutionMode,
    ): CfirTryExpression {
        check(tryExpression.calleeReference === CfirStubReference) { "Try select was resolved twice" }
        val branches = listOf(tryExpression.tryBlock) + tryExpression.catches.map { it.body }
        val name = Name.special("<synthetic-try-select>")
        val function = generateSyntheticSelectFunction(tryExpression, name, branches)
        tryExpression.replaceCalleeReference(generateCalleeReferenceWithCandidate(
            tryExpression, function, branches, name, context, resolutionMode,
            CallKind.SyntheticSelect,
            org.cangnova.cangjie.cfir.resolve.inference.CfirSyntheticCallRole.TRY_SELECT,
        ))
        return tryExpression
    }

    /**
     * spawn 保留原 task lambda，借普通候选的 `<T>(() -> T): Future<T>` 传递目标。
     * Future 身份来自当前会话的真实库声明；没有核心声明时发布结构化错误，不制造类型壳。
     */
    fun generateCalleeForSpawnExpression(
        spawnExpression: CfirSpawnExpression,
        context: ResolutionContext,
        resolutionMode: ResolutionMode,
    ): CfirSpawnExpression {
        check(spawnExpression.calleeReference === CfirStubReference) { "Spawn task was resolved twice" }
        val name = Name.special("<synthetic-spawn-task>")
        val future = session.symbolProvider.getClassLikeSymbolByClassId(StdlibClassIds.Future)
        if (future == null) {
            val diagnostic = ConeSimpleDiagnostic("`core` package should be imported", DiagnosticKind.NoCoreObject)
            spawnExpression.replaceCalleeReference(
                buildErrorNamedReference {
                    source = spawnExpression.source
                    this.name = name
                    this.diagnostic = diagnostic
                },
            )
            spawnExpression.replaceConeTypeOrNull(ConeErrorType(diagnostic))
            return spawnExpression
        }
        val symbol = CfirNamedFunctionSymbol(CallableId(name))
        val (parameter, returnType) = generateSyntheticSelectTypeParameter(symbol, spawnExpression.source)
        val futureType = future.constructType(listOf(returnType))
        val function =
            buildNamedFunction {
                source = spawnExpression.source
                moduleData = session.moduleData
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                origin = CfirDeclarationOrigin.Synthetic.FakeFunction
                attributes = CfirDeclarationAttributes.EMPTY
                isLocal = true
                dispatchReceiverType = null
                status = CfirDeclarationStatusImpl()
                returnTypeRef = futureType.toCfirResolvedTypeRef()
                typeParameters += parameter
                valueParameters +=
                    buildSyntheticValueParameter(
                        symbol,
                        Name.identifier("task"),
                        ConeFunctionType(emptyList(), returnType),
                        spawnExpression.task.source,
                    )
                this.symbol = symbol
                this.name = name
                isMut = false
            }
        spawnExpression.replaceCalleeReference(
            generateCalleeReferenceWithCandidate(
                spawnExpression,
                function,
                listOf(spawnExpression.task),
                name,
                context,
                resolutionMode,
                CallKind.Function,
                org.cangnova.cangjie.cfir.resolve.inference.CfirSyntheticCallRole.SPAWN_TASK,
            ),
        )
        return spawnExpression
    }

    /** 对位 Kotlin generateSyntheticSelectTypeParameter，声明 T 与实际函数 symbol 绑定。 */
    private fun generateSyntheticSelectTypeParameter(
        functionSymbol: CfirNamedFunctionSymbol,
        source: CjSourceElement?,
    ): Pair<org.cangnova.cangjie.cfir.declarations.CfirTypeParameter, ConeCangJieType> {
        val typeParameterSymbol = CfirTypeParameterSymbol()
        val typeParameter = buildTypeParameter {
            this.source = source
            moduleData = session.moduleData
            resolvePhase = CfirResolvePhase.BODY_RESOLVE
            origin = CfirDeclarationOrigin.Synthetic.FakeFunction
            attributes = CfirDeclarationAttributes.EMPTY
            containingDeclarationSymbol = functionSymbol
            symbol = typeParameterSymbol
            name = Name.identifier("T")
            bounds += ConeAnyType.toCfirResolvedTypeRef()
        }
        return typeParameter to ConeTypeParameterTypeImpl(typeParameterSymbol.toLookupTag())
    }

    /**
     * 对位 Kotlin generateSyntheticSelectFunction；if、match、try 的全部值分支共享声明 T。
     * CFIR 使用自身正式形参模型，按实际分支数构造形参，不把分支包装成运行时 Array。
     */
    private fun generateSyntheticSelectFunction(
        callSite: CfirExpression,
        name: Name,
        branches: List<CfirExpression>,
    ): org.cangnova.cangjie.cfir.declarations.CfirNamedFunction {
        val functionSymbol = CfirNamedFunctionSymbol(CallableId(name))
        val (typeParameter, returnType) = generateSyntheticSelectTypeParameter(functionSymbol, callSite.source)
        return buildNamedFunction {
            source = callSite.source
            moduleData = session.moduleData
            resolvePhase = CfirResolvePhase.BODY_RESOLVE
            origin = CfirDeclarationOrigin.Synthetic.FakeFunction
            attributes = CfirDeclarationAttributes.EMPTY
            isLocal = true
            dispatchReceiverType = null
            status = CfirDeclarationStatusImpl()
            returnTypeRef = returnType.toCfirResolvedTypeRef()
            typeParameters += typeParameter
            branches.forEachIndexed { index, branch ->
                valueParameters += buildSyntheticValueParameter(
                    functionSymbol, Name.identifier("branch" + index), returnType, branch.source,
                )
            }
            symbol = functionSymbol
            this.name = name
            isMut = false
        }
    }

    /** 构造接受单个指定类型参数的合成函数候选引用。 */
    private fun generateCalleeReferenceToFunctionWithSingleParameterOfSpecifiedType(
        callSite: CfirExpression,
        argument: CfirExpression,
        parameterType: ConeCangJieType,
        context: ResolutionContext,
    ): CfirNamedReferenceWithCandidate {
        val name = SYNTHETIC_ACCEPT_SPECIFIC_TYPE_NAME
        val functionSymbol = CfirNamedFunctionSymbol(CallableId(name))
        val function = buildNamedFunction {
            source = callSite.source
            moduleData = session.moduleData
            resolvePhase = CfirResolvePhase.BODY_RESOLVE
            origin = CfirDeclarationOrigin.Synthetic.FakeFunction
            attributes = CfirDeclarationAttributes.EMPTY
            isLocal = true
            dispatchReceiverType = null
            status = CfirDeclarationStatusImpl()
            returnTypeRef = buildResolvedTypeRef {
                source = callSite.source
                coneType = session.builtinTypes.unitType
            }
            valueParameters += buildSyntheticValueParameter(
                ownerSymbol = functionSymbol,
                parameterName = SYNTHETIC_ACCEPT_PARAMETER_NAME,
                parameterType = parameterType,
                source = argument.source,
            )
            symbol = functionSymbol
            this.name = name
            isMut = false
        }
        return generateCalleeReferenceWithCandidate(
            callSite, function, listOf(argument), name, context, ResolutionMode.ContextIndependent,
            CallKind.Function,
            org.cangnova.cangjie.cfir.resolve.inference.CfirSyntheticCallRole.LAMBDA_ACCEPT,
        )
    }

    /** synthetic select/accept 共用真实 CandidateFactory、阶段 runner 和失败候选构造。 */
    private fun generateCalleeReferenceWithCandidate(
        callSite: CfirExpression,
        function: org.cangnova.cangjie.cfir.declarations.CfirNamedFunction,
        arguments: List<CfirExpression>,
        name: Name,
        context: ResolutionContext,
        resolutionMode: ResolutionMode,
        callKind: CallKind,
        role: org.cangnova.cangjie.cfir.resolve.inference.CfirSyntheticCallRole,
    ): CfirNamedReferenceWithCandidate {
        context.bodyResolveContext.implicitTypeComputationScope?.let { scope ->
            scope.graph.registerSyntheticSymbol(scope, callSite, function.symbol, role)
        }
        val callInfo = generateCallInfo(callSite, name, arguments, context, resolutionMode, callKind)
        val candidate = CandidateFactory(context, callInfo).createCandidate(
            callInfo = callInfo,
            symbol = function.symbol,
            originScope = null,
            explicitReceiverKind = ExplicitReceiverKind.NO_EXPLICIT_RECEIVER,
        )
        val applicability = components.resolutionStageRunner.processCandidate(candidate, context)
        val source = callSite.source

        if (!candidate.isSuccessful) {
            return createErrorReferenceWithExistingCandidate(
                candidate = candidate,
                diagnostic = ConeInapplicableCandidateError(applicability, candidate),
                source = source,
                resolutionContext = context,
                resolutionStageRunner = components.resolutionStageRunner,
            )
        }

        return CfirNamedReferenceWithCandidate(source, name, candidate)
    }

    /**
     * 判断无输入 lambda 是否包含嵌套匿名函数。
     *
     * 外层 synthetic-call 重算会恢复整个表达式快照；若 body 内还有嵌套 lambda，
     * 它们的调用参数完成结果必须保留，不能在没有输入类型变化时再次回退到 stub。
     */
    private fun CfirAnonymousFunction.hasNestedAnonymousFunction(): Boolean {
        var found = false
        body?.accept(object : CfirVisitorVoid() {
            override fun visitElement(element: CfirElement) {
                if (!found) element.acceptChildren(this, null)
            }

            override fun visitAnonymousFunctionExpression(
                anonymousFunctionExpression: CfirAnonymousFunctionExpression,
            ) {
                found = true
            }
        }, null)
        return found
    }

    /** 构造 synthetic accept/select 的值参数，owner 与声明类型都来自真实合成函数。 */
    private fun buildSyntheticValueParameter(
        ownerSymbol: CfirNamedFunctionSymbol,
        parameterName: Name,
        parameterType: ConeCangJieType,
        source: CjSourceElement?,
    ) = buildValueParameter {
        this.source = source
        moduleData = session.moduleData
        resolvePhase = CfirResolvePhase.BODY_RESOLVE
        origin = CfirDeclarationOrigin.Synthetic.FakeFunction
        attributes = CfirDeclarationAttributes.EMPTY
        isLocal = true
        dispatchReceiverType = null
        symbol = CfirValueParameterSymbol(CallableId(parameterName))
        containingDeclarationSymbol = ownerSymbol
        isNamed = false
        status = DEFAULT_STATUS_FOR_STATUSLESS_DECLARATIONS
        returnTypeRef = buildResolvedTypeRef {
            this.source = source
            coneType = parameterType
        }
        name = parameterName
        defaultValue = null
    }

    /** 为合成 accept 函数调用构造 [CallInfo]。 */
    private fun generateCallInfo(
        callSite: CfirExpression,
        name: Name,
        arguments: List<CfirExpression>,
        context: ResolutionContext,
        resolutionMode: ResolutionMode = ResolutionMode.ContextIndependent,
        callKind: CallKind = CallKind.Function,
    ): CallInfo = CallInfo(
        callSite = callSite,
        callKind = callKind,
        name = name,
        explicitReceiver = null,
        arguments = arguments,
        isUsedAsGetClassReceiver = false,
        typeArguments = emptyList(),
        session = session,
        containingFile = components.file,
        containingDeclarations = components.containingDeclarations,
        resolutionMode = resolutionMode,
    )

    /** 判断类型是否为 Unit 或 Any，作为 synthetic 参数类型时无需保留具体期望类型。 */
    private fun ConeCangJieType.isUnitOrAny(): Boolean =
        this == ConeAnyType || with(session.typeContext) { this@isUnitOrAny.isUnit() }

    /** 取得 lambda 头部诊断可使用的目标函数类型。 */
    private fun ConeCangJieType.functionTypeForLambdaShape(): ConeFunctionType? =
        this as? ConeFunctionType
            ?: fullyExpandedType(session) as? ConeFunctionType

    private companion object {
        val SYNTHETIC_ACCEPT_SPECIFIC_TYPE_NAME: Name = Name.special("<synthetic-accept-specific-type>")
        val SYNTHETIC_ACCEPT_PARAMETER_NAME: Name = Name.identifier("argument")

        /**
         * lambda body 重算的最大遍数，对齐官方两遍模型。
         *
         * 第一遍承担「逐语句收集约束 + body 末求解」，第二遍即官方
         * `ResetLambdaForReinfer` 后按已定型形参的重查；给出上界保证形参类型意外反复
         * 变化时也能终止。
         */
        const val MAX_LAMBDA_REINFER_PASSES: Int = 2
    }
}
