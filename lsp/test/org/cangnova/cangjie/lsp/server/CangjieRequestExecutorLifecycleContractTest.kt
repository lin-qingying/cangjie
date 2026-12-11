package org.cangnova.cangjie.lsp.server

import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.DiagnosticCollectionFailures
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import java.util.concurrent.CancellationException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger

/** 直接使用真实产品执行器验证队列收尾，不替换 server/engine 或模拟语义结果。 */
@Timeout(10)
class CangjieRequestExecutorLifecycleContractTest {
    @Test
    fun `shutdown waits for active diagnostic collection cleanup`() {
        val started = CountDownLatch(1)
        val interrupted = CountDownLatch(1)
        val finishCleanup = CountDownLatch(1)
        val executor = CangjieRequestExecutor()
        val closingExecutor = Executors.newSingleThreadExecutor()
        try {
            executor.executeNotification {
                DiagnosticCollectionFailures.withCollection {
                    started.countDown()
                    try {
                        finishCleanup.await()
                    } catch (_: InterruptedException) {
                        // 诊断取消仍要完成批次收尾；控制此边界以验证 close 不能提前返回。
                        interrupted.countDown()
                        finishCleanup.await()
                    }
                }
            }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            val closing = closingExecutor.submit { executor.close() }
            assertTrue(interrupted.await(5, TimeUnit.SECONDS))
            assertThrows(TimeoutException::class.java) { closing.get(100, TimeUnit.MILLISECONDS) }
            finishCleanup.countDown()
            closing.get(5, TimeUnit.SECONDS)
            DiagnosticCollectionFailures.clearAll()
        } finally {
            finishCleanup.countDown()
            closingExecutor.shutdownNow()
            executor.close()
        }
    }

    @Test
    fun `shutdown completes queued notification futures`() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val executor = CangjieRequestExecutor()
        try {
            executor.compute(CangjieLspRequest.REFERENCES) {
                started.countDown()
                try {
                    release.await()
                } catch (_: InterruptedException) {
                    // 此动作仅控制真实 worker 的占用；关闭中断是该调度门的预期收尾。
                    Thread.currentThread().interrupt()
                }
            }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            val queued = executor.executeNotification {
                throw AssertionError("关闭前排队且尚未开始的通知不得在关闭后执行")
            }
            executor.close()
            assertTrue(queued.isDone, "shutdownNow 排空任务后，通知等待方也必须完成")
            assertTrue(queued.isCancelled)
            assertThrows(CancellationException::class.java) { queued.join() }
            assertThrows(RejectedExecutionException::class.java) { executor.executeNotification {} }
        } finally {
            release.countDown()
            executor.close()
        }
    }

    @Test
    fun `notification diagnostics reentry completes on the same worker`() {
        val executions = AtomicInteger()
        CangjieRequestExecutor().use { executor ->
            val outer = executor.executeNotification {
                executor.compute(CangjieLspRequest.PUBLISH_DIAGNOSTICS) {
                    executions.incrementAndGet()
                }.join()
            }
            outer.get(5, TimeUnit.SECONDS)
            assertEquals(1, executions.get(), "通知中的正式诊断刷新不能排队等待自己")
        }
    }
}
