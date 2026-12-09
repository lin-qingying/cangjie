package org.cangnova.cangjie.analysis.test.framework.services.libraries

import org.cangnova.cangjie.test.model.TestModule
import org.cangnova.cangjie.test.sdk.SdkProcessRunner
import org.cangnova.cangjie.test.sdk.SdkToolchainIdentity
import org.cangnova.cangjie.test.services.TestService
import org.cangnova.cangjie.test.services.TestServices
import org.cangnova.cangjie.test.services.getOrCreateTempDirectory
import org.cangnova.cangjie.test.services.sourceFileProvider
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * 把测试模块编译成真实 `.cjo` binary roots。
 *
 * 当前仓颉 Analysis API 的真实 compiled library 场景依赖外部 `cjc -p ...`，
 * 因而这里直接对齐该 artifact 边界，而不是继续伪造 source-backed library module。
 */
abstract class TestModuleCompiler : TestService {
    /**
     * 将测试模块编译成可被 Analysis API 作为 library binary root 读取的产物。
     */
    abstract fun compileTestModuleToLibrary(
        module: TestModule,
        dependencyBinaryRoots: Collection<Path>,
        testServices: TestServices,
    ): CompiledLibrary
}

/**
 * 使用真实 `cjc` 编译器产出 `.cjo` library 的测试模块编译器。
 */
object CjcTestModuleCompiler : TestModuleCompiler() {
    private val cacheLocks = ConcurrentHashMap<String, ReentrantLock>()

    /**
     * 调用 `cjc -p` 将测试模块源码物化并编译成 static library。
     */
    override fun compileTestModuleToLibrary(
        module: TestModule,
        dependencyBinaryRoots: Collection<Path>,
        testServices: TestServices,
    ): CompiledLibrary {
        val moduleSlug = module.name.sanitizeFileName()
        val sourceRoot = testServices.getOrCreateTempDirectory("analysis-api-library-src-$moduleSlug").toPath()
        val outputRoot = testServices.getOrCreateTempDirectory("analysis-api-library-out-$moduleSlug").toPath()

        deleteRecursively(sourceRoot)
        Files.createDirectories(sourceRoot)
        materializeModuleSources(module, sourceRoot, testServices)

        val toolchain = SdkToolchainIdentity.resolve()
        val compileArguments =
            buildList {
                add(toolchain.cjcExecutable.toString())
                add("-p")
                add(sourceRoot.toString())
                add("--output-type=staticlib")
                add("--no-sub-pkg")
                add("-o")
                add(outputRoot.toString())
                add("--diagnostic-format")
                add("json")
                dependencyBinaryRoots
                    .distinct()
                    .forEach { dependencyBinaryRoot ->
                        add("--import-path")
                        add(dependencyBinaryRoot.toString())
                    }
            }

        val timeoutSeconds =
            (
                System.getenv("CANGJIE_CJC_TIMEOUT_SECONDS")
                    ?: System.getProperty("cangjie.cjc.timeoutSeconds", "300")
            ).toLong()
        val timeout = Duration.ofSeconds(timeoutSeconds)
        val cacheEnabled = System.getProperty("cangjie.cjc.cache", "true").toBoolean()
        val cacheKey = compileCacheKey(toolchain, sourceRoot, dependencyBinaryRoots, compileArguments)
        if (!cacheEnabled) {
            compileToDirectory(module, toolchain, compileArguments, outputRoot, timeout)
            requireCjoOutput(module, outputRoot)
            return CompiledLibrary(listOf(outputRoot), emptyList())
        }

        val cacheRoot =
            Path.of(
                System.getProperty("cangjie.cjc.cacheDir")
                    ?: Path.of(System.getProperty("java.io.tmpdir"), "cangjie-cjo-cache").toString(),
            )
        val cachedOutput = cacheRoot.resolve(cacheKey)
        val lock = cacheLocks.computeIfAbsent(cacheKey) { ReentrantLock() }
        return lock.withLock {
            Files.createDirectories(cacheRoot.resolve("locks"))
            val lockPath = cacheRoot.resolve("locks").resolve("$cacheKey.lock")
            java.nio.channels.FileChannel
                .open(
                    lockPath,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.WRITE,
                ).use { lockChannel ->
                    lockChannel.lock().use {
                        if (isValidCache(cachedOutput, cacheKey)) {
                            return@withLock CompiledLibrary(listOf(cachedOutput), emptyList())
                        }
                        deleteRecursively(cachedOutput)
                        val staging = Files.createTempDirectory(cacheRoot, ".compile-$cacheKey-")
                        try {
                            compileToDirectory(module, toolchain, compileArguments, staging, timeout)
                            requireCjoOutput(module, staging)
                            writeCacheManifest(staging, cacheKey)
                            Files.move(staging, cachedOutput, StandardCopyOption.ATOMIC_MOVE)
                        } finally {
                            deleteRecursively(staging)
                        }
                        check(isValidCache(cachedOutput, cacheKey)) {
                            "Compiled library cache failed post-write validation for `${module.name}` at $cachedOutput"
                        }
                        CompiledLibrary(listOf(cachedOutput), emptyList())
                    }
                }
        }
    }

    /**
     * 将测试模块中的虚拟源码文件写入临时源码根目录。
     */
    private fun materializeModuleSources(
        module: TestModule,
        sourceRoot: Path,
        testServices: TestServices,
    ) {
        module.files.forEach { testFile ->
            val relativePath = testFile.name.replace('\\', '/')
            val targetFile = sourceRoot.resolve(relativePath)
            Files.createDirectories(targetFile.parent)
            Files.writeString(
                targetFile,
                testServices.sourceFileProvider.getContentOfSourceFile(testFile),
                StandardCharsets.UTF_8,
            )
        }
    }

    private fun compileToDirectory(
        module: TestModule,
        toolchain: SdkToolchainIdentity,
        arguments: List<String>,
        output: Path,
        timeout: Duration,
    ) {
        val command =
            arguments.toMutableList().apply {
                val outputArgument = indexOf("-o")
                require(outputArgument >= 0 && outputArgument + 1 < size) { "CJC compile command is missing -o" }
                this[outputArgument + 1] = output.toString()
            }
        val result =
            try {
                SdkProcessRunner.run(
                    command = command,
                    timeout = timeout,
                    environment = mapOf("CANGJIE_HOME" to toolchain.sdkHome.toString()),
                )
            } catch (timeoutFailure: SdkProcessRunner.ProcessTimeoutException) {
                error(
                    "CJC timed out compiling `${module.name}` with SDK ${toolchain.sdkVersion ?: "unknown"} " +
                        "and CJC ${toolchain.cjcVersion}: ${timeoutFailure.message}",
                )
            }
        if (result.exitCode != 0) {
            error(
                buildString {
                    appendLine("Failed to compile test module `${module.name}` to library with cjc.")
                    appendLine("Command: ${command.joinToString(" ")}")
                    appendLine("SDK: ${toolchain.sdkVersion ?: "unknown"}; CJC: ${toolchain.cjcVersion}")
                    appendLine("Elapsed: ${result.elapsed.toMillis()}ms; exit code: ${result.exitCode}")
                    if (result.output.isNotBlank()) {
                        appendLine("Compiler output:")
                        append(result.output)
                    }
                },
            )
        }
    }

    private fun requireCjoOutput(
        module: TestModule,
        output: Path,
    ) {
        require(Files.isDirectory(output)) {
            "cjc did not create the output directory for `${module.name}`: $output"
        }
        require(Files.walk(output).use { files -> files.anyMatch { it.fileName.toString().endsWith(".cjo", ignoreCase = true) } }) {
            "cjc output for `${module.name}` does not contain any `.cjo` file under $output."
        }
    }

    private fun compileCacheKey(
        toolchain: SdkToolchainIdentity,
        sourceRoot: Path,
        dependencyRoots: Collection<Path>,
        arguments: List<String>,
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")

        fun add(value: String) {
            digest.update(value.toByteArray(StandardCharsets.UTF_8))
            digest.update(0.toByte())
        }
        add("sdk=${toolchain.sdkVersion ?: "unknown"}")
        add("cjc=${toolchain.cjcVersion}")
        add("sdk-sha=${toolchain.sdkSha256.orEmpty()}")
        add("sdk-package=${toolchain.sdkPackage.orEmpty()}")
        add("sdk-home=${toolchain.sdkHome.toAbsolutePath().normalize()}")
        add("platform=${System.getProperty("os.name")}/${System.getProperty("os.arch")}")
        add("language-version-argument=not-passed-to-cjc")
        val stableArguments = mutableListOf<String>()
        var argumentIndex = 0
        while (argumentIndex < arguments.size) {
            if (arguments[argumentIndex] in setOf("-p", "-o")) {
                argumentIndex += 2
            } else {
                stableArguments += arguments[argumentIndex++]
            }
        }
        stableArguments.forEach(::add)
        addTreeDigest(sourceRoot, digest)
        dependencyRoots.map { it.toAbsolutePath().normalize() }.sortedBy(Path::toString).forEach { root ->
            add("dependency-root=$root")
            addTreeDigest(root, digest)
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    private fun addTreeDigest(
        root: Path,
        digest: MessageDigest,
    ) {
        if (!Files.exists(root)) {
            digest.update("<missing:$root>".toByteArray(StandardCharsets.UTF_8))
            return
        }
        Files.walk(root).use { paths ->
            paths.filter { Files.isRegularFile(it) }.sorted().forEach { file ->
                digest.update(root.relativize(file).toString().toByteArray(StandardCharsets.UTF_8))
                digest.update(0.toByte())
                Files.newInputStream(file).use { input ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        digest.update(buffer, 0, read)
                    }
                }
                digest.update(0.toByte())
            }
        }
    }

    private fun writeCacheManifest(
        directory: Path,
        cacheKey: String,
    ) {
        val files =
            Files.walk(directory).use { paths ->
                paths
                    .filter { Files.isRegularFile(it) }
                    .filter { it.fileName.toString() != CACHE_MANIFEST }
                    .sorted()
                    .toList()
            }
        val manifest =
            buildString {
                appendLine("key=$cacheKey")
                files.forEach { file -> appendLine("${directory.relativize(file)}\t${sha256(file)}") }
            }
        Files.writeString(directory.resolve(CACHE_MANIFEST), manifest, StandardCharsets.UTF_8)
    }

    private fun isValidCache(
        directory: Path,
        cacheKey: String,
    ): Boolean {
        val manifestPath = directory.resolve(CACHE_MANIFEST)
        if (!Files.isRegularFile(manifestPath)) return false
        val lines = Files.readAllLines(manifestPath, StandardCharsets.UTF_8)
        if (lines.firstOrNull() != "key=$cacheKey") return false
        val entries =
            lines.drop(1).mapNotNull { line ->
                val separator = line.lastIndexOf('\t')
                if (separator <= 0) return@mapNotNull null
                line.substring(0, separator) to line.substring(separator + 1)
            }
        if (entries.none { it.first.endsWith(".cjo", ignoreCase = true) }) return false
        val expectedFiles = entries.mapTo(linkedSetOf()) { it.first }
        val actualFiles =
            Files.walk(directory).use { paths ->
                paths
                    .filter { Files.isRegularFile(it) && it.fileName.toString() != CACHE_MANIFEST }
                    .map { directory.relativize(it).toString() }
                    .toList()
                    .toSet()
            }
        if (actualFiles != expectedFiles) return false
        return entries.all { (relativePath, expectedHash) ->
            val file = directory.resolve(relativePath).normalize()
            file.startsWith(directory) && Files.isRegularFile(file) && sha256(file) == expectedHash
        }
    }

    private fun sha256(file: Path): String {
        val digest = MessageDigest.getInstance("SHA-256")
        Files.newInputStream(file).use { input ->
            val buffer = ByteArray(32 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    private fun deleteRecursively(path: Path) {
        if (!Files.exists(path)) return
        Files.walk(path).use { paths ->
            paths.sorted(Comparator.reverseOrder<Path>()).forEach { Files.deleteIfExists(it) }
        }
    }

    private const val CACHE_MANIFEST = ".cjc-cache-manifest"
}

/**
 * 将任意模块名转换为可用于临时目录名的安全片段。
 */
private fun String.sanitizeFileName(): String = replace(Regex("""[^A-Za-z0-9_.-]"""), "_")

/**
 * 判断当前测试进程是否运行在 Windows。
 */
private fun isWindows(): Boolean = System.getProperty("os.name").contains("Windows", ignoreCase = true)
