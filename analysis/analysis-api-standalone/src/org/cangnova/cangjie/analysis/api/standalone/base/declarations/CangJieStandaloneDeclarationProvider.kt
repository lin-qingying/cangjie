@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

package org.cangnova.cangjie.analysis.api.standalone.base.declarations

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileVisitor
import com.intellij.psi.PsiDirectory
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileSystemItem
import com.intellij.psi.PsiManager
import com.intellij.psi.search.GlobalSearchScope
import org.cangnova.cangjie.analysis.api.decompiled.CaDecompiledBinaryIndex
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieAnnotationsResolver
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieAnnotationsResolverFactory
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieCompositeDeclarationProvider
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieDeclarationProvider
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieDeclarationProviderFactory
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieDeclarationProviderMerger
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieEmptyDeclarationProvider
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieFileBasedDeclarationProvider
import org.cangnova.cangjie.analysis.api.platform.modification.CaModificationTracker
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CaModuleProvider
import org.cangnova.cangjie.analysis.api.projectStructure.CaBuiltinsModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaLibraryModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaSourceModule
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CjAnnotated
import org.cangnova.cangjie.psi.CjClassLikeDeclaration
import org.cangnova.cangjie.psi.CjEnumConstructor
import org.cangnova.cangjie.psi.CjExtend
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjMacroDeclaration
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjNamedPattern
import org.cangnova.cangjie.psi.CjProperty
import org.cangnova.cangjie.psi.CjTypeAlias
import org.cangnova.cangjie.psi.CjTypeStatement
import org.cangnova.cangjie.utils.flatMapToNullableSet
import org.cangnova.cangjie.utils.isCangJieFileType

/**
 * Standalone 平台的声明 provider 工厂。
 *
 * 对齐 Kotlin `KotlinStandaloneDeclarationProviderFactory` 的框架职责：
 * 工厂从当前平台模块图收集作用域内源码文件，并为 low-level session 提供 source declaration provider。
 */
class CangJieStandaloneDeclarationProviderFactory(
    /**
     * 提供 PSI、模块结构和 decompiled binary index 的 standalone project。
     */
    private val project: Project,
) : CangJieDeclarationProviderFactory {
    /**
     * 当前 project 的 standalone 源文件收集器。
     */
    private val fileCollector = CangJieStandaloneSourceFileCollector(project)

    /**
     * 用于从 `.cjo` binary virtual file 恢复 decompiled PSI 文件的 PSI 管理器。
     */
    private val psiManager: PsiManager = PsiManager.getInstance(project)

    /**
     * 为指定搜索作用域创建 declaration provider。
     */
    override fun createDeclarationProvider(
        scope: GlobalSearchScope,
        contextualModule: CaModule?,
    ): CangJieDeclarationProvider =
        when (contextualModule) {
            is CaBuiltinsModule -> {
                createBuiltinsDeclarationProvider(contextualModule, scope)
            }

            is CaLibraryModule -> {
                createLibraryDeclarationProvider(contextualModule, scope)
            }

            is CaSourceModule -> {
                createSourceDeclarationProvider(contextualModule, scope)
            }

            else -> {
                val providers = fileCollector.collect(scope).map(::CangJieFileBasedDeclarationProvider)
                if (providers.isEmpty()) CangJieEmptyDeclarationProvider else CangJieCompositeDeclarationProvider.create(providers)
            }
        }

    /**
     * 与 Kotlin standalone 的按包声明索引一致，源码查找只访问实际包中的文件。
     * 文件输入代次由平台模块追踪器提供；变化后重新收集当前 roots，不保存解析符号或旧 PSI 声明。
     */
    private fun createSourceDeclarationProvider(
        module: CaSourceModule,
        scope: GlobalSearchScope,
    ): CangJieDeclarationProvider {
        val tracker =
            checkNotNull(
                CaModificationTracker.getInstance(project),
            ) { "Source declaration indexing requires the platform module input tracker" }
        var cached: Pair<Long, StandaloneDeclarationProviderIndex>? = null
        val lock = Any()
        return StandalonePackageBucketedDeclarationProvider {
            synchronized(lock) {
                val version = tracker.getModuleModificationCount(module)
                val previous = cached
                if (previous != null && previous.first == version) {
                    previous.second
                } else {
                    val byPackage = LinkedHashMap<FqName, MutableList<CangJieDeclarationProvider>>()
                    val providers =
                        fileCollector.collect(scope).map { file ->
                            val provider = CangJieFileBasedDeclarationProvider(file)
                            // 分桶只需要源文件头；不能为这一事实触发包含局部模式的整树 stub 构建。
                            byPackage.getOrPut(file.packageFqNameByTree) { ArrayList() }.add(provider)
                            provider
                        }
                    StandaloneDeclarationProviderIndex(byPackage.mapValues { it.value.toList() }, emptyList(), providers)
                        .also { cached = version to it }
                }
            }
        }
    }

    /**
     * 从 builtins binary index 收集当前搜索作用域中的反编译 PSI 声明，并按包名 O(1) 分桶。
     *
     * builtins 文件由应用级 virtual-file provider 持有，不属于 standalone source roots；
     * 因此它们必须沿 binary index/decompiler 路径进入声明索引。
     */
    private fun createBuiltinsDeclarationProvider(
        builtinsModule: CaBuiltinsModule,
        scope: GlobalSearchScope,
    ): CangJieDeclarationProvider {
        val packageFiles =
            CaDecompiledBinaryIndex
                .getInstance(project)
                .getBuiltinsPackages(builtinsModule, scope)
        val compiledByPackage = LinkedHashMap<FqName, MutableList<CangJieDeclarationProvider>>(packageFiles.size)
        val allProviders = ArrayList<CangJieDeclarationProvider>(packageFiles.size)
        for ((packageFqName, binaryFile) in packageFiles) {
            val file = psiManager.findFile(binaryFile) as? CjFile ?: continue
            val provider = CangJieFileBasedDeclarationProvider(file, packageFqName)
            compiledByPackage.getOrPut(packageFqName) { ArrayList(1) }.add(provider)
            allProviders.add(provider)
        }
        return when (allProviders.size) {
            0 -> {
                CangJieEmptyDeclarationProvider
            }

            1 -> {
                allProviders.single()
            }

            else -> {
                StandalonePackageBucketedDeclarationProvider(
                    compiledByPackage = compiledByPackage,
                    dynamicSourceProviders = emptyList(),
                    allProviders = allProviders,
                )
            }
        }
    }

    /**
     * 对齐 Kotlin standalone declaration provider 对 library module 的 owner 边界：
     * source-like provider 只看 `allSourceFiles`，而 binary library 的声明事实必须绑定到库自己的
     * binary roots / decompiled PSI，不能继续错误依赖 source-file collector。
     */
    private fun createLibraryDeclarationProvider(
        libraryModule: CaLibraryModule,
        scope: GlobalSearchScope,
    ): CangJieDeclarationProvider {
        val binaryIndex = CaDecompiledBinaryIndex.getInstance(project)
        val rootFiles = fileCollector.collectFromRoots(libraryModule.binaryRoots, scope)
        val decompiledFiles =
            binaryIndex
                .getBinaryFiles(libraryModule)
                .asSequence()
                .filter(scope::contains)
                .mapNotNull { binaryFile -> psiManager.findFile(binaryFile) as? CjFile }
                .toList()

        val uniqueFiles =
            (rootFiles + decompiledFiles)
                .distinctBy { file -> file.virtualFile?.url ?: file.name }
        if (uniqueFiles.isEmpty()) return CangJieEmptyDeclarationProvider

        val compiledByPackage = LinkedHashMap<FqName, MutableList<CangJieDeclarationProvider>>()
        val dynamicSourceProviders = ArrayList<CangJieDeclarationProvider>()
        val allProviders = ArrayList<CangJieDeclarationProvider>(uniqueFiles.size)

        for (file in uniqueFiles) {
            // `.cjo` 的包名取自 binary index 已在构建期解析的 header，不经 `CjFile.packageFqName`；
            // 后者读 green stub，在 stub 索引期向索引索要尚未索引的另一个文件，平台直接报错。
            // 判据是"该文件是否属于本库模块已索引的 `.cjo` 集合"，
            // 而不是 `isCompiled`：索引内的 `.cjo` 一律有可读包名，
            // 库内 stub-origin 源文件不在索引内，其包名来自自身 PSI，读取安全。
            // 与 builtins 分支同源，也与官方 `CjoManagerImpl::UpdateSearchPath` 的包全集语义一致。
            val packageFqName =
                file.virtualFile
                    ?.let { binaryIndex.findLibraryPackageFqName(libraryModule, it) }
            if (packageFqName != null) {
                val provider = CangJieFileBasedDeclarationProvider(file, packageFqName)
                compiledByPackage.getOrPut(packageFqName) { ArrayList(1) }.add(provider)
                allProviders.add(provider)
            } else {
                val provider = CangJieFileBasedDeclarationProvider(file)
                dynamicSourceProviders.add(provider)
                allProviders.add(provider)
            }
        }

        return when {
            allProviders.size == 1 -> {
                allProviders.single()
            }

            compiledByPackage.isEmpty() -> {
                CangJieCompositeDeclarationProvider.create(allProviders)
            }

            else -> {
                StandalonePackageBucketedDeclarationProvider(
                    compiledByPackage = compiledByPackage,
                    dynamicSourceProviders = dynamicSourceProviders,
                    allProviders = allProviders,
                )
            }
        }
    }
}

/**
 * 按包名对已从 `.cjo` 二进制头部解析出稳定包名的 provider 做 O(1) 分桶。
 *
 * 避免 builtins / library 跨包名称查找每次线性遍历几十个 `.cjo` provider。
 */
private data class StandaloneDeclarationProviderIndex(
    val indexedByPackage: Map<FqName, List<CangJieDeclarationProvider>>,
    val dynamicSourceProviders: List<CangJieDeclarationProvider>,
    val allProviders: List<CangJieDeclarationProvider>,
)

private class StandalonePackageBucketedDeclarationProvider(
    private val index: () -> StandaloneDeclarationProviderIndex,
) : CangJieDeclarationProvider {
    constructor(
        compiledByPackage: Map<FqName, List<CangJieDeclarationProvider>>,
        dynamicSourceProviders: List<CangJieDeclarationProvider>,
        allProviders: List<CangJieDeclarationProvider>,
    ) : this(StandaloneDeclarationProviderIndex(compiledByPackage, dynamicSourceProviders, allProviders))

    private constructor(index: StandaloneDeclarationProviderIndex) : this({ index })

    private val indexedByPackage get() = index().indexedByPackage
    private val dynamicSourceProviders get() = index().dynamicSourceProviders
    private val allProviders get() = index().allProviders

    private fun providersForPackage(packageFqName: FqName): List<CangJieDeclarationProvider> {
        val compiled = indexedByPackage[packageFqName]
        if (compiled.isNullOrEmpty()) return dynamicSourceProviders
        if (dynamicSourceProviders.isEmpty()) return compiled
        return ArrayList<CangJieDeclarationProvider>(dynamicSourceProviders.size + compiled.size).apply {
            addAll(dynamicSourceProviders)
            addAll(compiled)
        }
    }

    override fun getClassLikeDeclarationByClassId(classId: ClassId): CjClassLikeDeclaration? =
        providersForPackage(classId.packageFqName).firstNotNullOfOrNull { it.getClassLikeDeclarationByClassId(classId) }

    override fun getAllClassesByClassId(classId: ClassId): Collection<CjTypeStatement> =
        providersForPackage(classId.packageFqName).flatMap { it.getAllClassesByClassId(classId) }

    override fun getAllTypeAliasesByClassId(classId: ClassId): Collection<CjTypeAlias> =
        providersForPackage(classId.packageFqName).flatMap { it.getAllTypeAliasesByClassId(classId) }

    override fun getTopLevelCangJieClassLikeDeclarationNamesInPackage(packageFqName: FqName): Set<Name> =
        providersForPackage(packageFqName).flatMapTo(mutableSetOf()) {
            it.getTopLevelCangJieClassLikeDeclarationNamesInPackage(packageFqName)
        }

    override fun getTopLevelProperties(callableId: CallableId): Collection<CjProperty> =
        providersForPackage(callableId.packageName).flatMapTo(mutableListOf()) { it.getTopLevelProperties(callableId) }

    override fun getTopLevelPatternBindings(callableId: CallableId): Collection<CjNamedPattern> =
        providersForPackage(callableId.packageName).flatMap { it.getTopLevelPatternBindings(callableId) }

    override fun getTopLevelFunctions(callableId: CallableId): Collection<CjNamedFunction> =
        providersForPackage(callableId.packageName).flatMapTo(mutableListOf()) { it.getTopLevelFunctions(callableId) }

    override fun getTopLevelMacros(callableId: CallableId): Collection<CjMacroDeclaration> =
        providersForPackage(callableId.packageName).flatMapTo(mutableListOf()) { it.getTopLevelMacros(callableId) }

    override fun getTopLevelEnumConstructors(callableId: CallableId): Collection<CjEnumConstructor> =
        providersForPackage(callableId.packageName).flatMap { it.getTopLevelEnumConstructors(callableId) }.distinct()

    override fun getTopLevelEnumConstructorNamesInPackage(packageFqName: FqName): Set<Name> =
        providersForPackage(packageFqName).flatMapTo(linkedSetOf()) {
            it.getTopLevelEnumConstructorNamesInPackage(packageFqName)
        }

    override fun getTopLevelCallableFiles(callableId: CallableId): Collection<CjFile> =
        providersForPackage(callableId.packageName).flatMapTo(mutableListOf()) { it.getTopLevelCallableFiles(callableId) }

    override fun getTopLevelExtends(): Collection<CjExtend> = allProviders.flatMapTo(mutableListOf()) { it.getTopLevelExtends() }

    override fun getTopLevelExtendFiles(): Collection<CjFile> = allProviders.flatMapTo(mutableListOf()) { it.getTopLevelExtendFiles() }

    override fun getTopLevelCallableNamesInPackage(packageFqName: FqName): Set<Name> =
        providersForPackage(packageFqName).flatMapTo(mutableSetOf()) {
            it.getTopLevelCallableNamesInPackage(packageFqName)
        }

    override fun getPackageFiles(
        packageFqName: FqName,
        organizationName: Name?,
        includeSubpackages: Boolean,
    ): Collection<CjFile> {
        val candidates =
            if (!includeSubpackages) {
                providersForPackage(packageFqName)
            } else {
                ArrayList<CangJieDeclarationProvider>(dynamicSourceProviders.size + 8).apply {
                    addAll(dynamicSourceProviders)
                    for ((pkg, providers) in indexedByPackage) {
                        if (pkg == packageFqName || pkg.startsWith(packageFqName)) {
                            addAll(providers)
                        }
                    }
                }
            }
        return candidates.flatMap { it.getPackageFiles(packageFqName, organizationName, includeSubpackages) }.distinct()
    }

    override fun findFilesForFacadeByPackage(packageFqName: FqName): Collection<CjFile> =
        providersForPackage(packageFqName).flatMapTo(mutableListOf()) { it.findFilesForFacadeByPackage(packageFqName) }

    override fun findFilesForFacade(facadeFqName: FqName): Collection<CjFile> =
        providersForPackage(facadeFqName.parent()).flatMapTo(mutableListOf()) { it.findFilesForFacade(facadeFqName) }

    override fun findInternalFilesForFacade(facadeFqName: FqName): Collection<CjFile> =
        providersForPackage(facadeFqName.parent()).flatMapTo(mutableListOf()) { it.findInternalFilesForFacade(facadeFqName) }

    override fun computePackageNames(): Set<String>? = allProviders.flatMapToNullableSet { it.computePackageNames() }

    override val hasSpecificClassifierPackageNamesComputation: Boolean get() = false

    override val hasSpecificCallablePackageNamesComputation: Boolean get() = false
}

/**
 * Standalone 平台的声明 provider 合并器。
 */
class CangJieStandaloneDeclarationProviderMerger : CangJieDeclarationProviderMerger {
    /**
     * 将多个 declaration provider 合并为组合 provider。
     */
    override fun merge(providers: List<CangJieDeclarationProvider>): CangJieDeclarationProvider =
        CangJieCompositeDeclarationProvider.create(providers)
}

/**
 * Standalone 平台的注解解析器工厂。
 *
 * 当前仓颉 standalone 平台没有独立注解索引，空解析器表示“不提供额外索引事实”。
 */
class CangJieStandaloneAnnotationsResolverFactory : CangJieAnnotationsResolverFactory {
    /**
     * 返回 standalone 平台当前使用的空注解索引解析器。
     */
    override fun createAnnotationResolver(searchScope: GlobalSearchScope): CangJieAnnotationsResolver =
        CangJieStandaloneEmptyAnnotationsResolver
}

/**
 * 不提供额外注解索引事实的 standalone 注解解析器。
 */
private object CangJieStandaloneEmptyAnnotationsResolver : CangJieAnnotationsResolver {
    /**
     * 当前实现不按注解 class id 反查声明。
     */
    override fun declarationsByAnnotation(annotationClassId: ClassId): Set<CjAnnotated> = emptySet()

    /**
     * 当前实现不记录声明上的注解 class id 集合。
     */
    override fun annotationsOnDeclaration(declaration: CjAnnotated): Set<ClassId> = emptySet()
}

/**
 * 从当前平台模块图收集作用域内仓颉源码文件。
 */
internal class CangJieStandaloneSourceFileCollector(
    /**
     * 提供 project structure 和 PSI 管理器的 standalone project。
     */
    private val project: Project,
) {
    /**
     * 从虚拟文件恢复 PSI 文件的管理器。
     */
    private val psiManager: PsiManager = PsiManager.getInstance(project)

    /**
     * 当前 project 的模块结构 provider。
     */
    private val moduleProvider: CaModuleProvider
        get() = CaModuleProvider.getInstance(project)

    /**
     * 从当前模块图全部 source files 中收集位于 [scope] 内的仓颉文件。
     */
    fun collect(scope: GlobalSearchScope): List<CjFile> = collectFromRoots(moduleProvider.allSourceFiles, scope)

    /**
     * 为 standalone source roots 与 stub-origin library roots 提供同一套 PSI 文件收集规则。
     */
    fun collectFromRoots(
        roots: Iterable<PsiFileSystemItem>,
        scope: GlobalSearchScope,
    ): List<CjFile> =
        buildList {
            roots.forEach { sourceRoot ->
                collectFromSourceRoot(sourceRoot, scope, this)
            }
        }.distinctBy { file -> file.virtualFile ?: file }

    /**
     * 从单个 source root 收集仓颉文件。
     */
    private fun collectFromSourceRoot(
        sourceRoot: PsiFileSystemItem,
        scope: GlobalSearchScope,
        destination: MutableList<CjFile>,
    ) {
        when (sourceRoot) {
            is CjFile -> addIfInScope(sourceRoot, scope, destination)
            is PsiFile -> (sourceRoot as? CjFile)?.let { addIfInScope(it, scope, destination) }
            is PsiDirectory -> collectFromDirectory(sourceRoot, scope, destination)
        }
    }

    /**
     * 递归遍历目录并收集位于搜索作用域内的仓颉文件。
     */
    private fun collectFromDirectory(
        directory: PsiDirectory,
        scope: GlobalSearchScope,
        destination: MutableList<CjFile>,
    ) {
        VfsUtilCore.visitChildrenRecursively(
            directory.virtualFile,
            object : VirtualFileVisitor<Void>() {
                override fun visitFile(file: VirtualFile): Boolean {
                    if (file.isDirectory || !file.isCangJieFileType()) {
                        return true
                    }
                    if (!scope.contains(file)) {
                        return true
                    }
                    (psiManager.findFile(file) as? CjFile)?.let(destination::add)
                    return true
                }
            },
        )
    }

    /**
     * 如果文件没有虚拟文件或虚拟文件位于作用域内，则加入目标列表。
     */
    private fun addIfInScope(
        file: CjFile,
        scope: GlobalSearchScope,
        destination: MutableList<CjFile>,
    ) {
        val virtualFile = file.virtualFile
        if (virtualFile == null || scope.contains(virtualFile)) {
            destination += file
        }
    }
}
