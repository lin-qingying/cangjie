import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 验证版本轴和发布边界的失败行为，防止未来新增平台时静默混包。 */
class IdeReleaseContractTest {
    @get:Rule val temporary = TemporaryFolder()
    private val identity = mapOf("schemaVersion" to "1", "platform" to "262", "sdk" to "262.13339.17", "buildId" to "run.123")

    private fun jar(
        id: String,
        metadata: Map<String, String> = identity,
        classBytes: String = "same",
    ): File {
        val file = temporary.newFile("$id-${temporary.root.listFiles()!!.size}.jar")
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("${IdeReleaseContract.METADATA_ROOT}/$id.properties"))
            zip.write((metadata + ("artifactId" to id)).entries.joinToString("\n") { "${it.key}=${it.value}" }.toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("org/cangnova/Shared.class"))
            zip.write(classBytes.toByteArray())
            zip.closeEntry()
        }
        return file
    }

    @Test fun completeSameSourceSetProducesDigests() {
        val files = mapOf("a" to jar("a"), "b" to jar("b"))
        val contract = IdeReleaseContract.verify(files, setOf("a", "b"), identity)
        assertEquals("a,b", contract["artifacts"])
        assertEquals(IdeReleaseContract.sha256(files.getValue("a").readBytes()), contract["artifact.a.sha256"])
    }

    @Test fun missingArtifactFails() {
        assertThrows(IllegalArgumentException::class.java) {
            IdeReleaseContract.verify(mapOf("a" to jar("a")), setOf("a", "b"), identity)
        }
    }

    @Test fun otherPlatformFails() {
        assertThrows(IllegalArgumentException::class.java) {
            IdeReleaseContract.verify(mapOf("a" to jar("a", identity + ("platform" to "261"))), setOf("a"), identity)
        }
    }

    @Test fun mixedBuildFails() {
        assertThrows(IllegalArgumentException::class.java) {
            IdeReleaseContract.verify(mapOf("a" to jar("a", identity + ("buildId" to "run.122"))), setOf("a"), identity)
        }
    }

    @Test fun differentDuplicateClassFails() {
        assertThrows(IllegalArgumentException::class.java) {
            IdeReleaseContract.verify(mapOf("a" to jar("a"), "b" to jar("b", classBytes = "other")), setOf("a", "b"), identity)
        }
    }

    @Test fun platformVersionsCannotCollide() {
        val profile = IntellijPlatformBuild("261", "261.27258.48", "261.27258.48", "261.*", "2.4.21", "2.3.20-RC2", "2.3", "2.3", 21, 21)
        assertNotEquals(profile.artifactVersion("1.1.1"), profile.copy(branch = "262").artifactVersion("1.1.1"))
        assertThrows(IllegalArgumentException::class.java) { profile.artifactVersion("dev-SNAPSHOT") }
        assertThrows(IllegalArgumentException::class.java) { profile.artifactVersion("1.1.1-ij261") }
    }
}
