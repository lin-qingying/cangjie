package org.cangnova.cangjie.llvm.api.plan

/** Stable, backend-neutral type references used by the structured LLVM construction protocol. */
data class PlanTypeId(
    val value: Int,
)

/** Stable IDs are local to one module plan and never represent native pointers. */
data class PlanValueId(
    val value: Int,
)

data class PlanBlockId(
    val value: Int,
)

enum class PlanTypeKind {
    VOID,
    INTEGER,
    FLOAT,
    DOUBLE,
    POINTER,
    ARRAY,
    STRUCT,
}

data class PlanType(
    val id: PlanTypeId,
    val kind: PlanTypeKind,
    val bitWidth: Int = 0,
    val name: String? = null,
    val elements: List<PlanTypeId> = emptyList(),
    val arrayLength: Int = 0,
    /** LLVM pointer address space; zero for all non-pointer types. */
    val addressSpace: Int = 0,
)

data class PlanParameter(
    val name: String,
    val type: PlanTypeId,
    val value: PlanValueId,
    val noUndef: Boolean = false,
    val alignment: Int = 0,
)

/** 模块内的直接调用从目标函数继承调用约定。 */
enum class PlanCallingConvention { C, FAST, COLD }

data class PlanFunction(
    val name: String,
    val returnType: PlanTypeId,
    val parameters: List<PlanParameter>,
    val blocks: List<PlanBlock>,
    val metadata: List<PlanMetadataAttachment> = emptyList(),
    val callingConvention: PlanCallingConvention = PlanCallingConvention.C,
    val noUnwind: Boolean = false,
    val dsoLocal: Boolean = false,
    val internalLinkage: Boolean = false,
)

data class PlanBlock(
    val id: PlanBlockId,
    val name: String,
    val instructions: List<PlanInstruction>,
)

enum class PlanGlobalLinkage {
    EXTERNAL,
    INTERNAL,
    PRIVATE,
    LINK_ONCE_ODR,
}

enum class PlanGlobalVisibility {
    DEFAULT,
    HIDDEN,
    PROTECTED,
}

/** LLVM string attributes, independent of function attributes. */
data class PlanGlobalAttribute(
    val name: String,
    val value: String = "",
)

/** A global has at most one initializer, or is an external declaration. */
data class PlanGlobal(
    val name: String,
    val type: PlanTypeId,
    val mutable: Boolean,
    val initializerBits: Long?,
    val linkage: PlanGlobalLinkage = PlanGlobalLinkage.EXTERNAL,
    val visibility: PlanGlobalVisibility = PlanGlobalVisibility.DEFAULT,
    val alignment: Long = 0,
    val initializerFunctionIndex: Int? = null,
    val initializerConstantIndex: Int? = null,
    val attributes: List<PlanGlobalAttribute> = emptyList(),
    /** Named layout type used to construct CJNative RelatedType metadata. */
    val relatedType: PlanTypeId? = null,
    val unnamedAddress: Boolean = false,
    val metadata: List<PlanMetadataAttachment> = emptyList(),
)

/** Child indices refer only to earlier entries, so the constant table is acyclic. */
enum class PlanConstantKind {
    BITS,
    AGGREGATE,
    FUNCTION_ADDRESS,
    GLOBAL_ADDRESS,

    /** CJNative64 short GC bitmap stored as a tagged native pointer, never a managed reference. */
    TAGGED_NATIVE_POINTER,

    /** 原生指针数组中某个元素的常量地址，bits 为元素索引，references 为全局符号索引。 */
    GLOBAL_ARRAY_ELEMENT_ADDRESS,
    /** 将静态全局对象的原生地址显式转换为托管地址空间。 */
    MANAGED_GLOBAL_ADDRESS,
}

data class PlanConstant(
    val type: PlanTypeId,
    val kind: PlanConstantKind,
    val bits: Long = 0,
    val references: List<Int> = emptyList(),
)

enum class PlanOpcode {
    INTEGER_CONSTANT,
    ADD,
    SUBTRACT,
    MULTIPLY,
    RETURN,
    RETURN_VOID,
    AND,
    OR,
    XOR,
    SHL,
    ASHR,
    LSHR,
    ICMP_EQ,
    ICMP_NE,
    ICMP_SLT,
    ICMP_SLE,
    ICMP_SGT,
    ICMP_SGE,
    ICMP_ULT,
    ICMP_ULE,
    ICMP_UGT,
    ICMP_UGE,
    BRANCH,
    CONDITIONAL_BRANCH,
    PHI,
    SDIV,
    UDIV,
    SREM,
    UREM,
    TRUNC,
    ZEXT,
    SEXT,
    BITCAST,
    SELECT,
    NEG,
    BIT_NOT,
    LOGICAL_NOT,
    IDENTITY,

    /** SignedInteger payload carries the raw IEEE 754 bits, not a numeric integer. */
    FLOAT_CONSTANT,
    FNEG,
    FADD,
    FSUB,
    FMUL,
    FDIV,
    FREM,
    FCMP_OEQ,
    FCMP_UNE,
    FCMP_OLT,
    FCMP_OLE,
    FCMP_OGT,
    FCMP_OGE,
    FPTRUNC,
    FPEXT,
    SITOFP,
    UITOFP,
    FPTOSI,
    FPTOUI,
    NULL_POINTER,
    PTRTOINT,
    INTTOPTR,
    ALLOCA,
    LOAD,
    STORE,
    GEP,
    INBOUNDS_GEP,
    CALL,

    /** Produces an opaque pointer to a function in the module table. */
    FUNCTION_ADDRESS,

    /** Operands: callee SSA value, return type, then (parameter type, argument value) pairs. */
    INDIRECT_CALL,
    GLOBAL_ADDRESS,
    ZERO_AGGREGATE,
    EXTRACT_VALUE,
    INSERT_VALUE,
    CONSTANT,
    /** LLVM saturating floating-to-integer intrinsics, including NaN and infinities. */
    FPTOSI_SAT,
    FPTOUI_SAT,

    /** Convert between LLVM pointer address spaces without changing the pointee. */
    ADDRSPACECAST,
    /** 两个字节窗口的首个差异位置，或窗口中指定字节的首次出现位置。未命中时返回 32。 */
    BYTE_COMPARE_32,
    BYTE_INDEX_32,
    UNREACHABLE,
    ;

    val isIntegerComparison: Boolean
        get() = this in ICMP_EQ..ICMP_UGE

    val isFloatComparison: Boolean
        get() = this in FCMP_OEQ..FCMP_OGE

    val isTerminator: Boolean
        get() = this == RETURN || this == RETURN_VOID || this == BRANCH || this == CONDITIONAL_BRANCH || this == UNREACHABLE
}

sealed interface PlanOperand {
    data class Constant(
        val index: Int,
    ) : PlanOperand

    data class Global(
        val index: Int,
    ) : PlanOperand

    /** Index in the module function table; independent of display names. */
    data class Function(
        val index: Int,
    ) : PlanOperand

    /** Explicit pointee type for operations on opaque pointers. */
    data class Type(
        val id: PlanTypeId,
    ) : PlanOperand

    data class Block(
        val id: PlanBlockId,
    ) : PlanOperand

    data class Value(
        val id: PlanValueId,
    ) : PlanOperand

    data class SignedInteger(
        val value: Long,
    ) : PlanOperand
}

data class PlanInstruction(
    val result: PlanValueId?,
    val resultType: PlanTypeId?,
    val opcode: PlanOpcode,
    val operands: List<PlanOperand>,
    /** 仅直接调用使用，参数序号从零开始。 */
    val tailCall: Boolean = false,
    val noUndefArguments: List<Int> = emptyList(),
)

data class LlvmModulePlan(
    val protocolVersion: Int = LlvmModulePlanCodec.CURRENT_VERSION,
    val moduleName: String,
    val targetTriple: String,
    val dataLayout: String,
    val types: List<PlanType>,
    val functions: List<PlanFunction>,
    val globals: List<PlanGlobal> = emptyList(),
    val constants: List<PlanConstant> = emptyList(),
    /** Ordered function indices for automatic module initialization. */
    val initializerFunctions: List<Int> = emptyList(),
    val metadata: List<PlanMetadata> = emptyList(),
    val namedMetadata: List<PlanNamedMetadata> = emptyList(),
) {
    fun validate() = LlvmModulePlanValidator.validate(this)
}
