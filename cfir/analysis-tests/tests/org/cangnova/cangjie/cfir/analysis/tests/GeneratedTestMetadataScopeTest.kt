package org.cangnova.cangjie.cfir.analysis.tests

import org.cangnova.cangjie.test.TestMetadata
import org.cangnova.cangjie.test.util.CjTestUtil
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/** 方法覆盖只沿生成测试的真实目录域计算，存在同名系统目录也不能改变 metadata 身份。 */
class GeneratedTestMetadataScopeTest {
    @Test
    fun relativeAndAbsoluteRootsHaveTheSameCoverage() {
        val root = File("cfir/analysis-tests/testData/llt/var")
        val testClass = ExistingVar::class.java
        val relativeCoverage = collectCoveredRelativePaths(testClass, root)
        assertEquals(collectCoveredRelativePaths(testClass, root.canonicalFile), relativeCoverage)
        assertTrue("var.cj" in relativeCoverage)
    }

    @Test
    fun currentClassMetadataKeepsTheDeclaredDirectory(
        @TempDir temporary: Path,
    ) {
        val root = Files.createDirectory(temporary.resolve("var"))
        Files.createDirectory(root.resolve("nested"))
        Files.writeString(root.resolve("value.cj"), "main() {}")
        assertEquals(root.toFile().canonicalFile, currentClassTestDataDir(Var::class.java, root.toFile()))
        assertEquals(setOf("value.cj"), collectCoveredRelativePaths(Var::class.java, root.toFile()))
    }

    @Test
    fun nestedMetadataExtendsItsParentScope(
        @TempDir temporary: Path,
    ) {
        val root = Files.createDirectory(temporary.resolve("var"))
        val nested = Files.createDirectory(root.resolve("nested"))
        Files.writeString(root.resolve("value.cj"), "main() {}")
        Files.writeString(nested.resolve("nestedValue.cj"), "main() {}")
        assertEquals(
            setOf("value.cj", "nested/nestedValue.cj"),
            collectCoveredRelativePaths(Var::class.java, root.toFile()),
        )
        assertEquals(
            nested.toFile().canonicalFile,
            CjTestUtil.classTestDataDirectory(Var.Nested::class.java, root.toFile(), root.toFile(), isRootClass = false),
        )
    }

    @Test
    fun repeatedDirectoryNamesKeepTheNestedScope(
        @TempDir temporary: Path,
    ) {
        val root = Files.createDirectory(temporary.resolve("var"))
        val nested = Files.createDirectory(root.resolve("var"))
        assertEquals(
            nested.toFile().canonicalFile,
            CjTestUtil.classTestDataDirectory(Var::class.java, root.toFile(), root.toFile(), isRootClass = false),
        )
    }

    @Test
    fun metadataCannotEscapeTheDeclaredTree(
        @TempDir temporary: Path,
    ) {
        val root = Files.createDirectory(temporary.resolve("var"))
        Files.createDirectory(temporary.resolve("outside"))
        assertThrows(IllegalStateException::class.java) {
            CjTestUtil.classTestDataDirectory(Outside::class.java, root.toFile())
        }
    }

    @TestMetadata("var")
    private class Var {
        @TestMetadata("value.cj")
        fun value() = Unit

        @TestMetadata("nested")
        class Nested {
            @TestMetadata("nestedValue.cj")
            fun value() = Unit
        }
    }

    @TestMetadata("../outside")
    private class Outside

    @TestMetadata("var")
    private class ExistingVar {
        @TestMetadata("var.cj")
        fun value() = Unit
    }
}
