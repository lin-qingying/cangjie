package org.cangnova.cangjie.cfir.analysis.tests

import org.cangnova.cangjie.CjInMemoryTextSourceFile
import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithParameters2
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithSource
import org.cangnova.cangjie.cfir.diagnostics.impl.DiagnosticsCollectorImpl
import org.cangnova.cangjie.cfir.pipeline.buildRecordableCfirFromCjFiles
import org.cangnova.cangjie.cfir.pipeline.buildRecordableCfirViaLightTree
import org.cangnova.cangjie.cfir.pipeline.runCheckers
import org.cangnova.cangjie.cfir.pipeline.runResolution
import org.cangnova.cangjie.cfir.resolve.providers.findExtendDeclarationSubstitution
import org.cangnova.cangjie.cfir.resolve.providers.memberOwnerAccessContext
import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor
import org.cangnova.cangjie.cfir.resolve.substitution.substitutorByMap
import org.cangnova.cangjie.cfir.scopes.CfirFunctionInstantiationTable
import org.cangnova.cangjie.cfir.scopes.CfirMemberScopeOwner
import org.cangnova.cangjie.cfir.scopes.impl.CfirCjmpMemberScopeView
import org.cangnova.cangjie.cfir.scopes.instantiationExtendOwners
import org.cangnova.cangjie.cfir.scopes.instantiationRelatedMemberExtends
import org.cangnova.cangjie.cfir.scopes.projectStoredFunctionTypes
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.cangjieScopeProvider
import org.cangnova.cangjie.cfir.session.extendProvider
import org.cangnova.cangjie.cfir.symbols.constructType
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.areFunctionParameterTypesIdentical
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.type
import org.cangnova.cangjie.cfir.types.typeContext
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.source.CjSourceElement
import org.cangnova.cangjie.source.isInSameSourceTree
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions as JupiterAssertions

/** 两种 raw 前端分别执行同一组正式发布、成员身份和跨文件触发点断言。 */
class CfirGenericInstantiationPublicationLightTreeTest : AbstractCfirGenericInstantiationPublicationTest(true)

class CfirGenericInstantiationPublicationPsiTest : AbstractCfirGenericInstantiationPublicationTest(false)

/** 通过生产构建、解析和 checker 入口验证主诊断，独立核对未被删减的成员表。 */
abstract class AbstractCfirGenericInstantiationPublicationTest(
    private val useLightTree: Boolean,
) : AbstractCfirAnalysisResolveTest() {
    @BeforeEach
    fun setUpFixture() = setUp()

    @AfterEach
    fun tearDownFixture() = tearDown()

    @Test
    fun independentTriggersKeepTheFirstPairAndAllMemberInputs() {
        val text =
            resolveTestDataPath("cfir/analysis-tests/testData/llt/generics/instantiation_diagnostic_publication.cj")
                .readText(Charsets.UTF_8)
                .replace("\r\n", "\n")
                .replace(Regex("<![^>]*!>|<!>"), "")
        val resolved = resolveFiles(mapOf("publication.cj" to text))
        val file = resolved.files.single()
        val g = file.declarations.filterIsInstance<CfirClassDeclaration>().single { it.name.asString() == "G" }
        val h = file.declarations.filterIsInstance<CfirClassDeclaration>().single { it.name.asString() == "H" }
        val originalFunctions =
            (g.declarations + h.declarations).filterIsInstance<CfirNamedFunction>()
        val originalTypes =
            originalFunctions.map { function -> function.valueParameters.map { it.returnTypeRef.coneTypeOrNull } }
        val tables =
            listOf(
                memberTable(resolved, g, "foo"),
                memberTable(resolved, g, "bar"),
                memberTable(resolved, h, "foo"),
            )
        val members = tables.map { it.members.toList() }
        JupiterAssertions.assertEquals(listOf(2, 2, 3), members.map { it.size })

        repeat(2) {
            val diagnostics = collect(resolved, listOf(file))
            JupiterAssertions.assertEquals(3, diagnostics.size, diagnostics.joinToString { it.renderMessage() })
            val gDiagnostics = diagnostics.filter { parameter(it).a.toString() == "G<Int64>" }
            val hDiagnostic = diagnostics.single { parameter(it).a.toString() == "H<Int64, Int64>" }
            JupiterAssertions.assertEquals(2, gDiagnostics.size)
            JupiterAssertions.assertNotEquals(gDiagnostics[0].firstRange, gDiagnostics[1].firstRange)
            gDiagnostics.forEach { diagnostic ->
                JupiterAssertions.assertEquals(Name.identifier("bar"), parameter(diagnostic).b)
                assertNotesBelongTo(
                    diagnostic,
                    g.declarations.filterIsInstance<CfirNamedFunction>().filter { it.name.asString() == "bar" },
                )
            }
            JupiterAssertions.assertEquals(Name.identifier("foo"), parameter(hDiagnostic).b)
            val hFunctions = h.declarations.filterIsInstance<CfirNamedFunction>()
            assertNotesBelongTo(hDiagnostic, listOf(hFunctions.first(), hFunctions.last()))

            originalFunctions.forEachIndexed { index, function ->
                JupiterAssertions.assertSame(
                    function,
                    (g.declarations + h.declarations).filterIsInstance<CfirNamedFunction>()[index],
                )
                JupiterAssertions.assertEquals(
                    originalTypes[index],
                    function.valueParameters.map { it.returnTypeRef.coneTypeOrNull },
                )
            }
            tables.forEachIndexed { index, table ->
                JupiterAssertions.assertEquals(members[index], table.members)
            }
            // 代换表按存储成员生成投影视图；重查核对完整载荷和其中的原始声明身份。
            JupiterAssertions.assertEquals(members[0], memberTable(resolved, g, "foo").members)
            JupiterAssertions.assertEquals(members[1], memberTable(resolved, g, "bar").members)
            JupiterAssertions.assertEquals(members[2], memberTable(resolved, h, "foo").members)
        }
    }

    /** 普通 nominal 与 extend 各发布自己的首 pair；同一引用不会把两个语义容器合成一条。 */
    @Test
    fun nominalAndOrdinaryExtendPublishBothContainersAtOneTrigger() {
        val text =
            """
            class Mixed<T> {
                public func foo(value: T): Unit {}
                public func foo(value: Int64): Unit {}
            }
            extend<U> Mixed<U> {
                public func bar(value: U): Unit {}
                public func bar(value: Int64): Unit {}
            }
            func conflicting(value: Mixed<Int64>): Unit {}
            func valid(value: Mixed<String>): Unit {}
            """.trimIndent()
        val resolved = resolveFiles(mapOf("ordinary-containers.cj" to text))
        val file = resolved.files.single()
        val owner = file.declarations.filterIsInstance<CfirClassDeclaration>().single()
        val extend = file.declarations.filterIsInstance<CfirExtend>().single()
        val nominalFunctions = owner.declarations.filterIsInstance<CfirNamedFunction>()
        val extensionFunctions = extend.declarations.filterIsInstance<CfirNamedFunction>()
        val originalFunctions = nominalFunctions + extensionFunctions
        val originalTypes = originalFunctions.map { function -> function.valueParameters.map { it.returnTypeRef.coneTypeOrNull } }
        val extends = resolved.session.extendProvider.getExtendsForClass(owner.symbol.classId)
        JupiterAssertions.assertEquals(listOf(extend), resolved.session.instantiationExtendOwners(extends))
        val extendOwner =
            CfirMemberScopeOwner.ExtendInstantiation(
                extend,
                resolved.session.instantiationRelatedMemberExtends(
                    extend,
                    extends,
                    checkNotNull(resolved.session.memberOwnerAccessContext(extend)),
                ),
            )
        val extendType = checkNotNull(extend.extendedTypeRef.coneTypeOrNull)
        val extensionScope =
            resolved.session.cangjieScopeProvider
                .getGenericInstantiationMemberScopes(
                    owner.symbol,
                    resolved.session,
                    resolved.scopeSession,
                    extendType,
                    extendType,
                    extendOwner,
                    CfirCjmpMemberScopeView.CJMP_INSTANTIATION,
                ).substituted
        val nominal = memberTable(resolved, owner, "foo")
        val extension = extensionScope.functionInstantiationTable(Name.identifier("bar"))
        JupiterAssertions.assertEquals(nominalFunctions.map { it.symbol }.toSet(), nominal.members.map { it.declaration }.toSet())
        JupiterAssertions.assertEquals(extensionFunctions.map { it.symbol }.toSet(), extension.members.map { it.declaration }.toSet())
        val originalMembers = listOf(nominal.members, extension.members)
        val functions = file.declarations.filterIsInstance<CfirNamedFunction>()
        val conflictingParameter = functions.single { it.name.asString() == "conflicting" }.valueParameters.single()
        val validParameter = functions.single { it.name.asString() == "valid" }.valueParameters.single()
        val conflictingType = checkNotNull(conflictingParameter.returnTypeRef.coneTypeOrNull)
        val validType = checkNotNull(validParameter.returnTypeRef.coneTypeOrNull)
        val trigger = checkNotNull(conflictingParameter.returnTypeRef.source)

        fun identical(table: CfirFunctionInstantiationTable): Boolean {
            JupiterAssertions.assertEquals(2, table.members.size)
            return areFunctionParameterTypesIdentical(
                table.members[0].parameterTypes,
                table.members[1].parameterTypes,
                ConeSubstitutor.Empty,
                ConeSubstitutor.Empty,
                resolved.session.typeContext,
            )
        }

        repeat(2) {
            val diagnostics = collect(resolved, listOf(file))
            JupiterAssertions.assertEquals(2, diagnostics.size, diagnostics.joinToString { it.renderMessage() })
            JupiterAssertions.assertEquals(
                setOf(Name.identifier("foo"), Name.identifier("bar")),
                diagnostics.map { parameter(it).b }.toSet(),
            )
            diagnostics.forEach { diagnostic ->
                JupiterAssertions.assertEquals("Mixed<Int64>", parameter(diagnostic).a.toString())
                JupiterAssertions.assertEquals(trigger.startOffset, diagnostic.firstRange.startOffset)
                JupiterAssertions.assertEquals(trigger.endOffset, diagnostic.firstRange.endOffset)
                val source = JupiterAssertions.assertInstanceOf(CjSourceElement::class.java, diagnostic.element)
                JupiterAssertions.assertTrue(source.isInSameSourceTree(trigger))
                assertNotesBelongTo(
                    diagnostic,
                    if (parameter(diagnostic).b == Name.identifier("foo")) nominalFunctions else extensionFunctions,
                )
            }
            JupiterAssertions.assertFalse(identical(nominal))
            JupiterAssertions.assertFalse(identical(extension))
            for ((type, expectedCollision) in listOf(conflictingType to true, validType to false)) {
                // 晚期实例化只代换原存储表，不能重建已经按 actual 签名归并的 declaration 表。
                val nominalSubstitution =
                    substitutorByMap(
                        owner.typeParameters.zip(type.typeArguments).associate { (parameter, argument) ->
                            parameter.symbol to argument.type
                        },
                        resolved.session,
                    )
                JupiterAssertions.assertEquals(
                    expectedCollision,
                    identical(nominal.projectStoredFunctionTypes(nominalSubstitution, nominal.members.first().baseScope)),
                )
                val substitution = checkNotNull(findExtendDeclarationSubstitution(resolved.session, extend, type))
                val projected = extension.projectStoredFunctionTypes(substitution.substitutor, extensionScope)
                JupiterAssertions.assertEquals(expectedCollision, identical(projected))
                JupiterAssertions.assertEquals(
                    extensionFunctions.map { it.symbol }.toSet(),
                    projected.members.map { it.declaration }.toSet(),
                )
            }
            JupiterAssertions.assertEquals(
                originalTypes,
                originalFunctions.map { function -> function.valueParameters.map { it.returnTypeRef.coneTypeOrNull } },
            )
            JupiterAssertions.assertEquals(originalMembers[0], memberTable(resolved, owner, "foo").members)
            JupiterAssertions.assertEquals(originalMembers[1], extensionScope.functionInstantiationTable(Name.identifier("bar")).members)
        }
    }

    /** 两个继承实例保留不同 structType；notes 仍是官方 OrderedDeclSet 的物理声明集合。 */
    @Test
    fun sharedPhysicalDeclarationKeepsBothInstantiationInputsAndOneNote() {
        val text =
            """
            interface I<T> {
                func foo(value: T): Unit {}
            }
            open class Base<T> <: I<T> {}
            class G<T> <: Base<T> & I<Int64> {}
            main() {
                let result = G<Int64>()
                0
            }
            """.trimIndent()
        val resolved = resolveFiles(mapOf("shared.cj" to text))
        val file = resolved.files.single()
        val owner = file.declarations.filterIsInstance<CfirClassDeclaration>().single { it.name.asString() == "G" }
        val table = memberTable(resolved, owner, "foo")
        val declarations = table.members.map { it.declaration }
        val identities = table.members.map { it.identity }
        val ownerTypes = table.members.map { it.structType }
        JupiterAssertions.assertEquals(2, table.members.size)
        JupiterAssertions.assertEquals(1, declarations.toSet().size)
        JupiterAssertions.assertEquals(2, identities.toSet().size)
        JupiterAssertions.assertEquals(2, ownerTypes.toSet().size)
        val members = table.members.toList()

        val diagnostic = collect(resolved, listOf(file)).single()
        JupiterAssertions.assertEquals(Name.identifier("foo"), parameter(diagnostic).b)
        val note = diagnostic.relatedInformation.single()
        JupiterAssertions.assertEquals("found candidate", note.message)
        val noteSource = JupiterAssertions.assertInstanceOf(CjSourceElement::class.java, note.element)
        JupiterAssertions.assertEquals("foo", text.substring(noteSource.startOffset, noteSource.endOffset))
        JupiterAssertions.assertEquals(members, table.members)
        JupiterAssertions.assertEquals(members, memberTable(resolved, owner, "foo").members)
    }

    /**
     * 只检查首文件；它的实例化成员通过嵌套类型进入另一 SOURCE 声明。
     * 两个文件的真实触发范围刻意相同，必须由源码树身份区分，而不是由 analyzer 轮次区分。
     */
    @Test
    fun oneFileCheckerRetainsEqualRangesFromDifferentSourceTrees() {
        val first =
            """
            class G<T> {
                public func foo(value: T): Unit {}
                public func foo(value: Int64): Unit {}
                public func nested(value: Box<A<Int64>>): Unit {}
            }
            func entry(value: G<Int64>): Unit {}
            """.trimIndent()
        val second =
            """
            class Box<U> {}
            class A<T> {
                public func bar(value: T): Unit {}
                public func bar(value: Int64): Unit {}
                public func nested(value: A<Int64>): Unit {}
            }
            """.trimIndent()
        val firstOffset = first.indexOf("G<Int64>")
        val secondOffset = second.indexOf("A<Int64>")
        JupiterAssertions.assertTrue(firstOffset > secondOffset)
        val paddedSecond = " ".repeat(firstOffset - secondOffset) + second
        val resolved = resolveFiles(linkedMapOf("first.cj" to first, "second.cj" to paddedSecond))
        val firstFile = resolved.files.single { it.name == "first.cj" }
        val secondFile = resolved.files.single { it.name == "second.cj" }
        val diagnostics = collect(resolved, listOf(firstFile))
        JupiterAssertions.assertEquals(
            2,
            diagnostics.size,
            diagnostics.joinToString { "${it.renderMessage()} at ${it.firstRange}" },
        )
        JupiterAssertions.assertEquals(diagnostics[0].firstRange, diagnostics[1].firstRange)
        JupiterAssertions.assertEquals(firstOffset, diagnostics[0].firstRange.startOffset)
        JupiterAssertions.assertEquals(firstOffset + "G<Int64>".length, diagnostics[0].firstRange.endOffset)
        val sources = diagnostics.map { JupiterAssertions.assertInstanceOf(CjSourceElement::class.java, it.element) }
        JupiterAssertions.assertTrue(sources.any { it.isInSameSourceTree(checkNotNull(firstFile.source)) })
        JupiterAssertions.assertTrue(sources.any { it.isInSameSourceTree(checkNotNull(secondFile.source)) })
        JupiterAssertions.assertFalse(sources[0].isInSameSourceTree(sources[1]))
    }

    private fun assertNotesBelongTo(
        diagnostic: CjDiagnosticWithSource,
        functions: List<CfirNamedFunction>,
    ) {
        JupiterAssertions.assertEquals(functions.size, diagnostic.relatedInformation.size)
        val declarations = functions.map { checkNotNull(it.source) }
        val notes =
            diagnostic.relatedInformation.map { note ->
                JupiterAssertions.assertEquals("found candidate", note.message)
                JupiterAssertions.assertInstanceOf(CjSourceElement::class.java, note.element)
            }
        declarations.forEach { declaration ->
            JupiterAssertions.assertEquals(
                1,
                notes.count {
                    it.isInSameSourceTree(declaration) &&
                        it.startOffset >= declaration.startOffset && it.endOffset <= declaration.endOffset
                },
            )
        }
    }

    private fun parameter(diagnostic: CjDiagnosticWithSource): CjDiagnosticWithParameters2<*, *> =
        JupiterAssertions.assertInstanceOf(CjDiagnosticWithParameters2::class.java, diagnostic)

    private fun collect(
        resolved: ResolvedFiles,
        files: List<CfirFile>,
    ): List<CjDiagnosticWithSource> {
        val collector = DiagnosticsCollectorImpl()
        resolved.session.runCheckers(resolved.scopeSession, files, collector, MppCheckerKind.Platform)
        val errors = collector.diagnostics.filter { it.severity.isError }
        JupiterAssertions.assertTrue(
            errors.all { it.factoryName == "CFIR_GENERIC_INSTANTIATION_CAUSES_AMBIGUOUS_FUNCTIONS" },
            errors.joinToString { "${it.factoryName}: ${it.renderMessage()}" },
        )
        return errors.map { JupiterAssertions.assertInstanceOf(CjDiagnosticWithSource::class.java, it) }
    }

    private fun memberTable(
        resolved: ResolvedFiles,
        owner: CfirClassDeclaration,
        name: String,
        selfType: ConeCangJieType = owner.symbol.constructType(owner.typeParameters.map { it.symbol.constructType() }),
    ): CfirFunctionInstantiationTable =
        resolved.session.cangjieScopeProvider
            .getGenericInstantiationMemberScopes(
                owner.symbol,
                resolved.session,
                resolved.scopeSession,
                selfType,
                selfType,
                CfirMemberScopeOwner.NominalInstantiation,
                CfirCjmpMemberScopeView.CJMP_INSTANTIATION,
            ).substituted
            .functionInstantiationTable(Name.identifier(name))

    private fun resolveFiles(sources: Map<String, String>): ResolvedFiles {
        val session = createTestSession()
        val raw =
            if (useLightTree) {
                session.buildRecordableCfirViaLightTree(
                    sources.map { (name, text) -> CjInMemoryTextSourceFile(name, "generic-publication/$name", text) },
                )
            } else {
                session.buildRecordableCfirFromCjFiles(
                    sources.map { (name, text) -> createCjFile(name.removeSuffix(".cj"), text) },
                )
            }
        val (scopeSession, files) = session.runResolution(raw)
        return ResolvedFiles(session, scopeSession, files)
    }

    private data class ResolvedFiles(
        val session: CfirSession,
        val scopeSession: ScopeSession,
        val files: List<CfirFile>,
    )
}
