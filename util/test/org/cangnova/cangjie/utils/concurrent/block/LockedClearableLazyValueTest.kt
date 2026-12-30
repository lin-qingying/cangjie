package org.cangnova.cangjie.utils.concurrent.block

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.ReentrantLock

class LockedClearableLazyValueTest {
    @Test
    fun `reentrant lock memoizes and drops cleanly`() {
        val evaluations = AtomicInteger(0)
        val lazyValue =
            LockedClearableLazyValue(ReentrantLock()) {
                "v${evaluations.incrementAndGet()}"
            }

        assertEquals("v1", lazyValue.get())
        assertEquals("v1", lazyValue.get())
        assertEquals(1, evaluations.get())

        lazyValue.drop()
        assertEquals("v2", lazyValue.get())
        assertEquals(2, evaluations.get())
    }

    @Test
    fun `reentrant lock wait responds to thread interruption`() {
        val lock = ReentrantLock()
        val lazyValue = LockedClearableLazyValue(lock) { "computed" }
        val entered = CountDownLatch(1)
        val interrupted = CountDownLatch(1)

        lock.lock()
        try {
            val waiter =
                Thread {
                    entered.countDown()
                    assertThrows(InterruptedException::class.java) {
                        lazyValue.get()
                    }
                    if (Thread.currentThread().isInterrupted) {
                        interrupted.countDown()
                    }
                }
            waiter.start()
            assertTrue(entered.await(2, TimeUnit.SECONDS))
            Thread.sleep(30)
            waiter.interrupt()
            assertTrue(interrupted.await(2, TimeUnit.SECONDS))
            waiter.join(2000)
        } finally {
            lock.unlock()
        }

        assertEquals("computed", lazyValue.get())
    }
}
