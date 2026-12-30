package org.cangnova.cangjie.utils.concurrent.block

import com.intellij.openapi.progress.ProgressManager
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.Lock

/**
 * 可锁定且可清除的延迟初始化值。
 *
 * 对位 Kotlin `compiler/util` 中 `org.jetbrains.kotlin.utils.concurrent.block.LockedClearableLazyValue`。
 * 当 [lock] 为 [Lock] 实例（如 `ReentrantLock`）时，等待锁期间按 10ms 轮询响应 IntelliJ 取消信号，
 * 避免在可取消 `readAction` 中因 monitor `synchronized` 不可中断等待而卡住或被取消异常打断编辑器初始化。
 */
class LockedClearableLazyValue<out T : Any>(
    /**
     * 保护懒值初始化和清理的同步锁对象。
     */
    val lock: Any,
    /**
     * 首次读取时用于计算值的初始化函数。
     */
    val init: () -> T,
) {
    /**
     * 已计算的缓存值；为 null 表示尚未初始化或已经被 [drop] 清理。
     */
    @Volatile
    private var value: T? = null

    /**
     * 返回当前懒值，必要时在 [lock] 保护下完成初始化。
     */
    fun get(): T {
        val currentValue = value
        if (currentValue != null) {
            return currentValue
        }

        return withLock(cancellable = true) {
            val synchronizedValue = value
            if (synchronizedValue != null) {
                synchronizedValue
            } else {
                val computedValue = init()
                value = computedValue
                computedValue
            }
        }
    }

    /**
     * 清除已缓存的值，使下一次 [get] 重新计算。
     */
    fun drop() {
        withLock(cancellable = false) {
            value = null
        }
    }

    private inline fun <R> withLock(
        cancellable: Boolean,
        action: () -> R,
    ): R {
        if (lock !is Lock) {
            return synchronized(lock, action)
        }
        if (!cancellable) {
            lock.lock()
            try {
                return action()
            } finally {
                lock.unlock()
            }
        }
        while (true) {
            checkCanceledSafe()
            val acquired =
                try {
                    lock.tryLock(LOCK_POLL_INTERVAL_MS, TimeUnit.MILLISECONDS)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                    checkCanceledSafe()
                    throw e
                }
            if (acquired) {
                try {
                    return action()
                } finally {
                    lock.unlock()
                }
            }
        }
    }

    private companion object {
        const val LOCK_POLL_INTERVAL_MS: Long = 10L

        fun checkCanceledSafe() {
            try {
                ProgressManager.checkCanceled()
            } catch (_: NoClassDefFoundError) {
                // 纯 JVM 单元测试未挂载 intellij-core 运行时时跳过平台取消检查。
            }
        }
    }
}
