package org.cangnova.cangjie.analysis.decompiled

import com.intellij.openapi.project.Project
import com.intellij.testFramework.LightVirtualFile
import org.cangnova.cangjie.lang.declarations.CangJieBuiltInFileType
import org.cangnova.cangjie.name.FqName
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.lang.reflect.Proxy
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.path.isRegularFile
import kotlin.io.path.readBytes

/**
 * 锁定 [DecompiledBinaryIndexImpl] 的 `.cjo` 头部包名缓存契约：
 * - 文件元信息未变时重复调用 `readPackageFqName` 命中缓存，不再重复读取字节；
 * - 文件内容戳变化后缓存失效并重新读取最新包名。
 */
class DecompiledBinaryIndexImplTest {
    @Test
    fun readPackageFqNameCachesHeaderAndRefreshesOnContentChange() {
        val stdCoreBytes = locateStdlibFixtureRoot().resolve("std").resolve("std.core.cjo").readBytes()
        val stdBytes = locateStdlibFixtureRoot().resolve("std.cjo").readBytes()

        val readCount = AtomicInteger(0)
        var currentBytes = stdCoreBytes
        var currentStamp = 1L
        var currentTimeStamp = 100L

        val virtualFile =
            object : LightVirtualFile("std.core.cjo", CangJieBuiltInFileType, "") {
                override fun contentsToByteArray(): ByteArray {
                    readCount.incrementAndGet()
                    return currentBytes
                }

                override fun getInputStream() = ByteArrayInputStream(contentsToByteArray())

                override fun getModificationStamp(): Long = currentStamp

                override fun getTimeStamp(): Long = currentTimeStamp

                override fun getLength(): Long = currentBytes.size.toLong()
            }

        val index = DecompiledBinaryIndexImpl(minimalMockProject())
        try {
            assertEquals(FqName("std.core"), index.readPackageFqName(virtualFile))
            assertEquals(1, readCount.get(), "首次读取应访问一次二进制内容")

            assertEquals(FqName("std.core"), index.readPackageFqName(virtualFile))
            assertEquals(FqName("std.core"), index.readPackageFqName(virtualFile))
            assertEquals(1, readCount.get(), "未修改的 `.cjo` 应命中缓存，不能重复读字节")

            currentBytes = stdBytes
            currentStamp = 2L
            currentTimeStamp = 200L

            assertEquals(FqName("std"), index.readPackageFqName(virtualFile))
            assertEquals(2, readCount.get(), "内容戳变更后应重新读取 `.cjo` 头部")
        } finally {
            index.dispose()
        }
    }

    private fun minimalMockProject(): Project =
        Proxy.newProxyInstance(
            Project::class.java.classLoader,
            arrayOf(Project::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "isDisposed" -> false
                "getService" -> null
                "toString" -> "MinimalMockProject"
                "hashCode" -> 0
                "equals" -> false
                else -> null
            }
        } as Project

    private fun locateStdlibFixtureRoot(): Path {
        val repoRoot = locateRepositoryRoot(Paths.get("").toAbsolutePath().normalize())
        val fixtureRoot =
            repoRoot
                .resolve("cfir")
                .resolve("cfir-serialization")
                .resolve("testResources")
                .resolve("cjo-sdk")
                .resolve("windows_x86_64_cjnative")
        require(fixtureRoot.resolve("std.cjo").isRegularFile()) {
            "Cannot locate stdlib fixture root under $fixtureRoot"
        }
        return fixtureRoot
    }

    private fun locateRepositoryRoot(start: Path): Path {
        var current: Path? = start
        while (current != null) {
            if (current.resolve("settings.gradle.kts").isRegularFile()) return current
            current = current.parent
        }
        error("Cannot locate repository root from $start")
    }
}
