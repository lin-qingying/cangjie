package org.cangnova.cangjie.llvm.api.plan

/** 元数据身份只在当前 Module Plan 内有效，不表示 LLVM 原生指针。 */
data class PlanMetadataId(
    val value: Int,
)

/** LLVM 元数据的有类型表达；元组引用先前节点，构成可共享的无环图。 */
sealed interface PlanMetadata {
    data class StringValue(
        val value: String,
    ) : PlanMetadata

    data class ConstantValue(
        val constantIndex: Int,
    ) : PlanMetadata

    /** null 对应 LLVM 空元数据操作数，空列表对应 !{}。distinct 不参与结构合并。 */
    data class Tuple(
        val operands: List<PlanMetadataId?>,
        val distinct: Boolean = false,
    ) : PlanMetadata
}

/** GlobalObject 上的元数据附件，根节点必须为元组；同一名称可关联多个节点。 */
data class PlanMetadataAttachment(
    val name: String,
    val node: PlanMetadataId,
)

/** 模块级命名元数据；保留元组的顺序及重复引用，与 LLVM NamedMDNode 语义一致。 */
data class PlanNamedMetadata(
    val name: String,
    val nodes: List<PlanMetadataId>,
)

/**
 * 为 lowering 构建稳定的元数据表。
 * 普通字符串、常量和元组合并相同结构；distinct 元组始终分配独立身份。
 */
class PlanMetadataTableBuilder {
    private val entries = mutableListOf<PlanMetadata>()
    private val interned = linkedMapOf<PlanMetadata, PlanMetadataId>()

    fun string(value: String): PlanMetadataId = intern(PlanMetadata.StringValue(value))

    fun constant(index: Int): PlanMetadataId {
        require(index >= 0) { "negative metadata constant index" }
        return intern(PlanMetadata.ConstantValue(index))
    }

    fun tuple(
        operands: List<PlanMetadataId?>,
        distinct: Boolean = false,
    ): PlanMetadataId {
        require(operands.all { it == null || it.value in entries.indices }) { "unknown metadata operand" }
        val tuple = PlanMetadata.Tuple(operands.toList(), distinct)
        return if (distinct) append(tuple) else intern(tuple)
    }

    fun build(): List<PlanMetadata> = entries.toList()

    private fun intern(value: PlanMetadata): PlanMetadataId = interned.getOrPut(value) { append(value) }

    private fun append(value: PlanMetadata): PlanMetadataId = PlanMetadataId(entries.size).also { entries += value }
}
