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

package org.cangnova.cangjie.cfir.analysis.checkers.declaration

import org.cangnova.cangjie.cfir.analysis.checkers.CfirExtendSemantics
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext
import org.cangnova.cangjie.cfir.analysis.checkers.context.findClosestDeclaration
import org.cangnova.cangjie.cfir.analysis.checkers.expression.CfirMutationTargetClassifier
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors
import org.cangnova.cangjie.cfir.declarations.*
import org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticReporter
import org.cangnova.cangjie.cfir.diagnostics.reportOn
import org.cangnova.cangjie.cfir.expressions.*
import org.cangnova.cangjie.cfir.patterns.bindingVariables
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.references.CfirNamedReferenceWithCandidateBase
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.symbols.*
import org.cangnova.cangjie.cfir.types.*
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.source.AbstractCjSourceElement
import org.cangnova.cangjie.source.CjOffsetsOnlySourceElement

/**
 * const 变量初始化检查。
 *
 * 官方 `ConstEvaluationChecker::ChkVarDeclAbstract` 中，`const` 变量初始化器按
 * strong const 表达式检查；const 函数体内的 `let` 由函数体 checker 以 weak const
 * 规则处理，因此这里跳过已由 const 函数体接管的局部声明，避免重复诊断。
 */
object CfirConstVariableInitializerChecker : CfirCallableDeclarationChecker(MppCheckerKind.Common) {
    override val requiresImplementation: Boolean get() = true

    /**
     * 检查 const 变量初始化器是否为 strong const 表达式。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(declaration: org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration) {
        val variable = declaration as? CfirVariable ?: return
        if (context.isConstSafeDeclaration(variable)) return
        if (!variable.status.isConst) return
        if (context.findClosestDeclaration<CfirFunction> { it.status.isConst } != null) return

        val initializer = variable.initializer ?: return
        context.constEvaluator().checkExpression(initializer, isWeak = false)
    }
}

/**
 * const 函数体检查。
 *
 * 对齐官方 `ChkFuncDecl`/`ChkFuncBody`：参数默认值和函数体按 weak const 检查；
 * 函数体中的 `var`、非 const 局部函数、赋值、调用等由同一个表达式递归器处理。
 */
object CfirConstFunctionBodyChecker : CfirFunctionChecker(MppCheckerKind.Common) {
    /**
     * 检查 const 函数体与参数默认值。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(declaration: CfirFunction) {
        if (context.isConstSafeDeclaration(declaration)) return
        if (!declaration.status.isConst) return
        if (declaration is CfirConstructor) {
            declaration.checkImplicitSuperConstructorConstness()
        }
        context.constEvaluator(thisIsConst = true, inConstInit = declaration is CfirConstructor)
            .checkFunctionBody(declaration, requireConstDeclaration = false)
    }

    /** 对隐式父构造器调用应用与显式调用相同的 weak-const 检查。 */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun CfirConstructor.checkImplicitSuperConstructorConstness() {
        val owner = context.findClosestDeclaration<CfirClassDeclaration>() ?: return
        val implicitSuperConstructors = implicitSuperConstructorsOrNull(owner) ?: return
        if (implicitSuperConstructors.isEmpty() || implicitSuperConstructors.any { it.status.isConst }) return

        reporter.reportOn(
            source = source,
            factory = CfirErrors.EXPECT_CONST,
            a = "expression",
        )
    }
}

/**
 * class/struct const 聚合规则检查。
 *
 * 对齐官方 `ChkClassDecl`/`ChkStructDecl`：
 * - class 有显式 const init 时不能定义 var 字段；
 * - 没有 const init 时不能定义 const 实例成员函数；
 * - 有 const init 时，对应 static/non-static 字段初始化器必须是 strong const。
 *
 * 注意：官方 `ChkClassDeclHasConstInitNoVarMember` 只作用于 class，不作用于 struct。
 */
object CfirConstDeclarationChecker : CfirClassChecker(MppCheckerKind.Common) {
    /**
     * 检查 class/struct 的 const init 聚合规则。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(declaration: CfirClassDeclaration) {
        if (context.isConstSafeDeclaration(declaration)) return
        if (declaration !is CfirClass && declaration !is CfirStruct) return

        val constConstructors = declaration.declarations
            .filterIsInstance<CfirConstructor>()
            .filter { it.status.isConst }
        val hasConstConstructor = constConstructors.isNotEmpty()

        if (hasConstConstructor) {
            if (declaration is CfirClass) {
                reportClassConstInitWithVarMembers(declaration, constConstructors)
            }
            checkConstInitializers(declaration, constConstructors)
        } else {
            reportConstMemberFunctionsWithoutConstInit(declaration.declarations)
        }
    }

    /**
     * 报告 class 拥有 const init 但同时声明 var 字段的错误。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun reportClassConstInitWithVarMembers(
        declaration: CfirClassDeclaration,
        constConstructors: List<CfirConstructor>,
    ) {
        val hasVarField = declaration.declarations.any { it is CfirFieldVariable && it.isVar }
        if (!hasVarField) return

        for (constructor in constConstructors) {
            reporter.reportOn(
                source = constructor.constructorNameDiagnosticSource(includeConstKeyword = true),
                factory = CfirErrors.CLASS_CONST_INIT_WITH_VAR,
            )
        }
    }

    /**
     * 按 static/non-static const init 类型检查对应字段初始化器。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun checkConstInitializers(
        declaration: CfirClassDeclaration,
        constConstructors: List<CfirConstructor>,
    ) {
        val hasStaticConstInit = constConstructors.any { it.status.isStatic }
        val hasNonStaticConstInit = constConstructors.any { !it.status.isStatic }
        if (!hasStaticConstInit && !hasNonStaticConstInit) return

        val evaluator = context.constEvaluator(owner = declaration)
        for (field in declaration.declarations.filterIsInstance<CfirFieldVariable>()) {
            if (field.status.isConst) continue
            val initializer = field.initializer ?: continue
            if ((hasStaticConstInit && field.status.isStatic) || (hasNonStaticConstInit && !field.status.isStatic)) {
                evaluator.checkExpression(initializer, isWeak = false)
            }
        }
    }
}

/**
 * extend 中 const 实例函数的 const init 约束。
 *
 * 官方 `ChkExtendDecl` 会解析被扩展的 class/struct：目标没有 const init 时，
 * extend 内不能定义 const 实例成员函数。
 */
object CfirConstExtendDeclarationChecker : CfirExtendChecker(MppCheckerKind.Common) {
    /**
     * 检查 extend 中 const 实例函数是否拥有目标类型 const init 支撑。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(declaration: CfirExtend) {
        if (context.isConstSafeDeclaration(declaration)) return
        val target = CfirExtendSemantics.targetDeclaration(context, declaration) ?: return
        if (target !is CfirClass && target !is CfirStruct) return
        if (target.declarations.any { it is CfirConstructor && it.status.isConst }) return

        reportConstMemberFunctionsWithoutConstInit(declaration.declarations)
    }
}

/**
 * 报告没有 const init 支撑的 const 实例成员函数。
 */
context(context: CheckerContext, reporter: DiagnosticReporter)
private fun reportConstMemberFunctionsWithoutConstInit(declarations: List<CfirDeclaration>) {
    for (function in declarations.filterIsInstance<CfirNamedFunction>()) {
        if (!function.status.isConst || function.status.isStatic) continue
        reporter.reportOn(
            source = function.functionNameDiagnosticSource(),
            factory = CfirErrors.NO_CONST_INIT,
        )
    }
}

/** 官方 ConstEvaluationChecker 对 ConstSafe 声明跳过其常量检查子树；其他类型/注解检查照常执行。 */
private fun CheckerContext.isConstSafeDeclaration(declaration: CfirDeclaration): Boolean =
    declaration.annotationInfo?.isConstSafe == true || containingDeclarations.any {
        it.cfir !== declaration && it.cfir.annotationInfo?.isConstSafe == true
    }

/**
 * 创建 const 表达式递归检查器。
 */
context(context: CheckerContext, reporter: DiagnosticReporter)
private fun CheckerContext.constEvaluator(
    owner: CfirClassDeclaration? = this.findClosestDeclaration(),
    thisIsConst: Boolean = this.findClosestDeclaration<CfirFunction>()?.status?.isConst == true,
    inConstInit: Boolean = this.findClosestDeclaration<CfirConstructor>()?.status?.isConst == true,
): CfirConstExpressionEvaluator =
    CfirConstExpressionEvaluator(
        context = context,
        reporter = reporter,
        owner = owner,
        thisIsConst = thisIsConst,
        inConstInit = inConstInit,
    )

/**
 * 检查 `@Annotation(target: [...])` 的 target 表达式是否满足官方 strong-const 规则。
 *
 * 该入口复用同一个 const evaluator owner；注解 checker 不得复制一套只针对 target
 * 的常量判定逻辑，否则普通 const 初始化器与 annotation 参数会产生不同诊断优先级。
 */
context(context: CheckerContext, reporter: DiagnosticReporter)
internal fun checkConstAnnotationExpression(expression: CfirExpression): Boolean =
    context.constEvaluator(owner = context.findClosestDeclaration<CfirClassDeclaration>()).let { evaluator ->
        // `target` is semantically Array<AnnotationKind>, but the array container is
        // compiler metadata rather than an ordinary runtime Array constant. Check its
        // elements directly so the diagnostic remains on the offending target expression.
        if (expression is CfirArrayLiteral) {
            expression.elements.fold(true) { result, element ->
                evaluator.checkExpression(element, isWeak = false) && result
            }
        } else {
            evaluator.checkExpression(expression, isWeak = false)
        }
    }

/**
 * const 表达式递归检查器。
 *
 * 该 evaluator 持有当前 owner、是否处于 const this 上下文、是否处于 const init 以及 weak const
 * 符号集合，用于在函数体和初始化器之间复用同一套递归规则。
 */
private class CfirConstExpressionEvaluator(
    /**
     * 当前检查上下文。
     */
    private val context: CheckerContext,

    /**
     * 诊断报告器。
     */
    private val reporter: DiagnosticReporter,

    /**
     * 当前 class-like owner。
     */
    private val owner: CfirClassDeclaration?,

    /**
     * 当前 `this` 是否处于 const 函数语义中。
     */
    private val thisIsConst: Boolean,

    /**
     * 当前是否正在检查 const init。
     */
    private val inConstInit: Boolean,

    /**
     * weak const 语义中已允许引用的符号集合。
     */
    private val weakSymbols: MutableSet<CfirBasedSymbol<*>> = linkedSetOf(),
) {
    /**
     * owner 的非 static 字段符号集合。
     */
    private val memberFieldSymbols: Set<CfirBasedSymbol<*>> =
        owner?.declarations
            ?.filterIsInstance<CfirFieldVariable>()
            ?.filterNot { it.status.isStatic }
            ?.mapTo(linkedSetOf()) { it.symbol }
            .orEmpty()

    /**
     * owner 非 static 字段的 callable id 集合。
     */
    private val memberFieldSymbolIds: Set<CallableId> =
        memberFieldSymbols.mapNotNullTo(linkedSetOf()) { it.callableIdOrNull() }

    /**
     * owner 的非 static 成员符号集合。
     */
    private val instanceMemberSymbols: Set<CfirBasedSymbol<*>> =
        owner?.declarations
            ?.filterIsInstance<CfirCallableDeclaration>()
            ?.filterNot { it.status.isStatic }
            ?.mapTo(linkedSetOf()) { it.symbol }
            .orEmpty()

    /**
     * owner 非 static 成员的 callable id 集合。
     */
    private val instanceMemberSymbolIds: Set<CallableId> =
        instanceMemberSymbols.mapNotNullTo(linkedSetOf()) { it.callableIdOrNull() }

    /**
     * weak const 符号的 callable id 集合。
     */
    private val weakSymbolIds: MutableSet<CallableId> =
        weakSymbols.mapNotNullTo(linkedSetOf()) { it.callableIdOrNull() }

    /**
     * 检查函数参数默认值与函数体是否满足 const 函数语义。
     */
    fun checkFunctionBody(
        function: CfirFunction,
        requireConstDeclaration: Boolean,
    ): Boolean {
        if (requireConstDeclaration && !function.status.isConst) {
            reportExpectFunction(function)
            weakSymbols += function.symbol
            return false
        }

        collectWeakSymbols(function)
        var result = true
        for (parameter in function.valueParameters) {
            val defaultValue = parameter.defaultValue ?: continue
            result = checkExpression(defaultValue, isWeak = true, allowReturn = false) && result
        }
        val body = function.body
        if (body != null) {
            result = checkBlock(body, isWeak = true, allowReturn = true) && result
        }
        return result
    }

    /**
     * 检查任意表达式是否可作为 const 表达式。
     */
    fun checkExpression(
        expression: CfirExpression,
        isWeak: Boolean,
        allowReturn: Boolean = false,
    ): Boolean = when (expression) {
        is CfirErrorExpression,
        is CfirLazyExpression -> false

        is CfirLiteralExpression -> checkLiteralExpression(expression, isWeak)
        is CfirStringInterpolation -> {
            reportExpectExpression(expression, isWeak = false)
            false
        }

        is CfirArrayLiteral -> checkArrayLiteral(expression, isWeak, allowReturn)
        is CfirTupleLiteral -> checkExpressions(expression.elements, isWeak, allowReturn)
        is CfirThisReceiverExpression,
        is CfirSuperReceiverExpression -> true

        // CfirWrappedExpression 的每个子类都必须在此显式表态，不设兜底透传：
        // 包装节点是否为合法 const 表达式属于语义决策，新增子类应当在编译期暴露为
        // `when` 不穷尽，而不是被兜底分支静默放行。
        is CfirNamedArgumentExpression -> checkExpression(expression.expression, isWeak, allowReturn)
        is CfirInoutArgumentExpression -> checkExpression(expression.expression, isWeak, allowReturn)

        // `?.` 链整体不是 const 表达式，且不再下探链内成员：
        // 其求值语义是"接收者为 None 时短路"，需要运行期分支，与链上成员是否 const 无关。
        // 诊断锚点覆盖整条链，与官方一致。
        is CfirOptionalChainExpression -> {
            reportExpectExpression(expression, isWeak)
            false
        }

        // 单个 `?` 后缀只出现在 optional chain 内部（见 CangJieExpressionParsing 的后缀链解析），
        // 外层 chain 已拒绝且不下探，因此这里实际不可达；保留分支以维持子类穷尽。
        is CfirOptionalExpression -> {
            reportExpectExpression(expression, isWeak)
            false
        }

        is CfirTypeOperator -> checkExpression(expression.argument, isWeak, allowReturn)
        is CfirTypeConversion -> checkExpression(expression.argument, isWeak, allowReturn)
        is CfirBinaryOp -> checkExpression(expression.left, isWeak, allowReturn) and
                checkExpression(expression.right, isWeak, allowReturn)

        is CfirComparisonExpression -> checkExpression(expression.left, isWeak, allowReturn) and
                checkExpression(expression.right, isWeak, allowReturn)

        is CfirRangeExpression -> {
            var result = checkExpression(expression.start, isWeak, allowReturn)
            result = checkExpression(expression.end, isWeak, allowReturn) && result
            expression.step?.let { result = checkExpression(it, isWeak, allowReturn) && result }
            result
        }

        is CfirReturnExpression -> checkReturnExpression(expression, isWeak, allowReturn)
        is CfirThrowExpression -> checkExpression(expression.exception, isWeak, allowReturn)
        is CfirPerformExpression -> checkExpression(expression.expression, isWeak, allowReturn)
        is CfirIfExpression -> checkIfExpression(expression, isWeak, allowReturn)
        is CfirMatchExpression -> checkMatchExpression(expression, isWeak, allowReturn)
        is CfirTryExpression -> checkTryExpression(expression, isWeak, allowReturn)
        is CfirFunctionCall -> checkFunctionCall(expression, isWeak, allowReturn)
        is CfirNamedAccessExpression -> checkQualifiedAccess(expression, isWeak)
        is CfirQualifiedAccessExpression -> checkQualifiedAccess(expression, isWeak)
        is CfirSubscriptExpression -> checkSubscriptExpression(expression, isWeak, allowReturn)
        is CfirAssignment -> checkAssignment(expression, isWeak, allowReturn)
        is CfirIncrementDecrementExpression -> checkIncrementDecrementExpression(expression, isWeak)
        is CfirAnonymousFunctionExpression -> childForFunctionBody().checkFunctionBody(
            expression.anonymousFunction,
            requireConstDeclaration = false,
        )

        is CfirBlock -> checkBlock(expression, isWeak, allowReturn)
        is CfirUnsafeExpression,
        is CfirSpawnExpression,
        is CfirSynchronizedExpression,
        is CfirLoopExpression,
        is CfirForInExpression,
        is CfirBreakExpression,
        is CfirContinueExpression -> {
            reportExpectExpression(expression, isWeak)
            false
        }

        else -> {
            reportExpectExpression(expression, isWeak)
            false
        }
    }

    /**
     * 检查字面量表达式。
     */
    private fun checkLiteralExpression(expression: CfirLiteralExpression, isWeak: Boolean): Boolean {
        if (expression.coneTypeOrNull.isStdArray()) {
            reportExpectExpression(expression, isWeak)
            return false
        }
        return true
    }

    /**
     * 检查数组字面量表达式。
     */
    private fun checkArrayLiteral(
        expression: CfirArrayLiteral,
        isWeak: Boolean,
        allowReturn: Boolean,
    ): Boolean {
        if (expression.coneTypeOrNull.isStdArray()) {
            reportExpectExpression(expression, isWeak)
            return false
        }
        return checkExpressions(expression.elements, isWeak, allowReturn)
    }

    /**
     * 检查 return 表达式。
     */
    private fun checkReturnExpression(
        expression: CfirReturnExpression,
        isWeak: Boolean,
        allowReturn: Boolean,
    ): Boolean {
        if (!allowReturn) {
            reportExpectExpression(expression, isWeak)
            return false
        }
        return checkExpression(expression.result, isWeak, allowReturn)
    }

    /**
     * 检查 if 表达式。
     */
    private fun checkIfExpression(
        expression: CfirIfExpression,
        isWeak: Boolean,
        allowReturn: Boolean,
    ): Boolean {
        var result = checkExpression(expression.condition, isWeak, allowReturn)
        result = checkBlock(expression.thenBranch, isWeak, allowReturn) && result
        expression.elseBranch?.let { result = checkExpression(it, isWeak, allowReturn) && result }
        return result
    }

    /**
     * 检查 match 表达式。
     */
    private fun checkMatchExpression(
        expression: CfirMatchExpression,
        isWeak: Boolean,
        allowReturn: Boolean,
    ): Boolean {
        var result = true
        expression.subject?.let { result = checkExpression(it, isWeak, allowReturn) && result }
        for (branch in expression.branches) {
            branch.guard?.let { result = checkExpression(it, isWeak, allowReturn) && result }
            result = checkBlock(branch.body, isWeak, allowReturn) && result
        }
        return result
    }

    /**
     * 检查 try 表达式。
     */
    private fun checkTryExpression(
        expression: CfirTryExpression,
        isWeak: Boolean,
        allowReturn: Boolean,
    ): Boolean {
        if (expression.resources.isNotEmpty()) {
            reportExpectExpression(expression, isWeak)
            return false
        }

        var result = checkBlock(expression.tryBlock, isWeak, allowReturn)
        for (handler in expression.handlers) {
            result = checkBlock(handler.body, isWeak, allowReturn) && result
        }
        for (catchClause in expression.catches) {
            result = checkBlock(catchClause.body, isWeak, allowReturn) && result
        }
        expression.finallyBlock?.let { result = checkBlock(it, isWeak, allowReturn) && result }
        return result
    }

    /**
     * 检查函数调用表达式。
     */
    private fun checkFunctionCall(
        expression: CfirFunctionCall,
        isWeak: Boolean,
        allowReturn: Boolean,
    ): Boolean {
        if (expression.isStringBinaryOperatorCall()) {
            var result = expression.explicitReceiver?.let { checkExpression(it, isWeak, allowReturn) } ?: true
            result = checkExpressions(expression.argumentList.arguments, isWeak, allowReturn) && result
            return result
        }
        if (expression.resolvedSymbolOrNull()?.isBound != true) {
            expression.explicitReceiver?.let { checkExpression(it, isWeak, allowReturn) }
            expression.dispatchReceiver?.let { checkExpression(it, isWeak, allowReturn) }
            return false
        }
        if (!checkQualifiedAccess(expression, isWeak)) return false
        return checkExpressions(expression.argumentList.arguments, isWeak, allowReturn)
    }

    /**
     * 检查 qualified access 是否引用 const 允许的符号。
     */
    private fun checkQualifiedAccess(
        expression: CfirQualifiedAccessExpression,
        isWeak: Boolean,
    ): Boolean {
        // 解析错误已经由引用诊断负责，常量求值不能基于错误引用继续派生 EXPECT_CONST。
        if (expression.calleeReference is CfirDiagnosticHolder) return false
        val target = expression.resolvedSymbolOrNull() ?: return false
        if (!target.isBound) return false

        val receiver = expression.explicitReceiver ?: expression.dispatchReceiver
        if (receiver != null) {
            if (isStaticConstAccess(receiver, target, expression.explicitReceiver == null)) return true

            if (!checkReceiverForMemberAccess(receiver, isWeak)) {
                if (receiver is CfirThisReceiverExpression || receiver is CfirSuperReceiverExpression) {
                    reportExpectExpression(expression.nonConstReceiverDiagnosticExpression(receiver), isWeak)
                }
                return false
            }
            if (target.isConstMemberOnConstReceiver()) {
                return true
            }
            reportExpectExpression(expression, isWeak)
            return false
        }

        if (target.requiresConstReceiver() && !thisIsConst) {
            reportExpectExpression(expression, isWeak)
            return false
        }

        if (target.isConstReference()) return true
        if (target.isMemberFieldSymbol() && thisIsConst) return true
        if (isWeak && target.isWeakConstSymbol()) return true

        reportExpectExpression(expression, isWeak)
        return false
    }

    /**
     * 检查成员访问接收者是否满足 const 要求。
     */
    private fun checkReceiverForMemberAccess(
        receiver: CfirExpression,
        isWeak: Boolean,
    ): Boolean {
        if (receiver is CfirThisReceiverExpression || receiver is CfirSuperReceiverExpression) {
            return thisIsConst
        }
        return checkExpression(receiver, isWeak)
    }

    /**
     * 取得非 const receiver 诊断应使用的表达式节点。
     */
    private fun CfirQualifiedAccessExpression.nonConstReceiverDiagnosticExpression(
        receiver: CfirExpression,
    ): CfirExpression {
        if (receiver is CfirThisReceiverExpression && receiver.calleeReference.isImplicit) return this
        return receiver.takeIf { it.source != null } ?: this
    }

    /**
     * 检查下标表达式。
     */
    private fun checkSubscriptExpression(
        expression: CfirSubscriptExpression,
        isWeak: Boolean,
        allowReturn: Boolean,
    ): Boolean {
        val receiverType = expression.receiver.coneTypeOrNull
        if (!receiverType.isTupleOrVArray()) {
            reportExpectExpression(expression, isWeak)
            return false
        }

        var result = checkExpression(expression.receiver, isWeak, allowReturn)
        for (index in expression.indices) {
            result = checkExpression(index, isWeak, allowReturn) && result
        }
        return result
    }

    /**
     * 检查赋值表达式。
     */
    private fun checkAssignment(
        expression: CfirAssignment,
        isWeak: Boolean,
        allowReturn: Boolean,
    ): Boolean {
        if (assignmentTargetDiagnosticOwns(expression)) {
            return false
        }

        val tupleTarget = expression.lValue as? CfirTupleLiteral
        if (tupleTarget != null) {
            /*
             * 官方把多重赋值脱糖为「临时绑定 + 逐元素单赋值」后按块做常量检查
             * （`ConstEvaluationChecker.cpp:527` 的 `CheckDesugaredMultipleAssignment`）：
             * 右值只检查一次（对应临时绑定的初始化器），每个叶子目标按单赋值目标规则检查。
             */
            var result = checkExpression(expression.rValue, isWeak, allowReturn = false)
            multipleAssignmentTargetLeaves(tupleTarget).forEach { leaf ->
                if (!checkAssignmentTargetLeaf(leaf, isWeak)) result = false
            }
            return result
        }

        val target = expression.lValue.resolvedSymbolOrNull()
        if (inConstInit && target?.isMemberFieldSymbol() == true) {
            return checkExpression(expression.rValue, isWeak, allowReturn)
        }

        checkMutatingTargetAccess(expression.lValue, isWeak, allowReturn)?.let { isConstTargetAccess ->
            if (!isConstTargetAccess) return false
        }
        reportExpectExpression(expression, isWeak)
        return false
    }

    /**
     * 按叶子展开多重赋值目标；丢弃占位 `_` 没有可解析目标，不参与常量检查。
     */
    private fun multipleAssignmentTargetLeaves(target: CfirTupleLiteral): List<CfirExpression> =
        target.elements.flatMap { element ->
            when {
                element is CfirTupleLiteral -> multipleAssignmentTargetLeaves(element)
                element.isWildcardDiscardTarget() -> emptyList()
                else -> listOf(element)
            }
        }

    /**
     * 检查单个叶子目标的常量可写性，规则与单目标赋值一致。
     */
    private fun checkAssignmentTargetLeaf(leaf: CfirExpression, isWeak: Boolean): Boolean {
        val target = leaf.resolvedSymbolOrNull()
        if (inConstInit && target?.isMemberFieldSymbol() == true) {
            return true
        }

        checkMutatingTargetAccess(leaf, isWeak, allowReturn = false)?.let { isConstTargetAccess ->
            if (!isConstTargetAccess) return false
        }
        reportExpectExpression(leaf, isWeak)
        return false
    }

    /** 判断多重赋值目标是否为丢弃占位 `_`。 */
    private fun CfirExpression.isWildcardDiscardTarget(): Boolean {
        val access = this as? CfirQualifiedAccessExpression ?: return false
        val reference = access.calleeReference as? CfirNamedReference ?: return false
        return reference.name.asString() == "_"
    }

    /**
     * 判断赋值目标是否已由赋值合法性检查器拥有诊断。
     */
    private fun assignmentTargetDiagnosticOwns(expression: CfirAssignment): Boolean {
        val access = expression.lValue as? CfirQualifiedAccessExpression ?: return false
        val assignmentTarget = context(context) {
            CfirMutationTargetClassifier.classifyAssignment(access, expression)
        }
        return when (assignmentTarget) {
            is CfirMutationTargetClassifier.MutationTarget.CommonImmutableFieldInConstructor,
            is CfirMutationTargetClassifier.MutationTarget.ImmutableValue,
            is CfirMutationTargetClassifier.MutationTarget.NonAssignableName,
                -> true

            CfirMutationTargetClassifier.MutationTarget.Assignable,
            null,
                -> false
        }
    }

    /**
     * 检查自增自减表达式。
     */
    private fun checkIncrementDecrementExpression(
        expression: CfirIncrementDecrementExpression,
        isWeak: Boolean,
    ): Boolean {
        val target = expression.expression.resolvedSymbolOrNull()
        if (inConstInit && target?.isMemberFieldSymbol() == true) {
            return true
        }

        checkMutatingTargetAccess(expression.expression, isWeak, allowReturn = false)?.let { isConstTargetAccess ->
            if (!isConstTargetAccess) return false
        }
        reportExpectExpression(expression, isWeak = true)
        return false
    }

    /**
     * 赋值、自增自减等修改表达式在官方前端会先按 desugared 访问链检查接收者。
     *
     * 当 `array[0]++` / `array[1] = a` 这类表达式的被修改对象本身不是 const 时，
     * 诊断归属在访问链的 receiver，而不是外层 mutation 节点。
     */
    private fun checkMutatingTargetAccess(
        expression: CfirExpression,
        isWeak: Boolean,
        allowReturn: Boolean,
    ): Boolean? = when (expression) {
        is CfirSubscriptExpression -> {
            var result = checkExpression(expression.receiver, isWeak, allowReturn)
            for (index in expression.indices) {
                result = checkExpression(index, isWeak, allowReturn) && result
            }
            result
        }

        is CfirQualifiedAccessExpression -> {
            val receiver = expression.explicitReceiver ?: expression.dispatchReceiver
            receiver?.let { checkReceiverForMemberAccess(it, isWeak) }
        }

        // 与 checkExpression 一致：包装节点逐个显式表态，不设兜底透传。
        is CfirNamedArgumentExpression -> checkMutatingTargetAccess(expression.expression, isWeak, allowReturn)
        is CfirInoutArgumentExpression -> checkMutatingTargetAccess(expression.expression, isWeak, allowReturn)

        // `a?.b = x` 的被修改对象位于短路链上，整体不是 const 表达式，
        // 诊断锚点保持在整条链，不下探到链内接收者。
        is CfirOptionalChainExpression,
        is CfirOptionalExpression -> {
            reportExpectExpression(expression, isWeak)
            false
        }

        is CfirTypeOperator -> checkMutatingTargetAccess(expression.argument, isWeak, allowReturn)
        is CfirTypeConversion -> checkMutatingTargetAccess(expression.argument, isWeak, allowReturn)
        else -> null
    }

    /**
     * 检查 block 中的所有语句。
     */
    private fun checkBlock(
        block: CfirBlock,
        isWeak: Boolean,
        allowReturn: Boolean,
    ): Boolean {
        var result = true
        for (statement in block.statements) {
            result = checkStatement(statement, isWeak, allowReturn) && result
        }
        return result
    }

    /**
     * 检查单条语句。
     */
    private fun checkStatement(
        statement: CfirStatement,
        isWeak: Boolean,
        allowReturn: Boolean,
    ): Boolean = when (statement) {
        is CfirVariable -> checkVariableDeclaration(statement)
        is CfirFunction -> checkFunctionBody(statement, requireConstDeclaration = true)
        is CfirExpression -> checkExpression(statement, isWeak, allowReturn)
        else -> true
    }

    /**
     * 检查 const 函数体内的局部变量声明。
     */
    private fun checkVariableDeclaration(variable: CfirVariable): Boolean {
        if (variable.isVar) {
            context(context) {
                reporter.reportOn(
                    source = variable.source,
                    factory = CfirErrors.CANNOT_DEFINE_VAR_IN_CONST_FUNCTION,
                )
            }
            addWeakVariable(variable)
            return false
        }

        addWeakVariable(variable)
        val initializer = variable.initializer ?: return true
        return checkExpression(initializer, isWeak = !variable.status.isConst, allowReturn = false)
    }

    /**
     * 检查表达式列表。
     */
    private fun checkExpressions(
        expressions: List<CfirExpression>,
        isWeak: Boolean,
        allowReturn: Boolean,
    ): Boolean {
        var result = true
        for (expression in expressions) {
            result = checkExpression(expression, isWeak, allowReturn) && result
        }
        return result
    }

    /**
     * 收集函数参数和函数体中 weak const 允许引用的符号。
     */
    private fun collectWeakSymbols(function: CfirFunction) {
        function.valueParameters.forEach { addWeakSymbol(it.symbol) }
        function.body?.statements?.forEach(::collectWeakSymbols)
    }

    /**
     * 收集语句中 weak const 允许引用的符号。
     */
    private fun collectWeakSymbols(statement: CfirStatement) {
        when (statement) {
            is CfirVariable -> addWeakVariable(statement)
            is CfirFunction -> {
                addWeakSymbol(statement.symbol)
                statement.body?.statements?.forEach(::collectWeakSymbols)
            }

            is CfirBlock -> statement.statements.forEach(::collectWeakSymbols)
            is CfirIfExpression -> {
                collectWeakSymbols(statement.thenBranch)
                (statement.elseBranch as? CfirStatement)?.let(::collectWeakSymbols)
            }

            is CfirMatchExpression -> statement.branches.forEach { branch ->
                branch.pattern.bindingVariables().forEach { addWeakSymbol(it.symbol) }
                collectWeakSymbols(branch.body)
            }

            is CfirTryExpression -> {
                collectWeakSymbols(statement.tryBlock)
                statement.handlers.forEach { collectWeakSymbols(it.body) }
                statement.catches.forEach { collectWeakSymbols(it.body) }
                statement.finallyBlock?.let(::collectWeakSymbols)
            }
        }
    }

    /**
     * 添加变量及其 pattern binding 变量到 weak const 符号集合。
     */
    private fun addWeakVariable(variable: CfirVariable) {
        addWeakSymbol(variable.symbol)
        if (variable is CfirPatternVariable) {
            variable.pattern.bindingVariables().forEach { addWeakSymbol(it.symbol) }
        }
    }

    /**
     * 添加单个符号到 weak const 符号集合。
     */
    private fun addWeakSymbol(symbol: CfirBasedSymbol<*>) {
        weakSymbols += symbol
        symbol.callableIdOrNull()?.let { weakSymbolIds += it }
    }

    /**
     * 为嵌套函数体创建新的 evaluator。
     */
    private fun childForFunctionBody(): CfirConstExpressionEvaluator =
        CfirConstExpressionEvaluator(
            context = context,
            reporter = reporter,
            owner = owner,
            thisIsConst = true,
            inConstInit = this.inConstInit,
            weakSymbols = weakSymbols.toMutableSet(),
        )

    /**
     * 报告函数必须为 const 的诊断。
     */
    private fun reportExpectFunction(function: CfirFunction) {
        context(context) {
            reporter.reportOn(
                source = function.expectConstFunctionSource(),
                factory = CfirErrors.EXPECT_CONST,
                a = "function",
            )
        }
    }

    /**
     * 报告表达式必须为 const 的诊断。
     */
    private fun reportExpectExpression(expression: CfirExpression, isWeak: Boolean) {
        context(context) {
            reporter.reportOn(
                source = expression.expectConstDiagnosticSource(),
                factory = CfirErrors.EXPECT_CONST,
                a = if (isWeak) "expression" else "expression guaranteed to be evaluated at compile time",
            )
        }
    }

    /**
     * 判断访问是否是 class/file receiver 上的 static const 成员访问。
     */
    private fun isStaticConstAccess(
        receiver: CfirExpression,
        target: CfirBasedSymbol<*>,
        isImplicitReceiver: Boolean,
    ): Boolean {
        // 裸名称的隐式 this 只承担成员发现，static const 的求值资格属于实际目标声明。
        // 显式运行时接收者仍必须经过原 receiver 检查，static 非 const 成员不取得该资格。
        val callable = target as? CfirCallableSymbol<*>
        if (isImplicitReceiver && callable?.cfir?.status?.let { it.isConst && it.isStatic } == true) return true
        val receiverSymbol = receiver.resolvedSymbolOrNull()
        if (receiverSymbol !is CfirClassLikeSymbol<*> && receiverSymbol !is CfirFileSymbol) return false
        if (target is CfirEnumConstructorSymbol) return true
        if (callable == null) return false
        return callable.cfir.status.isConst && callable.cfir.status.isStatic
    }

    /**
     * 判断符号是否是 const receiver 上可访问的 const 成员。
     */
    private fun CfirBasedSymbol<*>.isConstMemberOnConstReceiver(): Boolean = when (this) {
        is CfirEnumConstructorSymbol -> true
        is CfirVariableSymbol<*> -> !cfir.status.isStatic || cfir.status.isConst
        is CfirFunctionSymbol<*> -> !cfir.status.isStatic && cfir.status.isConst
        else -> false
    }

    /**
     * 判断符号自身是否是 const 引用。
     */
    private fun CfirBasedSymbol<*>.isConstReference(): Boolean = when (this) {
        is CfirEnumConstructorSymbol -> true
        is CfirCallableSymbol<*> -> cfir.status.isConst
        else -> false
    }

    /**
     * 判断符号是否是 owner 的实例字段。
     */
    private fun CfirBasedSymbol<*>.isMemberFieldSymbol(): Boolean =
        this in memberFieldSymbols || callableIdOrNull()?.let { it in memberFieldSymbolIds } == true

    /**
     * 判断符号是否是 owner 的实例成员。
     */
    private fun CfirBasedSymbol<*>.isOwnerInstanceMemberSymbol(): Boolean =
        this in instanceMemberSymbols || callableIdOrNull()?.let { it in instanceMemberSymbolIds } == true

    /**
     * 判断符号是否属于 weak const 允许引用集合。
     */
    private fun CfirBasedSymbol<*>.isWeakConstSymbol(): Boolean =
        this in weakSymbols || callableIdOrNull()?.let { it in weakSymbolIds } == true

    /**
     * 判断符号访问是否需要 const receiver。
     */
    private fun CfirBasedSymbol<*>.requiresConstReceiver(): Boolean {
        if (this is CfirConstructorSymbol || this is CfirEnumConstructorSymbol) return false
        if (isOwnerInstanceMemberSymbol()) return true
        val callable = this as? CfirCallableSymbol<*> ?: return false
        if (callable.cfir.status.isStatic) return false
        if (this !is CfirFieldVariableSymbol && this !is CfirPropertySymbol && this !is CfirFunctionSymbol<*>) {
            return false
        }
        return callable.cfir.dispatchReceiverType != null
    }
}

/**
 * 判断函数调用是否是 String 内建二元 operator 调用。
 */
private fun CfirFunctionCall.isStringBinaryOperatorCall(): Boolean {
    if (origin != CfirFunctionCallOrigin.Operator) return false
    val receiver = explicitReceiver ?: return false
    if (!receiver.coneTypeOrNull.isStdString()) return false
    if (argumentList.arguments.isEmpty()) return false
    val target = resolvedSymbolOrNull() as? CfirCallableSymbol<*> ?: return false
    return target.callableId.packageName == StdlibClassIds.String.packageFqName
}

/**
 * 取得函数级 EXPECT_CONST 诊断源码。
 */
private fun CfirFunction.expectConstFunctionSource(): AbstractCjSourceElement? =
    when (this) {
        is CfirNamedFunction -> functionNameDiagnosticSource()
        is CfirConstructor -> constructorNameDiagnosticSource()
        else -> source
    }

/**
 * 从 qualified access 解析目标符号。
 */
private fun CfirQualifiedAccessExpression.resolvedSymbolOrNull(): CfirBasedSymbol<*>? =
    when (val reference = calleeReference) {
        is CfirResolvedNamedReference -> reference.resolvedSymbol
        is CfirNamedReferenceWithCandidateBase -> reference.candidateSymbol
        else -> null
    }

/**
 * 从表达式解析目标符号。
 */
private fun CfirExpression.resolvedSymbolOrNull(): CfirBasedSymbol<*>? =
    (this as? CfirQualifiedAccessExpression)?.resolvedSymbolOrNull()

/**
 * 取得 EXPECT_CONST 诊断源码范围。
 */
private fun CfirExpression.expectConstDiagnosticSource(): AbstractCjSourceElement? {
    val access = this as? CfirQualifiedAccessExpression ?: return source
    val calleeSource = access.calleeReference.source ?: return source
    val receiverSource = access.explicitReceiver?.source ?: return calleeSource
    return CjOffsetsOnlySourceElement(
        startOffset = receiverSource.startOffset,
        endOffset = calleeSource.endOffset,
    )
}

/**
 * 读取符号的 callable id。
 */
private fun CfirBasedSymbol<*>.callableIdOrNull(): CallableId? =
    (this as? CfirCallableSymbol<*>)?.callableId

/**
 * 判断类型是否是 std.core.Array。
 *
 * varray 在 CFIR 中也可能表现为带元素类型的容器类型，但 const 规则需要把它与标准
 * Array 区分开，因此这里显式排除 ConeVArrayType。
 */
private fun ConeCangJieType?.isStdArray(): Boolean {
    if (this == null) return false
    if (this is ConeVArrayType) return false
    return classIdOrPrimitiveClassId == StdlibClassIds.Array
}

/**
 * 判断类型是否是 std.core.String。
 */
private fun ConeCangJieType?.isStdString(): Boolean {
    if (this == null) return false
    return classIdOrPrimitiveClassId == StdlibClassIds.String
}

/**
 * 判断类型是否是元组或 varray。
 *
 * 这两类复合值类型在 const 求值与成员访问规则中需要按容器值处理。
 */
private fun ConeCangJieType?.isTupleOrVArray(): Boolean {
    if (this == null) return false
    return this is ConeTupleType || this is ConeVArrayType
}
