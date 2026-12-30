package org.cangnova.cangjie.ide.completion.impl.cfir

import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import org.cangnova.cangjie.ide.completion.api.CompletionFilter
import org.cangnova.cangjie.ide.completion.api.CompletionItemKind
import org.cangnova.cangjie.ide.completion.api.CompletionRequest
import org.cangnova.cangjie.ide.completion.api.CompletionResultSink
import org.cangnova.cangjie.ide.completion.api.CompletionSnapshot
import org.cangnova.cangjie.ide.completion.api.lookup.CompletionOrigin
import org.cangnova.cangjie.ide.completion.impl.cfir.sections.requestAtReference
import org.cangnova.cangjie.ide.completion.impl.shared.CompletionSection
import org.cangnova.cangjie.ide.completion.impl.shared.SerialCompletionRunner
import org.cangnova.cangjie.ide.completion.impl.shared.completionSnapshot
import org.cangnova.cangjie.ide.completion.impl.shared.context.CompletionPositionKind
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

/** 实际实例化生产服务，验证区段产物经过服务去重、过滤与排序后立即交付公共 sink。 */
class CfirCompletionStreamingServiceTest : CjParsingTestCase("", "cj", CangJieFileType.INSTANCE, CangJieParserDefinition()) {
    @BeforeEach fun setUpFixture() = setUp()

    @AfterEach fun tearDownFixture() = tearDown()

    @Test
    fun fastCandidatesReachTheClientBeforeDelayedSectionStarts() {
        val sink = RecordingSink()
        val events = mutableListOf<String>()
        val fast =
            Section("fast", 90, listOf(candidate("local", CompletionOrigin.LOCAL_SCOPE))) {
                events += "fast"
            }
        val delayed =
            Section("delayed", 1, listOf(candidate("indexed", CompletionOrigin.TOP_LEVEL)), delayed = true) {
                assertEquals(listOf("local"), sink.snapshots.map { it.lookupString }, "进入延迟区段之前客户端必须已经收到快速候选")
                assertFalse(sink.lastFlags.any { it }, "快速阶段交付不能提前结束请求")
                events += "delayed"
            }
        val service = service(listOf(delayed, fast))
        service.complete(
            request(),
            object : CompletionResultSink {
                override fun consume(
                    batch: List<CompletionSnapshot>,
                    isLast: Boolean,
                ) {
                    sink.consume(batch, isLast)
                    events += if (isLast) "finished" else "delivered:${batch.joinToString { it.lookupString }}"
                }
            },
        )
        assertEquals(listOf("fast", "delivered:local", "delayed", "delivered:indexed", "finished"), events)
        assertEquals(listOf(false, false, true), sink.lastFlags)
    }

    @Test
    fun duplicateIdentitiesAreFilteredOnceAcrossFastAndDelayedBatches() {
        val filteredBatches = mutableListOf<List<String>>()
        val filter =
            object : CompletionFilter {
                override fun apply(
                    request: CompletionRequest,
                    snapshots: List<CompletionSnapshot>,
                ): List<CompletionSnapshot> {
                    filteredBatches += snapshots.map { it.identity.deduplicationKey }
                    return snapshots
                }
            }
        val first = candidate("shared", CompletionOrigin.LOCAL_SCOPE)
        val duplicate = candidate("shared", CompletionOrigin.TOP_LEVEL)
        val sink = RecordingSink()
        service(
            listOf(
                Section("fast", 1, listOf(first, first)),
                Section("delayed", 2, listOf(duplicate, candidate("indexed", CompletionOrigin.TOP_LEVEL)), delayed = true),
            ),
            filter,
        ).complete(request(), sink)
        assertEquals(listOf("shared", "indexed"), sink.snapshots.map { it.lookupString })
        assertEquals(listOf(listOf("shared"), listOf("indexed"), emptyList()), filteredBatches)
        assertEquals(listOf(false, false, true), sink.lastFlags)
    }

    @Test
    fun cancellationAfterFastDeliveryDoesNotStartDelayedWorkOrSendLast() {
        val indicator = EmptyProgressIndicator()
        val sink = RecordingSink()
        var delayedStarted = false
        val service =
            service(
                listOf(
                    Section("fast", 1, listOf(candidate("local", CompletionOrigin.LOCAL_SCOPE))),
                    Section("delayed", 2, listOf(candidate("indexed", CompletionOrigin.TOP_LEVEL)), delayed = true) {
                        delayedStarted = true
                    },
                ),
            )
        val request = request()
        assertFailsWith<ProcessCanceledException> {
            ProgressManager.getInstance().runProcess(
                {
                    service.complete(
                        request,
                        object : CompletionResultSink {
                            override fun consume(
                                batch: List<CompletionSnapshot>,
                                isLast: Boolean,
                            ) {
                                sink.consume(batch, isLast)
                                indicator.cancel()
                            }
                        },
                    )
                },
                indicator,
            )
        }
        assertEquals(listOf("local"), sink.snapshots.map { it.lookupString })
        assertFalse(delayedStarted)
        assertEquals(listOf(false), sink.lastFlags, "取消请求不能发布伪造的完成批次")
    }

    @Test
    fun listClientReceivesTheSameCandidatesInGlobalAnalysisOrder() {
        val service =
            service(
                listOf(
                    Section("fast", 1, listOf(candidate("global", CompletionOrigin.TOP_LEVEL))),
                    Section("delayed", 2, listOf(candidate("local", CompletionOrigin.LOCAL_SCOPE)), delayed = true),
                ),
            )
        val request = request()
        val stream = RecordingSink()
        service.complete(request, stream)
        val listed = service.complete(request)
        assertEquals(listOf("global", "local"), stream.snapshots.map { it.lookupString }, "公共流保持真实交付阶段次序")
        assertEquals(listOf("local", "global"), listed.map { it.lookupString }, "List/LSP 客户端按最终分析权重排列局部与全局候选")
        assertEquals(stream.snapshots.toSet(), listed.toSet(), "两种公共入口必须消费同一组完整候选快照")
        assertTrue(stream.lastFlags.last())
    }

    private fun request(): CompletionRequest {
        val file = createPsiFile("streaming", "func compute(): Int64 { return probe }") as CjFile
        return file.requestAtReference("probe")
    }

    private fun service(
        sections: List<CompletionSection>,
        filter: CompletionFilter = IdentityFilter,
    ): CfirCompletionService = CfirCompletionService(sections, SerialCompletionRunner(), filter)

    private fun candidate(
        name: String,
        origin: CompletionOrigin,
    ): CompletionSnapshot = completionSnapshot(name, CompletionItemKind.TOP_LEVEL, origin).build()

    private object IdentityFilter : CompletionFilter {
        override fun apply(
            request: CompletionRequest,
            snapshots: List<CompletionSnapshot>,
        ): List<CompletionSnapshot> = snapshots
    }

    private class RecordingSink : CompletionResultSink {
        val snapshots = mutableListOf<CompletionSnapshot>()
        val lastFlags = mutableListOf<Boolean>()

        override fun consume(
            batch: List<CompletionSnapshot>,
            isLast: Boolean,
        ) {
            snapshots += batch
            lastFlags += isLast
        }
    }

    private class Section(
        override val id: String,
        override val executionPriority: Int,
        private val batch: List<CompletionSnapshot>,
        private val delayed: Boolean = false,
        private val beforeExecution: () -> Unit = {},
    ) : CompletionSection {
        override val supportedPositionKinds: Set<CompletionPositionKind> = CompletionPositionKind.entries.toSet()
        override val isDelayed: Boolean get() = delayed

        override fun execute(
            request: CompletionRequest,
            sink: CompletionResultSink,
            indicator: ProgressIndicator,
        ) {
            beforeExecution()
            sink.consume(batch, isLast = false)
        }
    }
}
