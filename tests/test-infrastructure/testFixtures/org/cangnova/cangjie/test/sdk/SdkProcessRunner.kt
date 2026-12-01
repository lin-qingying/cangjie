package org.cangnova.cangjie.test.sdk

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Runs an SDK process with bounded waiting, output capture, and descendant cleanup. */
object SdkProcessRunner {
    private const val OUTPUT_LIMIT_BYTES = 128 * 1024

    data class Result(
        val command: List<String>,
        val exitCode: Int,
        val output: String,
        val elapsed: Duration,
    )

    class ProcessTimeoutException(
        val command: List<String>,
        val timeout: Duration,
        val output: String,
    ) : IllegalStateException(
            buildString {
                appendLine("SDK process exceeded timeout ${timeout.toSeconds()}s.")
                appendLine("Command: ${command.joinToString(" ")}")
                if (output.isNotBlank()) appendLine("Output tail:\n$output")
            }.trimEnd(),
        )

    fun run(
        command: List<String>,
        timeout: Duration = Duration.ofMinutes(2),
        workingDirectory: Path? = null,
        environment: Map<String, String> = emptyMap(),
    ): Result {
        require(command.isNotEmpty()) { "SDK process command cannot be empty" }
        require(!timeout.isNegative && !timeout.isZero) { "SDK process timeout must be positive" }

        val builder = ProcessBuilder(command).redirectErrorStream(true)
        if (workingDirectory != null) builder.directory(workingDirectory.toFile())
        builder.environment().putAll(environment)

        val startedAt = System.nanoTime()
        val process = builder.start()
        val output = BoundedOutput(OUTPUT_LIMIT_BYTES)
        val reader =
            thread(name = "sdk-process-output-${process.pid()}", isDaemon = true) {
                process.inputStream.use { stream ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read < 0) break
                        output.append(buffer, read)
                    }
                }
            }
        var wasInterrupted = false

        try {
            val completed = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)
            if (!completed) {
                terminateProcessTree(process)
                throw ProcessTimeoutException(command, timeout, output.text())
            }
            return Result(
                command = command,
                exitCode = process.exitValue(),
                output = output.text(),
                elapsed = Duration.ofNanos(System.nanoTime() - startedAt),
            )
        } catch (interruptedException: InterruptedException) {
            wasInterrupted = true
            terminateProcessTree(process)
            throw IllegalStateException(
                "Interrupted while waiting for SDK process: ${command.joinToString(" ")}",
                interruptedException,
            )
        } finally {
            try {
                reader.join(2_000)
            } catch (_: InterruptedException) {
                wasInterrupted = true
            }
            if (reader.isAlive) runCatching { process.inputStream.close() }
            if (wasInterrupted) Thread.currentThread().interrupt()
        }
    }

    private fun terminateProcessTree(process: Process) {
        val descendants =
            process
                .toHandle()
                .descendants()
                .toList()
                .asReversed()
        descendants.forEach { handle -> runCatching { handle.destroy() } }
        process.destroy()
        if (!process.waitFor(500, TimeUnit.MILLISECONDS)) {
            descendants.forEach { handle -> runCatching { handle.destroyForcibly() } }
            process.destroyForcibly()
            process.waitFor(2, TimeUnit.SECONDS)
        }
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
