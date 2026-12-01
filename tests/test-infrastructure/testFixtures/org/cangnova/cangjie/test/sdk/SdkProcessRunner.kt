package org.cangnova.cangjie.test.sdk

import org.cangnova.cangjie.utils.process.BoundedProcessRunner
import java.nio.file.Path
import java.time.Duration

/** Test-facing SDK process wrapper backed by the shared bounded process runner. */
object SdkProcessRunner {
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
        private val environment: Map<String, String> = emptyMap(),
    ) : IllegalStateException(
            buildString {
                appendLine("SDK process exceeded timeout ${timeout.toSeconds()}s.")
                appendLine("Command: ${command.joinToString(" ")}")
                appendLine(
                    "SDK: ${environment["CANGJIE_SDK_VERSION"] ?: System.getenv("CANGJIE_SDK_VERSION") ?: "unknown"}; " +
                        "CJC: ${environment["CANGJIE_CJC_VERSION"] ?: System.getenv("CANGJIE_CJC_VERSION") ?: "unknown"}; " +
                        "home: ${environment["CANGJIE_HOME"] ?: System.getenv("CANGJIE_HOME") ?: "unknown"}",
                )
                if (output.isNotBlank()) appendLine("Output tail:\n$output")
            }.trimEnd(),
        )

    fun run(
        command: List<String>,
        timeout: Duration = Duration.ofMinutes(2),
        workingDirectory: Path? = null,
        environment: Map<String, String> = emptyMap(),
    ): Result {
        val result =
            try {
                BoundedProcessRunner.run(
                    command = command,
                    timeout = timeout,
                    workingDirectory = workingDirectory,
                    environment = environment,
                    redirectErrorStream = true,
                )
            } catch (failure: BoundedProcessRunner.ProcessTimeoutException) {
                throw ProcessTimeoutException(command, timeout, failure.stdout + failure.stderr, environment)
            }
        return Result(command, result.exitCode, result.stdout, result.elapsed)
    }
}
