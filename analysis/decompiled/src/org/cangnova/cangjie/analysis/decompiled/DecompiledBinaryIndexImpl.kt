@file:OptIn(
    org.cangnova.cangjie.analysis.api.CaPlatformInterface::class,
    org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirInternals::class,
)

package org.cangnova.cangjie.analysis.decompiled

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.PsiDirectory
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileSystemItem
import com.intellij.psi.util.PsiModificationTracker
import org.cangnova.cangjie.analysis.decompiled.psi.BuiltinsVirtualFileProvider
import org.cangnova.cangjie.analysis.api.decompiled.CaDecompiledBinaryIndex
import org.cangnova.cangjie.analysis.api.platform.modification.CaModificationTracker
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CaModuleProvider
import org.cangnova.cangjie.analysis.api.projectStructure.CaBuiltinsModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaLibraryModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaModule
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
) : CaDecompiledBinaryIndex {
    /**
     * 上次同步 binary index 缓存时观察到的项目结构修改计数。
     */
    @Volatile
    private var knownModificationCount: Long = Long.MIN_VALUE

    /**
     * Library module 对应的 `.cjo` binary index 缓存。
     */
    /** 名字不代表模块身份；同名模块及其根代不能共享文件索引。 */
    private class LibraryIndexKey(val module: CaLibraryModule, val roots: List<String>) {
        override fun equals(other: Any?): Boolean = other is LibraryIndexKey && module === other.module && roots == other.roots
        override fun hashCode(): Int = 31 * System.identityHashCode(module) + roots.hashCode()
    }
    private val libraryIndexes = ConcurrentHashMap<LibraryIndexKey, ModuleBinaryIndex>()

    /**
     * Builtins 目标平台与根列表摘要对应的 `.cjo` binary index 缓存。
     *
     * 键必须带根：SDK 目录整体换掉（例如切换 toolchain）时修改计数未必先变，
     * 只按平台缓存会把旧 SDK 的包名索引留给新 SDK。
     */
    private val builtinsIndexes = ConcurrentHashMap<BuiltinsIndexKey, ModuleBinaryIndex>()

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
    override fun isIndexedLibraryBinary(module: CaLibraryModule, binaryFile: VirtualFile): Boolean {
        refreshIfNeeded()
        return indexFor(module).files.any { it == binaryFile }
    }

    /**
     * 反查库内已索引 `.cjo` 文件的包名。
     *
     * `ModuleBinaryIndex` 以包名为键构建，反查时遍历该缓存映射，
     * 命中即返回，因此不触碰 `CjoBinaryFileReader` 的字节读取路径。
     */
    override fun findLibraryPackageFqName(module: CaLibraryModule, binaryFile: VirtualFile): FqName? {
        refreshIfNeeded()
        return indexFor(module).packageFiles.entries
            .firstOrNull { (_, file) -> file == binaryFile }
            ?.key
    }

    /**
     * 从 `.cjo` 二进制头部读取包全限定名。
     */
    override fun readPackageFqName(binaryFile: VirtualFile): FqName? {
        return CjoBinaryFileReader.readPackageFqName(binaryFile)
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
        val projectStructure = CaModuleProvider.getInstance(project)
        val builtinOwners = knownBuiltinsModules(projectStructure).filter { module ->
            builtinsIndex(module.targetPlatform).files.any { it.url == binaryFile.url }
        }.toList()
        check(builtinOwners.size <= 1) { "Multiple builtins platform owners for " + binaryFile.url }
        builtinOwners.singleOrNull()?.let { return it }

        val owners = projectStructure.allModules.filterIsInstance<CaLibraryModule>()
            .filter { module -> indexFor(module).files.any { it.url == binaryFile.url } }
        check(owners.size <= 1) { "Multiple binary module owners for " + binaryFile.url }
        return owners.singleOrNull()
    }

    /**
     * 返回或构建指定 library module 的 binary index。
     */
    private fun indexFor(module: CaLibraryModule): ModuleBinaryIndex {
        val key = LibraryIndexKey(module, module.binaryRoots.mapNotNull { it.virtualFile?.url }.sorted())
        return libraryIndexes.computeIfAbsent(key) {
            buildIndex(collectBinaryFiles(module.binaryRoots))
        }
    }

    /**
     * 返回或构建指定目标平台的 builtins binary index。
     */
    private fun builtinsIndex(targetPlatform: TargetPlatform): ModuleBinaryIndex {
        val builtinsFiles = BuiltinsVirtualFileProvider.getInstance().getBuiltinVirtualFiles(project)
        val key = BuiltinsIndexKey(targetPlatform, builtinsRootUrls(builtinsFiles))
        // 同一平台换了根列表时丢弃旧根的索引条目。
        builtinsIndexes.entries.removeIf { it.key.targetPlatform == targetPlatform && it.key != key }
        return builtinsIndexes.computeIfAbsent(key) {
            buildIndex(builtinsFiles.toList())
        }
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
     * 根据 `.cjo` 文件集合构建包名到文件的索引。
     *
     * 同一包名出现多次时保留第一个文件，保持索引结果稳定。
     */
    private fun buildIndex(files: List<VirtualFile>): ModuleBinaryIndex {
        val packageFiles = linkedMapOf<FqName, VirtualFile>()
        files.forEach { file ->
            val packageFqName = readPackageFqName(file) ?: return@forEach
            packageFiles.putIfAbsent(packageFqName, file)
        }
        return ModuleBinaryIndex(files, packageFiles)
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
     * 项目结构发生变化时清理 library 与 builtins binary index 缓存。
     */
    private fun refreshIfNeeded() {
        val modificationCount = CaModificationTracker.getInstance(project)?.modificationCount
            ?: PsiModificationTracker.getInstance(project).modificationCount
        if (knownModificationCount == modificationCount) return
        libraryIndexes.clear()
        builtinsIndexes.clear()
        knownModificationCount = modificationCount
    }
}

/**
 * builtins binary index 的缓存键：目标平台 + 根列表摘要。
 */
private data class BuiltinsIndexKey(
    val targetPlatform: TargetPlatform,
    val rootUrls: List<String>,
)

/**
 * 单个 module 或 builtins 平台的 `.cjo` binary index 快照。
 */
internal data class ModuleBinaryIndex(
    /** 参与索引的 `.cjo` 文件列表，顺序与包名索引中首次出现顺序一致。 */
    val files: List<VirtualFile>,

    /** 包全限定名到承载该包的 `.cjo` 文件的映射。 */
    val packageFiles: Map<FqName, VirtualFile>,
)
