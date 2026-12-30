package org.cangnova.cangjie.analysis.api.cfir.symbols

import com.intellij.openapi.progress.ProgressManager
import org.cangnova.cangjie.analysis.api.cfir.CaCfirSession
import org.cangnova.cangjie.analysis.api.cfir.components.CaCfirSessionComponent
import org.cangnova.cangjie.analysis.api.cfir.restoreCurrentCompiledPsi
import org.cangnova.cangjie.analysis.api.impl.base.components.CaBaseSymbolProvider
import org.cangnova.cangjie.analysis.api.impl.base.components.withPsiValidityAssertion
import org.cangnova.cangjie.analysis.api.lifetime.withValidityAssertion
import org.cangnova.cangjie.analysis.api.platform.index.CaSymbolIndexEntry
import org.cangnova.cangjie.analysis.api.platform.index.CaSymbolIndexEntryKind
import org.cangnova.cangjie.analysis.api.platform.index.CaSymbolIndexNameFilter
import org.cangnova.cangjie.analysis.api.platform.index.CaSymbolIndexQueryService
import org.cangnova.cangjie.analysis.api.symbols.CaAnonymousFunctionSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaCallableSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaClassLikeSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaClassSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaConstructorSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaDeclarationSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaEnumConstructorSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaExtendSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaFieldSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaFileSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaFinalizerSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaMacroSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaMainFunctionSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaNamedFunctionSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPackageSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPatternBindingSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPatternVariableSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPropertyAccessorSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPropertySymbol
import org.cangnova.cangjie.analysis.api.symbols.CaSymbolUnavailabilityReason
import org.cangnova.cangjie.analysis.api.symbols.CaSymbolUnavailableException
import org.cangnova.cangjie.analysis.api.symbols.CaTypeAliasSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaTypeParameterSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaVariableSymbol
import org.cangnova.cangjie.analysis.api.symbols.markers.CaDeclarationContainerSymbol
import org.cangnova.cangjie.analysis.api.types.CaType
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfir
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.errorWithCfirSpecificEntries
import org.cangnova.cangjie.cfir.declarations.CfirBuiltInTypeKind
import org.cangnova.cangjie.cfir.declarations.CfirMainFunction
import org.cangnova.cangjie.cfir.declarations.CfirPatternBindingVariable
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolNamesProvider
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.session.extendProviderOrNull
import org.cangnova.cangjie.cfir.session.services.CfirExtendTargetKey
import org.cangnova.cangjie.cfir.symbols.CfirClassSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeAliasSymbol
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.classIdOrPrimitiveClassId
import org.cangnova.cangjie.cfir.types.expandedExtendTargetKey
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CjBindingPattern
import org.cangnova.cangjie.psi.CjConstructor
import org.cangnova.cangjie.psi.CjElement
import org.cangnova.cangjie.psi.CjEnumConstructor
import org.cangnova.cangjie.psi.CjExtend
import org.cangnova.cangjie.psi.CjFieldVariable
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjFinalizer
import org.cangnova.cangjie.psi.CjFunctionLiteral
import org.cangnova.cangjie.psi.CjMacroDeclaration
import org.cangnova.cangjie.psi.CjMainFunction
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjNamedPattern
import org.cangnova.cangjie.psi.CjParameter
import org.cangnova.cangjie.psi.CjPatternVariable
import org.cangnova.cangjie.psi.CjProperty
import org.cangnova.cangjie.psi.CjPropertyAccessor
import org.cangnova.cangjie.psi.CjTypeAlias
import org.cangnova.cangjie.psi.CjTypeParameter
import org.cangnova.cangjie.psi.CjTypeStatement

/**
 * CFIR 符号查询入口。
 *
 * 该类按 Kotlin `KaFirSymbolProvider` 的形状组织：
 * PSI 入口直接构造对应 public symbol；只有基于 provider 的语义查询入口
 * 才从 CFIR symbol provider 取符号后交给 public symbol builder。
 */
internal class CaCfirSymbolProvider(
    /**
     * 延迟取得当前 CFIR Analysis session。
     */
    override val analysisSessionProvider: () -> CaCfirSession,
) : CaBaseSymbolProvider<CaCfirSession>(), CaCfirSessionComponent {
    /**
     * PSI 与 CFIR 两条公开符号入口共同使用真实来源对象作为 backingPsi。
     * 完整 target 产品必须提供同类型的一对一导航；缺失对应不能保留 target 充当源对象。
     */
    private inline fun <reified P : CjElement> P.sourcePsi(): P =
        checkNotNull(restoreCurrentCompiledPsi(analysisSession.project) as? P) {
            "A public symbol must retain its actual source PSI of the same grammar kind."
        }

    /**
     * 将参数 PSI 转换为公开变量符号。
     */
    override val CjParameter.symbol: CaVariableSymbol
        get() = withPsiValidityAssertion {
            val resource = parent as? org.cangnova.cangjie.psi.CjTryResource
            if (resource != null) return@withPsiValidityAssertion checkNotNull(resource.bindingSymbol)
            when {
                isFunctionTypeParameter() -> errorWithCfirSpecificEntries(
                    "Creating ${CaVariableSymbol::class.simpleName} for function type parameter is not possible. " +
                        "Please see the KDoc of `symbol`",
                    psi = this,
                )

                else -> CaCfirValueParameterSymbol(this@symbol.sourcePsi(), analysisSession)
            }
        }

    /**
     * 将文件 PSI 转换为公开文件符号。
     */
    override val CjFile.symbol: CaFileSymbol
        get() = withPsiValidityAssertion {
            require(!isCompiled) { "A file symbol represents a source file, not a CJO declaration model." }
            CaCfirFileSymbol(this@symbol.sourcePsi(), analysisSession)
        }

    /**
     * 将类型声明 PSI 转换为公开类符号。
     */
    override val CjTypeStatement.classSymbol: CaClassSymbol
        get() = withPsiValidityAssertion {
            CaCfirClassSymbol(this@classSymbol.sourcePsi(), analysisSession)
        }

    /**
     * 将 typealias PSI 转换为公开 typealias 符号。
     */
    override val CjTypeAlias.symbol: CaTypeAliasSymbol
        get() = withPsiValidityAssertion {
            CaCfirTypeAliasSymbol(this@symbol.sourcePsi(), analysisSession)
        }

    /**
     * 将命名函数 PSI 转换为公开命名函数符号。
     */
    override val CjNamedFunction.symbol: CaNamedFunctionSymbol
        get() = withPsiValidityAssertion {
            CaCfirNamedFunctionSymbol(this@symbol.sourcePsi(), analysisSession)
        }

    /**
     * 将 `main` 入口函数 PSI 转换为公开主函数符号。
     */
    override val CjMainFunction.symbol: CaMainFunctionSymbol
        get() =
            withPsiValidityAssertion {
                val cfirMain =
                    this@symbol.sourcePsi().getOrBuildCfir(analysisSession.resolutionFacade) as? CfirMainFunction
                        ?: throw CaSymbolUnavailableException(
                            CaSymbolUnavailabilityReason.MISSING_DECLARATION,
                            "Unable to resolve CFIR main function for ${this@symbol::class.simpleName}",
                        )
                CaCfirMainFunctionSymbol(cfirMain.symbol, analysisSession)
            }

    /**
     * 将函数 literal PSI 转换为公开匿名函数符号。
     */
    override val CjFunctionLiteral.symbol: CaAnonymousFunctionSymbol
        get() = withPsiValidityAssertion {
            CaCfirAnonymousFunctionSymbol(this@symbol.sourcePsi(), analysisSession)
        }

    /**
     * 将构造器 PSI 转换为公开构造器符号。
     */
    override val CjConstructor<*>.symbol: CaConstructorSymbol
        get() = withPsiValidityAssertion {
            CaCfirConstructorSymbol(this@symbol.sourcePsi(), analysisSession)
        }

    /**
     * 将 macro 声明 PSI 转换为公开 macro 符号。
     */
    override val CjMacroDeclaration.symbol: CaMacroSymbol
        get() = withPsiValidityAssertion {
            CaCfirMacroSymbol(this@symbol.sourcePsi(), analysisSession)
        }

    /**
     * 将 finalizer PSI 转换为公开 finalizer 符号。
     */
    override val CjFinalizer.symbol: CaFinalizerSymbol
        get() = withPsiValidityAssertion {
            CaCfirFinalizerSymbol(this@symbol.sourcePsi(), analysisSession)
        }

    /**
     * 将属性 PSI 转换为公开属性符号。
     */
    override val CjProperty.symbol: CaPropertySymbol
        get() = withPsiValidityAssertion {
            CaCfirPropertySymbol(this@symbol.sourcePsi(), analysisSession)
        }

    /**
     * 将属性访问器 PSI 转换为公开 getter 或 setter 符号。
     */
    override val CjPropertyAccessor.symbol: CaPropertyAccessorSymbol
        get() = withPsiValidityAssertion {
            val propertySymbol = property.symbol
            if (isGetter) {
                propertySymbol.getter ?: error("Cannot build getter symbol for ${this@symbol::class}")
            } else {
                propertySymbol.setter ?: error("Cannot build setter symbol for ${this@symbol::class}")
            }
        }

    /**
     * 将字段变量 PSI 转换为公开字段符号。
     */
    override val CjFieldVariable.symbol: CaFieldSymbol
        get() = withPsiValidityAssertion {
            CaCfirFieldSymbol(this@symbol.sourcePsi(), analysisSession)
        }

    /**
     * 将 enum constructor PSI 转换为公开 enum constructor 符号。
     */
    override val CjEnumConstructor.symbol: CaEnumConstructorSymbol
        get() = withPsiValidityAssertion {
            CaCfirEnumConstructorSymbol(this@symbol.sourcePsi(), analysisSession)
        }

    /**
     * 将 pattern variable PSI 转换为公开 pattern variable 符号。
     */
    override val CjPatternVariable.symbol: CaPatternVariableSymbol
        get() = withPsiValidityAssertion {
            CaCfirPatternVariableSymbol(this@symbol.sourcePsi(), analysisSession)
        }

    /**
     * 将 binding pattern PSI 转换为公开 pattern binding 符号。
     */
    override val CjBindingPattern.symbol: CaPatternBindingSymbol
        get() = withPsiValidityAssertion {
            CaCfirPatternBindingSymbol(this@symbol.sourcePsi(), analysisSession)
        }

    override val CjNamedPattern.bindingSymbol: CaPatternBindingSymbol?
        get() = withPsiValidityAssertion {
            val binding = getOrBuildCfir(analysisSession.resolutionFacade) as? CfirPatternBindingVariable
                ?: return@withPsiValidityAssertion null
            analysisSession.cfirSymbolBuilder.variableBuilder.buildVariableSymbol(binding.symbol) as CaPatternBindingSymbol
        }

    override val org.cangnova.cangjie.psi.CjCatchParameter.bindingSymbol: org.cangnova.cangjie.analysis.api.symbols.CaLocalVariableSymbol?
        get() = resolveHostBinding(this)
    override val org.cangnova.cangjie.psi.CjCommandTypePattern.bindingSymbol: org.cangnova.cangjie.analysis.api.symbols.CaLocalVariableSymbol?
        get() = resolveHostBinding(this)
    override val org.cangnova.cangjie.psi.CjTryResource.bindingSymbol: org.cangnova.cangjie.analysis.api.symbols.CaLocalVariableSymbol?
        get() = resolveHostBinding(this)

    private fun resolveHostBinding(element: org.cangnova.cangjie.psi.CjElement): org.cangnova.cangjie.analysis.api.symbols.CaLocalVariableSymbol? =
        withValidityAssertion {
            val success = with(analysisSession) { element.tryResolveSymbols() }
                as? org.cangnova.cangjie.analysis.api.resolution.CaSymbolResolutionSuccess ?: return@withValidityAssertion null
            success.symbols.singleOrNull { it is org.cangnova.cangjie.analysis.api.symbols.CaLocalVariableSymbol && it.psi === element }
                as? org.cangnova.cangjie.analysis.api.symbols.CaLocalVariableSymbol
        }

    /**
     * 将 extend PSI 转换为公开 extend 符号。
     */
    override val CjExtend.symbol: CaExtendSymbol
        get() = withPsiValidityAssertion {
            CaCfirExtendSymbol(this@symbol.sourcePsi(), analysisSession)
        }

    /**
     * 将类型参数 PSI 转换为公开类型参数符号。
     */
    override val CjTypeParameter.symbol: CaTypeParameterSymbol
        get() = withPsiValidityAssertion {
            CaCfirTypeParameterSymbol(this@symbol.sourcePsi(), analysisSession)
        }

    /**
     * 按包名查询公开包符号。
     */
    override fun getPackageSymbol(fqName: FqName, organizationName: Name?): CaPackageSymbol? = withValidityAssertion {
        analysisSession.cfirSymbolBuilder.createPackageSymbolIfOneExists(fqName, organizationName)
    }

    /**
     * 按 classId 查询公开 class-like 符号。
     */
    override fun getClassLikeSymbol(classId: ClassId): CaClassLikeSymbol? = withValidityAssertion {
        analysisSession.cfirSymbolBuilder.classifierBuilder.buildClassLikeSymbolByClassId(classId)
    }

    /**
     * 按 classId 查询 class、interface、struct 或 enum 的公开类型声明符号。
     */
    override fun getClassSymbol(classId: ClassId): CaClassSymbol? = withValidityAssertion {
        getClassLikeSymbol(classId) as? CaClassSymbol
    }

    /**
     * 按 classId 查询公开 typealias 符号。
     */
    override fun getTypeAliasSymbol(classId: ClassId): CaTypeAliasSymbol? = withValidityAssertion {
        val symbol = analysisSession.cfirSession.symbolProvider.getClassLikeSymbolByClassId(classId) as? CfirTypeAliasSymbol
            ?: return@withValidityAssertion null
        analysisSession.cfirSymbolBuilder.classifierBuilder.buildTypeAliasSymbol(symbol)
    }

    /**
     * 查询指定包和短名下的顶层 class-like 符号。
     */
    override fun getTopLevelClassLikeSymbols(packageFqName: FqName, name: Name): List<CaClassLikeSymbol> = withValidityAssertion {
        val classId = ClassId(packageFqName, name)
        analysisSession.cfirSymbolBuilder.classifierBuilder.buildClassLikeSymbolByClassId(classId)
            ?.let(::listOf)
            .orEmpty()
    }

    /**
     * 查询指定包和短名下的顶层 callable 符号。
     */
    override fun getTopLevelCallableSymbols(packageFqName: FqName, name: Name): List<CaCallableSymbol> = withValidityAssertion {
        analysisSession.cfirSession.symbolProvider.getTopLevelCallableSymbols(packageFqName, name)
            .map { symbol -> analysisSession.cfirSymbolBuilder.buildSymbol(symbol) as CaCallableSymbol }
    }

    /**
     * 查询指定包下的顶层 extend 符号。
     */
    override fun getTopLevelExtendSymbols(packageFqName: FqName): List<CaExtendSymbol> = withValidityAssertion {
        analysisSession.cfirSession.extendProviderOrNull
            ?.getExtendsInPackage(packageFqName)
            ?.map { extend -> analysisSession.cfirSymbolBuilder.buildExtendSymbol(extend.symbol) }
            .orEmpty()
    }

    /**
     * 查询指定目标 classId 关联的 extend 符号。
     */
    override fun getExtendSymbols(targetClassId: ClassId): List<CaExtendSymbol> = withValidityAssertion {
        analysisSession.cfirSession.extendProviderOrNull
            ?.getExtendsForClass(targetClassId)
            ?.map { extend -> analysisSession.cfirSymbolBuilder.buildExtendSymbol(extend.symbol) }
            .orEmpty()
    }

    /**
     * 查询对给定接收者类型可匹配的 extend 符号。
     *
     * 镜像编译器 extend 索引的目标键语义（`CfirExtendIndexStore` 的
     * `toExtendTargetKeyOrNull`）：基本类型走内建目标，`CPointer` / `CString`
     * 走非 ClassId 内建目标键，typealias 按展开后的真实目标查询。
     *
     * 注意公开类型的投影形状：`CPointer<T>` 在公开模型里是合成 ClassId 的
     * class-like 类型（`CaSymbolByCfirBuilder` 把 `ConePointerType` 投影成
     * `std.core.CPointer` 的 class type），`ConePointerType` 身份不保留在公开
     * coneType 里。因此这里对合成 ClassId 反查 [CfirBuiltInTypeKind]，
     * 还原成编译器索引使用的内建目标键——直接按 ClassLike 桶查询会恒空。
     */
    override fun getExtendSymbols(receiverType: CaType): List<CaExtendSymbol> = withValidityAssertion {
        val extendProvider = analysisSession.cfirSession.extendProviderOrNull
            ?: return@withValidityAssertion emptyList()
        val coneType = receiverType.requireCfirConeType("extend 目标查询")
            .fullyExpandedType(analysisSession.cfirSession)
        val extends = when (coneType) {
            is ConePrimitiveType -> extendProvider.getExtendsForBuiltinType(coneType.kind)
            else -> when (val builtinKind = coneType.classIdOrPrimitiveClassId?.let(CfirBuiltInTypeKind::fromClassIdOrNull)) {
                CfirBuiltInTypeKind.CPOINTER -> extendProvider.getExtendsForTarget(CfirExtendTargetKey.CPointer)
                CfirBuiltInTypeKind.CSTRING -> extendProvider.getExtendsForTarget(CfirExtendTargetKey.CString)
                else -> coneType.expandedExtendTargetKey
                    ?.let { targetKey -> extendProvider.getExtendsForTarget(targetKey) }
                    .orEmpty()
            }
        }
        extends.map { extend -> analysisSession.cfirSymbolBuilder.buildExtendSymbol(extend.symbol) }
    }

    /**
     * 按名称前缀发现声明：名称来自宿主索引与库侧名字视图，符号由本提供器按包作用域恢复。
     *
     * 索引只给名称，恢复走与 [getTopLevelClassLikeSymbols] / [getTopLevelCallableSymbols]
     * 同一条查询路径，因此索引候选与作用域候选的来源、可见性语义完全一致。
     * 索引不可用时返回空集合，不降级为全工作区声明遍历。
     */
    override fun getDeclarationsByNamePrefix(
        namePrefix: String,
        isRepeatedInvocation: Boolean,
    ): List<CaDeclarationSymbol> = withValidityAssertion {
        val filter = CaSymbolIndexNameFilter(namePrefix, isRepeatedInvocation)
        // **先去重名称、再解析符号**：同一名字可能同时被源码索引与库侧名字视图报出，
        // 若各自解析一遍，同一个声明会变成两个候选。反过来也不能按「解析结果」去重——
        // 同名重载的 `callableId` 完全相同，那样会把合法重载合并掉。
        // 因此在**名称**层按「包 + 短名 + 种类 + 所属类型」合并，解析只做一次。
        val entries = linkedSetOf<DiscoveryEntry>()
        // 源码侧：宿主名称索引。宿主没有索引实现时不产出这一路候选，也不退化为全工作区扫描。
        analysisSession.project
            .getService(CaSymbolIndexQueryService::class.java)
            ?.createSymbolIndexQuery(analysisSession.analysisScope)
            ?.findDeclarations(filter)
            ?.mapTo(entries) { DiscoveryEntry(it.packageFqName, it.name, it.kind, it.ownerClassId) }
        collectAdditionalDeclarationNames(
            filter,
            entries,
            analysisSession.cfirSession.symbolProvider.libraryDeclarationsNamesProvider,
        )
        collectAdditionalDeclarationNames(
            filter,
            entries,
            analysisSession.cfirSession.symbolProvider.macroGeneratedSourceDeclarationsNamesProvider,
        )
        entries.flatMap(::resolveDiscoveryEntry)
    }

    /**
     * 把没有对应宿主物理源码索引的名称视图并入候选集合。
     *
     * 库侧视图提供 `.cjo`/stub 声明；宏生成源码视图只包含最终 semantic snapshot 中由
     * registry 来源映射确认的声明。普通物理源码仍只由宿主索引发现。
     *
     * 这里**刻意不走** `symbolNamesProvider`：那一路含源码符号源，枚举它等于遍历源码文件，
     * 而宏生成声明没有物理源码索引记录，因此通过独立的 snapshot 名称视图补齐，不把全量
     * 源码扫描带回名称发现路径。
     */
    private fun collectAdditionalDeclarationNames(
        filter: CaSymbolIndexNameFilter,
        destination: MutableSet<DiscoveryEntry>,
        names: CfirSymbolNamesProvider,
    ) {
        val packages = names.getPackageNames() ?: return
        for (packageName in packages) {
            ProgressManager.checkCanceled()
            val packageFqName = FqName.fromString(packageName)
            names.getTopLevelClassifierNamesInPackage(packageFqName)
                ?.filterTo(mutableListOf(), filter::matches)
                ?.mapTo(destination) { DiscoveryEntry(packageFqName, it, CaSymbolIndexEntryKind.CLASS_LIKE, null) }
            names.getTopLevelCallableNamesInPackage(packageFqName)
                ?.filterTo(mutableListOf(), filter::matches)
                ?.mapTo(destination) { DiscoveryEntry(packageFqName, it, CaSymbolIndexEntryKind.CALLABLE, null) }
        }
    }

    /**
     * 一条待恢复的名称。
     *
     * 与平台契约的 `CaSymbolIndexEntry` 同形，但**只在分析层使用**：
     * 库侧名字视图不产出枚举构造器（它只暴露顶层名字），因此这里允许 `ownerClassId` 为空。
     */
    private data class DiscoveryEntry(
        val packageFqName: FqName,
        val name: Name,
        val kind: CaSymbolIndexEntryKind,
        val ownerClassId: ClassId?,
    )

    /**
     * 把名称恢复成公开符号。
     *
     * 名称里没有符号：这一步是**唯一**把名称变成符号的地方，
     * 源码索引与库侧名字视图共用它，因此换来源不会改变候选符号集合。
     */
    private fun resolveDiscoveryEntry(entry: DiscoveryEntry): List<CaDeclarationSymbol> = when (entry.kind) {
        CaSymbolIndexEntryKind.CLASS_LIKE,
        CaSymbolIndexEntryKind.TYPE_ALIAS,
        -> getTopLevelClassLikeSymbols(entry.packageFqName, entry.name)

        CaSymbolIndexEntryKind.CALLABLE -> getTopLevelCallableSymbols(entry.packageFqName, entry.name)

        // 枚举构造器是枚举的成员：索引只记名字，这里按 ClassId 定位所属枚举再取其成员，
        // 因此同名不同 payload 个数的构造器会各自保留。
        CaSymbolIndexEntryKind.ENUM_CONSTRUCTOR -> {
            val owner = entry.ownerClassId?.let(::getClassLikeSymbol) as? CaClassSymbol ?: return emptyList()
            with(analysisSession) {
                owner.declaredMemberScope.callables(listOf(entry.name))
                    .filterIsInstance<CaEnumConstructorSymbol>()
                    .toList()
            }
        }
    }
}
