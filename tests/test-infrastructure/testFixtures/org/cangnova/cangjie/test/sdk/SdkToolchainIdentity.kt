package org.cangnova.cangjie.test.sdk

import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration

/** The SDK release and the compiler shipped inside that SDK are separate version axes. */
data class SdkToolchainIdentity(
    val sdkHome: Path,
    val sdkVersion: NumericToolchainVersion?,
    val cjcVersion: NumericToolchainVersion,
    val sdkSha256: String?,
    val sdkPackage: String?,
    val components: Set<String>,
) {
    val cjcExecutable: Path
        get() = sdkHome.resolve("bin").resolve(if (isWindows()) "cjc.exe" else "cjc")

    fun version(axis: DiagnosticVersionAxis): NumericToolchainVersion =
        when (axis) {
            DiagnosticVersionAxis.CJC_VERSION -> {
                cjcVersion
            }

            DiagnosticVersionAxis.SDK_VERSION -> {
                requireNotNull(sdkVersion) {
                    "SDK_VERSION diagnostics require CANGJIE_SDK_VERSION or -Dcangjie.sdk.version"
                }
            }
        }

    fun requireComponent(component: String): Path {
        check(component in components) {
            "SDK ${sdkVersion ?: "unknown"} does not declare required component '$component'. " +
                "Declared components: ${components.sorted()}"
        }
        val path =
            when (component) {
                "cjc" -> {
                    cjcExecutable
                }

                "stdlib" -> {
                    stdlibRoot()
                }

                "macro-server" -> {
                    sdkHome.resolve("tools/bin").resolve(if (isWindows()) "LSPMacroServer.exe" else "LSPMacroServer")
                }

                "macro-runtime" -> {
                    requireMacroRuntimeLibrary(sdkHome)
                }

                "cjd-sidecars" -> {
                    cjdSidecarRoot()
                }

                "cjpm" -> {
                    findCjpmExecutable(sdkHome)
                        ?: error("SDK descriptor declares 'cjpm' but no cjpm executable was found under $sdkHome")
                }

                else -> {
                    error("Unknown SDK component '$component'")
                }
            }
        val available =
            when (component) {
                "stdlib" -> {
                    Files.isDirectory(path) && Files.walk(path).use { files -> files.anyMatch { it.toString().endsWith(".cjo") } }
                }

                "cjd-sidecars" -> {
                    Files.isDirectory(path) &&
                        Files.walk(path).use { files -> files.anyMatch { it.toString().endsWith(".cj.d") } }
                }

                else -> {
                    Files.isRegularFile(path)
                }
            }
        check(available) { "SDK descriptor declares '$component' but expected path is missing or empty: $path" }
        return path
    }

    companion object {
        @Volatile
        private var resolvedIdentity: SdkToolchainIdentity? = null

        fun resolve(): SdkToolchainIdentity {
            resolvedIdentity?.let { return it }
            return synchronized(this) {
                resolvedIdentity ?: resolveUncached().also { resolvedIdentity = it }
            }
        }

        private fun resolveUncached(): SdkToolchainIdentity {
            val sdkHome =
                (System.getenv("CANGJIE_HOME") ?: System.getProperty("cangjie.home"))
                    ?.takeIf(String::isNotBlank)
                    ?.let(Path::of)
                    ?: error("SDK-backed tests require CANGJIE_HOME or -Dcangjie.home")
            require(Files.isDirectory(sdkHome)) { "CANGJIE_HOME is not a directory: $sdkHome" }

            val sdkVersionEnvironment = System.getenv("CANGJIE_SDK_VERSION")
            val sdkVersionProperty = System.getProperty("cangjie.sdk.version")
            val sdkVersionText = sdkVersionEnvironment ?: sdkVersionProperty
            val expectedCjcText =
                System.getenv("CANGJIE_CJC_VERSION")
                    ?: System.getProperty("cangjie.cjc.version")
            val actualCjcVersion = NumericToolchainVersion.extract(queryCjcVersion(sdkHome))
            val sdkEnvironmentVersion = sdkVersionEnvironment?.let(NumericToolchainVersion::parse)
            val sdkPropertyVersion = sdkVersionProperty?.let(NumericToolchainVersion::parse)
            check(sdkEnvironmentVersion == null || sdkPropertyVersion == null || sdkEnvironmentVersion == sdkPropertyVersion) {
                "SDK version identity mismatch: CANGJIE_SDK_VERSION=$sdkEnvironmentVersion, " +
                    "cangjie.sdk.version=$sdkPropertyVersion"
            }
            if (expectedCjcText != null) {
                val expectedCjcVersion = NumericToolchainVersion.extract(expectedCjcText)
                check(expectedCjcVersion == actualCjcVersion) {
                    "CANGJIE_CJC_VERSION mismatch: manifest expected $expectedCjcVersion, " +
                        "but ${sdkHome.resolve("bin").resolve(if (isWindows()) "cjc.exe" else "cjc")} reports $actualCjcVersion"
                }
            }

            val components =
                System
                    .getenv("CANGJIE_SDK_COMPONENTS")
                    ?.takeIf(String::isNotBlank)
                    ?.split(',', ' ', ';')
                    ?.filter(String::isNotBlank)
                    ?.toSet()
                    ?: detectComponents(sdkHome)
            val identity =
                SdkToolchainIdentity(
                    sdkHome = sdkHome,
                    sdkVersion = sdkVersionText?.let(NumericToolchainVersion::parse),
                    cjcVersion = actualCjcVersion,
                    sdkSha256 = System.getenv("CANGJIE_SDK_SHA256")?.takeIf(String::isNotBlank),
                    sdkPackage = System.getenv("CANGJIE_SDK_PACKAGE")?.takeIf(String::isNotBlank),
                    components = components,
                )
            components.forEach { identity.requireComponent(it) }
            System.err.println(
                "Cangjie SDK test toolchain: sdk=${identity.sdkVersion ?: "unknown"}, " +
                    "cjc=${identity.cjcVersion}, home=${identity.sdkHome}, " +
                    "package=${identity.sdkPackage ?: "unknown"}, " +
                    "sha256=${identity.sdkSha256 ?: "unknown"}, " +
                    "components=${identity.components.sorted().joinToString(",")}",
            )
            return identity
        }

        private fun detectComponents(sdkHome: Path): Set<String> =
            buildSet {
                if (Files.isRegularFile(sdkHome.resolve("bin").resolve(if (isWindows()) "cjc.exe" else "cjc"))) add("cjc")
                val modules = sdkHome.resolve("modules")
                if (Files.isDirectory(modules)) add("stdlib")
                val server = sdkHome.resolve("tools/bin").resolve(if (isWindows()) "LSPMacroServer.exe" else "LSPMacroServer")
                if (Files.isRegularFile(server)) add("macro-server")
                if (findMacroRuntimeLibrary(sdkHome) != null) add("macro-runtime")
                if (Files.isDirectory(modules) && Files.walk(modules).use { files -> files.anyMatch { it.toString().endsWith(".cj.d") } }) {
                    add("cjd-sidecars")
                }
                if (Files.isRegularFile(sdkHome.resolve("bin").resolve(if (isWindows()) "cjpm.exe" else "cjpm"))) add("cjpm")
            }

        private fun stdlibRoot(): Path =
            System
                .getenv("CANGJIE_STDLIB_ROOT")
                ?.takeIf(String::isNotBlank)
                ?.let(Path::of)
                ?: sdkHomeFromEnvironment().resolve("modules")

        private fun cjdSidecarRoot(): Path =
            System
                .getenv("CANGJIE_CJD_SDK_DIR")
                ?.takeIf(String::isNotBlank)
                ?.let(Path::of)
                ?: stdlibRoot()

        private fun findMacroRuntimeLibrary(sdkHome: Path): Path? {
            val runtimeRoot = sdkHome.resolve("runtime")
            if (!Files.isDirectory(runtimeRoot)) return null
            return Files.walk(runtimeRoot).use { paths ->
                paths
                    .filter { Files.isRegularFile(it) && it.fileName.toString() == "libcangjie-std-deriving.so" }
                    .findFirst()
                    .orElse(null)
            }
        }

        private fun requireMacroRuntimeLibrary(sdkHome: Path): Path =
            checkNotNull(findMacroRuntimeLibrary(sdkHome)) {
                "SDK descriptor declares 'macro-runtime' but no libcangjie-std-deriving.so was found " +
                    "under ${sdkHome.resolve("runtime")}"
            }

        private fun findCjpmExecutable(sdkHome: Path): Path? {
            val executableName = if (isWindows()) "cjpm.exe" else "cjpm"
            val knownLocations =
                listOf(
                    sdkHome.resolve("bin").resolve(executableName),
                    sdkHome.resolve("tools/bin").resolve(executableName),
                )
            knownLocations.firstOrNull { Files.isRegularFile(it) && (isWindows() || Files.isExecutable(it)) }?.let { return it }

            if (!Files.isDirectory(sdkHome)) return null
            return Files.walk(sdkHome).use { paths ->
                paths
                    .filter { it.fileName.toString() == executableName && Files.isRegularFile(it) }
                    .filter { isWindows() || Files.isExecutable(it) }
                    .findFirst()
                    .orElse(null)
            }
        }

        private fun sdkHomeFromEnvironment(): Path =
            (System.getenv("CANGJIE_HOME") ?: System.getProperty("cangjie.home"))
                ?.takeIf(String::isNotBlank)
                ?.let(Path::of)
                ?: error("CANGJIE_HOME is required to locate SDK components")

        private fun queryCjcVersion(sdkHome: Path): String {
            val executable = sdkHome.resolve("bin").resolve(if (isWindows()) "cjc.exe" else "cjc")
            require(Files.isRegularFile(executable)) { "CJC executable not found: $executable" }
            val result = SdkProcessRunner.run(listOf(executable.toString(), "--version"), Duration.ofSeconds(15))
            check(result.exitCode == 0) {
                "cjc --version failed (${result.exitCode}) for $executable:\n${result.output}"
            }
            return result.output
        }

        private fun isWindows(): Boolean = System.getProperty("os.name").contains("Windows", ignoreCase = true)
    }
}
