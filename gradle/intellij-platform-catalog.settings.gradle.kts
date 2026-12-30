import java.util.Properties

// 主构建和构建约定读取同一个 profile，防止 Kotlin 插件 classpath 与项目编译器不同。
val repositoryRoot =
    generateSequence(settingsDir) { it.parentFile }
        .first { it.resolve("gradle/intellij-platforms/toolchain.properties").isFile }
// 自动导入由当前 Settings 的目录决定，不能用应用脚本的 settingsDir 与仓库目录比较来推断。
val hasImplicitLibrariesCatalog = settings.settingsDir.resolve("gradle/libs.versions.toml").isFile
val selectedBranch = providers.gradleProperty("intellijPlatform").orNull
val platformProperties =
    selectedBranch?.let { branch ->
        require(branch.matches(Regex("\\d{3}"))) { "非法 IntelliJ 平台：$branch" }
        val profileFile = repositoryRoot.resolve("gradle/intellij-platforms/$branch.properties")
        require(profileFile.isFile) { "未声明的 IntelliJ 平台：$branch" }
        Properties().apply {
            repositoryRoot
                .resolve("gradle/intellij-platforms/toolchain.properties")
                .reader(Charsets.UTF_8)
                .use { load(it) }
            profileFile.reader(Charsets.UTF_8).use { load(it) }
            require(getProperty("branch") == branch) { "平台 profile 分支与选择不符：$branch" }
        }
    }

dependencyResolutionManagement {
    versionCatalogs {
        create("libs") {
            // 根构建由 Gradle 自动导入 gradle/libs.versions.toml；included build 需要显式导入。
            if (!hasImplicitLibrariesCatalog) from(files(repositoryRoot.resolve("gradle/libs.versions.toml")))
            platformProperties?.let { profile ->
                mapOf(
                    "kotlin" to "kotlinCompiler",
                    "kotlin-runtime" to "kotlinRuntime",
                    "intellij-coroutines" to "coroutines",
                    "kotlinx-collections-immutable" to "immutableCollections",
                    "kotlinx-serialization-json" to "serialization",
                    "opentelemetry" to "opentelemetry",
                    "markdown" to "markdown",
                ).forEach { (catalogVersion, profileKey) ->
                    version(catalogVersion, requireNotNull(profile.getProperty(profileKey)))
                }
            }
        }
    }
}
