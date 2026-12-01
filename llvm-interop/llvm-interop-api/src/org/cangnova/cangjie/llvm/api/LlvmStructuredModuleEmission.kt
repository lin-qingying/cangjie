package org.cangnova.cangjie.llvm.api

import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlan
import java.nio.file.Files
import java.nio.file.Path

/** 结构化原生发射的高级边界；实现负责持有并释放会话，不向调用方暴露 LLVM 句柄。 */
interface LlvmStructuredModuleEmitter {
    fun emitModule(
        plan: LlvmModulePlan,
        options: LlvmStructuredModuleEmissionOptions,
    ): LlvmStructuredModuleArtifacts
}

/**
 * 结构化模块的原生发射请求。
 *
 * Module 构建、验证、PassBuilder 优化和 TargetMachine 发射共用一个原生上下文。
 * 目标机器参数用于优化和发射，不携带原生句柄；对象发射必须显式指定目标。
 */
data class LlvmStructuredModuleEmissionOptions(
    val requiredLlvmMajorVersion: Int,
    val target: LlvmTargetMachineOptions? = null,
    val pipeline: LlvmPassPipeline? = null,
    val verifyEach: Boolean = true,
    val emitBitcode: Boolean = true,
    val emitObjectCode: Boolean = false,
) {
    init {
        require(requiredLlvmMajorVersion > 0) { "an explicit LLVM major version is required" }
        require(!emitObjectCode || target != null) { "object emission requires an explicit target machine" }
        target?.let {
            require(it.targetTriple.isNotBlank() && it.targetTriple.none { c -> c.code == 0 }) { "invalid target triple" }
            require(it.cpu.isNotBlank() && it.cpu.none { c -> c.code == 0 }) { "invalid target CPU" }
            require(it.features.none { c -> c.code == 0 }) { "invalid target features" }
        }
        require(pipeline?.pipelineText?.none { it.code == 0 } != false) { "invalid optimization pipeline" }
    }
}

/** 原生会话释放后仍可独立使用的发射产物；字节数组在边界两侧均防御性复制。 */
class LlvmStructuredModuleArtifacts(
    val ir: String,
    bitcode: ByteArray?,
    objectCode: ByteArray?,
) {
    private val bitcodeStorage = bitcode?.copyOf()
    private val objectStorage = objectCode?.copyOf()

    val bitcode: ByteArray? get() = bitcodeStorage?.copyOf()
    val objectCode: ByteArray? get() = objectStorage?.copyOf()

    /** 将已发射的 bitcode 写入调用方指定的路径，不重新构建或解析模块。 */
    fun writeBitcodeFile(path: Path) {
        Files.write(path, checkNotNull(bitcodeStorage) { "bitcode was not requested" })
    }

    /** 将已发射的目标文件字节写入路径；会话释放不影响文件内容。 */
    fun writeObjectFile(path: Path) {
        Files.write(path, checkNotNull(objectStorage) { "object code was not requested" })
    }
}
