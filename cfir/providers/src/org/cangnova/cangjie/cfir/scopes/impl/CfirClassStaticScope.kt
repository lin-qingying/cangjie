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

package org.cangnova.cangjie.cfir.scopes.impl

import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.session.cangjieScopeProvider

import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.ScopeSessionKey
import org.cangnova.cangjie.cfir.ScopeSessionOwnedId
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.resolve.providers.isBareOrDeclarationSelfTypeOf
import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor
import org.cangnova.cangjie.cfir.scopes.CfirCallableLookupProvenanceScope
import org.cangnova.cangjie.cfir.scopes.CfirCallableWithLookupProvenance
import org.cangnova.cangjie.cfir.scopes.CfirContainingNamesAwareScope
import org.cangnova.cangjie.cfir.scopes.CfirPreparedScopeProduct
import org.cangnova.cangjie.cfir.scopes.CfirMemberScopeOwner
import org.cangnova.cangjie.cfir.scopes.CfirTypeScope
import org.cangnova.cangjie.cfir.scopes.overrideSignatureKey
import org.cangnova.cangjie.cfir.scopes.processCallablesByNameWithLookupProvenance
import org.cangnova.cangjie.cfir.scopes.scopeSessionKey
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.ProcessorAction
import org.cangnova.cangjie.cfir.session.directSupertypeProviderOrNull
import org.cangnova.cangjie.cfir.session.extendProvider
import org.cangnova.cangjie.cfir.session.services.CfirExtendTargetKey
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.symbols.*
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.ConeIntersectionType
import org.cangnova.cangjie.cfir.types.ConeLookupTagBasedType
import org.cangnova.cangjie.cfir.types.ConeTypeVariableType
import org.cangnova.cangjie.cfir.types.classIdOrPrimitiveClassId
import org.cangnova.cangjie.cfir.types.collectUpperBounds
import org.cangnova.cangjie.cfir.types.extendTargetKey
import org.cangnova.cangjie.cfir.types.declaredUpperBoundMemberLookupTypeOrNull
import org.cangnova.cangjie.cfir.types.hasInconsistentDeclaredClassUpperBounds
import org.cangnova.cangjie.cfir.types.typeContext
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name

/**
 * 类 qualifier 的 static lookup scope，对齐 Kotlin FIR 的 qualifier tower level。
 *
 * 成员枚举、use-site 继承、extend 注入、泛型实参替换都必须先由 delegate scope 完成，
 * 避免 static 解析绕开 `CfirClassSubstitutionScope`。同名 static 候选为空时，才保留
 * 实例成员候选交给 dispatch/extension receiver 阶段报告官方非静态成员访问诊断。
 */
class CfirClassStaticScope(
    /**
     * 已完成 use-site 和类型替换的委托 scope。
     */
    private val delegateScope: CfirContainingNamesAwareScope,
    /** 类型限定符和无 this 的静态语境保留实例成员用于访问错误诊断。 */
    private val includeInstanceMemberDiagnostics: Boolean = true,
) : CfirTypeScope(),
    CfirMemberLookupCompletenessScope,
    CfirCallableLookupProvenanceScope,
    CfirFunctionInheritanceScope,
    CfirPropertyInheritanceScope {
    private val staticOnlyView by lazy(LazyThreadSafetyMode.NONE) {
        if (includeInstanceMemberDiagnostics) CfirClassStaticScope(delegateScope, false) else this
    }

    /**
     * 已有实例 receiver 的语境只从静态通道读取真实 static 成员。
     * 此视图保存在 tower context 中，lambda 快照和 session 替换也保持相同的查找契约。
     */
    fun withoutInstanceMemberDiagnostics(): CfirClassStaticScope = staticOnlyView

    /** static qualifier scope 复用 delegate 的声明父类型 lookup completeness。 */
    override val memberLookupBlockers: List<CfirMemberLookupBlocker>
        get() = (delegateScope as? CfirMemberLookupCompletenessScope)
            ?.memberLookupBlockers
            .orEmpty()

    /**
     * 返回委托 scope 的 callable 名称集合。
     */
    override fun getCallableNames(): Set<Name> = delegateScope.getCallableNames()

    /**
     * 返回委托 scope 的 classifier 名称集合。
     */
    override fun getClassifierNames(): Set<Name> = delegateScope.getClassifierNames()

    /**
     * 判断委托 scope 是否可能包含指定名称。
     */
    override fun mayContainName(name: Name): Boolean = delegateScope.mayContainName(name)

    /**
     * 返回委托 scope owner lookup 名称。
     */
    override val scopeOwnerLookupNames: List<String>
        get() = delegateScope.scopeOwnerLookupNames

    /**
     * 返回委托 scope 是否确定没有静态成员。
     */
    override val hasDefinitelyNoStaticMembers: Boolean
        get() = delegateScope.hasDefinitelyNoStaticMembers

    /**
     * 透传 classifier + substitutor 查询。
     */
    override fun processClassifiersByNameWithSubstitution(
        name: Name,
        processor: (CfirClassifierSymbol<*>, ConeSubstitutor) -> Unit,
    ) {
        delegateScope.processClassifiersByNameWithSubstitution(name, processor)
    }

    /**
     * 透传 classifier 查询。
     */
    override fun processClassifiersByName(name: Name, processor: (CfirClassLikeSymbol<*>) -> Unit) {
        delegateScope.processClassifiersByName(name, processor)
    }

    /**
     * 处理函数候选；static 候选优先，只有同名 static 为空时才保留实例函数用于诊断。
     */
    override fun processFunctionsByName(name: Name, processor: (CfirNamedFunctionSymbol) -> Unit) {
        processStaticOrNonStatic(
            processFromDelegate = { process -> delegateScope.processFunctionsByName(name, process) },
            symbol = { it },
            processor = processor,
        )
    }

    /** static 过滤保留已选成员的真实继承路径，完成器和实现义务检查不重新搜索父类型。 */
    override fun processFunctionsByNameWithProvenance(
        name: Name,
        processor: (CfirFunctionInheritanceProvenance) -> Unit,
    ) {
        val delegate = delegateScope as? CfirFunctionInheritanceScope ?: return
        processStaticOrNonStatic(
            processFromDelegate = { process -> delegate.processFunctionsByNameWithProvenance(name, process) },
            symbol = { it.member },
            processor = processor,
        )
    }

    /** 声明继承输入保持原图的边与来源，static 包装不修改覆盖关系。 */
    override fun processUnmergedInheritedFunctionsByNameWithProvenance(
        name: Name,
        processor: (CfirFunctionInheritanceProvenance) -> Unit,
    ) {
        (delegateScope as? CfirFunctionInheritanceScope)
            ?.processUnmergedInheritedFunctionsByNameWithProvenance(name, processor)
    }

    override fun processDirectOverriddenFunctionsWithProvenance(
        functionSymbol: CfirNamedFunctionSymbol,
        processor: (CfirFunctionInheritanceProvenance) -> ProcessorAction,
    ): ProcessorAction =
        (delegateScope as? CfirFunctionInheritanceScope)
            ?.processDirectOverriddenFunctionsWithProvenance(functionSymbol, processor)
            ?: ProcessorAction.NEXT

    /**
     * 处理属性候选；static 候选优先，只有同名 static 为空时才保留实例属性用于诊断。
     */
    override fun processPropertiesByName(name: Name, processor: (CfirPropertySymbol) -> Unit) {
        processStaticOrNonStatic(
            processFromDelegate = { process -> delegateScope.processPropertiesByName(name, process) },
            symbol = { it },
            processor = processor,
        )
    }

    /** 属性也保留原声明的实例化路径，getter 正文不从最终 qualifier 的第一条父边补造。 */
    override fun processPropertiesByNameWithProvenance(
        name: Name,
        processor: (CfirPropertyInheritanceProvenance) -> Unit,
    ) {
        val delegate = delegateScope as? CfirPropertyInheritanceScope ?: return
        processStaticOrNonStatic(
            processFromDelegate = { process -> delegate.processPropertiesByNameWithProvenance(name, process) },
            symbol = { it.member },
            processor = processor,
        )
    }

    override fun processUnmergedInheritedPropertiesByNameWithProvenance(
        name: Name,
        processor: (CfirPropertyInheritanceProvenance) -> Unit,
    ) {
        (delegateScope as? CfirPropertyInheritanceScope)
            ?.processUnmergedInheritedPropertiesByNameWithProvenance(name, processor)
    }
    /**
     * 处理 callable 候选；static 候选优先，只有同名 static 为空时才保留实例 callable 用于诊断。
     */
    override fun processCallablesByName(name: Name, processor: (CfirCallableSymbol<*>) -> Unit) {
        processStaticOrNonStatic(
            processFromDelegate = { process -> delegateScope.processCallablesByName(name, process) },
            symbol = { it },
            processor = processor,
        )
    }

    override fun processCallablesByNameWithLookupProvenance(
        name: Name,
        processor: (CfirCallableWithLookupProvenance) -> Unit,
    ) {
        processStaticOrNonStatic(
            processFromDelegate = { process -> delegateScope.processCallablesByNameWithLookupProvenance(name, process) },
            symbol = { it.symbol },
            processor = processor,
        )
    }

    /**
     * static scope 只过滤可由 qualifier 访问的成员；override 链仍来自底层 use-site scope。
     */
    override fun processDirectOverriddenFunctionsWithBaseScope(
        functionSymbol: CfirNamedFunctionSymbol,
        processor: (CfirNamedFunctionSymbol, CfirTypeScope) -> ProcessorAction,
    ): ProcessorAction {
        val typeScope = delegateScope as? CfirTypeScope ?: return ProcessorAction.NEXT
        return typeScope.processDirectOverriddenFunctionsWithBaseScope(functionSymbol, processor)
    }

    /**
     * static scope 只过滤可由 qualifier 访问的成员；override 链仍来自底层 use-site scope。
     */
    override fun processDirectOverriddenPropertiesWithBaseScope(
        propertySymbol: CfirPropertySymbol,
        processor: (CfirPropertySymbol, CfirTypeScope) -> ProcessorAction,
    ): ProcessorAction {
        val typeScope = delegateScope as? CfirTypeScope ?: return ProcessorAction.NEXT
        return typeScope.processDirectOverriddenPropertiesWithBaseScope(propertySymbol, processor)
    }

    /**
     * 替换委托 scope 的 session 后重建 static scope。
     */
    override fun withReplacedSessionOrNull(
        newSession: CfirSession,
        newScopeSession: ScopeSession,
    ): CfirClassStaticScope? =
        delegateScope.withReplacedSessionOrNull(newSession, newScopeSession)?.let {
            CfirClassStaticScope(it, includeInstanceMemberDiagnostics)
        }

    /**
     * 官方先过滤出 static 候选；过滤后为空才报告“类型名访问实例成员”。
     *
     * 因此 scope 层只在没有同名 static 时暴露实例候选，避免实例成员污染正常静态调用解析。
     */
    private fun <S> processStaticOrNonStatic(
        processFromDelegate: (((S) -> Unit) -> Unit),
        symbol: (S) -> CfirCallableSymbol<*>,
        processor: (S) -> Unit,
    ) {
        var hasStatic = false
        val nonStaticCandidates = mutableListOf<S>()
        processFromDelegate { callable ->
            if (symbol(callable).isStaticCallableForClassQualifier()) {
                hasStatic = true
                processor(callable)
            } else if (includeInstanceMemberDiagnostics) {
                nonStaticCandidates.add(callable)
            }
        }
        if (!hasStatic && includeInstanceMemberDiagnostics) {
            /*
             * 类型限定符访问实例成员时，官方在重载决议前就结束于
             * `illegal_access_non_static_member`。保留全部同名实例 overload 会让
             * `Array<T>[index] = value` 同时看到 index-set 与 range-set，随后把本应
             * 由 receiver applicability 阶段拥有的诊断误判为重载歧义。一个代表候选
             * 已足以携带成员名并进入共享 dispatch-receiver 检查；有 static 候选时
             * 仍保留全部 static overload，正常的静态重载决议不受影响。
             */
            nonStaticCandidates.firstOrNull()?.let(processor)
        }
    }
}

/**
 * 判断 callable 是否可通过 class/type qualifier 作为静态成员访问。
 */
private fun CfirCallableSymbol<*>.isStaticCallableForClassQualifier(): Boolean {
    if (this is CfirEnumConstructorSymbol) return true
    if (this !is CfirNamedFunctionSymbol && this !is CfirPropertySymbol && this !is CfirFieldVariableSymbol) {
        return false
    }

    lazyResolveToPhase(org.cangnova.cangjie.cfir.declarations.CfirResolvePhase.STATUS)
    return cfir.status.isStatic
}

/**
 * 返回类型参数 qualifier 的静态 scope。
 */
fun CfirTypeParameterSymbol.staticScopeForQualifierType(
    session: CfirSession,
    scopeSession: ScopeSession,
    memberScopeView: CfirCjmpMemberScopeView = CfirCjmpMemberScopeView.RAW,
    memberRequiredPhase: CfirResolvePhase?,
): CfirContainingNamesAwareScope =
    preparedStaticScopeForQualifierType(session, scopeSession, memberScopeView, memberRequiredPhase).value

private fun CfirTypeParameterSymbol.preparedStaticScopeForQualifierType(
    session: CfirSession,
    scopeSession: ScopeSession,
    memberScopeView: CfirCjmpMemberScopeView,
    memberRequiredPhase: CfirResolvePhase?,
): CfirPreparedScopeProduct<CfirContainingNamesAwareScope> {
    val type = constructType() as ConeTypeParameterType
    if (type.hasInconsistentDeclaredClassUpperBounds(session)) {
        // 不一致的 class 上界没有可发布的成员关系；类别诊断本身不撤销实际上界。
        return CfirPreparedScopeProduct(CfirEmptyContainingNamesAwareScope, emptySet())
    }
    return cachedUpperBoundScope(type, session, scopeSession, memberScopeView) {
        type.collectUpperBounds(session.typeContext).mapNotNull {
            it
                .declaredUpperBoundMemberLookupTypeOrNull(session)
                ?.staticScopeForUpperBound(session, scopeSession, memberScopeView, memberRequiredPhase)
        }
    }
}

/**
 * 返回 class-like qualifier 的静态 scope。
 */
fun CfirClassLikeSymbol<*>.staticScopeForQualifierType(
    session: CfirSession,
    scopeSession: ScopeSession,
    qualifierType: ConeCangJieType = constructType(),
    memberScopeKind: CfirClassMemberScopeKind = CfirClassMemberScopeKind.USE_SITE,
    memberScopeView: CfirCjmpMemberScopeView = CfirCjmpMemberScopeView.RAW,
    memberRequiredPhase: CfirResolvePhase?,
): CfirContainingNamesAwareScope = preparedStaticScopeForQualifierType(
    session, scopeSession, qualifierType, memberScopeKind, memberScopeView, memberRequiredPhase,
).value

private fun CfirClassLikeSymbol<*>.preparedStaticScopeForQualifierType(
    session: CfirSession,
    scopeSession: ScopeSession,
    qualifierType: ConeCangJieType,
    memberScopeKind: CfirClassMemberScopeKind,
    memberScopeView: CfirCjmpMemberScopeView,
    memberRequiredPhase: CfirResolvePhase?,
): CfirPreparedScopeProduct<CfirContainingNamesAwareScope> {
    val provider = session.cangjieScopeProvider
    return provider.cacheWithPreparedInputs(
        session, scopeSession, StaticScopeForQualifierTypeScopeKey,
        prepare = {
            // 统一从原 qualifier 准备：alias RHS、fixed symbol、参数投影与其 epoch 属于同一个产品。
            val prepared =
                checkNotNull(
                    provider.getPreparedMemberScopeForUseSiteType(
                        session,
                        qualifierType,
                        scopeSession,
                        null,
                        CfirMemberScopeOwner.UseSite,
                        memberScopeView,
                        memberRequiredPhase,
                        memberScopeKind,
                        allowBareGenericStaticQualifierExtends = memberScopeKind == CfirClassMemberScopeKind.USE_SITE,
                        // 声明入口保留真实 owner；同名声明错误不能把当前类体重新绑定到另一个分类器。
                        declarationSymbol = this as? CfirClassDeclarationSymbol<*>,
                    ),
                ) { "A valid qualifier must have its prepared member scope." }
            CfirPreparedScopeProduct(
                StaticScopeForQualifierTypeKey(this, qualifierType, memberScopeKind, memberScopeView, prepared.value),
                prepared.dependencies,
            )
        },
        create = { input -> CfirClassStaticScope(input.scope) },
    )
}

/**
 * 返回没有 class-like symbol 的内建类型 qualifier 的静态 scope。
 *
 * 官方 CPointer/CString 由 builtin extend map 提供成员，仍必须转发真实基础产品的代次。
 */
fun ConeCangJieType.staticScopeForBuiltinQualifierType(
    session: CfirSession,
    scopeSession: ScopeSession,
    memberScopeView: CfirCjmpMemberScopeView = CfirCjmpMemberScopeView.RAW,
    memberRequiredPhase: CfirResolvePhase?,
): CfirContainingNamesAwareScope? {
    val type = fullyExpandedType(session)
    val target = type.extendTargetKey ?: return null
    if (target is CfirExtendTargetKey.ClassLike) return null
    val provider = session.cangjieScopeProvider
    return provider.cacheWithPreparedInputs(
        session, scopeSession, StaticScopeForBuiltinQualifierTypeScopeKey,
        prepare = {
            val scope = provider.getExtendMemberScope(
                session, scopeSession, target, type, memberScopeView, memberRequiredPhase,
            )
            CfirPreparedScopeProduct(
                StaticScopeForBuiltinQualifierTypeKey(target, type, memberScopeView, scope.value), scope.dependencies,
            )
        },
        create = { input -> CfirClassStaticScope(input.scope) },
    ).value
}

/** 上界组合完整保留每个基础产品的证明，包括跨实际 producer 的完成代。 */
private fun cachedUpperBoundScope(
    type: ConeCangJieType,
    session: CfirSession,
    scopeSession: ScopeSession,
    view: CfirCjmpMemberScopeView,
    prepare: () -> List<CfirPreparedScopeProduct<CfirContainingNamesAwareScope>>,
): CfirPreparedScopeProduct<CfirContainingNamesAwareScope> = session.cangjieScopeProvider.cacheWithPreparedInputs(
    session, scopeSession, StaticScopeForTypeParameterQualifierScopeKey,
    prepare = {
        val products = prepare()
        CfirPreparedScopeProduct(
            StaticUpperBoundInput(type, view, products.map { it.value }),
            products.flatMapTo(linkedSetOf()) { it.dependencies },
        )
    },
    create = { input ->
        when (input.scopes.size) {
            0 -> CfirEmptyContainingNamesAwareScope
            1 -> input.scopes.single()
            else -> CfirCompositeContainingNamesAwareScope(input.scopes)
        }
    },
)

private data class StaticUpperBoundInput(
    val type: ConeCangJieType,
    val view: CfirCjmpMemberScopeView,
    val scopes: List<CfirContainingNamesAwareScope>,
)

private fun ConeCangJieType.staticScopeForUpperBound(
    session: CfirSession,
    scopeSession: ScopeSession,
    memberScopeView: CfirCjmpMemberScopeView,
    memberRequiredPhase: CfirResolvePhase?,
): CfirPreparedScopeProduct<CfirContainingNamesAwareScope>? = when (val expandedType = fullyExpandedType(session)) {
    is ConeErrorType -> null
    is ConeTypeParameterType -> cachedUpperBoundScope(expandedType, session, scopeSession, memberScopeView) {
        expandedType.collectUpperBounds(session.typeContext)
            .mapNotNull { it.staticScopeForUpperBound(session, scopeSession, memberScopeView, memberRequiredPhase) }
    }
    is ConeTypeVariableType -> {
        val originalTypeParameter = expandedType.typeConstructor.originalTypeParameter as? ConeTypeParameterLookupTag
        originalTypeParameter?.typeParameterSymbol?.preparedStaticScopeForQualifierType(
            session, scopeSession, memberScopeView, memberRequiredPhase,
        )
    }
    is ConeIntersectionType -> cachedUpperBoundScope(expandedType, session, scopeSession, memberScopeView) {
        expandedType.intersectedTypes.mapNotNull {
            it.staticScopeForUpperBound(session, scopeSession, memberScopeView, memberRequiredPhase)
        }
    }
    else -> expandedType.classIdOrPrimitiveClassId?.let { session.symbolProvider.getClassLikeSymbolByClassId(it) }
        ?.preparedStaticScopeForQualifierType(
            session, scopeSession, expandedType, CfirClassMemberScopeKind.USE_SITE, memberScopeView, memberRequiredPhase,
        )
}

/**
 * 空的 containing-names-aware scope。
 */
private object CfirEmptyContainingNamesAwareScope : CfirContainingNamesAwareScope() {
    /**
     * 空 scope 没有 callable 名称。
     */
    override fun getCallableNames(): Set<Name> = emptySet()

    /**
     * 空 scope 没有 classifier 名称。
     */
    override fun getClassifierNames(): Set<Name> = emptySet()

    /**
     * 空 scope 确定没有静态成员。
     */
    override val hasDefinitelyNoStaticMembers: Boolean
        get() = true

    /**
     * 空 scope 不包含任何名称。
     */
    override fun mayContainName(name: Name): Boolean = false

    /**
     * 空 scope 跨 session 替换仍返回自身。
     */
    override fun withReplacedSessionOrNull(
        newSession: CfirSession,
        newScopeSession: ScopeSession,
    ): CfirContainingNamesAwareScope = this
}

/**
 * 多个 containing-names-aware scope 的组合。
 */
private class CfirCompositeContainingNamesAwareScope(
    /**
     * 被组合的 scope 列表。
     */
    private val scopes: List<CfirContainingNamesAwareScope>,
) : CfirTypeScope(), CfirCallableLookupProvenanceScope {
    /**
     * 返回 callable 名称并集。
     */
    override fun getCallableNames(): Set<Name> = buildSet {
        scopes.forEach { addAll(it.getCallableNames()) }
    }

    /**
     * 返回 classifier 名称并集。
     */
    override fun getClassifierNames(): Set<Name> = buildSet {
        scopes.forEach { addAll(it.getClassifierNames()) }
    }

    /**
     * 所有子 scope 都确定无静态成员时为 `true`。
     */
    override val hasDefinitelyNoStaticMembers: Boolean
        get() = scopes.all { it.hasDefinitelyNoStaticMembers }

    /**
     * 合并所有子 scope owner lookup 名称。
     */
    override val scopeOwnerLookupNames: List<String>
        get() = scopes.flatMap { it.scopeOwnerLookupNames }

    /**
     * 任意子 scope 可能包含指定名称时为 `true`。
     */
    override fun mayContainName(name: Name): Boolean = scopes.any { it.mayContainName(name) }

    /**
     * 在所有子 scope 中处理 classifier + substitutor。
     */
    override fun processClassifiersByNameWithSubstitution(
        name: Name,
        processor: (CfirClassifierSymbol<*>, ConeSubstitutor) -> Unit,
    ) {
        scopes.forEach { it.processClassifiersByNameWithSubstitution(name, processor) }
    }

    /**
     * 在所有子 scope 中处理 classifier。
     */
    override fun processClassifiersByName(name: Name, processor: (CfirClassLikeSymbol<*>) -> Unit) {
        scopes.forEach { it.processClassifiersByName(name, processor) }
    }

    /**
     * 在所有子 scope 中处理函数。
     */
    override fun processFunctionsByName(name: Name, processor: (CfirNamedFunctionSymbol) -> Unit) {
        val closestBySignature = linkedMapOf<String, StaticMemberWithScope<CfirNamedFunctionSymbol>>()
        scopes.forEach { scope ->
            scope.processFunctionsByName(name) { symbol ->
                val candidate = StaticMemberWithScope(symbol, scope)
                val signature = symbol.overrideSignatureKey()
                val previous = closestBySignature[signature]
                if (previous == null || candidate.isCloserImplementationThan(previous)) {
                    closestBySignature[signature] = candidate
                }
            }
        }
        closestBySignature.values.forEach { processor(it.symbol) }
    }

    /**
     * 在所有子 scope 中处理属性。
     */
    override fun processPropertiesByName(name: Name, processor: (CfirPropertySymbol) -> Unit) {
        scopes.forEach { it.processPropertiesByName(name, processor) }
    }

    /**
     * 在所有子 scope 中处理 callable。
     */
    override fun processCallablesByName(name: Name, processor: (CfirCallableSymbol<*>) -> Unit) {
        scopes.forEach { it.processCallablesByName(name, processor) }
    }

    override fun processCallablesByNameWithLookupProvenance(
        name: Name,
        processor: (CfirCallableWithLookupProvenance) -> Unit,
    ) {
        scopes.forEach { it.processCallablesByNameWithLookupProvenance(name, processor) }
    }

    /**
     * 在所有子 type scope 中查询直接覆盖函数。
     */
    override fun processDirectOverriddenFunctionsWithBaseScope(
        functionSymbol: CfirNamedFunctionSymbol,
        processor: (CfirNamedFunctionSymbol, CfirTypeScope) -> ProcessorAction,
    ): ProcessorAction {
        for (scope in scopes) {
            val typeScope = scope as? CfirTypeScope ?: continue
            if (typeScope.processDirectOverriddenFunctionsWithBaseScope(functionSymbol, processor) == ProcessorAction.STOP) {
                return ProcessorAction.STOP
            }
        }
        return ProcessorAction.NEXT
    }

    /**
     * 在所有子 type scope 中查询直接覆盖属性。
     */
    override fun processDirectOverriddenPropertiesWithBaseScope(
        propertySymbol: CfirPropertySymbol,
        processor: (CfirPropertySymbol, CfirTypeScope) -> ProcessorAction,
    ): ProcessorAction {
        for (scope in scopes) {
            val typeScope = scope as? CfirTypeScope ?: continue
            if (typeScope.processDirectOverriddenPropertiesWithBaseScope(propertySymbol, processor) == ProcessorAction.STOP) {
                return ProcessorAction.STOP
            }
        }
        return ProcessorAction.NEXT
    }

    /**
     * 替换所有子 scope 的 session 后重建组合 scope。
     */
    override fun withReplacedSessionOrNull(
        newSession: CfirSession,
        newScopeSession: ScopeSession,
    ): CfirCompositeContainingNamesAwareScope? {
        val replacedScopes = scopes.mapNotNull { it.withReplacedSessionOrNull(newSession, newScopeSession) }
        return if (replacedScopes.size == scopes.size) {
            CfirCompositeContainingNamesAwareScope(replacedScopes)
        } else {
            null
        }
    }

    /**
     * 当前候选是否比同签名旧候选更接近实际实现。
     *
     * 官方 `IsCloserToImpl` 在类型参数多上界 static 查找中用更具体实现替换父接口/父类成员；
     * 这里复用 CFIR use-site scope 的直接 override 链表达相同关系。
     */
    private fun StaticMemberWithScope<CfirNamedFunctionSymbol>.isCloserImplementationThan(
        previous: StaticMemberWithScope<CfirNamedFunctionSymbol>,
    ): Boolean {
        if (overrides(previous.symbol)) return true
        if (previous.overrides(symbol)) return false
        return previous.symbol.isAbstractForStaticIntersection() && !symbol.isAbstractForStaticIntersection()
    }

    /**
     * 判断当前候选是否通过直接 override 链覆盖 [target]。
     */
    private fun StaticMemberWithScope<CfirNamedFunctionSymbol>.overrides(target: CfirNamedFunctionSymbol): Boolean {
        val typeScope = scope as? CfirTypeScope ?: return false
        val visited = linkedSetOf<Pair<CfirTypeScope, CfirNamedFunctionSymbol>>()

        fun visit(currentScope: CfirTypeScope, currentSymbol: CfirNamedFunctionSymbol): Boolean {
            if (!visited.add(currentScope to currentSymbol)) return false

            var found = false
            currentScope.processDirectOverriddenFunctionsWithBaseScope(currentSymbol) { overridden, baseScope ->
                when {
                    overridden == target -> {
                        found = true
                        ProcessorAction.STOP
                    }

                    visit(baseScope, overridden) -> {
                        found = true
                        ProcessorAction.STOP
                    }

                    else -> ProcessorAction.NEXT
                }
            }
            return found
        }

        return visit(typeScope, symbol)
    }

    /**
     * 判断函数在交叉上界 static 查找中是否为抽象成员。
     */
    private fun CfirNamedFunctionSymbol.isAbstractForStaticIntersection(): Boolean =
        isBound && cfir.status.isAbstract
}

/**
 * 携带来源 scope 的 static 候选。
 */
private data class StaticMemberWithScope<S : CfirCallableSymbol<*>>(
    /**
     * 候选 callable symbol。
     */
    val symbol: S,
    /**
     * 产出该候选的 scope。
     */
    val scope: CfirContainingNamesAwareScope,
)

/**
 * class-like qualifier static scope 的缓存 key。
 *
 * @property classId qualifier class id。
 * @property qualifierType qualifier 的具体类型。
 * @property memberScopeKind 当前 scope 的成员图可见性模式。
 */
private data class StaticScopeForQualifierTypeKey(
    /**
     * qualifier 对应的 class id。
     */
    val symbol: CfirClassLikeSymbol<*>,
    /**
     * qualifier 在当前 use-site 的具体类型。
     */
    val qualifierType: ConeCangJieType,
    /**
     * 同一 qualifier 类型在类型本体与外部 use-site 的 extend 可见性不同，
     * 因而不能复用同一个缓存 scope。
     */
    val memberScopeKind: CfirClassMemberScopeKind,
    /** 同一结构可缓存为原始和 CJMP 实际化成员图，二者不能共享 scope。 */
    val memberScopeView: CfirCjmpMemberScopeView,
    val scope: CfirTypeScope,
)

/**
 * non-class built-in qualifier static scope 的缓存 key。
 */
private data class StaticScopeForBuiltinQualifierTypeKey(
    /**
     * non-class built-in qualifier 对应的 extend 目标 key。
     */
    val targetKey: CfirExtendTargetKey,
    /**
     * qualifier 在当前 use-site 的具体类型。
     */
    val qualifierType: ConeCangJieType,
    /** 同一 builtin receiver 可缓存为原始和 CJMP 实际化成员图。 */
    val memberScopeView: CfirCjmpMemberScopeView,
    val scope: CfirExtendMemberScope,
)

/**
 * class-like qualifier static scope 的 ScopeSession key。
 */
private val StaticScopeForQualifierTypeScopeKey: ScopeSessionKey<ScopeSessionOwnedId<CfirPreparedScopeProduct<StaticScopeForQualifierTypeKey>>, CfirPreparedScopeProduct<CfirContainingNamesAwareScope>> =
    scopeSessionKey()

/**
 * non-class built-in qualifier static scope 的 ScopeSession key。
 */
private val StaticScopeForBuiltinQualifierTypeScopeKey: ScopeSessionKey<ScopeSessionOwnedId<CfirPreparedScopeProduct<StaticScopeForBuiltinQualifierTypeKey>>, CfirPreparedScopeProduct<CfirContainingNamesAwareScope>> =
    scopeSessionKey()

/**
 * 类型参数 qualifier static scope 的 ScopeSession key。
 */
private val StaticScopeForTypeParameterQualifierScopeKey: ScopeSessionKey<ScopeSessionOwnedId<CfirPreparedScopeProduct<StaticUpperBoundInput>>, CfirPreparedScopeProduct<CfirContainingNamesAwareScope>> =
    scopeSessionKey()
