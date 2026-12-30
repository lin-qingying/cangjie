package org.cangnova.cangjie.cfir.analysis.collectors.components

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.analysis.checkers.CfirExtendSemantics
import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext
import org.cangnova.cangjie.cfir.analysis.checkers.context.findClosestDeclaration
import org.cangnova.cangjie.cfir.analysis.checkers.expression.isInvalidCompoundAssignmentCall
import org.cangnova.cangjie.cfir.analysis.checkers.firstOmittedLambdaParameterForInferenceFailure
import org.cangnova.cangjie.cfir.analysis.checkers.hasInvalidGenericTypeArgument
import org.cangnova.cangjie.cfir.analysis.checkers.hasUninferredOmittedLambdaParameterType
import org.cangnova.cangjie.cfir.analysis.checkers.isTypeParameterWithInvalidDeclaredUpperBoundsInCurrentContext
import org.cangnova.cangjie.cfir.analysis.checkers.isUnresolvedCascadeAfterFailedImport
import org.cangnova.cangjie.cfir.analysis.checkers.lambdaExpectedFunctionType
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors
import org.cangnova.cangjie.cfir.analysis.diagnostics.toCfirDiagnostics
import org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction
import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirEnum
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirStruct
import org.cangnova.cangjie.cfir.declarations.CfirTypeAlias
import org.cangnova.cangjie.cfir.declarations.CfirValueParameter
import org.cangnova.cangjie.cfir.declarations.hasOmittedLambdaParameterType
import org.cangnova.cangjie.cfir.declarations.isInsideFailedArgumentMapping
import org.cangnova.cangjie.cfir.diagnostic.ConeAmbiguityError
import org.cangnova.cangjie.cfir.diagnostic.ConeCannotInferValueParameterType
import org.cangnova.cangjie.cfir.diagnostic.ConeConstraintSystemHasContradiction
import org.cangnova.cangjie.cfir.diagnostic.ConeGenericTypeArgumentNotMatchConstraintError
import org.cangnova.cangjie.cfir.diagnostic.ConeInapplicableCandidateError
import org.cangnova.cangjie.cfir.diagnostic.ConeInvalidUnaryExprError
import org.cangnova.cangjie.cfir.diagnostic.ConeInvalidUnaryExprWithTargetError
import org.cangnova.cangjie.cfir.diagnostic.ConeNoMatchingFunctionCallError
import org.cangnova.cangjie.cfir.diagnostic.ConeNoMatchingInvokeOperatorError
import org.cangnova.cangjie.cfir.diagnostic.ConePostponedInferenceDiagnostic
import org.cangnova.cangjie.cfir.diagnostic.ConeTypeMismatchError
import org.cangnova.cangjie.cfir.diagnostic.ConeUnmatchedTypeArgumentsError
import org.cangnova.cangjie.cfir.diagnostic.ConeUnresolvedNameError
import org.cangnova.cangjie.cfir.diagnostic.ConeUnresolvedReferenceError
import org.cangnova.cangjie.cfir.diagnostic.ConeUnresolvedSymbolError
import org.cangnova.cangjie.cfir.diagnostic.ConeUnresolvedTypeQualifierError
import org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticReporter
import org.cangnova.cangjie.cfir.diagnostics.PendingDiagnosticReporter
import org.cangnova.cangjie.cfir.diagnostics.reportOn
import org.cangnova.cangjie.cfir.expressions.CfirAnnotationCall
import org.cangnova.cangjie.cfir.expressions.CfirAssignment
import org.cangnova.cangjie.cfir.expressions.CfirBinaryOp
import org.cangnova.cangjie.cfir.expressions.CfirComparisonExpression
import org.cangnova.cangjie.cfir.expressions.CfirErrorExpression
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCall
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCallOrigin
import org.cangnova.cangjie.cfir.expressions.CfirNamedAccessExpression
import org.cangnova.cangjie.cfir.expressions.CfirOptionalChainExpression
import org.cangnova.cangjie.cfir.expressions.CfirOptionalExpression
import org.cangnova.cangjie.cfir.expressions.CfirQualifiedAccessExpression
import org.cangnova.cangjie.cfir.expressions.CfirResolvedQualifier
import org.cangnova.cangjie.cfir.expressions.CfirReturnExpression
import org.cangnova.cangjie.cfir.expressions.CfirSuperReceiverExpression
import org.cangnova.cangjie.cfir.expressions.CfirWrappedExpression
import org.cangnova.cangjie.cfir.expressions.isMacroOrBuiltinAnnotation
import org.cangnova.cangjie.cfir.expressions.optionalChainSubjects
import org.cangnova.cangjie.cfir.references.CfirErrorNamedReference
import org.cangnova.cangjie.cfir.references.CfirErrorReference
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.references.CfirNamedReferenceWithCandidateBase
import org.cangnova.cangjie.cfir.references.CfirReference
import org.cangnova.cangjie.cfir.references.CfirResolvedErrorReference
import org.cangnova.cangjie.cfir.references.CfirSuperReference
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroResolution
import org.cangnova.cangjie.cfir.semantics.AbstractCallKind
import org.cangnova.cangjie.cfir.semantics.InvalidCallableReturnTypeInOverloadSet
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.types.CfirErrorTypeRef
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeDiagnostic
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.ConeTypeAliasType
import org.cangnova.cangjie.cfir.types.ConeUnreportedDuplicateDiagnostic
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.containsErrorType
import org.cangnova.cangjie.cfir.types.renderForDebugging
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.name.OperatorNameConventions
import org.cangnova.cangjie.psi.CjNodeTypes
import org.cangnova.cangjie.source.AbstractCjSourceElement
import org.cangnova.cangjie.source.CjFakeSourceElementKind
import org.cangnova.cangjie.source.CjSourceElement
import org.cangnova.cangjie.source.CjSourceElementOffsetStrategy
import org.cangnova.cangjie.source.fakeElement
import org.cangnova.cangjie.source.realElement

/**
 * 错误节点诊断收集组件（对应 Kotlin FIR 的 FirErrorNodeDiagnosticCollectorComponent）。
 *
 * 编译器前端的诊断报告被分为两个阶段：
 *   1. 解析阶段（resolve）：仅计算类型、绑定引用，将错误信息以 [ConeErrorType]
 *      的形式附着在 CFIR 节点的类型字段上，不直接输出诊断。
 *   2. 检查阶段（checker pass）：本组件在此阶段遍历 CFIR 树，从错误节点上
 *      "摘取"错误信息并转换为最终诊断报告。
 *
 * 具体职责：
 *   - 处理错误类型引用（[CfirErrorTypeRef]）
 *   - 处理错误表达式（[CfirErrorExpression]）
 *   - 处理错误引用（[CfirErrorReference]）
 *   - 处理节点上携带的 [ConeErrorType] 诊断
 *   - 对合成/假源码节点（fake source kind）做抑制，避免与专项 checker 重复报告
 *   - 通过 [ReportedConeDiagnosticKey] 去重，防止同一错误被多个重叠节点重复报告
 */
class ErrorNodeDiagnosticCollectorComponent(
    session: CfirSession,
    reporter: PendingDiagnosticReporter,
) : AbstractDiagnosticCollectorComponent(session, reporter) {
    /**
     * 已报告过的 [ConeDiagnostic] 的去重集合。
     *
     * 同一段源码上的同一类型错误可能被多个重叠 CFIR 节点（如函数调用、接收者、
     * 参数等）各自携带，使用源码偏移量 + 错误原因作为 key 保证每处错误只报告一次。
     */
    private val reportedConeDiagnostics = mutableSetOf<ReportedConeDiagnosticKey>()

    // ── visit 入口：针对各类可能携带错误的节点 ────────────────────────────────

    /** 访问未解析命名引用，并把其携带的诊断转换为普通 CFIR 诊断。 */
    override fun visitErrorNamedReference(
        errorNamedReference: CfirErrorNamedReference,
        data: CheckerContext,
    ) {
        processErrorReference(errorNamedReference, errorNamedReference.diagnostic, data)
    }

    /** 访问带候选的命名引用基类，并在其同时作为诊断 holder 时处理候选诊断。 */
    override fun visitNamedReferenceWithCandidateBase(
        namedReferenceWithCandidateBase: CfirNamedReferenceWithCandidateBase,
        data: CheckerContext,
    ) {
        val diagnosticHolder = namedReferenceWithCandidateBase as? CfirDiagnosticHolder
        if (diagnosticHolder != null) {
            processErrorReference(
                namedReferenceWithCandidateBase,
                diagnosticHolder.diagnostic,
                data,
            )
        }
    }

    /**
     * 访问已解析的类型引用（[CfirResolvedTypeRef]）。
     *
     * 即使类型引用"已解析"，其内部的 [ConeErrorType] 也可能携带诊断信息
     * （例如类型参数不合法），需要在此一并处理。
     */
    override fun visitResolvedTypeRef(
        resolvedTypeRef: CfirResolvedTypeRef,
        data: CheckerContext,
    ) {
        assert(resolvedTypeRef.coneType !is ConeErrorType) {
            "Instead use CfirErrorTypeRef for ${resolvedTypeRef.coneType.renderForDebugging()}"
        }
    }

    /** 访问已解析但仍表示错误的引用，并处理其保留的解析诊断。 */
    override fun visitResolvedErrorReference(
        resolvedErrorReference: CfirResolvedErrorReference,
        data: CheckerContext,
    ) {
        processErrorReference(resolvedErrorReference, resolvedErrorReference.diagnostic, data)
    }

    /** 访问已解析限定符并报告其非致命诊断（例如未导入直接书写的裸包前缀 `std.core.println` 中的 `std`）。 */
    override fun visitResolvedQualifier(
        resolvedQualifier: CfirResolvedQualifier,
        data: CheckerContext,
    ) {
        if (resolvedQualifier.nonFatalDiagnostics.isEmpty()) return
        val source = resolvedQualifier.source ?: return
        for (diagnostic in resolvedQualifier.nonFatalDiagnostics) {
            reportConeDiagnostic(diagnostic, source, data)
        }
    }

    /**
     * 访问错误类型引用（[CfirErrorTypeRef]）。
     *
     * [CfirErrorTypeRef] 保存需要在此处报告的诊断；其 [CfirErrorTypeRef.coneType] 可以
     * 是错误类型，也可以是在保留真实解析类型时附带诊断的类型。
     */

    override fun visitErrorTypeRef(
        errorTypeRef: CfirErrorTypeRef,
        data: CheckerContext,
    ) {
        if (errorTypeRef.isPostponedLambdaReturnTypeInFailedCall(data)) return
//        if (errorTypeRef.hasExpandedTypeAliasDeclarationSiteError()) return
        if (errorTypeRef.isNestedTypeAliasDeclarationSiteCascade(data)) return
        if (errorTypeRef.diagnostic.isUnresolvedCascadeAfterFailedImport(data)) return
        if (errorTypeRef.isMacroAnnotationTypeRef(data)) return

        // 仓颉把 annotation callee 作为名称引用处理：未解析的 annotation 名称应报告
        // UNRESOLVED_REFERENCE，而不是普通类型位置的 UNDECLARED_TYPE_NAME。该分支只
        // 处理 annotation 自身的 unresolved qualifier，其他 annotation 类型错误仍沿用
        // 通用 ConeDiagnostic 映射。
        if (errorTypeRef.reportUnresolvedAnnotationType(data)) return

        val source = errorTypeRef.source
        if (source != null) {
            val key =
                ReportedConeDiagnosticKey(
                    reason = errorTypeRef.diagnostic.reason,
                    sourceStart = source.startOffset,
                    sourceEnd = source.endOffset,
                    callStart = null,
                    callEnd = null,
                )
            if (!reportedConeDiagnostics.add(key)) return
        }

        reportCfirDiagnostic(
            errorTypeRef.diagnostic,
            source,
            data,
            // We provide a value parameter in case errorTypeRef is a type of this parameter
            valueParameter = data.containingElements.getOrNull(data.containingElements.lastIndex - 1) as? CfirValueParameter,
        )
    }

    /** 歧义或参数映射失败的调用未提交 lambda 返回类型，不能将暂定类型发布成独立推断失败。 */
    private fun CfirErrorTypeRef.isPostponedLambdaReturnTypeInFailedCall(context: CheckerContext): Boolean {
        if (diagnostic.unwrapUnreportedDuplicateDiagnostic() !== ConePostponedInferenceDiagnostic) return false
        val function = context.containingDeclarations.lastOrNull()?.cfir as? CfirAnonymousFunction ?: return false
        if (function.returnTypeRef !== this) return false
        if (function.isInsideFailedArgumentMapping == true) return true
        return context.callsOrAssignments.any { element ->
            val callDiagnostic = (element.toReferenceOrNull() as? CfirDiagnosticHolder)?.diagnostic
            callDiagnostic?.unwrapUnreportedDuplicateDiagnostic() is ConeAmbiguityError
        }
    }

    /**
     * declaration macro annotation 的 callee 类型引用不属于普通类型解析域。
     *
     * Raw builder 会把所有 declaration annotation 记录到 annotation metadata；只有宏
     * 分类结果确认该 surface 由宏构造消费时，annotation callee 才不属于普通类型解析域。
     * 普通未解析 annotation 的 resolution 是 [MacroResolution.CustomAnnotation]，必须继续
     * 报告其类型引用上的 unresolved 诊断。
     */
    private fun CfirErrorTypeRef.isMacroAnnotationTypeRef(context: CheckerContext): Boolean {
        val annotation =
            context.annotationCallContainingTypeRef(this)
                ?: return false
        // 普通注解的身份由 TYPES 发布；构造期宏注册表不能重新按短名吞掉类型错误。
        if (annotation.isMacroOrBuiltinAnnotation(context.session)) return true
        // 自定义 annotation 的 callee 仍经过普通类型解析器。已解析到泛型 annotation
        // 但省略类型实参时，通用类型诊断不属于 annotation 参数/目标检查；官方 parser
        // 已经把该位置识别为 annotation callee，不能再把它作为普通裸泛型类型使用。
        val unwrappedDiagnostic = diagnostic.unwrapUnreportedDuplicateDiagnostic()
        if (unwrappedDiagnostic is ConeUnmatchedTypeArgumentsError &&
            unwrappedDiagnostic.actualCount == 0
        ) {
            return true
        }
        return false
    }

    /** 查找当前错误类型引用所属的 annotation call。 */
    private fun CheckerContext.annotationCallContainingTypeRef(typeRef: CfirTypeRef): CfirAnnotationCall? =
        (
            callsOrAssignments.asReversed().asSequence() +
                containingElements.asReversed().asSequence()
        ).filterIsInstance<CfirAnnotationCall>()
            .firstOrNull { it.typeRef.containsTypeRef(typeRef) }

    /**
     * 把未解析 annotation callee 的类型解析错误还原为名称引用诊断。
     *
     * annotation 的 typeRef 仍复用普通类型解析器，因此其底层错误是
     * [ConeUnresolvedTypeQualifierError]；但官方语义把 `@Missing` 中的 Missing
     * 归类为 unresolved identifier。这里在 annotation 所有权边界上完成一次明确的
     * 诊断工厂转换，避免修改通用类型名称诊断规则。
     */
    private fun CfirErrorTypeRef.reportUnresolvedAnnotationType(context: CheckerContext): Boolean {
        if (context.annotationCallContainingTypeRef(this) == null) return false
        val unresolved =
            diagnostic.unwrapUnreportedDuplicateDiagnostic()
                as? ConeUnresolvedTypeQualifierError
                ?: return false
        val qualifier = unresolved.qualifiers.lastOrNull() ?: return false
        val source = qualifier.source ?: this.source ?: return false
        val key =
            ReportedConeDiagnosticKey(
                reason = unresolved.reason,
                sourceStart = source.startOffset,
                sourceEnd = source.endOffset,
                callStart = null,
                callEnd = null,
            )
        if (!reportedConeDiagnostics.add(key)) return true
        reporter.reportOn(
            source = source,
            factory = CfirErrors.UNRESOLVED_REFERENCE,
            a = qualifier.name.asString(),
            b = null,
            context = context,
        )
        return true
    }

    /**
     * annotation type resolve 会把原始 typeRef 保存在 delegated 链上；
     * macro annotation 过滤必须沿链识别当前错误 typeRef，不能只比较顶层对象身份。
     */
    private fun CfirTypeRef.containsTypeRef(target: CfirTypeRef): Boolean {
        var current: CfirTypeRef? = this
        while (current != null) {
            if (current === target) return true
            current = (current as? CfirResolvedTypeRef)?.delegatedTypeRef
        }
        return false
    }

    /**
     * typealias 展开类型的根 classifier 未解析时，嵌套类型实参上的未声明类型属于级联错误。
     *
     * 官方 cjc 在 `type x = List<T>` 中只报告 `List` 未声明；Kotlin FIR 也会通过
     * declaration-site typealias error 过滤避免使用点或嵌套节点重复报告。
     * 但父节点若只是 `ConeUnreportedDuplicateDiagnostic(T)`，真实错误所有者仍是内层 `T`，
     * 不能把这个重复包装当作根 classifier 错误继续抑制。
     */
    private fun CfirErrorTypeRef.isNestedTypeAliasDeclarationSiteCascade(context: CheckerContext): Boolean {
        if (diagnostic.unwrapUnreportedDuplicateDiagnostic() !is ConeUnresolvedTypeQualifierError) return false
        context.findClosestDeclaration<CfirTypeAlias>() ?: return false
        return context.containingElements
            .asReversed()
            .filterIsInstance<CfirErrorTypeRef>()
            .any { parent ->
                parent !== this &&
                    parent.diagnostic is ConeUnresolvedTypeQualifierError
            }
    }

    /**
     * 访问错误表达式节点（[CfirErrorExpression]）。
     *
     * 对齐 K2 `FirErrorNodeDiagnosticCollectorComponent.visitErrorExpression`：
     * 错误表达式自身的 [CfirErrorExpression.diagnostic] 是诊断源，不能通过
     * `coneTypeOrNull` 间接读取；无内层 expression 的错误表达式会把类型建模为
     * `ConeUnreportedDuplicateDiagnostic`，该诊断在映射层会被跳过。
     */
    override fun visitErrorExpression(
        errorExpression: CfirErrorExpression,
        data: CheckerContext,
    ) {
        if (errorExpression.diagnostic.isUnresolvedCascadeAfterFailedImport(data)) return
        val source = errorExpression.source as? CjSourceElement ?: return
        reportCfirDiagnostic(
            diagnostic = errorExpression.diagnostic,
            source = source,
            context = data,
            allowErrorTypeMismatch = true,
        )
    }

    // ── 错误引用处理 ──────────────────────────────────────────────────────────

    /**
     * 对引用进行过滤，只处理 [CfirErrorReference]。
     *
     * 过滤条件：如果持有该引用的调用/赋值节点其接收者本身已经无法解析
     * （即接收者类型为 [ConeErrorType] 且诊断为 unresolved 系列），
     * 则跳过——接收者错误已被单独报告，此处若再报会产生重复的级联错误信息。
     */
    private fun processErrorReference(
        reference: CfirReference,
        diagnostic: ConeDiagnostic,
        context: CheckerContext,
    ) {
        var source = reference.source
        val callOrAssignment =
            context.callsOrAssignments.lastOrNull { it.toReferenceOrNull() == reference }
                ?: context.containingElements.asReversed().firstOrNull { it.toReferenceOrNull() == reference }
        if (isDominatedNestedAmbiguity(diagnostic, callOrAssignment, context)) return
        if (((reference is CfirNamedReference && reference.name.asString() == "<super>") || reference is CfirSuperReference) &&
            context.findClosestDeclaration<CfirExtend>() != null
        ) {
            with(context) {
                reporter.reportOn(
                    source = source ?: callOrAssignment?.source,
                    factory = CfirErrors.EXTEND_SUPER_NOT_ALLOWED,
                )
            }
            return
        }
        if (diagnostic.isUnresolvedCascadeAfterFailedImport(context)) return
        if (diagnostic.unwrapUnreportedDuplicateDiagnostic() is ConeTypeMismatchError &&
            context.isReturnResultElement(callOrAssignment)
        ) {
            return
        }
        // 注解项上的 unresolved 已由其类型引用报告，保持与 Kotlin FIR 的去重位置一致。
        if (source?.elementType == CjNodeTypes.ANNOTATION && diagnostic is ConeUnresolvedNameError) return
        // Already reported in FirConventionFunctionCallChecker
        if (source?.kind == CjFakeSourceElementKind.ArrayAccessNameReference &&
            diagnostic is ConeUnresolvedNameError
        ) {
            return
        }

        // If the receiver cannot be resolved, we skip reporting any further problems for this call.
        // If the receiver cannot be resolved, we skip reporting any further problems for this call.
        if (callOrAssignment is CfirQualifiedAccessExpression) {
            if (diagnostic is ConeUnresolvedNameError &&
                callOrAssignment.explicitReceiver is CfirSuperReceiverExpression &&
                context.isInsideConstructorValueParameterDefaultValue()
            ) {
                return
            }
            if (callOrAssignment.explicitReceiver is CfirSuperReceiverExpression &&
                context.isInsideIllegalSuperReceiverOwner()
            ) {
                return
            }
            if (callOrAssignment.dispatchReceiver.cannotBeResolved() ||
//                callOrAssignment.extensionReceiver.cannotBeResolved() ||
                callOrAssignment.explicitReceiver.cannotBeResolved()
            ) {
                return
            }
        }

        if (callOrAssignment is CfirFunctionCall &&
            callOrAssignment.isInvalidCompoundAssignmentCall(context)
        ) {
            return
        }

        // 官方从 IS_OUTERMOST 根按左优先 pivot 选择运算符及调用诊断；名称叶子仍独立解析。
        // external/cangjie_compiler/src/Sema/TypeCheckExpr/BinaryExpr.cpp:781-849、894-925。
        if (isSuppressedNonPivotBinaryDiagnostic(diagnostic, callOrAssignment, context)) return

//        with(context) {
//            source = source?.delegatedPropertySourceOrThis()
//        }

        reportCfirDiagnostic(
            diagnostic,
            source,
            context,
            callOrAssignment.qualifiedAmbiguitySource(reference, diagnostic),
        )
    }

    /** 外层结构化调用歧义已携带该内层诊断时，避免重复报告内层错误。 */
    private fun isDominatedNestedAmbiguity(
        diagnostic: ConeDiagnostic,
        currentOwner: CfirElement?,
        context: CheckerContext,
    ): Boolean {
        val ancestors =
            buildList<CfirElement> {
                addAll(context.callsOrAssignments)
                addAll(context.containingElements)
            }
        return ancestors.asReversed().any { ancestor ->
            if (ancestor === currentOwner) return@any false
            val call = ancestor as? CfirFunctionCall ?: return@any false
            val outerDiagnostic =
                (call.calleeReference as? CfirDiagnosticHolder)?.diagnostic
                    ?: return@any false
            val ambiguity =
                outerDiagnostic.unwrapUnreportedDuplicateDiagnostic() as? ConeAmbiguityError
                    ?: return@any false
            ambiguity.dominatedNestedDiagnostics.any { it === diagnostic }
        }
    }

    /**
     * 按官方 DiagnoseForBinaryExpr 选择二元错误树中实际检查的运算或调用。
     *
     * arithmetic、comparison 和 logical 在 CFIR 中使用不同节点，必须共享同一棵诊断树。
     * 名称解析诊断不走此过滤：官方 SynBinaryLeafs 仍会分析全部名称，以及成员访问的接收者。
     */
    private fun isSuppressedNonPivotBinaryDiagnostic(
        diagnostic: ConeDiagnostic,
        owner: CfirElement?,
        context: CheckerContext,
    ): Boolean {
        val expression = owner as? CfirExpression ?: return false
        val isBinaryOperatorFailure =
            diagnostic is ConeUnresolvedNameError &&
                diagnostic.operator != null && expression.binaryDiagnosticOperandsOrNull() != null
        if (!isBinaryOperatorFailure && !diagnostic.isNoMatchingCallDiagnostic()) return false

        val elements = (context.containingElements + expression).distinct()
        val functionBoundary = elements.indexOfLast { it is CfirFunction && it !is CfirAnonymousFunction }
        val bodyElements = elements.drop(functionBoundary + 1)
        var receiverBoundary = 0
        for (element in bodyElements) {
            val access = element as? CfirQualifiedAccessExpression ?: continue
            val name = (access.calleeReference as? CfirNamedReference)?.name ?: continue
            if (access is CfirFunctionCall && access.origin == CfirFunctionCallOrigin.Operator) continue
            if (name == OperatorNameConventions.INVOKE ||
                name == OperatorNameConventions.GET || name == OperatorNameConventions.SET
            ) {
                continue
            }
            val receiver = access.explicitReceiver ?: continue
            val index = bodyElements.indexOfFirst { it === receiver }
            if (index >= 0) receiverBoundary = maxOf(receiverBoundary, index)
        }
        // 名称叶子的接收者必须重新综合；只限制该接收者内部的错误树，不受外层 pivot 屏蔽。
        val diagnosticPath = bodyElements.drop(receiverBoundary)
        return diagnosticPath.filterIsInstance<CfirExpression>().any { ancestor ->
            ancestor.isErrorBinaryOperand() && ancestor.binaryDiagnosticOperandsOrNull() != null &&
                !reachesBinaryDiagnostic(ancestor, expression, diagnosticPath)
        }
    }

    /** 候选集合失效与名称查找排空都属于调用级 no-match，必须经过相同的二元树选择。 */
    private fun ConeDiagnostic.isNoMatchingCallDiagnostic(): Boolean =
        when (this) {
            is ConeNoMatchingFunctionCallError -> {
                true
            }

            is ConeInapplicableCandidateError -> {
                InvalidCallableReturnTypeInOverloadSet in candidate.diagnostics
            }

            is ConeAmbiguityError -> {
                isCallLike && candidatesWithErrors.isNotEmpty() &&
                    candidatesWithErrors.values.all { it?.isNoMatchingCallDiagnostic() == true }
            }

            else -> {
                false
            }
        }

    /**
     * 模拟官方左优先下降。左侧失效的二元节点会接管诊断；左侧失效但为普通表达式时，
     * 仍综合左右两个操作数。每次循环都下沉到严格子表达式，因此无需人为深度上限。
     */
    private fun reachesBinaryDiagnostic(
        root: CfirExpression,
        target: CfirExpression,
        diagnosticPath: List<CfirElement>,
    ): Boolean {
        fun containsTarget(operand: CfirExpression): Boolean = operand === target || diagnosticPath.any { it === operand }

        var current = root
        while (true) {
            val (left, right) = current.binaryDiagnosticOperandsOrNull() ?: return containsTarget(current)
            if (left.isErrorBinaryOperand()) {
                if (left.binaryDiagnosticOperandsOrNull() != null) {
                    current = left
                    continue
                }
                if (containsTarget(left)) return true
                if (right.isErrorBinaryOperand() && right.binaryDiagnosticOperandsOrNull() != null) {
                    current = right
                    continue
                }
                return containsTarget(right)
            }
            if (right.isErrorBinaryOperand()) {
                if (right.binaryDiagnosticOperandsOrNull() != null) {
                    current = right
                    continue
                }
                return containsTarget(right)
            }
            return current === target || containsTarget(left) || containsTarget(right)
        }
    }

    /** 对齐官方 BinaryExpr；下标和 invoke 是独立操作数，不属于二元树节点。 */
    private fun CfirExpression.binaryDiagnosticOperandsOrNull(): Pair<CfirExpression, CfirExpression>? =
        when (this) {
            is CfirBinaryOp -> {
                left to right
            }

            is CfirComparisonExpression -> {
                left to right
            }

            is CfirFunctionCall -> {
                val name = (calleeReference as? CfirNamedReference)?.name
                val left = explicitReceiver
                val right = argumentList.arguments.singleOrNull()
                if (origin == CfirFunctionCallOrigin.Operator && left != null && right != null &&
                    name != OperatorNameConventions.INVOKE && name != OperatorNameConventions.GET &&
                    name != OperatorNameConventions.SET
                ) {
                    left to right
                } else {
                    null
                }
            }

            else -> {
                null
            }
        }

    /** 错误类型会使当前二元子树失效，但名称本身的诊断仍由各自 reference owner 报告。 */
    private fun CfirExpression.isErrorBinaryOperand(): Boolean = coneTypeOrNull?.containsErrorType() == true

    /**
     * qualified access 的歧义诊断应标完整访问表达式，例如 `Int64.test`，而不是只标 selector。
     */
    private fun CfirElement?.qualifiedAmbiguitySource(
        reference: CfirReference,
        diagnostic: ConeDiagnostic,
    ): CjSourceElement? {
        val defaultSource = this?.source as? CjSourceElement
        if (diagnostic !is ConeAmbiguityError) return defaultSource
        val access = this as? CfirQualifiedAccessExpression ?: return defaultSource
        val referenceSource = reference.source ?: return defaultSource
        val receiverSource =
            access.explicitReceiver?.source as? CjSourceElement
                ?: access.dispatchReceiver?.source as? CjSourceElement
                ?: return defaultSource
        if (receiverSource.startOffset >= referenceSource.startOffset) return defaultSource
        return referenceSource.realElement().fakeElement(
            CjFakeSourceElementKind.ReferenceInAtomicQualifiedAccess,
            CjSourceElementOffsetStrategy.Custom.Delegated(
                startOffsetAnchor = receiverSource,
                endOffsetAnchor = referenceSource,
            ),
        )
    }

    // ── ConeErrorType 诊断处理 ────────────────────────────────────────────────

    /**
     * 从节点类型字段中提取 [ConeErrorType] 所携带的诊断并报告。
     *
     * @param owner  携带错误类型的 CFIR 节点（用于定位宿主调用/赋值）
     * @param coneType 节点的 cone 类型，若为 [ConeErrorType] 则提取其诊断
     * @param source 对应的源码位置
     * @param context 当前 checker 上下文
     */
    private fun processConeTypeDiagnostic(
        owner: CfirElement,
        coneType: ConeCangJieType?,
        source: AbstractCjSourceElement?,
        context: CheckerContext,
    ) {
        val sourceElement = source as? CjSourceElement ?: return
        // 只处理 ConeErrorType，普通类型直接跳过。
        val diagnostic = (coneType as? ConeErrorType)?.diagnostic ?: return
        if (isSuppressedNonPivotBinaryDiagnostic(diagnostic, owner, context)) return

        // 找到宿主调用/赋值节点，其源码位置用于去重 key 的计算。
        val callOrAssignment = findOwningCallOrAssignment(owner, context)
        val callOrAssignmentSource = callOrAssignment?.source as? CjSourceElement

        reportConeDiagnostic(
            diagnostic = diagnostic,
            source = sourceElement.sourceForOptionalChainNonOptional(diagnostic, owner, context),
            context = context,
            callOrAssignmentSource = callOrAssignmentSource,
        )
    }

    /**
     * 确定错误节点所归属的"宿主"调用或赋值节点。
     *
     * 对于调用/赋值节点自身携带的错误，直接以自身为宿主；
     * 对于其他节点（如类型引用、子表达式），从上下文调用栈中取最近的宿主。
     * 宿主信息用于计算去重 key，将同一调用位置产生的重复诊断合并。
     */
    private fun findOwningCallOrAssignment(
        owner: CfirElement,
        context: CheckerContext,
    ): CfirElement? =
        when (owner) {
            is CfirFunctionCall,
            is CfirAssignment,
            -> {
                owner
            }

            // 节点本身就是调用/赋值，直接作为宿主
            is CfirNamedAccessExpression,
            is CfirQualifiedAccessExpression,
            -> {
                // callee 自身携带错误类型时，宿主仍应是外层调用；否则调用语境诊断会退化为普通引用诊断。
                val ownerReference = owner.toReferenceOrNull()
                context.callsOrAssignments.asReversed().firstOrNull { candidate ->
                    candidate is CfirFunctionCall && candidate.toReferenceOrNull() == ownerReference
                } ?: owner
            }

            else -> {
                context.callsOrAssignments.lastOrNull()
            } // 从上下文栈中取最近宿主
        }

    /**
     * 对诊断进行去重检查，通过后转发给 [reportCfirDiagnostic]。
     *
     * 去重依据：错误原因 + 源码起止偏移 + 宿主调用起止偏移，
     * 任意一组合唯一地标识"同一处同一类型"的错误。
     *
     * 额外抑制规则：
     *   - 数组下标名称引用上的 [ConeUnresolvedNameError] 由下标专项 checker 处理，跳过。
     */
    private fun reportConeDiagnostic(
        diagnostic: ConeDiagnostic,
        source: CjSourceElement?,
        context: CheckerContext,
        callOrAssignmentSource: CjSourceElement? = null,
    ) {
        if (source == null) return

        // 数组访问名称引用的 unresolved 错误交由 ArrayAccessChecker 负责。
        if (source.kind == CjFakeSourceElementKind.ArrayAccessNameReference && diagnostic is ConeUnresolvedNameError) return
        if (diagnostic.isUnresolvedCascadeAfterFailedImport(context)) return
        if (diagnostic.unwrapUnreportedDuplicateDiagnostic() is ConeTypeMismatchError &&
            (context.isReturnResultSource(source) || context.isReturnResultSource(callOrAssignmentSource))
        ) {
            return
        }
        if (diagnostic is ConeGenericTypeArgumentNotMatchConstraintError) {
            val containingExtend = context.findClosestDeclaration<CfirExtend>()
            if (
                CfirExtendSemantics.isSourceInsideImmutableMutInterfaceExtendHeader(context, source) ||
                (
                    containingExtend != null &&
                        CfirExtendSemantics.isSourceInsideImmutableMutInterfaceSupertype(context, containingExtend, source)
                )
            ) {
                return
            }
        }

        // 构造去重 key：同一源码范围 + 同一宿主范围 + 相同错误原因 → 视为同一诊断。
        val key =
            ReportedConeDiagnosticKey(
                reason = diagnostic.reason,
                sourceStart = source.startOffset,
                sourceEnd = source.endOffset,
                callStart = callOrAssignmentSource?.startOffset,
                callEnd = callOrAssignmentSource?.endOffset,
            )
        // add() 返回 false 说明已报告过，直接跳过。
        if (!reportedConeDiagnostics.add(key)) return

        reportCfirDiagnostic(diagnostic, source, context, callOrAssignmentSource)
    }

    // ── 辅助扩展 ──────────────────────────────────────────────────────────────

    /**
     * 从调用/赋值节点中提取其 callee 引用，用于在上下文调用栈中定位宿主。
     * 赋值的左值可能本身也是一个调用/访问节点，因此递归提取。
     */
    private fun CfirElement.toReferenceOrNull(): CfirReference? =
        when (this) {
            is CfirFunctionCall -> calleeReference
            is CfirNamedAccessExpression -> calleeReference
            is CfirQualifiedAccessExpression -> calleeReference
            is CfirAssignment -> lValue.toReferenceOrNull()
            else -> null
        }

    /**
     * `super.member` 的 receiver 若已由非法声明上下文检查器报告，selector 上的未解析错误就是级联噪声。
     *
     * class 内的字段初始化限制不属于这里；那些场景仍由专门的初始化 checker 决定是否保留成员未解析诊断。
     */
    private fun CheckerContext.isInsideIllegalSuperReceiverOwner(): Boolean {
        if (findClosestDeclaration<CfirExtend>() != null) return true
        val owner = findClosestDeclaration<CfirClassLikeDeclaration>() ?: return true
        return owner is CfirStruct || owner is CfirEnum || owner is CfirInterface
    }

    /**
     * 判断表达式的显式接收者是否已不可解析。
     *
     * 当接收者类型为 [ConeErrorType] 且诊断为 unresolved 系列时返回 true，
     * 表示接收者错误已被单独报告，下游依赖它的引用不必再重复报告。
     */
    private fun CfirExpression.hasUnresolvedReceiver(): Boolean {
        val receiver =
            when (this) {
                is CfirFunctionCall -> explicitReceiver
                is CfirNamedAccessExpression -> explicitReceiver
                is CfirQualifiedAccessExpression -> explicitReceiver
                else -> null
            }
        return receiver.cannotBeResolved()
    }

    /**
     * 判断一个表达式是否因为错误而无法解析。
     *
     * 对齐 K2 FirErrorNodeDiagnosticCollectorComponent.cannotBeResolved()。
     * 当接收者类型为 [ConeErrorType] 且诊断属于以下类别时返回 true：
     * - unresolved 系列：名字/引用/符号无法解析
     * - super 相关：super 不可用（如 extend 体内）
     * null 表达式（无接收者）视为"可以解析"，返回 false。
     */
    private fun CfirExpression?.cannotBeResolved(): Boolean {
        val diagnostic =
            this?.coneTypeOrNull?.expandedErrorDiagnosticOrNull()
                ?: (this?.toReferenceOrNull() as? CfirDiagnosticHolder)?.diagnostic
        return when (val unwrappedDiagnostic = diagnostic.unwrapUnreportedDuplicateDiagnostic()) {
            is ConeUnresolvedNameError,
            is ConeUnresolvedReferenceError,
            is ConeUnresolvedSymbolError,
            is ConeUnresolvedTypeQualifierError,
            -> {
                true
            }

            is org.cangnova.cangjie.cfir.diagnostics.ConeSimpleDiagnostic -> {
                unwrappedDiagnostic.kind == org.cangnova.cangjie.cfir.diagnostics.DiagnosticKind.SuperNotAllowed ||
                    unwrappedDiagnostic.kind == org.cangnova.cangjie.cfir.diagnostics.DiagnosticKind.GenericTypeWithoutTypeArgument ||
                    unwrappedDiagnostic.kind == org.cangnova.cangjie.cfir.diagnostics.DiagnosticKind.EmptyArrayLiteralTypeUndefined
            }

            else -> {
                false
            }
        }
    }

    /** 解开用于去重占位的诊断包装，返回真正需要比较和分类的原始诊断。 */
    private fun ConeDiagnostic?.unwrapUnreportedDuplicateDiagnostic(): ConeDiagnostic? =
        (this as? ConeUnreportedDuplicateDiagnostic)?.original ?: this

    /**
     * typealias 声明侧已经携带 unresolved 错误时，使用点不能继续扩散成员/调用错误。
     */
    private fun ConeCangJieType.expandedErrorDiagnosticOrNull(): ConeDiagnostic? {
        var current = this
        val visitedAliases = linkedSetOf<ConeTypeAliasType>()
        while (current is ConeTypeAliasType && visitedAliases.add(current)) {
            current = current.expandedType ?: return null
        }
        return (current as? ConeErrorType)?.diagnostic
    }

    /** 判断当前遍历位置是否处于构造器值参数默认值表达式内部。 */
    private fun CheckerContext.isInsideConstructorValueParameterDefaultValue(): Boolean {
        val valueParameter = findClosestDeclaration<CfirValueParameter>() ?: return false
        val constructor = findClosestDeclaration<CfirConstructor>() ?: return false
        return valueParameter in constructor.valueParameters && valueParameter.defaultValue != null
    }

    /**
     * 参数映射已经失败的调用不会检查其 lambda 实参；error-call writer 将该结构化
     * 终止状态传播到嵌套 lambda，这里只阻止旧错误 type-ref 被再次摘取成独立诊断。
     */
    private fun ConeDiagnostic.isInsideFailedArgumentMappingLambdaParameterDiagnostic(
        source: CjSourceElement?,
        context: CheckerContext,
    ): Boolean {
        if (this !is ConeCannotInferValueParameterType || source == null) return false
        val lambda = context.findClosestDeclaration<CfirAnonymousFunction>() ?: return false
        if (lambda.isInsideFailedArgumentMapping != true) return false
        return lambda.valueParameters.any { parameter ->
            parameter.source?.contains(source) == true
        }
    }

    /** 判断一个 source 范围是否完整包含另一个 source 范围。 */
    private fun CjSourceElement.contains(other: CjSourceElement): Boolean = startOffset <= other.startOffset && other.endOffset <= endOffset

    /**
     * 判断当前 source 是否对应 `return expr` 的返回值根表达式。
     *
     * 根表达式上的通用类型不匹配由 `CfirReturnTypeMismatchChecker` 统一分类为
     * RETURN_TYPE_MISMATCH。构造器/调用的错误引用 source 可能只覆盖 callee，
     * 因此允许 source 从返回值根起点开始且不越过根表达式；return 内部更深层的
     * 实参/接收者错误不能被这里吞掉。
     */
    private fun CheckerContext.isReturnResultSource(source: CjSourceElement?): Boolean {
        if (source == null) return false
        val returnExpression = closestReturnExpressionOrNull() ?: return false
        val resultSource = returnExpression.result.source as? CjSourceElement ?: return false
        return source.startOffset == resultSource.startOffset &&
            source.endOffset <= resultSource.endOffset
    }

    /**
     * LightTree 路径没有可靠 PSI 父链，类型不匹配映射需要由 checker 栈显式提供
     * `return expr` 的 expr source，才能把根表达式 mismatch 分类为 RETURN_TYPE_MISMATCH。
     */
    private fun CheckerContext.returnExpressionSourceForTypeMismatch(
        source: CjSourceElement?,
        callOrAssignmentSource: CjSourceElement?,
    ): AbstractCjSourceElement? {
        /*
         * 只有实际诊断 source 位于返回值根的起点时，才表示返回值自身不匹配。
         * 宿主调用 source 仅用于定位/去重，不能单独把调用内部的参数或 receiver
         * mismatch 提升成 RETURN_TYPE_MISMATCH；解糖 pipeline 的参数约束正是这种情况。
         */
        if (!isReturnResultSource(source)) return null
        val returnExpression = closestReturnExpressionOrNull() ?: return null
        return returnExpression.result.source as? AbstractCjSourceElement
    }

    /**
     * 判断错误引用所属的调用/访问节点是否正是 `return expr` 的返回值根表达式。
     *
     * 构造器调用等场景中错误引用 source 只覆盖 callee（例如 `B<Int64>`），而返回值
     * 根表达式 source 覆盖整个调用（例如 `B<Int64>()`）。因此不能只比较引用 source，
     * 必须按宿主 CFIR 节点判断。
     */
    private fun CheckerContext.isReturnResultElement(element: CfirElement?): Boolean {
        val expression = element as? CfirExpression ?: return false
        val returnExpression = closestReturnExpressionOrNull() ?: return false
        val returnResult = returnExpression.result.unwrapWrappedExpression()
        val owner = expression.unwrapWrappedExpression()
        if (owner === returnResult) return true

        val ownerSource = owner.source as? CjSourceElement ?: return false
        val resultSource = returnResult.source as? CjSourceElement ?: return false
        return ownerSource.startOffset == resultSource.startOffset &&
            ownerSource.endOffset == resultSource.endOffset
    }

    /** 从当前 checker 遍历栈中取得最近的 return 表达式。 */
    private fun CheckerContext.closestReturnExpressionOrNull(): CfirReturnExpression? =
        containingStatements.asReversed().filterIsInstance<CfirReturnExpression>().firstOrNull()
            ?: containingElements.asReversed().filterIsInstance<CfirReturnExpression>().firstOrNull()

    /** 去掉 CFIR wrapped expression，取得实际表达式根。 */
    private tailrec fun CfirExpression.unwrapWrappedExpression(): CfirExpression =
        when (this) {
            is CfirWrappedExpression -> expression.unwrapWrappedExpression()
            else -> this
        }

    // ── 内部数据类 ────────────────────────────────────────────────────────────

    /**
     * 用于 [reportedConeDiagnostics] 的去重 key。
     *
     * 五元组：(错误原因, 源码起始偏移, 源码结束偏移, 宿主调用起始偏移, 宿主调用结束偏移)。
     * 宿主调用位置为可选，缺失时（即错误不在任何调用内）以 null 参与比较。
     */
    private data class ReportedConeDiagnosticKey(
        /** Cone diagnostic 的原因文本。 */
        val reason: String,
        /** 诊断 source 起始偏移。 */
        val sourceStart: Int,
        /** 诊断 source 结束偏移。 */
        val sourceEnd: Int,
        /** 宿主调用 source 起始偏移；没有宿主调用时为 null。 */
        val callStart: Int?,
        /** 宿主调用 source 结束偏移；没有宿主调用时为 null。 */
        val callEnd: Int?,
    )

    // ── 实例级转发 ────────────────────────────────────────────────────────────

    /**
     * 将 [ConeDiagnostic] 实际报告给 reporter 的实例方法，
     * 内部委托给 companion object 的静态实现，绑定当前 session 和 reporter。
     */
    private fun reportCfirDiagnostic(
        diagnostic: ConeDiagnostic,
        source: CjSourceElement?,
        context: CheckerContext,
        callOrAssignmentSource: CjSourceElement? = null,
        valueParameter: CfirValueParameter? = null,
        allowErrorTypeMismatch: Boolean = false,
    ) {
        if (diagnostic.isLambdaParameterInferenceCoveredByShapeDiagnostic(source, context)) return
        if (diagnostic.isInsideFailedArgumentMappingLambdaParameterDiagnostic(source, context)) return
        if (diagnostic.isLambdaBodyCascadeFromUninferredLambdaParameter(source, context)) return
        if (diagnostic.unwrapUnreportedDuplicateDiagnostic() is ConeTypeMismatchError && context.isReturnResultSource(source)) return
        reportCfirDiagnostic(
            diagnostic = diagnostic,
            source = source,
            context = context,
            session = session,
            reporter = reporter,
            callOrAssignmentSource = callOrAssignmentSource,
            valueParameter = valueParameter,
            returnExpressionSource = context.returnExpressionSourceForTypeMismatch(source, callOrAssignmentSource),
            allowErrorTypeMismatch = allowErrorTypeMismatch,
        )
    }

    // ── 静态核心报告逻辑 ──────────────────────────────────────────────────────

    companion object {
        /**
         * 将单个 [ConeDiagnostic] 转换为 CFIR 诊断并提交给 [reporter]。
         *
         * 此方法也供外部（如其他 checker 组件）直接调用，因此放在 companion object 中。
         *
         * 抑制规则（以下情况直接返回，不报告）：
         *
         * 1. **委托属性访问器**（[CjFakeSourceElementKind.DelegatedPropertyAccessor]）：
         *    `getValue`/`setValue` 等委托调用由 DelegatedPropertyChecker 专项处理，
         *    此处产生的 unresolved / ambiguous / inapplicable 错误不重复报告。
         *
         * 2. **隐式构造器**（[CjFakeSourceElementKind.ImplicitConstructor]）：
         *    编译器自动生成的默认构造器调用不对用户可见，错误由 for-loop checker 处理。
         *
         * 3. **语法糖 for-in 循环**（[CjFakeSourceElementKind.DesugaredForLoop]）：
         *    for-in 循环被脱糖为 iterator()/hasNext()/next() 调用，
         *    错误由 ForLoopChecker 统一报告。
         *
         * 4. **前缀自增/自减的第二个 get**（[CjFakeSourceElementKind.DesugaredPrefixSecondGetReference]）：
         *    数组下标前缀运算（`++arr[i]`）会产生两个 `.get(...)` 调用，
         *    第二个是编译器内部重用，错误只在第一个上报告。
         *
         * 5. **when 条件主语**（[CjFakeSourceElementKind.UnresolvedWhenConditionSubject]）：
         *    when 主语访问失败时，错误已在 when 主语本身上报告过，
         *    条件分支里对该主语的引用不再重复报告。
         *
         * @param diagnostic           要报告的 cone 诊断
         * @param source               对应的源码节点（null 则跳过）
         * @param context              checker 上下文
         * @param owner                携带错误类型的 CFIR 节点；用于选择需要提升的诊断范围
         * @param session              编译会话
         * @param reporter             诊断接收器
         * @param callOrAssignmentSource 宿主调用/赋值的源码节点（用于错误定位）
         * @param valueParameter       若诊断与某个值参数相关，传入以提供更精准的错误信息
         */
        internal fun reportCfirDiagnostic(
            diagnostic: ConeDiagnostic,
            source: CjSourceElement?,
            context: CheckerContext,
            owner: CfirElement? = null,
            session: CfirSession = context.session,
            reporter: DiagnosticReporter,
            callOrAssignmentSource: CjSourceElement? = null,
            valueParameter: CfirValueParameter? = null,
            returnExpressionSource: AbstractCjSourceElement? = null,
            allowErrorTypeMismatch: Boolean = false,
        ) {
            // Optional-chain 的错误类型属于链节点，但前缀逻辑非在 CFIR 中是包裹它的
            // 独立 operator call。诊断 owner 仍是链节点时，用户可见范围必须提升到该
            // 直接前缀调用；这个归一化放在统一报告入口，覆盖 expression checker 和
            // 其他直接消费 ConeErrorType 的路径。
            val effectiveSource =
                source
                    ?.sourceForOptionalChainNonOptional(diagnostic, owner, context)
                    ?.sourceForLambdaParameterInference(diagnostic, context)
            // 抑制规则 1：委托属性访问器的 unresolved/ambiguous/inapplicable 错误
            // 由 DelegatedPropertyChecker 处理。
            if (effectiveSource?.kind == CjFakeSourceElementKind.DelegatedPropertyAccessor &&
                (
                    diagnostic is ConeUnresolvedNameError ||
                        diagnostic is ConeAmbiguityError ||
                        diagnostic is ConeInapplicableCandidateError
                )
            ) {
                return
            }

            // 抑制规则 2 & 3：隐式构造器和脱糖 for-in 由专项 checker 处理。
            if (effectiveSource?.kind == CjFakeSourceElementKind.ImplicitConstructor ||
                effectiveSource?.kind == CjFakeSourceElementKind.DesugaredForLoop
            ) {
                return
            }

            // 抑制规则 4：前缀自增/自减第二个 get 调用不重复报告。
            if (effectiveSource?.kind is CjFakeSourceElementKind.DesugaredPrefixSecondGetReference) {
                return
            }

            // 抑制规则 5：when 条件主语的引用错误已在 when 主语上报告过。
            if (effectiveSource?.kind is CjFakeSourceElementKind.UnresolvedWhenConditionSubject) {
                return
            }

            if (diagnostic is ConeNoMatchingInvokeOperatorError &&
                with(context) {
                    diagnostic.receiverType.isTypeParameterWithInvalidDeclaredUpperBoundsInCurrentContext()
                }
            ) {
                return
            }

            if (diagnostic.isLambdaBodyCascadeFromUninferredLambdaParameter(effectiveSource, context)) {
                return
            }
            if (diagnostic.isLambdaParameterInferenceCoveredByShapeDiagnostic(effectiveSource, context)) {
                return
            }

            // 抑制规则 6：泛型实例化违反声明上界时，官方不再从该类型派生值类型不匹配
            // （对照实验见 CfirUpperBoundViolatedHelpers.violatesDeclaredGenericUpperBound 的 KDoc）。
            // 候选不适用只是失效实例化的级联，诊断由声明级/使用点上界检查器唯一承担。
            if (diagnostic is org.cangnova.cangjie.cfir.diagnostic.ConeInapplicableCandidateError &&
                diagnostic.candidate.callInfo.semanticCallKind != AbstractCallKind.DelegatingConstructorCall &&
                with(context) {
                    with(reporter) {
                        diagnostic.candidate.argumentMapping.values.any { parameter ->
                            parameter.returnTypeRef.hasInvalidGenericTypeArgument()
                        }
                    }
                }
            ) {
                return
            }

            // 将 ConeDiagnostic 转换为具体的 CFIR 诊断列表并逐一提交。
            for (coneDiagnostic in diagnostic.toCfirDiagnostics(
                session,
                effectiveSource,
                callOrAssignmentSource,
                valueParameter,
                returnExpressionSource,
                allowErrorTypeMismatch,
            )) {
                if (
                    coneDiagnostic.factoryName == "CFIR_UNABLE_TO_INFER_GENERIC_FUNC" &&
                    (
                        context.hasGenericInstantiationMemberConflict(effectiveSource) ||
                            context.hasGenericInstantiationMemberConflict(callOrAssignmentSource)
                    )
                ) {
                    continue
                }
                if (
                    coneDiagnostic.factoryName in STATIC_GENERIC_DEPENDENCY_CASCADE_DIAGNOSTICS &&
                    (
                        context.hasStaticGenericDependency(effectiveSource) ||
                            context.hasStaticGenericDependency(callOrAssignmentSource)
                    )
                ) {
                    continue
                }
                reporter.report(coneDiagnostic, context)
            }
        }
    }
}

/**
 * 所有未解形参仍保存各自的错误类型；lambda 定义点只有一个参数推断诊断 owner。
 * 类型错误节点与声明 checker 使用同一首个省略参数，避免每个形参重复发布定义点错误。
 */
private fun CjSourceElement.sourceForLambdaParameterInference(
    diagnostic: ConeDiagnostic,
    context: CheckerContext,
): CjSourceElement {
    if (diagnostic.unwrapUnreportedDuplicateDiagnosticForLambdaCascade() !is ConeCannotInferValueParameterType) return this
    val lambda = context.findClosestDeclaration<CfirAnonymousFunction>() ?: return this
    val parameter = lambda.firstOmittedLambdaParameterForInferenceFailure() ?: return this
    if (lambda.valueParameters.none { it.hasOmittedLambdaParameterType() && it.source?.containsSource(this) == true }) return this
    return checkNotNull(parameter.source)
}

/**
 * 按可选链的检查边界选择非 optional 诊断范围，并保留直接前缀逻辑非调用的完整范围。
 *
 * CFIR 将 `!value.member?()` 表示为 `operator !` 接收一个独立的
 * [CfirOptionalChainExpression]。诊断由失败的已检查接收者持有，第一层归属整个链，
 * 后续层归属对应接收者前缀；通过 checker context 的结构关系定位父调用，不依赖
 * 具体文件、文本或测试 fixture。
 */
private fun CjSourceElement.sourceForOptionalChainNonOptional(
    diagnostic: ConeDiagnostic,
    owner: CfirElement?,
    context: CheckerContext,
): CjSourceElement {
    if (diagnostic !is org.cangnova.cangjie.cfir.diagnostic.ConeOptionalChainNonOptionalError) {
        return this
    }

    val checkedSubject = owner as? CfirOptionalExpression
    val optionalChain =
        if (checkedSubject != null) {
            context.containingElements
                .asReversed()
                .filterIsInstance<CfirOptionalChainExpression>()
                .firstOrNull()
        } else {
            (owner as? CfirOptionalChainExpression)?.takeIf { chain ->
                val chainSource = chain.source ?: return@takeIf false
                chainSource.startOffset == startOffset && chainSource.endOffset == endOffset
            } ?: context.containingElements
                .asReversed()
                .filterIsInstance<CfirOptionalChainExpression>()
                .firstOrNull { chain ->
                    val chainSource = chain.source ?: return@firstOrNull false
                    chainSource.startOffset == startOffset && chainSource.endOffset == endOffset
                }
                ?: return this
        }

    // 第一层失败属于整个可选链；后续层失败属于对应 ? 之前已经求值的接收者前缀。
    // 对位官方外层 OptionalChainExpr 和内部 QUEST match 的 source 归属。
    if (optionalChain == null) return this
    val boundarySource =
        if (checkedSubject != null &&
            optionalChain.expression.optionalChainSubjects().firstOrNull() !== checkedSubject
        ) {
            checkedSubject.expression.source ?: this
        } else {
            optionalChain.source ?: this
        }
    if (boundarySource !== optionalChain.source) return boundarySource

    val prefixCall =
        context.callsOrAssignments
            .asReversed()
            .filterIsInstance<CfirFunctionCall>()
            .firstOrNull { call ->
                if (call.origin != CfirFunctionCallOrigin.Operator) return@firstOrNull false
                val callee = call.calleeReference as? CfirNamedReference ?: return@firstOrNull false
                callee.name == OperatorNameConventions.NOT && call.explicitReceiver === optionalChain
            }
            ?: return boundarySource

    return prefixCall.source as? CjSourceElement ?: boundarySource
}

/**
 * 泛型上界依赖级联诊断的名称集合。
 *
 * 命中这些诊断的调用属于静态泛型依赖链，按 lambda 体级联规则抑制重复上报。
 */
private val STATIC_GENERIC_DEPENDENCY_CASCADE_DIAGNOSTICS =
    setOf(
        "CFIR_GENERIC_NO_MEMBER_MATCH_IN_UPPER_BOUNDS",
        "CFIR_GENERIC_NO_METHOD_MATCH_IN_UPPER_BOUNDS",
    )

/**
 * 官方 lambda 参数推断失败时只报告首个省略参数，body 内由该 placeholder
 * 派生的调用/运算符候选错误不继续扩散。
 */
private fun ConeDiagnostic.isLambdaBodyCascadeFromUninferredLambdaParameter(
    source: CjSourceElement?,
    context: CheckerContext,
): Boolean {
    if (source == null) return false
    if (this is ConeCannotInferValueParameterType) return false
    if (!isLambdaBodyCascadeDiagnostic()) return false

    val lambda = context.findClosestDeclaration<CfirAnonymousFunction>() ?: return false
    if (!lambda.isLambda || !lambda.hasExplicitParameterList) return false
    if (!lambda.hasUninferredOmittedLambdaParameterType()) return false
    if (lambda.valueParameters.any { parameter -> parameter.source?.containsSource(source) == true }) return false

    return true
}

/**
 * Lambda 头部已经按目标函数类型产生形状错误时，省略参数的推断失败不再单独报告。
 */
private fun ConeDiagnostic.isLambdaParameterInferenceCoveredByShapeDiagnostic(
    source: CjSourceElement?,
    context: CheckerContext,
): Boolean {
    if (this !is ConeCannotInferValueParameterType || source == null) return false
    val lambda = context.findClosestDeclaration<CfirAnonymousFunction>() ?: return false
    if (!lambda.isLambda || !lambda.hasExplicitParameterList) return false
    if (lambda.valueParameters.none { parameter -> parameter.source?.containsSource(source) == true }) return false
    if (context.hasLambdaParameterShapeDiagnostic(lambda)) return true

    val expectedFunctionType =
        lambda.lambdaExpectedFunctionType(context)
            ?: return false
    return lambda.valueParameters.size != expectedFunctionType.parameterTypes.size
}

/** 判断该诊断是否属于 lambda 体级联类别（包括由未推断参数触发的运算符解析错误）。 */
private fun ConeDiagnostic.isLambdaBodyCascadeDiagnostic(): Boolean =
    when (unwrapUnreportedDuplicateDiagnosticForLambdaCascade()) {
        is ConeAmbiguityError,
        is ConeConstraintSystemHasContradiction,
        is ConeInapplicableCandidateError,
        is ConeNoMatchingInvokeOperatorError,
        is ConeTypeMismatchError,
        is ConeInvalidUnaryExprError,
        is ConeInvalidUnaryExprWithTargetError,
        is ConeUnresolvedNameError,
        is ConeUnresolvedReferenceError,
        is ConeUnresolvedSymbolError,
        -> true

        else -> false
    }

/** 剥离未上报重复诊断包装，取原始诊断做级联类别判定。 */
private fun ConeDiagnostic.unwrapUnreportedDuplicateDiagnosticForLambdaCascade(): ConeDiagnostic =
    (this as? ConeUnreportedDuplicateDiagnostic)?.original ?: this

/** 判断 [other] 的源码区间是否完整落在当前 source 区间之内。 */
private fun CjSourceElement.containsSource(other: CjSourceElement): Boolean =
    startOffset <= other.startOffset && other.endOffset <= endOffset
