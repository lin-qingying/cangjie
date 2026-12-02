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

tasks.named<Jar>("jar") {
    fixtureProjectPaths.forEach { dependsOn("$it:testFixturesJar") }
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
    tasks.named<Jar>("jar").configure { from(fixtureJarTrees) }

    val fixtureSources =
        fixtureProjectPaths.map { projectPath ->
            project(projectPath)
                .extensions
                .getByType<JavaPluginExtension>()
                .sourceSets
                .getByName("testFixtures")
                .allSource
        }
    tasks.named<Jar>("sourcesJar").configure { from(fixtureSources) }
}
