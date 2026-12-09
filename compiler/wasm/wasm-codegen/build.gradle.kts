plugins {
    kotlin("jvm")
}

dependencies {
    api(project(":compiler:wasm:wasm-common"))
    api(project(":compiler:wasm:wasm-ir"))
    api(project(":chir:chir-tree"))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

val nodeExecutable = providers.gradleProperty("cangjie.wasm.node")
tasks.named<Test>("test") {
    nodeExecutable.orNull?.let { systemProperty("cangjie.wasm.node", it) }
}

sourceSets {
    "main" { projectDefault() }
    "test" { projectDefault() }
}
