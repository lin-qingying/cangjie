package org.cangnova.cangjie.cfir.resolve.providers

import org.cangnova.cangjie.cfir.session.ensureAnnotationMetadataRegistry

import org.cangnova.cangjie.cfir.nameConflictsTracker
import org.cangnova.cangjie.cfir.containingClassLookupTag
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.symbols.ConeClassLikeLookupTagWithFixedSymbol
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirEnum
import org.cangnova.cangjie.cfir.declarations.CfirEnumConstructor
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirFieldVariable
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirMacroDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirPatternVariable
import org.cangnova.cangjie.cfir.declarations.CfirProperty
import org.cangnova.cangjie.cfir.declarations.CfirStruct
import org.cangnova.cangjie.cfir.declarations.CfirTypeAlias
import org.cangnova.cangjie.cfir.declarations.CfirValueParameter
import org.cangnova.cangjie.cfir.declarations.defaultValueMetadata
import org.cangnova.cangjie.cfir.declarations.defaultParameterHelperInfo
import org.cangnova.cangjie.cfir.declarations.requireOwnedGraphAnalysisReady
import org.cangnova.cangjie.cfir.declarations.callableNameOrNull
import org.cangnova.cangjie.cfir.patterns.bindingVariables
import org.cangnova.cangjie.cfir.resolve.providers.macro.RecordableRawCfirFiles
import org.cangnova.cangjie.cfir.resolve.services.collectDirectImportedPackageFqNames
import org.cangnova.cangjie.cfir.scopes.CfirCangJieScopeProvider
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassSymbol
import org.cangnova.cangjie.cfir.symbols.CfirConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirMacroDeclarationSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPatternVariableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPatternBindingSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertySymbol
import org.cangnova.cangjie.cfir.symbols.CfirFieldVariableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumSymbol
import org.cangnova.cangjie.cfir.symbols.CfirInterfaceSymbol
import org.cangnova.cangjie.cfir.symbols.CfirStructSymbol
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name

/**
 * Source-side provider aligned with Kotlin's `FirProviderImpl`.
 *
 * It owns source indexes and exposes them through both:
 * - [CfirProvider] APIs for declaration lookup.
 * - [symbolProvider] for class/callable symbol resolution.
 *
 * @property session 当前 source provider 绑定的 CFIR session。
 * @property cangjieScopeProvider 为源码声明创建成员作用域时使用的 scope provider。
 */
class CfirProviderImpl(
    /**
     * 当前 source provider 绑定的 CFIR session。
     */
    val session: CfirSession,
    /**
     * 为源码声明创建成员作用域时使用的 scope provider。
     */
    val cangjieScopeProvider: CfirCangJieScopeProvider = CfirCangJieScopeProvider(),
) : CfirProvider() {

    /**
     * 源码 provider 对外暴露的 symbol lookup 入口。
     */
    override val symbolProvider: CfirSymbolProvider = SourceSymbolProvider()

    /**
     * 源码声明索引的可变状态。
     */
    private val state = State()

    /**
     * 按包缓存 reexport 后可见的顶层名称视图。
     */
    private val exportedTopLevelNamesCache: MutableMap<SourceExportPackage, SourceExportedTopLevelNames> = hashMapOf()

    /**
     * Source provider 注册状态机（baseline 第 5 节）。
     *
     * - [EMPTY]：尚未开始 macro construction；`getAllFiles()` 必为空。
     * - [OPEN_FOR_EXPANDED_RECORD]：`recordExpandedFilesOnce` 正在写入展开后文件。
     * - [FINALIZED]：已进入 ordinary resolve 阶段，禁止再写入。
     *
     * 唯一规范的进入路径：
     * `recordExpandedRawFilesOnce(provider, files, registry)`。
     */
    private enum class RecordingState { EMPTY, OPEN_FOR_EXPANDED_RECORD, FINALIZED }

    /**
     * 当前源码文件注册状态。
     */
    @Volatile
    private var recordingState: RecordingState = RecordingState.EMPTY

    /**
     * 保护源码文件一次性注册状态机的锁。
     */
    private val recordingLock = Any()

    /** Provider 是否已经被 finalized，禁止后续注册。 */
    val isFinalized: Boolean get() = recordingState == RecordingState.FINALIZED

    /** Provider 是否尚未开始任何注册（construction 前必须为 true）。 */
    val isEmpty: Boolean get() = recordingState == RecordingState.EMPTY

    /** 返回所有已注册的源码文件。 */
    fun getAllFiles(): List<CfirFile> = state.fileMap.values.flatten()

    /**
     * 由 [org.cangnova.cangjie.cfir.resolve.providers.macro.recordExpandedRawFilesOnce] 调用的
     * 唯一规范注册入口：
     * - 强制 `EMPTY → OPEN_FOR_EXPANDED_RECORD → FINALIZED` 单调推进；
     * - 一次性写入所有由 macro construction 产出的可注册文件；
     * - 写入完成立即 finalize，禁止再次进入。
     */
    internal fun recordExpandedFilesOnce(files: RecordableRawCfirFiles) {
        synchronized(recordingLock) {
            check(recordingState == RecordingState.EMPTY) {
                "Source CfirProviderImpl is not empty (recordingState=$recordingState); " +
                    "construction must run on a fresh source provider."
            }
            // provider 仍为空时原子发布所有文件的 metadata；失败不得推进文件注册状态。
            files.session.ensureAnnotationMetadataRegistry().publishAll(files.annotationMetadata)
            recordingState = RecordingState.OPEN_FOR_EXPANDED_RECORD
            try {
                for (file in files.files) {
                    recordFileInternal(file)
                }
                recordingState = RecordingState.FINALIZED
            } catch (t: Throwable) {
                // 即使中途失败也强制进入 FINALIZED，避免后续混入残留 mutation
                recordingState = RecordingState.FINALIZED
                throw t
            }
        }
    }

    /**
     * 将单个源码文件写入包、声明、callable 与 reexport 索引。
     */
    private fun recordFileInternal(file: CfirFile) {
        file.requireOwnedGraphAnalysisReady()
        val packageName = file.packageDirective.packageFqName
        state.fileMap.getOrPut(packageName, ::mutableListOf).add(file)
        recordDeclaredPackage(packageName)

        for (declaration in file.declarations) {
            recordDeclaration(
                declaration = declaration,
                packageFqName = packageName,
                containingClass = null,
                containingFile = file,
                isTopLevel = true,
            )
        }

        for (import in file.imports) {
            import.reexportInfoOrNull()?.let { reexport ->
                state.exportedImportsInPackage.getOrPut(
                    SourceExportPackage(packageName, file.packageDirective.organizationName), ::mutableListOf,
                ).add(reexport)
            }
        }
        recordDefaultParameterHelpers(file, packageName)
    }

    /** metadata 拥有的 helper 有真实文件/词法宿主；不进入物理成员或包级名称索引。 */
    private fun recordDefaultParameterHelpers(file: CfirFile, packageName: FqName) {
        val visited = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<org.cangnova.cangjie.cfir.CfirElement, Boolean>())
        val visitor = object : org.cangnova.cangjie.cfir.visitors.CfirVisitor<Unit, CfirClassLikeSymbol<*>?>() {
            override fun visitElement(element: org.cangnova.cangjie.cfir.CfirElement, data: CfirClassLikeSymbol<*>?) {
                if (!visited.add(element)) return
                val enclosing = when (element) {
                    is CfirClassLikeDeclaration -> element.symbol
                    is CfirExtend -> null
                    else -> data
                }
                if (element is CfirValueParameter) element.defaultValueMetadata?.function?.let helperEdge@{ helper ->
                    val actualOwner = element.containingDeclarationSymbol.cfir
                    check(actualOwner is CfirFunction) { "A default helper belongs to a function parameter" }
                    // metadata 本身定义拥有边；recipe 仅是 lazy 工厂的附加物化产品。
                    val info = helper.defaultParameterHelperInfo
                    if (info != null) {
                        if (info.owner !== actualOwner) return@helperEdge
                        check(info.owner.valueParameters[info.parameterIndex] === element)
                    }
                    recordDeclaration(helper, packageName, if (actualOwner.isLocal) null else enclosing, file, isTopLevel = false)
                    helper.accept(this, enclosing)
                }
                element.acceptChildren(this, enclosing)
            }
        }
        file.accept(visitor, null)
    }

    /**
     * 返回指定包下所有已注册源码文件。
     */
    override fun getCfirFilesByPackage(fqName: FqName): List<CfirFile> =
        state.fileMap[fqName].orEmpty()

    /**
     * 从 source 索引中按 [classId] 查找 class-like 声明。
     */
    override fun getCfirClassifierByFqName(classId: ClassId): CfirClassLikeDeclaration? {
        val symbol = state.classifierMap[classId]
            ?: symbolProvider.getClassLikeSymbolByClassId(classId)
            ?: return null
        return if (symbol.isBound) symbol.cfir as? CfirClassLikeDeclaration else null
    }

    /**
     * 返回 source classifier 对应的容器文件。
     */
    override fun getCfirClassifierContainerFile(fqName: ClassId): CfirFile =
        state.classifierContainerFileMap[fqName]
            ?: error("No containing file recorded for classifier $fqName")

    /**
     * 尝试返回 source classifier 对应的容器文件。
     */
    override fun getCfirClassifierContainerFileIfAny(fqName: ClassId): CfirFile? =
        state.classifierContainerFileMap[fqName]

    /**
     * symbol 级归属：按 symbol 身份回答"声明在哪个文件"。
     *
     * 同包跨文件的同名顶层声明各自持有归属（[State.classifierDeclarationFileMap]），
     * 不得折回 ClassId 键单值表，否则顶层 private 的同文件可见判定
     * （`CfirAccessibilityChecker.privateAccessible`）会对两个同名符号给出同一个文件。
     * 未按 symbol 登记过的符号没有本 provider 的源文件归属；依赖声明须查询其原 provider。
     */
    override fun getCfirClassifierContainerFileIfAny(symbol: CfirClassLikeSymbol<*>): CfirFile? =
        state.classifierDeclarationFileMap[symbol]

    /**
     * symbol 级归属的非空版本，语义同 [getCfirClassifierContainerFileIfAny]。
     */
    override fun getCfirClassifierContainerFile(symbol: CfirClassLikeSymbol<*>): CfirFile =
        checkNotNull(state.classifierDeclarationFileMap[symbol]) { "No source containing file recorded for classifier symbol $symbol" }

    /**
     * 返回 source callable 对应的容器文件。
     */
    override fun getCfirCallableContainerFile(symbol: CfirCallableSymbol<*>): CfirFile? {
        val original = symbol.unwrapCallableForDeclarationMetadataLookup()
        val declaration = original.cfir
        if (declaration is CfirConstructor && declaration.origin == CfirDeclarationOrigin.ImplicitDefault) {
            // 后置生成的 init 属于已知原 class；其文件来自固定 owner 身份，不重开 FINALIZED raw 注册。
            val owner = checkNotNull(declaration.containingClassLookupTag() as? ConeClassLikeLookupTagWithFixedSymbol)
            return state.classifierDeclarationFileMap[owner.symbol]
        }
        return state.callableContainerFileMap[original]
    }

    /**
     * 返回 pattern binding 所属的外层 pattern variable。
     */
    override fun getCfirPatternVariableForBinding(symbol: CfirPatternBindingSymbol): CfirPatternVariable? {
        return symbol.cfir.patternTreeOwner as? CfirPatternVariable
    }

    /**
     * 返回指定包下 reexport 后可见的顶层 classifier 名称。
     */
    override fun getClassNamesInPackage(fqName: FqName): Set<Name> =
        resolveSourcePackageTopLevelNames(fqName).classifierNames

    /**
     * 按登记时的声明结构取得 source callable 的真实 owner。
     *
     * 同一文件内也可以出现同 ClassId 的重声明；文件或名称不能代替父声明身份。
     * 已登记的顶层/extend callable 显式保存 null，不能被目标类型的名字误当成物理成员。
     * 其他来源的符号由基类读取其声明携带的 lookup tag。
     */
    override fun getContainingClass(symbol: org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol<*>): CfirClassLikeSymbol<*>? {
        val normalizedSymbol = symbol.unwrapForDeclarationMetadataLookup()
        return if (normalizedSymbol is CfirCallableSymbol<*> && normalizedSymbol in state.callableOwnerMap) {
            state.callableOwnerMap[normalizedSymbol]
        } else {
            super.getContainingClass(normalizedSymbol)
        }
    }

    /**
     * source provider 的 symbol lookup 实现。
     */
    private inner class SourceSymbolProvider : CfirSymbolProvider(session) {
        /** 组织限定选择导出命名空间，最终声明可以通过 public import 来自其他组织。 */
        override fun getImportNamespace(context: CfirImportNamespaceContext): CfirImportNamespace = object : CfirImportNamespace {
            override fun hasPackage(includeSubpackages: Boolean): Boolean {
                if (context.organizationName == null) return if (includeSubpackages) {
                    this@SourceSymbolProvider.hasPackageOrSubpackages(context.packageFqName)
                } else this@SourceSymbolProvider.hasPackage(context.packageFqName)
                return state.fileMap.any { (packageName, files) ->
                    (packageName == context.packageFqName || includeSubpackages && packageName.startsWith(context.packageFqName)) &&
                        files.any { it.packageDirective.organizationName == context.organizationName }
                }
            }

            private fun names(): SourceExportedTopLevelNames =
                if (context.packageFqName in state.declaredPackages) {
                    resolveAvailableTopLevelNames(context.packageFqName, linkedSetOf(), context.organizationName)
                } else EMPTY_EXPORTED_TOP_LEVEL_NAMES

            override fun classifiers(name: Name): List<CfirClassLikeSymbol<*>> =
                names().classifierTargets[name]?.let(::loadTargetClassLikeSymbols).orEmpty()
            override fun callables(name: Name): List<CfirCallableSymbol<*>> =
                names().callableTargets[name]?.let(::loadTargetCallableSymbols).orEmpty()
            override fun functions(name: Name): List<CfirNamedFunctionSymbol> =
                names().callableTargets[name]?.let(::loadTargetFunctionSymbols).orEmpty()
            override fun properties(name: Name): List<CfirPropertySymbol> =
                names().callableTargets[name]?.let(::loadTargetPropertySymbols).orEmpty()

            override fun classifierNames(): Set<Name> = names().classifierNames

            override fun callableNames(): Set<Name> = names().callableNames
        }

        /**
         * 源码名称索引，包含本包声明和 reexport 后可见的顶层声明。
         */
        override val symbolNamesProvider: CfirSymbolNamesProvider = object : CfirSymbolNamesProvider() {
            /**
             * 返回源码 provider 声明的所有包。
             */
            override fun getPackageNames(): Set<String> = state.declaredPackages.mapTo(linkedSetOf()) { it.asString() }

            /**
             * source provider 的 classifier 包集合复用通用包集合。
             */
            override val hasSpecificClassifierPackageNamesComputation: Boolean
                get() = false

            /**
             * 返回指定包下可见的顶层 classifier 名称。
             */
            override fun getTopLevelClassifierNamesInPackage(packageFqName: FqName): Set<Name> =
                resolveSourcePackageTopLevelNames(packageFqName).classifierNames

            /**
             * source provider 的 callable 包集合复用通用包集合。
             */
            override val hasSpecificCallablePackageNamesComputation: Boolean
                get() = false

            /**
             * 返回指定包下可见的顶层 callable 名称。
             */
            override fun getTopLevelCallableNamesInPackage(packageFqName: FqName): Set<Name> =
                resolveSourcePackageTopLevelNames(packageFqName).callableNames
        }

        /**
         * 按 [classId] 加载 source 或 reexport 后可见的 class-like symbol。
         */
        override fun getClassLikeSymbolByClassId(classId: ClassId): CfirClassLikeSymbol<*>? =
            resolveSourcePackageTopLevelClassSymbol(classId)

        /** 在组织或可用性过滤之前保留同一 ClassId 的所有真实声明。 */
        override fun getClassLikeSymbolsByClassId(classId: ClassId): List<CfirClassLikeSymbol<*>> =
            state.classifierCandidates[classId]?.toList()
                ?: listOfNotNull(resolveSourcePackageTopLevelClassSymbol(classId))

        /**
         * 将 source 或 reexport 后可见的顶层 callable symbol 追加到 [destination]。
         */
        @CfirSymbolProviderInternals
        override fun getTopLevelCallableSymbolsTo(
            destination: MutableList<CfirCallableSymbol<*>>,
            packageFqName: FqName,
            name: Name,
        ) {
            destination += resolveSourcePackageTopLevelCallableSymbols(packageFqName, name)
        }

        /**
         * 将 source 或 reexport 后可见的顶层函数 symbol 追加到 [destination]。
         */
        @CfirSymbolProviderInternals
        override fun getTopLevelFunctionSymbolsTo(
            destination: MutableList<CfirNamedFunctionSymbol>,
            packageFqName: FqName,
            name: Name,
        ) {
            destination += resolveSourcePackageTopLevelFunctionSymbols(packageFqName, name)
        }

        /**
         * 将 source 或 reexport 后可见的顶层属性 symbol 追加到 [destination]。
         */
        @CfirSymbolProviderInternals
        override fun getTopLevelPropertySymbolsTo(
            destination: MutableList<CfirPropertySymbol>,
            packageFqName: FqName,
            name: Name,
        ) {
            destination += resolveSourcePackageTopLevelPropertySymbols(packageFqName, name)
        }

        /**
         * 判断源码索引中是否存在指定包。
         *
         * 只回答「该包被源码声明」，不把名字前缀当作包；父包判定由调用点按需
         * 单独处理，避免包存在性与路径前缀两种事实互相污染。
         */
        override fun hasPackage(fqName: FqName): Boolean =
            fqName in state.declaredPackages

        override fun getImportedPackageDependencies(packageFqName: FqName): Set<FqName> =
            state.fileMap[packageFqName].orEmpty().flatMapTo(linkedSetOf()) { file ->
                file.collectDirectImportedPackageFqNames(session, includeDefaultImports = false)
            }
    }

    /**
     * source package 侧的导出顶层名视图。
     *
     * 与 `.cjo` 读取侧保持同一策略：
     * 先放入本包物理声明，再递归合并 reexport import，
     * 同名时保持先到先得，让本包物理声明优先。
     */
    private fun resolveSourcePackageTopLevelNames(packageFqName: FqName): SourceExportedTopLevelNames {
        if (packageFqName !in state.declaredPackages) {
            return EMPTY_EXPORTED_TOP_LEVEL_NAMES
        }
        return resolveAvailableTopLevelNames(packageFqName, linkedSetOf())
    }

    /**
     * 解析指定包经过 reexport 后可见的顶层名称。
     *
     * [visiting] 用于切断包之间的循环 reexport，保证递归解析不会无限展开。
     */
    private fun resolveAvailableTopLevelNames(
        packageFqName: FqName,
        visiting: LinkedHashSet<SourceExportPackage>,
        organizationName: Name? = null,
    ): SourceExportedTopLevelNames {
        val packageIdentity = SourceExportPackage(packageFqName, organizationName)
        exportedTopLevelNamesCache[packageIdentity]?.let { return it }
        if (packageFqName !in state.declaredPackages) {
            return resolveDelegatedTopLevelNames(packageFqName, organizationName)
        }
        if (!visiting.add(packageIdentity)) return EMPTY_EXPORTED_TOP_LEVEL_NAMES

        val callableNames = linkedSetOf<Name>().apply {
            addAll(state.callableNamesInPackage[packageFqName].orEmpty())
        }
        val classifierNames = linkedSetOf<Name>().apply {
            addAll(state.classifierInPackage[packageFqName].orEmpty())
        }
        val callableTargets = linkedMapOf<Name, SourceExportedTopLevelTarget>().apply {
            for (name in callableNames) {
                put(name, SourceExportedTopLevelTarget(packageFqName, name, organizationName))
            }
        }
        val classifierTargets = linkedMapOf<Name, SourceExportedTopLevelTarget>().apply {
            for (name in classifierNames) {
                put(name, SourceExportedTopLevelTarget(packageFqName, name, organizationName))
            }
        }

        // 包路径相同的不同组织必须使用各自文件中声明的导出边。
        val reexports = if (organizationName == null) {
            state.exportedImportsInPackage.filterKeys { it.fqName == packageFqName }.values.flatten()
        } else {
            state.exportedImportsInPackage[packageIdentity].orEmpty()
        }
        for (reexport in reexports) {
            val importedNames = resolveReexportedTopLevelNames(reexport, visiting)

            if (reexport.isAllUnder) {
                callableNames += importedNames.callableNames
                classifierNames += importedNames.classifierNames
                mergeExportTargets(callableTargets, importedNames.callableTargets)
                mergeExportTargets(classifierTargets, importedNames.classifierTargets)
                continue
            }

            val importedName = reexport.importedName ?: continue
            val exportedName = reexport.exportedName ?: continue

            if (importedName in importedNames.callableNames) {
                callableNames += exportedName
                importedNames.callableTargets[importedName]?.let { target ->
                    callableTargets.putIfAbsent(exportedName, target)
                }
            }
            if (importedName in importedNames.classifierNames) {
                classifierNames += exportedName
                importedNames.classifierTargets[importedName]?.let { target ->
                    classifierTargets.putIfAbsent(exportedName, target)
                }
            }
        }

        visiting.remove(packageIdentity)
        val resolved = SourceExportedTopLevelNames(
            callableNames = callableNames,
            classifierNames = classifierNames,
            callableTargets = callableTargets,
            classifierTargets = classifierTargets,
        )
        exportedTopLevelNamesCache.putIfAbsent(packageIdentity, resolved)
        return exportedTopLevelNamesCache[packageIdentity] ?: resolved
    }

    /** 组织库使用规范包名，源码包使用原始包名及组织字段；两种身份均保留在目标中。 */
    private fun resolveReexportedTopLevelNames(
        reexport: CfirReexportImportInfo,
        visiting: LinkedHashSet<SourceExportPackage>,
    ): SourceExportedTopLevelNames {
        val organizationName = reexport.organizationName
        if (organizationName == null) return resolveAvailableTopLevelNames(reexport.importedPackageFqName, visiting)
        val packages = listOf(
            FqName("${reexport.importedPackageFqName.asString()}@${organizationName.asString()}"),
            reexport.importedPackageFqName,
        )
        val callableTargets = linkedMapOf<Name, SourceExportedTopLevelTarget>()
        val classifierTargets = linkedMapOf<Name, SourceExportedTopLevelTarget>()
        for (packageName in packages) {
            val names = resolveAvailableTopLevelNames(packageName, visiting, organizationName)
            mergeExportTargets(callableTargets, names.callableTargets.filterValues { loadTargetCallableSymbols(it).isNotEmpty() })
            mergeExportTargets(classifierTargets, names.classifierTargets.filterValues { loadTargetClassLikeSymbol(it) != null })
        }
        return SourceExportedTopLevelNames(callableTargets.keys, classifierTargets.keys, callableTargets, classifierTargets)
    }

    /**
     * 从当前 session 的委托 symbol provider 中解析非 source 包的顶层名称。
     *
     * 该路径用于 source reexport 指向 library/builtin 包时的名称桥接。
     */
    private fun resolveDelegatedTopLevelNames(packageFqName: FqName, organizationName: Name?): SourceExportedTopLevelNames {
        val packageIdentity = SourceExportPackage(packageFqName, organizationName)
        exportedTopLevelNamesCache[packageIdentity]?.let { return it }

        val callableNames = linkedSetOf<Name>()
        val classifierNames = linkedSetOf<Name>()
        for (provider in delegatedSymbolProviders()) {
            callableNames += provider.symbolNamesProvider.getTopLevelCallableNamesInPackage(packageFqName).orEmpty()
            classifierNames += provider.symbolNamesProvider.getTopLevelClassifierNamesInPackage(packageFqName).orEmpty()
        }

        val resolved = SourceExportedTopLevelNames(
            callableNames = callableNames,
            classifierNames = classifierNames,
            callableTargets = callableNames.associateWithTo(linkedMapOf()) { name ->
                SourceExportedTopLevelTarget(packageFqName, name, organizationName)
            },
            classifierTargets = classifierNames.associateWithTo(linkedMapOf()) { name ->
                SourceExportedTopLevelTarget(packageFqName, name, organizationName)
            },
        )
        exportedTopLevelNamesCache.putIfAbsent(packageIdentity, resolved)
        return exportedTopLevelNamesCache[packageIdentity] ?: resolved
    }

    /**
     * 返回当前 session 中除本 source symbol provider 以外的委托 symbol provider。
     */
    private fun delegatedSymbolProviders(): List<CfirSymbolProvider> {
        val composite = session.symbolProvider as? CfirCompositeSymbolProvider ?: return emptyList()
        return composite.providers.filterNot { it === symbolProvider }
    }

    /**
     * 解析 source 包中顶层 class-like 短名对应的 symbol。
     */
    private fun resolveSourcePackageTopLevelClassSymbol(classId: ClassId): CfirClassLikeSymbol<*>? {
        if (classId.packageFqName !in state.declaredPackages) return null
        val target = resolveSourcePackageTopLevelNames(classId.packageFqName)
            .classifierTargets[classId.shortClassName]
            ?: return null
        return loadTargetClassLikeSymbol(target)
    }

    /**
     * 解析 source 包中顶层 callable 短名对应的 symbol 集合。
     */
    private fun resolveSourcePackageTopLevelCallableSymbols(
        packageFqName: FqName,
        name: Name,
    ): List<CfirCallableSymbol<*>> {
        if (packageFqName !in state.declaredPackages) return emptyList()
        val target = resolveSourcePackageTopLevelNames(packageFqName).callableTargets[name] ?: return emptyList()
        return loadTargetCallableSymbols(target)
    }

    /**
     * 解析 source 包中顶层函数短名对应的 symbol 集合。
     */
    private fun resolveSourcePackageTopLevelFunctionSymbols(
        packageFqName: FqName,
        name: Name,
    ): List<CfirNamedFunctionSymbol> {
        if (packageFqName !in state.declaredPackages) return emptyList()
        val target = resolveSourcePackageTopLevelNames(packageFqName).callableTargets[name] ?: return emptyList()
        return loadTargetFunctionSymbols(target)
    }

    /**
     * 解析 source 包中顶层属性短名对应的 symbol 集合。
     */
    private fun resolveSourcePackageTopLevelPropertySymbols(
        packageFqName: FqName,
        name: Name,
    ): List<CfirPropertySymbol> {
        if (packageFqName !in state.declaredPackages) return emptyList()
        val target = resolveSourcePackageTopLevelNames(packageFqName).callableTargets[name] ?: return emptyList()
        return loadTargetPropertySymbols(target)
    }

    /**
     * 根据导出目标加载 class-like symbol。
     *
     * 先查当前 source 索引，再查委托 provider，以支持 reexport 到非源码包。
     */
    private fun loadTargetClassLikeSymbol(target: SourceExportedTopLevelTarget): CfirClassLikeSymbol<*>? {
        return loadTargetClassLikeSymbols(target).firstOrNull()
    }

    /** 导入命名空间的多结果查询必须在最终选择前保留所有声明身份。 */
    private fun loadTargetClassLikeSymbols(target: SourceExportedTopLevelTarget): List<CfirClassLikeSymbol<*>> {
        val classId = ClassId(target.packageFqName, target.name)
        return buildList {
            addAll(state.classifierCandidates[classId].orEmpty().filter {
                it.belongsToImportOrganization(target.organizationName, target.packageFqName)
            })
            for (provider in delegatedSymbolProviders()) {
                addAll(provider.getImportNamespace(target.namespace).classifiers(target.name))
            }
        }.distinct()
    }

    /**
     * 根据导出目标加载 callable symbol。
     */
    @OptIn(CfirSymbolProviderInternals::class)
    private fun loadTargetCallableSymbols(target: SourceExportedTopLevelTarget): List<CfirCallableSymbol<*>> {
        val callableId = CallableId(target.packageFqName, target.name)
        return buildList {
            addAll(state.callableMap[callableId].orEmpty().filter { it.belongsToImportOrganization(target.organizationName, target.packageFqName) })
            for (provider in delegatedSymbolProviders()) {
                addAll(provider.getImportNamespace(target.namespace).callables(target.name))
            }
        }.distinct()
    }

    /**
     * 根据导出目标加载函数 symbol。
     */
    @OptIn(CfirSymbolProviderInternals::class)
    private fun loadTargetFunctionSymbols(target: SourceExportedTopLevelTarget): List<CfirNamedFunctionSymbol> {
        val callableId = CallableId(target.packageFqName, target.name)
        return buildList {
            addAll(state.functionMap[callableId].orEmpty().filter { it.belongsToImportOrganization(target.organizationName, target.packageFqName) })
            for (provider in delegatedSymbolProviders()) {
                addAll(provider.getImportNamespace(target.namespace).functions(target.name))
            }
        }.distinct()
    }

    /**
     * 根据导出目标加载属性 symbol。
     */
    @OptIn(CfirSymbolProviderInternals::class)
    private fun loadTargetPropertySymbols(target: SourceExportedTopLevelTarget): List<CfirPropertySymbol> {
        val callableId = CallableId(target.packageFqName, target.name)
        return buildList {
            addAll(state.propertyMap[callableId].orEmpty().filter { it.belongsToImportOrganization(target.organizationName, target.packageFqName) })
            for (provider in delegatedSymbolProviders()) {
                addAll(provider.getImportNamespace(target.namespace).properties(target.name))
            }
        }.distinct()
    }

    /**
     * 将 reexport 来源的目标映射合并到目标表。
     *
     * 已存在的 key 不会被覆盖，从而保持本包声明优先于 reexport 声明。
     */
    private fun mergeExportTargets(
        destination: MutableMap<Name, SourceExportedTopLevelTarget>,
        source: Map<Name, SourceExportedTopLevelTarget>,
    ) {
        for ((visibleName, target) in source) {
            destination.putIfAbsent(visibleName, target)
        }
    }

    /**
     * 将文件声明的包登记为已知包。
     *
     * 只登记声明本身；父包是名字前缀而不是包，不能进入包存在性判定。
     */
    private fun recordDeclaredPackage(packageName: FqName) {
        state.declaredPackages.add(packageName)
    }

    /**
     * 将一个 CFIR 声明写入 source provider 的分类器、callable、文件归属和宿主索引。
     *
     * [isTopLevel] 控制声明是否进入包级名称索引；成员声明只记录元数据，不暴露为顶层符号。
     */
    private fun recordDeclaration(
        declaration: CfirDeclaration,
        packageFqName: FqName,
        containingClass: CfirClassLikeSymbol<*>?,
        containingFile: CfirFile,
        isTopLevel: Boolean,
    ) {
        declaration.requireOwnedGraphAnalysisReady()
        when (declaration) {
            // ---- 具名分类器类型 ----

            is CfirClass -> {
                if (!isTopLevel) return
                recordClassLikeClassifier(
                    symbol = declaration.symbol as? CfirClassSymbol,
                    packageFqName = packageFqName,
                    shortName = declaration.name,
                    containingFile = containingFile,
                    isTopLevel = true,
                )
                recordMemberDeclarations(
                    declarations = declaration.declarations,
                    packageFqName = packageFqName,
                    ownerClass = declaration.symbol,
                    containingFile = containingFile,
                )
            }

            is CfirInterface -> {
                if (!isTopLevel) return
                recordClassLikeClassifier(
                    symbol = declaration.symbol as? CfirInterfaceSymbol,
                    packageFqName = packageFqName,
                    shortName = declaration.name,
                    containingFile = containingFile,
                    isTopLevel = true,
                )
                // 接口成员只采集直接 callable，不采集任何 class-like。
                recordMemberDeclarations(
                    declarations = declaration.declarations ,
                    packageFqName = packageFqName,
                    ownerClass = declaration.symbol,
                    containingFile = containingFile,
                )
            }

            is CfirStruct -> {
                if (!isTopLevel) return
                recordClassLikeClassifier(
                    symbol = declaration.symbol as? CfirStructSymbol,
                    packageFqName = packageFqName,
                    shortName = declaration.name,
                    containingFile = containingFile,
                    isTopLevel = true,
                )
                recordMemberDeclarations(
                    declarations = declaration.declarations,
                    packageFqName = packageFqName,
                    ownerClass = declaration.symbol,
                    containingFile = containingFile,
                )
            }

            is CfirEnum -> {
                if (!isTopLevel) return
                recordClassLikeClassifier(
                    symbol = declaration.symbol as? CfirEnumSymbol,
                    packageFqName = packageFqName,
                    shortName = declaration.name,
                    containingFile = containingFile,
                    isTopLevel = true,
                )
                // 枚举构造器在包级可见，但 enum 内部 class-like 仍不进入公开索引。
                recordTopLevelEnumConstructors(
                    declaration = declaration,
                    ownerClass = declaration.symbol,
                    containingFile = containingFile,
                )
                recordMemberDeclarations(
                    declarations = declaration.declarations,
                    packageFqName = packageFqName,
                    ownerClass = declaration.symbol,
                    containingFile = containingFile,
                )
            }

            is CfirTypeAlias -> {
                if (!isTopLevel) return
                recordClassLikeClassifier(
                    symbol = declaration.symbol as? CfirClassLikeSymbol<*>,
                    packageFqName = packageFqName,
                    shortName = declaration.name,
                    containingFile = containingFile,
                    isTopLevel = true,
                )
            }

            is CfirExtend -> {
                if (!isTopLevel) return
                recordExtendMemberDeclarations(
                    declarations = declaration.declarations,
                    packageFqName = packageFqName,
                    containingFile = containingFile,
                )
            }

            // ---- 可调用声明（仅顶层注册）----


            is CfirProperty -> {
                val symbol = declaration.symbol as? CfirPropertySymbol ?: return
                state.callableContainerFileMap[symbol] = containingFile
                state.callableOwnerMap[symbol] = containingClass
                if (!isTopLevel) return
                val callableId = CallableId(packageFqName, declaration.name)
                state.propertyMap.getOrPut(callableId, ::mutableListOf).add(symbol)
                state.callableMap.getOrPut(callableId, ::mutableListOf).add(symbol)
                state.callableNamesInPackage.getOrPut(packageFqName, ::mutableSetOf).add(declaration.name)
            }

            is CfirPatternVariable -> {
                val symbol = declaration.symbol as? CfirPatternVariableSymbol ?: return
                state.callableContainerFileMap[symbol] = containingFile
                state.callableOwnerMap[symbol] = containingClass
                if (!isTopLevel) return
                for (bindingVariable in declaration.pattern.bindingVariables()) {
                    val bindingSymbol = bindingVariable.symbol as? CfirPatternBindingSymbol ?: continue
                    state.callableContainerFileMap[bindingSymbol] = containingFile
                    state.callableOwnerMap[bindingSymbol] = containingClass
                    val callableId = CallableId(packageFqName, bindingVariable.name)
                    state.callableMap.getOrPut(callableId, ::mutableListOf).add(bindingSymbol)
                    state.callableNamesInPackage.getOrPut(packageFqName, ::mutableSetOf).add(bindingVariable.name)
                }
            }

            is CfirFieldVariable -> {
                val symbol = declaration.symbol as? CfirFieldVariableSymbol ?: return
                state.callableContainerFileMap[symbol] = containingFile
                state.callableOwnerMap[symbol] = containingClass
                if (!isTopLevel) return
                val callableId = CallableId(packageFqName, declaration.name)
                state.callableMap.getOrPut(callableId, ::mutableListOf).add(symbol)
                state.callableNamesInPackage.getOrPut(packageFqName, ::mutableSetOf).add(declaration.name)
            }

            is CfirMacroDeclaration -> {
                val symbol = declaration.symbol as? CfirMacroDeclarationSymbol ?: return
                state.callableContainerFileMap[symbol] = containingFile
                state.callableOwnerMap[symbol] = containingClass
                if (!isTopLevel) return
                val callableId = CallableId(packageFqName, declaration.name)
                state.callableMap.getOrPut(callableId, ::mutableListOf).add(symbol)
                state.callableNamesInPackage.getOrPut(packageFqName, ::mutableSetOf).add(declaration.name)
            }

            is CfirConstructor -> {
                val symbol = declaration.symbol as? CfirConstructorSymbol ?: return
                state.callableContainerFileMap[symbol] = containingFile
                state.callableOwnerMap[symbol] = containingClass
            }

            is CfirFunction -> {
                val symbol = declaration.symbol as? CfirNamedFunctionSymbol ?: return
                state.callableContainerFileMap[symbol] = containingFile
                state.callableOwnerMap[symbol] = containingClass
                if (!isTopLevel) return
                val callableName = declaration.callableNameOrNull() ?: return
                val callableId = CallableId(packageFqName, callableName)
                state.functionMap.getOrPut(callableId, ::mutableListOf).add(symbol)
                state.callableMap.getOrPut(callableId, ::mutableListOf).add(symbol)
                state.callableNamesInPackage.getOrPut(packageFqName, ::mutableSetOf).add(callableName)
            }
            else -> Unit
        }
    }

    /**
     * extend 成员不是目标类型的物理 class member，目标类型语义归属由
     * [CfirExtendProvider] / extend index 负责；provider 这里只登记声明所在文件，
     * 保持 visibility、diagnostic、metadata 查询与 Kotlin FirProvider 的职责一致。
     */
    private fun recordExtendMemberDeclarations(
        declarations: Collection<CfirDeclaration>,
        packageFqName: FqName,
        containingFile: CfirFile,
    ) {
        for (member in declarations) {
            recordDeclaration(
                declaration = member,
                packageFqName = packageFqName,
                containingClass = null,
                containingFile = containingFile,
                isTopLevel = false,
            )
        }
    }

    /**
     * 记录顶层 class-like classifier 及其容器文件。
     *
     * 重复声明会登记到 [nameConflictsTracker]，实际 symbol map 保持首个声明优先。
     */
    private fun recordClassLikeClassifier(
        symbol: CfirClassLikeSymbol<*>?,
        packageFqName: FqName,
        shortName: Name,
        containingFile: CfirFile,
        isTopLevel: Boolean,
    ) {
        val classId = computeClassId(packageFqName, shortName)
        if (symbol != null) {
            state.classifierDeclarationFileMap[symbol] = containingFile
            state.classifierCandidates.getOrPut(classId, ::linkedSetOf).add(symbol)
            val previousSymbol = state.classifierMap[classId]
            if (previousSymbol == null) {
                state.classifierMap[classId] = symbol
                state.classifierContainerFileMap[classId] = containingFile
            } else if (previousSymbol != symbol) {
                session.nameConflictsTracker?.registerClassifierRedeclaration(
                    classId = classId,
                    newSymbol = symbol,
                    newSymbolFile = containingFile,
                    prevSymbol = previousSymbol,
                    prevSymbolFile = state.classifierContainerFileMap[classId],
                )
            }
        }

        if (isTopLevel) {
            state.classifierInPackage.getOrPut(packageFqName, ::mutableSetOf).add(classId.shortClassName)
            state.classesInPackage.getOrPut(packageFqName, ::mutableSetOf).add(classId.shortClassName)
        }
    }

    /**
     * 根据包名与短名构造仓颉当前顶层 class-like 的 [ClassId]。
     */
    private fun computeClassId(
        packageFqName: FqName,
        shortName: Name,
    ): ClassId {
        return ClassId(packageFqName, shortName)
    }

    /**
     * 成员作用域只递归直接 callable。
     *
     * class-like 声明不会继续向成员索引层展开，
     * 从而保证源码符号索引与顶层类型标识规则保持一致。
     */
    private fun recordMemberDeclarations(
        declarations: Collection<CfirDeclaration>,
        packageFqName: FqName,
        ownerClass: CfirClassLikeSymbol<*>,
        containingFile: CfirFile,
    ) {
        for (member in declarations) {
            if (member is CfirClassLikeDeclaration) continue
            recordDeclaration(
                declaration = member,
                packageFqName = packageFqName,
                containingClass = ownerClass,
                containingFile = containingFile,
                isTopLevel = false,
            )
        }
    }

    /**
     * 将 enum constructor 作为包级 callable 记录到 source 索引。
     *
     * 仓颉 enum constructor 在调用解析中需要按包级 callable 暴露，同时仍记录其 enum owner。
     */
    private fun recordTopLevelEnumConstructors(
        declaration: CfirEnum,
        ownerClass: CfirClassLikeSymbol<*>,
        containingFile: CfirFile,
    ) {
        val ownerClassId = ownerClass.classId
        declaration.declarations.asSequence()
            .filterIsInstance<CfirEnumConstructor>()
            .forEach { enumConstructor ->
                val symbol = enumConstructor.symbol ?: return@forEach
                val callableId = CallableId(ownerClassId.packageFqName, enumConstructor.name)
                state.callableMap.getOrPut(callableId, ::mutableListOf).add(symbol)
                state.callableNamesInPackage.getOrPut(ownerClassId.packageFqName, ::mutableSetOf)
                    .add(enumConstructor.name)
                state.callableContainerFileMap[symbol] = containingFile
                state.callableOwnerMap[symbol] = ownerClass
            }
    }

    /**
     * source provider 的全部可变索引。
     */
    private class State {
        /**
         * 包名到源码文件列表的索引。
         */
        val fileMap: MutableMap<FqName, MutableList<CfirFile>> = hashMapOf()

        /**
         * 本 provider 中**由源码文件直接声明**的包集合。
         *
         * 只收录 `package` 指令声明的包本身，**不**收录仅作为路径前缀出现的父包：
         * 「`a.b` 是不是包」与「`a.b` 是不是某个已声明包的路径前缀」是两个不同的事实，
         * 把它们并成一个集合会让 `import a.b.*`（`a.b` 未声明）被当成已解析包。
         * 官方以包查找结果判定包存在（`external/cangjie_compiler/src/Modules/ImportManager.cpp`
         * 的 `CheckCjoPathLegality` / `package_search_error`），Kotlin FIR 的
         * `calculatePartiallyResolvablePackageSegments` 也只接受真实存在的包。
         */
        val declaredPackages: MutableSet<FqName> = hashSetOf()

        /**
         * ClassId 到 class-like symbol 的索引。
         */
        val classifierMap: MutableMap<ClassId, CfirClassLikeSymbol<*>> = hashMapOf()

        /** 按源码登记顺序保存全部声明，避免首项选择提前丢失组织和文件归属。 */
        val classifierCandidates: MutableMap<ClassId, LinkedHashSet<CfirClassLikeSymbol<*>>> = hashMapOf()

        /**
         * ClassId 到声明所在文件的索引。
         *
         * 只服务 ClassId 语义的消费点（`getClassLikeSymbolByClassId` 的稳定首项、import 解析）；
         * symbol 级归属查询必须走 [classifierDeclarationFileMap]，否则同包跨文件的同名顶层
         * 声明会被折叠成同一个"声明文件"，顶层 private 的同文件可见判定随之失效。
         */
        val classifierContainerFileMap: MutableMap<ClassId, CfirFile> = hashMapOf()

        /**
         * 按 symbol 身份索引的声明所在文件。
         *
         * 与 [callableContainerFileMap] 同形：归属事实挂在 symbol 上，而不是 ClassId 上。
         * 同 ClassId 的每个声明（含只进 [org.cangnova.cangjie.cfir.session.nameConflictsTracker]
         * 的重声明）都在这里持有自己的文件。
         */
        val classifierDeclarationFileMap: MutableMap<CfirClassLikeSymbol<*>, CfirFile> = hashMapOf()

        /**
         * 包名到顶层 classifier 短名集合的索引。
         */
        val classifierInPackage: MutableMap<FqName, MutableSet<Name>> = hashMapOf()

        /**
         * 包名到顶层 class 短名集合的索引。
         */
        val classesInPackage: MutableMap<FqName, MutableSet<Name>> = hashMapOf()

        /**
         * callable symbol 到声明所在文件的索引。
         */
        val callableContainerFileMap: MutableMap<CfirCallableSymbol<*>, CfirFile> = hashMapOf()

        /**
         * callable symbol 到真实父声明 symbol 的索引；null 明确表示顶层或 extend 成员。
         */
        val callableOwnerMap: MutableMap<CfirCallableSymbol<*>, CfirClassLikeSymbol<*>?> = hashMapOf()

        /**
         * pattern binding symbol 到外层 pattern variable symbol 的索引。
         */

        /**
         * CallableId 到顶层 callable symbol 列表的索引。
         */
        val callableMap: MutableMap<CallableId, MutableList<CfirCallableSymbol<*>>> = hashMapOf()

        /**
         * CallableId 到顶层函数 symbol 列表的索引。
         */
        val functionMap: MutableMap<CallableId, MutableList<CfirNamedFunctionSymbol>> = hashMapOf()

        /**
         * CallableId 到顶层属性 symbol 列表的索引。
         */
        val propertyMap: MutableMap<CallableId, MutableList<CfirPropertySymbol>> = hashMapOf()

        /**
         * 包名到顶层 callable 短名集合的索引。
         */
        val callableNamesInPackage: MutableMap<FqName, MutableSet<Name>> = hashMapOf()

        /**
         * 包名到该包中 reexport import 的索引。
         */
        val exportedImportsInPackage: MutableMap<SourceExportPackage, MutableList<CfirReexportImportInfo>> = hashMapOf()
    }

    /**
     * reexport 后实际需要加载的顶层声明目标。
     *
     * @property packageFqName 目标声明真实所在包名。
     * @property name 目标声明真实短名。
     */
    private data class SourceExportedTopLevelTarget(
        /**
         * 目标声明真实所在包名。
         */
        val packageFqName: FqName,
        /**
         * 目标声明真实短名。
         */
        val name: Name,
        /** 声明真实来源的组织限定，经过别名和多级重导出仍保持。 */
        val organizationName: Name? = null,
    ) {
        val namespace: CfirImportNamespaceContext get() = CfirImportNamespaceContext(packageFqName, organizationName)
    }

    /** 包路径与组织共同确定导出名称缓存和递归访问身份。 */
    private data class SourceExportPackage(val fqName: FqName, val organizationName: Name?)

    /**
     * 一个包经过 reexport 合并后的顶层名称视图。
     *
     * @property callableNames 对调用方可见的 callable 短名集合。
     * @property classifierNames 对调用方可见的 classifier 短名集合。
     * @property callableTargets 可见 callable 短名到真实声明目标的映射。
     * @property classifierTargets 可见 classifier 短名到真实声明目标的映射。
     */
    private data class SourceExportedTopLevelNames(
        /**
         * 对调用方可见的 callable 短名集合。
         */
        val callableNames: Set<Name>,
        /**
         * 对调用方可见的 classifier 短名集合。
         */
        val classifierNames: Set<Name>,
        /**
         * 可见 callable 短名到真实声明目标的映射。
         */
        val callableTargets: Map<Name, SourceExportedTopLevelTarget> = emptyMap(),
        /**
         * 可见 classifier 短名到真实声明目标的映射。
         */
        val classifierTargets: Map<Name, SourceExportedTopLevelTarget> = emptyMap(),
    )

    /**
     * source provider 的常量与空视图。
     */
    private companion object {
        /**
         * 不存在或不可见包的空顶层名称视图。
         */
        val EMPTY_EXPORTED_TOP_LEVEL_NAMES = SourceExportedTopLevelNames(
            callableNames = emptySet(),
            classifierNames = emptySet(),
        )
    }
}
