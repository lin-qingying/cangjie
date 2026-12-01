import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.tasks.Exec
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.junitplatform.JUnitPlatformOptions

val ciTestProjectGroups =
    linkedMapOf(
        "ciFrontendSyntaxTest" to "frontend-syntax",
        "ciFrontendAnalysisTest" to "frontend-analysis",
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

        listOf(":compiler:codegen", ":compiler:jvm-codegen", ":compiler:wasm")
            .any { projectPath == it || projectPath.startsWith("$it:") } -> "backend-codegen"

        listOf(":lsp", ":macro", ":compiler:plugin", ":gradle-queue-cli")
            .any { projectPath == it || projectPath.startsWith("$it:") } -> "middleware"

        listOf(":analysis", ":cfir", ":resolution.common")
            .any { projectPath == it || projectPath.startsWith("$it:") } -> "frontend-analysis"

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

val projectCiDomains = subprojects.associate { project -> project.path to ciTestDomain(project.path) }
tasks.register("verifyCiTestGroups") {
    group = "verification"
    description = "Fail when a test-enabled Gradle project has no CI domain assignment."
    doLast {
        val knownDomains = ciTestProjectGroups.values.toSet()
        val invalid = projectCiDomains.filterValues { domain -> domain !in knownDomains }
        if (invalid.isNotEmpty()) {
            throw GradleException("Gradle projects are missing a CI domain assignment: ${invalid.keys.sorted()}")
        }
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
        commandLine("python3", matrixScript.absolutePath, "--inventory", "--require-generated")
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
    allprojects.forEach { targetProject ->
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

fun Project.countXmlTestCases(projectPaths: List<String>): Int =
    projectPaths.sumOf { projectPath ->
        val targetProject = findProject(projectPath) ?: return@sumOf 0
        targetProject.layout.buildDirectory
            .dir("test-results/test")
            .get()
            .asFile
            .walkTopDown()
            .filter { it.isFile && it.extension == "xml" }
            .sumOf { report -> Regex("<testcase(?:\\s|>)").findAll(report.readText()).count() }
    }

tasks.register("sdkCompatibilityTest") {
    group = "verification"
    description = "Run exactly one registered SDK compatibility suite."
    val selectedProjects =
        sdkProjects.orNull
            ?.split(',')
            ?.filter(String::isNotBlank)
            .orEmpty()
    selectedProjects.forEach { projectPath ->
        val targetProject =
            findProject(projectPath)
                ?: throw GradleException("SDK test inventory references unknown Gradle project '$projectPath'")
        dependsOn(targetProject.tasks.matching { it.name == "test" })
    }
    doLast {
        val testCount = rootProject.countXmlTestCases(selectedProjects)
        if (testCount == 0) {
            throw GradleException("SDK suite '${sdkSuiteId.orNull}' discovered no test cases in $selectedProjects")
        }
    }
}

tasks.register("pinnedSdkTest") {
    group = "verification"
    description = "Run tests tagged for exactly one pinned SDK regression version."
    val selectedProjects =
        sdkProjects.orNull
            ?.split(',')
            ?.filter(String::isNotBlank)
            .orEmpty()
    selectedProjects.forEach { projectPath ->
        val targetProject =
            findProject(projectPath)
                ?: throw GradleException("Pinned SDK inventory references unknown Gradle project '$projectPath'")
        dependsOn(targetProject.tasks.matching { it.name == "test" })
    }
    doLast {
        val testCount = rootProject.countXmlTestCases(selectedProjects)
        if (testCount == 0) {
            throw GradleException("Pinned SDK ${pinnedSdkVersion.orNull} discovered no test cases in $selectedProjects")
        }
    }
}

tasks.register("sdkRequiredTest") {
    group = "verification"
    description = "Run SDK-required tests once on the selected supported SDK, excluding compatibility and pinned tests."
    val selectedProjects =
        sdkProjects.orNull
            ?.split(',')
            ?.filter(String::isNotBlank)
            .orEmpty()
    selectedProjects.forEach { projectPath ->
        val targetProject =
            findProject(projectPath)
                ?: throw GradleException("SDK-required inventory references unknown Gradle project '$projectPath'")
        dependsOn(targetProject.tasks.matching { it.name == "test" })
    }
    doLast {
        val testCount = rootProject.countXmlTestCases(selectedProjects)
        if (testCount == 0) {
            throw GradleException("SDK-required suite '${sdkSuiteId.orNull}' discovered no test cases in $selectedProjects")
        }
    }
}

tasks.register("realProjectTest") {
    group = "verification"
    description = "Run a single selected real project against one SDK."
    dependsOn(":analysis:analysis-real-project-test:test")
    doLast {
        val testCount = rootProject.countXmlTestCases(listOf(":analysis:analysis-real-project-test"))
        if (testCount == 0) {
            throw GradleException("Real-project suite discovered no test cases for ${realProjectId.orNull}")
        }
    }
}

gradle.taskGraph.whenReady {
    val requestedNames = allTasks.map { it.name }.toSet()
    if ("sdkCompatibilityTest" in requestedNames &&
        (sdkSuiteId.orNull.isNullOrBlank() || sdkProjects.orNull.isNullOrBlank() || ciTestProfile.orNull != "sdkCompatibility")
    ) {
        throw GradleException("Resolve the suite matrix first, then pass -PsdkSuiteId, -PsdkProjects and -PciTestProfile=sdkCompatibility")
    }
    if ("pinnedSdkTest" in requestedNames &&
        (pinnedSdkVersion.orNull.isNullOrBlank() || sdkProjects.orNull.isNullOrBlank() || ciTestProfile.orNull != "pinnedSdk")
    ) {
        throw GradleException(
            "Resolve pinned SDK regressions first, then pass -PpinnedSdkVersion, -PsdkProjects and -PciTestProfile=pinnedSdk",
        )
    }
    if ("sdkRequiredTest" in requestedNames &&
        (sdkSuiteId.orNull.isNullOrBlank() || sdkProjects.orNull.isNullOrBlank() || ciTestProfile.orNull != "sdkRequired")
    ) {
        throw GradleException(
            "Resolve the SDK-required matrix first, then pass -PsdkSuiteId, -PsdkProjects and -PciTestProfile=sdkRequired",
        )
    }
    if ("realProjectTest" in requestedNames && ciTestProfile.orNull != "realProject") {
        throw GradleException("realProjectTest requires -PciTestProfile=realProject")
    }
}
