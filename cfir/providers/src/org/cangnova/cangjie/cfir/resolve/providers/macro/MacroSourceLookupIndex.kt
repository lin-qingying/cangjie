package org.cangnova.cangjie.cfir.resolve.providers.macro

import com.intellij.openapi.progress.ProgressManager
import org.cangnova.cangjie.source.AbstractCjSourceElement
import org.cangnova.cangjie.source.CjLightSourceElement
import org.cangnova.cangjie.source.CjOffsetsOnlySourceElement
import org.cangnova.cangjie.source.CjPsiSourceElement
import org.cangnova.cangjie.source.CjSourceElement

/** 两种来源树合同独立：生成范围允许包装 PSI 的 LightTree，parser owns 保留原 source kind。 */
internal class MacroSourceTreeKey(
    private val kind: Kind,
    private val identity: Any?,
) {
    enum class Kind { PSI, LIGHT_TREE, PARSER_PSI, PARSER_LIGHT_TREE }

    override fun equals(other: Any?): Boolean = other is MacroSourceTreeKey && kind == other.kind && identity === other.identity

    override fun hashCode(): Int = 31 * kind.hashCode() + System.identityHashCode(identity)
}

internal fun generatedSourceTreeKey(source: CjSourceElement): MacroSourceTreeKey? =
    when (source) {
        is CjPsiSourceElement -> {
            source.psi.containingFile?.let { MacroSourceTreeKey(MacroSourceTreeKey.Kind.PSI, it) }
        }

        is CjLightSourceElement -> {
            source
                .unwrapToCjPsiSourceElement()
                ?.psi
                ?.containingFile
                ?.let { MacroSourceTreeKey(MacroSourceTreeKey.Kind.PSI, it) }
                ?: MacroSourceTreeKey(MacroSourceTreeKey.Kind.LIGHT_TREE, source.treeStructure)
        }

        else -> {
            null
        }
    }

internal fun parserSourceTreeKey(source: AbstractCjSourceElement?): MacroSourceTreeKey? =
    when (source) {
        is CjPsiSourceElement -> MacroSourceTreeKey(MacroSourceTreeKey.Kind.PARSER_PSI, source.psi.containingFile)
        is CjLightSourceElement -> MacroSourceTreeKey(MacroSourceTreeKey.Kind.PARSER_LIGHT_TREE, source.treeStructure)
        else -> null
    }

/** 每个精确 source 的 parser 事实；不同 map 的宿主映射冲突必须保留。 */
internal data class MacroParserDiagnosticOrigin(
    val surfaceId: Long,
    val sourceMap: MacroParserDiagnosticSourceMap,
    val fallbackToSurface: Boolean,
)

/** registry 实际注册表的完整不可变查询产品，不保留普通查询结果。 */
internal class MacroSourceLookupIndex private constructor(
    val revision: Long,
    val generatedOrigins: Map<AbstractCjSourceElement, Set<Long>>,
    val parserOrigins: Map<AbstractCjSourceElement, List<MacroParserDiagnosticOrigin>>,
    val preservedSources: Set<AbstractCjSourceElement>,
    private val rangesByTree: Map<MacroSourceTreeKey, RangeIndex>,
    private val globalRanges: RangeIndex,
    private val parserByTree: Map<MacroSourceTreeKey, List<MacroParserDiagnosticOrigin>>,
) {
    /** 同树最窄包含范围；无锚点 offsets-only 使用原全局域，并保留全部等宽来源。 */
    fun originSurfaceId(source: AbstractCjSourceElement): Long? {
        generatedOrigins[source]?.let { return it.singleOrNull() }
        val index =
            when (source) {
                is CjSourceElement -> generatedSourceTreeKey(source)?.let(rangesByTree::get) ?: return null
                is CjOffsetsOnlySourceElement -> globalRanges
                else -> return null
            }
        return index.origins(source.startOffset, source.endOffset).singleOrNull()
    }

    /** 精确记录不在这里过滤；此索引仅替换无精确记录时的 parser 全表扫描。 */
    fun parserCandidates(source: AbstractCjSourceElement): List<MacroParserDiagnosticOrigin> =
        parserSourceTreeKey(source)?.let(parserByTree::get).orEmpty()

    private data class Range(
        val start: Int,
        val end: Int,
    )

    private data class Entry(
        val range: Range,
        val origins: Set<Long>,
    )

    private class RangeIndex(
        entries: List<Entry>,
    ) {
        private class Node(
            val entry: Entry,
            val left: Node?,
            val right: Node?,
        ) {
            val maxEnd: Int = maxOf(entry.range.end, left?.maxEnd ?: Int.MIN_VALUE, right?.maxEnd ?: Int.MIN_VALUE)
        }

        private val root: Node? =
            run {
                val sorted = entries.sortedWith(compareBy<Entry> { it.range.start }.thenBy { it.range.end })

                fun build(
                    first: Int,
                    last: Int,
                ): Node? {
                    if (first >= last) return null
                    ProgressManager.checkCanceled()
                    val middle = (first + last) ushr 1
                    return Node(sorted[middle], build(first, middle), build(middle + 1, last))
                }
                build(0, sorted.size)
            }

        fun origins(
            start: Int,
            end: Int,
        ): Set<Long> {
            var width: Int? = null
            val origins = linkedSetOf<Long>()

            fun visit(node: Node?) {
                if (node == null || node.maxEnd < end) return
                visit(node.left)
                val range = node.entry.range
                if (range.start > start) return
                if (range.end >= end) {
                    val candidateWidth = range.end - range.start
                    if (width == null || candidateWidth < width!!) {
                        width = candidateWidth
                        origins.clear()
                    }
                    if (candidateWidth == width) origins.addAll(node.entry.origins)
                }
                visit(node.right)
            }
            visit(root)
            return origins
        }
    }

    companion object {
        /** 同一个原始 map、同一个 owns 域才能合并副本；不同宿主 map 不因 surface 相同而合并。 */
        private data class ParserKey(
            val mapping: Any,
            val tree: MacroSourceTreeKey,
            val surface: Long,
            val fallback: Boolean,
        )

        fun build(
            revision: Long,
            origins: Map<AbstractCjSourceElement, Set<Long>>,
            parserOrigins: Map<AbstractCjSourceElement, List<MacroParserDiagnosticOrigin>>,
            preserved: Set<AbstractCjSourceElement>,
        ): MacroSourceLookupIndex {
            val byTree = linkedMapOf<MacroSourceTreeKey, MutableMap<Range, MutableSet<Long>>>()
            val global = linkedMapOf<Range, MutableSet<Long>>()
            for ((source, ids) in origins) {
                ProgressManager.checkCanceled()
                if (source !is CjSourceElement && source !is CjOffsetsOnlySourceElement) continue
                val range = Range(source.startOffset, source.endOffset)
                global.getOrPut(range, ::linkedSetOf).addAll(ids)
                if (source is CjSourceElement) {
                    generatedSourceTreeKey(source)?.let { tree ->
                        byTree.getOrPut(tree, ::linkedMapOf).getOrPut(range, ::linkedSetOf).addAll(ids)
                    }
                }
            }

            fun rangeIndex(ranges: Map<Range, Set<Long>>) = RangeIndex(ranges.map { (range, ids) -> Entry(range, ids.toSet()) })
            val parsers = linkedMapOf<MacroSourceTreeKey, MutableMap<ParserKey, MacroParserDiagnosticOrigin>>()
            for (records in parserOrigins.values) {
                for (record in records) {
                    ProgressManager.checkCanceled()
                    val tree = record.sourceMap.boundTreeKey() ?: continue
                    val key = ParserKey(record.sourceMap.mappingIdentity, tree, record.surfaceId, record.fallbackToSurface)
                    parsers.getOrPut(tree, ::linkedMapOf).putIfAbsent(key, record)
                }
            }
            ProgressManager.checkCanceled()
            return MacroSourceLookupIndex(
                revision,
                origins,
                parserOrigins,
                preserved,
                byTree.mapValues { rangeIndex(it.value) },
                rangeIndex(global),
                parsers.mapValues { it.value.values.toList() },
            )
        }
    }
}
