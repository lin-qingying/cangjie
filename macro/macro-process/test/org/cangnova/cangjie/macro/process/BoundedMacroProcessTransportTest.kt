package org.cangnova.cangjie.macro.process

import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean

class BoundedMacroProcessTransportTest {
    @Test
    fun `receive timeout terminates the server and reports toolchain identity`() {
        val delegate = BlockingMacroTransport()
        val terminated = AtomicBoolean(false)
        val transport =
            BoundedMacroProcessTransport(
                delegate = delegate,
                timeout = Duration.ofMillis(100),
                description = "LSPMacroServer SDK 1.2.1 CJC 1.2.1",
                terminateProcess = { terminated.set(true) },
            )

        val failure = assertThrows(IOException::class.java) { transport.receive() }

        assertTrue(terminated.get(), "server termination callback should run after a receive timeout")
        assertTrue(delegate.closed.get(), "the blocked protocol transport should be closed after timeout")
        assertTrue(failure.message!!.contains("SDK 1.2.1 CJC 1.2.1"))
    }

    private class BlockingMacroTransport : MacroProcessTransport {
        val closed = AtomicBoolean(false)
        private val unblock = CountDownLatch(1)

        override fun send(payload: ByteArray) = Unit

        override fun receive(): ByteArray {
            unblock.await()
            return ByteArray(0)
        }

        override fun close() {
            closed.set(true)
            unblock.countDown()
        }
    }
}
