import groovy.json.JsonSlurper
import org.apache.tools.ant.taskdefs.condition.Os
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.LocalState
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipFile
import javax.inject.Inject

plugins {
    kotlin("jvm")
}

dependencies {
    implementation(libs.flatbuffers.java)
}

/**
 * 定位并缓存当前平台可用的 flatc 可执行文件。
 *
 * 任务输出只暴露最终 flatc；下载 zip 属于本地状态，不参与下游任务输入，避免缺失 zip 时破坏 up-to-date 判断。
 */
@CacheableTask
abstract class LocateFlatcTask : DefaultTask() {
    @get:Input
    abstract val flatcVersion: Property<String>

    @get:Input
    abstract val flatcExeName: Property<String>

    @get:Input
    abstract val assetName: Property<String>

    @get:Input
    @get:Optional
    abstract val flatcHome: Property<String>

    @get:Input
    @get:Optional
    abstract val executableSearchPath: Property<String>

    @get:InputFile
    @get:Optional
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val configuredFlatcPath: RegularFileProperty

    @get:OutputFile
    abstract val flatcPath: RegularFileProperty

    @get:LocalState
    abstract val zipFile: RegularFileProperty

    private data class ReleaseAsset(
        val id: Long,
        val size: Long,
        val sha256: String,
        val browserDownloadUrl: String?,
    )

    private class HttpStatusException(
        val statusCode: Int,
    ) : IOException("HTTP $statusCode")

    private class ArchiveValidationException(
        message: String,
    ) : IOException(message)

    companion object {
        private const val MAX_DOWNLOAD_ATTEMPTS = 3
        private const val GITHUB_API = "https://api.github.com/repos/google/flatbuffers"
        private val RETRYABLE_HTTP_STATUS_CODES = setOf(403, 429, 618)

        private val pinnedAssetSha256 =
            mapOf(
                "25.2.10/Linux.flatc.binary.clang++-18.zip" to "e3f53135eeda08b30730fc3bc457a4e773d7bdebed76245b8effee345fd82673",
                "25.2.10/Linux.flatc.binary.g++-13.zip" to "6f01258d7475806f375d6da66a61df47add8016edd73f1774673f37b80b9a711",
                "25.2.10/Mac.flatc.binary.zip" to "eabd8e8c4d8b9381b7ea4c6324c629f9200d8bb73f94b6b28ef406efc8c06c62",
                "25.2.10/MacIntel.flatc.binary.zip" to "c0d5142c465809b92fbe1eb1fd528e418de53da9de69bbb078df3fcf7443fee0",
                "25.2.10/Windows.flatc.binary.zip" to "bd9b3cb6bf5ab8009f1927b6e00207db968c3d5c93e3bc215dae084cc681249a",
            )
    }

    @TaskAction
    fun locate() {
        val exeName = flatcExeName.get()
        val version = flatcVersion.get()
        val targetFlatc = flatcPath.get().asFile
        val targetZip = zipFile.get().asFile
        val cacheDir = targetFlatc.parentFile

        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }

        configuredFlatcPath.asFile.orNull?.let { configuredFlatc ->
            if (!configuredFlatc.isFile) {
                throw GradleException("Configured flatc does not exist: ${configuredFlatc.absolutePath}")
            }
            if (!configuredFlatc.canExecute()) {
                throw GradleException("Configured flatc is not executable: ${configuredFlatc.absolutePath}")
            }
            if (!configuredFlatc.hasExpectedFlatcVersion(version)) {
                throw GradleException("Configured flatc version does not match $version: ${configuredFlatc.absolutePath}")
            }
            configuredFlatc.copyTo(targetFlatc, overwrite = true)
            targetFlatc.setExecutable(true, false)
            logger.lifecycle("Using configured flatc: ${configuredFlatc.absolutePath}")
            return
        }

        if (targetFlatc.isFile && targetFlatc.canExecute() && targetFlatc.hasExpectedFlatcVersion(version)) {
            logger.lifecycle("Reusing cached flatc: ${targetFlatc.absolutePath}")
            return
        }

        val pathCandidates =
            executableSearchPath.orNull
                ?.split(File.pathSeparator)
                ?.map { File(it, exeName) }
                .orEmpty()

        val flatcHome = flatcHome.orNull
        val homeCandidates =
            listOfNotNull(
                flatcHome?.let { File(it, "bin${File.separator}$exeName") },
                flatcHome?.let { File(it, exeName) },
            )

        val candidates = (homeCandidates + pathCandidates).filter { it.canExecute() }

        val systemFlatc = candidates.firstOrNull { it.hasExpectedFlatcVersion(version) }

        if (systemFlatc != null && systemFlatc.exists()) {
            logger.lifecycle("Found system flatc: ${systemFlatc.absolutePath}")
            systemFlatc.copyTo(targetFlatc, overwrite = true)
            targetFlatc.setExecutable(true, false)
            return
        }

        logger.lifecycle("No matching system flatc found, downloading from GitHub release")
        val releaseAsset = resolveReleaseAsset(version, assetName.get())
        ensureArchive(targetZip, releaseAsset, exeName)

        val temporaryFlatc = Files.createTempFile(cacheDir.toPath(), "$exeName-", ".part").toFile()
        try {
            extractFlatc(targetZip, temporaryFlatc, exeName)
            temporaryFlatc.setExecutable(true, false)
            temporaryFlatc.setReadable(true, false)
            temporaryFlatc.setWritable(true, false)

            if (!temporaryFlatc.isFile || !temporaryFlatc.canExecute()) {
                throw GradleException("Downloaded flatc is not executable")
            }
            if (!temporaryFlatc.hasExpectedFlatcVersion(version)) {
                throw GradleException("Downloaded flatc version does not match $version")
            }

            moveAtomically(temporaryFlatc, targetFlatc)
        } finally {
            Files.deleteIfExists(temporaryFlatc.toPath())
        }

        logger.lifecycle("flatc $version is ready at: ${targetFlatc.absolutePath}")
    }

    private fun resolveReleaseAsset(
        version: String,
        expectedName: String,
    ): ReleaseAsset {
        val releaseJson =
            withRetries("release metadata request") {
                val connection =
                    openGitHubConnection(
                        "$GITHUB_API/releases/tags/v$version",
                        "application/vnd.github+json",
                        useGitHubToken = true,
                    )
                try {
                    val status = connection.responseCode
                    if (status !in 200..299) {
                        throw HttpStatusException(status)
                    }
                    connection.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    connection.disconnect()
                }
            }

        val release =
            JsonSlurper().parseText(releaseJson) as? Map<*, *>
                ?: throw GradleException("GitHub release metadata is not a JSON object")
        val assets =
            release["assets"] as? List<*>
                ?: throw GradleException("GitHub release v$version has no asset list")
        val asset =
            assets
                .asSequence()
                .mapNotNull { it as? Map<*, *> }
                .firstOrNull { it["name"] == expectedName }
                ?: throw GradleException("GitHub release v$version does not contain $expectedName")
        val id =
            (asset["id"] as? Number)?.toLong()
                ?: throw GradleException("GitHub release asset $expectedName has no numeric id")
        val size =
            (asset["size"] as? Number)?.toLong()
                ?: throw GradleException("GitHub release asset $expectedName has no numeric size")
        val apiDigest =
            asset["digest"]?.toString()?.takeIf { it.isNotBlank() }?.let { digest ->
                if (!digest.startsWith("sha256:")) {
                    throw GradleException("GitHub release asset $expectedName has an unsupported digest format")
                }
                digest.removePrefix("sha256:").lowercase(Locale.ROOT)
            }
        val pinnedDigest = pinnedAssetSha256["$version/$expectedName"]
        if (apiDigest != null && pinnedDigest != null && apiDigest != pinnedDigest) {
            throw GradleException("GitHub release asset digest does not match the pinned $version/$expectedName digest")
        }
        val expectedDigest =
            apiDigest ?: pinnedDigest
                ?: throw GradleException("No SHA-256 is available for flatc release asset $version/$expectedName")

        val browserDownloadUrl = asset["browser_download_url"]?.toString()?.takeIf { it.isNotBlank() }
        return ReleaseAsset(id, size, expectedDigest, browserDownloadUrl)
    }

    private fun ensureArchive(
        targetZip: File,
        asset: ReleaseAsset,
        exeName: String,
    ) {
        if (targetZip.isFile && validateArchive(targetZip, asset, exeName) == null) {
            logger.lifecycle("Reusing verified flatc release archive: ${targetZip.absolutePath}")
            return
        }
        Files.deleteIfExists(targetZip.toPath())

        withRetries("flatc release asset download") {
            val temporaryZip = Files.createTempFile(targetZip.parentFile.toPath(), "${targetZip.name}-", ".part")
            try {
                downloadReleaseAsset(asset, temporaryZip)

                val validationError = validateArchive(temporaryZip.toFile(), asset, exeName)
                if (validationError != null) {
                    throw ArchiveValidationException(validationError)
                }
                moveAtomically(temporaryZip.toFile(), targetZip)
                logger.lifecycle("Downloaded and verified flatc release asset #${asset.id}")
            } finally {
                Files.deleteIfExists(temporaryZip)
            }
        }
    }

    private fun downloadReleaseAsset(
        asset: ReleaseAsset,
        destination: java.nio.file.Path,
    ) {
        // 优先走 release 公开 CDN URL（browser_download_url，不消耗 GitHub API 匿名限额）；
        // 缺失或失败时再回退到带鉴权头的 GitHub API asset 端点（禁止自动跳转，防止 Authorization 头泄漏给 S3 签名 URL）。
        val directUrl = asset.browserDownloadUrl
        if (directUrl != null) {
            val directConnection = openGitHubConnection(directUrl, "application/octet-stream", useGitHubToken = false)
            try {
                val status = directConnection.responseCode
                if (status in 200..299) {
                    directConnection.inputStream.use { input ->
                        Files.newOutputStream(destination).use { output -> input.copyTo(output) }
                    }
                    return
                }
                logger.warn("Direct flatc download returned HTTP $status; falling back to GitHub API asset endpoint")
            } finally {
                directConnection.disconnect()
            }
        }

        val apiConnection =
            openGitHubConnection(
                "$GITHUB_API/releases/assets/${asset.id}",
                "application/octet-stream",
                useGitHubToken = true,
                followRedirects = false,
            )
        val redirectUrl: String?
        try {
            val status = apiConnection.responseCode
            when (status) {
                in 200..299 -> {
                    apiConnection.inputStream.use { input ->
                        Files.newOutputStream(destination).use { output -> input.copyTo(output) }
                    }
                    return
                }

                301, 302, 303, 307, 308 -> {
                    redirectUrl = apiConnection.getHeaderField("Location")?.takeIf { it.isNotBlank() }
                        ?: throw HttpStatusException(status)
                }

                else -> {
                    throw HttpStatusException(status)
                }
            }
        } finally {
            apiConnection.disconnect()
        }

        val cdnConnection = openGitHubConnection(redirectUrl, "application/octet-stream", useGitHubToken = false)
        try {
            val status = cdnConnection.responseCode
            if (status !in 200..299) {
                throw HttpStatusException(status)
            }
            cdnConnection.inputStream.use { input ->
                Files.newOutputStream(destination).use { output -> input.copyTo(output) }
            }
        } finally {
            cdnConnection.disconnect()
        }
    }

    private fun openGitHubConnection(
        url: String,
        accept: String,
        useGitHubToken: Boolean = false,
        followRedirects: Boolean = true,
    ): HttpURLConnection =
        (URI.create(url).toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 90_000
            instanceFollowRedirects = followRedirects
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", "cangjie-flatbuffers-gen")
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            if (useGitHubToken) {
                System.getenv("GITHUB_TOKEN")?.takeIf { it.isNotBlank() }?.let {
                    setRequestProperty("Authorization", "Bearer $it")
                }
            }
        }

    private fun <T> withRetries(
        operation: String,
        action: () -> T,
    ): T {
        var lastFailure: Exception? = null
        for (attempt in 1..MAX_DOWNLOAD_ATTEMPTS) {
            try {
                return action()
            } catch (failure: Exception) {
                if (!isRetryable(failure) || attempt == MAX_DOWNLOAD_ATTEMPTS) {
                    throw GradleException(
                        "GitHub $operation failed after $attempt attempt(s): ${failureSummary(failure)}",
                    )
                }

                lastFailure = failure
                logger.warn(
                    "GitHub $operation failed (${failureSummary(failure)}); retrying " +
                        "attempt ${attempt + 1}/$MAX_DOWNLOAD_ATTEMPTS",
                )
                try {
                    Thread.sleep(1_000L * attempt)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw GradleException("Interrupted while retrying GitHub $operation")
                }
            }
        }

        throw GradleException("GitHub $operation failed: ${lastFailure?.let(::failureSummary) ?: "unknown error"}")
    }

    private fun isRetryable(failure: Exception): Boolean =
        when (failure) {
            is GradleException -> false
            is HttpStatusException -> failure.statusCode in RETRYABLE_HTTP_STATUS_CODES || failure.statusCode in 500..599
            is IOException -> true
            else -> false
        }

    private fun failureSummary(failure: Exception): String =
        when (failure) {
            is HttpStatusException -> "HTTP ${failure.statusCode}"
            is ArchiveValidationException -> failure.message ?: "archive validation failed"
            else -> failure.javaClass.simpleName
        }

    private fun validateArchive(
        file: File,
        asset: ReleaseAsset,
        exeName: String,
    ): String? {
        if (!file.isFile || file.length() != asset.size) {
            return "archive size does not match GitHub release metadata"
        }
        if (sha256(file) != asset.sha256) {
            return "archive SHA-256 does not match the pinned release digest"
        }

        return try {
            ZipFile(file).use { zip ->
                val entries = zip.entries()
                var containsFlatc = false
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (!entry.isDirectory && entry.name.substringAfterLast('/') == exeName) {
                        containsFlatc = true
                        break
                    }
                }
                if (containsFlatc) null else "archive does not contain $exeName"
            }
        } catch (_: Exception) {
            "downloaded file is not a valid ZIP archive"
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun extractFlatc(
        archive: File,
        output: File,
        exeName: String,
    ) {
        ZipFile(archive).use { zip ->
            val entry =
                zip
                    .entries()
                    .asSequence()
                    .firstOrNull { !it.isDirectory && it.name.substringAfterLast('/') == exeName }
                    ?: throw GradleException("flatc executable not found in archive: ${archive.name}")
            zip.getInputStream(entry).use { input ->
                Files.newOutputStream(output.toPath()).use { target -> input.copyTo(target) }
            }
        }
    }

    private fun moveAtomically(
        source: File,
        target: File,
    ) {
        try {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun File.hasExpectedFlatcVersion(version: String): Boolean =
        try {
            val process =
                ProcessBuilder(absolutePath, "--version")
                    .redirectErrorStream(true)
                    .start()
            val result =
                process.inputStream
                    .bufferedReader()
                    .use { it.readText() }
                    .trim()
            process.waitFor()
            result.contains("flatc version") && result.contains(version)
        } catch (_: Exception) {
            false
        }
}

/**
 * 使用已定位的 flatc 根据 schema 生成 Kotlin FlatBuffers 源码。
 *
 * schema、flatc 二进制和生成选项全部作为任务输入，输出目录作为唯一产物参与 Gradle 缓存。
 */
@CacheableTask
abstract class GenerateKotlinFlatBuffersTask
    @Inject
    constructor(
        private val execOperations: ExecOperations,
        private val fileSystemOperations: FileSystemOperations,
    ) : DefaultTask() {
        @get:InputFile
        @get:PathSensitive(PathSensitivity.NONE)
        abstract val flatcPath: RegularFileProperty

        @get:InputFiles
        @get:PathSensitive(PathSensitivity.RELATIVE)
        abstract val schemaFiles: ConfigurableFileCollection

        @get:OutputDirectory
        abstract val outputDir: DirectoryProperty

        @get:Input
        abstract val generateMutableObjects: Property<Boolean>

        @get:Input
        abstract val generateObjectApi: Property<Boolean>

        init {
            generateMutableObjects.convention(true)
            generateObjectApi.convention(true)
        }

        @TaskAction
        fun generate() {
            val output = outputDir.get().asFile
            fileSystemOperations.delete {
                delete(output)
            }
            output.mkdirs()

            val args =
                buildList {
                    add(flatcPath.get().asFile.absolutePath)
                    add("--kotlin")
                    if (generateMutableObjects.get()) {
                        add("--gen-mutable")
                    }
                    if (generateObjectApi.get()) {
                        add("--gen-object-api")
                    }
                    add("-o")
                    add(output.absolutePath)
                    addAll(schemaFiles.files.sortedBy { it.absolutePath }.map { it.absolutePath })
                }

            execOperations.exec {
                commandLine(args)
            }
        }
    }

/** 为 Stdx CHIR 解码器生成带 unpack() object API 的 Java bindings。 */
@CacheableTask
abstract class GenerateJavaFlatBuffersObjectApiTask
    @Inject
    constructor(
        private val execOperations: ExecOperations,
        private val fileSystemOperations: FileSystemOperations,
    ) : DefaultTask() {
        @get:InputFile
        @get:PathSensitive(PathSensitivity.NONE)
        abstract val flatcPath: RegularFileProperty

        @get:InputFile
        @get:PathSensitive(PathSensitivity.RELATIVE)
        abstract val schemaFile: RegularFileProperty

        @get:OutputDirectory
        abstract val outputDir: DirectoryProperty

        @TaskAction
        fun generate() {
            val output = outputDir.get().asFile
            fileSystemOperations.delete {
                delete(output)
            }
            output.mkdirs()

            execOperations.exec {
                commandLine(
                    flatcPath.get().asFile.absolutePath,
                    "--java",
                    "--gen-object-api",
                    "--java-package-prefix",
                    "org.cangnova.cangjie.chir.official.stdx.",
                    "-o",
                    output.absolutePath,
                    schemaFile.get().asFile.absolutePath,
                )
            }

            patchJavaReservedFieldAccessors(output)
        }

        /** flatc 25.2.10 的 Java object API 对 Java 关键字字段名存在 accessor 拼写不一致。 */
        private fun patchJavaReservedFieldAccessors(output: File) {
            output
                .walkTopDown()
                .filter { it.isFile && it.extension == "java" }
                .forEach { sourceFile ->
                    var source = sourceFile.readText(Charsets.UTF_8)
                    val generatedLengthAccessors =
                        Regex("public\\s+int\\s+(\\w+)_Length\\(\\)")
                            .findAll(source)
                            .map { it.groupValues[1] }
                            .toSet()
                    for (fieldName in generatedLengthAccessors) {
                        val propertyName = fieldName.replaceFirstChar(Char::uppercaseChar)
                        source =
                            source
                                .replace("${fieldName}Length()", "${fieldName}_Length()")
                                .replace("get${propertyName}_()", "get$propertyName()")
                    }
                    if (source != sourceFile.readText(Charsets.UTF_8)) {
                        sourceFile.writeText(source, Charsets.UTF_8)
                    }
                }
        }
    }

val resolvedFlatcVersion = "25.2.10"
val resolvedFlatcExeName = "flatc" + if (Os.isFamily(Os.FAMILY_WINDOWS)) ".exe" else ""
val resolvedAssetName =
    run {
        val os =
            when {
                Os.isFamily(Os.FAMILY_WINDOWS) -> "Windows"
                Os.isFamily(Os.FAMILY_MAC) && Os.isArch("arm64") -> "MacIntel"
                Os.isFamily(Os.FAMILY_MAC) -> "Mac"
                else -> "Linux"
            }

        val compilerSuffix = if (Os.isFamily(Os.FAMILY_UNIX)) ".clang++-18" else ""
        "$os.flatc.binary$compilerSuffix.zip"
    }

val cacheDirProvider = layout.buildDirectory.dir("flatc")
val cachedFlatc = cacheDirProvider.map { it.file(resolvedFlatcExeName) }
val zipFileProvider = cacheDirProvider.map { it.file(resolvedAssetName) }

val locateFlatc =
    tasks.register<LocateFlatcTask>("locateFlatc") {
        this.flatcVersion.set(resolvedFlatcVersion)
        this.flatcExeName.set(resolvedFlatcExeName)
        this.assetName.set(resolvedAssetName)
        flatcHome.set(providers.environmentVariable("FLATC_HOME"))
        executableSearchPath.set(providers.environmentVariable("PATH"))
        flatcPath.set(cachedFlatc)
        providers.gradleProperty("cangjie.flatc.path").orNull?.let {
            val configuredFlatc = file(it)
            val taskOutputFlatc = cachedFlatc.get().asFile
            configuredFlatcPath.fileValue(configuredFlatc)
            // CI 将已校验的二进制解压到默认缓存路径。保留显式输入，另设输出，避免 Gradle 清理或覆盖输入。
            if (configuredFlatc.toPath().normalize() == taskOutputFlatc.toPath().normalize()) {
                flatcPath.set(layout.buildDirectory.file("configured-flatc/$resolvedFlatcExeName"))
            }
        }
        zipFile.set(zipFileProvider)
    }

val flatcPathProvider = locateFlatc.flatMap { it.flatcPath }
val inputDir = layout.projectDirectory.dir("flatbuffers")
val flatbuffersOutputDir = layout.projectDirectory.dir("gen")
val javaObjectApiOutputDir = layout.buildDirectory.dir("generated/sources/flatbuffersObjectApi/main/java")
val stdxChirSchema = inputDir.file("StdxChirFormat.fbs")

tasks.register<GenerateKotlinFlatBuffersTask>("generateKotlinFlatBuffers") {
    flatcPath.set(flatcPathProvider)
    schemaFiles.from(
        fileTree(inputDir.asFile) {
            include("**/*.fbs")
        },
    )
    outputDir.set(flatbuffersOutputDir)
}

tasks.register<GenerateJavaFlatBuffersObjectApiTask>("generateJavaFlatBuffersObjectApi") {
    flatcPath.set(flatcPathProvider)
    schemaFile.set(stdxChirSchema)
    outputDir.set(javaObjectApiOutputDir)
}

tasks.compileKotlin {
    dependsOn("generateKotlinFlatBuffers")
    dependsOn("generateJavaFlatBuffersObjectApi")
}

tasks.compileJava {
    dependsOn("generateJavaFlatBuffersObjectApi")
}

sourceSets {
    "main" {
        generatedDir()
        java.srcDir(javaObjectApiOutputDir)
    }
}
