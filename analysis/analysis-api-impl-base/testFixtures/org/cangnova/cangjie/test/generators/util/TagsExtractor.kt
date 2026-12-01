package org.cangnova.cangjie.test.generators.util

import java.io.File

/**
 * 测试数据目录中存放标签列表的文件名。
 */
private const val TAGS_FILE_NAME = "_tags.txt"

/**
 * JUnit5 标签中禁止出现的表达式控制字符。
 */
private val PROHIBITED_SYMBOLS = listOf(' ', ',', '(', ')', '&', '|', '!')

/**
 * 从测试数据目录的 `_tags.txt` 中读取 JUnit5 标签。
 *
 * 标签文件不存在时返回空列表；存在时逐行读取非空标签并校验标签字符合法性。
 */
fun extractTagsFromDirectory(dir: File): List<String> {
    if (!dir.exists()) return emptyList()
    require(dir.isDirectory) {
        "${dir.absolutePath} is not a directory"
    }
    val tagsFile = dir.resolve(TAGS_FILE_NAME)
    if (!tagsFile.exists()) return emptyList()
    return tagsFile.readLines().filter { it.isNotBlank() }.onEach(::validateTag)
}

/**
 * 从单个测试数据文件读取 JUnit 标签。
 *
 * SDK fixture 使用 `TEST_SDK_SUITE`、`TEST_TAGS`、`TEST_SDK_COMPONENTS` 与
 * `TEST_PINNED_SDK` 头部注释；suite、组件和固定版本会编码为 JUnit 标签，供 Gradle
 * 按单条生成测试选择。
 */
fun extractTagsFromTestFile(file: File): List<String> {
    if (!file.isFile) return emptyList()
    val directives =
        file.useLines { lines ->
            lines
                .takeWhile { line -> line.isBlank() || line.trimStart().startsWith("//") }
                .mapNotNull { line ->
                    val match =
                        Regex("^\\s*//\\s*(TEST_SDK_SUITE|TEST_TAGS|TEST_SDK_COMPONENTS|TEST_PINNED_SDK):\\s*(.*?)\\s*$")
                            .matchEntire(line) ?: return@mapNotNull null
                    match.groupValues[1] to match.groupValues[2]
                }.toList()
        }
    val values = directives.groupBy({ it.first }, { it.second })

    fun one(name: String): String? {
        val declared = values[name].orEmpty().distinct()
        require(declared.size <= 1) { "${file.path}: conflicting $name declarations: $declared" }
        return declared.singleOrNull()?.takeIf(String::isNotBlank)
    }

    val suite = one("TEST_SDK_SUITE")
    val tags =
        one("TEST_TAGS")
            .orEmpty()
            .split(Regex("[\\s,]+"))
            .filter(String::isNotBlank)
            .toMutableSet()
    val components = one("TEST_SDK_COMPONENTS").orEmpty().split(Regex("[\\s,]+")).filter(String::isNotBlank)
    val pinnedSdk = one("TEST_PINNED_SDK")
    if (suite != null) {
        require(suite.matches(Regex("[A-Za-z0-9][A-Za-z0-9-]*"))) {
            "${file.path}: invalid TEST_SDK_SUITE '$suite'"
        }
        require("sdkRequired" in tags) { "${file.path}: TEST_SDK_SUITE requires TEST_TAGS to include sdkRequired" }
        require(components.isNotEmpty()) { "${file.path}: TEST_SDK_SUITE requires TEST_SDK_COMPONENTS" }
        tags += "sdkSuite-$suite"
        components.forEach { component ->
            require(component.matches(Regex("[A-Za-z0-9][A-Za-z0-9-]*"))) {
                "${file.path}: invalid SDK component '$component'"
            }
            tags += "sdkComponent-$component"
        }
    }
    if ("sdkCompatibility" in tags) {
        require("sdkRequired" in tags) { "${file.path}: sdkCompatibility implies sdkRequired" }
        require(suite != null) { "${file.path}: sdkCompatibility fixture requires TEST_SDK_SUITE" }
    }
    if ("realProject" in tags) {
        require("sdkCompatibility" in tags && suite != null) {
            "${file.path}: realProject fixtures must belong to an SDK compatibility suite"
        }
    }
    if ("sdkRequired" in tags) {
        require(suite != null) { "${file.path}: sdkRequired fixture requires TEST_SDK_SUITE" }
    }
    if (components.isNotEmpty()) {
        require(suite != null) { "${file.path}: TEST_SDK_COMPONENTS requires TEST_SDK_SUITE" }
    }
    if (pinnedSdk != null) {
        require(pinnedSdk.matches(Regex("\\d+\\.\\d+\\.\\d+"))) {
            "${file.path}: invalid TEST_PINNED_SDK '$pinnedSdk'"
        }
        require("sdkRequired" in tags) { "${file.path}: TEST_PINNED_SDK requires sdkRequired" }
        require("sdkCompatibility" !in tags) { "${file.path}: pinned SDK regressions cannot be sdkCompatibility" }
        tags += "sdkPinned"
        tags += "sdkPinned-${pinnedSdk.replace('.', '_')}"
    }
    val source = file.readText()
    if (hasVersionedDiagnosticExpectations(source)) {
        require("sdkCompatibility" in tags) {
            "${file.path}: versioned diagnostic expectations require sdkCompatibility"
        }
        require(suite != null) { "${file.path}: versioned diagnostic expectations require TEST_SDK_SUITE" }
        require(
            Regex("(?m)^\\s*//\\s*DIAGNOSTIC_VERSION_AXIS:\\s*(CJC_VERSION|SDK_VERSION)\\s*$")
                .containsMatchIn(source),
        ) {
            "${file.path}: versioned diagnostic expectations require DIAGNOSTIC_VERSION_AXIS"
        }
    }
    tags.forEach(::validateTag)
    return tags.sorted()
}

/**
 * 检查版本规则是否出现在诊断标记内部。必须跳过 `<!>` 闭合标记，避免把它后面的
 * 普通代码（例如 `@C` 注解）误认为版本化诊断规则。
 */
private fun hasVersionedDiagnosticExpectations(source: String): Boolean {
    var cursor = 0
    while (true) {
        val start = source.indexOf("<!", cursor)
        if (start < 0) return false
        if (source.startsWith("<!>", start)) {
            cursor = start + 3
            continue
        }
        val end = source.indexOf("!>", start + 2)
        require(end >= 0) { "unterminated diagnostic marker near offset $start" }
        if ('@' in source.substring(start + 2, end)) return true
        cursor = end + 2
    }
}

/**
 * 校验标签不包含 JUnit 标签表达式中的保留符号。
 */
private fun validateTag(tag: String) {
    require(PROHIBITED_SYMBOLS.none { it in tag }) {
        "Tag '$tag' contains a prohibited symbol: $PROHIBITED_SYMBOLS"
    }
}
