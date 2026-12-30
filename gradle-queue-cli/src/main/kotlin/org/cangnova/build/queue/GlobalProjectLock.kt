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

import java.io.RandomAccessFile
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.ReentrantLock
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile

/**
 * 跨进程互斥锁：基于 [FileChannel.lock] 的项目级全局排他锁。
 *
 * 三层互斥 + 崩溃恢复 + 中断安全 + 强制释放：
 *
 * 1. **同 JVM 内 projectDir 级 JVM 互斥**（[JvmLockSlot]）：
 *    同一 JVM 内不同线程/实例申请同一个 projectDir 的锁，先用 `ReentrantLock(fair=true)` 串行化。
 *    杜绝 [OverlappingFileLockException] 假死。
 *
 * 2. **跨进程 OS 级 FileLock**：
 *    由操作系统内核保证，不同 JVM / 不同脚本进程互斥。
 *
 * 3. **崩溃恢复**：拿不到 OS 锁时读 `owner.pid`，若 owner 已死 → 清 owner + 500ms 冷却重试。
 *    OS 在进程死亡时自动释放 FileLock。
 *
 * 4. **中断安全**：[acquire] 任何时刻发生 InterruptedException，finally 统一强制清理并恢复中断标志。
 *
 * 5. **强制释放(forced release)**：IE/超时路径由 finally 走 forced，忽略实例级重入计数，
 *    一次把计数归零并按正确顺序释放 JVM 锁 + OS 锁，避免多重重入清理不同步。
 */
internal class GlobalProjectLock(
    private val projectDir: Path,
    private val ownerName: String = "pid@${ProcessHandleUtil.currentPid}",
) : AutoCloseable {
    private val lockDir: Path = projectDir.resolve(".gradle").resolve("queue")
    private val lockFile: Path = lockDir.resolve("queue.lock")
    private val ownerFile: Path = lockDir.resolve("owner.pid")

    private val slot: JvmLockSlot =
        JvmLockSlot.REGISTRY.computeIfAbsent(projectDir.toAbsolutePath().normalize()) {
            JvmLockSlot(it)
        }

    private var raf: RandomAccessFile? = null
    private var channel: FileChannel? = null
    private var javaLock: java.nio.channels.FileLock? = null

    private val reentrantCount = AtomicInteger(0)

    /** volatile: 允许 finally 与正常释放流程的跨线程可见（尽管实例不推荐跨线程）。 */
    @Volatile private var holdJvmLock: Boolean = false

    @Volatile private var holdOsLock: Boolean = false

    init {
        Files.createDirectories(lockDir)
    }

    /**
     * 阻塞直到拿到锁。保证 InterruptedException 发生时恢复中断标志并释放资源。
     */
    fun acquire(
        timeoutMs: Long = Long.MAX_VALUE,
        pollMs: Long = 200L,
    ) {
        // ① 实例级重入
        if (reentrantCount.incrementAndGet() > 1) {
            log("reentrant acquire (instance): count=${reentrantCount.get()}")
            return
        }

        var interrupted = false
        try {
            // ② JVM 内 projectDir 级 ReentrantLock（响应中断）
            val jvmLocked =
                try {
                    if (timeoutMs == Long.MAX_VALUE) {
                        slot.jvmLock.lockInterruptibly()
                        true
                    } else {
                        slot.jvmLock.tryLock(timeoutMs, TimeUnit.MILLISECONDS)
                    }
                } catch (ie: InterruptedException) {
                    interrupted = true
                    throw wrapInterrupt("interrupted while waiting JVM-level project lock", ie)
                }
            if (!jvmLocked) {
                throw IllegalStateException(
                    "Failed to acquire JVM-level project lock within $timeoutMs ms for $projectDir",
                )
            }
            holdJvmLock = true

            // ③ JVM 锁 → 抢 OS 级 FileLock（跨进程）
            val startNanos = System.nanoTime()
            var printedWaiting = false
            var lastSeenOwner: String = "<unknown>"
            var attempt = 0
            while (true) {
                attempt++
                if (tryAcquireOsOnce()) {
                    holdOsLock = true
                    if (printedWaiting) log("acquired OS lock after ${attempt - 1} waits")
                    writeOwner()
                    return
                }
                val recovered = tryRecoverStaleOwner()
                if (recovered) {
                    log("stale owner detected and recovered; retrying OS acquire")
                    continue
                }
                if (!printedWaiting) {
                    printedWaiting = true
                }
                lastSeenOwner = readOwnerForDisplay()
                if (printedWaiting && attempt == 1) {
                    log("waiting for OS lock (ahead=$lastSeenOwner) ... pollMs=$pollMs")
                }
                if (timeoutMs != Long.MAX_VALUE) {
                    val elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos)
                    if (elapsed >= timeoutMs) {
                        throw IllegalStateException(
                            "Failed to acquire gradle queue lock within $timeoutMs ms; " +
                                "current owner=$lastSeenOwner. Use --kill-current to force release.",
                        )
                    }
                }
                try {
                    Thread.sleep(pollMs)
                } catch (ie: InterruptedException) {
                    interrupted = true
                    throw wrapInterrupt("interrupted while polling OS lock", ie)
                }
            }
        } catch (t: Throwable) {
            // 异常发生（IE / 超时 / 任何 IO 异常）：强制释放本次实例已拿到的半锁 + 归零计数
            val heldSomething = holdJvmLock || holdOsLock
            if (heldSomething) {
                runCatching { releaseInternal(forced = true) }
                    .onFailure { log("WARN forced release during exception threw: ${it.message}") }
            } else {
                reentrantCount.set(0)
            }
            throw t
        } finally {
            if (interrupted) Thread.currentThread().interrupt()
        }
    }

    fun release() = releaseInternal(forced = false)

    override fun close() = release()

    // -------- 内部 --------

    /**
     * 释放锁。
     * @param forced true 表示来自异常 finally 的强制释放：忽略实例级 reentrantCount，
     *               把计数清零并一次释放所有已持有的资源（JVM lock + OS lock + owner file）。
     *               用于 InterruptedException/IllegalStateException 等半锁状态退出。
     */
    private fun releaseInternal(forced: Boolean) {
        if (forced) {
            // 强制释放：重入计数直接归零 → 按"删 owner → 关 OS 句柄 → 释 JVM 锁"顺序清一次，绝不重复
            reentrantCount.set(0)
            doReleaseResourcesOnce()
            return
        }
        // 正常释放：按 reentrantCount 控制，每次 -1，最后到 0 才真正释放资源
        val remain = reentrantCount.decrementAndGet()
        if (remain > 0) {
            log("reentrant release (instance): remain=$remain")
            return
        }
        if (remain < 0) {
            reentrantCount.set(0)
            log("warning: release without acquire; ignoring")
            return
        }
        doReleaseResourcesOnce()
    }

    /** 真正执行资源释放顺序：owner → OS FileLock/RandomAccessFile → JVM ReentrantLock。 */
    private fun doReleaseResourcesOnce() {
        try {
            runCatching { Files.deleteIfExists(ownerFile) }
            try {
                runCatching { javaLock?.release() }
            } finally {
                javaLock = null
                runCatching { channel?.close() }
                channel = null
                runCatching { raf?.close() }
                raf = null
                holdOsLock = false
            }
            log("released OS lock")
        } finally {
            if (holdJvmLock) {
                holdJvmLock = false
                runCatching { slot.jvmLock.unlock() }
            }
        }
    }

    private fun tryAcquireOsOnce(): Boolean =
        runCatching {
            val r = RandomAccessFile(lockFile.toFile(), "rw")
            val ch = r.channel
            val lock = ch.tryLock()
            if (lock != null) {
                raf = r
                channel = ch
                javaLock = lock
                true
            } else {
                runCatching { ch.close() }
                runCatching { r.close() }
                false
            }
        }.getOrElse { e ->
            if (e is OverlappingFileLockException) false else throw e
        }

    private fun writeOwner() {
        val payload =
            buildString {
                append(ProcessHandleUtil.currentPid).append('\n')
                append(ownerName).append('\n')
                append(System.currentTimeMillis()).append('\n')
            }
        val tmp = ownerFile.resolveSibling("owner.pid.tmp-${ProcessHandleUtil.currentPid}-${System.nanoTime()}")
        Files.writeString(
            tmp,
            payload,
            StandardCharsets.UTF_8,
            StandardOpenOption.CREATE,
            StandardOpenOption.TRUNCATE_EXISTING,
            StandardOpenOption.WRITE,
        )
        var ok = false
        try {
            Files.move(
                tmp,
                ownerFile,
                java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                java.nio.file.StandardCopyOption.ATOMIC_MOVE,
            )
            ok = true
        } finally {
            if (!ok) runCatching { Files.deleteIfExists(tmp) }
        }
    }

    private fun readOwnerPidOrNull(): Long? {
        if (!ownerFile.exists() || !ownerFile.isRegularFile()) return null
        return runCatching {
            Files
                .readAllLines(ownerFile, StandardCharsets.UTF_8)
                .firstOrNull()
                ?.trim()
                ?.toLongOrNull()
        }.getOrNull()
    }

    private fun readOwnerForDisplay(): String =
        runCatching {
            val lines = Files.readAllLines(ownerFile, StandardCharsets.UTF_8)
            val pid = lines.getOrNull(0)?.trim().orEmpty()
            val name = lines.getOrNull(1)?.trim().orEmpty()
            val ts = lines.getOrNull(2)?.trim()?.toLongOrNull()
            if (ts == null) {
                "pid=$pid name=$name"
            } else {
                "pid=$pid name=$name since=${java.time.Instant.ofEpochMilli(ts)}"
            }
        }.getOrDefault("<no owner file>")

    private fun tryRecoverStaleOwner(): Boolean {
        val ownerPid = readOwnerPidOrNull() ?: return false
        if (ProcessHandleUtil.isPidAlive(ownerPid)) return false
        log("stale owner pid=$ownerPid is no longer alive; clearing owner + cooldown 500ms")
        runCatching { Files.deleteIfExists(ownerFile) }
        try {
            Thread.sleep(500)
        } catch (ie: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        return true
    }

    private fun wrapInterrupt(
        msg: String,
        cause: InterruptedException,
    ): IllegalStateException = IllegalStateException(msg, cause)

    private fun log(msg: String) {
        System.err.println("[GradleQueue] $msg")
    }

    /** 同 JVM 内按 projectDir 共享的互斥槽：避免 OverlappingFileLockException。 */
    private class JvmLockSlot(
        @Suppress("unused") val key: Path,
    ) {
        val jvmLock: ReentrantLock = ReentrantLock(true)

        companion object {
            val REGISTRY: ConcurrentHashMap<Path, JvmLockSlot> = ConcurrentHashMap()
        }
    }
}
