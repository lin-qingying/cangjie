package org.cangnova.cangjie.llvm.jni

import org.cangnova.cangjie.llvm.api.LlvmBackendUnavailableException

/** Module-batched entry point for the structured LLVM construction protocol. */
object StructuredLlvmNative {
    /** Builds a module directly with LLVM's C++ IRBuilder and returns UTF-8 IR and bitcode bytes. */
    fun buildModuleFromPlan(plan: ByteArray): Array<ByteArray> {
        if (!LlvmNative.isAvailable) {
            throw LlvmBackendUnavailableException(
                "Structured LLVM construction is unavailable: ${LlvmNative.loadDiagnostics}",
            )
        }
        return buildModuleFromPlanNative(plan)
    }

    @JvmStatic
    private external fun buildModuleFromPlanNative(plan: ByteArray): Array<ByteArray>
}
