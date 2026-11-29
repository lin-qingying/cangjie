package org.cangnova.cangjie.cfir.resolve.body

import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.CfirCliExceptionHandler
import org.cangnova.cangjie.cfir.CfirExceptionHandler
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.builder.buildFile
import org.cangnova.cangjie.cfir.declarations.builder.buildNamedFunction
import org.cangnova.cangjie.cfir.declarations.builder.buildPackageDirective
import org.cangnova.cangjie.cfir.declarations.impl.CfirDeclarationStatusImpl
import org.cangnova.cangjie.cfir.expressions.CfirBinaryOpKind
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirTypeOperationKind
import org.cangnova.cangjie.cfir.expressions.builder.buildBinaryOp
import org.cangnova.cangjie.cfir.expressions.builder.buildBlock
import org.cangnova.cangjie.cfir.expressions.builder.buildNamedAccessExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildTypeOperator
import org.cangnova.cangjie.cfir.references.builder.buildResolvedNamedReference
import org.cangnova.cangjie.cfir.resolve.ResolutionMode
import org.cangnova.cangjie.cfir.resolve.calls.CallResolutionTestFixtures
import org.cangnova.cangjie.cfir.resolve.services.CfirImportBindingStore
import org.cangnova.cangjie.cfir.session.CfirBuiltinTypes
import org.cangnova.cangjie.cfir.resolve.dfa.CfirControlFlowGraphReferenceImpl
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.BooleanOperatorExitNode
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.DataFlowAnalysisState
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.booleanOperatorLeft
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.booleanOperatorRight
import org.cangnova.cangjie.cfir.symbols.CfirFileSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.types.ConeAnyType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.builder.buildResolvedTypeRef
import org.cangnova.cangjie.cfir.visitors.transformSingle
import org.cangnova.cangjie.descriptors.Visibilities
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.source.CjBinarySourceElement
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/**
 * 固定 N 14276740 的逻辑结果为 Bool，非法 operand 保留错误；此处只检验合法结果的生产交接。
 * raw logical/type-test 根不预写结果类型，必须由共享 BODY resolver 交给原 CFG exit 和值事件。
 */
class CfirLogicalOperatorValuePublicationTest {
    @Test
    fun nestedLogicalResultsCompleteBeforeTheirValuesAreUsedByOuterConditions() {
        for (innerKind in listOf(CfirBinaryOpKind.AND, CfirBinaryOpKind.OR)) {
            val session = CallResolutionTestFixtures.newTestSession().also {
                it.register(CfirBuiltinTypes::class, CfirBuiltinTypes())
                it.register(CfirExceptionHandler::class, CfirCliExceptionHandler)
            }
            val importBindings = CfirImportBindingStore()
            session.register(CfirImportBindingStore::class, importBindings)
            val symbol = CfirNamedFunctionSymbol(CallableId(FqName.ROOT, Name.identifier("logicalValueOwner")))
            val parameters = listOf("x", "y", "z").map { name ->
                CallResolutionTestFixtures.buildValueParameter(session, name, ConeAnyType,
                    containingDeclarationSymbol = symbol)
            }
            val predicates = parameters.map { parameter ->
                buildTypeOperator {
                    source = source("is-${parameter.name}")
                    operation = CfirTypeOperationKind.IS
                    argument = buildNamedAccessExpression {
                        source = source("read-${parameter.name}")
                        calleeReference = buildResolvedNamedReference {
                            name = parameter.name
                            resolvedSymbol = parameter.symbol
                        }
                    }
                    typeRef = buildResolvedTypeRef { coneType = ConePrimitiveType.INT64 }
                }
            }
            val inner = logical(innerKind, predicates[0], predicates[1])
            val outerKind = if (innerKind == CfirBinaryOpKind.AND) CfirBinaryOpKind.OR else CfirBinaryOpKind.AND
            val outer = logical(outerKind, inner, predicates[2])
            val body = buildBlock { source = source("logical-body"); statements += outer }
            val owner = buildNamedFunction {
                source = source("logical-owner")
                moduleData = session.moduleData
                origin = CfirDeclarationOrigin.Source
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                attributes = CfirDeclarationAttributes.EMPTY
                isLocal = false
                isMut = false
                this.symbol = symbol
                name = symbol.name
                status = CfirDeclarationStatusImpl(Visibilities.Public)
                returnTypeRef = buildResolvedTypeRef { coneType = ConePrimitiveType.BOOLEAN }
                valueParameters += parameters
                this.body = body
            }
            val file = buildFile {
                source = source("logical-values.cj")
                moduleData = session.moduleData
                origin = CfirDeclarationOrigin.Source
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                attributes = CfirDeclarationAttributes.EMPTY
                name = "logical-values.cj"
                this.symbol = CfirFileSymbol()
                packageDirective = buildPackageDirective { packageFqName = FqName.ROOT; isMacroPackage = false }
                declarations += owner
            }
            assertTrue(file.imports.isEmpty())
            importBindings.record(file, emptyList())
            assertNull(inner.coneTypeOrNull)
            assertNull(outer.coneTypeOrNull)
            predicates.forEach { assertNull(it.coneTypeOrNull) }
            val resolver = CfirBodyResolveTransformer(session, ScopeSession())
            val context = resolver.context
            val analyzer = resolver.components.dataFlowAnalyzer
            val graph = context.withFile(file) {
                analyzer.enterFile(file, buildGraph = true)
                val functionGraph = context.withContainer(owner) {
                    analyzer.enterFunction(owner)
                    parameters.forEach { parameter ->
                        assertSame(owner.symbol, parameter.containingDeclarationSymbol)
                        analyzer.enterValueParameter(parameter)
                        analyzer.exitValueParameter(parameter)
                    }
                    // 不手工发送 boolean exit 或写 Bool：操作数、短路和结果值都走真实共享解析入口。
                    assertSame(body, body.transformSingle(resolver, ResolutionMode.ContextIndependent))
                    assertInstanceOf(CfirControlFlowGraphReferenceImpl::class.java, analyzer.exitFunction(owner)).controlFlowGraph
                }
                assertNotNull(analyzer.exitFile())
                functionGraph
            }
            val exits = graph.nodes.filterIsInstance<BooleanOperatorExitNode>()
            assertEquals(2, exits.size)
            assertEquals(listOf(inner, outer), exits.map { it.fir })
            val completions = exits.map { exit ->
                assertSame(graph, exit.owner)
                assertFalse(exit.isDead)
                assertTrue(exit.flowInitialized)
                assertEquals(DataFlowAnalysisState.SEMANTICS_READY, exit.dataFlowAnalysisState)
                val completion = exit.flow.getExpressionCompletion(exit.fir)
                assertSame(exit.fir, completion.event.expression)
                assertEquals(ConePrimitiveType.BOOLEAN, exit.fir.coneTypeOrNull)
                assertEquals(exit.fir.coneTypeOrNull, completion.type)
                assertNotNull(exit.leftOperandNode.flow.getExpressionCompletionOrNull(exit.fir.booleanOperatorLeft))
                assertNotNull(exit.rightOperandNode.flow.getExpressionCompletionOrNull(exit.fir.booleanOperatorRight))
                exit.flow.getImplications(completion.value).orEmpty().forEach { implication ->
                    assertSame(completion.value, implication.condition.variable)
                }
                completion
            }
            assertNotSame(completions[0].event, completions[1].event)
            val capturedInner = exits[1].leftOperandNode.flow.getExpressionCompletion(inner)
            assertSame(completions[0].event, capturedInner.event)
            assertSame(completions[0].value, capturedInner.value)
            assertTrue(exits.any { exit ->
                exit.flow.getImplications(exit.flow.getExpressionCompletion(exit.fir).value).orEmpty().isNotEmpty()
            }, "原 is-type 条件必须产生结果蕴含，不能用空事实绕过值 admission")
            assertFalse(graph.hasPendingSemanticTransfers)
        }
    }

    private fun logical(kind: CfirBinaryOpKind, left: CfirExpression, right: CfirExpression) = buildBinaryOp {
        source = source("logical-$kind")
        this.kind = kind
        this.left = left
        this.right = right
    }

    private fun source(identity: String) = object : CjBinarySourceElement(identity, null, identity) {}
}
