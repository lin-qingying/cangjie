package org.cangnova.cangjie.cfir.resolve.constants

import org.cangnova.cangjie.cfir.expressions.CfirLiteralExpression
import org.cangnova.cangjie.source.text

/**
 * 取得 String 字面量的语义内容，覆盖普通转义、`\u{...}` Unicode 转义与多行字符串。
 *
 * 多行字符串（`'''…'''` / `"""…"""`）按官方词法规则剥离起始换行后再参与单码点判定；
 * `#` 拼接字符串保持逐字内容。
 */
fun CfirLiteralExpression.decodedStringLiteralValueOrNull(): String? {
    val value = value as? String ?: return null
    val sourceText =
        source
            ?.text
            ?.toString()
            ?.trimStart()
            .orEmpty()
    val isTripleQuoted = sourceText.startsWith("\"\"\"") || sourceText.startsWith("'''")
    val isHashQuoted = sourceText.startsWith("#")
    if (isHashQuoted || isTripleQuoted) {
        return if (isTripleQuoted) value.stripLeadingNewline() else value
    }
    return decodeCfirEscapedLiteral(value)
}

/** Decode ordinary CFIR source literal content, without surrounding delimiters. */
fun decodeCfirEscapedLiteral(value: String): String? {
    if ('\\' !in value) return value

    val result = StringBuilder(value.length)
    var index = 0
    while (index < value.length) {
        val character = value[index++]
        if (character != '\\') {
            result.append(character)
            continue
        }
        if (index >= value.length) return null

        when (val escaped = value[index++]) {
            'b' -> {
                result.append('\b')
            }

            'f' -> {
                result.append('\u000C')
            }

            'n' -> {
                result.append('\n')
            }

            'r' -> {
                result.append('\r')
            }

            't' -> {
                result.append('\t')
            }

            '0' -> {
                result.append('\u0000')
            }

            'u' -> {
                if (index >= value.length || value[index] != '{') {
                    result.append('u')
                    continue
                }
                val closingBrace = value.indexOf('}', startIndex = index + 1)
                if (closingBrace < 0) return null
                val codePoint = value.substring(index + 1, closingBrace).toIntOrNull(16) ?: return null
                if (!Character.isValidCodePoint(codePoint) || codePoint in 0xd800..0xdfff) return null
                result.appendCodePoint(codePoint)
                index = closingBrace + 1
            }

            else -> {
                result.append(escaped)
            }
        }
    }
    return result.toString()
}

/** 剥离多行字符串起始处的单个换行（官方多行字符串词法语义）。 */
private fun String.stripLeadingNewline(): String =
    when {
        startsWith("\r\n") -> substring(2)
        startsWith('\n') || startsWith('\r') -> substring(1)
        else -> this
    }
