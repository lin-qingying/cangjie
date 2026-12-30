plugins {
    kotlin("jvm")
}

dependencies {
    api(project(":compiler:cli:cli-base"))
    api(project(":compiler:frontend"))
    api(project(":cfir:entrypoint"))
    implementation(project(":cfir:providers"))
    implementation(project(":chir:cjmp-linker"))
    implementation(project(":compiler:codegen"))
    api(project(":compiler:config"))
    implementation(project(":common:diagnostics"))
    // CLI 完整管线在本模块装配；共享宏服务仍由 compiler:frontend 提供。
    implementation(project(":common"))
    implementation(project(":util"))
    implementation(project(":psi"))
    implementation(project(":macro:macro-common"))
    implementation(project(":macro:macro-process"))
    implementation(project(":chir:cfir2chir"))
    implementation(project(":compiler:jvm-codegen"))

    compileOnly(intellijCore())
    runtimeOnly(intellijCore())

    testImplementation(project(":cfir:entrypoint"))
    testImplementation(project(":flatbuffers-gen"))
    testImplementation(testFixtures(project(":tests:test-infrastructure")))
    testImplementation(project(":macro:macro-stub"))
    testImplementation(libs.flatbuffers.java)
    testImplementation(intellijCore())
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
