/*
 * Copyright 2026 LinQingYing. and contributors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package org.cangnova.build.queue

import java.nio.file.Path
import java.nio.file.Paths
import java.util.UUID
import kotlin.system.exitProcess

/**
 * gradle-queue 主入口。
 *
 * - 异常安全：即使 GradleProcessExecutor 抛 IOException/启动失败，也会按顺序释放锁并写 journal 错误条目。
 * - 退出码约定：
 *   0  SUCCESS gradle 成功
 *   1  gradle 失败（BUILD FAILED 透传）
 *   2  USAGE 无 gradle 参数
 *   3  LOCK_TIMEOUT 拿锁超时 / 中断
 *   4  EXEC_ERROR gradlew 启动失败（文件不存在、权限、ProcessBuilder.start IO 问题）
 */
fun main(rawArgs: Array<String>) {
    val opts = parseArgs(rawArgs)
    val projectDir: Path = opts.projectDir.toAbsolutePath().normalize()
    val journal = QueueJournal(projectDir)

    when {
        opts.showQueue -> {
            printQueue(journal)
            exitProcess(0)
        }

        opts.killCurrent -> {
            val ok = killCurrentOwner(projectDir)
            println(
                if (ok) {
                    "[GradleQueue] current owner process tree killed"
                } else {
                    "[GradleQueue] no current owner to kill"
                },
            )
            exitProcess(if (ok) 0 else 1)
        }
    }

    if (opts.args.isEmpty()) {
        System.err.println("[GradleQueue] ERROR: no gradle args. Use --help for usage.")
        printUsage()
        exitProcess(2)
    }

    val id = UUID.randomUUID().toString().substring(0, 8)
    val entry =
        QueueEntry(
            id = id,
            args = opts.args,
            pid = ProcessHandleUtil.currentPid,
            owner = "pid@${ProcessHandleUtil.currentPid}",
            submitAt = System.currentTimeMillis(),
        )
    journal.submit(entry)

    val lock = GlobalProjectLock(projectDir, ownerName = entry.owner)
    try {
        lock.acquire(timeoutMs = opts.timeoutMs, pollMs = 200L)
    } catch (e: Throwable) {
        System.err.println("[GradleQueue] LOCK ERROR: ${e.message}")
        journal.markFinished(id, -3)
        exitProcess(3)
    }

    try {
        journal.markRunning(id)
        val executor =
            GradleProcessExecutor(
                projectDir = projectDir,
                gradlewOverride = opts.gradlewOverride,
                execDir = opts.execDir,
                forceNoDaemon = opts.forceNoDaemon,
            )
        val result =
            try {
                executor.exec(args = opts.args, inheritIO = !opts.captureOutput)
            } catch (t: Throwable) {
                // gradlew 未找到 / ProcessBuilder.start 抛 IOException / 权限问题等
                System.err.println("[GradleQueue] EXEC ERROR: ${t.message}")
                t.printStackTrace(System.err)
                journal.markFinished(id, -4)
                exitProcess(4)
            }
        journal.markFinished(id, result.exitCode)
        when (result.exitCode) {
            0 -> System.err.println("[GradleQueue] gradlew finished success (exitCode=0)")
            else -> System.err.println("[GradleQueue] gradlew finished with exitCode=${result.exitCode}")
        }
        exitProcess(result.exitCode)
    } finally {
        runCatching { lock.release() }
    }
}

// -------- CLI --------

private data class CliOptions(
    val projectDir: Path,
    val args: List<String>,
    val showQueue: Boolean,
    val killCurrent: Boolean,
    val timeoutMs: Long,
    val captureOutput: Boolean,
    val forceNoDaemon: Boolean,
    /** 覆盖默认的 `<projectDir>/gradlew(.bat)`，供子项目（如 intellij-ide 复合构建）复用全局锁。 */
    val gradlewOverride: Path?,
    /** ProcessBuilder 的工作目录；默认与 projectDir 相同。 */
    val execDir: Path?,
)

private fun parseArgs(raw: Array<String>): CliOptions {
    var projectDir: Path = Paths.get(System.getProperty("user.dir"))
    var timeoutMin: Long? = null
    var capture = false
    var forceNoDaemon = false
    var showQueue = false
    var kill = false
    var gradlewOverride: Path? = null
    var execDir: Path? = null
    val positional = mutableListOf<String>()
    var i = 0
    while (i < raw.size) {
        val a = raw[i]
        when {
            a == "--project-dir" || a == "-p" -> {
                require(i + 1 < raw.size) { "$a requires an argument" }
                projectDir = Paths.get(raw[++i])
            }

            a.startsWith("--project-dir=") -> {
                projectDir = Paths.get(a.substringAfter('='))
            }

            a == "--gradlew" -> {
                require(i + 1 < raw.size) { "$a requires an argument" }
                gradlewOverride = Paths.get(raw[++i])
            }

            a.startsWith("--gradlew=") -> {
                gradlewOverride = Paths.get(a.substringAfter('='))
            }

            a == "--exec-dir" -> {
                require(i + 1 < raw.size) { "$a requires an argument" }
                execDir = Paths.get(raw[++i])
            }

            a.startsWith("--exec-dir=") -> {
                execDir = Paths.get(a.substringAfter('='))
            }

            a == "--timeout-minutes" -> {
                require(i + 1 < raw.size) { "$a requires an argument" }
                timeoutMin = raw[++i].toLong()
            }

            a.startsWith("--timeout-minutes=") -> {
                timeoutMin = a.substringAfter('=').toLong()
            }

            a == "--capture" -> {
                capture = true
            }

            a == "--force-no-daemon" -> {
                forceNoDaemon = true
            }

            a == "--show-queue" -> {
                showQueue = true
            }

            a == "--kill-current" -> {
                kill = true
            }

            a == "--help" || a == "-h" -> {
                printUsage()
                exitProcess(0)
            }

            else -> {
                positional += a
            }
        }
        i++
    }
    return CliOptions(
        projectDir = projectDir,
        args = positional,
        showQueue = showQueue,
        killCurrent = kill,
        timeoutMs = timeoutMin?.let { it * 60 * 1000L } ?: Long.MAX_VALUE,
        captureOutput = capture,
        forceNoDaemon = forceNoDaemon,
        gradlewOverride = gradlewOverride,
        execDir = execDir,
    )
}

private fun printUsage() {
    println(
        """
        |gradle-queue-cli - serialize gradlew invocations globally for a single project root.
        |
        |Exit codes:
        |  0 gradle succeeded (BUILD SUCCESSFUL)
        |  1 gradle failed   (BUILD FAILED / task not found)
        |  2 usage error: no gradle task args
        |  3 lock timeout / interrupted / cannot acquire queue lock
        |  4 exec error: gradlew not found / permission denied / ProcessBuilder I/O failure
        |
        |Usage:
        |  java -jar gradle-queue-cli.jar [OPTIONS] [GRADLE_ARGS...]
        |
        |Options:
        |  -p, --project-dir <path>            Project root (default: current working directory)
        |      --timeout-minutes <N>           Abort if lock is not acquired within N minutes (exit code 3)
        |      --show-queue                    Print WAITING/RUNNING/DONE queue entries and exit 0
        |      --kill-current                  Kill the whole process tree of current lock owner and exit
        |      --capture                       Dup stdout/stderr into memory (for CI scripts)
        |      --force-no-daemon               Disable Gradle Daemon reuse. Only use for CI/diagnosis.
        |  -h, --help                          Show this help
        """.trimMargin(),
    )
}

private fun printQueue(journal: QueueJournal) {
    val list = journal.snapshot()
    if (list.isEmpty()) {
        println("[GradleQueue] queue is empty")
        return
    }
    println("[GradleQueue] queue snapshot (${list.size} entries):")
    list.forEachIndexed { idx, e ->
        val ageSec = (System.currentTimeMillis() - e.submitAt) / 1000
        val extra =
            when (e.status) {
                QueueEntry.Status.RUNNING -> "runningSec=$ageSec exitCode=${e.exitCode}"
                QueueEntry.Status.WAITING -> "waitedSec=$ageSec"
                QueueEntry.Status.DONE -> "done exitCode=${e.exitCode} finishedAtSec=${(e.finishedAt ?: 0L) / 1000}"
            }
        println("  #$idx [${e.status}] id=${e.id} pid=${e.pid} $extra args=${e.args.joinToString(" ")}")
    }
}

private fun killCurrentOwner(projectDir: Path): Boolean {
    val ownerFile = projectDir.resolve(".gradle").resolve("queue").resolve("owner.pid")
    if (!java.nio.file.Files
            .exists(ownerFile)
    ) {
        return false
    }
    val pid =
        runCatching {
            java.nio.file.Files
                .readAllLines(ownerFile, Charsets.UTF_8)
                .firstOrNull()
                ?.trim()
                ?.toLongOrNull()
        }.getOrNull() ?: return false
    return ProcessHandleUtil.killPid(pid)
}
