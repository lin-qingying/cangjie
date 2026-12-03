package org.cangnova.cangjie.cfir.resolve.body

import org.cangnova.cangjie.LanguageVersionSettingsImpl
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.SessionHolder
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.common.CfirPlatform
import org.cangnova.cangjie.cfir.common.CfirSourceModuleData
import org.cangnova.cangjie.cfir.copy.CfirOwnedAttributeRemapper
import org.cangnova.cangjie.cfir.copy.CfirOwnedGraphCopyContext
import org.cangnova.cangjie.cfir.copy.CfirTypeRefRemapper
import org.cangnova.cangjie.cfir.copy.deepCopyOwnedGraphs
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirOwnedGraphAnalysisState
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.builder.buildFile
import org.cangnova.cangjie.cfir.declarations.builder.buildNamedFunction
import org.cangnova.cangjie.cfir.declarations.builder.buildPackageDirective
import org.cangnova.cangjie.cfir.declarations.impl.CfirDeclarationStatusImpl
import org.cangnova.cangjie.cfir.declarations.ownedGraphAnalysisState
import org.cangnova.cangjie.cfir.declarations.requireOwnedGraphAnalysisReady
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.expressions.CfirLiteralExpression
import org.cangnova.cangjie.cfir.expressions.CfirLiteralKind
import org.cangnova.cangjie.cfir.expressions.builder.buildBlock
import org.cangnova.cangjie.cfir.expressions.builder.buildLiteralExpression
import org.cangnova.cangjie.cfir.resolve.dfa.CfirControlFlowGraphReferenceImpl
import org.cangnova.cangjie.cfir.resolve.dfa.CfirResolvedGraphOwnerContext
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.DataFlowAnalysisState
import org.cangnova.cangjie.cfir.resolve.providers.CfirProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirProviderImpl
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProvider
import org.cangnova.cangjie.cfir.resolve.services.CfirImportBindingStore
import org.cangnova.cangjie.cfir.resolve.transformers.ReturnTypeCalculatorForFullBodyResolve
import org.cangnova.cangjie.cfir.resolve.transformers.body.resolve.BodyResolveContext
import org.cangnova.cangjie.cfir.scopes.CfirScope
import org.cangnova.cangjie.cfir.session.CfirBuiltinTypes
import org.cangnova.cangjie.cfir.session.CfirLanguageSettingsComponent
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.symbols.CfirFileSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.TypeComponents
import org.cangnova.cangjie.cfir.types.builder.buildResolvedTypeRef
import org.cangnova.cangjie.descriptors.Modality
import org.cangnova.cangjie.descriptors.Visibilities
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.platform.CangJiePlatforms
import org.cangnova.cangjie.source.CjBinarySourceElement
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CfirResolvedGraphAnalysisRebuilderTest : SessionHolder {
    override val session: CfirSession = TestSession()
    private val module =
        CfirSourceModuleData(
            name = Name.identifier("owned-analysis-rebuild-test"),
            dependencies = emptyList(),
            refinementDependencies = emptyList(),
            targetPlatform = CangJiePlatforms.defaultCangJiePlatform,
            platform = CfirPlatform.DEFAULT,
        )
    private val importBindings = CfirImportBindingStore()

    init {
        module.bindSession(session)
        session.register(CfirModuleData::class, module)
        session.register(
            CfirLanguageSettingsComponent::class,
            CfirLanguageSettingsComponent(LanguageVersionSettingsImpl.DEFAULT),
        )
        session.register(TypeComponents::class, TypeComponents(session))
        session.register(CfirBuiltinTypes::class, CfirBuiltinTypes())
        session.register(CfirImportBindingStore::class, importBindings)
        val provider = CfirProviderImpl(session)
        session.register(CfirProvider::class, provider)
        session.register(CfirSymbolProvider::class, provider.symbolProvider)
    }

    @Test
    fun simpleResolvedFunctionRebuildPublishesFreshOwnedAnalysisReadiness() {
        val function =
            buildNamedFunction {
                source = source("simple-owner")
                moduleData = module
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                origin = CfirDeclarationOrigin.Source
                attributes = CfirDeclarationAttributes.EMPTY
                isLocal = false
                isMut = false
                symbol = CfirNamedFunctionSymbol(CallableId(FqName("ownedanalysis"), Name.identifier("simpleOwner")))
                name = symbol.name
                status = CfirDeclarationStatusImpl().resolved(Visibilities.Public, Modality.FINAL)
                returnTypeRef = buildResolvedTypeRef { coneType = ConePrimitiveType.UNIT }
                body =
                    buildBlock {
                        source = source("simple-body")
                        coneTypeOrNull = ConePrimitiveType.UNIT
                        statements +=
                            buildLiteralExpression {
                                source = source("unit")
                                kind = CfirLiteralKind.UNIT
                                value = Unit
                                coneTypeOrNull = ConePrimitiveType.UNIT
                            }
                    }
            }
        val file =
            buildFile {
                source = source("simple-file")
                moduleData = module
                resolvePhase = CfirResolvePhase.BODY_RESOLVE
                origin = CfirDeclarationOrigin.Source
                attributes = CfirDeclarationAttributes.EMPTY
                name = "simple.cj"
                symbol = CfirFileSymbol()
                packageDirective =
                    buildPackageDirective {
                        packageFqName = FqName("ownedanalysis")
                        isMacroPackage = false
                    }
                declarations += function
            }
        importBindings.record(file, emptyList())

        val inputGraph = analyze(function, file)
        val originalLiteral = function.body!!.statements.single() as CfirLiteralExpression
        val originalGraphReference = function.controlFlowGraphReference
        assertTrue(inputGraph.nodes.any { it.fir === originalLiteral })
        assertTrue(inputGraph.nodes.all { it.dataFlowAnalysisState == DataFlowAnalysisState.SEMANTICS_READY })
        assertFalse(inputGraph.hasPendingSemanticTransfers)

        val originalPhase = function.resolvePhase
        val originalSource = function.source
        val originalReturnType = (function.returnTypeRef as CfirResolvedTypeRef).coneType
        val copy =
            deepCopyOwnedGraphs(
                listOf(function),
                object : CfirTypeRefRemapper {
                    override fun remapType(
                        type: ConeCangJieType,
                        context: CfirOwnedGraphCopyContext,
                    ): ConeCangJieType = type

                    // 当前 fixture 没有包含 scope 的 candidate；同 session 的域外 scope 显式借用。
                    override fun remapScope(
                        scope: CfirScope,
                        context: CfirOwnedGraphCopyContext,
                    ): CfirScope = scope
                },
                attributes,
            )
        val fresh = copy.getCopied(function)
        assertNotSame(function, fresh)
        assertSame(originalSource, fresh.source)
        assertEquals(originalPhase, fresh.resolvePhase)
        assertSame(originalReturnType, (fresh.returnTypeRef as CfirResolvedTypeRef).coneType)
        assertNull(fresh.controlFlowGraphReference)
        assertTrue(fresh in copy.resolvedDeclarationsRequiringAnalysisRebuild)
        assertEquals(CfirOwnedGraphAnalysisState.PENDING, fresh.ownedGraphAnalysisState)

        val completed = CfirResolvedGraphAnalysisRebuilder.rebuild(copy, CfirResolvedGraphOwnerContext(listOf(file)))

        assertEquals(CfirOwnedGraphAnalysisState.COMPLETE, fresh.ownedGraphAnalysisState)
        val rebuiltGraph = (fresh.controlFlowGraphReference as CfirControlFlowGraphReferenceImpl).controlFlowGraph
        val rebuiltLiteral = requireNotNull(fresh.body).statements.single()
        assertNotSame(originalGraphReference, fresh.controlFlowGraphReference)
        assertNotSame(inputGraph, rebuiltGraph)
        assertSame(fresh, rebuiltGraph.declaration)
        assertNotSame(originalLiteral, rebuiltLiteral)
        assertTrue(rebuiltGraph.nodes.any { it.fir === rebuiltLiteral })
        assertSame(originalGraphReference, function.controlFlowGraphReference)
        assertSame(inputGraph, (function.controlFlowGraphReference as CfirControlFlowGraphReferenceImpl).controlFlowGraph)
        copy.requireAnalysisReady()
        fresh.requireOwnedGraphAnalysisReady()
        assertSame(fresh.controlFlowGraphReference, completed.graphOf(fresh))
    }

    private fun analyze(
        function: CfirNamedFunction,
        file: CfirFile,
    ) = BodyResolveContext(ReturnTypeCalculatorForFullBodyResolve.Default, CfirDataFlowAnalyzerContext()).let { context ->
        val analyzer = CfirDataFlowAnalyzer(this, context)
        context.withFile(file) {
            analyzer.enterFile(file, buildGraph = true)
            context.withContainer(function) {
                analyzer.enterFunction(function)
                val body = requireNotNull(function.body)
                analyzer.enterBlock(body)
                analyzer.exitLiteralExpression(body.statements.single() as CfirLiteralExpression)
                analyzer.exitBlock(body)
                function.replaceControlFlowGraphReference(requireNotNull(analyzer.exitFunction(function)))
            }
            requireNotNull(analyzer.exitFile())
        }
        (function.controlFlowGraphReference as CfirControlFlowGraphReferenceImpl).controlFlowGraph
    }

    private val attributes =
        object : CfirOwnedAttributeRemapper {
            override fun collectOwnedChildren(
                key: String,
                value: Any,
                visit: (CfirElement) -> Unit,
            ) {
                error("Fixture has no extension attribute: $key")
            }

            override fun copyAttribute(
                key: String,
                value: Any,
                context: CfirOwnedGraphCopyContext,
            ): Any = error("Fixture has no extension attribute: $key")
        }

    private class TestSession : CfirSession(Kind.Source)

    private fun source(identity: String) = object : CjBinarySourceElement(identity, null, identity) {}
}
