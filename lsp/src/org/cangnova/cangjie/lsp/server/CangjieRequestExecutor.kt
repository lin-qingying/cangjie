package org.cangnova.cangjie.lsp.server

import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.util.Computable
import org.eclipse.lsp4j.jsonrpc.ResponseErrorException
import org.eclipse.lsp4j.jsonrpc.messages.ResponseErrorCode
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutorService
import java.util.concurrent.PriorityBlockingQueue
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.logging.Level
import java.util.logging.Logger
import kotlin.time.TimeSource

/**
 * 串行执行 LSP 请求的工作线程执行器。
 *
 * 该执行器把服务端能力计算统一收敛到单线程队列，避免 PSI、文档状态和 Analysis API 快照被并发请求交叉修改。
 *
 * @param threadNamePrefix 工作线程名称前缀，便于日志和线程 dump 识别 LSP 请求线程。
 * @param statistics 请求耗时统计域；统计未启用时为 `null`，此时不取单调时钟。
 */
class CangjieRequestExecutor(
    threadNamePrefix: String = "cangjie-lsp-worker",
    private val statistics: CangjieRequestStatistics? = null,
) : AutoCloseable {
    /**
     * 请求执行器日志记录器。
     */
    private val logger = Logger.getLogger(CangjieRequestExecutor::class.java.name)

    /**
     * 为工作线程生成稳定递增编号的计数器。
     */
    private val threadCounter = AtomicInteger(1)

    /** 同一 worker 上的重入计算必须直接完成，避免通知中的诊断刷新 join 等待自身。 */
    @Volatile
    private var workerThread: Thread? = null

    /** 提交与关闭共用生命周期锁；锁内仅登记任务，取消回调在锁外完成。 */
    private val lifecycleLock = Any()
    private val pendingFutures = linkedSetOf<CompletableFuture<*>>()
    private val taskSequence = AtomicLong()
    private var activeBackground: QueuedTask<*>? = null
    private var activeBackgroundIndicator: EmptyProgressIndicator? = null
    private var publishingBackground = false
    private var pendingSemanticPublications = 0
    private val heldBackgroundTasks = linkedSetOf<QueuedTask<*>>()

    /** 前台请求和状态通知保持 FIFO；完整诊断在同一 worker 的后台域执行，不并行访问 PSI。 */
    private val executor: ExecutorService =
        ThreadPoolExecutor(
            1,
            1,
            0L,
            TimeUnit.MILLISECONDS,
            PriorityBlockingQueue(),
            ThreadFactory { runnable ->
                Thread(runnable, "$threadNamePrefix-${threadCounter.getAndIncrement()}").apply {
                    isDaemon = true
                    workerThread = this
                }
            },
        )

    /**
     * 在 LSP 工作线程上异步执行 [request] 对应的动作。
     *
     * 该方法将异常记录到日志后继续让 `CompletableFuture` 以失败状态完成，保持 JSON-RPC 错误传播链；
     * 失败同时计入请求统计的失败计数，并让请求链路 span 以 ERROR 状态结束。耗时不包含排队等待——
     * 排队时长属于服务器背压，与请求本身的成本是两件事，混在一起会让补全变慢时误以为是分析变慢。
     */
    fun <T> compute(
        request: CangjieLspRequest,
        action: () -> T,
    ): CompletableFuture<T> = enqueue(action = { measure(request, action) })

    /** 文档/工作区通知与请求共享同一队列；通知不伪装成某种语义请求统计。 */
    fun executeNotification(action: () -> Unit): CompletableFuture<Unit> = enqueue(action)

    /** 宏写屏障内的回调只登记任务；即使来自 worker，也必须等当前动作退出后再执行。 */
    fun deferNotification(action: () -> Unit): CompletableFuture<Unit> = enqueue(action, allowReentry = false)

    /** 后台完整计算被前台抢占时必须真正退出平台事务，再以当前输入重试原任务。 */
    fun <T> computeBackground(
        request: CangjieLspRequest,
        action: () -> T,
    ): CompletableFuture<T> = enqueue({ measure(request, action) }, allowReentry = false, background = true)

    /** 同一诊断批次收到新失效时撤销活动计算，排队中的任务自然读取最新输入。 */
    fun restartBackground(future: CompletableFuture<*>) {
        synchronized(lifecycleLock) {
            if (activeBackground?.future === future && !publishingBackground &&
                activeBackground?.publicationCommitted != true
            ) {
                activeBackgroundIndicator?.cancel()
            }
        }
    }

    /**
     * 宏结果准备完成后先让长诊断读事务合作退出，再进入真正的平台写屏障。
     * 发布等待期间保留后台任务与其 future，前台队列仍可推进；最后一个发布退出才恢复后台。
     * 不能阻塞 worker 等写锁，也不能让被取消的诊断不断重试阻挡同一写请求。
     */
    fun <T> withSemanticPublication(action: () -> T): T {
        check(Thread.currentThread() !== workerThread) { "Semantic publication must run outside the request worker" }
        synchronized(lifecycleLock) {
            check(!executor.isShutdown) { "Cannot publish semantics after the request executor is closed" }
            pendingSemanticPublications++
            if (!publishingBackground && activeBackground?.publicationCommitted != true) activeBackgroundIndicator?.cancel()
        }
        return try {
            action()
        } finally {
            synchronized(lifecycleLock) {
                check(pendingSemanticPublications > 0)
                pendingSemanticPublications--
                if (pendingSemanticPublications == 0) {
                    val held = heldBackgroundTasks.toList()
                    heldBackgroundTasks.clear()
                    if (!executor.isShutdown) held.filterNot { it.future.isDone }.forEach(executor::execute)
                }
            }
        }
    }

    /**
     * 完整诊断在短提交域中取得发布资格；与前台取消互斥，避免半批发布。
     * 此锁只包围客户端通知和发布状态更新，不能包围 PSI 分析。
     */
    fun commitBackgroundPublication(action: () -> Unit) {
        check(Thread.currentThread() === workerThread)
        synchronized(lifecycleLock) {
            val indicator = checkNotNull(activeBackgroundIndicator) { "Background publication requires its owned task" }
            indicator.checkCanceled()
            publishingBackground = true
            try {
                action()
                checkNotNull(activeBackground).publicationCommitted = true
            } finally {
                publishingBackground = false
            }
        }
    }

    private inner class QueuedTask<T>(
        val future: CompletableFuture<T>,
        val background: Boolean,
        val action: () -> T,
        val sequence: Long = taskSequence.getAndIncrement(),
    ) : Runnable,
        Comparable<QueuedTask<*>> {
        var publicationCommitted = false

        override fun compareTo(other: QueuedTask<*>): Int =
            compareValues(background, other.background).takeIf { it != 0 } ?: sequence.compareTo(other.sequence)

        override fun run() {
            if (future.isDone) return
            if (background) {
                synchronized(lifecycleLock) {
                    if (pendingSemanticPublications > 0) {
                        heldBackgroundTasks += this
                        return
                    }
                }
            }
            // Core runProcess 会启动未运行的 indicator，start 会清除之前的 cancel；
            // 必须先进入运行态再登记抢占资格，避免丢失前台到达时的取消。
            val indicator = if (background) EmptyProgressIndicator().apply { start() } else null
            if (indicator != null) {
                synchronized(lifecycleLock) {
                    publicationCommitted = false
                    activeBackground = this
                    activeBackgroundIndicator = indicator
                    // worker 取走后台任务后，前台可能已登记但尚未执行。
                    if (pendingSemanticPublications > 0 ||
                        (executor as ThreadPoolExecutor).queue.any { !(it as QueuedTask<*>).background }
                    ) {
                        indicator.cancel()
                    }
                }
            }
            var retry = false
            try {
                val value =
                    if (indicator == null) {
                        action()
                    } else {
                        ProgressManager.getInstance().runProcess(
                            Computable {
                                indicator.checkCanceled()
                                action().also { indicator.checkCanceled() }
                            },
                            indicator,
                        )
                    }
                future.complete(value)
            } catch (cancelled: ProcessCanceledException) {
                retry = indicator?.isCanceled == true && !executor.isShutdown && !future.isDone
                if (executor.isShutdown) {
                    future.cancel(false)
                } else if (!retry) {
                    future.completeExceptionally(cancelled)
                }
            } catch (failure: Throwable) {
                future.completeExceptionally(failure)
            } finally {
                if (indicator != null) {
                    synchronized(lifecycleLock) {
                        if (indicator.isRunning) indicator.stop()
                        check(activeBackground === this)
                        activeBackground = null
                        activeBackgroundIndicator = null
                    }
                }
            }
            if (retry) {
                val cancel =
                    synchronized(lifecycleLock) {
                        if (!executor.isShutdown && !future.isDone) {
                            executor.execute(this)
                            false
                        } else {
                            true
                        }
                    }
                // Future 回调可获取诊断批次锁，不能在生命周期锁内同步触发它们。
                if (cancel) future.cancel(false)
            }
        }
    }

    private fun <T> enqueue(
        action: () -> T,
        allowReentry: Boolean = true,
        background: Boolean = false,
    ): CompletableFuture<T> {
        if (!allowReentry || Thread.currentThread() !== workerThread || executor.isShutdown) {
            val future = CompletableFuture<T>()
            future.whenComplete { _, _ ->
                synchronized(lifecycleLock) {
                    pendingFutures.remove(future)
                    if (future.isCancelled && activeBackground?.future === future && !publishingBackground &&
                        activeBackground?.publicationCommitted != true
                    ) {
                        activeBackgroundIndicator?.cancel()
                    }
                }
            }
            synchronized(lifecycleLock) {
                executor.execute(QueuedTask(future, background, action))
                pendingFutures.add(future)
                if (!background && !publishingBackground &&
                    activeBackground?.publicationCommitted != true
                ) {
                    activeBackgroundIndicator?.cancel()
                }
            }
            return future
        }
        val result = CompletableFuture<T>()
        try {
            result.complete(action())
        } catch (failure: Throwable) {
            result.completeExceptionally(failure)
        }
        return result
    }

    /** 保留原请求 span、失败日志和完成统计；重入刷新也在当前 worker 上正确配对。 */
    private fun <T> measure(request: CangjieLspRequest, action: () -> T): T {
        val requestSpan = statistics?.startRequestSpan(request)
        val startedAt = if (statistics != null) TimeSource.Monotonic.markNow() else null
        var failed = false
        var error: Throwable? = null
        try {
            return action()
        } catch (cancelled: ProcessCanceledException) {
            // 平台合作取消不是语义失败；后台任务拥有重试，前台保留原错误传播。
            throw cancelled
        } catch (throwable: Throwable) {
            if (throwable is ResponseErrorException && throwable.responseError.code in
                setOf(ResponseErrorCode.ContentModified.value, ResponseErrorCode.RequestCancelled.value)
            ) {
                throw throwable
            }
            failed = true
            error = throwable
            logger.log(Level.SEVERE, "LSP request ${request.lspMethod} failed", throwable)
            throw throwable
        } finally {
            if (startedAt != null) {
                statistics!!.onRequestFinished(
                    request,
                    startedAt.elapsedNow().inWholeNanoseconds,
                    failed,
                    error,
                    requestSpan,
                )
            }
        }
    }

    /**
     * 取消排队任务并等待正在执行的请求退出，返回后才能释放请求使用的分析资源。
     */
    override fun close() {
        check(Thread.currentThread() !== workerThread) {
            "Cannot close the LSP request executor from its worker"
        }
        val pending =
            synchronized(lifecycleLock) {
                activeBackgroundIndicator?.cancel()
                executor.shutdownNow()
                heldBackgroundTasks.clear()
                pendingFutures.toList().also { pendingFutures.clear() }
            }
        // shutdownNow 只返回未运行任务，不能完成 supplyAsync 的 future；所有等待方必须收到取消。
        pending.forEach { it.cancel(true) }
        check(executor.awaitTermination(30, TimeUnit.SECONDS)) {
            "LSP request worker did not terminate before analysis resources were disposed"
        }
    }
}
