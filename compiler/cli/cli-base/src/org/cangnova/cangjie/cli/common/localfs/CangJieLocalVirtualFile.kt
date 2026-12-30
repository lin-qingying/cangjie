package org.cangnova.cangjie.cli.common.localfs

import com.intellij.openapi.vfs.VFileProperty
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileSystem
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.FileSystemLoopException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.DosFileAttributes

/** 核心文件系统的稳定路径对象；磁盘属性与目录视图只在已准备的刷新批次中换代。 */
class CangJieLocalVirtualFile internal constructor(
    val file: File,
    private val localFileSystem: CangJieLocalFileSystem,
    attributes: BasicFileAttributes,
    stamp: Long,
) : VirtualFile() {
    internal val nioPath: Path = file.toPath().toAbsolutePath().normalize()

    @Volatile internal var attributes: BasicFileAttributes = attributes
        private set

    @Volatile private var valid = true

    @Volatile private var stamp = stamp

    @Volatile internal var cachedChildren: Array<VirtualFile>? = null
        private set

    override fun getName(): String = file.name

    override fun getPath(): String = nioPath.toString().replace(File.separatorChar, '/')

    override fun getFileSystem(): VirtualFileSystem = localFileSystem

    override fun isWritable(): Boolean = false

    override fun isDirectory(): Boolean = attributes.isDirectory

    override fun isValid(): Boolean = valid

    override fun getTimeStamp(): Long = attributes.lastModifiedTime().toMillis()

    override fun getLength(): Long = attributes.size()

    override fun getModificationStamp(): Long = stamp

    override fun isInLocalFileSystem(): Boolean = true

    /** 目录链接必须报告真实目标，平台递归访问器据此识别回环并保留正常链接的子树。 */
    override fun getCanonicalPath(): String? = canonicalNioPath()?.toString()?.replace(File.separatorChar, '/')

    override fun getCanonicalFile(): VirtualFile? =
        canonicalNioPath()?.let { path ->
            if (path == nioPath) this else localFileSystem.findFileByNioFile(path)
        }

    /** 缺失或回环的链接没有目标；其它 I/O 失败保留原始错误，不伪造可访问的路径。 */
    private fun canonicalNioPath(): Path? =
        try {
            nioPath.toRealPath()
        } catch (_: NoSuchFileException) {
            null
        } catch (_: FileSystemLoopException) {
            null
        }

    override fun getParent(): VirtualFile? = nioPath.parent?.let(localFileSystem::parentFile)

    override fun getChildren(): Array<VirtualFile> = if (!valid || !isDirectory) EMPTY_ARRAY else localFileSystem.children(this)

    override fun `is`(property: VFileProperty): Boolean =
        when (property) {
            VFileProperty.SYMLINK -> Files.isSymbolicLink(nioPath)
            VFileProperty.HIDDEN -> (attributes as? DosFileAttributes)?.isHidden == true || name.startsWith('.')
            VFileProperty.SPECIAL -> attributes.isOther
            else -> super.`is`(property)
        }

    /** 核心环境沿用只读文件视图；实际编辑由宿主的文档/工作区编辑协议完成。 */
    override fun getOutputStream(
        requestor: Any?,
        newModificationStamp: Long,
        newTimeStamp: Long,
    ): OutputStream = throw UnsupportedOperationException("Core local file system is read-only")

    override fun contentsToByteArray(): ByteArray = Files.readAllBytes(nioPath)

    override fun getInputStream(): InputStream =
        VfsUtilCore.inputStreamSkippingBOM(BufferedInputStream(Files.newInputStream(nioPath)), this)

    override fun refresh(
        asynchronous: Boolean,
        recursive: Boolean,
        postRunnable: Runnable?,
    ) {
        localFileSystem.refreshFile(this, asynchronous, recursive, postRunnable)
    }

    internal fun initializeChildren(children: Array<VirtualFile>): Array<VirtualFile> =
        synchronized(this) {
            cachedChildren ?: children.also { cachedChildren = it }
        }

    internal fun publish(
        attributes: BasicFileAttributes?,
        children: Array<VirtualFile>?,
        newStamp: Long,
    ) {
        if (attributes != null) this.attributes = attributes
        valid = attributes != null
        if (children != null) cachedChildren = children
        if (!valid) cachedChildren = EMPTY_ARRAY
        stamp = newStamp
    }

    override fun equals(other: Any?): Boolean = this === other || (other is CangJieLocalVirtualFile && nioPath == other.nioPath)

    override fun hashCode(): Int = nioPath.hashCode()
}
