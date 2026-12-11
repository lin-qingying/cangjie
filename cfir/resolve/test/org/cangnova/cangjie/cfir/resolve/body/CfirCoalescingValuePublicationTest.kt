@file:OptIn(
    org.cangnova.cangjie.cfir.CfirImplementationDetail::class,
    org.cangnova.cangjie.cfir.resolve.dfa.cfg.CfgInternals::class,
    org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProviderInternals::class,
    org.cangnova.cangjie.util.PrivateForInline::class,
)

package org.cangnova.cangjie.cfir.resolve.body

import org.cangnova.cangjie.cfir.CfirCliExceptionHandler
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.CfirExceptionHandler
import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.containingClassForStaticMemberAttr
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirEnum
import org.cangnova.cangjie.cfir.declarations.CfirEnumConstructor
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.CfirValueParameter
import org.cangnova.cangjie.cfir.declarations.builder.buildEnum
import org.cangnova.cangjie.cfir.declarations.builder.buildEnumConstructor
import org.cangnova.cangjie.cfir.declarations.builder.buildFile
import org.cangnova.cangjie.cfir.declarations.builder.buildNamedFunction
import org.cangnova.cangjie.cfir.declarations.builder.buildPackageDirective
import org.cangnova.cangjie.cfir.declarations.builder.buildTypeParameter
import org.cangnova.cangjie.cfir.declarations.impl.CfirDeclarationStatusImpl
import org.cangnova.cangjie.cfir.expressions.CfirBinaryOp
import org.cangnova.cangjie.cfir.expressions.CfirBinaryOpKind
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCall
import org.cangnova.cangjie.cfir.expressions.CfirLiteralKind
import org.cangnova.cangjie.cfir.expressions.builder.buildBinaryOp
import org.cangnova.cangjie.cfir.expressions.builder.buildBlock
import org.cangnova.cangjie.cfir.expressions.builder.buildFunctionCall
import org.cangnova.cangjie.cfir.expressions.builder.buildLiteralExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildNamedAccessExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildTupleLiteral
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.references.builder.buildNamedReference
import org.cangnova.cangjie.cfir.references.builder.buildResolvedNamedReference
import org.cangnova.cangjie.cfir.resolve.CfirDefaultImportsProvider
import org.cangnova.cangjie.cfir.resolve.CfirDiagnosticCollector
import org.cangnova.cangjie.cfir.resolve.ResolutionMode
import org.cangnova.cangjie.cfir.resolve.calls.CallResolutionTestFixtures
import org.cangnova.cangjie.cfir.resolve.calls.CallResolutionTestFixtures.registerHierarchyProviders
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CfirErrorReferenceWithCandidate
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CfirNamedReferenceWithCandidate
import org.cangnova.cangjie.cfir.resolve.dfa.CfirControlFlowGraphReferenceImpl
import org.cangnova.cangjie.cfir.resolve.dfa.CompletedValueVariable
import org.cangnova.cangjie.cfir.resolve.dfa.ProjectedValueVariable
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.CoalescingEnterNode
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.CoalescingExitNode
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.CoalescingFallbackPath
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.CoalescingLeftOperandExitNode
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.CoalescingRightOperandEnterNode
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.CoalescingSomePath
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.ControlFlowGraph
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.DataFlowAnalysisState
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.FunctionCallEnterNode
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.FunctionCallExitNode
import org.cangnova.cangjie.cfir.resolve.inference.CfirPCLAInferenceSession
import org.cangnova.cangjie.cfir.resolve.inference.ConstraintSystemTestHarness
import org.cangnova.cangjie.cfir.resolve.inference.inferenceComponents
import org.cangnova.cangjie.cfir.resolve.providers.CfirAccessibilityChecker
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolNamesProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProvider
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.resolve.services.CfirImportBindingStore
import org.cangnova.cangjie.cfir.resolve.transformers.CfirImportResolveTransformer
import org.cangnova.cangjie.cfir.scopes.CfirCangJieScopeProvider
import org.cangnova.cangjie.cfir.scopes.CfirDefaultImportsProviderHolder
import org.cangnova.cangjie.cfir.session.CfirBuiltinTypes
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.source.CfirSourceStringKind
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFileSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertySymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeParameterSymbol
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterTypeImpl
import org.cangnova.cangjie.cfir.symbols.toLookupTag
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeEnumType
import org.cangnova.cangjie.cfir.types.ConeInvalidType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.ConeTupleType
import org.cangnova.cangjie.cfir.types.ConeTypeVariable
import org.cangnova.cangjie.cfir.types.StdlibClassIds
import org.cangnova.cangjie.cfir.types.builder.buildResolvedTypeRef
import org.cangnova.cangjie.cfir.visitors.transformSingle
import org.cangnova.cangjie.descriptors.Visibilities
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.source.CjBinarySourceElement
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Exercises `??` through the production BODY resolver. The registered Option declaration gives
 * the data-flow analyzer the actual Some constructor and payload slot used by the source contract.
 */
class CfirCoalescingValuePublicationTest {
    @Test
    fun snapshotCopiesActiveCoalescingGraphAndItsExitReferences() {
        analyze(StdlibClassIds.Option) { analyzer, dataFlowContext, active ->
            val originalGraph = dataFlowContext.graphBuilder.currentGraph
            val originalNodes = originalGraph.orderNodes(isComplete = false)
            val originalEnter = originalNodes.filterIsInstance<CoalescingEnterNode>().single()
            val originalLeft = originalNodes.filterIsInstance<CoalescingLeftOperandExitNode>().single()
            val originalRightEnter = originalNodes.filterIsInstance<CoalescingRightOperandEnterNode>().single()
            val originalExit = originalNodes.filterIsInstance<CoalescingExitNode>().single()
            assertTrue(originalNodes.any { it === originalExit.leftOperandNode })
            assertTrue(originalNodes.any { it === originalExit.rightOperandNode })

            var capturedSnapshot: CfirDataFlowAnalyzerContextSnapshot? = null
            assertDoesNotThrow {
                capturedSnapshot = analyzer.captureDataFlowAnalyzerContext(CoalescingIdentityMapper)
            }
            val snapshot = checkNotNull(capturedSnapshot)
            val copiedGraph = snapshot.graphMapping.getValue(originalGraph)
            val copiedNodes = copiedGraph.orderNodes(isComplete = false)
            val copiedEnter = copiedNodes.filterIsInstance<CoalescingEnterNode>().single()
            val copiedLeft = copiedNodes.filterIsInstance<CoalescingLeftOperandExitNode>().single()
            val copiedRightEnter = copiedNodes.filterIsInstance<CoalescingRightOperandEnterNode>().single()
            val copiedExit = copiedNodes.filterIsInstance<CoalescingExitNode>().single()

            assertNotSame(originalGraph, copiedGraph)
            assertSame(copiedGraph, snapshot.context.graphBuilder.currentGraph)
            assertNotSame(originalEnter, copiedEnter)
            assertNotSame(originalLeft, copiedLeft)
            assertNotSame(originalRightEnter, copiedRightEnter)
            assertNotSame(originalExit, copiedExit)
            assertSame(active.expression, copiedEnter.fir)
            assertSame(active.expression, copiedLeft.fir)
            assertSame(active.expression, copiedRightEnter.fir)
            assertSame(active.expression, copiedExit.fir)
            assertSame(copiedLeft, copiedExit.leftOperandNode)
            assertTrue(copiedNodes.any { it === copiedExit.leftOperandNode })
            assertNotSame(originalExit.leftOperandNode, copiedExit.leftOperandNode)
            assertSame(copiedGraph, copiedExit.leftOperandNode.owner)
            assertTrue(copiedNodes.any { it === copiedExit.rightOperandNode })
            assertNotSame(originalExit.rightOperandNode, copiedExit.rightOperandNode)
            assertSame(copiedGraph, copiedExit.rightOperandNode.owner)
            assertSame(active.right, copiedExit.rightOperandNode.fir)
            assertSame(active.option.some.symbol, copiedExit.someConstructor)
            assertEquals(ConePrimitiveType.INT64, copiedExit.payloadType)
            assertEquals(ConePrimitiveType.INT64, copiedExit.resultType)
            assertTrue(copiedExit.hasResolvedProjection)
        }
    }

    @Test
    fun coalescingJoinsSomePayloadAndFallbackFromTheirOwnPaths() {
        val fixture = analyze(StdlibClassIds.Option)
        val leftExit =
            fixture.graph.nodes
                .filterIsInstance<CoalescingLeftOperandExitNode>()
                .single()
        val rightEnter =
            fixture.graph.nodes
                .filterIsInstance<CoalescingRightOperandEnterNode>()
                .single()
        val exit =
            fixture.graph.nodes
                .filterIsInstance<CoalescingExitNode>()
                .single()

        assertSame(fixture.expression, leftExit.fir)
        assertSame(fixture.expression, rightEnter.fir)
        assertSame(fixture.expression, exit.fir)
        assertSame(CoalescingFallbackPath, leftExit.edgeTo(rightEnter).label)
        assertSame(CoalescingSomePath, leftExit.edgeTo(exit).label)
        assertSame(fixture.option.some.symbol, exit.someConstructor)
        assertEquals(ConePrimitiveType.INT64, exit.payloadType)
        assertEquals(ConePrimitiveType.INT64, exit.resultType)
        assertTrue(exit.hasResolvedProjection)

        val leftInput = leftExit.flow.getExpressionCompletion(fixture.left)
        val rightInput = checkNotNull(exit.rightOperandNode.flow.getExpressionCompletionOrNull(fixture.right))
        assertEquals(fixture.optionType, leftInput.type)
        assertEquals(ConePrimitiveType.INT64, rightInput.type)
        assertNull(leftExit.flow.getExpressionCompletionOrNull(fixture.right))

        val result = exit.flow.getExpressionCompletion(fixture.expression)
        assertSame(fixture.expression, result.event.expression)
        assertEquals(ConePrimitiveType.INT64, result.type)
        assertEquals(ConePrimitiveType.INT64, result.value.originalType)
        assertNotSame(leftInput.value, result.value)
        val joinedValue = assertInstanceOf(CompletedValueVariable::class.java, result.value)
        assertEquals(2, joinedValue.inputs.size)
        val payloadValue =
            assertInstanceOf(
                ProjectedValueVariable::class.java,
                joinedValue.inputs.single { it is ProjectedValueVariable },
            )
        assertSame(leftInput.value, payloadValue.subject)
        assertEquals(0, payloadValue.index)
        assertEquals(ConePrimitiveType.INT64, payloadValue.originalType)
        assertTrue(joinedValue.inputs.contains(rightInput.value))
        assertEquals(2, result.event.inputs.size)
        val pathInputs =
            result.event.inputs.map { event ->
                assertSame(fixture.expression, event.expression)
                assertEquals(1, event.inputs.size)
                event.inputs.single()
            }
        assertEquals(setOf(leftInput.event, rightInput.event), pathInputs.toSet())

        assertTrue(exit.flowInitialized)
        assertEquals(DataFlowAnalysisState.SEMANTICS_READY, exit.dataFlowAnalysisState)
        assertFalse(fixture.graph.hasPendingSemanticTransfers)
    }

    @Test
    fun sameNamedNonCoreOptionDoesNotPublishAReadyCoalescingResult() {
        val nonCoreOptionId = ClassId(FqName("foreign.core"), Name.identifier("Option"))
        val fixture = analyze(nonCoreOptionId)
        val exit =
            fixture.graph.nodes
                .filterIsInstance<CoalescingExitNode>()
                .single()

        assertFalse(exit.hasResolvedProjection)
        assertNull(exit.someConstructor)
        assertNull(exit.flow.getExpressionCompletionOrNull(fixture.expression))
        assertEquals(DataFlowAnalysisState.CONTROL_FLOW_READY, exit.dataFlowAnalysisState)
        assertTrue(fixture.graph.hasPendingSemanticTransfers)
    }

    @Test
    fun freshPclaLeftProbeLeavesFallbackCallForItsOwnerGraph() {
        val fixture = analyzeFreshPclaLeft(PclaRight.CALL_WITH_INPUT_TYPE_VARIABLE)
        val right = assertInstanceOf(CfirFunctionCall::class.java, fixture.right)
        val calleeReference = assertInstanceOf(CfirNamedReferenceWithCandidate::class.java, right.calleeReference)
        assertFalse(calleeReference.isError)
        assertTrue(calleeReference.candidate.isSuccessful)
        assertTrue(calleeReference.candidate.usedOuterCs)
        assertTrue(fixture.pcla.ownsMutableSourceCall(calleeReference.candidate, right))
        assertSame(fixture.fallbackSymbol, calleeReference.candidateSymbol)

        val callEnter =
            fixture.graph.nodes
                .filterIsInstance<FunctionCallEnterNode>()
                .single { it.fir === right }
        val callExit =
            fixture.graph.nodes
                .filterIsInstance<FunctionCallExitNode>()
                .single { it.fir === right }
        assertSame(fixture.graph, callEnter.owner)
        assertSame(fixture.graph, callExit.owner)
        val callCompletion = checkNotNull(callExit.flow.getExpressionCompletionOrNull(right))
        assertSame(right, callCompletion.event.expression)
        assertEquals(fixture.rightTypeVariable!!.defaultType, callCompletion.type)

        val expectedLeftType =
            ConeEnumType(
                fixture.option.symbol.toLookupTag(),
                listOf(fixture.rightTypeVariable.defaultType),
            )
        assertTrue(
            ConstraintSystemTestHarness
                .upperBoundsOf(fixture.pcla.currentCommonSystem, fixture.leftTypeVariable)
                .contains(expectedLeftType),
        )
        val coalescingExit =
            fixture.graph.nodes
                .filterIsInstance<CoalescingExitNode>()
                .single()
        assertFalse(coalescingExit.hasResolvedProjection)
        assertEquals(DataFlowAnalysisState.CONTROL_FLOW_READY, coalescingExit.dataFlowAnalysisState)
        assertTrue(fixture.graph.hasPendingSemanticTransfers)
    }

    @Test
    fun freshPclaLeftProbeDefaultsIdealIntegerBeforeAddingOptionConstraint() {
        val fixture = analyzeFreshPclaLeft(PclaRight.IDEAL_INTEGER_LITERAL)
        val expectedLeftType = ConeEnumType(fixture.option.symbol.toLookupTag(), listOf(ConePrimitiveType.INT64))
        assertTrue(
            ConstraintSystemTestHarness
                .upperBoundsOf(fixture.pcla.currentCommonSystem, fixture.leftTypeVariable)
                .contains(expectedLeftType),
        )
        assertEquals(ConePrimitiveType.INT64, fixture.expression.coneTypeOrNull)
        val coalescingExit =
            fixture.graph.nodes
                .filterIsInstance<CoalescingExitNode>()
                .single()
        assertFalse(coalescingExit.hasResolvedProjection)
        assertEquals(DataFlowAnalysisState.CONTROL_FLOW_READY, coalescingExit.dataFlowAnalysisState)
        assertTrue(fixture.graph.hasPendingSemanticTransfers)
    }

    @Test
    fun freshPclaLeftProbeRecursivelyDefaultsNestedIdealTypes() {
        val fixture = analyzeFreshPclaLeft(PclaRight.IDEAL_INTEGER_TUPLE)
        val tupleType = ConeTupleType(listOf(ConePrimitiveType.INT64))
        val expectedLeftType = ConeEnumType(fixture.option.symbol.toLookupTag(), listOf(tupleType))
        assertTrue(
            ConstraintSystemTestHarness
                .upperBoundsOf(fixture.pcla.currentCommonSystem, fixture.leftTypeVariable)
                .contains(expectedLeftType),
        )
        assertEquals(tupleType, fixture.expression.coneTypeOrNull)
        val coalescingExit =
            fixture.graph.nodes
                .filterIsInstance<CoalescingExitNode>()
                .single()
        assertFalse(coalescingExit.hasResolvedProjection)
        assertEquals(DataFlowAnalysisState.CONTROL_FLOW_READY, coalescingExit.dataFlowAnalysisState)
        assertTrue(fixture.graph.hasPendingSemanticTransfers)
    }

    @Test
    fun freshPclaLeftProbeRejectsInvalidPayloadType() {
        val fixture = analyzeFreshPclaLeft(PclaRight.INVALID_TYPED_CALL)
        val invalidOptionType = ConeEnumType(fixture.option.symbol.toLookupTag(), listOf(ConeInvalidType))
        val right = assertInstanceOf(CfirFunctionCall::class.java, fixture.right)
        assertInstanceOf(
            CfirResolvedNamedReference::class.java,
            right.calleeReference,
            "Fallback call diagnostic: ${(right.calleeReference as? CfirErrorReferenceWithCandidate)?.diagnostic}",
        )
        val callExit =
            fixture.graph.nodes
                .filterIsInstance<FunctionCallExitNode>()
                .single { it.fir === right }
        assertEquals(ConeInvalidType, callExit.flow.getExpressionCompletion(right).type)

        assertFalse(
            ConstraintSystemTestHarness
                .upperBoundsOf(fixture.pcla.currentCommonSystem, fixture.leftTypeVariable)
                .contains(invalidOptionType),
        )
        val coalescingExit =
            fixture.graph.nodes
                .filterIsInstance<CoalescingExitNode>()
                .single()
        assertFalse(coalescingExit.hasResolvedProjection)
        assertEquals(DataFlowAnalysisState.CONTROL_FLOW_READY, coalescingExit.dataFlowAnalysisState)
        assertTrue(fixture.graph.hasPendingSemanticTransfers)
    }

    private fun analyzeFreshPclaLeft(rightKind: PclaRight): FreshPclaFixture {
        val session =
            CallResolutionTestFixtures.newTestSession().also {
                it.register(CfirBuiltinTypes::class, CfirBuiltinTypes())
                it.register(CfirAccessibilityChecker::class, CfirAccessibilityChecker(it))
                it.register(CfirExceptionHandler::class, CfirCliExceptionHandler)
            }
        val option = optionEnum(session, StdlibClassIds.Option)
        session.registerHierarchyProviders(listOf(option.declaration))

        val rightTypeVariable =
            if (rightKind == PclaRight.CALL_WITH_INPUT_TYPE_VARIABLE) {
                ConeTypeVariable("FallbackResult")
            } else {
                null
            }

        val fallbackType =
            when (rightKind) {
                PclaRight.CALL_WITH_INPUT_TYPE_VARIABLE -> checkNotNull(rightTypeVariable).defaultType
                PclaRight.INVALID_TYPED_CALL -> ConeInvalidType
                PclaRight.IDEAL_INTEGER_LITERAL, PclaRight.IDEAL_INTEGER_TUPLE -> null
            }
        val fallbackSymbol =
            fallbackType?.let { type ->
                CallResolutionTestFixtures.buildFunctionSymbol(
                    session,
                    "fallback",
                    type,
                )
            }
        if (fallbackSymbol != null) {
            session.register(
                CfirSymbolProvider::class,
                FallbackFunctionSymbolProvider(session, option, fallbackSymbol),
            )
        }

        val pclaOwner = CallResolutionTestFixtures.buildFunctionSymbol(session, "coalescingPclaOwner")
        val pclaCandidate =
            CallResolutionTestFixtures.buildCandidate(
                session,
                pclaOwner,
                CallResolutionTestFixtures.buildCallInfo(session, pclaOwner.name.asString()),
            )
        val pcla = CfirPCLAInferenceSession(pclaCandidate, session.inferenceComponents)
        rightTypeVariable?.let(pcla.currentCommonSystem::registerVariable)
        val leftTypeVariable = ConstraintSystemTestHarness.newVariable(pcla.currentCommonSystem, "FreshOption")
        val resolver = session.bodyResolveTransformer
        resolver.context.inferenceSession = pcla

        val right: CfirExpression =
            when (rightKind) {
                PclaRight.CALL_WITH_INPUT_TYPE_VARIABLE, PclaRight.INVALID_TYPED_CALL -> {
                    buildFunctionCall {
                        source = source("fallback-call")
                        calleeReference =
                            buildNamedReference {
                                source = source("fallback-reference")
                                name = Name.identifier("fallback")
                            }
                    }
                }

                PclaRight.IDEAL_INTEGER_LITERAL -> {
                    buildLiteralExpression {
                        source = source("fallback-integer")
                        kind = CfirLiteralKind.INT
                        value = 1L
                        stringKind = CfirSourceStringKind.NORMAL
                    }
                }

                PclaRight.IDEAL_INTEGER_TUPLE -> {
                    buildTupleLiteral {
                        source = source("fallback-tuple")
                        elements +=
                            buildLiteralExpression {
                                source = source("fallback-tuple-integer")
                                kind = CfirLiteralKind.INT
                                value = 1L
                                stringKind = CfirSourceStringKind.NORMAL
                            }
                    }
                }
            }
        if (right is CfirFunctionCall) {
            assertFalse(right.calleeReference is CfirResolvedNamedReference)
        }

        val ownerSymbol = CfirNamedFunctionSymbol(CallableId(FqName.ROOT, Name.identifier("freshCoalescingOwner")))
        val leftParameter =
            CallResolutionTestFixtures.buildValueParameter(
                session = session,
                name = "option",
                type = leftTypeVariable.defaultType,
                containingDeclarationSymbol = ownerSymbol,
            )
        val expression =
            buildBinaryOp {
                source = source("fresh-coalescing-expression")
                kind = CfirBinaryOpKind.COALESCING
                left = access(leftParameter)
                this.right = right
            }
        val body =
            buildBlock {
                source = source("fresh-coalescing-body")
                statements += expression
            }
        val resultType =
            rightTypeVariable?.defaultType ?: when (rightKind) {
                PclaRight.IDEAL_INTEGER_LITERAL -> ConePrimitiveType.INT64
                PclaRight.IDEAL_INTEGER_TUPLE -> ConeTupleType(listOf(ConePrimitiveType.INT64))
                PclaRight.CALL_WITH_INPUT_TYPE_VARIABLE -> error("Call fallback must carry its parent type variable")
                PclaRight.INVALID_TYPED_CALL -> ConeInvalidType
            }
        val owner =
            buildNamedFunction {
                source = source("fresh-coalescing-owner")
                moduleData = session.moduleData
                origin = CfirDeclarationOrigin.Source
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                attributes = CfirDeclarationAttributes.EMPTY
                isLocal = false
                isMut = false
                symbol = ownerSymbol
                name = ownerSymbol.name
                status = CfirDeclarationStatusImpl(Visibilities.Public)
                returnTypeRef = buildResolvedTypeRef { coneType = resultType }
                valueParameters += leftParameter
                this.body = body
            }
        val file =
            buildFile {
                source = source("fresh-coalescing.cj")
                moduleData = session.moduleData
                origin = CfirDeclarationOrigin.Source
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                attributes = CfirDeclarationAttributes.EMPTY
                name = "fresh-coalescing.cj"
                symbol = CfirFileSymbol()
                packageDirective =
                    buildPackageDirective {
                        packageFqName = FqName.ROOT
                        isMacroPackage = false
                    }
                declarations += owner
            }
        session.register(CfirImportBindingStore::class, CfirImportBindingStore())
        session.register(
            CfirDefaultImportsProviderHolder::class,
            CfirDefaultImportsProviderHolder.of(CfirDefaultImportsProvider),
        )
        CfirImportResolveTransformer(session, CfirDiagnosticCollector()).transformFile(file, null)

        val analyzer = resolver.components.dataFlowAnalyzer
        var graph: ControlFlowGraph? = null
        resolver.declarationsTransformer.withFile(file) {
            graph =
                resolver.context.withContainer(owner) {
                    analyzer.enterFunction(owner)
                    analyzer.enterValueParameter(leftParameter)
                    analyzer.exitValueParameter(leftParameter)
                    assertSame(body, body.transformSingle(resolver, ResolutionMode.ContextIndependent))
                    assertInstanceOf(CfirControlFlowGraphReferenceImpl::class.java, analyzer.exitFunction(owner))
                        .controlFlowGraph
                }
            file
        }
        return FreshPclaFixture(
            option,
            leftTypeVariable,
            rightTypeVariable,
            right,
            expression,
            pcla,
            fallbackSymbol,
            checkNotNull(graph),
        )
    }

    private fun analyze(
        optionClassId: ClassId,
        onActiveGraph: (CfirDataFlowAnalyzer, CfirDataFlowAnalyzerContext, ActiveFixture) -> Unit = { _, _, _ -> },
    ): Fixture {
        val session =
            CallResolutionTestFixtures.newTestSession().also {
                it.register(CfirBuiltinTypes::class, CfirBuiltinTypes())
                it.register(CfirExceptionHandler::class, CfirCliExceptionHandler)
            }
        val option = optionEnum(session = session, classId = optionClassId)
        session.registerHierarchyProviders(listOf(option.declaration))

        val optionType = ConeEnumType(option.symbol.toLookupTag(), listOf(ConePrimitiveType.INT64))
        val ownerSymbol = CfirNamedFunctionSymbol(CallableId(FqName("coalescing"), Name.identifier("valueOwner")))
        val optionParameter =
            CallResolutionTestFixtures.buildValueParameter(
                session = session,
                name = "option",
                type = optionType,
                containingDeclarationSymbol = ownerSymbol,
            )
        val fallbackParameter =
            CallResolutionTestFixtures.buildValueParameter(
                session = session,
                name = "fallback",
                type = ConePrimitiveType.INT64,
                containingDeclarationSymbol = ownerSymbol,
            )
        val left = access(optionParameter)
        val right = access(fallbackParameter)
        val expression =
            buildBinaryOp {
                source = source("coalescing-expression")
                kind = CfirBinaryOpKind.COALESCING
                this.left = left
                this.right = right
            }
        val body =
            buildBlock {
                source = source("coalescing-body")
                statements += expression
            }
        val owner =
            buildNamedFunction {
                source = source("coalescing-owner")
                moduleData = session.moduleData
                origin = CfirDeclarationOrigin.Source
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                attributes = CfirDeclarationAttributes.EMPTY
                isLocal = false
                isMut = false
                symbol = ownerSymbol
                name = ownerSymbol.name
                status = CfirDeclarationStatusImpl(Visibilities.Public)
                returnTypeRef = buildResolvedTypeRef { coneType = ConePrimitiveType.INT64 }
                valueParameters += listOf(optionParameter, fallbackParameter)
                this.body = body
            }
        val file =
            buildFile {
                source = source("coalescing.cj")
                moduleData = session.moduleData
                origin = CfirDeclarationOrigin.Source
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                attributes = CfirDeclarationAttributes.EMPTY
                name = "coalescing.cj"
                symbol = CfirFileSymbol()
                packageDirective =
                    buildPackageDirective {
                        packageFqName = FqName("coalescing")
                        isMacroPackage = false
                    }
                declarations += owner
            }
        val importBindings = CfirImportBindingStore()
        session.register(CfirImportBindingStore::class, importBindings)
        importBindings.record(file, emptyList())
        val activeFixture = ActiveFixture(option, optionType, left, right, expression)

        val resolver = CfirBodyResolveTransformer(session, ScopeSession())
        val context = resolver.context
        val analyzer = resolver.components.dataFlowAnalyzer
        val graph =
            context.withFile(file) {
                analyzer.enterFile(file, buildGraph = true)
                val functionGraph =
                    context.withContainer(owner) {
                        analyzer.enterFunction(owner)
                        owner.valueParameters.forEach { parameter ->
                            assertSame(owner.symbol, parameter.containingDeclarationSymbol)
                            analyzer.enterValueParameter(parameter)
                            analyzer.exitValueParameter(parameter)
                        }
                        assertSame(body, body.transformSingle(resolver, ResolutionMode.ContextIndependent))
                        assertSame(expression, body.statements.single())
                        onActiveGraph(analyzer, context.dataFlowAnalyzerContext, activeFixture)
                        val graphReference =
                            assertInstanceOf(
                                CfirControlFlowGraphReferenceImpl::class.java,
                                analyzer.exitFunction(owner),
                            )
                        graphReference.controlFlowGraph
                    }
                assertNotNull(analyzer.exitFile())
                functionGraph
            }

        return Fixture(option, optionType, left, right, expression, graph)
    }

    private fun optionEnum(
        session: CallResolutionTestFixtures.TestSession,
        classId: ClassId,
    ): OptionFixture {
        val enumSymbol = CfirEnumSymbol(classId)
        val typeParameter =
            buildTypeParameter {
                source = source("Option.T")
                moduleData = session.moduleData
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                origin = CfirDeclarationOrigin.Library
                attributes = CfirDeclarationAttributes.EMPTY
                containingDeclarationSymbol = enumSymbol
                symbol = CfirTypeParameterSymbol()
                name = Name.identifier("T")
            }
        val typeParameterType = ConeTypeParameterTypeImpl(typeParameter.symbol.toLookupTag())
        val genericOptionType = ConeEnumType(enumSymbol.toLookupTag(), listOf(typeParameterType))
        val someSymbol = CfirEnumConstructorSymbol(CallableId(classId, Name.identifier("Some")))
        val some =
            buildEnumConstructor {
                source = source("Option.Some")
                moduleData = session.moduleData
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                origin = CfirDeclarationOrigin.Library
                attributes = CfirDeclarationAttributes.EMPTY
                isLocal = false
                symbol = someSymbol
                status = CfirDeclarationStatusImpl()
                name = Name.identifier("Some")
                returnTypeRef = buildResolvedTypeRef { coneType = genericOptionType }
                valueParameters +=
                    CallResolutionTestFixtures.buildValueParameter(
                        session = session,
                        name = "value",
                        type = typeParameterType,
                        containingDeclarationSymbol = someSymbol,
                    )
            }.also { it.containingClassForStaticMemberAttr = enumSymbol.toLookupTag() }
        val noneSymbol = CfirEnumConstructorSymbol(CallableId(classId, Name.identifier("None")))
        val none =
            buildEnumConstructor {
                source = source("Option.None")
                moduleData = session.moduleData
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                origin = CfirDeclarationOrigin.Library
                attributes = CfirDeclarationAttributes.EMPTY
                isLocal = false
                symbol = noneSymbol
                status = CfirDeclarationStatusImpl()
                name = Name.identifier("None")
                returnTypeRef = buildResolvedTypeRef { coneType = genericOptionType }
            }.also { it.containingClassForStaticMemberAttr = enumSymbol.toLookupTag() }
        val declaration =
            buildEnum {
                source = source("Option")
                moduleData = session.moduleData
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                origin = CfirDeclarationOrigin.Library
                attributes = CfirDeclarationAttributes.EMPTY
                scopeProvider = CfirCangJieScopeProvider()
                status = CfirDeclarationStatusImpl()
                symbol = enumSymbol
                name = Name.identifier("Option")
                typeParameters += typeParameter
                declarations += listOf(some, none)
                isRefEnum = false
                isNonExhaustive = false
            }
        return OptionFixture(declaration, some)
    }

    private fun access(parameter: CfirValueParameter): CfirExpression =
        buildNamedAccessExpression {
            source = source("read-${parameter.name}")
            calleeReference =
                buildResolvedNamedReference {
                    source = parameter.source
                    name = parameter.name
                    resolvedSymbol = parameter.symbol
                }
        }

    private fun source(identity: String) = object : CjBinarySourceElement(identity, null, identity) {}

    private data class ActiveFixture(
        val option: OptionFixture,
        val optionType: ConeCangJieType,
        val left: CfirExpression,
        val right: CfirExpression,
        val expression: CfirBinaryOp,
    )

    private data class Fixture(
        val option: OptionFixture,
        val optionType: ConeCangJieType,
        val left: CfirExpression,
        val right: CfirExpression,
        val expression: CfirBinaryOp,
        val graph: ControlFlowGraph,
    )
}

private enum class PclaRight {
    CALL_WITH_INPUT_TYPE_VARIABLE,
    INVALID_TYPED_CALL,
    IDEAL_INTEGER_LITERAL,
    IDEAL_INTEGER_TUPLE,
}

private data class OptionFixture(
    val declaration: CfirEnum,
    val some: CfirEnumConstructor,
) {
    val symbol: CfirEnumSymbol get() = declaration.symbol
}

private data class FreshPclaFixture(
    val option: OptionFixture,
    val leftTypeVariable: ConeTypeVariable,
    val rightTypeVariable: ConeTypeVariable?,
    val right: CfirExpression,
    val expression: CfirBinaryOp,
    val pcla: CfirPCLAInferenceSession,
    val fallbackSymbol: CfirNamedFunctionSymbol?,
    val graph: ControlFlowGraph,
)

private class FallbackFunctionSymbolProvider(
    session: CfirSession,
    private val option: OptionFixture,
    private val fallback: CfirNamedFunctionSymbol,
) : CfirSymbolProvider(session) {
    private val optionPackage: FqName = option.symbol.classId.packageFqName

    override val symbolNamesProvider: CfirSymbolNamesProvider =
        object : CfirSymbolNamesProvider() {
            override fun getPackageNames(): Set<String> = setOf(FqName.ROOT.asString(), optionPackage.asString())

            override val hasSpecificClassifierPackageNamesComputation: Boolean = true

            override fun getPackageNamesWithTopLevelClassifiers(): Set<String> = setOf(optionPackage.asString())

            override fun getTopLevelClassifierNamesInPackage(packageFqName: FqName): Set<Name> =
                if (packageFqName == optionPackage) setOf(option.declaration.name) else emptySet()

            override val hasSpecificCallablePackageNamesComputation: Boolean = true

            override fun getPackageNamesWithTopLevelCallables(): Set<String> = setOf(FqName.ROOT.asString())

            override fun getTopLevelCallableNamesInPackage(packageFqName: FqName): Set<Name> =
                if (packageFqName.isRoot) setOf(fallback.name) else emptySet()
        }

    override fun getClassLikeSymbolByClassId(classId: ClassId): CfirClassLikeSymbol<*>? = option.symbol.takeIf { it.classId == classId }

    override fun getTopLevelCallableSymbolsTo(
        destination: MutableList<CfirCallableSymbol<*>>,
        packageFqName: FqName,
        name: Name,
    ) {
        if (packageFqName.isRoot && name == fallback.name) destination += fallback
    }

    override fun getTopLevelFunctionSymbolsTo(
        destination: MutableList<CfirNamedFunctionSymbol>,
        packageFqName: FqName,
        name: Name,
    ) {
        if (packageFqName.isRoot && name == fallback.name) destination += fallback
    }

    override fun getTopLevelPropertySymbolsTo(
        destination: MutableList<CfirPropertySymbol>,
        packageFqName: FqName,
        name: Name,
    ) = Unit

    override fun hasPackage(fqName: FqName): Boolean = fqName.isRoot || fqName == optionPackage
}

private object CoalescingIdentityMapper : SnapshotCfirMapper {
    override fun <T : CfirBasedSymbol<*>> mapSymbol(symbol: T): T = symbol

    override fun <T : CfirElement> mapElement(element: T): T = element
}
