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

import java.util.concurrent.TimeUnit

/**
 * JDK9+ ProcessHandle 工具：PID 存活检查、整棵进程树清理、两阶段 kill(destroy → destroyForcibly)。
 */
internal object ProcessHandleUtil {
    val currentPid: Long
        get() = ProcessHandle.current().pid()

    fun isPidAlive(pid: Long): Boolean {
        if (pid <= 0) return false
        return runCatching {
            val opt = ProcessHandle.of(pid)
            opt.isPresent && opt.get().isAlive
        }.getOrDefault(false)
    }

    /**
     * 杀指定 PID 及其**整棵子孙进程树**（先温和 destroy，超时后 destroyForcibly）。
     * 因为 gradlew.bat → cmd → java(Gradle Daemon) 往往是三层进程，只杀锁持有者 java -jar 会留下 daemon。
     * 通过 [ProcessHandle.descendants] 递归收集后再杀，保证 `--kill-current` 能完整释放 Gradle。
     */
    fun killPid(
        pid: Long,
        timeoutMs: Long = 3000,
    ): Boolean {
        // ProcessHandle.of(pid) 返回 Java Optional<ProcessHandle>，但 runCatching 失败返回 null → 接收类型是 Optional?
        val maybe: java.util.Optional<ProcessHandle>? = runCatching { ProcessHandle.of(pid) }.getOrNull()
        if (maybe == null || maybe.isEmpty) return true
        val rootHandle: ProcessHandle = maybe.get()
        if (!rootHandle.isAlive) return true

        // 收集所有子孙后代，再与根节点一起做两阶段 kill（先温和后强制）
        val descendants: MutableList<ProcessHandle> = collectDescendants(rootHandle).toMutableList()
        val all = (descendants + rootHandle).distinct()

        // Phase 1: 温和 destroy
        all.forEach { h -> runCatching { h.destroy() } }
        val deadlineNano = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
        while (System.nanoTime() < deadlineNano && all.any { it.isAlive }) {
            Thread.sleep(100)
        }
        // Phase 2: 仍存活 → 强制 kill
        all.forEach { h ->
            if (h.isAlive) runCatching { h.destroyForcibly() }
        }
        val deadline2Nano = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
        while (System.nanoTime() < deadline2Nano && all.any { it.isAlive }) {
            Thread.sleep(100)
        }
        return all.none { it.isAlive }
    }

    private fun collectDescendants(root: ProcessHandle): List<ProcessHandle> {
        val result = mutableListOf<ProcessHandle>()
        try {
            root.descendants().use { stream ->
                stream.forEachOrdered(result::add)
            }
        } catch (_: Throwable) {
            // JDK 9+ descendants() 在极少数平台上可能受限，不影响主流程
        }
        return result
    }
}
