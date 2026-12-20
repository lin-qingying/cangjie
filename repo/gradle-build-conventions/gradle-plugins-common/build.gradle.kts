plugins {
    `kotlin-dsl`
    `java-gradle-plugin`
}

group = "org.cangnova.cangjie.build"

repositories {
    maven("https://maven-central.storage-download.googleapis.com/maven2")
    maven("https://cache-redirector.jetbrains.com/maven-central")
    mavenCentral()
    gradlePluginPortal()
}
java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}
kotlin {
    jvmToolchain(21)
}

dependencies {
    api(project(":utilities"))
    implementation(libs.kotlinGradlePlugin)
}
