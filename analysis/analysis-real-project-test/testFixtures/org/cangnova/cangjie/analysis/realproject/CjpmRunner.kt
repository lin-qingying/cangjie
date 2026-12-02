package org.cangnova.cangjie.analysis.realproject

import org.cangnova.cangjie.utils.process.BoundedProcessRunner
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration

/**
 * 调用 SDK 自带的 cjpm，对真实项目执行 clean/build。
 *
 * cjpm 编译成功是后续 CFIR 分析的前提：项目本身没有错误时，
 * CFIR 报出的诊断/异常才可能是本仓库实现的问题。
 */
class CjpmRunner(
    private val config: RealProjectConfig,
    private val projectDir: Path,
) {
    /** 单次 cjpm 调用的结果。 */
    data class Result(
        val command: String,
        val exitCode: Int,
        val output: String,
        val durationMillis: Long,
    )

    /** 先 clean 再 build；返回两次调用的结果。 */
    fun build(): List<Result> =
        listOf(
            run(listOf("clean"), timeoutMinutes = 5),
            run(listOf("build"), timeoutMinutes = 20),
        )

    /** SDK 中需要出现在 PATH 上的目录：可执行文件 + 运行时库。 */
    private fun buildSdkPath(config: RealProjectConfig): String {
        val runtimeLib = config.cangjieHome.resolve("runtime").resolve("lib")
        val runtimeLibDirs =
            if (Files.isDirectory(runtimeLib)) {
                Files.list(runtimeLib).use { stream ->
                    stream.filter { Files.isDirectory(it) }.toList()
                }
            } else {
                emptyList()
            }
        return (
            listOf(
                config.cangjieHome.resolve("bin"),
                config.cangjieHome.resolve("tools").resolve("bin"),
            ) + runtimeLibDirs
        ).filter(Files::isDirectory)
            .joinToString(java.io.File.pathSeparator) { it.toString() }
    }

    private fun run(
        args: List<String>,
        timeoutMinutes: Long,
    ): Result {
        val command = listOf(config.cjpmExecutable.toString()) + args
        check(Files.isExecutable(config.cjpmExecutable)) {
            "cjpm 不存在或不可执行: ${config.cjpmExecutable}"
        }

        val sdkPath = buildSdkPath(config) + java.io.File.pathSeparator + System.getenv("PATH").orEmpty()
        val result =
            try {
                BoundedProcessRunner.run(
                    command = command,
                    timeout = Duration.ofMinutes(timeoutMinutes),
                    workingDirectory = projectDir,
                    environment =
                        mapOf(
                            "CANGJIE_HOME" to config.cangjieHome.toString(),
                            // cjpm 依赖 SDK 的运行时 DLL；只加 bin 会在 Windows 上报 STATUS_DLL_NOT_FOUND。
                            "PATH" to sdkPath,
                        ),
                    redirectErrorStream = true,
                    outputLimitBytes = 1024 * 1024,
                )
            } catch (failure: BoundedProcessRunner.ProcessTimeoutException) {
                val sdkVersion = System.getenv("CANGJIE_SDK_VERSION") ?: "unknown"
                val cjcVersion = System.getenv("CANGJIE_CJC_VERSION") ?: "unknown"
                error(
                    "cjpm timed out after ${timeoutMinutes}min with SDK $sdkVersion at ${config.cangjieHome} " +
                        "and CJC $cjcVersion in $projectDir. ${failure.message}",
                )
            }

        return Result(
            command = command.joinToString(" "),
            exitCode = result.exitCode,
            output = result.stdout,
            durationMillis = result.elapsed.toMillis(),
        )
    }
}
