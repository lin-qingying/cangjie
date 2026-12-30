plugins {
    kotlin("jvm")
    id("generated-sources")
}

dependencies {
    api(project(":chir:chir-tree"))
    api(project(":compiler:phaser"))
    implementation(project(":compiler:config"))
    implementation(project(":cfir:entrypoint"))
    implementation(project(":util"))
    implementation(project(":macro:macro-common"))
    implementation(project(":macro:macro-process"))
    implementation(project(":chir:cfir2chir"))
    implementation(project(":compiler:jvm-codegen"))

    compileOnly(intellijCore())
    testImplementation(intellijCore())
    testImplementation(project(":cfir:cfir-serialization"))
    testImplementation(project(":macro:macro-stub"))
    testImplementation(project(":tests:test-infrastructure"))
    // 测试驱动完整 CLI 管线；生产共享前端不能反向依赖 CLI/Core 环境。
    testImplementation(project(":compiler:cli"))
    testImplementation(libs.flatbuffers.java)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
generatedSourcesTask(
    taskName = "generateFrontendArguments",
    generatorProject = ":compiler:frontend-arguments-generator",
    generatorMainClass = "org.cangnova.cangjie.frontend.arguments.generator.MainKt",
    argsProvider = { generationRoot ->
        listOf(
            generationRoot.toString(),
            "CommonToolArguments",
            "CommonCompilerArguments",
        )
    },
)

tasks.matching { it.name == "kotlinSourcesJar" || it.name == "sourcesJar" }.configureEach {
    dependsOn("generateFrontendArguments")
}

tasks.withType<Test>().configureEach {
    // 共享源码 fixture 按仓库根定位，不能依赖模块工作目录或 runner 的启动目录。
    systemProperty("cangjie.test.project.root", rootProject.layout.projectDirectory.asFile.absolutePath)
}
