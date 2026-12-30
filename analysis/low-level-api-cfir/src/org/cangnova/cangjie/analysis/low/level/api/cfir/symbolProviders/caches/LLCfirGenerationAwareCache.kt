package org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders.caches

import org.cangnova.cangjie.cfir.caches.CfirCache
import org.cangnova.cangjie.cfir.caches.CfirCacheInternals
import org.cangnova.cangjie.cfir.caches.cfirCachesFactory
import org.cangnova.cangjie.cfir.session.CfirSession

/**
 * 源码与宏快照在同一 session 内换代时，符号缓存必须随实际发布代次整体换代。
 * 原缓存工厂继续拥有递归计算和条件写入协议；这里只管理代次，旧值不能冒充新树的声明。
 */
internal class LLCfirGenerationAwareCache<K : Any, V, CONTEXT>(
    session: CfirSession,
    private val modificationCount: () -> Long,
    compute: (K, CONTEXT) -> V,
) : CfirCache<K, V, CONTEXT>() {
    private class Generation<K : Any, V, CONTEXT>(
        val count: Long,
        val cache: CfirCache<K, V, CONTEXT>,
    )

    private val createCache = { session.cfirCachesFactory.createCache(compute) }

    @Volatile
    private var generation: Generation<K, V, CONTEXT>? = null

    private fun currentCache(): CfirCache<K, V, CONTEXT> {
        val count = modificationCount()
        generation?.takeIf { it.count == count }?.let { return it.cache }
        return synchronized(this) {
            val currentCount = modificationCount()
            generation?.takeIf { it.count == currentCount }?.cache
                ?: Generation(currentCount, createCache()).also { generation = it }.cache
        }
    }

    override fun getValue(key: K, context: CONTEXT): V = currentCache().getValue(key, context)

    override fun getValueCachingIf(key: K, context: CONTEXT, shouldCache: (Any?) -> Boolean): V =
        currentCache().getValueCachingIf(key, context, shouldCache)

    override fun getValueIfComputed(key: K): V? = currentCache().getValueIfComputed(key)

    @CfirCacheInternals
    override val cachedValues: Collection<V>
        get() = currentCache().cachedValues
}
