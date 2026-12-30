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

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import kotlin.io.path.listDirectoryEntries
import kotlin.streams.asSequence

/**
 * 基于 JSON 文件的队列日志（纯可观测，不影响锁与执行正确性）。
 * 所有写操作失败只打 warning，绝不抛出。
 * 写入使用"临时文件 + ATOMIC_MOVE"避免半写入脏 JSON。
 */
internal class QueueJournal(
    private val projectDir: Path,
) {
    private val tasksDir: Path = projectDir.resolve(".gradle").resolve("queue").resolve("tasks")

    init {
        runCatching { Files.createDirectories(tasksDir) }
    }

    fun submit(entry: QueueEntry) {
        writeAtomically(tasksDir.resolve("${entry.id}.json"), entry.toJson())
    }

    fun markRunning(id: String) {
        update(id) {
            it.startedAt = System.currentTimeMillis()
            it.status = QueueEntry.Status.RUNNING
        }
    }

    fun markFinished(
        id: String,
        exitCode: Int,
    ) {
        update(id) {
            it.finishedAt = System.currentTimeMillis()
            it.exitCode = exitCode
            it.status = QueueEntry.Status.DONE
        }
        runCatching { pruneFinished(maxKeep = 50) }
    }

    fun snapshot(): List<QueueEntry> {
        return runCatching {
            if (!Files.exists(tasksDir)) return emptyList()
            Files.list(tasksDir).use { stream ->
                stream
                    .asSequence()
                    .filter { it.fileName.toString().endsWith(".json") }
                    .mapNotNull { p ->
                        runCatching { Files.readString(p, StandardCharsets.UTF_8).toQueueEntry() }.getOrNull()
                    }.sortedWith(
                        compareBy<QueueEntry> {
                            when (it.status) {
                                QueueEntry.Status.RUNNING -> 0
                                QueueEntry.Status.WAITING -> 1
                                QueueEntry.Status.DONE -> 2
                            }
                        }.thenBy { it.submitAt },
                    ).toList()
            }
        }.getOrDefault(emptyList())
    }

    private fun update(
        id: String,
        block: (QueueEntry) -> Unit,
    ) {
        runCatching {
            val file = tasksDir.resolve("$id.json")
            if (!Files.exists(file)) return@runCatching
            val current = Files.readString(file, StandardCharsets.UTF_8).toQueueEntry() ?: return@runCatching
            block(current)
            writeAtomically(file, current.toJson())
        }.onFailure {
            System.err.println("[GradleQueue] WARN journal update $id failed: ${it.message}")
        }
    }

    private fun pruneFinished(maxKeep: Int) {
        val finished =
            snapshot()
                .filter { it.status == QueueEntry.Status.DONE }
                .sortedByDescending { it.finishedAt ?: 0L }
        if (finished.size <= maxKeep) return
        finished.drop(maxKeep).forEach { old ->
            runCatching { Files.deleteIfExists(tasksDir.resolve("${old.id}.json")) }
        }
    }

    private fun writeAtomically(
        file: Path,
        content: String,
    ) {
        runCatching {
            val parent = file.parent
            val tmp =
                parent.resolve(
                    ".${file.fileName}.tmp-${ProcessHandleUtil.currentPid}-${System.nanoTime()}",
                )
            Files.writeString(
                tmp,
                content,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE,
            )
            var ok = false
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
                ok = true
            } finally {
                if (!ok) runCatching { Files.deleteIfExists(tmp) }
            }
        }.onFailure {
            System.err.println("[GradleQueue] WARN journal write ${file.fileName} failed: ${it.message}")
        }
    }
}
