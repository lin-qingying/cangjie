plugins {
    kotlin("jvm")
}

// 普通编译宿主也显式选择 261 实现；IDE 构建由同一平台参数选择专属协议实现。
val headlessPlatform = providers.gradleProperty("intellijPlatform").orElse("261")
kotlin.sourceSets.named("main") { kotlin.srcDir(headlessPlatform.map { "platform/$it/src" }) }

dependencies {
    api(project(":compiler:arguments"))
    // Core 环境属于无界面编译宿主；IDE 的 config/共享前端工件不携带这套平台实现。
    api(project(":psi"))
    compileOnly(intellijCore())
    compileOnly("com.jetbrains.intellij.platform:locking-impl:${property("intellijSdkVersion")}")

    testImplementation(project(":compiler:frontend"))
    testImplementation(project(":compiler:config"))
    testImplementation(intellijCore())
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

sourceSets {
    "main" { projectDefault() }
    "test" { projectDefault() }
}
