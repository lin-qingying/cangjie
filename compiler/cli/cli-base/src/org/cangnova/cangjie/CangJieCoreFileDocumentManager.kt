package org.cangnova.cangjie

import com.google.common.collect.MapMaker
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.command.CommandProcessor
import com.intellij.openapi.editor.Document
import com.intellij.openapi.editor.ex.DocumentEx
import com.intellij.openapi.editor.impl.DocumentImpl
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.fileEditor.impl.FileDocumentManagerBase
import com.intellij.openapi.fileEditor.impl.LoadTextUtil
import com.intellij.openapi.fileTypes.BinaryFileTypeDecompilers
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.Key
import com.intellij.openapi.util.text.StringUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileEvent
import com.intellij.openapi.vfs.VirtualFileListener
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.PsiManager
import com.intellij.psi.impl.PsiManagerImpl
import com.intellij.util.ConcurrencyUtil
import org.cangnova.cangjie.cli.common.localfs.CangJieLocalVirtualFile
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentMap
import java.util.function.Predicate

/** 核心环境的文件文档缓存与重载协议；文档由文件拥有，外部变更通过真实 Document 事件更新 PSI。 */
internal class CangJieCoreFileDocumentManager : FileDocumentManager() {
    private val documentKey = FileDocumentManagerBase.HARD_REF_TO_DOCUMENT_KEY
    private val fileKey = Key.create<VirtualFile>("CangJie core document file")
    private val tracked: ConcurrentMap<Document, VirtualFile> = MapMaker().weakKeys().weakValues().makeMap()
    private val projects = ConcurrentHashMap.newKeySet<Project>()

    /** 核心项目没有 IDE 编辑器事件枢纽，文件重载在服务拥有层同步所有已缓存的项目 PSI 视图。 */
    fun registerProject(
        project: Project,
        lifetime: Disposable,
    ) {
        projects.add(project)
        Disposer.register(lifetime) { projects.remove(project) }
    }

    fun installListeners(parentDisposable: Disposable) {
        VirtualFileManager.getInstance().addVirtualFileListener(
            object : VirtualFileListener {
                override fun contentsChanged(event: VirtualFileEvent) {
                    reloadFiles(event.file)
                }

                override fun beforeFileDeletion(event: VirtualFileEvent) {
                    val deleted = event.file as? CangJieLocalVirtualFile ?: return
                    projects.filterNot(Project::isDisposed).forEach { project ->
                        val manager = (PsiManager.getInstance(project) as PsiManagerImpl).fileManagerEx
                        // 已缓存的 PSI 不要求目录 children 曾被展开，按明确的物理后代逐出每个视图。
                        manager.allCachedFiles
                            .mapNotNull { it.virtualFile as? CangJieLocalVirtualFile }
                            .filter { it.nioPath.startsWith(deleted.nioPath) }
                            .forEach { manager.setViewProvider(it, null) }
                    }
                }

                override fun fileDeleted(event: VirtualFileEvent) {
                    val deleted = event.file as? CangJieLocalVirtualFile ?: return
                    tracked.entries
                        .filter { (_, file) ->
                            file is CangJieLocalVirtualFile && file.nioPath.startsWith(deleted.nioPath)
                        }.forEach { (document, file) ->
                            file.putUserData(documentKey, null)
                            document.putUserData(fileKey, null)
                            tracked.remove(document)
                        }
                    projects.filterNot(Project::isDisposed).forEach { project ->
                        CangJieHeadlessPlatform.updatePsiAfterDeletion((PsiManager.getInstance(project) as PsiManagerImpl).fileManagerEx)
                    }
                }
            },
            parentDisposable,
        )
    }

    override fun getDocument(file: VirtualFile): Document? {
        if (!file.isValid || file.isDirectory ||
            (file.fileType.isBinary && BinaryFileTypeDecompilers.getInstance().forFileType(file.fileType) == null)
        ) {
            return null
        }
        return ConcurrencyUtil.computeIfAbsent(file, documentKey) {
            // 核心文档由实际 Application 读写锁管理，使用平台明确提供的非 AWT 文档执行模型。
            DocumentImpl(LoadTextUtil.loadText(file), true).also { document ->
                document.putUserData(fileKey, file)
                (document as DocumentEx).setModificationStamp(file.modificationStamp)
                tracked[document] = file
            }
        }
    }

    override fun getCachedDocument(file: VirtualFile): Document? = file.getUserData(documentKey)

    override fun getFile(document: Document): VirtualFile? = document.getUserData(fileKey)

    override fun getUnsavedDocuments(): Array<Document> = tracked.keys.filter(::isDocumentUnsaved).toTypedArray()

    override fun isDocumentUnsaved(document: Document): Boolean =
        getFile(document)?.let { document.modificationStamp != it.modificationStamp } == true

    override fun isFileModified(file: VirtualFile): Boolean = getCachedDocument(file)?.let(::isDocumentUnsaved) == true

    override fun isPartialPreviewOfALargeFile(document: Document): Boolean = false

    override fun reloadFromDisk(document: Document) {
        val file = getFile(document) ?: return
        if (!file.isValid) return
        ApplicationManager.getApplication().runWriteAction {
            val text = LoadTextUtil.loadText(file)
            if (!StringUtil.equals(document.immutableCharSequence, text)) {
                // 外部磁盘重载需要更新只读文档缓存，完成后恢复其原有编辑权限。
                val readOnly = !document.isWritable
                document.setReadOnly(false)
                try {
                    CommandProcessor.getInstance().runUndoTransparentAction {
                        document.replaceString(0, document.textLength, text)
                    }
                } finally {
                    document.setReadOnly(readOnly)
                }
            }
            (document as DocumentEx).setModificationStamp(file.modificationStamp)
            projects.filterNot(Project::isDisposed).forEach { reloadCachedPsi(it, file) }
        }
    }

    override fun reloadFromDisk(
        document: Document,
        project: Project?,
    ) {
        reloadFromDisk(document)
        if (project != null && project !in projects) {
            getFile(document)?.let { file -> ApplicationManager.getApplication().runWriteAction { reloadCachedPsi(project, file) } }
        }
    }

    override fun reloadFiles(vararg files: VirtualFile) {
        files.forEach { file ->
            val document = getCachedDocument(file)
            if (document != null) {
                reloadFromDisk(document)
            } else {
                ApplicationManager.getApplication().runWriteAction {
                    projects.filterNot(Project::isDisposed).forEach { reloadCachedPsi(it, file) }
                }
            }
        }
    }

    private fun reloadCachedPsi(
        project: Project,
        file: VirtualFile,
    ) {
        val manager = (PsiManager.getInstance(project) as PsiManagerImpl).fileManagerEx
        manager.findCachedViewProviders(file).forEach { provider -> manager.reloadPsiAfterTextChange(provider, file) }
    }

    override fun saveAllDocuments() = saveDocuments(Predicate { true })

    override fun saveDocuments(filter: Predicate<in Document>) {
        unsavedDocuments.filter { filter.test(it) }.forEach(::saveDocument)
    }

    override fun saveDocument(document: Document) {
        val file = getFile(document) ?: return
        check(file.isWritable) { "Cannot save a document to a read-only core file" }
        ApplicationManager.getApplication().runWriteAction {
            LoadTextUtil.write(null, file, this, document.text, document.modificationStamp)
        }
    }

    override fun saveDocumentAsIs(document: Document) = saveDocument(document)

    override fun getLineSeparator(
        file: VirtualFile?,
        project: Project?,
    ): String = if (file == null) "\n" else LoadTextUtil.detectLineSeparator(file, true) ?: "\n"

    override fun requestWriting(
        document: Document,
        project: Project?,
    ): Boolean = document.isWritable && getFile(document)?.isWritable != false
}
