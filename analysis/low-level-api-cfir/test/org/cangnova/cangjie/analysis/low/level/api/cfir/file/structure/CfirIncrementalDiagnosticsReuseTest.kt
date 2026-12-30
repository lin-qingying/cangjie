@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

package org.cangnova.cangjie.analysis.low.level.api.cfir.file.structure

import com.intellij.mock.MockProject
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.api.platform.modification.CaElementModificationType
import org.cangnova.cangjie.analysis.api.platform.modification.CaSourceModificationLocality
import org.cangnova.cangjie.analysis.api.standalone.projectStructure.AnalysisApiServiceRegistrar
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.DiagnosticCheckerFilter
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.collectDiagnosticsForFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getDiagnostics
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.resolveToCfirSymbol
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.BeforeElementDiagnosticCollectionHandler
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.DiagnosticCollectionFailures
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.beforeElementDiagnosticCollectionHandler
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirSession
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirSessionConfigurator
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.configurators.analysisApiCfirModifiablePsiSourceTestConfigurator
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolutionFacadeForTest
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolvableSessionForTest
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.analysis.test.framework.projectStructure.CjTestModule
import org.cangnova.cangjie.analysis.test.framework.test.configurators.AnalysisApiTestServiceRegistrar
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.analysis.collectors.DiagnosticCollectionPhase
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnostic
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticFactoryN
import org.cangnova.cangjie.cfir.diagnostics.CjPsiDiagnostic
import org.cangnova.cangjie.psi.CjClass
import org.cangnova.cangjie.psi.CjConstantExpression
import org.cangnova.cangjie.psi.CjDeclaration
import org.cangnova.cangjie.psi.CjExtend
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjNameReferenceExpression
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjPsiFactory
import org.cangnova.cangjie.source.CjPsiSourceElement
import org.cangnova.cangjie.test.services.TestServices
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.IdentityHashMap

/**
 * 显式签名函数的正文编辑只重跑受影响声明的 checker，未修改声明保留已收集诊断及惰性状态。
 *
 * 局部性依据官方 PollutionAnalyzer.cpp:563–566 的显式类型正文污染边界。诊断计数沿用
 * AbstractDiagnosticTraversalCounterTest 的生产 session 配置扩展与 before-element 钩子，
 * 不以 body 对象相同或耗时阈值代替真实 checker 遍历证据。
 */
class CfirIncrementalDiagnosticsReuseTest :
    AbstractAnalysisApiExecutionTest(
        "analysis/low-level-api-cfir/testData/incrementalDiagnosticsReuse",
    ) {
    override val configurator = analysisApiCfirModifiablePsiSourceTestConfigurator(analyseInDependentSession = false)

    override val additionalServiceRegistrars: List<AnalysisApiServiceRegistrar<TestServices>>
        get() = super.additionalServiceRegistrars + DiagnosticCounterRegistrar

    /**
     * 回归锁：查询单个函数内元素的直接诊断时，`RootStructureElement` / `ClassDiagnosticRetriever` /
     * `ExtendDiagnosticRetriever` 的 `forceBodyResolve` 必须跳过独立子声明，不得把同文件其他顶层函数、
     * 类成员或 `extend` 成员提前拉进 `BODY_RESOLVE`。
     */
    @Test
    fun singleElementDiagnosticsDoNotForceSiblingBodyResolve(mainFile: CjFile) {
        val facade = mainFile.getResolutionFacadeForTest()
        val cfirFile = mainFile.getOrBuildCfirFile(facade)
        val firstCfir = cfirFile.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "first" }
        val secondCfir = cfirFile.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "second" }
        val boxCfir =
            cfirFile.declarations.filterIsInstance<org.cangnova.cangjie.cfir.declarations.CfirClass>().single {
                it.name.asString() ==
                    "Box"
            }
        val boxMemberCfir = boxCfir.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "member" }
        val extendCfir = cfirFile.declarations.filterIsInstance<org.cangnova.cangjie.cfir.declarations.CfirExtend>().single()
        val extendMemberCfir = extendCfir.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "extMember" }

        val firstPsi = mainFile.declarations.filterIsInstance<CjNamedFunction>().single { it.name == "first" }
        val badLiteral = PsiTreeUtil.findChildrenOfType(firstPsi, org.cangnova.cangjie.psi.CjStringTemplateExpression::class.java).single()

        val diagnostics = badLiteral.getDiagnostics(facade, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS)
        assertTrue(
            diagnostics.any { it.factoryName == CfirErrors.TYPE_MISMATCH.name },
            "单元素查询必须返回 `first` 内的 TYPE_MISMATCH，实际为: ${diagnostics.map { it.factoryName }}",
        )
        assertEquals(CfirResolvePhase.BODY_RESOLVE, firstCfir.resolvePhase)
        assertTrue(
            secondCfir.resolvePhase < CfirResolvePhase.BODY_RESOLVE,
            "查询 `first` 不得触发兄弟函数 `second` 的 BODY_RESOLVE，实际 phase=${secondCfir.resolvePhase}",
        )
        assertTrue(
            boxMemberCfir.resolvePhase < CfirResolvePhase.BODY_RESOLVE,
            "查询 `first` 不得触发类成员 `Box.member` 的 BODY_RESOLVE，实际 phase=${boxMemberCfir.resolvePhase}",
        )
        assertTrue(
            extendMemberCfir.resolvePhase < CfirResolvePhase.BODY_RESOLVE,
            "查询 `first` 不得触发 extend 成员 `Box.extMember` 的 BODY_RESOLVE，实际 phase=${extendMemberCfir.resolvePhase}",
        )
    }

    /** 连续两次增长前方正文，后方类型错误保留原始 PSI 与新范围，只有修改函数重跑常规 checker。 */
    @Test
    fun followingDiagnosticsMoveWithoutRecheckingUnchangedFunctions(mainFile: CjFile) {
        val session = mainFile.getResolvableSessionForTest()
        val file = mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest())
        val declarations =
            file
                .declarations
                .filterIsInstance<CfirNamedFunction>()
                .associateBy { it.name.asString() }
        assertEquals(setOf("first", "second", "third"), declarations.keys)
        val handler = requireNotNull(session.beforeElementDiagnosticCollectionHandler) as DiagnosticCounter
        val first =
            mainFile
                .declarations
                .filterIsInstance<CjNamedFunction>()
                .single { it.name == "first" }
        val third =
            mainFile
                .declarations
                .filterIsInstance<CjNamedFunction>()
                .single { it.name == "third" }
        val errorPsi =
            PsiTreeUtil
                .findChildrenOfType(third, CjConstantExpression::class.java)
                .single { it.text == "1" }
        val initial = typeMismatch(collect(mainFile, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS))
        assertSame(errorPsi, initial.psiElement)
        assertEquals(errorPsi.textRange, initial.textRanges.single())
        assertTrue(declarations.values.all { handler.runs(it) > 0 }, "首轮常规诊断必须实际遍历全部函数")
        var expectedOffset = initial.textRanges.single().startOffset

        val edits =
            listOf(
                "{ 42000 }",
                "{\n    let result: Int64 = 8400000\n    return result\n}",
            )
        for (bodyText in edits) {
            val before = declarations.mapValues { handler.runs(it.value) }
            val previousBodyLength = requireNotNull(first.bodyExpression).textLength
            replaceBody(mainFile, first, bodyText)
            expectedOffset += requireNotNull(first.bodyExpression).textLength - previousBodyLength
            assertEquals(before, declarations.mapValues { handler.runs(it.value) }, "来源迁移不能预热 checker")
            assertSame(session, mainFile.getResolvableSessionForTest())
            assertSame(file, mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest()))

            val diagnostic = typeMismatch(collect(mainFile, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS))
            assertSame(errorPsi, diagnostic.psiElement, "未修改函数的诊断仍绑定真实编辑入口中的同一 PSI")
            assertSame(mainFile, diagnostic.psiFile)
            assertEquals(expectedOffset, diagnostic.textRanges.single().startOffset)
            assertEquals(errorPsi.textRange, diagnostic.textRanges.single())
            assertEquals(before.getValue("first") + 1, handler.runs(declarations.getValue("first")))
            assertEquals(before.getValue("second"), handler.runs(declarations.getValue("second")))
            assertEquals(before.getValue("third"), handler.runs(declarations.getValue("third")))

            val after = declarations.mapValues { handler.runs(it.value) }
            typeMismatch(collect(mainFile, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS))
            assertEquals(after, declarations.mapValues { handler.runs(it.value) }, "同代重复诊断请求复用完成结果")
        }
    }

    /** 从未执行的 extra checker 必须保持惰性，不能在迁移已收集 default 结果时提前运行。 */
    @Test
    fun unrequestedExtraCheckersRemainLazyAcrossBodyReplacement(mainFile: CjFile) {
        val session = mainFile.getResolvableSessionForTest()
        val file = mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest())
        val declarations =
            file
                .declarations
                .filterIsInstance<CfirNamedFunction>()
                .associateBy { it.name.asString() }
        assertEquals(setOf("first", "second", "third"), declarations.keys)
        val handler = requireNotNull(session.beforeElementDiagnosticCollectionHandler) as DiagnosticCounter
        val first =
            mainFile
                .declarations
                .filterIsInstance<CjNamedFunction>()
                .single { it.name == "first" }
        assertTrue(collect(mainFile, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS).isEmpty())
        val before = declarations.mapValues { handler.runs(it.value) }
        assertTrue(before.values.all { it > 0 })

        replaceBody(mainFile, first, "{\n    let result: Int64 = 42000\n    return result\n}")
        assertEquals(before, declarations.mapValues { handler.runs(it.value) }, "迁移不能计算未请求的 default 或 extra")
        assertTrue(collect(mainFile, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS).isEmpty())
        val afterDefault = declarations.mapValues { handler.runs(it.value) }
        assertEquals(before.getValue("first") + 1, afterDefault.getValue("first"))
        assertEquals(before.getValue("second"), afterDefault.getValue("second"))
        assertEquals(before.getValue("third"), afterDefault.getValue("third"))
        assertSame(session, mainFile.getResolvableSessionForTest())
        assertSame(file, mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest()))

        collect(mainFile, DiagnosticCheckerFilter.ONLY_EXTRA_CHECKERS)
        val afterExtra = declarations.mapValues { handler.runs(it.value) }
        declarations.keys.forEach { name ->
            assertEquals(afterDefault.getValue(name) + 1, afterExtra.getValue(name), "首次 extra 请求必须实际检查 $name")
        }
        collect(mainFile, DiagnosticCheckerFilter.ONLY_EXTRA_CHECKERS)
        assertEquals(afterExtra, declarations.mapValues { handler.runs(it.value) }, "重复 extra 请求复用本代完成结果")
    }

    /** A 的完成诊断引用 B 的冲突声明，B 的正文换代只迁移相关位置，不重新检查 A。 */
    @Test
    fun crossFileRelatedInformationMovesWithoutRecheckingOwner(
        mainFile: CjFile,
        mainModule: CjTestModule,
    ) {
        assertCrossFileRelatedInformationMoves(mainFile, mainModule, queryBetweenEdits = true)
    }

    /** 连续两代 B 编辑不查询 A 的诊断，最后一次查询必须直接得到当前相关位置与原 checker 计数。 */
    @Test
    fun deferredCrossFileRelatedInformationUsesTheLatestSource(
        mainFile: CjFile,
        mainModule: CjTestModule,
    ) {
        assertCrossFileRelatedInformationMoves(mainFile, mainModule, queryBetweenEdits = false)
    }

    /** 实际 operator 工厂使用声明 PSI 定位；前方正文增长后，名称与返回类型范围都读取当前代次。 */
    @Test
    fun declarationAnchoredOperatorDiagnosticsMoveAcrossBodyEdits(mainFile: CjFile) {
        val session = mainFile.getResolvableSessionForTest()
        val first = mainFile.declarations.filterIsInstance<CjNamedFunction>().single()
        val classes = mainFile.declarations.filterIsInstance<CjClass>().associateBy { it.name }
        val immutable = mainFile.declarations.filterIsInstance<CjExtend>().single()
        val expected: List<Pair<CjDiagnosticFactoryN, CjNamedFunction>> =
            listOf(
                CfirErrors.INVALID_SUBSCRIPT_ASSIGN_PARAMETER_NUM to memberFunction(classes.getValue("MissingIndex")),
                CfirErrors.INVALID_SUBSCRIPT_ASSIGN_RETURN to memberFunction(classes.getValue("WrongReturn")),
                CfirErrors.EXTEND_IMMUTABLE_INDEX_ASSIGNMENT to memberFunction(immutable),
            )
        val initial = collect(mainFile, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS)
        val originalRanges =
            expected.associate { (factory, declaration) ->
                val diagnostic = initial.single { it.factory === factory }
                assertSame(declaration, diagnostic.psiElement, "工厂必须接收真实声明而不是 offsets-only 的局部片段")
                val range = operatorDiagnosticRange(factory, declaration)
                assertEquals(listOf(range), diagnostic.textRanges)
                factory to range
            }
        var displacement = 0
        val edits =
            listOf(
                "{ 42000 }",
                "{\n    let result: Int64 = 8400000\n    return result\n}",
            )
        for (bodyText in edits) {
            val previousBodyLength = requireNotNull(first.bodyExpression).textLength
            replaceBody(mainFile, first, bodyText)
            displacement += requireNotNull(first.bodyExpression).textLength - previousBodyLength
            assertSame(session, mainFile.getResolvableSessionForTest())
            val current = collect(mainFile, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS)
            expected.forEach { (factory, declaration) ->
                val diagnostic = current.single { it.factory === factory }
                assertSame(declaration, diagnostic.psiElement)
                assertSame(mainFile, diagnostic.psiFile)
                val currentRange = operatorDiagnosticRange(factory, declaration)
                val original = originalRanges.getValue(factory)
                assertEquals(original.startOffset + displacement, currentRange.startOffset)
                assertEquals(original.endOffset + displacement, currentRange.endOffset)
                assertEquals(listOf(currentRange), diagnostic.textRanges)
            }
        }
    }

    /** 同包 private extend 成员外部调用的真实 NO_MATCH，未改调用方复用 checker 并移动完整名称范围。 */
    @Test
    fun noMatchCallRangeMovesWithoutRecheckingFollowingFunction(mainFile: CjFile) {
        val session = mainFile.getResolvableSessionForTest()
        val file = mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest())
        val first = mainFile.declarations.filterIsInstance<CjNamedFunction>().single { it.name == "first" }
        val following = mainFile.declarations.filterIsInstance<CjNamedFunction>().single { it.name == "following" }
        val callName =
            PsiTreeUtil
                .findChildrenOfType(following, CjNameReferenceExpression::class.java)
                .single { it.text == "test" }
        val declarations =
            file
                .declarations
                .filterIsInstance<CfirNamedFunction>()
                .associateBy { it.name.asString() }
        val handler = requireNotNull(session.beforeElementDiagnosticCollectionHandler) as DiagnosticCounter
        val initial =
            collect(mainFile, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS)
                .single { it.factory === CfirErrors.NO_MATCH_FUNCTION_DECLARATION_FOR_CALL }
        assertSame(mainFile, initial.psiFile)
        assertTrue(PsiTreeUtil.isAncestor(following, initial.psiElement, false), "初次错误必须绑定调用方的原始 PSI")
        assertEquals(listOf(callName.textRange), initial.textRanges, "真实错误必须先覆盖完整调用名称 token")
        val originalPsi = initial.psiElement
        val originalRange = callName.textRange
        assertTrue(handler.runs(declarations.getValue("following")) > 0)
        var displacement = 0
        val edits =
            listOf(
                "{ 42000 }",
                "{\n    let result: Int64 = 8400000\n    return result\n}",
            )

        for (bodyText in edits) {
            val previousRuns = declarations.mapValues { handler.runs(it.value) }
            val previousBodyLength = requireNotNull(first.bodyExpression).textLength
            replaceBody(mainFile, first, bodyText)
            displacement += requireNotNull(first.bodyExpression).textLength - previousBodyLength
            assertSame(session, mainFile.getResolvableSessionForTest())
            val current =
                collect(mainFile, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS)
                    .single { it.factory === CfirErrors.NO_MATCH_FUNCTION_DECLARATION_FOR_CALL }
            assertSame(originalPsi, current.psiElement)
            assertSame(mainFile, current.psiFile)
            assertEquals(originalRange.startOffset + displacement, callName.textRange.startOffset)
            assertEquals(originalRange.endOffset + displacement, callName.textRange.endOffset)
            assertEquals(listOf(callName.textRange), current.textRanges)
            assertEquals(previousRuns.getValue("first") + 1, handler.runs(declarations.getValue("first")))
            assertEquals(previousRuns.getValue("following"), handler.runs(declarations.getValue("following")))

            val completedRuns = declarations.mapValues { handler.runs(it.value) }
            val repeated =
                collect(mainFile, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS)
                    .single { it.factory === CfirErrors.NO_MATCH_FUNCTION_DECLARATION_FOR_CALL }
            assertSame(originalPsi, repeated.psiElement)
            assertEquals(listOf(callName.textRange), repeated.textRanges)
            assertEquals(completedRuns, declarations.mapValues { handler.runs(it.value) })
        }
    }

    private fun memberFunction(declaration: CjDeclaration): CjNamedFunction =
        PsiTreeUtil.findChildrenOfType(declaration, CjNamedFunction::class.java).single()

    /** 名称/显式返回类型来自独立的原始 PSI，不借实际 diagnostic range 推导期望值。 */
    private fun operatorDiagnosticRange(
        factory: CjDiagnosticFactoryN,
        declaration: CjNamedFunction,
    ) = if (factory === CfirErrors.INVALID_SUBSCRIPT_ASSIGN_RETURN) {
        requireNotNull(declaration.typeReference).textRange
    } else {
        requireNotNull(declaration.nameIdentifier).textRange
    }

    /**
     * 公共同包同签名冲突取自官方 PreCheck.cpp:1692–1743 与 Diags.cpp:213–252。
     * 主文件名保持既有稳定代表排序，让缓存主诊断属于 A，相关名称 token 属于 B。
     */
    private fun assertCrossFileRelatedInformationMoves(
        mainFile: CjFile,
        mainModule: CjTestModule,
        queryBetweenEdits: Boolean,
    ) {
        val session = mainFile.getResolvableSessionForTest()
        val ownerFile = mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest())
        val handler = requireNotNull(session.beforeElementDiagnosticCollectionHandler) as DiagnosticCounter
        val peerFile = mainModule.cjFiles.single { it.name == "aPeers.cj" }
        assertSame(session, peerFile.getResolvableSessionForTest())
        val peerCfirFile = peerFile.getOrBuildCfirFile(peerFile.getResolutionFacadeForTest())
        val beforePeer =
            peerFile
                .declarations
                .filterIsInstance<CjNamedFunction>()
                .single { it.name == "beforePeer" }
        val peerDeclaration =
            peerFile
                .declarations
                .filterIsInstance<CjNamedFunction>()
                .single { it.name == "duplicate" }
        val peerName = requireNotNull(peerDeclaration.nameIdentifier)
        beforePeer.resolveToCfirSymbol(peerFile.getResolutionFacadeForTest(), CfirResolvePhase.BODY_RESOLVE)
        val ownerElements: List<CfirElement> = listOf(ownerFile) + ownerFile.declarations.filterIsInstance<CfirNamedFunction>()
        val initial = conflictWithPeer(collect(mainFile, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS), peerFile)
        assertSame(mainFile, initial.psiFile)
        assertPeerInformation(initial, peerFile, peerName, peerName.textRange.startOffset)
        val initialCounts = ownerElements.map(handler::runs)
        assertTrue(initialCounts.all { it > 0 }, "首次 A 诊断必须实际检查文件根和函数声明")
        var expectedOffset = peerName.textRange.startOffset

        val edits =
            listOf(
                "{ 42000 }",
                "{\n    let result: Int64 = 8400000\n    return result\n}",
            )
        for (bodyText in edits) {
            val previousBodyLength = requireNotNull(beforePeer.bodyExpression).textLength
            replaceBody(peerFile, beforePeer, bodyText)
            expectedOffset += requireNotNull(beforePeer.bodyExpression).textLength - previousBodyLength
            assertSame(session, peerFile.getResolvableSessionForTest())
            assertSame(peerCfirFile, peerFile.getOrBuildCfirFile(peerFile.getResolutionFacadeForTest()))
            assertSame(ownerFile, mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest()))
            assertEquals(initialCounts, ownerElements.map(handler::runs), "跨文件来源迁移不能预热 A 的 checker")
            if (queryBetweenEdits) {
                val current = conflictWithPeer(collect(mainFile, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS), peerFile)
                assertPeerInformation(current, peerFile, peerName, expectedOffset)
                assertEquals(initialCounts, ownerElements.map(handler::runs), "A 的完成诊断必须复用原 checker 结果")
            }
        }

        val latest = conflictWithPeer(collect(mainFile, DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS), peerFile)
        assertSame(mainFile, latest.psiFile)
        assertPeerInformation(latest, peerFile, peerName, expectedOffset)
        assertEquals(initialCounts, ownerElements.map(handler::runs), "最后查询不重新检查未修改的 A")
    }

    /** 只选择已知同签名冲突且携带 B 来源的主诊断，不以其它诊断代替相关位置覆盖。 */
    private fun conflictWithPeer(
        diagnostics: List<CjPsiDiagnostic>,
        peerFile: CjFile,
    ): CjPsiDiagnostic =
        diagnostics.single { diagnostic ->
            diagnostic.factoryName == CfirErrors.CONFLICTING_OVERLOADS.name &&
                (diagnostic as CjDiagnostic).relatedInformation.any { information ->
                    (information.element as? CjPsiSourceElement)?.psi?.containingFile === peerFile
                }
        }

    /** 相关位置必须使用 B 的真实原始名称 token，来源代次迁移只能改变其位置。 */
    private fun assertPeerInformation(
        diagnostic: CjPsiDiagnostic,
        peerFile: CjFile,
        peerName: PsiElement,
        expectedOffset: Int,
    ) {
        val information =
            (diagnostic as CjDiagnostic).relatedInformation.single { information ->
                (information.element as? CjPsiSourceElement)?.psi?.containingFile === peerFile
            }
        val source = information.element as CjPsiSourceElement
        assertEquals("conflict with the declaration", information.message)
        assertSame(peerName, source.psi)
        assertSame(peerFile, source.psi.containingFile)
        assertEquals(expectedOffset, source.startOffset)
        assertEquals(peerName.textRange.startOffset, source.startOffset)
        assertEquals(peerName.textRange.endOffset, source.endOffset)
    }

    /** 通过生产块内修改协议替换正文，写动作结束前提交待处理的修改。 */
    private fun replaceBody(
        mainFile: CjFile,
        function: CjNamedFunction,
        bodyText: String,
    ) {
        val service = LLCfirDeclarationModificationService.getInstance(mainFile.project)
        WriteCommandAction.runWriteCommandAction(mainFile.project) {
            val replacement = CjPsiFactory(mainFile.project).createFunction("func replacement(): Int64 $bodyText")
            val body = requireNotNull(function.bodyExpression).replace(requireNotNull(replacement.bodyExpression))
            val locality = service.detectLocality(body, CaElementModificationType.Unknown)
            assertTrue(locality is CaSourceModificationLocality.InBlock)
            service.handleInvalidation(body, locality)
            service.flushDeferredModifications()
        }
    }

    /** 诊断收集不能以隔离异常导致的空结果伪装为缓存成功。 */
    private fun collect(
        mainFile: CjFile,
        filter: DiagnosticCheckerFilter,
    ): List<CjPsiDiagnostic> {
        val diagnostics = mainFile.collectDiagnosticsForFile(mainFile.getResolutionFacadeForTest(), filter)
        val failures = DiagnosticCollectionFailures.drain()
        assertTrue(failures.isEmpty(), failures.joinToString("\n") { it.stackTraceToString() })
        return diagnostics.toList()
    }

    /** Int64 条件的已知类型错误必须始终存在，范围复用不能丢失语义诊断。 */
    private fun typeMismatch(diagnostics: List<CjPsiDiagnostic>): CjPsiDiagnostic =
        diagnostics.single { it.factoryName == CfirErrors.TYPE_MISMATCH.name }

    /** 完全沿用既有测试的 session 配置扩展安装生产诊断观察钩子。 */
    private object DiagnosticCounterRegistrar : AnalysisApiTestServiceRegistrar() {
        override fun registerProjectExtensionPoints(
            project: MockProject,
            testServices: TestServices,
        ) {
            LLCfirSessionConfigurator.registerExtensionPoint(project)
        }

        override fun registerProjectServices(
            project: MockProject,
            testServices: TestServices,
        ) {
            LLCfirSessionConfigurator.registerExtension(project, DiagnosticCounterConfigurator)
        }
    }

    private object DiagnosticCounterConfigurator : LLCfirSessionConfigurator {
        override fun configure(session: LLCfirSession) {
            session.register(BeforeElementDiagnosticCollectionHandler::class, DiagnosticCounter())
        }
    }

    /** SEMA 按真实元素实例计数，文件根和函数的重复 checker 遍历都必须可观测。 */
    private class DiagnosticCounter : BeforeElementDiagnosticCollectionHandler() {
        private val counts = IdentityHashMap<CfirElement, Int>()

        override fun beforeCollectingForElement(
            element: CfirElement,
            phase: DiagnosticCollectionPhase,
        ) {
            if (phase == DiagnosticCollectionPhase.SEMA) {
                counts[element] = (counts[element] ?: 0) + 1
            }
        }

        fun runs(element: CfirElement): Int = counts[element] ?: 0
    }
}
