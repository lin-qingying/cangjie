package org.cangnova.cangjie

import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileEvent
import com.intellij.openapi.vfs.VirtualFileListener
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.PsiManager
import org.cangnova.cangjie.cli.common.localfs.CangJieLocalFileSystem
import org.cangnova.cangjie.cli.common.localfs.CangJieLocalVirtualFile
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjNamedDeclaration
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/** 真实 NIO 变化通过 core 平台正式 VFS/Document/PSI 协议发布，稳定对象只在完整刷新批次后更新。 */
class CangJieCoreLocalFileSystemTest {
    /** 缓存文件、Document 与声明树后外部写入，刷新推进来源，标准 PSI 重载读取当前源码。 */
    @Test
    fun `external source refresh updates cached document and psi while unchanged refresh stays silent`(
        @TempDir root: Path,
    ) {
        val source = root.resolve("Source.cj")
        val originalText = "package sample.refresh\nclass Before {}\n"
        val changedText = "package sample.refresh\nclass AfterRefresh {}\n"
        Files.writeString(source, originalText, StandardCharsets.UTF_8)
        withEnvironment { environment, lifetime ->
            val fileSystem = localFileSystem(environment)
            val file = requireNotNull(fileSystem.findFileByNioFile(source))
            assertInstanceOf(CangJieLocalVirtualFile::class.java, file)
            val documents = FileDocumentManager.getInstance()
            val psiManager = PsiManager.getInstance(environment.project)
            val document = requireNotNull(documents.getDocument(file))
            val psiFile = ReadAction.compute<CjFile, RuntimeException> { requireNotNull(psiManager.findFile(file) as? CjFile) }
            ReadAction.run<RuntimeException> {
                assertEquals(listOf("Before"), declarationNames(psiFile))
                assertEquals(originalText, document.text)
            }
            val originalStamp = file.modificationStamp
            val events = observe(root, lifetime)

            Files.writeString(source, changedText, StandardCharsets.UTF_8)
            file.refresh(false, false, null)
            assertSame(file, fileSystem.findFileByNioFile(source), "外部内容变化必须保留实际 VF 身份")
            assertTrue(file.modificationStamp > originalStamp, "外部内容变化必须推进 VF 来源代次")
            assertSame(document, documents.getCachedDocument(file), "正式重载应更新原 Document 而不是替换缓存对象")
            assertSame(file, documents.getFile(document))
            assertEquals(changedText, document.text, "VFS contentsChanged 必须重载已缓存 Document")
            assertEquals(1, events.contents.size)
            assertSame(file, events.contents.single())

            environment.applicationEnvironment.application.runWriteAction { psiManager.reloadFromDisk(psiFile) }
            ReadAction.run<RuntimeException> {
                assertSame(psiFile, psiManager.findFile(file))
                assertEquals(listOf("AfterRefresh"), declarationNames(psiFile), "标准 PsiManager.reloadFromDisk 必须刷新声明树")
                assertEquals(changedText, psiFile.text)
            }
            val refreshedStamp = file.modificationStamp
            val documentStamp = document.modificationStamp
            val eventsBefore = events.contents.size
            file.refresh(false, false, null)
            assertEquals(refreshedStamp, file.modificationStamp, "磁盘无变更时不能产生新 VF 代次")
            assertEquals(documentStamp, document.modificationStamp)
            assertEquals(eventsBefore, events.contents.size, "无变更 refresh 不能重复发布 contentsChanged")
        }
    }

    /** 空目录视图已缓存后，创建/删除/同路径重建分别发布正式事件并切换文件生命周期。 */
    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `cached empty directory publishes creation deletion and a new identity on recreation`(
        recursive: Boolean,
        @TempDir root: Path,
    ) {
        withEnvironment { environment, lifetime ->
            val fileSystem = localFileSystem(environment)
            val directory = requireNotNull(fileSystem.findFileByNioFile(root))
            assertTrue(directory.children.isEmpty(), "前提：目录空视图已缓存")
            val events = observe(root, lifetime)
            val path = root.resolve("Recreated.cj")

            Files.writeString(path, "package sample.recreated\nclass First {}\n", StandardCharsets.UTF_8)
            directory.refresh(false, recursive, null)
            val first = directory.children.single()
            assertEquals("Recreated.cj", first.name)
            assertSame(first, fileSystem.findFileByNioFile(path))
            assertTrue(first.isValid)
            assertEquals(1, events.created.size)
            assertSame(first, events.created.single())
            val psiManager = PsiManager.getInstance(environment.project)
            val firstPsi = ReadAction.compute<CjFile, RuntimeException> { requireNotNull(psiManager.findFile(first) as? CjFile) }
            ReadAction.run<RuntimeException> { assertEquals(listOf("First"), declarationNames(firstPsi)) }

            Files.delete(path)
            directory.refresh(false, recursive, null)
            assertTrue(directory.children.isEmpty(), "Deleted 刷新必须更新已经缓存的子节点视图")
            assertFalse(first.isValid, "删除必须退休旧 VF")
            assertEquals(1, events.deleted.size)
            assertSame(first, events.deleted.single())

            Files.writeString(path, "package sample.recreated\nclass Second {}\n", StandardCharsets.UTF_8)
            directory.refresh(false, recursive, null)
            val recreated = directory.children.single()
            assertNotSame(first, recreated, "同路径重建必须创建新的生命周期身份")
            assertSame(recreated, fileSystem.findFileByNioFile(path))
            assertTrue(recreated.isValid)
            assertFalse(first.isValid, "同路径重建不得复活旧 VF")
            ReadAction.run<RuntimeException> {
                val recreatedPsi = requireNotNull(psiManager.findFile(recreated) as? CjFile)
                assertNotSame(firstPsi, recreatedPsi, "删除必须退休旧 PSI 视图")
                assertSame(recreated, recreatedPsi.virtualFile)
                assertEquals(listOf("Second"), declarationNames(recreatedPsi))
            }
            assertEquals(2, events.created.size)
            assertSame(recreated, events.created.last())
            assertEquals(1, events.deleted.size)
        }
    }

    /** 目录 children 未完整展开也必须退休缓存的后代 Document/PSI，同路径重建不能命中旧 view provider。 */
    @Test
    fun `directory deletion retires cached descendant psi before recreation without expanding ancestor children`(
        @TempDir root: Path,
    ) {
        val tree = root.resolve("tree")
        val childPath = Files.createDirectories(tree.resolve("nested")).resolve("Child.cj")
        val firstText = "package sample.directory\nclass First {}\n"
        val secondText = "package sample.directory\nclass Second {}\n"
        Files.writeString(childPath, firstText, StandardCharsets.UTF_8)
        withEnvironment { environment, lifetime ->
            val fileSystem = localFileSystem(environment)
            val rootDirectory = requireNotNull(fileSystem.findFileByNioFile(root))
            assertEquals(listOf("tree"), rootDirectory.children.map { it.name })
            // 直接定位 Child，不展开 tree/nested.children；PSI 缓存不能依赖完整 VFS 子树枚举。
            val first = requireNotNull(fileSystem.findFileByNioFile(childPath))
            val documents = FileDocumentManager.getInstance()
            val firstDocument = requireNotNull(documents.getDocument(first))
            val psiManager = PsiManager.getInstance(environment.project)
            val firstPsi = ReadAction.compute<CjFile, RuntimeException> { requireNotNull(psiManager.findFile(first) as? CjFile) }
            ReadAction.run<RuntimeException> {
                assertEquals(listOf("First"), declarationNames(firstPsi))
                assertEquals(firstText, firstPsi.text)
                assertSame(first, firstPsi.viewProvider.virtualFile)
            }
            val firstView = firstPsi.viewProvider
            val events = observe(root, lifetime)

            val absoluteRoot = root.toAbsolutePath().normalize()
            val absoluteTree = tree.toAbsolutePath().normalize()
            assertTrue(absoluteTree.startsWith(absoluteRoot) && absoluteTree != absoluteRoot, "递归删除只允许当前临时根内的 tree")
            Files.walk(absoluteTree).use { paths ->
                paths.sorted(Comparator.reverseOrder()).forEach { path -> Files.delete(path) }
            }
            rootDirectory.refresh(false, true, null)
            assertTrue(rootDirectory.children.isEmpty())
            assertFalse(first.isValid, "未展开祖先目录也必须退休已缓存 Child VF")
            assertFalse(firstPsi.isValid)
            assertNull(documents.getCachedDocument(first), "目录删除必须移除实际后代的 Document 缓存")
            assertNull(documents.getFile(firstDocument), "旧 Document 不得仍指向已退休 Child")
            assertTrue(events.deleted.any { it.name == "tree" }, "实际目录删除必须发布正式事件")

            Files.createDirectories(childPath.parent)
            Files.writeString(childPath, secondText, StandardCharsets.UTF_8)
            rootDirectory.refresh(false, true, null)
            assertEquals(listOf("tree"), rootDirectory.children.map { it.name })
            val recreated = requireNotNull(fileSystem.findFileByNioFile(childPath))
            assertNotSame(first, recreated)
            assertTrue(recreated.isValid)
            assertFalse(first.isValid)
            val recreatedDocument = requireNotNull(documents.getDocument(recreated))
            assertNotSame(firstDocument, recreatedDocument, "同路径重建必须获得新生命周期的 Document")
            assertEquals(secondText, recreatedDocument.text)
            assertSame(recreated, documents.getFile(recreatedDocument))
            ReadAction.run<RuntimeException> {
                val recreatedPsi = requireNotNull(psiManager.findFile(recreated) as? CjFile)
                assertNotSame(firstPsi, recreatedPsi, "同路径重建不能取回原来的 PSI")
                assertNotSame(firstView, recreatedPsi.viewProvider)
                assertSame(recreated, recreatedPsi.virtualFile)
                assertSame(recreated, recreatedPsi.viewProvider.virtualFile, "新 view provider 必须绑定实际新 VF")
                assertEquals(listOf("Second"), declarationNames(recreatedPsi))
                assertEquals(secondText, recreatedPsi.text)
            }
            assertTrue(events.created.any { it === recreated }, "重建后的 Child 必须发布实际新对象的创建事件")
        }
    }

    /** 第六次扫描取消检查抛 PCE 时不能发布半树或代次；随后正常重试完整发布磁盘变更。 */
    @Test
    fun `cancelled directory scan retains published children and stamps until a successful retry`(
        @TempDir root: Path,
    ) {
        repeat(8) { index ->
            Files.writeString(root.resolve("Existing$index.cj"), "package sample.scan\nclass Existing$index {}\n", StandardCharsets.UTF_8)
        }
        withEnvironment { environment, lifetime ->
            val fileSystem = localFileSystem(environment)
            val directory = requireNotNull(fileSystem.findFileByNioFile(root))
            val publishedChildren = directory.children
            assertEquals(8, publishedChildren.size)
            val publishedStamp = directory.modificationStamp
            val childStamps = publishedChildren.associate { it.name to it.modificationStamp }
            val events = observe(root, lifetime)

            Files.writeString(root.resolve("Existing0.cj"), "package sample.scan\nclass ExistingZeroChanged {}\n", StandardCharsets.UTF_8)
            Files.writeString(root.resolve("Added.cj"), "package sample.scan\nclass Added {}\n", StandardCharsets.UTF_8)
            val nested = Files.createDirectories(root.resolve("nested"))
            Files.writeString(nested.resolve("Nested.cj"), "package sample.scan.nested\nclass Nested {}\n", StandardCharsets.UTF_8)
            val checks = AtomicInteger()
            val cancellationCheck = AtomicInteger()
            val delegate = EmptyProgressIndicator()
            val indicator =
                object : ProgressIndicator by delegate {
                    override fun checkCanceled() {
                        if (checks.incrementAndGet() == 6) {
                            cancellationCheck.set(checks.get())
                            delegate.cancel()
                            throw ProcessCanceledException()
                        }
                        delegate.checkCanceled()
                    }
                }
            assertThrows(ProcessCanceledException::class.java) {
                ProgressManager.getInstance().runProcess(Runnable { directory.refresh(false, true, null) }, indicator)
            }
            assertEquals(6, cancellationCheck.get(), "测试必须在扫描中的确定取消门触发，框架收尾检查不属于该门")
            assertSame(publishedChildren, directory.children, "取消不能替换已发布的目录视图")
            assertEquals(publishedStamp, directory.modificationStamp)
            publishedChildren.forEach { file ->
                assertTrue(file.isValid)
                assertEquals(childStamps.getValue(file.name), file.modificationStamp)
            }
            assertTrue(events.created.isEmpty())
            assertTrue(events.deleted.isEmpty())
            assertTrue(events.contents.isEmpty(), "扫描取消之前不得发布任何变更事件")

            directory.refresh(false, true, null)
            assertEquals(10, directory.children.size)
            assertTrue(directory.modificationStamp > publishedStamp)
            val existing = directory.children.single { it.name == "Existing0.cj" }
            assertSame(publishedChildren.single { it.name == "Existing0.cj" }, existing)
            assertTrue(existing.modificationStamp > childStamps.getValue("Existing0.cj"))
            assertEquals(1, events.contents.size)
            assertSame(existing, events.contents.single())
            assertEquals(setOf("Added.cj", "nested", "Nested.cj"), events.created.map { it.name }.toSet())
            assertTrue(events.deleted.isEmpty())
        }
    }

    private fun declarationNames(file: CjFile): List<String?> = file.declarations.filterIsInstance<CjNamedDeclaration>().map { it.name }

    private fun localFileSystem(environment: CangJieCoreEnvironment): CangJieLocalFileSystem =
        assertInstanceOf(CangJieLocalFileSystem::class.java, environment.applicationEnvironment.localFileSystem)

    private fun observe(
        root: Path,
        lifetime: Disposable,
    ): FileEvents =
        FileEvents(root).also { events ->
            VirtualFileManager.getInstance().addVirtualFileListener(events, lifetime)
        }

    private class FileEvents(
        root: Path,
    ) : VirtualFileListener {
        private val rootPath = root.toAbsolutePath().normalize()
        val created = CopyOnWriteArrayList<VirtualFile>()
        val deleted = CopyOnWriteArrayList<VirtualFile>()
        val contents = CopyOnWriteArrayList<VirtualFile>()

        private fun owns(file: VirtualFile): Boolean =
            Path
                .of(file.path)
                .toAbsolutePath()
                .normalize()
                .startsWith(rootPath)

        override fun fileCreated(event: VirtualFileEvent) {
            if (owns(event.file)) created += event.file
        }

        override fun fileDeleted(event: VirtualFileEvent) {
            if (owns(event.file)) deleted += event.file
        }

        override fun contentsChanged(event: VirtualFileEvent) {
            if (owns(event.file)) contents += event.file
        }
    }

    /** 与既有 CoreEnvironmentTest 相同，真实项目与共享 Application 由写动作中的 Disposer 收尾。 */
    private fun withEnvironment(action: (CangJieCoreEnvironment, Disposable) -> Unit) {
        val lifetime = Disposer.newDisposable("CangJieCoreLocalFileSystemTest")
        val environment = CangJieCoreEnvironment.createForTests(lifetime)
        try {
            action(environment, lifetime)
        } finally {
            environment.applicationEnvironment.application.runWriteAction { Disposer.dispose(lifetime) }
        }
    }
}
