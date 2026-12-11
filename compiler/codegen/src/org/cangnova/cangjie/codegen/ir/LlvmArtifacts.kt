package org.cangnova.cangjie.codegen.ir

/**
 * 单个 LLVM module 的 codegen 产物。
 */
data class LlvmModuleArtifact(
    /**
     * LLVM module 名称。
     */
    val name: String,
    /**
     * 完整 LLVM IR 文本。
     */
    val ir: String,
    /**
     * 可选 LLVM bitcode 字节。
     */
    val bitcode: ByteArray? = null,
    /**
     * 可选目标 object code 字节。
     */
    val objectCode: ByteArray? = null,
)

