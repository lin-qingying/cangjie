plugins {
    kotlin("jvm")
}

description = "IDE 插件依赖：打包宏协议、宏执行器与 FlatBuffers 生成类型。"

publishCangjieJarsForIde(
    projects =
        listOf(
            ":macro:macro-common",
            ":macro:macro-process",
            ":flatbuffers-gen",
        ),
)

dependencies {
    // 主仓库用项目依赖编译本地发布门面，生成的 POM 会写出对应的公开 Maven 坐标。
    api(project(":prepare:ide-plugin-dependencies:cangjie-frontend-common-for-ide"))
    api(project(":prepare:ide-plugin-dependencies:cangjie-frontend-psi-for-ide"))
    api(project(":prepare:ide-plugin-dependencies:cangjie-frontend-cfir-for-ide"))
    api(libs.flatbuffers.java)
}
