package org.cangnova.cangjie.llvm.jni

import org.cangnova.cangjie.llvm.api.LlvmBackendUnavailableException

/** Module-batched entry point for the structured LLVM construction protocol. */
object StructuredLlvmNative {
    init {
        if (!LlvmNative.isAvailable) {
            throw LlvmBackendUnavailableException(
                "Structured LLVM construction is unavailable: ${LlvmNative.loadDiagnostics}",
            )
        }
    }

    /** Builds a module directly with LLVM's C++ IRBuilder and returns UTF-8 IR and bitcode bytes. */
    @JvmStatic
    external fun buildModuleFromPlan(plan: ByteArray): Array<ByteArray>
}
