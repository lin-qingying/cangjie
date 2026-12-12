package org.cangnova.cangjie.cfir.analysis.tests

import org.cangnova.cangjie.annotations.CangjieAnnotationIdentity
import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.diagnostic.ConeMemberNotImportedError
import org.cangnova.cangjie.cfir.diagnostics.CjRegisteredDiagnosticFactoriesStorage
import org.cangnova.cangjie.cfir.resolve.cjmp.CfirCjmpMatchRunner
import org.cangnova.cangjie.cfir.resolve.providers.CfirCompositeSymbolProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolNamesProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProviderInternals
import org.cangnova.cangjie.cfir.resolve.providers.DEPENDENCIES_SYMBOL_PROVIDER_QUALIFIED_KEY
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.resolve.transformers.CfirTransformerBasedResolveProcessor
import org.cangnova.cangjie.cfir.resolve.transformers.runSupertypeResolvePhaseForNonLocalClassLikeDeclaration
import org.cangnova.cangjie.cfir.session.CfirBuiltinTypes
import org.cangnova.cangjie.cfir.session.CfirCjmpBatchFamilyAggregate
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.phaseResolverRegistry
import org.cangnova.cangjie.cfir.session.registerResolveComponents
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertySymbol
import org.cangnova.cangjie.cfir.types.CfirErrorTypeRef
import org.cangnova.cangjie.cfir.types.classId
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** 必需身份通过真实源码及依赖符号解析，不能以注解短名改变声明形状。 */
class CfirCompilerRequiredAnnotationsTest : AbstractCfirAnalysisResolveTest() {
    @BeforeEach
    fun setUpFixture() = setUp()

    @AfterEach
    fun tearDownFixture() = tearDown()

    @Test
    fun eagerMirrorKeepsExplicitConstructorAndMissingSuperclassAcrossReplay() {
        val session = createTestSession()
        val file =
            createCjFile(
                "mirrorConstructors",
                """
                package mirror_shapes
                @JavaMirror
                public open class Empty {}
                @JavaMirror
                public open class Explicit { public init() }
                public class StaticOnly { static init() {} }
                @JavaMirror
                public class Derived <: Explicit { public init() }
                """.trimIndent(),
            ).toCfirFile(session)
        session.register(CfirBuiltinTypes::class, CfirBuiltinTypes())
        session.registerResolveComponents(diagnosticFactoriesStorage = CjRegisteredDiagnosticFactoriesStorage())
        for (phase in listOf(CfirResolvePhase.IMPORTS, CfirResolvePhase.SUPER_TYPES)) {
            val processor = session.phaseResolverRegistry.getProcessor(phase) as CfirTransformerBasedResolveProcessor
            processor.beforePhase()
            try {
                processor.processFile(file)
            } finally {
                processor.afterPhase()
            }
        }
        val classes = file.declarations.filterIsInstance<CfirClass>()
        assertEquals(
            listOf(0, 1, 1, 1),
            classes.map { owner ->
                owner.declarations.filterIsInstance<CfirConstructor>().count { !it.status.isStatic }
            },
        )
        for (owner in classes.take(2)) {
            assertMissingJObject(owner)
            owner.runSupertypeResolvePhaseForNonLocalClassLikeDeclaration(session, ScopeSession(), file)
            assertMissingJObject(owner)
        }
        resolveToPhase(file, session, CfirResolvePhase.BODY_RESOLVE)
        assertEquals(
            listOf(0, 1, 1, 1),
            classes.map { owner ->
                owner.declarations.filterIsInstance<CfirConstructor>().count { !it.status.isStatic }
            },
        )
        val superclass =
            classes
                .last()
                .superTypeRefs
                .single()
                .coneTypeOrNull
                ?.classId
        assertEquals("mirror_shapes.Explicit", superclass?.asSingleFqName()?.asString())
    }

    @Test
    fun platformAliasAndQualifiedIdentityUseRealDependencyTypes() {
        val library = createTestSession()
        val libraryFile =
            createCjFile(
                "platformAnnotations",
                """
                package interoplib.interop
                @Annotation
                public class JavaMirror { public const init() {} }
                """.trimIndent(),
            ).toCfirFile(library)
        resolveToPhase(libraryFile, library, CfirResolvePhase.BODY_RESOLVE)
        val session = withDependency(library)
        val file =
            createCjFile(
                "platformConsumers",
                """
                package platform_consumers
                import interoplib.interop.JavaMirror as Mirror
                import interoplib.interop as Interop
                @Mirror
                public open class Aliased {}
                @Interop.JavaMirror
                public open class Qualified {}
                """.trimIndent(),
            ).toCfirFile(session)
        resolveToPhase(file, session, CfirResolvePhase.BODY_RESOLVE)
        for (owner in file.declarations.filterIsInstance<CfirClass>()) {
            val annotation = owner.annotations.single()
            assertTrue(
                annotation.annotationIdentity is CangjieAnnotationIdentity.PlatformDerived,
                "${owner.name}: ${annotation.annotationIdentity}, ${annotation.annotationSourceName}, " +
                    "${annotation.typeRef.coneTypeOrNull}",
            )
            assertEquals(0, owner.declarations.filterIsInstance<CfirConstructor>().size)
            assertMissingJObject(owner)
        }
    }

    @Test
    fun forcedCustomHomonymKeepsOrdinaryConstructorAndSuperclass() {
        val library = createTestSession()
        val libraryFile =
            createCjFile(
                "customAnnotations",
                """
                package custom
                @Annotation
                public class JavaMirror { public const init() {} }
                """.trimIndent(),
            ).toCfirFile(library)
        resolveToPhase(libraryFile, library, CfirResolvePhase.BODY_RESOLVE)
        val session = withDependency(library)
        val file =
            createCjFile(
                "customConsumer",
                """
                package custom_consumer
                import custom.JavaMirror as CustomMirror
                @!CustomMirror
                public class Ordinary {}
                """.trimIndent(),
            ).toCfirFile(session)
        resolveToPhase(file, session, CfirResolvePhase.BODY_RESOLVE)
        val owner = file.declarations.filterIsInstance<CfirClass>().single()
        assertTrue(owner.annotations.single().annotationIdentity is CangjieAnnotationIdentity.Custom)
        assertEquals(1, owner.declarations.filterIsInstance<CfirConstructor>().size)
        assertTrue(
            owner.superTypeRefs.none {
                it is CfirErrorTypeRef && it.diagnostic is ConeMemberNotImportedError
            },
        )
    }

    @Test
    fun importedJObjectIsTheActualImplicitSuperclass() {
        val library = createTestSession()
        val libraryFile =
            createCjFile(
                "javaObject",
                """
                package java.lang
                public open class JObject {}
                """.trimIndent(),
            ).toCfirFile(library)
        resolveToPhase(libraryFile, library, CfirResolvePhase.BODY_RESOLVE)
        val session = withDependency(library)
        val file =
            createCjFile(
                "mirrorWithDependency",
                """
                package mirror_with_dependency
                @JavaMirror
                public open class Mirror {}
                """.trimIndent(),
            ).toCfirFile(session)
        resolveToPhase(file, session, CfirResolvePhase.BODY_RESOLVE)
        val owner = file.declarations.filterIsInstance<CfirClass>().single()
        val superclass =
            owner.superTypeRefs
                .single()
                .coneTypeOrNull
                ?.classId
        assertEquals("java.lang.JObject", superclass?.asSingleFqName()?.asString())
        assertEquals(0, owner.declarations.filterIsInstance<CfirConstructor>().size)
    }

    @Test
    fun nominalGroupDoesNotEnumerateUnrelatedDependencyDeclarations() {
        val session = createTestSession()
        val file =
            createCjFile(
                "nominalGroup",
                """
                package nominal_group
                public class Owner { public let value: Int64 = 1 }
                """.trimIndent(),
            ).toCfirFile(session)
        resolveToPhase(file, session, CfirResolvePhase.BODY_RESOLVE)
        val owner = file.declarations.filterIsInstance<CfirClass>().single()
        session.register(DEPENDENCIES_SYMBOL_PROVIDER_QUALIFIED_KEY, ClassLookupOnlyProvider(session.symbolProvider))
        val aggregate =
            CfirCjmpBatchFamilyAggregate(session) { declaration, ownerFacts, mode ->
                CfirCjmpMatchRunner.prepareDeclaration(declaration, session, ownerFacts, matchingMode = mode)
            }
        aggregate.structureFor(owner)
        val snapshot = aggregate.matchingGroupFor(owner)
        assertEquals(
            owner.declarations.map { it.symbol }.toSet(),
            snapshot.mergedDeclarationsFor(owner).map { it.symbol }.toSet(),
        )
    }

    /** 真实 provider 保留 ClassId 查询，nominal 分组访问包级名字或 callable 时立即暴露错误。 */
    @OptIn(CfirSymbolProviderInternals::class)
    private class ClassLookupOnlyProvider(
        private val delegate: CfirSymbolProvider,
    ) : CfirSymbolProvider(delegate.session) {
        override val symbolNamesProvider =
            object : CfirSymbolNamesProvider() {
                override val hasSpecificClassifierPackageNamesComputation: Boolean =
                    delegate.symbolNamesProvider.hasSpecificClassifierPackageNamesComputation

                override val hasSpecificCallablePackageNamesComputation: Boolean =
                    delegate.symbolNamesProvider.hasSpecificCallablePackageNamesComputation

                override fun getPackageNames(): Set<String>? = delegate.symbolNamesProvider.getPackageNames()

                override fun getTopLevelClassifierNamesInPackage(packageFqName: FqName): Set<Name>? =
                    error("Nominal group must query classifiers by ClassId")

                override fun getTopLevelCallableNamesInPackage(packageFqName: FqName): Set<Name>? =
                    error("Nominal group must not enumerate callable names")
            }

        override fun getClassLikeSymbolByClassId(classId: ClassId): CfirClassLikeSymbol<*>? = delegate.getClassLikeSymbolByClassId(classId)

        override fun getClassLikeSymbolsByClassId(classId: ClassId): List<CfirClassLikeSymbol<*>> =
            delegate.getClassLikeSymbolsByClassId(classId)

        override fun getTopLevelCallableSymbolsTo(
            destination: MutableList<CfirCallableSymbol<*>>,
            packageFqName: FqName,
            name: Name,
        ): Unit = error("Nominal group must not load unrelated callables")

        override fun getTopLevelFunctionSymbolsTo(
            destination: MutableList<CfirNamedFunctionSymbol>,
            packageFqName: FqName,
            name: Name,
        ): Unit = error("Nominal group must not load unrelated functions")

        override fun getTopLevelPropertySymbolsTo(
            destination: MutableList<CfirPropertySymbol>,
            packageFqName: FqName,
            name: Name,
        ): Unit = error("Nominal group must not load unrelated properties")

        override fun hasPackage(fqName: FqName): Boolean = delegate.hasPackage(fqName)
    }

    /** 与生产 factory 一样，把当前 source/builtin 和 dependency provider 放在同一组合层。 */
    private fun withDependency(library: CfirSession): CfirSession =
        createTestSession().also {
            it.register(DEPENDENCIES_SYMBOL_PROVIDER_QUALIFIED_KEY, library.symbolProvider)
            val primaryProviders = (it.symbolProvider as CfirCompositeSymbolProvider).providers
            it.register(CfirSymbolProvider::class, CfirCompositeSymbolProvider(it, primaryProviders + library.symbolProvider))
        }

    private fun assertMissingJObject(owner: CfirClass) {
        val error = owner.superTypeRefs.filterIsInstance<CfirErrorTypeRef>().single()
        assertEquals("java.lang.JObject", (error.diagnostic as ConeMemberNotImportedError).memberName.asString())
        assertEquals(1, owner.superTypeRefs.size)
    }
}
