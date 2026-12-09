package org.cangnova.cangjie.llvm.jni

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.nio.file.Files
import kotlin.io.path.createFile
import kotlin.io.path.writeText

/**
 * 原生库加载器测试。
 */
class NativeLibraryLoaderTest {
    /**
     * 验证显式系统属性路径拥有最高加载优先级。
     */
    @Test
    fun `loads from system property path with highest priority`() {
        val calls = mutableListOf<String>()
        val nativeFile = Files.createTempDirectory("loader-test").resolve("libcangjie_llvm_jni.so")
        nativeFile.createFile()
        withSystemProperty("cangjie.llvm.native.library.path", nativeFile.toString()) {
            val loader =
                NativeLibraryLoader(
                    loadAbsolute = {
                        calls += "abs:$it"
                    },
                    loadByName = {
                        calls += "name:$it"
                    },
                    resourceOpener = { null },
                    tempDirProvider = { Files.createTempDirectory("loader-test") },
                )
            val result = loader.load()
            assertTrue(result.loaded, result.diagnostics)
            assertNotNull(calls.firstOrNull())
        }
    }

    /**
     * 验证没有显式路径时可以从 classpath 资源解压并加载原生库。
     */
    @Test
    fun `loads from classpath resource when property is missing`() {
        val calls = mutableListOf<String>()
        withSystemProperty("cangjie.llvm.native.library.path", null) {
            val loader =
                NativeLibraryLoader(
                    loadAbsolute = { calls += "abs:$it" },
                    loadByName = { calls += "name:$it" },
                    resourceOpener = { path ->
                        if (path.endsWith(libraryFileName(PlatformDetector.detect()))) {
                            ByteArrayInputStream(byteArrayOf(1, 2, 3))
                        } else {
                            null
                        }
                    },
                    tempDirProvider = { Files.createTempDirectory("loader-test") },
                    configurationReader = { NativeLibraryConfiguration(null, null) },
                )
            val result = loader.load()
            assertTrue(result.loaded, result.diagnostics)
            assertTrue(calls.any { it.startsWith("abs:") })
            assertFalse(calls.any { it.startsWith("name:") })
        }
    }

    /**
     * 验证 native home 目录加载时会按 deps.order 预加载依赖。
     */
    @Test
    fun `loads from native home and preloads deps order`() {
        val calls = mutableListOf<String>()
        withSystemProperty("cangjie.llvm.native.library.path", null) {
            val home = Files.createTempDirectory("loader-home")
            val platform = PlatformDetector.detect()
            val platformDir = home.resolve("native").resolve(platform).also { Files.createDirectories(it) }
            val mainFile = libraryFileName(platform)
            platformDir.resolve(mainFile).createFile()
            platformDir.resolve("dep-b.dll").createFile()
            platformDir.resolve("dep-a.dll").createFile()
            platformDir.resolve("deps.order").writeText("dep-b.dll\ndep-a.dll\n")

            withSystemProperty("cangjie.native.home", home.toString()) {
                val loader =
                    NativeLibraryLoader(
                        loadAbsolute = { calls += it },
                        loadByName = { calls += "name:$it" },
                        resourceOpener = { null },
                        tempDirProvider = { Files.createTempDirectory("loader-test") },
                    )
                val result = loader.load()
                assertTrue(result.loaded, result.diagnostics)
                assertTrue(calls[0].endsWith("dep-b.dll"))
                assertTrue(calls[1].endsWith("dep-a.dll"))
                assertTrue(calls.last().endsWith(mainFile))
            }
        }
    }

    /**
     * 未配置文件且无打包资源时，系统库名加载失败应保留所选来源的诊断。
     */
    @Test
    fun `reports failure of the selected system library source`() {
        withSystemProperty("cangjie.llvm.native.library.path", null) {
            val loader =
                NativeLibraryLoader(
                    loadAbsolute = { throw UnsatisfiedLinkError("abs failed") },
                    loadByName = { throw UnsatisfiedLinkError("name failed") },
                    resourceOpener = { null },
                    tempDirProvider = { Files.createTempDirectory("loader-test") },
                    configurationReader = { NativeLibraryConfiguration(null, null) },
                )
            val result = loader.load()
            assertFalse(result.loaded)
            assertTrue(result.diagnostics.contains("classpath resource not found"))
            assertTrue(result.diagnostics.contains("system library path"))
            assertTrue(result.diagnostics.contains("name failed"))
        }
    }

    @Test
    fun `explicit library ignores unrelated native libraries in its directory`() {
        val directory = Files.createTempDirectory("loader-peer")
        val main = directory.resolve("selected-jni.so").createFile()
        directory.resolve("another-version-jni.so").createFile()
        directory.resolve("unrelated.dll").createFile()
        val calls = mutableListOf<String>()
        val loader =
            NativeLibraryLoader(
                loadAbsolute = { calls += it },
                loadByName = { error("explicit source must not load a system alternative") },
                resourceOpener = { error("explicit source must not read a packaged alternative") },
                tempDirProvider = { error("explicit source must not extract resources") },
                configurationReader = { NativeLibraryConfiguration(main.toString(), null) },
            )
        val result = loader.load()
        assertTrue(result.loaded, result.diagnostics)
        assertEquals(listOf(main.toString()), calls)
    }

    @Test
    fun `failed explicit source cannot switch to a valid home or resource`() {
        val directory = Files.createTempDirectory("loader-selected")
        val main = directory.resolve("selected-jni.so").createFile()
        directory.resolve(libraryFileName(PlatformDetector.detect())).createFile()
        val calls = mutableListOf<String>()
        val loader =
            NativeLibraryLoader(
                loadAbsolute = {
                    calls += it
                    throw UnsatisfiedLinkError("selected ABI is unavailable")
                },
                loadByName = { error("failed explicit source must not switch sources") },
                resourceOpener = { error("failed explicit source must not read resources") },
                tempDirProvider = { error("failed explicit source must not extract resources") },
                configurationReader = { NativeLibraryConfiguration(main.toString(), directory.toString()) },
            )
        val result = loader.load()
        assertFalse(result.loaded)
        assertTrue(result.cause is UnsatisfiedLinkError)
        assertEquals(listOf(main.toString()), calls)
    }

    @Test
    fun `dependency manifest is checked completely before loading any library`() {
        val directory = Files.createTempDirectory("loader-manifest")
        val main = directory.resolve("selected-jni.so").createFile()
        directory.resolve("present.so").createFile()
        directory.resolve("deps.order").writeText("present.so\nmissing.so\n")
        val calls = mutableListOf<String>()
        val loader =
            NativeLibraryLoader(
                loadAbsolute = { calls += it },
                loadByName = { error("invalid manifest must not switch sources") },
                resourceOpener = { error("invalid manifest must not read resources") },
                tempDirProvider = { error("invalid manifest must not extract resources") },
                configurationReader = { NativeLibraryConfiguration(main.toString(), null) },
            )
        val result = loader.load()
        assertFalse(result.loaded)
        assertTrue(result.diagnostics.contains("missing.so"), result.diagnostics)
        assertTrue(calls.isEmpty())
    }

    @Test
    fun `dependency failure is not retried and cannot load the main library`() {
        val directory = Files.createTempDirectory("loader-dependency-failure")
        val main = directory.resolve("selected-jni.so").createFile()
        directory.resolve("first.so").createFile()
        directory.resolve("second.so").createFile()
        directory.resolve("deps.order").writeText("first.so\nsecond.so\n")
        val calls = mutableListOf<String>()
        val loader =
            NativeLibraryLoader(
                loadAbsolute = {
                    calls += it
                    throw UnsatisfiedLinkError("dependency ABI mismatch")
                },
                loadByName = { error("dependency failure must not switch sources") },
                resourceOpener = { null },
                tempDirProvider = { error("dependency failure must not extract resources") },
                configurationReader = { NativeLibraryConfiguration(main.toString(), null) },
            )
        val result = loader.load()
        assertFalse(result.loaded)
        assertEquals(listOf(directory.resolve("first.so").toString()), calls)
    }

    @Test
    fun `manifest rejects escaped duplicated and self dependency filenames`() {
        val directory = Files.createTempDirectory("loader-invalid-manifest")
        val main = directory.resolve("selected-jni.so").createFile()
        val calls = mutableListOf<String>()
        for (manifest in listOf("../escape.so\n", "/absolute.so\n", "selected-jni.so\n", "first.so\nfirst.so\n")) {
            directory.resolve("deps.order").writeText(manifest)
            val loader =
                NativeLibraryLoader(
                    loadAbsolute = { calls += it },
                    loadByName = { error("invalid manifest must not switch sources") },
                    resourceOpener = { null },
                    tempDirProvider = { error("invalid manifest must not extract resources") },
                    configurationReader = { NativeLibraryConfiguration(main.toString(), null) },
                )
            val result = loader.load()
            assertFalse(result.loaded, manifest)
            assertTrue(calls.isEmpty(), manifest)
        }
    }

    @Test
    fun `packaged dependencies are extracted and loaded only in declared order`() {
        val directory = Files.createTempDirectory("loader-packaged")
        directory.resolve("unrelated.so").createFile()
        val mainName = libraryFileName(PlatformDetector.detect())
        val calls = mutableListOf<String>()
        val loader =
            NativeLibraryLoader(
                loadAbsolute = {
                    calls +=
                        java.nio.file.Path
                            .of(it)
                            .fileName
                            .toString()
                },
                loadByName = { error("packaged source must not switch to system lookup") },
                resourceOpener = { path ->
                    when {
                        path.endsWith(mainName) -> ByteArrayInputStream(byteArrayOf(1))
                        path.endsWith("deps.order") -> ByteArrayInputStream("first.so\nsecond.so\n".encodeToByteArray())
                        path.endsWith("first.so") || path.endsWith("second.so") -> ByteArrayInputStream(byteArrayOf(2))
                        else -> null
                    }
                },
                tempDirProvider = { directory },
                configurationReader = { NativeLibraryConfiguration(null, null) },
            )
        val result = loader.load()
        assertTrue(result.loaded, result.diagnostics)
        assertEquals(listOf("first.so", "second.so", mainName), calls)
    }

    @Test
    fun `corrupt packaged native library cannot fall through to system lookup`() {
        val mainName = libraryFileName(PlatformDetector.detect())
        val loader =
            NativeLibraryLoader(
                loadAbsolute = { throw UnsatisfiedLinkError("corrupt packaged library") },
                loadByName = { error("corrupt packaged source must not switch sources") },
                resourceOpener = { path -> if (path.endsWith(mainName)) ByteArrayInputStream(byteArrayOf(1)) else null },
                tempDirProvider = { Files.createTempDirectory("loader-corrupt") },
                configurationReader = { NativeLibraryConfiguration(null, null) },
            )
        val result = loader.load()
        assertFalse(result.loaded)
        assertTrue(result.diagnostics.contains("corrupt packaged library"), result.diagnostics)
    }

    /**
     * 根据平台标识生成当前测试期望的主库文件名。
     */
    private fun libraryFileName(platformId: String): String =
        when {
            platformId.startsWith("windows-") -> "cangjie_llvm_jni.dll"
            platformId.startsWith("macos-") -> "libcangjie_llvm_jni.dylib"
            else -> "libcangjie_llvm_jni.so"
        }
}

/**
 * 临时覆盖系统属性的测试辅助函数。
 */
private inline fun withSystemProperty(
    key: String,
    value: String?,
    block: () -> Unit,
) {
    val previous = System.getProperty(key)
    if (value == null) {
        System.clearProperty(key)
    } else {
        System.setProperty(key, value)
    }
    try {
        block()
    } finally {
        if (previous == null) {
            System.clearProperty(key)
        } else {
            System.setProperty(key, previous)
        }
    }
}
