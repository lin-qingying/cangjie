package org.cangnova.cangjie.analysis.decompiler.stub.file

import com.intellij.testFramework.LightVirtualFile
import org.cangnova.cangjie.lang.declarations.CangJieBuiltInFileType
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.io.path.isRegularFile
import kotlin.io.path.readBytes

/**
 * 锁定 `.cjo` 头部读取能力：
 * - 能从 binary file 直接恢复 package 名；
 * - 不需要 project/service 容器。
 */
class CjoBinaryFileReaderTest {
    /**
     * 验证标准库 `std.core.cjo` 的 package 名可以仅通过二进制头部读取恢复。
     */
    @Test
    fun readPackageFqNameFromStdCoreBinary() {
        val stdCoreBinary = locateStdlibFixtureRoot().resolve("std").resolve("std.core.cjo")
        val virtualFile =
            object : LightVirtualFile(stdCoreBinary.fileName.toString(), CangJieBuiltInFileType, "") {
                private val content = stdCoreBinary.readBytes()

                override fun contentsToByteArray(): ByteArray = content

                override fun getInputStream() = ByteArrayInputStream(content)
            }

        val packageFqName = CjoBinaryFileReader.readPackageFqName(virtualFile)
        assertNotNull(packageFqName, "reader should extract package fqName from `.cjo`")
        assertEquals(FqName("std.core"), packageFqName)
        assertEquals(FqName("std.core"), CjoBinaryFileReader.readDecompiledPackageFqName(virtualFile))

        val headerFacts = CjoBinaryFileReader.readDecompiledHeaderFacts(virtualFile)
        assertNotNull(headerFacts, "reader should extract header facts from `.cjo`")
        assertEquals(FqName("std.core"), headerFacts!!.packageFqName)
        val summary = headerFacts.topLevelSummary
        assertNotNull(summary, "std.core.cjo should expose lightweight top-level summary")
        assertTrue(Name.identifier("Object") in summary!!.classLikeNames)
        assertTrue(Name.identifier("String") in summary.classLikeNames)
        assertTrue(Name.identifier("Option") in summary.classLikeNames)
        assertTrue(Name.identifier("println") in summary.callableNames)
        assertTrue(Name.identifier("Some") in summary.enumConstructorNames)
        assertTrue(Name.identifier("None") in summary.enumConstructorNames)
        assertTrue(summary.hasTopLevelExtends)
    }

    /**
     * 验证反编译包名轻量读取对非 `.cjo` 文件返回 null。
     */
    @Test
    fun readDecompiledPackageFqNameRejectsNonCjoFile() {
        val textFile = LightVirtualFile("main.cj", "package demo\n")
        assertEquals(null, CjoBinaryFileReader.readDecompiledPackageFqName(textFile))
    }

    /**
     * 定位仓库中作为 `.cjo` 读取测试输入的标准库 fixture 根目录。
     */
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

    /**
     * 从当前工作目录向上查找包含 `settings.gradle.kts` 的仓库根目录。
     */
    private fun locateRepositoryRoot(start: Path): Path =
        generateSequence(start) { current -> current.parent }
            .firstOrNull { candidate -> candidate.resolve("settings.gradle.kts").isRegularFile() }
            ?: error("Cannot locate repository root from $start")
}
