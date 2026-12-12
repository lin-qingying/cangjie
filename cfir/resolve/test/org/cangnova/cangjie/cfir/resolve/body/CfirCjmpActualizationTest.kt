package org.cangnova.cangjie.cfir.resolve.body

import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.declarations.CfirCjmpCounterpartMatch
import org.cangnova.cangjie.cfir.declarations.CfirCjmpDeclarationMatchResult
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationExportFacts
import org.cangnova.cangjie.cfir.declarations.exportFacts
import org.cangnova.cangjie.cfir.declarations.impl.CfirDeclarationStatusImpl
import org.cangnova.cangjie.cfir.declarations.publishCjmpMatchResult
import org.cangnova.cangjie.cfir.expressions.builder.buildFunctionCall
import org.cangnova.cangjie.cfir.references.builder.buildNamedReference
import org.cangnova.cangjie.cfir.resolve.calls.CallResolutionTestFixtures
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CfirCallableCandidateDiscovery
import org.cangnova.cangjie.cfir.resolve.providers.CfirAccessibilityResult
import org.cangnova.cangjie.cfir.resolve.providers.CfirLookupDisposition
import org.cangnova.cangjie.cfir.resolve.withExpectedType
import org.cangnova.cangjie.cfir.scopes.CfirCallableLookupProvenance
import org.cangnova.cangjie.cfir.scopes.CfirCallableLookupProvenanceScope
import org.cangnova.cangjie.cfir.scopes.CfirCallableWithLookupProvenance
import org.cangnova.cangjie.cfir.scopes.CfirScope
import org.cangnova.cangjie.cfir.scopes.impl.CfirLocalScope
import org.cangnova.cangjie.cfir.scopes.impl.withCjmpActualization
import org.cangnova.cangjie.cfir.scopes.processCallablesByNameWithLookupProvenance
import org.cangnova.cangjie.cfir.session.CfirCjmpMode
import org.cangnova.cangjie.cfir.session.CfirCjmpSettingsComponent
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.resolve.calls.tasks.ExplicitReceiverKind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

/** 真实 body 查询与 raw discovery 入口共享实际化；测试输入使用阶段已发布的 counterpart。 */
class CfirCjmpActualizationTest {
    @Test
    fun completeNameQueryIsIndependentOfOrderAndKeepsUnmatchedOverload() {
        val f = Fixture()
        for (symbols in listOf(listOf(f.common, f.specific, f.overload), listOf(f.specific, f.overload, f.common))) {
            val scope = TestScope(symbols)
            val view = scope.withCjmpActualization(f.session)
            val functions = buildList { view.processFunctionsByName(f.name, ::add) }
            val callables = buildList { view.processCallablesByName(f.name, ::add) }
            assertEquals(listOf(f.specific, f.overload), functions)
            assertEquals(functions, callables)
        }
    }

    @Test
    fun commonWithoutCollectedSpecificAndOrdinaryModeRemainVisible() {
        val f = Fixture()
        val commonOnly = TestScope(listOf(f.common)).withCjmpActualization(f.session)
        assertEquals(listOf(f.common), buildList { commonOnly.processCallablesByName(f.name, ::add) })
        f.session.register(CfirCjmpSettingsComponent::class, CfirCjmpSettingsComponent(explicitMode = CfirCjmpMode.NONE))
        val original = TestScope(listOf(f.common, f.specific))
        assertSame(original, original.withCjmpActualization(f.session))
    }

    @Test
    fun lookupProvenanceForTheSameSymbolIsNotCollapsed() {
        val f = Fixture()
        val first = CfirCallableWithLookupProvenance(f.specific, CfirCallableLookupProvenance.None)
        val second =
            CfirCallableWithLookupProvenance(
                f.specific,
                CfirCallableLookupProvenance(null, null, null, referenceContextType = ConePrimitiveType.INT64),
            )
        val entries = listOf(CfirCallableWithLookupProvenance(f.common, CfirCallableLookupProvenance.None), first, second)
        val scope =
            object : TestScope(listOf(f.common, f.specific)), CfirCallableLookupProvenanceScope {
                override fun processCallablesByNameWithLookupProvenance(
                    name: Name,
                    processor: (CfirCallableWithLookupProvenance) -> Unit,
                ) = entries.forEach(processor)
            }
        val result = buildList { scope.withCjmpActualization(f.session).processCallablesByNameWithLookupProvenance(f.name, ::add) }
        assertEquals(listOf(first, second), result)
        assertSame(first, result[0])
        assertSame(second, result[1])
    }

    @Test
    fun directQueriesKeepLexicalCutoffAndLocalVariables() {
        val f = Fixture()
        val bodyComponents = f.session.bodyResolveTransformer.components
        val tower = CfirTowerResolver(bodyComponents, bodyComponents.resolutionStageRunner)
        assertEquals(
            listOf(f.common),
            tower.findFunctionsInScopes(f.name, listOf(TestScope(listOf(f.common)), TestScope(listOf(f.specific)))),
        )
        assertEquals(
            listOf(f.specific, f.overload),
            tower.findFunctionsInScopes(f.name, listOf(TestScope(listOf(f.common, f.specific, f.overload)))),
        )
        val variable =
            CallResolutionTestFixtures.buildValueParameter(
                f.session,
                "local",
                ConePrimitiveType.INT64,
                containingDeclarationSymbol = f.specific,
            )
        val localScope = CfirLocalScope(f.session).storeVariable(variable, f.session)
        assertEquals(listOf(variable.symbol), tower.findVariablesInScopes(Name.identifier("local"), listOf(localScope)))
    }

    @Test
    fun rawPrecollectedCandidatesKeepSpecificOriginAndMetadata() {
        val f = Fixture()
        val scope = TestScope(listOf(f.common, f.specific, f.overload))
        val provenance = CfirCallableLookupProvenance(null, null, null, referenceContextType = ConePrimitiveType.INT64)
        val specific =
            f.discovery(f.specific, scope).copy(
                lookupProvenance = provenance,
                isFromCompanionObjectTypeScope = true,
                isFromOriginalTypeInPresenceOfSmartCast = true,
            )
        f.withFile {
            val result =
                checkNotNull(
                    f.components.callResolver.resolveCallFromPrecollectedCandidates(
                        f.call(),
                        withExpectedType(ConePrimitiveType.INT64),
                        listOf(f.discovery(f.common, scope), specific, f.discovery(f.overload, scope)),
                    ),
                )
            assertSame(f.specific, result.first.symbol)
            assertSame(scope, result.first.originScope)
            assertSame(provenance, result.first.lookupProvenance)
            assertEquals(true, result.first.isFromCompanionObjectTypeScope)
            assertEquals(true, result.first.isFromOriginalTypeInPresenceOfSmartCast)
        }
    }

    @Test
    fun expectedReturnCannotResurrectShadowedCommonFromRawDiscoveries() {
        val f = Fixture()
        val scope = TestScope(listOf(f.common, f.specific, f.overload))
        // raw API 接受调用方保存的类型提示；即使只有 common 的提示吻合，也不能绕过完整集合实际化。
        val common = f.discovery(f.common, scope).copy(deterministicReturnType = ConePrimitiveType.BOOLEAN)
        f.withFile {
            assertNull(
                f.components.callResolver.resolveCallFromPrecollectedCandidates(
                    f.call(),
                    withExpectedType(ConePrimitiveType.BOOLEAN),
                    listOf(common, f.discovery(f.specific, scope), f.discovery(f.overload, scope)),
                ),
            )
        }
    }

    @Test
    fun unexportedSpecificDoesNotRestoreCommonBeforeExpectedReturnSelection() {
        val f = Fixture()
        f.specific.cfir.exportFacts = CfirDeclarationExportFacts(hasUnexportedSignature = true)
        val scope = TestScope(listOf(f.common, f.specific, f.overload, f.otherOverload))
        f.withFile {
            assertNull(
                f.components.callResolver.resolveCallFromPrecollectedCandidates(
                    f.call(),
                    withExpectedType(ConePrimitiveType.INT64),
                    listOf(f.common, f.specific, f.overload, f.otherOverload).map { f.discovery(it, scope) },
                ),
            )
        }
    }

    @Test
    fun inaccessibleSpecificKeepsItsErrorWithoutRestoringCommon() {
        val f = Fixture()
        val scope = TestScope(listOf(f.common, f.specific, f.overload))
        val inaccessible = CfirAccessibilityResult.Inaccessible(f.specific, CfirLookupDisposition.REPORT_ACCESS_ERROR)
        f.withFile {
            val result =
                checkNotNull(
                    f.components.callResolver.resolveCallFromPrecollectedCandidates(
                        f.call(),
                        withExpectedType(ConePrimitiveType.INT64),
                        listOf(
                            f.discovery(f.common, scope),
                            f.discovery(f.specific, scope).copy(accessibilityResult = inaccessible),
                            f.discovery(f.overload, scope),
                        ),
                    ),
                )
            assertSame(f.specific, result.first.symbol)
            assertEquals(false, result.first.isSuccessful)
        }
    }

    @Test
    fun operatorOperandPrecollectedModeActualizesBeforeCandidateCreation() {
        val f = Fixture()
        val scope = TestScope(listOf(f.common, f.specific))
        f.withFile {
            val result =
                checkNotNull(
                    f.components.callResolver.resolveCallFromPrecollectedCandidates(
                        f.call(),
                        withExpectedType(ConePrimitiveType.INT64, isOperatorOperandInference = true),
                        listOf(f.discovery(f.common, scope), f.discovery(f.specific, scope)),
                    ),
                )
            assertSame(f.specific, result.first.symbol)
        }
    }

    private open class TestScope(
        private val functions: List<CfirNamedFunctionSymbol>,
    ) : CfirScope() {
        override fun processFunctionsByName(
            name: Name,
            processor: (CfirNamedFunctionSymbol) -> Unit,
        ) = functions.filter { it.name == name }.forEach(processor)

        override fun processCallablesByName(
            name: Name,
            processor: (CfirCallableSymbol<*>) -> Unit,
        ) = processFunctionsByName(name, processor)

        override fun withReplacedSessionOrNull(
            newSession: CfirSession,
            newScopeSession: ScopeSession,
        ): CfirScope? = null
    }

    private class Fixture {
        val session =
            CallResolutionTestFixtures.newTestSession().apply {
                register(CfirCjmpSettingsComponent::class, CfirCjmpSettingsComponent(explicitMode = CfirCjmpMode.SPECIFIC))
            }
        val name = Name.identifier("value")
        val common =
            function(ConePrimitiveType.INT64).apply {
                (cfir.status as CfirDeclarationStatusImpl).isCommon = true
            }
        val specific =
            function(ConePrimitiveType.INT64).apply {
                (cfir.status as CfirDeclarationStatusImpl).isSpecific = true
                cfir.publishCjmpMatchResult(
                    CfirCjmpDeclarationMatchResult(
                        this,
                        listOf(CfirCjmpCounterpartMatch(common, emptyMap())),
                    ),
                )
            }
        val overload = function(ConePrimitiveType.UNIT, listOf(ConePrimitiveType.BOOLEAN))
        val otherOverload = function(ConePrimitiveType.BOOLEAN, listOf(ConePrimitiveType.INT32))
        val components = CallResolutionTestFixtures.newBodyResolveComponents(session)
        private val template = CallResolutionTestFixtures.buildCallInfo(session, name.asString())

        private fun function(
            type: ConeCangJieType,
            parameterTypes: List<ConeCangJieType> = emptyList(),
        ): CfirNamedFunctionSymbol =
            CallResolutionTestFixtures.buildFunctionSymbol(session, name.asString(), type, parameterTypes).apply {
                cfir.exportFacts = CfirDeclarationExportFacts()
            }

        fun call() =
            buildFunctionCall {
                source = template.callSite.source
                calleeReference = buildNamedReference { name = this@Fixture.name }
            }

        fun discovery(
            symbol: CfirNamedFunctionSymbol,
            scope: CfirScope,
        ) = CfirCallableCandidateDiscovery(
            symbol,
            null,
            null,
            ExplicitReceiverKind.NO_EXPLICIT_RECEIVER,
            scope,
            CfirAccessibilityResult.Accessible,
            CfirCallableLookupProvenance.None,
            false,
            false,
            (symbol.cfir.returnTypeRef as org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef).coneType,
        )

        fun withFile(action: () -> Unit) =
            CallResolutionTestFixtures.newResolutionContext(session).bodyResolveContext.withFile(template.containingFile, action)
    }
}
