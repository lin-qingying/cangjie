package org.cangnova.cangjie.cfir.analysis.tests

import com.intellij.lang.PsiBuilderFactory
import org.cangnova.cangjie.CjInMemoryTextSourceFile
import org.cangnova.cangjie.cfir.CfirDefaultRawCopyContext
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.CfirRawCopyState
import org.cangnova.cangjie.cfir.DeepCopyCfirTreeWithSymbols
import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import org.cangnova.cangjie.cfir.calls.typeToScope
import org.cangnova.cangjie.cfir.common.moduleData
import org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.builtinOperatorSignature
import org.cangnova.cangjie.cfir.declarations.exportFacts
import org.cangnova.cangjie.cfir.declarations.hasOmittedLambdaParameterType
import org.cangnova.cangjie.cfir.declarations.isInsideFailedArgumentMapping
import org.cangnova.cangjie.cfir.declarations.lambdaParameterInferenceFailedAtDefinition
import org.cangnova.cangjie.cfir.declarations.ownedDefaultParameterHelper
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.diagnostics.impl.DiagnosticsCollectorImpl
import org.cangnova.cangjie.cfir.expressions.CfirAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCall
import org.cangnova.cangjie.cfir.expressions.CfirLiteralExpression
import org.cangnova.cangjie.cfir.expressions.CfirMatchExpression
import org.cangnova.cangjie.cfir.expressions.CfirNamedAccessExpression
import org.cangnova.cangjie.cfir.expressions.CfirQualifiedAccessExpression
import org.cangnova.cangjie.cfir.expressions.CfirRangeExpression
import org.cangnova.cangjie.cfir.expressions.CfirReturnExpression
import org.cangnova.cangjie.cfir.expressions.CfirSpawnExpression
import org.cangnova.cangjie.cfir.lightTree.LightTree2Cfir
import org.cangnova.cangjie.cfir.patterns.bindingVariables
import org.cangnova.cangjie.cfir.pipeline.runCheckers
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.references.CfirReferenceParentType
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.references.impl.CfirResolvedAppliedCallableReference
import org.cangnova.cangjie.cfir.resolve.CfirResolutionSnapshot
import org.cangnova.cangjie.cfir.resolve.dfa.controlFlowGraph
import org.cangnova.cangjie.cfir.resolve.providers.CfirProviderImpl
import org.cangnova.cangjie.cfir.resolve.providers.cfirProvider
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroConstructionResult
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroConstructionService
import org.cangnova.cangjie.cfir.resolve.providers.macro.buildPreMacroRawFiles
import org.cangnova.cangjie.cfir.resolve.providers.macro.expandWithDefaultContext
import org.cangnova.cangjie.cfir.resolve.providers.macro.recordExpandedRawFilesOnce
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.scopes.CfirPotentialDirectExtendCallableScope
import org.cangnova.cangjie.cfir.scopes.impl.CfirClassMemberScopeKind
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.cangjieScopeProvider
import org.cangnova.cangjie.cfir.session.extendProvider
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.constructType
import org.cangnova.cangjie.cfir.types.CfirCTypeSemantics
import org.cangnova.cangjie.cfir.types.CfirErrorTypeRef
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.ConeFunctionType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.PrimitiveTypeKind
import org.cangnova.cangjie.cfir.types.classId
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.type
import org.cangnova.cangjie.cfir.types.typeContext
import org.cangnova.cangjie.cfir.unwrapSubstitutionOverrides
import org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid
import org.cangnova.cangjie.lexer.CangJieLexer
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.name.OperatorNameConventions
import org.cangnova.cangjie.parsing.CangJieLightParser
import org.cangnova.cangjie.parsing.CangJieParserDefinition
import org.cangnova.cangjie.source.text
import org.cangnova.cangjie.source.toSourceLinesMapping
import org.cangnova.cangjie.type.AbstractTypeChecker
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File

/** LightTree 首轮验证真实类型产品：候选确定后定型 literal，库 nominal 身份来自正式 symbol。 */
class CfirContextualTypeProductsLightTreeTest : AbstractCfirAnalysisResolveTest() {
    /** 非 class/interface 的名义上界仍提供真实成员，类别错误不能撤销其已解析类型。 */
    @Test
    fun aToEInvalidNominalBoundKindsKeepResolvedMemberProducts() {
        val text =
            File("cfir/analysis-tests/testData/llt/array/array_access3.cj")
                .readText(Charsets.UTF_8)
                .replace("\r\n", "\n")
                .replace(Regex("<![^>]*>"), "")
        val session = createTestSession()
        val file = buildFile(session, text)
        resolveToPhase(file, session, targetPhase)
        val subscripts = mutableListOf<org.cangnova.cangjie.cfir.expressions.CfirSubscriptExpression>()
        val calls = mutableListOf<CfirFunctionCall>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is org.cangnova.cangjie.cfir.expressions.CfirSubscriptExpression) subscripts += element
                    if (element is CfirFunctionCall) calls += element
                    element.acceptChildren(this)
                }
            },
        )
        val subscript = subscripts.single()
        val isEmpty = calls.single { (it.calleeReference as? CfirNamedReference)?.name?.asString() == "isEmpty" }
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(
            ScopeSession(),
            listOf(file),
            diagnostics,
            MppCheckerKind.Common,
            includePostSemaDiagnostics = false,
        )
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Platform)
        val errors = diagnostics.diagnostics.filter { it.severity.isError }
        val products =
            "isEmpty=${isEmpty.coneTypeOrNull}, reference=${isEmpty.calleeReference}; " +
                "subscript=${subscript.coneTypeOrNull}, get=${subscript.resolvedGetCall?.calleeReference}"
        assertEquals(
            listOf("UPPER_BOUND_MUST_BE_CLASS_OR_INTERFACE"),
            errors.map { it.factoryName.removePrefix("CFIR_") },
            errors.joinToString { it.renderMessage() } + "\n" + products,
        )
        assertEquals(ConePrimitiveType.BOOLEAN, isEmpty.coneTypeOrNull)
        assertInstanceOf(CfirResolvedNamedReference::class.java, isEmpty.calleeReference)
        assertEquals(ConePrimitiveType.BOOLEAN, subscript.coneTypeOrNull)
        val getCall = checkNotNull(subscript.resolvedGetCall)
        val getReference = assertInstanceOf(CfirResolvedNamedReference::class.java, getCall.calleeReference)
        assertEquals(
            OperatorNameConventions.GET,
            assertInstanceOf(CfirNamedFunctionSymbol::class.java, getReference.resolvedSymbol).name,
        )
        assertEquals(ConePrimitiveType.BOOLEAN, getCall.coneTypeOrNull)
        assertEquals(ConePrimitiveType.INT64, subscript.indices.single().coneTypeOrNull)
        assertSame(subscript.receiver, getCall.explicitReceiver)
        val function = file.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "test" }
        val receiver =
            assertInstanceOf(
                org.cangnova.cangjie.cfir.symbols.ConeTypeParameterType::class.java,
                subscript.receiver.coneTypeOrNull,
            )
        assertSame(function.typeParameters.single().symbol, receiver.lookupTag.typeParameterSymbol)
        val isEmptyReceiver =
            assertInstanceOf(
                org.cangnova.cangjie.cfir.symbols.ConeTypeParameterType::class.java,
                isEmpty.explicitReceiver?.coneTypeOrNull,
            )
        assertSame(function.typeParameters.single().symbol, isEmptyReceiver.lookupTag.typeParameterSymbol)
        val caller = calls.single { (it.calleeReference as? CfirNamedReference)?.name?.asString() == "test" }
        assertSame(
            function.symbol,
            assertInstanceOf(CfirResolvedNamedReference::class.java, caller.calleeReference).resolvedSymbol,
        )
        assertEquals(ConePrimitiveType.BOOLEAN, caller.coneTypeOrNull)
    }

    /** 解糖 operator 的失败属于原调用，普通函数及函数值仍保留真实返回类型产品。 */
    @Test
    fun aToEOperatorInvokeFailuresKeepTheOriginalCallDiagnosticOwner() {
        val text =
            """
            class Handler {
                public operator func ()(value: Int64): Int64 { value }
                public operator func ()(value: Bool): Bool { value }
            }
            class OnlyBool {
                public operator func ()(value: Bool): Bool { value }
            }
            func ordinary(): Bool { true }
            func invoke(value: Bool): Bool { value }
            func check(): Unit {
                let handler = Handler()
                let valid: Int64 = handler(1)
                let overloaded: Int64 = handler(true)
                let single = OnlyBool()
                let singleMismatch: Int64 = single(true)
                let functionValue: (Bool) -> Bool = { value: Bool => value }
                let functionMismatch: Int64 = functionValue(true)
                let directMismatch: Int64 = ordinary()
                let namedMismatch: Int64 = invoke(true)
            }
            """.trimIndent()
        val session = createTestSession()
        val file = buildFile(session, text)
        resolveToPhase(file, session, targetPhase)
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        val errors = diagnostics.diagnostics.filter { it.severity.isError }
        val rendered =
            errors.joinToString("\n") { "${it.factoryName}: ${it.renderMessage()} at ${it.firstRange}" }
        assertEquals(6, errors.size, rendered)
        assertEquals(2, errors.count { it.factoryName.endsWith("NO_MATCHING_OPERATOR_INVOKE") }, rendered)
        assertEquals(1, errors.count { it.factoryName.endsWith("CANNOT_CONVERT_LITERAL") }, rendered)
        assertEquals(3, errors.count { it.factoryName.endsWith("TYPE_MISMATCH") }, rendered)

        val calls = mutableListOf<CfirFunctionCall>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirFunctionCall) calls += element
                    element.acceptChildren(this)
                }
            },
        )
        for (sourceText in listOf("functionValue(true)", "ordinary()", "invoke(true)")) {
            val call = calls.single { it.source?.text?.toString() == sourceText }
            assertInstanceOf(CfirResolvedNamedReference::class.java, call.calleeReference)
            assertEquals(ConePrimitiveType.BOOLEAN, call.coneTypeOrNull)
        }
        val overloaded = calls.single { it.source?.text?.toString() == "handler(true)" }
        val diagnostic =
            assertInstanceOf(
                org.cangnova.cangjie.cfir.diagnostic.ConeInapplicableCandidateError::class.java,
                (overloaded.calleeReference as org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder).diagnostic,
            )
        val candidate = diagnostic.candidate
        assertEquals(
            ConePrimitiveType.INT64,
            candidate.argumentMapping.values
                .single()
                .returnTypeRef.coneTypeOrNull,
        )
        assertTrue(candidate.diagnostics.any { it is org.cangnova.cangjie.cfir.diagnostic.ArgumentTypeMismatch })
    }

    /** cjc 的异型 overload 必须有机会接收 native 窄整数试算中越界的 literal。 */
    @Test
    fun aToEUserOverloadsSurviveFailedNativeLiteralTrials() {
        val text =
            """
            extend Int8 {
                operator func +(value: Int64): Int8 {
                    return this
                }
            }
            main() {
                var a: Int8 = 1
                let b = a + 128
                0
            }
            """.trimIndent()
        val session = createTestSession()
        val file = buildFile(session, text)
        resolveToPhase(file, session, targetPhase)
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        assertTrue(diagnostics.diagnostics.none { it.severity.isError }, diagnostics.diagnostics.joinToString { it.renderMessage() })
        val calls = mutableListOf<CfirFunctionCall>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirFunctionCall) calls += element
                    element.acceptChildren(this)
                }
            },
        )
        val call =
            calls.single {
                val symbol =
                    (it.calleeReference as? CfirResolvedNamedReference)
                        ?.resolvedSymbol as? org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol<*>
                symbol?.name == OperatorNameConventions.PLUS
            }
        val target = (call.calleeReference as CfirResolvedNamedReference).resolvedSymbol
        val function = assertInstanceOf(CfirNamedFunction::class.java, target.cfir)
        assertEquals(
            ConePrimitiveType.INT64,
            function.valueParameters
                .single()
                .returnTypeRef.coneTypeOrNull,
        )
        assertEquals(
            ConePrimitiveType.INT64,
            call.argumentList.arguments
                .single()
                .coneTypeOrNull,
        )
        assertEquals(ConePrimitiveType.INT8, call.coneTypeOrNull)
    }

    /** 原初始化器拥有整体类型不匹配，派生 getter 与 spawn task 保留自然结果类型。 */
    @Test
    fun aToERootMismatchesKeepTheirActualExpressionProducts() {
        val text =
            """
            var values: Array<Int64> = [1, 5]
            var value: Int32 = values[0]
            var asyncValue: Int64 = spawn {}
            """.trimIndent()
        val session = createTestSession()
        val file = buildFile(session, text)
        val subscripts = mutableListOf<org.cangnova.cangjie.cfir.expressions.CfirSubscriptExpression>()
        val spawns = mutableListOf<CfirSpawnExpression>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is org.cangnova.cangjie.cfir.expressions.CfirSubscriptExpression) subscripts += element
                    if (element is CfirSpawnExpression) spawns += element
                    element.acceptChildren(this)
                }
            },
        )
        resolveToPhase(file, session, targetPhase)
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        val errors = diagnostics.diagnostics.filter { it.severity.isError }
        val variables = file.declarations.filterIsInstance<org.cangnova.cangjie.cfir.declarations.CfirVariable>()
        val products =
            variables.joinToString("\n") { variable ->
                val initializer = variable.initializer
                val diagnostic = (initializer?.coneTypeOrNull as? ConeErrorType)?.diagnostic
                val candidate =
                    (diagnostic as? org.cangnova.cangjie.cfir.diagnostic.ConeInapplicableCandidateError)
                        ?.candidate
                val ambiguity =
                    (diagnostic as? org.cangnova.cangjie.cfir.diagnostic.ConeAmbiguityError)
                        ?.candidatesWithErrors
                        ?.keys
                        ?.filterIsInstance<org.cangnova.cangjie.cfir.semantics.AbstractCallCandidate<*>>()
                        ?.joinToString { alternative ->
                            val parameters = alternative.argumentMapping.values.map { it.returnTypeRef.coneTypeOrNull }
                            "${alternative.symbol}: parameters=$parameters, " +
                                "diagnostics=${alternative.diagnostics.map { it::class.simpleName }}, errors=${alternative.errors}"
                        }
                "${variable.symbol.name}: initializer=${initializer?.coneTypeOrNull}, diagnostic=$diagnostic, " +
                    "symbol=${candidate?.symbol}, diagnostics=${candidate?.diagnostics}, errors=${candidate?.errors}, " +
                    "parameters=${candidate?.argumentMapping?.values?.map { it.returnTypeRef.coneTypeOrNull }}, ambiguity=$ambiguity"
            }
        assertEquals(
            listOf("CFIR_TYPE_MISMATCH", "CFIR_TYPE_MISMATCH"),
            errors.map { it.factoryName },
            errors.joinToString { it.renderMessage() } + "\n" + products,
        )
        val subscript = subscripts.single()
        assertEquals(ConePrimitiveType.INT64, subscript.coneTypeOrNull)
        val getter = checkNotNull(subscript.resolvedGetCall)
        assertInstanceOf(CfirResolvedNamedReference::class.java, getter.calleeReference)
        assertEquals(ConePrimitiveType.INT64, getter.coneTypeOrNull)
        val spawn = spawns.single()
        assertEquals(org.cangnova.cangjie.cfir.types.StdlibClassIds.Future, spawn.coneTypeOrNull?.classId)
        assertEquals(ConePrimitiveType.UNIT, spawn.task.anonymousFunction.returnTypeRef.coneTypeOrNull)
    }

    /** 构造器源码实参只应用一次；同一真实外层 T 不会被 owner 映射再次替换成 String。 */
    @Test
    fun aToEConstructorArgumentsKeepTheRealOuterTypeParameter() {
        val session = createTestSession()
        val text =
            File("cfir/analysis-tests/testData/llt/call/call_inference_05.cj")
                .readText(Charsets.UTF_8)
                .replace("\r\n", "\n")
        val file = buildFile(session, text)
        resolveToPhase(file, session, targetPhase)
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        assertTrue(diagnostics.diagnostics.none { it.severity.isError }, diagnostics.diagnostics.joinToString { it.renderMessage() })
        val owner = file.declarations.filterIsInstance<org.cangnova.cangjie.cfir.declarations.CfirClass>().single()
        val outerParameter = owner.typeParameters.first().symbol
        val member = owner.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "test" }
        val constructorCalls = mutableListOf<CfirFunctionCall>()
        member.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirFunctionCall &&
                        (element.calleeReference as? CfirResolvedNamedReference)?.resolvedSymbol is
                            org.cangnova.cangjie.cfir.symbols.CfirConstructorSymbol
                    ) {
                        constructorCalls += element
                    }
                    element.acceptChildren(this)
                }
            },
        )
        assertEquals(2, constructorCalls.size)
        for (call in constructorCalls) {
            val result = checkNotNull(call.coneTypeOrNull)
            val parameter =
                assertInstanceOf(
                    org.cangnova.cangjie.cfir.symbols.ConeTypeParameterType::class.java,
                    result.typeArguments[1].type,
                )
            assertSame(outerParameter, parameter.lookupTag.typeParameterSymbol)
        }
    }

    /** 泛型子接口覆盖默认实现后，extend 消费一份真实函数表，不凭复制参数身份制造实现义务。 */
    @Test
    fun genericInterfaceDefaultsRetainTheirActualImplementationProducts() {
        val session = createTestSession()
        val text =
            File("cfir/analysis-tests/testData/llt/Extend/generic_param_decl_call_in_member_func/generics_00051.cj")
                .readText(Charsets.UTF_8)
                .replace(Regex("<![^>]*!>|<!>"), "")
        val file = buildFile(session, text)
        resolveToPhase(file, session, targetPhase)
        val extend = file.declarations.filterIsInstance<org.cangnova.cangjie.cfir.declarations.CfirExtend>().single()
        val childInterface =
            file.declarations
                .filterIsInstance<org.cangnova.cangjie.cfir.declarations.CfirInterface>()
                .single { it.name.asString() == "A2" }
        val declarationType = childInterface.symbol.constructType(childInterface.typeParameters.map { it.symbol.constructType() })
        val actualType =
            childInterface.symbol.constructType(
                listOf(
                    extend.typeParameters
                        .single()
                        .symbol
                        .constructType(),
                ),
            )
        val nominalScope =
            session.cangjieScopeProvider.getUseSiteMemberScope(
                classSymbol = childInterface.symbol,
                useSiteSession = session,
                scopeSession = ScopeSession(),
                ownerType = actualType,
                inheritanceProvenanceOwnerType = declarationType,
                dispatchReceiverType = actualType,
                scopeKind = CfirClassMemberScopeKind.DECLARATION_SITE,
                memberRequiredPhase = CfirResolvePhase.IMPLICIT_TYPES,
                scopeOwner = org.cangnova.cangjie.cfir.scopes.CfirMemberScopeOwner.DeclarationOnlyInstantiation,
                memberScopeView = org.cangnova.cangjie.cfir.scopes.impl.CfirCjmpMemberScopeView.CJMP_INSTANTIATION,
            )
        for (name in listOf("test", "static_test", "static_generic_test")) {
            val table = nominalScope.publishedFunctionMemberTable(Name.identifier(name))
            assertEquals(
                1,
                table.members.size,
                table.members.joinToString("\n") {
                    "${it.declaration} parameters=${it.parameterTypes} struct=${it.structType} " +
                        "default=${it.isDefault} needsImplementation=${it.shouldBeImplemented}"
                },
            )
        }
        val input = checkNotNull(session.cangjieScopeProvider.getDeclarationInheritanceInput(extend, session, ScopeSession()))

        fun describe(member: org.cangnova.cangjie.cfir.scopes.CfirMappedInheritedMember): String =
            "${member.name} kind=${member.kind} parameters=${member.parameterTypes} return=${member.returnType} " +
                "owner=${member.logicalOwner?.symbol} physical=${member.physicalOwner?.symbol} struct=${member.structType} " +
                "default=${member.flags.isDefault} abstract=${member.flags.isAbstract} needsImplementation=${member.shouldBeImplemented}"
        val products =
            "requirements:\n" + input.interfaceRequirements.joinToString("\n", transform = ::describe) +
                "\nimplementations:\n" + input.visibleImplementations.joinToString("\n", transform = ::describe) +
                "\nfinal:\n" + input.finalMembers.joinToString("\n", transform = ::describe)
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        assertTrue(
            diagnostics.diagnostics.none { it.severity.isError },
            diagnostics.diagnostics.joinToString { it.renderMessage() } + "\n" + products,
        )
        val functions = input.finalMembers.filter { it.kind == org.cangnova.cangjie.cfir.scopes.CfirInheritanceMemberKind.FUNCTION }
        assertTrue(functions.none { it.shouldBeImplemented }, products)
        assertTrue(functions.groupBy { it.name }.values.all { it.size == 1 }, products)
    }

    @BeforeEach
    fun setUpFixture() = setUp()

    @AfterEach
    fun tearDownFixture() = tearDown()

    /** 同一计算事务完成循环签名；BODY 只消费已发布结果，不重新推断为成功 Unit。 */
    @Test
    fun recursiveSignatureRetainsItsPublishedIdentityAcrossBodyResolve() {
        val text =
            File("cfir/analysis-tests/testData/llt/function/nest_function_use_01.cj")
                .readText(Charsets.UTF_8)
                .replace("\r\n", "\n")
                .replace(Regex("<![^>]*>"), "")
        val session = createTestSession()
        val file = buildFile(session, text)
        resolveToPhase(file, session, CfirResolvePhase.IMPLICIT_TYPES)
        val function = file.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "foo" }
        val signature = assertInstanceOf(CfirErrorTypeRef::class.java, function.returnTypeRef)
        resolveToPhase(file, session, targetPhase, fromPhase = CfirResolvePhase.IMPLICIT_TYPES)
        val completedSignature = assertInstanceOf(CfirErrorTypeRef::class.java, function.returnTypeRef)
        assertSame(signature.diagnostic, completedSignature.diagnostic)
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        assertEquals(1, diagnostics.diagnostics.count { it.factoryName == "CFIR_UNABLE_TO_INFER_RETURN_TYPE" })
    }

    /** 独立定义的无信息形参必须在本次完整计算结束时发布失败，后续字段近似不能改变定义点结论。 */
    @Test
    fun omittedLambdaParametersPublishTheirDefinitionOutcome() {
        val text =
            File("cfir/analysis-tests/testData/llt/type_infer/lambda_param_10.cj")
                .readText(Charsets.UTF_8)
                .replace("\r\n", "\n")
                .replace(Regex("<![^>]*>"), "")
        val session = createTestSession()
        val file = buildFile(session, text)
        val functions = mutableListOf<CfirAnonymousFunction>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirAnonymousFunction) functions += element
                    element.acceptChildren(this)
                }
            },
        )
        assertEquals(37, functions.size)
        val rawProducts =
            functions.joinToString("\n") { function ->
                val source = checkNotNull(function.source)
                "${text.substring(source.startOffset, source.endOffset)}: parameters=${function.valueParameters.size}, " +
                    "lambda=${function.isLambda}, explicit=${function.hasExplicitParameterList}"
            }
        assertTrue(
            functions.all { function ->
                function.valueParameters.firstOrNull()?.hasOmittedLambdaParameterType() == true
            },
            rawProducts,
        )
        resolveToPhase(file, session, targetPhase)
        val products =
            functions.joinToString("\n") { function ->
                "parameter=${function.valueParameters.firstOrNull()?.returnTypeRef}, body=${function.body?.coneTypeOrNull}, " +
                    "definition=${function.lambdaParameterInferenceFailedAtDefinition}, mapping=${function.isInsideFailedArgumentMapping}"
            }
        assertEquals(37, functions.count { it.lambdaParameterInferenceFailedAtDefinition == true }, products)
    }

    /** 幂运算的三组合法签名构成关系约束，两个独立未知输入不能凭数值偏好任选一个解。 */
    @Test
    fun exponentiationInfersOnlyUniquelyConstrainedLambdaInputs() {
        val session = createTestSession()
        val file =
            buildFile(
                session,
                """
                let unknown = { a, b => a ** b }
                let same = { x => x ** x }
                let literal = { x => x ** 10 }
                main() { 0 }
                """.trimIndent(),
            )
        resolveToPhase(file, session, targetPhase)
        val functions = mutableListOf<CfirAnonymousFunction>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirAnonymousFunction) functions += element
                    element.acceptChildren(this)
                }
            },
        )
        assertEquals(3, functions.size)
        assertEquals(true, functions.first().lambdaParameterInferenceFailedAtDefinition)
        val unknownType = assertInstanceOf(ConeFunctionType::class.java, functions.first().typeRef.coneTypeOrNull)
        assertTrue(unknownType.parameterTypes.all { it is ConeErrorType }, unknownType.toString())
        functions.drop(1).forEach { function ->
            assertTrue(function.lambdaParameterInferenceFailedAtDefinition != true)
            assertEquals(
                ConePrimitiveType(PrimitiveTypeKind.FLOAT64),
                function.valueParameters
                    .single()
                    .returnTypeRef.coneTypeOrNull,
            )
            assertEquals(ConePrimitiveType(PrimitiveTypeKind.FLOAT64), function.returnTypeRef.coneTypeOrNull)
        }
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        assertEquals(
            listOf("CFIR_LAMBDA_MUST_HAVE_TYPE_ANNOTATION"),
            diagnostics.diagnostics.filter { it.severity.isError }.map { it.factoryName },
            diagnostics.diagnostics.joinToString { it.renderMessage() },
        )
    }

    /** 名称发现先确定唯一 nominal owner，重查后再按真实实参执行同 owner 的最具体重载选择。 */
    @Test
    fun inferredReceiverOwnerRetainsItsOrdinaryOverloadSelection() {
        val session = createTestSession()
        val file =
            buildFile(
                session,
                """
                open class Base {}
                class Derived <: Base {}
                class Owner {
                    func select(value: Base): Int64 { 1 }
                    func select(value: Derived): Int64 { 2 }
                }
                let f = { owner, value: Derived => owner.select(value) }
                main() { 0 }
                """.trimIndent(),
            )
        resolveToPhase(file, session, targetPhase)
        val functions = mutableListOf<CfirAnonymousFunction>()
        val calls = mutableListOf<CfirFunctionCall>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirAnonymousFunction) functions += element
                    if (element is CfirFunctionCall) calls += element
                    element.acceptChildren(this)
                }
            },
        )
        val function = functions.single()
        assertEquals(
            "Owner",
            function.valueParameters
                .first()
                .returnTypeRef.coneTypeOrNull
                ?.classId
                ?.shortClassName
                ?.asString(),
        )
        assertEquals(ConePrimitiveType.INT64, function.returnTypeRef.coneTypeOrNull)
        val owner =
            file.declarations.filterIsInstance<org.cangnova.cangjie.cfir.declarations.CfirClass>().single {
                it.name.asString() == "Owner"
            }
        val selected =
            owner.declarations.filterIsInstance<CfirNamedFunction>().single {
                it.valueParameters
                    .single()
                    .returnTypeRef.coneTypeOrNull
                    ?.classId
                    ?.shortClassName
                    ?.asString() == "Derived"
            }
        val call = calls.single { (it.calleeReference as? CfirResolvedNamedReference)?.name?.asString() == "select" }
        val symbol =
            assertInstanceOf(
                CfirNamedFunctionSymbol::class.java,
                (call.calleeReference as CfirResolvedNamedReference).resolvedSymbol,
            )
        assertSame(selected.symbol, symbol.unwrapSubstitutionOverrides())
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        assertTrue(
            diagnostics.diagnostics.none { it.severity.isError },
            diagnostics.diagnostics.joinToString { it.renderMessage() },
        )
    }

    /** 参数形状失败不撤销真实调用位置与源码变量目标的正文返回类型义务。 */
    @Test
    fun lambdaShapeFailuresRetainTheirDynamicBodyReturnTargets() {
        val cases =
            listOf(
                "lambda/lambda16.cj" to 1,
                "solveTypeArgs/lambda_parameter_order.cj" to 2,
            )
        for ((path, tailCount) in cases) {
            val text =
                File("cfir/analysis-tests/testData/llt/$path")
                    .readText(Charsets.UTF_8)
                    .replace("\r\n", "\n")
                    .replace(Regex("<![^>]*>"), "")
            val session = createTestSession()
            val file = buildFile(session, text)
            resolveToPhase(file, session, targetPhase)
            val diagnostics = DiagnosticsCollectorImpl()
            session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
            val tailErrors =
                diagnostics.diagnostics.filter { diagnostic ->
                    diagnostic.factoryName == "CFIR_TYPE_MISMATCH" &&
                        diagnostic.firstRange.let { text.substring(it.startOffset, it.endOffset) } == "()"
                }
            assertEquals(tailCount, tailErrors.size, diagnostics.diagnostics.joinToString { it.renderMessage() })
        }
    }

    /** 首遍未解出全部参数时保留原正文，不能用局部解重查并派生 coalescing 错误。 */
    @Test
    fun incompleteLambdaInputsRetainTheirFirstAnalysisOutcome() {
        val session = createTestSession()
        val file = buildFile(session, "main() { let f = { a, b => a + (a ?? 0) }; 0 }")
        resolveToPhase(file, session, targetPhase)
        val functions = mutableListOf<CfirAnonymousFunction>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirAnonymousFunction) functions += element
                    element.acceptChildren(this)
                }
            },
        )
        val function = functions.single()
        assertEquals(true, function.lambdaParameterInferenceFailedAtDefinition)
        val completedShape = assertInstanceOf(ConeFunctionType::class.java, function.matchingParameterFunctionType)
        assertTrue(completedShape.parameterTypes.all { it is ConeErrorType }, completedShape.toString())
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        assertEquals(
            listOf("CFIR_LAMBDA_MUST_HAVE_TYPE_ANNOTATION"),
            diagnostics.diagnostics.filter { it.severity.isError }.map { it.factoryName },
            diagnostics.diagnostics.joinToString { it.renderMessage() },
        )
    }

    /** Coalescing 的 RHS 为 fresh payload 提供真实约束，显式窄整数目标与错误 RHS 分别保留。 */
    @Test
    fun coalescingLambdaInfersItsPayloadFromTheActualRightOperand() {
        val session = createTestSession()
        val text =
            """
            let inferred = { value => value ?? 0 }
            let narrow: (Option<Int8>) -> Int8 = { value => value ?? 1 }
            let invalid: (Option<Int8>) -> Int8 = { value => value ?? true }
            main() { 0 }
            """.trimIndent()
        val file = buildFile(session, text)
        val functions = mutableListOf<CfirAnonymousFunction>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirAnonymousFunction) functions += element
                    element.acceptChildren(this)
                }
            },
        )
        resolveToPhase(file, session, targetPhase)
        assertEquals(3, functions.size)
        assertEquals(ConePrimitiveType.INT64, functions[0].returnTypeRef.coneTypeOrNull)
        assertEquals(
            ConePrimitiveType.INT64,
            functions[0]
                .valueParameters
                .single()
                .returnTypeRef
                .coneTypeOrNull
                ?.typeArguments
                ?.single()
                ?.type,
        )
        assertEquals(ConePrimitiveType.INT8, functions[1].returnTypeRef.coneTypeOrNull)
        assertEquals(
            ConePrimitiveType.INT8,
            functions[1]
                .valueParameters
                .single()
                .returnTypeRef
                .coneTypeOrNull
                ?.typeArguments
                ?.single()
                ?.type,
        )
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        val errors = diagnostics.diagnostics.filter { it.severity.isError }
        assertEquals(1, errors.size, diagnostics.diagnostics.joinToString { it.renderMessage() })
        assertEquals("CFIR_CANNOT_CONVERT_LITERAL", errors.single().factoryName)
        assertEquals("true", errors.single().firstRange.let { text.substring(it.startOffset, it.endOffset) })
    }

    /** 重查后的嵌套闭包由原根 atom 的新返回集合完成，类型与可变捕获义务分别保留。 */
    @Test
    fun nestedClosureReturnsRetainTheirOriginalCompletionOwner() {
        for ((binding, expectedErrors) in listOf("let" to emptyList(), "var" to listOf("CFIR_USE_FUNC_CAPTURE_VAR_ALONE"))) {
            val session = createTestSession()
            val file =
                buildFile(
                    session,
                    """
                    main() {
                        { x: Int64, y: Int64 =>
                            $binding a = x + y
                            { => 2 * a }
                        }
                        0
                    }
                    """.trimIndent(),
                )
            val expressions = mutableListOf<CfirAnonymousFunctionExpression>()
            file.accept(
                object : CfirVisitorVoid() {
                    override fun visitElement(element: CfirElement) {
                        if (element is CfirAnonymousFunctionExpression) expressions += element
                        element.acceptChildren(this)
                    }
                },
            )
            val outerExpression = expressions[0]
            val innerExpression = expressions[1]
            resolveToPhase(file, session, targetPhase)
            val diagnostics = DiagnosticsCollectorImpl()
            session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
            assertEquals(
                expectedErrors,
                diagnostics.diagnostics.filter { it.severity.isError }.map { it.factoryName },
                diagnostics.diagnostics.joinToString { it.renderMessage() },
            )
            val outer = outerExpression.anonymousFunction
            val inner = innerExpression.anonymousFunction
            assertEquals(ConePrimitiveType.INT64, inner.returnTypeRef.coneTypeOrNull)
            val returnedType = assertInstanceOf(ConeFunctionType::class.java, outer.returnTypeRef.coneTypeOrNull)
            assertTrue(returnedType.parameterTypes.isEmpty())
            assertEquals(ConePrimitiveType.INT64, returnedType.returnType)
            assertEquals(outer.typeRef.coneTypeOrNull, outer.matchingParameterFunctionType)
            assertSame(outer, outer.controlFlowGraphReference?.controlFlowGraph?.declaration)
            assertSame(inner, inner.controlFlowGraphReference?.controlFlowGraph?.declaration)
            val returned = assertInstanceOf(CfirReturnExpression::class.java, outer.body?.statements?.last())
            assertSame(outer, returned.target.labeledElement)
            assertSame(innerExpression, returned.result)
        }
    }

    @Test
    fun libraryLockIdentityPreservesPositiveAndNegativeMonitorChecks() {
        val session = createTestSession()
        val text =
            """
            import std.sync.*
            main() {
                let mutex = Mutex()
                let reentrant = ReentrantMutex()
                synchronized(mutex) { 1 }
                synchronized(reentrant) { 2 }
                synchronized(false) { 3 }
                0
            }
            """.trimIndent()
        val file = buildFile(session, text)
        resolveToPhase(file, session, targetPhase)
        val lock = checkNotNull(session.symbolProvider.getClassLikeSymbolByClassId(ClassId(FqName("std.sync"), Name.identifier("Lock"))))
        for (name in listOf("Mutex", "ReentrantMutex")) {
            val classId = ClassId(FqName("std.sync"), Name.identifier(name))
            val symbol = checkNotNull(session.symbolProvider.getClassLikeSymbolByClassId(classId))
            assertTrue(AbstractTypeChecker.isSubtypeOf(session.typeContext, symbol.constructType(), lock.constructType()), name)
        }
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        val mismatch = diagnostics.diagnostics.filter { it.factoryName == "CFIR_TYPE_MISMATCH" }
        assertEquals(1, mismatch.size)
        val range = mismatch.single().firstRange
        assertEquals("false", text.substring(range.startOffset, range.endOffset))
    }

    @Test
    fun rangeLiteralAdoptsInformativeEndpointWithoutRepeatedEvaluation() {
        val session = createTestSession()
        val text = "func probe(n: Int8) { let first = 0..=n; let second = n..=1; 0 }\nmain() {}"
        val file = buildFile(session, text)
        resolveToPhase(file, session, targetPhase)
        val ranges = mutableListOf<CfirRangeExpression>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirRangeExpression) ranges += element
                    element.acceptChildren(this)
                }
            },
        )
        assertEquals(2, ranges.size)
        for (range in ranges) {
            assertEquals(ConePrimitiveType.INT8, range.start.coneTypeOrNull)
            assertEquals(ConePrimitiveType.INT8, range.end.coneTypeOrNull)
        }
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        assertTrue(diagnostics.diagnostics.none { it.factoryName == "CFIR_TYPE_MISMATCH" })
    }

    @Test
    fun literalMemberReceiverUsesSelectedExtensionOwner() {
        for (name in listOf("Int8", "Int16", "Int32", "Int64")) {
            val session = createTestSession()
            val file = buildFile(session, "extend $name { func member(): Int64 { 1 } }\nmain() { let result = 1.member(); result }")
            resolveToPhase(file, session, targetPhase)
            val calls = mutableListOf<CfirFunctionCall>()
            file.accept(
                object : CfirVisitorVoid() {
                    override fun visitElement(element: CfirElement) {
                        if (element is CfirFunctionCall) calls += element
                        element.acceptChildren(this)
                    }
                },
            )
            val call = calls.single { (it.calleeReference as? CfirResolvedNamedReference)?.name?.asString() == "member" }
            val receiver = assertInstanceOf(CfirLiteralExpression::class.java, call.explicitReceiver)
            val expected = ConePrimitiveType(PrimitiveTypeKind.entries.single { it.typeName == name })
            assertEquals(expected, receiver.coneTypeOrNull)
        }
    }

    /** 入口函数和构造器有独立名称角色；普通同名变量仍必须经过正常重声明检查。 */
    @Test
    fun entryAndConstructorNamespacesDoNotDependOnDeclarationOrder() {
        val variable = "var `main` = 1"
        val entry = "main() { A().`init` - `main` }"
        for (declarations in listOf("$variable\n$entry", "$entry\n$variable")) {
            val session = createTestSession()
            val file = buildFile(session, "class A { var `init` = 1 }\n$declarations")
            resolveToPhase(file, session, targetPhase)
            val diagnostics = DiagnosticsCollectorImpl()
            session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Platform)
            assertTrue(diagnostics.diagnostics.none { it.factoryName == "CFIR_REDECLARATION" })
        }
        val session = createTestSession()
        val file = buildFile(session, "var ordinary = 1\nvar ordinary = 2\nmain() {}")
        resolveToPhase(file, session, targetPhase)
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Platform)
        assertEquals(1, diagnostics.diagnostics.count { it.factoryName == "CFIR_REDECLARATION" })
    }

    /** 选中的默认实现沿 I<String> 扫描真实正文，不能借用另一条 I<Int64> 的实现。 */
    @Test
    fun staticDefaultImplementationPreservesItsSelectedParentPath() {
        val text =
            File("cfir/analysis-tests/testData/llt/interface/interface_default_impl/interface_static_impl_with_generic03.cj")
                .readText(Charsets.UTF_8)
                .replace("\r\n", "\n")
                .replace(Regex("<![^>]*>"), "")
        val session = createTestSession()
        val file = buildFile(session, text)
        resolveToPhase(file, session, targetPhase)
        val calls = mutableListOf<CfirFunctionCall>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirFunctionCall) calls += element
                    element.acceptChildren(this)
                }
            },
        )
        val reference =
            calls
                .mapNotNull { it.calleeReference as? CfirResolvedAppliedCallableReference }
                .single { it.name.asString() == "f2" }
        val parent = assertInstanceOf(CfirReferenceParentType.Instantiated::class.java, reference.matchedParentType).type
        assertEquals("I", parent.classId?.shortClassName?.asString())
        val argumentType = parent.typeArguments.single().type
        assertEquals("String", argumentType.classId?.shortClassName?.asString())
        val selected = reference.resolvedSymbol as CfirNamedFunctionSymbol
        assertTrue(selected.unwrapSubstitutionOverrides().cfir.body != null)
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Platform)
        assertEquals(1, diagnostics.diagnostics.count { it.factoryName == "CFIR_INTERFACE_CALL_WITH_UNIMPLEMENTED_CALL" })
    }

    /** 后置常量检查必须看见 Platform 语义错误；合法文件的同一后置产品仍照常运行。 */
    @Test
    fun postSemaDiagnosticsWaitForTheCompleteSemanticCollection() {
        val positiveSession = createTestSession()
        val positive = buildFile(positiveSession, "main() { var selector = true; match (selector) { case true => 1; case false => 2 } }")
        resolveToPhase(positive, positiveSession, targetPhase)
        val positiveDiagnostics = DiagnosticsCollectorImpl()
        positiveSession.runCheckers(
            ScopeSession(),
            listOf(positive),
            positiveDiagnostics,
            MppCheckerKind.Common,
            includePostSemaDiagnostics = false,
        )
        assertTrue(positiveDiagnostics.diagnostics.none { it.factoryName == "CFIR_UNREACHABLE_PATTERN" })
        positiveSession.runCheckers(ScopeSession(), listOf(positive), positiveDiagnostics, MppCheckerKind.Platform)
        assertEquals(1, positiveDiagnostics.diagnostics.count { it.factoryName == "CFIR_UNREACHABLE_PATTERN" })

        val negativeText =
            File("cfir/analysis-tests/testData/llt/interface/interface_default_impl/interface_static_impl_with_generic13.cj")
                .readText(Charsets.UTF_8)
                .replace("\r\n", "\n")
                .replace(Regex("<![^>]*>"), "")
        val negativeSession = createTestSession()
        val negative = buildFile(negativeSession, negativeText)
        resolveToPhase(negative, negativeSession, targetPhase)
        val negativeDiagnostics = DiagnosticsCollectorImpl()
        negativeSession.runCheckers(
            ScopeSession(),
            listOf(negative),
            negativeDiagnostics,
            MppCheckerKind.Common,
            includePostSemaDiagnostics = false,
        )
        negativeSession.runCheckers(ScopeSession(), listOf(negative), negativeDiagnostics, MppCheckerKind.Platform)
        assertEquals(1, negativeDiagnostics.diagnostics.count { it.factoryName == "CFIR_CANNOT_INSTANTIATED_BY_INCOMPLETE_TYPE" })
        assertTrue(negativeDiagnostics.diagnostics.none { it.factoryName == "CFIR_UNREACHABLE_PATTERN" })

        val commonFailureSession = createTestSession()
        val commonFailure =
            buildFile(
                commonFailureSession,
                "main() { let bad: Missing = 1; var selector = true; match (selector) { case true => 1; case false => 2 } }",
            )
        resolveToPhase(commonFailure, commonFailureSession, targetPhase)
        val commonFailureDiagnostics = DiagnosticsCollectorImpl()
        commonFailureSession.runCheckers(
            ScopeSession(),
            listOf(commonFailure),
            commonFailureDiagnostics,
            MppCheckerKind.Common,
            includePostSemaDiagnostics = false,
        )
        assertTrue(commonFailureDiagnostics.hasErrors)
        commonFailureSession.runCheckers(ScopeSession(), listOf(commonFailure), commonFailureDiagnostics, MppCheckerKind.Platform)
        assertTrue(commonFailureDiagnostics.diagnostics.none { it.factoryName == "CFIR_UNREACHABLE_PATTERN" })
    }

    /** 失败运算消费真实 SDK 的普通 extend owner；checker 只读取端点类型与结构化错误。 */
    @OptIn(org.cangnova.cangjie.cfir.CfirImplementationDetail::class)
    @Test
    fun failedNumericOperatorPreservesDiscoveredOwnerAndEndpointFailures() {
        for (operator in listOf("%", "/")) {
            val text =
                """
                main() {
                    let first = 9223372036854775808 $operator 0
                    let second = 9223372036854775808 $operator 9223372036854775808
                    let third = -9223372036854775808 $operator 9223372036854775808
                    let fourth = 9223372036854775808 $operator 1u64
                    0
                }
                """.trimIndent()
            val session = createTestSession()
            val file = buildFile(session, text)
            val ordinaryMembers =
                session.extendProvider
                    .getExtendsForBuiltinType(PrimitiveTypeKind.UINT64)
                    .flatMap { extend ->
                        extend.declarations
                            .filterIsInstance<CfirNamedFunction>()
                            .filter {
                                it.builtinOperatorSignature == null &&
                                    it.name == if (operator == "%") OperatorNameConventions.REM else OperatorNameConventions.DIV
                            }.map { member ->
                                "${extend.extendedTypeRef.coneTypeOrNull}: ${member.name}, " +
                                    "visibility=${member.status.visibility}, static=${member.status.isStatic}, " +
                                    "origin=${member.origin}, module=${member.moduleData.name}, " +
                                    "parameters=${member.valueParameters.map { it.returnTypeRef.coneTypeOrNull }}, " +
                                    "signature=${member.builtinOperatorSignature}, added=${member.exportFacts.isCompilerAdded}, " +
                                    "implicit=${member.exportFacts.isImplicitlyAdded}, extend=${extend.symbol}"
                            }
                    }
            assertTrue(ordinaryMembers.isNotEmpty(), ordinaryMembers.joinToString())
            val scope =
                assertInstanceOf(
                    CfirPotentialDirectExtendCallableScope::class.java,
                    typeToScope(session, ScopeSession(), ConePrimitiveType.IDEAL_INT, CfirClassMemberScopeKind.USE_SITE),
                )
            val owners = linkedMapOf<org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol<*>, Any?>()
            val name = if (operator == "%") OperatorNameConventions.REM else OperatorNameConventions.DIV
            scope.processPotentialDirectExtendCallablesByName(name) { candidate ->
                val member = candidate.symbol.unwrapSubstitutionOverrides()
                if ((member.cfir as? CfirNamedFunction)?.builtinOperatorSignature == null) {
                    owners[member] =
                        candidate.provenance.sourceExtend
                            ?.extendedTypeRef
                            ?.coneTypeOrNull
                }
            }
            assertEquals(listOf(ConePrimitiveType.UINT64), owners.values.toList(), ordinaryMembers.joinToString() + owners.toString())
            resolveToPhase(file, session, targetPhase)
            val calls = mutableListOf<CfirFunctionCall>()
            file.accept(
                object : CfirVisitorVoid() {
                    override fun visitElement(element: CfirElement) {
                        if (element is CfirFunctionCall) calls += element
                        element.acceptChildren(this)
                    }
                },
            )
            val operators = calls.filter { (it.calleeReference as? org.cangnova.cangjie.cfir.references.CfirNamedReference)?.name == name }
            assertEquals(4, operators.size)
            val first = operators[0]
            val second = operators[1]
            val third = operators[2]
            val firstArgument = first.argumentList.arguments.single()
            val thirdArgument = third.argumentList.arguments.single()
            assertEquals(ConePrimitiveType.UINT64, first.explicitReceiver?.coneTypeOrNull)
            assertEquals(ConePrimitiveType.INT64, firstArgument.coneTypeOrNull)
            assertEquals(ConePrimitiveType.UINT64, second.explicitReceiver?.coneTypeOrNull)
            val rightOperand = second.argumentList.arguments.single()
            val rightError = assertInstanceOf(ConeErrorType::class.java, rightOperand.coneTypeOrNull)
            assertEquals(ConePrimitiveType.INT64, rightError.delegatedType)
            val leftError = assertInstanceOf(ConeErrorType::class.java, third.explicitReceiver?.coneTypeOrNull)
            assertEquals(ConePrimitiveType.UINT64, leftError.delegatedType)
            assertEquals(ConePrimitiveType.IDEAL_INT, thirdArgument.coneTypeOrNull)
            assertEquals(ConePrimitiveType.UINT64, operators[3].coneTypeOrNull)
            val diagnostics = DiagnosticsCollectorImpl()
            session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
            assertEquals(2, diagnostics.diagnostics.count { it.factoryName == "CFIR_LITERAL_NUMERIC_OVERFLOW" })
            assertEquals(1, diagnostics.diagnostics.count { it.factoryName == "CFIR_INVALID_BINARY_OPERATOR" })
        }
    }

    /** local 声明退出后，select 完成只改变结果类型，不丢掉原分支调用的 owner 和候选。 */
    @Test
    fun controlFlowOperandCompletesItsLocalCallInTheOriginalOwner() {
        val text =
            """
            func localGenericFlow(value: UInt8, flag: Bool) {
                match (flag) {
                    case true =>
                        func local<T>(item: T): T { item }
                        local(1)
                    case false => 2
                } + value
            }
            main() {}
            """.trimIndent()
        val session = createTestSession()
        val file = buildFile(session, text)
        resolveToPhase(file, session, targetPhase)
        val matches = mutableListOf<CfirMatchExpression>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirMatchExpression) matches += element
                    element.acceptChildren(this)
                }
            },
        )
        val match = matches.single()
        val products =
            match.branches.joinToString("\n") { branch ->
                val tail = branch.body.statements.last()
                val call = tail as? CfirFunctionCall
                val reference = call?.calleeReference as? org.cangnova.cangjie.cfir.resolve.calls.candidate.CfirNamedReferenceWithCandidate
                val candidate = reference?.candidate
                "body=${branch.body.coneTypeOrNull}, tail=$tail, type=${call?.coneTypeOrNull}, " +
                    "reference=${call?.calleeReference}, " +
                    "candidateOwner=${candidate?.callInfo?.containingDeclarations?.map { it.symbol }}, " +
                    "mode=${candidate?.callInfo?.resolutionMode}"
            }
        assertEquals(ConePrimitiveType.UINT8, match.coneTypeOrNull, products)
        assertTrue(match.branches.all { it.body.coneTypeOrNull == ConePrimitiveType.UINT8 }, products)
    }

    /** 原 task 在 RAW 就绑定 return，Future 目标在首次正文解析中完成 Int8/Unit，保持独立 CFG。 */
    @Test
    fun spawnTaskKeepsItsReturnOwnerAndCompletesThroughFutureArguments() {
        val text =
            """
            func acceptSmall(value: Future<Int8>): Unit {}
            func acceptUnit(value: Future<Unit>): Unit {}
            main() {
                acceptSmall(spawn { => return 1 })
                acceptUnit(spawn { => if (true) { return () }; true })
                acceptUnit(spawn { => true })
                let nested = spawn { => let child = spawn { => 2 }; return 3 }
                0
            }
            """.trimIndent()
        val session = createTestSession()
        val file = buildFile(session, text)
        val spawns = mutableListOf<CfirSpawnExpression>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirSpawnExpression) spawns += element
                    element.acceptChildren(this)
                }
            },
        )
        assertEquals(5, spawns.size)
        val originalTasks = spawns.map { it.task }
        for (spawn in spawns) {
            val task = spawn.task.anonymousFunction
            task.body?.accept(
                object : CfirVisitorVoid() {
                    override fun visitElement(element: CfirElement) {
                        element.acceptChildren(this)
                    }

                    override fun visitAnonymousFunctionExpression(anonymousFunctionExpression: CfirAnonymousFunctionExpression) = Unit

                    override fun visitReturnExpression(returnExpression: CfirReturnExpression) {
                        assertSame(task, returnExpression.target.labeledElement)
                    }
                },
            )
        }
        resolveToPhase(file, session, targetPhase)
        spawns.zip(originalTasks).forEach { (spawn, original) ->
            assertSame(original, spawn.task)
            val task = spawn.task.anonymousFunction
            assertSame(task.body, spawn.body)
            assertSame(task, task.controlFlowGraphReference?.controlFlowGraph?.declaration)
            assertInstanceOf(ConeFunctionType::class.java, task.typeRef.coneTypeOrNull)
        }
        val smallTask = spawns[0].task.anonymousFunction
        val unitTask = spawns[1].task.anonymousFunction
        assertEquals(ConePrimitiveType.INT8, smallTask.returnTypeRef.coneTypeOrNull)
        assertEquals(ConePrimitiveType.UNIT, unitTask.returnTypeRef.coneTypeOrNull)
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        val products =
            spawns.joinToString("\n") { spawn ->
                val task = spawn.task.anonymousFunction
                "spawn=${spawn.coneTypeOrNull}, task=${task.returnTypeRef.coneTypeOrNull}, " +
                    "matching=${task.matchingParameterFunctionType}, body=${task.body?.coneTypeOrNull}, " +
                    "tail=${task.body?.statements?.lastOrNull()}"
            }
        assertTrue(
            diagnostics.diagnostics.none { it.severity.isError },
            diagnostics.diagnostics.joinToString { "${it.factoryName}: ${it.renderMessage()} at ${it.firstRange}" } + "\n" + products,
        )
    }

    /** task 是唯一拥有边；RAW 复制重绑 return，快照恢复不创建第二份任务声明。 */
    @OptIn(org.cangnova.cangjie.cfir.CfirImplementationDetail::class)
    @Test
    fun spawnTaskCopyAndSnapshotPreserveTheirOwnDeclarations() {
        val session = createTestSession()
        val file = buildFile(session, "main() { let future = spawn { => return 1 }; 0 }")
        val spawns = mutableListOf<CfirSpawnExpression>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirSpawnExpression) spawns += element
                    element.acceptChildren(this)
                }
            },
        )
        val spawn = spawns.single()
        val originalTask = spawn.task
        val context = CfirDefaultRawCopyContext(CfirRawCopyState(emptySet(), emptySet()), listOf(session.moduleData))
        val copy = DeepCopyCfirTreeWithSymbols(context).copyRoot(spawn)
        assertTrue(copy !== spawn && copy.task !== originalTask)
        val copiedFunction = copy.task.anonymousFunction
        val copiedReturn = copiedFunction.body!!.statements.single() as CfirReturnExpression
        assertSame(copiedFunction, copiedReturn.target.labeledElement)
        val snapshot = CfirResolutionSnapshot.capture(spawn)
        spawn.replaceTask(copy.task)
        snapshot.restore()
        assertSame(originalTask, spawn.task)
        assertSame(originalTask.anonymousFunction.body, spawn.body)
    }

    /** ObjC call 属性只由直接调用拥有，独立取函数值仍保留原专用诊断。 */
    @Test
    fun objcPropertyCallRetainsItsActualInvokeReceiver() {
        val session = createTestSession()
        val text =
            """
            package objc.lang
            public class ObjCBlock<F> {
                private let callback: F
                public init(value: F) { callback = value }
                public prop call: F { get() { callback } }
            }
            main() {
                let block = ObjCBlock<(Int64) -> Int64>({ value => value })
                block.call(1)
                let escaped = block.call
                0
            }
            """.trimIndent()
        val file = buildFile(session, text)
        resolveToPhase(file, session, targetPhase)
        val products = mutableListOf<String>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirQualifiedAccessExpression) {
                        val name = (element.calleeReference as? org.cangnova.cangjie.cfir.references.CfirNamedReference)?.name
                        products += "${element.javaClass.simpleName}: $name, receiver=" +
                            (element.explicitReceiver as? CfirQualifiedAccessExpression)?.calleeReference +
                            ", type=${element.coneTypeOrNull}, source=${element.source?.let {
                                text.substring(it.startOffset, it.endOffset)
                            }}"
                    }
                    element.acceptChildren(this)
                }
            },
        )
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        val illegal = diagnostics.diagnostics.filter { it.factoryName == "CFIR_OBJC_FUNC_CALL_PROPERTY_CAN_ONLY_BE_CALLED" }
        assertEquals(1, illegal.size, products.joinToString("\n"))
        val source = illegal.single().firstRange
        assertEquals("block.call", text.substring(source.startOffset, source.endOffset))
    }

    /** initializer、局部函数和默认参数分别拥有完整图，正文引用不重新归入 initializer。 */
    @Test
    fun localFunctionDefaultsKeepTheirOwnCompleteGraphs() {
        val session = createTestSession()
        val file =
            buildFile(
                session,
                "class Owner { var value = if (true) { func local(input!: Int64 = 1): Int64 { input } } }\nmain() {}",
            )
        resolveToPhase(file, session, targetPhase)
        val functions = mutableListOf<CfirNamedFunction>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirNamedFunction) functions += element
                    element.acceptChildren(this)
                }
            },
        )
        val local = functions.single { it.name.asString() == "local" }
        val functionGraph = checkNotNull(local.controlFlowGraphReference?.controlFlowGraph)
        assertEquals(functionGraph.nodeCount, functionGraph.nodes.size)
        assertSame(local, functionGraph.declaration)
        val parameter = local.valueParameters.single()
        val parameterGraph =
            checkNotNull(parameter.controlFlowGraphReference?.controlFlowGraph) {
                "phase=${parameter.resolvePhase}, default=${parameter.defaultValue}, " +
                    "helper=${parameter.ownedDefaultParameterHelper}, functionPhase=${local.resolvePhase}"
            }
        assertEquals(parameterGraph.nodeCount, parameterGraph.nodes.size)
        assertSame(parameter, parameterGraph.declaration)
    }

    /** 重声明 classifier 的错误签名仍使外层候选不适用，普通错误实参不额外制造匹配错误。 */
    @Test
    fun ambiguousClassifierSignatureRetainsItsCallApplicabilityFailure() {
        val session = createTestSession()
        val text =
            """
            class Item<T> {}
            class Item<T> {}
            func use<T>(value: Item<T>): Unit {}
            main() { use(Item<Int64>()) }
            """.trimIndent()
        val file = buildFile(session, text)
        resolveToPhase(file, session, targetPhase)
        val function = file.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "use" }
        val calls = mutableListOf<CfirFunctionCall>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirFunctionCall) calls += element
                    element.acceptChildren(this)
                }
            },
        )
        val products =
            "signature=${function.valueParameters.single().returnTypeRef.coneTypeOrNull}\n" +
                calls.joinToString("\n") { call ->
                    val ref = call.calleeReference
                    val diagnostic = (ref as? org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder)?.diagnostic
                    val candidate = (diagnostic as? org.cangnova.cangjie.cfir.diagnostic.ConeDiagnosticWithSingleCandidate)?.candidate
                    "ref=$ref, type=${call.coneTypeOrNull}, diagnostic=" +
                        diagnostic + ", candidate=${candidate?.symbol}, diagnostics=${candidate?.diagnostics}, " +
                        "kind=${candidate?.callInfo?.semanticCallKind}, site=${candidate?.callInfo?.callSite}, " +
                        "source=${call.calleeReference.source}"
                }
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        assertEquals(
            1,
            diagnostics.diagnostics.count { it.factoryName == "CFIR_NO_MATCH_FUNCTION_DECLARATION_FOR_CALL" },
            products + diagnostics.diagnostics.joinToString { "${it.factoryName}: ${it.firstRange}" },
        )
    }

    /** 已完成源码调用和理想整数的重载比较共享真实参数映射，不由外围调用重建完成结果。 */
    @Test
    fun completedIndexAndImportedConstructorKeepTheirSourceCandidates() {
        for (path in listOf(
            "cfir/analysis-tests/testData/llt/lambda/lambda_param_infer02.cj",
            "cfir/analysis-tests/testData/llt/type_infer/lambda_imported_operator_owner.cj",
        )) {
            val session = createTestSession()
            val text = File(path).readText(Charsets.UTF_8).replace("\r\n", "\n")
            val file = buildFile(session, text)
            resolveToPhase(file, session, targetPhase)
            val calls = mutableListOf<CfirFunctionCall>()
            file.accept(
                object : CfirVisitorVoid() {
                    override fun visitElement(element: CfirElement) {
                        if (element is CfirFunctionCall) calls += element
                        element.acceptChildren(this)
                    }
                },
            )
            val diagnostics = DiagnosticsCollectorImpl()
            session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
            assertTrue(
                diagnostics.diagnostics.none { it.severity.isError },
                path + "\n" + diagnostics.diagnostics.joinToString { it.renderMessage() },
            )
            val constructors =
                calls.mapNotNull { call ->
                    val reference = call.calleeReference as? CfirResolvedAppliedCallableReference ?: return@mapNotNull null
                    val symbol = reference.resolvedSymbol as? org.cangnova.cangjie.cfir.symbols.CfirConstructorSymbol
                    symbol?.cfir
                }
            val bigintConstructors =
                constructors.filter {
                    it.symbol.callableId.classId
                        ?.shortClassName
                        ?.asString() == "BigInt"
                }
            assertEquals(if (path.endsWith("lambda_imported_operator_owner.cj")) 1 else 0, bigintConstructors.size)
            bigintConstructors.forEach { constructor ->
                assertEquals(listOf(ConePrimitiveType.INT64), constructor.valueParameters.map { it.returnTypeRef.coneTypeOrNull })
            }
        }
    }

    /** Nothing 分支的待完成 return 值归外围函数，select 不夺取 nested lambda 的完成所有权。 */
    @Test
    fun terminatingBranchesKeepTheirPostponedReturnValuesInTheOuterFunction() {
        val session = createTestSession()
        val file =
            buildFile(
                session,
                """
                func identity(value: () -> Int32): () -> Int32 { value }
                let make = {
                    =>
                    let value = 1i32
                    if (true) {
                        return { => value }
                    } else {
                        return identity({ => value })
                    }
                }
                main() { make()(); 0 }
                """.trimIndent(),
            )
        resolveToPhase(file, session, targetPhase)
        val functions = mutableListOf<CfirAnonymousFunction>()
        val calls = mutableListOf<CfirFunctionCall>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirAnonymousFunctionExpression) {
                        functions += element.anonymousFunction
                    }
                    if (element is CfirFunctionCall) calls += element
                    element.acceptChildren(this)
                }
            },
        )
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        assertTrue(
            diagnostics.diagnostics.none { it.severity.isError },
            diagnostics.diagnostics.joinToString { "${it.factoryName}: ${it.renderMessage()} at ${it.firstRange}" } +
                "\n" +
                calls.joinToString("\n") { call ->
                    val diagnostic =
                        (call.calleeReference as? org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder)?.diagnostic
                    val candidate =
                        (diagnostic as? org.cangnova.cangjie.cfir.diagnostic.ConeDiagnosticWithSingleCandidate)?.candidate
                    "call=${call.calleeReference}: ${call.coneTypeOrNull}, " +
                        "errors=${candidate?.errors?.map { it::class.simpleName }}, diagnostics=${candidate?.diagnostics}"
                },
        )
        val outer = functions.first()
        assertEquals(ConeFunctionType(emptyList(), ConePrimitiveType.INT32), outer.returnTypeRef.coneTypeOrNull)
        assertEquals(ConePrimitiveType.NOTHING, outer.body?.coneTypeOrNull)
        assertInstanceOf(org.cangnova.cangjie.cfir.expressions.CfirIfExpression::class.java, outer.body?.statements?.last())
        assertTrue(functions.drop(1).all { it.returnTypeRef.coneTypeOrNull == ConePrimitiveType.INT32 })
    }

    /** 兄弟返回分支的签名不是当前 lambda 的源码目标，不能反向补齐其省略参数。 */
    @Test
    fun siblingReturnSignatureDoesNotInferAnUnannotatedLambdaParameter() {
        val session = createTestSession()
        val file =
            buildFile(
                session,
                """
                func idInt(value: (Int64) -> Int64): (Int64) -> Int64 { value }
                func make(flag: Bool) {
                    { =>
                        if (flag) {
                            return { x => x }
                        } else {
                            return idInt({ x => x })
                        }
                    }
                }
                main() { 0 }
                """.trimIndent(),
            )
        val functions = mutableListOf<CfirAnonymousFunction>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirAnonymousFunction) functions += element
                    element.acceptChildren(this)
                }
            },
        )
        resolveToPhase(file, session, targetPhase)
        val innerFunctions = functions.filter { it.valueParameters.isNotEmpty() }
        assertEquals(2, innerFunctions.size)
        assertInstanceOf(
            ConeErrorType::class.java,
            innerFunctions[0]
                .valueParameters
                .single()
                .returnTypeRef
                .coneTypeOrNull,
        )
        assertTrue(innerFunctions[1].lambdaParameterInferenceFailedAtDefinition != true)
        assertEquals(
            ConePrimitiveType.INT64,
            innerFunctions[1]
                .valueParameters
                .single()
                .returnTypeRef.coneTypeOrNull,
        )
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        assertEquals(
            listOf("CFIR_LAMBDA_MUST_HAVE_TYPE_ANNOTATION"),
            diagnostics.diagnostics.filter { it.severity.isError }.map { it.factoryName },
            diagnostics.diagnostics.joinToString { it.renderMessage() },
        )
    }

    /** Native 定义只完成自己的输入，成功时把捕获 parent 的成员约束交回，保留原声明和参数身份。 */
    @Test
    fun independentLambdaDefinitionPreservesCapturedParentConstraints() {
        val session = createTestSession()
        val file =
            buildFile(
                session,
                """
                class Textual { let payloadText = "text" }
                func requireText(value: String): String { value }
                func requireInt(value: Int64): Int64 { value }
                let outer = { owner =>
                    let inner = { value =>
                        requireText(owner.payloadText)
                        requireInt(value)
                    }
                    inner(1)
                }
                main() { outer(Textual()); 0 }
                """.trimIndent(),
            )
        val functions = mutableListOf<CfirAnonymousFunction>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirAnonymousFunction) functions += element
                    element.acceptChildren(this)
                }
            },
        )
        val parameters = functions.map { it.valueParameters.single() }
        resolveToPhase(file, session, targetPhase)
        assertEquals(2, functions.size)
        functions.zip(parameters).forEachIndexed { idx, (function, parameter) ->
            assertSame(parameter, function.valueParameters.single())
            assertTrue(
                function.lambdaParameterInferenceFailedAtDefinition != true,
                "idx=$idx param=${parameter.name}:${parameter.returnTypeRef.coneTypeOrNull} " +
                    "fnType=${function.typeRef.coneTypeOrNull} ret=${function.returnTypeRef.coneTypeOrNull} " +
                    "failedAtDef=${function.lambdaParameterInferenceFailedAtDefinition} " +
                    "all=${functions.map {
                        "${it.valueParameters.single().name}:${it.valueParameters.single().returnTypeRef.coneTypeOrNull} " +
                            "ret=${it.returnTypeRef.coneTypeOrNull} failed=${it.lambdaParameterInferenceFailedAtDefinition}"
                    }}",
            )
            assertEquals(ConePrimitiveType.INT64, function.returnTypeRef.coneTypeOrNull)
        }
        assertEquals(
            "Textual",
            parameters[0]
                .returnTypeRef
                .coneTypeOrNull
                ?.classId
                ?.shortClassName
                ?.asString(),
        )
        assertEquals(ConePrimitiveType.INT64, parameters[1].returnTypeRef.coneTypeOrNull)
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        assertTrue(
            diagnostics.diagnostics.none { it.severity.isError },
            diagnostics.diagnostics.joinToString { it.renderMessage() },
        )
    }

    /** 泛型 CType 约束保留真实上界身份；CPointer 的显式实参不重新制造另一套约束目标。 */
    @Test
    fun pointerConstructorConsumesTheDeclaredCTypeUpperBound() {
        val session = createTestSession()
        val file = buildFile(session, "func pointer<T>() where T <: CType & ToString { CPointer<T>() }\nmain() {}")
        resolveToPhase(file, session, targetPhase)
        val function = file.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "pointer" }
        val parameter = function.typeParameters.single()
        val declaration = parameter.symbol.cfir
        val type = parameter.symbol.constructType()
        val upperBounds = declaration.bounds.joinToString { it.coneTypeOrNull.toString() }
        assertTrue(
            AbstractTypeChecker.isSubtypeOf(session.typeContext, type, CfirCTypeSemantics.constraintType(session)),
            upperBounds,
        )
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        assertTrue(
            diagnostics.diagnostics.none { it.factoryName == "CFIR_GENERIC_TYPE_ARGUMENT_NOT_MATCH_CONSTRAINT" },
            diagnostics.diagnostics.joinToString { it.renderMessage() },
        )
    }

    /** spawn 复用真实 task 的闭包产品；上下文返回失败只发布完整函数值诊断。 */
    @Test
    fun spawnCapturesAndReturnMismatchBelongToTheTask() {
        for ((name, expectedDiagnostic) in listOf(
            "err_capture_var.cj" to "CFIR_USE_FUNC_CAPTURE_VAR_ALONE",
            "lambda07.cj" to "CFIR_TYPE_MISMATCH",
        )) {
            val session = createTestSession()
            val text =
                File("cfir/analysis-tests/testData/llt/lambda/$name")
                    .readText(Charsets.UTF_8)
                    .replace("\r\n", "\n")
                    .replace(Regex("<![^>]*>"), "")
            val file = buildFile(session, text)
            resolveToPhase(file, session, targetPhase)
            val diagnostics = DiagnosticsCollectorImpl()
            session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
            val errors = diagnostics.diagnostics.filter { it.severity.isError }
            assertEquals(1, errors.size, errors.joinToString { it.renderMessage() })
            val diagnostic = errors.single()
            assertEquals(expectedDiagnostic, diagnostic.factoryName)
            val range = diagnostic.firstRange
            val taskText = text.substring(range.startOffset, range.endOffset)
            assertTrue(taskText.startsWith("{") && taskText.endsWith("}"), taskText)
            if (expectedDiagnostic == "CFIR_TYPE_MISMATCH") {
                val parameters =
                    assertInstanceOf(
                        org.cangnova.cangjie.cfir.diagnostics.DiagnosticWithParameters3Marker::class.java,
                        diagnostic,
                    )
                val expected = assertInstanceOf(ConeFunctionType::class.java, parameters.a)
                val actual = assertInstanceOf(ConeFunctionType::class.java, parameters.b)
                assertEquals(emptyList<Any>(), expected.parameterTypes)
                assertEquals(ConePrimitiveType.UNIT, expected.returnType)
                assertEquals(ConePrimitiveType.BOOLEAN, actual.returnType)
            }
        }
        val session = createTestSession()
        val text = "main() { spawn { => var local = 0; let escaped = { => local }; 0 }; 0 }"
        val file = buildFile(session, text)
        resolveToPhase(file, session, targetPhase)
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        val capture = diagnostics.diagnostics.single { it.factoryName == "CFIR_USE_FUNC_CAPTURE_VAR_ALONE" }
        assertEquals("{ => local }", text.substring(capture.firstRange.startOffset, capture.firstRange.endOffset))
    }

    /** 非法可选接收者尚未进入调用帧，未分析 lambda 只保留错误类型与原语法身份。 */
    @Test
    fun invalidOptionalReceiverDoesNotWithdrawAnUnenteredCall() {
        val session = createTestSession()
        val file =
            buildFile(
                session,
                "class Box { func take(value: () -> Int64): Int64 { value() } }\n" +
                    "main() { let box = Box(); box?.take({ item => missingBody }); 0 }",
            )
        resolveToPhase(file, session, targetPhase)
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        val errors = diagnostics.diagnostics.filter { it.severity.isError }
        assertEquals(1, errors.size, errors.joinToString { it.renderMessage() })
        assertEquals("CFIR_OPTIONAL_CHAIN_NON_OPTIONAL", errors.single().factoryName)
    }

    /** 同一 collector 跨 Common/Platform 保留一次模式诊断，同时保留不同位置及不同消息的错误。 */
    @Test
    @OptIn(org.cangnova.cangjie.cfir.diagnostics.InternalDiagnosticFactoryMethod::class)
    fun semanticAndConstantPatternProofsShareTheCommittedDiagnosticIdentity() {
        val session = createTestSession()
        val file =
            buildFile(
                session,
                """
                main() {
                    let value = Some(true)
                    match (value) {
                        case _: Int64 | _: Option<Bool> => 0
                        case Some(false) => 1
                        case _ => 2
                    }
                }
                """.trimIndent(),
            )
        resolveToPhase(file, session, targetPhase)
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common, includePostSemaDiagnostics = false)
        val semantic = diagnostics.diagnostics.filter { it.factoryName == "CFIR_UNREACHABLE_PATTERN" }
        assertEquals(3, semantic.size)
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Platform)
        val combined = diagnostics.diagnostics.filter { it.factoryName == "CFIR_UNREACHABLE_PATTERN" }
        assertEquals(3, combined.size, combined.joinToString { it.firstRange.toString() })
        assertEquals(3, combined.map { it.firstRange }.toSet().size)

        val negativeSession = createTestSession()
        val negative = buildFile(negativeSession, "main() { let first: Missing = 0; let second: AnotherMissing = 1; 0 }")
        resolveToPhase(negative, negativeSession, targetPhase)
        val negativeDiagnostics = DiagnosticsCollectorImpl()
        negativeSession.runCheckers(ScopeSession(), listOf(negative), negativeDiagnostics, MppCheckerKind.Common)
        val unresolved = negativeDiagnostics.diagnostics.filter { it.factoryName == "CFIR_UNDECLARED_TYPE_NAME" }
        assertEquals(2, unresolved.size)
        assertEquals(2, unresolved.map { it.firstRange }.toSet().size)
        assertEquals(2, unresolved.map { it.renderMessage() }.toSet().size)
        val original =
            assertInstanceOf(org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithSource::class.java, unresolved.first())
        val distinctMessage =
            checkNotNull(
                org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.UNDECLARED_TYPE_NAME.on(
                    original.element,
                    "DistinctMissing",
                    null,
                    original.context,
                ),
            )
        assertEquals(original.firstRange, distinctMessage.firstRange)
        assertTrue(
            !org.cangnova.cangjie.cfir.diagnostics.impl.CfirDiagnosticCommitPolicy.isDuplicateOfCommitted(
                distinctMessage,
                sequenceOf(original),
            ),
        )
    }

    /** 完整 lambda 家族保留首轮约束与最终源码结果，合法 Bool/Option/iterator/member 输入不提前失败。 */
    @Test
    fun inferredLambdaOperandsKeepTheirFinalSourceProducts() {
        for (name in listOf("01", "03", "04", "05", "09")) {
            val session = createTestSession()
            val text =
                File("cfir/analysis-tests/testData/llt/type_infer/lambda_param_$name.cj")
                    .readText(Charsets.UTF_8)
                    .replace("\r\n", "\n")
                    .replace(Regex("<![^>]*>"), "")
            val file = buildFile(session, text)
            resolveToPhase(file, session, targetPhase)
            val products = mutableListOf<String>()
            val assignments = mutableListOf<org.cangnova.cangjie.cfir.expressions.CfirAssignment>()
            val matches = mutableListOf<CfirMatchExpression>()
            file.accept(
                object : CfirVisitorVoid() {
                    override fun visitElement(element: CfirElement) {
                        when (element) {
                            is CfirAnonymousFunction -> {
                                products += "lambda=${element.source?.startOffset}, " +
                                    "parameters=${element.valueParameters.map { it.returnTypeRef.coneTypeOrNull }}, " +
                                    "return=${element.returnTypeRef.coneTypeOrNull}, body=${element.body?.coneTypeOrNull}"
                            }

                            is CfirMatchExpression -> {
                                matches += element
                                products += "match=${element.subject?.coneTypeOrNull}, exhaustive=${element.exhaustiveness}"
                            }

                            is org.cangnova.cangjie.cfir.expressions.CfirAssignment -> {
                                assignments += element
                                products += "assignment=${element.lValue.coneTypeOrNull} <- ${element.rValue.coneTypeOrNull}, " +
                                    "outcome=${element.typeMismatchOutcome}"
                            }
                        }
                        element.acceptChildren(this)
                    }
                },
            )
            val diagnostics = DiagnosticsCollectorImpl()
            session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common, includePostSemaDiagnostics = false)
            session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Platform)
            assertTrue(
                diagnostics.diagnostics.none { it.severity.isError },
                "$name\n" + products.joinToString("\n") + "\n" +
                    diagnostics.diagnostics.joinToString { "${it.factoryName}: ${it.renderMessage()} at ${it.firstRange}" },
            )
            val functions =
                file.declarations
                    .filterIsInstance<org.cangnova.cangjie.cfir.declarations.CfirPatternVariable>()
                    .associate { declaration ->
                        declaration.pattern
                            .bindingVariables()
                            .single()
                            .name
                            .asString() to
                            assertInstanceOf(CfirAnonymousFunctionExpression::class.java, declaration.initializer).anonymousFunction
                    }
            when (name) {
                "01" -> {
                    for (functionName in listOf("f1_2", "f1_3", "f1_4")) {
                        val function = functions.getValue(functionName)
                        assertTrue(function.valueParameters.all { it.returnTypeRef.coneTypeOrNull == ConePrimitiveType.BOOLEAN })
                        assertEquals(ConePrimitiveType.BOOLEAN, function.returnTypeRef.coneTypeOrNull)
                    }
                }

                "03" -> {
                    assertEquals(ConePrimitiveType.BOOLEAN, functions.getValue("f4").returnTypeRef.coneTypeOrNull)
                    assertEquals(ConePrimitiveType.BOOLEAN, functions.getValue("f7").returnTypeRef.coneTypeOrNull)
                }

                "04" -> {
                    assertEquals(ConePrimitiveType.INT64, functions.getValue("f10").returnTypeRef.coneTypeOrNull)
                    assertTrue(
                        matches.all {
                            it.exhaustiveness is org.cangnova.cangjie.cfir.expressions.CfirMatchExhaustivenessStatus.Exhaustive
                        },
                    )
                }

                "05" -> {
                    assertEquals(ConePrimitiveType.INT64, functions.getValue("f26").returnTypeRef.coneTypeOrNull)
                    assertTrue(assignments.isNotEmpty())
                    assignments.forEach { assignment ->
                        assertEquals(ConePrimitiveType.INT64, assignment.lValue.coneTypeOrNull)
                        assertEquals(ConePrimitiveType.INT64, assignment.rValue.coneTypeOrNull)
                        assertEquals(null, assignment.typeMismatchOutcome)
                    }
                }

                "09" -> {
                    val function = functions.getValue("f29")
                    assertEquals(
                        "B29",
                        function.valueParameters
                            .single()
                            .returnTypeRef.coneTypeOrNull
                            ?.classId
                            ?.shortClassName
                            ?.asString(),
                    )
                    assertEquals(
                        "String",
                        function.returnTypeRef.coneTypeOrNull
                            ?.classId
                            ?.shortClassName
                            ?.asString(),
                    )
                }
            }
        }
    }

    /** 外层参数界约束多 owner 的成员访问，最终 lambda 形参必须绑定实际提供 String 成员的声明。 */
    @Test
    fun outerArgumentTypeSelectsTheActualLambdaMemberOwner() {
        val session = createTestSession()
        val file =
            buildFile(
                session,
                """
                class Numeric { let value = 1 }
                class Textual { let value = "text" }
                func accept(value: String): String { value }
                let use = { item => accept(item.value) }
                main() { use(Textual()); 0 }
                """.trimIndent(),
            )
        resolveToPhase(file, session, targetPhase)
        val functions = mutableListOf<CfirAnonymousFunction>()
        val accesses = mutableListOf<CfirNamedAccessExpression>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirAnonymousFunction) functions += element
                    if (element is CfirNamedAccessExpression) accesses += element
                    element.acceptChildren(this)
                }
            },
        )
        val diagnostics = DiagnosticsCollectorImpl()
        session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
        assertTrue(
            diagnostics.diagnostics.none { it.severity.isError },
            diagnostics.diagnostics.joinToString { it.renderMessage() },
        )
        val function = functions.single()
        val parameter = function.valueParameters.single()
        val parameterType = parameter.returnTypeRef.coneTypeOrNull
        assertEquals("Textual", parameterType?.classId?.shortClassName?.asString())
        assertEquals(
            "String",
            function.returnTypeRef.coneTypeOrNull
                ?.classId
                ?.shortClassName
                ?.asString(),
        )
        val textual =
            file.declarations.filterIsInstance<org.cangnova.cangjie.cfir.declarations.CfirClass>().single {
                it.name.asString() == "Textual"
            }
        val field =
            textual.declarations.filterIsInstance<org.cangnova.cangjie.cfir.declarations.CfirFieldVariable>().single {
                it.name.asString() == "value"
            }
        assertTrue(
            accesses.any { access ->
                val symbol =
                    (access.calleeReference as? CfirResolvedNamedReference)?.resolvedSymbol
                        as? org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol<*>
                symbol?.unwrapSubstitutionOverrides() === field.symbol
            },
            accesses.joinToString { "${it.calleeReference::class.simpleName}: ${it.calleeReference}" },
        )
    }

    private fun buildFile(
        session: CfirSession,
        text: String,
    ): org.cangnova.cangjie.cfir.declarations.CfirFile {
        val builder = PsiBuilderFactory.getInstance().createBuilder(CangJieParserDefinition(), CangJieLexer(), text)
        val built =
            LightTree2Cfir(session, session.cangjieScopeProvider).buildPreMacroCfirFile(
                CangJieLightParser.parse(builder, languageModuleName = ""),
                CjInMemoryTextSourceFile("contextualTypes.cj", "contextualTypes.cj", text),
                text.toSourceLinesMapping(),
            )
        val result =
            MacroConstructionService.Identity.expandWithDefaultContext(
                pre = buildPreMacroRawFiles(session, listOf(built)),
                mode = MacroConstructionService.Mode.STRICT,
            ) as MacroConstructionResult.Success
        recordExpandedRawFilesOnce(session.cfirProvider as CfirProviderImpl, result.recordableFiles, result.registry)
        return result.recordableFiles.files.single()
    }
}
