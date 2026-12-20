package org.cangnova.cangjie.cfir.serialization.deserialize

import PackageFormat.SemaTy
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentHashMapOf
import kotlinx.collections.immutable.toPersistentMap
import java.util.Collections
import java.util.concurrent.atomic.AtomicReference

/**
 * 一个请求的不可变 metadata 授权投影。
 *
 * lookup 仅包含本请求的真实闭包，持久节点可与其他请求共享；迭代顺序独立保存为原固定点的
 * 紧凑索引，不能用共享 lookup 的旧插入顺序替换本次请求顺序。这里不持有最新 registry。
 */
private class CjoSourceMetadataProjection<K : Any, V : Any>(
    private val lookup: PersistentMap<K, V>,
    private val order: IntArray,
    private val keyAt: (Int) -> K,
) : AbstractMap<K, V>() {
    override val size: Int get() = order.size

    override fun get(key: K): V? = lookup[key]

    override fun containsKey(key: K): Boolean = lookup.containsKey(key)

    override val entries: Set<Map.Entry<K, V>> =
        object : AbstractSet<Map.Entry<K, V>>() {
            override val size: Int get() = order.size

            override fun iterator(): Iterator<Map.Entry<K, V>> =
                object : Iterator<Map.Entry<K, V>> {
                    private var position = 0

                    override fun hasNext(): Boolean = position < order.size

                    override fun next(): Map.Entry<K, V> {
                        if (!hasNext()) throw NoSuchElementException()
                        val key = keyAt(order[position++])
                        return java.util.AbstractMap.SimpleImmutableEntry(key, lookup.getValue(key))
                    }
                }
        }
}

/** 同包目录只共享不可变查找节点，不缓存 root、权限结论、CFIR 或失败的绑定产品。 */
private class CjoSourceMetadataProjectionPool<K : Any, V : Any>(
    private val indexOf: (K) -> Int,
    private val keyAt: (Int) -> K,
) {
    private val anchor = AtomicReference(persistentHashMapOf<K, V>())

    fun project(values: Map<K, V>): Map<K, V> {
        val previous = anchor.get()
        val lookup: PersistentMap<K, V> =
            if (values.size == previous.size && values.all { (key, value) -> previous[key] === value }) {
                previous
            } else {
                // 小请求独立构造；不能让 primitive 查询迫使下一个大闭包重新复制共同 metadata。
                val base: PersistentMap<K, V> = if (values.size.toLong() * 2 < previous.size) persistentHashMapOf() else previous
                val builder = base.builder()
                for (key in base.keys) if (key !in values) builder.remove(key)
                values.forEach { (key, value) -> if (builder[key] !== value) builder[key] = value }
                builder.build().also { built ->
                    check(built.size == values.size)
                    if (values.size.toLong() * 2 >= previous.size) anchor.set(built)
                }
            }
        val order = IntArray(values.size)
        values.keys.forEachIndexed { index, key -> order[index] = indexOf(key) }
        return CjoSourceMetadataProjection(lookup, order, keyAt)
    }
}

/** 同一 loaded package 的目录版本共用存储；每次投影仍按自己的精确授权集合与顺序重建。 */
internal class CjoSourceMetadataProjectionPools {
    private val declarations = CjoSourceMetadataProjectionPool<UInt, CjoSourceOwnedDeclaration>({ it.toInt() }, { it.toUInt() })
    private val functions =
        CjoSourceMetadataProjectionPool<CjoSourceFunctionIdentity, CjoSourceOwnedFunction>(
            { it.tablePosition },
            ::CjoSourceFunctionIdentity,
        )
    private val patterns = CjoSourceMetadataProjectionPool<Int, CjoSourceOwnedPattern>({ it }, { it })
    private val types = CjoSourceMetadataProjectionPool<UInt, SemaTy>({ it.toInt() }, { it.toUInt() })

    fun declarations(values: Map<UInt, CjoSourceOwnedDeclaration>): Map<UInt, CjoSourceOwnedDeclaration> = declarations.project(values)

    fun functions(values: Map<CjoSourceFunctionIdentity, CjoSourceOwnedFunction>): Map<CjoSourceFunctionIdentity, CjoSourceOwnedFunction> =
        functions.project(values)

    fun patterns(values: Map<Int, CjoSourceOwnedPattern>): Map<Int, CjoSourceOwnedPattern> = patterns.project(values)

    fun types(values: Map<UInt, SemaTy>): Map<UInt, SemaTy> = types.project(values)
}

/** 已冻结投影直接包装；普通调用方提供的可变 Map 仍必须完整冻结。 */
internal fun <K : Any, V : Any> freezeSourceMetadataMap(values: Map<K, V>): Map<K, V> =
    Collections.unmodifiableMap(
        if (values is CjoSourceMetadataProjection<*, *> || values is PersistentMap<*, *>) values else values.toPersistentMap(),
    )
