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

/**
 * 排队条目（可观测用）。使用手写 JSON 序列化，不引入 kotlinx-serialization，
 * 以保持本模块对外部依赖最少化，便于首次构建足够轻。
 */
internal data class QueueEntry(
    val id: String,
    val args: List<String>,
    val pid: Long,
    val owner: String,
    val submitAt: Long,
    var startedAt: Long? = null,
    var finishedAt: Long? = null,
    var exitCode: Int? = null,
    var status: Status = Status.WAITING,
) {
    enum class Status { WAITING, RUNNING, DONE }
}

// ---------- 极简 JSON 读写：只覆盖我们用到的结构 ----------

internal fun QueueEntry.toJson(): String =
    buildString {
        append('{')
        append("\"id\":").append(jsonStr(id)).append(',')
        append("\"args\":").append(args.joinToString(prefix = "[", postfix = "]") { jsonStr(it) }).append(',')
        append("\"pid\":").append(pid).append(',')
        append("\"owner\":").append(jsonStr(owner)).append(',')
        append("\"submitAt\":").append(submitAt).append(',')
        append("\"startedAt\":").append(startedAt?.toString() ?: "null").append(',')
        append("\"finishedAt\":").append(finishedAt?.toString() ?: "null").append(',')
        append("\"exitCode\":").append(exitCode?.toString() ?: "null").append(',')
        append("\"status\":").append(jsonStr(status.name))
        append('}')
    }

private fun jsonStr(s: String): String =
    buildString {
        append('"')
        for (c in s) {
            when (c) {
                '\\' -> {
                    append("\\\\")
                }

                '"' -> {
                    append("\\\"")
                }

                '\n' -> {
                    append("\\n")
                }

                '\r' -> {
                    append("\\r")
                }

                '\t' -> {
                    append("\\t")
                }

                '\b' -> {
                    append("\\b")
                }

                '\u000C' -> {
                    append("\\f")
                }

                else -> {
                    if (c.code < 0x20) {
                        append("\\u").append(c.code.toString(16).padStart(4, '0'))
                    } else {
                        append(c)
                    }
                }
            }
        }
        append('"')
    }

/** 尽量容错的解析；失败返回 null。任何解析异常绝不容许影响排队主流程。 */
internal fun String.toQueueEntry(): QueueEntry? =
    runCatching {
        val map = parseSimpleObject(this@toQueueEntry) ?: return@runCatching null
        val id = (map["id"] as? String) ?: return@runCatching null
        val args = (map["args"] as? List<*>)?.filterIsInstance<String>() ?: return@runCatching null
        val pid =
            (map["pid"] as? Long) ?: ((map["pid"] as? Int)?.toLong()) ?: (map["pid"]?.toString()?.toLongOrNull()) ?: return@runCatching null
        val owner = (map["owner"] as? String).orEmpty()
        val submitAt =
            (map["submitAt"] as? Long) ?: ((map["submitAt"] as? Int)?.toLong()) ?: (map["submitAt"]?.toString()?.toLongOrNull()) ?: 0L
        val startedAt = (map["startedAt"] as? Long) ?: ((map["startedAt"] as? Int)?.toLong())
        val finishedAt = (map["finishedAt"] as? Long) ?: ((map["finishedAt"] as? Int)?.toLong())
        val exitCode = (map["exitCode"] as? Int) ?: (map["exitCode"]?.toString()?.toIntOrNull())
        val status =
            (map["status"] as? String)?.let { runCatching { QueueEntry.Status.valueOf(it) }.getOrNull() } ?: QueueEntry.Status.WAITING
        QueueEntry(
            id = id,
            args = args,
            pid = pid,
            owner = owner,
            submitAt = submitAt,
            startedAt = startedAt,
            finishedAt = finishedAt,
            exitCode = exitCode,
            status = status,
        )
    }.getOrNull()

// ---- JSON 解析 helper（顶层函数，避免 Kotlin 嵌套函数"前向引用"问题） ----

private class Cursor(
    var i: Int,
    val len: Int,
)

private fun parseSimpleObject(s: String): Map<String, Any?>? =
    runCatching {
        val c = Cursor(0, s.length)
        skipWs(s, c)
        readObj(s, c)
    }.getOrNull()

private fun skipWs(
    s: String,
    c: Cursor,
) {
    while (c.i < c.len && s[c.i].isWhitespace()) c.i++
}

private fun expect(
    s: String,
    c: Cursor,
    ch: Char,
) {
    skipWs(s, c)
    if (c.i >= c.len || s[c.i] != ch) error("expected '$ch' at ${c.i} got '${if (c.i < c.len) s[c.i] else "EOF"}'")
    c.i++
}

private fun matchTok(
    s: String,
    c: Cursor,
    tok: String,
) {
    require(s.regionMatches(c.i, tok, 0, tok.length)) { "expected $tok at ${c.i}" }
    c.i += tok.length
}

private fun readStr(
    s: String,
    c: Cursor,
): String {
    expect(s, c, '"')
    val sb = StringBuilder()
    while (c.i < c.len) {
        val ch = s[c.i++]
        if (ch == '"') return sb.toString()
        if (ch == '\\') {
            require(c.i < c.len) { "unexpected end of string escape" }
            when (val esc = s[c.i++]) {
                '"' -> {
                    sb.append('"')
                }

                '\\' -> {
                    sb.append('\\')
                }

                '/' -> {
                    sb.append('/')
                }

                'n' -> {
                    sb.append('\n')
                }

                'r' -> {
                    sb.append('\r')
                }

                't' -> {
                    sb.append('\t')
                }

                'b' -> {
                    sb.append('\b')
                }

                'f' -> {
                    sb.append('\u000C')
                }

                'u' -> {
                    require(c.i + 4 <= c.len) { "bad unicode escape" }
                    val hex = s.substring(c.i, c.i + 4)
                    c.i += 4
                    sb.append(hex.toInt(16).toChar())
                }

                else -> {
                    sb.append(esc)
                }
            }
        } else {
            sb.append(ch)
        }
    }
    error("unterminated string")
}

private fun readValue(
    s: String,
    c: Cursor,
): Any? {
    skipWs(s, c)
    require(c.i < c.len) { "unexpected end of value" }
    return when (val ch = s[c.i]) {
        '"' -> {
            readStr(s, c)
        }

        '{' -> {
            readObj(s, c)
        }

        '[' -> {
            readArr(s, c)
        }

        't' -> {
            matchTok(s, c, "true")
            true
        }

        'f' -> {
            matchTok(s, c, "false")
            false
        }

        'n' -> {
            matchTok(s, c, "null")
            null
        }

        else -> {
            val start = c.i
            while (c.i < c.len && !s[c.i].isWhitespace() && s[c.i] != ',' && s[c.i] != ']' && s[c.i] != '}') c.i++
            val num = s.substring(start, c.i)
            if ('.' in num || 'e' in num || 'E' in num) {
                num.toDouble()
            } else {
                runCatching { num.toLong() }.getOrElse { num.toInt() }
            }
        }
    }
}

private fun readObj(
    s: String,
    c: Cursor,
): Map<String, Any?> {
    val map = linkedMapOf<String, Any?>()
    expect(s, c, '{')
    skipWs(s, c)
    if (c.i < c.len && s[c.i] == '}') {
        c.i++
        return map
    }
    while (c.i < c.len) {
        skipWs(s, c)
        val k = readStr(s, c)
        skipWs(s, c)
        expect(s, c, ':')
        val v = readValue(s, c)
        map[k] = v
        skipWs(s, c)
        if (c.i < c.len && s[c.i] == ',') {
            c.i++
            continue
        }
        expect(s, c, '}')
        break
    }
    return map
}

private fun readArr(
    s: String,
    c: Cursor,
): List<Any?> {
    val list = mutableListOf<Any?>()
    expect(s, c, '[')
    skipWs(s, c)
    if (c.i < c.len && s[c.i] == ']') {
        c.i++
        return list
    }
    while (c.i < c.len) {
        list += readValue(s, c)
        skipWs(s, c)
        if (c.i < c.len && s[c.i] == ',') {
            c.i++
            continue
        }
        expect(s, c, ']')
        break
    }
    return list
}
