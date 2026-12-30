import groovy.json.JsonSlurper
import org.gradle.api.internal.tasks.testing.filter.DefaultTestFilter
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipInputStream

plugins {
    kotlin("jvm")
    id("analysis-coverage-convention")
    id("java-test-fixtures")
    id("generated-sources")

    id("project-tests-convention")
}

description = "CFIR-backed implementation of the Cangjie frontend analysis API."

/** 下载当前官方 stdx 发行版，并把动态 stdx 库放到测试使用的稳定构建目录。 */
abstract class PrepareOfficialStdxTestLibrary : DefaultTask() {
    @get:Input
    abstract val platformAssetName: Property<String>

    @get:OutputDirectory
    abstract val preparedLibraryDirectory: DirectoryProperty

    @get:LocalState
    abstract val archiveCacheDirectory: DirectoryProperty

    private data class StdxReleaseAsset(
        val releaseTag: String,
        val releaseVersion: String,
        val archiveName: String,
        val downloadUrl: String,
        val expectedSha256: String,
    )

    companion object {
        private const val PINNED_RELEASE_TAG = "v1.2.1.1"
        private const val PINNED_RELEASE_VERSION = "1.2.1.1"

        private val PINNED_SHA256_BY_PLATFORM =
            mapOf(
                "linux-x64" to "21464b7a53ebf22f8f6a00d6f5837a11c177f35f37cecb9b5422e49b3237c89b",
                "linux-aarch64" to "d78c61afefdedf7290ec0d195c19753cbb71d0f5f88f70fe35f5cad0430be53e",
                "windows-x64" to "36a91c5b588895944d2f317b1f0427f5f64f25290e5507c1655645a3343247b8",
                "mac-aarch64" to "95f891aa9dae3f08328af830cd3d48ad0c7aad009b76930b748463d96dc8e57b",
                "mac-x64" to "9edb61861f2cb9a4f0f9b7df69bbf1172bdba5dd95f9daf5201fb606719bb616",
            )
    }

    @TaskAction
    fun prepare() {
        val platform = platformAssetName.get()
        // 优先使用固定版本的直接下载直链与 SHA-256（不请求 api.atomgit.com/releases/latest），
        // 规避 AtomGit API 在 GitHub Actions 共享出口 IP 上频繁返回 HTTP 429 导致整条发布/测试流水线失败；
        // 未覆盖的新平台再查询 latest API。
        val resolved = resolvePinnedAsset(platform) ?: fetchLatestAsset(platform)
        val releaseTag = resolved.releaseTag
        val releaseVersion = resolved.releaseVersion
        val archiveName = resolved.archiveName
        val downloadUrl = resolved.downloadUrl
        val expectedSha256 = resolved.expectedSha256

        val archiveDirectory =
            archiveCacheDirectory
                .get()
                .asFile
                .toPath()
                .resolve(releaseVersion)
                .resolve(platform)
        Files.createDirectories(archiveDirectory)
        val archive = archiveDirectory.resolve("$expectedSha256-$archiveName")
        if (!Files.isRegularFile(archive) || sha256(archive) != expectedSha256) {
            val partialArchive = archive.resolveSibling("${archive.fileName}.part")
            Files.deleteIfExists(partialArchive)
            try {
                withHttpConnection(downloadUrl) { connection ->
                    connection.inputStream.use { input ->
                        Files.newOutputStream(partialArchive).use { output -> input.copyTo(output) }
                    }
                }
                val actualSha256 = sha256(partialArchive)
                check(actualSha256 == expectedSha256) {
                    "Downloaded stdx SHA-256 differs for $archiveName: expected $expectedSha256, got $actualSha256"
                }
                Files.move(partialArchive, archive, StandardCopyOption.REPLACE_EXISTING)
            } catch (failure: Exception) {
                Files.deleteIfExists(partialArchive)
                throw failure
            }
        }

        val extractionRoot =
            temporaryDir
                .resolve("stdx-$releaseVersion")
                .toPath()
                .toAbsolutePath()
                .normalize()
        extractionRoot.toFile().deleteRecursively()
        Files.createDirectories(extractionRoot)
        extractArchive(archive, extractionRoot)

        val effectCjoFiles =
            Files.walk(extractionRoot).use { paths ->
                paths
                    .filter { Files.isRegularFile(it) && it.fileName.toString() == "stdx.effect.cjo" }
                    .filter { isDynamicStdxCjo(extractionRoot.relativize(it)) }
                    .toList()
            }
        check(effectCjoFiles.size == 1) {
            "Expected exactly one stdx.effect.cjo under the downloaded dynamic stdx package, found: $effectCjoFiles"
        }

        val outputRoot =
            preparedLibraryDirectory
                .get()
                .asFile
                .toPath()
                .toAbsolutePath()
                .normalize()
        outputRoot.toFile().deleteRecursively()
        val dynamicStdxDirectory = outputRoot.resolve("dynamic").resolve("stdx")
        copyDirectory(effectCjoFiles.single().parent, dynamicStdxDirectory)
        check(Files.isRegularFile(dynamicStdxDirectory.resolve("stdx.effect.cjo"))) {
            "Prepared stdx library is missing stdx.effect.cjo: $dynamicStdxDirectory"
        }
        logger.lifecycle(
            "Prepared official stdx $releaseTag ($archiveName, SHA-256 $expectedSha256) at $dynamicStdxDirectory",
        )
    }

    private fun resolvePinnedAsset(platform: String): StdxReleaseAsset? {
        val sha256 = PINNED_SHA256_BY_PLATFORM[platform] ?: return null
        val archiveName = "cangjie-stdx-$platform-$PINNED_RELEASE_VERSION.zip"
        val downloadUrl = "https://atomgit.com/Cangjie/cangjie_stdx/releases/download/$PINNED_RELEASE_TAG/$archiveName"
        return StdxReleaseAsset(
            releaseTag = PINNED_RELEASE_TAG,
            releaseVersion = PINNED_RELEASE_VERSION,
            archiveName = archiveName,
            downloadUrl = downloadUrl,
            expectedSha256 = sha256,
        )
    }

    private fun fetchLatestAsset(platform: String): StdxReleaseAsset {
        val release = fetchRelease()
        val releaseTag =
            release["tag_name"] as? String
                ?: error("AtomGit stdx release response has no tag_name")
        val releaseVersion = releaseTag.removePrefix("v")
        val archiveName = "cangjie-stdx-$platform-$releaseVersion.zip"
        val assets =
            release["assets"] as? List<*>
                ?: error("AtomGit stdx release $releaseTag has no assets list")
        val asset =
            assets
                .mapNotNull { it as? Map<*, *> }
                .singleOrNull { it["name"] == archiveName }
                ?: error("AtomGit stdx release $releaseTag must contain exactly one $archiveName asset")
        val downloadUrl =
            asset["browser_download_url"] as? String
                ?: error("AtomGit stdx asset $archiveName has no browser_download_url")
        val expectedSha256 =
            (asset["digest"] as? String)
                ?.takeIf { it.startsWith("sha256:") }
                ?.removePrefix("sha256:")
                ?.lowercase(Locale.ROOT)
                ?: error("AtomGit stdx asset $archiveName has no SHA-256 digest")
        require(expectedSha256.matches(Regex("[0-9a-f]{64}"))) {
            "AtomGit stdx asset $archiveName has an invalid SHA-256 digest: $expectedSha256"
        }
        return StdxReleaseAsset(
            releaseTag = releaseTag,
            releaseVersion = releaseVersion,
            archiveName = archiveName,
            downloadUrl = downloadUrl,
            expectedSha256 = expectedSha256,
        )
    }

    private fun fetchRelease(): Map<*, *> =
        withHttpConnection(
            "https://api.atomgit.com/api/v5/repos/Cangjie/cangjie_stdx/releases/latest?type=latest",
        ) { connection ->
            JsonSlurper().parse(connection.inputStream) as? Map<*, *>
                ?: error("AtomGit stdx latest-release response is not a JSON object")
        }

    private fun <T> withHttpConnection(
        url: String,
        action: (HttpURLConnection) -> T,
    ): T {
        val retryDelaysMs = longArrayOf(2_000L, 5_000L, 10_000L, 20_000L)
        var lastStatus = -1
        for (attempt in 0..retryDelaysMs.size) {
            val connection = URI(url).toURL().openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = true
            connection.connectTimeout = 30_000
            connection.readTimeout = 300_000
            connection.setRequestProperty("User-Agent", "cangjie-analysis-api-test-stdx-preparer")
            try {
                val status = connection.responseCode
                lastStatus = status
                if (status in 200..299) {
                    return action(connection)
                }
                val retryable = status == 429 || status == 502 || status == 503 || status == 504
                if (!retryable || attempt == retryDelaysMs.size) {
                    error("HTTP $status while preparing stdx from $url")
                }
                val retryAfterSeconds = connection.getHeaderField("Retry-After")?.toLongOrNull()
                val sleepMs =
                    if (retryAfterSeconds != null && retryAfterSeconds in 1..60) {
                        retryAfterSeconds * 1_000L
                    } else {
                        retryDelaysMs[attempt]
                    }
                logger.lifecycle(
                    "HTTP $status while preparing stdx from $url; retrying in ${sleepMs}ms " +
                        "(attempt ${attempt + 1}/${retryDelaysMs.size})",
                )
                Thread.sleep(sleepMs)
            } finally {
                connection.disconnect()
            }
        }
        error("HTTP $lastStatus while preparing stdx from $url")
    }

    private fun extractArchive(
        archive: Path,
        destination: Path,
    ) {
        ZipInputStream(Files.newInputStream(archive)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val relativePath = Path.of(entry.name.replace('\\', '/'))
                require(!relativePath.isAbsolute) { "stdx archive contains an absolute path: ${entry.name}" }
                val output = destination.resolve(relativePath).normalize()
                require(output.startsWith(destination)) {
                    "stdx archive entry escapes its extraction directory: ${entry.name}"
                }
                if (entry.isDirectory) {
                    Files.createDirectories(output)
                } else {
                    Files.createDirectories(output.parent)
                    Files.newOutputStream(output).use { zip.copyTo(it) }
                }
                zip.closeEntry()
            }
        }
    }

    private fun isDynamicStdxCjo(relativePath: Path): Boolean {
        val segments = relativePath.map(Path::toString)
        return segments.windowed(2).any { (first, second) ->
            (first == "dynamic" && second == "stdx") || (first == "stdx" && second == "dynamic")
        }
    }

    private fun copyDirectory(
        source: Path,
        destination: Path,
    ) {
        Files.walk(source).use { paths ->
            paths.forEach { sourcePath ->
                val destinationPath = destination.resolve(source.relativize(sourcePath))
                if (Files.isDirectory(sourcePath)) {
                    Files.createDirectories(destinationPath)
                } else {
                    Files.createDirectories(destinationPath.parent)
                    Files.copy(sourcePath, destinationPath, StandardCopyOption.REPLACE_EXISTING)
                }
            }
        }
    }

    private fun sha256(path: Path): String {
        val digest = MessageDigest.getInstance("SHA-256")
        Files.newInputStream(path).use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

fun currentStdxPlatformName(): String =
    run {
        val osName =
            System
                .getProperty("os.name")
                .lowercase(Locale.ROOT)
        val operatingSystem =
            when {
                osName.contains("windows") -> "windows"
                osName.contains("mac") || osName.contains("darwin") -> "mac"
                osName.contains("linux") -> "linux"
                else -> error("Official stdx test assets do not support operating system '$osName'")
            }
        val architecture =
            when (
                System
                    .getProperty("os.arch")
                    .lowercase(Locale.ROOT)
            ) {
                "amd64", "x86_64" -> "x64"
                "aarch64", "arm64" -> "aarch64"
                else -> error("Official stdx test assets do not support architecture '" + System.getProperty("os.arch") + "'")
            }
        "$operatingSystem-$architecture"
    }

val prepareStdxTestLibrary by tasks.registering(PrepareOfficialStdxTestLibrary::class) {
    group = "verification"
    description = "Download and prepare the current official stdx library for Analysis API tests."
    platformAssetName.set(providers.provider { currentStdxPlatformName() })
    preparedLibraryDirectory.set(layout.buildDirectory.dir("prepared-stdx"))
    archiveCacheDirectory.set(layout.buildDirectory.dir("stdx-download-cache"))
    outputs.upToDateWhen { false }
}

// CommandBindingSymbolTest 属于普通测试；这些 CI profile 的显式 tag 选择均不包含它。
// SDK 兼容、必需、固定版本和真实工程分组不得因无关的 stdx 发行接口请求而失败。
val excludesCommandBindingTests =
    providers.gradleProperty("ciTestProfile").orNull in
        setOf("sdkCompatibility", "sdkRequired", "pinnedSdk", "realProject")
if (!excludesCommandBindingTests) {
    tasks.withType<Test>().configureEach {
        // --tests 的选项在任务图求值前写入 filter；只为真实选中的 stdx 消费测试准备其输入。
        // 无筛选的完整测试仍必须准备官方库，不能把网络问题转成跳过测试或缺失输入。
        dependsOn(
            providers.provider {
                val patterns = filter.includePatterns + (filter as DefaultTestFilter).commandLineIncludePatterns
                val commandBindingClass = "org.cangnova.cangjie.analysis.api.cfir.test.CommandBindingSymbolTest"

                fun String.matchesCommandBindingClass(): Boolean =
                    Regex(split('*').joinToString(".*") { Regex.escape(it) }).matches(commandBindingClass)
                if (patterns.isEmpty() ||
                    patterns.any { pattern ->
                        pattern.matchesCommandBindingClass() || pattern.substringBeforeLast('.').matchesCommandBindingClass()
                    }
                ) {
                    listOf(prepareStdxTestLibrary)
                } else {
                    emptyList()
                }
            },
        )
    }
}

sourceSets {
    "main" { projectDefault() }
    "test" {
        projectDefault()
        generatedTestDir()
    }
    "testFixtures" { projectDefault() }
}

allprojects {
    tasks.withType<KotlinJvmCompile>().configureEach {
        compilerOptions.optIn.addAll(
            listOf(
                "org.cangnova.cangjie.analysis.api.CaImplementationDetail",
                "org.cangnova.cangjie.analysis.api.CaExperimentalApi",
                "org.cangnova.cangjie.analysis.api.CaNonPublicApi",
                "org.cangnova.cangjie.analysis.api.CaIdeApi",
                "org.cangnova.cangjie.analysis.api.CaPlatformInterface",
                "org.cangnova.cangjie.analysis.api.lifetime.CaSessionComponentImplementationDetail",
            )
        )
    }
}

/**
 * Analysis API 的 CFIR 后端实现模块。
 *
 * 本模块负责把公开 Analysis API 组件映射到 low-level CFIR 能力面，
 * 不直接承载 Raw CFIR 构建、resolve 流水线与诊断缓存实现。
 */
dependencies {
    api(project(":analysis:analysis-api"))
    api(project(":analysis:analysis-api-impl-base"))
    implementation(project(":analysis:low-level-api-cfir"))
    // 本模块的聚合描述符以 xi:include 引用宏展开描述符；运行时必须把该模块资源放在 classpath。
    implementation(project(":analysis:macro-expansion"))
    implementation(project(":analysis:decompiled"))
    implementation(project(":analysis:stubs"))
    implementation(project(":analysis:cj-references"))

    implementation(project(":analysis:symbol-light-declarations"))
    implementation(project(":cfir:entrypoint"))
    implementation(project(":cfir:cfir-tree"))
    implementation(project(":cfir:resolve"))
    implementation(project(":cfir:checkers"))
    api(project(":common:diagnostics"))
    implementation(project(":psi"))
    // 缓存清理器与 session provider 直接使用 LLAnalysisSessionStatistics 的计数器类型（opentelemetry LongCounter）。
    implementation(libs.opentelemetry.api)


    compileOnly(intellijCore())

    testImplementation(testFixtures(project(":analysis:analysis-test-framework")))
    testImplementation(testFixtures(project(":analysis:analysis-api-impl-base")))
    testImplementation(testFixtures(project(":analysis:analysis-api-standalone")))
    testImplementation(project(":analysis:light-declarations"))
    testImplementation(project(":analysis:analysis-tools"))
    testImplementation(project(":analysis:cj-references"))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)

    testFixturesImplementation(testFixtures(project(":analysis:analysis-api-impl-base")))
    testFixturesImplementation(testFixtures(project(":analysis:analysis-test-framework")))
}

projectTests {
    testTask(jUnitMode = JUnitMode.JUnit5) {
        maxHeapSize = "2g"
        workingDir = rootDir
        val updateTestData = System.getProperty("update.test.data")
        if (updateTestData != null) {
            systemProperty("update.test.data", updateTestData)
        }
    }

    testGenerator("org.cangnova.cangjie.analysis.api.cfir.test.TestGeneratorKt") {
        // 生成入口读取 API 模块的共享夹具；增删输入必须使生成任务失效。
        trackedInputs.from(project(":analysis:analysis-api").layout.projectDirectory.dir("testData"))
    }
}

generatedSourcesTask(
    taskName = "generateDiagnostics",
    generatorProject = ":analysis:analysis-api-cfir:analysis-api-cfir-generator",
    generatorMainClass = "org.cangnova.cangjie.analysis.api.cfir.generator.MainKt",
    argsProvider = { generationRoot ->
        listOf(
            "org.cangnova.cangjie.analysis.api.cfir.diagnostics",
            generationRoot.toString(),
        )
    }
)
