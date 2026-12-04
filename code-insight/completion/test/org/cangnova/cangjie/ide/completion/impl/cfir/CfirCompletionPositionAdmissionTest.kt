package org.cangnova.cangjie.ide.completion.impl.cfir

import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressManager
import org.cangnova.cangjie.ide.completion.api.CompletionExpectedType
import org.cangnova.cangjie.ide.completion.api.CompletionExpectedTypeProvider
import org.cangnova.cangjie.ide.completion.api.CompletionKind
import org.cangnova.cangjie.ide.completion.api.CompletionRequest
import org.cangnova.cangjie.ide.completion.api.CompletionSnapshot
import org.cangnova.cangjie.ide.completion.impl.cfir.filter.CfirExpectedTypeCompletionFilter
import org.cangnova.cangjie.ide.completion.impl.cfir.filter.CfirExpectedTypeProvider
import org.cangnova.cangjie.ide.completion.impl.cfir.sections.TestCompletionRequest
import org.cangnova.cangjie.ide.completion.impl.cfir.sections.collectCandidates
import org.cangnova.cangjie.ide.completion.impl.shared.CompletionResultSink
import org.cangnova.cangjie.ide.completion.impl.shared.CompletionRunner
import org.cangnova.cangjie.ide.completion.impl.shared.ParallelCompletionRunner
import org.cangnova.cangjie.ide.completion.impl.shared.SerialCompletionRunner
import org.cangnova.cangjie.ide.completion.impl.shared.context.CompletionPositionKind
import org.cangnova.cangjie.ide.completion.impl.shared.context.positionContext
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.parsing.CangJieParserDefinition
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.test.testFramework.CjParsingTestCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 没有 Analysis 服务的 PSI 环境：准入失败必须在任何语义计算开始之前生效。 */
class CfirCompletionPositionAdmissionTest :
    CjParsingTestCase(
        dataPath = "",
        fileExt = "cj",
        fileType = CangJieFileType.INSTANCE,
        CangJieParserDefinition(),
    ) {
    @BeforeEach
    fun setUpFixture() = setUp()

    @AfterEach
    fun tearDownFixture() = tearDown()

    @Test
    fun allProductionSectionsRejectTokenInputsBeforeAnalysis() {
        val file = createPsiFile("tokens", "@M[value](Foo)\n") as CjFile
        for (token in listOf("value", "Foo")) {
            val request = tokenRequest(file, token)
            assertEquals(CompletionPositionKind.MACRO_TOKENS, request.positionContext.kind)
            val sections = CfirCompletionService.createSections()
            assertEquals(9, sections.size)
            for (section in sections) {
                assertFalse(section.isAppropriatePosition(request.positionContext), section.id)
                assertTrue(section.collectCandidates(request).isEmpty(), section.id)
            }
        }
    }

    @Test
    fun directExecutionChecksAdmissionAndPreservesAcceptedComputation() {
        val section = RecordingSection()
        val file = createPsiFile("tokens", "@M[value]()\n") as CjFile
        assertTrue(section.collectCandidates(tokenRequest(file, "value")).isEmpty())
        assertEquals(0, section.computations)

        val ordinary = createPsiFile("ordinary", "let value = 1\n") as CjFile
        section.collectCandidates(TestCompletionRequest(ordinary, prefix = ""))
        assertEquals(1, section.computations)
    }

    @Test
    fun rejectedPositionStillPropagatesCancellation() {
        val file = createPsiFile("tokens", "@M[value]()\n") as CjFile
        val section = RecordingSection()
        val indicator = EmptyProgressIndicator().apply { cancel() }
        val sink =
            object : CompletionResultSink {
                override fun consume(
                    batch: List<CompletionSnapshot>,
                    isLast: Boolean,
                ) {
                    error("取消的请求不得发送空批次或完成通知")
                }
            }
        assertFailsWith<ProcessCanceledException> {
            section.execute(tokenRequest(file, "value"), sink, indicator)
        }
        assertEquals(0, section.computations)
    }

    @Test
    fun opaqueTokensAndEmptySmartResultsDoNotQuerySemanticTypes() {
        val file = createPsiFile("tokens", "@M[value]()\n") as CjFile
        val request = tokenRequest(file, "value")
        assertEquals(CompletionExpectedType.None, CfirExpectedTypeProvider().expectedTypeAt(request))
        val filter =
            CfirExpectedTypeCompletionFilter(
                object : CompletionExpectedTypeProvider {
                    override fun expectedTypeAt(request: CompletionRequest): CompletionExpectedType = error("空候选集合无需查询期望类型")
                },
            )
        assertTrue(filter.apply(request, emptyList()).isEmpty())
    }

    @Test
    fun serviceRoutesOpaqueTokensWithoutAnalysisInBasicAndSmartModes() {
        val file = createPsiFile("tokens", "@M[value](Foo)\n") as CjFile
        val leaf = checkNotNull(file.findElementAt(file.text.indexOf("Foo")))
        for (kind in CompletionKind.entries) {
            val request = TestCompletionRequest(file, prefix = "", kind = kind, positionElement = leaf)
            assertTrue(CfirCompletionService().complete(request).isEmpty(), kind.name)
        }
    }

    @Test
    fun cancellationDuringPositionClassificationDoesNotCompleteTheServiceRequest() {
        val file = createPsiFile("tokens", "@M[value]()\n") as CjFile
        val baseRequest = tokenRequest(file, "value")
        val indicator = EmptyProgressIndicator()
        val request =
            object : CompletionRequest by baseRequest {
                override val positionElement: com.intellij.psi.PsiElement
                    get() {
                        indicator.cancel()
                        return baseRequest.positionElement
                    }
            }
        assertFailsWith<ProcessCanceledException> {
            ProgressManager.getInstance().runProcess(
                Runnable {
                    CfirCompletionService().complete(request)
                },
                indicator,
            )
        }
    }

    @Test
    fun canceledEmptySectionListsDoNotSendCompletionInEitherRunner() {
        val file = createPsiFile("ordinary", "let value = 1\n") as CjFile
        val request = TestCompletionRequest(file, prefix = "")
        val sink =
            object : CompletionResultSink {
                override fun consume(
                    batch: List<CompletionSnapshot>,
                    isLast: Boolean,
                ) {
                    error("取消的空区段请求不得发送完成通知")
                }
            }
        for (runner in listOf<CompletionRunner>(SerialCompletionRunner(), ParallelCompletionRunner())) {
            val indicator = EmptyProgressIndicator().apply { cancel() }
            assertFailsWith<ProcessCanceledException> {
                runner.runSerial(request, emptyList(), sink, indicator)
            }
            assertFailsWith<ProcessCanceledException> {
                runner.runParallel(request, emptyList(), sink, indicator)
            }
        }
    }

    @Test
    fun cancellationOnTheLastBatchDoesNotSendCompletionInEitherRunner() {
        val file = createPsiFile("ordinary", "let value = 1\n") as CjFile
        val request = TestCompletionRequest(file, prefix = "")
        for (runner in listOf<CompletionRunner>(SerialCompletionRunner(), ParallelCompletionRunner())) {
            for (parallel in listOf(false, true)) {
                val indicator = EmptyProgressIndicator()
                val flags = mutableListOf<Boolean>()
                val sink =
                    object : CompletionResultSink {
                        override fun consume(
                            batch: List<CompletionSnapshot>,
                            isLast: Boolean,
                        ) {
                            flags += isLast
                            indicator.cancel()
                        }
                    }
                assertFailsWith<ProcessCanceledException> {
                    if (parallel) {
                        runner.runParallel(request, listOf(RecordingSection()), sink, indicator)
                    } else {
                        runner.runSerial(request, listOf(RecordingSection()), sink, indicator)
                    }
                }
                assertEquals(listOf(false), flags)
            }
        }
    }

    private fun tokenRequest(
        file: CjFile,
        token: String,
    ): CompletionRequest =
        TestCompletionRequest(
            position = file,
            prefix = "",
            kind = CompletionKind.SMART,
            positionElement = checkNotNull(file.findElementAt(file.text.indexOf(token))),
        )

    /** 记录实际计算次数，区分位置准入与计算后返回空集合。 */
    private class RecordingSection :
        CfirCompletionSection(
            id = "test.expression",
            executionPriority = 0,
            supportedPositionKinds = setOf(CompletionPositionKind.EXPRESSION),
        ) {
        var computations = 0
            private set

        override fun compute(request: CompletionRequest): List<CompletionSnapshot> {
            computations++
            return emptyList()
        }
    }
}
