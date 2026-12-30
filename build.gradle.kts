/*
 * Copyright 2026 LinQingYing. and contributors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * The use of this source code is governed by the Apache License 2.0,
 * which allows users to freely use, modify, and distribute the code,
 * provided they adhere to the terms of the license.
 *
 * The software is provided "as-is", and the authors are not responsible for
 * any damages or issues arising from its use.
 *
 */

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.*
import java.util.zip.ZipInputStream
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

plugins {
    base
    `maven-publish`
    idea
    alias(libs.plugins.kover)
    alias(libs.plugins.kotlinJvm) apply false
    id("common-configuration") apply false
    id("cangjie-publishing") apply false
    id("analysis-coverage-convention") apply false
    id("project-tests-convention") apply false
}

val cangjieVersion = providers.gradleProperty("cangjieVersion").get()
val intellijPlatformBuild = configureIntellijPlatformBuild()
val requestedTaskNames =
    gradle.startParameter.taskNames
        .map { it.removePrefix(":") }
        .toSet()
require(
    intellijPlatformBuild != null ||
        requestedTaskNames.none {
            it in
                setOf(
                    "generateIdeReleaseSet",
                    "publishIdeArtifacts",
                    "publishIdeReleaseContract",
                    "installIdeArtifacts",
                    "printIdeArtifactVersion",
                )
        },
) { "IDE 工件集任务必须指定 -PintellijPlatform=261/262/263" }
require(
    intellijPlatformBuild == null ||
        requestedTaskNames.none { it in setOf("publishPublicArtifacts", "installPublicArtifacts", "publish", "install") },
) {
    "普通发布不得选择 IntelliJ 平台；请使用 IDE 专属发布任务"
}

allprojects {
    group = "org.cangnova.cangjie"
    version = intellijPlatformBuild?.artifactVersion(cangjieVersion) ?: cangjieVersion

    pluginManager.apply("common-configuration")
}

dependencies {
    // 根聚合覆盖率只消费各模块发布的 Kover artifact，不能传递解析模块的普通 runtime 依赖。
    kover(project(":analysis:analysis-api-cfir")) { isTransitive = false }
    kover(project(":analysis:cj-references")) { isTransitive = false }
    kover(project(":analysis:light-declarations")) { isTransitive = false }
    kover(project(":analysis:symbol-light-declarations")) { isTransitive = false }
    kover(project(":analysis:stubs")) { isTransitive = false }
    kover(project(":analysis:decompiled")) { isTransitive = false }
}

kover {
    reports {
        total {
            filters {
                excludes {
                    annotatedBy("*Generated*")
                }
            }
            html {
                onCheck = false
                title = "Analysis Coverage"
            }
            xml {
                onCheck = false
            }
        }
    }
}

tasks.register("reportAnalysisCoverage") {
    group = "verification"
    description = "Generate per-module and aggregated analysis coverage reports."
    dependsOn("koverHtmlReport", "koverXmlReport")
    dependsOn(
        ":analysis:analysis-api-cfir:koverHtmlReport",
        ":analysis:analysis-api-cfir:koverXmlReport",
        ":analysis:cj-references:koverHtmlReport",
        ":analysis:cj-references:koverXmlReport",
        ":analysis:light-declarations:koverHtmlReport",
        ":analysis:light-declarations:koverXmlReport",
        ":analysis:symbol-light-declarations:koverHtmlReport",
        ":analysis:symbol-light-declarations:koverXmlReport",
        ":analysis:stubs:koverHtmlReport",
        ":analysis:stubs:koverXmlReport",
        ":analysis:decompiled:koverHtmlReport",
        ":analysis:decompiled:koverXmlReport",
    )
}

tasks.register("verifyAnalysisCoverage") {
    group = "verification"
    description = "Verify module-level analysis coverage thresholds."
    dependsOn(
        ":analysis:analysis-api-cfir:koverVerify",
        ":analysis:cj-references:koverVerify",
        ":analysis:light-declarations:koverVerify",
        ":analysis:symbol-light-declarations:koverVerify",
        ":analysis:stubs:koverVerify",
        ":analysis:decompiled:koverVerify",
    )
}

tasks.matching { it.name == "checkAnalysisFramework" }.configureEach {
    dependsOn("verifyAnalysisCoverage")
}

/**
 * 校验维护中文档的链接、双语入口和 Gradle 模块目录。
 *
 * 历史记录、生成物、测试夹具和外部镜像不在此任务范围内，避免把非维护材料
 * 误当作项目文档的质量门槛。
 */
abstract class ValidateDocumentationTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val documentationFiles: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val settingsFile: RegularFileProperty

    /** 路径解析基准不作为递归输入；真实输入由 documentationFiles 与 settingsFile 声明。 */
    @get:Internal
    abstract val repositoryRoot: DirectoryProperty

    @TaskAction
    fun validate() {
        val rootDirectory = repositoryRoot.get().asFile.canonicalFile
        val documents =
            documentationFiles.files
                .filter(File::isFile)
                .sortedBy { it.relativeTo(rootDirectory).invariantSeparatorsPath }
        val errors = mutableListOf<String>()

        documents.forEach { document ->
            val relativePath = document.relativeTo(rootDirectory).invariantSeparatorsPath
            val content = document.readText(Charsets.UTF_8).removePrefix("\uFEFF")
            val prose = content.stripMarkdownCode()

            // Fumadocs 的目录页用 frontmatter title 作为正式标题，正文页仍使用 H1。
            if (!h1Pattern.containsMatchIn(prose) && !frontmatterTitlePattern.containsMatchIn(prose)) {
                errors += "$relativePath: maintained Markdown documents must contain an H1 heading or frontmatter title."
            }

            if (absoluteWorkspacePathPattern.containsMatchIn(prose.stripInlineCode())) {
                errors += "$relativePath: contains an absolute workspace path. Use a repository-relative link instead."
            }

            validateRelativeLinks(document, prose, rootDirectory, errors)
        }

        validateBilingualEntrypoints(rootDirectory, errors)
        validateModuleCatalog(rootDirectory, errors)

        if (errors.isNotEmpty()) {
            errors.sorted().forEach(logger::error)
            error("Documentation validation failed with ${errors.size} violation(s).")
        }
    }

    private fun validateRelativeLinks(
        document: File,
        prose: String,
        rootDirectory: File,
        errors: MutableList<String>,
    ) {
        val documentPath = document.relativeTo(rootDirectory).invariantSeparatorsPath
        markdownLinkPattern.findAll(prose).forEach { match ->
            val rawTarget = match.groupValues[1].trim().removeSurrounding("<", ">")
            if (rawTarget.isBlank() || rawTarget.startsWith("mailto:") || rawTarget.contains("://")) return@forEach

            val targetParts = rawTarget.split('#', limit = 2)
            val pathPart = targetParts[0]
            val fragment = targetParts.getOrNull(1)
            if (pathPart.startsWith("/") || windowsAbsolutePathPattern.containsMatchIn(pathPart)) {
                errors += "$documentPath: link '$rawTarget' must be repository-relative."
                return@forEach
            }

            // 技术证据文档用 `path.kt:123` 标记源码行；行号不是 Windows 文件名的一部分。
            val filePath = lineNumberLinkPattern.matchEntire(pathPart)?.groupValues?.get(1) ?: pathPart
            val targetFile = resolveLinkTarget(document, filePath)
            if (targetFile == null || !targetFile.exists()) {
                errors += "$documentPath: link '$rawTarget' does not resolve to a tracked document target."
                return@forEach
            }
            if (!targetFile.canonicalFile.toPath().startsWith(rootDirectory.toPath())) {
                errors += "$documentPath: link '$rawTarget' escapes the repository."
                return@forEach
            }

            if (!fragment.isNullOrBlank()) {
                val anchors =
                    targetFile
                        .readText(Charsets.UTF_8)
                        .removePrefix("\uFEFF")
                        .stripMarkdownCode()
                        .markdownAnchors()
                if (fragment !in anchors) {
                    errors +=
                        "$documentPath: anchor '#$fragment' is missing from '${targetFile.relativeTo(
                            rootDirectory,
                        ).invariantSeparatorsPath}'."
                }
            }
        }
    }

    private fun resolveLinkTarget(
        document: File,
        pathPart: String,
    ): File? {
        if (pathPart.isEmpty()) return document
        val target = File(document.parentFile, pathPart).canonicalFile
        if (!target.isDirectory) return target
        return sequenceOf("README.md", "README.zh-CN.md")
            .map { File(target, it) }
            .firstOrNull(File::isFile)
    }

    private fun validateBilingualEntrypoints(
        rootDirectory: File,
        errors: MutableList<String>,
    ) {
        bilingualEntrypoints.forEach { (englishPath, chinesePath) ->
            val english = rootDirectory.resolve(englishPath)
            val chinese = rootDirectory.resolve(chinesePath)
            if (!english.isFile || !chinese.isFile) {
                errors += "Bilingual entrypoint '$englishPath' and '$chinesePath' must both exist."
                return@forEach
            }

            val englishLink = chinese.relativeTo(english.parentFile).invariantSeparatorsPath
            val chineseLink = english.relativeTo(chinese.parentFile).invariantSeparatorsPath
            if (!english.readText(Charsets.UTF_8).removePrefix("\uFEFF").contains("]($englishLink)")) {
                errors += "$englishPath: must link to its Chinese counterpart '$englishLink'."
            }
            if (!chinese.readText(Charsets.UTF_8).removePrefix("\uFEFF").contains("]($chineseLink)")) {
                errors += "$chinesePath: must link to its English counterpart '$chineseLink'."
            }
        }
    }

    private fun validateModuleCatalog(
        rootDirectory: File,
        errors: MutableList<String>,
    ) {
        val settingsModules =
            includePattern
                .findAll(
                    settingsFile
                        .get()
                        .asFile
                        .readText(Charsets.UTF_8)
                        .removePrefix("\uFEFF"),
                ).map { match -> match.groupValues[1].trim().let { if (it.startsWith(':')) it else ":$it" } }
                .toSet()
        val catalogPath = "docs/architecture/module-catalog.md"
        val catalog = rootDirectory.resolve(catalogPath)
        if (!catalog.isFile) {
            errors += "$catalogPath is required."
            return
        }
        val catalogSection =
            catalog
                .readText(Charsets.UTF_8)
                .removePrefix("\uFEFF")
                .substringAfter("<!-- module-catalog:start -->", missingDelimiterValue = "")
                .substringBefore("<!-- module-catalog:end -->", missingDelimiterValue = "")
        if (catalogSection.isBlank()) {
            errors += "$catalogPath: module-catalog markers are required."
            return
        }
        val catalogModules =
            catalogModulePattern
                .findAll(catalogSection)
                .map { it.groupValues[1] }
                .toSet()
        val missing = settingsModules - catalogModules
        val stale = catalogModules - settingsModules
        if (missing.isNotEmpty()) errors += "$catalogPath: missing Gradle modules ${missing.sorted().joinToString()}."
        if (stale.isNotEmpty()) errors += "$catalogPath: stale Gradle modules ${stale.sorted().joinToString()}."
    }

    private fun String.stripMarkdownCode(): String = replace(Regex("(?s)```.*?```"), "")

    private fun String.stripInlineCode(): String = replace(Regex("`[^`]*`"), "")

    private fun String.markdownAnchors(): Set<String> =
        lineSequence()
            .mapNotNull { heading -> headingRegex.matchEntire(heading)?.groupValues?.get(1) }
            .map(::githubAnchor)
            .toSet()

    private fun githubAnchor(heading: String): String =
        heading
            .replace(Regex("`([^`]*)`"), "$1")
            .replace(Regex("\\[([^]]*)]\\([^)]*\\)"), "$1")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}\\s-]"), "")
            .trim()
            .replace(Regex("\\s+"), "-")

    private companion object {
        val h1Pattern = Regex("(?m)^#\\s+\\S")
        val frontmatterTitlePattern = Regex("\\A---\\r?\\n(?:(?!---)[^\\n]*\\n)*title:\\s*\\S[^\\n]*\\n(?:(?!---)[^\\n]*\\n)*---")
        val headingRegex = Regex("^#{1,6}\\s+(.+?)\\s*$")
        val markdownLinkPattern = Regex("(?m)(?<![!\\`])\\[[^]]+]\\(([^)\\s]+)(?:\\s+[^)]*)?\\)")
        val windowsAbsolutePathPattern = Regex("(?i)^[a-z]:[\\\\/]")
        val lineNumberLinkPattern = Regex("^(.*):(\\d+)$")
        val absoluteWorkspacePathPattern = Regex("(?i)(?:\\b[a-z]:[\\\\/]|file://|/d:/)")
        val includePattern = Regex("include\\(\\\"([^\\\"]+)\\\"\\)")
        val catalogModulePattern = Regex("`(:[A-Za-z0-9_.:-]+)`")
        val bilingualEntrypoints =
            listOf(
                "README.md" to "README.zh-CN.md",
                "DEVELOPMENT_CONVENTIONS.md" to "DEVELOPMENT_CONVENTIONS.zh-CN.md",
                "TESTING_CONVENTIONS.md" to "TESTING_CONVENTIONS.zh-CN.md",
                "docs/README.md" to "docs/README.zh-CN.md",
                "docs/guide/cjfir-compiler-stages.en.md" to "docs/guide/cjfir-compiler-stages.md",
                "docs/guide/project-architecture-diagram.en.md" to "docs/guide/project-architecture-diagram.md",
                // 独立宿主 checkout 各自版本管理；前端工作树的双语集成合同由本仓库 docs 拥有。
                "docs/tools/intellij-ide.en.md" to "docs/tools/intellij-ide.md",
                "docs/tools/deveco.en.md" to "docs/tools/deveco.md",
            )
    }
}

val validateDocumentation by tasks.registering(ValidateDocumentationTask::class) {
    group = "verification"
    description = "Validate maintained documentation links, bilingual entrypoints, and the Gradle module catalog."
    documentationFiles.from(
        fileTree(project.rootDir) {
            include(
                "README.md",
                "README.zh-CN.md",
                "DEVELOPMENT_CONVENTIONS*.md",
                "TESTING_CONVENTIONS*.md",
                "docs/**/*.md",
                "analysis/**/README.md",
                "cfir/**/README.md",
                "chir/**/README.md",
                "chir/**/docs/**/*.md",
                "code-insight/**/README.md",
                "common/**/README.md",
                "compiler/**/README.md",
                "compiler/**/docs/**/*.md",
                "flatbuffers-gen/**/README.md",
                "generators/**/README.md",
                "llvm-interop/**/README.md",
                "lsp/**/README.md",
                "macro/**/README.md",
                "prepare/**/README.md",
                "psi/**/README.md",
                "psi/**/docs/**/*.md",
                "resolution.common/**/README.md",
                "tests/**/README.md",
                "util/**/README.md",
                "intellij-ide/**/*.md",
                "deveco/README*.md",
            )
            exclude(
                // docs/internal 是归档设计与过程材料；维护中的入口/教程/架构仍完整检查。
                "docs/internal/**",
                "**/build/**",
                "**/bin/**",
                "**/out/**",
                "**/node_modules/**",
                "**/external/**",
                "**/testData/**",
                "**/testResources/**",
                "**/REPAIR_LOG.md",
                "**/test-failure-analysis.md",
                "**/CHANGELOG.md",
                "**/PROJECT_RESTRUCTURE.md",
                "**/*rollback-plan.md",
                "**/*baseline-report.md",
                "**/*gap-register.md",
                "**/*state-inventory.md",
            )
        }.files,
    )
    settingsFile.set(layout.projectDirectory.file("settings.gradle.kts"))
    repositoryRoot.set(layout.projectDirectory)
    // 归档目录中的唯一有效实施方案仍属于维护文档。
    documentationFiles.from(layout.projectDirectory.file("docs/internal/cjmp-active-plan.md"))
}

tasks.named("check") {
    dependsOn(validateDocumentation)
}

abstract class CodeStatsToolTask : DefaultTask() {
    @get:Input
    abstract val toolExecutable: Property<String>

    @get:Input
    abstract val toolArguments: ListProperty<String>

    @get:Input
    abstract val captureStandardOutput: Property<Boolean>

    @get:Internal
    abstract val executionDirectory: DirectoryProperty

    @get:OutputFile
    abstract val reportFile: RegularFileProperty

    @get:OutputFile
    abstract val errorLogFile: RegularFileProperty

    @get:Inject
    abstract val execOperations: ExecOperations

    @TaskAction
    fun generate() {
        val outputFile = reportFile.get().asFile
        val errorFile = errorLogFile.get().asFile
        outputFile.parentFile.mkdirs()
        errorFile.parentFile.mkdirs()

        fun executeWith(
            standardOutputStream: OutputStream?,
            errorOutputStream: OutputStream,
        ) {
            execOperations.exec {
                executable = toolExecutable.get()
                args(toolArguments.get())
                workingDir(executionDirectory.get().asFile)
                if (standardOutputStream != null) {
                    standardOutput = standardOutputStream
                }
                errorOutput = errorOutputStream
            }
        }

        errorFile.outputStream().use { error ->
            if (captureStandardOutput.get()) {
                outputFile.outputStream().use { output ->
                    executeWith(output, error)
                }
            } else {
                execOperations.exec {
                    executable = toolExecutable.get()
                    args(toolArguments.get())
                    workingDir(executionDirectory.get().asFile)
                    errorOutput = error
                }
            }
        }
    }
}

data class CodeStatsEntry(
    val language: String,
    val fileName: String,
    val blank: Long,
    val comment: Long,
    val code: Long,
) {
    val total: Long
        get() = blank + comment + code
}

data class CodeStatsGroup(
    val name: String,
    val files: Int,
    val blank: Long,
    val comment: Long,
    val code: Long,
) {
    val total: Long
        get() = blank + comment + code
}

/** 使用仓库自定义中文模板渲染代码统计报告。 */
abstract class RenderCodeStatsReportTask : DefaultTask() {
    @get:InputFile
    abstract val clocCsvFile: RegularFileProperty

    @get:Input
    abstract val excludedDirectories: ListProperty<String>

    @get:OutputFile
    abstract val markdownReport: RegularFileProperty

    @get:OutputFile
    abstract val htmlReport: RegularFileProperty

    @TaskAction
    fun render() {
        val entries = readClocCsv(clocCsvFile.get().asFile)
        val fileEntries = entries.filter { it.fileName.isNotBlank() && it.language != "SUM" }
        val total =
            entries.firstOrNull { it.language == "SUM" }
                ?: CodeStatsEntry(
                    language = "SUM",
                    fileName = "",
                    blank = fileEntries.sumOf { it.blank },
                    comment = fileEntries.sumOf { it.comment },
                    code = fileEntries.sumOf { it.code },
                )

        val byLanguage = fileEntries.groupStatsBy { it.language }
        val byModule =
            fileEntries.groupStatsBy { entry ->
                entry.fileName
                    .replace('\\', '/')
                    .substringBefore('/', missingDelimiterValue = "根目录")
                    .ifBlank { "根目录" }
            }

        val markdown = renderMarkdown(total, fileEntries.size, byLanguage, byModule)
        val html = renderHtml(total, fileEntries.size, byLanguage, byModule)

        markdownReport.get().asFile.writeText(markdown, Charsets.UTF_8)
        htmlReport.get().asFile.writeText(html, Charsets.UTF_8)
    }

    private fun readClocCsv(file: File): List<CodeStatsEntry> =
        file
            .readLines(Charsets.UTF_8)
            .drop(1)
            .mapNotNull { line ->
                val fields = parseCsvLine(line)
                if (fields.size < 5) return@mapNotNull null
                CodeStatsEntry(
                    language = fields[0],
                    fileName = fields[1],
                    blank = fields[2].toLongOrNull() ?: 0L,
                    comment = fields[3].toLongOrNull() ?: 0L,
                    code = fields[4].toLongOrNull() ?: 0L,
                )
            }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var quoted = false
        var index = 0
        while (index < line.length) {
            val char = line[index]
            when {
                char == '"' && quoted && index + 1 < line.length && line[index + 1] == '"' -> {
                    current.append('"')
                    index++
                }

                char == '"' -> {
                    quoted = !quoted
                }

                char == ',' && !quoted -> {
                    result += current.toString()
                    current.clear()
                }

                else -> {
                    current.append(char)
                }
            }
            index++
        }
        result += current.toString()
        return result
    }

    private fun List<CodeStatsEntry>.groupStatsBy(selector: (CodeStatsEntry) -> String): List<CodeStatsGroup> =
        groupBy(selector)
            .map { (name, entries) ->
                CodeStatsGroup(
                    name = name,
                    files = entries.size,
                    blank = entries.sumOf { it.blank },
                    comment = entries.sumOf { it.comment },
                    code = entries.sumOf { it.code },
                )
            }.sortedWith(compareByDescending<CodeStatsGroup> { it.code }.thenBy { it.name })

    private fun renderMarkdown(
        total: CodeStatsEntry,
        fileCount: Int,
        byLanguage: List<CodeStatsGroup>,
        byModule: List<CodeStatsGroup>,
    ): String {
        val generatedAt = ZonedDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z"))
        return buildString {
            appendLine("# Cangjie 仓库代码统计报告")
            appendLine()
            appendLine("- 生成时间：$generatedAt")
            appendLine("- 数据源：`cloc --by-file --csv`")
            appendLine("- 统计范围：Git 跟踪文件")
            appendLine("- 排除目录：${excludedDirectories.get().joinToString("、") { "`$it`" }}")
            appendLine()
            appendLine("## 总览")
            appendLine()
            appendLine("| 指标 | 数值 |")
            appendLine("| --- | ---: |")
            appendLine("| 文件数 | ${fileCount.formatNumber()} |")
            appendLine("| 代码行 | ${total.code.formatNumber()} |")
            appendLine("| 注释行 | ${total.comment.formatNumber()} |")
            appendLine("| 空行 | ${total.blank.formatNumber()} |")
            appendLine("| 总行数 | ${total.total.formatNumber()} |")
            appendLine()
            appendLine("## 按语言统计")
            appendLine()
            appendMarkdownTable(byLanguage)
            appendLine()
            appendLine("## 按顶层目录统计")
            appendLine()
            appendMarkdownTable(byModule.take(30))
        }
    }

    private fun StringBuilder.appendMarkdownTable(groups: List<CodeStatsGroup>) {
        appendLine("| 名称 | 文件数 | 代码行 | 注释行 | 空行 | 总行数 |")
        appendLine("| --- | ---: | ---: | ---: | ---: | ---: |")
        groups.forEach { group ->
            appendLine(
                "| ${group.name} | ${group.files.formatNumber()} | ${group.code.formatNumber()} | " +
                    "${group.comment.formatNumber()} | ${group.blank.formatNumber()} | ${group.total.formatNumber()} |",
            )
        }
    }

    private fun renderHtml(
        total: CodeStatsEntry,
        fileCount: Int,
        byLanguage: List<CodeStatsGroup>,
        byModule: List<CodeStatsGroup>,
    ): String {
        val generatedAt = ZonedDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z"))
        val excludedDirectoryNames = excludedDirectories.get().joinToString("、").escapeHtml()
        return """
            <!doctype html>
            <html lang="zh-CN">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1">
              <title>Cangjie 仓库代码统计报告</title>
              <style>
                body { margin: 0; font: 14px/1.55 "Segoe UI", "Microsoft YaHei", sans-serif; color: #202124; background: #f6f7f9; }
                main { max-width: 1180px; margin: 0 auto; padding: 32px 24px 48px; }
                h1 { margin: 0 0 8px; font-size: 28px; }
                h2 { margin: 32px 0 12px; font-size: 20px; }
                .meta { color: #5f6368; margin-bottom: 24px; }
                .summary { display: grid; grid-template-columns: repeat(auto-fit, minmax(160px, 1fr)); gap: 12px; }
                .metric { background: #fff; border: 1px solid #dfe3e8; border-radius: 8px; padding: 16px; }
                .metric span { display: block; color: #5f6368; }
                .metric strong { display: block; margin-top: 6px; font-size: 24px; }
                table { width: 100%; border-collapse: collapse; background: #fff; border: 1px solid #dfe3e8; }
                th, td { padding: 9px 10px; border-bottom: 1px solid #edf0f2; text-align: right; white-space: nowrap; }
                th:first-child, td:first-child { text-align: left; }
                th { background: #f0f3f6; font-weight: 600; }
                tr:last-child td { border-bottom: 0; }
                .note { color: #5f6368; }
              </style>
            </head>
            <body>
              <main>
                <h1>Cangjie 仓库代码统计报告</h1>
                <div class="meta">生成时间：${generatedAt.escapeHtml()}；数据源：cloc by-file CSV；统计范围：Git 跟踪文件；排除目录：$excludedDirectoryNames</div>
                <section class="summary">
                  ${metric("文件数", fileCount.formatNumber())}
                  ${metric("代码行", total.code.formatNumber())}
                  ${metric("注释行", total.comment.formatNumber())}
                  ${metric("空行", total.blank.formatNumber())}
                  ${metric("总行数", total.total.formatNumber())}
                </section>
                <h2>按语言统计</h2>
                ${htmlTable(byLanguage)}
                <h2>按顶层目录统计</h2>
                ${htmlTable(byModule.take(30))}
                <p class="note">原始工具报告仍保留在同目录，便于审计和二次处理。</p>
              </main>
            </body>
            </html>
            """.trimIndent()
    }

    private fun metric(
        name: String,
        value: String,
    ): String = """<div class="metric"><span>${name.escapeHtml()}</span><strong>${value.escapeHtml()}</strong></div>"""

    private fun htmlTable(groups: List<CodeStatsGroup>): String =
        buildString {
            appendLine("<table>")
            appendLine("<thead><tr><th>名称</th><th>文件数</th><th>代码行</th><th>注释行</th><th>空行</th><th>总行数</th></tr></thead>")
            appendLine("<tbody>")
            groups.forEach { group ->
                appendLine(
                    "<tr><td>${group.name.escapeHtml()}</td><td>${group.files.formatNumber()}</td>" +
                        "<td>${group.code.formatNumber()}</td><td>${group.comment.formatNumber()}</td>" +
                        "<td>${group.blank.formatNumber()}</td><td>${group.total.formatNumber()}</td></tr>",
                )
            }
            appendLine("</tbody></table>")
        }

    private fun Int.formatNumber(): String = toLong().formatNumber()

    private fun Long.formatNumber(): String = String.format(Locale.US, "%,d", this)

    private fun String.escapeHtml(): String =
        buildString {
            for (char in this@escapeHtml) {
                append(
                    when (char) {
                        '&' -> "&amp;"
                        '<' -> "&lt;"
                        '>' -> "&gt;"
                        '"' -> "&quot;"
                        '\'' -> "&#39;"
                        else -> char
                    },
                )
            }
        }
}

abstract class GenerateCodeStatsFileListTask : DefaultTask() {
    @get:Input
    abstract val excludedDirectories: ListProperty<String>

    @get:Internal
    abstract val executionDirectory: DirectoryProperty

    @get:OutputFile
    abstract val listFile: RegularFileProperty

    @get:Inject
    abstract val execOperations: ExecOperations

    @TaskAction
    fun generate() {
        val outputFile = listFile.get().asFile
        outputFile.parentFile.mkdirs()

        val stdout = ByteArrayOutputStream()
        execOperations.exec {
            executable = "git"
            args("ls-files")
            workingDir(executionDirectory.get().asFile)
            standardOutput = stdout
        }

        val excludedPrefixes =
            excludedDirectories
                .get()
                .map { it.trim('/', '\\') }
                .filter { it.isNotEmpty() }
                .map { "$it/" }
                .toSet()

        val files =
            stdout
                .toString(Charsets.UTF_8)
                .lineSequence()
                .filter { path -> excludedPrefixes.none { excluded -> path == excluded.dropLast(1) || path.startsWith(excluded) } }
                .filter { path ->
                    executionDirectory
                        .get()
                        .asFile
                        .resolve(path.replace('/', File.separatorChar))
                        .isFile
                }.toList()

        val content = files.joinToString(separator = "\n", postfix = if (files.isEmpty()) "" else "\n")
        if (!outputFile.exists() || outputFile.readText(Charsets.UTF_8) != content) {
            outputFile.writeText(content, Charsets.UTF_8)
        }
    }
}

abstract class DownloadCodeStatsToolTask : DefaultTask() {
    @get:Input
    abstract val downloadUrl: Property<String>

    @get:OutputFile
    abstract val downloadedFile: RegularFileProperty

    @TaskAction
    fun download() {
        val outputFile = downloadedFile.get().asFile
        val temporaryFile = outputFile.resolveSibling("${outputFile.name}.tmp")
        outputFile.parentFile.mkdirs()

        logger.lifecycle("Downloading ${downloadUrl.get()} to ${outputFile.absolutePath}")
        val connection = URI(downloadUrl.get()).toURL().openConnection()
        connection.setRequestProperty("User-Agent", "cangjie-gradle-code-stats")
        connection.getInputStream().use { input ->
            Files.copy(input, temporaryFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        Files.move(temporaryFile.toPath(), outputFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        outputFile.setExecutable(true)
    }
}

abstract class ExtractCodeStatsZipToolTask : DefaultTask() {
    @get:InputFile
    abstract val archiveFile: RegularFileProperty

    @get:Input
    abstract val executableName: Property<String>

    @get:OutputFile
    abstract val toolFile: RegularFileProperty

    @TaskAction
    fun extract() {
        val archive = archiveFile.get().asFile
        val outputFile = toolFile.get().asFile
        val temporaryFile = outputFile.resolveSibling("${outputFile.name}.tmp")
        outputFile.parentFile.mkdirs()

        ZipInputStream(Files.newInputStream(archive.toPath())).use { zip ->
            generateSequence { zip.nextEntry }
                .firstOrNull { entry ->
                    !entry.isDirectory && entry.name.replace('\\', '/').substringAfterLast('/') == executableName.get()
                }
                ?: error("Archive ${archive.absolutePath} does not contain ${executableName.get()}")

            Files.copy(zip, temporaryFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }

        Files.move(temporaryFile.toPath(), outputFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        outputFile.setExecutable(true)
    }
}

val codeStatsReportDirectory = layout.buildDirectory.dir("reports/code-stats")
val codeStatsToolDirectory = layout.buildDirectory.dir("code-stats-tools")
val codeStatsDownloadDirectory = codeStatsToolDirectory.map { it.dir("downloads") }
val codeStatsExcludedDirectories = listOf("external", "build", ".gradle", "out", ".idea", ".git")
val codeStatsExcludedDirectoryArgument = codeStatsExcludedDirectories.joinToString(",")

val codeStatsClocVersion = providers.gradleProperty("codeStats.cloc.version").orElse("2.08")
val codeStatsTokeiVersion = providers.gradleProperty("codeStats.tokei.version").orElse("13.0.0-alpha.0")
val codeStatsSccVersion = providers.gradleProperty("codeStats.scc.version").orElse("3.7.0")

val generateCodeStatsFileList by tasks.registering(GenerateCodeStatsFileListTask::class) {
    group = "reporting"
    description = "生成代码统计使用的 Git 跟踪文件清单。"
    excludedDirectories.set(codeStatsExcludedDirectories)
    executionDirectory.set(layout.projectDirectory)
    listFile.set(codeStatsReportDirectory.map { it.file("git-files.txt") })
    outputs.upToDateWhen { false }
}

val downloadCodeStatsCloc by tasks.registering(DownloadCodeStatsToolTask::class) {
    group = "reporting"
    description = "下载 cloc 代码统计工具。"
    downloadUrl.set(
        codeStatsClocVersion.map { version ->
            "https://github.com/AlDanial/cloc/releases/download/v$version/cloc-$version.exe"
        },
    )
    downloadedFile.set(codeStatsToolDirectory.map { it.file("cloc/cloc.exe") })
}

val downloadCodeStatsTokei by tasks.registering(DownloadCodeStatsToolTask::class) {
    group = "reporting"
    description = "下载 tokei 代码统计工具。"
    downloadUrl.set(
        codeStatsTokeiVersion.map { version ->
            "https://github.com/XAMPPRocky/tokei/releases/download/v$version/tokei-x86_64-pc-windows-msvc.exe"
        },
    )
    downloadedFile.set(codeStatsToolDirectory.map { it.file("tokei/tokei.exe") })
}

val downloadCodeStatsSccArchive by tasks.registering(DownloadCodeStatsToolTask::class) {
    group = "reporting"
    description = "下载 scc 代码统计工具压缩包。"
    downloadUrl.set(
        codeStatsSccVersion.map { version ->
            "https://github.com/boyter/scc/releases/download/v$version/scc_Windows_x86_64.zip"
        },
    )
    downloadedFile.set(codeStatsDownloadDirectory.map { it.file("scc_Windows_x86_64.zip") })
}

val extractCodeStatsScc by tasks.registering(ExtractCodeStatsZipToolTask::class) {
    group = "reporting"
    description = "解压 scc 代码统计工具。"
    dependsOn(downloadCodeStatsSccArchive)
    archiveFile.set(downloadCodeStatsSccArchive.flatMap { it.downloadedFile })
    executableName.set("scc.exe")
    toolFile.set(codeStatsToolDirectory.map { it.file("scc/scc.exe") })
}

val codeStatsClocMarkdownReport = codeStatsReportDirectory.map { it.file("cloc.md") }
val codeStatsClocMarkdown by tasks.registering(CodeStatsToolTask::class) {
    group = "reporting"
    description = "使用 cloc 生成仓库代码行数 Markdown 统计报告。"
    dependsOn(downloadCodeStatsCloc, generateCodeStatsFileList)
    toolExecutable.set(downloadCodeStatsCloc.flatMap { it.downloadedFile }.map { it.asFile.absolutePath })
    toolArguments.set(
        generateCodeStatsFileList.flatMap { it.listFile }.zip(codeStatsClocMarkdownReport) { listFile, report ->
            listOf(
                "--list-file=${listFile.asFile.absolutePath}",
                "--skip-uniqueness",
                "--md",
                "--out=${report.asFile.absolutePath}",
            )
        },
    )
    captureStandardOutput.set(false)
    executionDirectory.set(layout.projectDirectory)
    reportFile.set(codeStatsClocMarkdownReport)
    errorLogFile.set(codeStatsReportDirectory.map { it.file("cloc.md.stderr.log") })
}

val codeStatsClocCsvReport = codeStatsReportDirectory.map { it.file("cloc-by-file.csv") }
val codeStatsClocCsv by tasks.registering(CodeStatsToolTask::class) {
    group = "reporting"
    description = "使用 cloc 生成仓库逐文件 CSV 代码统计报告。"
    dependsOn(downloadCodeStatsCloc, generateCodeStatsFileList)
    mustRunAfter(codeStatsClocMarkdown)
    toolExecutable.set(downloadCodeStatsCloc.flatMap { it.downloadedFile }.map { it.asFile.absolutePath })
    toolArguments.set(
        generateCodeStatsFileList.flatMap { it.listFile }.zip(codeStatsClocCsvReport) { listFile, report ->
            listOf(
                "--list-file=${listFile.asFile.absolutePath}",
                "--skip-uniqueness",
                "--by-file",
                "--csv",
                "--out=${report.asFile.absolutePath}",
            )
        },
    )
    captureStandardOutput.set(false)
    executionDirectory.set(layout.projectDirectory)
    reportFile.set(codeStatsClocCsvReport)
    errorLogFile.set(codeStatsReportDirectory.map { it.file("cloc-by-file.csv.stderr.log") })
}

val codeStatsTokeiJson by tasks.registering(CodeStatsToolTask::class) {
    group = "reporting"
    description = "使用 tokei 生成仓库 JSON 代码统计报告。"
    dependsOn(downloadCodeStatsTokei)
    toolExecutable.set(downloadCodeStatsTokei.flatMap { it.downloadedFile }.map { it.asFile.absolutePath })
    toolArguments.set(
        listOf(".", "--exclude") +
            codeStatsExcludedDirectories +
            listOf("--output", "json"),
    )
    captureStandardOutput.set(true)
    executionDirectory.set(layout.projectDirectory)
    reportFile.set(codeStatsReportDirectory.map { it.file("tokei.json") })
    errorLogFile.set(codeStatsReportDirectory.map { it.file("tokei.json.stderr.log") })
}

val codeStatsSccHtml by tasks.registering(CodeStatsToolTask::class) {
    group = "reporting"
    description = "使用 scc 生成仓库 HTML 代码统计报告。"
    dependsOn(extractCodeStatsScc)
    toolExecutable.set(extractCodeStatsScc.flatMap { it.toolFile }.map { it.asFile.absolutePath })
    toolArguments.set(
        listOf(
            ".",
            "--exclude-dir",
            codeStatsExcludedDirectoryArgument,
            "--format",
            "html",
        ),
    )
    captureStandardOutput.set(true)
    executionDirectory.set(layout.projectDirectory)
    reportFile.set(codeStatsReportDirectory.map { it.file("scc.html") })
    errorLogFile.set(codeStatsReportDirectory.map { it.file("scc.html.stderr.log") })
}

val renderCodeStatsReport by tasks.registering(RenderCodeStatsReportTask::class) {
    group = "reporting"
    description = "使用仓库自定义中文模板生成代码统计 Markdown 和 HTML 报告。"
    dependsOn(codeStatsClocCsv)
    clocCsvFile.set(codeStatsClocCsv.flatMap { it.reportFile })
    excludedDirectories.set(codeStatsExcludedDirectories)
    markdownReport.set(codeStatsReportDirectory.map { it.file("code-stats.md") })
    htmlReport.set(codeStatsReportDirectory.map { it.file("code-stats.html") })
}

tasks.register("codeStats") {
    group = "reporting"
    description = "生成自定义中文报告和 cloc/tokei/scc 原始代码统计报告。"
    dependsOn(renderCodeStatsReport, codeStatsClocMarkdown, codeStatsTokeiJson, codeStatsSccHtml)
}

tasks.register("codeStatsMarkdown") {
    group = "reporting"
    description = "生成自定义中文 Markdown 代码统计报告。"
    dependsOn(renderCodeStatsReport)
}

tasks.register("codeStatsHtml") {
    group = "reporting"
    description = "生成自定义中文 HTML 代码统计报告。"
    dependsOn(renderCodeStatsReport)
}

fun md(text: String): String = text.trimIndent()

val publicPublicationArtifacts =
    linkedMapOf(
        ":prepare:frontend" to (
            "cangjie-frontend" to
                md(
                    """
        **Recommended for:** IntelliJ Platform / IDEA plugins and other **controlled-classpath** integrations.

        - Publishes the public Cangjie frontend runtime facade.
        - Keeps host dependency packages unchanged; **no relocation** is applied.
        - Suitable when the host process already provides compatible `com.intellij.*` and related runtime libraries.
        - Choose `cangjie-frontend-embeddable` instead when the host process is uncontrolled or may carry conflicting compiler / IDE dependencies.
    """,
                )
        ),
        ":prepare:frontend-embeddable" to (
            "cangjie-frontend-embeddable" to
                md(
                    """
        **Recommended for:** embedding the Cangjie frontend into **host-uncontrolled** JVM processes.

        - Publishes the embeddable frontend runtime facade.
        - Applies **shading + relocation** to host-sensitive dependencies under `org.cangnova.cangjie.*`.
        - Designed to reduce classpath conflicts with IntelliJ, Guava, JDOM, FastUtil, and similar libraries already present in the host.
        - Not the preferred choice for ordinary IDEA plugins that need direct interop with the platform's original `com.intellij.*` packages.
    """,
                )
        ),
        ":prepare:test-infrastructure" to (
            "cangjie-frontend-test-infrastructure" to
                md(
                    """
        **Recommended for:** compiler, parser, PSI, and integration tests built outside this repository.

        - Publishes the reusable Cangjie frontend test infrastructure facade.
        - Packages the shared `testFixtures` runtime needed to stand up frontend-oriented test environments.
        - Intended for consumers who want the repository's canonical test scaffolding without depending on internal module layout.
        - Works best together with the public frontend artifacts rather than direct internal project dependencies.
    """,
                )
        ),
        ":prepare:analysis-test-framework" to (
            "cangjie-frontend-analysis-test-framework" to
                md(
                    """
        **Recommended for:** external tests targeting the public Analysis API contract.

        - Publishes the reusable Analysis API test framework facade.
        - Aggregates the shared `analysis-test-framework` and frontend test fixtures required by Analysis API test suites.
        - Useful for downstream projects that need the repository's standard analysis assertions, session setup, and fixture conventions.
        - Intended for test code and verification workflows, not for production runtime embedding.
    """,
                )
        ),
    )

val idePublicationArtifacts =
    linkedMapOf(
        ":prepare:ide-plugin-dependencies:cangjie-frontend-common-for-ide" to (
            "cangjie-frontend-common-for-ide" to
                md(
                    """
        **IDE plugin dependency:** packages :common, :util, :compiler:arguments, :resolution.common into a single fat jar.
    """,
                )
        ),
        ":prepare:ide-plugin-dependencies:cangjie-frontend-psi-for-ide" to (
            "cangjie-frontend-psi-for-ide" to
                md(
                    """
        **IDE plugin dependency:** packages :psi (with :common, :util) into a single fat jar.
    """,
                )
        ),
        ":prepare:ide-plugin-dependencies:cangjie-frontend-code-insight-for-ide" to (
            "cangjie-frontend-code-insight-for-ide" to
                md(
                    """
        **IDE plugin dependency:** packages the whole :code-insight surface (api, editor, highlighting, completion, code-actions, hints, refactoring) with :psi, :common, :util, :analysis:analysis-api and :analysis:analysis-api-cfir into a single fat jar.
    """,
                )
        ),
        ":prepare:ide-plugin-dependencies:cangjie-frontend-cfir-for-ide" to (
            "cangjie-frontend-cfir-for-ide" to
                md(
                    """
        **IDE plugin dependency:** packages :cfir:* full series, :compiler:frontend, :compiler:phaser, :chir:chir-tree, :chir:cfir2chir, :compiler:jvm-codegen, :compiler:config, and :common:diagnostics into a single fat jar.
    """,
                )
        ),
        ":prepare:ide-plugin-dependencies:cangjie-frontend-analysis-api-for-ide" to (
            "cangjie-frontend-analysis-api-for-ide" to
                md(
                    """
        **IDE plugin dependency:** packages :analysis:analysis-api, :analysis:analysis-api-platform-interface, :analysis:analysis-api-impl-base into a single fat jar.
    """,
                )
        ),
        ":prepare:ide-plugin-dependencies:cangjie-frontend-analysis-api-cfir-for-ide" to (
            "cangjie-frontend-analysis-api-cfir-for-ide" to
                md(
                    """
        **IDE plugin dependency:** packages :analysis:analysis-api-cfir, :analysis:low-level-api-cfir, :analysis:decompiled, :analysis:symbol-light-declarations into a single fat jar.
    """,
                )
        ),
        ":prepare:ide-plugin-dependencies:cangjie-frontend-analysis-api-standalone-for-ide" to
            (
                "cangjie-frontend-analysis-api-standalone-for-ide" to
                    md(
                        """
        **IDE plugin dependency:** packages :analysis:analysis-api-standalone, :analysis:analysis-internal-utils into a single fat jar.
    """,
                    )
            ),
        ":prepare:ide-plugin-dependencies:cangjie-frontend-macro-for-ide" to
            (
                "cangjie-frontend-macro-for-ide" to
                    md(
                        """
                    **IDE plugin dependency:** packages :macro:macro-common, :macro:macro-process, and :flatbuffers-gen into a single fat jar.
                    """,
                    )
            ),
    )

extensions.extraProperties["cangjiePublicProjectPaths"] = publicPublicationArtifacts.keys.toSet()

publicPublicationArtifacts.forEach { (projectPath, publication) ->
    val (artifactId, publicationDescription) = publication
    project(projectPath).run {
        extensions.extraProperties["cangjiePublicationArtifactId"] = artifactId
        extensions.extraProperties["cangjiePublicationDescription"] = publicationDescription
        pluginManager.apply("cangjie-publishing")
    }
}

idePublicationArtifacts.forEach { (projectPath, publication) ->
    val (artifactId, publicationDescription) = publication
    project(projectPath).run {
        extensions.extraProperties["cangjiePublicationArtifactId"] = artifactId
        extensions.extraProperties["cangjiePublicationDescription"] = publicationDescription
        pluginManager.apply("cangjie-publishing")
    }
}

val allPublicationArtifacts = publicPublicationArtifacts + idePublicationArtifacts

// 测试门面与生产门面一起逐平台重编，不能让 IDE 测试悄悄解析到普通前端版本。
val ideReleaseArtifacts =
    idePublicationArtifacts +
        publicPublicationArtifacts.filterKeys {
            it == ":prepare:test-infrastructure" || it == ":prepare:analysis-test-framework"
        }
ideReleaseArtifacts.keys.forEach { project(it).pluginManager.apply("java-library") }
val ideReleaseContractFile = layout.buildDirectory.file("ide-release/cangjie-frontend-ide-release-${project.version}.properties")

val generateIdeReleaseSet =
    tasks.register<GenerateIdeReleaseSet>("generateIdeReleaseSet") {
        group = "publishing"
        description = "Validate the complete platform frontend set and generate its immutable contract."
        artifactIds.set(ideReleaseArtifacts.values.map { it.first })
        outputFile.set(ideReleaseContractFile)
        jars.from(ideReleaseArtifacts.keys.map { path -> project(path).tasks.named<Jar>("jar").flatMap { it.archiveFile } })
        doFirst { require(intellijPlatformBuild != null) { "IDE 工件集任务必须指定 -PintellijPlatform=261/262/263" } }
    }

intellijPlatformBuild?.let { profile ->
    val sourceRevision =
        providers
            .gradleProperty("cangjieSourceRevision")
            .orElse(
                providers
                    .exec { commandLine("git", "rev-parse", "HEAD") }
                    .standardOutput.asText
                    .map(String::trim),
            ).get()
    require(sourceRevision.matches(Regex("[a-f0-9]{40}"))) { "构建来源必须为完整 commit SHA" }
    // 构建来源只覆盖一方模块、生成器及构建定义；IDE/agent 运行目录不属于编译输入。
    val buildInputPaths =
        (
            allprojects.filter { it != rootProject }.map {
                it.projectDir
                    .relativeTo(rootDir)
                    .invariantSeparatorsPath
                    .substringBefore('/')
            } +
                listOf(
                    ".github",
                    "ci",
                    "gradle",
                    "repo",
                    "build.gradle.kts",
                    "settings.gradle.kts",
                    "gradle.properties",
                    ".gitignore",
                    "gradlew",
                    "gradlew.bat",
                    "gradlew-queue",
                    "gradlew-queue.bat",
                )
        ).distinct().sorted()
    val diff =
        providers
            .exec { commandLine(listOf("git", "diff", "HEAD", "--binary", "--") + buildInputPaths) }
            .standardOutput.asText
            .get()
    val untracked =
        providers
            .exec { commandLine(listOf("git", "ls-files", "-z", "--others", "--exclude-standard", "--") + buildInputPaths) }
            .standardOutput.asText
            .get()
            .split('\u0000')
            .filter(String::isNotBlank)
            .sorted()
    val fingerprint =
        IdeReleaseContract.sha256(
            (diff + untracked.joinToString("\n") { path -> "$path:${IdeReleaseContract.sha256(file(path).readBytes())}" })
                .toByteArray(Charsets.UTF_8),
        )
    val buildId = providers.gradleProperty("cangjieBuildId").orElse("local.$fingerprint").get()
    require(buildId.matches(Regex("[A-Za-z0-9._-]+"))) { "非法构建身份：$buildId" }
    val identity =
        mapOf(
            "schemaVersion" to IdeReleaseContract.SCHEMA,
            "platform" to profile.branch,
            "sdk" to profile.sdk,
            "sinceBuild" to profile.sinceBuild,
            "untilBuild" to profile.untilBuild,
            "version" to version.toString(),
            "sourceRevision" to sourceRevision,
            "buildId" to buildId,
            "sourceFingerprint" to fingerprint,
            "kotlinCompiler" to profile.kotlinCompiler,
            "kotlinRuntime" to profile.kotlinRuntime,
            "kotlinLanguage" to profile.kotlinLanguage,
            "kotlinApi" to profile.kotlinApi,
            "coreApiModules" to profile.coreApiModules.joinToString(","),
            "buildJdk" to profile.buildJdk.toString(),
            "jvmTarget" to profile.jvmTarget.toString(),
        )
    generateIdeReleaseSet.configure { this.identity.set(identity) }
    ideReleaseArtifacts.forEach { (path, publication) ->
        project(path).run {
            val metadata =
                tasks.register<GenerateIdeArtifactMetadata>("generateIdeArtifactMetadata") {
                    this.identity.set(identity)
                    artifactId.set(publication.first)
                    outputDirectory.set(layout.buildDirectory.dir("ide-artifact-metadata"))
                }
            tasks.named<Jar>("jar") {
                archiveBaseName.set(publication.first)
                from(metadata.flatMap { it.outputDirectory }) {
                    include("${IdeReleaseContract.METADATA_ROOT}/${publication.first}.properties")
                }
            }
        }
    }
    publishing {
        publications.create<MavenPublication>("ideRelease") {
            artifactId = "cangjie-frontend-ide-release"
            // 完成标记只发布前一阶段已经构建并验证的契约，不能在验证后重新生成另一份工件。
            artifact(ideReleaseContractFile) { extension = "properties" }
            pom {
                name.set("Cangjie IntelliJ ${profile.branch} complete frontend release")
                description.set("Immutable completion contract; consume only after the full artifact set is verified.")
            }
        }
        repositories.maven { configureCangjieRepository(project) }
    }
}

tasks.register("printIdeArtifactIds") {
    group = "publishing"
    doLast { ideReleaseArtifacts.values.map { it.first }.forEach(::println) }
}
tasks.register("printIdeArtifactVersion") {
    group = "publishing"
    doLast {
        require(intellijPlatformBuild != null)
        println(project.version)
    }
}
tasks.register("publishIdeArtifacts") {
    group = "publishing"
    description = "Publish platform JARs/POMs; publish the completion contract separately after verification."
    dependsOn(generateIdeReleaseSet)
    dependsOn(ideReleaseArtifacts.keys.map { "$it:publish" })
}
tasks.register("installIdeArtifacts") {
    group = "publishing"
    dependsOn(generateIdeReleaseSet)
    dependsOn(ideReleaseArtifacts.keys.map { "$it:install" })
    dependsOn(tasks.withType<org.gradle.api.publish.maven.tasks.PublishToMavenLocal>())
}
tasks.register("publishIdeReleaseContract") {
    group = "publishing"
    dependsOn(tasks.withType<org.gradle.api.publish.maven.tasks.PublishToMavenRepository>())
}
tasks.withType<org.gradle.api.publish.maven.tasks.PublishToMavenLocal>().configureEach {
    // Maven Local 也遵循完成标记最后写入，任一门面安装失败时不生成可消费的完成版本。
    dependsOn(ideReleaseArtifacts.keys.map { "$it:install" })
}
tasks.withType<org.gradle.api.publish.maven.tasks.PublishToMavenRepository>().configureEach {
    doFirst {
        val contractFile = ideReleaseContractFile.get().asFile
        require(contractFile.isFile) { "完成契约不存在；必须先构建并上传完整 IDE 工件集：$contractFile" }
        val contract = IdeReleaseContract.read(contractFile)
        val profile = requireNotNull(intellijPlatformBuild)
        require(
            contract["schemaVersion"] == IdeReleaseContract.SCHEMA && contract["version"] == project.version.toString() &&
                contract["platform"] == profile.branch && contract["sdk"] == profile.sdk &&
                contract["sinceBuild"] == profile.sinceBuild && contract["untilBuild"] == profile.untilBuild &&
                contract["kotlinCompiler"] == profile.kotlinCompiler && contract["kotlinRuntime"] == profile.kotlinRuntime &&
                contract["kotlinLanguage"] == profile.kotlinLanguage && contract["kotlinApi"] == profile.kotlinApi &&
                contract["buildJdk"] == profile.buildJdk.toString() && contract["jvmTarget"] == profile.jvmTarget.toString() &&
                contract["coreApiModules"] == profile.coreApiModules.joinToString(",") &&
                contract["artifacts"]?.split(',')?.toSet() == ideReleaseArtifacts.values.map { it.first }.toSet(),
        ) { "已验证的完成契约与当前发布目标不一致：$contractFile" }
        if (repository.url.scheme == "file") {
            val location = File(repository.url).resolve("org/cangnova/cangjie")
            val files =
                ideReleaseArtifacts.values.associate { (id, _) ->
                    id to location.resolve("$id/${project.version}/$id-${project.version}.jar")
                }
            files.forEach { (id, jar) ->
                require(jar.isFile && IdeReleaseContract.sha256(jar.readBytes()) == contract["artifact.$id.sha256"]) {
                    "完成契约发布前必须先上传完整工件：$jar"
                }
                val pomFile = jar.resolveSibling(jar.name.removeSuffix(".jar") + ".pom")
                require(pomFile.isFile) { "$id 缺少已上传 POM" }
                val factory =
                    javax.xml.parsers.DocumentBuilderFactory.newInstance().apply {
                        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                    }
                val root = factory.newDocumentBuilder().parse(pomFile).documentElement
                val coordinates =
                    (0 until root.childNodes.length)
                        .mapNotNull { index ->
                            (root.childNodes.item(index) as? org.w3c.dom.Element)?.let { it.tagName to it.textContent.trim() }
                        }.toMap()
                require(
                    coordinates["groupId"] == project.group.toString() && coordinates["artifactId"] == id &&
                        coordinates["version"] == project.version.toString(),
                ) { "$id 的已上传 POM 坐标与完整发布集不一致" }
            }
        } else {
            val receiptFile =
                providers.gradleProperty("cangjieIdeReleaseVerification").orNull
                    ?: error("完成契约需要远端全量校验凭据：-PcangjieIdeReleaseVerification=<receipt.properties>")
            val receipt = IdeReleaseContract.read(file(receiptFile))
            require(receipt["repository"] == repository.url.toString().trimEnd('/')) { "远端验证凭据指向其他仓库" }
            require(receipt["contractSha256"] == IdeReleaseContract.sha256(contractFile.readBytes())) {
                "远端校验凭据与当前完整发布集不一致"
            }
            require(providers.gradleProperty("cangjieBuildId").isPresent) { "远端 IDE 发布必须提供 CI 构建身份" }
            require(contract["buildId"] == providers.gradleProperty("cangjieBuildId").get()) { "远端契约与 CI 构建身份不一致" }
        }
    }
}

// 直接调用子项目发布也必须服从版本轴，避免绕过聚合任务发布错误平台。
allPublicationArtifacts.keys.forEach { path ->
    project(path).tasks.withType<org.gradle.api.publish.maven.tasks.AbstractPublishToMaven>().configureEach {
        val isIde = path in idePublicationArtifacts
        val isInIdeRelease = path in ideReleaseArtifacts
        if (intellijPlatformBuild != null && isInIdeRelease) dependsOn(generateIdeReleaseSet)
        doFirst {
            require(if (isIde) intellijPlatformBuild != null else intellijPlatformBuild == null || isInIdeRelease) {
                "${project.path} 发布版本轴错误：IDE 门面须选择平台，普通前端须使用普通构建"
            }
        }
    }
}

tasks.register("printPublicArtifactIds") {
    group = "publishing"
    description = "Print all public Maven artifactIds, one per line."
    doLast {
        publicPublicationArtifacts.values
            .map { (artifactId, _) -> artifactId }
            .forEach(::println)
    }
}

tasks.register("publishPublicArtifacts") {
    group = "publishing"
    description = "Publish ordinary frontend and analysis artifacts; IDE releases have a separate platform matrix."
    dependsOn(publicPublicationArtifacts.keys.map { "$it:publish" })
    doFirst { require(intellijPlatformBuild == null) { "普通发布不得选择 IntelliJ 平台" } }
}

tasks.named("publish") {
    group = "publishing"
    description = "Publish all public frontend, analysis, and IDE integration Maven artifacts."
    setDependsOn(listOf("publishPublicArtifacts"))
}

tasks.register("installPublicArtifacts") {
    group = "publishing"
    description = "Install all public frontend and analysis Maven artifacts to Maven Local."
    dependsOn(publicPublicationArtifacts.keys.map { "$it:install" })
    doFirst { require(intellijPlatformBuild == null) { "普通发布不得选择 IntelliJ 平台" } }
}

tasks.register("install") {
    group = "publishing"
    description = "Install all public frontend and analysis Maven artifacts to Maven Local."
    dependsOn("installPublicArtifacts")
}

apply(from = rootProject.file("ci/gradle/ci-test-orchestration.gradle.kts"))
