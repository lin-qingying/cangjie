package org.cangnova.cangjie.chir.core.serializer

import CHIRFormat.CHIRExprKind
import CHIRFormat.CHIRTypeKind
import CHIRFormat.IntrinsicKind
import CHIRFormat.OverflowStrategy
import org.cangnova.cangjie.chir.core.attribute.ChirBooleanAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.*
import org.cangnova.cangjie.chir.core.declaration.*
import org.cangnova.cangjie.chir.core.expression.*
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.*
import org.cangnova.cangjie.chir.core.type.*
import org.cangnova.cangjie.chir.core.value.*
import org.cangnova.cangjie.chir.official.stdx.CHIRFormat.*
import org.cangnova.cangjie.chir.official.stdx.CHIRFormat.CHIRPackageT as StdxPackage
import org.cangnova.cangjie.chir.official.stdx.CHIRFormat.TypeElemUnion as StdxTypeUnion
import org.cangnova.cangjie.chir.official.stdx.CHIRFormat.ValueElemUnion as StdxValueUnion
import org.cangnova.cangjie.chir.official.stdx.CHIRFormat.ExpressionElemUnion as StdxExpressionUnion
import org.cangnova.cangjie.chir.official.stdx.CHIRFormat.CustomTypeDefElemUnion as StdxDefinitionUnion
import java.nio.charset.StandardCharsets
import java.util.Base64

private typealias ExpressionBaseEncoder = (UByte, List<UInt>, ChirTypeRef?) -> ExpressionT
private typealias ExpressionUnionEncoder = (Byte, Any) -> StdxExpressionUnion

internal data class StdxCodecModuleIdentity(
    val name: String,
    val semanticId: ChirSemanticId,
)

internal data class StdxCodecPathMetadata(
    val packageSemanticId: ChirSemanticId,
    val expressionSemanticIds: Map<UInt, ChirSemanticId>,
    val definitionSemanticIds: Map<UInt, ChirSemanticId>,
    val functionModules: Map<UInt, StdxCodecModuleIdentity>,
    val blockNames: Map<UInt, String>,
)

internal data class StdxCodecDebugMetadata(
    val operation: String,
    val sourceCodeIdentifier: String?,
    val accurateEnvironmentObjectTypeId: UInt?,
)

/** Stdx CHIR schema 的仓内 CHIR 编码器。 */
internal object OfficialStdxChirPackageEncoder {
    private const val PATH_METADATA_PREFIX = "cangjie-ide-stdx-chir-v1"
    private const val DEBUG_METADATA_PREFIX = "cangjie-ide-stdx-debug-v1"
    private val unitType = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
    private val booleanType = ChirResolvedTypeRef(ChirPrimitiveType.BOOL)
    private val floatingLiteralTypes = setOf(ChirPrimitiveType.FLOAT16, ChirPrimitiveType.FLOAT32, ChirPrimitiveType.FLOAT64)

    fun serialize(chirPackage: ChirPackage): ByteArray {
        val context = EncodeContext(chirPackage)
        val groupIdsByFunction = context.values
            .filter { it.kind == EncValueKind.Function && it.function?.hasBody == true }
            .mapIndexed { index, value -> value.function!!.semanticId.value to (context.values.size + index + 1).toUInt() }
            .toMap()
        var nextSyntheticValueId = (context.values.size + groupIdsByFunction.size + 1).toUInt()
        val importedParameterIds = linkedMapOf<String, List<UInt>>()
        val importedParameters = buildList {
            context.values.filter { it.kind == EncValueKind.ImportedFunction }.forEach { encoded ->
                val function = encoded.value as ChirImportedFunctionValue
                val functionType = (function.type as? ChirResolvedTypeRef)?.type as? ChirFunctionType
                    ?: throw ChirSerializationException("imported function ${function.semanticId} has no Stdx function type")
                val parameterIds = functionType.parameterTypes.mapIndexed { index, parameterType ->
                    val id = nextSyntheticValueId++
                    add(encodeImportedParameter(encoded, index, parameterType, context))
                    id
                }
                importedParameterIds[function.semanticId.value] = parameterIds
            }
        }
        val packageObject = StdxPackage()
        packageObject.name = chirPackage.name
        packageObject.path = encodeCodecPath(chirPackage, context)
        packageObject.pkgAccessLevel = encodeAccessLevel(chirPackage.accessLevel)
        packageObject.phase = Phase.RAW.toInt()
        packageObject.types = context.types.map { encodeType(it, context) }.toTypedArray()
        packageObject.values = (
            context.values.map { encodeValue(it, context, groupIdsByFunction, importedParameterIds) } +
                context.values.filter { it.kind == EncValueKind.Function && it.function?.hasBody == true }
                    .map { encodeBlockGroup(it, context) } + importedParameters
            ).toTypedArray()
        packageObject.exprs = context.exprs.map { encodeExpression(it, context) }.toTypedArray()
        packageObject.defs = context.nominalTypes.map { encodeDefinition(it, context) }.toTypedArray()
        packageObject.packageInitFunc = chirPackage.packageInitFunctionId?.let { context.valueIdOf(it.value).toLong() } ?: 0L
        packageObject.packageLiteralInitFunc = chirPackage.packageLiteralInitFunctionId?.let { context.valueIdOf(it.value).toLong() } ?: 0L
        return packageObject.serializeToBinary()
    }

    private fun encodeAccessLevel(access: ChirPackageAccessLevel): Int = when (access) {
        ChirPackageAccessLevel.INTERNAL -> PackageAccessLevel.INTERNAL.toInt()
        ChirPackageAccessLevel.PUBLIC -> PackageAccessLevel.PUBLIC.toInt()
        ChirPackageAccessLevel.PRIVATE -> throw ChirSerializationException(
            "Stdx CHIR has no private package access level",
        )
    }

    private fun functionType(function: ChirFunctionDeclaration): ChirResolvedTypeRef =
        ChirResolvedTypeRef(
            ChirFunctionType(
                parameterTypes = function.parameters.map { it.type },
                returnType = function.returnType,
            ),
        )

    private fun encodeCodecPath(chirPackage: ChirPackage, context: EncodeContext): String = buildString {
        append(PATH_METADATA_PREFIX)
        append('\n')
        append(base64(chirPackage.semanticId.value))
        append('\n')
        context.exprs.forEach { expression ->
            append("e\t")
            append(expression.id)
            append('\t')
            append(base64(expression.semanticId))
            append('\n')
        }
        context.values.filter { it.kind == EncValueKind.Function }.forEach { function ->
            append("m\t")
            append(function.id)
            append('\t')
            append(base64(function.moduleName.orEmpty()))
            append('\t')
            append(base64(function.moduleSemanticId.orEmpty()))
            append('\n')
        }
        context.values.filter { it.kind == EncValueKind.Block }.forEach { block ->
            append("b\t")
            append(block.id)
            append('\t')
            append(base64(checkNotNull(block.block).name))
            append('\n')
        }
        context.nominalTypes.forEach { nominal ->
            val declarationId = when (val type = nominal.type) {
                is ChirStructType -> type.declarationId
                is ChirClassType -> type.declarationId
                is ChirEnumType -> type.declarationId
                else -> throw ChirSerializationException("unsupported nominal type ${nominal.type::class.simpleName}")
            }
            val declaration = context.nominalDeclarations[declarationId]
                ?: throw ChirSerializationException("nominal type ${declarationId.qualifiedName} has no declaration record")
            append("d\t")
            append(nominal.definitionId)
            append('\t')
            append(base64(declaration.semanticId.value))
            append('\n')
        }
    }

    internal fun decodeCodecPath(path: String?): StdxCodecPathMetadata? {
        if (path == null || !path.startsWith("$PATH_METADATA_PREFIX\n")) return null
        val lines = path.split('\n')
        val packageId = lines.getOrNull(1)?.let(::fromBase64)
            ?.takeIf(String::isNotBlank)
            ?.let(::ChirSemanticId)
            ?: throw ChirSerializationException("Stdx codec metadata has no package semantic identity")
        val expressionIds = linkedMapOf<UInt, ChirSemanticId>()
        val definitionIds = linkedMapOf<UInt, ChirSemanticId>()
        val functionModules = linkedMapOf<UInt, StdxCodecModuleIdentity>()
        val blockNames = linkedMapOf<UInt, String>()
        lines.drop(2).filter(String::isNotBlank).forEach { line ->
            val columns = line.split('\t')
            when (columns.firstOrNull()) {
                "e" -> {
                    val id = columns.getOrNull(1)?.toUIntOrNull()
                        ?: throw ChirSerializationException("Stdx codec metadata has an invalid expression id")
                    val identity = columns.getOrNull(2)?.let(::fromBase64)
                        ?.takeIf(String::isNotBlank)
                        ?.let(::ChirSemanticId)
                        ?: throw ChirSerializationException("Stdx codec metadata has no expression identity for EXPRESSION#$id")
                    expressionIds[id] = identity
                }
                "m" -> {
                    val id = columns.getOrNull(1)?.toUIntOrNull()
                        ?: throw ChirSerializationException("Stdx codec metadata has an invalid function id")
                    val name = columns.getOrNull(2)?.let(::fromBase64)
                        ?: throw ChirSerializationException("Stdx codec metadata has no module name for VALUE#$id")
                    val identity = columns.getOrNull(3)?.let(::fromBase64)
                        ?.takeIf(String::isNotBlank)
                        ?.let(::ChirSemanticId)
                        ?: throw ChirSerializationException("Stdx codec metadata has no module identity for VALUE#$id")
                    functionModules[id] = StdxCodecModuleIdentity(name, identity)
                }
                "b" -> {
                    val id = columns.getOrNull(1)?.toUIntOrNull()
                        ?: throw ChirSerializationException("Stdx codec metadata has an invalid block id")
                    val name = columns.getOrNull(2)?.let(::fromBase64)
                        ?: throw ChirSerializationException("Stdx codec metadata has no block name for VALUE#$id")
                    blockNames[id] = name
                }
                "d" -> {
                    val id = columns.getOrNull(1)?.toUIntOrNull()
                        ?: throw ChirSerializationException("Stdx codec metadata has an invalid definition id")
                    val identity = columns.getOrNull(2)?.let(::fromBase64)
                        ?.takeIf(String::isNotBlank)
                        ?.let(::ChirSemanticId)
                        ?: throw ChirSerializationException("Stdx codec metadata has no declaration identity for DEFINITION#$id")
                    definitionIds[id] = identity
                }
                else -> throw ChirSerializationException("Stdx codec metadata has an unknown record")
            }
        }
        return StdxCodecPathMetadata(packageId, expressionIds, definitionIds, functionModules, blockNames)
    }

    internal fun decodeDebugSourceName(value: String): StdxCodecDebugMetadata? {
        val columns = value.split('|')
        if (columns.firstOrNull() != DEBUG_METADATA_PREFIX) return null
        return when (columns.getOrNull(1)) {
            "other" -> StdxCodecDebugMetadata(
                operation = columns.getOrNull(2)?.let(::fromBase64)
                    ?: throw ChirSerializationException("Stdx codec Debug metadata has no operation"),
                sourceCodeIdentifier = null,
                accurateEnvironmentObjectTypeId = null,
            )
            "debug" -> StdxCodecDebugMetadata(
                operation = columns.getOrNull(2)?.let(::fromBase64)
                    ?: throw ChirSerializationException("Stdx codec Debug metadata has no operation"),
                sourceCodeIdentifier = columns.getOrNull(3)?.let(::fromBase64)
                    ?: throw ChirSerializationException("Stdx codec Debug metadata has no source identifier"),
                accurateEnvironmentObjectTypeId = columns.getOrNull(4)?.toUIntOrNull(),
            )
            else -> throw ChirSerializationException("Stdx codec Debug metadata has an unknown kind")
        }
    }

    private fun base64(value: String): String = Base64.getUrlEncoder().withoutPadding()
        .encodeToString(value.toByteArray(StandardCharsets.UTF_8))

    private fun fromBase64(value: String): String = try {
        String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8)
    } catch (exception: IllegalArgumentException) {
        throw ChirSerializationException("Stdx codec metadata contains invalid base64", exception)
    }

    private fun encodeType(encoded: EncType, context: EncodeContext): StdxTypeUnion {
        val type = (encoded.ref as? ChirResolvedTypeRef)?.type
        val kind = when (type) {
            ChirPrimitiveType.INT8 -> CHIRTypeKind.INT8
            ChirPrimitiveType.INT16 -> CHIRTypeKind.INT16
            ChirPrimitiveType.INT32 -> CHIRTypeKind.INT32
            ChirPrimitiveType.INT64 -> CHIRTypeKind.INT64
            ChirPrimitiveType.INT_NATIVE -> CHIRTypeKind.INT_NATIVE
            ChirPrimitiveType.UINT8 -> CHIRTypeKind.UINT8
            ChirPrimitiveType.UINT16 -> CHIRTypeKind.UINT16
            ChirPrimitiveType.UINT32 -> CHIRTypeKind.UINT32
            ChirPrimitiveType.UINT64 -> CHIRTypeKind.UINT64
            ChirPrimitiveType.UINT_NATIVE -> CHIRTypeKind.UINT_NATIVE
            ChirPrimitiveType.FLOAT16 -> CHIRTypeKind.FLOAT16
            ChirPrimitiveType.FLOAT32 -> CHIRTypeKind.FLOAT32
            ChirPrimitiveType.FLOAT64 -> CHIRTypeKind.FLOAT64
            ChirPrimitiveType.RUNE -> CHIRTypeKind.RUNE
            ChirPrimitiveType.BOOL -> CHIRTypeKind.BOOLEAN
            ChirPrimitiveType.UNIT -> CHIRTypeKind.UNIT
            ChirPrimitiveType.NOTHING -> CHIRTypeKind.NOTHING
            ChirPrimitiveType.VOID -> CHIRTypeKind.VOID
            is ChirTupleType -> CHIRTypeKind.TUPLE
            is ChirStructType -> CHIRTypeKind.STRUCT
            is ChirEnumType -> CHIRTypeKind.ENUM
            is ChirFunctionType -> CHIRTypeKind.FUNC
            is ChirClassType -> CHIRTypeKind.CLASS
            is ChirRawArrayType -> CHIRTypeKind.RAWARRAY
            is ChirVArrayType -> CHIRTypeKind.VARRAY
            is ChirCPointerType -> CHIRTypeKind.C_POINTER
            ChirCStringType -> CHIRTypeKind.C_STRING
            is ChirGenericType, null -> CHIRTypeKind.GENERIC
            is ChirRefType -> CHIRTypeKind.REFTYPE
            is ChirBoxType -> CHIRTypeKind.BOXTYPE
            is ChirThisType -> CHIRTypeKind.THIS
            is ChirNamedType -> throw ChirSerializationException(
                "named type '${type.name}' has no Stdx CHIR type representation",
            )
        }
        val arguments = when (type) {
            is ChirTupleType -> type.elementTypes
            is ChirStructType -> type.typeArguments
            is ChirClassType -> type.typeArguments
            is ChirEnumType -> type.typeArguments
            is ChirFunctionType -> listOfNotNull(type.receiverType) + type.parameterTypes + type.returnType
            is ChirRawArrayType -> listOf(type.elementType)
            is ChirVArrayType -> listOf(type.elementType)
            is ChirCPointerType -> listOf(type.pointeeType)
            is ChirRefType -> listOf(type.referencedType)
            is ChirBoxType -> listOf(type.boxedType)
            else -> emptyList()
        }.map { context.typeIdOf(it).toLong() }.toLongArray()
        val base = TypeT().apply {
            this.kind = kind.toInt()
            this.argTys = arguments
        }
        val union = StdxTypeUnion()
        when (type) {
            is ChirRawArrayType -> {
                union.type = TypeElem.RawArrayType
                union.value = RawArrayTypeT().apply {
                    this.base = base
                    dims = type.dimensions.toLong()
                }
            }
            is ChirVArrayType -> {
                union.type = TypeElem.VArrayType
                union.value = VArrayTypeT().apply {
                    this.base = base
                    size = type.size
                }
            }
            is ChirFunctionType -> {
                union.type = TypeElem.FuncType
                union.value = FuncTypeT().apply {
                    this.base = base
                    isCfuncType = type.isCFunctionType
                    hasVarArg = type.hasVarArg
                }
            }
            is ChirGenericType, null -> {
                union.type = TypeElem.GenericType
                union.value = GenericTypeT().apply {
                    this.base = base
                    identifier = (type as? ChirGenericType)?.semanticIdentity ?: encoded.ref.renderName
                    srcCodeIdentifier = (type as? ChirGenericType)?.identifier ?: encoded.ref.renderName
                    upperBounds = (type as? ChirGenericType)?.upperBounds
                        ?.map { context.typeIdOf(it).toLong() }
                        ?.toLongArray()
                }
            }
            is ChirStructType, is ChirClassType, is ChirEnumType -> {
                union.type = TypeElem.CustomType
                union.value = CustomTypeT().apply {
                    this.base = base
                    customTypeDef = context.nominalDefinitionId(encoded.id).toLong()
                }
            }
            else -> {
                union.type = TypeElem.Type
                union.value = base
            }
        }
        return union
    }

    private fun encodeValue(
        encoded: EncValue,
        context: EncodeContext,
        groupIdsByFunction: Map<String, UInt>,
        importedParameterIds: Map<String, List<UInt>>,
    ): StdxValueUnion {
        val union = StdxValueUnion()
        fun value(
            type: ChirTypeRef,
            identifier: String,
            kind: Int,
            attributes: ULong = 0uL,
        ) = ValueT().apply {
            base = BaseT().apply { this.attributes = attributes.toLong() }
            this.type = context.typeIdOf(type).toLong()
            this.identifier = identifier
            this.kind = kind
        }
        fun globalValue(
            base: ValueT,
            sourceName: String,
            rawMangledName: String,
            packageName: String,
        ) = GlobalValueT().apply {
            this.base = base
            srcCodeIdentifier = sourceName
            this.rawMangledName = rawMangledName
            this.packageName = packageName
        }

        when (encoded.kind) {
            EncValueKind.Function -> {
                val function = checkNotNull(encoded.function)
                val functionType = functionType(function)
                val groupId = if (function.hasBody) {
                    groupIdsByFunction[function.semanticId.value]
                        ?: throw ChirSerializationException("function ${function.semanticId} has no Stdx BlockGroup id")
                } else {
                    0u
                }
                val attributes = attributesBits(function.attributes) or
                    (if (function.isStatic) OfficialStdxChirAttribute.STATIC.mask else 0uL) or
                    (if (function.isAbstract) OfficialStdxChirAttribute.ABSTRACT.mask else 0uL) or
                    (if (function.isImported) OfficialStdxChirAttribute.IMPORTED.mask else 0uL)
                val global = globalValue(
                    base = value(functionType, function.semanticId.value, ValueKind.FUNC, attributes),
                    sourceName = function.name,
                    rawMangledName = function.semanticId.value,
                    packageName = encoded.moduleName.orEmpty(),
                )
                union.type = ValueElem.Function
                union.value = FunctionT().apply {
                    base = global
                    funcKind = FuncKind.DEFAULT
                    genericTypeParams = function.genericTypeParameters.map { context.typeIdOf(it).toLong() }.toLongArray()
                    body = groupId.toLong()
                    params = function.parameters.map { context.valueIdOf(it.semanticId.value).toLong() }.toLongArray()
                    retVal = functionReturnValueId(function, context).toLong()
                }
            }
            EncValueKind.Parameter -> {
                val parameter = checkNotNull(encoded.parameter)
                union.type = ValueElem.Parameter
                union.value = ParameterT().apply {
                    base = value(
                        parameter.type,
                        parameter.semanticId.value,
                        ValueKind.PARAMETER,
                        attributesBits(parameter.attributes) or (if (parameter.mutable) 1uL shl 10 else 0uL),
                    )
                    ownedFunc = context.valueIdOf(encoded.ownerFunctionSemanticId!!).toLong()
                    srcCodeIdentifier = parameter.name
                }
            }
            EncValueKind.Block -> {
                val block = checkNotNull(encoded.block)
                val owner = checkNotNull(encoded.ownerFunctionSemanticId)
                union.type = ValueElem.Block
                union.value = BlockT().apply {
                    base = value(unitType, block.semanticId.value, ValueKind.BLOCK)
                    parentGroup = groupIdsByFunction[owner]?.toLong()
                        ?: throw ChirSerializationException("block ${block.semanticId} has no owning Stdx BlockGroup")
                    exprs = (block.expressions.map { context.exprIdOf(it.semanticId.value).toLong() } +
                        listOfNotNull(block.terminator?.let { context.exprIdOf(it.semanticId.value).toLong() })).toLongArray()
                }
            }
            EncValueKind.Local -> {
                val local = encoded.value as ChirLocalValue
                union.type = ValueElem.LocalVar
                union.value = LocalVarT().apply {
                    base = value(
                        local.type,
                        local.semanticId.value,
                        ValueKind.LOCALVAR,
                        attributesBits(local.attributes),
                    )
                    associatedExpr = local.associatedExpressionId?.let { context.exprIdOf(it.value).toLong() } ?: 0L
                    isRetVal = local.isReturnValue
                    srcCodeIdentifier = local.name
                }
            }
            EncValueKind.Constant -> return encodeConstant(encoded.value as ChirConstantValue, context, ::value)
            EncValueKind.Global -> {
                val global = encoded.value as ChirGlobalValue
                union.type = ValueElem.GlobalVar
                union.value = GlobalVarT().apply {
                    base = globalValue(
                        value(global.type, global.semanticId.value, ValueKind.GLOBALVAR, attributesBits(global.attributes)),
                        global.name,
                        global.semanticId.value,
                        encoded.moduleName.orEmpty(),
                    )
                }
            }
            EncValueKind.ImportedFunction -> {
                val function = encoded.value as ChirImportedFunctionValue
                val functionType = function.type
                val base = value(
                    functionType,
                    function.semanticId.value,
                    ValueKind.FUNC,
                    attributesBits(function.attributes) or OfficialStdxChirAttribute.IMPORTED.mask,
                )
                union.type = ValueElem.Function
                union.value = FunctionT().apply {
                    this.base = globalValue(base, function.name, function.semanticId.value, encoded.moduleName.orEmpty())
                    funcKind = FuncKind.DEFAULT
                    params = importedParameterIds[function.semanticId.value].orEmpty().map { it.toLong() }.toLongArray()
                }
            }
            EncValueKind.ImportedVariable -> {
                val variable = encoded.value as ChirImportedVariableValue
                union.type = ValueElem.GlobalVar
                union.value = GlobalVarT().apply {
                    base = globalValue(
                        value(
                            variable.type,
                            variable.semanticId.value,
                            ValueKind.GLOBALVAR,
                            attributesBits(variable.attributes) or OfficialStdxChirAttribute.IMPORTED.mask,
                        ),
                        variable.name,
                        variable.semanticId.value,
                        encoded.moduleName.orEmpty(),
                    )
                }
            }
        }
        return union
    }

    private fun encodeExpression(encoded: EncExpr, context: EncodeContext): StdxExpressionUnion {
        val node = encoded.node
        val union = StdxExpressionUnion()
        fun base(kind: UByte, operands: List<UInt>, resultType: ChirTypeRef? = null): ExpressionT =
            ExpressionT().apply {
                this.base = BaseT()
                this.kind = kind.toInt()
                this.operands = operands.map { it.toLong() }.toLongArray()
                owner = context.valueIdOf(encoded.parentBlockSemanticId).toLong()
                resultLocalVar = (node as? ChirExpression)?.resultLocalValue
                    ?.let { context.valueIdOf(it.semanticId.value).toLong() } ?: 0L
                resultTy = resultType?.let { context.typeIdOf(it).toLong() } ?: 0L
            }
        fun wrap(tag: Byte, value: Any): StdxExpressionUnion = StdxExpressionUnion().apply {
            type = tag
            this.value = value
        }
        fun overflow(strategy: ChirOverflowStrategy): Int = when (strategy) {
            ChirOverflowStrategy.NOT_APPLICABLE -> OverflowStrategy.NA.toInt()
            ChirOverflowStrategy.WRAPPING -> OverflowStrategy.WRAPPING.toInt()
            ChirOverflowStrategy.THROWING -> OverflowStrategy.THROWING.toInt()
            ChirOverflowStrategy.SATURATING -> OverflowStrategy.SATURATING.toInt()
            ChirOverflowStrategy.CHECKED -> throw ChirSerializationException(
                "Stdx CHIR has no CHECKED overflow strategy",
            )
        }

        return when (node) {
            is ChirUnaryExpression -> {
                val operator = ChirUnaryOperator.parse(node.operator)
                    ?: throw ChirSerializationException("unsupported unary operator '${node.operator}'")
                val kind = when (operator) {
                    ChirUnaryOperator.INT_NEG, ChirUnaryOperator.FLOAT_NEG -> CHIRExprKind.Neg
                    ChirUnaryOperator.LOGICAL_NOT -> CHIRExprKind.Not
                    ChirUnaryOperator.BIT_NOT -> CHIRExprKind.BitNot
                    ChirUnaryOperator.IDENTITY -> throw ChirSerializationException(
                        "Stdx CHIR has no identity unary expression kind",
                    )
                }
                val expression = base(kind, listOf(context.valueIdOf(node.operand.semanticId.value)), node.resultType)
                wrap(
                    ExpressionElem.UnaryExpressionBase,
                    UnaryExpressionBaseT().apply {
                        this.base = expression
                        overflowStrategy = overflow(node.overflowStrategy)
                    },
                )
            }
            is ChirBinaryExpression -> {
                val operator = ChirBinaryOperator.parse(node.operator)
                    ?: throw ChirSerializationException("unsupported binary operator '${node.operator}'")
                val kind = binaryKind(operator)
                val expression = base(
                    kind,
                    listOf(context.valueIdOf(node.left.semanticId.value), context.valueIdOf(node.right.semanticId.value)),
                    node.resultType,
                )
                wrap(
                    ExpressionElem.BinaryExpressionBase,
                    BinaryExpressionBaseT().apply {
                        this.base = expression
                        overflowStrategy = overflow(node.overflowStrategy)
                    },
                )
            }
            is ChirMemoryExpression -> encodeMemoryExpression(node, encoded, context, ::base, ::wrap)
            is ChirCallExpression -> {
                val operands = if (node.virtualMethodContext == null) {
                    if (node.dispatchReceiver != null) {
                        throw ChirSerializationException("direct APPLY ${node.semanticId} has a dispatch receiver")
                    }
                    listOf(node.callee) + node.arguments
                } else {
                    listOf(
                        node.callee,
                        node.dispatchReceiver ?: throw ChirSerializationException(
                            "virtual INVOKE ${node.semanticId} has no dispatch receiver",
                        ),
                    ) + node.arguments
                }
                val kind = if (node.virtualMethodContext == null) CHIRExprKind.Apply else CHIRExprKind.Invoke
                val expression = base(kind, operands.map { context.valueIdOf(it.semanticId.value) }, node.resultType)
                val funcCall = FuncCallT().apply {
                    this.base = expression
                    instantiatedTypeArgs = node.instantiatedTypeArguments
                        .map { context.typeIdOf(it).toLong() }
                        .toLongArray()
                    objType = node.thisType?.let { context.typeIdOf(it).toLong() } ?: 0L
                }
                if (node.virtualMethodContext == null) {
                    wrap(
                        ExpressionElem.ApplyBase,
                        ApplyBaseT().apply { this.base = funcCall; isSuperCall = node.isSuperCall },
                    )
                } else {
                    wrap(
                        ExpressionElem.InvokeBase,
                        InvokeBaseT().apply {
                            this.base = funcCall
                            overflowStrategy = OverflowStrategy.NA.toInt()
                        },
                    )
                }
            }
            is ChirTupleExpression -> wrap(
                ExpressionElem.Expression,
                base(CHIRExprKind.Tuple, node.elements.map { context.valueIdOf(it.semanticId.value) }, node.resultType),
            )
            is ChirFieldExpression -> {
                val expression = base(CHIRExprKind.Field, listOf(context.valueIdOf(node.base.semanticId.value)), node.resultType)
                wrap(
                    ExpressionElem.Field,
                    FieldT().apply {
                        this.base = expression
                        path = node.path.map { it.toLong() }.toLongArray()
                    },
                )
            }
            is ChirConstantExpression -> wrap(
                ExpressionElem.Expression,
                base(CHIRExprKind.Constant, listOf(context.valueIdOf(node.value.semanticId.value)), node.resultType),
            )
            is ChirOtherExpression -> encodeOtherExpression(node, context, ::base, ::wrap)
            is ChirBranchTerminator -> wrap(
                ExpressionElem.Expression,
                base(CHIRExprKind.Goto, listOf(context.valueIdOf(node.targetBlockId.value))),
            )
            is ChirConditionalBranchTerminator -> {
                val expression = base(
                    CHIRExprKind.Branch,
                    listOf(
                        context.valueIdOf(node.condition.semanticId.value),
                        context.valueIdOf(node.trueTargetBlockId.value),
                        context.valueIdOf(node.falseTargetBlockId.value),
                    ),
                )
                wrap(ExpressionElem.Branch, BranchT().apply { this.base = expression })
            }
            is ChirReturnTerminator -> wrap(
                ExpressionElem.Expression,
                base(CHIRExprKind.Exit, emptyList()),
            )
            is ChirThrowTerminator -> wrap(
                ExpressionElem.Expression,
                base(
                    CHIRExprKind.RaiseException,
                    listOfNotNull(
                        context.valueIdOf(node.exceptionValue.semanticId.value),
                        node.unwindTargetBlockId?.let { context.valueIdOf(it.value) },
                    ),
                ),
            )
            is ChirUnwindTerminator -> wrap(
                ExpressionElem.Expression,
                base(CHIRExprKind.Goto, listOf(context.valueIdOf(node.targetBlockId.value))),
            )
            else -> throw ChirSerializationException("unsupported Stdx CHIR expression node ${node::class.qualifiedName}")
        }
    }

    private fun binaryKind(operator: ChirBinaryOperator): UByte = when (operator) {
        ChirBinaryOperator.ADD -> CHIRExprKind.Add
        ChirBinaryOperator.SUB -> CHIRExprKind.Sub
        ChirBinaryOperator.MUL -> CHIRExprKind.Mul
        ChirBinaryOperator.POWER -> CHIRExprKind.Exp
        ChirBinaryOperator.SIGNED_DIV, ChirBinaryOperator.UNSIGNED_DIV -> CHIRExprKind.Div
        ChirBinaryOperator.SIGNED_REM, ChirBinaryOperator.UNSIGNED_REM -> CHIRExprKind.Mod
        ChirBinaryOperator.SHIFT_LEFT -> CHIRExprKind.LShift
        ChirBinaryOperator.SIGNED_SHIFT_RIGHT, ChirBinaryOperator.UNSIGNED_SHIFT_RIGHT -> CHIRExprKind.RShift
        ChirBinaryOperator.BIT_AND -> CHIRExprKind.BitAnd
        ChirBinaryOperator.BIT_OR -> CHIRExprKind.BitOr
        ChirBinaryOperator.BIT_XOR -> CHIRExprKind.BitXor
        ChirBinaryOperator.EQUAL, ChirBinaryOperator.FLOAT_EQUAL -> CHIRExprKind.Equal
        ChirBinaryOperator.NOT_EQUAL, ChirBinaryOperator.FLOAT_NOT_EQUAL -> CHIRExprKind.NotEqual
        ChirBinaryOperator.SIGNED_LESS, ChirBinaryOperator.UNSIGNED_LESS, ChirBinaryOperator.FLOAT_LESS -> CHIRExprKind.LT
        ChirBinaryOperator.SIGNED_LESS_OR_EQUAL, ChirBinaryOperator.UNSIGNED_LESS_OR_EQUAL,
        ChirBinaryOperator.FLOAT_LESS_OR_EQUAL,
        -> CHIRExprKind.LE
        ChirBinaryOperator.SIGNED_GREATER, ChirBinaryOperator.UNSIGNED_GREATER, ChirBinaryOperator.FLOAT_GREATER -> CHIRExprKind.GT
        ChirBinaryOperator.SIGNED_GREATER_OR_EQUAL, ChirBinaryOperator.UNSIGNED_GREATER_OR_EQUAL,
        ChirBinaryOperator.FLOAT_GREATER_OR_EQUAL,
        -> CHIRExprKind.GE
    }

    private fun encodeMemoryExpression(
        node: ChirMemoryExpression,
        encoded: EncExpr,
        context: EncodeContext,
        base: ExpressionBaseEncoder,
        wrap: ExpressionUnionEncoder,
    ): StdxExpressionUnion {
        val operation = ChirMemoryOperation.parse(node.operation)
            ?: throw ChirSerializationException("unsupported memory operation '${node.operation}'")
        val resultType = node.resultType
        val address = node.address?.let { context.valueIdOf(it.semanticId.value) }
        val value = node.value?.let { context.valueIdOf(it.semanticId.value) }
        if (operation == ChirMemoryOperation.ALLOCA) {
            val count = node.address as? ChirConstantValue
            if (node.value != null || count?.literal != "1") {
                throw ChirSerializationException(
                    "Stdx CHIR Allocate cannot encode alloca ${node.semanticId} with a non-unit element count",
                )
            }
        }
        val operands = when (operation) {
            ChirMemoryOperation.ALLOCA -> emptyList()
            ChirMemoryOperation.STORE,
            ChirMemoryOperation.STORE_ELEMENT_BY_NAME,
            -> listOfNotNull(value, address)
            else -> listOfNotNull(address, value)
        }
        val expressionKind = when (operation) {
            ChirMemoryOperation.LOAD -> CHIRExprKind.Load
            ChirMemoryOperation.STORE -> CHIRExprKind.Store
            ChirMemoryOperation.ALLOCA -> CHIRExprKind.Allocate
            ChirMemoryOperation.GET_ELEMENT_PTR,
            ChirMemoryOperation.GET_ELEMENT_PTR_INBOUNDS,
            -> CHIRExprKind.GetElementRef
            ChirMemoryOperation.GET_ELEMENT_BY_NAME -> CHIRExprKind.GetElementByName
            ChirMemoryOperation.STORE_ELEMENT_BY_NAME -> CHIRExprKind.StoreElementByName
        }
        val expression = base(expressionKind, operands, resultType)
        return when (operation) {
            ChirMemoryOperation.ALLOCA -> {
                val allocatedType = (resultType as? ChirResolvedTypeRef)?.type.let { type ->
                    (type as? ChirRefType)?.referencedType ?: resultType
                } ?: node.resultLocalValue?.type
                    ?: throw ChirSerializationException("alloca ${node.semanticId} has no allocated type")
                wrap(
                    ExpressionElem.AllocateBase,
                    AllocateBaseT().apply {
                        this.base = expression
                        this.allocatedType = context.typeIdOf(allocatedType).toLong()
                    },
                )
            }
            ChirMemoryOperation.GET_ELEMENT_PTR,
            ChirMemoryOperation.GET_ELEMENT_PTR_INBOUNDS,
            -> wrap(
                ExpressionElem.GetElementRef,
                GetElementRefT().apply {
                    this.base = expression
                    path = longArrayOf()
                },
            )
            ChirMemoryOperation.GET_ELEMENT_BY_NAME -> wrap(
                ExpressionElem.GetElementByName,
                GetElementByNameT().apply {
                    this.base = expression
                    fieldNames = node.memberNames.toTypedArray()
                },
            )
            ChirMemoryOperation.STORE_ELEMENT_BY_NAME -> wrap(
                ExpressionElem.StoreElementByName,
                StoreElementByNameT().apply {
                    this.base = expression
                    fieldNames = node.memberNames.toTypedArray()
                },
            )
            ChirMemoryOperation.LOAD,
            ChirMemoryOperation.STORE,
            -> wrap(ExpressionElem.Expression, expression)
        }
    }

    private fun encodeOtherExpression(
        node: ChirOtherExpression,
        context: EncodeContext,
        base: ExpressionBaseEncoder,
        wrap: ExpressionUnionEncoder,
    ): StdxExpressionUnion {
        val operands = node.operands.map { context.valueIdOf(it.semanticId.value) }
        if (node.debugMetadata != null) {
            val expression = base(CHIRExprKind.Debug, operands, node.resultType)
            val metadata = DEBUG_METADATA_PREFIX + "|debug|" + base64(node.operation) + "|" +
                base64(node.debugMetadata.sourceCodeIdentifier) + "|" +
                (node.debugMetadata.accurateEnvironmentObjectType?.let { context.typeIdOf(it).toString() } ?: "0")
            return wrap(
                ExpressionElem.Debug,
                DebugT().apply {
                    this.base = expression
                    srcCodeName = metadata
                },
            )
        }
        node.intrinsicKind?.let { intrinsicKind ->
            val expression = base(CHIRExprKind.Intrinsic, operands, node.resultType)
            val call = FuncCallT().apply {
                this.base = expression
                instantiatedTypeArgs = node.intrinsicTypeArguments.map { context.typeIdOf(it).toLong() }.toLongArray()
            }
            return wrap(
                ExpressionElem.IntrinsicBase,
                IntrinsicBaseT().apply {
                    this.base = call
                    this.intrinsicKind = intrinsicKind.schemaCode.toInt()
                },
            )
        }
        val operation = ChirOtherOperation.parse(node.operation)
            ?: throw ChirSerializationException("unsupported other operation '${node.operation}'")
        return when (operation) {
            ChirOtherOperation.RAW_ARRAY_ALLOCATE -> {
                val resultType = node.resultType ?: node.resultLocalValue?.type
                    ?: throw ChirSerializationException("raw array allocation ${node.semanticId} has no result type")
                val rawArrayType = when (val result = (resultType as? ChirResolvedTypeRef)?.type) {
                    is ChirRawArrayType -> result
                    is ChirRefType -> result.referencedType.typeOrNull() as? ChirRawArrayType
                    else -> null
                } ?: throw ChirSerializationException("raw array allocation ${node.semanticId} has no raw array type")
                val expression = base(CHIRExprKind.RawArrayAllocate, operands, resultType)
                wrap(
                    ExpressionElem.RawArrayAllocateBase,
                    RawArrayAllocateBaseT().apply {
                        this.base = expression
                        elementType = context.typeIdOf(rawArrayType.elementType).toLong()
                    },
                )
            }
            ChirOtherOperation.RAW_ARRAY_LITERAL_INIT -> wrap(
                ExpressionElem.Expression,
                base(CHIRExprKind.RawArrayLiteralInit, operands, node.resultType),
            )
            ChirOtherOperation.RAW_ARRAY_INIT_BY_VALUE -> wrap(
                ExpressionElem.Expression,
                base(CHIRExprKind.RawArrayInitByValue, operands, node.resultType),
            )
            ChirOtherOperation.CANGJIE_TYPE_CAST_NA,
            ChirOtherOperation.CANGJIE_TYPE_CAST_WRAPPING,
            ChirOtherOperation.CANGJIE_TYPE_CAST_THROWING,
            ChirOtherOperation.CANGJIE_TYPE_CAST_SATURATING,
            -> {
                val strategy = node.operation.let { ChirOtherOperation.parse(it)?.typeCastOverflowStrategy }
                    ?: throw ChirSerializationException("type cast ${node.semanticId} has no overflow strategy")
                val expression = base(CHIRExprKind.NumericCast, operands, node.resultType)
                wrap(
                    ExpressionElem.NumericCastBase,
                    NumericCastBaseT().apply {
                        this.base = expression
                        overflowStrategy = when (strategy) {
                            ChirOverflowStrategy.NOT_APPLICABLE -> OverflowStrategy.NA.toInt()
                            ChirOverflowStrategy.WRAPPING -> OverflowStrategy.WRAPPING.toInt()
                            ChirOverflowStrategy.THROWING -> OverflowStrategy.THROWING.toInt()
                            ChirOverflowStrategy.SATURATING -> OverflowStrategy.SATURATING.toInt()
                            ChirOverflowStrategy.CHECKED -> throw ChirSerializationException(
                                "Stdx CHIR has no CHECKED overflow strategy",
                            )
                        }
                    },
                )
            }
            ChirOtherOperation.CANGJIE_TYPE_CAST_CHECKED -> encodeInternalOther(node, context, base, wrap)
            else -> encodeInternalOther(node, context, base, wrap)
        }
    }

    private fun encodeInternalOther(
        node: ChirOtherExpression,
        context: EncodeContext,
        base: ExpressionBaseEncoder,
        wrap: ExpressionUnionEncoder,
    ): StdxExpressionUnion = wrap(
        ExpressionElem.Debug,
        DebugT().apply {
            this.base = base(
                CHIRExprKind.Debug,
                node.operands.map { context.valueIdOf(it.semanticId.value) },
                node.resultType,
            )
            srcCodeName = "$DEBUG_METADATA_PREFIX|other|${base64(node.operation)}"
        },
    )

    private fun encodeConstant(
        constant: ChirConstantValue,
        context: EncodeContext,
        createValue: (ChirTypeRef, String, Int, ULong) -> ValueT,
    ): StdxValueUnion {
        val type = constant.type
        val base = createValue(type, constant.semanticId.value, ValueKind.LITERAL, attributesBits(constant.attributes))
        val literal = LiteralValueT().apply { this.base = base }
        val union = StdxValueUnion()
        when {
            constant.constantKind == ChirConstantKind.NULL -> {
                literal.literalKind = ConstantValueKind.NULL
                union.type = ValueElem.NullLiteral
                union.value = NullLiteralT().apply { this.base = literal }
            }
            type == unitType && constant.literal == "unit" -> {
                literal.literalKind = ConstantValueKind.UNIT
                union.type = ValueElem.UnitLiteral
                union.value = UnitLiteralT().apply { this.base = literal }
            }
            type == booleanType -> {
                val value = when (constant.literal) {
                    "1", "true" -> true
                    "0", "false" -> false
                    else -> throw ChirSerializationException("unsupported Bool literal '${constant.literal}'")
                }
                literal.literalKind = ConstantValueKind.BOOL
                union.type = ValueElem.BoolLiteral
                union.value = BoolLiteralT().apply { this.base = literal; setVal(value) }
            }
            (type as? ChirResolvedTypeRef)?.type == ChirCStringType -> {
                literal.literalKind = ConstantValueKind.STRING
                union.type = ValueElem.StringLiteral
                union.value = StringLiteralT().apply { this.base = literal; setVal(constant.literal) }
            }
            (type as? ChirResolvedTypeRef)?.type in floatingLiteralTypes -> {
                literal.literalKind = ConstantValueKind.FLOAT
                union.type = ValueElem.FloatLiteral
                union.value = FloatLiteralT().apply {
                    this.base = literal
                    val parsed = constant.literal.toDoubleOrNull()
                        ?: throw ChirSerializationException("unsupported floating-point literal '${constant.literal}'")
                    setVal(parsed)
                }
            }
            (type as? ChirResolvedTypeRef)?.type == ChirPrimitiveType.RUNE -> {
                literal.literalKind = ConstantValueKind.RUNE
                union.type = ValueElem.RuneLiteral
                union.value = RuneLiteralT().apply {
                    this.base = literal
                    setVal(
                        constant.literal.toUIntOrNull()?.toLong()
                            ?: throw ChirSerializationException("unsupported rune literal '${constant.literal}'"),
                    )
                }
            }
            else -> {
                literal.literalKind = ConstantValueKind.INT
                union.type = ValueElem.IntLiteral
                union.value = IntLiteralT().apply {
                    this.base = literal
                    setVal(
                        constant.literal.toULongOrNull()?.toLong()
                            ?: throw ChirSerializationException("unsupported integer literal '${constant.literal}'"),
                    )
                }
            }
        }
        return union
    }

    private fun encodeBlockGroup(
        functionValue: EncValue,
        context: EncodeContext,
    ): StdxValueUnion {
        val function = checkNotNull(functionValue.function)
        val entryBlockId = function.entryBlockId
            ?: throw ChirSerializationException("bodyful function ${function.semanticId} has no entry block")
        val unitTypeId = context.typeIdOf(unitType)
        val base = ValueT().apply {
            this.base = BaseT()
            type = unitTypeId.toLong()
            identifier = "${function.semanticId.value}:block-group"
            kind = ValueKind.BLOCK_GROUP
        }
        val group = BlockGroupT().apply {
            this.base = base
            entryBlock = context.valueIdOf(entryBlockId.value).toLong()
            blocks = function.blocks.map { context.valueIdOf(it.semanticId.value).toLong() }.toLongArray()
            ownedFunc = functionValue.id.toLong()
        }
        return StdxValueUnion().apply {
            type = ValueElem.BlockGroup
            value = group
        }
    }

    private fun functionReturnValueId(function: ChirFunctionDeclaration, context: EncodeContext): UInt {
        if (!function.hasBody) return 0u
        val returns = function.blocks.mapNotNull { block ->
            (block.terminator as? ChirReturnTerminator)?.returnValue
        }.distinctBy { it.semanticId }
        if (returns.size > 1) {
            throw ChirSerializationException(
                "Stdx CHIR Function.retVal cannot encode distinct return values in ${function.semanticId}",
            )
        }
        return returns.singleOrNull()?.let { context.valueIdOf(it.semanticId.value) } ?: 0u
    }

    private fun encodeImportedParameter(
        function: EncValue,
        index: Int,
        type: ChirTypeRef,
        context: EncodeContext,
    ): StdxValueUnion {
        val ownerId = function.id.toLong()
        val valueTable = ValueT().apply {
            base = BaseT()
            this.type = context.typeIdOf(type).toLong()
            identifier = "${function.value!!.semanticId.value}:parameter:$index"
            kind = ValueKind.PARAMETER
        }
        return StdxValueUnion().apply {
            this.type = ValueElem.Parameter
            this.value = ParameterT().apply {
                base = valueTable
                ownedFunc = ownerId
                srcCodeIdentifier = ""
            }
        }
    }

    private fun encodeDefinition(nominal: EncNominalType, context: EncodeContext): StdxDefinitionUnion {
        val type = nominal.type
        val declarationId = when (type) {
            is ChirStructType -> type.declarationId
            is ChirClassType -> type.declarationId
            is ChirEnumType -> type.declarationId
            else -> throw ChirSerializationException("unsupported nominal type ${type::class.simpleName}")
        }
        val declaration = context.nominalDeclarations[declarationId]
            ?: throw ChirSerializationException("nominal type ${declarationId.qualifiedName} has no declaration record")
        val fields: List<Pair<String, ChirTypeRef>> = when {
            declaration is ChirStructDeclaration && declaration.fieldDeclarations.isNotEmpty() ->
                declaration.fieldDeclarations.map { it.name to it.type }
            declaration is ChirClassDeclaration && declaration.memberDeclarations.filterIsInstance<ChirVariableDeclaration>().isNotEmpty() ->
                declaration.memberDeclarations.filterIsInstance<ChirVariableDeclaration>().map { it.name to it.type }
            type is ChirStructType -> type.fieldTypes.mapIndexed { index, fieldType -> "field$index" to fieldType }
            type is ChirClassType -> type.fieldTypes.mapIndexed { index, fieldType -> "field$index" to fieldType }
            else -> emptyList()
        }
        val registeredFunctionIds = context.values.asSequence()
            .filter { it.kind == EncValueKind.Function }
            .mapNotNull { it.function?.semanticId?.value }
            .toSet()
        val methods = declaration?.memberDeclarations.orEmpty().filterIsInstance<ChirFunctionDeclaration>()
            .filter { it.semanticId.value in registeredFunctionIds }
            .map { context.valueIdOf(it.semanticId.value).toLong() }
            .toLongArray()
        val customType = CustomTypeDefT().apply {
            base = BaseT().apply { attributes = attributesBits(declaration.attributes).toLong() }
            kind = when (type) {
                is ChirStructType -> CustomDefKind.STRUCT
                is ChirClassType -> CustomDefKind.CLASS
                is ChirEnumType -> CustomDefKind.ENUM
                else -> throw ChirSerializationException("unsupported nominal type ${type::class.simpleName}")
            }
            customTypeDefId = nominal.definitionId.toLong()
            srcCodeIdentifier = declarationId.declarationName
            identifier = declaration?.semanticId?.value ?: declarationId.qualifiedName
            packageName = declarationId.packageName
            this.type = nominal.typeId.toLong()
            this.methods = methods
            instanceMemberVars = fields.map { (fieldName, fieldType) ->
                MemberVarInfoT().apply {
                    name = fieldName
                    rawMangledName = "${declarationId.qualifiedName}::$fieldName"
                    this.type = context.typeIdOf(fieldType).toLong()
                    attributes = 0L
                    outerDef = nominal.definitionId.toLong()
                }
            }.toTypedArray()
            implementedInterfaces = (declaration as? ChirClassDeclaration)
                ?.implementedTypes
                ?.ifEmpty { (type as? ChirClassType)?.superTypes?.drop(1).orEmpty() }
                ?.map { context.typeIdOf(it).toLong() }
                ?.toLongArray()
        }
        val union = StdxDefinitionUnion()
        when (type) {
            is ChirStructType -> {
                union.type = CustomTypeDefElem.StructDef
                union.value = StructDefT().apply { base = customType }
            }
            is ChirClassType -> {
                val classDeclaration = declaration as? ChirClassDeclaration
                union.type = CustomTypeDefElem.ClassDef
                union.value = ClassDefT().apply {
                    base = customType
                    isClass = classDeclaration?.isInterface != true
                    isAnnotation = false
                    superClass = classDeclaration?.superTypes?.firstOrNull()?.let { context.typeIdOf(it).toLong() }
                        ?: (type as? ChirClassType)?.superTypes?.firstOrNull()?.let { context.typeIdOf(it).toLong() }
                        ?: 0L
                }
            }
            is ChirEnumType -> {
                val enumDeclaration = declaration as? ChirEnumDeclaration
                val enumCases = enumDeclaration?.caseTypes ?: type.cases
                union.type = CustomTypeDefElem.EnumDef
                union.value = EnumDefT().apply {
                    base = customType
                    ctors = enumCases.mapIndexed { index, case ->
                        EnumCtorInfoT().apply {
                            srcCodeName = case.name
                            mangledName = "${declarationId.qualifiedName}::${case.name}"
                            funcType = context.enumConstructorTypeId(nominal.definitionId, index).toLong()
                        }
                    }.toTypedArray()
                    nonExhaustive = type.nonExhaustive
                }
            }
            else -> throw ChirSerializationException("unsupported nominal type ${type::class.simpleName}")
        }
        return union
    }

    private fun attributesBits(attributes: Set<ChirAttribute>): ULong {
        val rawAttributes = attributes.filterIsInstance<ChirStringAttribute>()
            .filter { it.key == OFFICIAL_CHIR_ATTRIBUTE_BITS }
        if (rawAttributes.size > 1) {
            throw ChirSerializationException("CHIR attributes contain multiple official bitsets")
        }
        val rawAttribute = rawAttributes.singleOrNull()
        var bits = rawAttribute?.value?.toULongOrNull()
            ?: if (rawAttribute == null) 0uL else throw ChirSerializationException(
                "official CHIR attribute bitset is not an unsigned integer",
            )
        attributes.filterIsInstance<ChirBooleanAttribute>().forEach { attribute ->
            if (!attribute.enabled) return@forEach
            bits = bits or when (attribute.key) {
                "static" -> OfficialStdxChirAttribute.STATIC.mask
                "abstract" -> OfficialStdxChirAttribute.ABSTRACT.mask
                "imported" -> OfficialStdxChirAttribute.IMPORTED.mask
                "mutable" -> 1uL shl 10
                "public" -> 1uL shl 1
                "private" -> 1uL shl 2
                "protected" -> 1uL shl 3
                else -> 0uL
            }
        }
        return bits
    }

    private const val OFFICIAL_CHIR_ATTRIBUTE_BITS = "official.chir.attribute-bits"

    private fun ChirTypeRef.typeOrNull(): ChirType? = (this as? ChirResolvedTypeRef)?.type

    private data class EncType(
        val id: UInt,
        val ref: ChirTypeRef,
        val enumConstructorOwnerTypeId: UInt? = null,
    )

    private data class EncNominalType(
        val definitionId: UInt,
        val typeId: UInt,
        val type: ChirType,
    )

    /**
     * 序列化阶段登记的值节点分类。
     */
    private enum class EncValueKind {
        Function,
        Parameter,
        Block,
        Local,
        Constant,
        Global,
        ImportedFunction,
        ImportedVariable,
    }
    /**
     * 序列化阶段登记的值节点及其所属上下文。
     */
    private data class EncValue(
        /**
         * FlatBuffers 值表中的本地编号。
         */
        val id: UInt,

        /**
         * 值节点编码分类。
         */
        val kind: EncValueKind,

        /**
         * 所属模块语义标识。
         */
        val moduleSemanticId: String? = null,

        /**
         * 所属模块名称。
         */
        val moduleName: String? = null,

        /**
         * 所属函数语义标识。
         */
        val ownerFunctionSemanticId: String? = null,

        /**
         * 函数值对应的 CHIR 函数声明。
         */
        val function: ChirFunctionDeclaration? = null,

        /**
         * 参数值对应的 CHIR 变量声明。
         */
        val parameter: org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration? = null,

        /**
         * 基本块值对应的 CHIR 基本块。
         */
        val block: ChirBlock? = null,

        /**
         * 普通值节点。
         */
        val value: ChirValue? = null,
    )

    /**
     * 序列化阶段登记的表达式或终结指令节点。
     */
    private data class EncExpr(val id: UInt, val parentBlockSemanticId: String, val semanticId: String, val node: Any)

    /**
     * 序列化上下文，负责为类型、值和表达式分配稳定编号。
     */
    private class EncodeContext(pkg: ChirPackage) {
        val packageName: String = pkg.name

        val chirPackage: ChirPackage = pkg
        val nominalDeclarations = pkg.nominalTypeDefinitionsById

        /**
         * 已登记类型列表。
         */
        val types = mutableListOf<EncType>()

        /**
         * 已登记值列表。
         */
        val values = mutableListOf<EncValue>()

        /**
         * 已登记表达式列表。
         */
        val exprs = mutableListOf<EncExpr>()

        val nominalTypes = mutableListOf<EncNominalType>()

        /**
         * 类型渲染名到本地编号的索引。
         */
        private val typeByName = linkedMapOf<ChirTypeRef, UInt>()

        private val nominalDefinitionIdByTypeId = linkedMapOf<UInt, UInt>()

        private val nominalTypeByIdentity = linkedMapOf<Pair<ChirTypeKind, ChirTypeDeclarationId>, EncNominalType>()

        private val enumConstructorTypeIdByDefinitionAndIndex = linkedMapOf<Pair<UInt, Int>, UInt>()

        private val enumConstructorOwnerTypeIdByTypeId = linkedMapOf<UInt, UInt>()

        /**
         * 值语义标识到本地编号的索引。
         */
        private val valueBySemantic = linkedMapOf<String, UInt>()

        /** 类型表发射前关闭注册；编码阶段只能引用完整收集阶段登记过的类型。 */
        private var typeRegistryFrozen = false

        /**
         * 表达式语义标识到本地编号的索引。
         */
        private val exprBySemantic = linkedMapOf<String, UInt>()
        init {
            // 每个 Block 的 Value.type 都是 Unit，即使函数体没有 Unit 表达式也必须进入类型表。
            typeIdOf(unitType)
            pkg.modules.forEach { m ->
                m.declarations.filterIsInstance<ChirFunctionDeclaration>().forEach { fn ->
                    registerValue(fn.semanticId.value, EncValueKind.Function, m.semanticId.value, m.name, fn.semanticId.value, fn, null, null, null)
                    typeIdOf(OfficialStdxChirPackageEncoder.functionType(fn))
                    fn.genericTypeParameters.forEach(::typeIdOf)
                    fn.parameters.forEach { p -> registerValue(p.semanticId.value, EncValueKind.Parameter, m.semanticId.value, m.name, fn.semanticId.value, fn, p, null, null); typeIdOf(p.type) }
                    fn.blocks.forEach { b ->
                        registerValue(b.semanticId.value, EncValueKind.Block, m.semanticId.value, m.name, fn.semanticId.value, fn, null, b, null)
                        b.expressions.forEach { x -> registerExpr(x.semanticId.value, b.semanticId.value, x); collectValues(x) }
                        b.terminator?.let { terminator ->
                            registerExpr(terminator.semanticId.value, b.semanticId.value, terminator)
                            collectValues(terminator)
                        }
                    }
                }
            }
            types.toList().forEach { encodedType ->
                val enumType = (encodedType.ref as? ChirResolvedTypeRef)?.type as? ChirEnumType ?: return@forEach
                val definitionId = nominalDefinitionIdByTypeId[encodedType.id]
                    ?: throw ChirSerializationException("enum type #${encodedType.id} has no nominal definition id")
                enumType.cases.forEachIndexed { caseIndex, enumCase ->
                    val functionType = ChirResolvedTypeRef(
                        ChirFunctionType(
                            parameterTypes = enumCase.payloadTypes,
                            returnType = ChirResolvedTypeRef(ChirPrimitiveType.UNIT),
                        ),
                    )
                    val functionTypeId = (types.size + 1).toUInt()
                    types += EncType(functionTypeId, functionType, encodedType.id)
                    enumConstructorTypeIdByDefinitionAndIndex[definitionId to caseIndex] = functionTypeId
                    enumConstructorOwnerTypeIdByTypeId[functionTypeId] = encodedType.id
                }
            }
            typeRegistryFrozen = true
        }
        /**
         * 返回类型引用的本地编号，不存在时自动登记。
         */
        fun typeIdOf(type: ChirTypeRef): UInt {
            typeByName[type]?.let { return it }
            if (typeRegistryFrozen) {
                throw ChirSerializationException(
                    "type registry is frozen; type '${type.renderName}' was not collected before serialization",
                )
            }
            typeChildren(type).forEach(::typeIdOf)
            val id = (types.size + 1).toUInt()
            typeByName[type] = id
            types += EncType(id, type)
            (type as? ChirResolvedTypeRef)?.type
                ?.takeIf { it is ChirStructType || it is ChirClassType || it is ChirEnumType }
                ?.let { nominalType ->
                    val (declarationId, typeArguments) = when (nominalType) {
                        is ChirStructType -> nominalType.declarationId to nominalType.typeArguments
                        is ChirClassType -> nominalType.declarationId to nominalType.typeArguments
                        is ChirEnumType -> nominalType.declarationId to nominalType.typeArguments
                        else -> error("nominal type classification changed during registration")
                    }
                    val name = declarationId.qualifiedName
                    val declaration = nominalDeclarations[declarationId]
                        ?: throw ChirSerializationException("nominal type '$name' has no declaration record")
                    val declarationTypeParameters = declaration.typeParameterTypes
                    if (declaration.typeParameters.size != declarationTypeParameters.size) {
                        throw ChirSerializationException(
                            "generic nominal type '$name' has ${declaration.typeParameters.size} names but " +
                                "${declarationTypeParameters.size} declaration-level type identities",
                        )
                    }
                    if (typeArguments.isNotEmpty() && typeArguments.size != declarationTypeParameters.size) {
                        throw ChirSerializationException(
                            "generic nominal type '$name' has ${typeArguments.size} arguments but " +
                                "${declarationTypeParameters.size} declaration-level type parameters",
                        )
                    }
                    // CustomTypeDef.type is the generic definition type; concrete instantiations
                    // keep their own TYPE IDs while pointing back to that one definition.
                    val definitionType = when (nominalType) {
                        is ChirStructType -> nominalType.copy(typeArguments = declarationTypeParameters)
                        is ChirClassType -> nominalType.copy(typeArguments = declarationTypeParameters)
                        is ChirEnumType -> nominalType.copy(typeArguments = declarationTypeParameters)
                        else -> error("nominal type classification changed during registration")
                    }
                    val definitionTypeId = typeIdOf(ChirResolvedTypeRef(definitionType))
                    val identity = nominalType.kind to declarationId
                    val prior = nominalTypeByIdentity[identity]
                    val nominalDefinition = if (prior == null) {
                        EncNominalType((nominalTypes.size + 1).toUInt(), definitionTypeId, definitionType).also { definition ->
                            nominalTypes += definition
                            nominalTypeByIdentity[identity] = definition
                        }
                    } else {
                        if (prior.type != definitionType) {
                            throw ChirSerializationException(
                                "nominal type '$name' has conflicting structural layouts in one CHIR package",
                            )
                        }
                        prior
                    }
                    nominalDefinitionIdByTypeId[id] = nominalDefinition.definitionId
                }
            return id
        }

        private fun typeChildren(typeRef: ChirTypeRef): List<ChirTypeRef> {
            val type = (typeRef as? ChirResolvedTypeRef)?.type ?: return emptyList()
            return when (type) {
                is ChirPrimitiveType, is ChirNamedType,
                is ChirThisType, is ChirCStringType,
                -> emptyList()

                is ChirTupleType -> type.elementTypes
                is ChirFunctionType -> type.parameterTypes + listOfNotNull(type.receiverType, type.returnType)
                is ChirStructType -> type.typeArguments + type.fieldTypes
                is ChirClassType -> type.typeArguments + type.superTypes + type.fieldTypes
                is ChirEnumType -> type.typeArguments + type.cases.flatMap { it.payloadTypes }
                is ChirRawArrayType -> listOf(type.elementType)
                is ChirVArrayType -> listOf(type.elementType)
                is ChirCPointerType -> listOf(type.pointeeType)
                is ChirGenericType -> type.upperBounds
                is ChirRefType -> listOf(type.referencedType)
                is ChirBoxType -> listOf(type.boxedType)
            }
        }

        fun nominalDefinitionId(typeId: UInt): UInt = nominalDefinitionIdByTypeId[typeId]
            ?: throw ChirSerializationException("nominal type #$typeId has no definition id")

        fun enumConstructorTypeId(definitionId: UInt, caseIndex: Int): UInt =
            enumConstructorTypeIdByDefinitionAndIndex[definitionId to caseIndex]
                ?: throw ChirSerializationException("enum definition #$definitionId has no constructor type #$caseIndex")

        fun enumConstructorOwnerTypeId(typeId: UInt): UInt? = enumConstructorOwnerTypeIdByTypeId[typeId]

        /**
         * 按值语义标识读取本地编号。
         */
        fun valueIdOf(semantic: String): UInt = valueBySemantic[semantic] ?: throw ChirSerializationException("missing value id: $semantic")

        /**
         * 按表达式语义标识读取本地编号。
         */
        fun exprIdOf(semantic: String): UInt = exprBySemantic[semantic] ?: throw ChirSerializationException("missing expr id: $semantic")

        /**
         * 登记一个值节点。
         */
        private fun registerValue(semantic: String, kind: EncValueKind, moduleSid: String?, moduleName: String?, ownerFn: String?, fn: ChirFunctionDeclaration?, p: org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration?, b: ChirBlock?, value: ChirValue?) {
            val existingId = valueBySemantic[semantic]
            if (existingId != null) {
                val index = existingId.toInt() - 1
                val existing = values[index]
                if (existing.kind != kind) {
                    throw ChirSerializationException("semantic value id '$semantic' is registered with conflicting kinds")
                }
                val previousLocal = existing.value as? ChirLocalValue
                val nextLocal = value as? ChirLocalValue
                if (previousLocal != null && nextLocal != null) {
                    if (previousLocal.type != nextLocal.type) {
                        throw ChirSerializationException("local value '$semantic' is registered with conflicting types")
                    }
                    if (previousLocal.name.isNotBlank() && nextLocal.name.isNotBlank() && previousLocal.name != nextLocal.name) {
                        throw ChirSerializationException("local value '$semantic' is registered with conflicting names")
                    }
                    val associatedExpressionId = when {
                        previousLocal.associatedExpressionId == null -> nextLocal.associatedExpressionId
                        nextLocal.associatedExpressionId == null -> previousLocal.associatedExpressionId
                        previousLocal.associatedExpressionId == nextLocal.associatedExpressionId -> previousLocal.associatedExpressionId
                        else -> throw ChirSerializationException("local value '$semantic' has conflicting defining expressions")
                    }
                    values[index] = existing.copy(
                        value = previousLocal.copy(
                            name = previousLocal.name.ifBlank { nextLocal.name },
                            attributes = previousLocal.attributes + nextLocal.attributes,
                            annotations = (previousLocal.annotations + nextLocal.annotations).distinct(),
                            userIds = previousLocal.userIds + nextLocal.userIds,
                            associatedExpressionId = associatedExpressionId,
                            isReturnValue = previousLocal.isReturnValue || nextLocal.isReturnValue,
                        ),
                    )
                }
                return
            }
            val id = (valueBySemantic.size + 1).toUInt()
            valueBySemantic[semantic] = id
            values += EncValue(id, kind, moduleSid, moduleName, ownerFn, fn, p, b, value)
        }

        /**
         * 登记一个表达式或终结指令节点。
         */
        private fun registerExpr(semantic: String, parentBlockSemanticId: String, node: Any) {
            if (exprBySemantic.containsKey(semantic)) return
            val id = (exprBySemantic.size + 1).toUInt()
            exprBySemantic[semantic] = id
            exprs += EncExpr(id, parentBlockSemanticId, semantic, node)
        }

        /**
         * 收集表达式或终结指令引用到的值节点和类型引用。
         */
        private fun collectValues(node: Any) {
            val resultLocalValue = (node as? ChirExpression)?.resultLocalValue
            if (resultLocalValue != null) {
                registerValue(
                    resultLocalValue.semanticId.value,
                    EncValueKind.Local,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    resultLocalValue,
                )
                typeIdOf(resultLocalValue.type)
            }
            val valuesToAdd = when (node) {
                is ChirUnaryExpression -> listOf(node.operand)
                is ChirBinaryExpression -> listOf(node.left, node.right)
                is ChirMemoryExpression -> listOfNotNull(node.address, node.value)
                is ChirCallExpression -> {
                    node.instantiatedTypeArguments.forEach(::typeIdOf)
                    node.thisType?.let(::typeIdOf)
                    node.virtualMethodContext?.let { context ->
                        typeIdOf(ChirResolvedTypeRef(context.originalFunctionType))
                        context.genericTypeParameters.forEach(::typeIdOf)
                    }
                    if (node.virtualMethodContext == null) {
                        if (node.dispatchReceiver != null) {
                            throw ChirSerializationException("direct APPLY ${node.semanticId} carries a dispatch receiver")
                        }
                        listOf(node.callee) + node.arguments
                    } else {
                        listOf(
                            node.dispatchReceiver
                                ?: throw ChirSerializationException("virtual INVOKE ${node.semanticId} has no dispatch receiver"),
                        ) + node.arguments
                    }
                }
                is ChirTupleExpression -> node.elements
                is ChirFieldExpression -> listOf(node.base)
                is ChirConstantExpression -> listOf(node.value)
                is ChirOtherExpression -> {
                    node.intrinsicTypeArguments.forEach(::typeIdOf)
                    node.debugMetadata?.accurateEnvironmentObjectType?.let(::typeIdOf)
                    node.operands
                }
                is ChirConditionalBranchTerminator -> listOf(node.condition)
                is ChirReturnTerminator -> listOfNotNull(node.returnValue)
                is ChirThrowTerminator -> listOf(node.exceptionValue)
                else -> emptyList()
            }
            valuesToAdd.forEach {
                when (it) {
                    is ChirLocalValue -> registerValue(it.semanticId.value, EncValueKind.Local, null, null, null, null, null, null, it)
                    is ChirConstantValue -> registerValue(it.semanticId.value, EncValueKind.Constant, null, null, null, null, null, null, it)
                    is ChirGlobalValue -> registerValue(it.semanticId.value, EncValueKind.Global, null, null, null, null, null, null, it)
                    is ChirImportedFunctionValue -> registerValue(it.semanticId.value, EncValueKind.ImportedFunction, null, null, null, null, null, null, it)
                    is ChirImportedVariableValue -> registerValue(it.semanticId.value, EncValueKind.ImportedVariable, null, null, null, null, null, null, it)
                    else -> Unit
                }
                typeIdOf(it.type)
            }
            if (node is ChirExpression) node.resultType?.let(::typeIdOf)
        }
    }


}
