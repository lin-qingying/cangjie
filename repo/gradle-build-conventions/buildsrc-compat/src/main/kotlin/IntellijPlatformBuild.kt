import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.SourceSetContainer
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import java.io.File
import java.io.Serializable
import java.util.Properties

/** 主仓库 IDE 构建的不可变平台配置。语言版本、发布版本和平台版本各自独立。 */
data class IntellijPlatformBuild(
    val branch: String,
    val sdk: String,
    val sinceBuild: String,
    val untilBuild: String,
    val kotlinCompiler: String,
    val kotlinRuntime: String,
    val kotlinLanguage: String,
    val kotlinApi: String,
    val buildJdk: Int,
    val jvmTarget: Int,
    val coreApiModules: List<String> = emptyList(),
) : Serializable {
    fun artifactVersion(baseVersion: String): String {
        require(baseVersion.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]*"))) { "非法发布版本：$baseVersion" }
        require(!baseVersion.contains(Regex("(?:^|[-.])ij\\d{3}(?:$|[-.])"))) {
            "cangjieVersion 必须为基础版本，不能预先包含 ij 平台后缀：$baseVersion"
        }
        require(!baseVersion.endsWith("SNAPSHOT")) { "IDE 发布集必须不可变；请使用包含 commit/run 的开发版本" }
        return "$baseVersion-ij$branch"
    }

    companion object {
        fun load(
            repository: File,
            branch: String,
        ): IntellijPlatformBuild {
            require(branch.matches(Regex("\\d{3}"))) { "非法 IntelliJ 平台：$branch" }
            val profile = repository.resolve("gradle/intellij-platforms/$branch.properties")
            require(profile.isFile) { "未声明的 IntelliJ 平台：$branch" }
            val properties =
                Properties().apply {
                    repository
                        .resolve("gradle/intellij-platforms/toolchain.properties")
                        .reader(Charsets.UTF_8)
                        .use { load(it) }
                    profile.reader(Charsets.UTF_8).use { load(it) }
                }

            fun value(key: String): String = requireNotNull(properties.getProperty(key)) { "profile 缺少 $key" }
            require(value("branch") == branch)
            require(value("sdk").startsWith("$branch.") && value("sinceBuild") == value("sdk")) {
                "SDK 与完整最低兼容 build 必须一致：$branch"
            }
            require(value("untilBuild") == "$branch.*") { "兼容上限必须限定当前平台：$branch" }
            return IntellijPlatformBuild(
                branch,
                value("sdk"),
                value("sinceBuild"),
                value("untilBuild"),
                value("kotlinCompiler"),
                value("kotlinRuntime"),
                value("kotlinLanguage"),
                value("kotlinApi"),
                value("buildJdk").toInt(),
                value("jvmTarget").toInt(),
                value("coreApiModules").split(',').filter(String::isNotBlank),
            ).also { require(it.buildJdk in setOf(21, 25) && it.jvmTarget <= it.buildJdk) }
        }
    }
}

/** 在所有子模块应用约定之前注入 SDK 和独立输出，禁止从命令行覆盖 profile 中的 SDK。 */
fun Project.configureIntellijPlatformBuild(): IntellijPlatformBuild? {
    val branch = providers.gradleProperty("intellijPlatform").orNull ?: return null
    val profile = IntellijPlatformBuild.load(rootDir, branch)
    providers.gradleProperty("intellijSdkVersion").orNull?.let { existing ->
        // 仓库默认值由 profile 覆盖；显式命令行覆盖必须与 profile 一致。
        gradle.startParameter.projectProperties["intellijSdkVersion"]?.let {
            require(it == profile.sdk) { "intellijSdkVersion=$existing 与平台 $branch 的 SDK=${profile.sdk} 冲突" }
        }
    }
    allprojects {
        extensions.extraProperties["cangjieIntellijPlatformBuild"] = profile
        extensions.extraProperties["intellijSdkVersion"] = profile.sdk
        layout.buildDirectory.set(layout.projectDirectory.dir("build/intellij/$branch"))
    }
    return profile
}

/** 编译和测试都使用所选平台；平台专属实现只在该平台的 source set 中编译。 */
fun Project.configureIntellijPlatformCompilation() {
    val profile = findProperty("cangjieIntellijPlatformBuild") as? IntellijPlatformBuild ?: return
    plugins.withId("java-base") {
        extensions
            .getByType<JavaPluginExtension>()
            .toolchain.languageVersion
            .set(
                org.gradle.jvm.toolchain.JavaLanguageVersion
                    .of(profile.buildJdk),
            )
        extensions.getByType<SourceSetContainer>().configureEach {
            if (name == "main") java.srcDir("platform/${profile.branch}/src")
            listOf(compileClasspathConfigurationName, runtimeClasspathConfigurationName).forEach { configurationName ->
                configurations.named(configurationName).configure {
                    resolutionStrategy.eachDependency {
                        when {
                            requested.group == "com.jetbrains.intellij.platform" -> {
                                require(requested.version == profile.sdk) {
                                    "${project.path}: $requested 混用 IntelliJ SDK，目标为 ${profile.sdk}"
                                }
                            }

                            requested.group == "org.jetbrains.kotlin" &&
                                (
                                    requested.name.startsWith("kotlin-stdlib") || requested.name.startsWith("kotlin-test") ||
                                        requested.name == "kotlin-reflect"
                                ) -> {
                                useVersion(profile.kotlinRuntime)
                            }
                        }
                    }
                }
            }
        }
    }
    tasks.withType<JavaCompile>().configureEach {
        inputs.property("cangjie.intellij.platform", profile.branch)
        inputs.property("cangjie.intellij.sdk", profile.sdk)
        options.release.set(profile.jvmTarget)
    }
    tasks.withType<org.gradle.api.tasks.bundling.Jar>().configureEach {
        inputs.property("cangjie.intellij.platform", profile.branch)
        inputs.property("cangjie.intellij.sdk", profile.sdk)
    }
    plugins.withId("org.jetbrains.kotlin.jvm") {
        extensions
            .getByType<org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension>()
            .sourceSets
            .named("main") { kotlin.srcDir("platform/${profile.branch}/src") }
        tasks.withType<KotlinCompile>().configureEach {
            // 即使某模块的公共 ABI 暂时相同，也不能从另一 SDK 的编译缓存取出未经本平台构建的类。
            inputs.property("cangjie.intellij.platform", profile.branch)
            inputs.property("cangjie.intellij.sdk", profile.sdk)
            compilerOptions {
                jvmTarget.set(JvmTarget.fromTarget(profile.jvmTarget.toString()))
                languageVersion.set(KotlinVersion.fromVersion(profile.kotlinLanguage))
                apiVersion.set(KotlinVersion.fromVersion(profile.kotlinApi))
            }
        }
    }
    tasks.withType<Test>().configureEach {
        inputs.property("cangjie.intellij.platform", profile.branch)
        inputs.property("cangjie.intellij.sdk", profile.sdk)
        systemProperty("cangjie.intellij.platform", profile.branch)
        systemProperty("cangjie.intellij.sdk", profile.sdk)
    }
}
