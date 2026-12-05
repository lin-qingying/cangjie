plugins {
    kotlin("jvm")
    id("generated-sources")
}
// CFIR Tree: IR 声明、表达式、类型引用、访问者
dependencies {
    api(project(":cfir:cfir-common"))
    api(project(":cfir:cfir-cones"))
    api(project(":compiler:config"))
    api(project(":common"))
    api(project(":util"))
    api(project(":resolution.common"))

    compileOnly(intellijCore())

    // Resolve-owned analysis lifecycle integration coverage without the broad shared test infrastructure.
    testImplementation(project(":cfir:resolve"))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(intellijCore())

    testRuntimeOnly(libs.junit.platform.launcher)
}
sourceSets {
    "main" { projectDefault() }
}

generatedSourcesTask(
    taskName = "generateTree",
    generatorProject = ":cfir:cfir-tree:tree-generator",
    generatorMainClass = "org.cangnova.cangjie.cfir.tree.generator.MainKt",
)
