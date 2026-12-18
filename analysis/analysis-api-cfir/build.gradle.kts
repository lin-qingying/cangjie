import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile
import java.security.MessageDigest
import java.util.Base64

plugins {
    kotlin("jvm")
    id("analysis-coverage-convention")
    id("java-test-fixtures")
    id("generated-sources")

    id("project-tests-convention")
}

description = "CFIR-backed implementation of the Cangjie frontend analysis API."

/** 校验并恢复固定官方 CJO；任务执行只消费声明的输入和输出，不捕获 Gradle 脚本对象。 */
abstract class DecodeOfficialCjoLibrary : DefaultTask() {
    @get:InputFile
    abstract val encoded: RegularFileProperty

    @get:Input
    abstract val expectedSha256: Property<String>

    @get:OutputFile
    abstract val decoded: RegularFileProperty

    @TaskAction
    fun decode() {
        val bytes = Base64.getMimeDecoder().decode(encoded.get().asFile.readText(Charsets.UTF_8))
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02X".format(it) }
        check(digest == expectedSha256.get()) {
            "Official CJO checksum differs: $digest"
        }
        val output = decoded.get().asFile
        output.parentFile.mkdirs()
        output.writeBytes(bytes)
    }
}

// 固定官方发行 CJO 的完整字节；测试只读取该库，不经过 SOURCE 写出或声明裁剪。
val officialEffectLibrary = layout.buildDirectory.dir("generated-test-resources/officialEffect113")
val decodeOfficialEffectLibrary by tasks.registering(DecodeOfficialCjoLibrary::class) {
    encoded.set(layout.projectDirectory.file("testResources/officialEffect113/stdx/stdx.effect.cjo.b64"))
    expectedSha256.set("BF05D4F37568CD7800D783D924932E1A435714448D9EA5439E6EE507808904E5")
    decoded.set(officialEffectLibrary.map { it.file("stdx/stdx.effect.cjo") })
}

tasks.named<ProcessResources>("processTestResources") {
    dependsOn(decodeOfficialEffectLibrary)
    from(officialEffectLibrary) { into("officialEffect113") }
}

sourceSets {
    "main" { projectDefault() }
    "test" {
        projectDefault()
        generatedTestDir()
    }
    "testFixtures" { projectDefault() }
}

allprojects {
    tasks.withType<KotlinJvmCompile>().configureEach {
        compilerOptions.optIn.addAll(
            listOf(
                "org.cangnova.cangjie.analysis.api.CaImplementationDetail",
                "org.cangnova.cangjie.analysis.api.CaExperimentalApi",
                "org.cangnova.cangjie.analysis.api.CaNonPublicApi",
                "org.cangnova.cangjie.analysis.api.CaIdeApi",
                "org.cangnova.cangjie.analysis.api.CaPlatformInterface",
                "org.cangnova.cangjie.analysis.api.lifetime.CaSessionComponentImplementationDetail",
            )
        )
    }
}

/**
 * Analysis API 的 CFIR 后端实现模块。
 *
 * 本模块负责把公开 Analysis API 组件映射到 low-level CFIR 能力面，
 * 不直接承载 Raw CFIR 构建、resolve 流水线与诊断缓存实现。
 */
dependencies {
    api(project(":analysis:analysis-api"))
    api(project(":analysis:analysis-api-impl-base"))
    implementation(project(":analysis:low-level-api-cfir"))
    // 本模块的聚合描述符以 xi:include 引用宏展开描述符；运行时必须把该模块资源放在 classpath。
    implementation(project(":analysis:macro-expansion"))
    implementation(project(":analysis:decompiled"))
    implementation(project(":analysis:stubs"))
    implementation(project(":analysis:cj-references"))

    implementation(project(":analysis:symbol-light-declarations"))
    implementation(project(":cfir:entrypoint"))
    implementation(project(":cfir:cfir-tree"))
    implementation(project(":cfir:resolve"))
    implementation(project(":cfir:checkers"))
    api(project(":common:diagnostics"))
    implementation(project(":psi"))
    // 缓存清理器与 session provider 直接使用 LLAnalysisSessionStatistics 的计数器类型（opentelemetry LongCounter）。
    implementation(libs.opentelemetry.api)


    compileOnly(intellijCore())

    testImplementation(testFixtures(project(":analysis:analysis-test-framework")))
    testImplementation(testFixtures(project(":analysis:analysis-api-impl-base")))
    testImplementation(testFixtures(project(":analysis:analysis-api-standalone")))
    testImplementation(project(":analysis:light-declarations"))
    testImplementation(project(":analysis:analysis-tools"))
    testImplementation(project(":analysis:cj-references"))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)

    testFixturesImplementation(testFixtures(project(":analysis:analysis-api-impl-base")))
    testFixturesImplementation(testFixtures(project(":analysis:analysis-test-framework")))
}

projectTests {
    testTask(jUnitMode = JUnitMode.JUnit5) {
        maxHeapSize = "2g"
        workingDir = rootDir
        val updateTestData = System.getProperty("update.test.data")
        if (updateTestData != null) {
            systemProperty("update.test.data", updateTestData)
        }
    }

    testGenerator("org.cangnova.cangjie.analysis.api.cfir.test.TestGeneratorKt") {
        // 生成入口读取 API 模块的共享夹具；增删输入必须使生成任务失效。
        trackedInputs.from(project(":analysis:analysis-api").layout.projectDirectory.dir("testData"))
    }
}

generatedSourcesTask(
    taskName = "generateDiagnostics",
    generatorProject = ":analysis:analysis-api-cfir:analysis-api-cfir-generator",
    generatorMainClass = "org.cangnova.cangjie.analysis.api.cfir.generator.MainKt",
    argsProvider = { generationRoot ->
        listOf(
            "org.cangnova.cangjie.analysis.api.cfir.diagnostics",
            generationRoot.toString(),
        )
    }
)
