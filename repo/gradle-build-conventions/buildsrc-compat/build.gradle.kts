plugins {
    `kotlin-dsl`
    `java-gradle-plugin`
}



repositories {
    maven("https://maven-central.storage-download.googleapis.com/maven2")
    maven("https://cache-redirector.jetbrains.com/maven-central")
    mavenCentral()
    gradlePluginPortal()
}

kotlin {
    jvmToolchain(21)
}

java {
    disableAutoTargetJvm()
}

dependencies {
    api(project(":utilities"))
    api(project(":gradle-plugins-common"))
    implementation(libs.kotlinGradlePlugin)
    implementation(libs.shadowGradlePlugin)
}

tasks.validatePlugins.configure {
    enabled = false
}
