@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

package org.cangnova.cangjie.lsp.analysis

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.StandardFileSystems
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFileSystemItem
import com.intellij.psi.PsiManager
import com.intellij.psi.SmartPointerManager
import com.intellij.psi.SmartPsiElementPointer
import com.intellij.psi.search.GlobalSearchScope
import org.cangnova.cangjie.LanguageVersionSettings
import org.cangnova.cangjie.LanguageVersionSettingsImpl
import org.cangnova.cangjie.analysis.api.permissions.CaAnalysisPermissionRegistry
import org.cangnova.cangjie.analysis.api.platform.CaDeserializedDeclarationsOrigin
import org.cangnova.cangjie.analysis.api.platform.CaPlatformSettings
import org.cangnova.cangjie.analysis.api.platform.modification.CaModificationTracker
import org.cangnova.cangjie.analysis.api.platform.modification.CaSessionInvalidationService
import org.cangnova.cangjie.analysis.api.platform.modification.KotlinModuleStateModificationEvent
import org.cangnova.cangjie.analysis.api.platform.modification.KotlinModuleStateModificationKind
import org.cangnova.cangjie.analysis.api.platform.modification.publishModificationEvent
import org.cangnova.cangjie.analysis.api.platform.permissions.CaAnalysisPermissionChecker
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CaModuleBase
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CaModuleProvider
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CaProjectStructureSnapshot
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CangJieModuleDependentsProviderBase
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CangJieProjectStructureProviderBase
import org.cangnova.cangjie.analysis.api.platform.restrictedAnalysis.CaRestrictedAnalysisService
import org.cangnova.cangjie.analysis.api.projectStructure.CaCjmpCompilationMode
import org.cangnova.cangjie.analysis.api.projectStructure.CaDanglingFileModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaDanglingFileResolutionMode
import org.cangnova.cangjie.analysis.api.projectStructure.CaLibraryModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaNotUnderContentRootModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaSourceModule
import org.cangnova.cangjie.analysis.api.session.CaSessionProvider
import org.cangnova.cangjie.analysis.decompiled.psi.BuiltinsVirtualFileProvider
import org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirInternals
import org.cangnova.cangjie.analysis.low.level.api.cfir.projectStructure.LLCfirBuiltinsSessionFactory
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.cangnova.cangjie.lsp.state.LspWorkspaceModuleDefinition
import org.cangnova.cangjie.lsp.state.LspWorkspaceState
import org.cangnova.cangjie.lsp.state.uriToPathOrNull
import org.cangnova.cangjie.platform.CangJiePlatforms
import org.cangnova.cangjie.platform.TargetPlatform
import org.cangnova.cangjie.psi.CjCodeFragment
import org.cangnova.cangjie.psi.CjFile
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.io.path.isRegularFile

/**
 * LSP 平台下的项目结构事实源。
 *
 * 这里统一维护两类模块：
 * 1. 工作区源码模块：来自 `initialize` / `workspaceFolders` 协商出的真实工程模块；
 * 2. 打开文档快照模块：承载当前编辑中的内存文本，并通过 `contextModule` 回挂到所属工作区模块。
 *
 * LSP 外层的文档事件、工作区事件与 Analysis API 语义查询都必须围绕这份状态工作，
 * 不允许再由不同服务各自推导“当前模块”“可见文件”或“失效边界”。
 */
class AnalysisApiLspProjectStructureState(
    /**
     * 当前 LSP 环境中的 IntelliJ project。
     */
    private val project: Project,
) : CaSessionInvalidationService {
    /**
     * 打开文档对应的 PSI 快照条目。
     */
    private data class OpenDocumentSnapshotEntry(
        /**
         * 当前打开文档的协议层快照。
         */
        val document: LspTextDocument,
        /**
         * 当前文档版本构造出的仓颉 PSI 文件。
         */
        val psiFile: CjFile,
        /**
         * 文档 URI 解析后的规范化本地路径。
         */
        val normalizedPath: Path?,
    )

    /**
     * 工作区外打开文档对应的 dangling module 条目。
     */
    private data class DanglingSnapshotEntry(
        /**
         * 当前打开文档的协议层快照。
         */
        val document: LspTextDocument,
        /**
         * 承载该打开文档的 dangling file module。
         */
        val module: CaLspDanglingFileModule,
        /**
         * dangling module 中的 PSI 文件。
         */
        val psiFile: CjFile,
    )

    /**
     * 工作区源码模块及其可见源码文件索引。
     */
    private data class WorkspaceModuleEntry(
        /**
         * 客户端声明或推导出的模块定义。
         */
        val definition: LspWorkspaceModuleDefinition,
        /**
         * Analysis API 可见的 LSP 源码模块。
         */
        val module: CaLspSourceModule,
        /**
         * 该模块包含的仓颉 PSI 源文件。
         */
        val sourceFiles: List<CjFile>,
        /** 捕获本轮文件输入代次；同一磁盘 PSI 的内容更新也必须使其实际 owner 失效。 */
        val sourceModificationStamps: List<Long>,
        /**
         * 与 [sourceFiles] 顺序对应的文档 URI。
         */
        val sourceDocumentUris: List<String>,
        /**
         * 该模块的规范化源码根路径。
         */
        val sourceRootPaths: List<Path>,
        /**
         * 该模块中由打开文档 overlay 覆盖的 URI 集合。
         */
        val documentUris: Set<String>,
    )

    /** 已在候选图中验证并映射到稳定身份的源码依赖，提交时保留三种边的独立语义。 */
    private data class SourceModuleDependencies(
        val regular: List<CaModule>,
        val dependsOn: List<CaModule>,
        val friends: List<CaModule>,
    )

    /**
     * 工作区磁盘源码文件或 overlay 源码文件的枚举结果。
     */
    private data class WorkspaceSourceFileEntry(
        /**
         * 源文件的规范化本地路径。
         */
        val path: Path,
        /**
         * 源文件对应的仓颉 PSI 文件。
         */
        val psiFile: CjFile,
        /**
         * 磁盘源文件的 IntelliJ virtual file。
         */
        val contentVirtualFile: VirtualFile?,
        /**
         * 源文件对应的 LSP 文档 URI。
         */
        val documentUri: String?,
    )

    /**
     * 当前 project 的 PSI 管理器。
     */
    private val psiManager: PsiManager = PsiManager.getInstance(project)

    /**
     * 全局项目结构修改计数。
     */
    private val globalModificationCount = AtomicLong(0)

    /** 实际模块定义、源码根与 binary roots 图的代次，独立于普通文档内容修改。 */
    private val rootsModificationCount = AtomicLong(0)

    internal val projectRootsModificationCount: Long
        get() = rootsModificationCount.get()

    /**
     * 按模块维护的修改计数。
     */
    private val moduleModificationCounts = ConcurrentHashMap<CaModule, AtomicLong>()

    /**
     * 以模块名称为键的当前工作区源码模块表。
     */
    private val workspaceModulesByName = linkedMapOf<String, WorkspaceModuleEntry>()

    /** 配置中明确给出的 CJO 搜索根拥有独立 binary module，不能归入任意 consumer。 */
    private val libraryModulesByRoot = linkedMapOf<Path, CaLspLibraryModule>()

    /**
     * 打开文档 URI 到所属工作区源码模块的映射。
     */
    private val workspaceModuleByDocumentUri = ConcurrentHashMap<String, CaLspSourceModule>()

    /**
     * 当前打开文档 URI 到 PSI 快照的映射。
     */
    private val openSnapshotsByUri = ConcurrentHashMap<String, OpenDocumentSnapshotEntry>()

    /**
     * 当前 dangling 文档 URI 到 dangling module 的映射。
     */
    private val danglingSnapshotsByUri = ConcurrentHashMap<String, DanglingSnapshotEntry>()

    /**
     * PSI 文件到 LSP 文档 URI 的反向映射。
     */
    private val documentUriByPsiFile = ConcurrentHashMap<CjFile, String>()

    /**
     * PSI 文件到所属 Analysis API 模块的映射。
     */
    private val modulesByPsiFile = ConcurrentHashMap<CjFile, CaModule>()

    /**
     * 当前项目结构中所有 LSP 管理的模块（含活跃目标平台的 builtins 模块）。
     *
     * 对齐 IDE `CaIdeProjectStructureState`：`DecompiledBinaryIndexImpl.findOwningModule` 与
     * `DecompiledCjoModuleDataProvider` 依赖 `allModules` 中的 `CaBuiltinsModule` 识别 stdlib `.cjo` 归属；
     * 若缺失则所有 builtins `.cjo` 会退化为无依赖会话的 detached producer，导致跨包 `FullId` 解析失败。
     */
    @OptIn(LLCfirInternals::class)
    val allModules: List<CaModule>
        get() {
            val baseModules =
                buildList {
                    addAll(workspaceModulesByName.values.map(WorkspaceModuleEntry::module))
                    addAll(libraryModulesByRoot.values)
                    addAll(danglingSnapshotsByUri.values.map(DanglingSnapshotEntry::module))
                }
            val activePlatforms =
                baseModules
                    .map(CaModule::targetPlatform)
                    .distinct()
            val builtinsFactory = LLCfirBuiltinsSessionFactory.getInstance(project)
            return buildList {
                activePlatforms.forEach { platform ->
                    add(builtinsFactory.getBuiltinsModule(platform))
                }
                addAll(baseModules)
            }
        }

    /**
     * 当前项目结构中所有可作为源码根输入的 PSI 文件系统项。
     */
    val allSourceFiles: List<PsiFileSystemItem>
        get() =
            buildList {
                workspaceModulesByName.values.flatMapTo(this) { it.sourceFiles }
                danglingSnapshotsByUri.values.mapTo(this) { it.psiFile }
            }.distinct()

    /**
     * 当前项目结构中可解析的模块集合。
     */
    val allResolvableModules: List<CaModule>
        get() = allModules.filter(CaModule::isResolvable)

    /**
     * 当前项目结构中的源码类模块集合。
     */
    val allSourceLikeModules: List<CaModule>
        get() = allModules.filterIsInstance<CaSourceModule>()

    /**
     * 暴露给 Analysis API 的项目结构快照。
     */
    val snapshot: CaProjectStructureSnapshot
        get() =
            CaProjectStructureSnapshot(
                allModules = allModules,
                allResolvableModules = allResolvableModules,
                allSourceLikeModules = allSourceLikeModules,
                allSourceFiles = allSourceFiles,
            )

    /**
     * 当前全局修改计数。
     */
    val modificationCount: Long
        get() = globalModificationCount.get()

    /**
     * 根据当前工作区定义和打开文档状态提交模块图与文件输入。
     *
     * 打开文档对应的磁盘文件会从工作区源码枚举中显式排除，由 snapshot 模块承载；
     * 这样同一份源码在任一时刻只会有一个真实 use-site 入口，不会同时混入磁盘旧文本和内存快照。
     */
    internal fun configure(
        workspaceState: LspWorkspaceState,
        changedFileUris: Collection<String> = emptyList(),
    ) {
        // 模块图替换、计数更新与 LL/API 退役共用写动作，读者不能观察中间映射。
        ApplicationManager.getApplication().runWriteAction {
            val previousEntries = workspaceModulesByName.values.toList()
            val previousLibraries = libraryModulesByRoot.toMap()
            val previousDanglingEntries = danglingSnapshotsByUri.toMap()
            val previousModules =
                buildSet<CaModule> {
                    addAll(workspaceModulesByName.values.map(WorkspaceModuleEntry::module))
                    addAll(libraryModulesByRoot.values)
                    addAll(danglingSnapshotsByUri.values.map(DanglingSnapshotEntry::module))
                }
            // 在复用模块重绑定依赖之前保存旧图，移除依赖和模块同样需要退休原来的消费者。
            val previousDependencies = dependencyEdges(previousModules)
            val changedPaths = changedFileUris.mapNotNull(String::uriToPathOrNull).map(Path::normalize).distinct()
            changedPaths.forEach(::refreshChangedFileTree)
            // 所有可失败的根、refinement 与库图准备均使用未发布的候选模块。
            val candidateEntries =
                buildWorkspaceModuleEntries(
                    definitions = workspaceState.projectConfiguration().workspaceModules,
                    openSnapshots = openSnapshotsByUri.values.toList(),
                )
            val configuration = workspaceState.projectConfiguration()
            val libraryEntries =
                buildLibraryModules(
                    candidateEntries,
                    configuration.librarySearchPaths,
                )
            val newEntries =
                candidateEntries.map { candidate ->
                    val previous = workspaceModulesByName[candidate.definition.name]
                    if (previous?.definition == candidate.definition && previous.sourceRootPaths == candidate.sourceRootPaths) {
                        candidate.copy(module = previous.module)
                    } else {
                        candidate
                    }
                }
            val canonicalModules =
                buildMap<CaModule, CaModule> {
                    candidateEntries.zip(newEntries).forEach { (candidate, current) -> put(candidate.module, current.module) }
                    libraryEntries.values.forEach { put(it, it) }
                }
            val sourceDependencies =
                candidateEntries.associate { candidate ->
                    canonicalModules.getValue(candidate.module) to
                        SourceModuleDependencies(
                            candidate.module.directRegularDependencies.map(canonicalModules::getValue),
                            candidate.module.directDependsOnDependencies.map(canonicalModules::getValue),
                            candidate.module.directFriendDependencies.map(canonicalModules::getValue),
                        )
                }
            val workspaceDocumentUris = newEntries.flatMapTo(linkedSetOf()) { it.documentUris }
            val rootsChanged =
                previousEntries.map(WorkspaceModuleEntry::definition) != newEntries.map(WorkspaceModuleEntry::definition) ||
                    previousLibraries.keys != libraryEntries.keys ||
                    libraryEntries.any { (root, module) -> previousLibraries[root] !== module }

            val danglingEntries =
                buildDanglingSnapshotEntries(
                    openSnapshots =
                        openSnapshotsByUri.values
                            .filterNot { snapshot -> snapshot.document.uri in workspaceDocumentUris }
                            .sortedBy { snapshot -> snapshot.document.uri },
                    previousEntries = previousDanglingEntries,
                    workspaceEntries = newEntries,
                )
            val currentModules =
                buildSet<CaModule> {
                    addAll(newEntries.map(WorkspaceModuleEntry::module))
                    addAll(libraryEntries.values)
                    addAll(danglingEntries.map(DanglingSnapshotEntry::module))
                }
            val changedModules = (previousModules - currentModules + (currentModules - previousModules)).toMutableSet()
            val previousEntriesByName = previousEntries.associateBy { it.definition.name }
            newEntries.forEach { entry ->
                val previous = previousEntriesByName[entry.definition.name]
                if (previous == null || previous.sourceFiles != entry.sourceFiles ||
                    previous.sourceModificationStamps != entry.sourceModificationStamps
                ) {
                    changedModules.add(entry.module)
                }
                if (changedPaths.any { path -> entry.sourceRootPaths.any { root -> isUnder(root, path) || isUnder(path, root) } }) {
                    changedModules.add(entry.module)
                }
            }
            (previousLibraries.entries + libraryEntries.entries).forEach { (root, module) ->
                if (changedPaths.any { path -> isUnder(root, path) || isUnder(path, root) }) changedModules.add(module)
            }
            val currentDependencies =
                buildMap<CaModule, Set<CaModule>> {
                    sourceDependencies.forEach { (module, inputs) ->
                        put(module, (inputs.regular + inputs.dependsOn + inputs.friends).toSet())
                    }
                    libraryEntries.values.forEach { put(it, emptySet()) }
                    danglingEntries.forEach { put(it.module, setOf(it.module.contextModule)) }
                }
            currentDependencies.forEach { (module, dependencies) ->
                if (previousDependencies[module] != dependencies) changedModules.add(module)
            }
            val dependencies =
                (previousDependencies.keys + currentDependencies.keys).associateWith { module ->
                    previousDependencies[module].orEmpty() + currentDependencies[module].orEmpty()
                }
            val affected = affectedModules(changedModules, dependencies)

            // ModuleState 事件按平台合同在修改前发布，旧会话只能观察已发布的旧依赖图。
            invalidate(affected)

            // 准备与校验已全部完成，从这里开始整体提交稳定模块、映射、代次和会话退役。
            newEntries.forEach { entry ->
                val inputs = sourceDependencies.getValue(entry.module)
                entry.module.replacePsiRoots(entry.sourceFiles)
                entry.module.directRegularDependencies.apply {
                    clear()
                    addAll(inputs.regular)
                }
                entry.module.directDependsOnDependencies.apply {
                    clear()
                    addAll(inputs.dependsOn)
                }
                entry.module.directFriendDependencies.apply {
                    clear()
                    addAll(inputs.friends)
                }
            }
            libraryModulesByRoot.clear()
            libraryModulesByRoot.putAll(libraryEntries)
            workspaceModulesByName.clear()
            workspaceModuleByDocumentUri.clear()
            danglingSnapshotsByUri.clear()
            documentUriByPsiFile.clear()
            modulesByPsiFile.clear()
            newEntries.forEach { entry ->
                workspaceModulesByName[entry.definition.name] = entry
                entry.sourceFiles.forEach { modulesByPsiFile[it] = entry.module }
                entry.sourceFiles.zip(entry.sourceDocumentUris).forEach { (file, uri) -> documentUriByPsiFile[file] = uri }
                entry.documentUris.forEach { workspaceModuleByDocumentUri[it] = entry.module }
            }
            danglingEntries.forEach { entry ->
                danglingSnapshotsByUri[entry.document.uri] = entry
                modulesByPsiFile[entry.psiFile] = entry.module
                documentUriByPsiFile[entry.psiFile] = entry.document.uri
            }
            if (rootsChanged) rootsModificationCount.incrementAndGet()
        }
    }

    /**
     * 为任意 PSI 元素恢复 use-site 模块。
     *
     * 只允许使用显式注册的快照模块或根据真实磁盘路径回溯到工作区源码模块，
     * 不允许退化为“随便取一个模块”的兜底行为。
     */
    internal fun getModule(
        element: PsiElement,
        useSiteModule: CaModule? = null,
    ): CaModule {
        val containingFile =
            element.containingFile as? CjFile
                ?: error("LSP Analysis API 只能为带有仓颉源码文件的元素恢复 use-site 模块：${element.javaClass.simpleName}")

        return getModuleForFile(containingFile, useSiteModule)
            ?: error("LSP Analysis API 未能为 `${containingFile.name}` 恢复所属模块，项目结构与快照状态不一致。")
    }

    /**
     * 返回指定模块及其实际依赖输入的修改计数；无关模块的内容修改不改变此代次。
     */
    internal fun getModuleModificationCount(module: CaModule): Long = moduleModificationCounts[module]?.get() ?: 0L

    /**
     * 根据稳定模块名查找当前项目结构中的模块。
     */
    internal fun getModuleByStableName(stableModuleName: String): CaModule? =
        allModules.firstOrNull { it.stableModuleName == stableModuleName }

    /**
     * 统一恢复 PSI 文件所属模块。
     *
     * 这里的恢复顺序只有两种稳定来源：
     * 1. 打开文档对应的快照模块；
     * 2. 根据磁盘路径回溯到的工作区源码模块。
     */
    internal fun isRegisteredFile(file: CjFile): Boolean = modulesByPsiFile.containsKey(file)

    /** 已登记快照的 owner 优先；未登记磁盘源码必须由实际 contentScope 证明归属。 */
    internal fun getModuleForFile(
        file: CjFile,
        useSiteModule: CaModule? = null,
    ): CaModule? {
        modulesByPsiFile[file]?.let { return it }

        val virtualFile = file.virtualFile ?: return null
        if (file.isCompiled) {
            val owners = libraryModulesByRoot.values.filter { it.contentScope.contains(virtualFile) }
            check(owners.size <= 1) { "Multiple LSP binary owners for ${virtualFile.path}" }
            return owners.singleOrNull()?.also { modulesByPsiFile[file] = it }
        }
        val targetPath = runCatching { Path.of(virtualFile.path).normalize() }.getOrNull() ?: return null
        return findWorkspaceModuleForFile(virtualFile, targetPath, useSiteModule)
    }

    /**
     * 将 PSI 文件稳定映射回文档 URI。
     *
     * 打开文档优先返回真实 LSP 文档 URI；工作区磁盘文件则回退到规范化后的 `file:` URI。
     */
    internal fun documentUriOf(psiFile: CjFile): String? {
        documentUriByPsiFile[psiFile]?.let { return it }
        return psiFile.virtualFile
            ?.path
            ?.let(Path::of)
            ?.toUri()
            ?.toString()
    }

    /**
     * 注册或更新打开文档的 PSI 快照。
     *
     * 这里仅维护“当前文本 -> PSI”的事实，不在此处直接决定模块形态。
     * 工作区内 overlay 与工作区外 dangling 的区分统一延迟到 [configure]。
     */
    @Synchronized
    internal fun upsertOpenDocumentSnapshot(
        document: LspTextDocument,
        psiFile: CjFile,
    ) {
        val previousEntry =
            openSnapshotsByUri.put(
                document.uri,
                OpenDocumentSnapshotEntry(
                    document = document,
                    psiFile = psiFile,
                    normalizedPath = document.uri.uriToPathOrNull()?.normalize(),
                ),
            )
        previousEntry?.psiFile?.let(documentUriByPsiFile::remove)
        documentUriByPsiFile[psiFile] = document.uri
    }

    /**
     * 删除打开文档的 PSI 快照。
     *
     * 文档关闭后，工作区内文件会在下一次 [configure] 时自动回退到磁盘 PSI；
     * 工作区外文档则不再暴露为 dangling module。
     */
    @Synchronized
    internal fun removeOpenDocumentSnapshot(uri: String) {
        val removedEntry = openSnapshotsByUri.remove(uri) ?: return
        documentUriByPsiFile.remove(removedEntry.psiFile)
    }

    /**
     * 查询指定 URI 当前打开文档的分析快照。
     */
    internal fun openDocumentSnapshot(uri: String): LspOpenDocumentAnalysisSnapshot? {
        val entry = openSnapshotsByUri[uri] ?: return null
        return LspOpenDocumentAnalysisSnapshot(
            document = entry.document,
            psiFile = entry.psiFile,
        )
    }

    /**
     * 查找指定打开文档 URI 当前应使用的 use-site 模块。
     *
     * 工作区内 overlay 返回源码模块，工作区外打开文档返回 dangling module。
     */
    internal fun useSiteModuleForOpenDocument(uri: String): CaModule? {
        workspaceModuleByDocumentUri[uri]?.let { return it }
        return danglingSnapshotsByUri[uri]?.module
    }

    /**
     * 使指定模块集合的 Analysis API session 失效。
     *
     * 该方法更新 LSP 自身修改计数，并在存在外部 session invalidation service 时继续委托。
     */
    @OptIn(org.cangnova.cangjie.analysis.api.CaImplementationDetail::class)
    override fun invalidate(modules: Set<CaModule>) {
        if (modules.isEmpty()) return

        // revision、真实 LL session 退役和 API cache 逐出必须在同一次写动作内提交。
        ApplicationManager.getApplication().runWriteAction {
            val affected = affectedModules(modules, dependencyEdges(allModules))
            globalModificationCount.incrementAndGet()
            affected.forEach { module ->
                moduleModificationCounts.computeIfAbsent(module) { AtomicLong(0) }.incrementAndGet()
            }

            affected.forEach { module ->
                // 所有平台观察者共享正式事件；稳定 library 身份的二进制索引也必须收到输入换代。
                project.publishModificationEvent(KotlinModuleStateModificationEvent(module, KotlinModuleStateModificationKind.UPDATE))
            }
            val delegatedInvalidationService = project.getService(CaSessionProvider::class.java) as? CaSessionInvalidationService
            if (delegatedInvalidationService != null) {
                delegatedInvalidationService.invalidate(affected)
            }
        }
    }

    /** regular、refinement、friend 和 dangling context 都是会话输入边，失效只沿反向依赖传播。 */
    private fun dependencyEdges(modules: Collection<CaModule>): Map<CaModule, Set<CaModule>> =
        modules.associateWith { module ->
            buildSet {
                addAll(module.directRegularDependencies)
                addAll(module.directDependsOnDependencies)
                addAll(module.directFriendDependencies)
                if (module is CaDanglingFileModule) add(module.contextModule)
            }
        }

    private fun affectedModules(
        changed: Collection<CaModule>,
        dependencies: Map<CaModule, Set<CaModule>>,
    ): Set<CaModule> {
        val affected = changed.toMutableSet()
        val pending = ArrayDeque(changed)
        while (pending.isNotEmpty()) {
            val dependency = pending.removeFirst()
            dependencies.forEach { (module, inputs) ->
                if (dependency in inputs && affected.add(module)) pending.addLast(module)
            }
        }
        return affected
    }

    /**
     * 根据工作区模块定义和打开文档快照构建源码模块条目。
     */
    private fun buildWorkspaceModuleEntries(
        definitions: List<LspWorkspaceModuleDefinition>,
        openSnapshots: List<OpenDocumentSnapshotEntry>,
    ): List<WorkspaceModuleEntry> {
        val openSnapshotsByPath = linkedMapOf<Path, OpenDocumentSnapshotEntry>()
        openSnapshots.forEach { snapshot ->
            snapshot.normalizedPath?.let { path -> openSnapshotsByPath[path] = snapshot }
        }

        val entries =
            definitions.map { definition ->
                val sourceRootPaths =
                    definition.sourceRootUris
                        .mapNotNull(String::uriToPathOrNull)
                        .map(Path::normalize)
                        .distinct()
                val sourceFileEntries =
                    sourceRootPaths
                        .asSequence()
                        .flatMap { root -> collectWorkspaceSourceFiles(root, openSnapshotsByPath).asSequence() }
                        .distinctBy(WorkspaceSourceFileEntry::path)
                        .sortedBy { entry -> entry.path.toString() }
                        .toList()
                val sourceFiles = sourceFileEntries.map(WorkspaceSourceFileEntry::psiFile)

                val module =
                    CaLspSourceModule(
                        project = project,
                        name = definition.name,
                        psiRoots = sourceFiles,
                        sourceRootPaths = sourceRootPaths,
                        cjmpCompilationMode = definition.cjmpCompilationMode,
                    )
                WorkspaceModuleEntry(
                    definition = definition,
                    module = module,
                    sourceFiles = sourceFiles,
                    sourceModificationStamps = sourceFiles.map { it.modificationStamp },
                    sourceDocumentUris =
                        sourceFileEntries.map { fileEntry ->
                            fileEntry.documentUri ?: fileEntry.path.toUri().toString()
                        },
                    sourceRootPaths = sourceRootPaths,
                    documentUris = sourceFileEntries.mapNotNull(WorkspaceSourceFileEntry::documentUri).toSet(),
                )
            }

        // 建立模块依赖边：`requires` 声明的是其它工作区模块（源码依赖各自成模块）。
        // 没有依赖边时，`import <包名>` 只能按二进制搜索路径解析，纯源码依赖必然 UNRESOLVED。
        val modulesByName = entries.associateBy { entry -> entry.module.name }
        val refinementTargetsByName = entries.groupBy { it.module.name }
        for (entry in entries) {
            for (requiredName in entry.definition.requiredModuleNames) {
                val target = modulesByName[requiredName] ?: continue
                if (target.module !== entry.module) {
                    entry.module.directRegularDependencies += target.module
                }
            }
            for (parentName in entry.definition.dependsOnModuleNames) {
                val parent =
                    checkNotNull(refinementTargetsByName[parentName]?.singleOrNull()) {
                        "Unknown or ambiguous depends_on module `$parentName` for `${entry.module.name}`"
                    }
                check(parent.module !== entry.module) { "A module cannot depend_on itself: ${entry.module.name}" }
                entry.module.directDependsOnDependencies += parent.module
            }
        }
        for (entry in entries) {
            // 与 standalone 一样，由模块模型统一排序并验证完整层级，不能发布带环的图。
            entry.module.transitiveDependsOnDependencies
        }

        return entries
    }

    /**
     * 仓颉平台的 CJO roots 由初始化配置提供；Kotlin 对应职责是 binary module roots 与 regular dependencies。
     * shared roots 只建立一个 owner，缺失或实际多 owner 不制造 consumer-owned 库符号。
     */
    private fun buildLibraryModules(
        sourceEntries: List<WorkspaceModuleEntry>,
        configuredRoots: List<String>,
    ): Map<Path, CaLspLibraryModule> {
        val moduleSpecificRoots = sourceEntries.flatMap { it.definition.packageSearchPaths }.toSet()
        val sharedRoots = configuredRoots.filterNot { it in moduleSpecificRoots }
        val rootsBySource =
            sourceEntries.associateWith { entry ->
                (sharedRoots + entry.definition.packageSearchPaths)
                    .map { raw ->
                        val path = Path.of(raw).toAbsolutePath().normalize()
                        check(Files.isDirectory(path)) { "Configured LSP CJO root is not a directory: $path" }
                        path.toRealPath()
                    }.distinct()
            }
        val roots = rootsBySource.values.flatten().distinct()
        val libraries =
            roots.associateWith { root ->
                val consumers = rootsBySource.filterValues { root in it }.keys
                val platform = consumers.map { it.module.targetPlatform }.distinct().single()
                val virtualRoot = checkNotNull(findLocalVirtualFile(root)) { "CJO root has no VFS view: $root" }
                val psiRoot = checkNotNull(psiManager.findDirectory(virtualRoot)) { "CJO root has no PSI view: $root" }
                libraryModulesByRoot[root]?.takeIf { it.targetPlatform == platform && it.binaryRoots == listOf(psiRoot) }
                    ?: CaLspLibraryModule(project, root, listOf(psiRoot), platform)
            }
        for ((sourceEntry, dependencies) in rootsBySource) {
            sourceEntry.module.directRegularDependencies.addAll(dependencies.map(libraries::getValue))
        }
        return libraries
    }

    /**
     * 为工作区外的打开文档构建 dangling module 条目。
     */
    private fun buildDanglingSnapshotEntries(
        openSnapshots: List<OpenDocumentSnapshotEntry>,
        previousEntries: Map<String, DanglingSnapshotEntry>,
        workspaceEntries: List<WorkspaceModuleEntry>,
    ): List<DanglingSnapshotEntry> {
        return openSnapshots.mapNotNull { snapshot ->
            val contextModule =
                snapshot.normalizedPath?.let { findWorkspaceModuleForPath(it, workspaceEntries) }
                    ?: return@mapNotNull null
            previousEntries[snapshot.document.uri]
                ?.takeIf { it.psiFile === snapshot.psiFile && it.module.contextModule === contextModule }
                ?.let { return@mapNotNull it.copy(document = snapshot.document) }
            DanglingSnapshotEntry(
                document = snapshot.document,
                module =
                    CaLspDanglingFileModule(
                        project = project,
                        documentUri = snapshot.document.uri,
                        psiFile = snapshot.psiFile,
                        contextModule = contextModule,
                        contentVirtualFile = findLocalVirtualFile(snapshot.normalizedPath),
                    ),
                psiFile = snapshot.psiFile,
            )
        }
    }

    /**
     * 枚举指定源码根下的仓颉源码文件，并用打开文档 overlay 替换同路径磁盘文件。
     */
    private fun collectWorkspaceSourceFiles(
        root: Path,
        openSnapshotsByPath: Map<Path, OpenDocumentSnapshotEntry>,
    ): List<WorkspaceSourceFileEntry> {
        if (!Files.exists(root)) return emptyList()

        val candidatePaths = linkedSetOf<Path>()
        candidatePaths += collectSourceFilePaths(root)
        openSnapshotsByPath.keys
            .filter { path -> isUnder(root, path) && path.isCangjieSourceFilePath() && Files.exists(path) }
            .forEach(candidatePaths::add)

        return candidatePaths.mapNotNull { filePath ->
            val normalizedPath = filePath.normalize()
            val openSnapshot = openSnapshotsByPath[normalizedPath]
            if (openSnapshot != null) {
                return@mapNotNull WorkspaceSourceFileEntry(
                    path = normalizedPath,
                    psiFile = openSnapshot.psiFile,
                    contentVirtualFile = findLocalVirtualFile(normalizedPath),
                    documentUri = openSnapshot.document.uri,
                )
            }

            val virtualFile = findLocalVirtualFile(normalizedPath)
            val psiFile =
                when {
                    virtualFile != null -> (psiManager.findFile(virtualFile) as? CjFile) ?: createDiskPsiFile(normalizedPath)
                    else -> createDiskPsiFile(normalizedPath)
                } ?: return@mapNotNull null
            WorkspaceSourceFileEntry(
                path = normalizedPath,
                psiFile = psiFile,
                contentVirtualFile = virtualFile,
                documentUri = normalizedPath.toUri().toString(),
            )
        }
    }

    /**
     * 枚举指定文件或目录下的仓颉源码路径。
     */
    private fun collectSourceFilePaths(root: Path): List<Path> {
        if (!Files.exists(root)) return emptyList()

        return if (Files.isDirectory(root)) {
            Files.walk(root).use { stream ->
                stream
                    .filter { path -> path.isRegularFile() }
                    .filter { path -> path.isCangjieSourceFilePath() }
                    .map(Path::normalize)
                    .toList()
            }
        } else {
            listOf(root.normalize()).filter(Path::isCangjieSourceFilePath)
        }
    }

    /**
     * 根据 URI 查找所属工作区源码模块。
     */
    private fun findWorkspaceModuleForUri(uri: String): CaLspSourceModule? {
        val targetPath = uri.uriToPathOrNull()?.normalize() ?: return null
        return findWorkspaceModuleForPath(targetPath)
    }

    /**
     * 根据本地路径查找最精确的工作区源码模块。
     */
    private fun findWorkspaceModuleForPath(
        targetPath: Path,
        entries: Collection<WorkspaceModuleEntry> = workspaceModulesByName.values,
    ): CaLspSourceModule? =
        entries
            .sortedByDescending { entry -> entry.sourceRootPaths.maxOfOrNull { root -> root.toString().length } ?: 0 }
            .firstOrNull { entry -> entry.sourceRootPaths.any { root -> isUnder(root, targetPath) } }
            ?.module

    /**
     * 根据实际 contentScope 恢复未登记物理源码文件的 owner。
     * 按仓颉 standalone 的 `CaStandaloneProjectStructure.findModuleFor` 根深度规则缩小 LSP 重叠源码根候选，
     * 再要求文件确实属于候选的 contentScope；use-site 只能在最具体的真实 owner 之间消歧。
     * 根深度是 LSP 源码根映射策略；Kotlin standalone 直接按 contentScope 命中顺序选模块。
     */
    private fun findWorkspaceModuleForFile(
        virtualFile: VirtualFile,
        targetPath: Path,
        useSiteModule: CaModule?,
    ): CaLspSourceModule? {
        val matchingRoots =
            workspaceModulesByName.values.mapNotNull { entry ->
                if (!entry.module.contentScope.contains(virtualFile)) return@mapNotNull null
                val rootDepth =
                    entry.sourceRootPaths
                        .filter { root -> isUnder(root, targetPath) }
                        .maxOfOrNull { root -> root.toString().length }
                        ?: return@mapNotNull null
                entry to rootDepth
            }
        val candidates =
            if (matchingRoots.isNotEmpty()) {
                val deepestRoot = matchingRoots.maxOf { (_, rootDepth) -> rootDepth }
                matchingRoots
                    .filter { (_, rootDepth) -> rootDepth == deepestRoot }
                    .map { (entry, _) -> entry.module }
            } else {
                workspaceModulesByName.values
                    .map(WorkspaceModuleEntry::module)
                    .filter { module -> module.contentScope.contains(virtualFile) }
            }.distinct()

        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates.single()
        candidates.firstOrNull { candidate -> candidate === useSiteModule }?.let { return it }

        error(
            "LSP 源码文件 `${virtualFile.path}` 同时属于多个同等具体的 contentScope；" +
                "use-site 模块必须是实际 owner 之一：" + candidates.joinToString { it.moduleDescription },
        )
    }

    /**
     * 判断目标路径是否位于指定根路径下。
     */
    private fun isUnder(
        root: Path,
        target: Path,
    ): Boolean {
        val normalizedRoot = root.normalize()
        return target == normalizedRoot || target.startsWith(normalizedRoot)
    }

    /**
     * 从本地文件系统查找或刷新指定路径的 virtual file。
     */
    private fun findLocalVirtualFile(path: Path): VirtualFile? {
        val localFileSystem = StandardFileSystems.local()
        return localFileSystem.findFileByPath(path.toString())
            ?: localFileSystem.refreshAndFindFileByPath(path.toString())
    }

    /** 创建和删除可能没有叶子 VFS 节点，必须刷新实际存在的父目录以更新目录与二进制视图。 */
    private fun refreshChangedFileTree(path: Path) {
        var directory = if (Files.isDirectory(path)) path else path.parent
        while (directory != null && !Files.isDirectory(directory)) directory = directory.parent
        if (directory != null) {
            StandardFileSystems.local().refreshAndFindFileByPath(directory.toString())?.refresh(false, true)
        }
        // Headless VFS 刷新不保证触发完整的 IDE PSI 重载，物理源码输入需明确重新读取磁盘。
        if (path.isCangjieSourceFilePath() && Files.isRegularFile(path)) {
            StandardFileSystems.local().findFileByPath(path.toString())?.let { file ->
                psiManager.findFile(file)?.let(psiManager::reloadFromDisk)
            }
        }
    }

    /**
     * 为磁盘上的仓颉源码文件创建 PSI 文件。
     */
    private fun createDiskPsiFile(path: Path): CjFile? {
        if (!Files.exists(path) || !path.isRegularFile()) return null
        return LspAnalysisPsiFileFactory.createFile(
            project = project,
            documentUri = path.toUri().toString(),
            fileName = path.fileName.toString(),
            text = Files.readString(path),
        )
    }

    companion object {
        /**
         * 获取当前 project 注册的 LSP 项目结构状态服务。
         */
        fun getInstance(project: Project): AnalysisApiLspProjectStructureState = project.service()
    }
}

/**
 * 打开文档的 Analysis API 快照。
 */
internal data class LspOpenDocumentAnalysisSnapshot(
    /**
     * 当前打开文档的协议层快照。
     */
    val document: LspTextDocument,
    /**
     * 当前文档版本对应的 PSI 文件。
     */
    val psiFile: CjFile,
)

/**
 * LSP 工作区源码模块。
 *
 * 这里显式把 source roots 展开成可解析的 PSI 文件集合，让 Analysis API 看到的是一个真实源码模块，
 * 而不是只包含单文件快照的临时容器。
 */
internal class CaLspSourceModule(
    /**
     * 源码模块所属 project。
     */
    override val project: Project,
    /**
     * LSP 工作区模块名称。
     */
    override val name: String,
    psiRoots: List<PsiFileSystemItem>,
    /**
     * 该源码模块的规范化源码根路径。
     */
    private val sourceRootPaths: List<Path>,
    /** 模块定义中的持久 CJMP 角色，每次工作区模块重建都重新从定义读取。 */
    override val cjmpCompilationMode: CaCjmpCompilationMode? = null,
) : CaModuleBase(),
    CaSourceModule {
    /**
     * 源码模块使用的语言版本设置。
     */
    override val languageVersionSettings: LanguageVersionSettings
        get() = LanguageVersionSettingsImpl.DEFAULT

    /**
     * 该源码模块暴露给 Analysis API 的 PSI 根。
     *
     * 注意：LSP 的 `psiRoots` 是**源码文件**集合（供 content scope/符号提供者按文件消费），
     * 与 IDE 返回源码根目录不同；需要目录语义的调用方应使用 [sourceRoots]。
     */
    @Volatile
    private var currentPsiRoots: List<PsiFileSystemItem> = psiRoots.toList()

    override val psiRoots: List<PsiFileSystemItem>
        get() = currentPsiRoots

    /** 文件输入换代保持实际模块身份；与项目结构映射、会话失效一起在写动作内提交。 */
    internal fun replacePsiRoots(roots: List<PsiFileSystemItem>) {
        check(ApplicationManager.getApplication().isWriteAccessAllowed)
        currentPsiRoots = roots.toList()
    }

    /**
     * 该源码模块的规范化源码根目录路径。
     *
     * 宏展开等需要 `CompilerConfiguration.addCangJieSourceRoot` 目录语义的宿主使用该入口；
     * 不要从 [psiRoots] 反推（它装的是文件）。
     */
    internal val sourceRoots: List<Path>
        get() = sourceRootPaths

    /**
     * 直接 regular 依赖列表。
     */
    override val directRegularDependencies: MutableList<CaModule> = mutableListOf()

    /**
     * 直接 dependsOn 依赖列表。
     */
    override val directDependsOnDependencies: MutableList<CaModule> = mutableListOf()

    /**
     * 直接 friend 依赖列表。
     */
    override val directFriendDependencies: MutableList<CaModule> = mutableListOf()

    /**
     * 该源码模块的目标平台。
     */
    override val targetPlatform: TargetPlatform = CangJiePlatforms.defaultCangJiePlatform

    /**
     * 该模块内容搜索范围。
     */
    override val baseContentScope: GlobalSearchScope =
        buildSourceModuleContentScope(project, sourceRootPaths)

    /**
     * Analysis API 使用的稳定模块名。
     */
    override val stableModuleName: String
        get() = "lsp-source:$name"

    /**
     * 调试和错误信息中展示的模块描述。
     */
    override val moduleDescription: String
        get() = "LSP source module $name"
}

/**
 * 打开文档对应的 use-site 快照模块。
 *
 * 它只承载当前编辑中的内存文本，但通过 `contextModule` 明确指向所属工作区源码模块，
 * 这样单文件分析仍能进入真实工程依赖和可见性边界。
 */
internal class CaLspDanglingFileModule(
    /**
     * dangling module 所属 project。
     */
    override val project: Project,
    /**
     * 打开文档的 LSP URI。
     */
    val documentUri: String,
    /**
     * 当前打开文档版本对应的 PSI 文件。
     */
    private val psiFile: CjFile,
    /**
     * 该 dangling file 依附的工作区上下文模块。
     */
    override val contextModule: CaModule,
    /**
     * 对应磁盘文件的 virtual file，若存在则参与内容 scope。
     */
    private val contentVirtualFile: VirtualFile?,
) : CaModuleBase(),
    CaDanglingFileModule {
    /**
     * 持有打开文档 PSI 的智能指针列表。
     */
    private val filePointers: List<SmartPsiElementPointer<CjFile>> =
        listOf(SmartPointerManager.getInstance(project).createSmartPsiElementPointer(psiFile))

    /**
     * dangling module 的展示名称。
     */
    override val name: String
        get() = documentUri

    /**
     * dangling module 使用的语言版本设置。
     */
    override val languageVersionSettings: LanguageVersionSettings
        get() = LanguageVersionSettingsImpl.DEFAULT

    /**
     * 当前仍然有效的打开文档 PSI 文件。
     */
    override val files: List<CjFile>
        get() = validFilesOrNull ?: error("Dangling file module is invalid")

    /**
     * dangling module 的 PSI 根。
     */
    override val psiRoots: List<PsiFileSystemItem>
        get() = files

    /**
     * dangling file 的解析模式。
     */
    override val resolutionMode: CaDanglingFileResolutionMode
        get() = CaDanglingFileResolutionMode.PREFER_SELF

    /**
     * 当前 dangling file 是否为代码片段。
     */
    override val isCodeFragment: Boolean
        get() = files.any { it is CjCodeFragment || it.isCodeFragment }

    /**
     * 当前 dangling module 是否仍持有有效 PSI。
     */
    override val isValid: Boolean
        get() = validFilesOrNull != null

    /**
     * 直接 regular 依赖列表。
     */
    override val directRegularDependencies: MutableList<CaModule> = mutableListOf()

    /**
     * 直接 dependsOn 依赖列表。
     */
    override val directDependsOnDependencies: MutableList<CaModule> = mutableListOf()

    /**
     * 直接 friend 依赖列表。
     */
    override val directFriendDependencies: MutableList<CaModule> = mutableListOf()

    /**
     * dangling module 继承上下文模块的目标平台。
     */
    override val targetPlatform: TargetPlatform
        get() = contextModule.targetPlatform

    /**
     * dangling file 的内容搜索范围。
     */
    override val baseContentScope: GlobalSearchScope
        get() =
            GlobalSearchScope.filesWithoutLibrariesScope(
                project,
                files.map { it.viewProvider.virtualFile } +
                    listOfNotNull(contentVirtualFile).filterNot { candidate ->
                        files.any { file -> file.viewProvider.virtualFile == candidate }
                    },
            )

    /**
     * Analysis API 使用的稳定模块名。
     */
    override val stableModuleName: String
        get() = documentUri

    /**
     * 调试和错误信息中展示的模块描述。
     */
    override val moduleDescription: String
        get() = "LSP dangling file $documentUri"

    /**
     * 通过智能指针恢复仍有效的 PSI 文件列表。
     */
    private val validFilesOrNull: List<CjFile>?
        get() {
            val result = ArrayList<CjFile>(filePointers.size)
            for (filePointer in filePointers) {
                val file = filePointer.element?.takeIf { it.isValid } ?: return null
                result += file
            }
            return result
        }
}

/**
 * CJO 二进制模块。与 Kotlin KaLibraryModuleImpl 同样只承载显式 roots、scope、platform 和依赖事实。
 * LSP 没有 JVM package parts；这里使用仓颉已有的 PSI binary roots 契约。
 */
internal class CaLspLibraryModule(
    override val project: Project,
    private val binaryRoot: Path,
    override val binaryRoots: List<PsiFileSystemItem>,
    override val targetPlatform: TargetPlatform,
) : CaModuleBase(),
    CaLibraryModule {
    override val libraryName: String = "lsp-binary:${binaryRoot.toUri()}"
    override val directRegularDependencies: List<CaModule> = emptyList()
    override val directDependsOnDependencies: List<CaModule> = emptyList()
    override val directFriendDependencies: List<CaModule> = emptyList()
    override val baseContentScope: GlobalSearchScope =
        object : GlobalSearchScope(project) {
            override fun contains(file: VirtualFile): Boolean =
                Path
                    .of(file.path)
                    .toAbsolutePath()
                    .normalize()
                    .startsWith(binaryRoot)

            override fun isSearchInModuleContent(aModule: com.intellij.openapi.module.Module): Boolean = false

            override fun isSearchInLibraries(): Boolean = true
        }
}

/**
 * 构造源码模块内容搜索范围。
 *
 * 搜索范围只包含给定源码根下的文件，不包含库内容。
 */
private fun buildSourceModuleContentScope(
    project: Project,
    sourceRootPaths: List<Path>,
): GlobalSearchScope {
    if (sourceRootPaths.isEmpty()) {
        return GlobalSearchScope.EMPTY_SCOPE
    }

    return object : GlobalSearchScope(project) {
        /**
         * 判断 virtual file 是否位于任一源码根下。
         */
        override fun contains(file: VirtualFile): Boolean {
            val filePath = runCatching { Path.of(file.path).normalize() }.getOrNull() ?: return false
            return sourceRootPaths.any { root ->
                filePath == root || filePath.startsWith(root)
            }
        }

        /**
         * LSP 源码范围不绑定 IntelliJ module content。
         */
        override fun isSearchInModuleContent(aModule: com.intellij.openapi.module.Module): Boolean = false

        /**
         * LSP 源码范围不包含库文件。
         */
        override fun isSearchInLibraries(): Boolean = false
    }
}

/**
 * Analysis API project structure provider 的 LSP 实现。
 */
internal class AnalysisApiLspProjectStructureProvider(
    /**
     * 当前 LSP project。
     */
    private val project: Project,
) : CangJieProjectStructureProviderBase() {
    /**
     * 当前 project 的 LSP 项目结构状态。
     */
    private val state: AnalysisApiLspProjectStructureState
        get() = AnalysisApiLspProjectStructureState.getInstance(project)

    /**
     * 为 PSI 元素恢复 Analysis API 模块。
     */
    @OptIn(LLCfirInternals::class)
    override fun getModule(
        element: PsiElement,
        useSiteModule: CaModule?,
    ): CaModule {
        val file =
            element.containingFile
                ?: error("LSP Analysis API requires a PSI file with an explicit module or context.")
        val virtualFile = file.virtualFile
        if (file is CjFile && file.isCompiled && virtualFile != null &&
            BuiltinsVirtualFileProvider.getInstance().isInBuiltinRoot(virtualFile, project)
        ) {
            val platforms =
                if (useSiteModule != null) {
                    listOf(useSiteModule.targetPlatform)
                } else {
                    state.allSourceLikeModules.map { it.targetPlatform }.distinct()
                }
            val platform = platforms.single()
            return LLCfirBuiltinsSessionFactory.getInstance(project).getBuiltinsModule(platform)
        }
        computeSpecialModule(file)?.let { return it }
        return state.getModule(element, useSiteModule)
    }

    /** 已登记的 overlay/source/library 文件保持实际模块；只有真正的临时文件走共享 dangling 协议。 */
    override fun isDangling(file: CjFile): Boolean = !file.isCompiled && !state.isRegisteredFile(file) && super.isDangling(file)

    /** LSP 未声明 context 的临时文件不能制造默认 owner。 */
    override fun getNotUnderContentRootModule(project: Project): CaNotUnderContentRootModule =
        error("LSP temporary PSI requires an explicit module or a real source context.")

    /**
     * 查找 dependsOn 指向指定模块的实现模块。
     */
    override fun getImplementingModules(module: CaModule): List<CaModule> =
        state.allModules.filter { module in it.directDependsOnDependencies }

    /**
     * 全局语言版本设置。
     */
    override val globalLanguageVersionSettings: LanguageVersionSettings
        get() = LanguageVersionSettingsImpl.DEFAULT
}

/**
 * Analysis API module provider 的 LSP 实现。
 */
internal class AnalysisApiLspModuleProvider(
    /**
     * 当前 LSP project。
     */
    private val project: Project,
) : CaModuleProvider {
    /**
     * 当前 project 的 LSP 项目结构状态。
     */
    private val state: AnalysisApiLspProjectStructureState
        get() = AnalysisApiLspProjectStructureState.getInstance(project)

    /**
     * 当前项目结构快照。
     */
    override val snapshot: CaProjectStructureSnapshot
        get() = state.snapshot

    /**
     * 当前所有模块。
     */
    override val allModules: List<CaModule>
        get() = state.allModules

    /**
     * 当前可解析模块。
     */
    override val resolvableModules: List<CaModule>
        get() = state.allResolvableModules

    /**
     * 当前源码类模块。
     */
    override val sourceLikeModules: List<CaModule>
        get() = state.allSourceLikeModules

    /**
     * 根据稳定模块名查找模块。
     */
    override fun getModuleByStableName(stableModuleName: String): CaModule? = state.getModuleByStableName(stableModuleName)
}

/** Kotlin module-dependents 平台职责：关系只来自当前登记的实际模块依赖对象。 */
internal class AnalysisApiLspModuleDependentsProvider(
    private val project: Project,
) : CangJieModuleDependentsProviderBase() {
    private val state: AnalysisApiLspProjectStructureState
        get() = AnalysisApiLspProjectStructureState.getInstance(project)

    override fun getDirectDependents(module: CaModule): Set<CaModule> =
        state.allModules.filter { candidate -> module in candidate.allDirectDependencies }.toSet()

    override fun getRefinementDependents(module: CaModule): Set<CaModule> =
        state.allModules.filter { candidate -> module in candidate.transitiveDependsOnDependencies }.toSet()
}

/**
 * Analysis API modification tracker 的 LSP 实现。
 */
internal class AnalysisApiLspModificationTracker(
    /**
     * 当前 LSP project。
     */
    private val project: Project,
) : CaModificationTracker {
    /**
     * 当前 project 的 LSP 项目结构状态。
     */
    private val state: AnalysisApiLspProjectStructureState
        get() = AnalysisApiLspProjectStructureState.getInstance(project)

    /**
     * 全局修改计数。
     */
    override val modificationCount: Long
        get() = state.modificationCount

    /**
     * 指定模块的修改计数。
     */
    override fun getModuleModificationCount(module: CaModule): Long = state.getModuleModificationCount(module)
}

/**
 * LSP 平台的 session 失效服务委托。
 *
 * Project 容器中只保留一份 [AnalysisApiLspProjectStructureState] 作为真实状态源，
 * 其余平台接口都通过这个委托转发，避免 MockProject 中出现多份结构状态。
 */
internal class AnalysisApiLspSessionInvalidationService(
    /**
     * 当前 LSP project。
     */
    private val project: Project,
) : CaSessionInvalidationService {
    /**
     * 当前 project 的 LSP 项目结构状态。
     */
    private val state: AnalysisApiLspProjectStructureState
        get() = AnalysisApiLspProjectStructureState.getInstance(project)

    /**
     * 委托 LSP 项目结构状态执行模块失效。
     */
    override fun invalidate(modules: Set<CaModule>) {
        state.invalidate(modules)
    }
}

/**
 * 判断路径是否为仓颉源码文件路径。
 */
private fun Path.isCangjieSourceFilePath(): Boolean {
    val fileName = fileName?.toString().orEmpty()
    return fileName.endsWith(".cj") || fileName.endsWith(".cjs")
}

/**
 * LSP 平台的受限分析服务。
 */
internal class AnalysisApiLspRestrictedAnalysisService : CaRestrictedAnalysisService {
    /**
     * LSP 平台当前不启用 restricted analysis。
     */
    override val isAnalysisRestricted: Boolean
        get() = false

    /**
     * LSP 平台允许普通分析。
     */
    override val isRestrictedAnalysisAllowed: Boolean
        get() = true

    /**
     * 拒绝 restricted analysis 的错误路径。
     */
    override fun rejectRestrictedAnalysis(): Nothing {
        error("LSP 平台当前未启用 restricted analysis，不应调用 rejectRestrictedAnalysis().")
    }
}

/**
 * LSP 平台设置。
 */
internal class AnalysisApiLspPlatformSettings : CaPlatformSettings {
    /**
     * LSP 已建立真实 compiled PSI/stub 索引，声明恢复与库引用共享其实际 PSI 和模块 owner。
     * 使用现有 STUBS 库工厂，与 IDE 同一协议；CJO 解码仍由既有官方格式 reader 完成。
     */
    override val deserializedDeclarationsOrigin: CaDeserializedDeclarationsOrigin
        get() = CaDeserializedDeclarationsOrigin.STUBS

    /**
     * 是否允许 use-site library module 分析。
     */
    override val allowUseSiteLibraryModuleAnalysis: Boolean
        get() = false
}

/**
 * LSP 平台的分析权限检查器。
 */
internal class AnalysisApiLspPermissionChecker : CaAnalysisPermissionChecker {
    /**
     * 分析权限注册表。
     */
    private val permissionRegistry by lazy(LazyThreadSafetyMode.PUBLICATION) {
        CaAnalysisPermissionRegistry.getInstance()
    }

    /**
     * 判断当前动作中是否允许分析。
     */
    override fun isAnalysisAllowed(): Boolean = permissionRegistry.explicitAnalysisRestriction == null

    /**
     * 返回分析被拒绝时的说明。
     */
    override fun getRejectionReason(): String {
        val restriction =
            permissionRegistry.explicitAnalysisRestriction
                ?: error("Cannot get a rejection reason when analysis is allowed.")
        return "Resolve is explicitly forbidden in the current action: ${restriction.description}."
    }
}
