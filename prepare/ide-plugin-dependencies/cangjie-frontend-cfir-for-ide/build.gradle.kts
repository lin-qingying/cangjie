plugins {
    kotlin("jvm")
}

description = "IDE 插件依赖：打包 CFIR、编译器前端及其 phaser / CHIR / JVM 生成依赖。"




publishCangjieJarsForIde(
    listOf(
        ":cfir:cfir-common",
        ":cfir:cfir-cones",
        ":cfir:cfir-tree",
        ":cfir:cfir-serialization",
        ":cfir:providers",
        ":cfir:resolve",
        ":cfir:semantics",
        // providers / resolve / frontend 共用的符号查询与来源图合同由独立 semantics.api 模块提供。
        ":cfir:semantics.api",
        ":compiler:config",
        ":compiler:compiler.version",
        // 宿主宏语义环境复用前端的 fragment parser、stable splice 和宏编译调度接口。
        ":compiler:frontend",
        // fat jar 不自动合并项目传递依赖，完整纳入 frontend 在其他 IDE 门面之外的运行时模块。
        ":compiler:phaser",
        ":chir:chir-tree",
        ":chir:cfir2chir",
        ":compiler:jvm-codegen",
        ":cfir:checkers",
        ":cfir:diagnostic-renderers",
        ":cfir:raw-cfir:raw-cfir-common",
        ":cfir:raw-cfir:psi2cfir",
        ":cfir:raw-cfir:light-tree2cfir",
        ":cfir:entrypoint",
        ":common:diagnostics",
    ),
    apiDependencies = listOf(
        // 在这里填写需要透传给消费方（intellij-cangjie）的三方库坐标
        // 例如：
        // "org.jetbrains.kotlin:kotlin-stdlib:2.1.0",
        // "org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.0",
    )
)

dependencies {
    // JVM 生成器的第三方运行时依赖写入 POM，由宿主产品统一装配。
    api(libs.asm)
}
