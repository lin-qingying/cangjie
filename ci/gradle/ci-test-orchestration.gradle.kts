import org.cangnova.gradle.RequireTestResultsTask
import org.cangnova.gradle.VerifyCiTestGroups
import org.gradle.api.GradleException
import org.gradle.api.tasks.Exec
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.junitplatform.JUnitPlatformOptions

val ciTestProjectGroups =
    linkedMapOf(
        "ciFrontendSyntaxTest" to "frontend-syntax",
        "ciFrontendAnalysisApiTest" to "frontend-analysis-api",
        "ciFrontendCfirTest" to "frontend-cfir",
        "ciFrontendCfirAnalysisTest" to "frontend-cfir-analysis",
        "ciFrontendSupportTest" to "frontend-support",
        "ciBackendIrTest" to "backend-ir",
        "ciBackendCodegenTest" to "backend-codegen",
        "ciBackendNativeTest" to "backend-native",
        "ciMiddlewareTest" to "middleware",
    )

fun ciTestDomain(projectPath: String): String =
    when {
        projectPath == ":llvm-interop" || projectPath.startsWith(":llvm-interop:") -> "backend-native"

        projectPath == ":chir" || projectPath.startsWith(":chir:") -> "backend-ir"

        // CLI 端到端测试会实际写出 LLVM bitcode，必须使用与 codegen 相同的 JNI 构建产物。
        projectPath == ":compiler:cli" -> "backend-codegen"

        listOf(":compiler:codegen", ":compiler:jvm-codegen", ":compiler:wasm")
            .any { projectPath == it || projectPath.startsWith("$it:") } -> "backend-codegen"

        listOf(":lsp", ":macro", ":compiler:plugin", ":gradle-queue-cli")
            .any { projectPath == it || projectPath.startsWith("$it:") } -> "middleware"

        projectPath == ":analysis" || projectPath.startsWith(":analysis:") -> "frontend-analysis-api"

        projectPath == ":cfir:analysis-tests" -> "frontend-cfir-analysis"

        listOf(":cfir", ":resolution.common")
            .any { projectPath == it || projectPath.startsWith("$it:") } -> "frontend-cfir"

        listOf(":psi", ":compiler:frontend", ":compiler:frontend-arguments-generator", ":compiler:arguments")
            .any { projectPath == it || projectPath.startsWith("$it:") } -> "frontend-syntax"

        else -> "frontend-support"
    }

ciTestProjectGroups.forEach { (taskName, domain) ->
    tasks.register(taskName) {
        group = "verification"
        description = "Run the $domain test group."
        dependsOn("verifyCiTestGroups")
        subprojects
            .filter { project -> ciTestDomain(project.path) == domain }
            .forEach { selectedProject ->
                dependsOn(selectedProject.tasks.matching { it.name == "test" })
            }
    }
}

tasks.register("ciFrontendAnalysisTest") {
    group = "verification"
    description = "Run all frontend analysis and CFIR test groups."
    dependsOn("ciFrontendAnalysisApiTest", "ciFrontendCfirTest", "ciFrontendCfirAnalysisTest")
}

val verifyCiTestGroups =
    tasks.register<VerifyCiTestGroups>("verifyCiTestGroups") {
        group = "verification"
        description = "Fail when a test-enabled Gradle project has no CI domain assignment."
    }
gradle.projectsEvaluated {
    verifyCiTestGroups.configure {
        projectDomains.set(subprojects.associate { project -> project.path to ciTestDomain(project.path) })
        testProjectPaths.set(subprojects.filter { it.tasks.findByName("test") != null }.map { it.path })
        knownDomains.set(ciTestProjectGroups.values.toSet())
    }
}

val matrixScript = rootProject.file("ci/scripts/resolve_sdk_test_matrix.py")
tasks.register<Exec>("resolveSdkTestMatrix") {
    group = "verification"
    description = "Resolve the supported SDK matrix from test metadata without installing an SDK or running tests."
    inputs.file(matrixScript)
    inputs.file(rootProject.file("ci/sdk-supported-versions.json"))
    inputs.file(rootProject.file("ci/sdk-test-suites.yml"))
    inputs.files(fileTree(rootDir) { include("**/testData/**/*.cj") })
    inputs.files(fileTree(rootDir) { include("**/test/**/*.kt", "**/tests/**/*.kt") })
    commandLine(
        "python3",
        matrixScript.absolutePath,
        "--profile",
        providers.gradleProperty("sdkProfile").orElse("pr").get(),
        "--workflow",
        providers.gradleProperty("sdkWorkflow").orElse("main").get(),
    )
    providers.gradleProperty("sdkSuiteId").orNull?.let { args("--suite", it) }
    providers.gradleProperty("realProjectId").orNull?.let { args("--project-id", it) }
    providers.gradleProperty("githubOutput").orNull?.let { args("--github-output", it) }
    providers.gradleProperty("matrixOutputKey").orNull?.let { args("--output-key", it) }
}

tasks.register<Exec>("resolvePinnedSdkMatrix") {
    group = "verification"
    description = "Resolve fixed-version SDK regressions from pinned manifest entries."
    inputs.file(matrixScript)
    inputs.file(rootProject.file("ci/sdk-supported-versions.json"))
    inputs.file(rootProject.file("ci/sdk-test-suites.yml"))
    inputs.files(fileTree(rootDir) { include("**/test/**/*.kt", "**/tests/**/*.kt") })
    commandLine("python3", matrixScript.absolutePath, "--pinned")
    providers.gradleProperty("pinnedSdkVersion").orNull?.let { args("--pinned-version", it) }
    providers.gradleProperty("githubOutput").orNull?.let { args("--github-output", it) }
    providers.gradleProperty("matrixOutputKey").orNull?.let { args("--output-key", it) }
}

tasks.register<Exec>("resolveSdkRequiredMatrix") {
    group = "verification"
    description = "Resolve SDK-required tests that run once on the newest capable supported SDK."
    inputs.file(matrixScript)
    inputs.file(rootProject.file("ci/sdk-supported-versions.json"))
    inputs.file(rootProject.file("ci/sdk-test-suites.yml"))
    inputs.files(fileTree(rootDir) { include("**/testData/**/*.cj", "**/test/**/*.kt", "**/tests/**/*.kt") })
    commandLine("python3", matrixScript.absolutePath, "--sdk-required")
    providers.gradleProperty("githubOutput").orNull?.let { args("--github-output", it) }
    providers.gradleProperty("matrixOutputKey").orNull?.let { args("--output-key", it) }
}

val sdkInventoryTask =
    tasks.register<Exec>("sdkTestInventory") {
        group = "verification"
        description = "Validate and write the SDK fixture/direct-test inventory."
        inputs.file(matrixScript)
        inputs.file(rootProject.file("ci/sdk-supported-versions.json"))
        inputs.file(rootProject.file("ci/sdk-test-suites.yml"))
        inputs.files(fileTree(rootDir) { include("**/testData/**/*.cj", "**/test/**/*.kt", "**/tests/**/*.kt") })
        commandLine("python3", matrixScript.absolutePath, "--inventory", "--require-test-ids")
    }
subprojects.forEach { candidateProject ->
    sdkInventoryTask.configure {
        dependsOn(
            candidateProject.tasks.matching { task ->
                task.name.startsWith("generate") && task.name.endsWith("Tests")
            },
        )
    }
}

val ciTestProfile = providers.gradleProperty("ciTestProfile")
val sdkSuiteId = providers.gradleProperty("sdkSuiteId")
val sdkProjects = providers.gradleProperty("sdkProjects")
val pinnedSdkVersion = providers.gradleProperty("pinnedSdkVersion")
val realProjectId = providers.gradleProperty("realProjectId")

gradle.projectsEvaluated {
    val profile = ciTestProfile.orNull
    val llvmJniLibrary = providers.environmentVariable("CANGJIE_LLVM_JNI_LIBRARY_PATH").orNull?.takeIf { it.isNotBlank() }
    allprojects.forEach { targetProject ->
        // 统一向后端测试 JVM 传递显式选择的动态库，涵盖独立的 parityCheck 和 CLI 调用。
        if (llvmJniLibrary != null && ciTestDomain(targetProject.path) in setOf("backend-ir", "backend-codegen")) {
            targetProject.tasks.withType<Test>().configureEach {
                systemProperty("cangjie.llvm.native.library.path", llvmJniLibrary)
            }
        }
        targetProject.tasks.withType<Test>().configureEach {
            if (options !is JUnitPlatformOptions) return@configureEach
            when (profile) {
                "ordinary" -> {
                    useJUnitPlatform { excludeTags("sdkRequired", "realProject") }
                }

                "sdkCompatibility" -> {
                    val suite =
                        sdkSuiteId.orNull
                            ?: throw GradleException("-PsdkSuiteId is required for the sdkCompatibilityTest profile")
                    useJUnitPlatform { includeTags("sdkSuite-$suite & sdkCompatibility") }
                }

                "sdkRequired" -> {
                    val suite =
                        sdkSuiteId.orNull
                            ?: throw GradleException("-PsdkSuiteId is required for the sdkRequiredTest profile")
                    useJUnitPlatform {
                        includeTags("sdkSuite-$suite & sdkRequired & !sdkCompatibility & !sdkPinned & !realProject")
                    }
                }

                "pinnedSdk" -> {
                    val version =
                        pinnedSdkVersion.orNull
                            ?: throw GradleException("-PpinnedSdkVersion is required for the pinnedSdkTest profile")
                    useJUnitPlatform { includeTags("sdkPinned-${version.replace('.', '_')} & sdkPinned") }
                }

                "realProject" -> {
                    useJUnitPlatform { includeTags("sdkSuite-real-project") }
                }
            }
            if (profile != null) outputs.upToDateWhen { false }
            providers.gradleProperty("cangjie.sdk.version").orNull?.let { systemProperty("cangjie.sdk.version", it) }
            realProjectId.orNull?.let { systemProperty("realProject.filter", it) }
        }
    }
}

val sdkCompatibilityProjectPaths =
    sdkProjects.orNull
        ?.split(',')
        ?.filter(String::isNotBlank)
        .orEmpty()
val sdkCompatibilityProjects =
    sdkCompatibilityProjectPaths.map { projectPath ->
        findProject(projectPath)
            ?: throw GradleException("SDK test inventory references unknown Gradle project '$projectPath'")
    }
tasks.register<RequireTestResultsTask>("sdkCompatibilityTest") {
    group = "verification"
    description = "Run exactly one registered SDK compatibility suite."
    sdkCompatibilityProjects.forEach { targetProject ->
        dependsOn(targetProject.tasks.matching { it.name == "test" })
        testResultDirectories.from(targetProject.layout.buildDirectory.dir("test-results/test"))
    }
    suiteDescription.set("SDK compatibility suite '${sdkSuiteId.orNull}'")
}

val pinnedSdkProjectPaths =
    sdkProjects.orNull
        ?.split(',')
        ?.filter(String::isNotBlank)
        .orEmpty()
val pinnedSdkProjects =
    pinnedSdkProjectPaths.map { projectPath ->
        findProject(projectPath)
            ?: throw GradleException("Pinned SDK inventory references unknown Gradle project '$projectPath'")
    }
tasks.register<RequireTestResultsTask>("pinnedSdkTest") {
    group = "verification"
    description = "Run tests tagged for exactly one pinned SDK regression version."
    pinnedSdkProjects.forEach { targetProject ->
        dependsOn(targetProject.tasks.matching { it.name == "test" })
        testResultDirectories.from(targetProject.layout.buildDirectory.dir("test-results/test"))
    }
    suiteDescription.set("Pinned SDK suite '${pinnedSdkVersion.orNull}'")
}

val sdkRequiredProjectPaths =
    sdkProjects.orNull
        ?.split(',')
        ?.filter(String::isNotBlank)
        .orEmpty()
val sdkRequiredProjects =
    sdkRequiredProjectPaths.map { projectPath ->
        findProject(projectPath)
            ?: throw GradleException("SDK-required inventory references unknown Gradle project '$projectPath'")
    }
tasks.register<RequireTestResultsTask>("sdkRequiredTest") {
    group = "verification"
    description = "Run SDK-required tests once on the selected supported SDK, excluding compatibility and pinned tests."
    sdkRequiredProjects.forEach { targetProject ->
        dependsOn(targetProject.tasks.matching { it.name == "test" })
        testResultDirectories.from(targetProject.layout.buildDirectory.dir("test-results/test"))
    }
    suiteDescription.set("SDK-required suite '${sdkSuiteId.orNull}'")
}

val realProject =
    findProject(":analysis:analysis-real-project-test")
        ?: throw GradleException("Real-project SDK test module is not included in this build")
tasks.register<RequireTestResultsTask>("realProjectTest") {
    group = "verification"
    description = "Run a single selected real project against one SDK."
    dependsOn(realProject.tasks.matching { it.name == "test" })
    testResultDirectories.from(realProject.layout.buildDirectory.dir("test-results/test"))
    suiteDescription.set("Real-project suite '${realProjectId.orNull}'")
}

val requestedTaskNames =
    gradle.startParameter.taskNames
        .map { it.substringAfterLast(':') }
        .toSet()
if ("sdkCompatibilityTest" in requestedTaskNames &&
    (sdkSuiteId.orNull.isNullOrBlank() || sdkProjects.orNull.isNullOrBlank() || ciTestProfile.orNull != "sdkCompatibility")
) {
    throw GradleException("Resolve the suite matrix first, then pass -PsdkSuiteId, -PsdkProjects and -PciTestProfile=sdkCompatibility")
}
if ("pinnedSdkTest" in requestedTaskNames &&
    (pinnedSdkVersion.orNull.isNullOrBlank() || sdkProjects.orNull.isNullOrBlank() || ciTestProfile.orNull != "pinnedSdk")
) {
    throw GradleException(
        "Resolve pinned SDK regressions first, then pass -PpinnedSdkVersion, -PsdkProjects and -PciTestProfile=pinnedSdk",
    )
}
if ("sdkRequiredTest" in requestedTaskNames &&
    (sdkSuiteId.orNull.isNullOrBlank() || sdkProjects.orNull.isNullOrBlank() || ciTestProfile.orNull != "sdkRequired")
) {
    throw GradleException(
        "Resolve the SDK-required matrix first, then pass -PsdkSuiteId, -PsdkProjects and -PciTestProfile=sdkRequired",
    )
}
if ("realProjectTest" in requestedTaskNames && ciTestProfile.orNull != "realProject") {
    throw GradleException("realProjectTest requires -PciTestProfile=realProject")
}
