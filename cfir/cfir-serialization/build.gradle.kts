plugins {
    kotlin("jvm")
}

// CFIR Serialization: .cjo 文件反序列化，跨模块符号加载

dependencies {
    api(project(":cfir:cfir-common"))
    api(project(":cfir:cfir-cones"))
    api(project(":cfir:cfir-tree"))
    api(project(":cfir:providers"))
    api(project(":compiler:compiler.version"))
    // 浮点字面量载荷的解析与官方边界表由该 owner 提供。
    api(project(":cfir:semantics"))
    implementation(project(":flatbuffers-gen"))
    implementation(project(":common"))
    implementation(project(":common:diagnostics"))
    implementation(project(":util"))
    implementation(libs.flatbuffers.java)
    implementation(libs.kotlinx.collections.immutable)
    api(project(":psi"))
    compileOnly(intellijCore())

    testImplementation(testFixtures(project(":tests:test-infrastructure")))
    testImplementation(project(":cfir:raw-cfir:raw-cfir-common"))
    testImplementation(project(":cfir:resolve"))
    // 正式 LL named-import 集成；FullId 测试留在 serialization 的内部可见边界。
    testImplementation(project(":analysis:low-level-api-cfir"))
    testImplementation(project(":analysis:decompiled"))
    testImplementation(testFixtures(project(":analysis:analysis-api-standalone")))
    testImplementation(kotlin("test"))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
