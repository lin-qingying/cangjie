package org.cangnova.cangjie.cfir.analysis.checkers

import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext
import org.cangnova.cangjie.cfir.analysis.checkers.declaration.satisfiesGenericUpperBounds
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameterRef
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticReporter
import org.cangnova.cangjie.cfir.diagnostics.reportOn
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor
import org.cangnova.cangjie.cfir.resolve.toSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterType
import org.cangnova.cangjie.cfir.symbols.constructType
import org.cangnova.cangjie.cfir.types.CfirErrorTypeRef
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.CfirUserTypeRef
import org.cangnova.cangjie.cfir.types.CfirCTypeSemantics
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeClassifierType
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.ConeIntersectionType
import org.cangnova.cangjie.cfir.types.ConeTypeAliasType
import org.cangnova.cangjie.cfir.types.ConeTypeContext
import org.cangnova.cangjie.cfir.types.abbreviatedType
import org.cangnova.cangjie.cfir.types.classIdOrPrimitiveClassId
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.resolve.substitution.createTypeSubstitutorByTypeConstructor
import org.cangnova.cangjie.cfir.types.declaredUpperBoundConeTypeOrNull
import org.cangnova.cangjie.cfir.types.declaredUpperBoundRefsAfterTypeResolve
import org.cangnova.cangjie.cfir.types.hasInvalidDeclaredUpperBounds
import org.cangnova.cangjie.cfir.types.hasSupertypeWithGivenClassId
import org.cangnova.cangjie.cfir.types.isLegalDeclaredUpperBound
import org.cangnova.cangjie.cfir.types.type
import org.cangnova.cangjie.cfir.types.typeContext
import org.cangnova.cangjie.source.CjFakeSourceElementKind
import org.cangnova.cangjie.source.CjSourceElement
import org.cangnova.cangjie.source.CjSourceElementOffsetStrategy
import org.cangnova.cangjie.source.fakeElement
import org.cangnova.cangjie.type.AbstractTypeChecker
import org.cangnova.cangjie.type.model.TypeConstructorMarker

/**
 * 泛型实参上界检查的共享实现。
 *
 * 对齐 Kotlin FIR `FirUpperBoundViolatedHelpers`：类型使用处和限定访问表达式
 * 共享同一套 upper-bound 校验，只由调用方提供声明侧类型参数、实参和使用点替换。
 */
context(context: CheckerContext, reporter: DiagnosticReporter)
internal fun checkUpperBoundViolated(
    typeRef: CfirResolvedTypeRef,
    isIgnoreTypeParameters: Boolean = false,
    useTypeArgumentStartSource: Boolean = false,
    reportDiagnostics: Boolean = true,
): Boolean {
    if (typeRef is CfirErrorTypeRef) return false
    val coneType = typeRef.coneType
    val notExpandedType = coneType.abbreviatedType as? ConeTypeAliasType ?: coneType as? ConeTypeAliasType
    if (notExpandedType != null) {
        return checkUpperBoundViolatedForTypealiasExpansion(
            notExpandedType = notExpandedType,
            fallbackSource = typeRef.source ?: typeRef.delegatedTypeRef?.source,
            useTypeArgumentStartSource = useTypeArgumentStartSource,
            reportDiagnostics = reportDiagnostics,
        )
    }
    return checkUpperBoundViolated(
        type = coneType,
        sourceTypeRef = typeRef.delegatedTypeRef,
        fallbackSource = typeRef.source,
        isIgnoreTypeParameters = isIgnoreTypeParameters,
        useTypeArgumentStartSource = useTypeArgumentStartSource,
        reportDiagnostics = reportDiagnostics,
    )
}

/**
 * 查询类型引用是否包含不能继续参与后续表达式语义的非法泛型实例化。
 *
 * 这与 [checkUpperBoundViolated] 的报告职责分离：上界检查器仍负责产生唯一的
 * `GENERIC_TYPE_ARGUMENT_NOT_MATCH_CONSTRAINT`；使用点检查器消费此结果判断后续语义，
 * 包括父接口实例化合法性，以及表达式中的 classifier/interface 调用检查。
 * 未解析或歧义的类型是独立的签名错误，不证明某个已确定泛型实例违反上界。
 */
context(context: CheckerContext, reporter: DiagnosticReporter)
internal fun CfirTypeRef.hasInvalidGenericTypeArgument(): Boolean {
    if (this is CfirErrorTypeRef) return false
    val resolvedTypeRef = this as? CfirResolvedTypeRef ?: return false
    if (resolvedTypeRef.coneType is ConeErrorType) return false
    val result = checkUpperBoundViolated(
        typeRef = resolvedTypeRef,
        reportDiagnostics = false,
    )
    return result
}

/**
 * 使用点类型是否为违反其声明上界的泛型实例化（只判定不报告）。
 *
 * `GENERIC_TYPE_ARGUMENT_NOT_MATCH_CONSTRAINT` 的唯一报告点仍是 [checkUpperBoundViolated]
 * （声明级与使用点检查器）。该查询供「类型已失效 ⇒ 不再从它派生普通值类型不匹配」的消费者
 * 使用，对齐官方 `CheckGenericDeclInstantiation`（TypeCheckGeneric.cpp:218-287）返回 false
 * 之后下游检查整体跳过的效果。
 *
 * 官方对照实验（cjc 1.0.5）：`class C<T> where T <: I {}` 时 `let v: C<Unit> = 1` 与
 * `foo(1)` 一条诊断都不报；把约束换成 `class C<T> {}` 后同一份代码报 2 条
 * `sema_cannot_convert_literal`。即失效边界由「实例化是否违反上界」决定。
 *
 * [fallbackSource] 仅用于让嵌套实参的递归判定有位置可用，不参与报告；为 null 时只判定顶层实参。
 */
context(context: CheckerContext, reporter: DiagnosticReporter)
internal fun ConeCangJieType.violatesDeclaredGenericUpperBound(
    fallbackSource: CjSourceElement? = null,
): Boolean = checkUpperBoundViolated(
    type = this,
    sourceTypeRef = null,
    fallbackSource = fallbackSource,
    reportDiagnostics = false,
)

/**
 * 单个泛型实参违反的声明上界；null 表示不违规。
 *
 * 官方 `CheckUpperBoundsLegalityRecursively` 的逐实参判定。报告路径与只判定路径共用这一实现，
 * 因此 `ConeErrorType` / 自身上界已失效的实参 / `isIgnoreTypeParameters` 的排除条件只有一处；
 * 返回值同时供诊断渲染（`b =` 上界类型）与失效判定使用。
 */
context(context: CheckerContext)
private fun genericArgumentViolatedUpperBound(
    argumentType: ConeCangJieType,
    upperBounds: List<ConeCangJieType>,
    substitutor: ConeSubstitutor,
    isIgnoreTypeParameters: Boolean,
): ConeCangJieType? {
    if (argumentType is ConeErrorType) return null
    if (argumentType.isGenericTypeWithInvalidUpperBound()) return null
    if (isIgnoreTypeParameters && (argumentType.typeArguments.isNotEmpty() || argumentType is ConeTypeParameterType)) {
        return null
    }
    if (upperBounds.isEmpty()) return null

    val substitutedUpperBound = substitutor.substituteOrSelf(
        context.session.typeContext.intersectTypes(upperBounds) as ConeCangJieType,
    ) as ConeCangJieType
    if (substitutedUpperBound is ConeErrorType) return null
    return substitutedUpperBound.takeIf { !argumentType.satisfiesGenericArgumentUpperBound(it) }
}

/**
 * 检查一个已解析类型在使用点上的泛型实参是否满足声明上界。
 *
 * 调用方可以提供原始 source type ref，用于把诊断精确落到用户写出的类型实参；
 * 当 source 不可用时使用 fallback source 作为兜底位置。
 */
context(context: CheckerContext, reporter: DiagnosticReporter)
internal fun checkUpperBoundViolated(
    type: ConeCangJieType,
    sourceTypeRef: CfirTypeRef?,
    fallbackSource: CjSourceElement?,
    isIgnoreTypeParameters: Boolean = false,
    useTypeArgumentStartSource: Boolean = false,
    reportDiagnostics: Boolean = true,
): Boolean {
    val expandedType =
        type.fullyExpandedType(context.session) as? ConeClassifierType
            ?: return false
    if (expandedType.typeArguments.isEmpty()) return false

    val symbol = expandedType.toSymbol(context.session) as? CfirClassLikeSymbol<*> ?: return false
    val typeParameters = symbol.cfir.typeParameters
    if (typeParameters.isEmpty()) return false

    val sourceArguments = sourceTypeRef.originalUserTypeRef()
        ?.qualifier
        ?.lastOrNull()
        ?.typeArguments
        .orEmpty()
    val canMapArgumentSources = sourceArguments.size == expandedType.typeArguments.size
    val genericSource = sourceTypeRef?.source ?: fallbackSource
    val substitutor = createGenericUseSiteSubstitutor(
        typeParameters = typeParameters.take(minOf(typeParameters.size, expandedType.typeArguments.size)),
        resolvedArguments = expandedType.typeArguments.map { it.type },
        typeContext = context.session.typeContext,
    )

    return checkUpperBoundViolated(
        typeParameters = typeParameters,
        argumentTypes = expandedType.typeArguments.map { it.type },
        argumentSources = expandedType.typeArguments.indices.map { index ->
            sourceArguments.getOrNull(index)
                .takeIf { canMapArgumentSources }
                ?.source
                ?: genericSource?.firstCharacterDiagnosticSource()
        },
        sourceTypeRefs = sourceArguments.takeIf { canMapArgumentSources },
        fallbackSource = genericSource,
        substitutor = substitutor,
        diagnosticGenericType = expandedType,
        isIgnoreTypeParameters = isIgnoreTypeParameters,
        useTypeArgumentStartSource = useTypeArgumentStartSource,
        reportDiagnostics = reportDiagnostics,
    )
}

/**
 * 检查类型别名展开后的实际泛型类型是否违反上界。
 *
 * 诊断中仍保留未展开的 typealias 类型作为展示对象，避免把用户写出的别名
 * 直接替换成内部展开类型。
 */
context(context: CheckerContext, reporter: DiagnosticReporter)
internal fun checkUpperBoundViolatedForTypealiasExpansion(
    notExpandedType: ConeTypeAliasType,
    fallbackSource: CjSourceElement?,
    useTypeArgumentStartSource: Boolean = false,
    reportDiagnostics: Boolean = true,
): Boolean {
    val expandedType = notExpandedType.fullyExpandedType(context.session) as? ConeClassifierType
        ?: return false
    if (expandedType.typeArguments.isEmpty()) return false

    val symbol = expandedType.toSymbol(context.session) as? CfirClassLikeSymbol<*> ?: return false
    val typeParameters = symbol.cfir.typeParameters
    if (typeParameters.isEmpty()) return false

    val substitutor = createGenericUseSiteSubstitutor(
        typeParameters = typeParameters.take(minOf(typeParameters.size, expandedType.typeArguments.size)),
        resolvedArguments = expandedType.typeArguments.map { it.type },
        typeContext = context.session.typeContext,
    )

    return checkUpperBoundViolated(
        typeParameters = typeParameters,
        argumentTypes = expandedType.typeArguments.map { it.type },
        argumentSources = expandedType.typeArguments.indices.map {
            fallbackSource?.firstCharacterDiagnosticSource()
        },
        sourceTypeRefs = null,
        fallbackSource = fallbackSource,
        substitutor = substitutor,
        diagnosticGenericType = notExpandedType,
        useTypeArgumentStartSource = useTypeArgumentStartSource,
        reportDiagnostics = reportDiagnostics,
    )
}

/**
 * 按声明侧类型参数、源码 type argument refs 和调用方提供的替换器检查上界。
 */
context(context: CheckerContext, reporter: DiagnosticReporter)
internal fun checkUpperBoundViolated(
    typeParameters: List<CfirTypeParameterRef>,
    typeArgumentRefs: List<CfirTypeRef>,
    substitutor: ConeSubstitutor,
    fallbackSource: CjSourceElement?,
) {
    checkUpperBoundViolated(
        typeParameters = typeParameters,
        argumentTypes = typeArgumentRefs.map { it.coneTypeOrNull },
        argumentSources = typeArgumentRefs.map { it.source },
        sourceTypeRefs = typeArgumentRefs,
        fallbackSource = fallbackSource,
        substitutor = substitutor,
        diagnosticGenericType = null,
    )
}

/**
 * 为泛型使用点创建类型参数到实际类型实参的替换器。
 *
 * [additionalSubstitutions] 用于调用方先注入外层声明或类型别名展开时已经确定的替换。
 */
internal fun createGenericUseSiteSubstitutor(
    typeParameters: List<CfirTypeParameterRef>,
    resolvedArguments: List<ConeCangJieType>,
    typeContext: ConeTypeContext,
    additionalSubstitutions: Map<TypeConstructorMarker, ConeCangJieType> = emptyMap(),
): ConeSubstitutor {
    val substitutions = LinkedHashMap<TypeConstructorMarker, ConeCangJieType>(additionalSubstitutions)
    typeParameters.zip(resolvedArguments).forEach { (typeParameter, argument) ->
        substitutions[typeParameter.symbol.toLookupTag() as TypeConstructorMarker] = argument
    }
    return createTypeSubstitutorByTypeConstructor(
        map = substitutions,
        context = typeContext,
        approximateIntegerLiterals = false,
    )
}

/**
 * 泛型上界检查的核心实现。
 *
 * 该函数同时处理当前层实参的上界验证，以及嵌套泛型实参的递归验证；
 * 诊断位置按源码 type argument、泛型整体 source、fallback source 的顺序选择。
 */
context(context: CheckerContext, reporter: DiagnosticReporter)
private fun checkUpperBoundViolated(
    typeParameters: List<CfirTypeParameterRef>,
    argumentTypes: List<ConeCangJieType?>,
    argumentSources: List<CjSourceElement?>,
    sourceTypeRefs: List<CfirTypeRef>?,
    fallbackSource: CjSourceElement?,
    substitutor: ConeSubstitutor,
    diagnosticGenericType: ConeCangJieType?,
    isIgnoreTypeParameters: Boolean = false,
    useTypeArgumentStartSource: Boolean = false,
    reportDiagnostics: Boolean = true,
): Boolean {
    var hasInvalidArgument = false
    val count = minOf(typeParameters.size, argumentTypes.size)
    for (index in 0 until count) {
        val argumentType = argumentTypes[index] ?: continue
        val sourceTypeRef = sourceTypeRefs?.getOrNull(index)
        val argumentSource = argumentSources.getOrNull(index)
            ?.let { source ->
                if (useTypeArgumentStartSource) source.firstCharacterDiagnosticSource() else source
            }
            ?: fallbackSource

        val violatedUpperBound = genericArgumentViolatedUpperBound(
            argumentType = argumentType,
            upperBounds = typeParameters[index].declaredUpperBoundTypes(),
            substitutor = substitutor,
            isIgnoreTypeParameters = isIgnoreTypeParameters,
        )
        val violatesCurrentUpperBound = violatedUpperBound != null

        val hasInvalidNestedArgument = if (sourceTypeRef == null && argumentSource == null) {
            false
        } else {
            checkUpperBoundViolated(
                type = argumentType,
                sourceTypeRef = sourceTypeRef,
                fallbackSource = argumentSource,
                isIgnoreTypeParameters = isIgnoreTypeParameters,
                useTypeArgumentStartSource = useTypeArgumentStartSource,
                reportDiagnostics = reportDiagnostics,
            )
        }

        /**
         * 官方 `CheckUpperBoundsLegalityRecursively` 在发现更深层的非法实例化后，
         * 只保留最深层实参诊断；当前层由声明级诊断覆盖，不能再重复标记外层泛型名。
         */
        if (reportDiagnostics && violatedUpperBound != null && !hasInvalidNestedArgument) {
            if (argumentSource != null) {
                reporter.reportOn(
                    source = argumentSource,
                    factory = CfirErrors.GENERIC_TYPE_ARGUMENT_NOT_MATCH_CONSTRAINT,
                    a = argumentType,
                    b = violatedUpperBound,
                    c = diagnosticGenericType ?: typeParameters[index].symbol.constructType(),
                )
            }
        }
        hasInvalidArgument = hasInvalidArgument || violatesCurrentUpperBound || hasInvalidNestedArgument
    }
    return hasInvalidArgument
}

/**
 * 检查泛型实参是否满足声明上界。
 *
 * `CType` 是仓颉 FFI 的语义约束，而不是普通 class/interface 继承边。官方
 * `Ty::IsMetCType` 会把 `Unit` 等 CType 原子接受为 `T <: CType`，但 `CType`
 * 接口本身不能作为该约束的实参。这里先调用唯一的 CType 语义 owner，再把其他
 * 上界交给通用类型检查器，避免把所有泛型约束都特殊化。
 */
context(context: CheckerContext)
private fun ConeCangJieType.satisfiesGenericArgumentUpperBound(
    upperBound: ConeCangJieType,
): Boolean {
    val session = context.session
    val expandedUpperBound = upperBound.fullyExpandedType(session)
    if (expandedUpperBound.containsCTypeUpperBound(session)) {
        val satisfiesCType = when (this) {
            is ConeTypeParameterType -> hasSupertypeWithGivenClassId(
                org.cangnova.cangjie.cfir.types.StdlibClassIds.CType,
                session.typeContext,
            )
            is org.cangnova.cangjie.cfir.types.ConeTypeVariableType -> {
                val originalTypeParameter = typeConstructor.originalTypeParameter
                    as? org.cangnova.cangjie.cfir.symbols.ConeTypeParameterLookupTag
                originalTypeParameter?.typeParameterSymbol?.cfir?.bounds
                    ?.mapNotNull { bound -> bound.coneTypeOrNull?.fullyExpandedType(session) }
                    ?.any { bound ->
                        bound.classIdOrPrimitiveClassId == org.cangnova.cangjie.cfir.types.StdlibClassIds.CType ||
                            bound.hasSupertypeWithGivenClassId(
                                org.cangnova.cangjie.cfir.types.StdlibClassIds.CType,
                                session.typeContext,
                            )
                    } == true
            }
            else -> CfirCTypeSemantics.isMetCType(session, this)
        }
        if (!satisfiesCType) return false
        val nonCTypeUpperBounds = expandedUpperBound.nonCTypeUpperBounds(session)
        return nonCTypeUpperBounds.all { nonCTypeUpperBound ->
            satisfiesNonCTypeUpperBound(nonCTypeUpperBound)
        }
    }
    return satisfiesNonCTypeUpperBound(upperBound)
}

/**
 * 泛型实参对单个非 CType 上界的满足判断。
 *
 * 具体类型仍走普通子类型；类型参数实参必须走官方 `Assumption` 上界，否则
 * `T <: A<T>` 会被误判为不满足 `A.T <: C1` 这类由递归上界暴露出来的约束。
 * 该判定与声明级检查共用同一个 owner，见 `satisfiesGenericUpperBounds`。
 */
context(context: CheckerContext)
private fun ConeCangJieType.satisfiesNonCTypeUpperBound(upperBound: ConeCangJieType): Boolean {
    if (this is ConeTypeParameterType && satisfiesGenericUpperBounds(listOf(upperBound))) return true
    return AbstractTypeChecker.isSubtypeOfForGenericArgument(
        context.session.typeContext,
        this,
        upperBound,
    )
}

/** 判断一个已展开上界中是否包含官方 CType 约束分量。 */
private fun ConeCangJieType.containsCTypeUpperBound(
    session: org.cangnova.cangjie.cfir.session.CfirSession,
): Boolean = when (this) {
    is ConeIntersectionType -> intersectedTypes.any { it.fullyExpandedType(session).containsCTypeUpperBound(session) }
    else -> classIdOrPrimitiveClassId == org.cangnova.cangjie.cfir.types.StdlibClassIds.CType
}

/** 删除 intersection 中由 CType 语义 owner 单独验证的上界分量。 */
private fun ConeCangJieType.nonCTypeUpperBounds(
    session: org.cangnova.cangjie.cfir.session.CfirSession,
): List<ConeCangJieType> = when (this) {
    is ConeIntersectionType -> intersectedTypes.flatMap { it.fullyExpandedType(session).nonCTypeUpperBounds(session) }
    else -> if (classIdOrPrimitiveClassId == org.cangnova.cangjie.cfir.types.StdlibClassIds.CType) {
        emptyList()
    } else {
        listOf(this)
    }
}

/**
 * 判断类型参数自身是否携带非法上界。
 *
 * 当实参对应的类型参数定义已经有非法上界时，使用点不再重复报告普通上界不匹配。
 */
context(context: CheckerContext)
private fun ConeCangJieType.isGenericTypeWithInvalidUpperBound(): Boolean {
    val typeParameterType = this as? ConeTypeParameterType ?: return false
    return typeParameterType.hasInvalidDeclaredUpperBounds(context.session)
}

/** 判断该类型参数声明是否携带非法上界（合法性检查全部失败时视为非法）。 */
context(context: CheckerContext)
private fun CfirTypeParameterRef.hasInvalidDeclaredUpperBounds(): Boolean =
    symbol.toLookupTag().hasInvalidDeclaredUpperBounds(context.session)

/** 读取声明上界类型，优先返回合法子集；全部非法时原样返回，保证检查仍有候选可报。 */
context(context: CheckerContext)
private fun CfirTypeParameterRef.declaredUpperBoundTypes(): List<ConeCangJieType> {
    val bounds = symbol.toLookupTag()
        .declaredUpperBoundRefsAfterTypeResolve()
        .mapNotNull { it.declaredUpperBoundConeTypeOrNull() }
        .filterNot { it is ConeErrorType }
    return bounds.filter { it.isLegalDeclaredUpperBound(context.session) }
        .ifEmpty { bounds }
}

/**
 * 从 resolved type ref 链中还原用户源码写出的 type ref。
 */
private fun CfirTypeRef?.originalUserTypeRef(): CfirUserTypeRef? =
    when (this) {
        is CfirUserTypeRef -> this
        is CfirResolvedTypeRef -> delegatedTypeRef.originalUserTypeRef()
        else -> null
    }

/**
 * 为类型引用诊断创建只覆盖首字符的 source。
 *
 * 上界错误通常应该定位到具体类型实参起点，而不是整个复杂 type ref。
 */
internal fun CjSourceElement.firstCharacterDiagnosticSource(): CjSourceElement =
    fakeElement(
        CjFakeSourceElementKind.ErrorTypeRef,
        CjSourceElementOffsetStrategy.Custom.Initialized(
            startOffset = startOffset,
            endOffset = (startOffset + 1).coerceAtMost(endOffset),
        ),
    )
