package org.cangnova.cangjie.chir.core.serializer

import PackageFormat.*
import com.google.flatbuffers.FlatBufferBuilder
import org.cangnova.cangjie.chir.core.controlflow.*
import org.cangnova.cangjie.chir.core.attribute.ChirAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.value.ChirFunctionValue
import org.cangnova.cangjie.chir.core.value.ChirBlockValue
import org.cangnova.cangjie.chir.core.value.ChirBlockGroupValue
import org.cangnova.cangjie.chir.core.declaration.ChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.*
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageAccessLevel
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.model.allDeclarations
import org.cangnova.cangjie.chir.core.type.*
import org.cangnova.cangjie.chir.core.value.ChirTypedConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirConstantKind
import org.cangnova.cangjie.chir.core.value.ChirGlobalValue
import org.cangnova.cangjie.chir.core.value.ChirImportedFunctionValue
import org.cangnova.cangjie.chir.core.value.ChirImportedVariableValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.chir.core.value.ChirValue
import java.nio.ByteBuffer

/**
 * CHIR 包 FlatBuffers 编解码器。
 *
 * 该对象负责在项目内部 CHIR 模型和 `PackageFormat` 生成结构之间转换，并保留必要的
 * 语义标识与操作名元数据以支持往返校验。
 */
object ChirPackageCodec {
    private const val DEBUG_METADATA_OPERATION = "internal.official.debug-expression"

    /**
     * 模块元数据在附加字符串中的前缀。
     */
    private const val MODULE_META_PREFIX = "mod::"

    /**
     * 基本块名称元数据在附加字符串中的前缀。
     */
    private const val BLOCK_NAME_PREFIX = "block_name::"

    /**
     * FlatBuffers 中表示无值结果的 Unit 类型引用。
     */
    private val unitType = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)

    private fun phiPredecessor(value: ChirValue): ChirSemanticId {
        val predecessor = value.attributes.filterIsInstance<ChirStringAttribute>()
            .singleOrNull { it.key == "pred" }?.value?.takeIf { it.isNotBlank() }
            ?: throw ChirSerializationException("PHI operand requires exactly one predecessor")
        return ChirSemanticId(predecessor)
    }

    private fun ChirValue.withoutPhiPredecessor(): ChirValue =
        withAttributes(attributes.filterNot { it is ChirStringAttribute && it.key == "pred" }.toSet())

    private fun ChirValue.withAttributes(attributes: Set<ChirAttribute>): ChirValue = when (this) {
        is ChirLocalValue -> copy(attributes = attributes)
        is ChirConstantValue -> copy(attributes = attributes)
        is ChirParameterValue -> copy(attributes = attributes)
        is ChirGlobalValue -> copy(attributes = attributes)
        is ChirImportedFunctionValue -> copy(attributes = attributes)
        is ChirImportedVariableValue -> copy(attributes = attributes)
        is ChirFunctionValue -> copy(attributes = attributes)
        is ChirBlockValue -> copy(attributes = attributes)
        is ChirBlockGroupValue -> copy(attributes = attributes)
    }

    /**
     * FlatBuffers 中布尔字面量必须保留布尔类型，而不是将其降格为整数。
     */
    private val booleanType = ChirResolvedTypeRef(ChirPrimitiveType.BOOL)

    /** 浮点值共享官方 FloatLiteral 编码，同时保留声明精度类型。 */
    private val floatingLiteralTypes = setOf(
        ChirPrimitiveType.FLOAT16,
        ChirPrimitiveType.FLOAT32,
        ChirPrimitiveType.FLOAT64,
    )

    /** 官方 rune 字面量以 uint32 码点编码。 */
    private val runeType = ChirResolvedTypeRef(ChirPrimitiveType.RUNE)

    /**
     * 将 [chirPackage] 序列化为当前 CHIR FlatBuffers schema 的二进制 payload。
     */
    @OptIn(ExperimentalUnsignedTypes::class)
    fun serialize(chirPackage: ChirPackage): ByteArray {
        val builder = FlatBufferBuilder(4096)
        val ctx = EncodeContext(chirPackage)

        val typeTags = UByteArray(ctx.types.size)
        val typeOffsets = IntArray(ctx.types.size)
        ctx.types.forEachIndexed { index, t ->
            val built = TypeElem.ModelType to ChirModelTypeCodec.encode(builder, t.id, t.ref, ctx::typeIdOf)
            typeTags[index] = built.first
            typeOffsets[index] = built.second
        }

        val valueTags = UByteArray(ctx.values.size)
        val valueOffsets = IntArray(ctx.values.size)
        ctx.values.forEachIndexed { index, v ->
            val built = encodeValue(builder, v, ctx)
            valueTags[index] = built.first
            valueOffsets[index] = built.second
        }

        val exprTags = UByteArray(ctx.exprs.size)
        val exprOffsets = IntArray(ctx.exprs.size)
        ctx.exprs.forEachIndexed { index, e ->
            val built = encodeExpr(builder, e, ctx)
            exprTags[index] = built.first
            exprOffsets[index] = built.second
        }

        val exprMeta = ctx.exprs.joinToString(";") { expr ->
            buildString {
                append(expr.id)
                append('=')
                append(expr.semanticId)
                expressionOperationName(expr.node)?.let { operation ->
                    append(",op:")
                    append(operation)
                }
            }
        }
        val rootOffset = CHIRPackage.createCHIRPackage(
            builder = builder,
            nameOffset = builder.createString(chirPackage.name),
            pathOffset = builder.createString("${chirPackage.semanticId.value}|$exprMeta"),
            pkgAccessLevel = encodeAccessLevel(chirPackage.accessLevel),
            typesTypeOffset = CHIRPackage.createTypesTypeVector(builder, typeTags),
            typesOffset = CHIRPackage.createTypesVector(builder, typeOffsets),
            valuesTypeOffset = CHIRPackage.createValuesTypeVector(builder, valueTags),
            valuesOffset = CHIRPackage.createValuesVector(builder, valueOffsets),
            exprsTypeOffset = CHIRPackage.createExprsTypeVector(builder, exprTags),
            exprsOffset = CHIRPackage.createExprsVector(builder, exprOffsets),
            defsTypeOffset = 0,
            defsOffset = 0,
            packageInitFunc = chirPackage.packageInitFunctionId?.let { ctx.valueIdOf(it.value) } ?: 0u,
            phase = Phase.RAW,
            packageLiteralInitFunc = chirPackage.packageLiteralInitFunctionId?.let { ctx.valueIdOf(it.value) } ?: 0u,
            maxImportedValueId = 0u,
            maxImportedStructId = 0u,
            maxImportedClassId = 0u,
            maxImportedEnumId = 0u,
            maxImportedExtendId = 0u,
            modelConstantsOffset = ctx.constants.encode(builder),
            schemaVersion = ChirSerializationSchema.CURRENT_VERSION.toUInt(),
            modelLayoutOffset = ctx.layout.encode(builder),
        )
        CHIRPackage.finishCHIRPackageBuffer(builder, rootOffset)
        return builder.sizedByteArray()
    }

    /**
     * 从当前 CHIR FlatBuffers schema 的二进制 payload 反序列化 CHIR 包。
     */
    fun deserialize(bytes: ByteArray): ChirPackage {
        val root = CHIRPackage.getRootAsCHIRPackage(ByteBuffer.wrap(bytes))
        if (root.schemaVersion != ChirSerializationSchema.CURRENT_VERSION.toUInt()) {
            throw ChirSerializationException("unsupported schema version: ${root.schemaVersion}")
        }

        val (packageSemanticId, exprMetadata) = parsePathMetadata(root.path)
        val typeById = ChirModelTypeCodec.decode(root)
        val constants = ChirModelConstantCodec.decode(root, typeById)
        val valueState = decodeValues(root, typeById, constants)
        val exprById = decodeExpressions(root, typeById, valueState, exprMetadata)

        val bodies = linkedMapOf<ChirSemanticId, List<ChirBlock>>()
        val functionIds = valueState.functions.map { it.valueId }.toSet()
        if (valueState.blocks.values.any { it.parentFunctionValueId !in functionIds }) {
            throw ChirSerializationException("unowned function block")
        }
        for (fn in valueState.functions) {
            val blocks = valueState.blocks.values
                .filter { it.parentFunctionValueId == fn.valueId }
                .map { block ->
                    val lastExpressionId = block.exprIds.lastOrNull()
                    val terminatorId = lastExpressionId?.takeIf { exprById[it] is ChirTerminator }
                    val expressionIds = if (terminatorId == null) block.exprIds else block.exprIds.dropLast(1)
                    val expressions = expressionIds.map { exprId ->
                        exprById[exprId] as? ChirExpression
                            ?: throw ChirSerializationException("damaged payload: expression $exprId is missing or is not a CHIR expression in block ${block.semanticId.value}")
                    }
                    val terminator = terminatorId?.let { exprById[it] as ChirTerminator }
                    ChirBlock(block.semanticId, block.name, expressions, terminator)
                }

            if (blocks.isEmpty() || bodies.put(fn.semanticId, blocks) != null) {
                throw ChirSerializationException("invalid function body ${fn.semanticId}")
            }
        }
        val layout = ChirModelDeclarationCodec.decode(
            root.modelLayout ?: throw ChirSerializationException("missing package declaration layout"),
            typeById, constants, bodies,
        )
        fun initFunction(id: UInt): ChirSemanticId? =
            if (id == 0u) null else valueState.functionSemanticByValueId[id]
                ?: throw ChirSerializationException("unknown package initializer")
        val result = ChirPackage(
            semanticId = packageSemanticId,
            name = root.name ?: throw ChirSerializationException("damaged payload: package name is missing"),
            modules = layout.modules,
            members = layout.members,
            typeDefinitions = layout.typeDefinitions,
            importedTypeDefinitions = layout.importedTypeDefinitions,
            packageInitFunctionId = initFunction(root.packageInitFunc),
            packageLiteralInitFunctionId = initFunction(root.packageLiteralInitFunc),
            accessLevel = decodeAccessLevel(root.pkgAccessLevel),
        )
        val declarations = result.allDeclarations.filterIsInstance<ChirFunctionDeclaration>().associateBy { it.semanticId }
        for (fn in valueState.functions) {
            val declaration = declarations[fn.semanticId] ?: throw ChirSerializationException("unowned function declaration")
            val params = fn.paramValueIds.map { valueState.parameters[it] ?: throw ChirSerializationException("unknown parameter") }
            if (declaration.returnType != fn.returnType || declaration.name != fn.name ||
                declaration.entryBlockId != valueState.blockSemanticByValueId[fn.entryBlockValueId] ||
                params.size != declaration.parameters.size ||
                params.zip(declaration.parameters).any { (p, d) ->
                    p.semanticId != d.semanticId || p.name != d.name || p.type != d.type || p.mutable != d.mutable
                }) {
                throw ChirSerializationException("inconsistent function declaration and body: ${fn.semanticId}")
            }
        }
        return result
    }

    /**
     * 将包访问级别编码为 FlatBuffers 中的无符号字节值。
     */
    private fun encodeAccessLevel(accessLevel: ChirPackageAccessLevel): UByte = when (accessLevel) {
        ChirPackageAccessLevel.PRIVATE -> 0u
        ChirPackageAccessLevel.INTERNAL -> 1u
        ChirPackageAccessLevel.PUBLIC -> 2u
    }

    /**
     * 将 FlatBuffers 中的访问级别字节解码为 CHIR 包访问级别。
     */
    private fun decodeAccessLevel(encoded: UByte): ChirPackageAccessLevel = when (encoded.toInt()) {
        0 -> ChirPackageAccessLevel.PRIVATE
        1 -> ChirPackageAccessLevel.INTERNAL
        2 -> ChirPackageAccessLevel.PUBLIC
        else -> throw ChirSerializationException("unsupported package access level: $encoded")
    }

    /**
     * 编码单个值节点并返回 union tag 与 table offset。
     */
    @OptIn(ExperimentalUnsignedTypes::class)
    private fun encodeValue(builder: FlatBufferBuilder, v: EncValue, ctx: EncodeContext): Pair<UByte, Int> {
        return when (v.kind) {
            EncValueKind.Function -> {
                val fn = v.function!!
                val attributes = if (fn.isStatic) OfficialChirV113Attribute.STATIC.mask else 0uL
                val base = Value.createValue(
                    builder,
                    0,
                    ctx.typeIdOf(fn.returnType),
                    builder.createString(fn.name),
                    ValueKind.FUNC,
                    v.id,
                    attributes,
                    0,
                )
                val params = Func.createParamsVector(builder, fn.parameters.map { ctx.valueIdOf(it.semanticId.value) }.toUIntArray())
                val genericTypeParameterIds = fn.genericTypeParameters.map(ctx::typeIdOf).toUIntArray()
                val genericTypeParameters = if (genericTypeParameterIds.isEmpty()) {
                    0
                } else {
                    Func.createGenericTypeParamsVector(builder, genericTypeParameterIds)
                }
                ValueElem.Func to Func.createFunc(
                    builder,
                    base,
                    builder.createString(fn.semanticId.value),
                    builder.createString(fn.name),
                    builder.createString(v.moduleName!!),
                    0u,
                    0u,
                    FuncKind.DEFAULT,
                    false,
                    false,
                    0u,
                    0,
                    genericTypeParameters,
                    0u,
                    if (fn.hasBody) {
                        ctx.valueIdOf(requireNotNull(fn.entryBlockId) { "bodyful function ${fn.semanticId} has no entry block" }.value)
                    } else {
                        0u
                    },
                    params,
                    0u,
                    builder.createString(v.moduleSemanticId!!),
                    0,
                    0u,
                    0u,
                    0u,
                )
            }
            EncValueKind.Parameter -> {
                val p = v.parameter!!
                val idAndName = "${p.semanticId.value}|${p.name}"
                val attrs = if (p.mutable) 1uL else 0uL
                val base = Value.createValue(builder, 0, ctx.typeIdOf(p.type), builder.createString(idAndName), ValueKind.PARAMETER, v.id, attrs, 0)
                ValueElem.Parameter to Parameter.createParameter(builder, base, ctx.valueIdOf(v.ownerFunctionSemanticId!!), 0u)
            }
            EncValueKind.Block -> {
                val b = v.block!!
                val idAndName = "${b.semanticId.value}|${b.name}"
                val exprIds = b.expressions.map { ctx.exprIdOf(it.semanticId.value) } +
                    listOfNotNull(b.terminator?.let { ctx.exprIdOf(it.semanticId.value) })
                val base = Value.createValue(builder, 0, ctx.typeIdOf(unitType), builder.createString(idAndName), ValueKind.BLOCK, v.id, 0u, 0)
                ValueElem.Block to Block.createBlock(builder, base, ctx.valueIdOf(v.ownerFunctionSemanticId!!), Block.createExprsVector(builder, exprIds.toUIntArray()), 0, false, 0)
            }
            EncValueKind.Reference -> ValueElem.ModelReferenceValue to ChirModelReferenceCodec.encode(builder, v.id, v.value!!, ctx::typeIdOf)
            EncValueKind.Constant -> {
                val cv = v.value as ChirConstantValue
                val base = Value.createValue(builder, 0, ctx.typeIdOf(cv.type), builder.createString(cv.semanticId.value), ValueKind.LITERAL, v.id, 0u, 0)
                ValueElem.ModelConstantValue to ChirModelConstantCodec.encodeValue(
                    builder, base, ctx.constants.idOf(ChirTypedConstant(cv.type, cv.constant)), cv,
                )
            }

        }
    }

    /**
     * 编码单个表达式或终结指令节点并返回 union tag 与 table offset。
     */
    @OptIn(ExperimentalUnsignedTypes::class)
    private fun encodeExpr(builder: FlatBufferBuilder, e: EncExpr, ctx: EncodeContext): Pair<UByte, Int> {
        val operation = e.node
        return when (operation) {
            is ChirUnaryExpression -> {
                val operator = ChirUnaryOperator.parse(operation.operator)
                    ?: throw ChirSerializationException("unsupported unary operator: ${operation.operator}")
                val ops = uintArrayOf(ctx.operandIdOf(operation.operand))
                val base = encodeBaseExpression(builder, e, ctx, encodeUnaryExprKind(operator), ops, ctx.typeIdOf(operation.resultType))
                ExpressionElem.UnaryExpression to UnaryExpression.createUnaryExpression(
                    builder,
                    base,
                    encodeOverflowStrategy(operation.overflowStrategy),
                )
            }
            is ChirBinaryExpression -> {
                val operator = ChirBinaryOperator.parse(operation.operator)
                    ?: throw ChirSerializationException("unsupported binary operator: ${operation.operator}")
                val ops = uintArrayOf(ctx.operandIdOf(operation.left), ctx.operandIdOf(operation.right))
                val base = encodeBaseExpression(builder, e, ctx, encodeBinaryExprKind(operator), ops, ctx.typeIdOf(operation.resultType))
                ExpressionElem.BinaryExpression to BinaryExpression.createBinaryExpression(
                    builder,
                    base,
                    encodeOverflowStrategy(operation.overflowStrategy),
                )
            }
            is ChirGlobalInitializeExpression -> {
                val ops = uintArrayOf(ctx.operandIdOf(operation.value))
                val base = encodeBaseExpression(builder, e, ctx, CHIRExprKind.MODEL_GLOBAL_INITIALIZE, ops, 0u)
                ExpressionElem.ModelGlobalInitialize to ModelGlobalInitialize.createModelGlobalInitialize(
                    builder, base, builder.createString(operation.target.value),
                )
            }
            is ChirObjectAllocateExpression -> {
                val base = encodeBaseExpression(builder, e, ctx, CHIRExprKind.MODEL_OBJECT_ALLOCATE, uintArrayOf(), 0u)
                ExpressionElem.ModelObjectAllocate to ModelObjectAllocate.createModelObjectAllocate(
                    builder, base, builder.createString(operation.allocatedTypeId.value), ctx.typeIdOf(operation.instanceType),
                )
            }
            is ChirObjectConstructExpression -> {
                val ops = operation.arguments.map { ctx.operandIdOf(it) }.toUIntArray()
                val base = encodeBaseExpression(builder, e, ctx, CHIRExprKind.MODEL_OBJECT_CONSTRUCT, ops, ctx.typeIdOf(operation.resultType))
                ExpressionElem.ModelObjectConstruct to ModelObjectConstruct.createModelObjectConstruct(
                    builder, base, builder.createString(operation.allocation.value), builder.createString(operation.constructor.value),
                )
            }
            is ChirSuperConstructorCallExpression -> {
                val ops = operation.arguments.map { ctx.operandIdOf(it) }.toUIntArray()
                val base = encodeBaseExpression(builder, e, ctx, CHIRExprKind.MODEL_SUPER_CONSTRUCTOR_CALL, ops, 0u)
                ExpressionElem.ModelSuperConstructorCall to ModelSuperConstructorCall.createModelSuperConstructorCall(
                    builder, base, builder.createString(operation.constructor.value),
                )
            }
            is ChirThisConstructorCallExpression -> {
                val ops = operation.arguments.map { ctx.operandIdOf(it) }.toUIntArray()
                val base = encodeBaseExpression(builder, e, ctx, CHIRExprKind.MODEL_THIS_CONSTRUCTOR_CALL, ops, 0u)
                ExpressionElem.ModelThisConstructorCall to ModelThisConstructorCall.createModelThisConstructorCall(
                    builder, base, builder.createString(operation.constructor.value),
                )
            }
            is ChirInstanceInitializeExpression -> {
                val ops = uintArrayOf(ctx.operandIdOf(operation.value))
                val base = encodeBaseExpression(builder, e, ctx, CHIRExprKind.MODEL_INSTANCE_INITIALIZE, ops, 0u)
                ExpressionElem.ModelInstanceInitialize to ModelInstanceInitialize.createModelInstanceInitialize(
                    builder, base, builder.createString(operation.target.value),
                )
            }
            is ChirMemoryExpression -> {
                val memoryOperation = ChirMemoryOperation.parse(operation.operation)
                    ?: throw ChirSerializationException("unsupported memory operation: ${operation.operation}")
                val operands = when (memoryOperation) {
                    ChirMemoryOperation.STORE_ELEMENT_BY_NAME -> listOfNotNull(operation.value, operation.address)
                    else -> listOfNotNull(operation.address, operation.value)
                }
                val ops = operands
                    .map { ctx.operandIdOf(it) }
                    .toUIntArray()
                val resultType = operation.resultType?.let(ctx::typeIdOf) ?: 0u
                val base = encodeBaseExpression(builder, e, ctx, encodeMemoryExprKind(memoryOperation), ops, resultType)
                when (memoryOperation) {
                    ChirMemoryOperation.LOAD -> ExpressionElem.Load to Load.createLoad(builder, base)
                    ChirMemoryOperation.STORE -> ExpressionElem.Store to Store.createStore(builder, base)
                    ChirMemoryOperation.ALLOCA -> ExpressionElem.Allocate to Allocate.createAllocate(builder, base, resultType)
                    ChirMemoryOperation.GET_ELEMENT_PTR,
                    ChirMemoryOperation.GET_ELEMENT_PTR_INBOUNDS,
                    -> {
                        val path = GetElementRef.createPathVector(builder, ulongArrayOf())
                        ExpressionElem.GetElementRef to GetElementRef.createGetElementRef(builder, base, path)
                    }
                    ChirMemoryOperation.GET_ELEMENT_BY_NAME -> {
                        val names = operation.memberNames.map(builder::createString).toIntArray()
                        val nameVector = GetElementByName.createNamesVector(builder, names)
                        ExpressionElem.GetElementByName to GetElementByName.createGetElementByName(builder, base, nameVector)
                    }
                    ChirMemoryOperation.STORE_ELEMENT_BY_NAME -> {
                        val names = operation.memberNames.map(builder::createString).toIntArray()
                        val nameVector = StoreElementByName.createNamesVector(builder, names)
                        ExpressionElem.StoreElementByName to StoreElementByName.createStoreElementByName(builder, base, nameVector)
                    }
                }
            }
            is ChirCallExpression -> {
                val encodedTarget = if (operation.virtualMethodContext == null) {
                    if (operation.dispatchReceiver != null) {
                        throw ChirSerializationException("direct APPLY ${operation.semanticId} carries a dispatch receiver")
                    }
                    operation.callee
                } else {
                    operation.dispatchReceiver
                        ?: throw ChirSerializationException("virtual INVOKE ${operation.semanticId} has no dispatch receiver")
                }
                val ops = (listOf(encodedTarget) + operation.arguments)
                    .map { ctx.operandIdOf(it) }
                    .toUIntArray()
                val kind = if (operation.virtualMethodContext == null) CHIRExprKind.APPLY else CHIRExprKind.INVOKE
                val base = encodeBaseExpression(builder, e, ctx, kind, ops, ctx.typeIdOf(operation.resultType))
                val instantiatedTypeArguments = operation.instantiatedTypeArguments
                    .map(ctx::typeIdOf)
                    .toUIntArray()
                val thisType = operation.thisType?.let(ctx::typeIdOf) ?: 0u
                val virtualMethodContext = operation.virtualMethodContext
                if (virtualMethodContext == null) {
                    val instantiatedTypeArgumentsOffset = if (instantiatedTypeArguments.isEmpty()) {
                        0
                    } else {
                        Apply.createInstantiatedTypeArgsVector(builder, instantiatedTypeArguments)
                    }
                    ExpressionElem.Apply to Apply.createApply(
                        builder,
                        base,
                        operation.isSuperCall,
                        instantiatedTypeArgumentsOffset,
                        thisType,
                    )
                } else {
                    val instantiatedTypeArgumentsOffset = if (instantiatedTypeArguments.isEmpty()) {
                        0
                    } else {
                        Invoke.createInstantiatedTypeArgsVector(builder, instantiatedTypeArguments)
                    }
                    val genericTypeParameters = virtualMethodContext.genericTypeParameters
                        .map(ctx::typeIdOf)
                        .toUIntArray()
                    val genericTypeParametersOffset = if (genericTypeParameters.isEmpty()) {
                        0
                    } else {
                        VirMethodContext.createGenericTypeParamsVector(builder, genericTypeParameters)
                    }
                    val sourceCodeIdentifierOffset = builder.createString(virtualMethodContext.sourceCodeIdentifier)
                    val methodContextOffset = VirMethodContext.createVirMethodContext(
                        builder,
                        sourceCodeIdentifierOffset,
                        ctx.typeIdOf(ChirResolvedTypeRef(virtualMethodContext.originalFunctionType)),
                        genericTypeParametersOffset,
                    )
                    ExpressionElem.Invoke to Invoke.createInvoke(
                        builder,
                        base,
                        instantiatedTypeArgumentsOffset,
                        thisType,
                        methodContextOffset,
                    )
                }
            }
            is ChirTupleExpression -> {
                val ops = operation.elements.map(ctx::operandIdOf).toUIntArray()
                val resultType = ctx.typeIdOf(operation.resultType)
                val base = encodeBaseExpression(builder, e, ctx, CHIRExprKind.TUPLE, ops, resultType)
                ExpressionElem.Tuple to Tuple.createTuple(builder, base)
            }
            is ChirFieldExpression -> {
                val operands = uintArrayOf(ctx.operandIdOf(operation.base))
                val resultType = ctx.typeIdOf(operation.resultType)
                val base = encodeBaseExpression(builder, e, ctx, CHIRExprKind.FIELD, operands, resultType)
                val path = Field.createPathVector(builder, operation.path.toULongArray())
                ExpressionElem.Field to Field.createField(builder, base, path)
            }
            is ChirConstantExpression -> {
                val operands = uintArrayOf(ctx.operandIdOf(operation.value))
                val resultType = ctx.typeIdOf(operation.resultType)
                val base = encodeBaseExpression(builder, e, ctx, CHIRExprKind.CONSTANT, operands, resultType)
                ExpressionElem.Constant to Constant.createConstant(builder, base)
            }
            is ChirOtherExpression -> {
                operation.debugMetadata?.let { debugMetadata ->
                    val ops = operation.operands.map(ctx::operandIdOf).toUIntArray()
                    val resultType = operation.resultType?.let(ctx::typeIdOf) ?: 0u
                    val base = encodeBaseExpression(builder, e, ctx, CHIRExprKind.DEBUGEXPR, ops, resultType)
                    val accurateEnvironmentObjectType = debugMetadata.accurateEnvironmentObjectType
                        ?.let(ctx::typeIdOf)
                        ?: 0u
                    return ExpressionElem.Debug to Debug.createDebug(
                        builder,
                        base,
                        builder.createString(debugMetadata.sourceCodeIdentifier),
                        accurateEnvironmentObjectType,
                    )
                }
                operation.intrinsicKind?.let { intrinsicKind ->
                    val ops = operation.operands.map(ctx::operandIdOf).toUIntArray()
                    val resultType = operation.resultType?.let(ctx::typeIdOf) ?: 0u
                    val base = encodeBaseExpression(builder, e, ctx, CHIRExprKind.INTRINSIC, ops, resultType)
                    val typeArguments = operation.intrinsicTypeArguments.map(ctx::typeIdOf).toUIntArray()
                    val typeArgumentsOffset = if (typeArguments.isEmpty()) {
                        0
                    } else {
                        Intrinsic.createInstantiatedTypeArgsVector(builder, typeArguments)
                    }
                    return ExpressionElem.Intrinsic to Intrinsic.createIntrinsic(
                        builder,
                        base,
                        encodeIntrinsicKind(intrinsicKind),
                        typeArgumentsOffset,
                    )
                }
                val otherOperation = ChirOtherOperation.parse(operation.operation)
                    ?: throw ChirSerializationException("unsupported other operation: ${operation.operation}")
                val ops = operation.operands.map {
                    ctx.operandIdOf(if (otherOperation == ChirOtherOperation.PHI) it.withoutPhiPredecessor() else it)
                }.toUIntArray()
                val resultType = operation.resultType?.let(ctx::typeIdOf) ?: 0u
                val base = encodeBaseExpression(builder, e, ctx, encodeOtherExprKind(otherOperation), ops, resultType)
                when (otherOperation) {
                    ChirOtherOperation.PHI -> {
                        if (resultType == 0u || operation.operands.isEmpty()) {
                            throw ChirSerializationException("PHI requires a result type and incoming values")
                        }
                        val predecessors = operation.operands.map { ctx.valueIdOf(phiPredecessor(it).value) }
                        if (predecessors.distinct().size != predecessors.size) {
                            throw ChirSerializationException("duplicate PHI predecessor")
                        }
                        ExpressionElem.ModelPhi to ModelPhi.createModelPhi(
                            builder, base, ModelPhi.createPredecessorsVector(builder, predecessors.toUIntArray()),
                        )
                    }
                    ChirOtherOperation.RAW_ARRAY_ALLOCATE -> {
                        val allocatedType = operation.resultType ?: operation.resultLocalValue?.type
                            ?: throw ChirSerializationException("raw array allocation ${operation.semanticId.value} has no result type")
                        val arrayType = when (val type = allocatedType.typeOrNull()) {
                            is ChirRawArrayType -> type
                            is ChirRefType -> type.referencedType.typeOrNull() as? ChirRawArrayType
                            else -> null
                        } ?: throw ChirSerializationException(
                            "raw array allocation ${operation.semanticId.value} does not produce a raw array",
                        )
                        ExpressionElem.RawArrayAllocate to RawArrayAllocate.createRawArrayAllocate(
                            builder,
                            base,
                            ctx.typeIdOf(arrayType.elementType),
                        )
                    }

                    ChirOtherOperation.RAW_ARRAY_LITERAL_INIT -> ExpressionElem.RawArrayLiteralInit to
                        RawArrayLiteralInit.createRawArrayLiteralInit(builder, base)

                    ChirOtherOperation.RAW_ARRAY_INIT_BY_VALUE -> ExpressionElem.RawArrayInitByValue to
                        RawArrayInitByValue.createRawArrayInitByValue(builder, base)

                    ChirOtherOperation.BITCAST,
                    ChirOtherOperation.PTRTOINT,
                    ChirOtherOperation.INTTOPTR,
                    ChirOtherOperation.TRUNC,
                    ChirOtherOperation.ZEXT,
                    ChirOtherOperation.SEXT,
                    ChirOtherOperation.FPTRUNC,
                    ChirOtherOperation.FPEXT,
                    ChirOtherOperation.SITOFP,
                    ChirOtherOperation.UITOFP,
                    ChirOtherOperation.FPTOSI,
                    ChirOtherOperation.FPTOUI,
                    ChirOtherOperation.CANGJIE_TYPE_CAST_NA,
                    ChirOtherOperation.CANGJIE_TYPE_CAST_CHECKED,
                    ChirOtherOperation.CANGJIE_TYPE_CAST_WRAPPING,
                    ChirOtherOperation.CANGJIE_TYPE_CAST_THROWING,
                    ChirOtherOperation.CANGJIE_TYPE_CAST_SATURATING,
                    -> ExpressionElem.TypeCast to TypeCast.createTypeCast(
                        builder,
                        base,
                        encodeOverflowStrategy(otherOperation.typeCastOverflowStrategy ?: ChirOverflowStrategy.NOT_APPLICABLE),
                    )

                    else -> ExpressionElem.Debug to Debug.createDebug(
                        builder,
                        base,
                        builder.createString(otherOperation.canonicalName),
                        0u,
                    )
                }
            }
            is ChirBranchTerminator -> {
                val baseExpr = encodeBaseExpression(builder, e, ctx, CHIRExprKind.GOTO, uintArrayOf(), 0u)
                val term = Terminator.createTerminator(builder, baseExpr, Terminator.createSuccessorsVector(builder, uintArrayOf(ctx.valueIdOf(operation.targetBlockId.value))))
                ExpressionElem.GoTo to GoTo.createGoTo(builder, term)
            }
            is ChirConditionalBranchTerminator -> {
                val baseExpr = encodeBaseExpression(
                    builder = builder,
                    e = e,
                    ctx = ctx,
                    kind = CHIRExprKind.BRANCH,
                    operands = uintArrayOf(ctx.operandIdOf(operation.condition)),
                    resultType = 0u,
                )
                val successors = Terminator.createSuccessorsVector(
                    builder,
                    uintArrayOf(
                        ctx.valueIdOf(operation.trueTargetBlockId.value),
                        ctx.valueIdOf(operation.falseTargetBlockId.value),
                    ),
                )
                val term = Terminator.createTerminator(builder, baseExpr, successors)
                ExpressionElem.Branch to Branch.createBranch(builder, term, 0u)
            }
            is ChirReturnTerminator -> {
                val ops = operation.returnValue?.let { uintArrayOf(ctx.operandIdOf(it)) }
                val baseExpr = encodeBaseExpression(builder, e, ctx, CHIRExprKind.EXIT, ops ?: uintArrayOf(), 0u)
                val term = Terminator.createTerminator(builder, baseExpr, 0)
                ExpressionElem.Exit to Exit.createExit(builder, term)
            }
            is ChirThrowTerminator -> {
                val baseExpr = encodeBaseExpression(
                    builder = builder,
                    e = e,
                    ctx = ctx,
                    kind = CHIRExprKind.RAISE_EXCEPTION,
                    operands = uintArrayOf(ctx.operandIdOf(operation.exceptionValue)),
                    resultType = 0u,
                )
                val successors = operation.unwindTargetBlockId?.let {
                    Terminator.createSuccessorsVector(builder, uintArrayOf(ctx.valueIdOf(it.value)))
                } ?: 0
                val term = Terminator.createTerminator(builder, baseExpr, successors)
                ExpressionElem.RaiseException to RaiseException.createRaiseException(builder, term)
            }
            is ChirUnwindTerminator -> {
                val baseExpr = encodeBaseExpression(builder, e, ctx, CHIRExprKind.GOTO, uintArrayOf(), 0u)
                val term = Terminator.createTerminator(builder, baseExpr, Terminator.createSuccessorsVector(builder, uintArrayOf(ctx.valueIdOf(operation.targetBlockId.value))))
                ExpressionElem.GoTo to GoTo.createGoTo(builder, term)
            }
            else -> throw ChirSerializationException("unsupported CHIR node in serializer: ${operation::class.qualifiedName}")
        }
    }

    @OptIn(ExperimentalUnsignedTypes::class)
    /**
     * 编码表达式公共基类字段。
     */
    private fun encodeBaseExpression(
        builder: FlatBufferBuilder,
        e: EncExpr,
        ctx: EncodeContext,
        kind: UByte,
        operands: UIntArray,
        resultType: UInt,
    ): Int {
        val operandsOffset = if (operands.isEmpty()) 0 else Expression.createOperandsVector(builder, operands)
        val resultLocalValue = (e.node as? ChirExpression)?.resultLocalValue
        val resultLocalValueId = resultLocalValue?.let(ctx::operandIdOf) ?: 0u
        return Expression.createExpression(
            builder,
            0,
            kind,
            e.id,
            operandsOffset,
            0,
            ctx.valueIdOf(e.parentBlockSemanticId),
            resultLocalValueId,
            resultType,
        )
    }

    /**
     * 将一元操作符映射为 FlatBuffers 表达式 kind。
     */
    private fun encodeUnaryExprKind(operator: ChirUnaryOperator): UByte = when (operator) {
        ChirUnaryOperator.INT_NEG,
        ChirUnaryOperator.FLOAT_NEG,
        -> CHIRExprKind.NEG
        ChirUnaryOperator.BIT_NOT -> CHIRExprKind.BITNOT
        ChirUnaryOperator.LOGICAL_NOT -> CHIRExprKind.NOT
        ChirUnaryOperator.IDENTITY -> CHIRExprKind.DEBUGEXPR
    }

    /**
     * 将二元操作符映射为 FlatBuffers 表达式 kind。
     */
    private fun encodeBinaryExprKind(operator: ChirBinaryOperator): UByte = when (operator) {
        ChirBinaryOperator.ADD -> CHIRExprKind.ADD
        ChirBinaryOperator.SUB -> CHIRExprKind.SUB
        ChirBinaryOperator.MUL -> CHIRExprKind.MUL
        ChirBinaryOperator.POWER -> CHIRExprKind.EXP
        ChirBinaryOperator.SIGNED_DIV,
        ChirBinaryOperator.UNSIGNED_DIV,
        -> CHIRExprKind.DIV
        ChirBinaryOperator.SIGNED_REM,
        ChirBinaryOperator.UNSIGNED_REM,
        -> CHIRExprKind.MOD
        ChirBinaryOperator.BIT_AND -> CHIRExprKind.BITAND
        ChirBinaryOperator.BIT_OR -> CHIRExprKind.BITOR
        ChirBinaryOperator.BIT_XOR -> CHIRExprKind.BITXOR
        ChirBinaryOperator.SHIFT_LEFT -> CHIRExprKind.LSHIFT
        ChirBinaryOperator.SIGNED_SHIFT_RIGHT,
        ChirBinaryOperator.UNSIGNED_SHIFT_RIGHT,
        -> CHIRExprKind.RSHIFT
        ChirBinaryOperator.EQUAL,
        ChirBinaryOperator.FLOAT_EQUAL,
        -> CHIRExprKind.EQUAL
        ChirBinaryOperator.NOT_EQUAL,
        ChirBinaryOperator.FLOAT_NOT_EQUAL,
        -> CHIRExprKind.NOTEQUAL
        ChirBinaryOperator.SIGNED_LESS,
        ChirBinaryOperator.UNSIGNED_LESS,
        ChirBinaryOperator.FLOAT_LESS,
        -> CHIRExprKind.LT
        ChirBinaryOperator.SIGNED_LESS_OR_EQUAL,
        ChirBinaryOperator.UNSIGNED_LESS_OR_EQUAL,
        ChirBinaryOperator.FLOAT_LESS_OR_EQUAL,
        -> CHIRExprKind.LE
        ChirBinaryOperator.SIGNED_GREATER,
        ChirBinaryOperator.UNSIGNED_GREATER,
        ChirBinaryOperator.FLOAT_GREATER,
        -> CHIRExprKind.GT
        ChirBinaryOperator.SIGNED_GREATER_OR_EQUAL,
        ChirBinaryOperator.UNSIGNED_GREATER_OR_EQUAL,
        ChirBinaryOperator.FLOAT_GREATER_OR_EQUAL,
        -> CHIRExprKind.GE
    }

    /**
     * 将内存操作映射为 FlatBuffers 表达式 kind。
     */
    private fun encodeMemoryExprKind(operation: ChirMemoryOperation): UByte = when (operation) {
        ChirMemoryOperation.LOAD -> CHIRExprKind.LOAD
        ChirMemoryOperation.STORE -> CHIRExprKind.STORE
        ChirMemoryOperation.ALLOCA -> CHIRExprKind.ALLOCATE
        ChirMemoryOperation.GET_ELEMENT_PTR,
        ChirMemoryOperation.GET_ELEMENT_PTR_INBOUNDS,
        -> CHIRExprKind.GET_ELEMENT_REF
        ChirMemoryOperation.GET_ELEMENT_BY_NAME -> CHIRExprKind.GET_ELEMENT_BY_NAME
        ChirMemoryOperation.STORE_ELEMENT_BY_NAME -> CHIRExprKind.STORE_ELEMENT_BY_NAME
    }

    /**
     * 将其他表达式操作映射为 FlatBuffers 表达式 kind。
     */
    private fun encodeOtherExprKind(operation: ChirOtherOperation): UByte = when (operation) {
        ChirOtherOperation.SELECT -> CHIRExprKind.IF
        ChirOtherOperation.PHI -> CHIRExprKind.MODEL_PHI
        ChirOtherOperation.RAW_ARRAY_ALLOCATE -> CHIRExprKind.RAW_ARRAY_ALLOCATE
        ChirOtherOperation.RAW_ARRAY_LITERAL_INIT -> CHIRExprKind.RAW_ARRAY_LITERAL_INIT
        ChirOtherOperation.RAW_ARRAY_INIT_BY_VALUE -> CHIRExprKind.RAW_ARRAY_INIT_BY_VALUE
        ChirOtherOperation.BITCAST,
        ChirOtherOperation.PTRTOINT,
        ChirOtherOperation.INTTOPTR,
        ChirOtherOperation.TRUNC,
        ChirOtherOperation.ZEXT,
        ChirOtherOperation.SEXT,
        ChirOtherOperation.FPTRUNC,
        ChirOtherOperation.FPEXT,
        ChirOtherOperation.SITOFP,
        ChirOtherOperation.UITOFP,
        ChirOtherOperation.FPTOSI,
        ChirOtherOperation.FPTOUI,
        ChirOtherOperation.CANGJIE_TYPE_CAST_NA,
        ChirOtherOperation.CANGJIE_TYPE_CAST_CHECKED,
        ChirOtherOperation.CANGJIE_TYPE_CAST_WRAPPING,
        ChirOtherOperation.CANGJIE_TYPE_CAST_THROWING,
        ChirOtherOperation.CANGJIE_TYPE_CAST_SATURATING,
        -> CHIRExprKind.TYPECAST
        else -> CHIRExprKind.DEBUGEXPR
    }

    /** 算术和类型转换表达式共用官方 CHIR 溢出策略编码。 */
    private fun encodeOverflowStrategy(strategy: ChirOverflowStrategy): UByte = when (strategy) {
        ChirOverflowStrategy.NOT_APPLICABLE -> OverflowStrategy.NA
        ChirOverflowStrategy.CHECKED -> OverflowStrategy.CHECKED
        ChirOverflowStrategy.WRAPPING -> OverflowStrategy.WRAPPING
        ChirOverflowStrategy.THROWING -> OverflowStrategy.THROWING
        ChirOverflowStrategy.SATURATING -> OverflowStrategy.SATURATING
    }

    private fun decodeOverflowStrategy(strategy: UByte): ChirOverflowStrategy = when (strategy) {
        OverflowStrategy.NA -> ChirOverflowStrategy.NOT_APPLICABLE
        OverflowStrategy.CHECKED -> ChirOverflowStrategy.CHECKED
        OverflowStrategy.WRAPPING -> ChirOverflowStrategy.WRAPPING
        OverflowStrategy.THROWING -> ChirOverflowStrategy.THROWING
        OverflowStrategy.SATURATING -> ChirOverflowStrategy.SATURATING
        else -> throw ChirSerializationException("unknown typecast overflow strategy $strategy")
    }

    private fun ChirTypeRef.typeOrNull(): ChirType? = (this as? ChirResolvedTypeRef)?.type

    /** 将仓内类型化 intrinsic 种类映射到当前 CHIR schema。 */
    private fun encodeIntrinsicKind(kind: ChirIntrinsicKind): UShort {
        if (kind.schemaCode > IntrinsicKind.EXCLUSIVE_SCOPE) {
            throw ChirSerializationException("unsupported intrinsic kind ${kind.schemaCode}")
        }
        return kind.schemaCode
    }

    /** 将当前 CHIR schema 的 intrinsic 种类恢复为仓内类型化模型。 */
    private fun decodeIntrinsicKind(kind: UShort): ChirIntrinsicKind {
        if (kind > IntrinsicKind.EXCLUSIVE_SCOPE) {
            throw ChirSerializationException("unsupported intrinsic kind $kind")
        }
        return ChirIntrinsicKind(kind)
    }

    /**
     * 从 FlatBuffers 根节点解码值表，并建立函数、参数和基本块索引。
     */
    private fun decodeValues(root: CHIRPackage, typeById: Map<UInt, ChirTypeRef>, constants: Map<UInt, ChirTypedConstant>): DecodedValues {
        val out = DecodedValues()
        val parameterOwners = mutableMapOf<UInt, UInt>()
        fun typeOf(id: UInt) = typeById[id]
            ?: throw ChirSerializationException("damaged payload: value references unknown type $id")
        for (i in 0 until root.valuesLength) {
            when (root.valuesType(i)) {
                ValueElem.ModelConstantValue -> {
                    val record = root.values(ModelConstantValue(), i) as? ModelConstantValue
                        ?: throw ChirSerializationException("missing constant value")
                    val value = ChirModelConstantCodec.decodeValue(record, typeById, constants)
                    val id = record.base!!.valueId
                    if (id == 0u || out.values.put(id, value) != null) throw ChirSerializationException("invalid or duplicate constant value id")
                }
                ValueElem.Parameter -> root.values(Parameter(), i)?.let { t ->
                    val b = (t as Parameter).base
                        ?: throw ChirSerializationException("damaged payload: parameter value #$i has no base")
                    val parts = valueIdentifierParts(
                        b.identifier ?: throw ChirSerializationException("damaged payload: parameter value ${b.valueId} has no identifier"),
                    )
                    parameterOwners[b.valueId] = t.ownedFunc
                    out.parameters[b.valueId] = DecodedParam(ChirSemanticId(parts[0]), parts.getOrElse(1) { parts[0] }, typeOf(b.type), (b.attributes and 1uL) == 1uL)

                }
                ValueElem.Func -> root.values(Func(), i)?.let { t ->
                    val f = t as Func
                    val b = f.base
                        ?: throw ChirSerializationException("damaged payload: function value #$i has no base")
                    val semanticId = f.srcCodeIdentifier
                        ?: throw ChirSerializationException("damaged payload: function value ${b.valueId} has no semantic id")
                    val name = b.identifier
                        ?: throw ChirSerializationException("damaged payload: function value ${b.valueId} has no name")
                    val moduleSemanticId = f.parentName
                        ?: throw ChirSerializationException("damaged payload: function value ${b.valueId} has no module id")
                    val moduleName = f.packageName
                        ?: throw ChirSerializationException("damaged payload: function value ${b.valueId} has no module name")
                    out.functionSemanticByValueId[b.valueId] = ChirSemanticId(semanticId)
                    out.functions += DecodedFunc(
                        valueId = b.valueId,
                        semanticId = ChirSemanticId(semanticId),
                        name = name,
                        returnType = typeOf(b.type),
                        moduleSemanticId = ChirSemanticId(moduleSemanticId),
                        moduleName = moduleName,
                        paramValueIds = List(f.paramsLength) { f.params(it) },
                        entryBlockValueId = f.body,
                        genericTypeParameters = List(f.genericTypeParamsLength) { index -> typeOf(f.genericTypeParams(index)) },
                        isStatic = b.attributes and OfficialChirV113Attribute.STATIC.mask != 0uL,
                    )
                }
                ValueElem.Block -> root.values(Block(), i)?.let { t ->
                    val b = t as Block
                    val base = b.base
                        ?: throw ChirSerializationException("damaged payload: block value #$i has no base")
                    val blockType = typeOf(base.type)
                    if (blockType != unitType) {
                        throw ChirSerializationException("damaged payload: block value ${base.valueId} has non-Unit type ${blockType.renderName}")
                    }
                    val parts = valueIdentifierParts(
                        base.identifier ?: throw ChirSerializationException("damaged payload: block value ${base.valueId} has no identifier"),
                    )
                    val sid = ChirSemanticId(parts[0])
                    out.blocks[base.valueId] = DecodedBlock(sid, parts.getOrElse(1) { "block" }, b.parentGroup, List(b.exprsLength) { b.exprs(it) })
                    out.blockSemanticByValueId[base.valueId] = sid
                }
                ValueElem.ModelReferenceValue -> {
                    val record = root.values(ModelReferenceValue(), i) as? ModelReferenceValue
                        ?: throw ChirSerializationException("missing reference value")
                    val value = ChirModelReferenceCodec.decode(record, typeById)
                    val id = record.base!!.valueId
                    if (id == 0u || out.values.put(id, value) != null) throw ChirSerializationException("invalid or duplicate reference value id")
                }
                else -> throw ChirSerializationException("unsupported value tag ${root.valuesType(i)}")
            }
        }
        for (ownerId in parameterOwners.values) {
            if (ownerId !in out.functionSemanticByValueId) throw ChirSerializationException("unknown parameter owner")
        }
        return out
    }

    /**
     * 从 FlatBuffers 根节点解码表达式和终结指令表。
     */
    private fun decodeExpressions(
        root: CHIRPackage,
        typeById: Map<UInt, ChirTypeRef>,
        values: DecodedValues,
        exprMetadata: Map<UInt, DecodedExprMetadata>,
    ): Map<UInt, Any> {
        val out = linkedMapOf<UInt, Any>()
        fun typeOf(id: UInt) = typeById[id]
            ?: throw ChirSerializationException("damaged payload: expression references unknown type $id")
        fun operands(base: Expression) = List(base.operandsLength) { index ->
            val valueId = base.operands(index)
            values.values[valueId]
                ?: throw ChirSerializationException("damaged payload: expression ${base.expressionId} references unknown value $valueId")
        }
        fun resultLocalValue(base: Expression): ChirLocalValue? {
            val valueId = base.resultLocalVar.takeIf { it != 0u } ?: return null
            return values.values[valueId] as? ChirLocalValue
                ?: throw ChirSerializationException(
                    "damaged payload: expression ${base.expressionId} references non-local result value $valueId",
                )
        }
        fun exprSid(id: UInt) = ChirSemanticId(exprMetadata[id]?.semanticId ?: "expr:$id")
        fun termSid(id: UInt) = ChirSemanticId(exprMetadata[id]?.semanticId ?: "term:$id")
        fun operationOf(id: UInt) = exprMetadata[id]?.operation
        for (i in 0 until root.exprsLength) {
            when (root.exprsType(i)) {
                ExpressionElem.ModelPhi -> {
                    val record = root.exprs(ModelPhi(), i) as? ModelPhi
                        ?: throw ChirSerializationException("missing PHI record")
                    val base = record.base ?: throw ChirSerializationException("missing PHI base")
                    if (base.kind != CHIRExprKind.MODEL_PHI || base.resultTy == 0u ||
                        base.operandsLength == 0 || record.predecessorsLength != base.operandsLength
                    ) throw ChirSerializationException("invalid PHI record")
                    val predecessors = List(record.predecessorsLength) { index ->
                        values.blockSemanticByValueId[record.predecessors(index)]
                            ?: throw ChirSerializationException("PHI references unknown predecessor block")
                    }
                    if (predecessors.distinct().size != predecessors.size) {
                        throw ChirSerializationException("duplicate PHI predecessor")
                    }
                    val incoming = operands(base).zip(predecessors).map { (value, predecessor) ->
                        value.withAttributes(value.attributes + ChirStringAttribute("pred", predecessor.value))
                    }
                    out[base.expressionId] = ChirOtherExpression(
                        exprSid(base.expressionId), ChirOtherOperation.PHI.canonicalName, incoming, typeOf(base.resultTy),
                        resultLocalValue = resultLocalValue(base),
                    )
                }
                ExpressionElem.ModelGlobalInitialize -> {
                    val record = root.exprs(ModelGlobalInitialize(), i) as? ModelGlobalInitialize
                        ?: throw ChirSerializationException("missing global initializer record")
                    val base = record.base ?: throw ChirSerializationException("missing global initializer base")
                    val target = record.target?.takeIf { it.isNotBlank() }
                        ?: throw ChirSerializationException("missing global initializer target")
                    if (base.kind != CHIRExprKind.MODEL_GLOBAL_INITIALIZE || base.resultTy != 0u || base.operandsLength != 1) {
                        throw ChirSerializationException("invalid global initializer record")
                    }
                    out[base.expressionId] = ChirGlobalInitializeExpression(exprSid(base.expressionId), ChirSemanticId(target), operands(base).single())
                }
                ExpressionElem.ModelObjectAllocate -> {
                    val record = root.exprs(ModelObjectAllocate(), i) as? ModelObjectAllocate
                        ?: throw ChirSerializationException("missing object allocation record")
                    val base = record.base ?: throw ChirSerializationException("missing object allocation base")
                    val target = record.allocatedType?.takeIf { it.isNotBlank() }
                        ?: throw ChirSerializationException("missing allocated type identity")
                    if (base.kind != CHIRExprKind.MODEL_OBJECT_ALLOCATE || base.resultTy != 0u ||
                        base.operandsLength != 0 || record.instanceType == 0u
                    ) throw ChirSerializationException("invalid object allocation record")
                    out[base.expressionId] = ChirObjectAllocateExpression(
                        exprSid(base.expressionId), ChirSemanticId(target), typeOf(record.instanceType),
                    )
                }
                ExpressionElem.ModelObjectConstruct -> {
                    val record = root.exprs(ModelObjectConstruct(), i) as? ModelObjectConstruct
                        ?: throw ChirSerializationException("missing object construction record")
                    val base = record.base ?: throw ChirSerializationException("missing object construction base")
                    val allocation = record.allocation?.takeIf { it.isNotBlank() }
                        ?: throw ChirSerializationException("missing allocation identity")
                    val constructor = record.constructor?.takeIf { it.isNotBlank() }
                        ?: throw ChirSerializationException("missing constructor identity")
                    if (base.kind != CHIRExprKind.MODEL_OBJECT_CONSTRUCT || base.resultTy == 0u) {
                        throw ChirSerializationException("invalid object construction record")
                    }
                    out[base.expressionId] = ChirObjectConstructExpression(
                        exprSid(base.expressionId), ChirSemanticId(allocation), ChirSemanticId(constructor),
                        operands(base), typeOf(base.resultTy),
                    )
                }
                ExpressionElem.ModelSuperConstructorCall -> {
                    val record = root.exprs(ModelSuperConstructorCall(), i) as? ModelSuperConstructorCall
                        ?: throw ChirSerializationException("missing superclass constructor record")
                    val base = record.base ?: throw ChirSerializationException("missing superclass constructor base")
                    val target = record.constructor?.takeIf { it.isNotBlank() }
                        ?: throw ChirSerializationException("missing superclass constructor target")
                    if (base.kind != CHIRExprKind.MODEL_SUPER_CONSTRUCTOR_CALL || base.resultTy != 0u) {
                        throw ChirSerializationException("invalid superclass constructor record")
                    }
                    out[base.expressionId] = ChirSuperConstructorCallExpression(
                        exprSid(base.expressionId), ChirSemanticId(target), operands(base),
                    )
                }
                ExpressionElem.ModelThisConstructorCall -> {
                    val record = root.exprs(ModelThisConstructorCall(), i) as? ModelThisConstructorCall
                        ?: throw ChirSerializationException("missing constructor delegation record")
                    val base = record.base ?: throw ChirSerializationException("missing constructor delegation base")
                    val target = record.constructor?.takeIf { it.isNotBlank() }
                        ?: throw ChirSerializationException("missing constructor delegation target")
                    if (base.kind != CHIRExprKind.MODEL_THIS_CONSTRUCTOR_CALL || base.resultTy != 0u) {
                        throw ChirSerializationException("invalid constructor delegation record")
                    }
                    out[base.expressionId] = ChirThisConstructorCallExpression(
                        exprSid(base.expressionId), ChirSemanticId(target), operands(base),
                    )
                }
                ExpressionElem.ModelInstanceInitialize -> {
                    val record = root.exprs(ModelInstanceInitialize(), i) as? ModelInstanceInitialize
                        ?: throw ChirSerializationException("missing instance initializer record")
                    val base = record.base ?: throw ChirSerializationException("missing instance initializer base")
                    val target = record.target?.takeIf { it.isNotBlank() }
                        ?: throw ChirSerializationException("missing instance initializer target")
                    if (base.kind != CHIRExprKind.MODEL_INSTANCE_INITIALIZE || base.resultTy != 0u || base.operandsLength != 1) {
                        throw ChirSerializationException("invalid instance initializer record")
                    }
                    out[base.expressionId] = ChirInstanceInitializeExpression(
                        exprSid(base.expressionId), ChirSemanticId(target), operands(base).single(),
                    )
                }
                ExpressionElem.UnaryExpression -> root.exprs(UnaryExpression(), i)?.let { t ->
                    val base = (t as UnaryExpression).base ?: return@let
                    val ops = operands(base)
                    if (ops.isNotEmpty()) {
                        val operation = operationOf(base.expressionId) ?: decodeUnaryExprKind(base.kind, ops[0].type)
                        out[base.expressionId] = ChirUnaryExpression(
                            exprSid(base.expressionId),
                            operation,
                            ops[0],
                            typeOf(base.resultTy),
                            resultLocalValue = resultLocalValue(base),
                            overflowStrategy = decodeOverflowStrategy((t as UnaryExpression).overflowStrategy),
                        )
                    }
                }
                ExpressionElem.BinaryExpression -> root.exprs(BinaryExpression(), i)?.let { t ->
                    val base = (t as BinaryExpression).base ?: return@let
                    val ops = operands(base)
                    if (ops.size >= 2) {
                        val operation = operationOf(base.expressionId) ?: decodeBinaryExprKind(base.kind, typeOf(base.resultTy))
                        out[base.expressionId] = ChirBinaryExpression(
                            exprSid(base.expressionId),
                            operation,
                            ops[0],
                            ops[1],
                            typeOf(base.resultTy),
                            resultLocalValue = resultLocalValue(base),
                            overflowStrategy = decodeOverflowStrategy((t as BinaryExpression).overflowStrategy),
                        )
                    }
                }
                ExpressionElem.Constant -> root.exprs(Constant(), i)?.let { t ->
                    val base = (t as Constant).base ?: return@let
                    val constant = operands(base).singleOrNull() as? ChirConstantValue
                        ?: throw ChirSerializationException(
                            "damaged payload: constant expression ${base.expressionId} must have one literal operand",
                        )
                    val resultType = typeOf(base.resultTy)
                    val resultLocal = resultLocalValue(base)
                        ?: throw ChirSerializationException(
                            "damaged payload: constant expression ${base.expressionId} has no result local",
                        )
                    if (!ChirTypeRelations.isOfficialChirTypeCompatible(resultType, constant.type) &&
                        constant.literal != "null"
                    ) {
                        throw ChirSerializationException(
                            "damaged payload: constant expression ${base.expressionId} result type differs from its literal",
                        )
                    }
                    out[base.expressionId] = ChirConstantExpression(
                        semanticId = exprSid(base.expressionId),
                        value = constant,
                        resultType = resultType,
                        resultLocalValue = resultLocal,
                    )
                }
                ExpressionElem.Load -> root.exprs(Load(), i)?.let { t ->
                    val base = (t as Load).base ?: return@let
                    val ops = operands(base)
                    if (ops.isNotEmpty()) {
                        out[base.expressionId] = ChirMemoryExpression(
                            exprSid(base.expressionId),
                            operationOf(base.expressionId) ?: ChirMemoryOperation.LOAD.canonicalName,
                            ops[0],
                            null,
                            typeOf(base.resultTy),
                            resultLocalValue = resultLocalValue(base),
                        )
                    }
                }
                ExpressionElem.Store -> root.exprs(Store(), i)?.let { t ->
                    val base = (t as Store).base ?: return@let
                    val ops = operands(base)
                    if (ops.size >= 2) {
                        out[base.expressionId] = ChirMemoryExpression(
                            exprSid(base.expressionId),
                            operationOf(base.expressionId) ?: ChirMemoryOperation.STORE.canonicalName,
                            ops[0],
                            ops[1],
                            base.resultTy.takeIf { it != 0u }?.let(::typeOf),
                            resultLocalValue = resultLocalValue(base),
                        )
                    }
                }
                ExpressionElem.Allocate -> root.exprs(Allocate(), i)?.let { t ->
                    val base = (t as Allocate).base ?: return@let
                    val ops = operands(base)
                    if (ops.isNotEmpty()) {
                        out[base.expressionId] = ChirMemoryExpression(
                            exprSid(base.expressionId),
                            operationOf(base.expressionId) ?: ChirMemoryOperation.ALLOCA.canonicalName,
                            ops[0],
                            null,
                            typeOf(base.resultTy),
                            resultLocalValue = resultLocalValue(base),
                        )
                    }
                }
                ExpressionElem.GetElementRef -> root.exprs(GetElementRef(), i)?.let { t ->
                    val base = (t as GetElementRef).base ?: return@let
                    val ops = operands(base)
                    if (ops.isNotEmpty()) {
                        out[base.expressionId] = ChirMemoryExpression(
                            exprSid(base.expressionId),
                            operationOf(base.expressionId) ?: ChirMemoryOperation.GET_ELEMENT_PTR.canonicalName,
                            ops[0],
                            ops.getOrNull(1),
                            typeOf(base.resultTy),
                            resultLocalValue = resultLocalValue(base),
                        )
                    }
                }
                ExpressionElem.GetElementByName -> root.exprs(GetElementByName(), i)?.let { t ->
                    val element = t as GetElementByName
                    val base = element.base ?: return@let
                    val ops = operands(base)
                    if (ops.size == 1) {
                        out[base.expressionId] = ChirMemoryExpression(
                            semanticId = exprSid(base.expressionId),
                            operation = operationOf(base.expressionId) ?: ChirMemoryOperation.GET_ELEMENT_BY_NAME.canonicalName,
                            address = ops.single(),
                            resultType = typeOf(base.resultTy),
                            resultLocalValue = resultLocalValue(base),
                            memberNames = List(element.namesLength) { index ->
                                element.names(index)
                                    ?: throw ChirSerializationException("damaged payload: get-element-by-name expression ${base.expressionId} has a missing member name")
                            },
                        )
                    }
                }
                ExpressionElem.StoreElementByName -> root.exprs(StoreElementByName(), i)?.let { t ->
                    val element = t as StoreElementByName
                    val base = element.base ?: return@let
                    val ops = operands(base)
                    if (ops.size == 2) {
                        out[base.expressionId] = ChirMemoryExpression(
                            semanticId = exprSid(base.expressionId),
                            operation = operationOf(base.expressionId) ?: ChirMemoryOperation.STORE_ELEMENT_BY_NAME.canonicalName,
                            address = ops[1],
                            value = ops[0],
                            resultType = typeOf(base.resultTy),
                            resultLocalValue = resultLocalValue(base),
                            memberNames = List(element.namesLength) { index ->
                                element.names(index)
                                    ?: throw ChirSerializationException("damaged payload: store-element-by-name expression ${base.expressionId} has a missing member name")
                            },
                        )
                    }
                }
                ExpressionElem.Apply -> root.exprs(Apply(), i)?.let { t ->
                    val base = (t as Apply).base ?: return@let
                    val ops = operands(base)
                    if (ops.isNotEmpty()) {
                        val instantiatedTypeArguments = (0 until t.instantiatedTypeArgsLength)
                            .map { index -> typeOf(t.instantiatedTypeArgs(index)) }
                        val thisType = t.thisType.takeIf { it != 0u }?.let(::typeOf)
                        out[base.expressionId] = ChirCallExpression(
                            exprSid(base.expressionId),
                            ops[0],
                            ops.drop(1),
                            typeOf(base.resultTy),
                            isSuperCall = t.isSuperCall,
                            instantiatedTypeArguments = instantiatedTypeArguments,
                            thisType = thisType,
                            resultLocalValue = resultLocalValue(base),
                        )
                    }
                }
                ExpressionElem.Invoke -> root.exprs(Invoke(), i)?.let { t ->
                    val invoke = t as Invoke
                    val base = invoke.base ?: return@let
                    if (base.kind != CHIRExprKind.INVOKE) {
                        throw ChirSerializationException("invoke expression ${base.expressionId} has kind ${base.kind}")
                    }
                    val ops = operands(base)
                    if (ops.isEmpty()) {
                        throw ChirSerializationException("invoke expression ${base.expressionId} has no callee operand")
                    }
                    val methodContext = invoke.virMethodCtx
                        ?: throw ChirSerializationException("invoke expression ${base.expressionId} has no virtual method context")
                    val sourceCodeIdentifier = methodContext.srcCodeIdentifier
                        ?.takeIf(String::isNotBlank)
                        ?: throw ChirSerializationException("invoke expression ${base.expressionId} has no source code identifier")
                    val originalFunctionType = ((typeOf(methodContext.originalFuncType) as? ChirResolvedTypeRef)?.type as? ChirFunctionType)
                        ?: throw ChirSerializationException("invoke expression ${base.expressionId} has no original function type")
                    val genericTypeParameters = List(methodContext.genericTypeParamsLength) { index ->
                        val type = typeOf(methodContext.genericTypeParams(index))
                        if ((type as? ChirResolvedTypeRef)?.type !is ChirGenericType) {
                            throw ChirSerializationException(
                                "invoke expression ${base.expressionId} generic type parameter #$index is not generic",
                            )
                        }
                        type
                    }
                    val instantiatedTypeArguments = (0 until invoke.instantiatedTypeArgsLength)
                        .map { index -> typeOf(invoke.instantiatedTypeArgs(index)) }
                    val thisType = invoke.thisType.takeIf { it != 0u }?.let(::typeOf)
                    val virtualMethodContext = ChirVirtualMethodContext(
                        sourceCodeIdentifier = sourceCodeIdentifier,
                        originalFunctionType = originalFunctionType,
                        genericTypeParameters = genericTypeParameters,
                    )
                    out[base.expressionId] = ChirCallExpression(
                        semanticId = exprSid(base.expressionId),
                        callee = ChirImportedFunctionValue(
                            semanticId = ChirSemanticId("${exprSid(base.expressionId).value}:virtual-target"),
                            type = ChirResolvedTypeRef(originalFunctionType),
                            name = sourceCodeIdentifier,
                        ),
                        arguments = ops.drop(1),
                        resultType = typeOf(base.resultTy),
                        isSuperCall = false,
                        instantiatedTypeArguments = instantiatedTypeArguments,
                        thisType = thisType,
                        virtualMethodContext = virtualMethodContext,
                        dispatchReceiver = ops[0],
                        resultLocalValue = resultLocalValue(base),
                    )
                }
                ExpressionElem.RawArrayAllocate -> root.exprs(RawArrayAllocate(), i)?.let { t ->
                    val allocation = t as RawArrayAllocate
                    val base = allocation.base
                        ?: throw ChirSerializationException("raw array allocation expression #$i has no base")
                    if (base.kind != CHIRExprKind.RAW_ARRAY_ALLOCATE) {
                        throw ChirSerializationException("raw array allocation expression ${base.expressionId} has kind ${base.kind}")
                    }
                    val ops = operands(base)
                    if (ops.size != 1 || base.resultTy == 0u) {
                        throw ChirSerializationException("raw array allocation expression ${base.expressionId} has invalid operands or result type")
                    }
                    val resultType = typeOf(base.resultTy)
                    val arrayType = when (val type = resultType.typeOrNull()) {
                        is ChirRawArrayType -> type
                        is ChirRefType -> type.referencedType.typeOrNull() as? ChirRawArrayType
                        else -> null
                    } ?: throw ChirSerializationException(
                        "raw array allocation expression ${base.expressionId} does not produce a raw array",
                    )
                    val elementType = typeOf(allocation.elementType)
                    if (!ChirTypeRelations.areEquivalent(arrayType.elementType, elementType)) {
                        throw ChirSerializationException(
                            "raw array allocation expression ${base.expressionId} element type disagrees with its result type",
                        )
                    }
                    out[base.expressionId] = ChirOtherExpression(
                        semanticId = exprSid(base.expressionId),
                        operation = operationOf(base.expressionId) ?: ChirOtherOperation.RAW_ARRAY_ALLOCATE.canonicalName,
                        operands = ops,
                        resultType = resultType,
                        resultLocalValue = resultLocalValue(base),
                    )
                }
                ExpressionElem.RawArrayLiteralInit -> root.exprs(RawArrayLiteralInit(), i)?.let { t ->
                    val initialization = t as RawArrayLiteralInit
                    val base = initialization.base
                        ?: throw ChirSerializationException("raw array literal init expression #$i has no base")
                    if (base.kind != CHIRExprKind.RAW_ARRAY_LITERAL_INIT) {
                        throw ChirSerializationException("raw array literal init expression ${base.expressionId} has kind ${base.kind}")
                    }
                    val resultType = base.resultTy.takeIf { it != 0u }?.let(::typeOf)
                    out[base.expressionId] = ChirOtherExpression(
                        semanticId = exprSid(base.expressionId),
                        operation = operationOf(base.expressionId) ?: ChirOtherOperation.RAW_ARRAY_LITERAL_INIT.canonicalName,
                        operands = operands(base),
                        resultType = resultType,
                        resultLocalValue = resultLocalValue(base),
                    )
                }
                ExpressionElem.RawArrayInitByValue -> root.exprs(RawArrayInitByValue(), i)?.let { t ->
                    val initialization = t as RawArrayInitByValue
                    val base = initialization.base
                        ?: throw ChirSerializationException("raw array init by value expression #$i has no base")
                    if (base.kind != CHIRExprKind.RAW_ARRAY_INIT_BY_VALUE) {
                        throw ChirSerializationException("raw array init by value expression ${base.expressionId} has kind ${base.kind}")
                    }
                    val resultType = base.resultTy.takeIf { it != 0u }?.let(::typeOf)
                    out[base.expressionId] = ChirOtherExpression(
                        semanticId = exprSid(base.expressionId),
                        operation = operationOf(base.expressionId) ?: ChirOtherOperation.RAW_ARRAY_INIT_BY_VALUE.canonicalName,
                        operands = operands(base),
                        resultType = resultType,
                        resultLocalValue = resultLocalValue(base),
                    )
                }
                ExpressionElem.Intrinsic -> root.exprs(Intrinsic(), i)?.let { t ->
                    val intrinsic = t as Intrinsic
                    val base = intrinsic.base
                        ?: throw ChirSerializationException("intrinsic expression #$i has no base")
                    if (base.kind != CHIRExprKind.INTRINSIC) {
                        throw ChirSerializationException("intrinsic expression ${base.expressionId} has kind ${base.kind}")
                    }
                    val operation = decodeIntrinsicKind(intrinsic.intrinsicKind)
                    val resultType = base.resultTy.takeIf { it != 0u }?.let(::typeOf)
                    val typeArguments = List(intrinsic.instantiatedTypeArgsLength) { index ->
                        typeOf(intrinsic.instantiatedTypeArgs(index))
                    }
                    out[base.expressionId] = ChirOtherExpression(
                        semanticId = exprSid(base.expressionId),
                        operation = operation.canonicalName,
                        operands = operands(base),
                        resultType = resultType,
                        resultLocalValue = resultLocalValue(base),
                        intrinsicKind = operation,
                        intrinsicTypeArguments = typeArguments,
                    )
                }
                ExpressionElem.Tuple -> root.exprs(Tuple(), i)?.let { t ->
                    val base = (t as Tuple).base ?: return@let
                    if (base.kind != CHIRExprKind.TUPLE) {
                        throw ChirSerializationException("tuple expression ${base.expressionId} has kind ${base.kind}")
                    }
                    if (base.resultTy == 0u) {
                        throw ChirSerializationException("tuple expression ${base.expressionId} has no result type")
                    }
                    out[base.expressionId] = ChirTupleExpression(
                        semanticId = exprSid(base.expressionId),
                        elements = operands(base),
                        resultType = typeOf(base.resultTy),
                        resultLocalValue = resultLocalValue(base),
                    )
                }
                ExpressionElem.Field -> root.exprs(Field(), i)?.let { t ->
                    val field = t as Field
                    val base = field.base ?: return@let
                    if (base.kind != CHIRExprKind.FIELD) {
                        throw ChirSerializationException("field expression ${base.expressionId} has kind ${base.kind}")
                    }
                    if (base.resultTy == 0u) {
                        throw ChirSerializationException("field expression ${base.expressionId} has no result type")
                    }
                    val operands = operands(base)
                    if (operands.size != 1) {
                        throw ChirSerializationException("field expression ${base.expressionId} must have one base operand")
                    }
                    out[base.expressionId] = ChirFieldExpression(
                        semanticId = exprSid(base.expressionId),
                        base = operands.single(),
                        path = List(field.pathLength) { index -> field.path(index) },
                        resultType = typeOf(base.resultTy),
                        resultLocalValue = resultLocalValue(base),
                    )
                }
                ExpressionElem.TypeCast -> root.exprs(TypeCast(), i)?.let { t ->
                    val base = (t as TypeCast).base ?: return@let
                    val ops = operands(base)
                    val operation = operationOf(base.expressionId)
                        ?: throw ChirSerializationException("typecast expression ${base.expressionId} is missing operation metadata")
                    val operationKind = ChirOtherOperation.parse(operation)
                        ?: throw ChirSerializationException("typecast expression ${base.expressionId} has unknown operation '$operation'")
                    val wireStrategy = decodeOverflowStrategy((t as TypeCast).overflowStrategy)
                    if (operationKind.typeCastOverflowStrategy != null &&
                        operationKind.typeCastOverflowStrategy != wireStrategy
                    ) {
                        throw ChirSerializationException(
                            "typecast expression ${base.expressionId} has strategy $wireStrategy, " +
                                "but operation ${operationKind.canonicalName} encodes ${operationKind.typeCastOverflowStrategy}",
                        )
                    }
                    if (operationKind.typeCastOverflowStrategy == null &&
                        operationKind.family == ChirOtherOperationFamily.LLVM_CAST &&
                        wireStrategy != ChirOverflowStrategy.NOT_APPLICABLE
                    ) {
                        throw ChirSerializationException(
                            "lowered LLVM cast ${operationKind.canonicalName} has an unexpected overflow strategy $wireStrategy",
                        )
                    }
                    out[base.expressionId] = ChirOtherExpression(
                        exprSid(base.expressionId),
                        operation,
                        ops,
                        typeOf(base.resultTy),
                        resultLocalValue = resultLocalValue(base),
                    )
                }
                ExpressionElem.GoTo -> root.exprs(GoTo(), i)?.let { t ->
                    val term = (t as GoTo).base ?: return@let
                    if (term.successorsLength != 1) {
                        throw ChirSerializationException("goto terminator ${term.base?.expressionId} must have exactly one successor")
                    }
                    val target = values.blockSemanticByValueId[term.successors(0)]
                        ?: throw ChirSerializationException("goto terminator references unknown block value ${term.successors(0)}")
                    out[term.base?.expressionId ?: 0u] = ChirBranchTerminator(termSid(term.base?.expressionId ?: 0u), target)
                }
                ExpressionElem.Branch -> root.exprs(Branch(), i)?.let { t ->
                    val term = (t as Branch).base ?: return@let
                    val base = term.base ?: return@let
                    val ops = operands(base)
                    if (term.successorsLength != 2 || ops.isEmpty()) {
                        throw ChirSerializationException("branch terminator ${base.expressionId} must have one condition and two successors")
                    }
                    val trueTarget = values.blockSemanticByValueId[term.successors(0)]
                        ?: throw ChirSerializationException("branch true target references unknown block value ${term.successors(0)}")
                    val falseTarget = values.blockSemanticByValueId[term.successors(1)]
                        ?: throw ChirSerializationException("branch false target references unknown block value ${term.successors(1)}")
                    out[base.expressionId] = ChirConditionalBranchTerminator(termSid(base.expressionId), ops[0], trueTarget, falseTarget)
                }
                ExpressionElem.Exit -> root.exprs(Exit(), i)?.let { t ->
                    val term = (t as Exit).base ?: return@let
                    val base = term.base ?: return@let
                    val ret = if (base.operandsLength > 0) {
                        values.values[base.operands(0)]
                            ?: throw ChirSerializationException("damaged payload: return terminator ${base.expressionId} references unknown value ${base.operands(0)}")
                    } else {
                        null
                    }
                    out[base.expressionId] = ChirReturnTerminator(termSid(base.expressionId), ret)
                }
                ExpressionElem.RaiseException -> root.exprs(RaiseException(), i)?.let { t ->
                    val term = (t as RaiseException).base ?: return@let
                    val base = term.base ?: return@let
                    val ops = operands(base)
                    val exceptionValue = ops.firstOrNull()
                        ?: throw ChirSerializationException("raise terminator ${base.expressionId} is missing exception operand")
                    val unwindTarget = if (term.successorsLength > 0) {
                        values.blockSemanticByValueId[term.successors(0)]
                            ?: throw ChirSerializationException("raise terminator references unknown unwind block value ${term.successors(0)}")
                    } else {
                        null
                    }
                    out[base.expressionId] = ChirThrowTerminator(termSid(base.expressionId), exceptionValue, unwindTarget)
                }
                ExpressionElem.Debug -> root.exprs(Debug(), i)?.let { t ->
                    val base = (t as Debug).base ?: return@let
                    val ops = operands(base)
                    val encodedOperation = operationOf(base.expressionId)
                    val sourceCodeIdentifier = t.srcCodeIdentifier
                        ?: throw ChirSerializationException("debug expression ${base.expressionId} is missing operation metadata")
                    val debugMetadata = if (encodedOperation == DEBUG_METADATA_OPERATION) {
                        ChirDebugMetadata(
                            sourceCodeIdentifier = sourceCodeIdentifier,
                            accurateEnvironmentObjectType = t.accurateEnvObjTy.takeIf { it != 0u }?.let(::typeOf),
                        )
                    } else {
                        null
                    }
                    val operation = if (debugMetadata != null) sourceCodeIdentifier else encodedOperation ?: sourceCodeIdentifier
                    if (ChirOtherOperation.parse(operation) == ChirOtherOperation.PHI) {
                        throw ChirSerializationException("PHI requires a structured predecessor record")
                    }
                    val resultType = if (base.resultTy == 0u) null else typeOf(base.resultTy)
                    out[base.expressionId] = ChirOtherExpression(
                        semanticId = exprSid(base.expressionId),
                        operation = operation,
                        operands = ops,
                        resultType = resultType,
                        resultLocalValue = resultLocalValue(base),
                        debugMetadata = debugMetadata,
                    )
                }
            }
        }
        return out
    }

    /**
     * 将 FlatBuffers 一元表达式 kind 解码为 CHIR 操作名。
     */
    private fun decodeUnaryExprKind(kind: UByte, operandType: ChirTypeRef): String = when (kind) {
        CHIRExprKind.NEG -> when ((operandType as? ChirResolvedTypeRef)?.type) {
            ChirPrimitiveType.FLOAT16,
            ChirPrimitiveType.FLOAT32,
            ChirPrimitiveType.FLOAT64,
            -> ChirUnaryOperator.FLOAT_NEG.canonicalName
            else -> ChirUnaryOperator.INT_NEG.canonicalName
        }
        CHIRExprKind.BITNOT -> ChirUnaryOperator.BIT_NOT.canonicalName
        CHIRExprKind.NOT -> ChirUnaryOperator.LOGICAL_NOT.canonicalName
        else -> throw ChirSerializationException("cannot decode unary expression kind $kind without operation metadata")
    }

    /**
     * 将 FlatBuffers 二元表达式 kind 解码为 CHIR 操作名。
     */
    private fun decodeBinaryExprKind(kind: UByte, resultType: ChirTypeRef): String = when (kind) {
        CHIRExprKind.ADD -> ChirBinaryOperator.ADD.canonicalName
        CHIRExprKind.SUB -> ChirBinaryOperator.SUB.canonicalName
        CHIRExprKind.MUL -> ChirBinaryOperator.MUL.canonicalName
        CHIRExprKind.EXP -> ChirBinaryOperator.POWER.canonicalName
        CHIRExprKind.DIV -> ChirBinaryOperator.SIGNED_DIV.canonicalName
        CHIRExprKind.MOD -> ChirBinaryOperator.SIGNED_REM.canonicalName
        CHIRExprKind.BITAND -> ChirBinaryOperator.BIT_AND.canonicalName
        CHIRExprKind.BITOR -> ChirBinaryOperator.BIT_OR.canonicalName
        CHIRExprKind.BITXOR -> ChirBinaryOperator.BIT_XOR.canonicalName
        CHIRExprKind.LSHIFT -> ChirBinaryOperator.SHIFT_LEFT.canonicalName
        CHIRExprKind.RSHIFT -> when ((resultType as? ChirResolvedTypeRef)?.type) {
            ChirPrimitiveType.UINT8,
            ChirPrimitiveType.UINT16,
            ChirPrimitiveType.UINT32,
            ChirPrimitiveType.UINT64,
            ChirPrimitiveType.UINT_NATIVE,
            -> ChirBinaryOperator.UNSIGNED_SHIFT_RIGHT.canonicalName
            else -> ChirBinaryOperator.SIGNED_SHIFT_RIGHT.canonicalName
        }
        CHIRExprKind.EQUAL -> ChirBinaryOperator.EQUAL.canonicalName
        CHIRExprKind.NOTEQUAL -> ChirBinaryOperator.NOT_EQUAL.canonicalName
        CHIRExprKind.LT -> ChirBinaryOperator.SIGNED_LESS.canonicalName
        CHIRExprKind.LE -> ChirBinaryOperator.SIGNED_LESS_OR_EQUAL.canonicalName
        CHIRExprKind.GT -> ChirBinaryOperator.SIGNED_GREATER.canonicalName
        CHIRExprKind.GE -> ChirBinaryOperator.SIGNED_GREATER_OR_EQUAL.canonicalName
        else -> throw ChirSerializationException("cannot decode binary expression kind $kind without operation metadata")
    }

    /**
     * 序列化阶段登记的类型引用。
     */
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
        Reference,
        Constant,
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

        private val interfaceClassNames = pkg.allDeclarations
            .filterIsInstance<ChirClassDeclaration>()
            .filter(ChirClassDeclaration::isInterface)
            .flatMap { declaration -> listOf(declaration.name, declaration.typeDeclarationId.qualifiedName) }
            .toSet()

        fun classDefKind(typeName: String): Short =
            if (typeName in interfaceClassNames) ClassDefKind.INTERFACE else ClassDefKind.CLASS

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


        /**
         * 类型渲染名到本地编号的索引。
         */
        private val typeByRef = linkedMapOf<ChirTypeRef, UInt>()
        private var frozenTypes = false
        val constants = ChirModelConstantCodec.Pool(::typeIdOf)
        val layout: ChirModelDeclarationCodec.Pool

        /**
         * 值语义标识到本地编号的索引。
         */
        private val valueBySemantic = linkedMapOf<String, UInt>()
        private val operandIds = linkedMapOf<ChirValue, UInt>()
        private val constantsBySemantic = linkedMapOf<ChirSemanticId, ChirConstantValue>()


        /** 类型表发射前关闭注册；编码阶段只能引用完整收集阶段登记过的类型。 */

        /**
         * 表达式语义标识到本地编号的索引。
         */
        private val exprBySemantic = linkedMapOf<String, UInt>()
        init {
            typeIdOf(unitType)
            layout = ChirModelDeclarationCodec.Pool(pkg, ::typeIdOf, constants)
            for (fn in layout.functions.filter { it.hasBody }) {
                registerValue(fn.semanticId.value, EncValueKind.Function, pkg.semanticId.value, pkg.name, fn.semanticId.value, fn, null, null, null)
                fn.parameters.forEach { p ->
                    registerValue(p.semanticId.value, EncValueKind.Parameter, pkg.semanticId.value, pkg.name, fn.semanticId.value, fn, p, null, null)
                    typeIdOf(p.type)
                }
                fn.genericTypeParameters.forEach(::typeIdOf)
                fn.blocks.forEach { b ->
                    registerValue(b.semanticId.value, EncValueKind.Block, pkg.semanticId.value, pkg.name, fn.semanticId.value, fn, null, b, null)
                    b.expressions.forEach { x -> registerExpr(x.semanticId.value, b.semanticId.value, x); collectValues(x) }
                    b.terminator?.let { terminator -> registerExpr(terminator.semanticId.value, b.semanticId.value, terminator); collectValues(terminator) }
                }
            }
            frozenTypes = true
        }
        /**
         * 返回类型引用的本地编号，不存在时自动登记。
         */
        fun typeIdOf(type: ChirTypeRef): UInt {
            typeByRef[type]?.let { return it }
            if (frozenTypes) throw ChirSerializationException("unregistered type: ${type.renderName}")
            ChirModelTypeCodec.children(type).forEach(::typeIdOf)
            val id = (typeByRef.size + 1).toUInt()
            typeByRef[type] = id
            types += EncType(id, type)
            return id
        }

        /**
         * 按值语义标识读取本地编号。
         */
        fun valueIdOf(semantic: String): UInt = valueBySemantic[semantic] ?: throw ChirSerializationException("missing value id: $semantic")

        fun operandIdOf(value: ChirValue): UInt =
            operandIds[value] ?: throw ChirSerializationException("missing operand id: ${value.semanticId}")

        /**
         * 按表达式语义标识读取本地编号。
         */
        fun exprIdOf(semantic: String): UInt = exprBySemantic[semantic] ?: throw ChirSerializationException("missing expr id: $semantic")

        /**
         * 登记一个值节点。
         */
        private fun registerValue(semantic: String, kind: EncValueKind, moduleSid: String?, moduleName: String?, ownerFn: String?, fn: ChirFunctionDeclaration?, p: org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration?, b: ChirBlock?, value: ChirValue?) {
            if (valueBySemantic.containsKey(semantic)) return
            val id = (values.size + 1).toUInt()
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
            val valuesToAdd = when (node) {
                is ChirUnaryExpression -> listOf(node.operand)
                is ChirBinaryExpression -> listOf(node.left, node.right)
                is ChirGlobalInitializeExpression -> listOf(node.value)
                is ChirInstanceInitializeExpression -> listOf(node.value)
                is ChirConstructorDelegationExpression -> node.arguments
                is ChirObjectConstructExpression -> node.arguments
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
            val isPhi = node is ChirOtherExpression && ChirOtherOperation.parse(node.operation) == ChirOtherOperation.PHI
            (valuesToAdd + listOfNotNull(resultLocalValue)).forEach { incoming ->
                // Store a PHI's edge separately so reusing the same value in
                // another block (or another PHI) cannot change its identity.
                val it = if (isPhi && incoming !== resultLocalValue) {
                    phiPredecessor(incoming)
                    incoming.withoutPhiPredecessor()
                } else incoming
                if (it is ChirConstantValue) {
                    constants.register(ChirTypedConstant(it.type, it.constant))
                    val previous = constantsBySemantic.putIfAbsent(it.semanticId, it)
                    if (previous != null && previous != it) throw ChirSerializationException("conflicting constant identity: ${it.semanticId}")
                }
                operandIds.getOrPut(it) {
                    val id = (values.size + 1).toUInt()
                    val kind = if (it is ChirConstantValue) EncValueKind.Constant else EncValueKind.Reference
                    values += EncValue(id, kind, value = it)
                    id
                }
                typeIdOf(it.type)
            }
            if (node is ChirExpression) node.resultType?.let(::typeIdOf)
            if (node is ChirObjectAllocateExpression) typeIdOf(node.instanceType)
        }
    }

    /**
     * 反序列化阶段累积的值表和辅助索引。
     */
    private class DecodedValues {
        /**
         * 值编号到 CHIR 值节点的映射。
         */
        val values = linkedMapOf<UInt, ChirValue>()

        /**
         * 解码出的函数值记录。
         */
        val functions = mutableListOf<DecodedFunc>()

        /**
         * 参数值编号到参数记录的映射。
         */
        val parameters = linkedMapOf<UInt, DecodedParam>()

        /**
         * 基本块值编号到基本块记录的映射。
         */
        val blocks = linkedMapOf<UInt, DecodedBlock>()

        /**
         * 基本块值编号到语义标识的映射。
         */
        val blockSemanticByValueId = linkedMapOf<UInt, ChirSemanticId>()

        /**
         * 函数值编号到语义标识的映射。
         */
        val functionSemanticByValueId = linkedMapOf<UInt, ChirSemanticId>()
    }

    /**
     * 反序列化阶段的函数值记录。
     */
    private data class DecodedFunc(
        val valueId: UInt,
        val semanticId: ChirSemanticId,
        val name: String,
        val returnType: ChirTypeRef,
        val moduleSemanticId: ChirSemanticId,
        val moduleName: String,
        val paramValueIds: List<UInt>,
        val entryBlockValueId: UInt,
        val genericTypeParameters: List<ChirTypeRef>,
        val isStatic: Boolean,
    )

    /**
     * 反序列化阶段的参数值记录。
     */
    private data class DecodedParam(val semanticId: ChirSemanticId, val name: String, val type: ChirTypeRef, val mutable: Boolean)

    /**
     * 反序列化阶段的基本块值记录。
     */
    private data class DecodedBlock(val semanticId: ChirSemanticId, val name: String, val parentFunctionValueId: UInt, val exprIds: List<UInt>)

    /**
     * 表达式元数据记录。
     */
    private data class DecodedExprMetadata(val semanticId: String, val operation: String?)

    /**
     * 拆分值标识符中的语义标识和显示名称。
     */
    private fun valueIdentifierParts(identifier: String): List<String> {
        val parts = identifier.split("|", limit = 2)
        if (parts[0].isBlank()) {
            throw ChirSerializationException("damaged payload: value identifier has blank semantic id")
        }
        return parts
    }

    /**
     * 解析包路径字段中附带的包语义标识和表达式元数据。
     */
    private fun parsePathMetadata(path: String?): Pair<ChirSemanticId, Map<UInt, DecodedExprMetadata>> {
        if (path.isNullOrBlank()) {
            throw ChirSerializationException("damaged payload: package path metadata is missing")
        }
        val split = path.split("|", limit = 2)
        if (split[0].isBlank()) {
            throw ChirSerializationException("damaged payload: package semantic id is blank")
        }
        val pkg = ChirSemanticId(split[0])
        if (split.size == 1 || split[1].isBlank()) return pkg to emptyMap()
        val map = linkedMapOf<UInt, DecodedExprMetadata>()
        split[1].split(";").forEach {
            val parts = it.split("=", limit = 2)
            val id = parts.getOrNull(0)?.toUIntOrNull()
                ?: throw ChirSerializationException("damaged payload: expression metadata id is invalid in '$it'")
            val payload = parts.getOrNull(1)
                ?: throw ChirSerializationException("damaged payload: expression metadata payload is missing for $id")
            val metadataParts = payload.split(",op:", limit = 2)
            val sid = metadataParts[0]
            if (sid.isBlank()) {
                throw ChirSerializationException("damaged payload: expression metadata semantic id is blank for $id")
            }
            val operation = metadataParts.getOrNull(1)
            map[id] = DecodedExprMetadata(sid, operation)
        }
        return pkg to map
    }

    /**
     * 获取需要写入表达式元数据的操作名称。
     */
    private fun expressionOperationName(node: Any): String? = when (node) {
        is ChirUnaryExpression -> node.operator
        is ChirBinaryExpression -> node.operator
        is ChirGlobalInitializeExpression -> "global.initialize"
        is ChirInstanceInitializeExpression -> "instance.initialize"
        is ChirThisConstructorCallExpression -> "constructor.this"
        is ChirSuperConstructorCallExpression -> "constructor.super"
        is ChirObjectAllocateExpression -> "object.allocate"
        is ChirObjectConstructExpression -> "object.construct"
        is ChirMemoryExpression -> node.operation
        is ChirOtherExpression -> if (node.debugMetadata == null) node.operation else DEBUG_METADATA_OPERATION
        else -> null
    }

}


