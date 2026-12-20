

package org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders

import com.intellij.psi.PsiElement
import com.intellij.psi.search.GlobalSearchScope
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieCompositeDeclarationProvider
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieDeclarationProvider
import org.cangnova.cangjie.analysis.api.platform.packages.CangJieCompositePackageProvider
import org.cangnova.cangjie.analysis.api.platform.packages.createPackageProvider
import org.cangnova.cangjie.analysis.api.CaPlatformInterface
import org.cangnova.cangjie.analysis.api.util.withPsiEntry
import org.cangnova.cangjie.analysis.api.util.withVirtualFileEntry
import org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirModuleResolveComponents
import org.cangnova.cangjie.analysis.low.level.api.cfir.projectStructure.llCfirModuleData
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirSession
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders.caches.LLPsiAwareClassLikeSymbolCache
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders.caches.tolerateMissingCachedSymbol
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.CfirElementFinder
import org.cangnova.cangjie.cfir.caches.CfirCache
import org.cangnova.cangjie.cfir.caches.cfirCachesFactory
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.*
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.patterns.bindingVariables
import org.cangnova.cangjie.cfir.resolve.providers.CfirCompositeCachedSymbolNamesProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolNamesProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProviderInternals
import org.cangnova.cangjie.cfir.resolve.providers.cfirProvider
import org.cangnova.cangjie.cfir.resolve.services.collectDirectImportedPackageFqNames
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.cfir.realPsi
import org.cangnova.cangjie.cfir.symbols.*
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.*
import org.cangnova.cangjie.utils.exceptions.errorWithAttachment

/**
 * 面向源码模块的 [LLCangJieSymbolProvider] 实现。
 *
 * 该提供器从模块内容范围内的仓颉 PSI 构建 raw CFIR，并把 class-like、顶层函数、顶层属性和顶层扩展文件暴露为 CFIR 符号。
 * 典型使用方是 [CaSourceModule][org.cangnova.cangjie.analysis.api.projectStructure.CaSourceModule] 对应的低阶分析会话。
 */
@OptIn(CaPlatformInterface::class)
internal class LLCangJieSourceSymbolProvider(
    session: LLCfirSession,
    /**
     * 当前模块的解析组件集合，提供内容范围、raw CFIR 文件构建器和模块数据。
     */
    private val moduleComponents: LLCfirModuleResolveComponents,
    declarationProviderFactory: (GlobalSearchScope) -> CangJieDeclarationProvider?,
) : LLCangJieSymbolProvider(session), LLMultiClassLikeSymbolProvider {
    /**
     * 当前源码模块的**声明来源**搜索范围。
     *
     * 必须使用 [CaModule.baseContentScope]（仅本模块源根），而不是 [CaModule.contentScope]：
     * `contentScope` 已被 content-scope refiner 扩展到依赖模块的文件，
     * 若用它做声明索引，本模块的符号提供器会查到依赖模块（如 `import stdx.*` 的目标）
     * 的声明，再用**本模块**的 `LLCfirModuleResolveComponents` 去构建其 CFIR，
     * 触发 `Modules are inconsistent`（跨模块源码依赖场景必然出现）。
     */
    private val searchScope: GlobalSearchScope
        get() = moduleComponents.module.baseContentScope

    /**
     * 聚合当前内容范围内可用的仓颉声明索引。
     */
    override val declarationProvider = CangJieCompositeDeclarationProvider.create(
        listOfNotNull(
            declarationProviderFactory(searchScope),
        )
    )

    /**
     * 聚合当前内容范围内可用的仓颉包索引。
     */
    override val packageProvider = CangJieCompositePackageProvider.create(
        listOfNotNull(
            session.project.createPackageProvider(searchScope),
        )
    )

    /**
     * 物理扩展声明的文件集合属于 session 的结构版本，发现只执行一次。
     * 块内修改沿用原文件入口；增删声明及导入变化由模块失效创建新的 provider。
     * 此惰性值只查询声明索引，文件构建在其外部执行，避免发现锁与 session 锁交叉。
     */
    private val topLevelExtendFiles =
        session.cfirCachesFactory.createLazyValue {
            declarationProvider
                .getTopLevelExtendFiles()
                .filter { !it.isCompiled }
                .distinctBy { file -> file.virtualFile ?: file }
        }

    /**
     * 绑定当前源码声明索引的缓存名称提供器。
     */
    private val physicalSymbolNamesProvider: CfirSymbolNamesProvider = CfirCompositeCachedSymbolNamesProvider.create(
        session,
        listOfNotNull(
            LLCfirCangJieSymbolNamesProvider(declarationProvider),
        )
    )

    /** 物理 PSI 名称与已发布快照名称的实时并集，避免发布前缓存的名称负结果过滤生成声明。 */
    override val symbolNamesProvider: CfirSymbolNamesProvider = LLCfirMacroAwareSymbolNamesProvider(
        delegate = physicalSymbolNamesProvider,
        snapshotProvider = { moduleComponents.macroSemanticSnapshotStore.snapshot },
    )

    /** 只暴露最终宏快照中能由 registry 来源映射确认的生成声明名称。 */
    override val macroGeneratedSourceDeclarationsNamesProvider: CfirSymbolNamesProvider =
        LLCfirMacroGeneratedSourceNamesProvider { moduleComponents.macroSemanticSnapshotStore.snapshot }

    /**
     * class-like 符号缓存，支持按 [ClassId] 与按 PSI 两种命中路径。
     */
    private val classLikeCache =
        LLPsiAwareClassLikeSymbolCache(session, ::computeClassLikeSymbolByClassId) { declaration: CjClassLikeDeclaration, _ ->
            computeClassLikeSymbolByPsi(declaration)
        }

    /**
     * 根据 [classId] 查询当前源码模块中的 class-like 符号。
     */
    override fun getClassLikeSymbolByClassId(classId: ClassId): CfirClassLikeSymbol<*>? {
        moduleComponents.macroSemanticSnapshotStore.snapshot?.let { snapshot ->
            return snapshot.classifiers(classId).firstOrNull()?.symbol
        }
        if (!symbolNamesProvider.mayHaveTopLevelClassifier(classId)) return null
        return getClassLikeSymbolByClassIdAndDeclaration(classId, classLikeDeclaration = null)
    }

    /**
     * 根据已知 [classLikeDeclaration] 查询 [classId] 对应的 class-like 符号。
     */
    @LLModuleSpecificSymbolProviderAccess
    override fun getClassLikeSymbolByClassId(classId: ClassId, classLikeDeclaration: CjClassLikeDeclaration): CfirClassLikeSymbol<*>? {
        moduleComponents.macroSemanticSnapshotStore.snapshot?.let { snapshot ->
            val sourceClassifiers = snapshot.classifiersForSource(classLikeDeclaration)
                .filter { it.symbol.classId == classId }
            return sourceClassifiers.singleOrNull()?.symbol
        }
        return getClassLikeSymbolByClassIdAndDeclaration(classId, classLikeDeclaration)
    }

    /**
     * 统一按 [classId] 与可选 PSI 上下文查询 class-like 缓存。
     *
     * 有精确声明时走 PSI 键，而不是把声明塞进 ClassId 查询的 context：
     * [org.cangnova.cangjie.cfir.caches.CfirCache] 的命中只看 key，context 只参与首次计算，
     * 用 ClassId 键承载「必须精确到这个声明」的要求，只会命中同一 ClassId 的任意声明。
     */
    @OptIn(LLModuleSpecificSymbolProviderAccess::class)
    private fun getClassLikeSymbolByClassIdAndDeclaration(
        classId: ClassId,
        classLikeDeclaration: CjClassLikeDeclaration?,
    ): CfirClassLikeSymbol<*>? {
        return tolerateMissingCachedSymbol(classId) {
            // 名称索引只负责取当前 PSI 候选；canonical symbol 缓存以实际 provider generation 的 PSI 为键。
            // PSI caches 被清空但文本未改时，ClassId 本身无法区分旧/新源码树。
            val currentDeclaration = classLikeDeclaration
                ?: declarationProvider.getClassLikeDeclarationByClassId(classId)
                ?: return@tolerateMissingCachedSymbol null
            if (currentDeclaration.containingCjFile.isCompiled) {
                return@tolerateMissingCachedSymbol null
            }
            // 非物理文件由自己的 dangling session 提供声明；普通 ClassId 查询没有精确 PSI context。
            // 对位 Kotlin 的无 context 路径，避免把非物理声明送进只服务物理 PSI 的精确缓存。
            if (classLikeDeclaration == null && !currentDeclaration.isPhysical) {
                return@tolerateMissingCachedSymbol classLikeCache.getSymbolByClassId(classId, context = null)
            }
            classLikeCache.getSymbolByPsi<CjClassLikeDeclaration>(classId, currentDeclaration) { it }
        }
    }

    /**
     * 根据 [declaration] PSI 精确查询 [classId] 对应的 class-like 符号。
     */
    @LLModuleSpecificSymbolProviderAccess
    override fun getClassLikeSymbolByPsi(classId: ClassId, declaration: PsiElement): CfirClassLikeSymbol<*>? {
        moduleComponents.macroSemanticSnapshotStore.snapshot?.let { snapshot ->
            val sourceDeclaration = declaration as? CjClassLikeDeclaration ?: return null
            val sourceClassifiers = snapshot.classifiersForSource(sourceDeclaration)
                .filter { it.symbol.classId == classId }
            return sourceClassifiers.singleOrNull()?.symbol
        }
        return tolerateMissingCachedSymbol(classId) {
            classLikeCache.getSymbolByPsi<CjClassLikeDeclaration>(classId, declaration) { it }
        }
    }

    /**
     * 查询 [classId] 对应的全部 class-like 符号。
     *
     * 多声明场景下直接使用 [declarationProvider] 提供的声明集合，确保结果只来自当前模块内容范围。
     */
    override fun getAllClassLikeSymbolsByClassId(classId: ClassId): List<CfirClassLikeSymbol<*>> {
        moduleComponents.macroSemanticSnapshotStore.snapshot?.let { snapshot ->
            return snapshot.classifiers(classId).map { it.symbol }
        }
        val declarations =
            (
                declarationProvider.getAllClassesByClassId(classId) +
                    declarationProvider.getAllTypeAliasesByClassId(classId)
            ).filter { !it.containingCjFile.isCompiled }

        // We're specifically taking the declarations from the declaration provider, so they're guaranteed to be in the symbol provider's
        // module.
        @OptIn(LLModuleSpecificSymbolProviderAccess::class)
        return declarations.mapNotNull { getClassLikeSymbolByPsi(classId, it) }
    }

    /** 将 PSI 精确多声明查询接入编译器公共候选 API，组织过滤前不选择首项。 */
    override fun getClassLikeSymbolsByClassId(classId: ClassId): List<CfirClassLikeSymbol<*>> =
        getAllClassLikeSymbolsByClassId(classId)

    /**
     * 根据 [classId] 与可选 PSI 上下文计算 class-like 符号。
     */
    private fun computeClassLikeSymbolByClassId(classId: ClassId, context: CjClassLikeDeclaration?): CfirClassLikeSymbol<*>? {
        require(context == null || context.isPhysical)
        val classLikeDeclaration = context ?: declarationProvider.getClassLikeDeclarationByClassId(classId) ?: return null
        if (classLikeDeclaration.containingCjFile.isCompiled) return null

        if (classLikeDeclaration.getClassId() == null) return null
        return findClassLikeSymbol(classId, classLikeDeclaration) { file ->
            // 这里已经拿到了精确 PSI，优先按同一份声明做映射，
            // 避免仅靠 ClassId 路径搜索时被当前 CFIR 结构差异误伤。
            (CfirElementFinder.findDeclaration(file, classLikeDeclaration) as? CfirClassLikeDeclaration)
        }
    }

    /**
     * 根据物理 [declaration] PSI 计算 class-like 符号。
     */
    private fun computeClassLikeSymbolByPsi(declaration: CjClassLikeDeclaration): CfirClassLikeSymbol<*>? {
        require(declaration.isPhysical)
        if (declaration.containingCjFile.isCompiled) return null

        val classId = declaration.getClassId() ?: return null
        return findClassLikeSymbol(classId, declaration) { file ->
            CfirElementFinder.findDeclaration(file, declaration) as? CfirClassLikeDeclaration
        }
    }

    /**
     * 构建声明所在文件的 raw CFIR，并在其中定位对应的 class-like CFIR 声明。
     */
    private inline fun findClassLikeSymbol(
        classId: ClassId,
        declaration: CjClassLikeDeclaration,
        findCfirElement: (CfirFile) -> CfirClassLikeDeclaration?,
    ): CfirClassLikeSymbol<*> {
        val cfirFile = moduleComponents.cfirFileBuilder.buildRawCfirFileWithCaching(declaration.containingCjFile)
        return findCfirElement(cfirFile)?.symbol
            ?: errorWithAttachment("Classifier was found in CjFile but was not found in CfirFile") {
                withEntry("classifierClassId", classId) { it.asString() }
                withPsiEntry("classifier", declaration, session.llCfirModuleData.caModule)
                withVirtualFileEntry("virtualFile", declaration.containingCjFile.virtualFile)
            }
    }

    /**
     * 查询指定包和名称下的全部顶层 callable 符号。
     */
    override fun getTopLevelCallableSymbols(packageFqName: FqName, name: Name): List<CfirCallableSymbol<*>> {
        if (!symbolNamesProvider.mayHaveTopLevelCallable(packageFqName, name)) return emptyList()
        val callableId = CallableId(packageFqName, name)
        return getTopLevelCallableSymbols(callableId, callableFiles = null) +
            getTopLevelEnumConstructorSymbols(callableId, constructors = null)
    }

    /**
     * 将指定包和名称下的全部顶层 callable 符号追加到 [destination]。
     */
    @CfirSymbolProviderInternals
    override fun getTopLevelCallableSymbolsTo(destination: MutableList<CfirCallableSymbol<*>>, packageFqName: FqName, name: Name) {
        if (!symbolNamesProvider.mayHaveTopLevelCallable(packageFqName, name)) return
        val callableId = CallableId(packageFqName, name)
        destination += getTopLevelCallableSymbols(callableId, callableFiles = null)
        destination += getTopLevelEnumConstructorSymbols(callableId, constructors = null)
    }

    /**
     * 根据已知 [callables] 所在文件查询顶层 callable 符号并追加到 [destination]。
     */
    @CfirSymbolProviderInternals
    override fun getTopLevelCallableSymbolsTo(
        destination: MutableList<CfirCallableSymbol<*>>,
        callableId: CallableId,
        callables: Collection<CjCallableDeclaration>,
    ) {
        destination += getTopLevelCallableSymbols(callableId, callables.mapTo(mutableSetOf()) { it.containingCjFile })
    }

    /**
     * 通过 [callableCache] 获取 [callableId] 对应的顶层 callable 符号。
     */
    private fun getTopLevelCallableSymbols(callableId: CallableId, callableFiles: Collection<CjFile>?): List<CfirCallableSymbol<*>> {
        moduleComponents.macroSemanticSnapshotStore.snapshot?.let { snapshot ->
            return snapshot.callables(callableId).map { it.symbol }
        }
        return callableCache.getValue(callableId, callableFiles)
    }

    /**
     * 顶层 callable 缓存，缓存键为 [CallableId]，上下文为可选的已知声明文件集合。
     */
    private val callableCache: CfirCache<CallableId, List<CfirCallableSymbol<*>>, Collection<CjFile>?> =
        session.cfirCachesFactory.createCache { callableId, context ->
            computeCallableSymbolsByCallableId<CfirCallableSymbol<*>>(callableId, context)
        }

    /**
     * 查询指定包和名称下的全部顶层函数符号。
     */
    override fun getTopLevelFunctionSymbols(packageFqName: FqName, name: Name): List<CfirNamedFunctionSymbol> {
        if (!symbolNamesProvider.mayHaveTopLevelCallable(packageFqName, name)) return emptyList()
        return getTopLevelFunctionSymbols(CallableId(packageFqName, name), callableFiles = null)
    }

    /**
     * 将指定包和名称下的全部顶层函数符号追加到 [destination]。
     */
    @CfirSymbolProviderInternals
    override fun getTopLevelFunctionSymbolsTo(destination: MutableList<CfirNamedFunctionSymbol>, packageFqName: FqName, name: Name) {
        if (!symbolNamesProvider.mayHaveTopLevelCallable(packageFqName, name)) return
        destination += getTopLevelFunctionSymbols(CallableId(packageFqName, name), callableFiles = null)
    }

    /**
     * 根据已知 [functions] 所在文件查询顶层函数符号并追加到 [destination]。
     */
    @CfirSymbolProviderInternals
    override fun getTopLevelFunctionSymbolsTo(
        destination: MutableList<CfirNamedFunctionSymbol>,
        callableId: CallableId,
        functions: Collection<CjNamedFunction>,
    ) {
        destination += getTopLevelFunctionSymbols(callableId, functions.mapTo(mutableSetOf()) { it.containingCjFile })
    }

    /**
     * 顶层函数缓存，缓存键为 [CallableId]，上下文为可选的已知声明文件集合。
     */
    private val functionCache: CfirCache<CallableId, List<CfirNamedFunctionSymbol>, Collection<CjFile>?> =
        session.cfirCachesFactory.createCache { callableId, context ->
            computeCallableSymbolsByCallableId<CfirNamedFunctionSymbol>(callableId, context)
        }

    /**
     * 通过 [functionCache] 获取 [callableId] 对应的顶层函数符号。
     */
    private fun getTopLevelFunctionSymbols(callableId: CallableId, callableFiles: Collection<CjFile>?): List<CfirNamedFunctionSymbol> {
        moduleComponents.macroSemanticSnapshotStore.snapshot?.let { snapshot ->
            return snapshot.callables(callableId).mapNotNull { it.symbol as? CfirNamedFunctionSymbol }
        }
        return functionCache.getValue(callableId, callableFiles)
    }

    /**
     * 查询指定包和名称下的全部顶层属性符号。
     */
    override fun getTopLevelPropertySymbols(packageFqName: FqName, name: Name): List<CfirPropertySymbol> {
        if (!symbolNamesProvider.mayHaveTopLevelCallable(packageFqName, name)) return emptyList()
        return getTopLevelPropertySymbols(CallableId(packageFqName, name), callableFiles = null)
    }

    /**
     * 将指定包和名称下的全部顶层属性符号追加到 [destination]。
     */
    @CfirSymbolProviderInternals
    override fun getTopLevelPropertySymbolsTo(destination: MutableList<CfirPropertySymbol>, packageFqName: FqName, name: Name) {
        if (!symbolNamesProvider.mayHaveTopLevelCallable(packageFqName, name)) return
        destination += getTopLevelPropertySymbols(CallableId(packageFqName, name), callableFiles = null)
    }

    /**
     * 根据已知 [properties] 所在文件查询顶层属性符号并追加到 [destination]。
     */
    @CfirSymbolProviderInternals
    override fun getTopLevelPropertySymbolsTo(
        destination: MutableList<CfirPropertySymbol>,
        callableId: CallableId,
        properties: Collection<CjProperty>,
    ) {
        destination += getTopLevelPropertySymbols(callableId, properties.mapTo(mutableSetOf()) { it.containingCjFile })
    }

    /**
     * 顶层属性缓存，缓存键为 [CallableId]，上下文为可选的已知声明文件集合。
     */
    private val propertyCache: CfirCache<CallableId, List<CfirPropertySymbol>, Collection<CjFile>?> =
        session.cfirCachesFactory.createCache { callableId, context ->
            computeCallableSymbolsByCallableId<CfirPropertySymbol>(callableId, context)
        }

    /**
     * 通过 [propertyCache] 获取 [callableId] 对应的顶层属性符号。
     */
    private fun getTopLevelPropertySymbols(callableId: CallableId, callableFiles: Collection<CjFile>?): List<CfirPropertySymbol> {
        moduleComponents.macroSemanticSnapshotStore.snapshot?.let { snapshot ->
            return snapshot.callables(callableId).mapNotNull { it.symbol as? CfirPropertySymbol }
        }
        return propertyCache.getValue(callableId, callableFiles)
    }

    /**
     * 在指定文件集合内定位匹配 [callableId] 的 [TYPE] 类型 callable 符号。
     *
     * 当 [context] 不为空时直接使用已知文件避免访问索引；否则通过 [declarationProvider] 获取包含该 callable 的顶层文件。
     *
     * 为了与 [CfirCache] 正确协作，该函数必须满足以下契约：
     *
     * 只有当非空 [context] 的返回值与 `null` 上下文的返回值一致时，才允许使用同一个 [callableId] 携带非空 [context] 调用。
     */
    private inline fun <reified TYPE : CfirCallableSymbol<*>> computeCallableSymbolsByCallableId(
        callableId: CallableId,
        context: Collection<CjFile>?,
    ): List<TYPE> {
        require(context == null || context.all { it.isPhysical })

        // we want to use `getTopLevelCallableFiles` instead of
        // `getTopLevelFunctions/Properties`, because it is highly optimized
        // to retrieve the files in the IDE mode
        val files =
            (context ?: declarationProvider.getTopLevelCallableFiles(callableId))
                .filter { !it.isCompiled }

        if (files.isEmpty()) return emptyList()

        val result = buildList {
            files.forEach { cjFile ->
                val cfirFile = moduleComponents.cfirFileBuilder.buildRawCfirFileWithCaching(cjFile)
                cfirFile.collectCallableSymbolsOfTypeTo<TYPE>(this, callableId.callableName)
            }
        }
        return result
    }

    /**
     * 从当前 [CfirFile] 的顶层声明中收集指定 [name] 与 [TYPE] 类型匹配的 callable 符号。
     *
     * 顶层 `const` / `let` 是 [CfirPatternVariable]，其自身 symbol 名固定为内部占位名；
     * 真正进入包级作用域的是 pattern 内的 binding 名。这里必须把 binding symbol 与普通
     * 顶层 callable 一视同仁，否则跨文件引用包级常量/变量会全部退化为 unresolved。
     */
    private inline fun <reified TYPE : CfirCallableSymbol<*>> CfirFile.collectCallableSymbolsOfTypeTo(result: MutableList<TYPE>, name: Name) {
        for (declaration in declarations) {
            // pattern 外壳负责阶段与锁，名称查找返回原有 binding；与 eager source provider 保持同一符号身份。
            if (declaration is CfirPatternVariable) {
                declaration.pattern.bindingVariables().mapNotNullTo(result) { binding ->
                    if (binding.name == name) binding.symbol as? TYPE else null
                }
            } else if (declaration is CfirCallableDeclaration && declaration.symbol.name == name) {
                (declaration.symbol as? TYPE)?.let(result::add)
            }
        }
    }

    /**
     * 源码顶层 enum 的枚举项缓存，键为 [CallableId]，上下文为可选的已知枚举项 PSI。
     *
     * 仓颉枚举项在 enum 限定位之外按 global scope 参与名字查找
     * （官方 `Sema/TypeCheckCall.cpp` 的 `CalculateEnumCtorScopeLevel`），
     * 因此与顶层函数/属性一样必须能从包级 callable 入口取到；
     * 已编译库侧由 [LLCangJieStubBasedLibrarySymbolProvider] 以同样的投影暴露。
     */
    private val enumConstructorCache: CfirCache<CallableId, List<CfirEnumConstructorSymbol>, Collection<CjEnumConstructor>?> =
        session.cfirCachesFactory.createCache { callableId, context ->
            loadEnumConstructorsByCallableId(callableId, context)
        }

    /**
     * 按 [callableId] 在当前源码模块中加载同名枚举项符号。
     *
     * 符号身份取自所属 enum 的 CFIR 声明，不新建第二份枚举项符号；
     * 找不到对应 CFIR 声明时按缺失处理，交由调用方报 unresolved。
     */
    private fun loadEnumConstructorsByCallableId(
        callableId: CallableId,
        foundConstructors: Collection<CjEnumConstructor>?,
    ): List<CfirEnumConstructorSymbol> {
        val constructors = foundConstructors ?: declarationProvider.getTopLevelEnumConstructors(callableId)
        if (constructors.isEmpty()) return emptyList()
        return constructors.mapNotNull { constructor ->
            val enumDeclaration = constructor.parentEnum ?: return@mapNotNull null
            if (enumDeclaration.containingCjFile.isCompiled) return@mapNotNull null
            val cfirFile = moduleComponents.cfirFileBuilder.buildRawCfirFileWithCaching(enumDeclaration.containingCjFile)
            val cfirEnum = CfirElementFinder.findDeclaration(cfirFile, enumDeclaration) as? CfirEnum
                ?: return@mapNotNull null
            val targetConstructor =
                checkNotNull(moduleComponents.cache.compilationElement(constructor)) {
                    "An indexed enum constructor must identify its current compilation syntax."
                }
            cfirEnum.declarations
                .filterIsInstance<CfirEnumConstructor>()
                .firstOrNull { enumConstructor -> enumConstructor.realPsi === targetConstructor }
                ?.symbol
        }
    }

    /**
     * 查询指定包和名称下的全部枚举项符号（包级 callable 视图）。
     */
    private fun getTopLevelEnumConstructorSymbols(
        callableId: CallableId,
        constructors: Collection<CjEnumConstructor>?,
    ): List<CfirEnumConstructorSymbol> =
        enumConstructorCache.getValue(callableId, constructors)

    /**
     * 判断当前源码模块包索引中是否存在 [fqName] 包。
     */
    override fun hasPackage(fqName: FqName): Boolean {
        return packageProvider.doesPackageExist(fqName)
    }

    override fun getImportedPackageDependencies(packageFqName: FqName): Set<FqName> {
        if (!hasPackage(packageFqName)) return emptySet()
        return session.cfirProvider
            .getCfirFilesByPackage(packageFqName)
            .flatMapTo(linkedSetOf()) { file ->
                file.lazyResolveToPhase(CfirResolvePhase.IMPORTS)
                file.collectDirectImportedPackageFqNames(session, includeDefaultImports = false)
            }
    }
    /**
     * 物化当前源码模块中的顶层扩展文件为 raw CFIR 文件。
     */
    internal override fun materializeTopLevelExtendFiles(): List<CfirFile> {
        moduleComponents.macroSemanticSnapshotStore.snapshot?.let { snapshot ->
            return snapshot.files.flatMap { file -> file.declarations.filterIsInstance<CfirExtend>() }
                .mapNotNull { declaration -> moduleComponents.cache.getContainerCfirFile(declaration) }
                .distinct()
        }
        return topLevelExtendFiles
            .getValue()
            .map(moduleComponents.cfirFileBuilder::buildRawCfirFileWithCaching)
    }
}

/**
 * 在物理声明名称索引上叠加完整 expanded CFIR 中的顶层名称。
 *
 * 该 provider 不自行缓存快照，名称查询总是观察当前原子发布结果；物理索引无法枚举时继续返回 null，
 * 由基类保守策略允许符号查询继续进行。
 */
private class LLCfirMacroAwareSymbolNamesProvider(
    private val delegate: CfirSymbolNamesProvider,
    private val snapshotProvider: () -> org.cangnova.cangjie.analysis.low.level.api.cfir.macro.LLCfirMacroSemanticSnapshot?,
) : CfirSymbolNamesProvider() {
    override val hasSpecificClassifierPackageNamesComputation: Boolean
        get() = delegate.hasSpecificClassifierPackageNamesComputation

    override val hasSpecificCallablePackageNamesComputation: Boolean
        get() = delegate.hasSpecificCallablePackageNamesComputation

    override val mayHaveSyntheticFunctionTypes: Boolean
        get() = delegate.mayHaveSyntheticFunctionTypes

    override fun getPackageNames(): Set<String>? =
        merge(delegate.getPackageNames(), snapshotProvider()?.filesByPackage?.keys?.mapTo(linkedSetOf()) { it.asString() }.orEmpty())

    override fun getPackageNamesWithTopLevelClassifiers(): Set<String>? =
        merge(
            delegate.getPackageNamesWithTopLevelClassifiers(),
            snapshotProvider()?.filesByPackage?.keys
                ?.filterTo(linkedSetOf()) { snapshotProvider()?.classifierNames(it)?.isNotEmpty() == true }
                ?.mapTo(linkedSetOf()) { it.asString() }
                .orEmpty(),
        )

    override fun getTopLevelClassifierNamesInPackage(packageFqName: FqName): Set<Name>? =
        merge(delegate.getTopLevelClassifierNamesInPackage(packageFqName), snapshotProvider()?.classifierNames(packageFqName).orEmpty())

    override fun getPackageNamesWithTopLevelCallables(): Set<String>? =
        merge(
            delegate.getPackageNamesWithTopLevelCallables(),
            snapshotProvider()?.filesByPackage?.keys
                ?.filterTo(linkedSetOf()) { snapshotProvider()?.callableNames(it)?.isNotEmpty() == true }
                ?.mapTo(linkedSetOf()) { it.asString() }
                .orEmpty(),
        )

    override fun getTopLevelCallableNamesInPackage(packageFqName: FqName): Set<Name>? =
        merge(delegate.getTopLevelCallableNamesInPackage(packageFqName), snapshotProvider()?.callableNames(packageFqName).orEmpty())

    override fun mayHaveSyntheticFunctionType(classId: ClassId): Boolean = delegate.mayHaveSyntheticFunctionType(classId)

    private fun <T> merge(base: Set<T>?, additional: Set<T>): Set<T>? = base?.plus(additional)
}

/** 为 Analysis API 名称发现单独枚举宏生成源码声明，不扫描物理源码名称。 */
private class LLCfirMacroGeneratedSourceNamesProvider(
    private val snapshotProvider: () -> org.cangnova.cangjie.analysis.low.level.api.cfir.macro.LLCfirMacroSemanticSnapshot?,
) : CfirSymbolNamesProvider() {
    override fun getPackageNames(): Set<String>? {
        val snapshot = snapshotProvider() ?: return emptySet()
        return snapshot.filesByPackage.keys
            .filterTo(linkedSetOf()) { packageFqName ->
                snapshot.macroGeneratedClassifierNames(packageFqName).isNotEmpty() ||
                    snapshot.macroGeneratedCallableNames(packageFqName).isNotEmpty()
            }
            .mapTo(linkedSetOf()) { it.asString() }
    }

    override val hasSpecificClassifierPackageNamesComputation: Boolean
        get() = true

    override fun getPackageNamesWithTopLevelClassifiers(): Set<String>? {
        val snapshot = snapshotProvider() ?: return emptySet()
        return snapshot.filesByPackage.keys
            .filterTo(linkedSetOf()) { packageFqName ->
                snapshot.macroGeneratedClassifierNames(packageFqName).isNotEmpty()
            }
            .mapTo(linkedSetOf()) { it.asString() }
    }

    override fun getTopLevelClassifierNamesInPackage(packageFqName: FqName): Set<Name>? =
        snapshotProvider()?.macroGeneratedClassifierNames(packageFqName).orEmpty()

    override val hasSpecificCallablePackageNamesComputation: Boolean
        get() = true

    override fun getPackageNamesWithTopLevelCallables(): Set<String>? {
        val snapshot = snapshotProvider() ?: return emptySet()
        return snapshot.filesByPackage.keys
            .filterTo(linkedSetOf()) { packageFqName ->
                snapshot.macroGeneratedCallableNames(packageFqName).isNotEmpty()
            }
            .mapTo(linkedSetOf()) { it.asString() }
    }

    override fun getTopLevelCallableNamesInPackage(packageFqName: FqName): Set<Name>? =
        snapshotProvider()?.macroGeneratedCallableNames(packageFqName).orEmpty()
}
