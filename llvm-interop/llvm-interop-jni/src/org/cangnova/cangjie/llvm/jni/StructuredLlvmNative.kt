package org.cangnova.cangjie.llvm.jni

import org.cangnova.cangjie.llvm.api.LlvmBackendUnavailableException
import org.cangnova.cangjie.llvm.api.LlvmStructuredModuleArtifacts
import org.cangnova.cangjie.llvm.api.LlvmStructuredModuleEmissionOptions
import org.cangnova.cangjie.llvm.api.LlvmStructuredModuleEmitter
import org.cangnova.cangjie.llvm.api.plan.LlvmEmissionOptionsCodec
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlan
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlanCodec
import org.cangnova.cangjie.llvm.api.plan.PlanType
import org.cangnova.cangjie.llvm.api.plan.PlanTypeId
import org.cangnova.cangjie.llvm.api.plan.PlanTypeKind
import org.cangnova.cangjie.llvm.api.plan.PlanTypeLayout

/** Module-batched entry point for the structured LLVM construction protocol. */
object StructuredLlvmNative : LlvmStructuredModuleEmitter {
    override fun emitModule(
        plan: LlvmModulePlan,
        options: LlvmStructuredModuleEmissionOptions,
    ): LlvmStructuredModuleArtifacts = emitModuleFromPlan(LlvmModulePlanCodec.encode(plan), options)

    /** 在同一原生 Module 上构建、验证、优化并生成请求的字节产物，不重新解析 IR 或 bitcode。 */
    fun emitModuleFromPlan(
        plan: ByteArray,
        options: LlvmStructuredModuleEmissionOptions,
    ): LlvmStructuredModuleArtifacts {
        if (!LlvmNative.isAvailable) {
            throw LlvmBackendUnavailableException(
                "Structured LLVM emission is unavailable: ${LlvmNative.loadDiagnostics}",
            )
        }
        val raw = emitModuleFromPlanNative(plan, LlvmEmissionOptionsCodec.encode(options))
        check(raw.size == 3 && raw[0].isNotEmpty()) { "invalid native emission artifacts" }
        check(raw[1].isNotEmpty() == options.emitBitcode && raw[2].isNotEmpty() == options.emitObjectCode) {
            "native emission artifacts differ from the request"
        }
        return LlvmStructuredModuleArtifacts(
            raw[0].toString(Charsets.UTF_8),
            if (options.emitBitcode) raw[1] else null,
            if (options.emitObjectCode) raw[2] else null,
        )
    }

    /** Builds a module directly with LLVM's C++ IRBuilder and returns UTF-8 IR and bitcode bytes. */
    fun buildModuleFromPlan(plan: ByteArray): Array<ByteArray> {
        if (!LlvmNative.isAvailable) {
            throw LlvmBackendUnavailableException(
                "Structured LLVM construction is unavailable: ${LlvmNative.loadDiagnostics}",
            )
        }
        return buildModuleFromPlanNative(plan)
    }

    /**
     * Query fixed-size types in one native call using the explicit target DataLayout.
     * Void has no storage and is omitted. No native pointers escape this call.
     */
    fun queryTypeLayouts(
        dataLayout: String,
        types: List<PlanType>,
    ): Map<PlanTypeId, PlanTypeLayout> {
        require(dataLayout.isNotBlank()) { "an explicit target DataLayout is required" }
        if (!LlvmNative.isAvailable) {
            throw LlvmBackendUnavailableException("LLVM type layout queries are unavailable: ${LlvmNative.loadDiagnostics}")
        }
        val plan =
            LlvmModulePlan(
                moduleName = "type_layout_query",
                targetTriple = "",
                dataLayout = dataLayout,
                types = types,
                functions = emptyList(),
            )
        val raw = queryTypeLayoutsNative(LlvmModulePlanCodec.encode(plan))
        var cursor = 0
        val result = linkedMapOf<PlanTypeId, PlanTypeLayout>()
        for (type in types.filter { it.kind != PlanTypeKind.VOID }) {
            check(raw.size - cursor >= 4 && raw[cursor++] == type.id.value.toLong()) { "invalid native type layout identity" }
            val size = raw[cursor++]
            val align = raw[cursor++]
            val count = raw[cursor++]
            val expected = if (type.kind == PlanTypeKind.STRUCT) type.elements.size else 0
            check(
                size >= 0 && align > 0 && align and (align - 1) == 0L &&
                    count == expected.toLong() && raw.size - cursor >= expected,
            ) { "invalid native type layout record" }
            val offsets = List(expected) { raw[cursor++] }
            check(offsets.all { it in 0..size } && offsets.zipWithNext().all { (a, b) -> a <= b }) {
                "invalid native field offsets"
            }
            result[type.id] = PlanTypeLayout(size, align, offsets)
        }
        check(cursor == raw.size) { "unexpected trailing native layout data" }
        return result
    }

    @JvmStatic
    private external fun queryTypeLayoutsNative(plan: ByteArray): LongArray

    @JvmStatic
    private external fun buildModuleFromPlanNative(plan: ByteArray): Array<ByteArray>

    @JvmStatic
    private external fun emitModuleFromPlanNative(
        plan: ByteArray,
        options: ByteArray,
    ): Array<ByteArray>
}
