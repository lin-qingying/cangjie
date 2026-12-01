package org.cangnova.cangjie.llvm.jni

import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.name
import kotlin.io.path.outputStream
import kotlin.io.path.readLines

/** 原生库加载结果，保留选定来源的失败原因。 */
internal data class NativeLoadResult(
    val loaded: Boolean,
    val diagnostics: String,
    val cause: Throwable? = null,
)

/** 加载开始时冻结配置，避免依赖加载过程中重新读取不同的主库来源。 */
internal data class NativeLibraryConfiguration(
    val libraryPath: String?,
    val nativeHome: String?,
)

/**
 * LLVM JNI 加载器。
 *
 * 显式文件和 native home 是权威配置；失败后不能加载其他来源。
 * 未配置时选择打包资源或系统库名。依赖仅由 deps.order 声明，
 * 不扫描目录，不把同目录中的其他 JNI/LLVM 版本加载进当前进程。
 */
internal class NativeLibraryLoader(
    private val loadAbsolute: (String) -> Unit,
    private val loadByName: (String) -> Unit,
    private val resourceOpener: (String) -> InputStream?,
    private val tempDirProvider: () -> Path,
    private val configurationReader: () -> NativeLibraryConfiguration = {
        NativeLibraryConfiguration(
            System.getProperty(PROPERTY_NATIVE_LIBRARY_PATH),
            System.getProperty(PROPERTY_NATIVE_HOME) ?: System.getenv(ENV_NATIVE_HOME),
        )
    },
) {
    fun load(): NativeLoadResult {
        val platformId =
            try {
                PlatformDetector.detect()
            } catch (error: Exception) {
                return NativeLoadResult(false, "platform detection failed: ${error.message}", error)
            }
        val fileName = libraryFileName(platformId)
        val configuration =
            try {
                configurationReader()
            } catch (error: Exception) {
                return NativeLoadResult(false, "native configuration lookup failed: ${error.message}", error)
            }
        val propertyPath = configuration.libraryPath
        if (propertyPath != null) {
            return attempt("system property: $propertyPath") {
                require(propertyPath.isNotBlank()) { "empty explicit native library path" }
                loadFile(Paths.get(propertyPath).toAbsolutePath())
            }
        }
        val configuredHome = configuration.nativeHome
        if (configuredHome != null) {
            return attempt("native home: $configuredHome") {
                require(configuredHome.isNotBlank()) { "empty explicit native home" }
                loadFile(resolveNativeHome(configuredHome, platformId).resolve(fileName))
            }
        }

        val prefix = "/native/$platformId/"
        val resourcePath = prefix + fileName
        val mainResource =
            try {
                resourceOpener(resourcePath)
            } catch (error: Exception) {
                return NativeLoadResult(false, "classpath resource lookup failed: $resourcePath (${error.message})", error)
            }
        if (mainResource != null) {
            return attempt("classpath resource: $resourcePath") {
                mainResource.use { stream -> loadResource(prefix, fileName, stream) }
            }
        }

        return attempt("system library path; classpath resource not found: $resourcePath") {
            loadByName("cangjie_llvm_jni")
        }
    }

    /** 每个选定来源只尝试一次，链接失败不能触发其他来源或依赖顺序重试。 */
    private inline fun attempt(
        source: String,
        action: () -> Unit,
    ): NativeLoadResult =
        try {
            action()
            NativeLoadResult(true, "loaded from $source")
        } catch (error: LinkageError) {
            NativeLoadResult(false, "native library load failed from $source (${error.message})", error)
        } catch (error: Exception) {
            NativeLoadResult(false, "native library load failed from $source (${error.message})", error)
        }

    private fun resolveNativeHome(
        home: String,
        platformId: String,
    ): Path {
        val root = Paths.get(home).toAbsolutePath()
        if (root.name == platformId) return root
        val platformPath = root.resolve("native").resolve(platformId)
        return if (platformPath.isDirectory()) platformPath else root
    }

    private fun loadFile(mainLibrary: Path) {
        require(mainLibrary.isRegularFile()) { "selected native library is missing: $mainLibrary" }
        val directory = requireNotNull(mainLibrary.parent)
        val manifest = directory.resolve(DEPS_ORDER_FILE)
        val dependencies =
            if (manifest.isRegularFile()) {
                readDependencyNames(manifest.readLines(Charsets.UTF_8), mainLibrary.fileName.toString())
            } else {
                emptyList()
            }
        preloadDeclaredDependencies(directory, dependencies)
        loadAbsolute(mainLibrary.toString())
    }

    /** 打包资源按同一依赖清单解压，所有资源齐备之后才开始加载。 */
    private fun loadResource(
        prefix: String,
        fileName: String,
        mainResource: InputStream,
    ) {
        val directory = tempDirProvider().toAbsolutePath()
        Files.createDirectories(directory)
        val mainLibrary = directory.resolve(fileName)
        mainLibrary.outputStream().use { output -> mainResource.copyTo(output) }
        val dependencies =
            resourceOpener(prefix + DEPS_ORDER_FILE)
                ?.use {
                    readDependencyNames(it.bufferedReader(Charsets.UTF_8).readLines(), fileName)
                }.orEmpty()
        for (name in dependencies) {
            val stream =
                resourceOpener(prefix + name)
                    ?: throw IllegalArgumentException("declared native dependency resource is missing: $prefix$name")
            stream.use { input ->
                directory.resolve(name).outputStream().use { output -> input.copyTo(output) }
            }
        }
        preloadDeclaredDependencies(directory, dependencies)
        loadAbsolute(mainLibrary.toString())
    }

    private fun readDependencyNames(
        lines: List<String>,
        mainFileName: String,
    ): List<String> {
        val names = lines.map(String::trim).filter { it.isNotEmpty() && !it.startsWith("#") }
        require(names.distinct().size == names.size) { "duplicate native dependency in deps.order" }
        for (name in names) {
            val path = Paths.get(name)
            require(
                !path.isAbsolute && path.nameCount == 1 && name != "." && name != ".." &&
                    path.fileName.toString() == name && name != mainFileName,
            ) { "native dependencies must be distinct relative filenames: $name" }
        }
        return names
    }

    private fun preloadDeclaredDependencies(
        directory: Path,
        names: List<String>,
    ) {
        val dependencies = names.map(directory::resolve)
        require(dependencies.all { it.isRegularFile() }) {
            "declared native dependencies are missing: ${dependencies.filterNot { it.isRegularFile() }}"
        }
        dependencies.forEach { loadAbsolute(it.toAbsolutePath().toString()) }
    }

    private fun libraryFileName(platformId: String): String =
        when {
            platformId.startsWith("windows-") -> "cangjie_llvm_jni.dll"
            platformId.startsWith("macos-") -> "libcangjie_llvm_jni.dylib"
            else -> "libcangjie_llvm_jni.so"
        }

    companion object {
        fun default(): NativeLibraryLoader =
            NativeLibraryLoader(
                loadAbsolute = System::load,
                loadByName = System::loadLibrary,
                resourceOpener = { NativeLibraryLoader::class.java.getResourceAsStream(it) },
                tempDirProvider = { Files.createTempDirectory("cangjie-llvm-jni") },
            )

        private const val PROPERTY_NATIVE_LIBRARY_PATH = "cangjie.llvm.native.library.path"
        private const val PROPERTY_NATIVE_HOME = "cangjie.native.home"
        private const val ENV_NATIVE_HOME = "CANGJIE_NATIVE_HOME"
        private const val DEPS_ORDER_FILE = "deps.order"
    }
}
