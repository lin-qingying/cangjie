package org.cangnova.cangjie.llvm.api.plan

/** Target-specific allocation layout. Struct offsets are relative to the struct start. */
data class PlanTypeLayout(
    val allocationSize: Long,
    val abiAlignment: Long,
    val fieldOffsets: List<Long>,
)
