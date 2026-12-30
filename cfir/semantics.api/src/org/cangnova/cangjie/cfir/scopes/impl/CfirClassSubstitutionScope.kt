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

import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.declarations.*
import org.cangnova.cangjie.cfir.originalForSubstitutionOverride
import org.cangnova.cangjie.cfir.resolve.providers.createCallableOwnerUseSiteSubstitutor
import org.cangnova.cangjie.cfir.resolve.providers.getContainingClass
import org.cangnova.cangjie.cfir.resolve.providers.getContainingExtend
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.resolve.substitution.ChainedSubstitutor
import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor
import org.cangnova.cangjie.cfir.resolve.substitution.createTypeSubstitutorByTypeConstructor
import org.cangnova.cangjie.cfir.scopes.*
import org.cangnova.cangjie.cfir.session.*
import org.cangnova.cangjie.cfir.symbols.*
import org.cangnova.cangjie.cfir.types.*
import org.cangnova.cangjie.cfir.unwrapSubstitutionOverrides
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.type.model.TypeConstructorMarker

/**
 * 对齐 Kotlin `FirClassSubstitutionScope` 的 use-site substitution scope。
 *
 * 这层负责两件事：
 * 1. 基于接收者具体类型，把来自 class/supertype/extend 的成员声明复制为 substitution override。
 * 2. 让后续调用解析直接看到“已经替换过 owner 类型实参”的成员签名。
 *
 * 这里禁止再把 owner substitutor 透传给 candidate 兜底；substitution override 必须在 providers
 * 层完成，解析层只消费最终成员签名。
 */
class CfirClassSubstitutionScope(
    /**
     * 当前 use-site session。
     */
    private val session: CfirSession,
    /**
     * 被包装的 use-site 成员 scope。
     */
    private val useSiteMemberScope: CfirTypeScope,
    /**
     * 当前 dispatch receiver 具体类型。
     */
    private val dispatchReceiverType: ConeCangJieType,
    /**
     * 可选的替换 owner 类型；父类型替换时与 dispatch receiver 区分。
     */
    private val substitutionOwnerType: ConeCangJieType? = null,
) : CfirTypeScope(),
    CfirFunctionInheritanceScope,
    CfirFunctionInstantiationScope,
    CfirPropertyInheritanceScope,
    CfirCallableLookupProvenanceScope,
    CfirCompilerFieldLookupScope,
    CfirPotentialDirectExtendCallableScope,
    CfirMemberLookupCompletenessScope,
    CfirCjmpMemberSubstitutorProvider,
    CfirLookupCompletenessScope {
    override val lookupIncompleteDiagnostics: List<ConeDiagnostic> get() =
        (useSiteMemberScope as? CfirLookupCompletenessScope)?.lookupIncompleteDiagnostics.orEmpty()

    override fun lookupIncompleteDiagnostics(name: Name): List<ConeDiagnostic> =
        (useSiteMemberScope as? CfirLookupCompletenessScope)?.lookupIncompleteDiagnostics(name).orEmpty()

    /** substitution 只改变成员签名，lookup completeness 来源保持不变。 */
    override val memberLookupBlockers: List<CfirMemberLookupBlocker>
        get() =
            (useSiteMemberScope as? CfirMemberLookupCompletenessScope)
                ?.memberLookupBlockers
                .orEmpty()

    /** 让继承图的声明级 override 比较沿 use-site 包装层读取 CJMP owner 映射。 */
    override fun cjmpMemberOwnerFor(symbol: CfirCallableSymbol<*>): CfirCjmpMemberOwnerProjection? =
        (useSiteMemberScope as? CfirCjmpMemberSubstitutorProvider)?.cjmpMemberOwnerFor(symbol)

    override fun cjmpOwnerSubstitutorFor(symbol: CfirCallableSymbol<*>): ConeSubstitutor? =
        (useSiteMemberScope as? CfirCjmpMemberSubstitutorProvider)
            ?.cjmpOwnerSubstitutorFor(symbol)

    override fun cjmpOwnerSubstitutorFor(
        symbol: CfirCallableSymbol<*>,
        declarationOwnerSubstitutor: ConeSubstitutor,
    ): ConeSubstitutor? =
        (useSiteMemberScope as? CfirCjmpMemberSubstitutorProvider)
            ?.cjmpOwnerSubstitutorFor(symbol, declarationOwnerSubstitutor)

    /**
     * owner 类型参数替换器。
     */
    val substitutor: ConeSubstitutor by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val ownerClassId = dispatchReceiverType.classIdOrPrimitiveClassId
        val concreteOwnerType = ownerClassId?.let(::concreteTypeForOwner)
        val ownerDeclaration =
            ownerClassId
                ?.let { session.symbolProvider.getClassLikeSymbolByClassId(it)?.cfir }
        if (ownerDeclaration != null && concreteOwnerType != null) {
            createClassLikeDeclarationSubstitutor(ownerDeclaration, concreteOwnerType) ?: ConeSubstitutor.Empty
        } else {
            ConeSubstitutor.Empty
        }
    }

    /**
     * 返回当前 scope 对指定 owner 类型参数的实例化结果。
     *
     * 从该 scope 产出的 callable 已经按 [dispatchReceiverType] 构造完成；调用推断阶段必须复用
     * 同一 owner 映射，不能通过 substitution override 的原始声明再次创建 owner fresh variable。
     * 即使结果仍是外层声明的类型参数，也表示该参数已由当前构造类型固定，而不是本次调用待推断参数。
     */
    fun substitutedOwnerTypeParameterOrNull(typeParameterSymbol: CfirTypeParameterSymbol): ConeCangJieType? =
        substitutor.substituteOrNull(typeParameterSymbol.constructType())

    /**
     * 返回当前 scope 对实际 callable 声明 owner 类型参数的最终替换。
     *
     * CJMP 合并成员的物理声明仍归 common owner；构造器候选初始化必须读取与 substitution override
     * 相同的 callable 替换器，才能把 common 参数映射到 specific owner 再映射到构造类型实参。
     */
    fun substitutedCallableOwnerTypeParameterOrNull(
        callableSymbol: CfirCallableSymbol<*>,
        typeParameterSymbol: CfirTypeParameterSymbol,
    ): ConeCangJieType? =
        computeDeclarationOwnerSubstitutor(callableSymbol)
            ?.substituteOrNull(typeParameterSymbol.constructType())

    /**
     * 函数 substitution override 缓存。
     */
    private val functionOverrideCache = mutableMapOf<CfirNamedFunctionSymbol, CfirNamedFunctionSymbol>()

    /**
     * 属性 substitution override 缓存。
     */
    private val propertyOverrideCache = mutableMapOf<CfirPropertySymbol, CfirPropertySymbol>()

    /**
     * 字段变量 substitution override 缓存。
     */
    private val fieldOverrideCache = mutableMapOf<CfirFieldVariableSymbol, CfirFieldVariableSymbol>()

    /**
     * 构造器 substitution override 缓存。
     */
    private val constructorOverrideCache = mutableMapOf<CfirConstructorSymbol, CfirConstructorSymbol>()

    /**
     * enum constructor substitution override 缓存。
     */
    private val enumConstructorOverrideCache = mutableMapOf<CfirEnumConstructorSymbol, CfirEnumConstructorSymbol>()

    /**
     * base scope 替换 wrapper 缓存。
     */
    private val wrappedBaseScopeCache = mutableMapOf<CfirTypeScope, CfirTypeScope>()

    /**
     * owner ClassId 到具体 supertype 的缓存。
     */
    private val concreteSupertypeCache = mutableMapOf<ClassId, ConeCangJieType?>()

    /** 当前固定 substitution scope 只复用同一已完成委托表的投影；新表身份必须重新代换完整载荷。 */
    private class PublishedTableProjection(
        val original: CfirFunctionInstantiationTable,
        val projected: CfirFunctionInstantiationTable,
    )

    private val publishedTableProjections = mutableMapOf<Name, PublishedTableProjection>()

    /**
     * 返回委托 scope callable 名称。
     */
    override fun getCallableNames(): Set<Name> = useSiteMemberScope.getCallableNames()

    /**
     * 返回委托 scope classifier 名称。
     */
    override fun getClassifierNames(): Set<Name> = useSiteMemberScope.getClassifierNames()

    /**
     * 按名称处理替换后的函数。
     */
    override fun processFunctionsByName(
        name: Name,
        processor: (CfirNamedFunctionSymbol) -> Unit,
    ) {
        useSiteMemberScope.processFunctionsByName(name) { original ->
            processor(substituteFunctionSymbol(original))
        }
    }

    /**
     * 处理替换后的函数及其继承来源。
     *
     * 最终 member 与 base scope 随当前 receiver 一起替换；direct-input identity 保持不变，
     * 从而让上层 scope 能判断两个相同最终签名是否来自不同泛型父类型实例。
     */
    override fun processFunctionsByNameWithProvenance(
        name: Name,
        processor: (CfirFunctionInheritanceProvenance) -> Unit,
    ) {
        functionInheritanceDelegate().processFunctionsByNameWithProvenance(name) { provenance ->
            processor(
                provenance.copy(
                    member = substituteFunctionSymbol(provenance.member),
                    baseScope = this@CfirClassSubstitutionScope,
                ),
            )
        }
    }

    /** 只投影已经存储的 ty/structTy，不能由 declaration 重新创建签名或重新执行更新。 */
    override fun publishedFunctionMemberTable(name: Name): CfirFunctionInstantiationTable {
        // 每次读取当前完成产品，不能仅凭名字复用旧语义输入或缓存未完成的投影。
        val original = instantiationDelegate().publishedFunctionMemberTable(name)
        publishedTableProjections[name]?.takeIf { it.original === original }?.let { return it.projected }
        val projected = projectInstantiationTable(original)
        publishedTableProjections[name] = PublishedTableProjection(original, projected)
        return projected
    }

    override fun inheritedFunctionMemberTable(
        name: Name,
        useSiteOwner: CfirDeclaration,
    ): CfirFunctionInstantiationTable = projectInstantiationTable(instantiationDelegate().inheritedFunctionMemberTable(name, useSiteOwner))

    override fun functionInstantiationTable(name: Name): CfirFunctionInstantiationTable =
        projectInstantiationTable(instantiationDelegate().functionInstantiationTable(name))

    override fun constructorInstantiationTable(): CfirFunctionInstantiationTable =
        projectInstantiationTable(instantiationDelegate().constructorInstantiationTable())

    private fun instantiationDelegate(): CfirFunctionInstantiationScope =
        checkNotNull(useSiteMemberScope as? CfirFunctionInstantiationScope) {
            "Instantiation substitution requires a stored member table: $useSiteMemberScope"
        }

    private fun projectInstantiationTable(table: CfirFunctionInstantiationTable): CfirFunctionInstantiationTable =
        table.projectStoredFunctionTypes(substitutor, this)

    /**
     * 转发归并前的继承输入，并仅替换成员签名；来源身份保持底层 scope 的结果。
     */
    override fun processUnmergedInheritedFunctionsByNameWithProvenance(
        name: Name,
        processor: (CfirFunctionInheritanceProvenance) -> Unit,
    ) {
        functionInheritanceDelegate().processUnmergedInheritedFunctionsByNameWithProvenance(name) { provenance ->
            processor(
                provenance.copy(
                    member = substituteFunctionSymbol(provenance.member),
                    baseScope = this@CfirClassSubstitutionScope,
                ),
            )
        }
    }

    /**
     * 按名称处理替换后的属性。
     */
    override fun processPropertiesByName(
        name: Name,
        processor: (CfirPropertySymbol) -> Unit,
    ) {
        useSiteMemberScope.processPropertiesByName(name) { original ->
            processor(substitutePropertySymbol(original))
        }
    }

    override fun processPropertiesByNameWithProvenance(
        name: Name,
        processor: (CfirPropertyInheritanceProvenance) -> Unit,
    ) {
        checkNotNull(useSiteMemberScope as? CfirPropertyInheritanceScope)
            .processPropertiesByNameWithProvenance(name) { original ->
                processor(
                    original.copy(
                        member = substitutePropertySymbol(original.member),
                        baseScope = this@CfirClassSubstitutionScope,
                    ),
                )
            }
    }

    /** 透传并替换归并前的父属性输入。 */
    override fun processUnmergedInheritedPropertiesByNameWithProvenance(
        name: Name,
        processor: (CfirPropertyInheritanceProvenance) -> Unit,
    ) {
        val inheritanceScope = useSiteMemberScope as? CfirPropertyInheritanceScope ?: return
        inheritanceScope.processUnmergedInheritedPropertiesByNameWithProvenance(name) { original ->
            processor(
                original.copy(
                    member = substitutePropertySymbol(original.member),
                    baseScope = this@CfirClassSubstitutionScope,
                ),
            )
        }
    }

    /**
     * 按名称处理替换后的变量。
     *
     * 类型替换作用域是 `CaType.scope` 的实际返回类型；只覆写 `processCallablesByName`
     * 与 `processPropertiesByName` 会让按变量族查询的调用方（Analysis 的
     * `getCallableSymbols` 走本入口）在成员补全里完全拿不到字段与成员变量。
     */
    override fun processVariablesByName(
        name: Name,
        processor: (CfirVariableSymbol<*>) -> Unit,
    ) {
        useSiteMemberScope.processVariablesByName(name) { original ->
            // `CfirVariableSymbol` 在字段形态下是 `CfirFieldVariableSymbol`，替换后类型不变。
            processor(substituteCallableSymbol(original) as CfirVariableSymbol<*>)
        }
    }

    /**
     * classifier 不需要 substitution override，直接透传。
     */
    override fun processClassifiersByName(
        name: Name,
        processor: (CfirClassLikeSymbol<*>) -> Unit,
    ) {
        useSiteMemberScope.processClassifiersByName(name, processor)
    }

    /**
     * 透传嵌套 classifier 时合并底层 scope 与当前具体 owner 的替换器。
     */
    override fun processClassifiersByNameWithSubstitution(
        name: Name,
        processor: (CfirClassifierSymbol<*>, ConeSubstitutor) -> Unit,
    ) {
        useSiteMemberScope.processClassifiersByNameWithSubstitution(name) { classifier, delegateSubstitutor ->
            val effectiveSubstitutor =
                when {
                    delegateSubstitutor === ConeSubstitutor.Empty -> substitutor
                    substitutor === ConeSubstitutor.Empty -> delegateSubstitutor
                    else -> ChainedSubstitutor(delegateSubstitutor, substitutor)
                }
            processor(classifier, effectiveSubstitutor)
        }
    }

    /**
     * 处理替换后的声明构造器。
     */
    override fun processDeclaredConstructors(processor: (CfirConstructorSymbol) -> Unit) {
        useSiteMemberScope.processDeclaredConstructors { original ->
            processor(substituteConstructorSymbol(original))
        }
    }

    /**
     * 按名称处理替换后的 callable。
     */
    override fun processCallablesByName(
        name: Name,
        processor: (CfirCallableSymbol<*>) -> Unit,
    ) {
        useSiteMemberScope.processCallablesByName(name) { original ->
            processor(substituteCallableSymbol(original))
        }
    }

    /**
     * 透传当前 class 声明的非类型绑定，保留对外层 classifier 的词法遮蔽语义。
     */
    override fun processOwnNonTypeBindingsByName(
        name: Name,
        processor: (CfirCallableSymbol<*>) -> Unit,
    ) {
        useSiteMemberScope.processOwnNonTypeBindingsByName(name, processor)
    }

    /** 编译器字段查找在同一替换层保留实际 owner 与声明来源，不重新构造父图。 */
    override fun processCompilerFieldsByName(
        name: Name,
        useSiteFile: CfirFile,
        processor: (CfirCompilerFieldLookupCandidate) -> Unit,
    ) {
        val lookup =
            useSiteMemberScope as? CfirCompilerFieldLookupScope
                ?: error("Compiler field substitution requires the prepared lookup scope")
        lookup.processCompilerFieldsByName(name, useSiteFile) { candidate ->
            val callable = candidate.symbol as? CfirCallableSymbol<*>
            processor(
                candidate.copy(
                    symbol = if (callable == null) candidate.symbol else substituteCallableSymbol(callable),
                    ownerType = candidate.ownerType?.let(substitutor::substituteOrSelf),
                ),
            )
        }
    }

    /** 替换 callable 后保留底层 effective member graph 的来源身份。 */
    override fun processCallablesByNameWithLookupProvenance(
        name: Name,
        processor: (CfirCallableWithLookupProvenance) -> Unit,
    ) {
        useSiteMemberScope.processCallablesByNameWithLookupProvenance(name) { candidate ->
            processor(
                candidate.copy(
                    symbol = substituteCallableSymbol(candidate.symbol),
                    provenance =
                        candidate.provenance.copy(
                            referenceContextType = substitutionOwnerType ?: dispatchReceiverType,
                        ),
                ),
            )
        }
    }

    /** 原始直接 extend 候选仍由底层 use-site scope 按 target index 供给。 */
    override fun processPotentialDirectExtendCallablesByName(
        name: Name,
        processor: (CfirCallableWithLookupProvenance) -> Unit,
    ) {
        (useSiteMemberScope as? CfirPotentialDirectExtendCallableScope)
            ?.processPotentialDirectExtendCallablesByName(name, processor)
    }

    /**
     * 处理替换后函数的直接覆盖链。
     */
    override fun processDirectOverriddenFunctionsWithBaseScope(
        functionSymbol: CfirNamedFunctionSymbol,
        processor: (CfirNamedFunctionSymbol, CfirTypeScope) -> ProcessorAction,
    ): ProcessorAction {
        val original = functionSymbol.originalForSubstitutionOverride as? CfirNamedFunctionSymbol
        return when {
            original == null || original !in functionOverrideCache -> {
                useSiteMemberScope.processDirectOverriddenFunctionsWithBaseScope(functionSymbol, processor)
            }

            processor(original, useSiteMemberScope) == ProcessorAction.STOP -> {
                ProcessorAction.STOP
            }

            else -> {
                ProcessorAction.NONE
            }
        }
    }

    /**
     * 处理替换后函数的直接覆盖输入，并保留底层 use-site scope 计算出的来源身份。
     */
    override fun processDirectOverriddenFunctionsWithProvenance(
        functionSymbol: CfirNamedFunctionSymbol,
        processor: (CfirFunctionInheritanceProvenance) -> ProcessorAction,
    ): ProcessorAction {
        val original = functionSymbol.originalForSubstitutionOverride as? CfirNamedFunctionSymbol
        if (original == null || original !in functionOverrideCache) {
            return functionInheritanceDelegate()
                .processDirectOverriddenFunctionsWithProvenance(functionSymbol, processor)
        }

        val originalProvenances = findVisibleFunctionProvenances(original)
        for (originalProvenance in originalProvenances) {
            if (processor(originalProvenance) == ProcessorAction.STOP) {
                return ProcessorAction.STOP
            }
        }
        return ProcessorAction.NONE
    }

    /**
     * 处理替换后属性的直接覆盖链。
     */
    override fun processDirectOverriddenPropertiesWithBaseScope(
        propertySymbol: CfirPropertySymbol,
        processor: (CfirPropertySymbol, CfirTypeScope) -> ProcessorAction,
    ): ProcessorAction {
        val original = propertySymbol.originalForSubstitutionOverride as? CfirPropertySymbol
        return when {
            original == null || original !in propertyOverrideCache -> {
                useSiteMemberScope.processDirectOverriddenPropertiesWithBaseScope(propertySymbol, processor)
            }

            processor(original, useSiteMemberScope) == ProcessorAction.STOP -> {
                ProcessorAction.STOP
            }

            else -> {
                ProcessorAction.NONE
            }
        }
    }

    /**
     * 替换委托 scope 的 session 后重建 substitution scope。
     */
    override fun withReplacedSessionOrNull(
        newSession: CfirSession,
        newScopeSession: ScopeSession,
    ): CfirTypeScope? {
        val replacedScope = useSiteMemberScope.withReplacedSessionOrNull(newSession, newScopeSession) ?: return null
        return CfirClassSubstitutionScope(newSession, replacedScope, dispatchReceiverType, substitutionOwnerType)
    }

    /**
     * 将 base scope 包装成当前 receiver 类型下的 substitution scope。
     */
    private fun substitutedBaseScope(baseScope: CfirTypeScope): CfirTypeScope {
        if (baseScope === useSiteMemberScope) return this
        return synchronized(wrappedBaseScopeCache) {
            wrappedBaseScopeCache.getOrPut(baseScope) {
                CfirClassSubstitutionScope(session, baseScope, dispatchReceiverType, substitutionOwnerType)
            }
        }
    }

    /**
     * 返回底层 scope 的函数继承来源能力。
     */
    private fun functionInheritanceDelegate(): CfirFunctionInheritanceScope =
        checkNotNull(useSiteMemberScope as? CfirFunctionInheritanceScope) {
            "Substitution scope delegate does not preserve function inheritance provenance: $useSiteMemberScope"
        }

    /**
     * 在底层最终可见函数中收集 [functionSymbol] 的全部来源结果。
     */
    private fun findVisibleFunctionProvenances(functionSymbol: CfirNamedFunctionSymbol): Collection<CfirFunctionInheritanceProvenance> {
        val matches = linkedSetOf<CfirFunctionInheritanceProvenance>()
        functionInheritanceDelegate().processFunctionsByNameWithProvenance(functionSymbol.name) { provenance ->
            if (provenance.member == functionSymbol) {
                matches += provenance
            }
        }
        check(matches.isNotEmpty()) {
            "Missing function inheritance provenance for $functionSymbol in $useSiteMemberScope"
        }
        return matches
    }

    /**
     * 根据 callable symbol 具体类型创建或返回 substitution override。
     */
    private fun substituteCallableSymbol(symbol: CfirCallableSymbol<*>): CfirCallableSymbol<*> =
        when (symbol) {
            is CfirNamedFunctionSymbol -> substituteFunctionSymbol(symbol)
            is CfirPropertySymbol -> substitutePropertySymbol(symbol)
            is CfirFieldVariableSymbol -> substituteFieldSymbol(symbol)
            is CfirEnumConstructorSymbol -> substituteEnumConstructorSymbol(symbol)
            else -> symbol
        }

    /**
     * 替换函数 symbol。
     */
    private fun substituteFunctionSymbol(symbol: CfirNamedFunctionSymbol): CfirNamedFunctionSymbol =
        synchronized(functionOverrideCache) {
            functionOverrideCache.getOrPut(symbol) {
                createSubstitutedFunctionSymbol(symbol)
            }
        }

    /**
     * 替换属性 symbol。
     */
    private fun substitutePropertySymbol(symbol: CfirPropertySymbol): CfirPropertySymbol =
        synchronized(propertyOverrideCache) {
            propertyOverrideCache.getOrPut(symbol) {
                createSubstitutedPropertySymbol(symbol)
            }
        }

    /**
     * 替换字段变量 symbol。
     */
    private fun substituteFieldSymbol(symbol: CfirFieldVariableSymbol): CfirFieldVariableSymbol =
        synchronized(fieldOverrideCache) {
            fieldOverrideCache.getOrPut(symbol) {
                createSubstitutedFieldSymbol(symbol)
            }
        }

    /**
     * 替换构造器 symbol。
     */
    private fun substituteConstructorSymbol(symbol: CfirConstructorSymbol): CfirConstructorSymbol =
        synchronized(constructorOverrideCache) {
            constructorOverrideCache.getOrPut(symbol) {
                createSubstitutedConstructorSymbol(symbol)
            }
        }

    /**
     * 替换 enum constructor symbol。
     */
    private fun substituteEnumConstructorSymbol(symbol: CfirEnumConstructorSymbol): CfirEnumConstructorSymbol =
        synchronized(enumConstructorOverrideCache) {
            enumConstructorOverrideCache.getOrPut(symbol) {
                createSubstitutedEnumConstructorSymbol(symbol)
            }
        }

    /** 创建函数 substitution override；参数、默认值和正文所有权由共同工厂决定。 */
    private fun createSubstitutedFunctionSymbol(symbol: CfirNamedFunctionSymbol): CfirNamedFunctionSymbol {
        val ownerSubstitutor = computeCallableSubstitutor(symbol)
        if (ownerSubstitutor === ConeSubstitutor.Empty || ownerSubstitutor == null) return symbol

        symbol.lazyResolveToPhase(CfirResolvePhase.STATUS)
        val declaration = symbol.cfir
        val copiedSymbol = CfirFakeOverrideGenerator.createSymbolForSubstitutionOverride(symbol)
        val data = declaration.createSubstitutedTypeParameters(copiedSymbol, ownerSubstitutor)
        val returnTypeData = declaration.substitutedReturnTypeData(symbol, data.substitutor)
        return CfirFakeOverrideGenerator.createSubstitutionOverrideFunction(
            session,
            copiedSymbol,
            declaration,
            derivedClassLookupTag(),
            substituteDispatchReceiverType(declaration.dispatchReceiverType, data.substitutor),
            substitutionOverrideOrigin(symbol),
            newReturnType = returnTypeData.typeRef.coneTypeOrNull,
            newParameterTypes = substitutedParameterTypes(declaration.valueParameters, data.substitutor),
            newTypeParameters = data.typeParameters.filterIsInstance<CfirTypeParameter>(),
            callableCopySubstitutionForTypeUpdater = returnTypeData.deferredReturnType,
        )
    }

    /** 创建属性签名，getter/setter 的 propertySymbol 和参数 owner 与新属性一同发布。 */
    private fun createSubstitutedPropertySymbol(symbol: CfirPropertySymbol): CfirPropertySymbol {
        val ownerSubstitutor = computeCallableSubstitutor(symbol)
        if (ownerSubstitutor === ConeSubstitutor.Empty || ownerSubstitutor == null) return symbol

        symbol.lazyResolveToPhase(CfirResolvePhase.STATUS)
        val declaration = symbol.cfir
        val copiedSymbol = CfirFakeOverrideGenerator.createSymbolForSubstitutionOverride(symbol)
        val data = declaration.createSubstitutedTypeParameters(copiedSymbol, ownerSubstitutor)
        val returnTypeData = declaration.substitutedReturnTypeData(symbol, data.substitutor)
        return CfirFakeOverrideGenerator.createSubstitutionOverrideProperty(
            session,
            copiedSymbol,
            declaration,
            derivedClassLookupTag(),
            substituteDispatchReceiverType(declaration.dispatchReceiverType, data.substitutor),
            substitutionOverrideOrigin(symbol),
            newReturnType = returnTypeData.typeRef.coneTypeOrNull,
            newTypeParameters = data.typeParameters.filterIsInstance<CfirTypeParameter>(),
            callableCopySubstitutionForTypeUpdater = returnTypeData.deferredReturnType,
        )
    }

    /** 字段的替换只产生签名，原 initializer 继续由原字段拥有。 */
    private fun createSubstitutedFieldSymbol(symbol: CfirFieldVariableSymbol): CfirFieldVariableSymbol {
        val ownerSubstitutor = computeCallableSubstitutor(symbol)
        if (ownerSubstitutor === ConeSubstitutor.Empty || ownerSubstitutor == null) return symbol

        symbol.lazyResolveToPhase(CfirResolvePhase.STATUS)
        val declaration = symbol.cfir
        val copiedSymbol = CfirFieldVariableSymbol(symbol.callableId)
        val data = declaration.createSubstitutedTypeParameters(copiedSymbol, ownerSubstitutor)
        val returnTypeData = declaration.substitutedReturnTypeData(symbol, data.substitutor)
        CfirFakeOverrideGenerator.createCopyForCfirField(
            copiedSymbol,
            declaration,
            derivedClassLookupTag(),
            session,
            substitutionOverrideOrigin(symbol),
            substituteDispatchReceiverType(declaration.dispatchReceiverType, data.substitutor),
            newTypeParameters = data.typeParameters.filterIsInstance<CfirTypeParameter>(),
            newReturnType = returnTypeData.typeRef.coneTypeOrNull,
            deferredReturnTypeCalculation = returnTypeData.deferredReturnType,
        )
        return copiedSymbol
    }

    /** 构造器不参加 override 的默认继承，工厂使用 typed stub 保留默认值存在性。 */
    private fun createSubstitutedConstructorSymbol(symbol: CfirConstructorSymbol): CfirConstructorSymbol {
        val ownerSubstitutor = computeCallableSubstitutor(symbol)
        if (ownerSubstitutor === ConeSubstitutor.Empty || ownerSubstitutor == null) return symbol

        symbol.lazyResolveToPhase(CfirResolvePhase.STATUS)
        val declaration = symbol.cfir
        val copiedSymbol = CfirConstructorSymbol(symbol.callableId)
        val data = declaration.createSubstitutedTypeParameters(copiedSymbol, ownerSubstitutor)
        val returnTypeData = declaration.substitutedReturnTypeData(symbol, data.substitutor)
        CfirFakeOverrideGenerator.createCopyForCfirConstructor(
            copiedSymbol,
            session,
            declaration,
            derivedClassLookupTag(),
            substitutionOverrideOrigin(symbol),
            substituteDispatchReceiverType(declaration.dispatchReceiverType, data.substitutor),
            returnTypeData.typeRef.coneTypeOrNull,
            substitutedParameterTypes(declaration.valueParameters, data.substitutor),
            data.typeParameters,
            returnTypeData.deferredReturnType,
        )
        return copiedSymbol
    }

    /** enum constructor 保留仓颉独立声明种类，参数经同一工厂获得 fresh 身份和 owner。 */
    private fun createSubstitutedEnumConstructorSymbol(symbol: CfirEnumConstructorSymbol): CfirEnumConstructorSymbol {
        val ownerSubstitutor = computeCallableSubstitutor(symbol)
        if (ownerSubstitutor === ConeSubstitutor.Empty || ownerSubstitutor == null) return symbol

        symbol.lazyResolveToPhase(CfirResolvePhase.STATUS)
        val declaration = symbol.cfir
        val copiedSymbol = CfirEnumConstructorSymbol(symbol.callableId)
        // enum constructor 的类型参数引用归实际 enum 声明。复制签名时只应用 owner 替换。
        val returnTypeData = declaration.substitutedReturnTypeData(symbol, ownerSubstitutor)
        CfirFakeOverrideGenerator.createCopyForCfirEnumConstructor(
            copiedSymbol,
            declaration,
            session,
            substitutionOverrideOrigin(symbol),
            substituteDispatchReceiverType(declaration.dispatchReceiverType, ownerSubstitutor),
            returnTypeData.typeRef.coneTypeOrNull,
            substitutedParameterTypes(declaration.valueParameters, ownerSubstitutor),
            declaration.typeParameters,
            returnTypeData.deferredReturnType,
        )
        return copiedSymbol
    }

    private fun derivedClassLookupTag(): ConeClassLikeLookupTag? =
        dispatchReceiverType.classIdOrPrimitiveClassId?.let(::ConeClassLikeLookupTagImpl)

    private fun substitutedParameterTypes(
        parameters: List<CfirValueParameter>,
        substitutor: ConeSubstitutor,
    ): List<ConeCangJieType?> = parameters.map { substitutor.substituteOrNull(checkNotNull(it.returnTypeRef.coneTypeOrNull)) }

    /**
     * 返回类型替换结果。
     *
     * @property typeRef 替换后的 return type ref。
     * @property deferredReturnType 若原返回类型未解析，则保存延迟替换任务。
     */
    private data class ReturnTypeData(
        /**
         * 替换后的 return type ref。
         */
        val typeRef: CfirTypeRef,
        /**
         * 原返回类型尚未解析时保留的延迟替换任务。
         */
        val deferredReturnType: DeferredReturnTypeOfSubstitution?,
    )

    /**
     * callable 自身类型参数替换结果。
     *
     * @property typeParameters 新建的类型参数列表。
     * @property substitutor 同时覆盖 callable 类型参数和 owner 类型参数的替换器。
     */
    private data class TypeParameterSubstitutionData(
        /**
         * 为 substitution override 新建的 callable 类型参数列表。
         */
        val typeParameters: List<CfirTypeParameterRef>,
        /**
         * 同时覆盖 callable 自身类型参数与 owner 类型参数的替换器。
         */
        val substitutor: ConeSubstitutor,
    )

    /**
     * 对齐 Kotlin `FirClassSubstitutionScope.createSubstitutedData`：
     * 跨 owner 的 substitution override 才强制重新创建 callable 类型参数；
     * 同一 owner 的实例化保留原参数身份，避免把调用处外层参数再次捕获为构造器副本。
     */
    private fun CfirCallableDeclaration.createSubstitutedTypeParameters(
        copiedSymbol: CfirBasedSymbol<*>,
        ownerSubstitutor: ConeSubstitutor,
    ): TypeParameterSubstitutionData {
        val memberOwnerType =
            if (this is CfirConstructor) returnTypeRef.coneTypeOrNull else dispatchReceiverType
        val memberOwnerLookupTag = memberOwnerType?.substitutionOwnerLookupTagOrNull()
        val substitutedOwnerLookupTag = this@CfirClassSubstitutionScope.dispatchReceiverType.substitutionOwnerLookupTagOrNull()
        val (newTypeParameters, substitutor) =
            CfirFakeOverrideGenerator.createNewTypeParametersAndSubstitutor(
                session,
                this,
                copiedSymbol,
                ownerSubstitutor,
                substitutionOverrideOrigin(symbol),
                forceTypeParametersRecreation =
                    memberOwnerLookupTag == null ||
                        substitutedOwnerLookupTag == null || substitutedOwnerLookupTag != memberOwnerLookupTag,
            )
        return TypeParameterSubstitutionData(newTypeParameters, substitutor)
    }

    /** class、struct、enum 保留真实 lookup tag；primitive 的名义 owner 使用既有内建 ClassId。 */
    private fun ConeCangJieType.substitutionOwnerLookupTagOrNull(): ConeClassLikeLookupTag? =
        when (this) {
            is ConeLookupTagBasedType -> lookupTag as? ConeClassLikeLookupTag
            else -> classIdOrPrimitiveClassId?.let(::ConeClassLikeLookupTagImpl)
        }

    /**
     * 计算 callable 返回类型替换数据。
     */
    private fun CfirCallableDeclaration.substitutedReturnTypeData(
        symbol: CfirCallableSymbol<*>,
        substitutor: ConeSubstitutor,
    ): ReturnTypeData {
        val resolvedTypeRef = returnTypeRef as? CfirResolvedTypeRef
        if (resolvedTypeRef != null) {
            return ReturnTypeData(substituteTypeRef(resolvedTypeRef, substitutor), deferredReturnType = null)
        }

        return ReturnTypeData(
            typeRef = returnTypeRef,
            deferredReturnType = DeferredReturnTypeOfSubstitution(substitutor, symbol),
        )
    }

    /**
     * 替换 dispatch receiver 类型。
     */
    private fun substituteDispatchReceiverType(
        type: ConeSimpleCangJieType?,
        substitutor: ConeSubstitutor,
    ): ConeSimpleCangJieType? {
        if (type == null) return null
        return substitutor.substituteOrSelf(type) as ConeSimpleCangJieType
    }

    /**
     * 替换 resolved type ref。
     */
    private fun substituteTypeRef(
        typeRef: CfirResolvedTypeRef,
        substitutor: ConeSubstitutor,
    ): CfirResolvedTypeRef {
        val substitutedType = substitutor.substituteOrSelf(typeRef.coneType)
        return typeRef.withReplacedSourceAndType(typeRef.source, substitutedType)
    }

    /**
     * 计算 substitution override 的声明 origin。
     */
    private fun substitutionOverrideOrigin(symbol: CfirCallableSymbol<*>): CfirDeclarationOrigin.SubstitutionOverride {
        val ownerExtend = symbol.getContainingExtend()
        if (ownerExtend != null) {
            val ownerClassId =
                (ownerExtend.extendedTypeRef as? CfirResolvedTypeRef)
                    ?.coneType
                    ?.classIdOrPrimitiveClassId
            return if (ownerClassId != null && ownerClassId == dispatchReceiverType.classIdOrPrimitiveClassId) {
                CfirDeclarationOrigin.SubstitutionOverride.CallSite
            } else {
                CfirDeclarationOrigin.SubstitutionOverride.DeclarationSite
            }
        }

        val ownerClassId = ownerClassIdForCallable(symbol)
        return if (ownerClassId != null && ownerClassId == dispatchReceiverType.classIdOrPrimitiveClassId) {
            CfirDeclarationOrigin.SubstitutionOverride.CallSite
        } else {
            CfirDeclarationOrigin.SubstitutionOverride.DeclarationSite
        }
    }

    /**
     * 计算 callable 使用的 owner substitutor。
     */
    private fun computeCallableSubstitutor(symbol: CfirCallableSymbol<*>): ConeSubstitutor? {
        // 继承 scope 已投影的签名处于当前声明域；再次按 physical owner 重建映射
        // 无法替换其中的 provenance 参数。对位 K2，在这一层只应用当前 scope 的实际映射。
        if (symbol.unwrapSubstitutionOverrides() !== symbol) return substitutor
        return computeDeclarationOwnerSubstitutor(symbol)
    }

    /** 原始 owner 参数查询和未投影的声明签名共用 physical → logical → actual 的单次映射。 */
    private fun computeDeclarationOwnerSubstitutor(symbol: CfirCallableSymbol<*>): ConeSubstitutor? {
        val receiverType = substitutionOwnerType ?: dispatchReceiverType
        // 父 scope 的成员 owner 与 dispatch owner 可以不同：先按真实成员 owner 的
        // provenance 类型建立 logical → use-site 映射，再让 family 映射 physical 参数。
        val declarationOwnerSubstitutor = createCallableOwnerUseSiteSubstitutor(session, symbol, receiverType)
        return (useSiteMemberScope as? CfirCjmpMemberSubstitutorProvider)
            ?.cjmpOwnerSubstitutorFor(symbol, declarationOwnerSubstitutor)
            ?: declarationOwnerSubstitutor
    }

    /**
     * 返回 callable 所属 owner class id。
     */
    private fun ownerClassIdForCallable(symbol: CfirCallableSymbol<*>): ClassId? =
        symbol.getContainingClass()?.classId
            ?: (symbol as? CfirEnumConstructorSymbol)?.let {
                dispatchReceiverType.expandedClassIdOrPrimitiveClassId
            }

    /**
     * 返回 [ownerClassId] 在当前 receiver 继承链中的具体类型。
     */
    private fun concreteTypeForOwner(ownerClassId: ClassId): ConeCangJieType? {
        substitutionOwnerType
            ?.takeIf { it.classIdOrPrimitiveClassId == ownerClassId }
            ?.let { return it }
        substitutionOwnerType
            ?.let { findConcreteTypeInHierarchy(it, ownerClassId) }
            ?.let { return it }

        return synchronized(concreteSupertypeCache) {
            concreteSupertypeCache.getOrPut(ownerClassId) {
                findConcreteTypeInHierarchy(dispatchReceiverType, ownerClassId)
            }
        }
    }

    /**
     * 在继承链中查找目标 class id 对应的具体类型。
     */
    private fun findConcreteTypeInHierarchy(
        rootType: ConeCangJieType,
        targetClassId: ClassId,
    ): ConeCangJieType? {
        if (rootType.classIdOrPrimitiveClassId == targetClassId) return rootType

        val queue = ArrayDeque<ConeCangJieType>()
        val visited = linkedSetOf<ConeCangJieType>()
        queue += rootType

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (!visited.add(current)) continue
            if (current.classIdOrPrimitiveClassId == targetClassId) return current
            queue.addAll(session.typeAwareSupertypeProviderOrNull?.getDirectSupertypes(current).orEmpty())
        }

        return null
    }

    /**
     * 为 class-like declaration 创建类型参数替换器。
     */
    private fun createClassLikeDeclarationSubstitutor(
        declaration: CfirClassLikeDeclaration,
        concreteType: ConeCangJieType,
    ): ConeSubstitutor? {
        if (concreteType !is ConeLookupTagBasedType) return null
        if (declaration.typeParameters.isEmpty()) return ConeSubstitutor.Empty
        val arguments = concreteType.declarationTypeArguments()
        if (declaration.typeParameters.size != arguments.size) return null

        val replacements: Map<TypeConstructorMarker, ConeCangJieType> =
            declaration.typeParameters.zip(arguments).associate { (typeParameter, argument) ->
                typeParameter.symbol.toLookupTag() to argument.type
            }
        return replacements.takeIf { it.isNotEmpty() }?.let { createTypeSubstitutorByTypeConstructor(it, session.typeContext, false) }
            ?: ConeSubstitutor.Empty
    }

    /**
     * 返回调试文本。
     */
    override fun toString(): String = "Substitution scope for [$useSiteMemberScope] on $dispatchReceiverType"
}

/**
 * 对 substitution override 做统一“回到原始声明”的入口。
 *
 * 解析阶段允许看到替换后的签名壳，但 owner/file/visibility 等元数据
 * 必须回到原始声明上计算，否则同一成员会在不同前端路径下得到不同语义。
 */
@Suppress("UNCHECKED_CAST")
internal inline fun <reified S : CfirCallableSymbol<*>> S.unwrapOriginalForSubstitutionOverride(): S = unwrapSubstitutionOverrides()

/**
 * substitution override 的返回类型延迟替换。
 *
 * 原始成员返回类型可能仍处于隐式推断阶段；copy 创建阶段只记录替换规则，
 * 后续由当前阶段的 [CallableCopyTypeCalculator] 推进原始声明并完成替换。
 */
internal class DeferredReturnTypeOfSubstitution(
    /**
     * use-site substitution override 需要应用到原始返回类型上的替换器。
     */
    private val substitutor: ConeSubstitutor,
    /**
     * 原始 callable symbol，延迟计算时通过它推进真实返回类型。
     */
    private val baseSymbol: CfirCallableSymbol<*>,
) : DeferredCallableCopyReturnType() {
    /**
     * 推进原始返回类型计算并替换为当前 use-site 类型。
     */
    override fun computeReturnType(calc: CallableCopyTypeCalculator): ConeCangJieType? {
        val baseDeclaration = baseSymbol.cfir
        val baseReturnType = calc.computeReturnTypeOrNull(baseDeclaration) ?: return null
        return substitutor.substituteOrSelf(baseReturnType)
    }

    /**
     * 返回调试文本。
     */
    override fun toString(): String = "DeferredReturnTypeOfSubstitution(substitutor=$substitutor, baseSymbol=$baseSymbol)"
}
