plugins {
    kotlin("jvm")
}

description = "IDE 插件依赖：打包宏协议、宏执行器与 FlatBuffers 生成类型。"

val cangjieVersion = project.version.toString()

publishCangjieJarsForIde(
    projects = listOf(
        ":macro:macro-common",
        ":macro:macro-process",
        ":flatbuffers-gen",
    ),
    apiDependencies = listOf(
        "org.cangnova.cangjie:cangjie-frontend-common-for-ide:$cangjieVersion",
        "org.cangnova.cangjie:cangjie-frontend-psi-for-ide:$cangjieVersion",
        "org.cangnova.cangjie:cangjie-frontend-cfir-for-ide:$cangjieVersion",
        "com.google.flatbuffers:flatbuffers-java:${libs.versions.flatbuffers.get()}",
    ),
)
