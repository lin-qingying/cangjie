@file:OptIn(
    org.cangnova.cangjie.analysis.api.CaPlatformInterface::class,
    org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirInternals::class,
)

package org.cangnova.cangjie.analysis.decompiled

import com.intellij.openapi.Disposable
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.PsiDirectory
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileSystemItem
import com.intellij.psi.search.GlobalSearchScope
import org.cangnova.cangjie.analysis.api.decompiled.CaDecompiledBinaryIndex
import org.cangnova.cangjie.analysis.api.platform.CangJieMessageBusProvider
import org.cangnova.cangjie.analysis.api.platform.modification.KotlinGlobalModuleStateModificationEvent
import org.cangnova.cangjie.analysis.api.platform.modification.KotlinModificationEvent
import org.cangnova.cangjie.analysis.api.platform.modification.KotlinModificationEventListener
import org.cangnova.cangjie.analysis.api.platform.modification.KotlinModuleStateModificationEvent
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CaModuleProvider
import org.cangnova.cangjie.analysis.api.projectStructure.CaBuiltinsModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaLibraryModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaModule
import org.cangnova.cangjie.analysis.decompiled.psi.BuiltinsVirtualFileProvider
import org.cangnova.cangjie.analysis.decompiler.stub.file.CjoBinaryFileReader
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.platform.TargetPlatform
import java.util.concurrent.ConcurrentHashMap

/**
 * 对外 `.cjo` binary index facade。
 *
 * 根模块只负责装配公开服务，
 * 不再承载反序列化与 PSI 构造实现。
 */
class DecompiledBinaryIndexImpl(
    /**
     * 提供项目结构、修改计数、builtins session factory 等服务的 IntelliJ project。
     */
    private val project: Project,
) : CaDecompiledBinaryIndex,
    Disposable {
    /**
     * 上次同步 binary index 缓存时观察到的 VFS 结构修改计数。
     *
     * `.cjo` 二进制索引只受 VFS 结构变更、二进制文件内容戳变更以及模块状态变更影响，
     * 绝不随普通 `.cj` 源码编辑（`PsiModificationTracker`）整库清空重读。
     */
    @Volatile
    private var knownVfsStructureModificationCount: Long = Long.MIN_VALUE

    /**
     * 单 `.cjo` 文件的轻量包名头部缓存，按 `(modificationStamp, timeStamp, length)` 校验。
     *
     * 即使目录结构变化触发索引快照重建，未改动的 `.cjo` 文件也不必重新从磁盘读取 FlatBuffers 字节。
     */
    private val filePackageCache = ConcurrentHashMap<VirtualFile, CachedCjoPackageName>()

    /**
     * Library module 索引键：名字不代表模块身份，同名模块及其根代不能共享文件索引。
     */
    private class LibraryIndexKey(
        val module: CaLibraryModule,
        val roots: List<String>,
    ) {
        override fun equals(other: Any?): Boolean = other is LibraryIndexKey && module === other.module && roots == other.roots

        override fun hashCode(): Int = 31 * System.identityHashCode(module) + roots.hashCode()
    }

    /**
     * Library module 对应的 `.cjo` binary index 缓存。
     */
    private val libraryIndexes = ConcurrentHashMap<LibraryIndexKey, ModuleBinaryIndex>()

    /**
     * Builtins 目标平台与根列表摘要对应的 `.cjo` binary index 缓存。
     *
     * 键必须带根：SDK 目录整体换掉（例如切换 toolchain）时修改计数未必先变，
     * 只按平台缓存会把旧 SDK 的包名索引留给新 SDK。
     */
    private val builtinsIndexes = ConcurrentHashMap<BuiltinsIndexKey, ModuleBinaryIndex>()

    init {
        project
            .getService(CangJieMessageBusProvider::class.java)
            ?.getMessageBus()
            ?.connect(this)
            ?.subscribe(
                KotlinModificationEvent.TOPIC,
                KotlinModificationEventListener(::onModificationEvent),
            )
    }

    private fun onModificationEvent(event: KotlinModificationEvent) {
        when (event) {
            is KotlinGlobalModuleStateModificationEvent -> {
                libraryIndexes.clear()
                builtinsIndexes.clear()
            }

            is KotlinModuleStateModificationEvent -> {
                when (val module = event.module) {
                    is CaLibraryModule -> {
                        libraryIndexes.entries.removeIf { it.key.module === module }
                    }

                    is CaBuiltinsModule -> {
                        builtinsIndexes.clear()
                    }

                    else -> {
                        Unit
                    }
                }
            }

            else -> {
                // 源码块内/块外修改不改变已编译 `.cjo` 二进制归属，保留全部二进制索引缓存。
                Unit
            }
        }
    }

    override fun dispose() {
        libraryIndexes.clear()
        builtinsIndexes.clear()
        filePackageCache.clear()
    }

    /**
     * 返回指定 library module 可见的 `.cjo` 二进制文件列表。
     */
    override fun getBinaryFiles(module: CaLibraryModule): List<VirtualFile> {
        refreshIfNeeded()
        return indexFor(module).files
    }

    /**
     * 返回指定 builtins module 可见的 `.cjo` 二进制文件列表。
     */
    override fun getBinaryFiles(module: CaBuiltinsModule): List<VirtualFile> {
        refreshIfNeeded()
        return builtinsIndex(module.targetPlatform).files
    }


    /** 返回指定 builtins platform 在搜索作用域内的缓存 package 文件映射。 */
    override fun getBuiltinsPackages(
        module: CaBuiltinsModule,
        searchScope: GlobalSearchScope,
    ): Map<FqName, VirtualFile> {
        refreshIfNeeded()
        return getBuiltinsPackages(module.targetPlatform, searchScope)
    }

    /**
     * 返回当前项目 builtins modules 在搜索作用域内的缓存 package 文件映射。
     *
     * 复用索引构建时解析的 package header；stub 构建期间不再遍历并读取整个 builtins 文件集。
     */
    override fun getBuiltinsPackages(searchScope: GlobalSearchScope): Map<FqName, VirtualFile> {
        refreshIfNeeded()
        val projectStructure = CaModuleProvider.getInstance(project)
        val targetPlatforms =
            knownBuiltinsModules(projectStructure)
                .map { module -> module.targetPlatform }
                .toList()
                .ifEmpty {
                    projectStructure.snapshot.allModules
                        .map { it.targetPlatform }
                        .distinct()
                }

        return buildMap {
            targetPlatforms.forEach { targetPlatform ->
                builtinsIndex(targetPlatform).packageFiles.forEach { (packageName, file) ->
                    if (searchScope.contains(file)) putIfAbsent(packageName, file)
                }
            }
        }
    }

    /** 按指定 builtins platform 返回作用域内的 package 文件映射。 */
    private fun getBuiltinsPackages(
        targetPlatform: TargetPlatform,
        searchScope: GlobalSearchScope,
    ): Map<FqName, VirtualFile> = buildMap {
        builtinsIndex(targetPlatform).packageFiles.forEach { (packageName, file) ->
            if (searchScope.contains(file)) put(packageName, file)
        }
    }

    /**
     * 返回指定库模块在作用域内的缓存 package 文件映射。
     *
     * 复用索引构建期解析的 package header，调用点不再逐文件重读 `.cjo` 字节。
     */
    override fun getLibraryPackages(
        module: CaLibraryModule,
        searchScope: GlobalSearchScope,
    ): Map<FqName, VirtualFile> {
        refreshIfNeeded()
        return buildMap {
            indexFor(module).packageFiles.forEach { (packageName, file) ->
                if (searchScope.contains(file)) put(packageName, file)
            }
        }
    }

    /**
     * 判定指定文件是否属于该库模块已索引的 `.cjo` 集合。
     *
     * 这是"能否从二进制头取得包身份"的唯一判据：`.cjo` 之外的库内文件
     * （stub-origin 源文件、宏调用文件）不在索引内，其包名来自自身 PSI。
     */
    override fun isIndexedLibraryBinary(
        module: CaLibraryModule,
        binaryFile: VirtualFile,
    ): Boolean {
        refreshIfNeeded()
        return binaryFile in indexFor(module).fileSet
    }

    /**
     * 反查库内已索引 `.cjo` 文件的包名。
     *
     * 直接命中缓存中的反向映射，O(1) 返回，不触碰 `CjoBinaryFileReader` 的字节读取路径。
     */
    override fun findLibraryPackageFqName(
        module: CaLibraryModule,
        binaryFile: VirtualFile,
    ): FqName? {
        refreshIfNeeded()
        return indexFor(module).fileToPackage[binaryFile]
    }

    /**
     * 从 `.cjo` 二进制头部读取包全限定名，按文件元信息戳缓存以跳过重复磁盘 I/O。
     */
    override fun readPackageFqName(binaryFile: VirtualFile): FqName? {
        if (!binaryFile.isValid) {
            filePackageCache.remove(binaryFile)
            return CjoBinaryFileReader.readPackageFqName(binaryFile)
        }
        val modificationStamp = binaryFile.modificationStamp
        val timeStamp = binaryFile.timeStamp
        val length = binaryFile.length
        filePackageCache[binaryFile]?.let { cached ->
            if (cached.matches(modificationStamp, timeStamp, length)) {
                return cached.packageFqName
            }
        }
        val packageFqName = CjoBinaryFileReader.readPackageFqName(binaryFile)
        filePackageCache[binaryFile] = CachedCjoPackageName(modificationStamp, timeStamp, length, packageFqName)
        return packageFqName
    }

    /**
     * 在指定 library module 的 binary roots 中查找承载目标包的 `.cjo` 文件。
     */
    override fun findBinaryFile(module: CaLibraryModule, packageFqName: FqName): VirtualFile? {
        refreshIfNeeded()
        return indexFor(module).packageFiles[packageFqName]
    }

    /**
     * 在指定 builtins module 中查找承载目标包的 `.cjo` 文件。
     */
    override fun findBinaryFile(module: CaBuiltinsModule, packageFqName: FqName): VirtualFile? {
        refreshIfNeeded()
        return builtinsIndex(module.targetPlatform).packageFiles[packageFqName]
    }

    /**
     * 在初始模块图明确装配的 builtins modules 中查找目标包的 `.cjo` 文件。
     */
    override fun findBuiltinsBinaryFile(packageFqName: FqName): VirtualFile? {
        refreshIfNeeded()
        val projectStructure = CaModuleProvider.getInstance(project)
        knownBuiltinsModules(projectStructure).forEach { module ->
            builtinsIndex(module.targetPlatform).packageFiles[packageFqName]?.let { return it }
        }
        return null
    }

    /**
     * 查找指定 `.cjo` 文件归属的分析模块。
     *
     * 平台身份只能来自已创建的 module；不从二进制文件或包名选择默认平台。
     * 无上下文入口必须有唯一 owner；跨平台共享同一资源时由带 owner 的 actual reader 指定模块。
     */
    override fun findOwningModule(binaryFile: VirtualFile): CaModule? {
        refreshIfNeeded()
        val targetUrl = binaryFile.url
        val projectStructure = CaModuleProvider.getInstance(project)
        val builtinOwners =
            knownBuiltinsModules(projectStructure)
                .filter { module -> targetUrl in builtinsIndex(module.targetPlatform).fileUrls }
                .toList()
        check(builtinOwners.size <= 1) { "Multiple builtins platform owners for $targetUrl" }
        builtinOwners.singleOrNull()?.let { return it }

        val owners =
            projectStructure.allModules
                .filterIsInstance<CaLibraryModule>()
                .filter { module -> targetUrl in indexFor(module).fileUrls }
        check(owners.size <= 1) { "Multiple binary module owners for $targetUrl" }
        return owners.singleOrNull()
    }

    /**
     * 返回或构建指定 library module 的 binary index。
     *
     * 索引构建（VFS 遍历与 `.cjo` 头部读取）在 `ConcurrentHashMap.compute` 桶锁之外完成，
     * 避免并发线程阻塞在不可取消的哈希桶 monitor 锁上。
     */
    private fun indexFor(module: CaLibraryModule): ModuleBinaryIndex {
        val key = LibraryIndexKey(module, module.binaryRoots.mapNotNull { it.virtualFile?.url }.sorted())
        libraryIndexes[key]?.takeIf(ModuleBinaryIndex::matchesCurrentContent)?.let { return it }
        val built = buildIndex(collectBinaryFiles(module.binaryRoots))
        return libraryIndexes.compute(key) { _, existing ->
            if (existing != null && existing.matchesCurrentContent()) existing else built
        }!!
    }

    /**
     * 返回或构建指定目标平台的 builtins binary index。
     *
     * 索引构建在 `ConcurrentHashMap.compute` 桶锁之外完成，避免阻塞并发 `.cjo` 反编译读动作。
     */
    private fun builtinsIndex(targetPlatform: TargetPlatform): ModuleBinaryIndex {
        val builtinsFiles = BuiltinsVirtualFileProvider.getInstance().getBuiltinVirtualFiles(project)
        val key = BuiltinsIndexKey(targetPlatform, builtinsRootUrls(builtinsFiles))
        // 同一平台换了根列表时丢弃旧根的索引条目。
        builtinsIndexes.entries.removeIf { it.key.targetPlatform == targetPlatform && it.key != key }
        builtinsIndexes[key]?.takeIf(ModuleBinaryIndex::matchesCurrentContent)?.let { return it }
        val built = buildIndex(builtinsFiles.toList())
        return builtinsIndexes.compute(key) { _, existing ->
            if (existing != null && existing.matchesCurrentContent()) existing else built
        }!!
    }

    /**
     * builtins 文件所在目录的 URL 摘要，作为索引缓存键的一部分。
     */
    private fun builtinsRootUrls(builtinsFiles: Collection<VirtualFile>): List<String> =
        builtinsFiles.mapTo(sortedSetOf()) { file -> file.parent?.url ?: file.url }.toList()

    /**
     * 返回项目结构实际 builtins module 身份；同平台不同对象不能在歧义检查前折叠。
     */
    private fun knownBuiltinsModules(projectStructure: CaModuleProvider): Sequence<CaBuiltinsModule> {
        val seen = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<CaBuiltinsModule, Boolean>())
        return projectStructure.snapshot.allModules.asSequence()
            .filterIsInstance<CaBuiltinsModule>()
            .filter(seen::add)
    }

    /**
     * 根据 `.cjo` 文件集合构建包名到文件的索引及 O(1) 反查视图。
     *
     * 同一包名出现多次时保留第一个文件，保持索引结果稳定。
     */
    private fun buildIndex(files: List<VirtualFile>): ModuleBinaryIndex {
        val packageFiles = linkedMapOf<FqName, VirtualFile>()
        val fileToPackage = HashMap<VirtualFile, FqName>(files.size)
        val fileSet = HashSet<VirtualFile>(files.size)
        val fileUrls = HashSet<String>(files.size)
        files.forEach { file ->
            ProgressManager.checkCanceled()
            fileSet += file
            fileUrls += file.url
            val packageFqName = readPackageFqName(file) ?: return@forEach
            if (packageFiles.putIfAbsent(packageFqName, file) == null) {
                fileToPackage[file] = packageFqName
            }
        }
        return ModuleBinaryIndex(
            files = files,
            packageFiles = packageFiles,
            fileToPackage = fileToPackage,
            fileSet = fileSet,
            fileUrls = fileUrls,
            contentStamp = computeContentStamp(files),
        )
    }

    /**
     * 从 PSI 文件系统项集合中递归收集 `.cjo` 二进制文件。
     */
    private fun collectBinaryFiles(items: List<PsiFileSystemItem>): List<VirtualFile> {
        val files = linkedSetOf<VirtualFile>()
        items.forEach { item ->
            when (item) {
                is PsiDirectory -> {
                    VfsUtilCore.iterateChildrenRecursively(item.virtualFile, null) { child ->
                        ProgressManager.checkCanceled()
                        if (!child.isDirectory && CjoBinaryFileReader.isCjoBinaryFile(child)) {
                            files += child
                        }
                        true
                    }
                }

                is PsiFile -> {
                    val virtualFile = item.virtualFile ?: return@forEach
                    if (CjoBinaryFileReader.isCjoBinaryFile(virtualFile)) {
                        files += virtualFile
                    }
                }
            }
        }
        return files.toList()
    }

    /**
     * 仅在 VFS 结构变化（增删/移动文件）时刷新目录级 binary index 缓存；
     * 普通 `.cj` 源码编辑不触发 `.cjo` 索引失效。
     */
    private fun refreshIfNeeded() {
        val vfsStructureModificationCount = VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS.modificationCount
        if (knownVfsStructureModificationCount == vfsStructureModificationCount) return
        libraryIndexes.clear()
        builtinsIndexes.clear()
        filePackageCache.entries.removeIf { !it.key.isValid }
        knownVfsStructureModificationCount = vfsStructureModificationCount
    }
}

/** 单个 `.cjo` 虚拟文件的包名缓存项。 */
private data class CachedCjoPackageName(
    val modificationStamp: Long,
    val timeStamp: Long,
    val length: Long,
    val packageFqName: FqName?,
) {
    fun matches(
        modificationStamp: Long,
        timeStamp: Long,
        length: Long,
    ): Boolean = this.modificationStamp == modificationStamp && this.timeStamp == timeStamp && this.length == length
}

/**
 * builtins binary index 的缓存键：目标平台 + 根列表摘要。
 */
private data class BuiltinsIndexKey(
    val targetPlatform: TargetPlatform,
    val rootUrls: List<String>,
)

/** 计算一组 `.cjo` 虚拟文件的轻量内容指纹（纯内存字段运算，无磁盘 I/O）。 */
private fun computeContentStamp(files: List<VirtualFile>): Long {
    var stamp = files.size.toLong()
    for (file in files) {
        if (!file.isValid) return Long.MIN_VALUE
        stamp = stamp * 31L + file.modificationStamp
        stamp = stamp * 31L + file.timeStamp
        stamp = stamp * 31L + file.length
    }
    return stamp
}

/**
 * 单个 module 或 builtins 平台的 `.cjo` binary index 快照。
 */
internal data class ModuleBinaryIndex(
    /** 参与索引的 `.cjo` 文件列表，顺序与包名索引中首次出现顺序一致。 */
    val files: List<VirtualFile>,
    /** 包全限定名到承载该包的 `.cjo` 文件的映射。 */
    val packageFiles: Map<FqName, VirtualFile>,
    /** 已索引 `.cjo` 文件到其包全限定名的 O(1) 反向映射。 */
    val fileToPackage: Map<VirtualFile, FqName>,
    /** 已索引 `.cjo` 文件集合（O(1) 成员判定）。 */
    val fileSet: Set<VirtualFile>,
    /** 已索引 `.cjo` 文件 URL 集合（O(1) 归属判定）。 */
    val fileUrls: Set<String>,
    /** 构建该快照时所有 `.cjo` 文件的内容元信息指纹。 */
    val contentStamp: Long,
) {
    fun matchesCurrentContent(): Boolean = computeContentStamp(files) == contentStamp
}
