package org.cangnova.cangjie.cfir.analysis.tests

import org.cangnova.cangjie.cfir.analysis.tests.runners.AbstractCfirDiagnosticTestSpecBase
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithParameters2
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticWithSource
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
import org.cangnova.cangjie.cfir.session.CfirCjmpMode
import org.cangnova.cangjie.cfir.session.cangjieScopeProvider
import org.cangnova.cangjie.cfir.session.extendProvider
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterType
import org.cangnova.cangjie.cfir.symbols.constructType
import org.cangnova.cangjie.cfir.symbols.lazyDeclarationResolver
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.areFunctionParameterTypesIdentical
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.typeContext
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.source.CjSourceElement
import org.cangnova.cangjie.source.isInSameSourceTree
import org.cangnova.cangjie.test.CfirParser
import org.cangnova.cangjie.test.builders.TestConfigurationBuilder
import org.cangnova.cangjie.test.config.firHandlersStep
import org.cangnova.cangjie.test.directives.CfirDiagnosticsDirectives
import org.cangnova.cangjie.test.directives.model.DirectivesContainer
import org.cangnova.cangjie.test.frontend.CfirAnalysisHandler
import org.cangnova.cangjie.test.frontend.CfirOutputArtifact
import org.cangnova.cangjie.test.frontend.CfirOutputPartForDependsOnModule
import org.cangnova.cangjie.test.frontend.cfirDiagnosticCollectorService
import org.cangnova.cangjie.test.model.TestModule
import org.cangnova.cangjie.test.services.TestServices
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions as JupiterAssertions

/** PSI 入口运行本轮全部 SOURCE 存储成员实例化 fixture。 */
class CfirCjmpStoredMemberInstantiationTest : AbstractCfirCjmpStoredMemberInstantiationTest(CfirParser.Psi)

/** LightTree 入口继承同一组测试，逐项运行全部 SOURCE fixture。 */
class CfirCjmpStoredMemberInstantiationLightTreeTest : AbstractCfirCjmpStoredMemberInstantiationTest(CfirParser.LightTree)

/**
 * C3 语义依据：20261113-c3-generic-member-identity-probes 的 cjc 1.1.3 result.json 与 source-trace-v113.json。
 * 使用已有规格诊断管线；common/specific 模式及 SOURCE refinement 来自 fixture 的模块指令。
 * 期望只取原生已执行输入，诊断主范围采用完整类型引用、完整声明及修饰符 token。
 * 不根据声明名字、匹配指针或 common/specific 角色切换编译行为，也不在测试中重建成员表算法。
 *
 * 本轮覆盖声明泛型域 counterpart 更新、构造器及 private 补入实例副本、继承与 unmatched 晚期撞型。
 * 余额：真实 CJO roundtrip；不同 scope、private extend、不同继承路径及同声明多路径、
 * 自身 GENERIC 排除、static/非函数类别、具体 parent 与 abstract child 等未执行边界。
 * combined 输入由下方独立 SOURCE 产品套件同时核对 nominal/extend 成员与已提交的 f/g 诊断。
 * 上述其余余额不作为本套件已验证的语义。
 */
abstract class AbstractCfirCjmpStoredMemberInstantiationTest(parser: CfirParser) : AbstractCfirDiagnosticTestSpecBase(parser) {

    @Test
    fun nominalStoredOverloadsCollideAfterStringSubstitution() = runTest(ROOT + "nominalStringCollision.cj")

    @Test
    fun nominalStoredOverloadsRemainDistinctAfterInt64Substitution() = runTest(ROOT + "nominalInt64NoCollision.cj")

    @Test
    fun extendStoredOverloadsCollideOnlyAfterStringSubstitution() = runTest(ROOT + "extendStringCollision.cj")

    @Test
    fun extendStoredOverloadsRemainDistinctAfterInt64Substitution() = runTest(ROOT + "extendInt64NoCollision.cj")

    @Test
    fun constructorFixedAndGenericCandidatesCollideAfterMarkerSubstitution() = runTest(ROOT + "constructorMarkerCollision.cj")

    @Test
    fun constructorExactCounterpartUpdateDoesNotCreateDuplicateCandidate() = runTest(ROOT + "constructorExactCounterpartNoCollision.cj")

    @Test
    fun constructorFixedAndGenericCandidatesRemainDistinctForInt64() = runTest(ROOT + "constructorInt64NoCollision.cj")

    @Test
    fun inheritedStoredCounterpartAndFixedDefaultCollideAfterMarkerSubstitution() = runTest(ROOT + "inheritedCounterpartMarkerCollision.cj")

    @Test
    fun privateNominalMembersAreReaddedBeforeInt64CollisionCheck() = runTest(ROOT + "privateNominalInt64Collision.cj")

    @Test
    fun privateNominalMembersRemainDistinctAfterInt32Substitution() = runTest(ROOT + "privateNominalInt32NoCollision.cj")

    @Test
    fun unmatchedNominalMemberStillParticipatesInLateStringCollision() = runTest(ROOT + "unmatchedNominalStringCollision.cj")

    @Test
    fun unmatchedExtendMemberStillParticipatesInLateStringCollision() = runTest(ROOT + "unmatchedExtendStringCollision.cj")

    private companion object {
        const val ROOT = "cfir/analysis-tests/testData/diagnostics2/common-specific/stored-member-instantiation/"
    }
}

/** 两种前端消费同一原始 combined fixture，不经过 CJO 写入侧。 */
class CfirCjmpStoredMemberInstantiationPublicationLightTreeTest :
    AbstractCfirCjmpStoredMemberInstantiationPublicationTest(CfirParser.LightTree)

class CfirCjmpStoredMemberInstantiationPublicationPsiTest : AbstractCfirCjmpStoredMemberInstantiationPublicationTest(CfirParser.Psi)

/** SOURCE refinement 产物同时验证两个独立语义容器及其正式 pending 提交结果。 */
abstract class AbstractCfirCjmpStoredMemberInstantiationPublicationTest(
    parser: CfirParser,
) : AbstractCfirDiagnosticTestSpecBase(parser) {
    override fun configure(builder: TestConfigurationBuilder) {
        super.configure(builder)
        builder.firHandlersStep {
            useHandlers(::CombinedStoredMemberInstantiationHandler)
        }
    }

    @Test
    fun nominalAndExtendContainersKeepBothPublishedCollisionsAndCompleteStoredMembers() =
        runTest(
            "cfir/analysis-tests/testData/diagnostics2/common-specific/e2e/" +
                "cjmpSpecificGroupFiltersCommonOverloadsDuringInstantiation.cj",
        )
}

/** 只消费规格框架已经构建、解析并提交的 SOURCE 模块图，不重建匹配或碰撞算法。 */
private class CombinedStoredMemberInstantiationHandler(
    testServices: TestServices,
) : CfirAnalysisHandler(testServices) {
    override val directiveContainers: List<DirectivesContainer> = emptyList()
    private var checkedModules = 0

    override fun processModule(
        module: TestModule,
        info: CfirOutputArtifact,
    ) {
        if (module.directives[CfirDiagnosticsDirectives.CJMP_MODE].single() != CfirCjmpMode.SPECIFIC) return
        val specific = info.partsForDependsOnModules.single { it.module === module }
        // 与 CfirDiagnosticCollectorService 相同的流水线外读取边界；测试 resolver 只检查
        // transform 内的请求资格，不执行解析。这里读取已完成的 SOURCE 表，保持原声明产品不变。
        specific.session.lazyDeclarationResolver.disableLazyResolveContractChecksInside {
            inspectModule(module, info)
        }
    }

    private fun inspectModule(
        module: TestModule,
        info: CfirOutputArtifact,
    ) {
        val specific = info.partsForDependsOnModules.single { it.module === module }
        val common =
            info.partsForDependsOnModules.single {
                it.module.directives[CfirDiagnosticsDirectives.CJMP_MODE].single() == CfirCjmpMode.COMMON
            }
        val specificFile =
            specific.firFilesByTestFile
                .filterKeys { !it.isAdditional }
                .values
                .single()
        val commonFile =
            common.firFilesByTestFile
                .filterKeys { !it.isAdditional }
                .values
                .single()
        JupiterAssertions.assertNotSame(common.session, specific.session)
        JupiterAssertions.assertTrue(commonFile.moduleData in specificFile.moduleData.refinementDependencies)
        val diagnosticsByFile = testServices.cfirDiagnosticCollectorService.getFrontendDiagnosticsForModule(info)
        JupiterAssertions.assertTrue(diagnosticsByFile.getValue(commonFile).none { it.severity.isError })
        val diagnostics =
            diagnosticsByFile
                .getValue(specificFile)
                .filter { it.severity.isError }
                .map {
                    JupiterAssertions.assertEquals("CFIR_GENERIC_INSTANTIATION_CAUSES_AMBIGUOUS_FUNCTIONS", it.factoryName)
                    JupiterAssertions.assertInstanceOf(CjDiagnosticWithSource::class.java, it)
                }
        val owner = specificFile.declarations.filterIsInstance<CfirClassDeclaration>().single()
        val commonOwner = commonFile.declarations.filterIsInstance<CfirClassDeclaration>().single()
        val extend = specificFile.declarations.filterIsInstance<CfirExtend>().single()
        val commonExtend = commonFile.declarations.filterIsInstance<CfirExtend>().single()
        val specificF = owner.declarations.filterIsInstance<CfirNamedFunction>().single()
        val specificG = extend.declarations.filterIsInstance<CfirNamedFunction>().single()
        val commonFunctions = commonOwner.declarations.filterIsInstance<CfirNamedFunction>()
        val commonExtensionFunctions = commonExtend.declarations.filterIsInstance<CfirNamedFunction>()
        val commonGenericF = commonFunctions.single { it.parameterType() is ConeTypeParameterType }
        val commonFixedF = commonFunctions.single { it.parameterType() !is ConeTypeParameterType }
        val commonGenericG = commonExtensionFunctions.single { it.parameterType() is ConeTypeParameterType }
        val commonFixedG = commonExtensionFunctions.single { it.parameterType() !is ConeTypeParameterType }
        val functions = commonFunctions + commonExtensionFunctions + specificF + specificG
        val originalParameterTypes = functions.map { it.parameterType() }
        val stringType = commonFixedF.parameterType()
        val genericType = owner.symbol.constructType(owner.typeParameters.map { it.symbol.constructType() })
        val stringReceiver = owner.symbol.constructType(listOf(stringType))
        val int64Receiver = owner.symbol.constructType(listOf(ConePrimitiveType.INT64))
        val extends = specific.session.extendProvider.getExtendsForClass(owner.symbol.classId)
        JupiterAssertions.assertEquals(listOf(extend), specific.session.instantiationExtendOwners(extends))
        val extendOwner =
            CfirMemberScopeOwner.ExtendInstantiation(
                extend,
                specific.session.instantiationRelatedMemberExtends(
                    extend,
                    extends,
                    checkNotNull(specific.session.memberOwnerAccessContext(extend)),
                ),
            )
        val extendType = checkNotNull(extend.extendedTypeRef.coneTypeOrNull)
        val extensionScope =
            specific.session.cangjieScopeProvider
                .getGenericInstantiationMemberScopes(
                    owner.symbol,
                    specific.session,
                    specific.scopeSession,
                    extendType,
                    extendType,
                    extendOwner,
                    CfirCjmpMemberScopeView.CJMP_INSTANTIATION,
                ).substituted
        val genericF = memberTable(specific, owner, "f", genericType)
        val genericG = extensionScope.functionInstantiationTable(Name.identifier("g"))
        val genericMembers = listOf(genericF.members, genericG.members)

        repeat(2) {
            val stringF =
                genericF.projectStoredFunctionTypes(
                    substitutorByMap(mapOf(owner.typeParameters.single().symbol to stringType), specific.session),
                    genericF.members.first().baseScope,
                )
            val int64F =
                genericF.projectStoredFunctionTypes(
                    substitutorByMap(mapOf(owner.typeParameters.single().symbol to ConePrimitiveType.INT64), specific.session),
                    genericF.members.first().baseScope,
                )
            val stringG =
                genericG.projectStoredFunctionTypes(
                    checkNotNull(findExtendDeclarationSubstitution(specific.session, extend, stringReceiver)).substitutor,
                    extensionScope,
                )
            val int64G =
                genericG.projectStoredFunctionTypes(
                    checkNotNull(findExtendDeclarationSubstitution(specific.session, extend, int64Receiver)).substitutor,
                    extensionScope,
                )
            assertMemberProducts(specific, genericF, stringF, int64F, specificF, commonFixedF, commonGenericF)
            assertMemberProducts(specific, genericG, stringG, int64G, specificG, commonFixedG, commonGenericG)
            JupiterAssertions.assertEquals(4, diagnostics.size, diagnostics.joinToString { it.renderMessage() })

            val triggers =
                specificFile.declarations
                    .filterIsInstance<CfirNamedFunction>()
                    .single { it.name.asString() == "instantiateStringMembers" }
                    .valueParameters
                    .map { checkNotNull(it.returnTypeRef.source) }
            JupiterAssertions.assertEquals(2, triggers.size)
            JupiterAssertions.assertNotEquals(
                triggers[0].startOffset to triggers[0].endOffset,
                triggers[1].startOffset to triggers[1].endOffset,
            )
            for (trigger in triggers) {
                val atTrigger =
                    diagnostics.filter {
                        val source = JupiterAssertions.assertInstanceOf(CjSourceElement::class.java, it.element)
                        source.isInSameSourceTree(trigger) &&
                            it.firstRange.startOffset == trigger.startOffset && it.firstRange.endOffset == trigger.endOffset
                    }
                JupiterAssertions.assertEquals(2, atTrigger.size)
                JupiterAssertions.assertEquals(
                    setOf(Name.identifier("f"), Name.identifier("g")),
                    atTrigger.map { parameter(it).b }.toSet(),
                )
                atTrigger.forEach { diagnostic ->
                    JupiterAssertions.assertEquals("GenericGroupBox<String>", parameter(diagnostic).a.toString())
                    val candidates =
                        when (parameter(diagnostic).b) {
                            Name.identifier("f") -> listOf(specificF, commonFixedF)
                            Name.identifier("g") -> listOf(specificG, commonFixedG)
                            else -> error("Unexpected member diagnostic: ${diagnostic.renderMessage()}")
                        }
                    assertNotesBelongTo(diagnostic, candidates)
                }
            }
            JupiterAssertions.assertEquals(originalParameterTypes, functions.map { it.parameterType() })
            JupiterAssertions.assertEquals(genericMembers[0], memberTable(specific, owner, "f", genericType).members)
            JupiterAssertions.assertEquals(genericMembers[1], extensionScope.functionInstantiationTable(Name.identifier("g")).members)
            JupiterAssertions.assertSame(
                diagnosticsByFile,
                testServices.cfirDiagnosticCollectorService.getFrontendDiagnosticsForModule(info),
            )
        }
        checkedModules++
    }

    override fun processAfterAllModules(someAssertionWasFailed: Boolean) {
        JupiterAssertions.assertEquals(1, checkedModules, "必须验收一次真实 SOURCE refinement 产品")
    }

    private fun memberTable(
        part: CfirOutputPartForDependsOnModule,
        owner: CfirClassDeclaration,
        name: String,
        type: ConeCangJieType,
    ): CfirFunctionInstantiationTable =
        part.session.cangjieScopeProvider
            .getGenericInstantiationMemberScopes(
                owner.symbol,
                part.session,
                part.scopeSession,
                type,
                type,
                CfirMemberScopeOwner.NominalInstantiation,
                CfirCjmpMemberScopeView.CJMP_INSTANTIATION,
            ).substituted
            .functionInstantiationTable(Name.identifier(name))

    private fun assertMemberProducts(
        part: CfirOutputPartForDependsOnModule,
        generic: CfirFunctionInstantiationTable,
        string: CfirFunctionInstantiationTable,
        int64: CfirFunctionInstantiationTable,
        specific: CfirNamedFunction,
        commonFixed: CfirNamedFunction,
        commonGeneric: CfirNamedFunction,
    ) {
        JupiterAssertions.assertTrue(specific.status.isSpecific)
        JupiterAssertions.assertTrue(commonFixed.status.isCommon)
        val expected = setOf(specific.symbol, commonFixed.symbol)
        for (table in listOf(generic, string, int64)) {
            JupiterAssertions.assertEquals(2, table.members.size)
            JupiterAssertions.assertEquals(expected, table.members.map { it.declaration }.toSet())
            JupiterAssertions.assertFalse(table.members.any { it.declaration === commonGeneric.symbol })
            JupiterAssertions.assertTrue(table.members.none { it.hasOwnGeneric || it.isStatic })
        }
        JupiterAssertions.assertEquals(
            listOf(specific.parameterType()),
            generic.members.single { it.declaration === specific.symbol }.parameterTypes,
        )
        JupiterAssertions.assertEquals(
            listOf(commonFixed.parameterType()),
            generic.members.single { it.declaration === commonFixed.symbol }.parameterTypes,
        )

        fun identical(table: CfirFunctionInstantiationTable): Boolean =
            areFunctionParameterTypesIdentical(
                table.members[0].parameterTypes,
                table.members[1].parameterTypes,
                ConeSubstitutor.Empty,
                ConeSubstitutor.Empty,
                part.session.typeContext,
            )

        JupiterAssertions.assertFalse(identical(generic))
        JupiterAssertions.assertTrue(identical(string))
        JupiterAssertions.assertFalse(identical(int64))
        JupiterAssertions.assertTrue(string.members.all { it.parameterTypes == listOf(commonFixed.parameterType()) })
        JupiterAssertions.assertEquals(
            listOf(ConePrimitiveType.INT64),
            int64.members.single { it.declaration === specific.symbol }.parameterTypes,
        )
        JupiterAssertions.assertEquals(
            listOf(commonFixed.parameterType()),
            int64.members.single { it.declaration === commonFixed.symbol }.parameterTypes,
        )
    }

    private fun assertNotesBelongTo(
        diagnostic: CjDiagnosticWithSource,
        functions: List<CfirNamedFunction>,
    ) {
        JupiterAssertions.assertEquals(2, diagnostic.relatedInformation.size)
        val notes =
            diagnostic.relatedInformation.map { note ->
                JupiterAssertions.assertEquals("found candidate", note.message)
                JupiterAssertions.assertInstanceOf(CjSourceElement::class.java, note.element)
            }
        functions.forEach { function ->
            val source = checkNotNull(function.source)
            JupiterAssertions.assertEquals(
                1,
                notes.count {
                    it.isInSameSourceTree(source) && it.startOffset >= source.startOffset && it.endOffset <= source.endOffset
                },
            )
        }
    }

    private fun CfirNamedFunction.parameterType(): ConeCangJieType = checkNotNull(valueParameters.single().returnTypeRef.coneTypeOrNull)

    private fun parameter(diagnostic: CjDiagnosticWithSource): CjDiagnosticWithParameters2<*, *> =
        JupiterAssertions.assertInstanceOf(CjDiagnosticWithParameters2::class.java, diagnostic)
}
