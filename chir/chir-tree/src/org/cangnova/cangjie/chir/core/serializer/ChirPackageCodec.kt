package org.cangnova.cangjie.chir.core.serializer

import PackageFormat.*
import com.google.flatbuffers.FlatBufferBuilder
import org.cangnova.cangjie.chir.core.controlflow.*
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
                    val terminatorId = block.exprIds.lastOrNull()
                        ?: throw ChirSerializationException("damaged payload: block ${block.semanticId.value} has no terminator")
                    val expressions = block.exprIds.dropLast(1).map { exprId ->
                        exprById[exprId] as? ChirExpression
                            ?: throw ChirSerializationException("damaged payload: expression $exprId is missing or is not a CHIR expression in block ${block.semanticId.value}")
                    }
                    val terminator = exprById[terminatorId] as? ChirTerminator
                        ?: throw ChirSerializationException("damaged payload: expression $terminatorId is not a terminator for block ${block.semanticId.value}")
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
                val base = Value.createValue(builder, 0, ctx.typeIdOf(fn.returnType), builder.createString(fn.name), ValueKind.FUNC, v.id, 0u, 0)
                val params = Func.createParamsVector(builder, fn.parameters.map { ctx.valueIdOf(it.semanticId.value) }.toUIntArray())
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
                    0,
                    0u,
                    ctx.valueIdOf(fn.entryBlockId.value),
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
                val exprIds = b.expressions.map { ctx.exprIdOf(it.semanticId.value) } + ctx.exprIdOf(b.terminator.semanticId.value)
                val base = Value.createValue(builder, 0, ctx.typeIdOf(unitType), builder.createString(idAndName), ValueKind.BLOCK, v.id, 0u, 0)
                ValueElem.Block to Block.createBlock(builder, base, ctx.valueIdOf(v.ownerFunctionSemanticId!!), Block.createExprsVector(builder, exprIds.toUIntArray()), 0, false, 0)
            }
            EncValueKind.Local -> {
                val lv = v.value as ChirLocalValue
                val idAndName = "${lv.semanticId.value}|${lv.name}"
                val base = Value.createValue(builder, 0, ctx.typeIdOf(lv.type), builder.createString(idAndName), ValueKind.LOCALVAR, v.id, 0u, 0)
                ValueElem.LocalVar to LocalVar.createLocalVar(builder, base, 0u, false)
            }
            EncValueKind.Constant -> {
                val cv = v.value as ChirConstantValue
                val base = Value.createValue(builder, 0, ctx.typeIdOf(cv.type), builder.createString(cv.semanticId.value), ValueKind.LITERAL, v.id, 0u, 0)
                ValueElem.ModelConstantValue to ChirModelConstantCodec.encodeValue(
                    builder, base, ctx.constants.idOf(ChirTypedConstant(cv.type, cv.constant)), cv,
                )
            }
            EncValueKind.Global -> {
                val gv = v.value as ChirGlobalValue
                val idAndName = "${gv.semanticId.value}|${gv.name}"
                val base = Value.createValue(builder, 0, ctx.typeIdOf(gv.type), builder.createString(idAndName), ValueKind.GLOBALVAR, v.id, 0u, 0)
                ValueElem.GlobalVar to GlobalVar.createGlobalVar(
                    builder,
                    base,
                    builder.createString(gv.name),
                    builder.createString(gv.semanticId.value),
                    builder.createString(""),
                    0u,
                    0u,
                    0u,
                )
            }
            EncValueKind.ImportedFunction -> {
                val fv = v.value as ChirImportedFunctionValue
                val idAndName = "${fv.semanticId.value}|${fv.name}"
                val base = Value.createValue(builder, 0, ctx.typeIdOf(fv.type), builder.createString(idAndName), ValueKind.IMPORTED_FUNC, v.id, 0u, 0)
                val imported = ImportedValue.createImportedValue(builder, base)
                ValueElem.ImportedFunc to ImportedFunc.createImportedFunc(
                    builder,
                    imported,
                    builder.createString(fv.semanticId.value),
                    builder.createString(fv.name),
                    builder.createString(""),
                    0u,
                    0u,
                    FuncKind.DEFAULT,
                    false,
                    false,
                    0u,
                    0,
                    0,
                    0u,
                    0,
                )
            }
            EncValueKind.ImportedVariable -> {
                val iv = v.value as ChirImportedVariableValue
                val idAndName = "${iv.semanticId.value}|${iv.name}"
                val base = Value.createValue(builder, 0, ctx.typeIdOf(iv.type), builder.createString(idAndName), ValueKind.IMPORTED_VAR, v.id, 0u, 0)
                val imported = ImportedValue.createImportedValue(builder, base)
                ValueElem.ImportedVar to ImportedVar.createImportedVar(
                    builder,
                    imported,
                    builder.createString(""),
                    builder.createString(iv.semanticId.value),
                    builder.createString(iv.name),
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
                val ops = uintArrayOf(ctx.valueIdOf(operation.operand.semanticId.value))
                val base = encodeBaseExpression(builder, e, ctx, encodeUnaryExprKind(operator), ops, ctx.typeIdOf(operation.resultType))
                ExpressionElem.UnaryExpression to UnaryExpression.createUnaryExpression(builder, base, OverflowStrategy.NA)
            }
            is ChirBinaryExpression -> {
                val operator = ChirBinaryOperator.parse(operation.operator)
                    ?: throw ChirSerializationException("unsupported binary operator: ${operation.operator}")
                val ops = uintArrayOf(ctx.valueIdOf(operation.left.semanticId.value), ctx.valueIdOf(operation.right.semanticId.value))
                val base = encodeBaseExpression(builder, e, ctx, encodeBinaryExprKind(operator), ops, ctx.typeIdOf(operation.resultType))
                ExpressionElem.BinaryExpression to BinaryExpression.createBinaryExpression(builder, base, OverflowStrategy.NA)
            }
            is ChirGlobalInitializeExpression -> {
                val ops = uintArrayOf(ctx.valueIdOf(operation.value.semanticId.value))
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
                val ops = operation.arguments.map { ctx.valueIdOf(it.semanticId.value) }.toUIntArray()
                val base = encodeBaseExpression(builder, e, ctx, CHIRExprKind.MODEL_OBJECT_CONSTRUCT, ops, ctx.typeIdOf(operation.resultType))
                ExpressionElem.ModelObjectConstruct to ModelObjectConstruct.createModelObjectConstruct(
                    builder, base, builder.createString(operation.allocation.value), builder.createString(operation.constructor.value),
                )
            }
            is ChirSuperConstructorCallExpression -> {
                val ops = operation.arguments.map { ctx.valueIdOf(it.semanticId.value) }.toUIntArray()
                val base = encodeBaseExpression(builder, e, ctx, CHIRExprKind.MODEL_SUPER_CONSTRUCTOR_CALL, ops, 0u)
                ExpressionElem.ModelSuperConstructorCall to ModelSuperConstructorCall.createModelSuperConstructorCall(
                    builder, base, builder.createString(operation.constructor.value),
                )
            }
            is ChirThisConstructorCallExpression -> {
                val ops = operation.arguments.map { ctx.valueIdOf(it.semanticId.value) }.toUIntArray()
                val base = encodeBaseExpression(builder, e, ctx, CHIRExprKind.MODEL_THIS_CONSTRUCTOR_CALL, ops, 0u)
                ExpressionElem.ModelThisConstructorCall to ModelThisConstructorCall.createModelThisConstructorCall(
                    builder, base, builder.createString(operation.constructor.value),
                )
            }
            is ChirInstanceInitializeExpression -> {
                val ops = uintArrayOf(ctx.valueIdOf(operation.value.semanticId.value))
                val base = encodeBaseExpression(builder, e, ctx, CHIRExprKind.MODEL_INSTANCE_INITIALIZE, ops, 0u)
                ExpressionElem.ModelInstanceInitialize to ModelInstanceInitialize.createModelInstanceInitialize(
                    builder, base, builder.createString(operation.target.value),
                )
            }
            is ChirMemoryExpression -> {
                val memoryOperation = ChirMemoryOperation.parse(operation.operation)
                    ?: throw ChirSerializationException("unsupported memory operation: ${operation.operation}")
                val ops = listOfNotNull(operation.address, operation.value)
                    .map { ctx.valueIdOf(it.semanticId.value) }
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
                }
            }
            is ChirCallExpression -> {
                val ops = (listOf(operation.callee) + operation.arguments)
                    .map { ctx.valueIdOf(it.semanticId.value) }
                    .toUIntArray()
                val base = encodeBaseExpression(builder, e, ctx, CHIRExprKind.APPLY, ops, ctx.typeIdOf(operation.resultType))
                ExpressionElem.Apply to Apply.createApply(builder, base, false, 0, 0u)
            }
            is ChirOtherExpression -> {
                val otherOperation = ChirOtherOperation.parse(operation.operation)
                    ?: throw ChirSerializationException("unsupported other operation: ${operation.operation}")
                val ops = operation.operands.map { ctx.valueIdOf(it.semanticId.value) }.toUIntArray()
                val resultType = operation.resultType?.let(ctx::typeIdOf) ?: 0u
                val base = encodeBaseExpression(builder, e, ctx, encodeOtherExprKind(otherOperation), ops, resultType)
                when (otherOperation) {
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
                    -> ExpressionElem.TypeCast to TypeCast.createTypeCast(builder, base, OverflowStrategy.NA)

                    else -> ExpressionElem.Debug to Debug.createDebug(builder, base, builder.createString(otherOperation.canonicalName))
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
                    operands = uintArrayOf(ctx.valueIdOf(operation.condition.semanticId.value)),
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
                val ops = operation.returnValue?.let { uintArrayOf(ctx.valueIdOf(it.semanticId.value)) }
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
                    operands = uintArrayOf(ctx.valueIdOf(operation.exceptionValue.semanticId.value)),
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
        return Expression.createExpression(
            builder,
            0,
            kind,
            e.id,
            operandsOffset,
            0,
            ctx.valueIdOf(e.parentBlockSemanticId),
            0u,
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
    }

    /**
     * 将其他表达式操作映射为 FlatBuffers 表达式 kind。
     */
    private fun encodeOtherExprKind(operation: ChirOtherOperation): UByte = when (operation) {
        ChirOtherOperation.SELECT -> CHIRExprKind.IF
        ChirOtherOperation.PHI -> CHIRExprKind.DEBUGEXPR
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
        -> CHIRExprKind.TYPECAST
        else -> CHIRExprKind.DEBUGEXPR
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
                    out.values[b.valueId] = ChirParameterValue(
                        semanticId = ChirSemanticId(parts[0]),
                        type = typeOf(b.type),
                        name = parts.getOrElse(1) { parts[0] },
                        ownerFunctionId = ChirSemanticId("fn-owner:${t.ownedFunc}"),
                    )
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
                    out.functions += DecodedFunc(b.valueId, ChirSemanticId(semanticId), name, typeOf(b.type), ChirSemanticId(moduleSemanticId), moduleName, List(f.paramsLength) { f.params(it) }, f.body)
                }
                ValueElem.Block -> root.values(Block(), i)?.let { t ->
                    val b = t as Block
                    val base = b.base
                        ?: throw ChirSerializationException("damaged payload: block value #$i has no base")
                    val parts = valueIdentifierParts(
                        base.identifier ?: throw ChirSerializationException("damaged payload: block value ${base.valueId} has no identifier"),
                    )
                    val sid = ChirSemanticId(parts[0])
                    out.blocks[base.valueId] = DecodedBlock(sid, parts.getOrElse(1) { "block" }, b.parentGroup, List(b.exprsLength) { b.exprs(it) })
                    out.blockSemanticByValueId[base.valueId] = sid
                }
                ValueElem.LocalVar -> root.values(LocalVar(), i)?.let { t ->
                    val b = (t as LocalVar).base
                        ?: throw ChirSerializationException("damaged payload: local value #$i has no base")
                    val parts = valueIdentifierParts(
                        b.identifier ?: throw ChirSerializationException("damaged payload: local value ${b.valueId} has no identifier"),
                    )
                    out.values[b.valueId] = ChirLocalValue(ChirSemanticId(parts[0]), typeOf(b.type), parts.getOrElse(1) { parts[0] })
                }
                ValueElem.GlobalVar -> root.values(GlobalVar(), i)?.let { t ->
                    val gv = t as GlobalVar
                    val b = gv.base
                        ?: throw ChirSerializationException("damaged payload: global value #$i has no base")
                    val parts = valueIdentifierParts(
                        b.identifier ?: throw ChirSerializationException("damaged payload: global value ${b.valueId} has no identifier"),
                    )
                    out.values[b.valueId] = ChirGlobalValue(
                        semanticId = ChirSemanticId(parts[0]),
                        type = typeOf(b.type),
                        name = parts.getOrElse(1) { parts[0] },
                    )
                }
                ValueElem.ImportedFunc -> root.values(ImportedFunc(), i)?.let { t ->
                    val importedFunction = t as ImportedFunc
                    val b = importedFunction.base?.base
                        ?: throw ChirSerializationException("damaged payload: imported function value #$i has no base")
                    val parts = valueIdentifierParts(
                        b.identifier ?: throw ChirSerializationException("damaged payload: imported function value ${b.valueId} has no identifier"),
                    )
                    out.values[b.valueId] = ChirImportedFunctionValue(
                        semanticId = ChirSemanticId(parts[0]),
                        type = typeOf(b.type),
                        name = parts.getOrElse(1) { parts[0] },
                    )
                }
                ValueElem.ImportedVar -> root.values(ImportedVar(), i)?.let { t ->
                    val importedVariable = t as ImportedVar
                    val b = importedVariable.base?.base
                        ?: throw ChirSerializationException("damaged payload: imported variable value #$i has no base")
                    val parts = valueIdentifierParts(
                        b.identifier ?: throw ChirSerializationException("damaged payload: imported variable value ${b.valueId} has no identifier"),
                    )
                    out.values[b.valueId] = ChirImportedVariableValue(
                        semanticId = ChirSemanticId(parts[0]),
                        type = typeOf(b.type),
                        name = parts.getOrElse(1) { parts[0] },
                    )
                }
                else -> throw ChirSerializationException("unsupported value tag ${root.valuesType(i)}")
            }
        }
        for ((valueId, ownerId) in parameterOwners) {
            val parameter = out.values[valueId] as ChirParameterValue
            out.values[valueId] = parameter.copy(ownerFunctionId = out.functionSemanticByValueId[ownerId]
                ?: throw ChirSerializationException("unknown parameter owner"))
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
        fun exprSid(id: UInt) = ChirSemanticId(exprMetadata[id]?.semanticId ?: "expr:$id")
        fun termSid(id: UInt) = ChirSemanticId(exprMetadata[id]?.semanticId ?: "term:$id")
        fun operationOf(id: UInt) = exprMetadata[id]?.operation
        for (i in 0 until root.exprsLength) {
            when (root.exprsType(i)) {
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
                        )
                    }
                }
                ExpressionElem.BinaryExpression -> root.exprs(BinaryExpression(), i)?.let { t ->
                    val base = (t as BinaryExpression).base ?: return@let
                    val ops = operands(base)
                    if (ops.size >= 2) {
                        val resultType = typeOf(base.resultTy)
                        val operation = operationOf(base.expressionId) ?: decodeBinaryExprKind(base.kind, resultType)
                        out[base.expressionId] = ChirBinaryExpression(exprSid(base.expressionId), operation, ops[0], ops[1], resultType)
                    }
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
                            null,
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
                        )
                    }
                }
                ExpressionElem.Apply -> root.exprs(Apply(), i)?.let { t ->
                    val base = (t as Apply).base ?: return@let
                    val ops = operands(base)
                    if (ops.isNotEmpty()) {
                        out[base.expressionId] = ChirCallExpression(
                            exprSid(base.expressionId),
                            ops[0],
                            ops.drop(1),
                            typeOf(base.resultTy),
                        )
                    }
                }
                ExpressionElem.TypeCast -> root.exprs(TypeCast(), i)?.let { t ->
                    val base = (t as TypeCast).base ?: return@let
                    val ops = operands(base)
                    val operation = operationOf(base.expressionId)
                        ?: throw ChirSerializationException("typecast expression ${base.expressionId} is missing operation metadata")
                    out[base.expressionId] = ChirOtherExpression(exprSid(base.expressionId), operation, ops, typeOf(base.resultTy))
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
                    val operation = operationOf(base.expressionId) ?: t.srcCodeIdentifier
                        ?: throw ChirSerializationException("debug expression ${base.expressionId} is missing operation metadata")
                    val resultType = if (base.resultTy == 0u) null else typeOf(base.resultTy)
                    out[base.expressionId] = ChirOtherExpression(exprSid(base.expressionId), operation, ops, resultType)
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
    private data class EncType(val id: UInt, val ref: ChirTypeRef)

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

        /**
         * 表达式语义标识到本地编号的索引。
         */
        private val exprBySemantic = linkedMapOf<String, UInt>()
        init {
            typeIdOf(unitType)
            layout = ChirModelDeclarationCodec.Pool(pkg, ::typeIdOf, constants)
            for (fn in layout.functions.filter { it.blocks.isNotEmpty() }) {
                registerValue(fn.semanticId.value, EncValueKind.Function, pkg.semanticId.value, pkg.name, fn.semanticId.value, fn, null, null, null)
                fn.parameters.forEach { p ->
                    registerValue(p.semanticId.value, EncValueKind.Parameter, pkg.semanticId.value, pkg.name, fn.semanticId.value, fn, p, null, null)
                    typeIdOf(p.type)
                }
                fn.blocks.forEach { b ->
                    registerValue(b.semanticId.value, EncValueKind.Block, pkg.semanticId.value, pkg.name, fn.semanticId.value, fn, null, b, null)
                    b.expressions.forEach { x -> registerExpr(x.semanticId.value, b.semanticId.value, x); collectValues(x) }
                    registerExpr(b.terminator.semanticId.value, b.semanticId.value, b.terminator); collectValues(b.terminator)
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

        /**
         * 按表达式语义标识读取本地编号。
         */
        fun exprIdOf(semantic: String): UInt = exprBySemantic[semantic] ?: throw ChirSerializationException("missing expr id: $semantic")

        /**
         * 登记一个值节点。
         */
        private fun registerValue(semantic: String, kind: EncValueKind, moduleSid: String?, moduleName: String?, ownerFn: String?, fn: ChirFunctionDeclaration?, p: org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration?, b: ChirBlock?, value: ChirValue?) {
            if (valueBySemantic.containsKey(semantic)) return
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
            val valuesToAdd = when (node) {
                is ChirUnaryExpression -> listOf(node.operand)
                is ChirBinaryExpression -> listOf(node.left, node.right)
                is ChirGlobalInitializeExpression -> listOf(node.value)
                is ChirInstanceInitializeExpression -> listOf(node.value)
                is ChirConstructorDelegationExpression -> node.arguments
                is ChirObjectConstructExpression -> node.arguments
                is ChirMemoryExpression -> listOfNotNull(node.address, node.value)
                is ChirCallExpression -> listOf(node.callee) + node.arguments
                is ChirOtherExpression -> node.operands
                is ChirConditionalBranchTerminator -> listOf(node.condition)
                is ChirReturnTerminator -> listOfNotNull(node.returnValue)
                is ChirThrowTerminator -> listOf(node.exceptionValue)
                else -> emptyList()
            }
            valuesToAdd.forEach {
                when (it) {
                    is ChirLocalValue -> registerValue(it.semanticId.value, EncValueKind.Local, null, null, null, null, null, null, it)
                    is ChirConstantValue -> {
                        constants.register(ChirTypedConstant(it.type, it.constant))
                        val previous = valueBySemantic[it.semanticId.value]?.let { id -> values[id.toInt() - 1].value }
                        if (previous != null && previous != it) throw ChirSerializationException("conflicting constant identity: ${it.semanticId}")
                        registerValue(it.semanticId.value, EncValueKind.Constant, null, null, null, null, null, null, it)
                    }
                    is ChirGlobalValue -> registerValue(it.semanticId.value, EncValueKind.Global, null, null, null, null, null, null, it)
                    is ChirImportedFunctionValue -> registerValue(it.semanticId.value, EncValueKind.ImportedFunction, null, null, null, null, null, null, it)
                    is ChirImportedVariableValue -> registerValue(it.semanticId.value, EncValueKind.ImportedVariable, null, null, null, null, null, null, it)
                    else -> Unit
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
    private data class DecodedFunc(val valueId: UInt, val semanticId: ChirSemanticId, val name: String, val returnType: ChirTypeRef, val moduleSemanticId: ChirSemanticId, val moduleName: String, val paramValueIds: List<UInt>, val entryBlockValueId: UInt)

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
        is ChirOtherExpression -> node.operation
        else -> null
    }
}


