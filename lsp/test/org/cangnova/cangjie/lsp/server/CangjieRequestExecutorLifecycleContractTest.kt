package org.cangnova.cangjie.lsp.server

import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.DiagnosticCollectionFailures
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import java.util.concurrent.CancellationException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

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

    /** 宏发布回调来自工作线程时，延迟通知仍必须排队，不能在当前分析读事务内重入刷新。 */
    @Test
    fun `deferred notification does not run inline on the same worker`() {
        val events = CopyOnWriteArrayList<String>()
        val deferred = AtomicReference<CompletableFuture<Unit>>()
        CangjieRequestExecutor().use { executor ->
            executor
                .compute(CangjieLspRequest.REFERENCES) {
                    events += "current-start"
                    val notification = executor.deferNotification { events += "deferred" }
                    deferred.set(notification)
                    assertTrue(!notification.isDone, "worker 内提交的 deferred notification 必须等待当前动作退出")
                    assertEquals(listOf("current-start"), events)
                    events += "current-end"
                }.get(5, TimeUnit.SECONDS)
            deferred.get().get(5, TimeUnit.SECONDS)
            assertEquals(listOf("current-start", "current-end", "deferred"), events)
        }
    }

    /** 由 worker 自身排队的宏刷新在 close 时同样必须完成取消，不能留下永不完成的 future。 */
    @Test
    fun `shutdown cancels deferred notification queued by the worker`() {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val deferred = AtomicReference<CompletableFuture<Unit>>()
        val executor = CangjieRequestExecutor()
        try {
            executor.compute(CangjieLspRequest.REFERENCES) {
                deferred.set(
                    executor.deferNotification {
                        throw AssertionError("关闭时尚未执行的 deferred notification 不得访问已释放的分析环境")
                    },
                )
                started.countDown()
                try {
                    release.await()
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            executor.close()
            val notification = deferred.get()
            assertTrue(notification.isDone, "close 必须完成 deferred notification 的等待方")
            assertTrue(notification.isCancelled)
            assertThrows(CancellationException::class.java) { notification.join() }
            assertThrows(RejectedExecutionException::class.java) { executor.deferNotification {} }
        } finally {
            release.countDown()
            executor.close()
        }
    }
}
