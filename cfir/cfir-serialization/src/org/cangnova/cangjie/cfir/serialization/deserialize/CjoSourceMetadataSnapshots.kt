package org.cangnova.cangjie.cfir.serialization.deserialize

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentHashMapOf
import kotlinx.collections.immutable.persistentListOf
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirVariable
import org.cangnova.cangjie.cfir.expressions.CfirConstantValue
import org.cangnova.cangjie.cfir.source.CfirSourceFunctionContext
import org.cangnova.cangjie.cfir.source.CfirSourceImportedFunctionHeader
import org.cangnova.cangjie.cfir.source.CfirSourceMetadataSnapshots
import java.util.Collections
import java.util.IdentityHashMap

/** 声明、函数和变量均按真实对象身份编码，不能以 name、equals 或 wire alias 合并。 */
private class MetadataIdentity(
    val value: Any,
) {
    override fun equals(other: Any?): Boolean = other is MetadataIdentity && value === other.value

    override fun hashCode(): Int = System.identityHashCode(value)
}

/** 当前图的不可变身份键域；目录、值和原迭代顺序都来自同一冻结快照。 */
private class MetadataIdentitySnapshot<K : Any, V>(
    private val identities: PersistentMap<MetadataIdentity, Int>,
    private val keyDirectory: List<Any>,
    private val lookup: PersistentMap<Int, V>,
    private val order: IntArray,
) : AbstractMap<K, V>() {
    override val size: Int get() = order.size

    override fun containsKey(key: K): Boolean = identities[MetadataIdentity(key)]?.let(lookup::containsKey) == true

    override fun get(key: K): V? = identities[MetadataIdentity(key)]?.let(lookup::get)

    override val entries: Set<Map.Entry<K, V>> =
        object : AbstractSet<Map.Entry<K, V>>() {
            override val size: Int get() = order.size

            override fun iterator(): Iterator<Map.Entry<K, V>> =
                object : Iterator<Map.Entry<K, V>> {
                    private var position = 0

                    override fun hasNext(): Boolean = position < order.size

                    override fun next(): Map.Entry<K, V> {
                        if (!hasNext()) throw NoSuchElementException()
                        val identity = order[position++]

                        // id 只由本次 typed 输入分配，lookup 的键域与 order 已在冻结时一致核验。
                        @Suppress("UNCHECKED_CAST")
                        val key = keyDirectory[identity] as K
                        return java.util.AbstractMap.SimpleImmutableEntry(key, lookup.getValue(identity))
                    }
                }
        }
}

/**
 * 共同事务的 CFIR metadata 工作存储。
 *
 * 每个根从上次完成存储 fork，旧图只持有不可变投影；本对象随 CompletedGraph 一同提交或回滚，
 * 不能让失败根的 provisional 对象成为下一根的共享锚点。
 */
internal class CjoSourceMetadataSnapshots private constructor(
    previous: CjoSourceMetadataSnapshots?,
) : CfirSourceMetadataSnapshots {
    constructor() : this(null)

    private var identities: PersistentMap<MetadataIdentity, Int> = previous?.identities ?: persistentHashMapOf()
    private var keys: PersistentList<Any> = previous?.keys ?: persistentListOf()
    private var ownerAnchor: PersistentMap<Int, CfirDeclaration?> = previous?.ownerAnchor ?: persistentHashMapOf()
    private var contextAnchor: PersistentMap<Int, CfirSourceFunctionContext> = previous?.contextAnchor ?: persistentHashMapOf()
    private var headerAnchor: PersistentMap<Int, CfirSourceImportedFunctionHeader> = previous?.headerAnchor ?: persistentHashMapOf()
    private var constantAnchor: PersistentMap<Int, CfirConstantValue> = previous?.constantAnchor ?: persistentHashMapOf()
    private var unloadedAnchor: PersistentMap<Int, Unit> = previous?.unloadedAnchor ?: persistentHashMapOf()
    private var canonicalContexts: PersistentMap<Int, CfirSourceFunctionContext> = previous?.canonicalContexts ?: persistentHashMapOf()

    fun fork(): CjoSourceMetadataSnapshots = CjoSourceMetadataSnapshots(this)

    private fun identity(key: Any): Int {
        val wrapped = MetadataIdentity(key)
        identities[wrapped]?.let { return it }
        val index = keys.size
        identities = identities.put(wrapped, index)
        keys = keys.add(key)
        return index
    }

    /** 同一个 saved F 只建立一份实际词法语境；完成根不得取得另一份 owner/outer 身份。 */
    fun functionContext(
        function: CfirCallableDeclaration,
        declaration: CfirDeclaration?,
        outer: CfirCallableDeclaration?,
    ): CfirSourceFunctionContext {
        val index = identity(function)
        canonicalContexts[index]?.let { context ->
            check(context.declarationContext === declaration && context.outerFunction === outer) {
                "A saved function cannot acquire a different lexical metadata context"
            }
            return context
        }
        val context = CfirSourceFunctionContext(declaration, outer)
        canonicalContexts = canonicalContexts.put(index, context)
        return context
    }

    private fun <K : Any, V> snapshot(
        values: Map<K, V>,
        previous: PersistentMap<Int, V>,
        update: (PersistentMap<Int, V>) -> Unit,
    ): Map<K, V> {
        val indexed = LinkedHashMap<Int, V>()
        val order = IntArray(values.size)
        values.entries.forEachIndexed { position, entry ->
            val index = identity(entry.key)
            order[position] = index
            indexed[index] = entry.value
        }
        val base: PersistentMap<Int, V> = if (values.size.toLong() * 2 < previous.size) persistentHashMapOf() else previous
        val builder = base.builder()
        for (index in base.keys) if (index !in indexed) builder.remove(index)
        indexed.forEach { (index, value) ->
            if (!builder.containsKey(index) || builder[index] !== value) builder[index] = value
        }
        val lookup = builder.build()
        check(lookup.size == values.size)
        if (values.size.toLong() * 2 >= previous.size) update(lookup)
        return Collections.unmodifiableMap(MetadataIdentitySnapshot<K, V>(identities, keys, lookup, order))
    }

    override fun owners(values: Map<CfirDeclaration, CfirDeclaration?>): Map<CfirDeclaration, CfirDeclaration?> =
        snapshot(values, ownerAnchor) { ownerAnchor = it }

    override fun contexts(
        values: Map<CfirCallableDeclaration, CfirSourceFunctionContext>,
    ): Map<CfirCallableDeclaration, CfirSourceFunctionContext> = snapshot(values, contextAnchor) { contextAnchor = it }

    override fun headers(
        values: Map<CfirCallableDeclaration, CfirSourceImportedFunctionHeader>,
    ): Map<CfirCallableDeclaration, CfirSourceImportedFunctionHeader> = snapshot(values, headerAnchor) { headerAnchor = it }

    override fun constants(values: Map<CfirVariable, CfirConstantValue>): Map<CfirVariable, CfirConstantValue> =
        snapshot(values, constantAnchor) { constantAnchor = it }

    override fun unloadedBodies(values: Set<CfirCallableDeclaration>): Set<CfirCallableDeclaration> {
        val entries = IdentityHashMap<CfirCallableDeclaration, Unit>().apply { values.forEach { put(it, Unit) } }
        val frozen = snapshot(entries, unloadedAnchor) { unloadedAnchor = it }
        return Collections.unmodifiableSet(frozen.keys)
    }
}
