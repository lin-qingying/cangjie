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

import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.isExecutable
import kotlin.io.path.name

/**
 * 执行真实 gradlew 的 ProcessBuilder 包装。
 *
 * Windows 使用 `cmd.exe /s /c "...<bat> args..."` 鲁棒模式：
 *   - `/s` 让 cmd.exe 明确去掉首尾引号；
 *   - 整串命令作为一个 ProcessBuilder 元素传入，内部自己保证路径与每个参数的双引号包裹，
 *     从而避免之前"三层双引号 `"""grad.bat""" args`"在含 `&`/空格/含引号参数时行为因 Windows/JDK 版本而异的问题。
 *
 * Unix 直接执行 gradlew 本身。
 */
internal data class ExecResult(
    val exitCode: Int,
    val pid: Long,
    val stdout: String?,
    val stderr: String?,
)

internal class GradleProcessExecutor(
    private val projectDir: Path,
    /** 覆盖默认的 `<projectDir>/gradlew(.bat)`，供子项目复用全局锁执行自己的构建。 */
    private val gradlewOverride: Path? = null,
    /** ProcessBuilder 工作目录；默认与 projectDir 相同。 */
    private val execDir: Path? = null,
    private val forceNoDaemon: Boolean = false,
) {
    fun exec(
        args: List<String>,
        envExtra: Map<String, String> = emptyMap(),
        inheritIO: Boolean = true,
    ): ExecResult {
        val gradlew = findGradlew()
        val gradlewArgs =
            buildList<String> {
                if (forceNoDaemon) add("--no-daemon")
                addAll(args)
            }
        val cmd = buildCommand(gradlew, gradlewArgs)
        logCommand(cmd, forceNoDaemon)

        val pb = ProcessBuilder(cmd).directory((execDir ?: projectDir).toFile())
        if (envExtra.isNotEmpty()) pb.environment().putAll(envExtra)
        if (inheritIO) pb.inheritIO() else pb.redirectErrorStream(false)

        val process = pb.start()
        val pid = process.pid()
        return if (inheritIO) {
            ExecResult(process.waitFor(), pid, null, null)
        } else {
            pumpWithCapture(process)
        }
    }

    // ---------- Windows/Unix 命令构造 ----------

    private fun buildCommand(
        gradlew: Path,
        args: List<String>,
    ): List<String> {
        val isWindows = gradlew.name.endsWith(".bat", ignoreCase = true)
        return if (isWindows) {
            buildWindowsCommand(gradlew, args)
        } else {
            buildUnixCommand(gradlew, args)
        }
    }

    /**
     * Windows：
     * ```
     * cmd.exe /s /c "\"d:\path with space\gradlew.bat\" \"--tests\" \"My Test\""
     * ```
     * 即：/s /c 后跟一个元素。该元素首尾必须带双引号，cmd.exe 会由 /s 剥掉这一对后作为
     * 真正要执行的命令行继续解析，从而保证路径/参数里的引号语义稳定。
     */
    private fun buildWindowsCommand(
        gradlew: Path,
        args: List<String>,
    ): List<String> {
        val inner =
            buildString {
                append('"') // 左首引号（被 /s 剥掉）
                append(quoteCmdArg(gradlew.toString())) // bat 路径（必要时自动带引号）
                for (a in args) {
                    append(' ')
                    append(quoteCmdArg(a))
                }
                append('"') // 右尾引号（被 /s 剥掉）
            }
        return listOf("cmd.exe", "/s", "/c", inner)
    }

    private fun buildUnixCommand(
        gradlew: Path,
        args: List<String>,
    ): List<String> =
        ArrayList<String>(args.size + 1).apply {
            add(gradlew.toString())
            addAll(args)
        }

    /**
     * 给 cmd 子进程的"一段命令片段"加引号：
     * - 若片段本身含空格/元字符（& | ^ < > ( )），包一对双引号；
     * - 片段内原有的 `"` 加倍成 `""`（cmd 的经典转义）。
     */
    private fun quoteCmdArg(arg: String): String {
        val needsQuote =
            arg.isEmpty() ||
                arg.any { it.isWhitespace() || it == '&' || it == '|' || it == '^' || it == '<' || it == '>' || it == '(' || it == ')' }
        val escaped = if ('"' in arg) arg.replace("\"", "\"\"") else arg
        return if (needsQuote) "\"$escaped\"" else escaped
    }

    // ---------- IO ----------

    private fun pumpWithCapture(process: Process): ExecResult {
        val outBuf = StringBuilder()
        val errBuf = StringBuilder()
        val outThread =
            Thread {
                BufferedReader(InputStreamReader(process.inputStream, StandardCharsets.UTF_8)).useLines { seq ->
                    seq.forEach { line ->
                        println(line)
                        synchronized(outBuf) { outBuf.append(line).append('\n') }
                    }
                }
            }.apply {
                isDaemon = true
                start()
            }
        val errThread =
            Thread {
                BufferedReader(InputStreamReader(process.errorStream, StandardCharsets.UTF_8)).useLines { seq ->
                    seq.forEach { line ->
                        System.err.println(line)
                        synchronized(errBuf) { errBuf.append(line).append('\n') }
                    }
                }
            }.apply {
                isDaemon = true
                start()
            }
        val exitCode = process.waitFor()
        outThread.join(2000)
        errThread.join(2000)
        return ExecResult(
            exitCode = exitCode,
            pid = process.pid(),
            stdout = outBuf.toString().ifBlank { null },
            stderr = errBuf.toString().ifBlank { null },
        )
    }

    private fun logCommand(
        cmd: List<String>,
        forceNoDaemon: Boolean,
    ) {
        System.err.println(
            buildString {
                append("[GradleQueue] exec: ")
                append(cmd.joinToString(" "))
                if (forceNoDaemon) append("  (daemon disabled)")
            },
        )
    }

    private fun findGradlew(): Path {
        gradlewOverride?.let { return it }
        val win = projectDir.resolve("gradlew.bat")
        val unix = projectDir.resolve("gradlew")
        return listOf(win, unix).firstOrNull { it.exists() && isRunnable(it) }
            ?: error("Cannot find gradlew.bat or gradlew under $projectDir")
    }

    private fun isRunnable(p: Path): Boolean =
        if (p.name.endsWith(".bat", ignoreCase = true)) {
            p.exists()
        } else {
            p.isExecutable() || Files.isExecutable(p)
        }
}
