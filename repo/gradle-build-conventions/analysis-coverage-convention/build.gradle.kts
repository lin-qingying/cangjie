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

kotlin {
    jvmToolchain(21)
}

dependencies {
    api(project(":utilities"))
    compileOnly(libs.kotlinGradlePlugin)
    implementation(libs.koverGradlePlugin)
}
