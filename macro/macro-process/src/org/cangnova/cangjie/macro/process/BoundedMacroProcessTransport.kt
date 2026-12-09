package org.cangnova.cangjie.macro.process

import java.io.IOException
import java.time.Duration
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicLong

/** Adds a response deadline to blocking protocol I/O and terminates the owned server on expiry. */
internal class BoundedMacroProcessTransport(
    private val delegate: MacroProcessTransport,
    private val timeout: Duration,
    private val description: String,
    private val terminateProcess: () -> Unit,
) : MacroProcessTransport {
    init {
        require(!timeout.isNegative && !timeout.isZero) { "Macro process timeout must be positive" }
    }

    override fun send(payload: ByteArray) {
        runBounded("send") { delegate.send(payload) }
    }

    override fun receive(): ByteArray = runBounded("receive") { delegate.receive() }

    override fun close() = delegate.close()

    private fun <T> runBounded(
        operation: String,
        action: () -> T,
    ): T {
        val task = FutureTask<T> { action() }
        Thread(task, "macro-server-$operation-${nextThreadId.incrementAndGet()}")
            .apply {
                isDaemon = true
                start()
            }

        try {
            return task.get(timeout.toMillis(), TimeUnit.MILLISECONDS)
        } catch (failure: TimeoutException) {
            task.cancel(true)
            terminateAfterFailure(failure)
            throw IOException("$description $operation exceeded timeout ${timeout.toSeconds()}s", failure)
        } catch (failure: InterruptedException) {
            task.cancel(true)
            terminateAfterFailure(failure)
            Thread.currentThread().interrupt()
            throw IOException("Interrupted during $description $operation", failure)
        } catch (failure: ExecutionException) {
            val cause = failure.cause ?: failure
            when (cause) {
                is IOException -> throw cause
                is RuntimeException -> throw cause
                is Error -> throw cause
                else -> throw IOException("$description $operation failed", cause)
            }
        }
    }

    private fun terminateAfterFailure(cause: Throwable) {
        runCatching(terminateProcess).onFailure(cause::addSuppressed)
        runCatching(delegate::close).onFailure(cause::addSuppressed)
    }

    private companion object {
        val nextThreadId = AtomicLong()
    }
}
