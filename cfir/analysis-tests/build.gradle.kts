plugins {
    kotlin("jvm")
    id("java-test-fixtures")
    id("project-tests-convention")
}

dependencies {
    compileOnly(intellijCore())

    testFixturesApi(project(":cfir:cfir-tree"))
    testFixturesApi(project(":cfir:resolve"))
    testFixturesApi(project(":cfir:entrypoint"))
    testFixturesApi(project(":cfir:checkers"))
    testFixturesApi(project(":cfir:cfir-serialization"))
    testFixturesApi(project(":common:diagnostics"))
    testFixturesApi(project(":cfir:raw-cfir:psi2cfir"))
    testFixturesApi(project(":cfir:raw-cfir:raw-cfir-common"))
    testFixturesApi(project(":psi"))
    testFixturesApi(project(":compiler:frontend"))
    testFixturesApi(project(":compiler:cli"))
    testFixturesApi(project(":macro:macro-common"))
    testFixturesApi(project(":macro:macro-process"))
    testFixturesApi(testFixtures(project(":tests:test-infrastructure")))
    testFixturesImplementation(testFixtures(project(":analysis:analysis-api-impl-base")))
    testFixturesImplementation(libs.kotlinx.serialization.json)

    testImplementation(testFixtures(project(":cfir:analysis-tests")))
    testImplementation(testFixtures(project(":tests:test-infrastructure")))
    // CJO 所有权测试直接读取生成的 FlatBuffers 表，显式声明其基础库。
    testImplementation(libs.flatbuffers.java)
    testCompileOnly(intellijTestFramework()) { isTransitive = false }
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
}

sourceSets {
    "main" { none() }
    "test" {
        projectDefault()
        generatedTestDir()
    }
    "testFixtures" { projectDefault() }
}

tasks.withType<Test>().configureEach {
    group = "verification"
    // CFIR 批量分析会在同一 test worker 中累积分析状态，需要独立配置测试 JVM 堆大小。
    maxHeapSize = "2g"
    workingDir = rootDir
    val updateTestData = System.getProperty("update.test.data")
    if (updateTestData != null) {
        systemProperty("update.test.data", updateTestData)
    }
}

val lltSuites =
    mapOf(
        "LightTree" to "org.cangnova.cangjie.cfir.analysis.tests.CfirAnalysisLLTTestGenerated",
        "Psi" to "org.cangnova.cangjie.cfir.analysis.tests.CfirAnalysisLLTPsiTestGenerated",
    )
val lltAtoETag = "cfirLltAtoE"

projectTests {
    testTask(jUnitMode = JUnitMode.JUnit5)

    testTask("diagnosticsTest", jUnitMode = JUnitMode.JUnit5, skipInLocalBuild = false) {
        description = "Run CFIR analysis tests outside the generated LLT suites."
        filter {
            lltSuites.values.forEach { suite -> excludeTestsMatching("$suite*") }
        }
    }

    lltSuites.forEach { (frontend, suite) ->
        // JUnit 标签随嵌套容器传递。两组按同一个标签正反过滤，外层方法也会归入其中一组。
        testTask("llt${frontend}AtoETest", jUnitMode = JUnitMode.JUnit5, skipInLocalBuild = false) {
            description = "Run the $frontend LLT nested suites starting with A through E."
            filter { includeTestsMatching("$suite*") }
            useJUnitPlatform { includeTags(lltAtoETag) }
        }
        testTask("llt${frontend}RemainingTest", jUnitMode = JUnitMode.JUnit5, skipInLocalBuild = false) {
            description = "Run the remaining $frontend LLT tests."
            filter { includeTestsMatching("$suite*") }
            useJUnitPlatform { excludeTags(lltAtoETag) }
        }
    }

    testGenerator("org.cangnova.cangjie.cfir.analysis.tests.TestGeneratorForCfirAnalysisTests")
}
