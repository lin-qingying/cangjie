package org.cangnova.cangjie.cli.common.localfs

import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.local.CoreLocalFileSystem
import com.intellij.util.concurrency.AppExecutorUtil
import java.io.File
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.CancellationException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * 与 Kotlin CLI localfs 对应的核心只读文件系统，额外支持长期宿主的外部磁盘刷新。
 * 扫描阶段不修改已发布文件；取消或缓存发现竞争会舍弃草稿，完整批次在写动作中发布。
 */
class CangJieLocalFileSystem :
    CoreLocalFileSystem(),
    Disposable {
    private val files = ConcurrentHashMap<Path, CangJieLocalVirtualFile>()
    private val generation = AtomicLong()
    private val stamps = AtomicLong()
    private val disposed = AtomicBoolean()
    private val pending = ConcurrentHashMap.newKeySet<CompletableFuture<Void>>()

    private data class Input(
        val file: CangJieLocalVirtualFile,
        val attributes: BasicFileAttributes?,
        val children: List<CangJieLocalVirtualFile>?,
    )

    private data class Refresh(
        val generation: Long,
        val inputs: List<Input>,
    )

    override fun findFileByPath(path: String): CangJieLocalVirtualFile? = findFileByNioFile(Path.of(path))

    override fun findFileByIoFile(file: File): CangJieLocalVirtualFile? = findFileByNioFile(file.toPath())

    override fun findFileByNioFile(file: Path): CangJieLocalVirtualFile? {
        ensureActive()
        val path = file.toAbsolutePath().normalize()
        files[path]?.takeIf { it.isValid }?.let { return it }
        val attributes = readAttributes(path) ?: return null
        return files.compute(path) { _, old ->
            if (old != null && old.isValid) old else newFile(path, attributes).also { generation.incrementAndGet() }
        }
    }

    override fun getNioPath(file: VirtualFile): Path? = (file as? CangJieLocalVirtualFile)?.nioPath

    override fun refreshAndFindFileByPath(path: String): CangJieLocalVirtualFile? {
        val normalized = Path.of(path).toAbsolutePath().normalize()
        val existing = files[normalized]
        if (existing != null) refreshFile(existing, false, false, null)
        return findFileByNioFile(normalized)
    }

    override fun refresh(asynchronous: Boolean) {
        executeRefresh(asynchronous, null) {
            files.values.filter { file -> files[file.nioPath.parent] == null }.forEach { refreshNow(it, true) }
        }
    }

    internal fun parentFile(path: Path): CangJieLocalVirtualFile? = files[path] ?: findFileByNioFile(path)

    internal fun children(file: CangJieLocalVirtualFile): Array<VirtualFile> {
        file.cachedChildren?.let { return it }
        val children =
            Files
                .list(file.nioPath)
                .use { paths ->
                    paths
                        .sorted()
                        .map { path -> findFileByNioFile(path) }
                        .filter { it != null }
                        .toList()
                }.filterNotNull()
                .sortedBy { it.name }
                .toTypedArray<VirtualFile>()
        return file.initializeChildren(children)
    }

    internal fun refreshFile(
        file: CangJieLocalVirtualFile,
        asynchronous: Boolean,
        recursive: Boolean,
        postRunnable: Runnable?,
    ) {
        executeRefresh(asynchronous, postRunnable) { refreshNow(file, recursive) }
    }

    private fun executeRefresh(
        asynchronous: Boolean,
        postRunnable: Runnable?,
        action: () -> Unit,
    ) {
        val operation =
            Runnable {
                ensureActive()
                action()
                postRunnable?.run()
            }
        if (!asynchronous) {
            operation.run()
            return
        }
        val future = CompletableFuture.runAsync(operation, AppExecutorUtil.getAppExecutorService())
        pending.add(future)
        future.whenComplete { _, failure ->
            pending.remove(future)
            val cause = (failure as? CompletionException)?.cause ?: failure
            if (cause != null && cause !is ProcessCanceledException && cause !is CancellationException) {
                LOG.warn("Failed to refresh core local file system", cause)
            }
        }
    }

    private fun refreshNow(
        file: CangJieLocalVirtualFile,
        recursive: Boolean,
    ) {
        while (true) {
            ensureActive()
            val prepared = prepare(file, recursive)
            ensureActive()
            if (generation.get() != prepared.generation) continue
            if (prepared.inputs.none(::changed)) return
            val application = ApplicationManager.getApplication()
            check(!application.holdsReadLock() || application.isWriteAccessAllowed) {
                "Synchronous VFS refresh cannot publish while holding a read action"
            }
            var published = false
            val abandoned = AtomicBoolean()
            val caller = Thread.currentThread()
            val indicator = ProgressManager.getInstance().progressIndicator

            fun cancelled(): Boolean = abandoned.get() || disposed.get() || caller.isInterrupted || indicator?.isCanceled == true
            val publish =
                Runnable {
                    if (cancelled()) return@Runnable
                    application.runWriteAction {
                        if (cancelled()) return@runWriteAction
                        if (generation.get() != prepared.generation) return@runWriteAction
                        ensureActive()
                        ProgressManager.getInstance().executeNonCancelableSection {
                            commit(prepared.inputs)
                            published = true
                        }
                    }
                }
            try {
                if (application.isWriteAccessAllowed) publish.run() else application.invokeAndWait(publish)
            } catch (failure: RuntimeException) {
                val interrupted = failure.cause as? InterruptedException ?: throw failure
                abandoned.set(true)
                Thread.currentThread().interrupt()
                throw ProcessCanceledException(interrupted)
            }
            if (published) return
        }
    }

    private fun prepare(
        root: CangJieLocalVirtualFile,
        recursive: Boolean,
    ): Refresh {
        val capturedGeneration = generation.get()
        val inputs = LinkedHashMap<Path, Input>()
        val drafts = HashMap<Path, CangJieLocalVirtualFile>()
        val visitedDirectories = HashSet<Any>()

        fun capture(
            file: CangJieLocalVirtualFile,
            descend: Boolean,
            refreshChildren: Boolean = true,
        ) {
            ensureActive()
            val attributes = readAttributes(file.nioPath)
            val children =
                if (attributes?.isDirectory == true && refreshChildren && (descend || file.cachedChildren != null)) {
                    Files
                        .list(file.nioPath)
                        .use { stream ->
                            stream
                                .sorted()
                                .map { path ->
                                    val normalized = path.toAbsolutePath().normalize()
                                    val childAttributes = readAttributes(normalized)
                                    if (childAttributes == null) {
                                        null
                                    } else {
                                        files[normalized]?.takeIf { it.isValid }
                                            ?: drafts.getOrPut(normalized) { newFile(normalized, childAttributes) }
                                    }
                                }.filter { it != null }
                                .toList()
                        }.filterNotNull()
                        .sortedBy { it.name }
                } else {
                    null
                }
            inputs[file.nioPath] = Input(file, attributes, children)
            if (children != null) {
                val recurse = descend && visitedDirectories.add(attributes!!.fileKey() ?: file.nioPath.toRealPath())
                children.forEach { capture(it, recurse && recursive, recurse && recursive) }
                file.cachedChildren
                    .orEmpty()
                    .filterIsInstance<CangJieLocalVirtualFile>()
                    .filter { old -> children.none { it.nioPath == old.nioPath } }
                    .forEach {
                        capture(
                            it,
                            recurse && recursive,
                            recurse && recursive,
                        )
                    }
            }
        }
        capture(root, recursive)
        return Refresh(capturedGeneration, inputs.values.toList())
    }

    private fun changed(input: Input): Boolean =
        files[input.file.nioPath] !== input.file ||
            (input.attributes == null && input.file.isValid) ||
            (input.attributes != null && !sameAttributes(input.file.attributes, input.attributes)) ||
            (input.children != null && input.file.cachedChildren?.map { it.path } != input.children.map { it.path })

    /** before/提交/after 为同一个不可取消写批次，回调观察到的目录对象与路径缓存始终一致。 */
    private fun commit(inputs: List<Input>) {
        val changed = inputs.filter(::changed)
        val changedFiles = changed.mapTo(HashSet()) { it.file }
        val removed = changed.filter { it.attributes == null && it.file.isValid }
        val contents =
            changed.filter {
                it.attributes != null && files[it.file.nioPath] === it.file && !it.file.isDirectory &&
                    !sameAttributes(it.file.attributes, it.attributes)
            }
        val created = inputs.filter { it.attributes != null && files[it.file.nioPath] !== it.file }
        val oldStamps = contents.associate { it.file to it.file.modificationStamp }
        val deletedParents =
            removed.associate {
                it.file to
                    checkNotNull(it.file.parent) { "A local filesystem root has no parent deletion event" }
            }
        removed.forEach { fireBeforeFileDeletion(null, it.file) }
        contents.forEach { fireBeforeContentsChange(null, it.file) }
        for (input in inputs) {
            if (input.attributes != null) files[input.file.nioPath] = input.file else files.remove(input.file.nioPath, input.file)
            input.file.publish(
                input.attributes,
                input.children?.toTypedArray<VirtualFile>(),
                if (input.file in changedFiles) stamps.incrementAndGet() else input.file.modificationStamp,
            )
        }
        // 目录删除也撤销已缓存的后代生命周期，不能保留 valid 恒 true 的旧文件。
        removed.filter { it.file.isDirectory }.forEach { root ->
            files.entries.filter { it.key.startsWith(root.file.nioPath) }.forEach { (path, child) ->
                child.publish(null, VirtualFile.EMPTY_ARRAY, stamps.incrementAndGet())
                files.remove(path, child)
            }
        }
        generation.incrementAndGet()
        removed.forEach { input -> fireFileDeleted(null, input.file, input.file.name, deletedParents.getValue(input.file)) }
        created.forEach { fireFileCreated(null, it.file) }
        contents.forEach { fireContentsChanged(null, it.file, oldStamps.getValue(it.file)) }
    }

    private fun newFile(
        path: Path,
        attributes: BasicFileAttributes,
    ) = CangJieLocalVirtualFile(path.toFile(), this, attributes, stamps.incrementAndGet())

    private fun readAttributes(path: Path): BasicFileAttributes? =
        try {
            Files.readAttributes(path, BasicFileAttributes::class.java)
        } catch (_: NoSuchFileException) {
            null
        }

    private fun sameAttributes(
        first: BasicFileAttributes,
        second: BasicFileAttributes,
    ): Boolean =
        first.lastModifiedTime() == second.lastModifiedTime() && first.size() == second.size() &&
            first.isDirectory == second.isDirectory && first.isRegularFile == second.isRegularFile && first.fileKey() == second.fileKey()

    private fun ensureActive() {
        if (disposed.get() || Thread.currentThread().isInterrupted) throw ProcessCanceledException()
        // 文件扫描直接遵守当前请求的取消令牌，不能依赖平台静态快路径的采样频率。
        ProgressManager.getInstance().progressIndicator?.checkCanceled()
        ProgressManager.checkCanceled()
    }

    override fun dispose() {
        disposed.set(true)
        pending.forEach { it.cancel(true) }
        pending.clear()
        files.values.forEach { it.publish(null, VirtualFile.EMPTY_ARRAY, stamps.incrementAndGet()) }
        files.clear()
    }

    companion object {
        private val LOG = Logger.getInstance(CangJieLocalFileSystem::class.java)
    }
}
