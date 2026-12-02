package org.cangnova.cangjie.cfir.analysis.tests.golden

import org.cangnova.cangjie.test.sdk.SdkProcessRunner
import org.cangnova.cangjie.test.sdk.SdkToolchainIdentity
import java.io.File
import java.nio.file.Path
import java.time.Duration

/**
 * 调用 cjc 官方编译器进程，管理临时文件。
 */
object CjcProcessRunner {
    /**
     * 发现 cjc 可执行文件路径。
     *
     * 只接受测试上下文显式提供的 CANGJIE_HOME 或 `cjc.home`。
     */
    fun findCjcPath(): Path = SdkToolchainIdentity.resolve().cjcExecutable

    /**
     * 编译单个 .cj 文件，返回 JSON 诊断输出。
     *
     * @param cjcPath cjc 可执行文件路径
     * @param sourceFile 要编译的 .cj 文件
     * @param noPrelude 是否显式关闭 prelude
     * @return JSON 诊断字符串（可能为空表示无输出）
     */
    fun compileSingleFile(
        cjcPath: Path,
        sourceFile: File,
        noPrelude: Boolean = false,
    ): CjcCompilationResult {
        val args =
            mutableListOf(
                cjcPath.toString(),
                sourceFile.absolutePath,
                "--diagnostic-format",
                "json",
            )
        if (noPrelude) {
            args += "--no-prelude"
        }

        return runCjc(args)
    }

    /**
     * 编译包目录，生成 staticlib 输出。
     *
     * @param cjcPath cjc 可执行文件路径
     * @param packageDir 包目录
     * @param outputFile 输出文件
     * @param importPaths 导入路径列表
     * @return JSON 诊断字符串
     */
    fun compilePackage(
        cjcPath: Path,
        packageDir: File,
        outputFile: File,
        importPaths: List<File> = emptyList(),
    ): CjcCompilationResult {
        val args =
            mutableListOf(
                cjcPath.toString(),
                "-p",
                packageDir.absolutePath,
                "--output-type=staticlib",
                "--no-sub-pkg",
                "-o",
                outputFile.absolutePath,
                "--diagnostic-format",
                "json",
            )
        for (path in importPaths) {
            args += "--import-path"
            args += path.absolutePath
        }

        return runCjc(args)
    }

    private fun runCjc(command: List<String>): CjcCompilationResult {
        val identity = SdkToolchainIdentity.resolve()
        val timeoutSeconds =
            (
                System.getenv("CANGJIE_CJC_TIMEOUT_SECONDS")
                    ?: System.getProperty("cangjie.cjc.timeoutSeconds", "300")
            ).toLong()
        val result =
            try {
                SdkProcessRunner.run(
                    command = command,
                    timeout = Duration.ofSeconds(timeoutSeconds),
                    environment = mapOf("CANGJIE_HOME" to identity.sdkHome.toString()),
                )
            } catch (failure: SdkProcessRunner.ProcessTimeoutException) {
                throw IllegalStateException(
                    "CJC exceeded ${timeoutSeconds}s with SDK ${identity.sdkVersion ?: "unknown"} " +
                        "and CJC ${identity.cjcVersion}: ${failure.message}",
                    failure,
                )
            }
        return CjcCompilationResult(result.output, result.exitCode)
    }

    /**
     * cjc 进程执行结果。
     *
     * @property output 合并 stdout/stderr 后的文本输出。
     * @property exitCode 进程退出码。
     */
    data class CjcCompilationResult(
        /** 合并 stdout/stderr 后的文本输出。 */
        val output: String,
        /** cjc 进程退出码。 */
        val exitCode: Int,
    )
}
