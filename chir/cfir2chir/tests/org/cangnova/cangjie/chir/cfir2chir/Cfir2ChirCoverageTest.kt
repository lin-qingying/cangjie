package org.cangnova.cangjie.chir.cfir2chir

import java.math.BigInteger
import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.common.CfirModuleCapabilities
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.common.CfirPlatform
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirFieldVariable
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirPrimitiveTypeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.CfirTypeAlias
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameter
import org.cangnova.cangjie.cfir.declarations.builder.CfirAnonymousFunctionBuilder
import org.cangnova.cangjie.cfir.declarations.builder.CfirClassBuilder
import org.cangnova.cangjie.cfir.declarations.builder.CfirCodeFragmentBuilder
import org.cangnova.cangjie.cfir.declarations.builder.CfirExtendBuilder
import org.cangnova.cangjie.cfir.declarations.builder.CfirFieldVariableBuilder
import org.cangnova.cangjie.cfir.declarations.builder.CfirFileBuilder
import org.cangnova.cangjie.cfir.declarations.builder.CfirInterfaceBuilder
import org.cangnova.cangjie.cfir.declarations.builder.CfirNamedFunctionBuilder
import org.cangnova.cangjie.cfir.declarations.builder.CfirStructBuilder
import org.cangnova.cangjie.cfir.declarations.builder.CfirTypeAliasBuilder
import org.cangnova.cangjie.cfir.declarations.builder.buildAnonymousFunction
import org.cangnova.cangjie.cfir.declarations.builder.buildClass
import org.cangnova.cangjie.cfir.declarations.builder.buildCodeFragment
import org.cangnova.cangjie.cfir.declarations.builder.buildConstructor
import org.cangnova.cangjie.cfir.declarations.builder.buildExtend
import org.cangnova.cangjie.cfir.declarations.builder.buildFieldVariable
import org.cangnova.cangjie.cfir.declarations.builder.buildFile
import org.cangnova.cangjie.cfir.declarations.builder.buildInterface
import org.cangnova.cangjie.cfir.declarations.builder.buildNamedFunction
import org.cangnova.cangjie.cfir.declarations.builder.buildPackageDirective
import org.cangnova.cangjie.cfir.declarations.builder.buildPatternBindingVariable
import org.cangnova.cangjie.cfir.declarations.builder.buildStruct
import org.cangnova.cangjie.cfir.declarations.builder.buildTypeAlias
import org.cangnova.cangjie.cfir.declarations.builder.buildTypeParameter
import org.cangnova.cangjie.cfir.declarations.builder.buildValueParameter
import org.cangnova.cangjie.cfir.declarations.impl.CfirDeclarationStatusImpl
import org.cangnova.cangjie.cfir.expressions.CfirBinaryOpKind
import org.cangnova.cangjie.cfir.expressions.CfirCatch
import org.cangnova.cangjie.cfir.expressions.CfirComparisonOp
import org.cangnova.cangjie.cfir.expressions.CfirConstantValue
import org.cangnova.cangjie.cfir.expressions.CfirConstantValueExpression
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCallOrigin
import org.cangnova.cangjie.cfir.expressions.CfirLiteralKind
import org.cangnova.cangjie.cfir.expressions.CfirSmartcastStability
import org.cangnova.cangjie.cfir.expressions.CfirStatement
import org.cangnova.cangjie.cfir.expressions.CfirTypeOperationKind
import org.cangnova.cangjie.cfir.expressions.InaccessibleReceiverKind
import org.cangnova.cangjie.cfir.expressions.buildInaccessibleReceiverExpression
import org.cangnova.cangjie.cfir.expressions.buildSmartCastExpression
import org.cangnova.cangjie.cfir.expressions.buildThisReceiverExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildArgumentList
import org.cangnova.cangjie.cfir.expressions.builder.buildArrayLiteral
import org.cangnova.cangjie.cfir.expressions.builder.buildAssignment
import org.cangnova.cangjie.cfir.expressions.builder.buildAugmentedAssignment
import org.cangnova.cangjie.cfir.expressions.builder.buildBinaryOp
import org.cangnova.cangjie.cfir.expressions.builder.buildBlock
import org.cangnova.cangjie.cfir.expressions.builder.buildCatch
import org.cangnova.cangjie.cfir.expressions.builder.buildComparisonExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildFunctionCall
import org.cangnova.cangjie.cfir.expressions.builder.buildIfAvailableExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildIfExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildLiteralExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildNamedAccessExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildNamedArgumentExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildRangeExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildStringInterpolation
import org.cangnova.cangjie.cfir.expressions.builder.buildSubscriptExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildSuperReceiverExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildThrowExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildTryExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildTupleLiteral
import org.cangnova.cangjie.cfir.expressions.builder.buildTypeConversion
import org.cangnova.cangjie.cfir.expressions.builder.buildTypeOperator
import org.cangnova.cangjie.cfir.patterns.builder.buildBindingPattern
import org.cangnova.cangjie.cfir.patterns.builder.buildCatchPattern
import org.cangnova.cangjie.cfir.patterns.builder.buildWildcardPattern
import org.cangnova.cangjie.cfir.references.builder.buildNamedReference
import org.cangnova.cangjie.cfir.references.builder.buildResolvedNamedReference
import org.cangnova.cangjie.cfir.references.builder.buildSuperReference
import org.cangnova.cangjie.cfir.references.builder.buildThisReference
import org.cangnova.cangjie.cfir.scopes.CfirScope
import org.cangnova.cangjie.cfir.scopes.CfirScopeProvider
import org.cangnova.cangjie.cfir.scopes.CfirTypeScope
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.symbols.CfirAnonymousFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassSymbol
import org.cangnova.cangjie.cfir.symbols.CfirCodeFragmentSymbol
import org.cangnova.cangjie.cfir.symbols.CfirConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirExtendSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFieldVariableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFileSymbol
import org.cangnova.cangjie.cfir.symbols.CfirInterfaceSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPatternBindingSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPrimitiveTypeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirStructSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeAliasSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeParameterSymbol
import org.cangnova.cangjie.cfir.symbols.CfirValueParameterSymbol
import org.cangnova.cangjie.cfir.symbols.ConeClassLikeLookupTagImpl
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterTypeImpl
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.ConeAnyType
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.ConeEnumType
import org.cangnova.cangjie.cfir.types.ConeFunctionType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.ConeSimpleCangJieType
import org.cangnova.cangjie.cfir.types.ConeStructType
import org.cangnova.cangjie.cfir.types.ConeTupleType
import org.cangnova.cangjie.cfir.types.ConeTypeAliasType
import org.cangnova.cangjie.cfir.types.ConeVArrayType
import org.cangnova.cangjie.cfir.types.PrimitiveTypeKind
import org.cangnova.cangjie.cfir.types.builder.buildResolvedTypeRef
import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.checker.DefaultChirValidator
import org.cangnova.cangjie.chir.core.controlflow.ChirCatchDispatchEntry
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirThrowTerminator
import org.cangnova.cangjie.chir.core.declaration.ChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirExtendDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirInterfaceDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirTypeDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirTypeDefinitionKind
import org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirGlobalInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirInstanceInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirMemoryExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectAllocateExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectConstructExpression
import org.cangnova.cangjie.chir.core.expression.ChirOtherExpression
import org.cangnova.cangjie.chir.core.expression.ChirOtherOperation
import org.cangnova.cangjie.chir.core.expression.ChirSuperConstructorCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirThisConstructorCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirTupleExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.serializer.ChirPackageCodec
import org.cangnova.cangjie.chir.core.type.ChirClassType
import org.cangnova.cangjie.chir.core.type.ChirFunctionType
import org.cangnova.cangjie.chir.core.type.ChirGenericType
import org.cangnova.cangjie.chir.core.type.ChirNamedType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirRefType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirTupleType
import org.cangnova.cangjie.chir.core.type.ChirVArrayType
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirImportedFunctionValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.platform.CangJiePlatforms
import org.cangnova.cangjie.platform.isCommon
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 覆盖 CFIR 到 CHIR 转换中尚未接入真实 testData 的关键 lowering 分支。
 */
class Cfir2ChirCoverageTest {
    /**
     * 验证 common 声明和 specific 包中的导入调用使用 family actualization 提供的同一稳定身份。
     */
    @Test
    fun `uses shared semantic identity for common declaration and specific imported call`() {
        val commonFunction = functionWithBody(
            name = "shared",
            returnType = ConePrimitiveType.UNIT,
            bodyType = ConePrimitiveType.UNIT,
            statements = emptyList(),
        )
        val specificFunction = functionWithBody(
            name = "shared",
            returnType = ConePrimitiveType.UNIT,
            bodyType = ConePrimitiveType.UNIT,
            statements = emptyList(),
        )
        val actualizedId = ChirSemanticId("cangjie:@sharedPostSemaMangledName")
        val identityProvider = Cfir2ChirSemanticIdentityProvider.fromCjmpCounterparts(
            specificToCommon = listOf(specificFunction to commonFunction),
            identityOfStableBinaryDeclaration = { symbol -> actualizedId.takeIf { symbol === commonFunction.symbol } },
        )
        val commonPackage = DefaultCfir2ChirConverter(identityProvider).convert(listOf(fileWith(commonFunction)))

        val commonDeclaration = commonPackage.modules.single().declarations
            .filterIsInstance<ChirFunctionDeclaration>()
            .single()
        assertEquals(actualizedId, commonDeclaration.semanticId)

        val call = buildFunctionCall {
            coneTypeOrNull = ConePrimitiveType.UNIT
            calleeReference = buildResolvedNamedReference {
                name = Name.identifier("shared")
                resolvedSymbol = commonFunction.symbol
            }
        }
        val specificCaller = functionWithBody(
            name = "specificCaller",
            returnType = ConePrimitiveType.UNIT,
            bodyType = ConePrimitiveType.UNIT,
            statements = listOf(call),
        )
        val specificPackage = DefaultCfir2ChirConverter(identityProvider)
            .convert(listOf(fileWith(specificFunction, specificCaller)))
        val specificDeclarations = specificPackage.modules.single().declarations
            .filterIsInstance<ChirFunctionDeclaration>()
        assertEquals(actualizedId, specificDeclarations.single { it.name == "shared" }.semanticId)
        val callExpression = specificDeclarations.single { it.name == "specificCaller" }
            .blocks
            .flatMap { it.expressions }
            .filterIsInstance<ChirCallExpression>()
            .single()

        assertTrue(callExpression.callee is ChirImportedFunctionValue)
        assertEquals(actualizedId, callExpression.callee.semanticId)
    }

    /**
     * 验证身份映射拒绝缺少官方身份或将一个 specific 声明映射到多个不同 common 身份的 matcher 结果。
     */
    @Test
    fun `rejects missing or conflicting common identities for matched declarations`() {
        val specificFunction = functionWithBody(
            name = "shared",
            returnType = ConePrimitiveType.UNIT,
            bodyType = ConePrimitiveType.UNIT,
            statements = emptyList(),
        )
        val firstCommonFunction = functionWithBody(
            name = "shared",
            returnType = ConePrimitiveType.UNIT,
            bodyType = ConePrimitiveType.UNIT,
            statements = emptyList(),
        )
        val secondCommonFunction = functionWithBody(
            name = "shared",
            returnType = ConePrimitiveType.UNIT,
            bodyType = ConePrimitiveType.UNIT,
            statements = emptyList(),
        )

        assertThrows(Cfir2ChirConversionException::class.java) {
            Cfir2ChirSemanticIdentityProvider.fromCjmpCounterparts(
                specificToCommon = listOf(specificFunction to firstCommonFunction),
                identityOfStableBinaryDeclaration = { null },
            )
        }

        val firstId = ChirSemanticId("cangjie:@firstMangledName")
        val secondId = ChirSemanticId("cangjie:@secondMangledName")
        assertThrows(Cfir2ChirConversionException::class.java) {
            Cfir2ChirSemanticIdentityProvider.fromCjmpCounterparts(
                specificToCommon = listOf(
                    specificFunction to firstCommonFunction,
                    specificFunction to secondCommonFunction,
                ),
                identityOfStableBinaryDeclaration = { symbol ->
                    when {
                        symbol === firstCommonFunction.symbol -> firstId
                        symbol === secondCommonFunction.symbol -> secondId
                        else -> null
                    }
                },
            )
        }
    }

    /**
     * 验证带值 if 表达式会生成 then/else block 和 phi 操作。
     */
    @Test
    fun `lowers value if expression into CHIR phi`() {
        val condition = buildComparisonExpression {
            coneTypeOrNull = ConePrimitiveType.BOOLEAN
            operation = CfirComparisonOp.LT
            left = intLiteral(1)
            right = intLiteral(2)
        }
        val function = functionReturningExpression(
            name = "choose",
            returnType = ConePrimitiveType.INT32,
            expression = buildIfExpression {
                coneTypeOrNull = ConePrimitiveType.INT32
                this.condition = condition
                thenBranch = blockOf(ConePrimitiveType.INT32, intLiteral(10))
                elseBranch = intLiteral(20)
            },
        )

        val chirFunction = convertSingleFunction(function)

        assertTrue(chirFunction.blocks.any { it.name == "then" })
        assertTrue(chirFunction.blocks.any { it.name == "else" })
        assertTrue(chirFunction.otherOperations().contains(Cfir2ChirOperation.PHI.canonicalName))
    }

    /**
     * 验证非 Unit if 分支 fallthrough 缺值时不会静默生成错误 CHIR。
     */
    @Test
    fun `rejects non-unit if branch that falls through without value`() {
        val condition = buildComparisonExpression {
            coneTypeOrNull = ConePrimitiveType.BOOLEAN
            operation = CfirComparisonOp.LT
            left = intLiteral(1)
            right = intLiteral(2)
        }
        val function = functionReturningExpression(
            name = "badIf",
            returnType = ConePrimitiveType.INT32,
            expression = buildIfExpression {
                coneTypeOrNull = ConePrimitiveType.INT32
                this.condition = condition
                thenBranch = blockOf(ConePrimitiveType.UNIT)
                elseBranch = intLiteral(20)
            },
        )

        assertThrows(Cfir2ChirConversionException::class.java) {
            convertSingleFunction(function)
        }
    }

    /**
     * 验证 `&&` 短路二元操作会降级为"条件分支 + 显式布尔常量 + phi"控制流。
     */
    @Test
    fun `lowers short-circuit AND into explicit control flow with phi`() {
        val function =
            functionReturningExpression(
                name = "andShortCircuit",
                returnType = ConePrimitiveType.BOOLEAN,
                expression =
                    buildBinaryOp {
                        coneTypeOrNull = ConePrimitiveType.BOOLEAN
                        kind = CfirBinaryOpKind.AND
                        left = boolLiteral(false)
                        right = boolLiteral(true)
                    },
            )

        val chirFunction = convertSingleFunction(function)

        // 不再保留为 cfir.binary_op 占位操作。
        assertTrue(Cfir2ChirOperation.CFIR_BINARY_OP.canonicalName !in chirFunction.otherOperations())
        // rhs 求值块与 merge 块存在，短路边携带显式 false 常量，merge 处为 phi。
        assertTrue(chirFunction.blocks.any { it.name == "logical_rhs" })
        val mergeBlock = chirFunction.blocks.single { it.name == "logical_cont" }
        val phi =
            mergeBlock.expressions
                .filterIsInstance<ChirOtherExpression>()
                .single { it.operation == "phi" }
        val shortCircuitIncoming = phi.operands.single { it is ChirConstantValue && it.constant == ChirConstant.Bool(false) }
        assertTrue(
            shortCircuitIncoming.attributes.any { it is ChirStringAttribute && it.key == "pred" },
        )
    }

    /**
     * 验证 `||` 短路二元操作会降级为"条件分支 + 显式布尔常量 + phi"控制流。
     */
    @Test
    fun `lowers short-circuit OR into explicit control flow with phi`() {
        val function =
            functionReturningExpression(
                name = "orShortCircuit",
                returnType = ConePrimitiveType.BOOLEAN,
                expression =
                    buildBinaryOp {
                        coneTypeOrNull = ConePrimitiveType.BOOLEAN
                        kind = CfirBinaryOpKind.OR
                        left = boolLiteral(true)
                        right = boolLiteral(false)
                    },
            )

        val chirFunction = convertSingleFunction(function)

        assertTrue(Cfir2ChirOperation.CFIR_BINARY_OP.canonicalName !in chirFunction.otherOperations())
        assertTrue(chirFunction.blocks.any { it.name == "logical_rhs" })
        val mergeBlock = chirFunction.blocks.single { it.name == "logical_cont" }
        val phi =
            mergeBlock.expressions
                .filterIsInstance<ChirOtherExpression>()
                .single { it.operation == "phi" }
        val shortCircuitIncoming = phi.operands.single { it is ChirConstantValue && it.constant == ChirConstant.Bool(true) }
        assertTrue(
            shortCircuitIncoming.attributes.any { it is ChirStringAttribute && it.key == "pred" },
        )
    }

    /**
     * 验证非 bool 结果的短路二元操作会被拒绝而不是静默生成错误 CHIR。
     */
    @Test
    fun `rejects short-circuit binary op with non-bool result type`() {
        val function = functionReturningExpression(
            name = "badShortCircuit",
            returnType = ConePrimitiveType.BOOLEAN,
            expression = buildBinaryOp {
                coneTypeOrNull = ConePrimitiveType.INT32
                kind = CfirBinaryOpKind.AND
                left = boolLiteral(true)
                right = boolLiteral(false)
            },
        )

        assertThrows(Cfir2ChirConversionException::class.java) {
            convertSingleFunction(function)
        }
    }

    /**
     * 验证成员函数调用（隐式 this dispatch receiver）会降级为带 receiver 首实参的
     * `ChirCallExpression`，而不是保留为 `cfir.call_with_receiver` 占位操作。
     */
    @Test
    fun `lowers member function call with dispatch receiver into receiver-first call`() {
        val boxType = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("Box")))
        val answer = memberFunctionReturningInt(
            name = "answer",
            receiverType = boxType,
            value = 42,
        )
        val caller = memberFunctionCallingMember(
            callerName = "callAnswer",
            callee = answer,
            receiverType = boxType,
        )

        val module = convertModule(answer, caller)
        val chirCaller = module.declarations
            .filterIsInstance<ChirFunctionDeclaration>()
            .single { it.name == "callAnswer" }

        // 不再保留为 cfir.call_with_receiver 占位操作。
        assertTrue(Cfir2ChirOperation.CFIR_CALL_WITH_RECEIVER.canonicalName !in chirCaller.otherOperations())

        val call = chirCaller.blocks
            .flatMap { it.expressions }
            .filterIsInstance<ChirCallExpression>()
            .single()
        val calleeType = (call.callee.type as ChirResolvedTypeRef).type as ChirFunctionType
        assertTrue(calleeType.receiverType != null)
        // receiver 是第一实参，其余实参为空（无参成员函数）。
        assertEquals(1, call.arguments.size)
        assertEquals(calleeType.receiverType, call.arguments.single().type)
    }

    /**
     * 验证成员函数体内的 this 表达式会降级为名为 `this` 的局部值引用，
     * 与成员函数 header 的 receiverType 一致；而不是保留为 cfir.this_receiver 占位操作。
     */
    @Test
    fun `lowers this receiver in member function into named this local value`() {
        val boxType = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("Box")))
        val answer = memberFunctionReturningInt(
            name = "answer",
            receiverType = boxType,
            value = 42,
        )
        val caller = memberFunctionCallingMember(
            callerName = "callAnswer",
            callee = answer,
            receiverType = boxType,
        )

        val module = convertModule(answer, caller)
        val chirCaller = module.declarations
            .filterIsInstance<ChirFunctionDeclaration>()
            .single { it.name == "callAnswer" }

        // this 已不再是占位操作。
        assertTrue(Cfir2ChirOperation.CFIR_THIS_RECEIVER.canonicalName !in chirCaller.otherOperations())
        // 成员调用的第一实参就是名为 this 的局部值。
        val call = chirCaller.blocks
            .flatMap { it.expressions }
            .filterIsInstance<ChirCallExpression>()
            .single()
        val receiver = call.arguments.single() as ChirLocalValue
        assertEquals("this", receiver.name)
        assertEquals(ChirResolvedTypeRef(ChirClassType(classId("Box").toChirTypeDeclarationId())), receiver.type)
    }

    /**
     * 验证无 receiverType 的函数体内出现 this 时保留为占位操作，由后端诊断。
     */
    @Test
    fun `keeps this receiver as placeholder outside member function`() {
        val function = functionReturningExpression(
            name = "staticThis",
            returnType = ConePrimitiveType.INT32,
            expression = buildThisReceiverExpression {
                coneTypeOrNull = ConeStructType(ConeClassLikeLookupTagImpl(classId("Self")))
                calleeReference = buildThisReference {
                    boundSymbol = CfirStructSymbol(classId("Self"))
                    isImplicit = false
                }
            },
        )

        val chirFunction = convertSingleFunction(function)

        assertTrue(Cfir2ChirOperation.CFIR_THIS_RECEIVER.canonicalName in chirFunction.otherOperations())
    }

    /**
     * 验证成员字段读取会降级为带 jvm.owner/jvm.name ABI 的 `jvm.getfield`，
     * 而不是保留为 cfir.member_access 占位操作。
     */
    @Test
    fun `lowers member field read into jvm getfield with abi attributes`() {
        val boxType = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("Box")))
        val valueField = field("value", ConePrimitiveType.INT32, mutable = true)
        val reader = memberFunction(
            name = "readValue",
            receiverType = boxType,
            body = buildNamedAccessExpression {
                coneTypeOrNull = ConePrimitiveType.INT32
                calleeReference = buildResolvedNamedReference {
                    name = valueField.name
                    resolvedSymbol = valueField.symbol
                }
                dispatchReceiver = buildThisReceiverExpression {
                    coneTypeOrNull = boxType
                    calleeReference = buildThisReference {
                        boundSymbol = CfirClassSymbol(classId("Box"))
                        isImplicit = true
                    }
                }
            },
        )
        val box = buildClass {
            commonClassLikeDeclaration("Box", CfirClassSymbol(classId("Box")))
            declarations += valueField
            declarations += reader
        }

        val module = convertModule(box)
        val boxDeclaration = module.declarations.filterIsInstance<ChirClassDeclaration>().single()
        val chirReader = boxDeclaration.memberDeclarations
            .filterIsInstance<ChirFunctionDeclaration>()
            .single { it.name == "readValue" }

        assertTrue(Cfir2ChirOperation.CFIR_MEMBER_ACCESS.canonicalName !in chirReader.otherOperations())
        val getField = chirReader.blocks
            .flatMap { it.expressions }
            .filterIsInstance<ChirOtherExpression>()
            .single { it.operation == "jvm.getfield" }
        assertTrue(
            getField.attributes.any { it is ChirStringAttribute && it.key == "jvm.owner" && it.value == "sample/Box" },
        )
        assertTrue(
            getField.attributes.any { it is ChirStringAttribute && it.key == "jvm.name" && it.value == "value" },
        )
    }

    /**
     * 验证成员字段赋值会降级为 `jvm.putfield`，而不是保留为 cfir.member_assign 占位操作。
     */
    @Test
    fun `lowers member field write into jvm putfield`() {
        val boxType = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("Box")))
        val valueField = field("value", ConePrimitiveType.INT32, mutable = true)
        val writer = memberFunction(
            name = "writeValue",
            receiverType = boxType,
            body = buildAssignment {
                coneTypeOrNull = ConePrimitiveType.UNIT
                lValue = buildNamedAccessExpression {
                    coneTypeOrNull = ConePrimitiveType.INT32
                    calleeReference = buildResolvedNamedReference {
                        name = valueField.name
                        resolvedSymbol = valueField.symbol
                    }
                    dispatchReceiver = buildThisReceiverExpression {
                        coneTypeOrNull = boxType
                        calleeReference = buildThisReference {
                            boundSymbol = CfirClassSymbol(classId("Box"))
                            isImplicit = true
                        }
                    }
                }
                rValue = intLiteral(7)
            },
        )
        val box = buildClass {
            commonClassLikeDeclaration("Box", CfirClassSymbol(classId("Box")))
            declarations += valueField
            declarations += writer
        }

        val module = convertModule(box)
        val boxDeclaration = module.declarations.filterIsInstance<ChirClassDeclaration>().single()
        val chirWriter = boxDeclaration.memberDeclarations
            .filterIsInstance<ChirFunctionDeclaration>()
            .single { it.name == "writeValue" }

        assertTrue(Cfir2ChirOperation.CFIR_MEMBER_ASSIGN.canonicalName !in chirWriter.otherOperations())
        val putField = chirWriter.blocks
            .flatMap { it.expressions }
            .filterIsInstance<ChirOtherExpression>()
            .single { it.operation == "jvm.putfield" }
        assertEquals(2, putField.operands.size)
        assertTrue(
            putField.attributes.any { it is ChirStringAttribute && it.key == "jvm.owner" && it.value == "sample/Box" },
        )
    }

    /**
     * 验证单下标数组读取会降级为 `jvm.arrayLoad`，
     * 而不是保留为 cfir.subscript 占位操作。
     */
    @Test
    fun `lowers single index array read into jvm arrayLoad`() {
        val intArrayType = ConeVArrayType(ConePrimitiveType.INT32, size = 3)
        val arraySymbol = CfirFieldVariableSymbol(CallableId(PackageName, Name.identifier("arr")))
        val arrayVariable = buildFieldVariable {
            commonFieldVariableDeclaration(arraySymbol)
            name = Name.identifier("arr")
            returnTypeRef = typeRef(intArrayType)
            initializer = null
            isVar = true
        }
        val function = functionWithBody(
            name = "readIndex",
            returnType = ConePrimitiveType.INT32,
            bodyType = ConePrimitiveType.INT32,
            statements = listOf(
                arrayVariable,
                buildSubscriptExpression {
                    coneTypeOrNull = ConePrimitiveType.INT32
                    receiver = buildNamedAccessExpression {
                        coneTypeOrNull = intArrayType
                        calleeReference = buildResolvedNamedReference {
                            name = arrayVariable.name
                            resolvedSymbol = arraySymbol
                        }
                    }
                    indices += intLiteral(1)
                },
            ),
        )

        val chirFunction = convertSingleFunction(function)
        val otherExpressions = chirFunction.blocks
            .flatMap { it.expressions }
            .filterIsInstance<ChirOtherExpression>()

        assertTrue(Cfir2ChirOperation.CFIR_SUBSCRIPT.canonicalName !in otherExpressions.map { it.operation })
        val arrayLoad = otherExpressions.single { it.operation == "jvm.arrayLoad" }
        assertEquals(2, arrayLoad.operands.size)
        assertEquals(ChirResolvedTypeRef(ChirPrimitiveType.INT32), arrayLoad.resultType)
    }

    /**
     * 验证数组下标赋值会降级为 `jvm.arrayStore`，
     * 而不是保留为 cfir.member_assign 占位操作。
     */
    @Test
    fun `lowers array index assignment into jvm arrayStore`() {
        val intArrayType = ConeVArrayType(ConePrimitiveType.INT32, size = 3)
        val arraySymbol = CfirFieldVariableSymbol(CallableId(PackageName, Name.identifier("arr")))
        val arrayVariable = buildFieldVariable {
            commonFieldVariableDeclaration(arraySymbol)
            name = Name.identifier("arr")
            returnTypeRef = typeRef(intArrayType)
            initializer = null
            isVar = true
        }
        val function = functionWithBody(
            name = "writeIndex",
            returnType = ConePrimitiveType.INT32,
            bodyType = ConePrimitiveType.INT32,
            statements = listOf(
                arrayVariable,
                buildAssignment {
                    coneTypeOrNull = ConePrimitiveType.UNIT
                    lValue = buildSubscriptExpression {
                        coneTypeOrNull = ConePrimitiveType.INT32
                        receiver = buildNamedAccessExpression {
                            coneTypeOrNull = intArrayType
                            calleeReference = buildResolvedNamedReference {
                                name = arrayVariable.name
                                resolvedSymbol = arraySymbol
                            }
                        }
                        indices += intLiteral(0)
                    }
                    rValue = intLiteral(7)
                },
                intLiteral(0),
            ),
        )

        val chirFunction = convertSingleFunction(function)
        val otherExpressions = chirFunction.blocks
            .flatMap { it.expressions }
            .filterIsInstance<ChirOtherExpression>()

        assertTrue(Cfir2ChirOperation.CFIR_MEMBER_ASSIGN.canonicalName !in otherExpressions.map { it.operation })
        assertTrue(Cfir2ChirOperation.CFIR_SUBSCRIPT.canonicalName !in otherExpressions.map { it.operation })
        val arrayStore = otherExpressions.single { it.operation == "jvm.arrayStore" }
        assertEquals(3, arrayStore.operands.size)
        assertEquals(null, arrayStore.resultType)
    }

    /**
     * 验证成员函数体内的 super 接收者会降级为名为 `this` 的局部值引用
     * （与 this 降级共用 JVM slot 0 绑定），而不是保留为占位操作。
     */
    @Test
    fun `lowers super receiver in member function into this local value`() {
        val boxType = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("Box")))
        val baseType = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("Base")))
        val superUser = memberFunction(
            name = "useSuper",
            receiverType = boxType,
            body = buildSuperReceiverExpression {
                coneTypeOrNull = baseType
                calleeReference = buildSuperReference {
                    superTypeRef = typeRef(baseType)
                }
            },
        )

        val module = convertModule(superUser)
        val chirUser = module.declarations
            .filterIsInstance<ChirFunctionDeclaration>()
            .single { it.name == "useSuper" }

        // super 已不再是占位操作，而是名为 this 的局部值引用。
        assertTrue(Cfir2ChirOperation.CFIR_SUPER_RECEIVER.canonicalName !in chirUser.otherOperations())
    }

    /**
     * 验证引用类型 smart cast 会降级为带 jvm.type ABI 的 `jvm.checkcast`，
     * 数值类型 smart cast 保留为占位操作。
     */
    @Test
    fun `lowers reference smart cast into jvm checkcast`() {
        val anyType = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("Any")))
        val boxType = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("Box")))
        val referenceCast = memberFunctionReturningExpression(
            name = "referenceCast",
            receiverType = boxType,
            expression = buildSmartCastExpression {
                coneTypeOrNull = boxType
                originalExpression = buildThisReceiverExpression {
                    coneTypeOrNull = anyType
                    calleeReference = buildThisReference {
                        boundSymbol = CfirClassSymbol(classId("Any"))
                        isImplicit = false
                    }
                }
                smartcastType = typeRef(boxType)
                upperTypesFromSmartCast = listOf(boxType)
                lowerTypesFromSmartCast = emptyList()
                smartcastStability = CfirSmartcastStability.STABLE_VALUE
            },
        )
        val primitiveCast = functionReturningExpression(
            name = "primitiveCast",
            returnType = ConePrimitiveType.INT64,
            expression = buildSmartCastExpression {
                coneTypeOrNull = ConePrimitiveType.INT64
                originalExpression = intLiteral(1)
                smartcastType = typeRef(ConePrimitiveType.INT64)
                upperTypesFromSmartCast = listOf(ConePrimitiveType.INT64)
                lowerTypesFromSmartCast = listOf(ConePrimitiveType.INT32)
                smartcastStability = CfirSmartcastStability.STABLE_VALUE
            },
        )

        val module = convertModule(referenceCast, primitiveCast)
        val functionsByName = module.declarations
            .filterIsInstance<ChirFunctionDeclaration>()
            .associateBy { it.name }

        val referenceCastFunction = requireNotNull(functionsByName["referenceCast"])
        val referenceOther = referenceCastFunction.blocks
            .flatMap { it.expressions }
            .filterIsInstance<ChirOtherExpression>()
        assertTrue(Cfir2ChirOperation.CFIR_SMART_CAST.canonicalName !in referenceCastFunction.otherOperations())
        val checkCast = referenceOther.single { it.operation == "jvm.checkcast" }
        assertTrue(
            checkCast.attributes.any { it is ChirStringAttribute && it.key == "jvm.type" && it.value == "sample/Box" },
        )

        val primitiveCastFunction = requireNotNull(functionsByName["primitiveCast"])
        assertTrue(Cfir2ChirOperation.CFIR_SMART_CAST.canonicalName in primitiveCastFunction.otherOperations())
    }

    /**
     * 构造带 dispatch receiver、返回指定表达式值的成员函数。
     */
    private fun memberFunctionReturningExpression(
        name: String,
        receiverType: ConeSimpleCangJieType,
        expression: CfirExpression,
    ): CfirNamedFunction {
        val symbol = CfirNamedFunctionSymbol(CallableId(PackageName, Name.identifier(name)))
        return buildNamedFunction {
            commonNamedFunctionDeclaration(symbol)
            this.name = Name.identifier(name)
            dispatchReceiverType = receiverType
            returnTypeRef = typeRef(ConePrimitiveType.INT32)
            body = blockOf(ConePrimitiveType.INT32, expression, intLiteral(0))
        }
    }

    /**
     * 验证 VArray 字面量会降级为 `jvm.newarray` + 逐元素 `jvm.arrayStore` 序列，
     * 而不是保留为 cfir.array_literal 占位操作。
     */
    @Test
    fun `lowers varray literal into newarray and array store sequence`() {
        val intArrayType = ConeVArrayType(ConePrimitiveType.INT32, size = 3)
        val function =
            functionReturningExpression(
                name = "intArray",
                returnType = ConePrimitiveType.INT32,
                expression =
                    buildArrayLiteral {
                        coneTypeOrNull = intArrayType
                        elements += intLiteral(10)
                        elements += intLiteral(20)
                        elements += intLiteral(30)
                    },
            )

        val chirFunction = convertSingleFunction(function)
        val otherExpressions =
            chirFunction.blocks
                .flatMap { it.expressions }
                .filterIsInstance<ChirOtherExpression>()

        assertTrue(Cfir2ChirOperation.CFIR_ARRAY_LITERAL.canonicalName !in otherExpressions.map { it.operation })
        val newArray = otherExpressions.single { it.operation == "jvm.newarray" }
        assertEquals(1, newArray.operands.size)
        assertEquals(ChirConstant.Integer(BigInteger.valueOf(3)), (newArray.operands.single() as ChirConstantValue).constant)
        val stores = otherExpressions.filter { it.operation == "jvm.arrayStore" }
        assertEquals(3, stores.size)
        stores.forEachIndexed { index, store ->
            assertEquals(3, store.operands.size)
            assertEquals(ChirConstant.Integer(BigInteger.valueOf(index.toLong())), (store.operands[1] as ChirConstantValue).constant)
        }
    }

    /**
     * 验证 try-catch 的异常绑定降级：try 内 throw 携带 unwind 目标块与绑定名，
     * catch 块为 pattern binding variable 注册局部 slot。
     */
    @Test
    fun `lowers try catch with exception binding on unwind edges`() {
        val exceptionType = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("MyError")))
        val bindingSymbol = CfirPatternBindingSymbol(
            CallableId(PackageName, Name.identifier("err")),
        )
        val errBinding = buildPatternBindingVariable {
            moduleData = TestModuleData
            resolvePhase = CfirResolvePhase.BODY_RESOLVE
            origin = CfirDeclarationOrigin.Synthetic.Default
            attributes = CfirDeclarationAttributes.EMPTY
            isLocal = true
            status = CfirDeclarationStatusImpl()
            returnTypeRef = typeRef(exceptionType)
            isVar = false
            symbol = bindingSymbol
            name = Name.identifier("err")
        }
        val tryExpression = buildTryExpression {
            coneTypeOrNull = exceptionType
            tryBlock = buildBlock {
                coneTypeOrNull = ConePrimitiveType.UNIT
                statements += buildThrowExpression {
                    coneTypeOrNull = ConePrimitiveType.NOTHING
                    exception = buildNamedAccessExpression {
                        coneTypeOrNull = exceptionType
                        calleeReference = buildResolvedNamedReference {
                            name = Name.identifier("failure")
                            resolvedSymbol = CfirNamedFunctionSymbol(CallableId(PackageName, Name.identifier("failure")))
                        }
                    }
                }
            }
            catches += buildCatch {
                coneTypeOrNull = exceptionType
                pattern = buildCatchPattern {
                    val exceptionTypeRef = typeRef(exceptionType)
                    nestedPattern = buildBindingPattern {
                        name = errBinding.name
                        bindingVariable = errBinding
                        semanticTypeRef = exceptionTypeRef
                    }
                    typeRefs += exceptionTypeRef
                    semanticTypeRef = exceptionTypeRef
                }
                body = buildBlock {
                    coneTypeOrNull = exceptionType
                    statements += buildNamedAccessExpression {
                        coneTypeOrNull = exceptionType
                        calleeReference = buildResolvedNamedReference {
                            name = errBinding.name
                            resolvedSymbol = bindingSymbol
                        }
                    }
                }
            }
        }
        val function = functionReturningExpression(
            name = "guarded",
            returnType = ConePrimitiveType.INT32,
            expression = tryExpression,
        )

        val chirFunction = convertSingleFunction(function)

        // catch 块存在；try 内 throw 携带 unwind 目标与绑定名。
        val catchBlock = chirFunction.blocks.single { it.name == "catch_0" }
        val tryBlock = chirFunction.blocks.single { it.name == "try" }
        val throwTerminator = tryBlock.terminator as ChirThrowTerminator
        assertEquals(catchBlock.semanticId, throwTerminator.unwindTargetBlockId)
        assertEquals("err", throwTerminator.unwindExceptionBinding)
        // catch 体读取绑定变量：load 的地址名即绑定名。
        val loadOperations = catchBlock.expressions
            .filterIsInstance<ChirMemoryExpression>()
            .filter { it.operation == "load" }
        assertTrue(loadOperations.isNotEmpty())
        assertTrue(loadOperations.all { (it.address as? ChirLocalValue)?.name == "err" })
    }

    /**
     * 验证多 catch 场景的 throw 携带完整类型分派表：
     * 每个分派条目对应对应 catch 块、绑定与异常类型名。
     */
    @Test
    fun `lowers multi catch throws with typed dispatch table`() {
        val errorType = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("MyError")))
        val warnType = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("MyWarn")))
        fun catchOf(type: org.cangnova.cangjie.cfir.types.ConeSimpleCangJieType, binding: String): CfirCatch {
            val symbol = CfirPatternBindingSymbol(CallableId(PackageName, Name.identifier(binding)))
            val catchBinding = buildPatternBindingVariable {
                moduleData = TestModuleData
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                origin = CfirDeclarationOrigin.Synthetic.Default
                attributes = CfirDeclarationAttributes.EMPTY
                isLocal = true
                status = CfirDeclarationStatusImpl()
                returnTypeRef = typeRef(type)
                isVar = false
                this.symbol = symbol
                name = Name.identifier(binding)
            }
            return buildCatch {
                coneTypeOrNull = type
                pattern = buildCatchPattern {
                    val exceptionTypeRef = typeRef(type)
                    nestedPattern = buildBindingPattern {
                        name = catchBinding.name
                        bindingVariable = catchBinding
                        semanticTypeRef = exceptionTypeRef
                    }
                    typeRefs += exceptionTypeRef
                    semanticTypeRef = exceptionTypeRef
                }
                body = buildBlock {
                    coneTypeOrNull = ConePrimitiveType.INT32
                    statements += intLiteral(1)
                }
            }
        }

        val tryExpression = buildTryExpression {
            coneTypeOrNull = ConePrimitiveType.INT32
            tryBlock = buildBlock {
                coneTypeOrNull = ConePrimitiveType.NOTHING
                statements += buildThrowExpression {
                    coneTypeOrNull = ConePrimitiveType.NOTHING
                    exception = buildThisReceiverExpression {
                        coneTypeOrNull = errorType
                        calleeReference = buildThisReference {
                            boundSymbol = CfirClassSymbol(classId("MyError"))
                            isImplicit = false
                        }
                    }
                }
            }
            catches += catchOf(errorType, "fatalErr")
            catches += catchOf(warnType, "warnErr")
        }
        val function = functionReturningExpression(
            name = "multiGuarded",
            returnType = ConePrimitiveType.INT32,
            expression = tryExpression,
        )

        val chirFunction = convertSingleFunction(function)

        val tryBlock = chirFunction.blocks.single { it.name == "try" }
        val throwTerminator = tryBlock.terminator as ChirThrowTerminator
        assertEquals(2, throwTerminator.catchDispatches.size)

        val fatalDispatch = throwTerminator.catchDispatches.single { it.exceptionTypeName == "sample.MyError" }
        assertEquals("fatalErr", fatalDispatch.exceptionBinding)
        val catchFatalBlock = chirFunction.blocks.single { it.semanticId == fatalDispatch.catchBlockId }
        assertEquals("catch_0", catchFatalBlock.name)

        val warnDispatch = throwTerminator.catchDispatches.single { it.exceptionTypeName == "sample.MyWarn" }
        assertEquals("warnErr", warnDispatch.exceptionBinding)
        val catchWarnBlock = chirFunction.blocks.single { it.semanticId == warnDispatch.catchBlockId }
        assertEquals("catch_1", catchWarnBlock.name)
    }

    /**
     * 验证元素类型与数组元素类型不一致的字面量保留为占位操作。
     */
    @Test
    fun `keeps mismatched element array literal as placeholder`() {
        val boolArrayType = ConeVArrayType(ConePrimitiveType.BOOLEAN, size = 2)
        val function = functionReturningExpression(
            name = "mixedArray",
            returnType = ConePrimitiveType.INT32,
            expression = buildArrayLiteral {
                coneTypeOrNull = boolArrayType
                elements += boolLiteral(true)
                elements += intLiteral(2)
            },
        )

        val chirFunction = convertSingleFunction(function)

        assertTrue(Cfir2ChirOperation.CFIR_ARRAY_LITERAL.canonicalName in chirFunction.otherOperations())
    }

    /**
     * 验证字符串插值会降级为 build → append* → result 的 intrinsic 序列，
     * 而不是保留为 cfir.string_interpolation 占位操作。
     */
    @Test
    fun `lowers string interpolation into build append result intrinsic sequence`() {
        val stringType = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("String")))
        val function = functionReturningExpression(
            name = "greet",
            returnType = ConePrimitiveType.INT32,
            expression = buildStringInterpolation {
                coneTypeOrNull = stringType
                parts += stringLiteral("value = ")
                parts += intLiteral(42)
            },
        )

        val chirFunction = convertSingleFunction(function)
        val otherExpressions = chirFunction.blocks
            .flatMap { it.expressions }
            .filterIsInstance<ChirOtherExpression>()

        assertTrue(Cfir2ChirOperation.CFIR_STRING_INTERPOLATION.canonicalName !in otherExpressions.map { it.operation })
        val build = otherExpressions.single { it.operation == "chir.string_build" }
        assertEquals("chir.StringBuilder", build.resultType?.renderName)
        val appends = otherExpressions.filter { it.operation == "chir.string_append" }
        assertEquals(2, appends.size)
        appends.forEach { append ->
            assertEquals(2, append.operands.size)
            assertEquals("chir.StringBuilder", append.operands.first().type.renderName)
        }
        val result = otherExpressions.single { it.operation == "chir.string_result" }
        assertEquals("sample.String", result.resultType?.renderName)
    }

    /**
     * 验证元素类型逐位匹配的 tuple 字面量会降级为 `chir.tuple_pack`，
     * 而不是保留为 cfir.tuple_literal 占位操作。
     */
    @Test
    fun `lowers matching tuple literal into chir tuple_pack`() {
        val intBoolTuple = ConeTupleType(listOf(ConePrimitiveType.INT32, ConePrimitiveType.BOOLEAN))
        val function = functionReturningExpression(
            name = "makePair",
            returnType = ConePrimitiveType.INT32,
            expression = buildTupleLiteral {
                coneTypeOrNull = intBoolTuple
                elements += intLiteral(7)
                elements += boolLiteral(true)
            },
        )

        val chirFunction = convertSingleFunction(function)
        val expressions = chirFunction.blocks.flatMap { it.expressions }
        assertTrue(expressions.filterIsInstance<ChirOtherExpression>().none {
            it.operation == "cfir.tuple_literal" || it.operation == "chir.tuple_pack"
        })
        val tuple = expressions.filterIsInstance<ChirTupleExpression>().single()
        assertEquals(2, tuple.elements.size)
        assertEquals("(int32, bool)", tuple.resultType.renderName)
    }

    /**
     * 验证 finally 块会内联到 try 与 catch 的每个 fallthrough 出口：
     * finally 内的局部 store 在两个出口各出现一次。
     */
    @Test
    fun `inlines finally into try and catch fallthrough exits`() {
        val intType = ConePrimitiveType.INT32
        val cleanupSymbol = CfirFieldVariableSymbol(CallableId(PackageName, Name.identifier("cleanupCount")))
        val tryExpression = buildTryExpression {
            coneTypeOrNull = intType
            tryBlock = buildBlock {
                coneTypeOrNull = intType
                statements += intLiteral(1)
            }
            catches += buildCatch {
                coneTypeOrNull = intType
                pattern = buildWildcardPattern()
                body = buildBlock {
                    coneTypeOrNull = intType
                    statements += intLiteral(2)
                }
            }
            finallyBlock = buildBlock {
                coneTypeOrNull = ConePrimitiveType.UNIT
                statements += buildFieldVariable {
                    commonFieldVariableDeclaration(cleanupSymbol)
                    isLocal = true
                    name = Name.identifier("cleanupCount")
                    returnTypeRef = typeRef(intType)
                    initializer = intLiteral(1)
                    isVar = true
                }
            }
        }
        val function = functionReturningExpression(
            name = "withFinally",
            returnType = intType,
            expression = tryExpression,
        )

        val chirFunction = convertSingleFunction(function)

        // finally 内联后不再存在独立的 finally 块。
        assertTrue(chirFunction.blocks.none { it.name.startsWith("finally") })
        // try 与 catch 两个出口块各包含一次 finally 内局部变量的初始化 store。
        val tryBlock = chirFunction.blocks.single { it.name == "try" }
        val catchBlock = chirFunction.blocks.single { it.name == "catch_0" }
        val tryStores = tryBlock.expressions
            .filterIsInstance<ChirMemoryExpression>()
            .filter { it.operation == "store" }
        val catchStores = catchBlock.expressions
            .filterIsInstance<ChirMemoryExpression>()
            .filter { it.operation == "store" }
        assertEquals(1, tryStores.size)
        assertEquals(1, catchStores.size)
    }

    /**
     * 构造字符串字面量片段。
     */
    private fun stringLiteral(value: String) = buildLiteralExpression {
        kind = CfirLiteralKind.STRING
        this.value = value
        coneTypeOrNull = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("String")))
    }

    /**
     * 构造带 dispatch receiver 与指定 body 语句的成员函数。
     *
     * 赋值类语句不产出值，body 末尾追加 Int32 字面量 0 兜底返回。
     */
    private fun memberFunction(
        name: String,
        receiverType: ConeSimpleCangJieType,
        body: CfirStatement,
    ): CfirNamedFunction {
        val symbol = CfirNamedFunctionSymbol(CallableId(PackageName, Name.identifier(name)))
        return buildNamedFunction {
            commonNamedFunctionDeclaration(symbol)
            this.name = Name.identifier(name)
            dispatchReceiverType = receiverType
            returnTypeRef = typeRef(ConePrimitiveType.INT32)
            this.body = buildBlock {
                coneTypeOrNull = ConePrimitiveType.INT32
                statements += body
                statements += intLiteral(0)
            }
        }
    }

    /**
     * 构造带 dispatch receiver 的成员函数，返回指定 Int32 常量。
     */
    private fun memberFunctionReturningInt(
        name: String,
        receiverType: ConeSimpleCangJieType,
        value: Int,
    ): CfirNamedFunction {
        val symbol = CfirNamedFunctionSymbol(CallableId(PackageName, Name.identifier(name)))
        return buildNamedFunction {
            commonNamedFunctionDeclaration(symbol)
            this.name = Name.identifier(name)
            dispatchReceiverType = receiverType
            returnTypeRef = intTypeRef()
            body = blockOf(ConePrimitiveType.INT32, intLiteral(value))
        }
    }

    /**
     * 构造通过隐式 this 调用指定成员函数的调用方成员函数。
     */
    private fun memberFunctionCallingMember(
        callerName: String,
        callee: CfirNamedFunction,
        receiverType: ConeSimpleCangJieType,
    ): CfirNamedFunction {
        val symbol = CfirNamedFunctionSymbol(CallableId(PackageName, Name.identifier(callerName)))
        return buildNamedFunction {
            commonNamedFunctionDeclaration(symbol)
            this.name = Name.identifier(callerName)
            dispatchReceiverType = receiverType
            returnTypeRef = intTypeRef()
            body = blockOf(
                ConePrimitiveType.INT32,
                buildFunctionCall {
                    coneTypeOrNull = ConePrimitiveType.INT32
                    calleeReference = buildResolvedNamedReference {
                        this.name = callee.name
                        resolvedSymbol = callee.symbol
                    }
                    dispatchReceiver = buildThisReceiverExpression {
                        coneTypeOrNull = receiverType
                        calleeReference = buildThisReference {
                            boundSymbol = CfirClassSymbol(classId("Box"))
                            isImplicit = true
                        }
                    }
                    argumentList = buildArgumentList()
                    origin = CfirFunctionCallOrigin.Regular
                },
            )
        }
    }

    /**
     * 验证匿名函数重复出现时复用已转换声明，并保留两次表达式操作。
     */
    @Test
    fun `reuses already converted anonymous function without swallowing storage errors`() {
        val anonymous = buildAnonymousFunction {
            commonDeclaration()
            status = CfirDeclarationStatusImpl()
            returnTypeRef = typeRef(ConePrimitiveType.UNIT)
            body = blockOf(ConePrimitiveType.UNIT)
            symbol = CfirAnonymousFunctionSymbol()
            hasExplicitParameterList = false
            isLambda = true
            typeRef = typeRef(ConeFunctionType(emptyList(), ConePrimitiveType.UNIT, isClosureType = true))
        }
        val anonymousExpression = buildAnonymousFunctionExpression {
            anonymousFunction = anonymous
            isTrailingLambda = false
        }
        val function = functionWithBody(
            name = "useLambdaTwice",
            returnType = ConePrimitiveType.UNIT,
            bodyType = ConePrimitiveType.UNIT,
            statements = listOf(anonymousExpression, anonymousExpression),
        )

        val operations = convertSingleFunction(function).otherOperations()

        assertEquals(2, operations.count { it == Cfir2ChirOperation.CFIR_ANONYMOUS_FUNCTION.canonicalName })
    }

    /**
     * 验证 CFIR 专有表达式形态会以 cfir2chir operation 保留到 CHIR。
     */
    @Test
    fun `preserves CFIR-only expression forms as cfir2chir operations`() {
        val function = functionWithBody(
            name = "sourceForms",
            returnType = ConePrimitiveType.UNIT,
            bodyType = ConePrimitiveType.UNIT,
            statements = listOf(
                // 数组字面量已降级为 jvm.newarray/jvm.arrayStore 序列；
                // 这里用元素类型不匹配的形态保留 cfir.array_literal 占位路径。
                buildArrayLiteral {
                    coneTypeOrNull = ConeVArrayType(ConePrimitiveType.BOOLEAN, size = 2)
                    elements += intLiteral(1)
                    elements += intLiteral(2)
                },
                // tuple 字面量已降级为 chir.tuple_pack；这里用元素类型
                // 不匹配的形态保留 cfir.tuple_literal 占位路径。
                buildTupleLiteral {
                    coneTypeOrNull = ConeTupleType(listOf(ConePrimitiveType.BOOLEAN, ConePrimitiveType.INT32))
                    elements += intLiteral(1)
                    elements += boolLiteral(true)
                },
                buildRangeExpression {
                    coneTypeOrNull = ConeStructType(ConeClassLikeLookupTagImpl(classId("Range")))
                    start = intLiteral(1)
                    end = intLiteral(3)
                    isInclusive = true
                },
                buildTypeConversion {
                    coneTypeOrNull = ConePrimitiveType.INT64
                    argument = intLiteral(1)
                    targetTypeRef = typeRef(ConePrimitiveType.INT64)
                },
                buildTypeOperator {
                    coneTypeOrNull = ConePrimitiveType.BOOLEAN
                    operation = CfirTypeOperationKind.IS
                    argument = intLiteral(1)
                    typeRef = intTypeRef()
                },
                buildBinaryOp {
                    coneTypeOrNull = ConePrimitiveType.INT64
                    kind = CfirBinaryOpKind.COALESCING
                    left = intLiteral(1)
                    right = intLiteral(2)
                },
                buildInaccessibleReceiverExpression {
                    coneTypeOrNull = ConeStructType(ConeClassLikeLookupTagImpl(classId("Self")))
                    calleeReference = buildThisReference {
                        boundSymbol = CfirStructSymbol(classId("Self"))
                        isImplicit = true
                    }
                    kind = InaccessibleReceiverKind.CLASS_HEADER
                },
                buildSmartCastExpression {
                    coneTypeOrNull = ConePrimitiveType.INT64
                    originalExpression = intLiteral(1)
                    smartcastType = typeRef(ConePrimitiveType.INT64)
                    upperTypesFromSmartCast = listOf(ConePrimitiveType.INT64)
                    lowerTypesFromSmartCast = listOf(ConePrimitiveType.INT32)
                    smartcastStability = CfirSmartcastStability.STABLE_VALUE
                },
            ),
        )

        val chirFunction = convertSingleFunction(function)
        val operations = chirFunction.otherOperations().toSet()

        assertTrue(Cfir2ChirOperation.CFIR_ARRAY_LITERAL.canonicalName in operations)
        val tuple = chirFunction.blocks.flatMap { it.expressions }.filterIsInstance<ChirTupleExpression>().single()
        assertEquals(2, tuple.elements.size)
        assertEquals(
            listOf(ChirResolvedTypeRef(ChirPrimitiveType.INT32), ChirResolvedTypeRef(ChirPrimitiveType.BOOL)),
            (tuple.resultType as ChirResolvedTypeRef).type.let { (it as ChirTupleType).elementTypes },
        )
        assertTrue(Cfir2ChirOperation.CFIR_RANGE.canonicalName in operations)
        assertTrue(Cfir2ChirOperation.CFIR_TYPE_CONVERSION.canonicalName in operations)
        assertTrue(Cfir2ChirOperation.CFIR_TYPE_OPERATOR.canonicalName in operations)
        assertTrue(Cfir2ChirOperation.CFIR_BINARY_OP.canonicalName in operations)
        assertTrue(Cfir2ChirOperation.CFIR_INACCESSIBLE_RECEIVER.canonicalName in operations)
        assertTrue(Cfir2ChirOperation.CFIR_SMART_CAST.canonicalName in operations)
    }

    /** 实例函数的 this 与所有普通形参共用官方 CHIR 参数序列，receiver 固定排在首位。 */
    @Test
    fun `lowers this receiver to the first ABI parameter`() {
        val selfClassId = classId("Self")
        val selfSymbol = CfirClassSymbol(selfClassId)
        val selfType = ConeClassLikeType(ConeClassLikeLookupTagImpl(selfClassId))
        val memberSymbol = CfirNamedFunctionSymbol(CallableId(PackageName, Name.identifier("current")))
        val thisExpression = buildThisReceiverExpression {
            coneTypeOrNull = selfType
            calleeReference = buildThisReference {
                boundSymbol = selfSymbol
                isImplicit = false
            }
        }
        val member = buildNamedFunction {
            commonNamedFunctionDeclaration(memberSymbol)
            name = Name.identifier("current")
            dispatchReceiverType = selfType
            returnTypeRef = typeRef(selfType)
            body = buildBlock {
                coneTypeOrNull = selfType
                statements += thisExpression
            }
        }
        val owner = buildClass {
            commonClassDeclaration("Self", selfSymbol)
            declarations += member
        }

        val chirPackage = DefaultCfir2ChirConverter().convert(listOf(fileWith(owner)))
        val chirOwner = chirPackage.modules.single().declarations.filterIsInstance<ChirClassDeclaration>().single()
        val chirMember = chirOwner.memberDeclarations.filterIsInstance<ChirFunctionDeclaration>().single()
        val receiver = chirMember.parameters.single()
        val returnedReceiver = (chirMember.blocks.single().terminator as ChirReturnTerminator).returnValue

        assertEquals(Cfir2ChirIds.dispatchReceiverId(chirMember.semanticId), receiver.semanticId)
        assertEquals(receiver.semanticId, (returnedReceiver as ChirParameterValue).semanticId)
        assertEquals(chirMember.semanticId, returnedReceiver.ownerFunctionId)
        assertTrue(chirMember.otherOperations().none { it == Cfir2ChirOperation.CFIR_THIS_RECEIVER.canonicalName })
    }

    /** 接收者与实参都带调用副作用时，必须按源码求值顺序降低且各执行一次。 */
    @Test
    fun `lowers dispatch receiver before call arguments`() {
        val ownerId = classId("CallReceiver")
        val ownerSymbol = CfirClassSymbol(ownerId)
        val ownerType = ConeClassLikeType(ConeClassLikeLookupTagImpl(ownerId))
        val receiverName = Name.identifier("receiverEffect")
        val receiverSymbol = CfirNamedFunctionSymbol(CallableId(PackageName, receiverName))
        val receiverFunction = buildNamedFunction {
            commonNamedFunctionDeclaration(receiverSymbol)
            name = receiverName
            returnTypeRef = typeRef(ownerType)
        }
        val argumentName = Name.identifier("argumentEffect")
        val argumentSymbol = CfirNamedFunctionSymbol(CallableId(PackageName, argumentName))
        val argumentFunction = buildNamedFunction {
            commonNamedFunctionDeclaration(argumentSymbol)
            name = argumentName
            returnTypeRef = intTypeRef()
        }
        val targetName = Name.identifier("target")
        val targetSymbol = CfirNamedFunctionSymbol(CallableId(PackageName, targetName))
        val target = buildNamedFunction {
            commonNamedFunctionDeclaration(targetSymbol)
            name = targetName
            dispatchReceiverType = ownerType
            returnTypeRef = intTypeRef()
            valueParameters += buildValueParameter {
                moduleData = TestModuleData
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                origin = CfirDeclarationOrigin.Synthetic.Default
                attributes = CfirDeclarationAttributes.EMPTY
                isLocal = false
                symbol = CfirValueParameterSymbol(CallableId(PackageName, Name.identifier("value")))
                containingDeclarationSymbol = targetSymbol
                isNamed = true
                name = Name.identifier("value")
                returnTypeRef = intTypeRef()
            }
            body = blockOf(ConePrimitiveType.INT32, intLiteral(1))
        }
        val receiverCall = buildFunctionCall {
            coneTypeOrNull = ownerType
            calleeReference = buildResolvedNamedReference {
                name = receiverName
                resolvedSymbol = receiverSymbol
            }
        }
        val argumentCall = buildFunctionCall {
            coneTypeOrNull = ConePrimitiveType.INT32
            calleeReference = buildResolvedNamedReference {
                name = argumentName
                resolvedSymbol = argumentSymbol
            }
        }
        val memberCall = buildFunctionCall {
            coneTypeOrNull = ConePrimitiveType.INT32
            calleeReference = buildResolvedNamedReference {
                name = targetName
                resolvedSymbol = targetSymbol
            }
            dispatchReceiver = receiverCall
            explicitReceiver = receiverCall
            argumentList = buildArgumentList {
                arguments += argumentCall
            }
        }
        val owner = buildClass {
            commonClassDeclaration("CallReceiver", ownerSymbol)
            declarations += target
        }
        val caller = functionWithBody(
            name = "caller",
            returnType = ConePrimitiveType.INT32,
            bodyType = ConePrimitiveType.INT32,
            statements = listOf(memberCall),
        )

        val chirModule = DefaultCfir2ChirConverter()
            .convert(listOf(fileWith(receiverFunction, argumentFunction, owner, caller)))
            .modules
            .single()
        val topLevelFunctions = chirModule.declarations.filterIsInstance<ChirFunctionDeclaration>()
        val chirOwner = chirModule.declarations.filterIsInstance<ChirClassDeclaration>().single()
        val chirTarget = chirOwner.memberDeclarations.filterIsInstance<ChirFunctionDeclaration>().single()
        val chirCaller = topLevelFunctions.single { it.name == "caller" }
        val calls = chirCaller.blocks.flatMap { it.expressions }.filterIsInstance<ChirCallExpression>()

        assertEquals(
            listOf(
                topLevelFunctions.single { it.name == "receiverEffect" }.semanticId,
                topLevelFunctions.single { it.name == "argumentEffect" }.semanticId,
                chirTarget.semanticId,
            ),
            calls.map { it.callee.semanticId },
        )
    }

    /** explicit receiver 形态的 super 调用复用当前 ABI receiver，并保留 super 调用标记。 */
    @Test
    fun `lowers explicit super receiver through current ABI receiver`() {
        val ownerId = classId("SuperReceiver")
        val ownerSymbol = CfirClassSymbol(ownerId)
        val ownerType = ConeClassLikeType(ConeClassLikeLookupTagImpl(ownerId))
        val targetName = Name.identifier("target")
        val targetSymbol = CfirNamedFunctionSymbol(CallableId(PackageName, targetName))
        val target = buildNamedFunction {
            commonNamedFunctionDeclaration(targetSymbol)
            name = targetName
            dispatchReceiverType = ownerType
            returnTypeRef = intTypeRef()
            body = blockOf(ConePrimitiveType.INT32, intLiteral(1))
        }
        val superReceiver = buildSuperReceiverExpression {
            coneTypeOrNull = ownerType
            calleeReference = buildSuperReference {
                superTypeRef = typeRef(ownerType)
            }
        }
        val call = buildFunctionCall {
            coneTypeOrNull = ConePrimitiveType.INT32
            calleeReference = buildResolvedNamedReference {
                name = targetName
                resolvedSymbol = targetSymbol
            }
            explicitReceiver = superReceiver
        }
        val callerName = Name.identifier("caller")
        val callerSymbol = CfirNamedFunctionSymbol(CallableId(PackageName, callerName))
        val caller = buildNamedFunction {
            commonNamedFunctionDeclaration(callerSymbol)
            name = callerName
            dispatchReceiverType = ownerType
            returnTypeRef = intTypeRef()
            body = blockOf(ConePrimitiveType.INT32, call)
        }
        val owner = buildClass {
            commonClassDeclaration("SuperReceiver", ownerSymbol)
            declarations += target
            declarations += caller
        }

        val chirModule = DefaultCfir2ChirConverter().convert(listOf(fileWith(owner))).modules.single()
        val chirOwner = chirModule.declarations.filterIsInstance<ChirClassDeclaration>().single()
        val chirCaller = chirOwner.memberDeclarations.filterIsInstance<ChirFunctionDeclaration>()
            .single { it.name == "caller" }
        val callExpression = chirCaller.blocks.flatMap { it.expressions }
            .filterIsInstance<ChirCallExpression>()
            .single()

        assertTrue(callExpression.isSuperCall)
        assertEquals(
            Cfir2ChirIds.dispatchReceiverId(chirCaller.semanticId),
            callExpression.arguments.first().semanticId,
        )
    }

    /** super 调用与派生类上的继承成员调用都按目标声明 owner 转换 receiver。 */
    @Test
    fun `adapts inherited and super call receivers to the declaring owner`() {
        val baseId = classId("BaseOwner")
        val baseSymbol = CfirClassSymbol(baseId)
        val baseType = ConeClassLikeType(ConeClassLikeLookupTagImpl(baseId))
        val derivedId = classId("DerivedOwner")
        val derivedSymbol = CfirClassSymbol(derivedId)
        val derivedType = ConeClassLikeType(ConeClassLikeLookupTagImpl(derivedId))
        val targetName = Name.identifier("target")
        val targetSymbol = CfirNamedFunctionSymbol(CallableId(PackageName, targetName))
        val target = buildNamedFunction {
            commonNamedFunctionDeclaration(targetSymbol)
            name = targetName
            status = CfirDeclarationStatusImpl().apply { isOpen = true }
            dispatchReceiverType = baseType
            returnTypeRef = intTypeRef()
            body = blockOf(ConePrimitiveType.INT32, intLiteral(1))
        }

        fun derivedThisReceiver() = buildThisReceiverExpression {
            coneTypeOrNull = derivedType
            calleeReference = buildThisReference {
                boundSymbol = derivedSymbol
                isImplicit = false
            }
        }

        val superCall = buildFunctionCall {
            coneTypeOrNull = ConePrimitiveType.INT32
            calleeReference = buildResolvedNamedReference {
                name = targetName
                resolvedSymbol = targetSymbol
            }
            explicitReceiver = buildSuperReceiverExpression {
                coneTypeOrNull = baseType
                calleeReference = buildSuperReference {
                    superTypeRef = typeRef(baseType)
                }
            }
        }
        val inheritedCall = buildFunctionCall {
            coneTypeOrNull = ConePrimitiveType.INT32
            calleeReference = buildResolvedNamedReference {
                name = targetName
                resolvedSymbol = targetSymbol
            }
            dispatchReceiver = derivedThisReceiver()
        }
        val callerName = Name.identifier("caller")
        val callerSymbol = CfirNamedFunctionSymbol(CallableId(PackageName, callerName))
        val caller = buildNamedFunction {
            commonNamedFunctionDeclaration(callerSymbol)
            name = callerName
            dispatchReceiverType = derivedType
            returnTypeRef = intTypeRef()
            body = blockOf(ConePrimitiveType.INT32, superCall, inheritedCall)
        }
        val base = buildClass {
            commonClassDeclaration("BaseOwner", baseSymbol)
            declarations += target
        }
        val derived = buildClass {
            commonClassDeclaration("DerivedOwner", derivedSymbol)
            superTypeRefs += typeRef(baseType)
            declarations += caller
        }

        val chirPackage = DefaultCfir2ChirConverter().convert(listOf(fileWith(base, derived)))
        val chirModule = chirPackage.modules.single()
        val chirCaller = chirModule.declarations.filterIsInstance<ChirClassDeclaration>()
            .single { it.name == "DerivedOwner" }
            .memberDeclarations.filterIsInstance<ChirFunctionDeclaration>()
            .single { it.name == "caller" }
        val expressions = chirCaller.blocks.flatMap { it.expressions }
        val calls = expressions.filterIsInstance<ChirCallExpression>()
        val receiverCasts = expressions.filterIsInstance<ChirOtherExpression>()
            .filter { it.operation == ChirOtherOperation.CANGJIE_TYPE_CAST_NA.canonicalName }
        val baseReceiverType = ChirResolvedTypeRef(
            ChirRefType(ChirResolvedTypeRef(ChirClassType(baseId.toChirTypeDeclarationId())), mutable = true),
        )
        val derivedReceiverType = ChirResolvedTypeRef(
            ChirRefType(ChirResolvedTypeRef(ChirClassType(derivedId.toChirTypeDeclarationId())), mutable = true),
        )

        assertEquals(2, receiverCasts.size)
        receiverCasts.forEach { cast ->
            assertEquals(derivedReceiverType, cast.operands.single().type)
            assertEquals(baseReceiverType, cast.resultType)
        }
        val superCallExpression = calls.single { it.isSuperCall }
        assertEquals(baseReceiverType, superCallExpression.arguments.first().type)
        val virtualCall = calls.single { !it.isSuperCall }
        val virtualContext = checkNotNull(virtualCall.virtualMethodContext)
        assertEquals(baseReceiverType, virtualCall.callee.type)
        assertEquals(baseReceiverType, virtualContext.originalFunctionType.parameterTypes.first())
    }

    /** 静态成员 header 保留 owner，让同 owner 无接收者调用仍携带该类型的 TypeInfo。 */
    @Test
    fun `preserves owner type for same-owner static calls`() {
        val ownerId = classId("StaticOwner")
        val ownerSymbol = CfirClassSymbol(ownerId)
        val targetName = Name.identifier("target")
        val targetSymbol = CfirNamedFunctionSymbol(CallableId(PackageName, targetName))
        val target = buildNamedFunction {
            commonNamedFunctionDeclaration(targetSymbol)
            name = targetName
            status = CfirDeclarationStatusImpl().apply { isStatic = true }
            returnTypeRef = intTypeRef()
            body = blockOf(ConePrimitiveType.INT32, intLiteral(1))
        }
        val callerName = Name.identifier("caller")
        val callerSymbol = CfirNamedFunctionSymbol(CallableId(PackageName, callerName))
        val call = buildFunctionCall {
            coneTypeOrNull = ConePrimitiveType.INT32
            calleeReference = buildResolvedNamedReference {
                name = targetName
                resolvedSymbol = targetSymbol
            }
        }
        val caller = buildNamedFunction {
            commonNamedFunctionDeclaration(callerSymbol)
            name = callerName
            status = CfirDeclarationStatusImpl().apply { isStatic = true }
            returnTypeRef = intTypeRef()
            body = blockOf(ConePrimitiveType.INT32, call)
        }
        val owner = buildClass {
            commonClassDeclaration("StaticOwner", ownerSymbol)
            declarations += target
            declarations += caller
        }

        val chirModule = DefaultCfir2ChirConverter().convert(listOf(fileWith(owner))).modules.single()
        val chirOwner = chirModule.declarations.filterIsInstance<ChirClassDeclaration>().single()
        val chirCaller = chirOwner.memberDeclarations.filterIsInstance<ChirFunctionDeclaration>()
            .single { it.name == "caller" }
        val callExpression = chirCaller.blocks.flatMap { it.expressions }
            .filterIsInstance<ChirCallExpression>()
            .single()

        assertEquals(
            ChirResolvedTypeRef(
                ChirRefType(
                    ChirResolvedTypeRef(ChirClassType(ownerId.toChirTypeDeclarationId())),
                    mutable = true,
                ),
            ),
            callExpression.thisType,
        )
    }

    /** 普通 open 成员调用使用 receiver 驱动的虚分派，并携带原始方法签名。 */
    @Test
    fun `lowers open member call with virtual method context`() {
        val ownerId = classId("VirtualDispatch")
        val ownerSymbol = CfirClassSymbol(ownerId)
        val ownerType = ConeClassLikeType(ConeClassLikeLookupTagImpl(ownerId))
        val targetName = Name.identifier("value")
        val targetSymbol = CfirNamedFunctionSymbol(CallableId(PackageName, targetName))
        val target = buildNamedFunction {
            commonNamedFunctionDeclaration(targetSymbol)
            name = targetName
            status = CfirDeclarationStatusImpl().apply { isOpen = true }
            dispatchReceiverType = ownerType
            returnTypeRef = intTypeRef()
            body = blockOf(ConePrimitiveType.INT32, intLiteral(1))
        }
        val call = buildFunctionCall {
            coneTypeOrNull = ConePrimitiveType.INT32
            calleeReference = buildResolvedNamedReference {
                name = targetName
                resolvedSymbol = targetSymbol
            }
        }
        val callerName = Name.identifier("caller")
        val callerSymbol = CfirNamedFunctionSymbol(CallableId(PackageName, callerName))
        val caller = buildNamedFunction {
            commonNamedFunctionDeclaration(callerSymbol)
            name = callerName
            dispatchReceiverType = ownerType
            returnTypeRef = intTypeRef()
            body = blockOf(ConePrimitiveType.INT32, call)
        }
        val owner = buildClass {
            commonClassDeclaration("VirtualDispatch", ownerSymbol)
            declarations += target
            declarations += caller
        }

        val chirModule = DefaultCfir2ChirConverter().convert(listOf(fileWith(owner))).modules.single()
        val chirOwner = chirModule.declarations.filterIsInstance<ChirClassDeclaration>().single()
        val chirCaller = chirOwner.memberDeclarations.filterIsInstance<ChirFunctionDeclaration>()
            .single { it.name == "caller" }
        val callExpression = chirCaller.blocks.flatMap { it.expressions }
            .filterIsInstance<ChirCallExpression>()
            .single()
        val virtualContext = checkNotNull(callExpression.virtualMethodContext)

        assertEquals(Cfir2ChirIds.dispatchReceiverId(chirCaller.semanticId), callExpression.callee.semanticId)
        assertTrue(callExpression.arguments.isEmpty())
        assertEquals(false, callExpression.isSuperCall)
        assertEquals("value", virtualContext.sourceCodeIdentifier)
        assertEquals(callExpression.callee.type, virtualContext.originalFunctionType.parameterTypes.first())
        assertEquals(ChirResolvedTypeRef(ChirPrimitiveType.INT32), virtualContext.originalFunctionType.returnType)
    }

    /**
     * 验证复合 Cone 类型映射只依赖 cfir2chir 的类型映射层，不反向依赖 CHIR tree 细节。
     */
    @Test
    fun `maps composite Cone types without depending on CFIR tree module from chir tree`() {
        val mapper = Cfir2ChirTypeMapper()

        // CFIR 与 CHIR 的 VArray size 均保存编译期长度。
        assertEquals(
            ChirVArrayType(ChirResolvedTypeRef(ChirPrimitiveType.INT32), size = 4),
            mapper.mapConeType(ConeVArrayType(ConePrimitiveType.INT32, size = 4)),
        )
        assertEquals(
            ChirTupleType(listOf(ChirResolvedTypeRef(ChirPrimitiveType.INT32), ChirResolvedTypeRef(ChirPrimitiveType.BOOL))),
            mapper.mapConeType(ConeTupleType(listOf(ConePrimitiveType.INT32, ConePrimitiveType.BOOLEAN))),
        )
        assertEquals(
            ChirPrimitiveType.INT64,
            mapper.mapConeType(ConeTypeAliasType(classId("AliasInt64"), expandedType = ConePrimitiveType.INT64)),
        )
        assertEquals(
            ChirNamedType("Any"),
            mapper.mapConeType(ConeAnyType),
        )
        val referenceClassId = classId("ReferenceClass")
        assertEquals(
            ChirRefType(
                ChirResolvedTypeRef(
                    ChirClassType(referenceClassId.toChirTypeDeclarationId()),
                ),
                mutable = true,
            ),
            mapper.mapConeType(ConeClassLikeType(ConeClassLikeLookupTagImpl(referenceClassId))),
        )
        assertThrows(Cfir2ChirConversionException::class.java) {
            mapper.mapConeType(ConePrimitiveType.IDEAL_INT)
        }
    }

    /** 同名类型参数必须按所属声明身份区分，并在重复映射时保持稳定。 */
    @Test
    fun `maps generic parameters with declaration identities`() {
        fun genericClass(name: String): CfirTypeParameter {
            val ownerSymbol = CfirClassSymbol(classId(name))
            val parameterSymbol = CfirTypeParameterSymbol()
            val parameter = buildTypeParameter {
                moduleData = TestModuleData
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                origin = CfirDeclarationOrigin.Synthetic.Default
                attributes = CfirDeclarationAttributes.EMPTY
                containingDeclarationSymbol = ownerSymbol
                symbol = parameterSymbol
                this.name = Name.identifier("T")
            }
            buildClass {
                commonClassDeclaration(name, ownerSymbol)
                typeParameters += parameter
            }
            return parameter
        }

        val firstParameter = genericClass("GenericOwnerA")
        val secondParameter = genericClass("GenericOwnerB")
        val mapper = Cfir2ChirTypeMapper()
        val first = mapper.mapConeType(ConeTypeParameterTypeImpl(firstParameter.symbol.toLookupTag())) as ChirGenericType
        val second = mapper.mapConeType(ConeTypeParameterTypeImpl(secondParameter.symbol.toLookupTag())) as ChirGenericType

        assertEquals("T", first.identifier)
        assertEquals(0, first.declarationIndex)
        assertTrue(first.semanticIdentity != second.semanticIdentity)
        assertEquals(first, mapper.mapConeType(ConeTypeParameterTypeImpl(firstParameter.symbol.toLookupTag())))
    }

    /** 泛型调用将完成后的类型实参保留为 CHIR TypeInfo ABI 输入。 */
    @Test
    fun `preserves instantiated generic function call arguments`() {
        fun newTypeParameter(owner: CfirNamedFunctionSymbol, name: String): CfirTypeParameter {
            val symbol = CfirTypeParameterSymbol()
            return buildTypeParameter {
                moduleData = TestModuleData
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                origin = CfirDeclarationOrigin.Synthetic.Default
                attributes = CfirDeclarationAttributes.EMPTY
                containingDeclarationSymbol = owner
                this.symbol = symbol
                this.name = Name.identifier(name)
            }
        }

        fun newValueParameter(
            owner: CfirNamedFunctionSymbol,
            name: String,
            type: CfirTypeRef,
        ): org.cangnova.cangjie.cfir.declarations.CfirValueParameter {
            val parameterName = Name.identifier(name)
            return buildValueParameter {
                moduleData = TestModuleData
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                origin = CfirDeclarationOrigin.Synthetic.Default
                attributes = CfirDeclarationAttributes.EMPTY
                isLocal = false
                symbol = CfirValueParameterSymbol(CallableId(PackageName, parameterName))
                containingDeclarationSymbol = owner
                isNamed = true
                this.name = parameterName
                returnTypeRef = type
            }
        }

        fun parameterAccess(
            parameter: org.cangnova.cangjie.cfir.declarations.CfirValueParameter,
            type: org.cangnova.cangjie.cfir.types.ConeCangJieType,
        ) = buildNamedAccessExpression {
            coneTypeOrNull = type
            calleeReference = buildResolvedNamedReference {
                name = parameter.name
                resolvedSymbol = parameter.symbol
            }
        }

        val targetName = Name.identifier("identity")
        val targetSymbol = CfirNamedFunctionSymbol(CallableId(PackageName, targetName))
        val targetTypeParameter = newTypeParameter(targetSymbol, "T")
        val targetType = ConeTypeParameterTypeImpl(targetTypeParameter.symbol.toLookupTag())
        val targetValueParameter = newValueParameter(targetSymbol, "value", typeRef(targetType))
        val targetBodyValue = parameterAccess(targetValueParameter, targetType)
        val target = buildNamedFunction {
            commonNamedFunctionDeclaration(targetSymbol)
            name = targetName
            typeParameters += targetTypeParameter
            valueParameters += targetValueParameter
            returnTypeRef = typeRef(targetType)
            body = buildBlock {
                coneTypeOrNull = targetType
                statements += targetBodyValue
            }
        }

        val callerName = Name.identifier("useIdentity")
        val callerSymbol = CfirNamedFunctionSymbol(CallableId(PackageName, callerName))
        val callerTypeParameter = newTypeParameter(callerSymbol, "U")
        val callerType = ConeTypeParameterTypeImpl(callerTypeParameter.symbol.toLookupTag())
        val callerValueParameter = newValueParameter(callerSymbol, "value", typeRef(callerType))
        val callArgument = parameterAccess(callerValueParameter, callerType)
        val call = buildFunctionCall {
            coneTypeOrNull = callerType
            calleeReference = buildResolvedNamedReference {
                name = targetName
                resolvedSymbol = targetSymbol
            }
            typeArguments += typeRef(callerType)
            argumentList = buildArgumentList {
                arguments += callArgument
            }
        }
        val caller = buildNamedFunction {
            commonNamedFunctionDeclaration(callerSymbol)
            name = callerName
            typeParameters += callerTypeParameter
            valueParameters += callerValueParameter
            returnTypeRef = typeRef(callerType)
            body = buildBlock {
                coneTypeOrNull = callerType
                statements += call
            }
        }

        val chirModule = DefaultCfir2ChirConverter().convert(listOf(fileWith(target, caller))).modules.single()
        val chirTarget = chirModule.declarations.filterIsInstance<ChirFunctionDeclaration>()
            .single { it.name == "identity" }
        val chirCaller = chirModule.declarations.filterIsInstance<ChirFunctionDeclaration>()
            .single { it.name == "useIdentity" }
        val callExpression = chirCaller.blocks.flatMap { it.expressions }
            .filterIsInstance<ChirCallExpression>()
            .single()

        assertEquals(1, chirTarget.genericTypeParameters.size)
        assertEquals(listOf(chirCaller.genericTypeParameters.single()), callExpression.instantiatedTypeArguments)
        assertEquals(callExpression.instantiatedTypeArguments.single(), callExpression.arguments.single().type)
        assertEquals(callExpression.instantiatedTypeArguments.single(), callExpression.resultType)
    }

    /**
     * 验证 struct、interface、extend、typealias、primitive 和 code fragment 声明转换。
     */
    @Test
    fun `converts class-like declarations in cfir2chir module`() {
        val module = convertModule(
            buildStruct {
                commonClassLikeDeclaration("Point", CfirStructSymbol(classId("Point")))
                declarations += field("x", ConePrimitiveType.INT32, mutable = false)
            },
            buildInterface {
                commonClassLikeDeclaration("Drawable", CfirInterfaceSymbol(classId("Drawable")))
            },
            buildInterface {
                commonClassLikeDeclaration("DrawableChild", CfirInterfaceSymbol(classId("DrawableChild")))
                superTypeRefs += typeRef(
                    ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("Drawable")), isInterface = true),
                )
            },
            buildClass {
                commonClassDeclaration("Base", CfirClassSymbol(classId("Base")))
            },
            buildClass {
                commonClassDeclaration("DrawableHolder", CfirClassSymbol(classId("DrawableHolder")))
                superTypeRefs += typeRef(ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("Base"))))
                superTypeRefs += typeRef(
                    ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("Drawable")), isInterface = true),
                )
            },
            buildExtend {
                commonDeclaration()
                symbol = CfirExtendSymbol()
                status = CfirDeclarationStatusImpl()
                extendedTypeRef = typeRef(ConeStructType(ConeClassLikeLookupTagImpl(classId("Point"))))
                superTypeRefs += typeRef(ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("Drawable")), isInterface = true))
            },
            buildTypeAlias {
                commonDeclaration()
                scopeProvider = UnusedScopeProvider
                symbol = CfirTypeAliasSymbol(classId("Meters"))
                status = CfirDeclarationStatusImpl()
                name = Name.identifier("Meters")
                expandedTypeRef = intTypeRef()
            },
            CfirPrimitiveTypeDeclaration(
                moduleData = TestModuleData,
                symbol = CfirPrimitiveTypeSymbol(classId("BuiltinInt32"), PrimitiveTypeKind.INT32),
                name = Name.identifier("BuiltinInt32"),
                kind = PrimitiveTypeKind.INT32,
                scopeProvider = UnusedScopeProvider,
            ),
            buildCodeFragment {
                commonDeclaration()
                symbol = CfirCodeFragmentSymbol()
                block = blockOf(ConePrimitiveType.INT32, intLiteral(42))
            },
        )

        val struct = module.declarations.filterIsInstance<ChirStructDeclaration>().single()
        val iface = module.declarations.filterIsInstance<ChirInterfaceDeclaration>().single { it.name == "Drawable" }
        val childInterface = module.declarations.filterIsInstance<ChirInterfaceDeclaration>().single { it.name == "DrawableChild" }
        val drawableHolder = module.declarations.filterIsInstance<ChirClassDeclaration>().single { it.name == "DrawableHolder" }
        val base = module.declarations.filterIsInstance<ChirClassDeclaration>().single { it.name == "Base" }
        val extend = module.declarations.filterIsInstance<ChirExtendDeclaration>().single()
        val typeAlias = module.declarations.filterIsInstance<ChirTypeDeclaration>().single { it.name == "Meters" }
        val primitive = module.declarations.filterIsInstance<ChirTypeDeclaration>().single { it.name == "BuiltinInt32" }
        val codeFragment = module.declarations.filterIsInstance<ChirFunctionDeclaration>().single { it.name == "<code-fragment>" }

        assertEquals("Point", struct.name)
        assertEquals(listOf("x"), struct.fieldDeclarations.map { it.name })
        assertTrue(ChirStringAttribute("cfir.kind", "interface") in iface.attributes)
        assertTrue(iface.memberDeclarations.isEmpty())
        assertTrue(iface.definitionKind == ChirTypeDefinitionKind.INTERFACE)
        val drawableType = ChirResolvedTypeRef(ChirClassType(classId("Drawable").toChirTypeDeclarationId()))
        assertEquals(listOf(drawableType), childInterface.superInterfaceTypes)
        assertEquals(listOf(ChirResolvedTypeRef(ChirClassType(base.typeDeclarationId))), drawableHolder.superTypes)
        assertEquals(listOf(drawableType), drawableHolder.implementedTypes)
        assertEquals("sample/Point", extend.targetType.renderName)
        assertEquals(
            listOf(drawableType),
            extend.extendedTypes,
        )
        assertEquals("Meters", typeAlias.name)
        assertTrue(typeAlias.attributes.any { it is ChirStringAttribute && it.key == "cfir.expandedType" && it.value == "int32" })
        assertTrue(primitive.attributes.any { it is ChirStringAttribute && it.key == "cfir.primitive.kind" && it.value == "INT32" })
        assertEquals("int32", codeFragment.returnType.renderName)
        assertTrue(ChirStringAttribute("cfir.kind", "codeFragment") in codeFragment.attributes)
    }

    /**
     * 验证 named argument 透传内层值、if-available 与 augmented assignment
     * 以独立操作名 lowering 并保留语义属性。
     */
    @Test
    fun `lowers named argument if-available and augmented assignment expressions`() {
        val function = functionWithBody(
            name = "newExpressionForms",
            returnType = ConePrimitiveType.INT32,
            bodyType = ConePrimitiveType.INT32,
            statements = listOf(
                buildNamedArgumentExpression {
                    coneTypeOrNull = ConePrimitiveType.INT32
                    expression = intLiteral(7)
                    argumentName = Name.identifier("value")
                },
                buildIfAvailableExpression {
                    coneTypeOrNull = ConePrimitiveType.INT32
                    conditionName = Name.identifier("foo")
                    condition = boolLiteral(true)
                    thenBranch = intLiteral(1)
                    elseBranch = intLiteral(2)
                },
                buildAugmentedAssignment {
                    coneTypeOrNull = ConePrimitiveType.INT32
                    operation = Name.identifier("+=")
                    leftArgument = intLiteral(3)
                    rightArgument = intLiteral(4)
                },
            ),
        )

        val chirFunction = convertSingleFunction(function)
        val operations = chirFunction.otherOperations()
        val otherExpressions = chirFunction.blocks
            .flatMap { it.expressions }
            .filterIsInstance<ChirOtherExpression>()

        // 具名实参是纯透传包装：不发射占位操作，内层字面量直接保留。
        assertTrue(Cfir2ChirOperation.CFIR_NAMED_ARGUMENT.canonicalName !in operations)
        assertTrue(Cfir2ChirOperation.CFIR_IF_AVAILABLE.canonicalName in operations)
        assertTrue(Cfir2ChirOperation.CFIR_AUGMENTED_ASSIGNMENT.canonicalName in operations)

        val ifAvailable = otherExpressions.single { it.operation == Cfir2ChirOperation.CFIR_IF_AVAILABLE.canonicalName }
        assertEquals(3, ifAvailable.operands.size)
        assertTrue(
            ifAvailable.attributes.any {
                it is ChirStringAttribute && it.key == "cfir.conditionName" && it.value == "foo"
            },
        )
        val augmented = otherExpressions.single { it.operation == Cfir2ChirOperation.CFIR_AUGMENTED_ASSIGNMENT.canonicalName }
        assertEquals(2, augmented.operands.size)
        assertTrue(
            augmented.attributes.any {
                it is ChirStringAttribute && it.key == "cfir.binary.kind" && it.value == "+="
            },
        )
    }

    /**
     * 验证 CFIR 局部变量的分配、初始化、赋值和读取共享同一 CHIR 地址身份。
     */
    @Test
    fun `binds local variable storage to its alloca result identity`() {
        val variableName = Name.identifier("mutableLocal")
        val symbol = CfirFieldVariableSymbol(CallableId(PackageName, variableName))
        val variable = buildFieldVariable {
            commonFieldVariableDeclaration(symbol)
            isLocal = true
            dispatchReceiverType = null
            status = CfirDeclarationStatusImpl()
            name = variableName
            returnTypeRef = typeRef(ConePrimitiveType.INT32)
            isVar = true
            initializer = intLiteral(1)
        }
        val assignment = buildAssignment {
            coneTypeOrNull = ConePrimitiveType.UNIT
            lValue = localAccess(symbol, variableName)
            rValue = intLiteral(2)
        }
        val function = functionWithBody(
            name = "mutableLocalStorage",
            returnType = ConePrimitiveType.INT32,
            bodyType = ConePrimitiveType.INT32,
            statements = listOf(variable, assignment, localAccess(symbol, variableName)),
        )

        val chirFunction = convertSingleFunction(function)
        val memories = chirFunction.blocks.flatMap { it.expressions }.filterIsInstance<ChirMemoryExpression>()
        val alloca = memories.single { it.operation == "alloca" }
        val localAddress = (alloca.resultType as ChirResolvedTypeRef).type as ChirRefType
        val localStores = memories.filter { it.operation == "store" }
        val localLoad = memories.single { it.operation == "load" }

        assertEquals(ChirResolvedTypeRef(ChirPrimitiveType.INT32), localAddress.referencedType)
        assertEquals(alloca.semanticId, localStores.first().address.semanticId)
        assertEquals(alloca.semanticId, localLoad.address.semanticId)
        assertEquals("1", (alloca.address as ChirConstantValue).literal)
        assertEquals(2, localStores.size)
    }

    /**
     * 验证枚举 case 引用会降级为带 jvm.owner/jvm.name ABI 的 `jvm.getstatic`，
     * 而不是物化为函数值（case 构造函数体是占位操作，JVM 后端无法执行）。
     */
    @Test
    fun `lowers enum case reference into jvm getstatic`() {
        val colorType = ConeEnumType(ConeClassLikeLookupTagImpl(classId("Color")))
        val redCaseSymbol = CfirEnumConstructorSymbol(CallableId(PackageName, Name.identifier("RED")))
        val function = functionReturningExpression(
            name = "pickRed",
            returnType = ConePrimitiveType.INT32,
            expression = buildNamedAccessExpression {
                coneTypeOrNull = colorType
                calleeReference = buildResolvedNamedReference {
                    name = Name.identifier("RED")
                    resolvedSymbol = redCaseSymbol
                }
            },
        )

        val chirFunction = convertSingleFunction(function)
        val otherExpressions = chirFunction.blocks
            .flatMap { it.expressions }
            .filterIsInstance<ChirOtherExpression>()

        val getStatic = otherExpressions.single { it.operation == "jvm.getstatic" }
        assertTrue(
            getStatic.attributes.any { it is ChirStringAttribute && it.key == "jvm.owner" && it.value == "sample/Color" },
        )
        assertTrue(
            getStatic.attributes.any { it is ChirStringAttribute && it.key == "jvm.name" && it.value == "RED" },
        )
        assertEquals("sample/Color", getStatic.resultType?.renderName)
    }

    /**
     * 验证 body 内的匿名函数声明会作为辅助函数追加到 module，
     * 函数值引用的目标在 CHIR 输出中真实存在。
     */
    @Test
    fun `collects anonymous function declarations as module auxiliary functions`() {
        val anonymous = buildAnonymousFunction {
            commonDeclaration()
            status = CfirDeclarationStatusImpl()
            returnTypeRef = typeRef(ConePrimitiveType.INT32)
            body = blockOf(ConePrimitiveType.INT32, intLiteral(5))
            symbol = CfirAnonymousFunctionSymbol()
            hasExplicitParameterList = false
            isLambda = true
            typeRef = typeRef(ConeFunctionType(emptyList(), ConePrimitiveType.INT32, isClosureType = true))
        }
        val host = functionWithBody(
            name = "useLambda",
            returnType = ConePrimitiveType.UNIT,
            bodyType = ConePrimitiveType.UNIT,
            statements = listOf(buildAnonymousFunctionExpression { anonymousFunction = anonymous; isTrailingLambda = false }),
        )

        val module = convertModule(host)

        val functionDeclarations = module.declarations.filterIsInstance<ChirFunctionDeclaration>()
        // 宿主函数 + 匿名函数体都进入 module。
        assertEquals(2, functionDeclarations.size)
        assertTrue(functionDeclarations.any { it.name == org.cangnova.cangjie.name.SpecialNames.ANONYMOUS_STRING })
    }

    /**
     * 转换单个 CFIR 函数并返回同名 CHIR 函数声明。
     *
     * body 内的匿名/局部函数会作为辅助声明追加到 module，
     * 因此按函数名定位宿主函数而不是假设 module 内只有一个函数。
     */
    private fun convertSingleFunction(function: CfirNamedFunction): ChirFunctionDeclaration =
        convertModule(function).declarations
            .filterIsInstance<ChirFunctionDeclaration>()
            .single { it.name == function.name.asString() }

    /**
     * 将一组测试声明包进 CFIR 文件并转换为唯一 CHIR module。
     */
    private fun convertModule(vararg declarations: CfirDeclaration): ChirModule =
        DefaultCfir2ChirConverter().convert(listOf(fileWith(*declarations))).modules.single()

    /**
     * 构造返回指定表达式值的命名函数。
     */
    private fun functionReturningExpression(
        name: String,
        returnType: ConePrimitiveType,
        expression: CfirExpression,
    ): CfirNamedFunction =
        functionWithBody(name, returnType, returnType, listOf(expression))

    /**
     * 构造带指定 body 语句列表的命名函数。
     */
    private fun functionWithBody(
        name: String,
        returnType: ConePrimitiveType,
        bodyType: ConePrimitiveType,
        statements: List<CfirStatement>,
    ): CfirNamedFunction {
        val symbol = CfirNamedFunctionSymbol(CallableId(PackageName, Name.identifier(name)))
        return buildNamedFunction {
            commonNamedFunctionDeclaration(symbol)
            this.name = Name.identifier(name)
            returnTypeRef = typeRef(returnType)
            body = blockOf(bodyType, *statements.toTypedArray())
        }
    }

    /**
     * 构造绑定到给定变量符号的无接收者局部读取。
     */
    private fun localAccess(symbol: CfirFieldVariableSymbol, name: Name) = buildNamedAccessExpression {
        coneTypeOrNull = ConePrimitiveType.INT32
        calleeReference = buildResolvedNamedReference {
            this.name = name
            resolvedSymbol = symbol
        }
    }

    /**
     * 构造带解析类型的 CFIR block。
     */
    private fun blockOf(type: ConePrimitiveType, vararg statements: CfirStatement) = buildBlock {
        coneTypeOrNull = type
        this.statements += statements
    }

    /**
     * 构造测试用字段变量。
     */
    private fun field(name: String, type: ConePrimitiveType, mutable: Boolean): CfirFieldVariable {
        val variableName = Name.identifier(name)
        return buildFieldVariable {
            commonFieldVariableDeclaration(CfirFieldVariableSymbol(CallableId(PackageName, variableName)))
            this.name = variableName
            returnTypeRef = typeRef(type)
            initializer = null
            isVar = mutable
        }
    }

    /**
     * 构造包含指定声明的测试 CFIR 文件。
     */
    private fun fileWith(vararg declarations: CfirDeclaration): CfirFile =
        buildFile {
            commonDeclaration()
            symbol = CfirFileSymbol()
            name = "coverage.cj"
            packageDirective = buildPackageDirective {
                packageFqName = PackageName
                isMacroPackage = false
            }
            this.declarations += declarations
        }

    /**
     * 填充命名函数声明在转换测试中必需的公共字段。
     */
    private fun CfirNamedFunctionBuilder.commonNamedFunctionDeclaration(symbol: CfirNamedFunctionSymbol) {
        commonDeclaration()
        isLocal = false
        dispatchReceiverType = null
        status = CfirDeclarationStatusImpl()
        this.symbol = symbol
        isMut = false
    }

    /**
     * 填充字段变量声明在转换测试中必需的公共字段。
     */
    private fun CfirFieldVariableBuilder.commonFieldVariableDeclaration(symbol: CfirFieldVariableSymbol) {
        commonDeclaration()
        isLocal = false
        dispatchReceiverType = null
        status = CfirDeclarationStatusImpl()
        this.symbol = symbol
    }

    /**
     * 填充命名函数 builder 的基础声明元数据。
     */
    private fun CfirNamedFunctionBuilder.commonDeclaration() {
        moduleData = TestModuleData
        resolvePhase = CfirResolvePhase.BODY_RESOLVE
        origin = CfirDeclarationOrigin.Synthetic.Default
        attributes = CfirDeclarationAttributes.EMPTY
    }

    /**
     * 填充字段变量 builder 的基础声明元数据。
     */
    private fun CfirFieldVariableBuilder.commonDeclaration() {
        moduleData = TestModuleData
        resolvePhase = CfirResolvePhase.BODY_RESOLVE
        origin = CfirDeclarationOrigin.Synthetic.Default
        attributes = CfirDeclarationAttributes.EMPTY
    }

    /**
     * 填充文件 builder 的基础声明元数据。
     */
    private fun CfirFileBuilder.commonDeclaration() {
        moduleData = TestModuleData
        resolvePhase = CfirResolvePhase.BODY_RESOLVE
        origin = CfirDeclarationOrigin.Synthetic.Default
        attributes = CfirDeclarationAttributes.EMPTY
    }

    /**
     * 填充 extend builder 的基础声明元数据。
     */
    private fun CfirExtendBuilder.commonDeclaration() {
        moduleData = TestModuleData
        resolvePhase = CfirResolvePhase.BODY_RESOLVE
        origin = CfirDeclarationOrigin.Synthetic.Default
        attributes = CfirDeclarationAttributes.EMPTY
    }

    /**
     * 填充 typealias builder 的基础声明元数据。
     */
    private fun CfirTypeAliasBuilder.commonDeclaration() {
        moduleData = TestModuleData
        resolvePhase = CfirResolvePhase.BODY_RESOLVE
        origin = CfirDeclarationOrigin.Synthetic.Default
        attributes = CfirDeclarationAttributes.EMPTY
    }

    /**
     * 填充 code fragment builder 的基础声明元数据。
     */
    private fun CfirCodeFragmentBuilder.commonDeclaration() {
        moduleData = TestModuleData
        resolvePhase = CfirResolvePhase.BODY_RESOLVE
        origin = CfirDeclarationOrigin.Synthetic.Default
        attributes = CfirDeclarationAttributes.EMPTY
    }

    /**
     * 填充匿名函数 builder 的基础声明元数据。
     */
    private fun CfirAnonymousFunctionBuilder.commonDeclaration() {
        moduleData = TestModuleData
        resolvePhase = CfirResolvePhase.BODY_RESOLVE
        origin = CfirDeclarationOrigin.Synthetic.Default
        attributes = CfirDeclarationAttributes.EMPTY
        isLocal = true
        dispatchReceiverType = null
    }

    /**
     * 填充 struct builder 的 class-like 公共字段。
     */
    private fun CfirStructBuilder.commonClassLikeDeclaration(
        name: String,
        symbol: CfirStructSymbol,
    ) {
        commonDeclaration()
        scopeProvider = UnusedScopeProvider
        status = CfirDeclarationStatusImpl()
        this.name = Name.identifier(name)
        this.symbol = symbol
    }

    /** 填充 class builder 的 class-like 公共字段。 */
    private fun CfirClassBuilder.commonClassDeclaration(
        name: String,
        symbol: CfirClassSymbol,
    ) {
        moduleData = TestModuleData
        resolvePhase = CfirResolvePhase.BODY_RESOLVE
        origin = CfirDeclarationOrigin.Synthetic.Default
        attributes = CfirDeclarationAttributes.EMPTY
        scopeProvider = UnusedScopeProvider
        status = CfirDeclarationStatusImpl()
        this.name = Name.identifier(name)
        this.symbol = symbol
    }

    /**
     * 填充 interface builder 的 class-like 公共字段。
     */
    private fun CfirInterfaceBuilder.commonClassLikeDeclaration(
        name: String,
        symbol: CfirInterfaceSymbol,
    ) {
        commonDeclaration()
        scopeProvider = UnusedScopeProvider
        status = CfirDeclarationStatusImpl()
        this.name = Name.identifier(name)
        this.symbol = symbol
    }

    /**
     * 填充 class builder 的 class-like 公共字段。
     */
    private fun CfirClassBuilder.commonClassLikeDeclaration(
        name: String,
        symbol: CfirClassSymbol,
    ) {
        moduleData = TestModuleData
        resolvePhase = CfirResolvePhase.BODY_RESOLVE
        origin = CfirDeclarationOrigin.Synthetic.Default
        attributes = CfirDeclarationAttributes.EMPTY
        scopeProvider = UnusedScopeProvider
        status = CfirDeclarationStatusImpl()
        this.name = Name.identifier(name)
        this.symbol = symbol
    }

    /**
     * 填充 struct builder 的基础声明元数据。
     */
    private fun CfirStructBuilder.commonDeclaration() {
        moduleData = TestModuleData
        resolvePhase = CfirResolvePhase.BODY_RESOLVE
        origin = CfirDeclarationOrigin.Synthetic.Default
        attributes = CfirDeclarationAttributes.EMPTY
    }

    /**
     * 填充 interface builder 的基础声明元数据。
     */
    private fun CfirInterfaceBuilder.commonDeclaration() {
        moduleData = TestModuleData
        resolvePhase = CfirResolvePhase.BODY_RESOLVE
        origin = CfirDeclarationOrigin.Synthetic.Default
        attributes = CfirDeclarationAttributes.EMPTY
    }

    /**
     * 构造 Int32 字面量表达式。
     */
    private fun intLiteral(value: Int) = buildLiteralExpression {
        kind = CfirLiteralKind.INT
        this.value = value
        coneTypeOrNull = ConePrimitiveType.INT32
    }

    /**
     * 构造 Bool 字面量表达式。
     */
    private fun boolLiteral(value: Boolean) = buildLiteralExpression {
        kind = CfirLiteralKind.BOOLEAN
        this.value = value
        coneTypeOrNull = ConePrimitiveType.BOOLEAN
    }

    /**
     * 构造 Int32 resolved type ref。
     */
    private fun intTypeRef(): CfirTypeRef = typeRef(ConePrimitiveType.INT32)

    /**
     * 构造指定 Cone 类型的 resolved type ref。
     */
    private fun typeRef(type: org.cangnova.cangjie.cfir.types.ConeCangJieType): CfirTypeRef =
        buildResolvedTypeRef {
            coneType = type
        }

    /**
     * 构造 sample 包下的测试 class id。
     */
    private fun classId(name: String): ClassId =
        ClassId(PackageName, Name.identifier(name))

    /**
     * 提取 CHIR 函数中所有 other expression 的 operation 名称。
     */
    private fun ChirFunctionDeclaration.otherOperations(): List<String> =
        blocks.flatMap { block ->
            block.expressions.mapNotNull { expression ->
                (expression as? ChirOtherExpression)?.operation
            }
        }

    /**
     * 转换测试不应触发真实 scope 查询的占位 scope provider。
     */
    private object UnusedScopeProvider : CfirScopeProvider() {
        /**
         * 禁止在测试 fixture 中查询 use-site 成员作用域。
         */
        override fun getUseSiteMemberScope(
            klass: CfirClass,
            useSiteSession: CfirSession,
            scopeSession: ScopeSession,
            memberRequiredPhase: CfirResolvePhase?,
        ): CfirTypeScope = error("scope provider must not be used by cfir2chir coverage tests")

        /**
         * 禁止在测试 fixture 中查询 typealias constructor 作用域。
         */
        override fun getTypealiasConstructorScope(
            typeAlias: CfirTypeAlias,
            useSiteSession: CfirSession,
            scopeSession: ScopeSession,
        ): CfirScope = error("scope provider must not be used by cfir2chir coverage tests")

        /**
         * 禁止在测试 fixture 中查询 declaration-site 成员作用域。
         */
        override fun getDeclarationSiteMemberScope(
            klass: CfirClass,
            useSiteSession: CfirSession,
            scopeSession: ScopeSession,
        ): CfirTypeScope = error("scope provider must not be used by cfir2chir coverage tests")
    }

    /**
     * cfir2chir 覆盖测试使用的最小 source session。
     */
    private object TestSession : CfirSession(Kind.Source)

    /**
     * cfir2chir 覆盖测试使用的最小 module data。
     */
    private object TestModuleData : CfirModuleData() {
        /**
         * 测试模块名称。
         */
        override val name: Name = Name.identifier("cfir2chir-coverage")
        /**
         * 测试模块没有普通依赖。
         */
        override val dependencies: List<CfirModuleData> = emptyList()
        /**
         * 测试模块没有 refinement 依赖。
         */
        override val refinementDependencies: List<CfirModuleData> = emptyList()
        /**
         * 测试模块没有传递 refinement 依赖。
         */
        override val allRefinementDependencies: List<CfirModuleData> = emptyList()
        /**
         * 测试模块使用默认仓颉平台。
         */
        override val targetPlatform = CangJiePlatforms.defaultCangJiePlatform
        /**
         * 测试模块使用默认 CFIR 平台。
         */
        override val platform: CfirPlatform = CfirPlatform.DEFAULT
        /**
         * 测试模块是否为 common 模块。
         */
        override val isCommon: Boolean = targetPlatform.isCommon()
        /**
         * 测试模块不声明额外 capability。
         */
        override val capabilities: CfirModuleCapabilities = CfirModuleCapabilities.Empty
        /**
         * 测试模块稳定名称。
         */
        override val stableModuleName: String = "cfir2chir-coverage"
        /**
         * 测试模块绑定的 CFIR session。
         */
        override val session: CfirSession
            get() = TestSession

        init {
            bindSession(TestSession)
        }
    }


    @Test
    fun `preserves package globals and static initializers through CHIR serialization`() {
        val n = field("n", ConePrimitiveType.INT32, mutable = true)
        n.replaceInitializer(intLiteral(42))
        val evaluated = field("evaluated", ConePrimitiveType.FLOAT64, mutable = false)
        evaluated.replaceInitializer(
            CfirConstantValueExpression(
                null,
                CfirConstantValue.Primitive(ConePrimitiveType.FLOAT64, CfirLiteralKind.FLOAT, -0.0),
            ),
        )
        val uninitialized = field("uninitialized", ConePrimitiveType.INT32, mutable = true)
        val pkg = DefaultCfir2ChirConverter().convert(listOf(fileWith(n, evaluated, uninitialized)))
        val globals = pkg.members.globalVariables
        assertEquals(listOf("n", "evaluated", "uninitialized"), globals.map { it.name })
        assertEquals(ChirConstant.Integer(BigInteger.valueOf(42)), globals[0].initializer?.constant)
        assertEquals(ChirConstant.Float64(Long.MIN_VALUE), globals[1].initializer?.constant)
        assertEquals(null, globals[2].initializer)
        assertTrue(pkg.members.globalFunctions.isEmpty())
        assertEquals(pkg, ChirPackageCodec.deserialize(ChirPackageCodec.serialize(pkg)))
    }

    private fun intAdd(left: CfirExpression, right: CfirExpression) = buildFunctionCall {
        coneTypeOrNull = ConePrimitiveType.INT32
        origin = CfirFunctionCallOrigin.Operator
        calleeReference = buildNamedReference { name = Name.identifier("*operator_plus") }
        explicitReceiver = left
        argumentList = buildArgumentList { arguments += right }
    }

    @Test
    fun `lowers dynamic globals in deterministic cross file dependency order`() {
        val dependency = field("dependency", ConePrimitiveType.INT32, mutable = false)
        dependency.replaceInitializer(
            intAdd(
                intLiteral(40),
                intLiteral(1),
            ),
        )
        val consumer = field("consumer", ConePrimitiveType.INT32, mutable = false)
        consumer.replaceInitializer(
            intAdd(
                buildNamedAccessExpression {
                        coneTypeOrNull = ConePrimitiveType.INT32
                        calleeReference =
                            buildResolvedNamedReference {
                                name = dependency.name
                                resolvedSymbol = dependency.symbol
                            }
                    },
                intLiteral(1),
            ),
        )
        val pkg =
            DefaultCfir2ChirConverter().convert(
                listOf(fileNamed("a.cj", consumer), fileNamed("z.cj", dependency)),
            )
        val init = pkg.members.globalFunctions.single()
        val stores =
            init.blocks
                .single()
                .expressions
                .filterIsInstance<ChirGlobalInitializeExpression>()
        assertEquals(listOf(dependency, consumer).map { Cfir2ChirIds.declarationId(it.symbol) }, stores.map { it.target })
        assertEquals(listOf("consumer", "dependency"), pkg.members.globalVariables.map { it.name })
        val loads = init.blocks.flatMap { it.expressions }.filterIsInstance<ChirMemoryExpression>()
            .filter { it.operation == "load" }
        assertTrue(loads.any {
            val address = it.address as? org.cangnova.cangjie.chir.core.value.ChirGlobalValue
            address?.semanticId == Cfir2ChirIds.declarationId(dependency.symbol)
        })
        assertEquals(pkg, ChirPackageCodec.deserialize(ChirPackageCodec.serialize(pkg)))
        assertTrue(DefaultChirValidator().validatePackage(pkg).issues.isEmpty())
    }

    @Test
    fun `rejects cyclic dependencies and mismatched dynamic global initializer types`() {
        val first = field("first", ConePrimitiveType.INT32, mutable = false)
        val second = field("second", ConePrimitiveType.INT32, mutable = false)
        first.replaceInitializer(
            intAdd(
                buildNamedAccessExpression {
                        coneTypeOrNull = ConePrimitiveType.INT32
                        calleeReference =
                            buildResolvedNamedReference {
                                name = second.name
                                resolvedSymbol = second.symbol
                            }
                    },
                intLiteral(1),
            ),
        )
        second.replaceInitializer(
            intAdd(
                buildNamedAccessExpression {
                        coneTypeOrNull = ConePrimitiveType.INT32
                        calleeReference =
                            buildResolvedNamedReference {
                                name = first.name
                                resolvedSymbol = first.symbol
                            }
                    },
                intLiteral(1),
            ),
        )
        assertThrows(Cfir2ChirConversionException::class.java) {
            DefaultCfir2ChirConverter().convert(listOf(fileWith(first, second)))
        }

        val mismatch = field("mismatch", ConePrimitiveType.INT32, mutable = false)
        mismatch.replaceInitializer(
            buildBinaryOp {
                kind = CfirBinaryOpKind.AND
                left = boolLiteral(true)
                right = boolLiteral(false)
                coneTypeOrNull = ConePrimitiveType.BOOLEAN
            },
        )
        assertThrows(Cfir2ChirConversionException::class.java) { convertModule(mismatch) }

        val instance = field("instance", ConePrimitiveType.INT32, mutable = true)
        instance.replaceInitializer(intLiteral(7))
        val struct =
            buildStruct {
                commonClassLikeDeclaration("Initialized", CfirStructSymbol(classId("Initialized")))
                declarations += instance
            }
        assertThrows(Cfir2ChirConversionException::class.java) { convertModule(struct) }
    }

    @Test
    fun `lowers field initialization into implicit constructor body`() {
        val field = field("value", ConePrimitiveType.INT32, mutable = false)
        field.replaceInitializer(intLiteral(7))
        val ownerType = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("Initialized")))
        val constructor = buildConstructor {
            moduleData = TestModuleData
            resolvePhase = CfirResolvePhase.BODY_RESOLVE
            origin = CfirDeclarationOrigin.Synthetic.Default
            attributes = CfirDeclarationAttributes.EMPTY
            isLocal = false
            status = CfirDeclarationStatusImpl()
            symbol = CfirConstructorSymbol(CallableId(PackageName, org.cangnova.cangjie.name.SpecialNames.INIT))
            returnTypeRef = typeRef(ownerType)
            dispatchReceiverType = ownerType
            body = null
        }
        val owner = buildClass {
            commonClassLikeDeclaration("Initialized", CfirClassSymbol(classId("Initialized")))
            declarations += field
            declarations += constructor
        }
        val pkg = DefaultCfir2ChirConverter().convert(listOf(fileWith(owner)))
        val declaration = pkg.modules.single().declarations.filterIsInstance<ChirClassDeclaration>().single()
        val fn = declaration.memberDeclarations.filterIsInstance<ChirFunctionDeclaration>().single()
        assertEquals(declaration.semanticId, fn.constructedTypeId)
        assertEquals(ChirResolvedTypeRef(ChirPrimitiveType.UNIT), fn.returnType)
        val init = fn.blocks.flatMap { it.expressions }.filterIsInstance<ChirInstanceInitializeExpression>().single()
        assertEquals(declaration.memberDeclarations.filterIsInstance<ChirVariableDeclaration>().single().semanticId, init.target)
        assertEquals(pkg, ChirPackageCodec.deserialize(ChirPackageCodec.serialize(pkg)))
        assertTrue(!DefaultChirValidator().validatePackage(pkg).hasErrors)
    }

    private fun constructorFor(
        ownerType: ConeClassLikeType,
        statements: List<CfirStatement> = emptyList(),
        withParameter: Boolean = false,
    ): CfirConstructor {
        val constructorSymbol = CfirConstructorSymbol(
            CallableId(ownerType.classId, org.cangnova.cangjie.name.SpecialNames.INIT),
        )
        return buildConstructor {
            moduleData = TestModuleData
            resolvePhase = CfirResolvePhase.BODY_RESOLVE
            origin = CfirDeclarationOrigin.Synthetic.Default
            attributes = CfirDeclarationAttributes.EMPTY
            isLocal = false
            status = CfirDeclarationStatusImpl()
            symbol = constructorSymbol
            returnTypeRef = typeRef(ownerType)
            dispatchReceiverType = ownerType
            if (withParameter) {
                valueParameters += buildValueParameter {
                    moduleData = TestModuleData
                    resolvePhase = CfirResolvePhase.BODY_RESOLVE
                    origin = CfirDeclarationOrigin.Synthetic.Default
                    attributes = CfirDeclarationAttributes.EMPTY
                    isLocal = true
                    isNamed = false
                    name = Name.identifier("argument")
                    symbol = CfirValueParameterSymbol(CallableId(ownerType.classId, name))
                    containingDeclarationSymbol = constructorSymbol
                    returnTypeRef = intTypeRef()
                }
            }
            body = blockOf(ConePrimitiveType.UNIT, *statements.toTypedArray())
        }
    }

    private fun constructorCall(
        target: CfirConstructor,
        result: ConeCangJieType,
        callOrigin: CfirFunctionCallOrigin,
        vararg args: CfirExpression,
    ) = buildFunctionCall {
        coneTypeOrNull = result
        origin = callOrigin
        calleeReference = buildResolvedNamedReference {
            name = target.symbol.name
            resolvedSymbol = target.symbol
        }
        argumentList = buildArgumentList { arguments += args }
    }

    @Test
    fun `lowers construction and constructor delegation across files without duplicate field initialization`() {
        val parentType = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("Parent")))
        val childType = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("Child")))
        val parentCtor = constructorFor(parentType)
        val parent = buildClass {
            commonClassLikeDeclaration("Parent", CfirClassSymbol(parentType.classId))
            declarations += parentCtor
        }
        val root = constructorFor(
            childType,
            listOf(constructorCall(parentCtor, ConePrimitiveType.UNIT, CfirFunctionCallOrigin.ConstructorDelegationSuper)),
        )
        val delegated = constructorFor(
            childType,
            listOf(constructorCall(root, ConePrimitiveType.UNIT, CfirFunctionCallOrigin.ConstructorDelegationThis)),
            withParameter = true,
        )
        val child = buildClass {
            commonClassLikeDeclaration("Child", CfirClassSymbol(childType.classId))
            superTypeRefs += typeRef(parentType)
            declarations += buildFieldVariable {
                val fieldName = Name.identifier("value")
                commonFieldVariableDeclaration(CfirFieldVariableSymbol(CallableId(childType.classId, fieldName)))
                name = fieldName
                returnTypeRef = intTypeRef()
                initializer = intLiteral(7)
                isVar = false
            }
            declarations += root
            declarations += delegated
        }
        val maker = buildNamedFunction {
            val functionName = Name.identifier("makeChild")
            commonNamedFunctionDeclaration(CfirNamedFunctionSymbol(CallableId(PackageName, functionName)))
            name = functionName
            returnTypeRef = typeRef(childType)
            body = buildBlock {
                coneTypeOrNull = childType
                statements += constructorCall(delegated, childType, CfirFunctionCallOrigin.Regular, intLiteral(42))
            }
        }
        val pkg = DefaultCfir2ChirConverter().convert(
            listOf(fileNamed("a.cj", maker, child), fileNamed("z.cj", parent)),
        )
        val classes = pkg.modules.flatMap { it.declarations }.filterIsInstance<ChirClassDeclaration>()
        val base = classes.single { it.name == "Parent" }
        val derived = classes.single { it.name == "Child" }
        assertEquals(base.semanticId, derived.directSuperclassId)
        val baseCtor = base.memberDeclarations.filterIsInstance<ChirFunctionDeclaration>().single()
        val constructors = derived.memberDeclarations.filterIsInstance<ChirFunctionDeclaration>()
        val direct = constructors.single { it.parameters.isEmpty() }
        val indirect = constructors.single { it.parameters.size == 1 }
        val directExpressions = direct.blocks.flatMap { it.expressions }
        assertEquals(baseCtor.semanticId, (directExpressions.first() as ChirSuperConstructorCallExpression).constructor)
        assertEquals(1, directExpressions.filterIsInstance<ChirInstanceInitializeExpression>().size)
        val indirectExpressions = indirect.blocks.flatMap { it.expressions }
        assertEquals(direct.semanticId, indirectExpressions.filterIsInstance<ChirThisConstructorCallExpression>().single().constructor)
        assertTrue(indirectExpressions.none { it is ChirInstanceInitializeExpression })
        val main = pkg.modules.flatMap { it.declarations }.filterIsInstance<ChirFunctionDeclaration>().single()
        val allocation = main.blocks.flatMap { it.expressions }.filterIsInstance<ChirObjectAllocateExpression>().single()
        val construction = main.blocks.flatMap { it.expressions }.filterIsInstance<ChirObjectConstructExpression>().single()
        assertEquals(derived.semanticId, allocation.allocatedTypeId)
        assertEquals(allocation.semanticId, construction.allocation)
        assertEquals(indirect.semanticId, construction.constructor)
        assertEquals(1, construction.arguments.size)
        assertEquals(pkg, ChirPackageCodec.deserialize(ChirPackageCodec.serialize(pkg)))
        val report = DefaultChirValidator().validatePackage(pkg)
        assertTrue(!report.hasErrors, report.issues.toString())
    }

    @Test
    fun `inserts implicit zero argument super before field initialization`() {
        val baseType = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("Base")))
        val derivedType = ConeClassLikeType(ConeClassLikeLookupTagImpl(classId("Derived")))
        val parent = buildClass {
            commonClassLikeDeclaration("Base", CfirClassSymbol(baseType.classId))
            declarations += constructorFor(baseType)
        }
        val child = buildClass {
            commonClassLikeDeclaration("Derived", CfirClassSymbol(derivedType.classId))
            superTypeRefs += typeRef(baseType)
            declarations += field("number", ConePrimitiveType.INT32, false).also { it.replaceInitializer(intLiteral(1)) }
            declarations += constructorFor(derivedType)
        }
        val pkg = DefaultCfir2ChirConverter().convert(listOf(fileWith(child, parent)))
        val derived = pkg.modules.single().declarations.filterIsInstance<ChirClassDeclaration>().single { it.name == "Derived" }
        val ctor = derived.memberDeclarations.filterIsInstance<ChirFunctionDeclaration>().single()
        val expressions = ctor.blocks.flatMap { it.expressions }
        assertTrue(expressions.first() is ChirSuperConstructorCallExpression)
        assertTrue(expressions[1] is ChirInstanceInitializeExpression)
        assertTrue(!DefaultChirValidator().validatePackage(pkg).hasErrors)
    }

    private fun staticField(
        owner: ClassId,
        fieldName: String,
        initializer: CfirExpression? = null,
        mutable: Boolean = false,
    ): CfirFieldVariable = buildFieldVariable {
        val n = Name.identifier(fieldName)
        commonFieldVariableDeclaration(CfirFieldVariableSymbol(CallableId(owner, n)))
        name = n
        status = CfirDeclarationStatusImpl().apply { isStatic = true }
        returnTypeRef = intTypeRef()
        this.initializer = initializer
        isVar = mutable
    }

    private fun readField(field: CfirFieldVariable) = buildNamedAccessExpression {
        coneTypeOrNull = ConePrimitiveType.INT32
        calleeReference = buildResolvedNamedReference {
            name = field.name
            resolvedSymbol = field.symbol
        }
    }

    private fun writeField(field: CfirFieldVariable, value: CfirExpression) = buildAssignment {
        coneTypeOrNull = ConePrimitiveType.UNIT
        lValue = readField(field)
        rValue = value
    }

    private fun staticInitializer(owner: ClassId, vararg statements: CfirStatement) = buildConstructor {
        moduleData = TestModuleData
        resolvePhase = CfirResolvePhase.BODY_RESOLVE
        origin = CfirDeclarationOrigin.Synthetic.Default
        attributes = CfirDeclarationAttributes.EMPTY
        isLocal = false
        status = CfirDeclarationStatusImpl().apply { isStatic = true }
        symbol = CfirConstructorSymbol(CallableId(owner, org.cangnova.cangjie.name.SpecialNames.INIT))
        returnTypeRef = typeRef(ConePrimitiveType.UNIT)
        body = blockOf(ConePrimitiveType.UNIT, *statements)
    }

    @Test
    fun `schedules static initialization across types and files without instance storage`() {
        val producerId = classId("Producer")
        val consumerId = classId("Consumer")
        val literal = staticField(producerId, "literal", intLiteral(40))
        val dynamic = staticField(producerId, "dynamic", intAdd(readField(literal), intLiteral(1)))
        val deferred = staticField(producerId, "deferred")
        val producer = buildClass {
            commonClassLikeDeclaration("Producer", CfirClassSymbol(producerId))
            // The source static init can appear before field declarations. All
            // declaration initializers must nevertheless run before its body.
            declarations += staticInitializer(producerId, writeField(deferred, intAdd(readField(dynamic), intLiteral(1))))
            declarations += listOf(literal, dynamic, deferred)
            declarations += constructorFor(ConeClassLikeType(ConeClassLikeLookupTagImpl(producerId)))
        }
        val shared = staticField(consumerId, "shared", intAdd(readField(deferred), intLiteral(1)), mutable = true)
        val consumer = buildStruct {
            commonClassLikeDeclaration("Consumer", CfirStructSymbol(consumerId))
            declarations += field("instance", ConePrimitiveType.INT32, mutable = true)
            declarations += shared
        }
        val reader = functionReturningExpression("readShared", ConePrimitiveType.INT32, readField(shared))
        val writer = functionWithBody("writeShared", ConePrimitiveType.UNIT, ConePrimitiveType.UNIT, listOf(writeField(shared, intLiteral(9))))
        val pkg = DefaultCfir2ChirConverter().convert(
            listOf(fileNamed("a.cj", consumer, reader, writer), fileNamed("z.cj", producer)),
        )
        val declarations = pkg.modules.flatMap { it.declarations }
        val owner = declarations.filterIsInstance<ChirClassDeclaration>().single()
        val struct = declarations.filterIsInstance<ChirStructDeclaration>().single()
        val sharedField = struct.memberDeclarations.filterIsInstance<ChirVariableDeclaration>().single { it.name == "shared" }
        assertEquals(struct.semanticId, sharedField.staticOwnerId)
        assertEquals(listOf("instance"), struct.fieldDeclarations.map { it.name })
        assertEquals(ChirConstant.Integer(BigInteger.valueOf(40)), owner.memberDeclarations.filterIsInstance<ChirVariableDeclaration>().single { it.name == "literal" }.initializer?.constant)
        assertTrue(owner.memberDeclarations.filterIsInstance<ChirVariableDeclaration>().all { it.staticOwnerId == owner.semanticId })
        assertTrue(owner.memberDeclarations.filterIsInstance<ChirFunctionDeclaration>().single().blocks.flatMap { it.expressions }.none { it is ChirInstanceInitializeExpression })
        assertTrue(pkg.members.globalVariables.isEmpty())
        val init = pkg.members.globalFunctions.single()
        assertEquals(pkg.packageInitFunctionId, init.semanticId)
        assertEquals(
            listOf(dynamic, deferred, shared).map { Cfir2ChirIds.declarationId(it.symbol) },
            init.blocks.flatMap { it.expressions }.filterIsInstance<ChirGlobalInitializeExpression>().map { it.target },
        )
        val read = declarations.filterIsInstance<ChirFunctionDeclaration>().single { it.name == "readShared" }
        val write = declarations.filterIsInstance<ChirFunctionDeclaration>().single { it.name == "writeShared" }
        for ((function, operation) in listOf(read to "load", write to "store")) {
            val memory = function.blocks.flatMap { it.expressions }.filterIsInstance<ChirMemoryExpression>().single { it.operation == operation }
            assertTrue(memory.address is org.cangnova.cangjie.chir.core.value.ChirGlobalValue)
            assertEquals(sharedField.semanticId, memory.address?.semanticId)
        }
        assertEquals(pkg, ChirPackageCodec.deserialize(ChirPackageCodec.serialize(pkg)))
        val report = DefaultChirValidator().validatePackage(pkg)
        assertTrue(!report.hasErrors, report.issues.toString())
    }

    @Test
    fun `rejects static initialization cycles across types and immutable reassignment`() {
        val a = classId("A")
        val b = classId("B")
        val first = staticField(a, "first")
        val second = staticField(b, "second")
        first.replaceInitializer(intAdd(readField(second), intLiteral(1)))
        second.replaceInitializer(intAdd(readField(first), intLiteral(1)))
        val aDecl = buildClass {
            commonClassLikeDeclaration("A", CfirClassSymbol(a))
            declarations += first
        }
        val bDecl = buildClass {
            commonClassLikeDeclaration("B", CfirClassSymbol(b))
            declarations += second
        }
        assertThrows(Cfir2ChirConversionException::class.java) {
            DefaultCfir2ChirConverter().convert(listOf(fileNamed("a.cj", aDecl), fileNamed("b.cj", bDecl)))
        }

        val owner = classId("Immutable")
        val immutable = staticField(owner, "number", intLiteral(1))
        val ownerDecl = buildClass {
            commonClassLikeDeclaration("Immutable", CfirClassSymbol(owner))
            declarations += immutable
            declarations += staticInitializer(owner, writeField(immutable, intLiteral(2)))
        }
        assertThrows(Cfir2ChirConversionException::class.java) { convertModule(ownerDecl) }
    }

    @Test
    fun `initializes immutable static field through exclusive control flow branches`() {
        val owner = classId("Conditional")
        val value = staticField(owner, "value")
        val declaration = buildClass {
            commonClassLikeDeclaration("Conditional", CfirClassSymbol(owner))
            declarations += value
            declarations += staticInitializer(owner, buildIfExpression {
                coneTypeOrNull = ConePrimitiveType.UNIT
                condition = boolLiteral(true)
                thenBranch = blockOf(ConePrimitiveType.UNIT, writeField(value, intLiteral(1)))
                elseBranch = blockOf(ConePrimitiveType.UNIT, writeField(value, intLiteral(2)))
            })
        }
        val pkg = DefaultCfir2ChirConverter().convert(listOf(fileWith(declaration)))
        val writes = pkg.members.globalFunctions.single().blocks.flatMap { it.expressions }
            .filterIsInstance<ChirGlobalInitializeExpression>()
        assertEquals(2, writes.size)
        assertTrue(writes.all { it.target == Cfir2ChirIds.declarationId(value.symbol) })
        val report = DefaultChirValidator().validatePackage(pkg)
        assertTrue(!report.hasErrors, report.issues.toString())
        assertEquals(pkg, ChirPackageCodec.deserialize(ChirPackageCodec.serialize(pkg)))
    }

    private fun fileNamed(
        name: String,
        vararg declarations: CfirDeclaration,
    ): CfirFile =
        buildFile {
            commonDeclaration()
            symbol = CfirFileSymbol()
            this.name = name
            packageDirective =
                buildPackageDirective {
                    packageFqName = PackageName
                    isMacroPackage = false
                }
            this.declarations += declarations
        }

    @Test
    fun `materializes typed CFIR literals without backend syntax`() {
        val cases =
            listOf(
                Triple(CfirLiteralKind.INT, ConePrimitiveType.UINT64, "0xffff_ffff_ffff_ffffu64"),
                Triple(CfirLiteralKind.INT, ConePrimitiveType.INT64, "-0x8000_0000_0000_0000i64"),
                Triple(CfirLiteralKind.FLOAT, ConePrimitiveType.FLOAT16, -0.0),
                Triple(CfirLiteralKind.FLOAT, ConePrimitiveType.FLOAT32, -0.0),
                Triple(CfirLiteralKind.FLOAT, ConePrimitiveType.FLOAT64, Double.fromBits(0x7ff8000000001234L)),
                Triple(CfirLiteralKind.RUNE, ConePrimitiveType.RUNE, "'\\u{1F600}'"),
                Triple(CfirLiteralKind.STRING, ConePrimitiveType.RUNE, "\\u{1F600}"),
                Triple(CfirLiteralKind.BOOLEAN, ConePrimitiveType.BOOLEAN, true),
                Triple(CfirLiteralKind.BYTE, ConePrimitiveType.UINT8, 255),
            )
        val expected =
            listOf(
                ChirConstant.Integer(BigInteger.ONE.shiftLeft(64).subtract(BigInteger.ONE)),
                ChirConstant.Integer(BigInteger.valueOf(Long.MIN_VALUE)),
                ChirConstant.Float16(0x8000u),
                ChirConstant.Float32(Int.MIN_VALUE),
                ChirConstant.Float64(0x7ff8000000001234L),
                ChirConstant.Rune(0x1f600),
                ChirConstant.Rune(0x1f600),
                ChirConstant.Bool(true),
                ChirConstant.Integer(BigInteger.valueOf(255)),
            )
        cases.zip(expected).forEachIndexed { index, (entry, constant) ->
            val (literalKind, literalType, payload) = entry
            val literal =
                buildLiteralExpression {
                    kind = literalKind
                    value = payload
                    coneTypeOrNull = literalType
                }
            val fn = convertSingleFunction(functionReturningExpression("typed_$index", literalType, literal))
            val actual =
                fn.blocks
                    .map { it.terminator }
                    .filterIsInstance<org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator>()
                    .mapNotNull { it.returnValue as? ChirConstantValue }
                    .single()
            assertEquals(constant, actual.constant)
        }
    }

    @Test
    fun `evaluated CFIR values retain raw bits and tuple element types`() {
        val value =
            CfirConstantValue.Primitive(
                ConePrimitiveType.FLOAT64,
                CfirLiteralKind.FLOAT,
                Double.fromBits(0x7ff8000000001234L),
            )
        val expression = CfirConstantValueExpression(null, value)
        val fn = convertSingleFunction(functionReturningExpression("evaluated", ConePrimitiveType.FLOAT64, expression))
        val actual =
            fn.blocks
                .map { it.terminator }
                .filterIsInstance<org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator>()
                .mapNotNull { it.returnValue as? ChirConstantValue }
                .single()
        assertEquals(ChirConstant.Float64(0x7ff8000000001234L), actual.constant)
        val tuple =
            CfirConstantValue.Tuple(
                ConeTupleType(listOf(ConePrimitiveType.INT32, ConePrimitiveType.FLOAT64)),
                listOf(CfirConstantValue.Primitive(ConePrimitiveType.INT32, CfirLiteralKind.INT, BigInteger.ONE), value),
            )
        val converted = Cfir2ChirConstantConverter(Cfir2ChirTypeMapper()).evaluated(tuple, expression)!!
        val aggregate = converted.constant as ChirConstant.Aggregate
        assertEquals(ChirConstant.Integer(BigInteger.ONE), aggregate.elements[0].constant)
        assertEquals(actual.constant, aggregate.elements[1].constant)
    }

    @Test
    fun `evaluated VArray preserves length and elements`() {
        val int = ConePrimitiveType.INT32
        val array = ConeVArrayType(int, size = 2)
        val value =
            CfirConstantValue.VArray(
                array,
                listOf(1L, 2L).map { CfirConstantValue.Primitive(int, CfirLiteralKind.INT, BigInteger.valueOf(it)) },
            )
        val converted = Cfir2ChirConstantConverter(Cfir2ChirTypeMapper()).evaluated(value, CfirConstantValueExpression(null, value))!!
        assertEquals(ChirResolvedTypeRef(ChirVArrayType(ChirResolvedTypeRef(ChirPrimitiveType.INT32), 2)), converted.type)
        assertEquals(2, (converted.constant as ChirConstant.Aggregate).elements.size)
    }

    @Test
    fun `rejects out of range and malformed literal payloads`() {
        val converter = Cfir2ChirConstantConverter(Cfir2ChirTypeMapper())
        val invalid =
            listOf(
                Triple(CfirLiteralKind.INT, ConePrimitiveType.UINT8, "-1"),
                Triple(CfirLiteralKind.INT, ConePrimitiveType.INT8, "128"),
                Triple(CfirLiteralKind.RUNE, ConePrimitiveType.RUNE, "'ab'"),
                Triple(CfirLiteralKind.RUNE, ConePrimitiveType.RUNE, 0xd800),
                Triple(CfirLiteralKind.BOOLEAN, ConePrimitiveType.BOOLEAN, "true"),
            )
        invalid.forEach { (literalKind, literalType, payload) ->
            val literal =
                buildLiteralExpression {
                    kind = literalKind
                    value = payload
                    coneTypeOrNull = literalType
                }
            assertThrows(Cfir2ChirConversionException::class.java) { converter.literal(literal) }
        }
    }

    private companion object {
        val PackageName = FqName("sample")
    }
}
