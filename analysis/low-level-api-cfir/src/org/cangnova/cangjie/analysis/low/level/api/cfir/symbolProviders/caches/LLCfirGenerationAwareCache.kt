package org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders.caches

import com.intellij.openapi.progress.ProgressManager
import org.cangnova.cangjie.cfir.caches.CfirCache
import org.cangnova.cangjie.cfir.caches.CfirCacheInternals
import org.cangnova.cangjie.cfir.caches.cfirCachesFactory
import org.cangnova.cangjie.cfir.session.CfirSession

/** 宏视图与 RAW 表的清空各自换代，任一变化都撤销已缓存的声明身份。 */
internal data class LLCfirSymbolGeneration(
    val macroPublication: Long = 0L,
    val rawInvalidation: Long = 0L,
)

/**
 * 源码与宏快照在同一 session 内换代时，符号缓存必须随实际发布代次整体换代。
 * 原缓存工厂继续拥有递归计算和条件写入协议；这里只管理代次，旧值不能冒充新树的声明。
 */
internal class LLCfirGenerationAwareCache<K : Any, V, CONTEXT>(
    session: CfirSession,
    private val modificationCount: () -> LLCfirSymbolGeneration,
    compute: (K, CONTEXT) -> V,
) : CfirCache<K, V, CONTEXT>() {
    private class Generation<K : Any, V, CONTEXT>(
        val count: LLCfirSymbolGeneration,
        val cache: CfirCache<K, V, CONTEXT>,
    )

    private val createCache = { session.cfirCachesFactory.createCache(compute) }

    @Volatile
    private var generation: Generation<K, V, CONTEXT>? = null

    private fun currentGeneration(): Generation<K, V, CONTEXT> {
        val count = modificationCount()
        generation?.takeIf { it.count == count }?.let { return it }
        return synchronized(this) {
            val currentCount = modificationCount()
            generation?.takeIf { it.count == currentCount }
                ?: Generation(currentCount, createCache()).also { generation = it }
        }
    }

    /** 计算可能触发输入换代；只有计算前后同代的结果才可以交给调用者。 */
    private inline fun <R> inCurrentGeneration(action: (CfirCache<K, V, CONTEXT>) -> R): R {
        while (true) {
            ProgressManager.checkCanceled()
            val current = currentGeneration()
            val result = action(current.cache)
            if (current.count == modificationCount()) return result
        }
    }

    override fun getValue(
        key: K,
        context: CONTEXT,
    ): V = inCurrentGeneration { it.getValue(key, context) }

    override fun getValueCachingIf(
        key: K,
        context: CONTEXT,
        shouldCache: (Any?) -> Boolean,
    ): V = inCurrentGeneration { it.getValueCachingIf(key, context, shouldCache) }

    override fun getValueIfComputed(key: K): V? = inCurrentGeneration { it.getValueIfComputed(key) }

    @CfirCacheInternals
    override val cachedValues: Collection<V>
        get() = inCurrentGeneration { it.cachedValues }
}
