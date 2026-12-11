package org.cangnova.cangjie.codegen.ir

import org.cangnova.cangjie.chir.core.identity.ChirSemanticId

/**
 * 将任意 CHIR 名称规整为 LLVM identifier 可用片段。
 */
internal fun sanitizeIdentifier(raw: String, prefix: String = "tmp"): String {
    val sanitized = raw
        .replace(Regex("[^A-Za-z0-9_.$]"), "_")
        .trim('_')
    if (sanitized.isBlank()) return prefix
    return if (sanitized.first().isDigit()) "${prefix}_$sanitized" else sanitized
}

/** 返回 CHIR 声明在链接层面的稳定符号身份。 */
internal fun llvmSymbolIdentity(name: String, semanticId: ChirSemanticId): String {
    if (semanticId.value.startsWith('@')) {
        val officialSymbol = semanticId.value.removePrefix("@")
        require(officialSymbol.isNotBlank()) { "official CHIR function identity has no symbol: ${semanticId.value}" }
        return officialSymbol
    }

    val sourceName = sanitizeIdentifier(name, prefix = "")
    if (sourceName.isNotBlank()) return sourceName

    val identity = semanticId.value.encodeToByteArray().joinToString("") { byte ->
        byte.toUByte().toString(radix = 16).padStart(2, '0')
    }
    return "\$$identity"
}
