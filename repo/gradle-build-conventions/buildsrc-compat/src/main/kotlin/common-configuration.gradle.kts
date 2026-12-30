// 通用项目配置（对齐 Kotlin common-configuration.gradle.kts）
// 不使用 plugins {} 块：预编译脚本插件中不能带版本号的插件请求
// Kotlin 插件由各子项目自行应用，此处仅在插件已存在时进行配置

project.configureJvmToolchain(JdkMajorVersion.JDK_21_0)
project.configureIntellijPlatformCompilation()

tasks.withType<Test>().configureEach {
    // 所有测试输入都以本仓库根为锚；模块工作目录不能改变标准库与源码 fixture 的身份。
    systemProperty("cangjie.test.project.root", rootProject.layout.projectDirectory.asFile.absolutePath)
}

repositories {
    // 优先走 Google Maven Central 官方只读镜像与 JetBrains 缓存代理，
    // 规避 GitHub Actions 多 job 并发拉取直连 repo.maven.apache.org 时触发 HTTP 429 限流。
    maven("https://maven-central.storage-download.googleapis.com/maven2")
    maven("https://cache-redirector.jetbrains.com/maven-central")
    mavenCentral()
    maven("https://cache-redirector.jetbrains.com/intellij-dependencies")
    maven("https://www.jetbrains.com/intellij-repository/releases")
    maven("https://download.jetbrains.com/teamcity-repository") {
        content {
            includeModule("org.jetbrains.teamcity", "serviceMessages")
            includeModule("org.jetbrains.teamcity.idea", "annotations")
        }
    }
}

plugins.withId("org.jetbrains.kotlin.jvm") {
    val runtimeVersion =
        extensions
            .getByType<org.gradle.api.artifacts.VersionCatalogsExtension>()
            .named("libs")
            .findVersion("kotlin-runtime")
            .get()
            .requiredVersion
    // 主仓统一编译器；IDE 门面只依赖平台提供的标准库，普通模块显式声明其编译/运行依赖。
    dependencies.add(
        if (path.startsWith(":prepare:ide-plugin-dependencies:")) "compileOnly" else "implementation",
        "org.jetbrains.kotlin:kotlin-stdlib:$runtimeVersion",
    )
    plugins.withId("java-test-fixtures") {
        // 测试门面有独立编译类路径；显式使用同一平台标准库，避免依赖主源码的间接暴露。
        dependencies.add("testFixturesImplementation", "org.jetbrains.kotlin:kotlin-stdlib:$runtimeVersion")
    }
    tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
        compilerOptions {
            languageVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_3)
            apiVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_3)
            freeCompilerArgs.add("-Xjvm-default=all")
            freeCompilerArgs.add("-XXLanguage:+ExplicitBackingFields")
            freeCompilerArgs.add("-Xskip-prerelease-check") // 补上这行
            freeCompilerArgs.add("-Xcontext-parameters") // 这个也建议加上
        }
    }

    sourceSets {
        "main" { projectDefault() }
        "test" { projectDefault() }
    }

    project.exposeClassesVariantsForProjectDependencyResolution()
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    // LLT/诊断失败报告可能包含超长源码 diff，本地可信测试进程需要允许 JAXP 读取完整报告实体。
    systemProperty("jdk.xml.maxGeneralEntitySizeLimit", "0")
}
