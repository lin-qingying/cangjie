

package org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders

import com.intellij.psi.PsiElement
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.util.containers.addIfNotNull
import org.cangnova.cangjie.analysis.api.CaPlatformInterface
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieDeclarationProvider
import org.cangnova.cangjie.analysis.api.platform.declarations.createDeclarationProvider
import org.cangnova.cangjie.analysis.api.platform.packages.CangJiePackageProvider
import org.cangnova.cangjie.analysis.api.platform.packages.createPackageProvider
import org.cangnova.cangjie.analysis.api.projectStructure.CaModule
import org.cangnova.cangjie.analysis.api.util.withPsiEntry
import org.cangnova.cangjie.analysis.low.level.api.cfir.projectStructure.LLCfirModuleData
import org.cangnova.cangjie.analysis.low.level.api.cfir.projectStructure.llCfirModuleData
import org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirGlobalResolveComponents
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirSession
import org.cangnova.cangjie.analysis.low.level.api.cfir.statistics.LLStatisticsOnlyApi
import org.cangnova.cangjie.analysis.low.level.api.cfir.stubBased.deserialization.*
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders.caches.LLPsiAwareClassLikeSymbolCache
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders.caches.tolerateMissingCachedSymbol
import org.cangnova.cangjie.cfir.common.moduleData
import org.cangnova.cangjie.cfir.caches.CfirCache
import org.cangnova.cangjie.cfir.caches.CfirCacheInternals
import org.cangnova.cangjie.cfir.caches.cfirCachesFactory
import org.cangnova.cangjie.cfir.caches.getValue
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirEnumConstructor
import org.cangnova.cangjie.cfir.realPsi
import org.cangnova.cangjie.cfir.resolve.providers.CfirLazySymbolNamesProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolNamesProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProviderInternals
import org.cangnova.cangjie.cfir.scopes.CfirCangJieScopeProvider
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.cangjieScopeProvider
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirInterfaceSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirMacroDeclarationSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertySymbol
import org.cangnova.cangjie.cfir.symbols.CfirPatternVariableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPatternBindingSymbol
import org.cangnova.cangjie.cfir.patterns.bindingVariables
import org.cangnova.cangjie.psi.psiUtil.getStrictParentOfType
import org.cangnova.cangjie.cfir.symbols.CfirStructSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeAliasSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeParameterSymbol
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.*
import org.cangnova.cangjie.psi.stubs.impl.CangJieNamedFunctionStubImpl
import org.cangnova.cangjie.psi.stubs.impl.CangJieMacroStubImpl
import org.cangnova.cangjie.psi.stubs.impl.CangJiePropertyStubImpl
import org.cangnova.cangjie.psi.stubs.elements.getAllPatternDeclarations
import org.cangnova.cangjie.utils.ifNotEmpty
import org.cangnova.cangjie.utils.exceptions.requireWithAttachment
import kotlin.time.TimeSource

/**
 * typealias 反序列化后处理函数。
 *
 * 缓存创建阶段需要先返回 [CfirTypeAliasSymbol] 以打破递归，随后再通过该函数把 typealias CFIR 内容加载到符号上。
 */
typealias DeserializedTypeAliasPostProcessor = (CfirTypeAliasSymbol) -> Unit

/**
 * 基于已有 stub 反序列化库 CFIR 符号的 [LLCangJieSymbolProvider] 实现。
 *
 * 该提供器通过平台声明索引按 [ClassId] 或 [CallableId] 找到库 stub PSI，再把 stub 反序列化为已解析完成的 CFIR 符号。
 * 它当前只用于 IDE 模式；独立模式会使用基于 class 文件的符号提供器。
 *
 * 由于直接复用已有 stub，这里不需要像 metadata 反序列化那样在内存中保留大型 protobuf；同时 CFIR 元素来源会在反序列化期间设置，
 * 不再需要额外推断 source。
 *
 * 与编译器侧 class 文件符号提供器一致，该提供器产出的反序列化 CFIR 元素已经处于完成解析状态。
 */
@OptIn(CaPlatformInterface::class)
internal open class LLCangJieStubBasedLibrarySymbolProvider(
    session: LLCfirSession,
    /**
     * 根据声明类型和 stub 来源创建反序列化 container source 的提供器。
     */
    private val deserializedContainerSourceProvider: DeserializedContainerSourceProvider,
    /**
     * 当前库搜索范围的提供方式。
     *
     * 以工厂形式接收而不是 `GlobalSearchScope`：`createBuiltinsScope` 在 IDE 宿主下会遍历整个 SDK 目录，
     * session 构造期不得求值，否则 builtins session 创建会重入 `.cjo` stub 构建。
     */
    private val scope: () -> GlobalSearchScope,
) : LLCangJieSymbolProvider(session) {
    /**
     * 当前会话的仓颉作用域提供器，用于类和成员反序列化。
     */
    private val cangjieScopeProvider: CfirCangJieScopeProvider get() = session.cangjieScopeProvider

    /**
     * stub 反序列化统计域；统计未启用时为 `null`。
     *
     * 延迟解析：符号提供器在 session 构造期就被创建，而工程级统计服务此时可能还没注册好。
     */
    private val deserializationStatistics by lazy(LazyThreadSafetyMode.PUBLICATION) {
        LLCfirGlobalResolveComponents.getInstance(session).deserializationStatistics
    }
    /**
     * 当前低阶 CFIR 模块数据。
     */
    private val moduleData: LLCfirModuleData get() = session.llCfirModuleData

    /**
     * 当前低阶会话对应的 Analysis API 模块。
     */
    private val module: CaModule
        get() = moduleData.caModule

    /**
     * 当前库搜索范围内的仓颉声明索引；首次查询时才创建。
     *
     * IDE 宿主创建声明提供器会遍历搜索作用域并触碰 stub 索引（`CaIdeScopeCangJieFileCollector`），
     * 在 builtins session 构造期求值会让该构造同线程重入 `getBuiltinsSession`。
     * 对位 Kotlin `LLKotlinStubBasedLibrarySymbolProvider`：那里构造期求值成立，是因为
     * Kotlin builtins 不来自 stub 索引；仓颉 `.cjo` 走 stub，必须延迟。
     */
    final override val declarationProvider: CangJieDeclarationProvider by lazy(LazyThreadSafetyMode.PUBLICATION) {
        session.project.createDeclarationProvider(
            scope(),
            contextualModule = session.caModule,
        )
    }

    /**
     * 基于 [declarationProvider] 的缓存名称索引；同样是首次查询时才创建。
     */
    @OptIn(CaPlatformInterface::class)
    override val symbolNamesProvider: CfirSymbolNamesProvider = CfirLazySymbolNamesProvider {
        LLCfirCangJieSymbolNamesProvider.cached(session, declarationProvider)
    }

    /**
     * 本 provider 只服务库模块：其声明来自库自己的 stub（IDE 宿主经 stub 索引取文件），
     * 不是被编辑的项目源码，因此整份名称视图都属于库侧。
     */
    override val libraryDeclarationsNamesProvider: CfirSymbolNamesProvider
        get() = symbolNamesProvider

    /**
     * typealias 符号缓存，支持按 class ID 和按 PSI 精确反序列化。
     */
    private val typeAliasCache = LLPsiAwareClassLikeSymbolCache(
        createTypeAliasCache(::findAndDeserializeTypeAlias),
        createTypeAliasCache { declaration: CjClassLikeDeclaration, context ->
            val classId = declaration.getClassId() ?: return@createTypeAliasCache Pair(null, null)
            findAndDeserializeTypeAlias(classId, declaration, context)
        },
    )

    /**
     * 创建带反序列化后处理阶段的 typealias 缓存。
     */
    private inline fun <K : Any> createTypeAliasCache(
        crossinline deserialize: (K, StubBasedCfirDeserializationContext?) -> Pair<CfirTypeAliasSymbol?, DeserializedTypeAliasPostProcessor?>,
    ): CfirCache<K, CfirTypeAliasSymbol?, StubBasedCfirDeserializationContext?> =
        session.cfirCachesFactory.createCacheWithPostCompute(
            createValue = { key, context ->
                deserialize(key, context)
            },
            postCompute = { _, symbol, postProcessor ->
                if (postProcessor != null && symbol != null) {
                    postProcessor.invoke(symbol)
                }
            },
        )

    /**
     * 类、接口、结构体和枚举的 class-like 符号缓存。
     */
    private val classCache = LLPsiAwareClassLikeSymbolCache(
        session,
        ::findAndDeserializeClass,
    ) { declaration: CjClassLikeDeclaration, context ->
        val classId = declaration.getClassId() ?: return@LLPsiAwareClassLikeSymbolCache null
        findAndDeserializeClass(classId, declaration, context)
    }

    /**
     * 顶层函数符号缓存。
     */
    private val functionCache = session.cfirCachesFactory.createCache(::loadFunctionsByCallableId)

    /** 宏具有独立的声明类型；名称查询与已知 PSI 查询必须共用这份完整重载缓存。 */
    private val macroCache = session.cfirCachesFactory.createCache(::loadMacrosByCallableId)
    /**
     * 顶层属性符号缓存。
     */
    private val propertyCache = session.cfirCachesFactory.createCache(::loadPropertiesByCallableId)

    /** 每个已编译 global wire 记录的容器与叶子由这一份缓存共同持有。 */
    private val patternBindingCache = session.cfirCachesFactory.createCache(::loadPatternBindingsByCallableId)

    /**
     * 已编译 enum constructor 的包级 callable 视图复用所属 enum CFIR 中的符号对象。
     */
    private val enumConstructorCache = session.cfirCachesFactory.createCache(::loadEnumConstructorsByCallableId)

    /**
     * 当前库搜索范围内的包索引；首次查询时才创建，原因同 [declarationProvider]。
     */
    final override val packageProvider: CangJiePackageProvider by lazy(LazyThreadSafetyMode.PUBLICATION) {
        session.project.createPackageProvider(scope())
    }

    /**
     * 计算 [file] 中反序列化声明的 CFIR 来源。
     *
     * 当前实现把 stub 声明视为库声明。方法保持 `open`，允许子类在已知来源更严格的场景中提供更精确的判定。
     *
     * @return [file] 中声明应使用的 [CfirDeclarationOrigin]。
     */
    protected open fun getDeclarationOriginFor(file: CjFile): CfirDeclarationOrigin {
        val virtualFile = file.virtualFile

        return if (virtualFile.extension == STUB_BUILTINS_FILE_EXTENSION) {
            CfirDeclarationOrigin.Library
        } else {
            CfirDeclarationOrigin.Library
        }
    }

    /**
     * 按 [classId] 查找 typealias stub 并创建可后处理的反序列化结果。
     */
    @OptIn(CaPlatformInterface::class)
    private fun findAndDeserializeTypeAlias(
        classId: ClassId,
        context: StubBasedCfirDeserializationContext?,
    ): Pair<CfirTypeAliasSymbol?, DeserializedTypeAliasPostProcessor?> {
        val declaration = context?.classLikeDeclaration
            ?: declarationProvider.getClassLikeDeclarationByClassId(classId)
            ?: return Pair(null, null)

        return findAndDeserializeTypeAlias(classId, declaration, context)
    }

    /**
     * 根据已知 [declaration] 创建 typealias 符号和延迟反序列化后处理函数。
     */
    private fun findAndDeserializeTypeAlias(
        classId: ClassId,
        declaration: CjClassLikeDeclaration,
        context: StubBasedCfirDeserializationContext?,
    ): Pair<CfirTypeAliasSymbol?, DeserializedTypeAliasPostProcessor?> {
        if (declaration !is CjTypeAlias) return Pair(null, null)

        checkDeclarationAndContextConsistency(declaration, context)

        val symbol = CfirTypeAliasSymbol(classId)
        val postProcessor: DeserializedTypeAliasPostProcessor = {
            val rootContext = context ?: StubBasedCfirDeserializationContext.createRootContext(
                moduleData,
                StubBasedAnnotationDeserializer(session),
                classId.packageFqName,
                classId.relativeClassName,
                declaration,
                null, null, symbol,
                initialOrigin = getDeclarationOriginFor(declaration.containingCjFile)
            )
            rootContext.memberDeserializer.loadTypeAlias(declaration, symbol, cangjieScopeProvider)
        }
        return symbol to postProcessor
    }

    /**
     * 按 [classId] 查找 class-like stub 并反序列化为类符号。
     */
    private fun findAndDeserializeClass(
        classId: ClassId,
        parentContext: StubBasedCfirDeserializationContext?,
    ): CfirClassLikeSymbol<*>? {
        val declaration = parentContext?.classLikeDeclaration
            ?: declarationProvider.getClassLikeDeclarationByClassId(classId)
            ?: return null

        return findAndDeserializeClass(classId, declaration, parentContext)
    }

    /**
     * 根据已知 [declaration] 反序列化类、接口、结构体或枚举符号。
     */
    private fun findAndDeserializeClass(
        classId: ClassId,
        declaration: CjClassLikeDeclaration,
        parentContext: StubBasedCfirDeserializationContext?,
    ): CfirClassLikeSymbol<*>? {
        if (declaration !is CjTypeStatement) return null

        checkDeclarationAndContextConsistency(declaration, parentContext)

        // 库 class-like 符号首次被查询时才走到这里，因此这里就是"首次触碰延迟"的真实成本：
        // 一次类型解析可能触发一整棵嵌套类的反序列化。只在缓存未命中时计时。
        val statistics = deserializationStatistics
        if (statistics == null) return deserializeClass(classId, declaration, parentContext)

        statistics.onClassLikeDeserializationStarted()
        val startedAt = TimeSource.Monotonic.markNow()
        try {
            return deserializeClass(classId, declaration, parentContext)
        } finally {
            statistics.onClassLikeDeserialized(startedAt.elapsedNow().inWholeNanoseconds)
        }
    }

    /**
     * 实际执行 class-like 符号的 stub 反序列化；由 [findAndDeserializeClass] 在计时包装内调用。
     */
    private fun deserializeClass(
        classId: ClassId,
        declaration: CjClassLikeDeclaration,
        parentContext: StubBasedCfirDeserializationContext?,
    ): CfirClassLikeSymbol<*>? {
        // 调用方已判过，这里再收窄一次：deserializeClassToSymbol 只接受 type statement。
        if (declaration !is CjTypeStatement) return null

        val symbol = createClassLikeSymbol(classId, declaration)
        deserializeClassToSymbol(
            classId,
            declaration,
            symbol,
            session,
            moduleData,
            StubBasedAnnotationDeserializer(session),
            cangjieScopeProvider,
            parentContext = parentContext,
            containerSource = deserializedContainerSourceProvider.getClassContainerSource(classId),
            initialOrigin = parentContext?.initialOrigin ?: getDeclarationOriginFor(declaration.containingCjFile)
        )

        return symbol
    }

    /**
     * 校验反序列化 [declaration] 与可选 [context] 中记录的 class-like 声明一致。
     */
    private fun checkDeclarationAndContextConsistency(
        declaration: CjClassLikeDeclaration,
        context: StubBasedCfirDeserializationContext?,
    ) {
        requireWithAttachment(
            context?.classLikeDeclaration == null || declaration === context.classLikeDeclaration,
            { "The declaration to deserialize should be the same as the context's declaration." },
        ) {
            withPsiEntry("declaration", declaration, module)
            withPsiEntry("context.classLikeDeclaration", context?.classLikeDeclaration, module)
        }
    }

    /**
     * 按 [callableId] 加载顶层函数符号列表。
     */
    private fun loadFunctionsByCallableId(
        callableId: CallableId,
        foundFunctions: Collection<CjNamedFunction>?,
    ): List<CfirNamedFunctionSymbol> {
        val topLevelFunctions = foundFunctions ?: declarationProvider.getTopLevelFunctions(callableId)

        return ArrayList<CfirNamedFunctionSymbol>(topLevelFunctions.size).apply {
            for (function in topLevelFunctions) {
                val symbol = loadFunction(
                    function = function,
                    callableId = callableId,
                    functionOrigin = getDeclarationOriginFor(function.containingCjFile),
                    deserializedContainerSourceProvider = deserializedContainerSourceProvider,
                    session = session,
                )
                add(symbol)
            }
        }
    }

    /** 已编译宏按实际 stub 的来源、参数、状态和类型反序列化，不转换为普通函数。 */
    private fun loadMacrosByCallableId(
        callableId: CallableId,
        foundMacros: Collection<CjMacroDeclaration>?,
    ): List<CfirMacroDeclarationSymbol> =
        (foundMacros ?: declarationProvider.getTopLevelMacros(callableId)).map { macro ->
            val macroStub: CangJieMacroStubImpl = macro.compiledStub
            val macroOrigin = getDeclarationOriginFor(macro.containingCjFile)
            val symbol = CfirMacroDeclarationSymbol(callableId)
            val containerSource =
                deserializedContainerSourceProvider.getFacadeContainerSource(
                    file = macro.containingCjFile,
                    stubOrigin = macroStub.origin,
                    declarationOrigin = macroOrigin,
                )
            val rootContext =
                StubBasedCfirDeserializationContext.createRootContext(
                    session = session,
                    moduleData = moduleData,
                    callableId = callableId,
                    parameterListOwner = macro,
                    symbol = symbol,
                    initialOrigin = macroOrigin,
                    containerSource = containerSource,
                )
            rootContext.memberDeserializer.loadMacro(macro, symbol, session).symbol
        }

    /**
     * 按 [callableId] 加载顶层属性符号列表。
     */
    private fun loadPropertiesByCallableId(callableId: CallableId, foundProperties: Collection<CjProperty>?): List<CfirPropertySymbol> {
        val topLevelProperties = foundProperties ?: declarationProvider.getTopLevelProperties(callableId)

        return ArrayList<CfirPropertySymbol>(topLevelProperties.size).apply {
            for (property in topLevelProperties) {
                val symbol = loadProperty(
                    property = property,
                    callableId = callableId,
                    propertyOrigin = getDeclarationOriginFor(property.containingCjFile),
                    deserializedContainerSourceProvider = deserializedContainerSourceProvider,
                    session = session,
                )
                add(symbol)
            }
        }
    }

    private fun loadPatternBindingsByCallableId(
        callableId: CallableId,
        foundBindings: Collection<CjNamedPattern>?,
    ): List<CfirPatternBindingSymbol> {
        val bindings = declarationProvider.getTopLevelPatternBindings(callableId)
        require(foundBindings == null || foundBindings.toSet() == bindings.toSet()) {
            "Known pattern bindings must contain the complete declaration-provider result"
        }
        return bindings.map { binding ->
            val owner = checkNotNull(binding.getStrictParentOfType<CjPatternVariable>())
            check(owner.isTopLevel && owner.pattern === binding) { "CJO global bindings must be single-name projections" }
            val ownerSymbol = CfirPatternVariableSymbol(CallableId(callableId.packageName, Name.special("<pattern:${callableId.callableName.asString()}>")))
            val context = StubBasedCfirDeserializationContext.createRootContext(
                session, session.moduleData, callableId, owner, ownerSymbol,
                getDeclarationOriginFor(owner.containingCjFile), containerSource = null,
            )
            val root = context.memberDeserializer.loadPatternVariable(owner, ownerSymbol)
            root.pattern.bindingVariables().single().symbol
        }
    }

    /**
     * 将已编译 enum 的成员构造器投影到包级 callable 查询，同时保留其唯一的 enum-owned CFIR 符号。
     */
    @OptIn(LLModuleSpecificSymbolProviderAccess::class)
    private fun loadEnumConstructorsByCallableId(
        callableId: CallableId,
        foundConstructors: Collection<CjEnumConstructor>?,
    ): List<CfirEnumConstructorSymbol> {
        val constructors = foundConstructors ?: declarationProvider.getTopLevelEnumConstructors(callableId)
        return constructors.map { constructor ->
            val enumDeclaration = requireNotNull(constructor.parentEnum) {
                "Top-level enum constructor ${constructor.name} must have an owning enum"
            }
            val classId = requireNotNull(enumDeclaration.getClassId()) {
                "Top-level enum ${enumDeclaration.name} must have a class id"
            }
            val enumSymbol = getClassLikeSymbolByPsi(classId, enumDeclaration) as? CfirEnumSymbol
                ?: error("Top-level enum $classId must deserialize as a CfirEnumSymbol")
            val cfirConstructor = enumSymbol.cfir.declarations
                .filterIsInstance<CfirEnumConstructor>()
                .singleOrNull { it.realPsi === constructor }
                ?: error("Enum constructor ${constructor.name} must be present in its deserialized enum CFIR")
            cfirConstructor.symbol
        }
    }

    /**
     * 将指定包和名称下的顶层函数与属性符号追加到 [destination]。
     */
    @CfirSymbolProviderInternals
    override fun getTopLevelCallableSymbolsTo(destination: MutableList<CfirCallableSymbol<*>>, packageFqName: FqName, name: Name) {
        val callableId = CallableId(packageFqName, name)
        destination += functionCache.getCallablesWithoutContext(callableId)
        destination += macroCache.getCallablesWithoutContext(callableId)
        destination += propertyCache.getCallablesWithoutContext(callableId)
        destination += patternBindingCache.getCallablesWithoutContext(callableId)
        destination += enumConstructorCache.getCallablesWithoutContext(callableId)
    }

    /**
     * 在名称索引确认可能存在 callable 后，从当前缓存中读取无 PSI 上下文的 callable 符号。
     */
    private fun <C : CfirCallableSymbol<*>, CONTEXT> CfirCache<CallableId, List<C>, CONTEXT?>.getCallablesWithoutContext(
        id: CallableId,
    ): List<C> {
        if (!symbolNamesProvider.mayHaveTopLevelCallable(id.packageName, id.callableName)) return emptyList()
        return getValue(id, null)
    }

    /**
     * 根据已知 [callables] 精确加载顶层 callable 符号并追加到 [destination]。
     */
    @CfirSymbolProviderInternals
    override fun getTopLevelCallableSymbolsTo(
        destination: MutableList<CfirCallableSymbol<*>>,
        callableId: CallableId,
        callables: Collection<CjCallableDeclaration>,
    ) {
        callables.filterIsInstance<CjNamedFunction>().ifNotEmpty {
            destination += functionCache.getValue(callableId, this)
        }

        callables.filterIsInstance<CjMacroDeclaration>().ifNotEmpty {
            destination += macroCache.getValue(callableId, this)
        }

        callables.filterIsInstance<CjProperty>().ifNotEmpty {
            destination += propertyCache.getValue(callableId, this)
        }
        val patternBindings = callables.filterIsInstance<CjPatternVariable>()
            .flatMap { it.pattern.getAllPatternDeclarations() }
            .filterIsInstance<CjNamedPattern>()
            .filter { it.nameAsName == callableId.callableName }
        if (patternBindings.isNotEmpty()) {
            // 单 PSI 查询也先完整加载该名字，不能用一个 leaf 把名字缓存截断。
            destination += patternBindingCache.getCallablesWithoutContext(callableId)
        }
    }

    /**
     * 将指定包和名称下的顶层函数符号追加到 [destination]。
     */
    @CfirSymbolProviderInternals
    override fun getTopLevelFunctionSymbolsTo(destination: MutableList<CfirNamedFunctionSymbol>, packageFqName: FqName, name: Name) {
        destination += functionCache.getCallablesWithoutContext(CallableId(packageFqName, name))
    }

    /**
     * 根据已知 [functions] 精确加载顶层函数符号并追加到 [destination]。
     */
    @CfirSymbolProviderInternals
    override fun getTopLevelFunctionSymbolsTo(
        destination: MutableList<CfirNamedFunctionSymbol>,
        callableId: CallableId,
        functions: Collection<CjNamedFunction>,
    ) {
        destination += functionCache.getValue(callableId, functions)
    }

    /**
     * 将指定包和名称下的顶层属性符号追加到 [destination]。
     */
    @CfirSymbolProviderInternals
    override fun getTopLevelPropertySymbolsTo(destination: MutableList<CfirPropertySymbol>, packageFqName: FqName, name: Name) {
        destination += propertyCache.getCallablesWithoutContext(CallableId(packageFqName, name))
    }

    /**
     * 根据已知 [properties] 精确加载顶层属性符号并追加到 [destination]。
     */
    @CfirSymbolProviderInternals
    override fun getTopLevelPropertySymbolsTo(
        destination: MutableList<CfirPropertySymbol>,
        callableId: CallableId,
        properties: Collection<CjProperty>,
    ) {
        destination += propertyCache.getValue(callableId, properties)
    }

    /**
     * 判断当前库包索引中是否存在 [fqName] 包。
     */
    override fun hasPackage(fqName: FqName): Boolean =
        packageProvider.doesPackageExist(fqName)

    /**
     * 按 [classId] 查询库 class-like 符号，优先读取缓存，再按名称索引触发类或 typealias 反序列化。
     */
    override fun getClassLikeSymbolByClassId(classId: ClassId): CfirClassLikeSymbol<*>? {
        getCachedClassLikeSymbol(classId)?.let { return it }

        if (!symbolNamesProvider.mayHaveTopLevelClassifier(classId)) return null

        return getClass(classId) ?: getTypeAlias(classId)
    }

    /**
     * 从类缓存和 typealias 缓存中读取 [classId] 对应的已缓存 class-like 符号。
     */
    private fun getCachedClassLikeSymbol(classId: ClassId): CfirClassLikeSymbol<*>? {
        return classCache.getCachedSymbolByClassId(classId)
            ?: typeAliasCache.getCachedSymbolByClassId(classId)
    }

    /**
     * 按 [classId] 触发普通 class-like 符号反序列化。
     */
    private fun getClass(classId: ClassId): CfirClassLikeSymbol<*>? {
        @OptIn(LLModuleSpecificSymbolProviderAccess::class)
        return classCache.getSymbolByClassId(classId, context = null)
    }

    /**
     * 按 [classId] 触发 typealias 符号反序列化。
     */
    private fun getTypeAlias(classId: ClassId): CfirTypeAliasSymbol? {
        @OptIn(LLModuleSpecificSymbolProviderAccess::class)
        return typeAliasCache.getSymbolByClassId(classId, context = null)
    }

    /**
     * 根据已知 [classLikeDeclaration] 精确查询或反序列化 [classId] 对应的 class-like 符号。
     *
     * 已知精确声明时必须按 PSI 键查询：同一个 [ClassId] 可能对应多处声明（重声明、
     * 源码/宏展开双视图），而 ClassId 键只保证「任意命中」，用它当命中会返回**另一处**
     * 声明对应的符号。精度要求必须体现在 key 上，不能只体现在 context 上。
     */
    @LLModuleSpecificSymbolProviderAccess
    override fun getClassLikeSymbolByClassId(classId: ClassId, classLikeDeclaration: CjClassLikeDeclaration): CfirClassLikeSymbol<*>? {
        val cache = if (classLikeDeclaration is CjTypeStatement) classCache else typeAliasCache

        return tolerateMissingCachedSymbol(classId) {
            cache.getSymbolByPsi(classId, classLikeDeclaration, createClassLikeDeserializationContext(classId, classLikeDeclaration))
        }
    }

    /**
     * 根据 [declaration] PSI 精确查询或反序列化 [classId] 对应的 class-like 符号。
     */
    @LLModuleSpecificSymbolProviderAccess
    override fun getClassLikeSymbolByPsi(classId: ClassId, declaration: PsiElement): CfirClassLikeSymbol<*>? {
        if (declaration !is CjClassLikeDeclaration) return null

        val cache = if (declaration is CjTypeStatement) classCache else typeAliasCache
        cache.getCachedSymbolByPsi(classId, declaration)?.let { return it }

        return tolerateMissingCachedSymbol(classId) {
            cache.getSymbolByPsi(classId, declaration, createClassLikeDeserializationContext(classId, declaration))
        }
    }

    /**
     * 为已知 class-like PSI 声明创建 stub 反序列化上下文。
     */
    private fun createClassLikeDeserializationContext(
        classId: ClassId,
        classLikeDeclaration: CjClassLikeDeclaration,
    ): StubBasedCfirDeserializationContext {
        val annotationDeserializer = StubBasedAnnotationDeserializer(session)
        val classOrigin = getDeclarationOriginFor(classLikeDeclaration.containingCjFile)
        return StubBasedCfirDeserializationContext(
            moduleData,
            classId.packageFqName,
            classId.relativeClassName,
            StubBasedCfirTypeDeserializer(
                moduleData,
                annotationDeserializer,
                parent = null,
                containingSymbol = null,
                owner = null,
                classOrigin
            ),
            annotationDeserializer,
            containerSource = null,
            outerClassSymbol = null,
            outerTypeParameters = emptyList<CfirTypeParameterSymbol>(),
            classOrigin,
            classLikeDeclaration,
        )
    }

    /**
     * 按已知 [callableDeclaration] 查找单个顶层 callable 符号。
     *
     * 该入口用于调用方已经拥有 PSI 声明、但仍需要从当前缓存中找到真实反序列化符号的场景。缓存填充仍基于名字索引，
     * 最后再通过 PSI 精确匹配目标声明。
     */
    fun getTopLevelCallableSymbol(
        packageFqName: FqName,
        shortName: Name,
        callableDeclaration: CjCallableDeclaration,
    ): CfirCallableSymbol<*>? {
        //possible overloads spoils here
        //we can't use only this callable instead of index access to fill the cache
        //names check is redundant though as we already have existing callable in scope
        val callableId = CallableId(packageFqName, shortName)
        val callableSymbols = when (callableDeclaration) {
            is CjNamedFunction -> functionCache.getValue(callableId)
            is CjProperty -> propertyCache.getValue(callableId)
            is CjPatternVariable -> patternBindingCache.getValue(callableId)
            else -> null
        }

        val declarationPsi = if (callableDeclaration is CjPatternVariable) callableDeclaration.pattern else callableDeclaration
        return callableSymbols?.singleOrNull { it.cfir.realPsi === declarationPsi }
    }

    /**
     * 当前提供器已经缓存的 CFIR 声明列表。
     *
     * 该属性仅供低阶分析统计使用，不参与符号解析语义。
     */
    @OptIn(CfirCacheInternals::class)
    @LLStatisticsOnlyApi
    internal val cachedDeclarations: List<CfirDeclaration>
        get() = buildList {
            typeAliasCache.cachedValues.forEach { addIfNotNull(it?.cfir) }
            classCache.cachedValues.forEach { addIfNotNull(it?.cfir) }
            functionCache.cachedValues.forEach { functions ->
                functions.forEach { add(it.cfir) }
            }
            propertyCache.cachedValues.forEach { properties ->
                properties.forEach { add(it.cfir) }
            }
            patternBindingCache.cachedValues.forEach { bindings ->
                bindings.forEach { binding ->
                    add(binding.cfir)
                    (binding.cfir.patternTreeOwner as? CfirDeclaration)?.let(::add)
                }
            }
        }

    /**
     * stub 库符号反序列化的静态辅助入口集合。
     */
    companion object {
        /**
         * 从 [property] 的已编译 stub 加载顶层属性符号。
         */
        fun loadProperty(
            property: CjProperty,
            callableId: CallableId,
            propertyOrigin: CfirDeclarationOrigin,
            deserializedContainerSourceProvider: DeserializedContainerSourceProvider,
            session: CfirSession,
        ): CfirPropertySymbol {
            val propertyStub: CangJiePropertyStubImpl = property.compiledStub
            val containerSource = deserializedContainerSourceProvider.getFacadeContainerSource(
                file = property.containingCjFile,
                stubOrigin = propertyStub.origin,
                declarationOrigin = propertyOrigin,
            )

            val symbol = CfirPropertySymbol(callableId)
            val rootContext = StubBasedCfirDeserializationContext.createRootContext(
                session = session,
                moduleData = session.moduleData,
                callableId = callableId,
                parameterListOwner = property,
                symbol = symbol,
                initialOrigin = propertyOrigin,
                containerSource = containerSource,
            )

            return rootContext.memberDeserializer.loadProperty(
                property = property,
                classSymbol = null,
                existingSymbol = symbol,
            ).symbol
        }

        /**
         * 从 [function] 的已编译 stub 加载顶层函数符号。
         */
        fun loadFunction(
            function: CjNamedFunction,
            callableId: CallableId,
            functionOrigin: CfirDeclarationOrigin,
            deserializedContainerSourceProvider: DeserializedContainerSourceProvider,
            session: CfirSession,
        ): CfirNamedFunctionSymbol {
            val functionStub: CangJieNamedFunctionStubImpl = function.compiledStub
            val containerSource = deserializedContainerSourceProvider.getFacadeContainerSource(
                file = function.containingCjFile,
                stubOrigin = functionStub.origin,
                declarationOrigin = functionOrigin,
            )

            val symbol = CfirNamedFunctionSymbol(callableId)
            val rootContext = StubBasedCfirDeserializationContext.createRootContext(
                session = session,
                moduleData = session.moduleData,
                callableId = callableId,
                parameterListOwner = function,
                symbol = symbol,
                initialOrigin = functionOrigin,
                containerSource = containerSource,
            )

            return rootContext.memberDeserializer.loadFunction(
                function = function,
                classSymbol = null,
                session = session,
                existingSymbol = symbol,
            ).symbol
        }
    }

    /**
     * 根据 PSI 声明形态创建对应类型的 class-like 符号。
     */
    private fun createClassLikeSymbol(classId: ClassId, declaration: CjTypeStatement): CfirClassLikeSymbol<*> {
        return when {
            declaration.isInterface() -> CfirInterfaceSymbol(classId)
            declaration.isStruct() -> CfirStructSymbol(classId)
            declaration.isEnum() -> CfirEnumSymbol(classId)
            else -> CfirClassSymbol(classId)
        }
    }
}


