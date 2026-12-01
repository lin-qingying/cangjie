package org.cangnova.cangjie.cfir.serialization.sdk

import org.cangnova.cangjie.test.sdk.NumericToolchainVersion
import org.cangnova.cangjie.test.sdk.SdkToolchainIdentity
import org.cangnova.cangjie.test.sdk.VersionedDiagnosticDocument
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFailsWith
import org.junit.jupiter.api.Test
import java.nio.file.Path

class VersionedDiagnosticMarkupTest {
    @Test
    fun `keeps diagnostics that disappear after a CJC threshold out of newer expectations`() {
        val document =
            VersionedDiagnosticDocument.parse(
                """
                // DIAGNOSTIC_VERSION_AXIS: CJC_VERSION
                func f() {
                    <!REMOVED@[1.1.0, *)!>old behavior<!>
                    <!STABLE!>stable behavior<!>
                    <!EXACT@=1.1.3!>one release behavior<!>
                }
                """.trimIndent(),
            )

        assertEquals(listOf("STABLE"), names(document, identity(cjc = "1.0.6")))
        assertEquals(listOf("REMOVED", "STABLE"), names(document, identity(cjc = "1.1.0")))
        assertEquals(listOf("EXACT", "REMOVED", "STABLE"), names(document, identity(cjc = "1.1.3")))
        assertEquals(listOf("REMOVED", "STABLE"), names(document, identity(cjc = "1.2.1")))
    }

    @Test
    fun `uses SDK release version for an SDK axis and upper bounds are exclusive`() {
        val document =
            VersionedDiagnosticDocument.parse(
                """
                // DIAGNOSTIC_VERSION_AXIS: SDK_VERSION
                <!OLD@[*, 1.1.3)!>old SDK layout<!>
                <!NEW@[1.1.3, *)!>new SDK layout<!>
                """.trimIndent(),
            )

        assertEquals(listOf("OLD"), names(document, identity(sdk = "1.1.0", cjc = "1.2.1")))
        assertEquals(listOf("NEW"), names(document, identity(sdk = "1.1.3", cjc = "1.0.0")))
    }

    @Test
    fun `rejects unknown axes invalid versions and reversed ranges`() {
        assertFailsWith<IllegalStateException> {
            VersionedDiagnosticDocument.parse("// DIAGNOSTIC_VERSION_AXIS: ABI\n<!D@>=1.1.0!>x<!>")
        }
        assertFailsWith<IllegalStateException> {
            VersionedDiagnosticDocument.parse(
                "// DIAGNOSTIC_VERSION_AXIS: CJC_VERSION\n<!D@[1.2.0, 1.1.0)!>x<!>",
            )
        }
        assertFailsWith<IllegalStateException> {
            VersionedDiagnosticDocument.parse(
                "// DIAGNOSTIC_VERSION_AXIS: CJC_VERSION\n<!D@>=v1.1!>x<!>",
            )
        }
    }

    private fun names(
        document: VersionedDiagnosticDocument,
        identity: SdkToolchainIdentity,
    ): List<String> = document.expectedDiagnostics(identity).map { it.name }.sorted()

    private fun identity(
        sdk: String = "1.2.1",
        cjc: String = "1.2.1",
    ) = SdkToolchainIdentity(
        sdkHome = Path.of("/sdk"),
        sdkVersion = NumericToolchainVersion.parse(sdk),
        cjcVersion = NumericToolchainVersion.parse(cjc),
        sdkSha256 = null,
        sdkPackage = null,
        components = emptySet(),
    )
}
