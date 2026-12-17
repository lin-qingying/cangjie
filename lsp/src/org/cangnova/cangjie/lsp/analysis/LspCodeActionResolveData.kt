package org.cangnova.cangjie.lsp.analysis

import com.google.gson.JsonObject

/**
 * 通用 resolve 路径使用的最小 URI 定位数据。
 *
 * ModCommand quick fix 已在 command 中携带结果，不需要 resolve data。
 */
internal data class LspCodeActionResolveData(
    val documentUri: String,
    val diagnosticFactoryName: String,
    val startLine: Int,
    val startCharacter: Int,
    val endLine: Int,
    val endCharacter: Int,
) {
    companion object {
        fun parse(value: Any?): LspCodeActionResolveData? = when (value) {
            is JsonObject -> {
                val uri = value.stringOrNull("documentUri") ?: return null
                val factory = value.stringOrNull("diagnosticFactoryName") ?: return null
                val startLine = value.intOrNull("startLine") ?: return null
                val startCharacter = value.intOrNull("startCharacter") ?: return null
                val endLine = value.intOrNull("endLine") ?: return null
                val endCharacter = value.intOrNull("endCharacter") ?: return null
                LspCodeActionResolveData(uri, factory, startLine, startCharacter, endLine, endCharacter)
            }

            is Map<*, *> -> {
                val uri = (value["documentUri"] as? String)?.takeIf(String::isNotBlank) ?: return null
                val factory = (value["diagnosticFactoryName"] as? String)?.takeIf(String::isNotBlank) ?: return null
                val startLine = (value["startLine"] as? Number)?.toInt() ?: return null
                val startCharacter = (value["startCharacter"] as? Number)?.toInt() ?: return null
                val endLine = (value["endLine"] as? Number)?.toInt() ?: return null
                val endCharacter = (value["endCharacter"] as? Number)?.toInt() ?: return null
                LspCodeActionResolveData(uri, factory, startLine, startCharacter, endLine, endCharacter)
            }

            else -> null
        }

        private fun JsonObject.stringOrNull(key: String): String? =
            get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString?.takeIf(String::isNotBlank)

        private fun JsonObject.intOrNull(key: String): Int? = get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asInt
    }
}
