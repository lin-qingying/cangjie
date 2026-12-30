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

package org.cangnova.cangjie.cfir.analysis.checkers.expression

import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import org.cangnova.cangjie.cfir.analysis.checkers.context.accessContext
import org.cangnova.cangjie.cfir.analysis.checkers.context.findClosestDeclaration
import org.cangnova.cangjie.cfir.resolve.providers.CfirAccessKind
import org.cangnova.cangjie.cfir.resolve.providers.CfirAccessibilityResult
import org.cangnova.cangjie.cfir.analysis.collectors.components.ErrorNodeDiagnosticCollectorComponent
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors
import org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirEnumConstructor
import org.cangnova.cangjie.cfir.declarations.CfirFieldVariable
import org.cangnova.cangjie.cfir.declarations.CfirFinalizer
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirStruct
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.resolve.providers.unwrapForDeclarationMetadataLookup
import org.cangnova.cangjie.cfir.resolve.providers.getContainingClass
import org.cangnova.cangjie.cfir.resolve.providers.getContainingExtend
import org.cangnova.cangjie.cfir.resolve.providers.semanticExtendedType
import org.cangnova.cangjie.cfir.symbols.CfirClassSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.constructType
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirProperty
import org.cangnova.cangjie.cfir.diagnostic.ConeCannotInferType
import org.cangnova.cangjie.cfir.diagnostic.ConeCommandIncompatibleTypeError
import org.cangnova.cangjie.cfir.diagnostic.ConeDiagnosticWithSingleCandidate
import org.cangnova.cangjie.cfir.diagnostic.ConeAmbiguityError
import org.cangnova.cangjie.cfir.diagnostic.ConeObjectCannotAccessStaticMemberError
import org.cangnova.cangjie.cfir.diagnostic.ConeMismatchingHandleBlockError
import org.cangnova.cangjie.cfir.diagnostic.ConeMismatchingCatchBlockError
import org.cangnova.cangjie.cfir.diagnostic.ConeTypeMismatchError
import org.cangnova.cangjie.cfir.diagnostics.*
import org.cangnova.cangjie.cfir.expressions.*
import org.cangnova.cangjie.cfir.references.CfirErrorNamedReference
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.patterns.CfirCatchPattern
import org.cangnova.cangjie.cfir.patterns.CfirPattern
import org.cangnova.cangjie.cfir.patterns.CfirWildcardPattern
import org.cangnova.cangjie.cfir.patterns.CfirExpressionPattern
import org.cangnova.cangjie.cfir.references.CfirNamedReferenceWithCandidateBase
import org.cangnova.cangjie.cfir.references.CfirResolvedErrorReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.references.CfirSuperReference
import org.cangnova.cangjie.cfir.resolve.constants.CfirFloatConstantEvalUtils
import org.cangnova.cangjie.cfir.resolve.constants.CfirIntConstantEvalUtils
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.session.extendProviderOrNull
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.cfir.session.accessibilityChecker
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirStructSymbol
import org.cangnova.cangjie.cfir.symbols.CfirInterfaceSymbol
import org.cangnova.cangjie.cfir.symbols.CfirExtendSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertyAccessorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertySymbol
import org.cangnova.cangjie.cfir.symbols.CfirVariableSymbol
import org.cangnova.cangjie.cfir.types.*
import org.cangnova.cangjie.cfir.unwrapSubstitutionOverrides
import org.cangnova.cangjie.source.CjSourceElement
import org.cangnova.cangjie.source.text
import org.cangnova.cangjie.type.AbstractTypeChecker
import java.math.BigInteger

/**
 * 浮点字面量范围检查器
 *
 * 对齐官方 `TypeChecker::TypeCheckerImpl::ChkFloatTypeOverflow`
 * （`external/cangjie_compiler/src/Sema/CalcConstExpr.cpp:30-85`），它分两段：
 * 先看 `InitializeLitConstValue` 记录的 `flowStatus`（`OVER`/`UNDER`），
 * 再把字面量值转成目标位宽后比对 inf 位模式与"归零"位模式。
 *
 * 因此判据是"转成目标位宽后是否成为 inf / 是否归零"，不是"字面量值是否超出上下界"。
 * cjc 1.0.5 探针：`var a: Float32 = 3.4028235e38` 通过而 `3.5e38` 报
 * `sema_float_literal_too_large`，因为前者转 float32 后恰好等于 `Float.MAX_VALUE` 而非 inf。
 * 边界文案取自官方 `GetFloatTypeInfoByKind`（`src/AST/Utils.cpp:179-191`），
 * `IDEAL_FLOAT` 与 `FLOAT64` 共用同一行。
 *
 * 官方没有 NaN/Infinity 的独立字面量诊断（`sema_exceed_float_literal_range` 只有声明、
 * 无生产者），因此这里不设该分支；浮点 NaN/Inf 统一由 `flowStatus` 的 `OVER` 覆盖。
 */
object CfirFloatLiteralRangeChecker : CfirLiteralExpressionChecker(MppCheckerKind.Common) {
    /**
     * 检查浮点字面量转成目标位宽后的溢出与下溢。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirLiteralExpression) {
        val value = (expression.value as? Number)?.toDouble() ?: return

        val resolvedType = expression.coneTypeOrNull
        if (resolvedType == null || resolvedType is ConeErrorType) return
        val primitive = resolvedType as? ConePrimitiveType ?: return
        val targetKind = primitive.kind
        val typeInfo = CfirFloatConstantEvalUtils.floatTypeInfoFor(targetKind) ?: return

        if (CfirFloatConstantEvalUtils.convertsToInfinity(value, targetKind)) {
            reporter.reportOn(
                source = expression.source,
                factory = CfirErrors.FLOAT_LITERAL_TOO_LARGE,
                a = primitive,
                b = typeInfo.max,
            )
            return
        }

        // 官方下溢守卫是"高精度值非零但目标位宽为零"（`value != 0 && value == 0`），
        // 所以字面量本身就写作 0 时不报；精确量级取自原文，因为 double 已丢失该信息。
        if (CfirFloatConstantEvalUtils.convertsToZero(
                value,
                targetKind,
                CfirFloatConstantEvalUtils.hasExactNonZeroMagnitude(expression.source?.text?.toString()),
            )
        ) {
            reporter.reportOn(
                source = expression.source,
                factory = CfirErrors.FLOAT_LITERAL_TOO_SMALL,
                a = primitive,
                b = typeInfo.min,
            )
        }
    }
}

/**
 * 错误类型表达式检查器。
 *
 * 对齐 Kotlin FIR `FirExpressionWithErrorTypeChecker`：只在错误没有被子节点、
 * 引用或显式错误类型引用报告时，才把表达式携带的 Cone diagnostic 交给统一
 * 的 ErrorNode collector 映射。仓颉的 `UNABLE_TO_INFER_EXPR` 仍由既有
 * Cone diagnostic -> CFIR diagnostic 映射产生。
 */
object CfirExpressionWithErrorTypeChecker : CfirBasicExpressionChecker(MppCheckerKind.Common) {
    /**
     * 将表达式自身携带的 Cone 错误类型诊断映射到 CFIR 诊断。
     *
     * 该入口会跳过已经由子表达式、引用节点、显式错误类型引用或特殊控制流节点报告过的错误，
     * 保证错误类型诊断不会重复落点。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirStatement) {
        if (expression !is CfirExpression) return
        val type = expression.coneTypeOrNull
        if (type !is ConeErrorType) return
        if (expression is CfirBlock) return
        if (expression is CfirMatchBranch && expression.body.coneTypeOrNull is ConeErrorType) return
        if (expression is CfirSmartCastExpression) return

        if (expression is CfirDiagnosticHolder) return
        if (expression is CfirResolvable) {
            val calleeReference = expression.calleeReference
            if (calleeReference is CfirDiagnosticHolder) return
            if (calleeReference is CfirSuperReference && calleeReference.superTypeRef is CfirErrorTypeRef) return
            if (calleeReference is CfirResolvedNamedReference) {
                val symbol = calleeReference.resolvedSymbol as? CfirCallableSymbol<*>
                val returnTypeRef = symbol?.cfir?.returnTypeRef
                if (returnTypeRef is CfirErrorTypeRef) return
                val returnType = (returnTypeRef as? CfirResolvedTypeRef)?.coneType
                if (returnType?.contains { it is ConeErrorType && it.diagnostic == type.diagnostic } == true) return
            }
        }
        if (expression is CfirThisReceiverExpression && expression.calleeReference.diagnostic != null) return
        if (expression is CfirAnnotationCall && expression.typeRef is CfirErrorTypeRef) return
        if (expression is CfirTypeOperator && expression.typeRef is CfirErrorTypeRef) return

        val source = expression.source
        if (source != null) {
            val diagnostic = type.diagnostic
            if (diagnostic is ConeMismatchingHandleBlockError &&
                (expression is CfirTryExpression || expression is CfirHandleClause)
            ) {
                return
            }
            if (diagnostic is ConeCannotInferType) return
            if (diagnostic is ConeSimpleDiagnostic) {
                when (diagnostic.kind) {
                    DiagnosticKind.RecursionInImplicitTypes -> return
                    else -> {}
                }
            }
            if (
                diagnostic.unwrapUnreportedDuplicateDiagnostic() is ConeTypeMismatchError &&
                expression.isReturnedExpressionRoot(context)
            ) {
                return
            }
            val diagnosticSource = when {
                expression is CfirCatch && diagnostic is ConeMismatchingCatchBlockError -> expression.body.source ?: source
                expression is CfirPerformExpression && diagnostic is ConeCommandIncompatibleTypeError ->
                    expression.expression.source ?: source
                else -> source
            }
            ErrorNodeDiagnosticCollectorComponent.reportCfirDiagnostic(
                diagnostic,
                diagnosticSource,
                context,
                owner = expression,
                reporter = reporter,
            )
        }
    }
}

/**
 * 判断当前错误表达式是否正是 `return expr` 的返回值根表达式。
 *
 * 返回值根上的通用类型不匹配应交给 [CfirReturnTypeMismatchChecker] 统一分类为
 * RETURN_TYPE_MISMATCH；return 内部更深层的实参/接收者错误仍保留原有诊断入口。
 */
private fun CfirExpression.isReturnedExpressionRoot(context: CheckerContext): Boolean {
    val returnExpression = context.containingStatements
        .asReversed()
        .filterIsInstance<CfirReturnExpression>()
        .firstOrNull()
        ?: return false
    return returnExpression.result.unwrapWrappedExpression() === this.unwrapWrappedExpression()
}

/** 去掉 CFIR wrapped expression，取得实际表达式根。 */
private tailrec fun CfirExpression.unwrapWrappedExpression(): CfirExpression = when (this) {
    is CfirWrappedExpression -> expression.unwrapWrappedExpression()
    else -> this
}

/** 解开用于去重占位的诊断包装，返回真正需要比较和分类的原始诊断。 */
private fun ConeDiagnostic.unwrapUnreportedDuplicateDiagnostic(): ConeDiagnostic =
    (this as? ConeUnreportedDuplicateDiagnostic)?.original ?: this

/**
 * mut 函数引用限制
 *
 * 对齐 C++ DiagKind::sema_use_mutable_func_alone
 */
object CfirMutFuncReferenceChecker : CfirQualifiedAccessChecker(MppCheckerKind.Common) {
    /**
     * 检查 `mut` 函数是否被单独引用而非调用。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirQualifiedAccessExpression) {
        if (expression is CfirFunctionCall) return
        val resolvedFunction = expression.resolvedFunctionSymbolOrNull()
            ?.takeIf { it.isBound }
            ?.cfir as? CfirNamedFunction
        val function = resolvedFunction ?: expression.declaredUpperBoundMutFunctionOrNull() ?: return
        if (!function.status.isMut) return
        // 仅显式 struct 接收者触发；bare 名字（隐式 this）由
        // IMMUTABLE_FUNCTION_CANNOT_ACCESS_MUTABLE_FUNCTION 管辖，interface 接收者整体跳过（B1）。
        val explicitReceiver = expression.explicitReceiver
        if (explicitReceiver == null || !explicitReceiver.isStructReceiverType()) return

        reporter.reportOn(
            source = expression.calleeReference.source ?: expression.source,
            factory = CfirErrors.USE_MUTABLE_FUNC_ALONE,
            a = function.name,
        )
    }

    /**
     * 从 qualified access 中解析目标函数符号。
     */
    private fun CfirQualifiedAccessExpression.resolvedFunctionSymbolOrNull(): CfirFunctionSymbol<*>? {
        return when (val reference = calleeReference) {
            is CfirResolvedNamedReference -> reference.resolvedSymbol as? CfirNamedFunctionSymbol
            is CfirNamedReferenceWithCandidateBase -> reference.candidateSymbol as? CfirNamedFunctionSymbol
            else -> null
        }
    }
}

/**
 * unsafe 函数引用限制
 *
 * 对齐 C++ DiagKind::sema_unsafe_func_can_only_be_called
 */
object CfirUnsafeFuncReferenceChecker : CfirQualifiedAccessChecker(MppCheckerKind.Common) {
    /**
     * 检查 `unsafe` 函数是否被单独引用而非调用。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirQualifiedAccessExpression) {
        if (expression is CfirFunctionCall) return
        val symbol = expression.resolvedFunctionSymbolOrNull() ?: return
        val function = symbol.takeIf { it.isBound }?.cfir as? CfirNamedFunction ?: return
        if (!function.status.isUnsafe) return

        reporter.reportOn(
            source = expression.calleeReference.source ?: expression.source,
            factory = CfirErrors.UNSAFE_FUNC_CAN_ONLY_BE_CALLED,
        )
    }

    /**
     * 从 qualified access 中解析目标函数符号。
     */
    private fun CfirQualifiedAccessExpression.resolvedFunctionSymbolOrNull(): CfirFunctionSymbol<*>? {
        return when (val reference = calleeReference) {
            is CfirResolvedNamedReference -> reference.resolvedSymbol as? CfirNamedFunctionSymbol
            is CfirNamedReferenceWithCandidateBase -> reference.candidateSymbol as? CfirNamedFunctionSymbol
            else -> null
        }
    }
}

/**
 * finalizer 中禁止把 `this` 当值直接使用，但允许把它当作成员访问接收者。
 *
 * 对齐 `class_finalizer2.cj` 语义：
 * - `this.x` / 通过隐式 receiver 访问 `x` 合法；
 * - `f(this)`、裸 `this` 非法。
 *
 * `CfirThisReceiverExpression` 不是 `CfirQualifiedAccessExpression`，因此这里必须挂在
 * basic expression 分发上，而不能挂在 qualified access 分发上。
 */
object CfirFinalizerThisUsageChecker : CfirBasicExpressionChecker(MppCheckerKind.Common) {
    /**
     * 检查 finalizer 中裸 `this` 的非法使用。
     *
     * 作为成员访问显式接收者的 `this` 被允许，其余作为普通值流动的 `this` 报 finalizer 限制诊断。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirStatement) {
        if (expression !is CfirThisReceiverExpression) return
        if (expression.calleeReference.isImplicit) return
        context.finalizerContext() ?: return

        val parent = context.callsOrAssignments
            .lastOrNull() as? CfirQualifiedAccessExpression
        if (parent?.explicitReceiver === expression || parent?.dispatchReceiver === expression) return

        reporter.reportOn(
            source = expression.calleeReference.source ?: expression.source,
            factory = CfirErrors.THIS_AS_EXPRESSION_IN_FUNC,
            a = "finalizer",
        )
    }
}

/** 最外层真实函数决定 finalizer 语境；nested callable 继承原声明环境，类边界独立隔离。 */
private fun CheckerContext.finalizerContext(): Pair<CfirClassSymbol, CfirFinalizer>? {
    val ownerIndex = containingDeclarations.indexOfLast { it is CfirClassLikeSymbol<*> || it is CfirExtendSymbol }
    if (ownerIndex < 0) return null
    val owner = containingDeclarations[ownerIndex] as? CfirClassSymbol ?: return null
    val function = containingDeclarations.drop(ownerIndex + 1).filterIsInstance<CfirFunctionSymbol<*>>()
        .firstOrNull()?.cfir as? CfirFinalizer ?: return null
    return owner to function
}

/**
 * finalizer 的函数/属性禁令与 capture 禁令独立消费同一个真实源码访问。
 * 只接受裸成员、直接 this/super 路线；普通字段、static/local 和 other 对象不因此被禁止。
 */
object CfirFinalizerMemberAccessChecker : CfirQualifiedAccessChecker(MppCheckerKind.Common) {
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirQualifiedAccessExpression) {
        val (owner, _) = context.finalizerContext() ?: return
        if (!expression.hasFinalizerInstance(owner)) return
        val selected = when (val reference = expression.calleeReference) {
            is CfirResolvedNamedReference -> reference.resolvedSymbol
            is CfirResolvedErrorReference -> reference.resolvedSymbol
            is CfirNamedReferenceWithCandidateBase -> reference.candidateSymbol
            is CfirErrorNamedReference -> (reference.diagnostic as? ConeDiagnosticWithSingleCandidate)?.candidateSymbol
            else -> null
        } ?: return
        val original = selected.unwrapForDeclarationMetadataLookup() as? CfirCallableSymbol<*> ?: return
        val declaration = original.cfir
        if (declaration.isLocal || declaration.status.isStatic ||
            declaration !is CfirNamedFunction && declaration !is CfirProperty) return
        val extend = original.getContainingExtend()
        val declaringClass = original.getContainingClass()
        if (extend == null && declaringClass == null) return
        val currentType = checkNotNull(declarationSelfType(owner))
        val targetType = if (extend != null) extend.semanticExtendedType(context.session)
            else checkNotNull(declarationSelfType(checkNotNull(declaringClass)))
        val state = context.session.typeContext.newTypeCheckerState(
            errorTypesEqualToAnything = false, stubTypesEqualToAnything = false,
        )
        // 未解析的 extend 类型不证明 owner subtype；原类型诊断保留，capture 的角色判定独立。
        if (targetType != null && AbstractTypeChecker.isSubtypeOf(state, currentType, targetType)) {
            reporter.reportOn(
                source = expression.calleeReference.source ?: expression.source,
                factory = CfirErrors.INSTANCE_FUNC_CANNOT_BE_USED_IN_FINALIZER,
                a = if (declaration is CfirProperty) "property" else "function",
            )
        }
        // 声明 owner 的 subtype 结果不决定 capture：泛型父类的真实 TP 不做 alpha/receiver 代换。
        reporter.reportOn(
            source = expression.explicitReceiver?.source ?: expression.calleeReference.source ?: expression.source,
            factory = CfirErrors.CAPTURE_THIS_OR_INSTANCE_FIELD_IN_FUNC,
            a = original.name, b = "finalizer",
        )
    }

    private fun CfirQualifiedAccessExpression.hasFinalizerInstance(owner: CfirClassSymbol): Boolean {
        val syntax = explicitReceiver?.unwrapSmartcastExpression()
        if (syntax != null && syntax !is CfirThisReceiverExpression && syntax !is CfirSuperReceiverExpression) return false
        var receiver = (dispatchReceiver ?: explicitReceiver)?.unwrapSmartcastExpression() ?: return false
        if (receiver is CfirSuperReceiverExpression) receiver = receiver.dispatchReceiver?.unwrapSmartcastExpression() ?: return false
        return receiver is CfirThisReceiverExpression && receiver.calleeReference.boundSymbol === owner
    }
}

/**
 * open/abstract class 构造器中禁止把 `this` 当作普通表达式。
 *
 * 官方 `TypeCheckReference.cpp::CheckUsageOfThis` 使用最外层函数判断
 * “constructor of inheritable class”，因此 lambda 或局部函数体中的裸 `this`
 * 仍继承外层构造器语义；`this.member` 只是成员访问接收者，不由本规则报告。
 */
object CfirOpenConstructorThisUsageChecker : CfirBasicExpressionChecker(MppCheckerKind.Common) {
    /**
     * 检查 open/abstract class 构造器中的裸显式 `this`。
     *
     * 隐式 `this` 和成员访问接收者不由本规则报告；普通表达式位置的显式 `this` 使用构造器所属
     * class kind 构造诊断消息。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirStatement) {
        if (expression !is CfirThisReceiverExpression) return
        if (expression.calleeReference.isImplicit) return
        val owner = context.openClassConstructorOwner() ?: return

        val parent = context.callsOrAssignments.lastOrNull() as? CfirQualifiedAccessExpression
        if (parent?.explicitReceiver === expression || parent?.dispatchReceiver === expression) return

        val classKind = if (owner.status.isOpen) "open" else "abstract"
        reporter.reportOn(
            source = expression.calleeReference.source
                ?: expression.source ,
            factory = CfirErrors.THIS_AS_EXPRESSION_IN_FUNC,
            a = "constructor of $classKind class",
        )
    }
}

/**
 * static 函数体中禁止引用实例 `this`。
 *
 * 官方 `TypeCheckReference.cpp::CheckUsageOfThis` 在当前函数体带 `static`
 * 属性时，显式 `this` 访问实例成员会报告 `sema_static_members_cannot_call_members`。
 * `this` 被用作静态成员的接收者时只由对象访问规则报告，不重复诊断。
 */
object CfirStaticContextThisUsageChecker : CfirBasicExpressionChecker(MppCheckerKind.Common) {
    /**
     * 检查 static 函数体内的显式实例 `this`。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirStatement) {
        if (expression !is CfirThisReceiverExpression) return
        if (expression.calleeReference.isImplicit) return
        val containingFunction = context.findClosestDeclaration<CfirFunction>() ?: return
        if (!containingFunction.status.isStatic && !context.hasStaticEnclosingDeclarationAfter(containingFunction)) return

        val access = context.callsOrAssignments.asReversed()
            .filterIsInstance<CfirQualifiedAccessExpression>()
            .firstOrNull { it.explicitReceiver === expression || it.dispatchReceiver === expression }
        // 发现阶段已经证明对象访问 static 成员；其候选只是 Synthetic.Error 承载壳，
        // 不再从壳的声明属性猜测实际访问形态。
        if ((access?.calleeReference as? CfirDiagnosticHolder)?.diagnostic is ConeObjectCannotAccessStaticMemberError) return
        val targets = access?.resolvedAccessSymbols().orEmpty()
        val staticMemberReceiverAccess =
            targets.isNotEmpty() &&
                targets.all { (it as? CfirCallableSymbol<*>)?.cfir?.status?.isStatic == true }
        if (staticMemberReceiverAccess) return

        reporter.reportOn(
            source = expression.calleeReference.source ?: expression.source,
            factory = CfirErrors.STATIC_MEMBERS_CANNOT_CALL_MEMBERS,
        )
    }
}

/** 静态成员所在的外层函数体也使其 lambda 与本地函数处于 static 语境。 */
private fun CheckerContext.hasStaticEnclosingDeclarationAfter(function: CfirFunction): Boolean {
    val functionSymbol = function.symbol
    return containingDeclarations.asReversed()
        .dropWhile { symbol -> symbol !== functionSymbol }
        .drop(1)
        .any { symbol -> (symbol as? CfirCallableSymbol<*>)?.cfir?.status?.isStatic == true }
}

/**
 * 返回当前 struct / interface / extend 作用域内、类型声明之后的成员函数链（由外到内）。
 *
 * 区分裸 `this` 的两种非法用法：
 * - size == 1：直接位于最外层 `mut` 成员函数体内 → 作表达式使用（THIS_AS_EXPRESSION_IN_FUNC）；
 * - size >= 2：被嵌套函数 / lambda 捕获 → CAPTURE_THIS_OR_INSTANCE_FIELD_IN_FUNC。
 */
context(context: CheckerContext)
private fun CheckerContext.enclosingStructMemberFunctions(): List<CfirFunction> {
    val ownerIndex =
        this.containingDeclarations.indexOfLast { symbol ->
            symbol is CfirStructSymbol || symbol is CfirInterfaceSymbol || symbol is CfirExtendSymbol
        }
    if (ownerIndex < 0) return emptyList()
    return this.containingDeclarations
        .drop(ownerIndex + 1)
        .filterIsInstance<CfirFunctionSymbol<*>>()
        .map { it.cfir }
}

/**
 * struct / extend-of-struct 的 `mut` 成员函数中，裸 `this` 直接作为表达式使用（如 `return this`、
 * `var a = this`）时报告 [CfirErrors.THIS_AS_EXPRESSION_IN_FUNC]。
 *
 * 对齐官方 `TypeCheckReference.cpp::CheckUsageOfThis`：最外层函数带 `mut` 且裸 `this` 不是成员访问
 * 接收者时非法；嵌套函数 / lambda 内的裸 `this` 归为捕获（见 [CfirThisCaptureInMutFuncChecker]）。
 */
object CfirThisAsExpressionInMutFuncChecker : CfirBasicExpressionChecker(MppCheckerKind.Common) {
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirStatement) {
        if (expression !is CfirThisReceiverExpression) return
        if (expression.calleeReference.isImplicit) return
        val parent = context.callsOrAssignments.lastOrNull() as? CfirQualifiedAccessExpression
        if (parent?.explicitReceiver === expression || parent?.dispatchReceiver === expression) return

        val functions = context.enclosingStructMemberFunctions()
        if (functions.size != 1) return
        val outermost = functions.first().takeIf { it.isMutStructMemberContext() } as? CfirNamedFunction ?: return

        reporter.reportOn(
            source = expression.calleeReference.source
                ?: expression.source,
            factory = CfirErrors.THIS_AS_EXPRESSION_IN_FUNC,
            a = "mutable function '${outermost.name.asString()}'",
        )
    }
}

/**
 * struct / extend-of-struct 的 `mut` 成员函数中，裸 `this` 被嵌套函数或 lambda 捕获时报告
 * [CfirErrors.CAPTURE_THIS_OR_INSTANCE_FIELD_IN_FUNC]。
 *
 * 与 [CfirInstanceFieldCaptureChecker]（处理 `this.i` / 裸实例字段）互补：本检查覆盖裸 `this`
 * 本身作为被捕获值的情况。是否捕获取决于最外层成员函数是否带 `mut`。
 */
object CfirThisCaptureInMutFuncChecker : CfirBasicExpressionChecker(MppCheckerKind.Common) {
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirStatement) {
        if (expression !is CfirThisReceiverExpression) return
        if (expression.calleeReference.isImplicit) return
        val parent = context.callsOrAssignments.lastOrNull() as? CfirQualifiedAccessExpression
        if (parent?.explicitReceiver === expression || parent?.dispatchReceiver === expression) return

        val functions = context.enclosingStructMemberFunctions()
        if (functions.size < 2) return
        val outermost = functions.first().takeIf { it.isMutStructMemberContext() } as? CfirNamedFunction ?: return

        reporter.reportOn(
            source = expression.calleeReference.source
                ?: expression.source,
            factory = CfirErrors.CAPTURE_THIS_OR_INSTANCE_FIELD_IN_FUNC,
            a = Name.identifier("this"),
            b = "mutable function '${outermost.name.asString()}'",
        )
    }
}

/**
 * static 函数体和 static lambda 体中禁止隐式访问实例成员。
 *
 * 官方 `TypeCheckExpr.cpp::CheckRefExprOfCurStruct` 按当前函数体区分：
 * 有 static 函数声明时报告 static function 诊断；当前函数体来自 lambda
 * 时报告 static lambda 诊断。这里基于已解析 symbol 判断目标成员，避免重复名字查找。
 */
object CfirStaticContextNonStaticMemberAccessChecker : CfirQualifiedAccessChecker(MppCheckerKind.Common) {
    /**
     * 检查 static 上下文中对当前实例成员的隐式访问。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirQualifiedAccessExpression) {
        if (expression.explicitReceiver != null) return
        val accessKind = context.staticNonStaticAccessKind() ?: return
        val memberName = expression.resolvedAccessSymbolOrNull()
            ?.nonStaticMemberNameForStaticContext()
            ?: return

        when (accessKind) {
            StaticNonStaticAccessKind.FUNCTION -> reporter.reportOn(
                source = expression.calleeReference.source
                    ?: expression.source,
                factory = CfirErrors.STATIC_FUNCTION_CANNOT_ACCESS_NON_STATIC_MEMBER,
                a = memberName,
            )

            StaticNonStaticAccessKind.LAMBDA -> reporter.reportOn(
                source = expression.calleeReference.source
                    ?: expression.source,
                factory = CfirErrors.STATIC_LAMBDA_CANNOT_ACCESS_NON_STATIC,
                a = memberName,
            )
        }
    }

    /**
     * 识别当前表达式所在的 static 函数或 static lambda 上下文。
     */
    private fun CheckerContext.staticNonStaticAccessKind(): StaticNonStaticAccessKind? {
        val closestFunction = findClosestDeclaration<CfirFunction>()
            ?: return null

        if (closestFunction is CfirAnonymousFunction) {
            if (!closestFunction.isLambda) return null
            return if (hasStaticEnclosingDeclarationAfter(closestFunction)) {
                StaticNonStaticAccessKind.LAMBDA
            } else {
                null
            }
        }

        return if (closestFunction.status.isStatic || hasStaticEnclosingDeclarationAfter(closestFunction)) {
            StaticNonStaticAccessKind.FUNCTION
        } else {
            null
        }
    }

    /**
     * lambda 和本地函数本身不带 static 状态；它们从外层 static 函数或 static 存储成员继承 static 语境。
     */
    /**
     * 只把当前类型的非 static 成员作为 static 上下文非法访问目标。
     */
    private fun CfirBasedSymbol<*>.nonStaticMemberNameForStaticContext(): org.cangnova.cangjie.name.Name? {
        return when (this) {
            is CfirVariableSymbol<*> -> if (isBound && callableId.classId != null && cfir is CfirFieldVariable && !cfir.status.isStatic) {
                name
            } else {
                null
            }

            is CfirPropertySymbol -> if (isBound && callableId.classId != null && !cfir.status.isStatic) {
                name
            } else {
                null
            }

            is CfirPropertyAccessorSymbol -> if (isBound) {
                propertySymbol.nonStaticMemberNameForStaticContext()
            } else {
                null
            }

            is CfirNamedFunctionSymbol -> if (isBound && callableId.classId != null && !cfir.status.isStatic) {
                name
            } else {
                null
            }

            else -> null
        }
    }

}

/** 从 qualified access 中解析已解析或候选访问目标符号。 */
private fun CfirQualifiedAccessExpression.resolvedAccessSymbolOrNull(): CfirBasedSymbol<*>? =
    resolvedAccessSymbols().singleOrNull()

/** 错误访问保留全部真实候选；多候选错误的 synthetic symbol 不承担声明属性。 */
private fun CfirQualifiedAccessExpression.resolvedAccessSymbols(): Collection<CfirBasedSymbol<*>> =
    when (val reference = calleeReference) {
        is CfirDiagnosticHolder -> {
            when (val diagnostic = reference.diagnostic) {
                is ConeAmbiguityError -> diagnostic.candidateSymbols
                is ConeDiagnosticWithSingleCandidate -> listOf(diagnostic.candidateSymbol)
                else -> emptyList()
            }
        }

        is CfirResolvedNamedReference -> {
            listOf(reference.resolvedSymbol)
        }

        is CfirNamedReferenceWithCandidateBase -> {
            listOf(reference.candidateSymbol)
        }

        else -> {
            emptyList()
        }
    }

/**
 * static 上下文中实例成员访问的诊断类别。
 */
private enum class StaticNonStaticAccessKind {
    FUNCTION,
    LAMBDA,
}

/**
 * open/abstract class 构造器中禁止访问实例函数或属性。
 *
 * 官方 `TypeCheckExpr.cpp::CheckForbiddenFuncReferenceAccess` 对 class-like 与 extend
 * 中的实例函数/属性统一生效，排除 constructor 与 static 成员。CFIR 侧按 resolved
 * callable 的 dispatch receiver 判断实例成员，并覆盖调用、函数引用与属性访问。
 */
object CfirOpenConstructorMemberAccessChecker : CfirQualifiedAccessChecker(MppCheckerKind.Common) {
    /**
     * 检查 open/abstract class 构造器中对实例成员的访问。
     *
     * 当前实例接收者上的实例函数和属性访问会被禁止；属性作为可写赋值左值时交由初始化/赋值规则处理。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirQualifiedAccessExpression) {
        val owner = context.openClassConstructorOwner() ?: return
        if (!expression.usesCurrentInstanceReceiver()) return

        val target = expression.resolvedCallableTarget() ?: return
        if (target is CfirProperty && expression.isWritablePropertyAssignmentLValue(target)) return
        if (!target.isForbiddenOpenConstructorMember()) return

        val memberKind = when (target) {
            is CfirProperty -> "property"
            is CfirNamedFunction -> "function"
            else -> return
        }

        reporter.reportOn(
            source = expression.calleeReference.source
                ?: expression.source,
            factory = CfirErrors.ILLEGAL_MEMBER_USED_IN_OPEN_CONSTRUCTOR,
            a = memberKind,
            b = target.symbol.callableId.callableName.asString(),
            c = owner.name,
        )
    }

    /**
     * 判断访问是否使用当前实例作为接收者。
     *
     * 无显式接收者表示隐式当前实例接收者，显式 `this` / `super` 也属于当前实例访问。
     */
    private fun CfirQualifiedAccessExpression.usesCurrentInstanceReceiver(): Boolean {
        val receiver = explicitReceiver
        return receiver == null || receiver is CfirThisReceiverExpression || receiver is CfirSuperReceiverExpression
    }

    /**
     * 从引用节点解析 callable 声明目标。
     *
     * 正常引用、错误恢复引用、候选引用和携带单候选诊断的错误引用都可能提供真实 callable。
     */
    private fun CfirQualifiedAccessExpression.resolvedCallableTarget(): CfirCallableDeclaration? {
        return when (val reference = calleeReference) {
            is CfirResolvedNamedReference -> reference.resolvedSymbol.cfir as? CfirCallableDeclaration
            is CfirResolvedErrorReference -> reference.resolvedSymbol.cfir as? CfirCallableDeclaration
            is CfirNamedReferenceWithCandidateBase -> reference.candidateSymbol?.cfir as? CfirCallableDeclaration
            is CfirErrorNamedReference ->
                (reference.diagnostic as? ConeDiagnosticWithSingleCandidate)?.candidateSymbol?.cfir as? CfirCallableDeclaration
            else -> null
        }
    }

    /**
     * 判断 callable 是否属于 open 构造器中禁止访问的实例成员。
     *
     * 构造器、枚举构造器、static 成员不受限；普通成员通过 dispatch receiver 判断，extend 成员
     * 通过 extend provider 判断其所属 extend 是否可访问。
     */
    context(context: CheckerContext)
    private fun CfirCallableDeclaration.isForbiddenOpenConstructorMember(): Boolean {
        if (this is CfirConstructor || this is CfirEnumConstructor) return false
        if (this !is CfirNamedFunction && this !is CfirProperty) return false
        if (status.isStatic) return false
        if (dispatchReceiverType != null) return true
        val extendProvider = context.session.extendProviderOrNull ?: return false
        val ownerExtend = extendProvider.getContainingExtend(symbol.unwrapSubstitutionOverrides()) ?: return false
        return context.session.accessibilityChecker.checkExtend(
            ownerExtend,
            context.accessContext(CfirAccessKind.EXTEND),
        ) is CfirAccessibilityResult.Accessible
    }

    /**
     * 判断当前 qualified access 是否作为可写属性赋值左值出现。
     *
     * 有 setter 的属性左值由赋值/初始化规则决定，不作为 open 构造器成员访问规则的直接错误。
     */
    context(context: CheckerContext)
    private fun CfirQualifiedAccessExpression.isWritablePropertyAssignmentLValue(property: CfirProperty): Boolean {
        if (property.setter == null) return false
        val assignment = context.callsOrAssignments
            .asReversed()
            .filterIsInstance<CfirAssignment>()
            .firstOrNull()
            ?: return false
        return assignment.lValue === this
    }
}

/**
 * 禁止通过 `super` 直接访问抽象函数或属性。
 *
 * 官方语义将 `super.abstractFunc()` 与 `super.abstractProp` 都视为直接访问抽象成员。
 * 这里在解析后的 qualified access 上检查目标 callable 状态，并把诊断落在完整的 `super` token。
 */
object CfirAbstractSuperMemberAccessChecker : CfirQualifiedAccessChecker(MppCheckerKind.Common) {
    /**
     * 检查通过 `super` 直接访问抽象函数或属性的场景。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirQualifiedAccessExpression) {
        val receiver = expression.explicitReceiver as? CfirSuperReceiverExpression ?: return
        val target = expression.resolvedCallableTarget() ?: return
        if (!target.status.isAbstract) return

        reporter.reportOn(
            source = receiver.calleeReference.source
                ?: receiver.source
                ?: expression.source,
            factory = CfirErrors.ABSTRACT_METHOD_CANNOT_BE_ACCESSED_DIRECTLY,
        )
    }

    /**
     * 从引用节点解析 callable 声明目标。
     */
    private fun CfirQualifiedAccessExpression.resolvedCallableTarget(): CfirCallableDeclaration? {
        return when (val reference = calleeReference) {
            is CfirResolvedNamedReference -> reference.resolvedSymbol.cfir as? CfirCallableDeclaration
            is CfirResolvedErrorReference -> reference.resolvedSymbol.cfir as? CfirCallableDeclaration
            is CfirNamedReferenceWithCandidateBase -> reference.candidateSymbol?.cfir as? CfirCallableDeclaration
            is CfirErrorNamedReference ->
                (reference.diagnostic as? ConeDiagnosticWithSingleCandidate)?.candidateSymbol?.cfir as? CfirCallableDeclaration
            else -> null
        }
    }
}

/**
 * 查找当前上下文中 open/abstract class 的构造器所属类。
 *
 * 只有调用栈中存在构造器且最近 class 为 open 或 abstract 时返回 owner。
 */
private fun CheckerContext.openClassConstructorOwner(): CfirClass? {
    findClosestDeclaration<CfirConstructor>() ?: return null
    val owner = findClosestDeclaration<CfirClass>() ?: return null
    return owner.takeIf { it.status.isOpen || it.status.isAbstract }
}

/**
 * subscript 表达式检查器
 *
 * 对齐 C++ TypeCheckExpr/SubscriptExpr.cpp:
 * - resolve 阶段产生的 subscript operator 错误由 Cone 诊断统一映射；
 * - 这里只检查不依赖 operator resolve 的 VArray 与 tuple 内建下标语义。
 */
object CfirSubscriptAssignmentChecker : CfirSubscriptExpressionChecker(MppCheckerKind.Common) {
    /**
     * 检查内建下标表达式的共享语义。
     *
     * VArray 保留既有的单索引、Int64 兼容性与接收者范围定位；tuple 只对无显式后缀
     * 或 `i64` 后缀的单个整数字面量做固定长度边界检查，并将诊断定位到 index token。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirSubscriptExpression) {
        when (val receiverType = expression.receiver.coneTypeOrNull?.fullyExpandedType(context.session)) {
            is ConeVArrayType -> checkVArraySubscript(expression, receiverType)
            is ConeTupleType -> checkTupleSubscript(expression, receiverType)
            else -> Unit
        }
    }

    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun checkVArraySubscript(expression: CfirSubscriptExpression, receiverType: ConeVArrayType) {
        if (expression.indices.size != 1) {
            reporter.reportOn(
                source = expression.source,
                factory = CfirErrors.VARRAY_SUBSCRIPT_NUM,
            )
            return
        }

        val index = expression.indices.single()
        val indexType = index.coneTypeOrNull
        if (indexType != null && indexType !is ConeErrorType) {
            val int64Type = ConePrimitiveType(PrimitiveTypeKind.INT64)
            if (AbstractTypeChecker.isSubtypeOf(context.session.typeContext, indexType, int64Type) != true) {
                reporter.reportOn(
                    source = index.source,
                    factory = CfirErrors.TYPE_MISMATCH,
                    a = int64Type,
                    b = indexType,
                    c = false,
                )
                return
            }
        } else {
            return
        }

        val size = BigInteger.valueOf(receiverType.size)
        val indexValue = index.builtinSubscriptIndexValueOrNull() ?: return
        if (indexValue < BigInteger.ZERO || indexValue >= size) {
            reporter.reportOn(
                source = expression.receiver.source ?: index.source ?: expression.source,
                factory = CfirErrors.BUILTIN_INDEX_IN_BOUND,
            )
        }
    }

    /**
     * tuple 的内建访问只允许单个固定索引；多索引和非字面量索引继续由 resolve 的
     * tuple 下标失败路径处理。这里仅补充其可确定的上界检查。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun checkTupleSubscript(expression: CfirSubscriptExpression, receiverType: ConeTupleType) {
        val index = expression.indices.singleOrNull() ?: return
        if (index !is CfirLiteralExpression) return
        val indexType = index.coneTypeOrNull
        val int64Type = ConePrimitiveType(PrimitiveTypeKind.INT64)
        if (
            indexType == null ||
            indexType is ConeErrorType ||
            AbstractTypeChecker.isSubtypeOf(context.session.typeContext, indexType, int64Type) != true
        ) {
            return
        }
        val indexValue = index.builtinSubscriptIndexValueOrNull() ?: return
        val size = BigInteger.valueOf(receiverType.elementTypes.size.toLong())
        if (indexValue >= size) {
            reporter.reportOn(
                source = index.source ?: expression.source,
                factory = CfirErrors.BUILTIN_INDEX_IN_BOUND,
            )
        }
    }

    /** 解析两个内建下标类型共享的常量索引形态。 */
    private fun CfirExpression.builtinSubscriptIndexValueOrNull(): BigInteger? {
        val parsedIndex = CfirIntConstantEvalUtils.parseSignedIntExpression(this) ?: return null
        if (parsedIndex.explicitSuffix != null && parsedIndex.explicitSuffix != "i64") return null
        return parsedIndex.value
    }
}

/**
 * throw 表达式类型检查。
 *
 * 对齐官方 C++ `TypeCheckExpr/ThrowExpr.cpp`：
 * - 被抛表达式必须是 `std.core.Exception` 或 `std.core.Error` 的子类型；
 * - `throw` 表达式本身在 resolve 阶段保持 `Nothing`，这里只负责诊断。
 */
object CfirThrowExpressionTypeChecker : CfirThrowExpressionChecker(MppCheckerKind.Common) {
    /**
     * 检查 `throw` 后表达式是否为 Exception 或 Error 子类型。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirThrowExpression) {
        val thrownType = expression.exception.coneTypeOrNull ?: return
        if (thrownType is ConeErrorType) return
        if (thrownType == ConePrimitiveType.NOTHING) return
        if (thrownType.isSubtypeOfExceptionOrError(context)) return

        reporter.reportOn(
            source = expression.source,
            factory = CfirErrors.THROW_EXPR_WITH_WRONG_TYPE,
        )
    }
}

/**
 * 已完成 catch 语义分析后的异常覆盖检查。
 *
 * 对齐官方 C++ `TypeCheckPattern.cpp#ChkExceptTypePattern`：
 * - catch 类型合法性和整体模式类型由 resolve 记录到 type-ref，统一由错误节点收集器报告；
 * - 后续 catch 类型若已被前面的 catch 类型覆盖，报告 `USELESS_EXCEPTION_TYPE`。
 */
object CfirCatchTypeChecker : CfirTryExpressionChecker(MppCheckerKind.Common) {
    /**
     * 检查已解析 catch 类型之间的覆盖关系。
     *
     * 纯类型引用解析不代表 catch 已经检查；首个失败模式之后不继续检查其它模式。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirTryExpression) {
        val includedTypes = mutableListOf<ConeCangJieType>()

        for (catchClause in expression.catches) {
            val resolvedPatternType = catchClause.pattern.semanticTypeRef?.coneTypeOrNull ?: return
            for ((catchType, source) in catchClause.pattern.resolvedCatchTypes()) {
                if (catchType is ConeErrorType) continue

                if (includedTypes.any { previous -> catchType.isSubtypeOf(previous, context) }) {
                    reporter.reportOn(
                        source = source ?: catchClause.pattern.source,
                        factory = CfirErrors.USELESS_EXCEPTION_TYPE,
                    )
                } else {
                    includedTypes += catchType
                }
            }
            if (resolvedPatternType is ConeErrorType) return
        }
    }
}

/**
 * 解析 catch pattern 中声明的 catch 类型列表。
 *
 * 无显式类型时按官方默认 Exception 类型处理，并保留源码范围用于诊断定位。
 */
private fun CfirPattern.resolvedCatchTypes(): List<Pair<ConeCangJieType, CjSourceElement?>> {
    if (this is CfirWildcardPattern) return listOf(checkNotNull(semanticTypeRef?.coneTypeOrNull) to source)
    if (this is CfirExpressionPattern) return emptyList()
    check(this is CfirCatchPattern)
    return typeRefs.mapNotNull { typeRef ->
        val coneType = (typeRef as? CfirResolvedTypeRef)?.coneType ?: return@mapNotNull null
        coneType to typeRef.source
    }
}

/**
 * 判断类型是否为 `std.core.Exception` 或 `std.core.Error` 的子类型。
 */
private fun ConeCangJieType.isSubtypeOfExceptionOrError(
    context: CheckerContext,
): Boolean {
    val exceptionType = context.stdlibExceptionRootType(StdlibClassIds.Exception) ?: return false
    val errorType = context.stdlibExceptionRootType(StdlibClassIds.Error) ?: return false
    return isSubtypeOf(exceptionType, context) || isSubtypeOf(errorType, context)
}

/** 标准异常根来自本会话的真实 core ClassDecl；类型 marker 不能另造同名 ClassId 标签。 */
private fun CheckerContext.stdlibExceptionRootType(classId: ClassId): ConeCangJieType? {
    val symbol = session.symbolProvider.getClassLikeSymbolByClassId(classId) as? CfirClassSymbol ?: return null
    return symbol.constructType()
}

/**
 * 使用当前会话类型上下文判断 this 是否为指定超类型的子类型。
 */
private fun ConeCangJieType.isSubtypeOf(
    superType: ConeCangJieType,
    context: CheckerContext,
): Boolean =
    AbstractTypeChecker.isSubtypeOf(context.session.typeContext, this, superType) == true
