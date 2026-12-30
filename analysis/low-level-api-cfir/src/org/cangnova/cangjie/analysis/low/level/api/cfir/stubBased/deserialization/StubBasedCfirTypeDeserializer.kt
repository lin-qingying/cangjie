

package org.cangnova.cangjie.analysis.low.level.api.cfir.stubBased.deserialization

import org.cangnova.cangjie.builtins.StandardNames
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameterRefsOwner
import org.cangnova.cangjie.cfir.declarations.builder.CfirTypeParameterBuilder
import org.cangnova.cangjie.cfir.declarations.utils.addDefaultBoundIfNecessary
import org.cangnova.cangjie.cfir.diagnostics.ConeSimpleDiagnostic
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticKind
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeParameterSymbol
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterLookupTag
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterTypeImpl
import org.cangnova.cangjie.cfir.symbols.toLookupTag
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.ConeAttributes
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeClassLikeLookupTag
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.ConeClassifierLookupTag
import org.cangnova.cangjie.cfir.types.ConeEnumType
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.ConeFunctionType
import org.cangnova.cangjie.cfir.types.ConePointerType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.ConeRigidType
import org.cangnova.cangjie.cfir.types.ConeStructType
import org.cangnova.cangjie.cfir.types.ConeTupleType
import org.cangnova.cangjie.cfir.types.ConeTypeAliasType
import org.cangnova.cangjie.cfir.types.ConeTypeProjection
import org.cangnova.cangjie.cfir.types.ConeVArrayType
import org.cangnova.cangjie.cfir.types.StdlibClassIds
import org.cangnova.cangjie.cfir.types.builder.buildResolvedTypeRef
import org.cangnova.cangjie.cfir.types.coneType
import org.cangnova.cangjie.cfir.types.type
import org.cangnova.cangjie.cfir.withConeTypeEntry
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.psi.CjBasicType
import org.cangnova.cangjie.psi.CjFunctionType
import org.cangnova.cangjie.psi.CjNameReferenceExpression
import org.cangnova.cangjie.psi.CjOptionType
import org.cangnova.cangjie.psi.CjParenthesizedType
import org.cangnova.cangjie.psi.CjPsiFactory
import org.cangnova.cangjie.psi.CjTypeElement
import org.cangnova.cangjie.psi.CjTypeParameterListOwner
import org.cangnova.cangjie.psi.CjTypeReference
import org.cangnova.cangjie.psi.CjUserType
import org.cangnova.cangjie.psi.CjVArrayType
import org.cangnova.cangjie.psi.getTypeReference
import org.cangnova.cangjie.psi.psiUtil.parentsWithSelf
import org.cangnova.cangjie.psi.stubs.impl.CangJieNameReferenceExpressionStubImpl
import org.cangnova.cangjie.psi.stubs.impl.CangJieStubClassifierKind
import org.cangnova.cangjie.psi.stubs.impl.CangJieUserTypeStubImpl
import org.cangnova.cangjie.source.CjRealPsiSourceElement
import org.cangnova.cangjie.utils.exceptions.errorWithAttachment
import org.cangnova.cangjie.utils.exceptions.withPsiEntry

/**
 * 在反序列化签名中定位嵌套 PSI 类型。实参顺序与本文件 simpleType 的用户类型及函数类型读取一致。
 */
internal fun ConeCangJieType.findNestedType(
    typeReference: CjTypeReference,
    nestedTypeReference: CjTypeReference,
): ConeCangJieType? {
    if (typeReference === nestedTypeReference) return this
    val path =
        nestedTypeReference.parentsWithSelf
            .takeWhile { it !== typeReference }
            .filterIsInstance<CjTypeReference>()
            .toSet()
    return findNestedType(typeReference, nestedTypeReference, path)
}

private fun ConeCangJieType.findNestedType(
    typeReference: CjTypeReference,
    nestedTypeReference: CjTypeReference,
    path: Set<CjTypeReference>,
): ConeCangJieType? {
    if (typeReference === nestedTypeReference) return this
    var typeElement = typeReference.typeElement ?: return null
    var type: ConeCangJieType = this
    // Option 语法糖的内部节点是 type element，类型实参属于 Option 的实际载荷类型。
    while (typeElement is CjOptionType) {
        val option = type as? ConeEnumType ?: return null
        if (option.lookupTag.classId != StdlibClassIds.Option) return null
        type = option.typeArguments.singleOrNull()?.type ?: return null
        typeElement = typeElement.getInnerType() ?: return null
    }
    if (typeElement is CjParenthesizedType) {
        val inner = typeElement.getTypeReference()?.takeIf { it in path } ?: return null
        return type.findNestedType(inner, nestedTypeReference, path)
    }
    val argumentReferences =
        when (typeElement) {
            is CjUserType -> {
                buildList {
                    var current: CjUserType? = typeElement
                    while (current != null) {
                        current.typeArguments.mapTo(this) { it.typeReference }
                        current = current.qualifier
                    }
                }
            }

            is CjFunctionType -> {
                typeElement.parameters.map { it.typeReference } + typeElement.returnTypeReference
            }

            is CjVArrayType -> {
                typeElement.typeArguments.map { it.typeReference }
            }

            else -> {
                typeElement.typeArgumentsAsTypes
            }
        }
    val argumentTypes =
        when (type) {
            is ConeFunctionType -> type.parameterTypes + type.returnType
            is ConeTupleType -> type.elementTypes
            is ConePointerType -> listOf(type.pointeeType)
            is ConeVArrayType -> listOf(type.elementType)
            else -> type.typeArguments.map { it.type }
        }
    if (argumentTypes.size != argumentReferences.size) return null
    val index = argumentReferences.indexOfFirst { it != null && it in path }
    if (index == -1) return null
    val argumentType = argumentTypes[index] ?: return null
    return argumentType.findNestedType(checkNotNull(argumentReferences[index]), nestedTypeReference, path)
}

/**
 * 从 compiled PSI/stub 类型节点反序列化 CFIR cone type 和 type ref。
 */
internal class StubBasedCfirTypeDeserializer(
    /**
     * 反序列化类型绑定的 module data。
     */
    private val moduleData: CfirModuleData,
    /**
     * 类型注解反序列化器。
     */
    private val annotationDeserializer: StubBasedAnnotationDeserializer,
    /**
     * 外层类型反序列化器，用于解析外层类型参数。
     */
    private val parent: StubBasedCfirTypeDeserializer?,
    /**
     * 当前类型参数所属声明 symbol。
     */
    private val containingSymbol: CfirBasedSymbol<*>?,
    owner: CjTypeParameterListOwner?,
    initialOrigin: CfirDeclarationOrigin,
    /**
     * 额外可见的类型参数 symbol（例如 extend 的隐式类型参数 `T`，它来自 `.cjo` 元数据，
     * 不在 stub/PSI 中显式声明）。
     */
    private val additionalTypeParameters: Map<String, CfirTypeParameterSymbol> = emptyMap(),
) {
    /**
     * 用于从 option 类型内部文本重建类型引用的 PSI factory。
     */
    private val psiFactory: CjPsiFactory? = owner?.project?.let { CjPsiFactory(it) }

    /**
     * 当前 owner 声明的类型参数 symbol 映射。
     */
    private val typeParametersByName: Map<String, CfirTypeParameterSymbol>

    /**
     * 当前 owner 自己声明的类型参数 symbol 列表。
     */
    val ownTypeParameters: List<CfirTypeParameterSymbol>
        get() = typeParametersByName.values.toList()

    init {
        val typeParameters = owner?.typeParameters
        if (!typeParameters.isNullOrEmpty()) {
            typeParametersByName = mutableMapOf()
            val builders = mutableListOf<CfirTypeParameterBuilder>()
            for (typeParameter in typeParameters) {
                val name = typeParameter.nameAsSafeName
                val symbol =
                    CfirTypeParameterSymbol().also {
                        typeParametersByName[name.asString()] = it
                    }

                builders +=
                    CfirTypeParameterBuilder().apply {
                        source = CjRealPsiSourceElement(typeParameter)
                        moduleData = this@StubBasedCfirTypeDeserializer.moduleData
                        resolvePhase = CfirResolvePhase.ANALYZED_DEPENDENCIES
                        origin = initialOrigin
                        attributes = CfirDeclarationAttributes.EMPTY
                        this.name = name
                        this.symbol = symbol
                        this.containingDeclarationSymbol = containingSymbol ?: errorWithAttachment("Top-level type parameter ???") {
                            withPsiEntry("owner", owner)
                            withPsiEntry("parameter", typeParameter)
                        }
                        annotations +=
                            annotationDeserializer.loadAnnotations(
                                annotated = typeParameter,
                                containingDeclarationSymbol = this.containingDeclarationSymbol,
                                useSiteTargetFilter = StubBasedAnnotationDeserializer.TYPE_ANNOTATIONS_FILTER,
                            )
                    }
            }

            for ((index, typeParameter) in typeParameters.withIndex()) {
                val builder = builders[index]
                builder
                    .apply {
                        owner.typeConstraints
                            .filter { it.subjectTypeParameterName?.referencedNameAsName == typeParameter.nameAsName }
                            .forEach { typeConstraint -> typeConstraint.boundTypeReference?.let { bounds += typeRef(it) } }
                        addDefaultBoundIfNecessary()
                    }.build()
            }
        } else {
            typeParametersByName = additionalTypeParameters
        }
    }

    /**
     * 将 PSI 类型引用反序列化为已解析 CFIR type ref。
     */
    fun typeRef(typeReference: CjTypeReference): CfirTypeRef =
        buildResolvedTypeRef {
            source = CjRealPsiSourceElement(typeReference)
            annotations +=
                annotationDeserializer.loadAnnotations(
                    annotated = typeReference,
                    containingDeclarationSymbol = containingSymbol,
                    useSiteTargetFilter = StubBasedAnnotationDeserializer.TYPE_ANNOTATIONS_FILTER,
                )

            coneType = type(typeReference, ConeAttributes.Empty)
        }

    /**
     * 将 PSI 类型引用反序列化为 cone type。
     */
    fun type(typeReference: CjTypeReference): ConeCangJieType {
        val annotations =
            annotationDeserializer.loadAnnotations(
                annotated = typeReference,
                containingDeclarationSymbol = containingSymbol,
                useSiteTargetFilter = StubBasedAnnotationDeserializer.TYPE_ANNOTATIONS_FILTER,
            )
        return type(typeReference, if (annotations.isEmpty()) ConeAttributes.Empty else ConeAttributes.Empty)
    }

    /**
     * 将可空 cone type 转为刚性类型，失败时附带类型附件报错。
     */
    private val ConeCangJieType?.asRigidType: ConeRigidType
        get() =
            when (this) {
                is ConeRigidType -> {
                    this
                }

                null -> {
                    errorWithAttachment("Unexpected cone type ${this?.let { it::class.simpleName }}") {
                        withConeTypeEntry("bound", this@asRigidType)
                    }
                }
            }

    /**
     * 按类型元素种类反序列化带 [attributes] 的 cone type。
     */
    private fun type(
        typeReference: CjTypeReference,
        attributes: ConeAttributes,
    ): ConeCangJieType {
        val typeElement = typeReference.typeElement
        return when (typeElement) {
            is CjFunctionType -> deserializeFunctionType(typeReference, typeElement, attributes)
            is CjOptionType -> deserializeOptionType(typeReference, typeElement, attributes)
            is CjUserType -> deserializeUserType(typeReference, typeElement, attributes)
            else -> simpleTypeOrError(typeReference, attributes)
        }
    }

    /**
     * 反序列化函数类型。
     */
    private fun deserializeFunctionType(
        typeReference: CjTypeReference,
        type: CjFunctionType,
        attributes: ConeAttributes,
    ): ConeCangJieType = simpleTypeOrError(typeReference, attributes)

    /**
     * 反序列化用户类型。
     */
    private fun deserializeUserType(
        typeReference: CjTypeReference,
        type: CjUserType,
        attributes: ConeAttributes,
    ): ConeCangJieType = simpleTypeOrError(typeReference, attributes)

    /**
     * 反序列化仓颉 option 类型。
     */
    private fun deserializeOptionType(
        typeReference: CjTypeReference,
        type: CjOptionType,
        attributes: ConeAttributes,
    ): ConeCangJieType {
        val innerTypeElement =
            type.getInnerType()
                ?: return ConeErrorType(ConeSimpleDiagnostic("Malformed option type", DiagnosticKind.DeserializationError))
        val innerTypeReference =
            psiFactory?.createTypeIfPossible(innerTypeElement.text)
                ?: return ConeErrorType(ConeSimpleDiagnostic("Malformed option type", DiagnosticKind.DeserializationError))
        val componentType = type(innerTypeReference, attributes)
        /*
         * `Option` 在 std.core 是 enum（官方 `Option<T>` 也按 enum 处理），不能建成 class-like：
         * 值语义/穷尽性/匹配等判定都按 `ConeEnumType` 分支走。
         *
         * 注意：`.cjo` 反编译链路不产生 `OPTION_TYPE` stub（反编译器把 `Option<T>` 渲染成
         * USER_TYPE，由 kind 机制给出 ENUM），这条分支只服务带 Option 语法糖的 stub PSI。
         */
        return ConeEnumType(
            StdlibClassIds.Option.toLookupTag(),
            typeArguments = listOf(componentType),
            attributes = attributes,
        )
    }

    /**
     * 按名称在当前或外层上下文中查找类型参数 lookup tag。
     */
    private fun typeParameterSymbol(typeParameterName: String): ConeTypeParameterLookupTag? =
        typeParametersByName[typeParameterName]?.toLookupTag() ?: parent?.typeParameterSymbol(typeParameterName)

    /**
     * 返回 class-like symbol 声明的类型参数 symbol 列表。
     */
    fun CfirClassLikeSymbol<*>.typeParameters(): List<CfirTypeParameterSymbol> =
        (cfir as? CfirTypeParameterRefsOwner)?.typeParameters?.map { it.symbol }.orEmpty()

    /**
     * 尝试把 PSI 类型引用反序列化为简单刚性类型。
     */
    private fun simpleType(
        typeReference: CjTypeReference,
        attributes: ConeAttributes,
    ): ConeRigidType? {
        /*
         * 基础类型在语法层是独立的 [CjBasicType] 节点，既不是 [CjUserType] 也没有
         * classId，需要按名称直接映射到对应 primitive。它必须先于 [typeSymbol] 处理：
         * `typeSymbol` 只认 function type 与 user type，会让 `Unit` 这类节点返回 null，
         * 进而被 `simpleTypeOrError` 兜底成 `?!id:0` 错误类型。cjo 路径由
         * `CfirTypeDeserializer` 的 `TypeKind.Unit -> ConePrimitiveType.UNIT` 覆盖，
         * stub 路径此前缺失这一映射，导致 `println()` 这类返回 `Unit` 的库函数
         * 因全部重载返回类型失效而误报 NO_MATCH_FUNCTION_DECLARATION_FOR_CALL。
         */
        val basicType = (typeReference.typeElement as? CjBasicType)?.let { basicTypeOf(it.name) }
        if (basicType != null) return basicType

        val constructor = typeSymbol(typeReference) ?: return null
        if (constructor is ConeTypeParameterLookupTag) {
            return ConeTypeParameterTypeImpl(constructor, attributes)
        }
        if (constructor !is ConeClassLikeLookupTag) return null

        val typeElement = typeReference.typeElement
        val arguments: List<ConeTypeProjection> =
            when (typeElement) {
                is CjUserType -> {
                    buildList<ConeTypeProjection> {
                        var current: CjUserType? = typeElement
                        while (current != null) {
                            current.typeArguments.forEach { projection ->
                                projection.typeReference?.let { add(type(it)) }
                            }
                            current = current.qualifier
                        }
                    }
                }

                is CjFunctionType -> {
                    buildList<ConeTypeProjection> {
                        typeElement.parameters.mapTo(this) { parameter ->
                            type(
                                parameter.typeReference ?: errorWithAttachment("Function type parameter lacks type reference") {
                                    withPsiEntry("parameter", parameter)
                                },
                            )
                        }
                        val returnTypeReference =
                            typeElement.returnTypeReference
                                ?: errorWithAttachment("Function type lacks return type reference") {
                                    withPsiEntry("typeReference", typeReference)
                                }
                        add(type(returnTypeReference))
                    }
                }

                else -> {
                    errorWithAttachment("not supported ${typeElement?.let { it::class }}") {
                        withPsiEntry("typeElement", typeElement)
                    }
                }
            }

        if (constructor.classId == StdlibClassIds.CPointer) {
            val pointeeType =
                arguments.singleOrNull()?.type
                    ?: return ConeErrorType(
                        ConeSimpleDiagnostic("Malformed CPointer type", DiagnosticKind.DeserializationError),
                    )
            return ConePointerType(pointeeType, attributes)
        }

        /*
         * 别名与声明种类都来自 USER_TYPE stub 的反编译元数据（由 `TypeCjoStubBuilder` 写入，
         * 位置对齐 Kotlin `KotlinUserTypeStub.abbreviatedType` 与 `StubBasedClassDeserialization`
         * 的 kind 判定）。反序列化期**不做名字解析、也不展开 RHS**：展开由 use-site 的
         * `directExpansionType` 完成，因此跨包、嵌套、泛型别名都成立，也避免回调 provider。
         */
        val userTypeStub = (typeElement as? CjUserType)?.let { userTypeStub(it) }
        userTypeStub?.typeAliasClassId?.let { typeAliasClassId ->
            return ConeTypeAliasType(
                classId = typeAliasClassId,
                expandedType = null,
                typeArguments = arguments,
                attributes = attributes,
            )
        }
        /*
         * `This` 类型（cjo `CompositeTyInfo.isThisTy`）必须与 `.cjo` 读侧一致：
         * `CfirTypeDeserializer.convertClassType` 会把它映射为 `ConeClassLikeType.isThisType`，
         * 反编译器也把它写进 USER_TYPE stub，这里只读回。
         */
        val isThisType = userTypeStub?.isThisType == true
        return when (userTypeStub?.classifierKind) {
            CangJieStubClassifierKind.STRUCT -> {
                ConeStructType(constructor, arguments, attributes)
            }

            CangJieStubClassifierKind.ENUM -> {
                ConeEnumType(constructor, arguments, attributes)
            }

            CangJieStubClassifierKind.INTERFACE -> {
                ConeClassLikeType(constructor, arguments, attributes, isInterface = true, isThisType = isThisType)
            }

            else -> {
                ConeClassLikeType(constructor, arguments, attributes, isThisType = isThisType)
            }
        }
    }

    /**
     * 取该 user type 的反编译 stub（含别名 ClassId / 声明种类元数据）。
     *
     * 用本模块既有的 [compiledStub]（`classId()` 也走它）：反编译类型反序列化**只能吃
     * stub-backed PSI**，AST-backed PSI 在 `typeSymbol()`/`classId()` 阶段就会失败，
     * 这里与其保持同一契约，不做静默降级。
     */
    private fun userTypeStub(userType: CjUserType): CangJieUserTypeStubImpl = userType.compiledStub

    /**
     * 将 PSI 类型引用反序列化为简单类型，失败时返回错误类型。
     */
    private fun simpleTypeOrError(
        typeReference: CjTypeReference,
        attributes: ConeAttributes,
    ): ConeRigidType =
        simpleType(typeReference, attributes) ?: ConeErrorType(ConeSimpleDiagnostic("?!id:0", DiagnosticKind.DeserializationError))

    /**
     * 从 PSI 类型引用恢复 classifier lookup tag。
     */
    private fun typeSymbol(typeReference: CjTypeReference): ConeClassifierLookupTag? {
        val typeElement = typeReference.typeElement
        if (typeElement is CjFunctionType) {
            val arity = typeElement.parameters.size
            val functionClassId = StandardNames.getFunctionClassId(arity)
            return functionClassId.toLookupTag()
        }
        val type = typeElement as? CjUserType ?: return null
        val referencedName = type.referencedName ?: return null
        if (type.qualifier == null) {
            typeParameterSymbol(referencedName)?.let { return it }
        }
        return type.classId().toLookupTag()
    }
}

/**
 * 基础类型名到对应 primitive 的映射。
 *
 * 名称集合与语法层 `CjTokens.BASICTYPES` 保持一致：parser 只对该集合内的 token 产生
 * [CjBasicType]（见 `CangJieParsing.parseBasicType`），因此这里返回 `null` 就意味着
 * 该基础类型名尚未接入类型系统，应由调用方按未知类型兜底而不是猜一个类型。
 */
private fun basicTypeOf(name: String): ConePrimitiveType? =
    when (name) {
        "Unit" -> ConePrimitiveType.UNIT
        "Bool" -> ConePrimitiveType.BOOLEAN
        "Int8" -> ConePrimitiveType.INT8
        "Int16" -> ConePrimitiveType.INT16
        "Int32" -> ConePrimitiveType.INT32
        "Int64" -> ConePrimitiveType.INT64
        "IntNative" -> ConePrimitiveType.INT_NATIVE
        "UInt8" -> ConePrimitiveType.UINT8
        "UInt16" -> ConePrimitiveType.UINT16
        "UInt32" -> ConePrimitiveType.UINT32
        "UInt64" -> ConePrimitiveType.UINT64
        "UIntNative" -> ConePrimitiveType.UINT_NATIVE
        "Float16" -> ConePrimitiveType.FLOAT16
        "Float32" -> ConePrimitiveType.FLOAT32
        "Float64" -> ConePrimitiveType.FLOAT64
        "Rune" -> ConePrimitiveType.RUNE
        "Nothing" -> ConePrimitiveType.NOTHING
        else -> null
    }

/**
 * Retrieves classId from [CjUserType] for compiled code only.
 *
 * It relies on [org.cangnova.cangjie.psi.stubs.impl.CangJieNameReferenceExpressionStubImpl.isClassRef],
 * which is set during cls analysis only.
 */
internal fun CjUserType.classId(): ClassId {
    val packageFragments = mutableListOf<String>()
    val classFragments = mutableListOf<String>()

    fun collectFragments(type: CjUserType) {
        type.qualifier?.let(::collectFragments)

        val referenceExpression = type.referenceExpression as? CjNameReferenceExpression
        if (referenceExpression != null) {
            val referencedName = referenceExpression.referencedName
            val referenceExpressionStub: CangJieNameReferenceExpressionStubImpl = referenceExpression.compiledStub
            if (referenceExpressionStub.isClassRef) {
                classFragments.add(referencedName)
            } else {
                packageFragments.add(referencedName)
            }
        }
    }
    collectFragments(this)
    return ClassId(
        FqName.fromSegments(packageFragments),
        FqName.fromSegments(classFragments),
    )
}
