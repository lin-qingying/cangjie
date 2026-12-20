pluginManagement {
    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2")
        maven("https://cache-redirector.jetbrains.com/maven-central")
        mavenCentral()
        gradlePluginPortal()
    }

}

plugins {
    // Should be synced with the version in gradle/libs.versions.toml
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    versionCatalogs {
        create("libs") {
            from(files("../../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "gradle-settings-conventions"

include(":jvm-toolchain-provisioning")
