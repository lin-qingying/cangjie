package org.cangnova.cangjie.utils.process

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Executes external commands with bounded output capture, waiting, and process-tree cleanup. */
object BoundedProcessRunner {
    const val DEFAULT_OUTPUT_LIMIT_BYTES = 128 * 1024

    data class Result(
        val exitCode: Int,
        val stdout: String,
        val stderr: String,
        val elapsed: Duration,
    )

    class ProcessTimeoutException(
        val command: List<String>,
        val timeout: Duration,
        val stdout: String,
        val stderr: String,
    ) : IllegalStateException(
            buildString {
                appendLine("Process exceeded timeout ${timeout.toSeconds()}s.")
                appendLine("Command: ${command.joinToString(" ")}")
                if (stdout.isNotBlank()) appendLine("Stdout tail:\n$stdout")
                if (stderr.isNotBlank()) appendLine("Stderr tail:\n$stderr")
            }.trimEnd(),
        )

    fun run(
        command: List<String>,
        timeout: Duration,
        workingDirectory: Path? = null,
        environment: Map<String, String> = emptyMap(),
        redirectErrorStream: Boolean = false,
        outputLimitBytes: Int = DEFAULT_OUTPUT_LIMIT_BYTES,
    ): Result {
        require(command.isNotEmpty()) { "Process command cannot be empty" }
        require(!timeout.isNegative && !timeout.isZero) { "Process timeout must be positive" }
        require(outputLimitBytes > 0) { "Process output limit must be positive" }

        val builder = ProcessBuilder(command).redirectErrorStream(redirectErrorStream)
        workingDirectory?.let { builder.directory(it.toFile()) }
        builder.environment().putAll(environment)

        val startedAt = System.nanoTime()
        val process = builder.start()
        val stdout = BoundedOutput(outputLimitBytes)
        val stderr = BoundedOutput(outputLimitBytes)
        val readers =
            buildList {
                add(readStream(process.inputStream, stdout, "process-stdout-${process.pid()}"))
                if (!redirectErrorStream) {
                    add(readStream(process.errorStream, stderr, "process-stderr-${process.pid()}"))
                }
            }
        var wasInterrupted = false

        try {
            if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                terminateProcessTree(process)
                readers.forEach { reader ->
                    try {
                        reader.join(2_000)
                    } catch (_: InterruptedException) {
                        wasInterrupted = true
                    }
                }
                if (readers.any(Thread::isAlive)) {
                    runCatching { process.inputStream.close() }
                    runCatching { process.errorStream.close() }
                }
                throw ProcessTimeoutException(command, timeout, stdout.text(), stderr.text())
            }
            awaitOutputReaders(process, readers)
            return Result(
                exitCode = process.exitValue(),
                stdout = stdout.text(),
                stderr = stderr.text(),
                elapsed = Duration.ofNanos(System.nanoTime() - startedAt),
            )
        } catch (interruptedException: InterruptedException) {
            wasInterrupted = true
            terminateProcessTree(process)
            throw IllegalStateException(
                "Interrupted while waiting for process: ${command.joinToString(" ")}",
                interruptedException,
            )
        } finally {
            readers.forEach { reader ->
                try {
                    reader.join(2_000)
                } catch (_: InterruptedException) {
                    wasInterrupted = true
                }
            }
            if (readers.any(Thread::isAlive)) {
                runCatching { process.inputStream.close() }
                runCatching { process.errorStream.close() }
            }
            if (wasInterrupted) Thread.currentThread().interrupt()
        }
    }

    private fun awaitOutputReaders(
        process: Process,
        readers: List<Thread>,
    ) {
        readers.forEach { it.join(2_000) }
        if (readers.any(Thread::isAlive)) {
            // A child that outlives the command can keep an inherited pipe open. Do not let
            // output capture outlive the process runner's bounded wait in that case.
            runCatching { process.inputStream.close() }
            runCatching { process.errorStream.close() }
            readers.forEach { it.join(2_000) }
        }
        check(readers.none(Thread::isAlive)) {
            "Process output readers did not finish after the command exited"
        }
    }

    private fun readStream(
        stream: java.io.InputStream,
        output: BoundedOutput,
        threadName: String,
    ): Thread =
        thread(name = threadName, isDaemon = true) {
            stream.use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.append(buffer, read)
                }
            }
        }

    private fun terminateProcessTree(process: Process) {
        var wasInterrupted = Thread.interrupted()
        try {
            val processHandles =
                process
                    .toHandle()
                    .descendants()
                    .toList()
                    .asReversed() + process.toHandle()
            processHandles.forEach { handle -> runCatching { handle.destroy() } }
            process.destroy()
            wasInterrupted = waitForExit(processHandles, 500, wasInterrupted)

            processHandles.filter { it.isAlive }.forEach { handle -> runCatching { handle.destroyForcibly() } }
            process.destroyForcibly()
            wasInterrupted = waitForExit(processHandles, 2_000, wasInterrupted)
        } finally {
            if (wasInterrupted) Thread.currentThread().interrupt()
        }
    }

    private fun waitForExit(
        handles: List<ProcessHandle>,
        timeoutMillis: Long,
        interrupted: Boolean,
    ): Boolean {
        var wasInterrupted = interrupted
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis)
        while (handles.any(ProcessHandle::isAlive) && System.nanoTime() < deadline) {
            try {
                Thread.sleep(10)
            } catch (_: InterruptedException) {
                wasInterrupted = true
            }
        }
        return wasInterrupted
    }

    private class BoundedOutput(
        private val limit: Int,
    ) {
        private val bytes = ByteArrayOutputStream()

        @Synchronized
        fun append(
            buffer: ByteArray,
            length: Int,
        ) {
            bytes.write(buffer, 0, length)
            val current = bytes.toByteArray()
            if (current.size > limit) {
                bytes.reset()
                bytes.write(current, current.size - limit, limit)
            }
        }

        @Synchronized
        fun text(): String = bytes.toByteArray().toString(StandardCharsets.UTF_8)
    }
}
