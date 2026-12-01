package org.cangnova.cangjie.test.sdk

/** Metadata required to select a Kotlin SDK test without selecting its entire Gradle module. */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
annotation class SdkTestMetadata(
    val suite: String,
    val components: Array<String>,
    val sdkRequired: Boolean = true,
    val sdkCompatibility: Boolean = false,
    val realProject: Boolean = false,
    val pinnedSdk: String = "",
)
