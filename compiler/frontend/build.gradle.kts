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
