plugins {
    id("java")
}

group = "org.cangnova"
version = "unspecified"

repositories {
    maven("https://maven-central.storage-download.googleapis.com/maven2")
    maven("https://cache-redirector.jetbrains.com/maven-central")
    mavenCentral()
}

dependencies {
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}