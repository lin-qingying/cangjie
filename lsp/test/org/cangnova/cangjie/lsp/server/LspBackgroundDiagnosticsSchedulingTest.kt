package org.cangnova.cangjie.lsp.server

import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressManager
import org.cangnova.cangjie.analysis.api.projectStructure.CaSourceModule
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getResolutionFacade
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.DiagnosticCollectionFailures
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.expressions.CfirLiteralExpression
import org.cangnova.cangjie.cfir.expressions.CfirReturnExpression
import org.cangnova.cangjie.lsp.CangjieLspServerOptions
import org.cangnova.cangjie.lsp.analysis.AnalysisApiCangjieAnalysisFacade
import org.cangnova.cangjie.lsp.analysis.CangjieAnalysisFacade
import org.cangnova.cangjie.lsp.analysis.CangjieAnalysisRequestContext
import org.cangnova.cangjie.lsp.analysis.CangjieLspDiagnosticData
import org.cangnova.cangjie.lsp.framework.AbstractLspIntegrationTest
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.cangnova.cangjie.lsp.testkit.LspIntegrationTestConnection
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.cangnova.cangjie.lsp.testkit.ServiceLoadedLspTestEnvironment
import org.eclipse.lsp4j.Diagnostic
import org.eclipse.lsp4j.DidChangeTextDocumentParams
import org.eclipse.lsp4j.FoldingRange
import org.eclipse.lsp4j.FoldingRangeRequestParams
import org.eclipse.lsp4j.HoverParams
import org.eclipse.lsp4j.InlayHintParams
import org.eclipse.lsp4j.Range
import org.eclipse.lsp4j.TextDocumentContentChangeEvent
import org.eclipse.lsp4j.TextDocumentIdentifier
import org.eclipse.lsp4j.VersionedTextDocumentIdentifier
import org.eclipse.lsp4j.jsonrpc.ResponseErrorException
import org.eclipse.lsp4j.jsonrpc.messages.ResponseErrorCode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import java.util.concurrent.CancellationException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger
import java.util.logging.Handler
import java.util.logging.Level
import java.util.logging.LogRecord
import java.util.logging.Logger

/** 真实 server/Analysis API 下前台抢占后台诊断；控制调度门，不替换语义外观或伪造诊断结果。 */
@Timeout(30)
class LspBackgroundDiagnosticsSchedulingTest : AbstractLspIntegrationTest() {
    override val autoCreateDefaultSession = false

    /** 自动折叠经过真实服务入口和 Analysis API；首次遍历合作取消后，前台文档先完成。 */
    @Test
    fun automaticFoldingYieldsToHoverAndRetriesItsCompleteRanges() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val attempts = AtomicInteger()
        val options =
            defaultServerOptions().copy(analysisFacadeFactory = { lifecycle ->
                val delegate = AnalysisApiCangjieAnalysisFacade(lifecycle)
                object : CangjieAnalysisFacade by delegate {
                    override fun foldingRanges(
                        context: CangjieAnalysisRequestContext,
                        document: LspTextDocument,
                        params: FoldingRangeRequestParams,
                    ): List<FoldingRange> {
                        assertInstanceOf(EmptyProgressIndicator::class.java, ProgressManager.getInstance().progressIndicator)
                        if (attempts.incrementAndGet() == 1) {
                            started.countDown()
                            assertTrue(release.await(5, TimeUnit.SECONDS))
                            ProgressManager.checkCanceled()
                            throw AssertionError("自动折叠的首个 attempt 应被前台 hover 抢占")
                        }
                        return delegate.foldingRanges(context, document, params)
                    }
                }
            })
        val source = "package sample.background\nfunc broken(): Int64 {\n return \"wrong\"\n}\nfunc use(): Int64 {\n return broken()\n}\n"
        try {
            withReadySource(source, options) { connection, _, document ->
                val service = connection.server.getTextDocumentService()
                val folded = service.foldingRange(FoldingRangeRequestParams(TextDocumentIdentifier(document.uri)))
                assertTrue(started.await(5, TimeUnit.SECONDS))
                val hovered =
                    service.hover(
                        HoverParams(
                            TextDocumentIdentifier(document.uri),
                            document.positionAt(document.text.lastIndexOf("broken()")),
                        ),
                    )
                release.countDown()
                val hover = requireNotNull(hovered.get(10, TimeUnit.SECONDS))
                assertTrue(
                    hover.contents.right.value
                        .contains("broken"),
                    "前台必须取得真实函数的快速文档",
                )
                val ranges = folded.get(10, TimeUnit.SECONDS)
                assertEquals(2, attempts.get())
                assertTrue(ranges.any { it.startLine == 1 && it.endLine == 3 }, "完整折叠保留 broken 正文")
                assertTrue(ranges.any { it.startLine == 4 && it.endLine == 6 }, "完整折叠保留 use 正文")
            }
        } finally {
            release.countDown()
        }
    }

    /** 发布先取消活动平台事务；发布等待时前台保持 FIFO，原后台 future 和新后台任务都只在发布结束后运行。 */
    @Test
    fun semanticPublicationPreemptsActiveBackgroundAndResumesOriginalFutureAfterForeground() {
        withPlatformExecutor { executor ->
            val backgroundStarted = CountDownLatch(1)
            val publicationEntered = CountDownLatch(1)
            val backgroundExited = CountDownLatch(1)
            val publicationReady = CountDownLatch(1)
            val releasePublication = CountDownLatch(1)
            val attempts = AtomicInteger()
            val queuedExecutions = AtomicInteger()
            val events = CopyOnWriteArrayList<String>()
            val publishers = Executors.newSingleThreadExecutor()
            try {
                val background =
                    executor.computeBackground(CangjieLspRequest.PUBLISH_DIAGNOSTICS) {
                        assertInstanceOf(EmptyProgressIndicator::class.java, ProgressManager.getInstance().progressIndicator)
                        if (attempts.incrementAndGet() == 1) {
                            events += "background-first"
                            backgroundStarted.countDown()
                            assertTrue(publicationEntered.await(5, TimeUnit.SECONDS))
                            try {
                                ProgressManager.checkCanceled()
                                throw AssertionError("语义发布必须取消活动平台后台事务")
                            } catch (cancelled: ProcessCanceledException) {
                                events += "background-cancelled"
                                throw cancelled
                            } finally {
                                backgroundExited.countDown()
                            }
                        }
                        events += "background-retry"
                        "background-result"
                    }
                assertTrue(backgroundStarted.await(5, TimeUnit.SECONDS))
                val publication =
                    publishers.submit<String> {
                        executor.withSemanticPublication {
                            publicationEntered.countDown()
                            // 先观察标准 PM 取消，再用 worker 的顺序边界确认 runProcess 已退出。
                            assertTrue(backgroundExited.await(5, TimeUnit.SECONDS))
                            executor.executeNotification {}.get(5, TimeUnit.SECONDS)
                            events += "publication-ready"
                            publicationReady.countDown()
                            assertTrue(releasePublication.await(5, TimeUnit.SECONDS))
                            events += "publication-end"
                            "publication-result"
                        }
                    }
                assertTrue(publicationReady.await(5, TimeUnit.SECONDS))
                val queuedBackground =
                    executor.computeBackground(CangjieLspRequest.PUBLISH_DIAGNOSTICS) {
                        queuedExecutions.incrementAndGet()
                        events += "queued-background"
                        "queued-result"
                    }
                val firstForeground =
                    executor.compute(CangjieLspRequest.HOVER) {
                        events += "foreground-first"
                        "first"
                    }
                val secondForeground =
                    executor.compute(CangjieLspRequest.REFERENCES) {
                        events += "foreground-second"
                        "second"
                    }
                assertEquals("first", firstForeground.get(5, TimeUnit.SECONDS))
                assertEquals("second", secondForeground.get(5, TimeUnit.SECONDS))
                assertThrows(TimeoutException::class.java) { background.get(100, TimeUnit.MILLISECONDS) }
                assertThrows(TimeoutException::class.java) { queuedBackground.get(100, TimeUnit.MILLISECONDS) }
                assertEquals(1, attempts.get(), "发布等待期间不能反复重试已取消的后台动作")
                assertEquals(0, queuedExecutions.get(), "发布等待期间到达的后台动作必须挂起")
                releasePublication.countDown()
                assertEquals("publication-result", publication.get(5, TimeUnit.SECONDS))
                assertEquals("background-result", background.get(5, TimeUnit.SECONDS))
                assertEquals("queued-result", queuedBackground.get(5, TimeUnit.SECONDS))
                assertFalse(background.isCancelled, "合作取消必须由原 future 返回重试结果")
                assertEquals(2, attempts.get())
                assertEquals(1, queuedExecutions.get())
                assertEquals(
                    listOf(
                        "background-first",
                        "background-cancelled",
                        "publication-ready",
                        "foreground-first",
                        "foreground-second",
                        "publication-end",
                        "background-retry",
                        "queued-background",
                    ),
                    events.toList(),
                )
            } finally {
                publicationEntered.countDown()
                releasePublication.countDown()
                publishers.shutdownNow()
            }
        }
    }

    /** 多个发布者共享挂起域；先退出的发布者不能让后台穿过仍在等待的另一个写屏障。 */
    @Test
    fun overlappingSemanticPublicationsResumeBackgroundOnlyAfterFinalPublisherExits() {
        withPlatformExecutor { executor ->
            val firstEntered = CountDownLatch(1)
            val secondEntered = CountDownLatch(1)
            val releaseFirst = CountDownLatch(1)
            val releaseSecond = CountDownLatch(1)
            val executions = AtomicInteger()
            val publishers = Executors.newFixedThreadPool(2)
            try {
                val first =
                    publishers.submit<String> {
                        executor.withSemanticPublication {
                            firstEntered.countDown()
                            assertTrue(releaseFirst.await(5, TimeUnit.SECONDS))
                            "first-publication"
                        }
                    }
                assertTrue(firstEntered.await(5, TimeUnit.SECONDS))
                val second =
                    publishers.submit<String> {
                        executor.withSemanticPublication {
                            secondEntered.countDown()
                            assertTrue(releaseSecond.await(5, TimeUnit.SECONDS))
                            "second-publication"
                        }
                    }
                assertTrue(secondEntered.await(5, TimeUnit.SECONDS))
                val background = executor.computeBackground(CangjieLspRequest.PUBLISH_DIAGNOSTICS) { executions.incrementAndGet() }
                assertEquals("foreground", executor.compute(CangjieLspRequest.HOVER) { "foreground" }.get(5, TimeUnit.SECONDS))
                releaseFirst.countDown()
                assertEquals("first-publication", first.get(5, TimeUnit.SECONDS))
                assertThrows(TimeoutException::class.java) { background.get(100, TimeUnit.MILLISECONDS) }
                assertEquals(0, executions.get(), "只有最后一个发布者退出后才可恢复后台")
                releaseSecond.countDown()
                assertEquals("second-publication", second.get(5, TimeUnit.SECONDS))
                assertEquals(1, background.get(5, TimeUnit.SECONDS))
                assertEquals(1, executions.get())
            } finally {
                releaseFirst.countDown()
                releaseSecond.countDown()
                publishers.shutdownNow()
            }
        }
    }

    /** 发布失败也必须释放共享挂起域，原异常继续传播，后台 future 正常完成。 */
    @Test
    fun failedSemanticPublicationReleasesHeldBackgroundAndPreservesPublisherFailure() {
        withPlatformExecutor { executor ->
            val publicationEntered = CountDownLatch(1)
            val releasePublication = CountDownLatch(1)
            val executions = AtomicInteger()
            val failure = IllegalStateException("publication-failure")
            val publishers = Executors.newSingleThreadExecutor()
            try {
                val publication =
                    publishers.submit<Unit> {
                        executor.withSemanticPublication {
                            publicationEntered.countDown()
                            assertTrue(releasePublication.await(5, TimeUnit.SECONDS))
                            throw failure
                        }
                    }
                assertTrue(publicationEntered.await(5, TimeUnit.SECONDS))
                val background = executor.computeBackground(CangjieLspRequest.PUBLISH_DIAGNOSTICS) { executions.incrementAndGet() }
                executor.executeNotification {}.get(5, TimeUnit.SECONDS)
                assertThrows(TimeoutException::class.java) { background.get(100, TimeUnit.MILLISECONDS) }
                releasePublication.countDown()
                val thrown = assertThrows(ExecutionException::class.java) { publication.get(5, TimeUnit.SECONDS) }
                assertSame(failure, thrown.cause)
                assertEquals(1, background.get(5, TimeUnit.SECONDS))
                assertEquals(1, executions.get())
                assertEquals("next-publication", executor.withSemanticPublication { "next-publication" })
            } finally {
                releasePublication.countDown()
                publishers.shutdownNow()
            }
        }
    }

    /** 客户端在挂起域取消后台任务后，发布收尾仍可恢复其他任务，已取消动作不能复活。 */
    @Test
    fun cancellingHeldBackgroundDoesNotPreventOtherHeldTasksFromResuming() {
        withPlatformExecutor { executor ->
            val publicationEntered = CountDownLatch(1)
            val releasePublication = CountDownLatch(1)
            val cancelledExecutions = AtomicInteger()
            val resumedExecutions = AtomicInteger()
            val publishers = Executors.newSingleThreadExecutor()
            try {
                val publication =
                    publishers.submit<String> {
                        executor.withSemanticPublication {
                            publicationEntered.countDown()
                            assertTrue(releasePublication.await(5, TimeUnit.SECONDS))
                            "publication-result"
                        }
                    }
                assertTrue(publicationEntered.await(5, TimeUnit.SECONDS))
                val cancelled = executor.computeBackground(CangjieLspRequest.PUBLISH_DIAGNOSTICS) { cancelledExecutions.incrementAndGet() }
                val resumed = executor.computeBackground(CangjieLspRequest.PUBLISH_DIAGNOSTICS) { resumedExecutions.incrementAndGet() }
                executor.executeNotification {}.get(5, TimeUnit.SECONDS)
                assertThrows(TimeoutException::class.java) { resumed.get(100, TimeUnit.MILLISECONDS) }
                assertTrue(cancelled.cancel(true))
                assertThrows(CancellationException::class.java) { cancelled.join() }
                releasePublication.countDown()
                assertEquals("publication-result", publication.get(5, TimeUnit.SECONDS))
                assertEquals(1, resumed.get(5, TimeUnit.SECONDS))
                executor.executeNotification {}.get(5, TimeUnit.SECONDS)
                assertEquals(0, cancelledExecutions.get(), "恢复同域其他任务时不能重新执行已取消动作")
                assertEquals(1, resumedExecutions.get())
                assertTrue(cancelled.isCancelled)
            } finally {
                releasePublication.countDown()
                publishers.shutdownNow()
            }
        }
    }

    /** 挂起期间取消或关闭的后台 future 不得在发布收尾时重新提交给 worker。 */
    @Test
    fun cancelledAndShutdownHeldBackgroundTasksDoNotResurrectWhenPublicationExits() {
        withPlatformExecutor { executor ->
            val publicationEntered = CountDownLatch(1)
            val releasePublication = CountDownLatch(1)
            val executions = AtomicInteger()
            val publishers = Executors.newSingleThreadExecutor()
            try {
                val publication =
                    publishers.submit<String> {
                        executor.withSemanticPublication {
                            publicationEntered.countDown()
                            assertTrue(releasePublication.await(5, TimeUnit.SECONDS))
                            "publication-result"
                        }
                    }
                assertTrue(publicationEntered.await(5, TimeUnit.SECONDS))
                val cancelled = executor.computeBackground(CangjieLspRequest.PUBLISH_DIAGNOSTICS) { executions.incrementAndGet() }
                val shutdown = executor.computeBackground(CangjieLspRequest.PUBLISH_DIAGNOSTICS) { executions.incrementAndGet() }
                executor.executeNotification {}.get(5, TimeUnit.SECONDS)
                assertTrue(cancelled.cancel(true))
                assertThrows(CancellationException::class.java) { cancelled.join() }
                executor.close()
                assertTrue(shutdown.isCancelled, "关闭必须完成所有挂起后台任务的等待方")
                assertThrows(CancellationException::class.java) { shutdown.join() }
                releasePublication.countDown()
                assertEquals("publication-result", publication.get(5, TimeUnit.SECONDS))
                assertEquals(0, executions.get(), "发布收尾不能复活已取消或已关闭的任务")
                assertThrows(IllegalStateException::class.java) { executor.withSemanticPublication {} }
            } finally {
                releasePublication.countDown()
                publishers.shutdownNow()
            }
        }
    }

    /** 使用真实 LSP 平台服务，仅控制执行器调度，不为纯并发断言创建 PSI 或语义缓存。 */
    private fun withPlatformExecutor(action: (CangjieRequestExecutor) -> Unit) {
        ServiceLoadedLspTestEnvironment.create().use {
            CangjieRequestExecutor().use(action)
        }
    }

    /** 平台取消退出首 attempt，前台真实 hover 先返回，同一个后台 future 重试并提交完整诊断。 */
    @Test
    fun foregroundHoverPreemptsDiagnosticsAndOriginalFutureRetriesAgainstTheSameCfirCache() {
        withReadySource { connection, context, document ->
            val executor = context.requestExecutor
            val firstStarted = CountDownLatch(1)
            val releaseFirst = CountDownLatch(1)
            val completed = CountDownLatch(1)
            val attempts = AtomicInteger()
            val completions = AtomicInteger()
            val events = CopyOnWriteArrayList<String>()
            val project = context.environment.project
            val structure = context.projectStructureState
            val module = structure.allSourceLikeModules.filterIsInstance<CaSourceModule>().single()
            val originalFile =
                ReadAction.compute<org.cangnova.cangjie.cfir.declarations.CfirFile, RuntimeException> {
                    requireNotNull(
                        structure.openDocumentSnapshot(document.uri),
                    ).psiFile.getOrBuildCfirFile(module.getResolutionFacade(project))
                }
            val logs = SevereLogRecorder()
            try {
                val background =
                    executor.computeBackground(CangjieLspRequest.PUBLISH_DIAGNOSTICS) {
                        assertInstanceOf(EmptyProgressIndicator::class.java, ProgressManager.getInstance().progressIndicator)
                        if (attempts.incrementAndGet() == 1) {
                            events += "background-first"
                            firstStarted.countDown()
                            assertTrue(releaseFirst.await(5, TimeUnit.SECONDS))
                            try {
                                ProgressManager.checkCanceled()
                                throw AssertionError("前台已到达，首个后台 attempt 必须由实际 PM 取消退出")
                            } catch (cancelled: ProcessCanceledException) {
                                events += "background-cancelled"
                                throw cancelled
                            }
                        }
                        events += "background-retry"
                        val diagnostics = context.collectDiagnostics(document)
                        assertTrue(diagnostics.any { it.code?.left == "RETURN_TYPE_MISMATCH" }, "重试必须重新读取完整真实诊断")
                        executor.commitBackgroundPublication {
                            events += "background-published"
                            context.publishDiagnostics(document, diagnostics)
                        }
                        diagnostics
                    }
                background.whenComplete { _, _ ->
                    completions.incrementAndGet()
                    events += "background-complete"
                    completed.countDown()
                }
                assertTrue(firstStarted.await(5, TimeUnit.SECONDS))
                val hoverParams =
                    HoverParams(TextDocumentIdentifier(document.uri), document.positionAt(document.text.lastIndexOf("broken()")))
                val foreground =
                    executor.compute(CangjieLspRequest.HOVER) {
                        events += "hover-start"
                        val hover = context.analysisFacade.hover(context.requestContext(), document, hoverParams)
                        events += "hover-returned"
                        hover
                    }
                foreground.whenComplete { _, _ -> events += "foreground-complete" }
                releaseFirst.countDown()
                val hover = requireNotNull(foreground.get(10, TimeUnit.SECONDS)) { "真实函数使用处必须恢复 hover" }
                val hoverContents = requireNotNull(hover.contents)
                assertTrue(hoverContents.isRight, "生产 hover 应返回 Markdown 内容")
                assertTrue(hoverContents.right.value.isNotBlank(), "前台返回必须含真实文档内容")
                assertTrue(hoverContents.right.value.contains("broken"), "前台 hover 必须来自当前函数使用处")
                val diagnostics = background.get(10, TimeUnit.SECONDS)
                assertTrue(completed.await(5, TimeUnit.SECONDS))
                assertFalse(background.isCancelled, "合作抢占不能取消原等待方，应由同一 future 完成重试")
                assertEquals(2, attempts.get())
                assertEquals(1, completions.get())
                assertEquals(
                    listOf(
                        "background-first",
                        "background-cancelled",
                        "hover-start",
                        "hover-returned",
                        "foreground-complete",
                        "background-retry",
                        "background-published",
                        "background-complete",
                    ),
                    events.toList(),
                )
                val published =
                    connection.awaitPublishedDiagnostics(document.uri) { report ->
                        report.diagnostics.any { it.code?.left == "RETURN_TYPE_MISMATCH" }
                    }
                assertEquals(diagnosticFacts(diagnostics), diagnosticFacts(published.diagnostics))
                val pull = connection.documentDiagnostic(connection.documentDiagnosticParams(document.uri))
                assertTrue(pull.isRelatedFullDocumentDiagnosticReport)
                assertEquals(
                    diagnosticFacts(diagnostics),
                    diagnosticFacts(pull.relatedFullDocumentDiagnosticReport.items),
                    "抢占和提交不能丢失实际完整 CFIR 诊断",
                )
                ReadAction.run<RuntimeException> {
                    assertSame(
                        originalFile,
                        requireNotNull(
                            structure.openDocumentSnapshot(document.uri),
                        ).psiFile.getOrBuildCfirFile(module.getResolutionFacade(project)),
                    )
                }
                assertTrue(DiagnosticCollectionFailures.drain().isEmpty())
                assertTrue(logs.records.isEmpty(), "平台合作抢占不能记录 SEVERE：${logs.records.map { it.message }}")
            } finally {
                releaseFirst.countDown()
                logs.close()
            }
        }
    }

    /** 关闭取消实际当前 PM 指示器并完成等待方，排队后台动作不能访问已释放的分析环境。 */
    @Test
    fun shutdownCancelsActivePlatformDiagnosticsAndDoesNotRunQueuedBackgroundWork() {
        withReadySource { connection, context, _ ->
            val executor = context.requestExecutor
            val firstStarted = CountDownLatch(1)
            val releaseFirst = CountDownLatch(1)
            val cancelled = CountDownLatch(1)
            val queuedExecutions = AtomicInteger()
            val closingExecutor = Executors.newSingleThreadExecutor()
            val logs = SevereLogRecorder()
            try {
                val active =
                    executor.computeBackground(CangjieLspRequest.PUBLISH_DIAGNOSTICS) {
                        assertInstanceOf(EmptyProgressIndicator::class.java, ProgressManager.getInstance().progressIndicator)
                        firstStarted.countDown()
                        try {
                            releaseFirst.await()
                        } catch (_: InterruptedException) {
                            // close 已取消当前标准 indicator；线程中断只唤醒等待，取消仍由真实 PM 观察。
                        }
                        try {
                            ProgressManager.checkCanceled()
                            throw AssertionError("关闭中的真实后台动作必须观察 PM 取消")
                        } catch (failure: ProcessCanceledException) {
                            cancelled.countDown()
                            throw failure
                        }
                    }
                assertTrue(firstStarted.await(5, TimeUnit.SECONDS))
                val queued =
                    executor.computeBackground(CangjieLspRequest.PUBLISH_DIAGNOSTICS) {
                        queuedExecutions.incrementAndGet()
                        throw AssertionError("关闭前仍在排队的后台动作不得执行")
                    }
                closingExecutor.submit { connection.server.close() }.get(10, TimeUnit.SECONDS)
                assertTrue(cancelled.await(5, TimeUnit.SECONDS))
                assertTrue(active.isCancelled)
                assertTrue(queued.isCancelled)
                assertThrows(CancellationException::class.java) { active.join() }
                assertThrows(CancellationException::class.java) { queued.join() }
                assertEquals(0, queuedExecutions.get())
                assertTrue(context.environment.project.isDisposed)
                assertTrue(logs.records.isEmpty(), "关闭取消不能伪装为语义 SEVERE：${logs.records.map { it.message }}")
            } finally {
                releaseFirst.countDown()
                closingExecutor.shutdownNow()
                logs.close()
            }
        }
    }

    /** didChange 的前台通知抢占旧文档自动分析，重试必须在实际 facade 调用前以 ContentModified 收场。 */
    @Test
    fun changedDocumentRejectsPreemptedInlayRequestBeforeRetryingTheOldSnapshot() {
        withReadySource { connection, context, oldDocument ->
            val started = CountDownLatch(1)
            val release = CountDownLatch(1)
            val attempts = AtomicInteger()
            val platformCancellations = AtomicInteger()
            val analysisCalls = AtomicInteger()
            val updatedText = oldDocument.text.replace("\"wrong\"", "42")
            val params =
                InlayHintParams(
                    TextDocumentIdentifier(oldDocument.uri),
                    Range(oldDocument.positionAt(0), oldDocument.positionAt(oldDocument.text.length)),
                )
            val logs = SevereLogRecorder()
            try {
                val request =
                    context.computeBackgroundDocumentRequest(CangjieLspRequest.INLAY_HINT, oldDocument) {
                        attempts.incrementAndGet()
                        assertInstanceOf(EmptyProgressIndicator::class.java, ProgressManager.getInstance().progressIndicator)
                        started.countDown()
                        assertTrue(release.await(5, TimeUnit.SECONDS))
                        try {
                            ProgressManager.checkCanceled()
                        } catch (cancelled: ProcessCanceledException) {
                            platformCancellations.incrementAndGet()
                            throw cancelled
                        }
                        analysisCalls.incrementAndGet()
                        context.analysisFacade.inlayHints(context.requestContext(), oldDocument, params)
                    }
                assertTrue(started.await(5, TimeUnit.SECONDS))
                // 外层正式前台通知同步取得抢占资格，内部调用真实 didChange 处理器，避免靠网络时序抢窗口。
                val changed =
                    context.requestExecutor.executeNotification {
                        connection.server.getTextDocumentService().didChange(
                            DidChangeTextDocumentParams(
                                VersionedTextDocumentIdentifier(oldDocument.uri, 2),
                                listOf(TextDocumentContentChangeEvent(updatedText)),
                            ),
                        )
                    }
                release.countDown()
                changed.get(10, TimeUnit.SECONDS)
                val failure = assertThrows(ExecutionException::class.java) { request.get(10, TimeUnit.SECONDS) }
                val protocolFailure = assertInstanceOf(ResponseErrorException::class.java, failure.cause)
                assertEquals(ResponseErrorCode.ContentModified.value, protocolFailure.responseError.code)
                assertFalse(request.isCancelled, "旧文档请求应保留明确 ContentModified，不能当作客户端取消")
                assertEquals(1, attempts.get(), "重试入口必须在旧 action 再次执行前核验 documentStore 身份")
                assertEquals(1, platformCancellations.get())
                assertEquals(0, analysisCalls.get(), "旧文档 facade 分析不得重写最新 overlay")
                val latest = requireNotNull(context.documentStore.get(oldDocument.uri))
                assertNotSame(oldDocument, latest)
                assertLatestSource(connection, context, latest, updatedText)
                assertTrue(logs.records.isEmpty(), "合作取消与 ContentModified 均不应成为 SEVERE")
            } finally {
                release.countDown()
                logs.close()
            }
        }
    }

    /** 客户端取消先被当前标准 PM 观察，动作不重试；随后真实 v2 文档和前台 hover 仍可正常消费。 */
    @Test
    fun cancellingActiveDocumentRequestStopsPlatformWorkWithoutRetryAndKeepsNewDocumentHoverValid() {
        withReadySource { connection, context, oldDocument ->
            val started = CountDownLatch(1)
            val release = CountDownLatch(1)
            val ended = CountDownLatch(1)
            val attempts = AtomicInteger()
            val platformCancellations = AtomicInteger()
            val analysisCalls = AtomicInteger()
            val params =
                InlayHintParams(
                    TextDocumentIdentifier(oldDocument.uri),
                    Range(oldDocument.positionAt(0), oldDocument.positionAt(oldDocument.text.length)),
                )
            val logs = SevereLogRecorder()
            try {
                val request =
                    context.computeBackgroundDocumentRequest(CangjieLspRequest.INLAY_HINT, oldDocument) {
                        attempts.incrementAndGet()
                        assertInstanceOf(EmptyProgressIndicator::class.java, ProgressManager.getInstance().progressIndicator)
                        started.countDown()
                        try {
                            assertTrue(release.await(5, TimeUnit.SECONDS))
                            try {
                                ProgressManager.checkCanceled()
                            } catch (cancelled: ProcessCanceledException) {
                                platformCancellations.incrementAndGet()
                                throw cancelled
                            }
                            analysisCalls.incrementAndGet()
                            context.analysisFacade.inlayHints(context.requestContext(), oldDocument, params)
                        } finally {
                            ended.countDown()
                        }
                    }
                assertTrue(started.await(5, TimeUnit.SECONDS))
                assertTrue(request.cancel(true))
                release.countDown()
                assertThrows(CancellationException::class.java) { request.join() }
                assertTrue(ended.await(5, TimeUnit.SECONDS), "future 取消必须真正结束活动平台动作")
                // 先确认 PM 因客户端取消退出，再发任何前台请求，不能把前台抢占误作取消接线成功。
                assertEquals(1, platformCancellations.get())
                assertEquals(1, attempts.get())
                assertEquals(0, analysisCalls.get())
                val updatedText = oldDocument.text.replace("\"wrong\"", "42")
                context.requestExecutor
                    .executeNotification {
                        connection.server.getTextDocumentService().didChange(
                            DidChangeTextDocumentParams(
                                VersionedTextDocumentIdentifier(oldDocument.uri, 2),
                                listOf(TextDocumentContentChangeEvent(updatedText)),
                            ),
                        )
                    }.get(10, TimeUnit.SECONDS)
                val latest = requireNotNull(context.documentStore.get(oldDocument.uri))
                assertNotSame(oldDocument, latest)
                val hover =
                    requireNotNull(
                        context.requestExecutor
                            .compute(CangjieLspRequest.HOVER) {
                                context.analysisFacade.hover(
                                    context.requestContext(),
                                    latest,
                                    HoverParams(TextDocumentIdentifier(latest.uri), latest.positionAt(latest.text.lastIndexOf("broken()"))),
                                )
                            }.get(10, TimeUnit.SECONDS),
                    )
                val contents = requireNotNull(hover.contents)
                assertTrue(contents.isRight && contents.right.value.isNotBlank() && contents.right.value.contains("broken"))
                assertLatestSource(connection, context, latest, updatedText)
                assertEquals(1, attempts.get(), "已取消的原 action 不能在随后 foreground 请求后复活")
                assertTrue(logs.records.isEmpty(), "客户端取消不应被记录为语义 SEVERE")
            } finally {
                release.countDown()
                logs.close()
            }
        }
    }

    /** 完整 v2 诊断与实际 CFIR return literal 都来自最新文档，拒绝只有 documentStore 文本正确的假成功。 */
    private fun assertLatestSource(
        connection: LspIntegrationTestConnection,
        context: CangjieServerContext,
        document: LspTextDocument,
        expectedText: String,
    ) {
        assertEquals(2, document.version)
        assertEquals(expectedText, document.text)
        assertSame(document, context.documentStore.get(document.uri))
        connection.awaitPublishedDiagnostics(document.uri) { report ->
            report.version == 2 && report.diagnostics.none { it.severity == org.eclipse.lsp4j.DiagnosticSeverity.Error }
        }
        ReadAction.run<RuntimeException> {
            val structure = context.projectStructureState
            val source = requireNotNull(structure.openDocumentSnapshot(document.uri)).psiFile
            assertEquals(expectedText, source.text)
            val module = structure.allSourceLikeModules.filterIsInstance<CaSourceModule>().single()
            val cfirFile = source.getOrBuildCfirFile(module.getResolutionFacade(context.environment.project))
            val function = cfirFile.declarations.filterIsInstance<CfirNamedFunction>().single { it.name.asString() == "broken" }
            val returned = requireNotNull(function.body).statements.filterIsInstance<CfirReturnExpression>().single()
            assertEquals(
                "42",
                assertInstanceOf(CfirLiteralExpression::class.java, returned.result).value.toString(),
                "旧后台请求不能将 wrong 正文写回最新 CFIR",
            )
            assertSame(cfirFile, source.getOrBuildCfirFile(module.getResolutionFacade(context.environment.project)))
        }
        assertTrue(DiagnosticCollectionFailures.drain().isEmpty())
    }

    /** 等待客户端收到真实完整诊断，不能把 didOpen 的异步调度当作已完成的语义前置。 */
    private fun withReadySource(
        source: String = "package sample.background\nfunc broken(): Int64 { return \"wrong\" }\nfunc use(): Int64 { return broken() }\n",
        options: CangjieLspServerOptions = defaultServerOptions(),
        action: (LspIntegrationTestConnection, CangjieServerContext, LspTextDocument) -> Unit,
    ) {
        LspWorkspaceFixtureBuilder().source("Main.cj", source).build().use { fixture ->
            LspIntegrationTestConnection.create(options).use { connection ->
                connection.initialize(fixture.initializeParams())
                connection.initialized()
                val uri = fixture.uri("src/Main.cj")
                connection.openDocument(uri, source)
                connection.awaitPublishedDiagnostics(uri) { report -> report.diagnostics.any { it.code?.left == "RETURN_TYPE_MISMATCH" } }
                connection.clearPublishedDiagnostics()
                val context = connection.server.context
                action(connection, context, requireNotNull(context.documentStore.get(uri)))
            }
        }
    }

    /** JSON-RPC data 的载体类型可改变，正式协议解析后仍核查完整字段及诊断身份。 */
    private fun diagnosticFacts(diagnostics: List<Diagnostic>): List<List<Any?>> =
        diagnostics.map { diagnostic ->
            listOf(
                diagnostic.range,
                diagnostic.code,
                diagnostic.message,
                diagnostic.severity,
                diagnostic.source,
                diagnostic.tags,
                requireNotNull(CangjieLspDiagnosticData.parse(diagnostic.data)),
            )
        }

    private class SevereLogRecorder : Handler() {
        val records = CopyOnWriteArrayList<LogRecord>()
        private val logger = Logger.getLogger(CangjieRequestExecutor::class.java.name)

        init {
            logger.addHandler(this)
        }

        override fun publish(record: LogRecord) {
            if (record.level.intValue() >= Level.SEVERE.intValue()) records += record
        }

        override fun flush() {}

        override fun close() {
            logger.removeHandler(this)
        }
    }
}
