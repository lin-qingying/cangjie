/*
 * Copyright 2026 LinQingYing. and contributors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package org.cangnova.cangjie.cfir.analysis.checkers.declaration

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor
import org.cangnova.cangjie.cfir.resolve.substitution.substitutorByMap
import org.cangnova.cangjie.cfir.resolve.toSymbol
import org.cangnova.cangjie.cfir.scopes.CfirContainingNamesAwareScope
import org.cangnova.cangjie.cfir.scopes.impl.staticScopeForQualifierType
import org.cangnova.cangjie.cfir.scopes.impl.CfirFunctionInheritanceScope
import org.cangnova.cangjie.cfir.scopes.impl.CfirPropertyInheritanceScope
import org.cangnova.cangjie.cfir.scopes.impl.instantiatedInheritanceOwnerTypeOrNull
import org.cangnova.cangjie.cfir.scopes.overrideSignatureKey
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.constructType
import org.cangnova.cangjie.cfir.symbols.CfirPropertyAccessorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertySymbol
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.renderForDebugging
import org.cangnova.cangjie.cfir.types.type
import org.cangnova.cangjie.cfir.unwrapSubstitutionOverrides
import org.cangnova.cangjie.cfir.declarations.CfirProperty
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.diagnostic.ConeDiagnosticWithSingleCandidate
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCall
import org.cangnova.cangjie.cfir.expressions.CfirQualifiedAccessExpression
import org.cangnova.cangjie.cfir.references.CfirErrorNamedReference
import org.cangnova.cangjie.cfir.references.CfirNamedReferenceWithCandidateBase
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.references.CfirReferenceParentType
import org.cangnova.cangjie.cfir.references.impl.CfirResolvedAppliedCallableReference
import org.cangnova.cangjie.cfir.visitors.CfirDefaultVisitorVoid

/**
 * static 成员完整性共享查询。
 *
 * 官方 `HasIncompleteStaticFuncOrProp` 先取得接口类型的完整 static 成员表，再按签名判断
 * 每个抽象函数/属性是否有 concrete 实现。该对象只计算事实，不报告诊断，供泛型实例化
 * 和继承实现义务等消费者复用。
 */
internal object CfirStaticMemberCompleteness {
    /**
     * 判断一组已实例化上界是否声明了 static 函数或属性。
     */
    context(context: CheckerContext)
    fun hasStaticMembers(upperBounds: List<ConeCangJieType>): Boolean =
        upperBounds.any { upperBound -> upperBound.staticMemberScopeOrNull()?.collectStaticCallables()?.isNotEmpty() == true }

    /**
     * 返回接口类型仍未实现的 static 成员集合。
     *
     * 非接口类型返回空集合；官方当前只对接口类型实参执行该完整性扫描，抽象 class 的
     * 实现义务由声明/extend 继承检查负责。
     */
    context(context: CheckerContext)
    fun unimplementedStaticRequirements(type: ConeCangJieType): Set<CfirCallableSymbol<*>> {
        val expandedType = type.fullyExpandedType(context.session)
        val symbol = expandedType.toSymbol(context.session) as? CfirClassLikeSymbol<*> ?: return emptySet()
        if (symbol.cfir !is CfirInterface) return emptySet()

        val members = symbol
            .staticScopeForQualifierType(context.session, context.scopeSession, expandedType, memberRequiredPhase = CfirResolvePhase.STATUS)
            .collectStaticCallables()
        if (members.isEmpty()) return emptySet()

        return members
            .groupBy { member -> member.overrideSignatureKey() }
            .values
            .mapNotNullTo(linkedSetOf()) { sameSignatureMembers ->
                val abstractRequirement = sameSignatureMembers.firstOrNull { member -> member.isAbstractLike(context) }
                    ?: return@mapNotNullTo null
                val hasImplementation = sameSignatureMembers.any { member -> !member.isAbstractLike(context) }
                abstractRequirement.takeUnless { hasImplementation }
            }
    }

    /**
     * 查找 interface static 默认实现体内第一个未被最终 interface 类型实现的 static 依赖。
     *
     * 官方 `CheckInvokeTargetHasImpl` 在调用默认 static 成员时递归遍历其实现体：若实现体引用
     * 另一个 interface static 函数/属性，而该引用在最终 qualifier interface 类型上没有 concrete
     * 实现，则把外层调用诊断为 `INTERFACE_CALL_WITH_UNIMPLEMENTED_CALL`。
     * 若最终 qualifier 已被泛型实例化成员冲突标记，其同签名 concrete 候选不能作为有效实现。
     */
    context(context: CheckerContext)
    fun firstUnimplementedStaticDependency(
        finalQualifierType: ConeCangJieType,
        invokedSymbol: CfirCallableSymbol<*>,
        invokedParentType: CfirReferenceParentType,
        finalQualifierHasMemberConflict: Boolean = false,
    ): CfirCallableSymbol<*>? {
        val finalInterfaceType = finalQualifierType.fullyExpandedType(context.session)
        val finalInterfaceSymbol = finalInterfaceType.toSymbol(context.session) as? CfirClassLikeSymbol<*> ?: return null
        if (finalInterfaceSymbol.cfir !is CfirInterface) return null

        val invokedStaticMember = invokedSymbol.staticInterfaceMemberOrNull() ?: return null
        if (invokedStaticMember.isAbstractLike(context)) return null

        val scanner = StaticInterfaceInvocationDependencyScanner(
            finalInterfaceType,
            finalQualifierHasMemberConflict,
        )
        return scanner.findUnimplementedDependency(
            implementationSymbol = invokedStaticMember,
            bodyOwnerType =
                when (invokedParentType) {
                    is CfirReferenceParentType.Instantiated -> invokedParentType.type
                    CfirReferenceParentType.Invalid -> return null
                    CfirReferenceParentType.Absent -> invokedStaticMember.nonGenericPhysicalOwnerTypeOrNull() ?: return null
                },
        )
    }

    /**
     * 为具体 class-like 类型创建带类型替换的 static scope。
     */
    context(context: CheckerContext)
    private fun ConeCangJieType.staticMemberScopeOrNull(): CfirContainingNamesAwareScope? {
        val expandedType = fullyExpandedType(context.session)
        val symbol = expandedType.toSymbol(context.session) as? CfirClassLikeSymbol<*> ?: return null
        return symbol.staticScopeForQualifierType(context.session, context.scopeSession, expandedType, memberRequiredPhase = CfirResolvePhase.STATUS)
    }

    /**
     * 从 static scope 收集函数与属性符号；scope 已完成继承合并与泛型替换。
     */
    private fun CfirContainingNamesAwareScope.collectStaticCallables(): List<CfirCallableSymbol<*>> = buildList {
        for (name in getCallableNames()) {
            processFunctionsByName(name) { symbol: CfirFunctionSymbol<*> ->
                if (symbol.isBound && symbol.cfir.status.isStatic) add(symbol)
            }
            processPropertiesByName(name) { symbol: CfirPropertySymbol ->
                if (symbol.isBound && symbol.cfir.status.isStatic) add(symbol)
            }
        }
    }

    /**
     * 在一个默认实现体内递归寻找未实现的 interface static 依赖。
     */
    private class StaticInterfaceInvocationDependencyScanner(
        private val finalInterfaceType: ConeCangJieType,
        private val finalQualifierHasMemberConflict: Boolean,
    ) {
        private val visitedImplementations = linkedSetOf<VisitedImplementationKey>()

        context(context: CheckerContext)
        fun findUnimplementedDependency(
            implementationSymbol: CfirCallableSymbol<*>,
            bodyOwnerType: ConeCangJieType,
        ): CfirCallableSymbol<*>? {
            val staticMember = implementationSymbol.unwrapSubstitutionOverrides().staticInterfaceMemberOrNull() ?: return null
            val declaration = staticMember.cfir as? CfirCallableDeclaration ?: return null
            if (!visitedImplementations.add(staticMember.visitedKey(bodyOwnerType))) return null
            staticMember.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE)
            val bodySubstitutor = staticMember.directOwnerSubstitutor(bodyOwnerType)

            for (body in declaration.staticImplementationBodies()) {
                val visitor = object : CfirDefaultVisitorVoid() {
                    var result: CfirCallableSymbol<*>? = null

                    override fun visitElement(element: CfirElement) {
                        if (result != null) return
                        element.acceptChildren(this, null)
                    }

                    override fun visitFunctionCall(functionCall: CfirFunctionCall) {
                        visitStaticReference(functionCall)
                    }

                    override fun visitQualifiedAccessExpression(qualifiedAccessExpression: CfirQualifiedAccessExpression) {
                        visitStaticReference(qualifiedAccessExpression)
                    }

                    private fun visitStaticReference(expression: CfirQualifiedAccessExpression) {
                        if (result != null) return
                        val referencedSymbol = expression.resolvedCallableSymbolOrNull()
                            ?.staticInterfaceMemberOrNull()
                        if (referencedSymbol != null) {
                            val parent = (expression.calleeReference as? CfirResolvedAppliedCallableReference)?.matchedParentType
                            val referenceOwnerType =
                                when (parent) {
                                    is CfirReferenceParentType.Instantiated -> bodySubstitutor.substituteOrSelf(parent.type)
                                    CfirReferenceParentType.Invalid -> return
                                    CfirReferenceParentType.Absent, null -> referencedSymbol.nonGenericPhysicalOwnerTypeOrNull() ?: return
                                }
                            val implementation = implementedStaticMemberOrNull(
                                finalInterfaceType = finalInterfaceType,
                                referencedSymbol = referencedSymbol,
                                referenceOwnerType = referenceOwnerType,
                                finalQualifierHasMemberConflict = finalQualifierHasMemberConflict,
                            )
                            result = if (implementation == null) {
                                referencedSymbol
                            } else {
                                findUnimplementedDependency(
                                    implementationSymbol = implementation.symbol,
                                    bodyOwnerType = implementation.bodyOwnerType,
                                )
                            }
                            if (result != null) return
                        }
                        expression.acceptChildren(this, null)
                    }
                }
                body.accept(visitor, null)
                visitor.result?.let { return it }
            }

            return null
        }

        private fun CfirCallableSymbol<*>.visitedKey(bodyOwnerType: ConeCangJieType): VisitedImplementationKey =
            VisitedImplementationKey(
                declaration = unwrapSubstitutionOverrides().cfir,
                signature = overrideSignatureKey(),
                bodyOwnerType = bodyOwnerType.renderForDebugging(),
            )
    }

    private data class VisitedImplementationKey(
        val declaration: CfirCallableDeclaration,
        val signature: String,
        val bodyOwnerType: String,
    )

    /** 默认实现正文和实例化 owner 一起递归，不能从 static 的空 dispatch receiver 重建 owner。 */
    private data class StaticImplementation(
        val symbol: CfirCallableSymbol<*>,
        val bodyOwnerType: ConeCangJieType,
    )

    /** 每一步只映射该物理声明自己的类型参数；实际父路径由已完成引用提供。 */
    context(context: CheckerContext)
    private fun CfirCallableSymbol<*>.directOwnerSubstitutor(ownerType: ConeCangJieType): ConeSubstitutor {
        val owner = checkNotNull(context.ownerClassSymbol(unwrapSubstitutionOverrides()))
        check(ownerType.fullyExpandedType(context.session).toSymbol(context.session) === owner) {
            "Static body owner is not the physical declaration owner: $ownerType"
        }
        val parameters = owner.cfir.typeParameters
        val arguments = ownerType.fullyExpandedType(context.session).typeArguments
        check(parameters.size == arguments.size) { "Static body owner does not match its physical declaration: $ownerType" }
        val substitutions =
            parameters.zip(arguments).associate { (parameter, argument) ->
                parameter.symbol to argument.type
            }
        return substitutorByMap(substitutions, context.session)
    }

    /** 无泛型的 Absent 引用没有实参映射需求；泛型引用必须消费 producer 发布的实际父类型。 */
    context(context: CheckerContext)
    private fun CfirCallableSymbol<*>.nonGenericPhysicalOwnerTypeOrNull(): ConeCangJieType? {
        val owner = checkNotNull(context.ownerClassSymbol(unwrapSubstitutionOverrides()))
        if (owner.cfir.typeParameters.isNotEmpty()) return null
        return owner.constructType()
    }

    /**
     * 判断 [referencedSymbol] 在最终 interface qualifier 类型上是否有 concrete static 实现。
     */
    context(context: CheckerContext)
    private fun implementedStaticMemberOrNull(
        finalInterfaceType: ConeCangJieType,
        referencedSymbol: CfirCallableSymbol<*>,
        referenceOwnerType: ConeCangJieType,
        finalQualifierHasMemberConflict: Boolean,
    ): StaticImplementation? {
        if (finalQualifierHasMemberConflict) return null
        val expandedFinalType = finalInterfaceType.fullyExpandedType(context.session)
        val finalInterfaceSymbol = expandedFinalType.toSymbol(context.session) as? CfirClassLikeSymbol<*> ?: return null
        val target = referencedSymbol.staticInterfaceMemberOrNull() ?: return null
        val ownerSubstitutor = target.directOwnerSubstitutor(referenceOwnerType)
        val requiredSignature = target.unwrapSubstitutionOverrides().overrideSignatureKey(ownerSubstitutor)
        val scope = finalInterfaceSymbol.staticScopeForQualifierType(
            context.session,
            context.scopeSession,
            expandedFinalType,
            memberRequiredPhase = CfirResolvePhase.STATUS,
        )

        var implementation: StaticImplementation? = null
        when (target.cfir) {
            is CfirFunction -> {
                checkNotNull(scope as? CfirFunctionInheritanceScope)
                    .processFunctionsByNameWithProvenance(target.name) { provenance ->
                        val candidate = provenance.member
                        if (candidate.isConcreteStaticImplementationOf(requiredSignature, context)) {
                            implementation =
                                StaticImplementation(
                                    candidate,
                                    checkNotNull(provenance.instantiatedInheritanceOwnerTypeOrNull()),
                                )
                        }
                    }
            }

            is CfirProperty -> {
                checkNotNull(scope as? CfirPropertyInheritanceScope)
                    .processPropertiesByNameWithProvenance(target.name) { provenance ->
                        val candidate = provenance.member
                        if (candidate.isConcreteStaticImplementationOf(requiredSignature, context)) {
                            implementation =
                                StaticImplementation(
                                    candidate,
                                    checkNotNull(provenance.instantiatedInheritanceOwnerTypeOrNull()),
                                )
                        }
                    }
            }

            else -> {
                Unit
            }
        }
        return implementation
    }

    /**
     * 当前候选是否是指定 static requirement 签名的 concrete 实现。
     */
    private fun CfirCallableSymbol<*>.isConcreteStaticImplementationOf(
        requiredSignature: String,
        context: CheckerContext,
    ): Boolean {
        if (!isBound) return false
        lazyResolveToPhase(CfirResolvePhase.STATUS)
        return cfir.status.isStatic &&
            overrideSignatureKey() == requiredSignature &&
            !isAbstractLike(context)
    }

    /**
     * 归一化到可参与 interface static 实现义务的函数/属性符号。
     */
    context(context: CheckerContext)
    private fun CfirCallableSymbol<*>.staticInterfaceMemberOrNull(): CfirCallableSymbol<*>? {
        val symbol = when (this) {
            is CfirPropertyAccessorSymbol -> propertySymbol
            else -> this
        }
        if (!symbol.isBound) return null
        symbol.lazyResolveToPhase(CfirResolvePhase.STATUS)
        val declaration = symbol.cfir
        if (!declaration.status.isStatic) return null
        if (declaration !is CfirNamedFunction && declaration !is CfirProperty) return null

        val owner = context.ownerClassSymbol(symbol.unwrapSubstitutionOverrides())?.cfir
        return symbol.takeIf { owner is CfirInterface }
    }

    /**
     * 返回 static 默认实现需要扫描的实现体。
     */
    private fun CfirCallableDeclaration.staticImplementationBodies() = when (this) {
        is CfirFunction -> listOfNotNull(body)
        is CfirProperty -> listOfNotNull(getter?.body, setter?.body)
        else -> emptyList()
    }

    /**
     * 解析 qualified access 背后的 callable symbol，包含错误引用中保留的单候选。
     */
    private fun CfirQualifiedAccessExpression.resolvedCallableSymbolOrNull(): CfirCallableSymbol<*>? =
        when (val reference = calleeReference) {
            is CfirResolvedNamedReference -> reference.resolvedSymbol as? CfirCallableSymbol<*>
            is CfirNamedReferenceWithCandidateBase -> reference.candidateSymbol as? CfirCallableSymbol<*>
            is CfirErrorNamedReference ->
                (reference.diagnostic as? ConeDiagnosticWithSingleCandidate)?.candidateSymbol as? CfirCallableSymbol<*>
            else -> null
        }
}
