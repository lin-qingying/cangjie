package org.cangnova.cangjie.utils.process

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.time.Duration

class BoundedProcessRunnerTest {
    @Test
    fun `captures stdout and stderr tails`() {
        assumeUnixShell()

        val result =
            BoundedProcessRunner.run(
                command = listOf("bash", "-c", "printf 'stdout-tail'; printf 'stderr-tail' >&2"),
                timeout = Duration.ofSeconds(10),
                outputLimitBytes = 5,
            )

        assertEquals(0, result.exitCode)
        assertEquals("-tail", result.stdout)
        assertEquals("-tail", result.stderr)
    }

    @Test
    fun `timeout kills the process and its child`() {
        assumeUnixShell()

        val failure =
            org.junit.jupiter.api.Assertions.assertThrows(BoundedProcessRunner.ProcessTimeoutException::class.java) {
                BoundedProcessRunner.run(
                    command = listOf("bash", "-c", "echo ROOT_PID=$$; sleep 60 & echo CHILD_PID=$!; wait"),
                    timeout = Duration.ofSeconds(1),
                )
            }
        val pids =
            listOf("ROOT_PID", "CHILD_PID").map { label ->
                Regex("$label=(\\d+)")
                    .find(failure.stdout)
                    ?.groupValues
                    ?.get(1)
                    ?.toLongOrNull()
            }
        assertTrue(pids.all { it != null }, "timeout output should include the process tree PIDs: ${failure.stdout}")

        repeat(20) {
            val anyAlive = pids.filterNotNull().any { ProcessHandle.of(it).map(ProcessHandle::isAlive).orElse(false) }
            if (!anyAlive) return@repeat
            Thread.sleep(50)
        }
        pids.filterNotNull().forEach { pid ->
            assertFalse(ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false), "process $pid survived timeout cleanup")
        }
        assertTrue(failure.message!!.contains("sleep 60"))
    }

    private fun assumeUnixShell() {
        assumeTrue(!System.getProperty("os.name").lowercase().contains("win"), "requires the Bash shell available on CI runners")
    }
}
