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

import org.cangnova.cangjie.cfir.analysis.checkers.CfirExtendSemantics
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import org.cangnova.cangjie.cfir.analysis.checkers.declaredUpperBoundTypesInCurrentContext
import org.cangnova.cangjie.cfir.analysis.checkers.hasInvalidDeclaredUpperBoundsInCurrentContext
import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext
import org.cangnova.cangjie.cfir.analysis.checkers.context.findClosestDeclaration
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors
import org.cangnova.cangjie.cfir.calls.isResolvedTypeQualifier
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.CfirFieldVariable
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirProperty
import org.cangnova.cangjie.cfir.declarations.CfirPropertyAccessor
import org.cangnova.cangjie.cfir.declarations.CfirStruct
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticReporter
import org.cangnova.cangjie.cfir.diagnostics.reportOn
import org.cangnova.cangjie.cfir.expressions.*
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.references.CfirNamedReferenceWithCandidateBase
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.resolve.toSymbol
import org.cangnova.cangjie.cfir.scopes.CfirTypeScope
import org.cangnova.cangjie.cfir.scopes.impl.CfirClassMemberScopeKind
import org.cangnova.cangjie.cfir.scopes.impl.CfirClassSubstitutionScope
import org.cangnova.cangjie.cfir.session.directSupertypeProviderOrNull
import org.cangnova.cangjie.cfir.session.extendProvider
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.symbols.CfirClassDeclarationSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassSymbol
import org.cangnova.cangjie.cfir.symbols.CfirExtendSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFieldVariableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirInterfaceSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertyAccessorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertySymbol
import org.cangnova.cangjie.cfir.symbols.CfirStructSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeParameterSymbol
import org.cangnova.cangjie.cfir.symbols.CfirVariableSymbol
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterType
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.ConeStructType
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CjNodeTypes
import org.cangnova.cangjie.psi.CjParenthesizedExpression
import org.cangnova.cangjie.source.CjLightSourceElement
import org.cangnova.cangjie.source.CjPsiSourceElement
import org.cangnova.cangjie.source.CjSourceElement
import org.cangnova.cangjie.source.toCjLightSourceElement
import org.cangnova.cangjie.source.toCjPsiSourceElement
import org.cangnova.cangjie.cfir.session.cangjieScopeProvider

/**
 * 对齐官方 `mut/immutable` 核心语义的第一步：
 * 在 struct 的非 mut 成员函数中，`this` 视角下的可变操作必须被拦截。
 *
 * 这一批先只处理最稳定的两类行为：
 * 1. 赋值到当前实例字段；
 * 2. 调用当前实例上的 mut 成员函数。
 */
object CfirImmutableFunctionCannotModifyFieldChecker : CfirAssignmentChecker(MppCheckerKind.Common) {
    /**
     * 检查不可变 struct 成员函数中是否写入当前实例的可变字段，或通过属性 setter
     * 访问可变属性。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirAssignment) {
        val mutationContext = context.currentImmutableStructMutationContext() ?: return

        val lValue = expression.lValue as? CfirQualifiedAccessExpression ?: return
        val property = lValue.resolvedPropertySymbolOrNull()
            ?.takeIf { it.isBound }
            ?.cfir as? CfirProperty
        if (property != null && property.status.isMut && !property.status.isStatic) {
            val currentFunction = mutationContext.outerFunction ?: return
            val currentFunctionName = when (currentFunction) {
                is CfirPropertyAccessor -> Name.identifier(if (currentFunction.isGetter) "get" else "set")
                is CfirNamedFunction -> currentFunction.name
                else -> return
            }
            reporter.reportOn(
                source = expression.source ?: lValue.source,
                factory = CfirErrors.IMMUTABLE_FUNCTION_CANNOT_ACCESS_MUTABLE_FUNCTION,
                a = currentFunctionName,
                b = Name.identifier("set"),
            )
            return
        }
        val root = lValue.currentStructMutationRoot(mutationContext.owner) ?: return

        reporter.reportOn(
            source = root.access.calleeReference.source ?: root.access.source ?: expression.source,
            factory = CfirErrors.CANNOT_MODIFY_VAR,
            a = root.field.name,
        )
    }
}

/**
 * 不可变 struct/interface 成员函数中禁止调用当前实例的 mut 成员函数。
 */
object CfirImmutableFunctionCannotAccessMutableFunctionChecker : CfirFunctionCallChecker(MppCheckerKind.Common) {
    /**
     * 检查当前实例接收者上的 mut 函数调用。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirFunctionCall) {
        val targetSymbol = expression.resolvedFunctionSymbolOrNull() ?: return
        val targetFunction = targetSymbol.takeIf { it.isBound }?.cfir as? CfirNamedFunction ?: return
        if (!targetFunction.status.isMut || targetFunction.status.isConst) return

        if (expression.isCurrentStructReceiverAccess()) {
            val currentFunction = context.currentImmutableStructFunction() ?: return
            reporter.reportOn(
                source = expression.calleeReference.source ?: expression.source,
                factory = CfirErrors.IMMUTABLE_FUNCTION_CANNOT_ACCESS_MUTABLE_FUNCTION,
                a = currentFunction.name,
                b = targetFunction.name,
            )
            return
        }

        val mutationContext = context.currentImmutableStructMutationContext() ?: return
        val receiver = expression.explicitReceiver ?: expression.dispatchReceiver ?: return
        val root = receiver.currentStructMutationRoot(mutationContext.owner) ?: return
        reporter.reportOn(
            source = root.access.calleeReference.source ?: root.access.source ?: receiver.source,
            factory = CfirErrors.CANNOT_MODIFY_VAR,
            a = root.field.name,
        )
    }
}

/**
 * 检查值类型构造器及可继承 class 构造器中的嵌套函数是否捕获当前实例字段，
 * 同时检查 struct mut 成员函数的实例字段捕获。
 *
 * 官方把这类引用从普通不可变函数修改规则中分离：构造器使用
 * `ILLEGAL_CAPTURE_THIS`，mut 函数使用 `CAPTURE_THIS_OR_INSTANCE_FIELD_IN_FUNC`。
 */
object CfirInstanceFieldCaptureChecker : CfirQualifiedAccessChecker(MppCheckerKind.Common) {
    /** 对当前实例字段的嵌套捕获报告专用诊断。 */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirQualifiedAccessExpression) {
        if (!expression.isCurrentStructReceiverAccess()) return
        val field = expression.resolvedFieldSymbolOrNull()
            ?.takeIf { it.isBound }
            ?.cfir as? CfirFieldVariable ?: return
        // static 字段属于类型存储，不通过当前 struct 实例捕获；其访问合法性由
        // static/global 初始化与访问 checker 负责。不能把无显式 receiver 的静态
        // 名称误判成隐式 this 字段，否则构造器中的合法 lambda/local function 会
        // 被错误报告为 ILLEGAL_CAPTURE_THIS。
        if (field.status.isStatic) return
        val captureContext = context.currentInstanceFieldCaptureContext(field) ?: return
        // `ILLEGAL_CAPTURE_THIS` 归属于被捕获的 this，而不是字段 selector；隐式
        // receiver 没有独立源码节点时才回到字段引用本身（struct mut 语义）。
        // 捕获诊断覆盖完整的 `this` token，和 IDE 诊断范围策略一致。
        val thisSource = (expression.explicitReceiver as? CfirThisReceiverExpression)?.source
        val fieldSource = expression.calleeReference.source ?: expression.source

        when (val outerFunction = captureContext.outerFunction) {
            is CfirConstructor -> {
                val captureOwner = captureContext.owner
                val description = when {
                    captureOwner is CfirStruct -> "struct"
                    captureOwner is CfirClass && captureOwner.status.isOpen -> "open class"
                    captureOwner is CfirClass && captureOwner.status.isAbstract -> "abstract class"
                    else -> return
                }
                reporter.reportOn(
                    source = thisSource ?: fieldSource,
                    factory = CfirErrors.ILLEGAL_CAPTURE_THIS,
                    a = description,
                )
            }

            is CfirNamedFunction -> if (outerFunction.status.isMut) {
                reporter.reportOn(
                    source = thisSource ?: fieldSource,
                    factory = CfirErrors.CAPTURE_THIS_OR_INSTANCE_FIELD_IN_FUNC,
                    a = field.name,
                    b = "mutable function '${outerFunction.name.asString()}'",
                )
            }

            else -> Unit
        }
    }
}

/**
 * 不可变 struct 值禁止调用 mut 成员函数。
 *
 * 对齐官方 `TypeCheckAccess::CheckLetInstanceAccessMutableFunc`：`let`/`const`
 * 的 struct 值、属性值以及非 class-like 的临时值，不能作为 mut 函数调用的接收者。
 */
object CfirImmutableValueCannotAccessMutableFunctionChecker : CfirFunctionCallChecker(MppCheckerKind.Common) {
    /**
     * 检查不可变 struct 值作为接收者调用 mut 成员函数的场景。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirFunctionCall) {
        val receiver = expression.explicitReceiver ?: return
        val targetFunction = expression.resolvedOrDeclaredUpperBoundMutFunctionOrNull() ?: return
        if (!targetFunction.status.isMut || targetFunction.status.isConst) return
        // 官方 `CheckLetInstanceAccessMutableFunc` 由两个条件共同决定：
        // 1. 整体门槛：仅当接收者静态类型是 struct（`MaybeStruct(baseExpr->ty)`）时才运行，
        //    interface / class 接收者被整体跳过 —— record_mut_ok_7.cj（interface 接收者）不报；
        // 2. 触发条件：接收者本身是不可变值（`let` / 属性），可变 `var` 接收者调用 mut 函数合法
        //    —— record_mut_ok_1.cj / record_mut_ok_2.cj（`var obj = R1(); obj.foo2()`）不报。
        if (!receiver.isStructReceiverType()) return
        if (!receiver.isImmutableStructValueForMutableFunctionAccess()) return

        reporter.reportOn(
            // 显式不可变值访问 mut 函数时，官方以 member access 的 baseExpr 作为主诊断范围；
            // 函数名属于附加语义信息，不能替代接收者的错误位置。
            source = receiver.source?.includingEnclosingParentheses() ?: expression.source,
            factory = CfirErrors.IMMUTABLE_FUNCTION_CANNOT_ACCESS_MUTABLE_FUNCTION,
            a = receiver.diagnosticNameOr(targetFunction.name),
            b = targetFunction.name,
        )
    }
}

/**
 * 不可变（非 `mut`）成员函数中，以 bare 名字（隐式 `this`）引用一个 `mut` 成员函数时，
 * 报告 [CfirErrors.IMMUTABLE_FUNCTION_CANNOT_ACCESS_MUTABLE_FUNCTION]。
 *
 * 调用形式（`foo()`）由 [CfirImmutableFunctionCannotAccessMutableFunctionChecker] 处理；本检查只覆盖
 * 非调用的取值形式（`return foo`、`let a = cc`），这些形式此前错误落入 `USE_MUTABLE_FUNC_ALONE`
 * （显式 struct 接收者的取值形式），而 interface / struct 语境下 bare 名字都应命中本规则（见 §1 证据）。
 */
object CfirImmutableFunctionBareReferenceChecker : CfirQualifiedAccessChecker(MppCheckerKind.Common) {
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirQualifiedAccessExpression) {
        // 仅处理隐式 `this` 的 bare 名字引用：显式接收者由 USE_MUTABLE / 其它规则管辖，
        // 且调用形式由 CfirImmutableFunctionCannotAccessMutableFunctionChecker 处理。
        if (expression is CfirFunctionCall) return
        if (expression.explicitReceiver != null) return

        val targetFunction = expression.resolvedFunctionSymbolOrNull()
            ?.takeIf { it.isBound }
            ?.cfir as? CfirNamedFunction ?: return
        if (!targetFunction.status.isMut || targetFunction.status.isConst) return

        val currentFunction = context.currentImmutableStructFunction() ?: return
        reporter.reportOn(
            source = expression.calleeReference.source ?: expression.source,
            factory = CfirErrors.IMMUTABLE_FUNCTION_CANNOT_ACCESS_MUTABLE_FUNCTION,
            a = currentFunction.name,
            b = targetFunction.name,
        )
    }
}

/**
 * 将显式 receiver 的源码范围扩展到直接包围它的分组括号。
 *
 * raw CFIR 为了保持语义节点统一会剥离 `CjParenthesizedExpression`，但
 * `IMMUTABLE_FUNCTION_CANNOT_ACCESS_MUTABLE_FUNCTION` 的相关表达式范围仍应覆盖
 * 用户实际写出的完整 receiver；PSI 与 LightTree 必须在各自的源树上保持同一规则。
 */
private fun CjSourceElement.includingEnclosingParentheses(): CjSourceElement = when (this) {
    is CjPsiSourceElement -> {
        var enclosing = psi
        var parent = enclosing.parent
        while (parent is CjParenthesizedExpression) {
            enclosing = parent
            parent = enclosing.parent
        }
        if (enclosing === psi) this else enclosing.toCjPsiSourceElement(kind)
    }

    is CjLightSourceElement -> {
        var enclosing = lighterASTNode
        var parent = treeStructure.getParent(enclosing)
        while (parent?.tokenType == CjNodeTypes.PARENTHESIZED) {
            enclosing = parent
            parent = treeStructure.getParent(enclosing)
        }
        if (enclosing === lighterASTNode) {
            this
        } else {
            enclosing.toCjLightSourceElement(
                tree = treeStructure,
                kind = kind,
                startOffset = treeStructure.getStartOffset(enclosing),
                endOffset = treeStructure.getEndOffset(enclosing),
            )
        }
    }

    else -> this
}

/**
 * 查找当前所在的不可变值类型成员函数。
 *
 * 当前函数必须位于 struct 或 interface 中且自身没有 `mut` 标记。
 */
private fun CheckerContext.currentImmutableStructFunction(): CfirNamedFunction? {
    val ownerIndex = containingDeclarations.indexOfLast { symbol ->
        symbol is CfirStructSymbol || symbol is CfirInterfaceSymbol || symbol is CfirExtendSymbol
    }
    if (ownerIndex < 0) return null
    val function = containingDeclarations
        .drop(ownerIndex + 1)
        .filterIsInstance<CfirNamedFunctionSymbol>()
        .firstOrNull()
        ?.cfir ?: return null
    return function.takeUnless { it.status.isMut }
}

/** 当前 struct owner 及其最外层成员函数语境。 */
private data class StructMutationContext(
    val owner: CfirStruct,
    val outerFunction: CfirFunction?,
)

/** 当前实例字段在值类型访问链中的根节点。 */
private data class StructMutationRoot(
    val field: CfirFieldVariable,
    val access: CfirQualifiedAccessExpression,
)

/** struct 嵌套函数捕获检查所需的最外层成员函数。 */
private data class StructCaptureContext(
    val owner: CfirClassDeclaration,
    val outerFunction: CfirFunction,
)

/**
 * 解析当前声明栈对应的 struct owner；extend 成员通过 extend 目标恢复真实 struct。
 */
private fun CheckerContext.currentStructOwnerAndIndex(): Pair<CfirStruct, Int>? {
    for (index in containingDeclarations.indices.reversed()) {
        when (val symbol = containingDeclarations[index]) {
            is CfirStructSymbol -> return symbol.cfir to index
            is CfirExtendSymbol -> {
                val target = CfirExtendSemantics.targetDeclaration(this, symbol.cfir) as? CfirStruct ?: continue
                return target to index
            }

            else -> Unit
        }
    }
    return null
}

/**
 * 返回当前不可变 struct 成员的修改语境。
 *
 * 判断使用 owner 之后的第一个函数声明，等价于官方的最外层函数：嵌套函数不能把
 * 构造器、mut 成员或 static 成员伪装成普通不可变实例函数；字段初始化 lambda 则仍属于
 * 不可变语境。属性访问器的 static 性属于所属属性，不能依赖 accessor 自身未继承的 status。
 */
private fun CheckerContext.currentImmutableStructMutationContext(): StructMutationContext? {
    val (owner, ownerIndex) = currentStructOwnerAndIndex() ?: return null
    val outerFunction = containingDeclarations
        .drop(ownerIndex + 1)
        .filterIsInstance<CfirFunctionSymbol<*>>()
        .firstOrNull()
        ?.cfir
    if (outerFunction is CfirConstructor || outerFunction?.isMutStructMemberContext() == true) return null
    if (outerFunction?.isStaticStructMemberContext() == true) return null
    return StructMutationContext(owner, outerFunction)
}

/**
 * 判断函数语境是否属于 static 成员。
 *
 * 普通函数直接读取自身 status；getter/setter 则统一读取所属属性的 static 契约，因为访问器
 * 的 resolved status 当前只继承属性的可见性和模态，不继承 static 标记。
 */
private fun CfirFunction.isStaticStructMemberContext(): Boolean =
    status.isStatic || this is CfirPropertyAccessor && propertySymbol.cfir.status.isStatic

/**
 * 判断函数语境是否具备 struct 可变语义。
 *
 * 普通函数直接读取自身 `mut` 标记；属性访问器按访问器种类判定，而不是读取所属属性的 `mut`：
 * 官方在 `DeclAttributeChecker::CheckStructAttribute` 中为 struct 非 static 属性的 setter 统一
 * 打开 `Attribute::MUT`，并在 getter 上显式关闭该属性，因此 setter 天然具备可变语义，getter 不具备，
 * 与属性自身是否书写 `mut` 无关。struct/extend-of-struct 的判定入口已在调用方收敛。
 */
internal fun CfirFunction.isMutStructMemberContext(): Boolean =
    status.isMut || this is CfirPropertyAccessor && !isGetter

/**
 * 判断字段引用是否位于构造器或 mut 函数的嵌套函数中。
 */
private fun CheckerContext.currentInstanceFieldCaptureContext(field: CfirFieldVariable): StructCaptureContext? {
    val (owner, ownerIndex) = currentInstanceFieldCaptureOwnerAndIndex() ?: return null
    if (field.status.isStatic) return null
    if (owner.declarations.filterIsInstance<CfirFieldVariable>().none { it.symbol == field.symbol }) return null
    val functions = containingDeclarations
        .drop(ownerIndex + 1)
        .filterIsInstance<CfirFunctionSymbol<*>>()
        .map { it.cfir }
    if (functions.size < 2) return null
    val outerFunction = functions.first()
    when {
        outerFunction is CfirConstructor -> {
            val inheritableClass = owner is CfirClass && (owner.status.isOpen || owner.status.isAbstract)
            if (owner !is CfirStruct && !inheritableClass) return null
        }

        owner is CfirStruct && outerFunction.isMutStructMemberContext() -> Unit
        else -> return null
    }
    return StructCaptureContext(owner, outerFunction)
}

/**
 * 解析构造器/嵌套函数捕获所对应的实例 owner。
 *
 * 捕获规则需要同时保留 struct 与 class 的声明身份：struct 构造器始终禁止捕获，
 * class 只有 open/abstract 构造器禁止捕获；普通 final class 的构造器捕获仍然合法。
 */
private fun CheckerContext.currentInstanceFieldCaptureOwnerAndIndex(): Pair<CfirClassDeclaration, Int>? {
    for (index in containingDeclarations.indices.reversed()) {
        when (val symbol = containingDeclarations[index]) {
            is CfirStructSymbol -> return symbol.cfir to index
            is CfirExtendSymbol -> {
                // extend-of-struct 成员体内的字段捕获与 struct 成员体等价：把 owner 还原为
                // extend 目标 struct，否则 extend 声明本身不是 CfirStructSymbol/CfirClassSymbol，
                // 会导致 record_extend_mut_invalid_3.cj 的 `this.i` / 裸 `i` 捕获漏报。
                val target = CfirExtendSemantics.targetDeclaration(this, symbol.cfir) as? CfirStruct ?: continue
                return target to index
            }

            is CfirClassSymbol -> return symbol.cfir to index
            else -> Unit
        }
    }
    return null
}

/**
 * 沿 qualified-access 的值类型接收者链查找当前 struct 的根字段。
 *
 * class/interface/Array 等引用类型在官方实现中会截断修改传播；只有 struct 值链继续向根部追溯。
 */
context(context: CheckerContext)
private fun CfirExpression.currentStructMutationRoot(owner: CfirStruct): StructMutationRoot? {
    val ownerFieldSymbols = owner.declarations
        .filterIsInstance<CfirFieldVariable>()
        .filterNot { field -> field.status.isStatic }
        .mapTo(linkedSetOf()) { field -> field.symbol }
    var current: CfirExpression = this

    while (current is CfirQualifiedAccessExpression) {
        val field = current.resolvedFieldSymbolOrNull()
            ?.takeIf { it.isBound }
            ?.cfir as? CfirFieldVariable
        if (field != null && !field.status.isStatic && field.symbol in ownerFieldSymbols) {
            return StructMutationRoot(field, current)
        }

        val receiver = current.explicitReceiver ?: current.dispatchReceiver ?: return null
        val receiverType = receiver.coneTypeOrNull?.fullyExpandedType(context.session)
        if (receiverType is ConeClassLikeType) return null
        current = receiver
    }
    return null
}

/**
 * 判断 qualified access 是否访问当前 struct 实例。
 */
private fun CfirQualifiedAccessExpression.isCurrentStructReceiverAccess(): Boolean {
    return explicitReceiver == null || explicitReceiver is CfirThisReceiverExpression
}

/**
 * 从 qualified access 中解析字段符号。
 */
private fun CfirQualifiedAccessExpression.resolvedFieldSymbolOrNull(): CfirFieldVariableSymbol? {
    return when (val reference = calleeReference) {
        is CfirResolvedNamedReference -> reference.resolvedSymbol as? CfirFieldVariableSymbol
        is CfirNamedReferenceWithCandidateBase -> reference.candidateSymbol as? CfirFieldVariableSymbol
        else -> null
    }
}

/**
 * 从 qualified access 中解析目标函数符号。
 */
private fun CfirQualifiedAccessExpression.resolvedFunctionSymbolOrNull(): CfirFunctionSymbol<*>? {
    return when (val reference = calleeReference) {
        is CfirResolvedNamedReference -> reference.resolvedSymbol as? CfirFunctionSymbol<*>
        is CfirNamedReferenceWithCandidateBase -> reference.candidateSymbol as? CfirFunctionSymbol<*>
        else -> null
    }
}

/**
 * 从 qualified access 中解析变量或属性符号。
 */
private fun CfirQualifiedAccessExpression.resolvedVariableOrPropertySymbolOrNull(): org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol<*>? {
    return when (val reference = calleeReference) {
        is CfirResolvedNamedReference -> reference.resolvedSymbol
        is CfirNamedReferenceWithCandidateBase -> reference.candidateSymbol
        else -> null
    }
}

/** 从 qualified access 解析属性本体；赋值解析可能直接保留 property 或 setter symbol。 */
private fun CfirQualifiedAccessExpression.resolvedPropertySymbolOrNull(): CfirPropertySymbol? {
    return when (val symbol = resolvedVariableOrPropertySymbolOrNull()) {
        is CfirPropertySymbol -> symbol
        is CfirPropertyAccessorSymbol -> symbol.propertySymbol
        else -> null
    }
}

/**
 * 判断表达式是否表示不可变 struct 值访问。
 *
 * `this`/`super` 不视为不可变值；变量、属性和临时值按类型及声明可变性递归判断。
 */
context(context: CheckerContext)
internal fun CfirExpression.isImmutableStructValueAccess(): Boolean {
    if (this is CfirThisReceiverExpression || this is CfirSuperReceiverExpression) return false
    if (isResolvedTypeQualifier(context.session)) return false
    if (!coneTypeOrNull.mayBeStructValueTypeInCurrentContext()) return false

    val access = this as? CfirQualifiedAccessExpression ?: return true
    val symbol = access.resolvedVariableOrPropertySymbolOrNull()
    val receiver = access.explicitReceiver ?: access.dispatchReceiver
    return when (symbol) {
        is CfirVariableSymbol<*> -> {
            val variable = symbol.takeIf { it.isBound }?.cfir ?: return true
            if (!variable.isVar) return true
            receiver?.isImmutableStructValueAccess() == true
        }

        // 属性读取产生的是值结果；即使属性本身有 mut setter，读取出的 struct
        // 仍不能作为值类型成员修改的可变接收者。属性赋值契约由赋值 checker 单独判定。
        is CfirPropertySymbol -> true
        else -> true
    }
}

/**
 * 按官方 CheckLetInstanceAccessMutableFunc 判定 mut 成员函数的接收者。
 *
 * 该规则与赋值左值规则不同：属性读取出的 struct 值即使声明了 mut setter，
 * 仍不是可以承载 mut 成员函数调用的可变值；而赋值检查仍需依据 setter 契约
 * 判断属性是否可写。因此这里保持独立语义入口，避免两个 checker 互相污染。
 */
context(context: CheckerContext)
private fun CfirExpression.isImmutableStructValueForMutableFunctionAccess(): Boolean {
    if (this is CfirThisReceiverExpression || this is CfirSuperReceiverExpression) return false
    if (isResolvedTypeQualifier(context.session)) return false
    if (!coneTypeOrNull.mayBeStructValueTypeInCurrentContext()) return false

    val access = this as? CfirQualifiedAccessExpression ?: return true
    val symbol = access.resolvedVariableOrPropertySymbolOrNull()
    val receiver = access.explicitReceiver ?: access.dispatchReceiver
    return when (symbol) {
        is CfirVariableSymbol<*> -> {
            val variable = symbol.takeIf { it.isBound }?.cfir ?: return true
            if (!variable.isVar) true else receiver?.isImmutableStructValueForMutableFunctionAccess() == true
        }

        is CfirPropertySymbol -> true
        else -> true
    }
}

/**
 * 判断表达式是否表示 struct 值类型的接收者。
 *
 * 与 [isImmutableStructValueForMutableFunctionAccess] 的关键区别：这里**排除 interface /
 * class 等引用类型**。官方 `CheckLetInstanceAccessMutableFunc` 仅在 `MaybeStruct(baseExpr->ty)`
 * 成立时才对显式接收者上的 `mut` 函数访问做检查，interface 接收者会被整体跳过（见 §3 证据）。
 *
 * 允许两类 struct 接收者：
 * 1. 直接的 [ConeStructType]；
 * 2. 类型参数且其（合法或非法声明）上界中存在 struct（如 `T <: R1`）。
 */
context(context: CheckerContext)
internal fun CfirExpression.isStructReceiverType(): Boolean {
    if (this is CfirThisReceiverExpression) {
        val memberFunction = context.findClosestDeclaration<CfirNamedFunction>() ?: return false
        val dispatchReceiverType = memberFunction.dispatchReceiverType ?: return false
        return dispatchReceiverType.isStructReceiverType()
    }
    if (this is CfirSuperReceiverExpression) return false
    if (isResolvedTypeQualifier(context.session)) return false
    val type = coneTypeOrNull ?: return false
    return type.isStructReceiverType()
}

/**
 * 类型层面的 struct 接收者判定（供 [CfirExpression.isStructReceiverType] 与类型参数上界递归复用）。
 */
context(context: CheckerContext)
internal fun ConeCangJieType.isStructReceiverType(): Boolean = when (this) {
    is ConeStructType -> true
    is ConeTypeParameterType -> {
        val typeParameter = lookupTag.typeParameterSymbol
        when {
            mayBeStructValueType() -> true
            !typeParameter.cfir.hasInvalidDeclaredUpperBoundsInCurrentContext() -> false
            else -> typeParameter.cfir.declaredUpperBoundTypesInCurrentContext()
                .any { it.isStructReceiverType() }
        }
    }
    else -> false
}

/**
 * 取得不可变值诊断中用于展示的接收者名称。
 */
private fun CfirExpression.diagnosticNameOr(defaultName: Name): Name {
    val access = this as? CfirQualifiedAccessExpression ?: return defaultName
    return when (val symbol = access.resolvedVariableOrPropertySymbolOrNull()) {
        is CfirVariableSymbol<*> -> symbol.name
        is CfirPropertySymbol -> (symbol.takeIf { it.isBound }?.cfir as? CfirProperty)?.name ?: symbol.name
        else -> defaultName
    }
}

/**
 * 返回已解析函数；若普通解析因非法声明上界中断，则按官方错误恢复语义从声明上界查询 mut 函数。
 */
context(context: CheckerContext)
internal fun CfirQualifiedAccessExpression.resolvedOrDeclaredUpperBoundMutFunctionOrNull(): CfirNamedFunction? {
    resolvedFunctionSymbolOrNull()
        ?.takeIf { it.isBound }
        ?.cfir
        ?.let { return it as? CfirNamedFunction }

    return declaredUpperBoundMutFunctionOrNull()
}

/**
 * 非法 struct 上界已报告后，官方仍使用声明上界继续产生 mut 访问诊断。
 */
context(context: CheckerContext)
internal fun CfirQualifiedAccessExpression.declaredUpperBoundMutFunctionOrNull(): CfirNamedFunction? {
    val receiver = explicitReceiver ?: dispatchReceiver ?: return null
    val calleeName = (calleeReference as? CfirNamedReference)?.name ?: return null
    return receiver.coneTypeOrNull.findMutFunctionInInvalidDeclaredUpperBounds(calleeName)
}

/**
 * 结合 resolved bounds 与当前声明栈中的 raw upper-bound refs 判断值类型可能性。
 */
context(context: CheckerContext)
private fun ConeCangJieType?.mayBeStructValueTypeInCurrentContext(
    visitedTypeParameters: MutableSet<CfirTypeParameterSymbol> = linkedSetOf(),
): Boolean = when (this) {
    null -> false
    is ConeStructType -> true
    is ConeTypeParameterType -> {
        val typeParameter = lookupTag.typeParameterSymbol
        when {
            mayBeStructValueType() -> true
            !typeParameter.cfir.hasInvalidDeclaredUpperBoundsInCurrentContext() -> false
            !visitedTypeParameters.add(typeParameter) -> false
            else -> typeParameter.cfir.declaredUpperBoundTypesInCurrentContext()
                .any { upperBound -> upperBound.mayBeStructValueTypeInCurrentContext(visitedTypeParameters) }
        }
    }
    is ConeClassLikeType -> isInterface
    else -> false
}

/**
 * 从非法声明上界链中恢复指定名称的 mut 函数。
 */
context(context: CheckerContext)
private fun ConeCangJieType?.findMutFunctionInInvalidDeclaredUpperBounds(
    name: Name,
    visitedTypeParameters: MutableSet<CfirTypeParameterSymbol> = linkedSetOf(),
): CfirNamedFunction? {
    val typeParameterType = this as? ConeTypeParameterType ?: return null
    val typeParameter = typeParameterType.lookupTag.typeParameterSymbol
    if (!typeParameter.cfir.hasInvalidDeclaredUpperBoundsInCurrentContext()) return null
    if (!visitedTypeParameters.add(typeParameter)) return null

    for (upperBound in typeParameter.cfir.declaredUpperBoundTypesInCurrentContext()) {
        upperBound.findMutFunctionInUpperBoundOrChain(name, visitedTypeParameters)?.let { return it }
    }

    return null
}

/**
 * 在上界类型或后续类型参数上界链中查询 mut 函数。
 */
context(context: CheckerContext)
private fun ConeCangJieType.findMutFunctionInUpperBoundOrChain(
    name: Name,
    visitedTypeParameters: MutableSet<CfirTypeParameterSymbol>,
): CfirNamedFunction? {
    if (this is ConeTypeParameterType) {
        return findMutFunctionInInvalidDeclaredUpperBounds(name, visitedTypeParameters)
    }

    val scope = useSiteMemberScopeForInvalidStructUpperBoundOrNull() ?: return null
    var result: CfirNamedFunction? = null
    scope.processFunctionsByName(name) { functionSymbol ->
        if (result != null) return@processFunctionsByName
        val function = functionSymbol.takeIf { it.isBound }?.cfir as? CfirNamedFunction ?: return@processFunctionsByName
        if (function.status.isMut && !function.status.isConst) {
            result = function
        }
    }
    return result
}

/**
 * 为非法 struct 声明上界构造成员查询 scope；非 struct 上界不参与此错误恢复。
 */
context(context: CheckerContext)
private fun ConeCangJieType.useSiteMemberScopeForInvalidStructUpperBoundOrNull(): CfirTypeScope? {
    val expandedType = fullyExpandedType(context.session)
    if (expandedType !is ConeStructType) return null
    val classSymbol = expandedType.toSymbol(context.session) as? CfirClassDeclarationSymbol<*> ?: return null
    if (!classSymbol.isBound) return null
    classSymbol.lazyResolveToPhase(CfirResolvePhase.TYPES)

    val rawScope = context.session.cangjieScopeProvider.getUseSiteMemberScope(
        scopeSession = context.scopeSession,
        useSiteSession = context.session,
        classSymbol = classSymbol,
        symbolProvider = context.session.symbolProvider,
        extendProvider = context.session.extendProvider,
        directSupertypeProvider = context.session.directSupertypeProviderOrNull,
        ownerType = expandedType,
        dispatchReceiverType = expandedType,
        scopeKind = CfirClassMemberScopeKind.USE_SITE,
        memberRequiredPhase = CfirResolvePhase.STATUS,
    )
    return CfirClassSubstitutionScope(
        session = context.session,
        useSiteMemberScope = rawScope,
        dispatchReceiverType = expandedType,
        substitutionOwnerType = expandedType,
    )
}
