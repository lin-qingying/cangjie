package org.cangnova.cangjie.chir.cfir2chir

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirFieldVariable
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirPatternBindingVariable
import org.cangnova.cangjie.cfir.declarations.CfirPatternVariable
import org.cangnova.cangjie.cfir.declarations.CfirValueParameter
import org.cangnova.cangjie.cfir.declarations.CfirVariable
import org.cangnova.cangjie.cfir.expressions.CfirAnnotation
import org.cangnova.cangjie.cfir.expressions.CfirAnnotationCall
import org.cangnova.cangjie.cfir.expressions.CfirAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.CfirArrayLiteral
import org.cangnova.cangjie.cfir.expressions.CfirAssignment
import org.cangnova.cangjie.cfir.expressions.CfirAugmentedAssignment
import org.cangnova.cangjie.cfir.expressions.CfirBinaryOp
import org.cangnova.cangjie.cfir.expressions.CfirBinaryOpKind
import org.cangnova.cangjie.cfir.expressions.CfirBlock
import org.cangnova.cangjie.cfir.expressions.CfirBreakExpression
import org.cangnova.cangjie.cfir.expressions.CfirCatch
import org.cangnova.cangjie.cfir.expressions.CfirComparisonExpression
import org.cangnova.cangjie.cfir.expressions.CfirConstantValueExpression
import org.cangnova.cangjie.cfir.expressions.CfirContinueExpression
import org.cangnova.cangjie.cfir.expressions.CfirErrorExpression
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirForInExpression
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCall
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCallOrigin
import org.cangnova.cangjie.cfir.expressions.CfirHandleClause
import org.cangnova.cangjie.cfir.expressions.CfirIfAvailableExpression
import org.cangnova.cangjie.cfir.expressions.CfirIfExpression
import org.cangnova.cangjie.cfir.expressions.CfirInaccessibleReceiverExpression
import org.cangnova.cangjie.cfir.expressions.CfirIncrementDecrementExpression
import org.cangnova.cangjie.cfir.expressions.CfirInoutArgumentExpression
import org.cangnova.cangjie.cfir.expressions.CfirLazyExpression
import org.cangnova.cangjie.cfir.expressions.CfirLetPatternExpression
import org.cangnova.cangjie.cfir.expressions.CfirLiteralExpression
import org.cangnova.cangjie.cfir.expressions.CfirLoopExpression
import org.cangnova.cangjie.cfir.expressions.CfirMatchBranch
import org.cangnova.cangjie.cfir.expressions.CfirMatchExhaustivenessStatus
import org.cangnova.cangjie.cfir.expressions.CfirMatchExpression
import org.cangnova.cangjie.cfir.expressions.CfirNamedAccessExpression
import org.cangnova.cangjie.cfir.expressions.CfirNamedArgumentExpression
import org.cangnova.cangjie.cfir.expressions.CfirOptionalChainExpression
import org.cangnova.cangjie.cfir.expressions.CfirOptionalExpression
import org.cangnova.cangjie.cfir.expressions.CfirPerformExpression
import org.cangnova.cangjie.cfir.expressions.CfirQualifiedAccessExpression
import org.cangnova.cangjie.cfir.expressions.CfirQuoteExpression
import org.cangnova.cangjie.cfir.expressions.CfirRangeExpression
import org.cangnova.cangjie.cfir.expressions.CfirResumeExpression
import org.cangnova.cangjie.cfir.expressions.CfirReturnExpression
import org.cangnova.cangjie.cfir.expressions.CfirSmartCastExpression
import org.cangnova.cangjie.cfir.expressions.CfirSpawnExpression
import org.cangnova.cangjie.cfir.expressions.CfirStatement
import org.cangnova.cangjie.cfir.expressions.CfirStringInterpolation
import org.cangnova.cangjie.cfir.expressions.CfirSubscriptExpression
import org.cangnova.cangjie.cfir.expressions.CfirSuperReceiverExpression
import org.cangnova.cangjie.cfir.expressions.CfirSynchronizedExpression
import org.cangnova.cangjie.cfir.expressions.CfirThisReceiverExpression
import org.cangnova.cangjie.cfir.expressions.CfirThrowExpression
import org.cangnova.cangjie.cfir.expressions.CfirTryExpression
import org.cangnova.cangjie.cfir.expressions.CfirTupleLiteral
import org.cangnova.cangjie.cfir.expressions.CfirTypeConversion
import org.cangnova.cangjie.cfir.expressions.CfirTypeOperator
import org.cangnova.cangjie.cfir.expressions.CfirUnsafeExpression
import org.cangnova.cangjie.cfir.expressions.CfirWrappedExpression
import org.cangnova.cangjie.cfir.patterns.CfirPattern
import org.cangnova.cangjie.cfir.patterns.bindingVariables
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.references.CfirReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.references.CfirThisReference
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirValueParameterSymbol
import org.cangnova.cangjie.cfir.symbols.CfirVariableSymbol
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.CfirIterationOwner
import org.cangnova.cangjie.cfir.patterns.CfirCatchPattern
import org.cangnova.cangjie.cfir.patterns.simpleVariableBindingOrNull
import org.cangnova.cangjie.chir.core.attribute.ChirAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirBooleanAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirCatchDispatchEntry
import org.cangnova.cangjie.chir.core.controlflow.ChirConditionalBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirThrowTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirBinaryOperator
import org.cangnova.cangjie.chir.core.expression.ChirUnaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirUnaryOperator
import org.cangnova.cangjie.cfir.references.CfirResolvedBuiltinOperatorReference
import org.cangnova.cangjie.cfir.types.BuiltinPrimitiveOperatorOperation
import org.cangnova.cangjie.cfir.types.PrimitiveTypeKind
import org.cangnova.cangjie.chir.core.expression.ChirCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirVirtualMethodContext
import org.cangnova.cangjie.chir.core.expression.ChirFieldExpression
import org.cangnova.cangjie.chir.core.expression.ChirExpression
import org.cangnova.cangjie.chir.core.expression.ChirGlobalInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirInstanceInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectAllocateExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectConstructExpression
import org.cangnova.cangjie.chir.core.expression.ChirSuperConstructorCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirThisConstructorCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirMemoryExpression
import org.cangnova.cangjie.chir.core.expression.ChirOtherExpression
import org.cangnova.cangjie.chir.core.expression.ChirOtherOperation
import org.cangnova.cangjie.chir.core.expression.ChirTupleExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.type.ChirClassType
import org.cangnova.cangjie.chir.core.type.ChirEnumType
import org.cangnova.cangjie.chir.core.type.ChirFunctionType
import org.cangnova.cangjie.chir.core.type.ChirNamedType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirRawArrayType
import org.cangnova.cangjie.chir.core.type.ChirRefType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirStructType
import org.cangnova.cangjie.chir.core.type.ChirTupleType
import org.cangnova.cangjie.chir.core.type.ChirTypeRelations
import org.cangnova.cangjie.chir.core.type.ChirTypeRef
import org.cangnova.cangjie.chir.core.type.ChirVArrayType
import org.cangnova.cangjie.chir.core.value.ChirBlockValue
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirFunctionValue
import org.cangnova.cangjie.chir.core.value.ChirGlobalValue
import org.cangnova.cangjie.chir.core.value.ChirImportedFunctionValue
import org.cangnova.cangjie.chir.core.value.ChirImportedVariableValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.chir.core.value.ChirValue
import java.math.BigInteger
import org.cangnova.cangjie.cfir.declarations.CfirEnumConstructor
import org.cangnova.cangjie.cfir.expressions.CfirLiteralKind
import org.cangnova.cangjie.cfir.patterns.CfirBindingPattern
import org.cangnova.cangjie.cfir.patterns.CfirTuplePattern
import org.cangnova.cangjie.cfir.patterns.CfirVarOrEnumPattern
import org.cangnova.cangjie.cfir.patterns.CfirWildcardPattern
import org.cangnova.cangjie.cfir.symbols.CfirThisOwnerSymbol
import java.util.IdentityHashMap

/**
 * 将单个 CFIR 函数或 code fragment 的 body 降级为 CHIR basic blocks。
 */
internal class Cfir2ChirFunctionBodyConverter(
    /**
     * 当前 package 转换共享的组件集合。
     */
    private val components: Cfir2ChirComponents,
    /**
     * 当前函数所属的包名，用于 absent body 等属性记录。
     */
    private val packageName: String,
    /**
     * 当前函数已预先登记的 CHIR 函数 header。
     */
    private val header: ChirFunctionHeader,
    /**
     * 当前函数的 CFIR body；缺失时会生成 absent-body 占位操作。
     */
    private val body: CfirBlock?,
    /**
     * body 缺失或需要报告错误时使用的源 CFIR 元素。
     */
    private val bodySource: CfirElement,
    private val globalInitializers: List<Cfir2ChirInitializationStep> = emptyList(),
    private val constructedTypeId: ChirSemanticId? = null,
    private val instanceInitializers: List<Cfir2ChirInstanceInitializer> = emptyList(),
    private val directSuperclassId: ChirSemanticId? = null,
    private val implicitSuper: ChirFunctionHeader? = null,
) {
    constructor(
        components: Cfir2ChirComponents,
        packageName: String,
        function: CfirFunction,
        header: ChirFunctionHeader,
        constructedTypeId: ChirSemanticId? = null,
        instanceInitializers: List<Cfir2ChirInstanceInitializer> = emptyList(),
        directSuperclassId: ChirSemanticId? = null,
        implicitSuper: ChirFunctionHeader? = null,
    ) : this(
        components = components,
        packageName = packageName,
        header = header,
        body = function.body,
        bodySource = function,
        constructedTypeId = constructedTypeId,
        instanceInitializers = instanceInitializers,
        directSuperclassId = directSuperclassId,
        implicitSuper = implicitSuper,
    )

    constructor(
        components: Cfir2ChirComponents,
        packageName: String,
        header: ChirFunctionHeader,
        globalInitializers: List<Cfir2ChirInitializationStep>,
    ) : this(
        components = components,
        packageName = packageName,
        header = header,
        body = null,
        bodySource =
            globalInitializers.firstOrNull()?.expression
                ?: throw Cfir2ChirConversionException("global initializer function requires at least one initializer"),
        globalInitializers = globalInitializers,
    )

    /**
     * 共享声明存储，用于查询函数、参数、变量和局部变量 header。
     */
    private val storage: Cfir2ChirDeclarationStorage = components.declarationStorage

    /**
     * 共享类型映射器，用于把 CFIR/Cone 类型映射为 CHIR 类型。
     */
    private val typeMapper: Cfir2ChirTypeMapper = components.typeMapper

    /**
     * 当前函数 body 的 CHIR block 构造器。
     */
    private val builder = FunctionBodyBuilder(header.semanticId)

    // Set only while lowering the body of a source-level static initializer.
    private var staticInitializerOwner: ChirSemanticId? = null

    /**
     * 当前活跃循环到 continue/break 目标 block 的映射。
     */
    private val loopTargets = IdentityHashMap<CfirIterationOwner, LoopBlocks>()

    /**
     * 活跃的 catch handler 上下文栈，内层 throw 降级时读取栈顶。
     *
     * 每层是当前 try 的完整 catch 分派列表；`lowerThrowExpression` 依此为
     * `ChirThrowTerminator` 附加 unwind 目标、绑定与类型分派表。
     * 单类型 catch 也保留一条完整的类型匹配记录。
     */
    private val activeCatchHandlers = ArrayDeque<List<ActiveCatchDispatch>>()

    /**
     * 执行完整函数体 lowering，并生成 CHIR 函数声明。
     */
    fun convert(): DefaultChirFunctionDeclaration {
        if (header.isAbstract) {
            if (body != null) {
                throw Cfir2ChirConversionException("abstract function ${header.name} must not have a body", bodySource)
            }
            return DefaultChirFunctionDeclaration(
                semanticId = header.semanticId,
                name = header.name,
                returnType = header.returnType,
                parameters = header.abiParameters,
                blocks = emptyList(),
                entryBlockId = null,
                hasBody = false,
                isStatic = header.isStatic,
                genericTypeParameters = header.genericTypeParameters,
                attributes = setOf(ChirBooleanAttribute("abstract", true)),
            )
        }
        val entry = builder.enterNewBlock("entry")
        val result =
            when {
                globalInitializers.isNotEmpty() -> lowerGlobalInitializers()
                constructedTypeId != null -> lowerConstructorBody()
                body == null -> lowerAbsentBody()
                else -> lowerBlock(body)
            }

        if (builder.hasOpenCurrentBlock) {
            val returnValue =
                if (header.returnType.isUnit()) {
                    null
                } else {
                    result ?: throw Cfir2ChirConversionException(
                        "function ${header.name} body does not produce return value for ${header.returnType.renderName}",
                        body ?: bodySource,
                    )
                }
            builder.terminate(ChirReturnTerminator(builder.nextId("return"), returnValue))
        }

        return DefaultChirFunctionDeclaration(
            semanticId = header.semanticId,
            name = header.name,
            returnType = header.returnType,
            parameters = header.abiParameters,
            blocks = builder.freeze(),
            entryBlockId = entry.semanticId,
            constructedTypeId = constructedTypeId,
            isStatic = header.isStatic,
            genericTypeParameters = header.genericTypeParameters,
        )
    }

    private fun lowerConstructorBody(): ChirValue? {
        val statements = body?.statements.orEmpty()
        val first = statements.firstOrNull() as? CfirFunctionCall
        val delegation = first?.takeIf { it.origin.isConstructorDelegation }
        if (delegation != null) {
            lowerConstructorDelegation(delegation)
        } else if (implicitSuper != null) {
            builder.emit(
                ChirSuperConstructorCallExpression(
                    builder.nextId("implicit_super"), implicitSuper.semanticId, emptyList(),
                ),
            )
        } else if (directSuperclassId != null) {
            throw Cfir2ChirConversionException("derived constructor requires a super or this delegation", bodySource)
        }
        if (delegation?.origin != CfirFunctionCallOrigin.ConstructorDelegationThis) {
            lowerInstanceInitializers()
        }
        return lowerStatements(if (delegation == null) statements else statements.drop(1))
    }

    private fun lowerConstructorDelegation(call: CfirFunctionCall) {
        val target = constructorHeader(call)
        // BODY_RESOLVE 插入的隐式 super 与显式 super 必须校验同一个直接父类。
        val expectedOwner =
            when {
                call.origin.isSuperConstructorDelegation -> directSuperclassId
                call.origin == CfirFunctionCallOrigin.ConstructorDelegationThis -> constructedTypeId
                else -> throw Cfir2ChirConversionException("expected constructor delegation", call)
            }
        if (expectedOwner == null || target.constructedTypeId != expectedOwner) {
            throw Cfir2ChirConversionException("constructor delegation targets the wrong owning type", call)
        }
        val arguments = constructorArguments(call, target)
        val id = builder.nextElementId("constructor_delegate", call)
        builder.emit(
            if (call.origin == CfirFunctionCallOrigin.ConstructorDelegationThis) {
                ChirThisConstructorCallExpression(id, target.semanticId, arguments)
            } else {
                ChirSuperConstructorCallExpression(id, target.semanticId, arguments)
            },
        )
    }

    private fun constructorHeader(call: CfirFunctionCall): ChirFunctionHeader {
        val symbol = (call.calleeReference as? CfirResolvedNamedReference)?.resolvedSymbol as? CfirConstructorSymbol
            ?: throw Cfir2ChirConversionException("constructor call has no resolved constructor symbol", call)
        return storage.getFunctionHeaderOrNull(symbol)?.takeIf { it.constructedTypeId != null }
            ?: throw Cfir2ChirConversionException("constructor is not registered in this CHIR package", call)
    }

    private fun constructorArguments(call: CfirFunctionCall, target: ChirFunctionHeader): List<ChirValue> {
        val arguments = call.argumentList.arguments.mapValueOperands("constructor argument")
        if (arguments.map { it.type } != target.parameters.map { it.type }) {
            throw Cfir2ChirConversionException("constructor arguments differ from resolved parameter types", call)
        }
        return arguments
    }

    private fun lowerObjectConstruction(call: CfirFunctionCall): ChirValue {
        val target = constructorHeader(call)
        val type = call.requireResultType()
        val concrete = (type as? ChirResolvedTypeRef)?.type
        val nominal = if (concrete is ChirRefType) (concrete.referencedType as? ChirResolvedTypeRef)?.type else concrete
        if (nominal !is ChirClassType && nominal !is ChirStructType) {
            throw Cfir2ChirConversionException("construction result must be a concrete class or struct type", call)
        }
        val arguments = constructorArguments(call, target)
        val allocation = builder.nextElementId("object_allocate", call)
        builder.emit(ChirObjectAllocateExpression(allocation, requireNotNull(target.constructedTypeId), type))
        val result = builder.nextElementId("object_construct", call)
        builder.emit(ChirObjectConstructExpression(result, allocation, target.semanticId, arguments, type))
        return requireNotNull(type.valueOrNull(result))
    }

    private fun lowerInstanceInitializers() {
        for (initializer in instanceInitializers) {
            val value = lowerExpression(initializer.expression)
                ?: throw Cfir2ChirConversionException("instance initializer does not produce a value", initializer.expression)
            val expectedType = typeMapper.mapTypeRef(initializer.expectedType)
            if (value.type != expectedType) {
                throw Cfir2ChirConversionException("instance initializer type differs from field type", initializer.expression)
            }
            builder.emit(
                ChirInstanceInitializeExpression(
                    semanticId = builder.nextElementId("instance_initialize", initializer.expression),
                    target = initializer.target,
                    value = value,
                ),
            )
        }
    }

    /**
     * Lower package-level dynamic initializers in the order supplied by the
     * package dependency planner. The target remains a declaration identity.
     */
    private fun lowerGlobalInitializers(): ChirValue? {
        for (step in globalInitializers) {
            if (!builder.hasOpenCurrentBlock) break
            if (step is Cfir2ChirStaticInitializer) {
                check(staticInitializerOwner == null)
                staticInitializerOwner = step.owner
                try {
                    lowerBlock(step.expression)
                } finally {
                    staticInitializerOwner = null
                }
                continue
            }
            val initializer = step as Cfir2ChirGlobalInitializer
            val value =
                lowerExpression(initializer.expression)
                    ?: throw Cfir2ChirConversionException(
                        "global initializer does not produce a value",
                        initializer.expression,
                    )
            val expectedType = typeMapper.mapTypeRef(initializer.expectedType)
            if (value.type != expectedType) {
                throw Cfir2ChirConversionException(
                    "runtime initializer type ${value.type.renderName} does not match global type ${expectedType.renderName}",
                    initializer.expression,
                )
            }
            builder.emit(
                ChirGlobalInitializeExpression(
                    semanticId = builder.nextElementId("global_initialize", initializer.expression),
                    target = initializer.target,
                    value = value,
                ),
            )
        }
        return null
    }

    /**
     * 为没有 CFIR body 的函数生成保留源级语义的占位 CHIR 操作。
     */
    private fun lowerAbsentBody(): ChirValue? =
        emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_ABSENT_BODY,
            source = bodySource,
            operands = emptyList(),
            resultType = header.returnType.takeUnless { it.isUnit() },
            attributes =
                attributes(
                    "cfir.package" to packageName,
                    "cfir.declaration" to header.name,
                    "cfir.reason" to "no-body",
                ),
        )

    /**
     * 顺序 lowering CFIR block 中的语句，并返回最后一个表达式值。
     */
    private fun lowerBlock(block: CfirBlock): ChirValue? = lowerStatements(block.statements)

    private fun lowerStatements(statements: List<CfirStatement>): ChirValue? {
        var lastValue: ChirValue? = null
        statements.forEach { statement ->
            if (!builder.hasOpenCurrentBlock) {
                throw Cfir2ChirConversionException("unreachable CFIR statement after terminated CHIR block", statement)
            }
            lastValue = lowerStatement(statement)
        }
        return lastValue
    }

    /**
     * Lower 单条 CFIR statement，处理控制流终结语句和表达式语句。
     */
    private fun lowerStatement(statement: CfirStatement): ChirValue? =
        when (statement) {
            is CfirReturnExpression -> {
                lowerReturnExpression(statement)
                null
            }

            is CfirBreakExpression -> {
                lowerBreakExpression(statement)
                null
            }

            is CfirContinueExpression -> {
                lowerContinueExpression(statement)
                null
            }

            is CfirVariable -> {
                lowerLocalVariable(statement)
            }

            is CfirDeclaration -> {
                lowerLocalDeclaration(statement)
            }

            is CfirExpression -> {
                lowerExpression(statement)
            }

            else -> {
                throw Cfir2ChirConversionException(
                    "unsupported CFIR statement for CHIR body lowering: ${statement::class.qualifiedName}",
                    statement,
                )
            }
        }

    /**
     * Lower 函数体中的局部声明。
     *
     * 局部函数声明完成 header 登记与函数体转换，并把转换产物交给
     * 辅助函数收集器（附加到 module 声明，函数值引用才有真实目标）；
     * 声明语句本身对后端无副作用，不再发射占位操作。
     * 其它局部声明（class 等）保留占位操作与源级属性。
     */
    private fun lowerLocalDeclaration(declaration: CfirDeclaration): ChirValue? {
        when (declaration) {
            is CfirFunction -> {
                registerFunctionHeaderIfNeeded(declaration)
                if (!storage.hasFunction(declaration.symbol)) {
                    val declarationConverted =
                        Cfir2ChirFunctionBodyConverter(
                            components = components,
                            packageName = packageName,
                            function = declaration,
                            header = storage.getFunctionHeader(declaration.symbol),
                        ).convert()
                    storage.registerFunction(declaration.symbol, declarationConverted)
                    components.auxiliaryFunctions.register(declarationConverted)
                }
                return null
            }

            else -> {
                Unit
            }
        }
        emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_LOCAL_DECLARATION,
            source = declaration,
            operands = emptyList(),
            resultType = null,
            attributes =
                attributes(
                    "cfir.declaration.kind" to (declaration::class.simpleName ?: "anonymous"),
                    "cfir.symbol" to declaration.symbol.debugName,
                ),
        )
        return null
    }

    /**
     * Lower return 表达式并终结当前 CHIR block。
     */
    private fun lowerReturnExpression(returnExpression: CfirReturnExpression) {
        if (staticInitializerOwner != null) {
            throw Cfir2ChirConversionException("static initializer cannot return", returnExpression)
        }
        val result = lowerExpression(returnExpression.result)
        val returnValue =
            if (header.returnType.isUnit()) {
                null
            } else {
                result ?: throw Cfir2ChirConversionException("non-unit return expression produced no CHIR value", returnExpression)
            }
        builder.terminate(ChirReturnTerminator(builder.nextId("return"), returnValue))
    }

    /**
     * Lower 普通局部变量或 pattern 局部变量声明。
     */
    private fun lowerLocalVariable(variable: CfirVariable): ChirValue? {
        if (variable is CfirPatternVariable) {
            return lowerPatternVariable(variable)
        }
        val initializerValue = variable.initializer?.let { initializer ->
            initializer.lowerAsValue("local variable initializer")
        }
        return lowerLocalBindingVariable(variable, initializerValue, variable)
    }

    /**
     * Lower pattern 变量声明，并为每个真实 binding 创建局部 slot。
     */
    private fun lowerPatternVariable(variable: CfirPatternVariable): ChirValue? {
        val initializer = variable.initializer
            ?: throw Cfir2ChirConversionException("pattern local variable requires initializer before CHIR lowering", variable)
        val initializerValue = initializer.lowerAsValue("pattern local variable initializer")
        lowerPatternBindings(variable.pattern, initializerValue, variable, emitNoBindingOperation = true)
        return null
    }

    /**
     * 将模式绑定按实际结构路径取值；元组字段采用带结果类型的 Field 节点，
     * 只有无法由元组字段路径表达的模式才保留专用模式提取操作。
     */
    private fun lowerPatternBindings(
        pattern: CfirPattern,
        initializerValue: ChirValue,
        source: CfirElement,
        emitNoBindingOperation: Boolean,
    ) {
        val projections = pattern.tupleFieldBindingProjections(initializerValue.type)
        if (projections != null) {
            if (projections.isEmpty()) {
                if (emitNoBindingOperation) {
                    emitOtherValue(
                        operation = Cfir2ChirOperation.CFIR_LET_PATTERN,
                        source = source,
                        operands = listOf(initializerValue),
                        resultType = null,
                        attributes = patternAttributes(pattern),
                    )
                }
                return
            }
            projections.forEach { projection ->
                val bindingType = typeMapper.mapTypeRef(projection.binding.returnTypeRef)
                val value = if (projection.path.isEmpty()) {
                    initializerValue
                } else {
                    val fieldType = ChirTypeRelations.projectFieldType(initializerValue.type, projection.path)?.resultType
                        ?: throw Cfir2ChirConversionException(
                            "tuple pattern path ${projection.path} is invalid for ${initializerValue.type.renderName}",
                            projection.binding,
                        )
                    if (!ChirTypeRelations.areEquivalent(fieldType, bindingType)) {
                        throw Cfir2ChirConversionException(
                            "tuple pattern binding type ${bindingType.renderName} does not match field type ${fieldType.renderName}",
                            projection.binding,
                        )
                    }
                    val fieldId = builder.nextId("pattern_field")
                    builder.emit(
                        ChirFieldExpression(
                            semanticId = fieldId,
                            base = initializerValue,
                            path = projection.path,
                            resultType = bindingType,
                        ),
                    )
                    ChirLocalValue(fieldId, bindingType, fieldId.value)
                }
                lowerLocalBindingVariable(projection.binding, value, projection.binding)
            }
            return
        }

        val bindings = pattern.bindingVariables()
        if (bindings.isEmpty()) {
            if (emitNoBindingOperation) {
                emitOtherValue(
                    operation = Cfir2ChirOperation.CFIR_LET_PATTERN,
                    source = source,
                    operands = listOf(initializerValue),
                    resultType = null,
                    attributes = patternAttributes(pattern),
                )
            }
            return
        }

        bindings.forEachIndexed { index, binding ->
            val bindingType = typeMapper.mapTypeRef(binding.returnTypeRef)
            val value = if (bindings.size == 1) {
                initializerValue
            } else {
                patternExtractValue(pattern, initializerValue, bindingType, index, binding)
            }
            lowerLocalBindingVariable(binding, value, binding)
        }
    }

    /**
     * 为 pattern binding 提取容器中的第 [index] 个值。
     *
     * 容器是 `ChirTupleType` 且对应位置类型与 binding 匹配时，降级为
     * `chir.tuple_extract` intrinsic（下标常量 + 期望元素类型）；
     * 其余形态保留为 `cfir.pattern_extract` 占位并记录 binding index。
     */
    private fun patternExtractValue(
        pattern: CfirPattern,
        containerValue: ChirValue,
        bindingType: ChirTypeRef,
        index: Int,
        source: CfirElement,
    ): ChirValue {
        val tupleType = (containerValue.type as? ChirResolvedTypeRef)?.type as? ChirTupleType
        if (tupleType != null && index < tupleType.elementTypes.size &&
            tupleType.elementTypes[index] == bindingType
        ) {
            val intType = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
            val expressionId = builder.nextId("tuple_extract_$index")
            builder.emit(
                ChirOtherExpression(
                    semanticId = expressionId,
                    operation = ChirOtherOperation.TUPLE_EXTRACT.canonicalName,
                    operands =
                        listOf(
                            containerValue,
                            ChirConstantValue(
                                semanticId = builder.nextId("tuple_index"),
                                type = intType,
                                constant = ChirConstant.Integer(BigInteger.valueOf(index.toLong())),
                            ),
                        ),
                    resultType = bindingType,
                ),
            )
            return bindingType.valueOrNull(expressionId)
                ?: throw Cfir2ChirConversionException("pattern binding extract produced no value", source)
        }
        return emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_PATTERN_EXTRACT,
            source = source,
            operands = listOf(containerValue),
            resultType = bindingType,
            attributes = patternAttributes(pattern) + attributes("cfir.binding.index" to index.toString()),
        ) ?: throw Cfir2ChirConversionException("pattern binding extract produced no value", source)
    }

    /**
     * 将真实进入作用域的 CFIR 局部绑定降为 CHIR 地址。
     *
     * 外层 pattern 容器不占用可读写 slot；所有读写都绑定到 CFIR 解析后的 binding symbol。
     */
    private fun lowerLocalBindingVariable(
        variable: CfirVariable,
        initializerValue: ChirValue?,
        source: CfirElement,
    ): ChirValue? {
        val declaration = DefaultChirVariableDeclaration(
            semanticId = components.declarationId(variable.symbol),
            name = variable.nameForChir(),
            type = typeMapper.mapTypeRef(variable.returnTypeRef),
            mutable = variable.isVar,
        )
        val allocaId = builder.nextId("alloca")
        val previousLocal = storage.getLocalVariableOrNull(variable.symbol)
        val localVariable = ChirLocalVariableHeader(
            declaration = previousLocal?.declaration ?: declaration,
            ownerFunctionId = header.semanticId,
            addressSemanticId = allocaId,
        )
        if (previousLocal == null) {
            storage.registerLocalVariable(variable.symbol, localVariable)
        } else {
            storage.replaceLocalVariableAddress(variable.symbol, previousLocal, localVariable)
        }
        val addressValue = localVariable.asAddressValue()
        builder.emit(
            ChirMemoryExpression(
                semanticId = allocaId,
                operation = "alloca",
                address = ChirConstantValue(
                    semanticId = builder.nextId("alloca_count"),
                    type = ChirResolvedTypeRef(ChirPrimitiveType.INT32),
                    constant = ChirConstant.Integer(BigInteger.ONE),
                ),
                resultType = addressValue.type,
            ),
        )

        initializerValue ?: return null
        emitStore(
            targetAddress = localVariable.asAddressValue(),
            value = initializerValue,
            source = source,
            allowImmutableInitialization = true,
        )
        return null
    }

    /**
     * 分派 lowering 各类 CFIR 表达式。
     */
    private fun lowerExpression(expression: CfirExpression): ChirValue? =
        when (expression) {
            is CfirErrorExpression -> {
                throw Cfir2ChirConversionException(
                    "error CFIR expression cannot be lowered to CHIR: ${expression.diagnostic.reason}",
                    expression,
                )
            }

            is CfirLazyExpression -> {
                throw Cfir2ChirConversionException(
                    "lazy CFIR expression must be materialized before CHIR lowering",
                    expression,
                )
            }

            is CfirAnnotationCall -> {
                lowerAnnotationCall(expression)
            }

            is CfirAnnotation -> {
                lowerAnnotation(expression)
            }

            is CfirLiteralExpression -> {
                lowerLiteralExpression(expression)
            }

            is CfirConstantValueExpression -> {
                Cfir2ChirConstantConverter(typeMapper).evaluated(expression.constantValue, expression)?.let {
                    ChirConstantValue(builder.nextElementId("evaluated_constant", expression), it.type, it.constant)
                }
            }

            is CfirStringInterpolation -> {
                lowerStringInterpolation(expression)
            }

            is CfirFunctionCall -> {
                lowerFunctionCall(expression)
            }

            is CfirNamedAccessExpression -> {
                lowerNamedAccessExpression(expression)
            }

            is CfirSuperReceiverExpression -> {
                lowerSuperReceiverExpression(expression)
            }

            is CfirInaccessibleReceiverExpression -> {
                lowerInaccessibleReceiverExpression(expression)
            }

            is CfirThisReceiverExpression -> {
                lowerThisReceiverExpression(expression)
            }

            is CfirQualifiedAccessExpression -> {
                lowerQualifiedAccessExpression(expression)
            }

            is CfirComparisonExpression -> {
                lowerComparisonExpression(expression)
            }

            is CfirAssignment -> {
                lowerAssignmentExpression(expression)
                null
            }

            is CfirIfExpression -> {
                lowerIfExpression(expression)
            }

            is CfirForInExpression -> {
                lowerForInExpression(expression)
            }

            is CfirLoopExpression -> {
                lowerLoopExpression(expression)
            }

            is CfirMatchExpression -> {
                lowerMatchExpression(expression)
            }

            is CfirTryExpression -> {
                lowerTryExpression(expression)
            }

            is CfirThrowExpression -> {
                lowerThrowExpression(expression)
                null
            }

            is CfirReturnExpression -> {
                lowerReturnExpression(expression)
                null
            }

            is CfirBreakExpression -> {
                lowerBreakExpression(expression)
                null
            }

            is CfirContinueExpression -> {
                lowerContinueExpression(expression)
                null
            }

            is CfirBlock -> {
                lowerBlock(expression)
            }

            is CfirBinaryOp -> {
                lowerBinaryOpExpression(expression)
            }

            is CfirTypeConversion -> {
                lowerTypeConversion(expression)
            }

            is CfirTypeOperator -> {
                lowerTypeOperator(expression)
            }

            is CfirLetPatternExpression -> {
                lowerLetPatternExpression(expression)
            }

            is CfirArrayLiteral -> {
                lowerArrayLiteral(expression)
            }

            is CfirTupleLiteral -> {
                lowerTupleLiteral(expression)
            }

            is CfirRangeExpression -> {
                lowerRangeExpression(expression)
            }

            is CfirSubscriptExpression -> {
                lowerSubscriptExpression(expression)
            }

            is CfirAnonymousFunctionExpression -> {
                lowerAnonymousFunctionExpression(expression)
            }

            is CfirIncrementDecrementExpression -> {
                lowerIncrementDecrementExpression(expression)
            }

            is CfirOptionalExpression -> {
                lowerWrappedExpression(expression, Cfir2ChirOperation.CFIR_OPTIONAL)
            }

            is CfirOptionalChainExpression -> {
                lowerWrappedExpression(expression, Cfir2ChirOperation.CFIR_OPTIONAL_CHAIN)
            }

            is CfirInoutArgumentExpression -> {
                lowerWrappedExpression(expression, Cfir2ChirOperation.CFIR_INOUT_ARGUMENT)
            }

            is CfirNamedArgumentExpression -> {
                lowerNamedArgumentExpression(expression)
            }

            is CfirIfAvailableExpression -> {
                lowerIfAvailableExpression(expression)
            }

            is CfirAugmentedAssignment -> {
                lowerAugmentedAssignmentExpression(expression)
            }

            is CfirWrappedExpression -> {
                lowerWrappedExpression(expression, Cfir2ChirOperation.CFIR_QUALIFIED_ACCESS)
            }

            is CfirPerformExpression -> {
                lowerUnaryCfirExpression(expression, expression.expression, Cfir2ChirOperation.CFIR_PERFORM)
            }

            is CfirResumeExpression -> {
                lowerResumeExpression(expression)
            }

            is CfirSpawnExpression -> {
                lowerSpawnExpression(expression)
            }

            is CfirSynchronizedExpression -> {
                lowerSynchronizedExpression(expression)
            }

            is CfirUnsafeExpression -> {
                lowerUnaryCfirExpression(expression, expression.body, Cfir2ChirOperation.CFIR_UNSAFE)
            }

            is CfirQuoteExpression -> {
                lowerQuoteExpression(expression)
            }

            is CfirSmartCastExpression -> {
                lowerSmartCastExpression(expression)
            }

            is CfirCatch -> {
                lowerCatchExpression(expression)
            }

            is CfirHandleClause -> {
                lowerHandleClause(expression)
            }

            is CfirMatchBranch -> {
                lowerMatchBranch(expression)
            }

            else -> {
                throw Cfir2ChirConversionException(
                    "unsupported CFIR expression for CHIR body lowering: ${expression::class.qualifiedName}",
                    expression,
                )
            }
        }

    /**
     * Lower 字面量表达式。Unit 是可参与聚合与参数传递的 CHIR 值，不能与无值的 Void 混淆。
     */
    private fun lowerLiteralExpression(expression: CfirLiteralExpression): ChirValue? =
        Cfir2ChirConstantConverter(typeMapper).literal(expression)?.let {
            ChirConstantValue(builder.nextElementId("literal", expression), it.type, it.constant)
        }

    /**
     * Lower 注解调用，保留注解类型和包含声明信息。
     */
    private fun lowerAnnotationCall(expression: CfirAnnotationCall): ChirValue? {
        val operands = expression.argumentList.arguments.mapValueOperands("annotation argument")
        return emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_ANNOTATION_CALL,
            source = expression,
            operands = operands,
            resultType = expression.resultTypeOrNull(),
            attributes =
                referenceAttributes(expression.calleeReference) +
                    attributes(
                        "cfir.annotation.type" to expression.typeRef.renderName(),
                        "cfir.containingDeclaration" to expression.containingDeclarationSymbol.debugName,
                    ),
        )
    }

    /**
     * Lower 注解表达式，保留注解类型与参数值。
     */
    private fun lowerAnnotation(expression: CfirAnnotation): ChirValue? =
        emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_ANNOTATION,
            source = expression,
            operands = expression.arguments.filterIsInstance<CfirExpression>().mapValueOperands("annotation element"),
            resultType = expression.resultTypeOrNull(),
            attributes = attributes("cfir.annotation.type" to expression.typeRef.renderName()),
        )

    /**
     * Lower 字符串插值表达式。
     *
     * 降级为平台中立的字符串构建 intrinsic 序列：
     * `chir.string_build`（创建构建器）→ 按插值顺序对每个片段
     * `chir.string_append` → `chir.string_result`（取结果字符串）。
     * 构建器载体类型为 `chir.StringBuilder` 命名类型，由后端映射为
     * 平台实现（JVM StringBuilder / LLVM 运行时调用）。
     */
    private fun lowerStringInterpolation(expression: CfirStringInterpolation): ChirValue? {
        val resultType = expression.requireResultType()
        val builderType = ChirResolvedTypeRef(ChirNamedType("chir.StringBuilder"))
        val buildId = builder.nextElementId("string_build", expression)
        builder.emit(
            ChirOtherExpression(
                semanticId = buildId,
                operation = ChirOtherOperation.STRING_BUILD.canonicalName,
                operands = emptyList(),
                resultType = builderType,
            ),
        )
        val builderValue = builder.resultValueOf(buildId)
        expression.parts.forEach { part ->
            val partValue =
                lowerExpression(part)
                    ?: throw Cfir2ChirConversionException("string interpolation part does not produce a value", part)
            builder.emit(
                ChirOtherExpression(
                    semanticId = builder.nextElementId("string_append", expression),
                    operation = ChirOtherOperation.STRING_APPEND.canonicalName,
                    operands = listOf(builderValue, partValue),
                    resultType = null,
                ),
            )
        }
        val resultId = builder.nextElementId("string_result", expression)
        builder.emit(
            ChirOtherExpression(
                semanticId = resultId,
                operation = ChirOtherOperation.STRING_RESULT.canonicalName,
                operands = listOf(builderValue),
                resultType = resultType,
            ),
        )
        return resultType.valueOrNull(resultId)
    }

    /**
     * Lower 已解析的名称访问，区分成员字段访问、本地变量、参数和函数引用。
     *
     * 成员字段访问（携带 receiver 且解析到字段 symbol）降级为 `jvm.getfield`：
     * owner 由 receiver 静态类型推导，字段名/类型来自字段 header，
     * 与 JVM 后端 `emitJvmGetField` 的 ABI 契约对齐。
     * 其余成员访问（如成员函数引用、未知字段）保留为 `cfir.member_access` 占位。
     */
    private fun lowerNamedAccessExpression(expression: CfirNamedAccessExpression): ChirValue {
        val reference =
            expression.calleeReference as? CfirResolvedNamedReference
                ?: throw Cfir2ChirConversionException("named access must be resolved before CHIR lowering", expression)

        val staticField = storage.getVariableOrNull(reference.resolvedSymbol)
        if (staticField?.declaration?.staticOwnerId != null) {
            val symbol = reference.resolvedSymbol as? CfirVariableSymbol<*>
                ?: throw Cfir2ChirConversionException("static storage must refer to a variable", expression)
            // Resolved CFIR static receivers are compile-time qualifiers or tower
            // receivers, never runtime values. Storage uses declaration identity.
            return lowerLocalVariableAccess(symbol, expression)
        }
        if (expression.dispatchReceiver != null || expression.explicitReceiver != null) {
            memberFieldAccessOrNull(expression, reference)?.let { return it }
            return emitOtherValue(
                operation = Cfir2ChirOperation.CFIR_MEMBER_ACCESS,
                source = expression,
                operands = expression.receiverOperands(),
                resultType = expression.requireResultType(),
                attributes = referenceAttributes(expression.calleeReference),
            ) ?: throw Cfir2ChirConversionException("member access produced no value", expression)
        }
        return valueForResolvedReference(reference, expression)
    }

    /**
     * 尝试把成员字段访问降级为 `jvm.getfield` intrinsic。
     *
     * 仅当解析目标是已登记的字段 header、且 receiver 表达式产出 CHIR 值时降级。
     * `jvm.owner` 取 receiver 静态类型的名义声明身份，
     * `jvm.name`/`jvm.descriptor` 来自字段声明；不满足条件时返回 null 保留占位。
     */
    private fun memberFieldAccessOrNull(
        expression: CfirNamedAccessExpression,
        reference: CfirResolvedNamedReference,
    ): ChirValue? {
        val variableHeader = storage.getVariableOrNull(reference.resolvedSymbol) ?: return null
        val receiver =
            lowerExpression(expression.dispatchReceiver ?: expression.explicitReceiver ?: return null)
                ?: return null
        val resultType = expression.requireResultType()
        if (resultType != variableHeader.declaration.type) return null
        val ownerInternalName = jvmOwnerInternalNameOrNull(receiver.type) ?: return null

        val expressionId = builder.nextElementId("getfield", expression)
        builder.emit(
            ChirOtherExpression(
                semanticId = expressionId,
                operation = "jvm.getfield",
                operands = listOf(receiver),
                resultType = resultType,
                attributes =
                    setOf(
                        ChirStringAttribute("jvm.owner", ownerInternalName),
                        ChirStringAttribute("jvm.name", variableHeader.declaration.name),
                    ),
            ),
        )
        return resultType.valueOrNull(expressionId)
    }

    /**
     * 把 class-like receiver 静态类型转换为 JVM owner internal name。
     *
     * 只接受点分名称的 [ChirClassType]/[ChirStructType]/[ChirNamedType]/[ChirEnumType]；
     * 其它类型（元组、函数、泛型参数等）没有可推导的 classfile owner，返回 null。
     */
    private fun jvmOwnerInternalNameOrNull(typeRef: ChirTypeRef): String? {
        val type = (typeRef as? ChirResolvedTypeRef)?.type ?: return null
        return when (type) {
            is ChirRefType -> jvmOwnerInternalNameOrNull(type.referencedType)
            is ChirClassType -> type.declarationId.qualifiedName.replace('.', '/')
            is ChirStructType -> type.declarationId.qualifiedName.replace('.', '/')
            is ChirEnumType -> type.declarationId.qualifiedName.replace('.', '/')
            is ChirNamedType -> type.renderName.takeIf { '.' in it }?.replace('.', '/')
            else -> null
        }
    }

    /**
     * Lower qualified access，并把接收者值作为 CFIR 专有操作数保留下来。
     */
    private fun lowerQualifiedAccessExpression(expression: CfirQualifiedAccessExpression): ChirValue {
        val symbol = (expression.calleeReference as? CfirResolvedNamedReference)?.resolvedSymbol as? CfirVariableSymbol<*>
        if (symbol != null && storage.getVariableOrNull(symbol)?.declaration?.staticOwnerId != null) {
            return lowerLocalVariableAccess(symbol, expression)
        }
        return emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_QUALIFIED_ACCESS,
            source = expression,
            operands = expression.receiverOperands(),
            resultType = expression.requireResultType(),
            attributes = referenceAttributes(expression.calleeReference),
        ) ?: throw Cfir2ChirConversionException("qualified access produced no value", expression)
    }

    /**
     * super 共享当前实例的 ABI 形参，再显式转换到已解析的父类型视图。
     *
     * 与官方 TranslateThisOrSuperRefAsLeftValue 一致，不创建新的 this 身份；
     * 缺少实例形参的静态上下文由接收者不变量检查拒绝。
     */
    private fun lowerSuperReceiverExpression(expression: CfirSuperReceiverExpression): ChirValue =
        adaptDispatchReceiver(
            currentDispatchReceiverValue(header.receiverOwnerSymbol, expression),
            expression.requireResultType(),
            expression,
        )

    /**
     * Lower this 接收者表达式。
     */
    private fun lowerThisReceiverExpression(expression: CfirThisReceiverExpression): ChirValue {
        return currentDispatchReceiverValue(expression.calleeReference.boundSymbol, expression).also { receiver ->
            val resultType = expression.requireResultType()
            if (!ChirTypeRelations.areEquivalent(receiver.type, resultType)) {
                throw Cfir2ChirConversionException(
                    "this receiver type ${resultType.renderName} does not match ABI receiver ${receiver.type.renderName}",
                    expression,
                )
            }
        }
    }

    /**
     * Lower 不可访问接收者表达式，并保留接收者种类。
     */
    private fun lowerInaccessibleReceiverExpression(expression: CfirInaccessibleReceiverExpression): ChirValue =
        emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_INACCESSIBLE_RECEIVER,
            source = expression,
            operands = emptyList(),
            resultType = expression.requireResultType(),
            attributes =
                thisReferenceAttributes(expression.calleeReference) +
                    attributes("cfir.receiver.kind" to expression.kind.name),
        ) ?: throw Cfir2ChirConversionException("inaccessible receiver expression produced no value", expression)

    /**
     * Lower 函数调用。
     *
     * - 无接收者的普通直接调用生成 `ChirCallExpression`；
     * - 被调函数是本包已登记 header 的成员函数（header 携带 `receiverType`）时，
     *   把 dispatch receiver 值作为第一个实参生成 `ChirCallExpression`，
     *   后端按 `ChirFunctionType.receiverType` 走实例调用路径（JVM `invokevirtual` 族）；
     * - 其余带接收者或特殊 origin 的调用保留为 CFIR 专有操作。
     */
    private fun lowerFunctionCall(functionCall: CfirFunctionCall): ChirValue? {
        if (functionCall.origin.isConstructorDelegation) {
            throw Cfir2ChirConversionException("constructor delegation must be the first constructor statement", functionCall)
        }
        if ((functionCall.calleeReference as? CfirResolvedNamedReference)?.resolvedSymbol is CfirConstructorSymbol) {
            return lowerObjectConstruction(functionCall)
        }
        (functionCall.calleeReference as? CfirResolvedBuiltinOperatorReference)?.let {
            return lowerBuiltinOperator(functionCall, it)
        }
        val resultType = functionCall.resultTypeOrNull()
            ?: (functionCall.calleeReference as? CfirResolvedNamedReference)
                ?.resolvedSymbol
                ?.let(storage::getFunctionHeaderOrNull)
                ?.returnType
            ?: throw Cfir2ChirConversionException("function call result type is missing", functionCall)

        val resolvedReference = functionCall.calleeReference as? CfirResolvedNamedReference
        val targetSymbol = resolvedReference?.resolvedSymbol as? CfirCallableSymbol<*>
        val targetHeader = targetSymbol?.let(storage::getFunctionHeaderOrNull)
        val targetDeclaration = targetSymbol?.cfir as? CfirCallableDeclaration
        val targetIsStatic = targetHeader?.isStatic ?: (targetDeclaration?.status?.isStatic == true)
        val targetHasDispatchReceiver = targetHeader?.dispatchReceiverParameter != null ||
                (targetHeader == null && !targetIsStatic && targetDeclaration?.dispatchReceiverType != null &&
                        targetDeclaration !is CfirEnumConstructor)
        val dispatchReceiverExpression = functionCall.dispatchReceiver
        val explicitReceiverExpression = functionCall.explicitReceiver
        val receiverExpression = dispatchReceiverExpression ?: explicitReceiverExpression
        fun lowerCallReceiver(expression: CfirExpression): ChirValue? =
            if (targetHasDispatchReceiver && expression is CfirSuperReceiverExpression) {
                currentDispatchReceiverValue(header.receiverOwnerSymbol, expression)
            } else {
                lowerExpression(expression)
            }
        val loweredDispatchReceiver = dispatchReceiverExpression?.let(::lowerCallReceiver)
        val loweredExplicitReceiver = explicitReceiverExpression?.let { expression ->
            if (expression === dispatchReceiverExpression) {
                loweredDispatchReceiver
            } else {
                lowerCallReceiver(expression)
            }
        }
        val dispatchReceiver = if (targetHasDispatchReceiver) {
            when {
                dispatchReceiverExpression != null -> loweredDispatchReceiver
                explicitReceiverExpression != null -> loweredExplicitReceiver
                else -> {
                    val targetOwner = targetHeader?.receiverOwnerSymbol
                    if (targetOwner != null && targetOwner === header.receiverOwnerSymbol) {
                        currentDispatchReceiverValue(targetOwner, functionCall)
                    } else {
                        throw Cfir2ChirConversionException(
                            "instance call ${resolvedReference?.name} has no dispatch receiver value",
                            functionCall,
                        )
                    }
                }
            } ?: throw Cfir2ChirConversionException(
                "instance call ${resolvedReference?.name} receiver does not produce a CHIR value",
                functionCall,
            )
        } else {
            null
        }
        val adaptedDispatchReceiver = dispatchReceiver?.let { receiver ->
            val expectedReceiverType = targetHeader?.dispatchReceiverParameter?.type
                ?: targetDeclaration?.dispatchReceiverType?.let(typeMapper::mapConeTypeRef)
                ?: throw Cfir2ChirConversionException(
                    "instance call ${resolvedReference?.name} has no resolved dispatch receiver type",
                    functionCall,
                )
            adaptDispatchReceiver(receiver, expectedReceiverType, functionCall)
        }
        val arguments = functionCall.argumentList.arguments.mapValueOperands("function call argument")
        val callArguments = listOfNotNull(adaptedDispatchReceiver) + arguments
        val callee = resolvedReference?.let {
            valueForCallableReference(it, functionCall, callArguments, resultType)
        }
        val hasRuntimeReceiverOperand = functionCall.dispatchReceiver != null || functionCall.explicitReceiver != null
        val useDirectCall = callee != null && functionCall.origin.isRegularCallableInvocation &&
                (targetHasDispatchReceiver || targetIsStatic || !hasRuntimeReceiverOperand)
        val thisType = when {
            targetHasDispatchReceiver -> checkNotNull(adaptedDispatchReceiver).type
            targetIsStatic -> receiverExpression?.resultTypeOrNull()
                ?: targetHeader?.ownerType
                ?: targetHeader?.receiverOwnerSymbol
                    ?.takeIf { it === header.receiverOwnerSymbol }
                    ?.let { header.ownerType }
            else -> null
        }
        val isSuperCall = dispatchReceiverExpression is CfirSuperReceiverExpression ||
                explicitReceiverExpression is CfirSuperReceiverExpression
        val targetFunction = targetDeclaration as? CfirFunction
        val virtualMethodContext = if (
            !isSuperCall && targetHasDispatchReceiver && targetFunction != null &&
            (targetFunction.status.isOpen || targetFunction.status.isAbstract || targetFunction.status.isOverride)
        ) {
            val originalFunctionType = targetHeader?.functionType?.type as? ChirFunctionType
                ?: run {
                    val receiverType = targetFunction.dispatchReceiverType?.let(typeMapper::mapConeTypeRef)
                        ?: targetHeader?.dispatchReceiverParameter?.type
                        ?: throw Cfir2ChirConversionException(
                            "virtual method ${targetFunction.symbol.name} has no dispatch receiver type",
                            functionCall,
                        )
                    ChirFunctionType(
                        parameterTypes = listOf(receiverType) + targetFunction.valueParameters.map {
                            typeMapper.mapTypeRef(it.returnTypeRef)
                        },
                        returnType = typeMapper.mapTypeRef(targetFunction.returnTypeRef),
                    )
                }
            ChirVirtualMethodContext(
                sourceCodeIdentifier = targetFunction.symbol.name.asString(),
                originalFunctionType = originalFunctionType,
                genericTypeParameters = targetHeader?.genericTypeParameters
                    ?: typeMapper.mapTypeParameters(targetFunction.typeParameters),
            )
        } else {
            null
        }

        val expressionId = builder.nextElementId("call", functionCall)
        if (useDirectCall) {
            builder.emit(
                ChirCallExpression(
                    semanticId = expressionId,
                    callee = checkNotNull(callee),
                    arguments = if (virtualMethodContext == null) callArguments else arguments,
                    resultType = resultType,
                    isSuperCall = isSuperCall,
                    instantiatedTypeArguments = functionCall.typeArguments.map(typeMapper::mapTypeRef),
                    thisType = thisType,
                    virtualMethodContext = virtualMethodContext,
                    dispatchReceiver = virtualMethodContext?.let { checkNotNull(adaptedDispatchReceiver) },
                ),
            )
            return resultType.valueOrNull(expressionId)
        }

        val receiverOperands = listOfNotNull(loweredDispatchReceiver, loweredExplicitReceiver)
        val operands = buildList {
            if (callee != null) add(callee)
            addAll(receiverOperands)
            addAll(arguments)
        }
        builder.emit(
            ChirOtherExpression(
                semanticId = expressionId,
                operation = Cfir2ChirOperation.CFIR_CALL_WITH_RECEIVER.canonicalName,
                operands = operands,
                resultType = resultType,
                attributes =
                    referenceAttributes(functionCall.calleeReference) +
                        attributes(
                            "cfir.call.origin" to functionCall.origin.name,
                            "cfir.call.fallbackReason" to
                                buildString {
                                    if (callee == null) append("unresolved-callee")
                                    if (functionCall.dispatchReceiver != null) append("|dispatch-receiver")
                                    if (functionCall.explicitReceiver != null) append("|explicit-receiver")
                                },
                            "cfir.call.trailingLambda" to functionCall.hasTrailingLambda.toString(),
                            "cfir.call.varraySize" to (functionCall.varraySizeLiteral ?: ""),
                        ),
            ),
        )
        return resultType.valueOrNull(expressionId)
    }

    /** 已解析的内建运算直接消费绑定身份；用户 operator 继续走真实 callable 调用。 */
    private fun lowerBuiltinOperator(call: CfirFunctionCall, reference: CfirResolvedBuiltinOperatorReference): ChirValue? {
        val signature = reference.signature
        val operation = signature.operation
        val receiver = checkNotNull(call.explicitReceiver ?: call.dispatchReceiver)
        val left = lowerExpression(receiver)
        if (!builder.hasOpenCurrentBlock) return null
        val leftValue = checkNotNull(left)
        val resultType = call.requireResultType()
        if (operation == BuiltinPrimitiveOperatorOperation.LOGICAL_AND || operation == BuiltinPrimitiveOperatorOperation.LOGICAL_OR) {
            val shortPred = builder.currentBlockId
            val rhsId = builder.nextId("builtin_logic_rhs")
            val mergeId = builder.nextId("builtin_logic_merge")
            val isAnd = operation == BuiltinPrimitiveOperatorOperation.LOGICAL_AND
            builder.terminate(ChirConditionalBranchTerminator(
                semanticId = builder.nextId("builtin_logic"), condition = leftValue,
                trueTargetBlockId = if (isAnd) rhsId else mergeId,
                falseTargetBlockId = if (isAnd) mergeId else rhsId,
            ))
            builder.enterBlock(rhsId, "builtin_logic_rhs")
            val right = lowerExpression(call.argumentList.arguments.single())
            val rhsPred = builder.currentBlockId
            val rhsFallsThrough = builder.hasOpenCurrentBlock
            if (rhsFallsThrough) builder.terminate(ChirBranchTerminator(builder.nextId("builtin_logic_rhs_exit"), mergeId))
            builder.enterBlock(mergeId, "builtin_logic_merge")
            val shortValue = ChirConstantValue(builder.nextElementId("builtin_logic_short", call), resultType, ChirConstant.Bool(!isAnd))
                .withPredecessor(shortPred)
            if (!rhsFallsThrough) return shortValue
            return emitOtherValue(ChirOtherOperation.PHI, call,
                listOf(shortValue, checkNotNull(right).withPredecessor(rhsPred)), resultType)
        }
        val id = builder.nextElementId("builtin_operator", call)
        if (signature.parameterKinds.isEmpty()) {
            val operator = when (operation) {
                BuiltinPrimitiveOperatorOperation.NEGATE -> if (signature.receiverKind.isFloat) ChirUnaryOperator.FLOAT_NEG else ChirUnaryOperator.INT_NEG
                BuiltinPrimitiveOperatorOperation.NOT -> if (signature.receiverKind == PrimitiveTypeKind.BOOLEAN) ChirUnaryOperator.LOGICAL_NOT else ChirUnaryOperator.BIT_NOT
                else -> error("A unary builtin has an invalid operation: $operation")
            }
            builder.emit(ChirUnaryExpression(id, operator.canonicalName, leftValue, resultType))
        } else {
            val right = lowerExpression(call.argumentList.arguments.single())
            if (!builder.hasOpenCurrentBlock) return null
            val unsigned = signature.receiverKind in setOf(PrimitiveTypeKind.UINT8, PrimitiveTypeKind.UINT16,
                PrimitiveTypeKind.UINT32, PrimitiveTypeKind.UINT64, PrimitiveTypeKind.UINT_NATIVE, PrimitiveTypeKind.RUNE)
            val floating = signature.receiverKind.isFloat
            val operator = when (operation) {
                BuiltinPrimitiveOperatorOperation.ADD -> ChirBinaryOperator.ADD
                BuiltinPrimitiveOperatorOperation.SUBTRACT -> ChirBinaryOperator.SUB
                BuiltinPrimitiveOperatorOperation.MULTIPLY -> ChirBinaryOperator.MUL
                BuiltinPrimitiveOperatorOperation.DIVIDE -> if (unsigned) ChirBinaryOperator.UNSIGNED_DIV else ChirBinaryOperator.SIGNED_DIV
                BuiltinPrimitiveOperatorOperation.REMAINDER -> if (unsigned) ChirBinaryOperator.UNSIGNED_REM else ChirBinaryOperator.SIGNED_REM
                BuiltinPrimitiveOperatorOperation.POWER -> ChirBinaryOperator.POWER
                BuiltinPrimitiveOperatorOperation.BIT_AND -> ChirBinaryOperator.BIT_AND
                BuiltinPrimitiveOperatorOperation.BIT_OR -> ChirBinaryOperator.BIT_OR
                BuiltinPrimitiveOperatorOperation.BIT_XOR -> ChirBinaryOperator.BIT_XOR
                BuiltinPrimitiveOperatorOperation.SHIFT_LEFT -> ChirBinaryOperator.SHIFT_LEFT
                BuiltinPrimitiveOperatorOperation.SHIFT_RIGHT -> if (unsigned) ChirBinaryOperator.UNSIGNED_SHIFT_RIGHT else ChirBinaryOperator.SIGNED_SHIFT_RIGHT
                BuiltinPrimitiveOperatorOperation.EQUAL -> if (floating) ChirBinaryOperator.FLOAT_EQUAL else ChirBinaryOperator.EQUAL
                BuiltinPrimitiveOperatorOperation.NOT_EQUAL -> if (floating) ChirBinaryOperator.FLOAT_NOT_EQUAL else ChirBinaryOperator.NOT_EQUAL
                BuiltinPrimitiveOperatorOperation.LESS -> if (floating) ChirBinaryOperator.FLOAT_LESS else if (unsigned) ChirBinaryOperator.UNSIGNED_LESS else ChirBinaryOperator.SIGNED_LESS
                BuiltinPrimitiveOperatorOperation.LESS_EQUAL -> if (floating) ChirBinaryOperator.FLOAT_LESS_OR_EQUAL else if (unsigned) ChirBinaryOperator.UNSIGNED_LESS_OR_EQUAL else ChirBinaryOperator.SIGNED_LESS_OR_EQUAL
                BuiltinPrimitiveOperatorOperation.GREATER -> if (floating) ChirBinaryOperator.FLOAT_GREATER else if (unsigned) ChirBinaryOperator.UNSIGNED_GREATER else ChirBinaryOperator.SIGNED_GREATER
                BuiltinPrimitiveOperatorOperation.GREATER_EQUAL -> if (floating) ChirBinaryOperator.FLOAT_GREATER_OR_EQUAL else if (unsigned) ChirBinaryOperator.UNSIGNED_GREATER_OR_EQUAL else ChirBinaryOperator.SIGNED_GREATER_OR_EQUAL
                else -> error("A binary builtin has an invalid operation: $operation")
            }
            builder.emit(ChirBinaryExpression(id, operator.canonicalName, leftValue, checkNotNull(right), resultType))
        }
        return resultType.valueOrNull(id)
    }

    /**
     * 尝试把 primitive 上的双元运算符调用降级为 [ChirBinaryExpression]。
     *
     * CFIR 把 `a + b` 解析为 `a.*operator_plus*(b)` 运算符调用
     * （origin=Operator，left 在 explicitReceiver，right 是唯一实参）；
     * primitive carrier 上没有用户可见的运算符重载，该调用唯一正确的
     * JVM 语义就是指令级二元运算。这里按运算符约定名映射为 CHIR 二元
     * 操作符并要求左右操作数类型一致；结果类型为 bool 的比较走 CHIR
     * 比较操作符，其余沿用操作数类型。
     * 非 primitive 操作数或未映射的运算符返回 null，由调用方保留占位
     * （用户自定义运算符重载走正常函数调用路径）。
     */
    private fun primitiveOperatorBinaryOrNull(
        functionCall: CfirFunctionCall,
        arguments: List<ChirValue>,
        resultType: ChirTypeRef,
    ): ChirValue? {
        if (functionCall.origin != CfirFunctionCallOrigin.Operator) return null
        if (functionCall.dispatchReceiver != null) return null
        // 内建 primitive 运算符的 calleeReference 不解析到 symbol（BuiltinPrimitiveOperators
        // 在类型系统层直接完成），名字保留在 CfirNamedReference 上。
        val operatorName = (functionCall.calleeReference as? CfirNamedReference)?.name?.asString() ?: return null
        val chirOperator =
            when (operatorName) {
                "*operator_plus" -> "+"
                "*operator_minus" -> "-"
                "*operator_times" -> "*"
                "*operator_div" -> "/"
                "*operator_rem" -> "%"
                "*operator_and" -> "and"
                "*operator_or" -> "or"
                "*operator_xor" -> "xor"
                "*operator_left_shift" -> "shl"
                "*operator_right_shift" -> "ashr"
                "*operator_equals" -> "=="
                "*operator_not_equals" -> "!="
                "*operator_compare_lt" -> "<"
                "*operator_compare_lteq" -> "<="
                "*operator_compare_gt" -> ">"
                "*operator_compare_gteq" -> ">="
                else -> return null
            }
        // 运算符调用的左操作数在 explicitReceiver，右操作数是唯一实参。
        if (arguments.size != 1) return null
        val receiverExpression = functionCall.explicitReceiver ?: return null
        val left = lowerExpression(receiverExpression) ?: return null
        val right = arguments.single()
        // 双操作数 carrier 必须一致且为数值 primitive；结果类型要么与操作数一致
        // （算术/位运算），要么为 bool（比较）。
        if (left.type != right.type) return null
        val operandPrimitive = (left.type as? ChirResolvedTypeRef)?.type as? ChirPrimitiveType ?: return null
        if (operandPrimitive !in numericOperatorPrimitives) return null
        if (left.type != resultType && resultType != ChirResolvedTypeRef(ChirPrimitiveType.BOOL)) return null

        val expressionId = builder.nextElementId("operator", functionCall)
        builder.emit(
            ChirBinaryExpression(
                semanticId = expressionId,
                operator = chirOperator,
                left = left,
                right = right,
                resultType = resultType,
            ),
        )
        return resultType.valueOrNull(expressionId)
    }

    /**
     * 支持 primitive 运算符 intrinsic 降级的 CHIR 数值类型集合。
     */
    private val numericOperatorPrimitives =
        setOf(
            ChirPrimitiveType.INT8,
            ChirPrimitiveType.INT16,
            ChirPrimitiveType.INT32,
            ChirPrimitiveType.INT64,
            ChirPrimitiveType.INT_NATIVE,
            ChirPrimitiveType.UINT8,
            ChirPrimitiveType.UINT16,
            ChirPrimitiveType.UINT32,
            ChirPrimitiveType.UINT64,
            ChirPrimitiveType.UINT_NATIVE,
            ChirPrimitiveType.FLOAT32,
            ChirPrimitiveType.FLOAT64,
            ChirPrimitiveType.RUNE,
        )

    /**
     * 尝试把成员函数调用降级为带 receiver 实参的 `ChirCallExpression`。
     *
     * 仅当全部条件满足时降级：
     * - 调用是普通 origin（`Regular`），且只携带 dispatch receiver（成员隐式 this）；
     * - callee 已解析为 `ChirFunctionValue`，其类型是携带 `receiverType` 的 `ChirFunctionType`；
     * - receiver 表达式产出 CHIR 值且类型与 header 的 receiverType 完全一致。
     *
     * 任一条件不满足时返回 null，由调用方保留为 `cfir.call_with_receiver` 占位操作。
     * 该路径消费 JVM 后端 `emitLocalReceiverFunctionCall` 的既有契约：
     * receiver 为第一实参，其余实参按函数类型参数发射。
     */
    private fun calleeMemberReceiverCallOrNull(
        functionCall: CfirFunctionCall,
        callee: ChirValue?,
        arguments: List<ChirValue>,
        resultType: ChirTypeRef,
    ): ChirValue? {
        if (callee !is ChirFunctionValue) return null
        if (functionCall.origin.name != "Regular") return null
        val dispatchReceiver = functionCall.dispatchReceiver ?: return null
        if (functionCall.explicitReceiver != null) return null

        val functionType = (callee.type as? ChirResolvedTypeRef)?.type as? ChirFunctionType ?: return null
        val receiverType = functionType.receiverType ?: return null
        val expressionId = builder.nextElementId("call", functionCall)
        val receiverValue = lowerExpression(dispatchReceiver) ?: return null
        if (receiverValue.type != receiverType) return null

        builder.emit(
            ChirCallExpression(
                semanticId = expressionId,
                callee = callee,
                arguments = listOf(receiverValue) + arguments,
                resultType = resultType,
            ),
        )
        return resultType.valueOrNull(expressionId)
    }

    /**
     * Lower 局部、全局或导入变量读取。
     */
    private fun lowerLocalVariableAccess(
        symbol: CfirVariableSymbol<*>,
        expression: CfirExpression,
    ): ChirValue {
        val localVariable = storage.getLocalVariableOrNull(symbol)
        val globalVariable = storage.getVariableOrNull(symbol)
        if (localVariable == null && globalVariable == null) {
            return importedVariableValue(symbol, expression.requireResultType())
        }
        val declaration = localVariable?.declaration ?: requireNotNull(globalVariable).declaration
        val address = localVariable?.asAddressValue() ?: requireNotNull(globalVariable).asAddressValue()
        val loadId = builder.nextElementId("load", expression)
        builder.emit(
            ChirMemoryExpression(
                semanticId = loadId,
                operation = "load",
                address = address,
                resultType = declaration.type,
            ),
        )
        val type = declaration.type
        return type.valueOrNull(loadId)
            ?: if (type == ChirResolvedTypeRef(ChirPrimitiveType.UNIT)) {
                builder.resultValueOf(loadId)
            } else {
                throw Cfir2ChirConversionException(
                    "local variable ${declaration.name} cannot be loaded as a value",
                    expression,
                )
            }
    }

    /**
     * Lower 赋值表达式：优先降为内存 store；成员字段赋值降为 `jvm.putfield`；
     * 其余成员赋值保留为 CFIR 专有操作。
     */
    private fun lowerAssignmentExpression(expression: CfirAssignment) {
        val value = expression.rValue.lowerAsValue("assignment right hand side")
        val access = expression.lValue as? CfirQualifiedAccessExpression
        val symbol = (access?.calleeReference as? CfirResolvedNamedReference)?.resolvedSymbol as? CfirVariableSymbol<*>
        val field = symbol?.let(storage::getVariableOrNull)?.declaration
        if (field != null && field.staticOwnerId != null &&
            field.staticOwnerId == staticInitializerOwner && !field.mutable
        ) {
            val sourceField = symbol.cfir as? org.cangnova.cangjie.cfir.declarations.CfirFieldVariable
                ?: throw Cfir2ChirConversionException("static initializer target must be a field", expression)
            if (sourceField.initializer != null || !ChirTypeRelations.areEquivalent(field.type, value.type)) {
                throw Cfir2ChirConversionException("invalid immutable static field initialization", expression)
            }
            builder.emit(ChirGlobalInitializeExpression(builder.nextElementId("static_initialize", expression), field.semanticId, value))
            return
        }
        val targetAddress = assignmentAddressOrNull(expression.lValue)
        if (targetAddress != null) {
            emitStore(
                targetAddress = targetAddress,
                value = value,
                source = expression,
                allowImmutableInitialization = false,
            )
            return
        }

        if (memberFieldStoreOrNull(expression, value)) return

        if (arrayStoreOrNull(expression.lValue, value, expression)) return

        val target = lowerAssignmentTargetValue(expression.lValue)
        emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_MEMBER_ASSIGN,
            source = expression,
            operands = target + value,
            resultType = null,
            attributes = attributes("cfir.assignment.target" to expression.lValue::class.qualifiedName.orEmpty()),
        )
    }

    /**
     * 尝试把成员字段赋值降级为 `jvm.putfield` intrinsic。
     *
     * 仅当赋值目标是携带 receiver 的已解析字段访问、字段 header 已登记、
     * receiver 静态类型可推导 owner 时降级；value 与字段声明类型必须一致。
     */
    private fun memberFieldStoreOrNull(
        expression: CfirAssignment,
        value: ChirValue,
    ): Boolean {
        val namedAccess = expression.lValue as? CfirNamedAccessExpression ?: return false
        val reference = namedAccess.calleeReference as? CfirResolvedNamedReference ?: return false
        val variableHeader = storage.getVariableOrNull(reference.resolvedSymbol) ?: return false
        if (value.type != variableHeader.declaration.type) return false
        val receiverExpression = namedAccess.dispatchReceiver ?: namedAccess.explicitReceiver ?: return false
        val receiver = lowerExpression(receiverExpression) ?: return false
        val ownerInternalName = jvmOwnerInternalNameOrNull(receiver.type) ?: return false

        builder.emit(
            ChirOtherExpression(
                semanticId = builder.nextElementId("putfield", expression),
                operation = "jvm.putfield",
                operands = listOf(receiver, value),
                resultType = null,
                attributes =
                    setOf(
                        ChirStringAttribute("jvm.owner", ownerInternalName),
                        ChirStringAttribute("jvm.name", variableHeader.declaration.name),
                    ),
            ),
        )
        return true
    }

    /**
     * 尝试把数组下标赋值（`array[index] = value`）降级为 `jvm.arrayStore` intrinsic。
     *
     * 仅当赋值目标是单下标 `CfirSubscriptExpression`、receiver 产出数组类型值、
     * value 与数组元素类型一致、下标为整数类原始类型时降级。
     */
    private fun arrayStoreOrNull(
        lValue: CfirExpression,
        value: ChirValue,
        source: CfirElement,
    ): Boolean {
        val subscript = lValue as? CfirSubscriptExpression ?: return false
        if (subscript.indices.size != 1) return false
        val receiver = lowerExpression(subscript.receiver) ?: return false
        val elementType = arrayElementTypeOrNull(receiver.type) ?: return false
        if (value.type != elementType) return false
        val index = lowerExpression(subscript.indices.single()) ?: return false
        if (!isIntegerLikeIndex(index.type)) return false

        builder.emit(
            ChirOtherExpression(
                semanticId = builder.nextElementId("array_store", subscript),
                operation = "jvm.arrayStore",
                operands = listOf(receiver, index, value),
                resultType = null,
            ),
        )
        return true
    }

    /**
     * 提取赋值目标表达式需要作为操作数保留的值。
     */
    private fun lowerAssignmentTargetValue(lValue: CfirExpression): List<ChirValue> =
        when (lValue) {
            is CfirNamedAccessExpression -> lValue.receiverOperands()
            else -> listOfNotNull(lowerExpression(lValue))
        }

    /**
     * Lower 比较表达式为 CHIR 二元表达式。
     */
    private fun lowerComparisonExpression(expression: CfirComparisonExpression): ChirValue {
        val left =
            lowerExpression(expression.left)
                ?: throw Cfir2ChirConversionException("comparison left operand does not produce a CHIR value", expression.left)
        val right =
            lowerExpression(expression.right)
                ?: throw Cfir2ChirConversionException("comparison right operand does not produce a CHIR value", expression.right)
        val resultType = expression.resultTypeOrNull() ?: ChirResolvedTypeRef(ChirPrimitiveType.BOOL)
        val expressionId = builder.nextElementId("comparison", expression)
        builder.emit(
            ChirBinaryExpression(
                semanticId = expressionId,
                operator = expression.operation.symbol,
                left = left,
                right = right,
                resultType = resultType,
            ),
        )
        return resultType.valueOrNull(expressionId)
            ?: throw Cfir2ChirConversionException("comparison result cannot be unit", expression)
    }

    /**
     * Lower if 表达式为条件分支、then/else block 和必要的 phi 值。
     */
    private fun lowerIfExpression(expression: CfirIfExpression): ChirValue? {
        val condition =
            lowerExpression(expression.condition)
                ?: throw Cfir2ChirConversionException("if condition does not produce a CHIR value", expression.condition)
        val resultType = expression.resultTypeOrNull()
        val thenBlockId = builder.nextId("then")
        val elseBlockId = builder.nextId("else")
        val continuationBlockId = builder.nextId("if_cont")
        builder.terminate(
            ChirConditionalBranchTerminator(
                semanticId = builder.nextId("if"),
                condition = condition,
                trueTargetBlockId = thenBlockId,
                falseTargetBlockId = elseBlockId,
            ),
        )

        builder.enterBlock(thenBlockId, "then")
        val thenValue = lowerBlock(expression.thenBranch)
        val thenPred = builder.currentBlockId
        val thenFallsThrough = builder.hasOpenCurrentBlock
        if (thenFallsThrough) {
            builder.terminate(ChirBranchTerminator(builder.nextId("branch"), continuationBlockId))
        }

        builder.enterBlock(elseBlockId, "else")
        val elseValue = expression.elseBranch?.let(::lowerExpression)
        val elsePred = builder.currentBlockId
        val elseFallsThrough = builder.hasOpenCurrentBlock
        if (elseFallsThrough) {
            builder.terminate(ChirBranchTerminator(builder.nextId("branch"), continuationBlockId))
        }

        if (!thenFallsThrough && !elseFallsThrough) {
            builder.clearCurrentBlock()
            return null
        }

        builder.enterBlock(continuationBlockId, "if_cont")
        if (resultType == null || resultType.isUnit()) return null
        val incoming =
            buildList {
                if (thenFallsThrough) {
                    add(
                        requireFallthroughValue(
                            value = thenValue,
                            source = expression.thenBranch,
                            owner = "if then branch",
                        ).withPredecessor(thenPred),
                    )
                }
                if (elseFallsThrough) {
                    add(
                        requireFallthroughValue(
                            value = elseValue,
                            source = expression.elseBranch ?: expression,
                            owner = "if else branch",
                        ).withPredecessor(elsePred),
                    )
                }
            }
        if (incoming.size == 1) return incoming.single()
        return emitOtherValue(
            operation = ChirOtherOperation.PHI,
            source = expression,
            operands = incoming,
            resultType = resultType,
        )
    }

    /**
     * Lower while/do-while 循环，并登记 break/continue 目标。
     */
    private fun lowerLoopExpression(expression: CfirLoopExpression): ChirValue? {
        val conditionBlockId = builder.nextId("loop_condition")
        val bodyBlockId = builder.nextId("loop_body")
        val afterBlockId = builder.nextId("loop_after")
        loopTargets[expression] = LoopBlocks(conditionBlockId, afterBlockId)

        builder.terminate(ChirBranchTerminator(builder.nextId("loop_enter"), if (expression.isDoWhile) bodyBlockId else conditionBlockId))

        builder.enterBlock(conditionBlockId, "loop_condition")
        val condition =
            lowerExpression(expression.condition)
                ?: throw Cfir2ChirConversionException("loop condition does not produce a CHIR value", expression.condition)
        builder.terminate(
            ChirConditionalBranchTerminator(
                semanticId = builder.nextId("loop_branch"),
                condition = condition,
                trueTargetBlockId = bodyBlockId,
                falseTargetBlockId = afterBlockId,
            ),
        )

        builder.enterBlock(bodyBlockId, "loop_body")
        lowerBlock(expression.body)
        if (builder.hasOpenCurrentBlock) {
            builder.terminate(ChirBranchTerminator(builder.nextId("loop_continue"), conditionBlockId))
        }

        builder.enterBlock(afterBlockId, "loop_after")
        loopTargets.remove(expression)
        return null
    }

    /**
     * Lower for-in 循环，显式生成 iterator/hasNext/next CFIR 专有操作。
     */
    private fun lowerForInExpression(expression: CfirForInExpression): ChirValue? {
        val iterable =
            lowerExpression(expression.iterable)
                ?: throw Cfir2ChirConversionException("for-in iterable does not produce a CHIR value", expression.iterable)
        val iterator =
            emitOtherValue(
                operation = Cfir2ChirOperation.CFIR_FOR_IN_ITERATOR,
                source = expression.iterable,
                operands = listOf(iterable),
                resultType = iterable.type,
            ) ?: iterable

        val conditionBlockId = builder.nextId("for_condition")
        val bodyBlockId = builder.nextId("for_body")
        val afterBlockId = builder.nextId("for_after")
        loopTargets[expression] = LoopBlocks(conditionBlockId, afterBlockId)
        builder.terminate(ChirBranchTerminator(builder.nextId("for_enter"), conditionBlockId))

        builder.enterBlock(conditionBlockId, "for_condition")
        val hasNext =
            emitOtherValue(
                operation = Cfir2ChirOperation.CFIR_FOR_IN_HAS_NEXT,
                source = expression,
                operands = listOf(iterator),
                resultType = ChirResolvedTypeRef(ChirPrimitiveType.BOOL),
            ) ?: throw Cfir2ChirConversionException("for-in hasNext produced no value", expression)
        builder.terminate(
            ChirConditionalBranchTerminator(
                semanticId = builder.nextId("for_branch"),
                condition = hasNext,
                trueTargetBlockId = bodyBlockId,
                falseTargetBlockId = afterBlockId,
            ),
        )

        builder.enterBlock(bodyBlockId, "for_body")
        val pattern = expression.pattern
        val patternType = pattern.semanticTypeRef
            ?: throw Cfir2ChirConversionException("for-in pattern has no resolved element type", pattern)
        val elementValue = emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_FOR_IN_NEXT,
            source = pattern,
            operands = listOf(iterator),
            resultType = typeMapper.mapTypeRef(patternType),
        ) ?: throw Cfir2ChirConversionException("for-in next produced no value", pattern)
        lowerPatternBindings(pattern, elementValue, expression, emitNoBindingOperation = false)
        expression.patternGuard?.let { guard ->
            val condition = lowerExpression(guard)
                ?: throw Cfir2ChirConversionException("for-in guard produced no value", guard)
            val guardedBodyId = builder.nextId("for_guarded_body")
            builder.terminate(
                ChirConditionalBranchTerminator(builder.nextId("for_guard"), condition, guardedBodyId, conditionBlockId),
            )
            builder.enterBlock(guardedBodyId, "for_guarded_body")
        }
        lowerBlock(expression.body)
        if (builder.hasOpenCurrentBlock) {
            builder.terminate(ChirBranchTerminator(builder.nextId("for_continue"), conditionBlockId))
        }

        builder.enterBlock(afterBlockId, "for_after")
        loopTargets.remove(expression)
        return null
    }

    /**
     * Lower break 表达式为跳转到当前循环 break 目标的分支终结符。
     */
    private fun lowerBreakExpression(expression: CfirBreakExpression) {
        val blocks =
            loopTargets[expression.target.labeledElement]
                ?: throw Cfir2ChirConversionException("break target loop is not active in CHIR lowering", expression)
        builder.terminate(ChirBranchTerminator(builder.nextId("break"), blocks.breakBlockId))
    }

    /**
     * Lower continue 表达式为跳转到当前循环 continue 目标的分支终结符。
     */
    private fun lowerContinueExpression(expression: CfirContinueExpression) {
        val blocks =
            loopTargets[expression.target.labeledElement]
                ?: throw Cfir2ChirConversionException("continue target loop is not active in CHIR lowering", expression)
        builder.terminate(ChirBranchTerminator(builder.nextId("continue"), blocks.continueBlockId))
    }

    /**
     * Lower match 表达式为 pattern test block、branch body block 和必要的 phi 值。
     */
    private fun lowerMatchExpression(expression: CfirMatchExpression): ChirValue? {
        val subject = expression.subject?.let(::lowerExpression)
        val operands = listOfNotNull(subject)
        val resultType = expression.resultTypeOrNull()
        val continuationBlockId = builder.nextId("match_cont")
        val incoming = mutableListOf<IncomingValue>()
        var nextTestBlockId = builder.nextId("match_test")
        val isExhaustive = expression.exhaustiveness is CfirMatchExhaustivenessStatus.Exhaustive
        builder.terminate(ChirBranchTerminator(builder.nextId("match_enter"), nextTestBlockId))

        expression.branches.forEachIndexed { index, branch ->
            val testBlockId = nextTestBlockId
            val bodyBlockId = builder.nextId("match_body")
            nextTestBlockId = if (index == expression.branches.lastIndex) continuationBlockId else builder.nextId("match_test")
            val isLastExhaustiveBranch = isExhaustive && index == expression.branches.lastIndex

            builder.enterBlock(testBlockId, "match_test_$index")
            val patternMatch =
                emitOtherValue(
                    operation = Cfir2ChirOperation.CFIR_PATTERN_MATCH,
                    source = branch.pattern,
                    operands = operands,
                    resultType = ChirResolvedTypeRef(ChirPrimitiveType.BOOL),
                    attributes = patternAttributes(branch.pattern),
                ) ?: throw Cfir2ChirConversionException("match pattern test produced no value", branch)
            val guard = branch.guard?.let(::lowerExpression)
            val condition = guard ?: patternMatch
            if (isLastExhaustiveBranch && guard == null) {
                builder.terminate(ChirBranchTerminator(builder.nextId("match_branch"), bodyBlockId))
            } else {
                builder.terminate(
                    ChirConditionalBranchTerminator(
                        semanticId = builder.nextId("match_branch"),
                        condition = condition,
                        trueTargetBlockId = bodyBlockId,
                        falseTargetBlockId = nextTestBlockId,
                    ),
                )
            }

            builder.enterBlock(bodyBlockId, "match_body_$index")
            val branchValue = lowerBlock(branch.body)
            val pred = builder.currentBlockId
            if (builder.hasOpenCurrentBlock) {
                builder.terminate(ChirBranchTerminator(builder.nextId("match_body_exit"), continuationBlockId))
                incoming += IncomingValue(branchValue, pred, branch.body)
            }
        }

        builder.enterBlock(continuationBlockId, "match_cont")
        emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_MATCH,
            source = expression,
            operands = operands,
            resultType = null,
            attributes = attributes("cfir.exhaustiveness" to expression.exhaustiveness::class.simpleName.orEmpty()),
        )
        if (resultType == null || resultType.isUnit()) return null
        val hasUnmatchedFallthrough =
            expression.branches.isEmpty() ||
                !isExhaustive ||
                expression.branches.last().guard != null
        if (hasUnmatchedFallthrough) {
            throw Cfir2ChirConversionException("non-unit match expression can fall through without a branch value", expression)
        }
        val values =
            incoming.map { incomingValue ->
                requireFallthroughValue(
                    value = incomingValue.value,
                    source = incomingValue.source,
                    owner = "match branch",
                ).withPredecessor(incomingValue.predecessorId)
            }
        if (values.isEmpty()) {
            throw Cfir2ChirConversionException("non-unit match expression has no fallthrough value", expression)
        }
        if (values.size == 1) return values.single()
        return emitOtherValue(
            operation = ChirOtherOperation.PHI,
            source = expression,
            operands = values,
            resultType = resultType,
        )
    }

    /**
     * Lower try 表达式。
     *
     * 每个 catch 只创建一个处理块，其类型头中的各异常类型共享该块和绑定变量。
     * try 内的 throw 保留完整、有序的匹配类型集合；绑定变量的共同父类型不参与分派。
     */
    private fun lowerTryExpression(expression: CfirTryExpression): ChirValue? {
        val resourceValues =
            expression.resources.mapNotNull { resource ->
                lowerLocalVariable(resource)
                storage.getLocalVariableOrNull(resource.symbol)?.asAddressValue()
            }
        val resultType = expression.resultTypeOrNull()
        val tryBlockId = builder.nextId("try")
        val continuationBlockId = builder.nextId("try_cont")

        val catchBlockIds = expression.catches.map { builder.nextId("catch") }
        val catchDispatchEntries = expression.catches.flatMapIndexed { index, catch ->
            catchTypeNames(catch).map { typeName ->
                ActiveCatchDispatch(
                    catchBlockId = catchBlockIds[index],
                    exceptionBindingName = catchExceptionBindingNameOrNull(catch),
                    exceptionTypeName = typeName,
                )
            }
        }
        builder.terminate(ChirBranchTerminator(builder.nextId("try_enter"), tryBlockId))

        builder.enterBlock(tryBlockId, "try")
        if (catchDispatchEntries.isNotEmpty()) {
            activeCatchHandlers.addLast(catchDispatchEntries)
        }
        val tryValue = lowerBlock(expression.tryBlock)
        if (catchDispatchEntries.isNotEmpty()) {
            activeCatchHandlers.removeLast()
        }
        val tryPred = builder.currentBlockId
        val tryFallsThrough = builder.hasOpenCurrentBlock
        // Only omit the placeholder when every protected operation is represented by explicit CFG edges.
        // Calls, runtime operations, resources and finally require full exceptional-edge lowering.
        val explicitDispatchOnly = expression.resources.isEmpty() && expression.handlers.isEmpty() &&
            expression.finallyBlock == null && catchDispatchEntries.isNotEmpty() &&
            builder.hasOnlyExplicitExceptionEdgesSince(tryBlockId)
        if (tryFallsThrough) {
            lowerFinallyBeforeContinuation(expression)
            if (builder.hasOpenCurrentBlock) {
                builder.terminate(ChirBranchTerminator(builder.nextId("try_exit"), continuationBlockId))
            }
        }

        val incoming = mutableListOf<IncomingValue>()
        if (tryFallsThrough) {
            incoming += IncomingValue(tryValue, tryPred, expression.tryBlock)
        }
        expression.catches.forEachIndexed { index, catch ->
            builder.enterBlock(catchBlockIds[index], "catch_$index")
            val value = lowerCatchExpression(catch, explicitDispatchOnly)
            val pred = builder.currentBlockId
            if (builder.hasOpenCurrentBlock) {
                lowerFinallyBeforeContinuation(expression)
                if (builder.hasOpenCurrentBlock) {
                    builder.terminate(ChirBranchTerminator(builder.nextId("catch_exit"), continuationBlockId))
                }
                incoming += IncomingValue(value, pred, catch.body)
            }
        }
        expression.handlers.forEachIndexed { index, handler ->
            val handlerBlockId = builder.nextId("handle")
            builder.enterBlock(handlerBlockId, "handle_$index")
            lowerHandleClause(handler)
            if (builder.hasOpenCurrentBlock) {
                builder.terminate(ChirBranchTerminator(builder.nextId("handle_exit"), continuationBlockId))
            }
        }

        builder.enterBlock(continuationBlockId, "try_cont")
        if (!explicitDispatchOnly) emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_TRY,
            source = expression,
            operands = resourceValues,
            resultType = null,
            attributes =
                attributes(
                    "cfir.catch.count" to expression.catches.size.toString(),
                    "cfir.handle.count" to expression.handlers.size.toString(),
                    "cfir.has.finally" to (expression.finallyBlock != null).toString(),
                ),
        )
        if (resultType == null || resultType.isUnit()) return null
        val values =
            incoming.map { incomingValue ->
                requireFallthroughValue(
                    value = incomingValue.value,
                    source = incomingValue.source,
                    owner = "try expression branch",
                ).withPredecessor(incomingValue.predecessorId)
            }
        if (values.isEmpty()) {
            throw Cfir2ChirConversionException("non-unit try expression has no fallthrough value", expression)
        }
        if (values.size == 1) return values.single()
        return emitOtherValue(
            operation = ChirOtherOperation.PHI,
            source = expression,
            operands = values,
            resultType = resultType,
        )
    }

    /**
     * Lower throw 表达式并终结当前 block。
     *
     * 活跃 catch 语境下，单类型和多类型 catch 均保留完整类型分派，
     * 防止单个有类型约束的处理器被误作 catch-all。
     */
    private fun lowerThrowExpression(expression: CfirThrowExpression) {
        val exception = lowerExpression(expression.exception)
            ?: throw Cfir2ChirConversionException("throw expression exception does not produce a value", expression.exception)
        val dispatches = activeCatchHandlers.lastOrNull().orEmpty()
        val terminator = ChirThrowTerminator(
            semanticId = builder.nextId("throw"),
            exceptionValue = exception,
            unwindTargetBlockId = dispatches.firstOrNull()?.catchBlockId,
            unwindExceptionBinding = dispatches.singleOrNull()?.exceptionBindingName,
            catchDispatches = dispatches.map { entry ->
                ChirCatchDispatchEntry(
                    catchBlockId = entry.catchBlockId,
                    exceptionBinding = entry.exceptionBindingName,
                    exceptionTypeName = entry.exceptionTypeName,
                )
            },
        )
        builder.terminate(terminator)
    }

    /**
     * Lower CFIR 二元操作。
     *
     * `&&` 与 `||` 具有短路语义：按 Cangjie 语言规范，右操作数只有在左操作数
     * 无法确定结果时才求值。这里降级为"求值左操作数 → 条件分支 → 必要时求值右操作数 → phi 合并"
     * 的显式控制流，结果类型固定为 bool。
     * 短路边的结果是显式布尔常量（`&&` 短路为 false，`||` 短路为 true），不重用左操作数值。
     * 其余 kind（??、|>、~> 等）暂无等价 CHIR 语义，保留为源级 `cfir.binary_op` 操作。
     */
    private fun lowerBinaryOpExpression(expression: CfirBinaryOp): ChirValue? {
        if (expression.kind != CfirBinaryOpKind.AND && expression.kind != CfirBinaryOpKind.OR) {
            return emitOtherValue(
                operation = Cfir2ChirOperation.CFIR_BINARY_OP,
                source = expression,
                operands =
                    listOf(
                        lowerExpression(expression.left)
                            ?: throw Cfir2ChirConversionException("binary op left operand does not produce a value", expression.left),
                        lowerExpression(expression.right)
                            ?: throw Cfir2ChirConversionException("binary op right operand does not produce a value", expression.right),
                    ),
                resultType = expression.requireResultType(),
                attributes = attributes("cfir.binary.kind" to expression.kind.name),
            )
        }

        val resultType = expression.requireResultType()
        val boolType = ChirResolvedTypeRef(ChirPrimitiveType.BOOL)
        if (resultType != boolType) {
            throw Cfir2ChirConversionException(
                "short-circuit binary op '${expression.kind.symbol}' must produce bool, actual ${resultType.renderName}",
                expression,
            )
        }

        val shortCircuitLiteral =
            when (expression.kind) {
                CfirBinaryOpKind.AND -> false

                CfirBinaryOpKind.OR -> true

                else -> throw Cfir2ChirConversionException(
                    "unsupported short-circuit binary kind '${expression.kind}'",
                    expression,
                )
            }

        val left =
            lowerExpression(expression.left)
                ?: throw Cfir2ChirConversionException("short-circuit left operand does not produce a value", expression.left)
        if (left.type != boolType) {
            throw Cfir2ChirConversionException(
                "short-circuit left operand must be bool, actual ${left.type.renderName}",
                expression.left,
            )
        }

        val lhsBlockId = builder.currentBlockId
        val rhsBlockId = builder.nextId("logical_rhs")
        val mergeBlockId = builder.nextId("logical_cont")
        val terminator =
            when (expression.kind) {
                CfirBinaryOpKind.AND -> {
                    ChirConditionalBranchTerminator(
                        semanticId = builder.nextId("logical_and"),
                        condition = left,
                        trueTargetBlockId = rhsBlockId,
                        falseTargetBlockId = mergeBlockId,
                    )
                }

                CfirBinaryOpKind.OR -> {
                    ChirConditionalBranchTerminator(
                        semanticId = builder.nextId("logical_or"),
                        condition = left,
                        trueTargetBlockId = mergeBlockId,
                        falseTargetBlockId = rhsBlockId,
                    )
                }

                else -> {
                    throw Cfir2ChirConversionException(
                        "unsupported short-circuit binary kind '${expression.kind}'",
                        expression,
                    )
                }
            }
        builder.terminate(terminator)

        builder.enterBlock(rhsBlockId, "logical_rhs")
        val right =
            lowerExpression(expression.right)
                ?: throw Cfir2ChirConversionException("short-circuit right operand does not produce a value", expression.right)
        if (right.type != boolType) {
            throw Cfir2ChirConversionException(
                "short-circuit right operand must be bool, actual ${right.type.renderName}",
                expression.right,
            )
        }
        val rhsBlockAfterLowering = builder.currentBlockId
        val rhsFallsThrough = builder.hasOpenCurrentBlock
        if (rhsFallsThrough) {
            builder.terminate(ChirBranchTerminator(builder.nextId("logical_rhs_exit"), mergeBlockId))
        }

        builder.enterBlock(mergeBlockId, "logical_cont")
        // 短路边携带显式布尔常量：`&&` 的 false 边、`||` 的 true 边都来自 lhs 前驱块。
        val shortCircuitValue =
            ChirConstantValue(
                semanticId = builder.nextElementId("logical_short_circuit", expression),
                type = boolType,
                constant = ChirConstant.Bool(shortCircuitLiteral),
                attributes = setOf(ChirStringAttribute("pred", lhsBlockId.value)),
            )
        val incoming =
            if (rhsFallsThrough) {
                listOf(
                    shortCircuitValue,
                    right.withPredecessor(rhsBlockAfterLowering),
                )
            } else {
                listOf(shortCircuitValue)
            }
        return emitOtherValue(
            operation = ChirOtherOperation.PHI,
            source = expression,
            operands = incoming,
            resultType = boolType,
        )
    }

    /**
     * Lower 类型转换表达式并记录目标类型。
     *
     * 引用类型窄化（如 `x as SubType`）降级为 `jvm.checkcast`；
     * 其余转换保留为 CFIR 专有操作并记录目标类型。
     */
    private fun lowerTypeConversion(expression: CfirTypeConversion): ChirValue? {
        val argument =
            lowerExpression(expression.argument)
                ?: throw Cfir2ChirConversionException("type conversion argument does not produce a value", expression.argument)
        val resultType = expression.requireResultType()
        referenceNarrowingOrNull(expression, argument, resultType)?.let { return it }
        return emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_TYPE_CONVERSION,
            source = expression,
            operands = listOf(argument),
            resultType = resultType,
            attributes = attributes("cfir.targetType" to expression.targetTypeRef.renderName()),
        )
    }

    /**
     * Lower 类型操作表达式并记录操作种类和目标类型。
     */
    private fun lowerTypeOperator(expression: CfirTypeOperator): ChirValue? =
        emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_TYPE_OPERATOR,
            source = expression,
            operands =
                listOf(
                    lowerExpression(expression.argument)
                        ?: throw Cfir2ChirConversionException("type operator argument does not produce a value", expression.argument),
                ),
            resultType = expression.requireResultType(),
            attributes =
                attributes(
                    "cfir.typeOperator.kind" to expression.operation.name,
                    "cfir.typeOperator.type" to expression.typeRef.renderName(),
                ),
        )

    /**
     * Lower let-pattern 表达式，保留 pattern 形态属性。
     */
    private fun lowerLetPatternExpression(expression: CfirLetPatternExpression): ChirValue? {
        val initializer =
            lowerExpression(expression.initializer)
                ?: throw Cfir2ChirConversionException("let-pattern initializer does not produce a value", expression.initializer)
        return emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_LET_PATTERN,
            source = expression,
            operands = listOf(initializer),
            resultType = expression.requireResultType(),
            attributes = patternAttributes(expression.pattern),
        )
    }

    /**
     * Lower 数组字面量。
     *
     * 当结果类型解析为 [ChirVArrayType] 且每个元素类型与之匹配时，降级为
     * “`jvm.newarray` 分配 + 逐元素 `jvm.arrayStore`”序列：
     * size 与下标使用 Int32 常量，元素按 CFIR 顺序写入。
     * 其余形态（元素类型不一致）保留为 `cfir.array_literal` 占位。
     */
    private fun lowerArrayLiteral(expression: CfirArrayLiteral): ChirValue? {
        val resultType = expression.requireResultType()
        val arrayType = (resultType as? ChirResolvedTypeRef)?.type as? ChirVArrayType
        val elements = expression.elements.mapValueOperands("array element")
        if (arrayType != null) {
            if (elements.size.toLong() != arrayType.size) {
                throw Cfir2ChirConversionException("VArray literal element count differs from declared length", expression)
            }
            if (elements.all { it.type == arrayType.elementType }) {
                return emitArrayLiteralSequence(expression, arrayType, elements)
            }
        }
        return emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_ARRAY_LITERAL,
            source = expression,
            operands = elements,
            resultType = resultType,
        )
    }

    /**
     * 为数组字面量发射 `jvm.newarray` + 逐元素 `jvm.arrayStore` 序列。
     */
    private fun emitArrayLiteralSequence(
        expression: CfirArrayLiteral,
        arrayType: ChirVArrayType,
        elements: List<ChirValue>,
    ): ChirValue {
        val intType = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val allocateId = builder.nextElementId("newarray", expression)
        builder.emit(
            ChirOtherExpression(
                semanticId = allocateId,
                operation = "jvm.newarray",
                operands =
                    listOf(
                        ChirConstantValue(
                            semanticId = builder.nextElementId("array_size", expression),
                            type = intType,
                            constant = ChirConstant.Integer(BigInteger.valueOf(elements.size.toLong())),
                        ),
                    ),
                resultType = ChirResolvedTypeRef(arrayType),
            ),
        )
        val arrayValue = builder.resultValueOf(allocateId)
        elements.forEachIndexed { index, element ->
            builder.emit(
                ChirOtherExpression(
                    semanticId = builder.nextElementId("array_store", expression),
                    operation = "jvm.arrayStore",
                    operands =
                        listOf(
                            arrayValue,
                            ChirConstantValue(
                                semanticId = builder.nextElementId("array_index", expression),
                                type = intType,
                                constant = ChirConstant.Integer(BigInteger.valueOf(index.toLong())),
                            ),
                            element,
                        ),
                    resultType = null,
                ),
            )
        }
        return arrayValue
    }

    /** 将元组字面量转换为有序聚合。 */
    private fun lowerTupleLiteral(expression: CfirTupleLiteral): ChirValue? {
        val resultType = expression.requireResultType()
        val expressionId = builder.nextElementId("tuple", expression)
        builder.emit(
            ChirTupleExpression(
                semanticId = expressionId,
                elements = expression.elements.mapValueOperands("tuple element"),
                resultType = resultType,
            ),
        )
        return resultType.valueOrNull(expressionId)
    }

    /**
     * Lower range 表达式并记录是否为闭区间。
     */
    private fun lowerRangeExpression(expression: CfirRangeExpression): ChirValue? =
        emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_RANGE,
            source = expression,
            operands =
                listOfNotNull(
                    lowerExpression(expression.start)
                        ?: throw Cfir2ChirConversionException("range start does not produce a value", expression.start),
                    lowerExpression(expression.end)
                        ?: throw Cfir2ChirConversionException("range end does not produce a value", expression.end),
                    expression.step?.let {
                        lowerExpression(it) ?: throw Cfir2ChirConversionException("range step does not produce a value", it)
                    },
                ),
            resultType = expression.requireResultType(),
            attributes = attributes("cfir.range.inclusive" to expression.isInclusive.toString()),
        )

    /**
     * Lower 下标访问表达式。
     *
     * receiver 解析为数组类型且恰好携带一个下标时，降级为 `jvm.arrayLoad`：
     * operands 为 [数组值, 下标]，结果类型为数组元素类型。
     * 其余形态（多维、非数组 receiver）保留为 `cfir.subscript` 占位。
     */
    private fun lowerSubscriptExpression(expression: CfirSubscriptExpression): ChirValue? {
        val arrayLoad = arrayLoadOrNull(expression)
        if (arrayLoad != null) return arrayLoad

        return emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_SUBSCRIPT,
            source = expression,
            operands =
                listOf(
                    lowerExpression(expression.receiver)
                        ?: throw Cfir2ChirConversionException("subscript receiver does not produce a value", expression.receiver),
                ) + expression.indices.mapValueOperands("subscript index"),
            resultType = expression.requireResultType(),
        )
    }

    /**
     * 尝试把单下标数组访问降级为 `jvm.arrayLoad` intrinsic。
     *
     * 仅当 receiver 表达式产出数组类型值、下标恰好一个、且结果类型
     * 与数组元素类型一致时降级；下标类型须为整数类原始类型。
     */
    private fun arrayLoadOrNull(expression: CfirSubscriptExpression): ChirValue? {
        if (expression.indices.size != 1) return null
        val resultType = expression.resultTypeOrNull() ?: return null
        val receiver = lowerExpression(expression.receiver) ?: return null
        val elementType = arrayElementTypeOrNull(receiver.type) ?: return null
        if (resultType != elementType) return null
        val index = lowerExpression(expression.indices.single()) ?: return null
        if (!isIntegerLikeIndex(index.type)) return null

        val expressionId = builder.nextElementId("array_load", expression)
        builder.emit(
            ChirOtherExpression(
                semanticId = expressionId,
                operation = "jvm.arrayLoad",
                operands = listOf(receiver, index),
                resultType = resultType,
            ),
        )
        return resultType.valueOrNull(expressionId)
    }

    /**
     * 读取数组类型引用的元素类型；非数组类型返回 null。
     */
    private fun arrayElementTypeOrNull(typeRef: ChirTypeRef): ChirTypeRef? =
        when (val type = (typeRef as? ChirResolvedTypeRef)?.type) {
            is ChirVArrayType -> type.elementType
            is ChirRawArrayType -> type.elementType
            else -> null
        }

    /**
     * 判断类型引用是否为可作为数组下标的整数类原始类型。
     */
    private fun isIntegerLikeIndex(typeRef: ChirTypeRef): Boolean {
        val primitive = (typeRef as? ChirResolvedTypeRef)?.type as? ChirPrimitiveType ?: return false
        return primitive in integerLikeIndexTypes
    }

    /**
     * Lower 匿名函数表达式，确保匿名函数声明只转换一次。
     */
    private fun lowerAnonymousFunctionExpression(expression: CfirAnonymousFunctionExpression): ChirValue {
        registerFunctionHeaderIfNeeded(expression.anonymousFunction)
        val anonymousHeader = storage.getFunctionHeader(expression.anonymousFunction.symbol)
        if (!storage.hasFunction(expression.anonymousFunction.symbol)) {
            val declaration =
                Cfir2ChirFunctionBodyConverter(
                    components = components,
                    packageName = packageName,
                    function = expression.anonymousFunction,
                    header = anonymousHeader,
                ).convert()
            storage.registerFunction(expression.anonymousFunction.symbol, declaration)
            components.auxiliaryFunctions.register(declaration)
        }
        emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_ANONYMOUS_FUNCTION,
            source = expression,
            operands = listOf(anonymousHeader.asValue()),
            resultType = anonymousHeader.functionType,
            attributes = attributes("cfir.trailingLambda" to expression.isTrailingLambda.toString()),
        )
        return anonymousHeader.asValue()
    }

    /**
     * Lower 自增/自减表达式为保留前缀与操作名的 CFIR 二元操作。
     */
    private fun lowerIncrementDecrementExpression(expression: CfirIncrementDecrementExpression): ChirValue? =
        emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_BINARY_OP,
            source = expression,
            operands =
                listOf(
                    lowerExpression(expression.expression)
                        ?: throw Cfir2ChirConversionException(
                            "increment/decrement operand does not produce a value",
                            expression.expression,
                        ),
                ),
            resultType = expression.resultTypeOrNull(),
            attributes =
                attributes(
                    "cfir.binary.kind" to expression.operationName.asString(),
                    "cfir.prefix" to expression.isPrefix.toString(),
                ),
        )

    /**
     * Lower 包装表达式，保留指定的 CFIR 专有操作名。
     */
    private fun lowerWrappedExpression(
        expression: CfirWrappedExpression,
        operation: Cfir2ChirOperation,
    ): ChirValue? =
        emitOtherValue(
            operation = operation,
            source = expression,
            operands = listOfNotNull(lowerExpression(expression.expression)),
            resultType = expression.resultTypeOrNull(),
        )

    /**
     * Lower 具名实参表达式。
     *
     * 具名实参是纯透传包装：参数名在 CFIR resolve 层已完成形参绑定，
     * 后端按实参位置发射，名字对后端无意义。这里直接返回内层表达式的
     * CHIR 值，不发射占位操作。
     * 前置契约：BODY_RESOLVE 后实参列表已按形参顺序排列
     * （具名实参乱序由 resolve 重排；未重排前按位置消费是后端唯一可执行语义，
     * 错位属于 CFIR 缺口，见 docs/cfir-gaps-for-cfir2chir.md）。
     */
    private fun lowerNamedArgumentExpression(expression: CfirNamedArgumentExpression): ChirValue? = lowerExpression(expression.expression)

    /**
     * Lower `if (available(x))` 条件可用表达式为保留三分支结构的 CFIR 操作。
     */
    private fun lowerIfAvailableExpression(expression: CfirIfAvailableExpression): ChirValue? {
        val operands =
            buildList {
                expression.condition?.let { condition ->
                    add(
                        lowerExpression(condition)
                            ?: throw Cfir2ChirConversionException("if-available condition does not produce a CHIR value", condition),
                    )
                }
                add(
                    lowerExpression(expression.thenBranch)
                        ?: throw Cfir2ChirConversionException(
                            "if-available then branch does not produce a CHIR value",
                            expression.thenBranch,
                        ),
                )
                add(
                    lowerExpression(expression.elseBranch)
                        ?: throw Cfir2ChirConversionException(
                            "if-available else branch does not produce a CHIR value",
                            expression.elseBranch,
                        ),
                )
            }
        return emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_IF_AVAILABLE,
            source = expression,
            operands = operands,
            resultType = expression.resultTypeOrNull(),
            attributes = attributes("cfir.conditionName" to expression.conditionName.asString()),
        )
    }

    /**
     * Lower 复合赋值表达式为保留操作名与左右操作数的 CFIR 操作。
     */
    private fun lowerAugmentedAssignmentExpression(expression: CfirAugmentedAssignment): ChirValue? =
        emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_AUGMENTED_ASSIGNMENT,
            source = expression,
            operands =
                listOfNotNull(
                    lowerExpression(expression.leftArgument),
                    lowerExpression(expression.rightArgument),
                ),
            resultType = expression.resultTypeOrNull(),
            attributes = attributes("cfir.binary.kind" to expression.operation.asString()),
        )

    /**
     * Lower 单操作数 CFIR 表达式。
     */
    private fun lowerUnaryCfirExpression(
        source: CfirExpression,
        payload: CfirExpression,
        operation: Cfir2ChirOperation,
    ): ChirValue? =
        emitOtherValue(
            operation = operation,
            source = source,
            operands = listOfNotNull(lowerExpression(payload)),
            resultType = source.resultTypeOrNull(),
        )

    /**
     * Lower smart cast 表达式，并记录目标类型、稳定性与上下界信息。
     *
     * 引用类型窄化（原值与目标都是可推导 JVM internal name 的引用载体）降级为
     * `jvm.checkcast`：smart cast 已由前端校验过类型关系，运行期只需窄化引用。
     * 其余形态保留为 CFIR 专有操作，附带完整 smartcast 元数据。
     */
    private fun lowerSmartCastExpression(expression: CfirSmartCastExpression): ChirValue {
        val originalValue =
            lowerExpression(expression.originalExpression)
                ?: throw Cfir2ChirConversionException(
                    "smart cast original expression does not produce a CHIR value",
                    expression.originalExpression,
                )
        val resultType = typeMapper.mapTypeRef(expression.smartcastType)
        referenceNarrowingOrNull(expression, originalValue, resultType)?.let { return it }
        return emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_SMART_CAST,
            source = expression,
            operands = listOf(originalValue),
            resultType = resultType,
            attributes =
                attributes(
                    "cfir.smartcast.targetType" to expression.smartcastType.renderName(),
                    "cfir.smartcast.stability" to expression.smartcastStability.name,
                    "cfir.smartcast.upperTypes" to expression.upperTypesFromSmartCast.joinToString("|") { it.renderName() },
                    "cfir.smartcast.lowerTypes" to expression.lowerTypesFromSmartCast.joinToString("|") { it.renderName() },
                ),
        ) ?: throw Cfir2ChirConversionException("smart cast expression produced no value", expression)
    }

    /**
     * 尝试把引用窄化降级为 `jvm.checkcast` intrinsic。
     *
     * 仅当原值与目标类型都是点分名称的引用载体（class-like/named）时降级：
     * `jvm.type` 携带目标 internal name，后端发射 checkcast 指令。
     * 原值与目标 JVM 载体一致（同为引用），不涉及数值转换。
     */
    private fun referenceNarrowingOrNull(
        source: CfirExpression,
        originalValue: ChirValue,
        resultType: ChirTypeRef,
    ): ChirValue? {
        val targetInternalName = jvmOwnerInternalNameOrNull(resultType) ?: return null
        if (jvmOwnerInternalNameOrNull(originalValue.type) == null) return null

        val expressionId = builder.nextElementId("checkcast", source)
        builder.emit(
            ChirOtherExpression(
                semanticId = expressionId,
                operation = "jvm.checkcast",
                operands = listOf(originalValue),
                resultType = resultType,
                attributes = setOf(ChirStringAttribute("jvm.type", targetInternalName)),
            ),
        )
        return resultType.valueOrNull(expressionId)
    }

    /**
     * Lower resume 表达式，保留 with/throwing 两类 payload。
     */
    private fun lowerResumeExpression(expression: CfirResumeExpression): ChirValue? =
        emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_RESUME,
            source = expression,
            operands =
                listOfNotNull(
                    expression.withExpression?.let(::lowerExpression),
                    expression.throwingExpression?.let(::lowerExpression),
                ),
            resultType = expression.resultTypeOrNull(),
        )

    /**
     * Lower spawn 表达式为独立 body block 与 continuation block。
     */
    private fun lowerSpawnExpression(expression: CfirSpawnExpression): ChirValue? {
        val bodyBlockId = builder.nextId("spawn_body")
        val continuationBlockId = builder.nextId("spawn_cont")
        val threadContext = expression.threadContextArgument?.let(::lowerExpression)
        emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_SPAWN,
            source = expression,
            operands = listOfNotNull(threadContext),
            resultType = null,
        )
        builder.terminate(ChirBranchTerminator(builder.nextId("spawn_enter"), bodyBlockId))
        builder.enterBlock(bodyBlockId, "spawn_body")
        lowerBlock(expression.body)
        if (builder.hasOpenCurrentBlock) {
            builder.terminate(ChirBranchTerminator(builder.nextId("spawn_exit"), continuationBlockId))
        }
        builder.enterBlock(continuationBlockId, "spawn_cont")
        return expression.resultTypeOrNull()?.let { resultType ->
            emitOtherValue(Cfir2ChirOperation.CFIR_SPAWN, expression, listOfNotNull(threadContext), resultType)
        }
    }

    /**
     * Lower synchronized 表达式，先记录 monitor，再 lower body。
     */
    private fun lowerSynchronizedExpression(expression: CfirSynchronizedExpression): ChirValue? {
        val monitor =
            lowerExpression(expression.monitor)
                ?: throw Cfir2ChirConversionException("synchronized monitor does not produce a value", expression.monitor)
        emitOtherValue(Cfir2ChirOperation.CFIR_SYNCHRONIZED, expression, listOf(monitor), null)
        return lowerBlock(expression.body)
    }

    /**
     * Lower quote 表达式，保留插值操作数与原始文本。
     */
    private fun lowerQuoteExpression(expression: CfirQuoteExpression): ChirValue? =
        emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_QUOTE,
            source = expression,
            operands = expression.interpolations.mapValueOperands("quote interpolation"),
            resultType = expression.resultTypeOrNull(),
            attributes = attributes("cfir.quote.rawText" to expression.rawText),
        )

    /**
     * Lower catch 子句，记录 pattern 类型并 lower catch body。
     *
     * pattern 携带 binding variable 时，为绑定注册异常类型的局部 slot
     * （后端 handler 进入时按绑定名把栈顶异常对象存入该 slot），
     * catch 体通过既有局部变量机制读取绑定。
     */
    private fun lowerCatchExpression(expression: CfirCatch, explicitDispatch: Boolean = false): ChirValue? {
        bindCatchExceptionVariable(expression)
        if (!explicitDispatch) emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_CATCH,
            source = expression,
            operands = emptyList(),
            resultType = null,
            attributes = attributes("cfir.catch.pattern" to (expression.pattern::class.simpleName ?: "anonymous")),
        )
        return lowerBlock(expression.body)
    }

    /**
     * 在跳转 continuation 之前内联 lower finally 块。
     *
     * finally 语义要求所有出口路径都执行清理：这里把 finally 体
     * 内联到 try/catch 各 fallthrough 出口（对齐 javac 的出口复制方案）。
     * 出口以 return/throw 终结时内联不发生——return 穿透需要
     * return 重写机制（见缺口文档"finally 独立语义"剩余边界）。
     */
    private fun lowerFinallyBeforeContinuation(expression: CfirTryExpression) {
        val finallyBlock = expression.finallyBlock ?: return
        lowerBlock(finallyBlock)
    }

    /**
     * 为 catch pattern 的 binding variable 注册异常对象局部 slot。
     *
     * 绑定 local 的类型取 binding variable 的声明类型（解析后的异常类型）；
     * JVM 后端 handler 进入时以绑定名做 ASTORE 命中该 slot。
     */
    private fun bindCatchExceptionVariable(catch: CfirCatch) {
        val binding = (catch.pattern as? CfirCatchPattern)?.nestedPattern?.simpleVariableBindingOrNull() ?: return
        val bindingType = typeMapper.mapTypeRef(binding.returnTypeRef)
        val declaration =
            DefaultChirVariableDeclaration(
                semanticId = Cfir2ChirIds.declarationId(binding.symbol),
                name = binding.name.asString(),
                type = bindingType,
                mutable = binding.isVar,
            )
        storage.registerLocalVariable(
            binding.symbol,
            ChirLocalVariableHeader(
                declaration = declaration,
                ownerFunctionId = header.semanticId,
                addressSemanticId = declaration.semanticId,
            ),
        )
    }

    /**
     * 读取 catch pattern 绑定变量的名称，作为异常绑定名。
     *
     * wildcard catch（`catch (_)`)或无绑定名时返回 null——
     * unwind 边不携带绑定，后端丢弃异常对象。
     */
    private fun catchExceptionBindingNameOrNull(catch: CfirCatch): String? =
        (catch.pattern as? CfirCatchPattern)?.nestedPattern?.simpleVariableBindingOrNull()?.name?.asString()

    /**
     * 读取 catch 类型头中的实际匹配类型，保留多类型模式的源码顺序。
     *
     * semanticTypeRef 是绑定变量的共同父类型；只有独立 wildcard 模式使用它，
     * 其解析类型是官方的 Exception。已解析的空类型头和错误模式不能扩大为 catch-all。
     */
    private fun catchTypeNames(catch: CfirCatch): List<String> {
        val pattern = catch.pattern
        val typeRefs = when (pattern) {
            is CfirCatchPattern -> pattern.typeRefs.also { references ->
                if (references.isEmpty()) {
                    throw Cfir2ChirConversionException("resolved catch pattern has no exception types", pattern)
                }
            }
            is CfirWildcardPattern -> listOf(
                pattern.semanticTypeRef
                    ?: throw Cfir2ChirConversionException("wildcard catch has no resolved exception type", pattern),
            )
            else -> throw Cfir2ChirConversionException("invalid resolved catch pattern", pattern)
        }
        return typeRefs.map { typeRef ->
            val chirType = typeMapper.mapHierarchyTypeRef(typeRef) as ChirResolvedTypeRef
            val declarationId = (chirType.type as ChirClassType).declarationId
            if (declarationId.packageName.isEmpty()) {
                declarationId.declarationName
            } else {
                "${declarationId.packageName}.${declarationId.declarationName}"
            }
        }
    }

    /**
     * Lower effect handle 子句，记录 command pattern 并 lower handler body。
     */
    private fun lowerHandleClause(expression: CfirHandleClause): ChirValue? =
        emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_HANDLE,
            source = expression,
            operands = emptyList(),
            resultType = null,
            attributes = attributes("cfir.handle.pattern" to (expression.commandPattern::class.simpleName ?: "anonymous")),
        ).let { lowerBlock(expression.body) }

    /**
     * Lower 单个 match branch，供 branch 表达式被独立作为表达式处理时使用。
     */
    private fun lowerMatchBranch(expression: CfirMatchBranch): ChirValue? {
        val guard = expression.guard?.let(::lowerExpression)
        emitOtherValue(
            operation = Cfir2ChirOperation.CFIR_PATTERN_MATCH,
            source = expression.pattern,
            operands = listOfNotNull(guard),
            resultType = ChirResolvedTypeRef(ChirPrimitiveType.BOOL),
            attributes = patternAttributes(expression.pattern),
        )
        return lowerBlock(expression.body)
    }

    /**
     * 将已解析 CFIR reference 映射为对应的 CHIR value。
     *
     * 枚举 case 引用（`CfirEnumConstructorSymbol`）降级为 `jvm.getstatic`：
     * JVM 后端为 enum case 生成静态常量字段（`<clinit>` 实例化），
     * owner 由表达式的枚举解析类型推导，字段名为 case 名。
     */
    private fun valueForResolvedReference(
        reference: CfirResolvedNamedReference,
        expression: CfirExpression,
    ): ChirValue {
        if (reference.resolvedSymbol is CfirEnumConstructorSymbol) {
            return enumCaseAccess(reference, expression)
        }
        return when (val symbol = reference.resolvedSymbol) {
            is CfirValueParameterSymbol -> {
                storage.getParameter(symbol).asValue()
            }

            is CfirVariableSymbol<*> -> {
                lowerLocalVariableAccess(symbol, expression)
            }

            is CfirFunctionSymbol<*> -> {
                storage.getFunctionHeaderOrNull(symbol)?.asValue()
                    ?: importedFunctionValue(symbol, expression.requireResultType(), emptyList())
            }

            is CfirCallableSymbol<*> -> {
                storage.getFunctionHeaderOrNull(symbol)?.asValue()
                    ?: importedFunctionValue(symbol, expression.requireResultType(), emptyList())
            }

            else -> {
                throw Cfir2ChirConversionException(
                    "resolved CFIR reference ${reference.name} targets unsupported symbol ${symbol::class.qualifiedName}",
                    expression,
                )
            }
        }
    }

    /**
     * 把枚举 case 引用降级为 `jvm.getstatic` intrinsic。
     *
     * 表达式的解析类型必须是可推导 owner 的枚举类型；case 名来自 reference。
     * 不满足条件时回退函数值路径（保持既有行为）。
     */
    private fun enumCaseAccess(
        reference: CfirResolvedNamedReference,
        expression: CfirExpression,
    ): ChirValue {
        val resultType = expression.requireResultType()
        val ownerInternalName =
            jvmOwnerInternalNameOrNull(resultType)
                ?: return storage.getFunctionHeaderOrNull(reference.resolvedSymbol)?.asValue()
                    ?: importedFunctionValue(
                        reference.resolvedSymbol as CfirCallableSymbol<*>,
                        resultType,
                        emptyList(),
                    )
        val expressionId = builder.nextElementId("enum_case", expression)
        builder.emit(
            ChirOtherExpression(
                semanticId = expressionId,
                operation = "jvm.getstatic",
                operands = emptyList(),
                resultType = resultType,
                attributes =
                    setOf(
                        ChirStringAttribute("jvm.owner", ownerInternalName),
                        ChirStringAttribute("jvm.name", reference.name.asString()),
                    ),
            ),
        )
        return resultType.valueOrNull(expressionId)
            ?: throw Cfir2ChirConversionException("enum case reference produced no value", expression)
    }

    /**
     * 将可调用 reference 映射为本模块函数值或导入函数值。
     */
    private fun valueForCallableReference(
        reference: CfirResolvedNamedReference,
        expression: CfirExpression,
        arguments: List<ChirValue>,
        returnType: ChirTypeRef,
    ): ChirValue {
        val symbol = reference.resolvedSymbol
        return storage.getFunctionHeaderOrNull(symbol)?.asValue()
            ?: if (symbol is CfirCallableSymbol<*>) {
                importedFunctionValue(symbol, returnType, arguments)
            } else {
                valueForResolvedReference(reference, expression)
            }
    }

    /**
     * 尝试把赋值左值解析为可 store 的地址值。
     */
    private fun assignmentAddressOrNull(lValue: CfirExpression): ChirValue? {
        val access = lValue as? CfirQualifiedAccessExpression ?: return null
        val reference =
            access.calleeReference as? CfirResolvedNamedReference
                ?: throw Cfir2ChirConversionException("assignment target must be resolved before CHIR lowering", lValue)
        val staticField = storage.getVariableOrNull(reference.resolvedSymbol)
        if (staticField?.declaration?.staticOwnerId != null) return staticField.asAddressValue()
        if (access !is CfirNamedAccessExpression || access.dispatchReceiver != null || access.explicitReceiver != null) return null
        return when (val symbol = reference.resolvedSymbol) {
            is CfirValueParameterSymbol -> {
                storage.getParameter(symbol).asAddressValue()
            }

            is CfirVariableSymbol<*> -> {
                storage.getLocalVariableOrNull(symbol)?.asAddressValue()
                    ?: storage.getVariableOrNull(symbol)?.asAddressValue()
            }

            else -> {
                null
            }
        }
    }

    /**
     * 生成 CHIR store 内存表达式，并校验地址和值类型匹配。
     */
    private fun emitStore(
        targetAddress: ChirValue,
        value: ChirValue,
        source: CfirElement,
        allowImmutableInitialization: Boolean,
    ) {
        val referenceType =
            (targetAddress.type as? ChirResolvedTypeRef)?.type as? ChirRefType
                ?: throw Cfir2ChirConversionException(
                    "assignment target address must have CHIR ref type, actual ${targetAddress.type.renderName}",
                    source,
                )
        if (!referenceType.mutable && !allowImmutableInitialization) {
            throw Cfir2ChirConversionException("immutable CHIR address ${targetAddress.displayName} cannot be assigned", source)
        }
        if (value.type != referenceType.referencedType) {
            throw Cfir2ChirConversionException(
                "assignment value type ${value.type.renderName} does not match target ${referenceType.referencedType.renderName}",
                source,
            )
        }
        builder.emit(
            ChirMemoryExpression(
                semanticId = builder.nextId("store"),
                operation = "store",
                address = targetAddress,
                value = value,
            ),
        )
    }

    /**
     * Lower qualified access 的 dispatch/explicit receiver 操作数。
     */
    private fun CfirQualifiedAccessExpression.receiverOperands(): List<ChirValue> =
        listOfNotNull(
            dispatchReceiver?.let(::lowerExpression),
            explicitReceiver?.let(::lowerExpression),
        )

    /** 取得当前函数的 receiver 形参，并校验 CFIR this owner 与当前函数一致。 */
    private fun currentDispatchReceiverValue(
        owner: CfirThisOwnerSymbol<*>?,
        source: CfirElement,
    ): ChirValue {
        if (constructedTypeId != null && owner != null && owner === header.receiverOwnerSymbol) {
            val receiverType = header.receiverType ?: throw Cfir2ChirConversionException("constructor receiver type is missing", source)
            return ChirLocalValue(builder.nextId("this"), receiverType, "this")
        }
        val receiver = header.dispatchReceiverParameter
            ?: throw Cfir2ChirConversionException(
                "this receiver has no ABI parameter in ${header.name}",
                source,
            )
        if (owner == null || owner !== header.receiverOwnerSymbol) {
            throw Cfir2ChirConversionException(
                "this receiver owner does not match the current function receiver in ${header.name}",
                source,
            )
        }
        return ChirParameterValue(
            semanticId = receiver.semanticId,
            type = receiver.type,
            name = receiver.name,
            ownerFunctionId = header.semanticId,
        )
    }

    /** 将合法的派生类接收者显式转换到目标成员声明的 receiver 类型。 */
    private fun adaptDispatchReceiver(
        receiver: ChirValue,
        expectedType: ChirTypeRef,
        source: CfirExpression,
    ): ChirValue {
        if (ChirTypeRelations.areEquivalent(receiver.type, expectedType)) return receiver

        val sourceType = (receiver.type as? ChirResolvedTypeRef)?.type
        val targetType = (expectedType as? ChirResolvedTypeRef)?.type
        if (sourceType !is ChirRefType || targetType !is ChirRefType) {
            throw Cfir2ChirConversionException(
                "dispatch receiver conversion requires resolved reference types, actual ${receiver.type.renderName}, expected ${expectedType.renderName}",
                source,
            )
        }

        val expressionId = builder.nextElementId("dispatch_receiver_cast", source)
        builder.emit(
            ChirOtherExpression(
                semanticId = expressionId,
                operation = ChirOtherOperation.CANGJIE_TYPE_CAST_NA.canonicalName,
                operands = listOf(receiver),
                resultType = expectedType,
            ),
        )
        return expectedType.valueOrNull(expressionId)
            ?: throw Cfir2ChirConversionException(
                "dispatch receiver conversion did not produce a CHIR value",
                source,
            )
    }

    /**
     * Lower 表达式列表并要求每个表达式都产生 CHIR value。
     */
    private fun List<CfirExpression>.mapValueOperands(subject: String): List<ChirValue> =
        map { expression -> expression.lowerAsValue(subject) }

    /**
     * 在有值的 CHIR 操作数位置物化表达式值；Unit 调用仍先作为表达式降低以保留副作用，随后以 Unit 常量承载其值。
     */
    private fun CfirExpression.lowerAsValue(subject: String): ChirValue {
        lowerExpression(this)?.let { return it }
        val type = resultTypeOrNull()
        if (type == ChirResolvedTypeRef(ChirPrimitiveType.UNIT)) {
            return ChirConstantValue(
                semanticId = builder.nextElementId("unit-value", this),
                type = type,
                constant = ChirConstant.Zero,
            )
        }
        throw Cfir2ChirConversionException("$subject does not produce a CHIR value", this)
    }

    /**
     * 生成使用 `Cfir2ChirOperation` 命名的 CHIR other 表达式。
     */
    private fun emitOtherValue(
        operation: Cfir2ChirOperation,
        source: CfirElement,
        operands: List<ChirValue>,
        resultType: ChirTypeRef?,
        attributes: Set<ChirAttribute> = emptySet(),
    ): ChirValue? = emitOtherValue(operation.canonicalName, source, operands, resultType, attributes)

    /**
     * 生成使用 CHIR core other operation 命名的 CHIR other 表达式。
     */
    private fun emitOtherValue(
        operation: ChirOtherOperation,
        source: CfirElement,
        operands: List<ChirValue>,
        resultType: ChirTypeRef?,
        attributes: Set<ChirAttribute> = emptySet(),
    ): ChirValue? = emitOtherValue(operation.canonicalName, source, operands, resultType, attributes)

    /**
     * 生成通用 CHIR other 表达式，并在非 Unit 结果类型下返回对应局部值。
     */
    private fun emitOtherValue(
        operationName: String,
        source: CfirElement,
        operands: List<ChirValue>,
        resultType: ChirTypeRef?,
        attributes: Set<ChirAttribute> = emptySet(),
    ): ChirValue? {
        val expressionId =
            when (source) {
                is CfirExpression -> builder.nextElementId(operationName.substringAfterLast('.'), source)
                else -> builder.nextId(operationName.substringAfterLast('.'))
            }
        builder.emit(
            ChirOtherExpression(
                semanticId = expressionId,
                operation = operationName,
                operands = operands,
                resultType = resultType,
                attributes = attributes,
            ),
        )
        return resultType?.valueOrNull(expressionId)
    }

    /**
     * 读取表达式解析后的结果类型；缺失时返回空。
     */
    private fun CfirExpression.resultTypeOrNull(): ChirTypeRef? = coneTypeOrNull?.let(typeMapper::mapConeTypeRef)

    /**
     * 读取表达式解析后的结果类型；缺失时报转换异常。
     */
    private fun CfirExpression.requireResultType(): ChirTypeRef =
        resultTypeOrNull() ?: throw Cfir2ChirConversionException(
            "resolved CFIR expression ${this::class.qualifiedName} must carry Cone type before CHIR lowering",
            this,
        )

    /**
     * 将 CFIR type ref 映射并渲染为 CHIR 类型名称。
     */
    private fun CfirTypeRef.renderName(): String = typeMapper.mapTypeRef(this).renderName

    /**
     * 将 Cone 类型映射并渲染为 CHIR 类型名称。
     */
    private fun ConeCangJieType.renderName(): String = typeMapper.mapConeTypeRef(this).renderName

    /**
     * 要求控制流分支 fallthrough 时产生值。
     */
    private fun requireFallthroughValue(
        value: ChirValue?,
        source: CfirElement,
        owner: String,
    ): ChirValue = value ?: throw Cfir2ChirConversionException("$owner falls through without a CHIR value", source)

    /**
     * 为 CFIR 变量选择 CHIR 局部名称。
     */
    private fun CfirVariable.nameForChir(): String =
        when (this) {
            is CfirFieldVariable -> name.asString()

            is org.cangnova.cangjie.cfir.declarations.CfirResourceVariable -> name.asString()

            is CfirPatternBindingVariable -> name.asString()

            is CfirPatternVariable -> throw Cfir2ChirConversionException(
                "pattern variable container requires pattern binding lowering before CHIR local allocation",
                this,
            )

            is CfirValueParameter -> symbol.name.asString()
        }

    /**
     * 确保局部或匿名函数的 header 已经登记到共享声明存储。
     */
    private fun registerFunctionHeaderIfNeeded(function: CfirFunction) {
        if (storage.hasFunctionHeader(function.symbol)) return
        val functionId = components.callableId(function)
        val parameters = function.valueParameters.map { parameter ->
            val declaration = DefaultChirVariableDeclaration(
                semanticId = Cfir2ChirIds.parameterId(parameter),
                name = parameter.name.asString(),
                type = typeMapper.mapTypeRef(parameter.returnTypeRef),
                mutable = parameter.isVar,
            )
            storage.registerParameter(
                parameter.symbol,
                ChirParameterHeader(declaration, functionId),
            )
            declaration
        }
        storage.registerFunctionHeader(
            function.symbol,
            ChirFunctionHeader(
                semanticId = functionId,
                name = function.symbol.name.asString(),
                returnType = typeMapper.mapTypeRef(function.returnTypeRef),
                parameters = parameters,
                dispatchReceiverParameter = components.dispatchReceiverParameter(function, functionId),
                receiverType = function.dispatchReceiverType?.let(typeMapper::mapConeTypeRef),
                isStatic = function.status.isStatic,
                isAbstract = function.status.isAbstract,
                genericTypeParameters = typeMapper.mapTypeParameters(function.typeParameters),
            ),
        )
    }

    /**
     * 为当前模块外部的可调用符号创建导入函数值。
     */
    private fun importedFunctionValue(
        symbol: CfirCallableSymbol<*>,
        returnType: ChirTypeRef,
        arguments: List<ChirValue>,
    ): ChirImportedFunctionValue {
        val functionType = ChirResolvedTypeRef(ChirFunctionType(arguments.map { it.type }, returnType))
        return ChirImportedFunctionValue(
            semanticId = components.declarationId(symbol),
            type = functionType,
            name = symbol.callableId.toString(),
        )
    }

    /**
     * 为当前模块外部的变量符号创建导入变量值。
     */
    private fun importedVariableValue(
        symbol: CfirVariableSymbol<*>,
        type: ChirTypeRef,
    ): ChirImportedVariableValue =
        ChirImportedVariableValue(
            semanticId = components.declarationId(symbol),
            type = type,
            name = symbol.callableId.toString(),
        )

    /**
     * 把 CFIR reference 的名称和解析 symbol 写入 CHIR attribute。
     */
    private fun referenceAttributes(reference: CfirReference): Set<ChirAttribute> {
        val attributes = linkedSetOf<ChirAttribute>()
        if (reference is CfirNamedReference) {
            attributes += ChirStringAttribute("cfir.reference.name", reference.name.asString())
        }
        if (reference is CfirResolvedNamedReference) {
            attributes += ChirStringAttribute("cfir.reference.symbol", reference.resolvedSymbol.debugName)
        }
        return attributes
    }

    /**
     * 把 this reference 的隐式性、绑定 symbol 和诊断信息写入 CHIR attribute。
     */
    private fun thisReferenceAttributes(reference: CfirThisReference): Set<ChirAttribute> =
        attributes(
            "cfir.this.implicit" to reference.isImplicit.toString(),
            "cfir.this.symbol" to (reference.boundSymbol?.debugName ?: ""),
            "cfir.this.diagnostic" to (reference.diagnostic?.reason ?: ""),
        )

    /**
     * 为仅由绑定、tuple 和 tuple 子模式组成的模式计算每个绑定的实际字段路径。
     *
     * 枚举 payload 与 or-pattern 需要各自的判别和分支语义，不能伪装成 tuple 字段路径。
     */
    private fun CfirPattern.tupleFieldBindingProjections(
        inputType: ChirTypeRef,
        path: List<ULong> = emptyList(),
    ): List<PatternBindingProjection>? {
        return when (this) {
            is CfirBindingPattern -> {
                val nested = nestedPattern
                val nestedProjections = if (nested == null) {
                    emptyList()
                } else {
                    nested.tupleFieldBindingProjections(inputType, path) ?: return null
                }
                buildList {
                    bindingVariable?.let { binding -> add(PatternBindingProjection(binding, path)) }
                    addAll(nestedProjections)
                }
            }

            is CfirTuplePattern -> {
                val tupleType = (inputType as? ChirResolvedTypeRef)?.type as? ChirTupleType
                    ?: throw Cfir2ChirConversionException(
                        "tuple pattern requires tuple input but got ${inputType.renderName}",
                        this,
                    )
                if (elements.size != tupleType.elementTypes.size) {
                    throw Cfir2ChirConversionException(
                        "tuple pattern arity ${elements.size} does not match input tuple arity ${tupleType.elementTypes.size}",
                        this,
                    )
                }
                val projections = mutableListOf<PatternBindingProjection>()
                elements.forEachIndexed { index, element ->
                    val nested = element.tupleFieldBindingProjections(
                        tupleType.elementTypes[index],
                        path + index.toULong(),
                    ) ?: return null
                    projections += nested
                }
                projections
            }

            is CfirVarOrEnumPattern -> bindingVariable?.let { listOf(PatternBindingProjection(it, path)) }
            is CfirWildcardPattern -> emptyList()
            else -> null
        }
    }

    /**
     * 把 CFIR pattern 的运行时类型写入 CHIR attribute。
     */
    private fun patternAttributes(pattern: CfirPattern): Set<ChirAttribute> =
        attributes("cfir.pattern.kind" to (pattern::class.simpleName ?: "anonymous"))

    /**
     * 构造非空字符串值对应的 CHIR 字符串属性集合。
     */
    private fun attributes(vararg values: Pair<String, String>): Set<ChirAttribute> =
        values
            .filterTo(linkedSetOf()) { (_, value) -> value.isNotEmpty() }
            .mapTo(linkedSetOf()) { (key, value) -> ChirStringAttribute(key, value) }

    /**
     * 为非 Unit 类型生成表达式结果局部值。
     */
    private fun ChirTypeRef.valueOrNull(expressionId: ChirSemanticId): ChirValue? {
        if (isUnit()) return null
        val value = builder.resultValueOf(expressionId)
        if (value.type != this) throw Cfir2ChirConversionException("expression result type disagrees with its SSA definition")
        return value
    }

    /**
     * 判断 CHIR 类型是否为 Unit 或 Void。
     */
    private fun ChirTypeRef.isUnit(): Boolean =
        this == ChirResolvedTypeRef(ChirPrimitiveType.UNIT) || this == ChirResolvedTypeRef(ChirPrimitiveType.VOID)

    /**
     * 给值附加 predecessor block ID 属性，用于 phi 输入来源标记。
     */
    private fun ChirValue.withPredecessor(predecessorId: ChirSemanticId): ChirValue {
        val nextAttributes = attributes + ChirStringAttribute("pred", predecessorId.value)
        return when (this) {
            is ChirLocalValue -> copy(attributes = nextAttributes)
            is ChirConstantValue -> copy(attributes = nextAttributes)
            is ChirParameterValue -> copy(attributes = nextAttributes)
            is ChirGlobalValue -> copy(attributes = nextAttributes)
            is ChirImportedFunctionValue -> copy(attributes = nextAttributes)
            is ChirImportedVariableValue -> copy(attributes = nextAttributes)
            is ChirFunctionValue -> copy(attributes = nextAttributes)
            is ChirBlockValue -> copy(attributes = nextAttributes)
            else -> this
        }
    }

    /**
     * 活跃循环的 continue 与 break 目标 block。
     */
    private data class LoopBlocks(
        /**
         * continue 应跳转到的 block ID。
         */
        val continueBlockId: ChirSemanticId,
        /**
         * break 应跳转到的 block ID。
         */
        val breakBlockId: ChirSemanticId,
    )

    /**
     * 活跃 catch 分派的单条记录。
     */
    private data class ActiveCatchDispatch(
        /**
         * 异常恢复跳转目标 block ID。
         */
        val catchBlockId: ChirSemanticId,
        /**
         * handler 内绑定异常对象的局部名；null 表示丢弃异常对象。
         */
        val exceptionBindingName: String?,
        /**
         * 分派的异常类型点分名；所有已解析的仓颉 catch 均保留实际匹配类型。
         */
        val exceptionTypeName: String,
    )

    /**
     * 当前函数 lowering 的私有常量。
     */
    private companion object {
        /**
         * 可作为数组下标输入的整数类 CHIR 原始类型。
         */
        val integerLikeIndexTypes =
            setOf(
                ChirPrimitiveType.INT8,
                ChirPrimitiveType.INT16,
                ChirPrimitiveType.INT32,
                ChirPrimitiveType.INT64,
                ChirPrimitiveType.INT_NATIVE,
                ChirPrimitiveType.UINT8,
                ChirPrimitiveType.UINT16,
                ChirPrimitiveType.UINT32,
                ChirPrimitiveType.UINT64,
                ChirPrimitiveType.UINT_NATIVE,
            )
    }

    /**
     * 需要参与 phi 合并的分支 fallthrough 值。
     */
    private data class IncomingValue(
        /**
         * 分支 fallthrough 时产生的值；Unit 分支为空。
         */
        val value: ChirValue?,
        /**
         * 产生该值的前驱 block ID。
         */
        val predecessorId: ChirSemanticId,
        /**
         * 该值对应的源 CFIR 元素，用于错误定位。
         */
        val source: CfirElement,
    )

    /**
     * 模式绑定变量及其相对输入值的聚合字段路径。
     */
    private data class PatternBindingProjection(
        val binding: CfirPatternBindingVariable,
        val path: List<ULong>,
    )

    /**
     * 函数 body lowering 期间用于逐步构造 CHIR block 的可变 builder。
     */
    private class FunctionBodyBuilder(
        /**
         * 当前函数的语义 ID，作为所有合成 block/expression ID 的 owner。
         */
        private val ownerId: ChirSemanticId,
    ) {
        /**
         * 已创建的可变 block 列表。
         */
        private val blocks = mutableListOf<MutableBlock>()
        private val expressionResults = mutableMapOf<ChirSemanticId, ChirLocalValue>()

        /**
         * 当前正在接收表达式或终结符的可变 block。
         */
        private var currentBlock: MutableBlock? = null

        /**
         * 当前函数内用于生成唯一 ID 的递增序号。
         */
        private var nextIndex = 0

        /**
         * 当前 block 是否存在且尚未被 terminator 关闭。
         */
        val hasOpenCurrentBlock: Boolean
            get() = currentBlock?.terminator == null

        /**
         * 当前打开 block 的语义 ID。
         */
        val currentBlockId: ChirSemanticId
            get() = openCurrentBlock().semanticId

        /**
         * 使用自动生成 ID 创建并进入新 block。
         */
        fun enterNewBlock(name: String): MutableBlock = enterBlock(nextId(name), name)

        /**
         * 使用指定 ID 创建并进入新 block。
         */
        fun enterBlock(
            id: ChirSemanticId,
            name: String,
        ): MutableBlock {
            val block = MutableBlock(id, name)
            blocks += block
            currentBlock = block
            return block
        }

        /**
         * 清空当前 block，表示当前控制流路径已经无法继续追加表达式。
         */
        fun clearCurrentBlock() {
            currentBlock = null
        }

        /**
         * 向当前 block 追加表达式。
         */
        fun emit(expression: ChirExpression) {
            val block = openCurrentBlock()
            expression.resultLocalValue?.let { result ->
                if (expressionResults.put(expression.semanticId, result) != null) {
                    throw Cfir2ChirConversionException("duplicate expression result identity: " + expression.semanticId.value)
                }
            }
            block.expressions += expression
        }

        fun resultValueOf(expressionId: ChirSemanticId): ChirLocalValue = expressionResults[expressionId]
            ?: throw Cfir2ChirConversionException("missing expression result identity: " + expressionId.value)

        /**
         * 为当前 block 设置终结符。
         */
        fun terminate(terminator: ChirTerminator) {
            val block = openCurrentBlock()
            check(block.terminator == null) { "CHIR block ${block.name} is already terminated" }
            block.terminator = terminator
        }

        /**
         * 冻结所有可变 block，生成不可变 CHIR block 列表。
         */
        /** A conservative proof: no hidden throwing operations, and at least one explicit catch dispatch. */
        fun hasOnlyExplicitExceptionEdgesSince(entry: ChirSemanticId): Boolean {
            val start = blocks.indexOfFirst { it.semanticId == entry }
            if (start < 0) return false
            val region = blocks.subList(start, blocks.size)
            return region.all { it.expressions.isEmpty() } && region.any { block ->
                (block.terminator as? ChirThrowTerminator)?.catchDispatches?.isNotEmpty() == true
            }
        }

        fun freeze(): List<ChirBlock> =
            blocks.map { block ->
                ChirBlock(
                    semanticId = block.semanticId,
                    name = block.name,
                    expressions = block.expressions,
                    terminator =
                        block.terminator
                            ?: throw Cfir2ChirConversionException("CHIR block ${block.name} has no terminator"),
                )
            }

        /**
         * 生成当前函数内的下一个合成 ID。
         */
        fun nextId(kind: String): ChirSemanticId = Cfir2ChirIds.generatedId(kind, ownerId, nextIndex++)

        /**
         * 基于 CFIR 表达式源码信息生成当前函数内的下一个元素 ID。
         */
        fun nextElementId(
            kind: String,
            expression: CfirExpression,
        ): ChirSemanticId = Cfir2ChirIds.elementId(kind, expression, ownerId, nextIndex++)

        /**
         * 返回当前打开 block；不存在时报告转换异常。
         */
        private fun openCurrentBlock(): MutableBlock =
            currentBlock ?: throw Cfir2ChirConversionException("no open CHIR block in function body converter")
    }

    /**
     * FunctionBodyBuilder 内部使用的可变 block 表示。
     */
    private data class MutableBlock(
        /**
         * block 的稳定语义 ID。
         */
        val semanticId: ChirSemanticId,
        /**
         * block 的调试名称。
         */
        val name: String,
        /**
         * block 内已追加的表达式列表。
         */
        val expressions: MutableList<ChirExpression> = mutableListOf(),
        /**
         * block 的终结符；冻结前必须存在。
         */
        var terminator: ChirTerminator? = null,
    )
}


/** One source field initializer, lowered inside its owning constructor. */
internal data class Cfir2ChirInstanceInitializer(
    val target: ChirSemanticId,
    val expression: CfirExpression,
    val expectedType: CfirTypeRef,
)
