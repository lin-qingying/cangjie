package org.cangnova.cangjie.cfir.serialization.deserialize

import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressManager
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.parsing.CangJieParserDefinition
import org.cangnova.cangjie.test.testFramework.CjParsingTestCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.LockSupport
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 通过真实 Core ProgressManager 验证共享 CJO 事务锁的取消、发布与回滚重入协议。 */
class CjoMaterializationCancellationTest : CjParsingTestCase("", "cj", CangJieFileType.INSTANCE, CangJieParserDefinition()) {
    @BeforeEach fun setUpFixture() = setUp()

    @AfterEach fun tearDownFixture() = tearDown()

    /** 等待线程取消时，原事务仍持锁；被取消线程不能执行读取或污染下一轮发布。 */
    @Test
    fun canceledReaderLeavesTheQueueBeforeTheHolderReleasesItsTransaction() {
        val materialization = CjoDeclarationMaterialization()
        val holderEntered = CountDownLatch(1)
        val releaseHolder = CountDownLatch(1)
        val readerAttempted = CountDownLatch(1)
        val readerThread = AtomicReference<Thread>()
        val readerActionRan = AtomicBoolean(false)
        val publications = AtomicInteger()
        val executor = Executors.newFixedThreadPool(2)
        try {
            val holder =
                executor.submit<Int> {
                    materialization.read {
                        materialization.onCompletion(publish = { publications.incrementAndGet() }, fail = {})
                        holderEntered.countDown()
                        check(releaseHolder.await(10, TimeUnit.SECONDS)) { "test must release the original CJO transaction" }
                        42
                    }
                }
            assertTrue(holderEntered.await(5, TimeUnit.SECONDS), "持锁线程必须先进入真实 materialization.read")
            val indicator = EmptyProgressIndicator()
            val reader =
                executor.submit<ProcessCanceledException?> {
                    try {
                        ProgressManager.getInstance().runProcess(
                            {
                                readerThread.set(Thread.currentThread())
                                readerAttempted.countDown()
                                materialization.read {
                                    readerActionRan.set(true)
                                    materialization.onCompletion(publish = { publications.incrementAndGet() }, fail = {})
                                }
                            },
                            indicator,
                        )
                        null
                    } catch (failure: ProcessCanceledException) {
                        failure
                    }
                }
            assertTrue(readerAttempted.await(5, TimeUnit.SECONDS))
            val waitingThread = kotlin.test.assertNotNull(readerThread.get())
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
            while (!materialization.lock.hasQueuedThread(waitingThread) && System.nanoTime() < deadline) {
                LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(1))
            }
            assertTrue(materialization.lock.hasQueuedThread(waitingThread), "必须观察到线程实际等待 CJO 锁，不能只取消尚未执行的任务")
            indicator.cancel()
            assertIs<ProcessCanceledException>(reader.get(5, TimeUnit.SECONDS))
            assertFalse(holder.isDone, "取消等待读者不得要求原持锁事务先结束")
            assertEquals(1L, releaseHolder.count)
            assertFalse(readerActionRan.get(), "取消的等待读者不得执行读取 action")
            assertEquals(0, publications.get(), "持锁事务尚未提交，取消读者也不得登记或执行发布")

            releaseHolder.countDown()
            assertEquals(42, holder.get(5, TimeUnit.SECONDS))
            assertEquals(1, publications.get())
            val next =
                materialization.read {
                    materialization.onCompletion(publish = { publications.incrementAndGet() }, fail = {})
                    84
                }
            assertEquals(84, next)
            assertEquals(2, publications.get(), "锁释放后的新读者必须能够正常提交自己的产品")
        } finally {
            releaseHolder.countDown()
            executor.shutdownNow()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS), "测试线程不得泄漏到下一条用例")
        }
    }

    /** 已持锁线程在取消回滚中可重入只读 action，新的取消检查不能中断资源恢复。 */
    @Test
    fun canceledOwnerDoesNotPublishAndRollbackCanReenterTheHeldLock() {
        val materialization = CjoDeclarationMaterialization()
        val indicator = EmptyProgressIndicator()
        var published = false
        var rollbackReentered = false
        var failureSeen: Throwable? = null
        val cancellation =
            assertFailsWith<ProcessCanceledException> {
                ProgressManager.getInstance().runProcess(
                    {
                        materialization.read {
                            materialization.onCompletion(
                                publish = { published = true },
                                fail = { failure ->
                                    failureSeen = failure
                                    materialization.read { rollbackReentered = true }
                                },
                            )
                            indicator.cancel()
                            ProgressManager.checkCanceled()
                        }
                    },
                    indicator,
                )
            }
        assertFalse(published)
        assertTrue(rollbackReentered, "回滚期间的持锁重入不能再次被取消拦截")
        assertTrue(failureSeen === cancellation)
        assertTrue(cancellation.suppressed.isEmpty(), "回滚不得生成第二个取消异常")
        assertEquals(
            42,
            materialization.read {
                materialization.onCompletion(publish = { published = true }, fail = {})
                42
            },
        )
        assertTrue(published, "被取消事务清理后，下一轮真实读取必须正常发布")
    }
}
