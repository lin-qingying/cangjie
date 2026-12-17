package org.cangnova.cangjie.cfir.resolve.providers

import org.cangnova.cangjie.cfir.resolve.substitution.createTypeSubstitutorByTypeConstructor

import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirTypeAlias
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.resolve.fullyExpandedTypeUsingAbbreviation
import org.cangnova.cangjie.cfir.resolve.toSymbol
import org.cangnova.cangjie.cfir.types.directComponentTypes
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.ConeEnumType
import java.util.Collections
import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.typeAwareSupertypeProviderOrNull
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterType
import org.cangnova.cangjie.cfir.symbols.constructType
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeCStringType
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.ConeFunctionType
import org.cangnova.cangjie.cfir.types.ConeLookupTagBasedType
import org.cangnova.cangjie.cfir.types.ConePointerType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.ConeTupleType
import org.cangnova.cangjie.cfir.types.ConeTypeAliasType
import org.cangnova.cangjie.cfir.types.ConeTypeVariableType
import org.cangnova.cangjie.cfir.types.ConeVArrayType
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.classIdOrPrimitiveClassId
import org.cangnova.cangjie.cfir.types.collectUpperBounds
import org.cangnova.cangjie.cfir.types.forEachType
import org.cangnova.cangjie.cfir.types.declaredUpperBoundMemberLookupTypeOrNull
import org.cangnova.cangjie.cfir.types.hasInconsistentDeclaredClassUpperBounds
import org.cangnova.cangjie.cfir.types.idealExtendLookupTypes
import org.cangnova.cangjie.cfir.types.type
import org.cangnova.cangjie.cfir.types.typeContext
import org.cangnova.cangjie.cfir.types.declarationTypeArguments
import org.cangnova.cangjie.cfir.types.withoutAbbreviation
import org.cangnova.cangjie.type.AbstractTypeChecker
import org.cangnova.cangjie.type.model.TypeConstructorMarker

/**
 * extend 目标类型与 use-site 接收者类型匹配后的替换结果。
 *
 * 这是 providers 层的共享语义入口：use-site substitution scope 与调用解析
 * receiver 检查必须使用同一套 extend 目标匹配规则，避免签名替换和候选适用性分叉。
 *
 * @property substitutor 从 extend 类型参数到 use-site 实参的替换器。
 * @property substitutedReceiverType 应用替换后的 receiver 类型。
 */
data class CfirExtendDeclarationSubstitution(
    /**
     * 从 extend 声明类型参数到当前 use-site receiver 实参的替换器。
     */
    val substitutor: ConeSubstitutor,
    /**
     * 将替换器应用到 extend 目标模式后得到的实际 receiver 类型。
     */
    val substitutedReceiverType: ConeCangJieType,
)

/**
 * 原生 GenerateTypeMappingByTy 的成员准备映射。按实际 kind/声明逐位置递归；不成立的位置
 * 不产生替换，原参数保持原类型。该结果不授予候选适用性，也不要求所有 extend 参数被覆盖。
 */
fun prepareExtendMemberTypeMapping(
    session: CfirSession,
    sourceType: ConeCangJieType,
    destinationType: ConeCangJieType,
    symbols: CfirSymbolProvider,
    aliasExpansion: (CfirTypeAlias) -> ConeCangJieType?,
): Map<TypeConstructorMarker, ConeCangJieType> {
    val mappings = linkedMapOf<TypeConstructorMarker, ConeCangJieType>()
    val visited = hashSetOf<Pair<ConeCangJieType, ConeCangJieType>>()
    fun visit(source: ConeCangJieType, destination: ConeCangJieType) {
        val from = source.semanticExtendMatchType(session, symbols, aliasExpansion)
        val to = destination.semanticExtendMatchType(session, symbols, aliasExpansion)
        if (!visited.add(from to to)) return
        if (from is ConeErrorType || to is ConeErrorType) return
        if (from is ConeTypeParameterType) { mappings.putIfAbsent(from.lookupTag, to); return }
        if (from::class != to::class) return
        if (from is ConeLookupTagBasedType && to is ConeLookupTagBasedType) {
            val declaration = from.lookupTag.toSymbol(session, symbols) ?: return
            if (declaration !== to.lookupTag.toSymbol(session, symbols)) return
        }
        if (from is ConePrimitiveType && to is ConePrimitiveType && from.kind != to.kind) return
        if (from is ConeClassLikeType && to is ConeClassLikeType &&
            (from.isInterface != to.isInterface || from.isThisType != to.isThisType || from.rawArrayDimensions != to.rawArrayDimensions)) return
        if (from is ConeEnumType && to is ConeEnumType && from.isRefEnum != to.isRefEnum) return
        if (from is ConeFunctionType && to is ConeFunctionType &&
            (from.isCFunc != to.isCFunc || from.isClosureType != to.isClosureType)) return
        val left = from.directComponentTypes()
        val right = to.directComponentTypes()
        if (left.size != right.size) return
        left.indices.forEach { visit(left[it], right[it]) }
    }
    visit(sourceType, destinationType)
    return Collections.unmodifiableMap(mappings)
}

/**
 * 在接收者类型、类型参数的声明上界及其直接父类型链上匹配 extend 目标类型。
 *
 * 与 `CfirClassSubstitutionScope` 原有语义一致：extend 的所有类型参数都必须能从
 * 目标类型模式中被接收者约束，否则该 extend 对当前 use-site 不成立。
 */
fun findExtendDeclarationSubstitution(
    session: CfirSession,
    extend: CfirExtend,
    concreteReceiverType: ConeCangJieType,
    symbolProvider: CfirSymbolProvider = session.symbolProvider,
    supertypeProvider: CfirTypeAwareSupertypeProvider? = session.typeAwareSupertypeProviderOrNull,
    expandedConeType: (CfirTypeAlias) -> ConeCangJieType? = { it.expandedTypeRef.coneTypeOrNull },
): CfirExtendDeclarationSubstitution? {
    val queue = ArrayDeque<ConeCangJieType>()
    val visited = linkedSetOf<ConeCangJieType>()
    queue += concreteReceiverType

    while (queue.isNotEmpty()) {
        val current = queue.removeFirst()
        if (!visited.add(current)) continue

        val typeParameterReceiver = current.fullyExpandedTypeUsingAbbreviation(session, symbolProvider, expandedConeType) as? ConeTypeParameterType
        if (typeParameterReceiver != null) {
            // 类型参数的成员查找来自声明上界；官方 GenerateTypeMappingForUpperBounds
            // 同样从实际上界生成 extend 映射，不能用尚未实例化的 extend owner 类型代替。
            if (!typeParameterReceiver.hasInconsistentDeclaredClassUpperBounds(session)) {
                queue.addAll(
                    typeParameterReceiver
                        .collectUpperBounds(session.typeContext)
                        .mapNotNull { it.declaredUpperBoundMemberLookupTypeOrNull(session) },
                )
            }
            continue
        }

        val targetPattern = extend.extendedTypeRef.coneTypeOrNull ?: return null
        createExtendDeclarationSubstitution(session, extend, targetPattern, current, symbolProvider, expandedConeType)?.let { return it }

        queue.addAll(supertypeProvider?.getDirectSupertypes(current).orEmpty())
    }

    return null
}

/**
 * 判断 extend 接口边在官方赋值/子类型谓词语义下是否成立。
 *
 * 官方 `TypeManager::HasExtendInterfaceTyHelper` 为谓词路径构建映射时，
 * 在查询类型的原始拼写层取 `extendedType` 的**顶层实参**，且只对其中
 * "直接的类型参数"（`DynamicCast<TyVar*>` 命中）建立代换；
 * 嵌套实参（如 `extend<X> A<B<X>>` 中的 `B<X>`）不会展开。等价判据为：
 * 接口类型中引用到的 extend 类型形参必须全部能由 direct 映射覆盖——
 * 覆盖不全的边在官方路径上保持含 TyVar 的形状，永远无法与具体目标匹配。于是：
 *
 * - `extend<X> A<X> <: I<X>` 与 `A<Int64>`：映射 `{X|->Int64}` 覆盖 `I<X>` 中的 `X`，边成立；
 * - `extend<X> A<B<X>> <: I<Int64>`：接口实参是常量，无需覆盖，边成立；
 * - `extend<X> A<B<X>> <: I<X>`：映射为空，`I<X>` 中的 `X` 无法覆盖，边不成立（cjc 报 mismatched types）；
 * - `extend<X, Y> A<X, B<Y>> <: I<X>`：`X` 直接映射覆盖，`Y` 未被接口引用，边成立；
 * - `extend<Y> C<Y> <: I<Y>` 与 `C<Int64>`（`type C<X> = GennericClassA<Array<X>, Array<X>>`）：
 *   官方查询类型已经是展开后的 `GennericClassA<Array<Int64>, Array<Int64>>`，而 extend
 *   目标的顶层实参是 `Array<Y>`，不是直接的 `TyVar`；因此不会建立 `Y -> Int64` 映射，
 *   该接口边不成立。调用处的 typealias 原始拼写不能重新注入此谓词路径。
 *
 * 成员查找、可达性遍历等结构化语义（官方 `GetAllExtendInterfaceTyHelper`）不受本判据影响。
 */
fun isExtendSuperTypeRefPredicateVisible(
    session: CfirSession,
    extend: CfirExtend,
    targetPattern: ConeCangJieType,
    concreteReceiverType: ConeCangJieType,
    superTypeRefType: ConeCangJieType,
    symbolProvider: CfirSymbolProvider = session.symbolProvider,
    expandedConeType: (CfirTypeAlias) -> ConeCangJieType? = { it.expandedTypeRef.coneTypeOrNull },
): Boolean {
    val extendTypeParameterConstructors = extend.typeParameters.mapTo(linkedSetOf<TypeConstructorMarker>()) {
        it.symbol.toLookupTag()
    }
    if (extendTypeParameterConstructors.isEmpty()) return true

    // 官方等价判据：direct-only 映射必须覆盖接口类型中引用到的全部 extend 类型形参。
    // 覆盖完整的边等价于官方 `GetInstantiatedTy` 产出的可实例化边；覆盖不全的边
    // 在官方路径上保持含 TyVar 的形状，永远无法与具体目标类型匹配。
    val referencedExtendParameters = mutableSetOf<TypeConstructorMarker>()
    superTypeRefType.forEachType { type ->
        if (type is ConeTypeParameterType && type.lookupTag in extendTypeParameterConstructors) {
            referencedExtendParameters += type.lookupTag
        }
    }
    if (referencedExtendParameters.isEmpty()) return true

    // 官方 `HasExtendInterfaceTyHelper` 只检查已解析查询类型的顶层实参；
    // typealias 的原始拼写已经在语义类型展开阶段消失，不能作为另一套映射来源。
    val semanticPattern = targetPattern.semanticExtendMatchType(session, symbolProvider, expandedConeType)
    val semanticReceiver = concreteReceiverType.semanticExtendMatchType(session, symbolProvider, expandedConeType)
    val patternArguments = semanticPattern.extendPredicateTypeArguments()
    val receiverArguments = semanticReceiver.extendPredicateTypeArguments()
    val directSubstitutions = linkedMapOf<TypeConstructorMarker, ConeCangJieType>()
    patternArguments.forEachIndexed { index, patternArgument ->
        val patternType = patternArgument
        if (patternType is ConeTypeParameterType && patternType.lookupTag in extendTypeParameterConstructors) {
            receiverArguments.getOrNull(index)?.let { receiverArgument ->
                directSubstitutions.putIfAbsent(patternType.lookupTag, receiverArgument)
            }
        }
    }

    return referencedExtendParameters.all { it in directSubstitutions }
}

/**
 * 取得官方 `TypeManager::GetTypeArgs` 对当前类型的直接类型实参。
 *
 * `ConePointerType` 的通用 [ConeCangJieType.typeArguments] 为空，但官方
 * `PointerTy` 仍把 pointee 放在 `typeArgs[0]`；函数与元组同样需要暴露其
 * 结构性实参，才能让 extend 的顶层 direct mapping 与官方保持一致。
 */
private fun ConeCangJieType.extendPredicateTypeArguments(): List<ConeCangJieType> = declarationTypeArguments().map { it.type }

/**
 * 在单个已确定 receiver 类型上匹配 extend 目标，并校验 extend 自身泛型约束。
 *
 * 官方编译器在成员访问候选过滤中通过 `CheckGenericDeclInstantiation` 删除不满足
 * extend 约束的目标；这里是 CFIR providers 层的等价入口，供类型感知父类型、
 * use-site member scope 和调用解析共享。
 */
fun createExtendDeclarationSubstitution(
    session: CfirSession,
    extend: CfirExtend,
    targetPattern: ConeCangJieType,
    concreteReceiverType: ConeCangJieType,
    symbolProvider: CfirSymbolProvider = session.symbolProvider,
    expandedConeType: (CfirTypeAlias) -> ConeCangJieType? = { it.expandedTypeRef.coneTypeOrNull },
): CfirExtendDeclarationSubstitution? {
    return createExtendDeclarationSubstitution(
        session = session,
        extend = extend,
        targetPattern = targetPattern,
        concreteReceiverType = concreteReceiverType,
        checkGenericConstraints = true,
        symbolProvider = symbolProvider,
        expandedConeType = expandedConeType,
    )
}

/**
 * 只完成 extend 目标类型匹配，不过滤 where 约束。
 *
 * 调用解析和普通父类型查询必须使用 [createExtendDeclarationSubstitution]；
 * 这个入口只供约束系统把 `extend<T> Option<T> <: I where T <: I`
 * 派生成 `T <: I` 这样的初始约束，不能作为成员可见性或子类型成功的判据。
 */
fun createExtendDeclarationSubstitutionForConstraintDerivation(
    session: CfirSession,
    extend: CfirExtend,
    targetPattern: ConeCangJieType,
    concreteReceiverType: ConeCangJieType,
    symbolProvider: CfirSymbolProvider = session.symbolProvider,
    expandedConeType: (CfirTypeAlias) -> ConeCangJieType? = { it.expandedTypeRef.coneTypeOrNull },
): CfirExtendDeclarationSubstitution? {
    return createExtendDeclarationSubstitution(
        session = session,
        extend = extend,
        targetPattern = targetPattern,
        concreteReceiverType = concreteReceiverType,
        checkGenericConstraints = false,
        symbolProvider = symbolProvider,
        expandedConeType = expandedConeType,
    )
}

/**
 * 内部实现：匹配 extend 目标类型，并按调用方要求决定是否校验 where/upper-bound 约束。
 */
private fun createExtendDeclarationSubstitution(
    session: CfirSession,
    extend: CfirExtend,
    targetPattern: ConeCangJieType,
    concreteReceiverType: ConeCangJieType,
    checkGenericConstraints: Boolean,
    symbolProvider: CfirSymbolProvider,
    expandedConeType: (CfirTypeAlias) -> ConeCangJieType?,
): CfirExtendDeclarationSubstitution? {
    /*
     * 官方 extend map 以 typealias 展开后的真实类型参与适用性匹配；alias 身份只属于
     * 声明/渲染元数据，不能成为另一套 receiver 等价关系。递归 matcher 会对每一层
     * 再做同样展开，使嵌套类型实参中的 alias 也遵守这一规则。
     */
    val semanticTargetPattern = targetPattern.semanticExtendMatchType(session, symbolProvider, expandedConeType)
    // 接口可以作为 extend 声明实现的父类型，但不能作为扩展目标。非法声明不进入语义成员图。
    if (semanticTargetPattern is ConeClassLikeType && semanticTargetPattern.isInterface) return null
    val semanticReceiverType = concreteReceiverType.semanticExtendMatchType(session, symbolProvider, expandedConeType)
    val substitutions = linkedMapOf<TypeConstructorMarker, ConeCangJieType>()
    val extendTypeParameterConstructors = extend.typeParameters.mapTo(linkedSetOf<TypeConstructorMarker>()) {
        it.symbol.toLookupTag()
    }

    if (!matchExtendTargetType(
            session = session,
            pattern = semanticTargetPattern,
            actual = semanticReceiverType,
            extendTypeParameterConstructors = extendTypeParameterConstructors,
            substitutions = substitutions,
            symbolProvider = symbolProvider,
            expandedConeType = expandedConeType,
        )
    ) {
        return null
    }
    if (extendTypeParameterConstructors.any { it !in substitutions }) {
        return null
    }

    val substitutor = substitutions.takeIf { it.isNotEmpty() }?.let { createTypeSubstitutorByTypeConstructor(it, session.typeContext, false) }
        ?: ConeSubstitutor.Empty
    if (checkGenericConstraints && !extend.satisfiesGenericConstraints(session, substitutor, symbolProvider, expandedConeType)) {
        return null
    }
    return CfirExtendDeclarationSubstitution(
        substitutor = substitutor,
        substitutedReceiverType = substitutor.substituteOrSelf(semanticTargetPattern),
    )
}

/**
 * 校验 extend 声明类型参数在当前 use-site 实例化后是否满足声明侧 upper bounds。
 *
 * 如果实际实参仍是类型参数，按官方 `CheckGenericDeclInstantiation` 的 generic 分支，
 * 允许它的任一已知上界满足目标上界。
 */
private fun CfirExtend.satisfiesGenericConstraints(
    session: CfirSession,
    substitutor: ConeSubstitutor,
    symbolProvider: CfirSymbolProvider,
    expandedConeType: (CfirTypeAlias) -> ConeCangJieType?,
): Boolean {
    for (typeParameter in typeParameters) {
        val typeParameterSymbol = typeParameter.symbol
        typeParameterSymbol.lazyResolveToPhase(CfirResolvePhase.TYPES)

        val actualType = substitutor.substituteOrSelf(typeParameterSymbol.constructType())
            .semanticExtendMatchType(session, symbolProvider, expandedConeType)
        for (bound in typeParameterSymbol.resolvedBounds) {
            val upperBound = substitutor.substituteOrSelf(bound.coneType)
                .semanticExtendMatchType(session, symbolProvider, expandedConeType)
            if (upperBound is ConeErrorType || actualType is ConeErrorType) return false
            if (!actualType.satisfiesUpperBound(session, upperBound, substitutor)) {
                return false
            }
        }
    }
    return true
}

/**
 * 判断当前类型是否满足给定 upper bound。
 *
 * 对类型参数实参，会继续检查其已解析上界是否可以满足目标上界。
 */
private fun ConeCangJieType.satisfiesUpperBound(
    session: CfirSession,
    upperBound: ConeCangJieType,
    substitutor: ConeSubstitutor,
): Boolean {
    /*
     * 官方 CheckGenericDeclInstantiation 使用普通 IsSubtype，允许 Option boxing；
     * extend where/upper-bound 不能另行收紧为“禁止装箱”的子类型关系。
     */
    if (AbstractTypeChecker.isSubtypeOf(session.typeContext, this, upperBound)) {
        return true
    }

    if (this is ConeTypeVariableType) {
        /*
         * fresh inference type variable 还不是最终实例化类型。
         * 这里必须先暴露 extend 父类型，让约束系统从 expected type、显式类型实参和实参类型共同求解；
         * 最终写回后的 concrete/type-parameter 类型仍会在同一入口用真实上界重新过滤。
         */
        return true
    }

    val typeParameterType = this as? ConeTypeParameterType ?: return false
    return typeParameterType.collectUpperBounds(session.typeContext).any { actualUpperBound ->
        val substitutedUpperBound = substitutor.substituteOrSelf(actualUpperBound)
        substitutedUpperBound !is ConeErrorType &&
                AbstractTypeChecker.isSubtypeOf(
                    session.typeContext,
                    substitutedUpperBound,
                    upperBound,
                )
    }
}

/**
 * 递归匹配 extend 目标类型模式与实际 receiver 类型。
 *
 * 匹配成功时会把 extend 类型参数构造器写入 [substitutions]。
 */
private fun matchExtendTargetType(
    session: CfirSession,
    pattern: ConeCangJieType,
    actual: ConeCangJieType,
    extendTypeParameterConstructors: Set<TypeConstructorMarker>,
    substitutions: MutableMap<TypeConstructorMarker, ConeCangJieType>,
    symbolProvider: CfirSymbolProvider,
    expandedConeType: (CfirTypeAlias) -> ConeCangJieType?,
): Boolean {
    val semanticPattern = pattern.semanticExtendMatchType(session, symbolProvider, expandedConeType)
    val semanticActual = actual.semanticExtendMatchType(session, symbolProvider, expandedConeType)
    return when (semanticPattern) {
        is ConeTypeParameterType -> {
            val typeParameterConstructor = semanticPattern.lookupTag
            if (typeParameterConstructor !in extendTypeParameterConstructors) {
                semanticActual is ConeTypeParameterType && semanticPattern.lookupTag == semanticActual.lookupTag
            } else {
                val existing = substitutions[typeParameterConstructor]
                existing == null || AbstractTypeChecker.equalTypes(session.typeContext, existing, semanticActual)
            }.also { matches ->
                if (matches) {
                    substitutions.putIfAbsent(typeParameterConstructor, semanticActual)
                }
            }
        }

        is ConePrimitiveType -> {
            semanticActual is ConePrimitiveType && semanticPattern.kind == semanticActual.kind ||
                    semanticActual.idealExtendLookupTypes.any { it.kind == semanticPattern.kind }
        }

        is ConePointerType -> {
            val actualPointer = semanticActual as? ConePointerType ?: return false
            matchExtendTargetType(
                session = session,
                pattern = semanticPattern.pointeeType,
                actual = actualPointer.pointeeType,
                extendTypeParameterConstructors = extendTypeParameterConstructors,
                substitutions = substitutions,
                symbolProvider = symbolProvider,
                expandedConeType = expandedConeType,
            )
        }

        is ConeCStringType -> semanticActual is ConeCStringType

        is ConeTypeAliasType -> {
            // 已解析 alias 必须在 semanticExtendMatchType 中展开；未展开时不能按别名身份伪造适用性。
            false
        }

        is ConeLookupTagBasedType -> {
            val actualClassifier = semanticActual as? ConeLookupTagBasedType ?: return false
            if (semanticPattern.classIdOrPrimitiveClassId != actualClassifier.classIdOrPrimitiveClassId) return false
            val patternArguments = semanticPattern.declarationTypeArguments()
            val actualArguments = actualClassifier.declarationTypeArguments()
            if (patternArguments.size != actualArguments.size) return false

            patternArguments.indices.all { index ->
                matchExtendTargetType(
                    session = session,
                    pattern = patternArguments[index].type,
                    actual = actualArguments[index].type,
                    extendTypeParameterConstructors = extendTypeParameterConstructors,
                    substitutions = substitutions,
                    symbolProvider = symbolProvider,
                    expandedConeType = expandedConeType,
                )
            }
        }

        is ConeTupleType -> {
            val actualTuple = semanticActual as? ConeTupleType ?: return false
            semanticPattern.elementTypes.matchExtendTypeList(
                session = session,
                actualTypes = actualTuple.elementTypes,
                extendTypeParameterConstructors = extendTypeParameterConstructors,
                substitutions = substitutions,
                symbolProvider = symbolProvider,
                expandedConeType = expandedConeType,
            )
        }

        is ConeFunctionType -> {
            val actualFunction = semanticActual as? ConeFunctionType ?: return false
            if (semanticPattern.isCFunc != actualFunction.isCFunc ||
                semanticPattern.isClosureType != actualFunction.isClosureType ||
                semanticPattern.hasVariableLenArg != actualFunction.hasVariableLenArg
            ) {
                return false
            }
            semanticPattern.parameterTypes.matchExtendTypeList(
                session = session,
                actualTypes = actualFunction.parameterTypes,
                extendTypeParameterConstructors = extendTypeParameterConstructors,
                substitutions = substitutions,
                symbolProvider = symbolProvider,
                expandedConeType = expandedConeType,
            ) && matchExtendTargetType(
                session = session,
                pattern = semanticPattern.returnType,
                actual = actualFunction.returnType,
                extendTypeParameterConstructors = extendTypeParameterConstructors,
                substitutions = substitutions,
                symbolProvider = symbolProvider,
                expandedConeType = expandedConeType,
            )
        }

        is ConeVArrayType -> {
            val actualArray = semanticActual as? ConeVArrayType ?: return false
            semanticPattern.size == actualArray.size && matchExtendTargetType(
                session = session,
                pattern = semanticPattern.elementType,
                actual = actualArray.elementType,
                extendTypeParameterConstructors = extendTypeParameterConstructors,
                substitutions = substitutions,
                symbolProvider = symbolProvider,
                expandedConeType = expandedConeType,
            )
        }

        else -> semanticPattern == semanticActual
    }
}

/**
 * 返回 extend 目标匹配使用的真实类型视图。
 *
 * 每一层递归都执行该转换，保证 `A<Alias<T>>` 与 `A<Real<Int64>>` 也按展开后的
 * 类型结构生成同一份类型参数映射；缩写属性继续保留在原始 type ref 中供 IDE 使用。
 */
private fun ConeCangJieType.semanticExtendMatchType(
    session: CfirSession,
    symbolProvider: CfirSymbolProvider,
    expandedConeType: (CfirTypeAlias) -> ConeCangJieType?,
): ConeCangJieType = fullyExpandedTypeUsingAbbreviation(session, symbolProvider, expandedConeType)

/** 逐位置递归匹配同一类型构造器的子类型列表。 */
private fun List<ConeCangJieType>.matchExtendTypeList(
    session: CfirSession,
    actualTypes: List<ConeCangJieType>,
    extendTypeParameterConstructors: Set<TypeConstructorMarker>,
    substitutions: MutableMap<TypeConstructorMarker, ConeCangJieType>,
    symbolProvider: CfirSymbolProvider,
    expandedConeType: (CfirTypeAlias) -> ConeCangJieType?,
): Boolean {
    if (size != actualTypes.size) return false
    return indices.all { index ->
        matchExtendTargetType(
            session = session,
            pattern = this[index],
            actual = actualTypes[index],
            extendTypeParameterConstructors = extendTypeParameterConstructors,
            substitutions = substitutions,
            symbolProvider = symbolProvider,
            expandedConeType = expandedConeType,
        )
    }
}
