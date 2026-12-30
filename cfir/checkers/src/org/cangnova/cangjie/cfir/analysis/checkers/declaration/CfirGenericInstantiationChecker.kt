package org.cangnova.cangjie.cfir.analysis.checkers.declaration

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.analysis.checkers.CjmpGate
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext
import org.cangnova.cangjie.cfir.analysis.checkers.context.accessContext
import org.cangnova.cangjie.cfir.analysis.checkers.firstCharacterDiagnosticSource
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors
import org.cangnova.cangjie.cfir.calls.resolvedQualifierClassifier
import org.cangnova.cangjie.cfir.common.moduleData
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirMemberDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.CfirTypeAlias
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameter
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameterRef
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameterRefsOwner
import org.cangnova.cangjie.cfir.declarations.cjoDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.isFromCommonPart
import org.cangnova.cangjie.cfir.diagnostic.ConeDiagnosticWithSingleCandidate
import org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticRelatedInformation
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticReporter
import org.cangnova.cangjie.cfir.diagnostics.SourceElementPositioningStrategies
import org.cangnova.cangjie.cfir.diagnostics.reportOn
import org.cangnova.cangjie.cfir.diagnostics.reportOnWithRelatedInformation
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCall
import org.cangnova.cangjie.cfir.expressions.CfirQualifiedAccessExpression
import org.cangnova.cangjie.cfir.references.CfirNamedReferenceWithCandidateBase
import org.cangnova.cangjie.cfir.references.CfirResolvedErrorReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.resolve.fullyExpandedTypeUsingAbbreviation
import org.cangnova.cangjie.cfir.resolve.providers.CfirAccessKind
import org.cangnova.cangjie.cfir.resolve.providers.CfirAccessibilityResult
import org.cangnova.cangjie.cfir.resolve.providers.DeclaredSupertypeClassification
import org.cangnova.cangjie.cfir.resolve.providers.cfirProvider
import org.cangnova.cangjie.cfir.resolve.providers.classifyDeclaredSupertype
import org.cangnova.cangjie.cfir.resolve.providers.createExtendDeclarationSubstitution
import org.cangnova.cangjie.cfir.resolve.providers.findExtendDeclarationSubstitution
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor
import org.cangnova.cangjie.cfir.resolve.substitution.asCone
import org.cangnova.cangjie.cfir.resolve.substitution.createTypeSubstitutorByTypeConstructor
import org.cangnova.cangjie.cfir.resolve.toOwningClassLikeSymbol
import org.cangnova.cangjie.cfir.resolve.toSymbol
import org.cangnova.cangjie.cfir.scopes.CfirCallableLookupProvenance
import org.cangnova.cangjie.cfir.scopes.CfirCangJieScopeProvider
import org.cangnova.cangjie.cfir.scopes.CfirFunctionInstantiationScope
import org.cangnova.cangjie.cfir.scopes.CfirFunctionInstantiationTable
import org.cangnova.cangjie.cfir.scopes.CfirInstantiationMemberIdentity
import org.cangnova.cangjie.cfir.scopes.CfirMemberScopeOwner
import org.cangnova.cangjie.cfir.scopes.CfirTypeScope
import org.cangnova.cangjie.cfir.scopes.impl.CfirCjmpMemberScopeView
import org.cangnova.cangjie.cfir.scopes.impl.CfirClassSubstitutionScope
import org.cangnova.cangjie.cfir.scopes.impl.CfirClassUseSiteMemberScope
import org.cangnova.cangjie.cfir.scopes.impl.typeAliasConstructorInfo
import org.cangnova.cangjie.cfir.scopes.instantiationExtendOwners
import org.cangnova.cangjie.cfir.scopes.instantiationRelatedMemberExtends
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.accessibilityChecker
import org.cangnova.cangjie.cfir.session.cangjieScopeProvider
import org.cangnova.cangjie.cfir.session.cjmpFamilyAggregate
import org.cangnova.cangjie.cfir.session.cjmpSettings
import org.cangnova.cangjie.cfir.session.directSupertypeProviderOrNull
import org.cangnova.cangjie.cfir.session.extendProvider
import org.cangnova.cangjie.cfir.session.extendRuleQueryService
import org.cangnova.cangjie.cfir.session.services.CfirExtendTargetKey
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirInterfaceSymbol
import org.cangnova.cangjie.cfir.symbols.CfirStructSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeParameterSymbol
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterLookupTag
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterType
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterTypeImpl
import org.cangnova.cangjie.cfir.symbols.constructType
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhaseWithCallableMembers
import org.cangnova.cangjie.cfir.symbols.toLookupTag
import org.cangnova.cangjie.cfir.types.CfirErrorTypeRef
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.CfirTypeRefOrigin
import org.cangnova.cangjie.cfir.types.CfirUserTypeRef
import org.cangnova.cangjie.cfir.types.ConeCStringType
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.ConeClassifierType
import org.cangnova.cangjie.cfir.types.ConeEnumType
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.ConeFunctionType
import org.cangnova.cangjie.cfir.types.ConeIntersectionType
import org.cangnova.cangjie.cfir.types.ConeLookupTagBasedType
import org.cangnova.cangjie.cfir.types.ConePointerType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.ConeQuestType
import org.cangnova.cangjie.cfir.types.ConeStructType
import org.cangnova.cangjie.cfir.types.ConeTupleType
import org.cangnova.cangjie.cfir.types.ConeTypeVariableType
import org.cangnova.cangjie.cfir.types.ConeUnionType
import org.cangnova.cangjie.cfir.types.ConeVArrayType
import org.cangnova.cangjie.cfir.types.areFunctionParameterTypesIdentical
import org.cangnova.cangjie.cfir.types.asCone
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.containsErrorType
import org.cangnova.cangjie.cfir.types.type
import org.cangnova.cangjie.cfir.types.typeContext
import org.cangnova.cangjie.cfir.unwrapSubstitutionOverrides
import org.cangnova.cangjie.cfir.visitors.CfirDefaultVisitorVoid
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.resolve.calls.inference.buildAbstractResultingSubstitutor
import org.cangnova.cangjie.source.CjSourceElement
import org.cangnova.cangjie.source.isInSameSourceTree
import org.cangnova.cangjie.type.AbstractTypeChecker
import org.cangnova.cangjie.type.model.TypeConstructorMarker
import java.nio.file.Path
import java.util.ArrayDeque
import java.util.IdentityHashMap

/**
 * 类型结构递归遍历的最大深度，防止病态递归类型导致无限遍历。
 */
private const val TYPE_KEY_MAX_DEPTH = 64

/**
 * 泛型实例化无限展开检查。
 *
 * 官方 Cangjie 在 `StructInheritanceChecker::CheckInstDupFuncsRecursively` 中维护
 * `(Decl, instTys)` 的已检查集合，并在 `WillCauseInfiniteInstantiation` 中对声明
 * 类型参数映射执行 occurs-check。CFIR 这里采用同一语义：先按声明预收集实例化触发点，
 * 再以有限的声明实例化状态驱动检查，避免在每个 typeRef 上重复递归遍历整棵声明树。
 *
 * Kotlin 没有同名仓颉语义；框架形态参考
 * `FirNonExpansiveInheritanceRestrictionChecker`：构造有限图/边集合后用 DFS 判断带扩张
 * 边的环，诊断归属仍由 Cangjie 官方实例化触发点规则决定。
 */
object CfirGenericInstantiationChecker : CfirFileChecker(MppCheckerKind.Platform) {
    /**
     * 对单个文件执行泛型实例化无限展开和实例化成员冲突检查。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(declaration: CfirFile) {
        GenericInstantiationAnalyzer(context, reporter).checkFile(declaration)
    }
}

/**
 * 文件级泛型实例化分析器。
 */
private class GenericInstantiationAnalyzer(
    /**
     * 当前 checker 上下文。
     */
    private val checkerContext: CheckerContext,
    /**
     * 诊断报告器。
     */
    private val reporter: DiagnosticReporter,
) {
    /**
     * 每个声明预收集的实例化触发点缓存。
     */
    private val triggersByDeclaration = IdentityHashMap<CfirDeclaration, List<InstantiationTrigger>>()

    /**
     * 已经处理过的声明实例化 key 集合。
     */
    private val checkedInstantiations = linkedSetOf<DeclarationInstantiationKey>()

    /**
     * 对位 genericMembersForInstantiatedDecl：缓存全部同名比较对，而非已报告 source。
     * 每个真实引用在正文递归去重之前重放，当前触发位置不会被首次实例化占用。
     */
    private val memberInstantiationComparisons = hashMapOf<DeclarationInstantiationKey, List<InstantiatedMemberComparisonGroup>>()

    private val builtinMemberInstantiationComparisons =
        hashMapOf<BuiltinMemberInstantiationKey, List<InstantiatedMemberComparisonGroup>>()

    /**
     * 已经报告过无限实例化的源码范围集合。
     */
    private val reportedSources = linkedSetOf<SourceKey>()

    /**
     * 比较缓存保留全部实例化 owner 和碰撞对；主诊断按源码触发范围和独立 extend 发布域保存首个载荷。
     * nominal 的递归比较共用触发发布域，缓存中的真实声明身份仍分别保留。
     * 该表只拥有成员实例化歧义诊断，不合并同范围的其它诊断工厂。
     */
    private val memberInstantiationDiagnostics = linkedMapOf<MemberInstantiationDiagnosticSourceKey, MemberInstantiationDiagnostic>()

    /**
     * 已报告 static 成员不完整类型实参的源码范围。
     */
    private val reportedIncompleteTypeArgumentSources = linkedSetOf<SourceKey>()

    /**
     * 当前递归处理中的声明实例化栈。
     */
    private val activeInstantiations = mutableListOf<DeclarationInstantiationFrame>()

    /**
     * 是否已经报告过无限实例化诊断。
     */
    private var infiniteInstantiationOccurred: Boolean = false

    /**
     * 从文件顶层声明开始执行实例化分析。
     */
    fun checkFile(file: CfirFile) {
        try {
            // 当前文件真实成员检查触发点所需的 callable 头先按声明身份完成。
            // TYPES 不保证隐式返回类型；使用原有 IMPLICIT_TYPES 入口，不收集外部声明触发点。
            // 递归栈、实参代换和每个真实触发点的诊断仍按原声明顺序处理。
            val preparedTargets = java.util.Collections.newSetFromMap(IdentityHashMap<CfirClassDeclaration, Boolean>())
            for (declaration in file.declarations) {
                if (declaration.origin != CfirDeclarationOrigin.Source) continue
                for (trigger in triggersFor(declaration)) {
                    if (trigger.source == null || trigger.isNestedTypeArgument || trigger.builtinTargetKey != null ||
                        !trigger.checkMemberSignatures || trigger.typeArguments.isEmpty() ||
                        trigger.typeArguments.any { it.containsErrorType() }
                    ) {
                        continue
                    }
                    val target = trigger.targetDeclaration as? CfirClassDeclaration ?: continue
                    if (target.typeParameters.size != trigger.typeArguments.size || !preparedTargets.add(target)) continue
                    target.lazyResolveToPhaseWithCallableMembers(CfirResolvePhase.IMPLICIT_TYPES)
                }
            }
            for (declaration in file.declarations) {
                if (infiniteInstantiationOccurred) return
                processDeclaration(declaration, emptyMap(), instantiationContext = null)
            }
            if (!infiniteInstantiationOccurred) checkSelectedCommonExtendDeclarations(file)
        } finally {
            publishMemberInstantiationDiagnostics()
        }
    }

    /** 已加载 common 文件的真实泛型 receiver 也触发声明检查，沿用现有实例化 owner 筛选。 */
    private fun checkSelectedCommonExtendDeclarations(file: CfirFile) {
        if (!CjmpGate.isEnabled(checkerContext)) return
        val session = checkerContext.session
        if (!session.cjmpSettings.compileSpecific || file.moduleData.session !== session) return
        val paths = session.cjmpSettings.commonPartCjoPaths.mapTo(hashSetOf()) { Path.of(it).toAbsolutePath().normalize() }
        if (paths.isEmpty()) return
        val packageName = file.packageDirective.packageFqName
        if (session.cfirProvider.getCfirFilesByPackage(packageName).firstOrNull() !== file) return
        val family = session.cjmpFamilyAggregate.ensureFamilyComplete(packageName)
        val refinementModules = session.moduleData.allRefinementDependencies.toSet()

        for (owner in family.packageDeclarationsForExport().filterIsInstance<CfirExtend>()) {
            if (owner.origin != CfirDeclarationOrigin.Library || owner.moduleData !in refinementModules ||
                !owner.isFromCommonPart || owner.status.isCommon || owner.status.isSpecific || owner.typeParameters.isEmpty()
            ) {
                continue
            }
            val origin = owner.cjoDeclarationOrigin ?: continue
            if (!origin.isTopLevel || Path.of(origin.packagePath).toAbsolutePath().normalize() !in paths) continue
            val receiver = owner.extendedTypeRef.coneTypeOrNull ?: continue
            if (receiver.containsErrorType()) continue
            val target =
                receiver
                    .fullyExpandedTypeUsingAbbreviation(session)
                    .toOwningClassLikeSymbol(session)
                    ?.cfir as? CfirClassDeclaration
                    ?: continue
            val owners = session.instantiationExtendOwners(target.instantiatedDirectExtends(receiver))
            if (owners.none { it === owner }) continue
            context(checkerContext, reporter) { CfirInheritanceDeepChecker.checkExtend(owner) }
        }
    }

    /**
     * 在给定类型实参替换下处理一个声明。
     */
    private fun processDeclaration(
        declaration: CfirDeclaration,
        substitutions: Map<CfirTypeParameterSymbol, ConeCangJieType>,
        instantiationContext: InstantiationContext?,
    ) {
        if (infiniteInstantiationOccurred) return
        if (declaration.origin != CfirDeclarationOrigin.Source) return
        if (!checkedInstantiations.add(declaration.instantiationKey(substitutions))) return

        val frame = declaration.instantiationFrameOrNull(substitutions)
        if (frame != null) {
            activeInstantiations += frame
        }
        try {
            for (trigger in triggersFor(declaration)) {
                if (infiniteInstantiationOccurred) return
                processTrigger(trigger, substitutions, instantiationContext)
            }
        } finally {
            if (frame != null) {
                activeInstantiations.removeAt(activeInstantiations.lastIndex)
            }
        }
    }

    /**
     * 处理单个实例化触发点。
     */
    private fun processTrigger(
        trigger: InstantiationTrigger,
        substitutions: Map<CfirTypeParameterSymbol, ConeCangJieType>,
        instantiationContext: InstantiationContext?,
    ) {
        if (infiniteInstantiationOccurred) return
        // 官方实例化诊断以真实 AST 引用节点作为触发点；synthetic typeRef 不能抢先占用实例化缓存。
        if (trigger.source == null) return
        if (trigger.isNestedTypeArgument && instantiationContext == null) return
        if (trigger.typeArguments.any { it.containsErrorType() }) return
        if (trigger.builtinTargetKey != null) {
            processBuiltinExtendTrigger(trigger, substitutions, instantiationContext)
            return
        }

        val declaration = trigger.declaration ?: return
        val typeParameters = declaration.typeParameters
        if (typeParameters.isEmpty() || trigger.typeArguments.isEmpty()) return
        if (typeParameters.size != trigger.typeArguments.size) return

        val targetDeclaration = trigger.targetDeclaration
        if (targetDeclaration != null && trigger.isNestedTypeArgument && trigger.symbol is CfirClassLikeSymbol<*>) {
            processDeclaration(targetDeclaration, emptyMap(), instantiationContext = null)
            if (infiniteInstantiationOccurred) return
        }

        val cyclicInstantiationSource = trigger.cyclicInstantiationSource(instantiationContext, targetDeclaration)
        val memberInstantiationContext = trigger.memberInstantiationContext(instantiationContext, targetDeclaration)
        if (hasCyclicInstantiation(typeParameters, trigger.typeArguments)) {
            reportInfiniteInstantiation(cyclicInstantiationSource)
            return
        }

        val expandedArguments = substitute(trigger.typeArguments, substitutions)
        if (expandedArguments.any { it.containsErrorType() }) return
        if (hasCyclicInstantiation(typeParameters, expandedArguments)) {
            reportInfiniteInstantiation(cyclicInstantiationSource)
            return
        }

        val nestedSubstitutions =
            typeParameters
                .zip(expandedArguments)
                .associate { (typeParameter, argument) -> typeParameter.symbol to argument }
        if (trigger.checkStaticCompleteness) {
            checkStaticMemberCompleteness(trigger, typeParameters, expandedArguments, nestedSubstitutions)
        }

        if (targetDeclaration == null) return
        if (hasExpandingActiveInstantiation(targetDeclaration, expandedArguments)) {
            // 扩张边的诊断归属当前实例化声明的入边；member context 可能已切换到
            // 当前 trigger，不能覆盖真正形成闭包的上一条成员签名 source。
            reportInfiniteInstantiation(instantiationContext?.source ?: memberInstantiationContext?.source)
            return
        }
        if (targetDeclaration is CfirClassDeclaration) {
            if (trigger.checkDuplicateSupertypes) {
                checkInstantiatedDuplicateSupertypes(
                    declaration = targetDeclaration,
                    substitutions = nestedSubstitutions,
                    triggerSource = memberInstantiationContext?.source,
                    checkExtendInterfaces = trigger.checkExtendInterfaces,
                    duplicateSuperInterfaceSource = trigger.duplicateSuperInterfaceSource,
                )
            }
            if (trigger.checkMemberSignatures) {
                checkInstantiatedMemberSignatures(
                    targetDeclaration,
                    nestedSubstitutions,
                    memberInstantiationContext?.source,
                    memberInstantiationContext?.ownMemberConflictSource,
                )
            }
        }
        processDeclaration(targetDeclaration, nestedSubstitutions, memberInstantiationContext)
    }

    /**
     * 处理内建 extend 目标产生的实例化成员签名检查。
     */
    private fun processBuiltinExtendTrigger(
        trigger: InstantiationTrigger,
        substitutions: Map<CfirTypeParameterSymbol, ConeCangJieType>,
        instantiationContext: InstantiationContext?,
    ) {
        val targetKey = trigger.builtinTargetKey ?: return
        val instantiatedType = trigger.builtinInstantiatedType ?: return
        val reportSource = trigger.memberInstantiationContext(instantiationContext, targetDeclaration = null)?.source
        val concreteType = substitute(instantiatedType, substitutions)
        checkInstantiatedBuiltinExtendMemberSignatures(targetKey, concreteType, reportSource)
    }

    /**
     * 取得声明内部的实例化触发点。
     */
    private fun triggersFor(declaration: CfirDeclaration): List<InstantiationTrigger> =
        triggersByDeclaration.getOrPut(declaration) {
            val collector = InstantiationTriggerCollector()
            declaration.accept(collector)
            collector.triggers
        }

    private inner class InstantiationTriggerCollector : CfirDefaultVisitorVoid() {
        val triggers = mutableListOf<InstantiationTrigger>()
        private val genericOwnerStack = ArrayDeque<GenericOwnerContext>()

        override fun visitElement(element: CfirElement) {
            val owner = element.genericOwnerContextOrNull()
            if (owner == null) {
                element.acceptChildren(this)
                return
            }
            genericOwnerStack.addLast(owner)
            try {
                element.acceptChildren(this)
            } finally {
                genericOwnerStack.removeLast()
            }
        }

        override fun visitTypeParameter(typeParameter: CfirTypeParameter) {
            // 官方实例化检查会忽略泛型参数上界，避免与 GenericDeep 上界递归检查重复。
        }

        override fun visitResolvedTypeRef(resolvedTypeRef: CfirResolvedTypeRef) {
            if (resolvedTypeRef.typeUseOrigin == CfirTypeRefOrigin.SEMANTIC) {
                super.visitResolvedTypeRef(resolvedTypeRef)
                return
            }
            if (resolvedTypeRef is CfirErrorTypeRef || resolvedTypeRef.coneType.containsErrorType()) {
                super.visitResolvedTypeRef(resolvedTypeRef)
                return
            }
            // 官方 `StructInheritanceChecker::CheckInstDupFuncsRecursively` 对
            // `!Ty::IsTyCorrect(node.ty) || HAS_BROKEN` 的节点不做实例化检查：父类型种类
            // 非法（如 struct 实现非 interface，已由 CfirSupertypesChecker 报告
            // TYPE_IMPLEMENT_NON_INTERFACE）时不注册为有效继承关系，其上的实例化冲突 /
            // 无限实例化检查全部不运行（cjc 实测 `struct A<T> <: A<A<T>> & I<T>` 只报
            // type_implement_non_interface，不报 generic_infinite_instantiation）。
            val isDeclaredSupertypeRef =
                genericOwnerStack
                    .lastOrNull()
                    ?.superTypeRefs
                    ?.any { it === resolvedTypeRef } == true
            if (isDeclaredSupertypeRef &&
                resolvedTypeRef.classifyDeclaredSupertype(checkerContext.session) is
                    DeclaredSupertypeClassification.InvalidTargetKind
            ) {
                super.visitResolvedTypeRef(resolvedTypeRef)
                return
            }
            val source = resolvedTypeRef.source ?: resolvedTypeRef.delegatedTypeRef?.source
            val checkInstantiationConflicts = !resolvedTypeRef.isDeclarationSupertypeForwarding()
            val checkStaticCompleteness = genericOwnerStack.lastOrNull()?.isTypeAlias == true
            collectTypeTriggers(
                resolvedTypeRef.coneType,
                source,
                isNestedTypeArgument = false,
                typeArgumentSources = resolvedTypeRef.explicitTypeArgumentSources(),
                checkStaticCompleteness = checkStaticCompleteness,
                checkDuplicateSupertypes = checkInstantiationConflicts,
                checkMemberSignatures = checkInstantiationConflicts,
            )
            collectExplicitUserTypeTrigger(
                resolvedTypeRef,
                source,
                checkInstantiationConflicts,
            )
            super.visitResolvedTypeRef(resolvedTypeRef)
        }

        /**
         * 声明父类型若只是把当前 owner 的互异类型参数原样转交给父声明，尚未形成实例化碰撞。
         * 具体类型、重复类型参数以及普通成员/参数 typeRef 仍由该 typeRef 触发成员签名检查。
         */
        private fun CfirResolvedTypeRef.isDeclarationSupertypeForwarding(): Boolean {
            val owner = genericOwnerStack.peekLast() ?: return false
            if (owner.superTypeRefs.none { it === this }) return false
            val typeArguments = explicitTypeArgumentsForForwarding() ?: return false
            val forwardedParameters =
                typeArguments.map { typeArgument ->
                    typeArgument
                        .declarationTypeParameterSymbolOrNull()
                        ?.takeIf { it in owner.typeParameterSymbols }
                        ?: return false
                }
            return forwardedParameters.toSet().size == forwardedParameters.size
        }

        /** 获取父类型引用中显式写出的类型实参，优先使用保留语法身份的 user type。 */
        private fun CfirResolvedTypeRef.explicitTypeArgumentsForForwarding(): List<ConeCangJieType>? {
            val userTypeArguments =
                (delegatedTypeRef as? CfirUserTypeRef)
                    ?.qualifier
                    ?.lastOrNull()
                    ?.typeArguments
            if (!userTypeArguments.isNullOrEmpty()) {
                return userTypeArguments.map { typeArgument -> typeArgument.coneTypeOrNull ?: return null }
            }
            val resolvedTypeArguments = (coneType as? ConeClassifierType)?.typeArguments.orEmpty()
            return resolvedTypeArguments.takeIf { it.isNotEmpty() }?.map { it.type }
        }

        /** 保留当前类型引用中每个显式类型实参的源码位置。 */
        private fun CfirResolvedTypeRef.explicitTypeArgumentSources(): List<CjSourceElement?> =
            (delegatedTypeRef as? CfirUserTypeRef)
                ?.qualifier
                ?.lastOrNull()
                ?.typeArguments
                ?.map { it.source }
                .orEmpty()

        /** 把直接类型参数或 fresh variable 恢复为声明类型参数身份。 */
        private fun ConeCangJieType.declarationTypeParameterSymbolOrNull(): CfirTypeParameterSymbol? =
            when (this) {
                is ConeTypeParameterType -> {
                    lookupTag.typeParameterSymbol
                }

                is ConeTypeVariableType -> {
                    (typeConstructor.originalTypeParameter as? ConeTypeParameterLookupTag)?.typeParameterSymbol
                }

                else -> {
                    null
                }
            }

        private fun CfirElement.genericOwnerContextOrNull(): GenericOwnerContext? =
            when (this) {
                is CfirClassDeclaration -> {
                    GenericOwnerContext(
                        superTypeRefs = superTypeRefs,
                        typeParameterSymbols = typeParameters.mapTo(linkedSetOf()) { it.symbol },
                        isTypeAlias = false,
                    )
                }

                // alias 保留自身泛型完整性检查，不借用展开目标的继承边。
                is CfirTypeAlias -> {
                    GenericOwnerContext(
                        superTypeRefs = emptyList(),
                        typeParameterSymbols = typeParameters.mapTo(linkedSetOf()) { it.symbol },
                        isTypeAlias = true,
                    )
                }

                is CfirExtend -> {
                    GenericOwnerContext(
                        superTypeRefs = superTypeRefs,
                        typeParameterSymbols = typeParameters.mapTo(linkedSetOf()) { it.symbol },
                        isTypeAlias = false,
                    )
                }

                else -> {
                    null
                }
            }

        override fun visitQualifiedAccessExpression(qualifiedAccessExpression: CfirQualifiedAccessExpression) {
            collectQualifiedAccessTrigger(qualifiedAccessExpression)
            super.visitQualifiedAccessExpression(qualifiedAccessExpression)
        }

        override fun visitFunctionCall(functionCall: CfirFunctionCall) {
            collectQualifiedAccessTrigger(functionCall)
            super.visitFunctionCall(functionCall)
        }

        private fun collectQualifiedAccessTrigger(expression: CfirQualifiedAccessExpression) {
            // 隐式合成的 super() 委托调用不代表用户书写的泛型实例化；父类型本身已由 superTypeRefs 检查。
            if (expression is CfirFunctionCall &&
                expression.origin == org.cangnova.cangjie.cfir.expressions.CfirFunctionCallOrigin.ImplicitConstructorDelegationSuper
            ) {
                return
            }
            val hasUnsuccessfulResolvedCandidate = expression.hasUnsuccessfulResolvedCandidate()
            val qualifier = expression.explicitReceiver
            if (qualifier?.resolvedQualifierClassifier(checkerContext.session) != null) {
                qualifier.coneTypeOrNull?.let { qualifierType ->
                    collectTypeTriggers(
                        qualifierType,
                        qualifier.source,
                        isNestedTypeArgument = false,
                        checkMemberSignatures = true,
                        ownMemberConflictSource = qualifier.source,
                    )
                }
            }

            val callableSymbol = expression.resolvedCallableSymbolOrNull() ?: return
            val isConstructorLikeInstantiationCall = callableSymbol.isConstructorLikeInstantiationCall()
            val source = expression.calleeReference.source ?: expression.source
            val ownMemberConflictSource =
                if (isConstructorLikeInstantiationCall && expression.typeArguments.isEmpty()) {
                    expression.source ?: source
                } else {
                    source
                }
            if (isConstructorLikeInstantiationCall && !hasUnsuccessfulResolvedCandidate) {
                val constructedType =
                    expression.coneTypeOrNull
                        ?.takeUnless { it is ConeErrorType }
                        ?: expression.inferredConstructedTypeFromCandidate()
                constructedType?.let {
                    collectTypeTriggers(
                        it,
                        source,
                        isNestedTypeArgument = false,
                        checkExtendInterfaces = true,
                        duplicateSuperInterfaceSource = expression.calleeReference.source ?: source,
                        checkMemberSignatures = true,
                        ownMemberConflictSource = ownMemberConflictSource,
                    )
                }
            }
            if (expression.typeArguments.isEmpty()) return
            val declaration = callableSymbol.cfir as? CfirTypeParameterRefsOwner ?: return
            val typeArguments = expression.typeArguments.map { it.coneTypeOrNull ?: return }
            if (!hasUnsuccessfulResolvedCandidate) {
                triggers +=
                    InstantiationTrigger(
                        symbol = callableSymbol,
                        declaration = declaration,
                        typeArguments = typeArguments,
                        typeArgumentSources = expression.typeArguments.map { typeArgument -> typeArgument.source ?: source },
                        source = source,
                        isNestedTypeArgument = false,
                        checkStaticCompleteness = true,
                        checkMemberSignatures = true,
                        ownMemberConflictSource = ownMemberConflictSource,
                    )
            }
            typeArguments.forEach {
                collectTypeTriggers(
                    it,
                    source,
                    isNestedTypeArgument = true,
                    checkMemberSignatures = true,
                    ownMemberConflictSource = ownMemberConflictSource,
                )
            }
        }

        /** 失败候选保留的推断实参不代表一次有效的泛型实例化。 */
        private fun CfirQualifiedAccessExpression.hasUnsuccessfulResolvedCandidate(): Boolean {
            val diagnostic =
                (calleeReference as? CfirDiagnosticHolder)?.diagnostic
                    as? ConeDiagnosticWithSingleCandidate
                    ?: return false
            return !diagnostic.candidate.isSuccessful
        }

        /**
         * 从已完成候选中恢复构造器 owner 的最终实例化类型。
         *
         * 泛型实例化成员冲突是实例化后的独立检查，不参与重载候选淘汰；即使调用引用因该
         * 冲突暂时保留错误类型，resolver 已完成的声明替换和约束系统结果仍是唯一权威来源。
         */
        private fun CfirQualifiedAccessExpression.inferredConstructedTypeFromCandidate(): ConeCangJieType? {
            val diagnostic =
                (calleeReference as? CfirDiagnosticHolder)?.diagnostic
                    as? ConeDiagnosticWithSingleCandidate
                    ?: return null
            val candidate = diagnostic.candidate
            if (!candidate.isSuccessful) return null
            val constructor = candidate.symbol.cfir as? CfirConstructor ?: return null
            val declaredReturnType = constructor.returnTypeRef.coneTypeOrNull ?: return null
            val candidateSubstitutor = candidate.typeParameterSubstitutorOrNull ?: return null
            val candidateReturnType = candidateSubstitutor.substituteOrSelf(declaredReturnType)
            val resultingSubstitutor =
                candidate.system
                    .asReadOnlyStorage()
                    .buildAbstractResultingSubstitutor(checkerContext.session.typeContext)
                    .asCone()
            return resultingSubstitutor
                .substituteOrSelf(candidateReturnType)
                .takeUnless { it is ConeErrorType || it.containsTypeParameterSymbol() }
        }

        private fun collectTypeTriggers(
            type: ConeCangJieType,
            source: CjSourceElement?,
            isNestedTypeArgument: Boolean,
            typeArgumentSources: List<CjSourceElement?> = emptyList(),
            propagateSourceAsRoot: Boolean = true,
            checkExtendInterfaces: Boolean = false,
            duplicateSuperInterfaceSource: CjSourceElement? = source,
            checkDuplicateSupertypes: Boolean = true,
            checkStaticCompleteness: Boolean = false,
            checkMemberSignatures: Boolean = false,
            ownMemberConflictSource: CjSourceElement? = source,
        ) {
            when (type) {
                is ConeClassifierType -> {
                    if (type.typeArguments.isNotEmpty()) {
                        val symbol = type.toSymbol(checkerContext.session) as? CfirClassLikeSymbol<*>
                        if (symbol != null) {
                            triggers +=
                                InstantiationTrigger(
                                    symbol = symbol,
                                    declaration = symbol.cfir,
                                    typeArguments = type.typeArguments.map { it.type },
                                    typeArgumentSources = typeArgumentSources,
                                    source = source,
                                    isNestedTypeArgument = isNestedTypeArgument,
                                    propagateSourceAsRoot = propagateSourceAsRoot,
                                    checkExtendInterfaces = checkExtendInterfaces,
                                    duplicateSuperInterfaceSource = duplicateSuperInterfaceSource,
                                    checkDuplicateSupertypes = checkDuplicateSupertypes,
                                    checkStaticCompleteness = checkStaticCompleteness,
                                    checkMemberSignatures = checkMemberSignatures,
                                    ownMemberConflictSource = ownMemberConflictSource,
                                )
                        }
                    }
                    type.typeArguments.forEach {
                        collectTypeTriggers(
                            it.type,
                            source,
                            isNestedTypeArgument = true,
                            propagateSourceAsRoot = propagateSourceAsRoot,
                            checkDuplicateSupertypes = checkDuplicateSupertypes,
                            checkStaticCompleteness = false,
                            checkMemberSignatures = checkMemberSignatures,
                            ownMemberConflictSource = ownMemberConflictSource,
                        )
                    }
                }

                is ConeFunctionType -> {
                    type.parameterTypes.forEach {
                        collectTypeTriggers(
                            it,
                            source,
                            isNestedTypeArgument = true,
                            propagateSourceAsRoot = propagateSourceAsRoot,
                            checkDuplicateSupertypes = checkDuplicateSupertypes,
                            checkMemberSignatures = checkMemberSignatures,
                            ownMemberConflictSource = ownMemberConflictSource,
                        )
                    }
                    collectTypeTriggers(
                        type.returnType,
                        source,
                        isNestedTypeArgument = true,
                        propagateSourceAsRoot = propagateSourceAsRoot,
                        checkDuplicateSupertypes = checkDuplicateSupertypes,
                        checkMemberSignatures = checkMemberSignatures,
                        ownMemberConflictSource = ownMemberConflictSource,
                    )
                }

                is ConeTupleType -> {
                    type.elementTypes.forEach {
                        collectTypeTriggers(
                            it,
                            source,
                            isNestedTypeArgument = true,
                            propagateSourceAsRoot = propagateSourceAsRoot,
                            checkDuplicateSupertypes = checkDuplicateSupertypes,
                            checkMemberSignatures = checkMemberSignatures,
                            ownMemberConflictSource = ownMemberConflictSource,
                        )
                    }
                }

                is ConeVArrayType -> {
                    collectTypeTriggers(
                        type.elementType,
                        source,
                        isNestedTypeArgument = true,
                        propagateSourceAsRoot = propagateSourceAsRoot,
                        checkDuplicateSupertypes = checkDuplicateSupertypes,
                        checkMemberSignatures = checkMemberSignatures,
                        ownMemberConflictSource = ownMemberConflictSource,
                    )
                }

                is ConePointerType -> {
                    triggers +=
                        InstantiationTrigger(
                            symbol = null,
                            declaration = null,
                            typeArguments = listOf(type.pointeeType),
                            source = source,
                            isNestedTypeArgument = isNestedTypeArgument,
                            propagateSourceAsRoot = propagateSourceAsRoot,
                            builtinTargetKey = CfirExtendTargetKey.CPointer,
                            builtinInstantiatedType = type,
                        )
                    collectTypeTriggers(
                        type.pointeeType,
                        source,
                        isNestedTypeArgument = true,
                        propagateSourceAsRoot = propagateSourceAsRoot,
                        checkDuplicateSupertypes = checkDuplicateSupertypes,
                        checkMemberSignatures = checkMemberSignatures,
                        ownMemberConflictSource = ownMemberConflictSource,
                    )
                }

                is ConeIntersectionType -> {
                    type.intersectedTypes.forEach {
                        collectTypeTriggers(
                            it,
                            source,
                            isNestedTypeArgument = true,
                            propagateSourceAsRoot = propagateSourceAsRoot,
                            checkDuplicateSupertypes = checkDuplicateSupertypes,
                            checkMemberSignatures = checkMemberSignatures,
                            ownMemberConflictSource = ownMemberConflictSource,
                        )
                    }
                }

                is ConeUnionType -> {
                    type.unionTypes.forEach {
                        collectTypeTriggers(
                            it,
                            source,
                            isNestedTypeArgument = true,
                            propagateSourceAsRoot = propagateSourceAsRoot,
                            checkDuplicateSupertypes = checkDuplicateSupertypes,
                            checkMemberSignatures = checkMemberSignatures,
                            ownMemberConflictSource = ownMemberConflictSource,
                        )
                    }
                }

                else -> {
                    type.typeArguments.forEach {
                        collectTypeTriggers(
                            it.type,
                            source,
                            isNestedTypeArgument = true,
                            propagateSourceAsRoot = propagateSourceAsRoot,
                            checkDuplicateSupertypes = checkDuplicateSupertypes,
                            checkMemberSignatures = checkMemberSignatures,
                            ownMemberConflictSource = ownMemberConflictSource,
                        )
                    }
                }
            }
        }

        private fun collectExplicitUserTypeTrigger(
            resolvedTypeRef: CfirResolvedTypeRef,
            source: CjSourceElement?,
            checkInstantiationConflicts: Boolean,
        ) {
            val classifierType = resolvedTypeRef.coneType as? ConeClassifierType ?: return
            if (classifierType.typeArguments.isNotEmpty()) return
            val userTypeRef = resolvedTypeRef.delegatedTypeRef as? CfirUserTypeRef ?: return
            val qualifierPart = userTypeRef.qualifier.lastOrNull() ?: return
            if (qualifierPart.typeArguments.isEmpty()) return
            val typeArguments = qualifierPart.typeArguments.map { it.coneTypeOrNull ?: return }
            val symbol = classifierType.toSymbol(checkerContext.session) as? CfirClassLikeSymbol<*> ?: return
            triggers +=
                InstantiationTrigger(
                    symbol = symbol,
                    declaration = symbol.cfir,
                    typeArguments = typeArguments,
                    typeArgumentSources = qualifierPart.typeArguments.map { typeArgument -> typeArgument.source ?: source },
                    source = source,
                    isNestedTypeArgument = false,
                    checkStaticCompleteness = true,
                    checkDuplicateSupertypes = checkInstantiationConflicts,
                    checkMemberSignatures = checkInstantiationConflicts,
                )
            typeArguments.forEach {
                collectTypeTriggers(
                    it,
                    source,
                    isNestedTypeArgument = true,
                    checkDuplicateSupertypes = checkInstantiationConflicts,
                    checkMemberSignatures = checkInstantiationConflicts,
                )
            }
        }
    }

    /**
     * 检查一次泛型实例化中每个具体类型实参的 static 成员完整性。
     *
     * 官方检查只在对应类型参数的上界声明了 static 成员且实参已经满足上界时触发；
     * 诊断必须落在各自的类型实参 source，不能退化到整个调用表达式。
     */
    private fun checkStaticMemberCompleteness(
        trigger: InstantiationTrigger,
        typeParameters: List<CfirTypeParameterRef>,
        typeArguments: List<ConeCangJieType>,
        substitutions: Map<CfirTypeParameterSymbol, ConeCangJieType>,
    ) {
        for ((index, pair) in typeParameters.zip(typeArguments).withIndex()) {
            val (typeParameter, typeArgument) = pair
            val upperBounds =
                typeParameter.symbol.cfir.bounds
                    .mapNotNull { bound -> bound.coneTypeOrNull }
                    .map { bound -> substitute(bound, substitutions) }
            if (upperBounds.isEmpty()) continue
            if (upperBounds.any { upperBound ->
                    !AbstractTypeChecker.isSubtypeOfWithoutOptionBoxing(
                        checkerContext.session.typeContext,
                        typeArgument,
                        upperBound,
                    )
                }
            ) {
                continue
            }

            val hasStaticUpperBoundMember =
                context(checkerContext) {
                    CfirStaticMemberCompleteness.hasStaticMembers(upperBounds)
                }
            if (!hasStaticUpperBoundMember) continue

            val isIncomplete =
                typeArgument.isNothing ||
                    context(checkerContext) {
                        CfirStaticMemberCompleteness.unimplementedStaticRequirements(typeArgument).isNotEmpty()
                    }
            if (!isIncomplete) continue

            val diagnosticSource = trigger.typeArgumentSources.getOrNull(index) ?: trigger.source ?: continue
            val sourceKey = diagnosticSource.sourceKeyOrNull() ?: continue
            if (!reportedIncompleteTypeArgumentSources.add(sourceKey)) continue
            context(checkerContext) {
                reporter.reportOn(
                    source = diagnosticSource,
                    factory = CfirErrors.CANNOT_INSTANTIATED_BY_INCOMPLETE_TYPE,
                    a = typeParameter.symbol.cfir.name,
                    b = typeArgument,
                )
            }
        }
    }

    /**
     * 使用当前声明实例化替换批量替换类型实参。
     */
    private fun substitute(
        types: List<ConeCangJieType>,
        substitutions: Map<CfirTypeParameterSymbol, ConeCangJieType>,
    ): List<ConeCangJieType> {
        if (substitutions.isEmpty()) return types
        val substitutor =
            createTypeSubstitutorByTypeConstructor(
                map = substitutions.mapKeys { (symbol, _) -> symbol.toLookupTag() as TypeConstructorMarker },
                context = checkerContext.session.typeContext,
                approximateIntegerLiterals = false,
            )
        return types.map { substitutor.substituteOrSelf(it) }
    }

    /**
     * 使用当前声明实例化替换单个类型。
     */
    private fun substitute(
        type: ConeCangJieType,
        substitutions: Map<CfirTypeParameterSymbol, ConeCangJieType>,
    ): ConeCangJieType {
        if (substitutions.isEmpty()) return type
        val substitutor =
            createTypeSubstitutorByTypeConstructor(
                map = substitutions.mapKeys { (symbol, _) -> symbol.toLookupTag() as TypeConstructorMarker },
                context = checkerContext.session.typeContext,
                approximateIntegerLiterals = false,
            )
        return substitutor.substituteOrSelf(type)
    }

    /**
     * 判断类型参数到类型实参映射是否形成带扩张边的循环。
     */
    private fun hasCyclicInstantiation(
        typeParameters: List<CfirTypeParameterRef>,
        typeArguments: List<ConeCangJieType>,
    ): Boolean {
        val parameterSymbols = typeParameters.mapTo(linkedSetOf()) { it.symbol }
        val graph = linkedMapOf<CfirTypeParameterSymbol, MutableList<TypeParameterEdge>>()
        for ((typeParameter, typeArgument) in typeParameters.zip(typeArguments)) {
            val from = typeParameter.symbol
            for (to in typeArgument.collectTypeParameterSymbols(parameterSymbols)) {
                val expansive = !typeArgument.isExactlyTypeParameter(to)
                if (from == to && !expansive) continue
                graph.getOrPut(from) { mutableListOf() } += TypeParameterEdge(to, expansive)
                graph.getOrPut(to) { mutableListOf() }
            }
        }
        return graph.hasExpansiveCycle()
    }

    /**
     * 检查实例化后的成员函数签名是否产生冲突。
     */
    private fun checkInstantiatedMemberSignatures(
        declaration: CfirClassDeclaration,
        substitutions: Map<CfirTypeParameterSymbol, ConeCangJieType>,
        triggerSource: CjSourceElement?,
        ownMemberConflictSource: CjSourceElement?,
    ) {
        if (substitutions.isEmpty()) return
        if (triggerSource == null && ownMemberConflictSource == null) return
        val key = declaration.instantiationKey(substitutions)
        val comparisons =
            memberInstantiationComparisons.getOrPut(key) {
                declaration.collectInstantiatedMemberSignatureGroups(substitutions).map(::collectInstantiatedMemberComparisons)
            }
        reportInstantiatedMemberSignatureConflicts(
            comparisons,
            triggerSource,
            ownMemberConflictSource,
            declaration.renderInstantiationName(substitutions),
        )
    }

    /**
     * 官方 `CheckInstDupSuperInterfaces` 会在类型引用/构造表达式实例化目标声明时，
     * 对目标声明的父接口表做一次带类型实参的重复接口检查。这里和声明级父类型检查互补，
     * 诊断归属实例化触发引用。
     */
    private fun checkInstantiatedDuplicateSupertypes(
        declaration: CfirClassDeclaration,
        substitutions: Map<CfirTypeParameterSymbol, ConeCangJieType>,
        triggerSource: CjSourceElement?,
        checkExtendInterfaces: Boolean,
        duplicateSuperInterfaceSource: CjSourceElement?,
    ) {
        if (substitutions.isEmpty()) return
        if (substitutions.values.any { it.containsTypeParameterSymbol() }) return
        val source = duplicateSuperInterfaceSource ?: triggerSource ?: return
        val substitutor = substitutions.toConeSubstitutor()
        val instantiatedSelfType = declaration.instantiatedSelfType(substitutor)
        val duplicatedInterface =
            context(checkerContext) {
                declaration.findInstantiatedDuplicateSuperInterface(
                    substitutor = substitutor,
                    passedDeclarations = linkedSetOf(),
                    checkExtendInterfaces = checkExtendInterfaces,
                    instantiatedSelfType = instantiatedSelfType,
                )
            } ?: return

        context(checkerContext) {
            reporter.reportOn(
                source = source,
                factory = CfirErrors.SUPER_TYPES_DUPLICATE,
                a = duplicatedInterface,
                positioningStrategy = SourceElementPositioningStrategies.DEFAULT,
            )
        }
    }

    /**
     * 检查内建目标 extend 在具体目标类型上的成员签名冲突。
     */
    private fun checkInstantiatedBuiltinExtendMemberSignatures(
        targetKey: CfirExtendTargetKey,
        instantiatedType: ConeCangJieType,
        triggerSource: CjSourceElement?,
    ) {
        if (triggerSource == null) return
        val key = BuiltinMemberInstantiationKey(targetKey, instantiatedType)
        val comparisons =
            builtinMemberInstantiationComparisons.getOrPut(key) {
                collectBuiltinExtendMemberSignatureGroups(targetKey, instantiatedType).map(::collectInstantiatedMemberComparisons)
            }
        reportInstantiatedMemberSignatureConflicts(
            comparisons,
            triggerSource,
            triggerSource,
            Name.identifier(instantiatedType.renderForInstantiationDiagnostic()),
        )
    }

    /**
     * 对位晚期 MemberMap：按成员名称保存全部比较对，泛型成员逐对比较后直接插入。
     * 名称顺序决定同一触发点的首个有效碰撞；比较集合不执行首个命中截断。
     */
    private fun collectInstantiatedMemberComparisons(group: InstantiatedMemberSignatureGroup): InstantiatedMemberComparisonGroup =
        InstantiatedMemberComparisonGroup(
            group.scopeOwner,
            buildList {
                for ((_, members) in group.membersByName.entries.sortedBy { it.key.asString() }) {
                    val stableMembers = mutableListOf<InstantiatedMemberSignature>()
                    val genericMembers = members.filter { it.hasGenericTypes }
                    stableMembers += members.filterNot { it.hasGenericTypes }

                    for (genericMember in genericMembers) {
                        for (stableMember in stableMembers) {
                            add(InstantiatedMemberComparison(stableMember, genericMember))
                        }
                        // 官方会把已实例化的泛型成员放回成员表，后续泛型成员需要继续与它比较。
                        stableMembers += genericMember
                    }
                }
            },
        )

    /** 使用本次真实 trigger 重放缓存中的完整比较对，缓存不保存诊断位置。 */
    private fun reportInstantiatedMemberSignatureConflicts(
        groups: List<InstantiatedMemberComparisonGroup>,
        triggerSource: CjSourceElement?,
        ownMemberConflictSource: CjSourceElement?,
        instantiationName: Name,
    ) {
        for (group in groups) {
            for ((parent, child) in group.comparisons) {
                if (!parent.conflictsWith(child)) continue
                val diagnosticSource =
                    if (parent.isOwnMember || child.isOwnMember) {
                        ownMemberConflictSource ?: triggerSource
                    } else {
                        triggerSource
                    }
                diagnosticSource ?: continue
                // extend 表包含名义父表。纯名义碰撞重放仍归名义发布域；只有当前声明、
                // peer 或 extend 接口边实际贡献的比较，才拥有独立的 canonical extend 发布域。
                val publicationExtend =
                    (group.scopeOwner as? CfirMemberScopeOwner.ExtendInstantiation)
                        ?.takeIf { owner ->
                            parent.isOwnMember || child.isOwnMember ||
                                parent.lookupProvenance.sourceExtend in owner.relatedExtends ||
                                child.lookupProvenance.sourceExtend in owner.relatedExtends
                        }?.extendOwner
                reportGenericInstantiationCausesAmbiguousFunctions(
                    source = diagnosticSource,
                    instantiationName = instantiationName,
                    functionName = child.name,
                    candidateFunctions = listOf(parent.function, child.function),
                    extendOwner = publicationExtend,
                )
            }
        }
    }

    /** 内建目标每个实际 extend owner 从 providers 存储表取得成员，不套声明/调用删除规则。 */
    private fun collectBuiltinExtendMemberSignatureGroups(
        targetKey: CfirExtendTargetKey,
        instantiatedType: ConeCangJieType,
    ): List<InstantiatedMemberSignatureGroup> {
        val session = checkerContext.session
        val extends = session.extendProvider.getExtendsForTarget(targetKey)
        return session.instantiationExtendOwners(instantiatedDirectExtends(extends, instantiatedType)).mapNotNull { owner ->
            val genericType = owner.extendedTypeRef.coneTypeOrNull ?: return@mapNotNull null
            val scopeOwner = CfirMemberScopeOwner.ExtendInstantiation(owner, owner.instantiatedRelatedMemberExtends(extends))
            val genericScope =
                CfirClassUseSiteMemberScope.createForUseSiteType(
                    session = session,
                    ownerType = genericType,
                    scopeOwner = scopeOwner,
                    scopeSession = checkerContext.scopeSession,
                    memberScopeView = CfirCjmpMemberScopeView.CJMP_INSTANTIATION,
                    memberRequiredPhase = CfirResolvePhase.CJMP_MATCHING,
                ) ?: return@mapNotNull null
            val substitution = findExtendDeclarationSubstitution(session, owner, instantiatedType) ?: return@mapNotNull null
            InstantiatedMemberSignatureGroup(
                scopeOwner,
                collectStoredInstantiationSignatures(
                    scope = genericScope,
                    substitutor = substitution.substitutor,
                    ownerName = Name.identifier("extend"),
                    scopeOwner = scopeOwner,
                    includeConstructors = false,
                ).groupBy { it.name },
            )
        }
    }

    /** 未实例化成员表与最终类型代换分离；每个 nominal/extend owner 独立消费真实表。 */
    private fun CfirClassDeclaration.collectInstantiatedMemberSignatureGroups(
        substitutions: Map<CfirTypeParameterSymbol, ConeCangJieType>,
    ): List<InstantiatedMemberSignatureGroup> {
        val substitutor = substitutions.toConeSubstitutor()
        val instantiatedType = instantiatedSelfType(substitutor) ?: return emptyList()
        val genericType = declarationSelfTypeForInstantiation() ?: return emptyList()
        val session = checkerContext.session
        val nominalScope =
            instantiatedUseSiteMemberScopes(
                instantiatedType = genericType,
                scopeOwner = CfirMemberScopeOwner.NominalInstantiation,
            )?.substituted ?: return emptyList()
        val groups =
            mutableListOf(
                InstantiatedMemberSignatureGroup(
                    CfirMemberScopeOwner.NominalInstantiation,
                    collectStoredInstantiationSignatures(
                        scope = nominalScope,
                        substitutor = substitutor,
                        ownerName = name,
                        scopeOwner = CfirMemberScopeOwner.NominalInstantiation,
                        includeConstructors = true,
                    ).groupBy { it.name },
                ),
            )
        val classLike = symbol as CfirClassLikeSymbol<*>
        val extends = session.extendProvider.getExtendsForClass(classLike.classId)
        for (owner in session.instantiationExtendOwners(instantiatedDirectExtends(instantiatedType))) {
            val ownerType = owner.extendedTypeRef.coneTypeOrNull ?: continue
            val scopeOwner = CfirMemberScopeOwner.ExtendInstantiation(owner, owner.instantiatedRelatedMemberExtends(extends))
            // 保留 extend 目标类型的真实声明。未配对 common extend 的固定 CJO 目标
            // 与触发实例化的 specific 声明可以同名，但属于不同的父图。
            val ownerClass =
                ownerType
                    .fullyExpandedTypeUsingAbbreviation(session)
                    .toOwningClassLikeSymbol(session)
                    ?.cfir as? CfirClassDeclaration ?: continue
            val ownerScope =
                ownerClass
                    .instantiatedUseSiteMemberScopes(
                        instantiatedType = ownerType,
                        scopeOwner = scopeOwner,
                    )?.substituted ?: continue
            val substitution = findExtendDeclarationSubstitution(session, owner, instantiatedType) ?: continue
            groups +=
                InstantiatedMemberSignatureGroup(
                    scopeOwner,
                    collectStoredInstantiationSignatures(
                        scope = ownerScope,
                        substitutor = substitution.substitutor,
                        ownerName = name,
                        scopeOwner = scopeOwner,
                        includeConstructors = false,
                    ).groupBy { it.name },
                )
        }
        return groups
    }

    /** 官方 `GetVisibleExtendsForInstantiation`：只为当前可见且泛型约束适用的 direct extend 建 owner 组。 */
    private fun CfirClassDeclaration.instantiatedDirectExtends(instantiatedType: ConeCangJieType): List<CfirExtend> {
        val classLikeSymbol = symbol as? CfirClassLikeSymbol<*> ?: return emptyList()
        return instantiatedDirectExtends(
            extends = checkerContext.session.extendProvider.getExtendsForClass(classLikeSymbol.classId),
            instantiatedType = instantiatedType,
        )
    }

    /** 对任意 extend target 应用官方的 visible generic-extend owner 选择规则。 */
    private fun instantiatedDirectExtends(
        extends: List<CfirExtend>,
        instantiatedType: ConeCangJieType,
    ): List<CfirExtend> {
        val session = checkerContext.session
        return extends.filter { extend ->
            // cjc GetVisibleExtendsForInstantiation 只把带 GENERIC 属性的 extend 建成实例化 owner。
            if (extend.typeParameters.isEmpty()) return@filter false
            if (session.accessibilityChecker.checkExtend(
                    extend,
                    checkerContext.accessContext(CfirAccessKind.EXTEND),
                ) !is CfirAccessibilityResult.Accessible
            ) {
                return@filter false
            }
            val targetPattern = extend.extendedTypeRef.coneTypeOrNull ?: return@filter false
            createExtendDeclarationSubstitution(
                session = session,
                extend = extend,
                targetPattern = targetPattern,
                concreteReceiverType = instantiatedType,
            ) != null
        }
    }

    /** owner/peer 装配规则由 providers 共享入口维护，checker 不重建继承顺序。 */
    private fun CfirExtend.instantiatedRelatedMemberExtends(directTargetExtends: List<CfirExtend>): Set<CfirExtend> =
        checkerContext.session.instantiationRelatedMemberExtends(
            this,
            directTargetExtends,
            checkerContext.accessContext(CfirAccessKind.EXTEND),
        )

    /** 从 providers 当前 MemberSignature.ty 读取参数，代换后直接加入晚期比较集合。 */
    private fun collectStoredInstantiationSignatures(
        scope: CfirTypeScope,
        substitutor: ConeSubstitutor,
        ownerName: Name,
        scopeOwner: CfirMemberScopeOwner,
        includeConstructors: Boolean,
    ): List<InstantiatedMemberSignature> {
        val storedScope =
            checkNotNull(scope as? CfirFunctionInstantiationScope) {
                "Generic collision requires the provider's stored member table: $scope"
            }
        val signatures = mutableListOf<InstantiatedMemberSignature>()
        val ownerPackage = scopeOwner.extendOwner?.let(checkerContext.session.extendProvider::getPackageFqName)

        fun collect(table: CfirFunctionInstantiationTable) {
            for (member in table.members) {
                if (member.hasOwnGeneric) continue
                val isOwn = member.declaration in table.ownDeclarations
                if (member.isPrivate && !isOwn) continue
                if (scopeOwner.extendOwner != null && !isOwn &&
                    !checkerContext.session.accessibilityChecker.isCallableVisibleFromPackage(
                        symbol = member.declaration,
                        useSitePackage = ownerPackage,
                    )
                ) {
                    continue
                }
                val function = member.declaration.cfir as CfirFunction
                signatures +=
                    InstantiatedMemberSignature(
                        function = function,
                        name = function.instantiationMemberName(ownerName),
                        isStatic = member.isStatic,
                        parameterTypes = member.parameterTypes.map(substitutor::substituteOrSelf),
                        hasGenericTypes =
                            member.parameterTypes.any { it.containsTypeParameterSymbol() } ||
                                member.returnType.containsTypeParameterSymbol(),
                        inheritedMemberOrigin = InstantiatedMemberOrigin.Scope(member.identity),
                        isOwnMember = isOwn,
                        lookupProvenance = member.lookupProvenance,
                    )
            }
        }
        for (name in scope.getCallableNames()) collect(storedScope.functionInstantiationTable(name))
        if (includeConstructors) collect(storedScope.constructorInstantiationTable())
        return signatures
    }

    /** scope 构建仍由 providers 负责，输入域明确选择未导出过滤的实例化视图。 */
    private fun CfirClassDeclaration.instantiatedUseSiteMemberScopes(
        session: CfirSession = checkerContext.session,
        instantiatedType: ConeCangJieType,
        inheritanceProvenanceType: ConeCangJieType = instantiatedType,
        scopeOwner: CfirMemberScopeOwner,
    ): CfirCangJieScopeProvider.GenericInstantiationMemberScopes? {
        val classLike = symbol
        return session.cangjieScopeProvider.getGenericInstantiationMemberScopes(
            classSymbol = classLike,
            useSiteSession = session,
            scopeSession = checkerContext.scopeSession,
            instantiatedType = instantiatedType,
            inheritanceProvenanceType = inheritanceProvenanceType,
            scopeOwner = scopeOwner,
            memberScopeView = CfirCjmpMemberScopeView.CJMP_INSTANTIATION,
        )
    }

    /**
     * 构造当前 class-like 声明在替换器作用下的 self type。
     */
    private fun CfirClassLikeDeclaration.instantiatedSelfType(substitutor: ConeSubstitutor): ConeCangJieType? {
        val selfType = declarationSelfTypeForInstantiation() ?: return null
        return substitutor.substituteOrSelf(selfType)
    }

    /**
     * 构造当前 class-like 声明以自身类型参数为实参的 self type。
     */
    private fun CfirClassLikeDeclaration.declarationSelfTypeForInstantiation(): ConeCangJieType? {
        val classLikeSymbol = symbol as? CfirClassLikeSymbol<*> ?: return null
        val arguments =
            typeParameters.map { typeParameter ->
                ConeTypeParameterTypeImpl(typeParameter.symbol.toLookupTag())
            }
        return when (classLikeSymbol) {
            is CfirInterfaceSymbol -> {
                ConeClassLikeType(
                    lookupTag = classLikeSymbol.toLookupTag(),
                    typeArguments = arguments,
                    isInterface = true,
                )
            }

            is CfirStructSymbol -> {
                ConeStructType(
                    lookupTag = classLikeSymbol.toLookupTag(),
                    typeArguments = arguments,
                )
            }

            is CfirEnumSymbol -> {
                ConeEnumType(
                    lookupTag = classLikeSymbol.toLookupTag(),
                    typeArguments = arguments,
                    isRefEnum = classLikeSymbol.isRefEnum,
                )
            }

            else -> {
                ConeClassLikeType(
                    lookupTag = classLikeSymbol.toLookupTag(),
                    typeArguments = arguments,
                )
            }
        }
    }

    /**
     * 把类型参数替换表转换为 cone substitutor。
     */
    private fun Map<CfirTypeParameterSymbol, ConeCangJieType>.toConeSubstitutor(): ConeSubstitutor {
        if (isEmpty()) return ConeSubstitutor.Empty
        return createTypeSubstitutorByTypeConstructor(
            map = mapKeys { (symbol, _) -> symbol.toLookupTag() as TypeConstructorMarker },
            context = checkerContext.session.typeContext,
            approximateIntegerLiterals = false,
        )
    }

    /**
     * 取得实例化成员冲突诊断使用的成员名称。
     */
    private fun CfirFunction.instantiationMemberName(ownerName: Name): Name = if (this is CfirConstructor) ownerName else symbol.name

    /** 原生晚期碰撞只比较 STATIC 与当前实例化参数，不按声明指针或旧签名排除。 */
    private fun InstantiatedMemberSignature.conflictsWith(other: InstantiatedMemberSignature): Boolean =
        isStatic == other.isStatic &&
            areFunctionParameterTypesIdentical(
                parameterTypes,
                other.parameterTypes,
                ConeSubstitutor.Empty,
                ConeSubstitutor.Empty,
                checkerContext.session.typeContext,
            )

    /**
     * 渲染 class-like 声明的实例化名称。
     */
    private fun CfirClassLikeDeclaration.renderInstantiationName(substitutions: Map<CfirTypeParameterSymbol, ConeCangJieType>): Name {
        val arguments =
            typeParameters.joinToString(", ") { typeParameter ->
                substitutions[typeParameter.symbol]?.renderForInstantiationDiagnostic()
                    ?: typeParameter.symbol.name.asString()
            }
        return Name.identifier("${name.asString()}<$arguments>")
    }

    /**
     * 构造当前声明的活动实例化栈帧。
     */
    private fun CfirDeclaration.instantiationFrameOrNull(
        substitutions: Map<CfirTypeParameterSymbol, ConeCangJieType>,
    ): DeclarationInstantiationFrame? {
        val owner = this as? CfirTypeParameterRefsOwner ?: return null
        if (owner.typeParameters.isEmpty()) return null
        val arguments =
            owner.typeParameters.map { typeParameter ->
                substitutions[typeParameter.symbol] ?: return null
            }
        return DeclarationInstantiationFrame(this, arguments)
    }

    /**
     * 判断目标声明当前是否已经在活动栈中以会扩张的类型实参出现。
     */
    private fun hasExpandingActiveInstantiation(
        declaration: CfirDeclaration,
        typeArguments: List<ConeCangJieType>,
    ): Boolean {
        for (frame in activeInstantiations.asReversed()) {
            if (frame.declaration !== declaration) continue
            if (typeArguments.structurallyEqual(frame.typeArguments)) continue
            if (typeArguments.any { type ->
                    type.containsInstantiationOf(
                        declaration = declaration,
                        typeArguments = frame.typeArguments,
                    )
                }
            ) {
                return true
            }
        }
        return false
    }

    /**
     * 判断类型参数依赖图中是否存在带扩张边的环。
     */
    private fun Map<CfirTypeParameterSymbol, List<TypeParameterEdge>>.hasExpansiveCycle(): Boolean {
        for ((from, edges) in this) {
            for (edge in edges) {
                if (reaches(
                        current = edge.to,
                        target = from,
                        hasExpansiveEdge = edge.expansive,
                        visited = linkedSetOf(),
                    )
                ) {
                    return true
                }
            }
        }
        return false
    }

    /**
     * 在类型参数依赖图中判断 current 是否可达 target。
     */
    private fun Map<CfirTypeParameterSymbol, List<TypeParameterEdge>>.reaches(
        current: CfirTypeParameterSymbol,
        target: CfirTypeParameterSymbol,
        hasExpansiveEdge: Boolean,
        visited: MutableSet<Pair<CfirTypeParameterSymbol, Boolean>>,
    ): Boolean {
        if (current == target && hasExpansiveEdge) return true
        if (!visited.add(current to hasExpansiveEdge)) return false
        for (edge in this[current].orEmpty()) {
            if (reaches(edge.to, target, hasExpansiveEdge || edge.expansive, visited)) return true
        }
        return false
    }

    /**
     * 从类型结构中收集允许集合内出现的类型参数符号。
     */
    private fun ConeCangJieType.collectTypeParameterSymbols(allowed: Set<CfirTypeParameterSymbol>): Set<CfirTypeParameterSymbol> {
        val result = linkedSetOf<CfirTypeParameterSymbol>()
        val visited = IdentityHashMap<ConeCangJieType, Unit>()
        val workList = ArrayDeque<TypeTraversalItem>()
        workList.add(TypeTraversalItem(this, depth = 0))

        while (workList.isNotEmpty()) {
            val (type, depth) = workList.removeLast()
            if (depth >= TYPE_KEY_MAX_DEPTH) continue
            if (visited.put(type, Unit) != null) continue

            val typeParameter = (type as? ConeTypeParameterType)?.lookupTag?.typeParameterSymbol
            if (typeParameter != null && typeParameter in allowed) {
                result += typeParameter
            }

            for (nestedType in type.nestedTypesForTraversal()) {
                workList.add(TypeTraversalItem(nestedType, depth + 1))
            }
        }
        return result
    }

    /**
     * 判断类型结构中是否包含任意类型参数。
     */
    private fun ConeCangJieType.containsTypeParameterSymbol(): Boolean {
        val visited = IdentityHashMap<ConeCangJieType, Unit>()
        val workList = ArrayDeque<TypeTraversalItem>()
        workList.add(TypeTraversalItem(this, depth = 0))

        while (workList.isNotEmpty()) {
            val (type, depth) = workList.removeLast()
            if (depth >= TYPE_KEY_MAX_DEPTH) continue
            if (visited.put(type, Unit) != null) continue

            if (type is ConeTypeParameterType) return true

            for (nestedType in type.nestedTypesForTraversal()) {
                workList.add(TypeTraversalItem(nestedType, depth + 1))
            }
        }
        return false
    }

    /**
     * 取得类型结构遍历时需要继续下探的嵌套类型集合。
     */
    private fun ConeCangJieType.nestedTypesForTraversal(): Collection<ConeCangJieType> =
        when (this) {
            is ConeFunctionType -> parameterTypes + listOf(returnType)
            is ConeTupleType -> elementTypes
            is ConeVArrayType -> listOf(elementType)
            is ConePointerType -> listOf(pointeeType)
            is ConeIntersectionType -> intersectedTypes
            is ConeUnionType -> unionTypes
            else -> typeArguments.mapNotNull { it.type }
        }

    /**
     * 判断当前类型结构中是否包含指定声明的某个实例化形式。
     */
    private fun ConeCangJieType.containsInstantiationOf(
        declaration: CfirDeclaration,
        typeArguments: List<ConeCangJieType>,
        visited: MutableSet<ConeCangJieType> = java.util.Collections.newSetFromMap(IdentityHashMap()),
        depth: Int = 0,
    ): Boolean {
        if (depth >= TYPE_KEY_MAX_DEPTH) return false
        if (!visited.add(this)) return false
        val classifierType = this as? ConeClassifierType
        if (
            classifierType != null &&
            classifierType.toSymbol(checkerContext.session)?.cfir === declaration &&
            classifierType.typeArguments.map { it.type }.structurallyEqual(typeArguments)
        ) {
            return true
        }
        return nestedTypesForTraversal().any { nested ->
            nested.containsInstantiationOf(declaration, typeArguments, visited, depth + 1)
        }
    }

    /**
     * 判断两个类型列表是否结构相等。
     */
    private fun List<ConeCangJieType>.structurallyEqual(other: List<ConeCangJieType>): Boolean {
        if (size != other.size) return false
        val visited = mutableSetOf<TypePairKey>()
        return zip(other).all { (left, right) ->
            left.structurallyEqual(right, visited, depth = 0)
        }
    }

    /**
     * 判断两个类型结构是否相等。
     */
    private fun ConeCangJieType.structurallyEqual(
        other: ConeCangJieType,
        visited: MutableSet<TypePairKey>,
        depth: Int,
    ): Boolean {
        if (this === other) return true
        if (depth >= TYPE_KEY_MAX_DEPTH) return false
        if (!visited.add(TypePairKey(this, other))) return true
        return when (this) {
            is ConeLookupTagBasedType -> {
                val otherLookup = other as? ConeLookupTagBasedType ?: return false
                lookupTag == otherLookup.lookupTag &&
                    typeArguments.map { it.type }.structurallyEqual(
                        otherLookup.typeArguments.map { it.type },
                        visited,
                        depth + 1,
                    )
            }

            is ConeTypeParameterType -> {
                val otherParameter = other as? ConeTypeParameterType ?: return false
                lookupTag.typeParameterSymbol == otherParameter.lookupTag.typeParameterSymbol
            }

            is ConeTupleType -> {
                val otherTuple = other as? ConeTupleType ?: return false
                elementTypes.structurallyEqual(otherTuple.elementTypes, visited, depth + 1)
            }

            is ConeFunctionType -> {
                val otherFunction = other as? ConeFunctionType ?: return false
                isCFunc == otherFunction.isCFunc &&
                    isClosureType == otherFunction.isClosureType &&
                    hasVariableLenArg == otherFunction.hasVariableLenArg &&
                    parameterTypes.structurallyEqual(otherFunction.parameterTypes, visited, depth + 1) &&
                    returnType.structurallyEqual(otherFunction.returnType, visited, depth + 1)
            }

            is ConeVArrayType -> {
                val otherVArray = other as? ConeVArrayType ?: return false
                size == otherVArray.size &&
                    elementType.structurallyEqual(otherVArray.elementType, visited, depth + 1)
            }

            is ConePointerType -> {
                val otherPointer = other as? ConePointerType ?: return false
                pointeeType.structurallyEqual(otherPointer.pointeeType, visited, depth + 1)
            }

            is ConeIntersectionType -> {
                val otherIntersection = other as? ConeIntersectionType ?: return false
                intersectedTypes.toList().structurallyEqual(otherIntersection.intersectedTypes.toList(), visited, depth + 1)
            }

            is ConeUnionType -> {
                val otherUnion = other as? ConeUnionType ?: return false
                unionTypes.toList().structurallyEqual(otherUnion.unionTypes.toList(), visited, depth + 1)
            }

            is ConePrimitiveType -> {
                other is ConePrimitiveType && kind == other.kind
            }

            is ConeCStringType -> {
                other is ConeCStringType
            }

            is ConeQuestType -> {
                other is ConeQuestType
            }

            else -> {
                false
            }
        }
    }

    /**
     * 在共享 visited 集合下判断两个类型列表是否结构相等。
     */
    private fun List<ConeCangJieType>.structurallyEqual(
        other: List<ConeCangJieType>,
        visited: MutableSet<TypePairKey>,
        depth: Int,
    ): Boolean {
        if (size != other.size) return false
        return zip(other).all { (left, right) ->
            left.structurallyEqual(right, visited, depth)
        }
    }

    /**
     * 渲染实例化诊断中展示的类型文本。
     */
    private fun ConeCangJieType.renderForInstantiationDiagnostic(
        visited: MutableSet<ConeCangJieType> = java.util.Collections.newSetFromMap(IdentityHashMap()),
        depth: Int = 0,
    ): String {
        if (depth >= TYPE_KEY_MAX_DEPTH) return "..."
        if (!visited.add(this)) return "..."
        return when (this) {
            is ConeLookupTagBasedType -> {
                buildString {
                    append(lookupTag.name.asString())
                    if (typeArguments.isNotEmpty()) {
                        append(
                            typeArguments.joinToString(prefix = "<", postfix = ">") {
                                it.type.renderForInstantiationDiagnostic(visited, depth + 1)
                            },
                        )
                    }
                }
            }

            is ConeTypeParameterType -> {
                lookupTag.typeParameterSymbol.name.asString()
            }

            is ConeTupleType -> {
                elementTypes.joinToString(prefix = "(", postfix = ")") {
                    it.renderForInstantiationDiagnostic(visited, depth + 1)
                }
            }

            is ConeFunctionType -> {
                buildString {
                    append(
                        parameterTypes.joinToString(prefix = "(", postfix = ")") {
                            it.renderForInstantiationDiagnostic(visited, depth + 1)
                        },
                    )
                    append(" -> ")
                    append(returnType.renderForInstantiationDiagnostic(visited, depth + 1))
                }
            }

            is ConeVArrayType -> {
                "VArray<${elementType.renderForInstantiationDiagnostic(visited, depth + 1)}, $size>"
            }

            is ConePointerType -> {
                "CPointer<${pointeeType.renderForInstantiationDiagnostic(visited, depth + 1)}>"
            }

            is ConeIntersectionType -> {
                intersectedTypes.joinToString(prefix = "(", postfix = ")", separator = " & ") {
                    it.renderForInstantiationDiagnostic(visited, depth + 1)
                }
            }

            is ConeUnionType -> {
                unionTypes.joinToString(prefix = "(", postfix = ")", separator = " | ") {
                    it.renderForInstantiationDiagnostic(visited, depth + 1)
                }
            }

            is ConePrimitiveType -> {
                kind.typeName
            }

            is ConeCStringType -> {
                "CString"
            }

            is ConeQuestType -> {
                "?"
            }

            else -> {
                javaClass.simpleName
            }
        }
    }

    /**
     * 判断类型是否正好是指定类型参数。
     */
    private fun ConeCangJieType.isExactlyTypeParameter(symbol: CfirTypeParameterSymbol): Boolean =
        (this as? ConeTypeParameterType)?.lookupTag?.typeParameterSymbol == symbol

    /**
     * 报告泛型无限实例化诊断。
     */
    private fun reportInfiniteInstantiation(source: CjSourceElement?) {
        val diagnosticSource = source?.firstCharacterDiagnosticSource() ?: return
        val sourceKey = diagnosticSource.sourceKeyOrNull() ?: return
        if (!reportedSources.add(sourceKey)) return
        infiniteInstantiationOccurred = true
        context(checkerContext) {
            reporter.reportOn(diagnosticSource, CfirErrors.GENERIC_INFINITE_INSTANTIATION)
        }
    }

    /**
     * 报告泛型实例化导致成员函数调用歧义的诊断。
     */
    private fun reportGenericInstantiationCausesAmbiguousFunctions(
        source: CjSourceElement?,
        instantiationName: Name,
        functionName: Name,
        candidateFunctions: List<CfirFunction>,
        extendOwner: CfirExtend?,
    ) {
        val diagnosticSource = source ?: return
        val key =
            MemberInstantiationDiagnosticSourceKey(
                diagnosticSource,
                extendOwner,
            )
        memberInstantiationDiagnostics.getOrPut(key) {
            MemberInstantiationDiagnostic(
                diagnosticSource,
                instantiationName,
                functionName,
                candidateFunctions.toList(),
            )
        }
        checkerContext.recordGenericInstantiationMemberConflict(diagnosticSource)
    }

    /**
     * 官方主诊断保留首个有效碰撞的名称和候选对；其它碰撞仍在完整比较缓存中。
     * 发布表已经确定源码身份，报告器只消费不可变的主诊断载荷。
     */
    private fun publishMemberInstantiationDiagnostics() {
        for (diagnostic in memberInstantiationDiagnostics.values) {
            val relatedInformation =
                diagnostic.candidateFunctions
                    .distinctBy { it.symbol }
                    .map { it.relatedInformation("found candidate") }
            context(checkerContext) {
                reporter.reportOnWithRelatedInformation(
                    diagnostic.source,
                    CfirErrors.GENERIC_INSTANTIATION_CAUSES_AMBIGUOUS_FUNCTIONS,
                    diagnostic.instantiationName,
                    diagnostic.functionName,
                    relatedInformation,
                )
            }
        }
    }

    /**
     * 构造声明实例化去重 key。
     */
    private fun CfirDeclaration.instantiationKey(
        substitutions: Map<CfirTypeParameterSymbol, ConeCangJieType>,
    ): DeclarationInstantiationKey {
        if (substitutions.isEmpty()) return DeclarationInstantiationKey(symbol, emptyList())
        val arguments =
            (this as? CfirTypeParameterRefsOwner)
                ?.typeParameters
                ?.map { typeParameter -> substitutions.getValue(typeParameter.symbol) }
                .orEmpty()
        return DeclarationInstantiationKey(symbol, arguments)
    }

    /**
     * 从 qualified access 解析 callable 符号。
     */
    private fun CfirQualifiedAccessExpression.resolvedCallableSymbolOrNull(): CfirCallableSymbol<*>? =
        when (val reference = calleeReference) {
            is CfirResolvedErrorReference -> reference.resolvedSymbol as? CfirCallableSymbol<*>
            is CfirResolvedNamedReference -> reference.resolvedSymbol as? CfirCallableSymbol<*>
            is CfirNamedReferenceWithCandidateBase -> reference.candidateSymbol as? CfirCallableSymbol<*>
            else -> null
        }

    /**
     * 判断 callable 符号是否表示构造器形式的实例化调用。
     */
    private fun CfirCallableSymbol<*>.isConstructorLikeInstantiationCall(): Boolean {
        if (this is CfirConstructorSymbol) return true
        return when (cfir.origin) {
            CfirDeclarationOrigin.Synthetic.BuiltinArrayConstructor,
            CfirDeclarationOrigin.Synthetic.BuiltinPointerConstructor,
            CfirDeclarationOrigin.Synthetic.BuiltinCStringConstructor,
            -> true

            else -> false
        }
    }

    /**
     * 取得无限实例化诊断的根触发 source。
     */
    private fun InstantiationTrigger.infiniteInstantiationSource(): CjSourceElement? = source.takeIf { propagateSourceAsRoot }

    /**
     * 取得循环实例化诊断应使用的 source。
     */
    private fun InstantiationTrigger.cyclicInstantiationSource(
        instantiationContext: InstantiationContext?,
        targetDeclaration: CfirDeclaration?,
    ): CjSourceElement? {
        if (
            instantiationContext?.targetDeclaration != null &&
            instantiationContext.targetDeclaration !== targetDeclaration
        ) {
            // 仅从具体构造调用建立的根 context 需要把诊断归属切换到当前扩张边。
            // 声明图遍历必须保留最外层声明入口 source，官方闭环诊断依赖该入口。
            return if (instantiationContext.preferCurrentTriggerSource) {
                source ?: instantiationContext.source
            } else {
                instantiationContext.source
            }
        }
        return infiniteInstantiationSource()
    }

    /**
     * 官方 `instTriggerInfos` 记录触发实例化的 `(node, target, instTys)`。
     * CFIR 只需要 source 和 target：source 用于成员实例化诊断，target 用于区分
     * “同一声明内部的直接环”和“由外层声明触发的间接展开”。
     */
    private fun InstantiationTrigger.memberInstantiationContext(
        instantiationContext: InstantiationContext?,
        targetDeclaration: CfirDeclaration?,
    ): InstantiationContext? {
        if (instantiationContext != null) {
            if (targetDeclaration == null || instantiationContext.targetDeclaration === targetDeclaration) {
                return instantiationContext
            }
            if (!instantiationContext.preferCurrentTriggerSource) return instantiationContext
            return InstantiationContext(
                source = source ?: instantiationContext.source,
                targetDeclaration = targetDeclaration,
                ownMemberConflictSource = instantiationContext.ownMemberConflictSource,
                preferCurrentTriggerSource = true,
            )
        }
        val source = source.takeIf { propagateSourceAsRoot } ?: return null
        return InstantiationContext(
            source = source,
            targetDeclaration = targetDeclaration,
            ownMemberConflictSource = ownMemberConflictSource ?: source,
            preferCurrentTriggerSource = checkExtendInterfaces,
        )
    }
}

/** 当前遍历中的泛型 class-like/extend owner。 */
private data class GenericOwnerContext(
    /** 只有列表中的对象本身才属于声明父类型边。 */
    val superTypeRefs: List<CfirTypeRef>,
    /** owner 自己声明的类型参数身份。 */
    val typeParameterSymbols: Set<CfirTypeParameterSymbol>,
    /** 当前类型引用是否位于 typealias 声明的 RHS。 */
    val isTypeAlias: Boolean,
)

/**
 * 泛型实例化触发点。
 */
private data class InstantiationTrigger(
    /**
     * 触发点解析到的符号。
     */
    val symbol: CfirBasedSymbol<*>?,
    /**
     * 被实例化的类型参数拥有者。
     */
    val declaration: CfirTypeParameterRefsOwner?,
    /**
     * 本次实例化使用的类型实参。
     */
    val typeArguments: List<ConeCangJieType>,
    /**
     * 与 [typeArguments] 按索引对应的精确源码位置。
     */
    val typeArgumentSources: List<CjSourceElement?> = emptyList(),
    /**
     * 诊断归属的源码位置。
     */
    val source: CjSourceElement?,
    /**
     * 触发点是否位于嵌套类型实参中。
     */
    val isNestedTypeArgument: Boolean,
    /**
     * 当前触发点是否是官方实例化完整性检查认可的真实泛型引用。
     */
    val checkStaticCompleteness: Boolean = false,
    /**
     * 是否允许把 source 作为根实例化触发点传播。
     */
    val propagateSourceAsRoot: Boolean = true,
    /**
     * 实例化重复父类型检查是否需要纳入 extend 接口。
     */
    val checkExtendInterfaces: Boolean = false,
    /**
     * 重复父接口诊断优先使用的 source。
     */
    val duplicateSuperInterfaceSource: CjSourceElement? = source,
    /**
     * 是否对该触发点执行实例化重复父接口检查。
     *
     * 声明父类型的一对一类型参数转发边只传播泛型关系，尚未形成具体或合流实例化。
     */
    val checkDuplicateSupertypes: Boolean = true,
    /**
     * 是否对该触发点执行实例化成员签名冲突检查。
     */
    val checkMemberSignatures: Boolean = false,
    /**
     * 直接成员参与冲突时使用的诊断 source。
     */
    val ownMemberConflictSource: CjSourceElement? = source,
    /**
     * 内建 extend 目标 key。
     */
    val builtinTargetKey: CfirExtendTargetKey? = null,
    /**
     * 内建 extend 的具体实例化类型。
     */
    val builtinInstantiatedType: ConeCangJieType? = null,
) {
    /**
     * 当前触发点对应的类型声明目标。CJO 声明可作为消费端成员检查目标，但递归扫描仍由
     * [GenericInstantiationAnalyzer.processDeclaration] 的 Source 门控限制在本次源码声明。
     */
    val targetDeclaration: CfirDeclaration?
        get() {
            val typeAlias =
                (declaration as? CfirConstructor)
                    ?.typeAliasConstructorInfo
                    ?.typeAliasSymbol
                    ?.cfir
            return typeAlias ?: (declaration as? CfirDeclaration)
                ?.takeIf {
                    it.origin == CfirDeclarationOrigin.Source ||
                        it.origin == CfirDeclarationOrigin.Library
                }
        }
}

/**
 * 类型参数依赖图中的边。
 */
private data class TypeParameterEdge(
    /**
     * 边指向的类型参数。
     */
    val to: CfirTypeParameterSymbol,
    /**
     * 该边是否表示扩张依赖。
     */
    val expansive: Boolean,
)

/**
 * 类型遍历 worklist 条目。
 */
private data class TypeTraversalItem(
    /**
     * 待遍历类型。
     */
    val type: ConeCangJieType,
    /**
     * 当前递归深度。
     */
    val depth: Int,
)

/**
 * 活动声明实例化栈帧。
 */
private data class DeclarationInstantiationFrame(
    /**
     * 当前正在处理的声明。
     */
    val declaration: CfirDeclaration,
    /**
     * 当前声明实例化类型实参。
     */
    val typeArguments: List<ConeCangJieType>,
)

/**
 * 成员实例化诊断上下文。
 */
private data class InstantiationContext(
    /**
     * 触发实例化的源码位置。
     */
    val source: CjSourceElement,
    /**
     * 当前实例化目标声明。
     */
    val targetDeclaration: CfirDeclaration?,
    /**
     * 直接成员参与冲突时使用的诊断 source。
     */
    val ownMemberConflictSource: CjSourceElement,
    /**
     * 是否由具体构造调用建立，跨声明时诊断 source 应跟随当前扩张边。
     */
    val preferCurrentTriggerSource: Boolean,
)

/**
 * 用对象身份比较的一对类型 key。
 */
private class TypePairKey(
    /**
     * 左侧类型对象。
     */
    private val left: ConeCangJieType,
    /**
     * 右侧类型对象。
     */
    private val right: ConeCangJieType,
) {
    /**
     * 基于左右类型对象身份比较 key。
     */
    override fun equals(other: Any?): Boolean = other is TypePairKey && left === other.left && right === other.right

    /**
     * 基于左右类型对象身份计算 hash。
     */
    override fun hashCode(): Int = 31 * System.identityHashCode(left) + System.identityHashCode(right)
}

/**
 * 实例化后的成员函数签名。
 */
private data class InstantiatedMemberSignature(
    /**
     * 原始函数声明。
     */
    val function: CfirFunction,
    /**
     * 签名名称，构造器使用 owner 名称。
     */
    val name: Name,
    /**
     * 函数是否为 static。
     */
    val isStatic: Boolean,
    /**
     * 替换后的参数类型列表。
     */
    val parameterTypes: List<ConeCangJieType>,
    /**
     * 签名中是否仍含有泛型类型。
     */
    val hasGenericTypes: Boolean,
    /**
     * 继承成员在实例化前的稳定来源。
     */
    val inheritedMemberOrigin: InstantiatedMemberOrigin?,
    /**
     * 是否是当前 class-like/extend 自身声明的直接成员。
     */
    val isOwnMember: Boolean,
    /** scope 产生该签名时保留的 extend/interface 来源，供按 owner 构造实例化成员组。 */
    val lookupProvenance: CfirCallableLookupProvenance = CfirCallableLookupProvenance.None,
)

/**
 * 实例化成员在继承图中的来源身份。
 */
private sealed interface InstantiatedMemberOrigin {
    /** use-site scope 保留的直接输入成员/owner 实例身份。 */
    data class Scope(
        val identity: CfirInstantiationMemberIdentity,
    ) : InstantiatedMemberOrigin
}

/**
 * 声明实例化去重 key。
 */
private data class DeclarationInstantiationKey(
    /**
     * 声明符号。
     */
    val symbol: CfirBasedSymbol<*>,
    /**
     * 类型实参 key 列表。
     */
    val arguments: List<ConeCangJieType>,
)

/** 原生缓存保存 parent/child 的当前存储签名；两者的声明身份分别保留。 */
private data class InstantiatedMemberComparison(
    val parent: InstantiatedMemberSignature,
    val child: InstantiatedMemberSignature,
)

/** 建组时保留语义容器，不能从成员的物理声明反推当前实例化 owner。 */
private data class InstantiatedMemberSignatureGroup(
    val scopeOwner: CfirMemberScopeOwner,
    val membersByName: Map<Name, List<InstantiatedMemberSignature>>,
)

/** 比较缓存保留每个 nominal/extend 容器及其全部成员对。 */
private data class InstantiatedMemberComparisonGroup(
    val scopeOwner: CfirMemberScopeOwner,
    val comparisons: List<InstantiatedMemberComparison>,
)

private data class BuiltinMemberInstantiationKey(
    val target: CfirExtendTargetKey,
    val instantiatedType: ConeCangJieType,
)

/**
 * 成员歧义主诊断身份：同一源码树中的完整范围与 canonical extend 声明。
 * null 只表示 nominal 的触发发布域，不改变比较缓存中各个声明的实际身份。
 *
 * PSI 与 LightTree 的不同节点或 fake 包装可以指向同一触发范围；原始 source.equals
 * 不能表达该身份。仅用偏移计算 hash，允许不同文件进入同一桶，equals 仍严格区分来源。
 */
private class MemberInstantiationDiagnosticSourceKey(
    private val source: CjSourceElement,
    private val extendOwner: CfirExtend?,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MemberInstantiationDiagnosticSourceKey) return false
        return extendOwner === other.extendOwner &&
            source.startOffset == other.source.startOffset &&
            source.endOffset == other.source.endOffset &&
            (source === other.source || source.isInSameSourceTree(other.source))
    }

    override fun hashCode(): Int = 31 * (31 * source.startOffset + source.endOffset) + System.identityHashCode(extendOwner)
}

/** 首个有效碰撞的固定载荷，不把后续不同函数或不同碰撞对混入相关信息。 */
private class MemberInstantiationDiagnostic(
    val source: CjSourceElement,
    val instantiationName: Name,
    val functionName: Name,
    val candidateFunctions: List<CfirFunction>,
)

/**
 * 源码范围去重 key。
 */
private data class SourceKey(
    /**
     * 起始偏移。
     */
    val startOffset: Int,
    /**
     * 结束偏移。
     */
    val endOffset: Int,
)

/**
 * 将 source 转换为范围 key。
 */
private fun CjSourceElement?.sourceKeyOrNull(): SourceKey? {
    val source = this ?: return null
    return SourceKey(source.startOffset, source.endOffset)
}
