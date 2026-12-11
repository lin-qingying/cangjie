plugins {
    kotlin("jvm")
    id("generated-sources")
}
//不能依赖resolve模块，如果需要resolve模块的东西，应该将其声明移动到providers或semantics
dependencies {
    api(project(":cfir:cfir-common"))
    api(project(":cfir:cfir-tree"))
    api(project(":cfir:providers"))
    api(project(":psi"))
    api(project(":resolution.common"))
    api(project(":cfir:providers"))
 

    api(project(":cfir:semantics"))
    api(project(":cfir:semantics.api"))

    api(project(":cfir:diagnostic-renderers"))
    api(project(":cfir:cfir-cones"))
    api(project(":common:diagnostics"))
    api(project(":cfir:providers"))
    compileOnly(intellijCore())
    testImplementation(libs.junit.jupiter)
    // 完整 checker 注册表会加载 PSI token；测试运行时与生产前端使用同一平台依赖。
    testRuntimeOnly(intellijCore())
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions.freeCompilerArgs.add("-Xcontext-parameters")
}

val generateCfirErrors by tasks.registering {
    group = "generation"
    description = "Generate Cfir diagnostics artifacts from Cangjie diagnostics list."
    dependsOn("generateCheckersComponents")
}

sourceSets {
    "main" {
        projectDefault()
        generatedDir()
    }
    "test" { projectDefault() }
}

tasks.test { useJUnitPlatform() }

generatedDiagnosticContainersAndCheckerComponents()
