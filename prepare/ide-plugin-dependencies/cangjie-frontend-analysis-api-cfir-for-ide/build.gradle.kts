plugins {
    kotlin("jvm")
}

description = "IDE 插件依赖：打包 CFIR Analysis API、反编译与完整的 light declarations 模型及实现。"

publishCangjieJarsForIde(
    listOf(
        ":analysis:analysis-api-cfir",
        ":analysis:low-level-api-cfir",
        ":analysis:macro-expansion",
        ":analysis:decompiled",
        ":analysis:decompiled:decompiler-to-file-stubs",
        ":analysis:decompiled:decompiler-to-stubs",
        ":analysis:decompiled:decompiler-to-psi",
        ":analysis:decompiled:light-declarations-for-decompiled",
        ":analysis:stubs",
        ":analysis:light-declarations",
        ":analysis:symbol-light-declarations",
    )
)
