package org.cangnova.cangjie.cfir.serialization.cjd

import org.cangnova.cangjie.test.sdk.SdkToolchainIdentity
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.nio.file.Files

/** Verifies that SDK manifest capabilities agree with the installed package contents. */
class SdkComponentCapabilityTest {
    @Test
    @Tag("sdkRequired")
    @Tag("sdkCompatibility")
    @Tag("sdkSuite-cjo-binary")
    @org.cangnova.cangjie.test.sdk.SdkTestMetadata(
        suite = "cjo-binary",
        components = ["cjc", "stdlib"],
        sdkCompatibility = true,
    )
    fun sdkManifestMatchesSidecarPresence() {
        val sdk = SdkToolchainIdentity.resolve()
        val stdlib = sdk.requireComponent("stdlib")
        val sidecarsPresent =
            Files.walk(stdlib).use { files ->
                files.anyMatch { it.fileName.toString().endsWith(".cj.d") }
            }
        val sidecarsDeclared = "cjd-sidecars" in sdk.components

        assertEquals(
            sidecarsDeclared,
            sidecarsPresent,
            "SDK manifest and installed CJD sidecar files disagree for ${sdk.sdkVersion}",
        )
        if (!sidecarsDeclared) assertFalse(sidecarsPresent)
        if (sidecarsDeclared) assertTrue(sidecarsPresent)
    }
}
