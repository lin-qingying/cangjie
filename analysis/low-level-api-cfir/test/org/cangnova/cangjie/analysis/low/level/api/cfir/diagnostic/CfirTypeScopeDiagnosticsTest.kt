package org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostic

import org.cangnova.cangjie.analysis.low.level.api.cfir.api.DiagnosticCheckerFilter
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.collectDiagnosticsForFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.configurators.analysisApiCfirSourceTestConfigurator
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolutionFacadeForTest
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
import org.cangnova.cangjie.cfir.types.ConeLookupTagBasedType
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.symbols.constructType
import org.cangnova.cangjie.cfir.types.type
import org.cangnova.cangjie.cfir.types.CfirErrorTypeRef
import org.cangnova.cangjie.cfir.diagnostic.ConeMemberNotImportedError
import org.cangnova.cangjie.cfir.session.cangjieScopeProvider
import org.cangnova.cangjie.cfir.scopes.impl.CfirClassMemberScopeKind
import org.cangnova.cangjie.cfir.symbols.CfirConstructorSymbol
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

/** 验证按声明惰性解析时保留官方类体名称遮蔽。 */
class CfirTypeScopeDiagnosticsTest : AbstractAnalysisApiExecutionTest("analysis/low-level-api-cfir/testData/diagnostics/typeScope") {
    override val configurator = analysisApiCfirSourceTestConfigurator(analyseInDependentSession = false)

    /** 首次成员查询必须先完成必需注解身份；随后 TYPES 不得重新生成 mirror 默认 init。 */
    @Test
    fun javaMirrorConstructorShapes(mainFile: CjFile) {
        val facade = mainFile.getResolutionFacadeForTest()
        val file = mainFile.getOrBuildCfirFile(facade)
        val session = facade.useSiteCfirSession
        val scopes = facade.getScopeSessionFor(session)
        val classes = file.declarations.filterIsInstance<CfirClass>()
        assertEquals(3, classes.size)
        for ((owner, expectedCount) in classes.zip(listOf(0, 1, 1))) {
            val scope =
                session.cangjieScopeProvider.getUseSiteMemberScope(
                    owner.symbol,
                    session,
                    scopes,
                    scopeKind = CfirClassMemberScopeKind.USE_SITE,
                    memberRequiredPhase = CfirResolvePhase.TYPES,
                )
            val constructors = mutableListOf<CfirConstructorSymbol>()
            scope.processDeclaredConstructors(constructors::add)
            assertEquals(expectedCount, constructors.size, owner.name.asString())
            owner.symbol.lazyResolveToPhase(CfirResolvePhase.TYPES)
            assertEquals(expectedCount, owner.declarations.filterIsInstance<CfirConstructor>().count { !it.status.isStatic })
            assertSame(
                scope,
                session.cangjieScopeProvider.getUseSiteMemberScope(
                    owner.symbol,
                    session,
                    scopes,
                    scopeKind = CfirClassMemberScopeKind.USE_SITE,
                    memberRequiredPhase = CfirResolvePhase.TYPES,
                ),
            )
        }
        for (owner in classes.take(2)) {
            val error = owner.superTypeRefs.filterIsInstance<CfirErrorTypeRef>().single()
            assertEquals("java.lang.JObject", (error.diagnostic as ConeMemberNotImportedError).memberName.asString())
        }
        val diagnostics = mainFile.collectDiagnosticsForFile(facade, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS)
        assertEquals(
            listOf(
                "CFIR_JAVA_MIRROR_INTEROPLIB_MUST_BE_IMPORTED",
                "CFIR_JAVA_MIRROR_INTEROPLIB_MUST_BE_IMPORTED",
                "CFIR_MEMBER_NOT_IMPORTED",
                "CFIR_MEMBER_NOT_IMPORTED",
            ).sorted(),
            diagnostics.map { it.factoryName }.sorted(),
        )
    }

    @Test
    fun classHeaderBeforeBody(mainFile: CjFile) {
        val diagnostics = mainFile.collectDiagnosticsForFile(mainFile.getResolutionFacadeForTest(),
            DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS)
        assertEquals(emptyList<String>(), diagnostics.map { it.factoryName })
    }

    @Test
    fun nestedFunctionTypeShadow(mainFile: CjFile) {
        val diagnostics = mainFile.collectDiagnosticsForFile(mainFile.getResolutionFacadeForTest(),
            DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS)
        val notTypes = diagnostics.filter { it.factoryName == "CFIR_NOT_A_TYPE" }
        assertEquals(1, notTypes.size, diagnostics.joinToString { it.factoryName })
        assertEquals(mainFile.text.indexOf("x: Bound") + "x: ".length,
            notTypes.single().textRanges.single().startOffset)
    }

    @Test
    fun redeclaredConstructorOwners(mainFile: CjFile) {
        val file = mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest())
        val classes = file.declarations.filterIsInstance<CfirClass>()
        assertEquals(2, classes.size)
        for (owner in classes) {
            val constructor = owner.declarations.filterIsInstance<CfirConstructor>().single()
            constructor.lazyResolveToPhase(CfirResolvePhase.TYPES)
            val type = constructor.returnTypeRef.coneTypeOrNull as ConeLookupTagBasedType
            assertEquals(owner.typeParameters.single().symbol.constructType(), type.typeArguments.single().type)
        }
    }

    @Test
    fun declaredMemberTypeShadow(mainFile: CjFile) {
        val diagnostics = mainFile.collectDiagnosticsForFile(mainFile.getResolutionFacadeForTest(),
            DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS)
        val notTypes = diagnostics.filter { it.factoryName == "CFIR_NOT_A_TYPE" }
        assertEquals(4, notTypes.size, diagnostics.joinToString { it.factoryName })
        val text = mainFile.text
        val expectedOffsets = listOf("WrappedJob: Job", "s: Schedule", "w: Job", "j: Job").map { fragment ->
            text.indexOf(fragment) + fragment.indexOf(": ") + 2
        }.sorted()
        assertEquals(expectedOffsets, notTypes.flatMap { it.textRanges }.map { it.startOffset }.sorted())
    }
}
