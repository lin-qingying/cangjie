import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.bundling.Jar
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.named

plugins {
    `java-library`
}

description = "仓颉前端 analysis 测试框架公开门面工件。"

val fixtureProjectPaths =
    listOf(
        ":analysis:analysis-test-framework",
        ":tests:test-infrastructure",
    )
// 测试宿主需要 Core 和完整 CLI 管线，IDE 生产工件不依赖这个测试门面。
val mainProjectPaths =
    listOf(
        ":compiler:cli",
        ":compiler:cli:cli-base",
        ":compiler:arguments",
        ":compiler:codegen",
        ":chir:cjmp-linker",
        ":llvm-interop:llvm-interop-api",
        ":llvm-interop:llvm-interop-jni",
    )

tasks.named<Jar>("jar") {
    fixtureProjectPaths.forEach { dependsOn("$it:testFixturesJar") }
    mainProjectPaths.forEach { dependsOn("$it:jar") }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    isZip64 = true
    exclude("META-INF/maven/**")
    manifest.attributes["Implementation-Title"] = "cangjie-frontend-analysis-test-framework"
    manifest.attributes["Implementation-Version"] = project.version.toString()
}

tasks.named<Jar>("sourcesJar") {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

gradle.projectsEvaluated {
    val fixtureJarTrees =
        fixtureProjectPaths.map { projectPath ->
            val archiveFile = project(projectPath).tasks.named<Jar>("testFixturesJar").flatMap { it.archiveFile }
            zipTree(archiveFile)
        }
    val mainJarTrees =
        mainProjectPaths.map { projectPath ->
            val archiveFile = project(projectPath).tasks.named<Jar>("jar").flatMap { it.archiveFile }
            zipTree(archiveFile)
        }
    tasks.named<Jar>("jar").configure { from(fixtureJarTrees + mainJarTrees) }

    val fixtureSources =
        fixtureProjectPaths.map { projectPath ->
            project(projectPath)
                .extensions
                .getByType<JavaPluginExtension>()
                .sourceSets
                .getByName("testFixtures")
                .allSource
        }
    val mainSources =
        mainProjectPaths.map { projectPath ->
            project(projectPath)
                .extensions
                .getByType<JavaPluginExtension>()
                .sourceSets
                .getByName("main")
                .allSource
        }
    tasks.named<Jar>("sourcesJar").configure { from(fixtureSources + mainSources) }
}
