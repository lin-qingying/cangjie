@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

/*
 * Copyright 2010-2024 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.cangnova.cangjie.analysis.low.level.api.cfir.sessions

import com.intellij.openapi.project.Project
import com.intellij.psi.search.GlobalSearchScope
import org.cangnova.cangjie.AnalysisFlags
import org.cangnova.cangjie.LanguageFeature
import org.cangnova.cangjie.LanguageVersionSettings
import org.cangnova.cangjie.analysis.api.platform.CaCachedService
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders.factories.LLBinaryOriginLibrarySymbolProviderFactory
import org.cangnova.cangjie.analysis.api.platform.CaPlatformSettings
import org.cangnova.cangjie.analysis.api.platform.CaDeserializedDeclarationsOrigin
import org.cangnova.cangjie.analysis.api.platform.declarations.*
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CaDanglingFileModuleImpl
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CaResolutionScopeProvider
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CangJieProjectStructureProvider
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CangJieAnchorModuleProvider
import org.cangnova.cangjie.analysis.api.platform.utils.mergeInto
import org.cangnova.cangjie.analysis.api.projectStructure.*
import org.cangnova.cangjie.analysis.api.util.withCaModuleEntry
import org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirGlobalResolveComponents
import org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirLazyDeclarationResolver
import org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirModuleResolveComponents
import org.cangnova.cangjie.analysis.low.level.api.cfir.projectStructure.*
import org.cangnova.cangjie.analysis.low.level.api.cfir.providers.LLCfirIdeRegisteredPluginAnnotations
import org.cangnova.cangjie.analysis.low.level.api.cfir.providers.LLCfirLibrarySessionProvider
import org.cangnova.cangjie.analysis.low.level.api.cfir.providers.LLCfirProvider
import org.cangnova.cangjie.analysis.low.level.api.cfir.providers.LLCfirSessionExtendProvider
import org.cangnova.cangjie.analysis.low.level.api.cfir.providers.LLCfirDanglingFileDependenciesExtendProvider
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders.LLExtendPsiMaterializer
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders.LLPsiBackedExtendProvider
import org.cangnova.cangjie.analysis.low.level.api.cfir.providers.LLNameConflictsTracker
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders.*
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders.combined.LLCombinedCangJieSymbolProvider
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders.combined.LLCombinedPackageDelegationSymbolProvider
import org.cangnova.cangjie.analysis.low.level.api.cfir.transformers.LLCfirCjmpFamilyAggregate
import org.cangnova.cangjie.cfir.ScopeSession

import org.cangnova.cangjie.cfir.CfirNameConflictsTracker
import org.cangnova.cangjie.cfir.PrivateSessionConstructor
import org.cangnova.cangjie.cfir.SessionConfiguration
import org.cangnova.cangjie.cfir.diagnostics.CjRegisteredDiagnosticFactoriesStorage
import org.cangnova.cangjie.cfir.common.moduleData
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.deserialization.LibraryPathFilter
import org.cangnova.cangjie.cfir.deserialization.ModuleDataProvider
import org.cangnova.cangjie.cfir.deserialization.MultipleModuleDataProvider
import org.cangnova.cangjie.cfir.extensions.*
import org.cangnova.cangjie.cfir.resolve.CfirDiagnosticCollector
import org.cangnova.cangjie.cfir.resolve.providers.*
import org.cangnova.cangjie.cfir.scopes.CfirCangJieScopeProvider
import org.cangnova.cangjie.cfir.serialization.provider.CfirExtendProviderComposer
import org.cangnova.cangjie.cfir.session.*
import org.cangnova.cangjie.config.CjmpCommonPartInput
import org.cangnova.cangjie.config.CjmpCommonPartInputs
import org.cangnova.cangjie.cfir.session.extendProviderOrNull
import org.cangnova.cangjie.cfir.session.ownExtendProvider
import org.cangnova.cangjie.cfir.session.OWN_EXTEND_PROVIDER_QUALIFIED_KEY
import org.cangnova.cangjie.cfir.symbols.CfirDummyCompilerLazyDeclarationResolver
import org.cangnova.cangjie.cfir.symbols.CfirLazyDeclarationResolver
import org.cangnova.cangjie.psi.CjCodeFragment
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.platform.isMultiPlatform
import java.io.File
import org.cangnova.cangjie.utils.exceptions.errorWithAttachment
import org.cangnova.cangjie.utils.exceptions.requireWithAttachment
import org.cangnova.cangjie.utils.exceptions.withPsiEntry

/**
 * 低阶 CFIR session 工厂基类。
 *
 * 该工厂集中封装源码模块、可解析库模块、二进制库模块、dangling file 模块和非内容根模块的 session 创建流程，
 * 子类只负责提供平台相关的 symbol provider 与具体 session 入口。
 *
 * @param project 当前工厂所属工程。
 */
@OptIn(PrivateSessionConstructor::class, SessionConfiguration::class)
internal abstract class LLCfirAbstractSessionFactory(protected val project: Project) {

    @CaCachedService
    /**
     * 工程级全局解析组件，包含 lock provider 等跨 session 共享设施。
     */
    private val globalResolveComponents: LLCfirGlobalResolveComponents by lazy(LazyThreadSafetyMode.PUBLICATION) {
        LLCfirGlobalResolveComponents.getInstance(project)
    }

    @CaCachedService
    /**
     * resolution scope 提供器，用于把 analysis module 映射到对应搜索范围。
     */
    private val resolutionScopeProvider: CaResolutionScopeProvider by lazy(LazyThreadSafetyMode.PUBLICATION) {
        CaResolutionScopeProvider.getInstance(project)
    }

    @CaCachedService
    /**
     * 项目结构提供器，用于读取模块依赖、语言版本设置和库语言设置。
     */
    private val projectStructureProvider: CangJieProjectStructureProvider by lazy(LazyThreadSafetyMode.PUBLICATION) {
        CangJieProjectStructureProvider.getInstance(project)
    }

    /**
     * 创建源码模块的可解析 low-level CFIR session。
     */
    abstract fun createSourcesSession(module: CaSourceModule): LLCfirSourcesSession

    /**
     * 创建库或库源码模块的可解析 low-level CFIR session。
     */
    abstract fun createResolvableLibrarySession(module: CaModule): LLCfirLibraryOrLibrarySourceResolvableModuleSession

    /**
     * Creates a binary [LLCfirLibrarySession] for a [CaLibraryModule] or [CaLibraryFallbackDependenciesModule].
     *
     * Both regular libraries and library fallback dependencies can be treated from the same point of view of a binary session. Hence, it
     * doesn't make practical sense to have separate session creation machinery for [CaLibraryFallbackDependenciesModule].
     */
    abstract fun createBinaryLibrarySession(module: CaModule): LLCfirLibrarySession

    /**
     * 为给定 [scope] 创建当前工程库符号 provider。
     */
    abstract fun createProjectLibraryProvidersForScope(
        session: LLCfirSession,
        scope: GlobalSearchScope,
    ): List<CfirSymbolProvider>

    /**
     * 为 not-under-content-root session 注册平台公共组件。
     *
     * 该 session 由本类直接构造，不经过各平台的 `createSourcesSession` /
     * `createResolvableLibrarySession` 模板，因此平台侧的公共组件（例如默认导入 provider）
     * 必须通过这个钩子补进来，否则会与其它 session 的能力集不一致。
     */
    protected open fun LLCfirSession.registerNotUnderContentRootComponents() = Unit

    /**
     * 创建不在内容根内的源码文件模块 session。
     *
     * 该 session 仍按源码模块注册 resolver、provider 和扩展索引，但依赖集合来自模块本身的项目结构信息。
     */
    fun createNotUnderContentRootResolvableSession(module: CaNotUnderContentRootModule): LLCfirNotUnderContentRootResolvableModuleSession {
        val builtinsSession =
            LLCfirBuiltinsSessionFactory.getInstance(project).getBuiltinsSession(module.targetPlatform)
        val languageVersionSettings = projectStructureProvider.globalLanguageVersionSettings
        val scopeProvider = CfirCangJieScopeProvider()
        val components = LLCfirModuleResolveComponents(module, globalResolveComponents, scopeProvider)

        val session = LLCfirNotUnderContentRootResolvableModuleSession(module, components, builtinsSession.builtinTypes)
        components.session = session

        val moduleData = createModuleData(session)
        val resolutionScope = resolutionScopeProvider.getResolutionScope(module)

        return session.apply {
            registerModuleData(moduleData)
            register(CfirCangJieScopeProvider::class, scopeProvider)

            registerAllCommonComponents(languageVersionSettings, module, resolutionScope)
            registerSourceLikeComponents()

            registerCommonComponentsAfterExtensionsAreConfigured()

            // 该 session 不走 `createSourcesSession` / `createResolvableLibrarySession` 的模板，
            // 平台侧补充注册必须从这里进入；否则它的能力集会与其它 session 不一致。
            registerNotUnderContentRootComponents()

            val provider = LLCfirProvider(
                this,
                components,
            ) { scope ->
                project.createDeclarationProvider(scope, module)
            }

            register(CfirProvider::class, provider)
            register(CfirLazyDeclarationResolver::class, LLCfirLazyDeclarationResolver())
            register(CfirCjmpFamilyAggregate::class, LLCfirCjmpFamilyAggregate(this))

            val dependencyProvider = LLDependenciesSymbolProvider(this) {
                buildList {
                    addMerged(session, computeDependencySymbolProviders(module))
                    // `--no-prelude` 只关闭隐式默认导入，标准库符号仍须供显式 import 解析。
                    add(builtinsSession.symbolProvider)
                }
            }

            /*
             * own 源码 extend 索引 + builtins/依赖会话的 extend provider 组合。
             * 依赖侧的 `.cjo` extend 由各 session 自己的 provider 提供：
             * STUBS 下是反序列化来源，BINARIES 下是 composite/反序列化 provider。
             */
            registerLLCfirExtendProviderFromSessions(module, builtinsSession)

            register(
                CfirSymbolProvider::class,
                LLModuleWithDependenciesSymbolProvider(
                    this,
                    providers = listOf(
                        provider.symbolProvider,
                    ),
                    dependencyProvider,
                )
            )

            register(CfirPredicateBasedProvider::class, CfirEmptyPredicateBasedProvider)
            register(DEPENDENCIES_SYMBOL_PROVIDER_QUALIFIED_KEY, dependencyProvider)
            register(CfirRegisteredPluginAnnotations::class, CfirRegisteredPluginAnnotations.Empty)

            LLCfirSessionConfigurator.configure(this)
        }
    }

    /**
     * 源码 session 创建完成后传给额外配置回调的上下文。
     */
    protected class SourceSessionCreationContext(
        /**
         * 源码模块内容搜索范围。
         */
        val contentScope: GlobalSearchScope,

        /**
         * 当前源码 session 的主 CFIR provider。
         */
        val cfirProvider: LLCfirProvider,

        /**
         * 当前源码 session 的依赖 symbol provider。
         */
        val dependencyProvider: LLDependenciesSymbolProvider,
    )

    /**
     * 创建并配置源码模块 session 的模板方法。
     *
     * 方法负责注册通用组件、源码 provider、lazy resolver、extend provider、插件服务和依赖 provider；
     * [additionalSessionConfiguration] 可在完整注册后追加平台相关配置。
     */
    protected fun doCreateSourcesSession(
        module: CaSourceModule,
        scopeProvider: CfirCangJieScopeProvider = CfirCangJieScopeProvider(),
        additionalSessionConfiguration: LLCfirSourcesSession.(context: SourceSessionCreationContext) -> Unit,
    ): LLCfirSourcesSession {
        val builtinsSession =
            LLCfirBuiltinsSessionFactory.getInstance(project).getBuiltinsSession(module.targetPlatform)
        val languageVersionSettings = wrapLanguageVersionSettings(module.languageVersionSettings)

        val components = LLCfirModuleResolveComponents(module, globalResolveComponents, scopeProvider)

        val session = LLCfirSourcesSession(module, components, builtinsSession.builtinTypes) {
            computeDependencySessions(module)
        }

        components.session = session

        val moduleData = createModuleData(session)
        val resolutionScope = resolutionScopeProvider.getResolutionScope(module)

        return session.apply {
            registerModuleData(moduleData)
            register(CfirCangJieScopeProvider::class, scopeProvider)

            registerAllCommonComponents(languageVersionSettings, module, resolutionScope)
            registerSourceLikeComponents()

            val cfirProvider = LLCfirProvider(
                this,
                components,
            ) { scope ->
                project.createDeclarationProvider(scope, module)
            }

            register(CfirProvider::class, cfirProvider)
            registerCjmpSourceModuleGraph(module, moduleData)
            register(CfirLazyDeclarationResolver::class, LLCfirLazyDeclarationResolver())
            register(CfirCjmpFamilyAggregate::class, LLCfirCjmpFamilyAggregate(this))

            registerCompilerPluginServices(project, resolutionScope)
            registerCompilerPluginExtensions(project, module)
            registerCommonComponentsAfterExtensionsAreConfigured()

            val dependencyProvider = LLDependenciesSymbolProvider(this) {
                buildList {
                    addMerged(session, computeDependencySymbolProviders(session.dependencies))
                    // `--no-prelude` 只关闭隐式默认导入，标准库符号仍须供显式 import 解析。
                    add(builtinsSession.symbolProvider)
                }
            }

            /*
             * own 源码 extend 索引 + builtins/依赖会话的 extend provider 组合。
             * 依赖侧的 `.cjo` extend 由各 session 自己的 provider 提供：
             * STUBS 下是反序列化来源，BINARIES 下是 composite/反序列化 provider。
             */
            registerLLCfirExtendProviderFromSessions(module, builtinsSession)

            register(DEPENDENCIES_SYMBOL_PROVIDER_QUALIFIED_KEY, dependencyProvider)

            LLCfirSessionConfigurator.configure(this)

            val context = SourceSessionCreationContext(
                module.contentScope,
                cfirProvider,
                dependencyProvider,
            )

            additionalSessionConfiguration(context)
        }
    }

    /**
     * 可解析库 session 创建完成后传给额外配置回调的上下文。
     */
    protected class LibrarySessionCreationContext(
        /**
         * 库二进制内容搜索范围。
         */
        val contentScope: GlobalSearchScope,

        /**
         * 当前可解析库 session 的主 CFIR provider。
         */
        val cfirProvider: LLCfirProvider,

        /**
         * 当前可解析库 session 的依赖 symbol provider。
         */
        val dependencyProvider: LLDependenciesSymbolProvider,
    )

    /**
     * 创建库或库源码模块的可解析 session。
     *
     * 库源码模块使用其二进制库模块的内容范围；库 session 本身仍允许 lazy resolve，以支持源码附加和库源码分析。
     */
    protected fun doCreateResolvableLibrarySession(
        module: CaModule,
        additionalSessionConfiguration: LLCfirLibraryOrLibrarySourceResolvableModuleSession.(context: LibrarySessionCreationContext) -> Unit,
    ): LLCfirLibraryOrLibrarySourceResolvableModuleSession {
        val binaryModule = when (module) {
            is CaLibraryModule, is CaBuiltinsModule -> module
            is CaLibrarySourceModule -> module.binaryLibraryModule
            else -> errorWithAttachment("Unexpected module ${module::class.simpleName}") {
                withCaModuleEntry("module", module)
            }
        }

        val builtinsSession =
            LLCfirBuiltinsSessionFactory.getInstance(project).getBuiltinsSession(module.targetPlatform)
        val languageVersionSettings = projectStructureProvider.libraryLanguageVersionSettings

        val scopeProvider = CfirCangJieScopeProvider()
        val components = LLCfirModuleResolveComponents(module, globalResolveComponents, scopeProvider)

        val session =
            LLCfirLibraryOrLibrarySourceResolvableModuleSession(module, components, builtinsSession.builtinTypes)
        components.session = session

        val moduleData = createModuleData(session)
        val binaryContentScope = binaryModule.contentScope

        return session.apply {
            registerModuleData(moduleData)
            register(CfirCangJieScopeProvider::class, scopeProvider)

            registerAllCommonComponents(languageVersionSettings, module, binaryContentScope)
            registerCommonComponentsAfterExtensionsAreConfigured()

            val cfirProvider = LLCfirProvider(
                this,
                components,
            ) { scope ->
                project.createDeclarationProvider(scope, module)
            }

            register(CfirProvider::class, cfirProvider)

            register(CfirLazyDeclarationResolver::class, LLCfirLazyDeclarationResolver())
            register(CfirCjmpFamilyAggregate::class, LLCfirCjmpFamilyAggregate(this))

            // We need CfirRegisteredPluginAnnotations during extensions' registration process
            val annotationsResolver = project.createAnnotationResolver(binaryContentScope)
            register(
                CfirRegisteredPluginAnnotations::class,
                LLCfirIdeRegisteredPluginAnnotations(this, annotationsResolver)
            )
            register(CfirPredicateBasedProvider::class, CfirEmptyPredicateBasedProvider)

            val dependencyProvider = LLDependenciesSymbolProvider(this) {
                buildList {
                    if (module !is CaBuiltinsModule) {
                        // Builtins session 不能依赖自身；其它库仍需标准库符号解析其显式引用。
                        add(builtinsSession.symbolProvider)
                    }

                    // The library (source) module will usually have a `CaLibraryFallbackDependenciesModule`, which will be added here, but
                    // this also works when the library (source) module has precise dependencies.
                    addMerged(session, computeDependencySymbolProviders(binaryModule))

                    if (binaryModule is CaLibraryModule) {
                        CangJieAnchorModuleProvider.getInstance(project)?.getAnchorModule(binaryModule)
                            ?.let { anchorModule ->
                                val anchorModuleSession =
                                    LLCfirSessionCache.getInstance(project).getSession(anchorModule)
                                val anchorModuleSymbolProvider =
                                    anchorModuleSession.symbolProvider as LLModuleWithDependenciesSymbolProvider

                                addAll(anchorModuleSymbolProvider.providers)
                                addAll(anchorModuleSymbolProvider.dependencyProvider.providers)
                            }
                    }
                }
            }

            /*
             * own 源码 extend 索引 + builtins/依赖会话的 extend provider 组合。
             * 依赖侧的 `.cjo` extend 由各 session 自己的 provider 提供：
             * STUBS 下是反序列化来源，BINARIES 下是 composite/反序列化 provider。
             */
            registerLLCfirExtendProviderFromSessions(module, builtinsSession)

            register(DEPENDENCIES_SYMBOL_PROVIDER_QUALIFIED_KEY, dependencyProvider)

            val context = LibrarySessionCreationContext(binaryContentScope, cfirProvider, dependencyProvider)
            additionalSessionConfiguration(context)

            LLCfirSessionConfigurator.configure(this)
        }
    }

    /**
     * 二进制库 session 额外配置回调的上下文。
     */
    protected class BinaryLibrarySessionCreationContext

    /**
     * 创建二进制库或 fallback dependency 模块的 session。
     *
     * 二进制库 session 不做源码 lazy resolve，符号来自库 provider，并且除 builtins 外不直接持有模块依赖。
     */
    protected fun doCreateBinaryLibrarySession(
        module: CaModule,
        additionalSessionConfiguration: LLCfirLibrarySession.(context: BinaryLibrarySessionCreationContext) -> Unit,
    ): LLCfirLibrarySession {
        require(module is CaLibraryModule || module is CaLibraryFallbackDependenciesModule) {
            "A binary library session can only be created for a `${CaLibraryModule::class.simpleName}` or a " +
                    "`${CaLibraryFallbackDependenciesModule::class.simpleName}`. Instead got: `${module::class.simpleName}`."
        }

        val builtinsSession =
            LLCfirBuiltinsSessionFactory.getInstance(project).getBuiltinsSession(module.targetPlatform)

        val session = LLCfirLibrarySession(module, builtinsSession.builtinTypes)

        val moduleData = createModuleData(session)
        val contentScope = module.contentScope

        return session.apply {
            val languageVersionSettings = projectStructureProvider.libraryLanguageVersionSettings
            registerModuleData(moduleData)
            registerIdeComponents(project, languageVersionSettings)
            register(CfirLazyDeclarationResolver::class, CfirDummyCompilerLazyDeclarationResolver)
            registerCommonComponents(languageVersionSettings)
            registerCommonComponentsAfterExtensionsAreConfigured()
            /*
             * 二进制库 session 虽然不做源码 lazy resolve，但库反序列化声明的
             * moduleData 指向本 session，checkers 与诊断收集同样会经声明所属
             * session 触达分析基础组件（TypeComponents、typeResolver 等）。
             * 缺失时与 builtins session 同样炸 `No '<component>' in array owner`。
             * 不注册阶段 Processor 与 InferenceComponents：本 session 不跑 resolve 流水线。
             */
            registerAnalysisBaseComponents(
                diagnosticReporterOrNull ?: CfirDiagnosticCollector().also(::registerDiagnosticReporter),
            )

            val kotlinScopeProvider = CfirCangJieScopeProvider()

            register(CfirCangJieScopeProvider::class, kotlinScopeProvider)

            val symbolProvider = LLModuleWithDependenciesSymbolProvider(
                this,
                providers = createProjectLibraryProvidersForScope(this, contentScope),
                LLDependenciesSymbolProvider(this) {
                    // A binary library session should not have any dependencies (apart from fallback builtins), as library module
                    // dependencies only apply to *resolvable* sessions, including fallback dependencies.
                    // `--no-prelude` 不移除标准库符号；它只会关闭默认导入 provider。
                    listOf(builtinsSession.symbolProvider)
                },
            )

            register(CfirProvider::class, LLCfirLibrarySessionProvider(symbolProvider))
            register(CfirSymbolProvider::class, symbolProvider)

            /*
             * P2-5：二进制库 session 的声明 moduleData 指向本 session；extend provider 必须挂在
             * 这里，否则库 extend 成员（`Array.isEmpty`、库内 `extend X <: Y`）的
             * `getContainingExtend/getDeclarationPackage` 恒为 null。
             */
            val binaryExtendProvider =
                org.cangnova.cangjie.cfir.serialization.provider.CfirExtendProviderComposer.lazyFromSymbolProviders {
                    val origin = CaPlatformSettings.getInstance(project).deserializedDeclarationsOrigin
                    if (origin == CaDeserializedDeclarationsOrigin.STUBS) {
                        listOf(LLBinaryOriginLibrarySymbolProviderFactory.createLibraryExtendProvider(session))
                    } else {
                        // `LLModuleWithDependenciesSymbolProvider` 不是反序列化 provider，
                        // `flattenDeserializedProviders` 会过滤掉它；必须传它组合的底层 provider 列表。
                        symbolProvider.providers
                    }
                }
            val extendProvider = if (CaPlatformSettings.getInstance(project).deserializedDeclarationsOrigin ==
                CaDeserializedDeclarationsOrigin.STUBS
            ) {
                val materializer = LLExtendPsiMaterializer(project) { extend ->
                    binaryExtendProvider.getPackageFqName(extend)
                }
                LLPsiBackedExtendProvider(binaryExtendProvider, project) { extend ->
                    if (extend.source != null) {
                        extend
                    } else {
                        materializer.materialize(extend) ?: extend
                    }
                }
            } else {
                binaryExtendProvider
            }
            register(org.cangnova.cangjie.cfir.resolve.providers.CfirExtendProvider::class, extendProvider)

            val context = BinaryLibrarySessionCreationContext()
            additionalSessionConfiguration(context)
            LLCfirSessionConfigurator.configure(this)
        }
    }

    /**
     * 创建 dangling file session。
     *
     * [contextSession] 提供上下文模块的可见依赖和语言设置基础。
     */
    abstract fun createDanglingFileSession(module: CaDanglingFileModule, contextSession: LLCfirSession): LLCfirSession

    /**
     * 创建 dangling file session 的模板方法。
     *
     * dangling session 以临时文件集合为源码来源，同时根据 context module 复用或过滤上下文依赖 provider。
     */
    protected fun doCreateDanglingFileSession(
        module: CaDanglingFileModule,
        contextSession: LLCfirSession,
        additionalSessionConfiguration: LLCfirDanglingFileSession.(DanglingFileSessionCreationContext) -> Unit,
    ): LLCfirSession {
        val builtinsSession =
            LLCfirBuiltinsSessionFactory.getInstance(project).getBuiltinsSession(module.targetPlatform)
        val languageVersionSettings = wrapLanguageVersionSettings(contextSession.languageVersionSettings)
        val scopeProvider = CfirCangJieScopeProvider()

        val components = LLCfirModuleResolveComponents(module, globalResolveComponents, scopeProvider)

        val session = LLCfirDanglingFileSession(module, components, builtinsSession.builtinTypes)
        components.session = session

        val moduleData = createModuleData(session)
        val resolutionScope = resolutionScopeProvider.getResolutionScope(module)

        return session.apply {
            registerModuleData(moduleData)
            register(CfirCangJieScopeProvider::class, scopeProvider)

            registerAllCommonComponents(languageVersionSettings, module, resolutionScope)
            // dangling 只继承编译语境，自己的模块、provider、cache 与源代次仍保持独立。
            register(CfirCjmpSettingsComponent::class, contextSession.cjmpSettings)
            registerSourceLikeComponents()

            val cfirProvider = LLCfirProvider(
                this,
                components,
                disregardSelfDeclarations = module.resolutionMode == CaDanglingFileResolutionMode.IGNORE_SELF,
                declarationProviderFactory = { scope -> createScopedDeclarationProviderForFiles(scope, module.files) }
            )

            register(CfirProvider::class, cfirProvider)
            register(CfirLazyDeclarationResolver::class, LLCfirLazyDeclarationResolver())
            register(CfirCjmpFamilyAggregate::class, LLCfirCjmpFamilyAggregate(this))

            register(CfirRegisteredPluginAnnotations::class, CfirRegisteredPluginAnnotationsImpl(session))
            register(CfirPredicateBasedProvider::class, CfirEmptyPredicateBasedProvider)

            val contextModule = module.contextModule
            when (contextModule) {
                is CaSourceModule -> {
                    registerCompilerPluginServices(project, resolutionScope)
                    registerCompilerPluginExtensions(project, contextModule)
                }
            }

            registerCommonComponentsAfterExtensionsAreConfigured()

            val dependencyProvider = LLDependenciesSymbolProvider(this) {
                buildList {
                    // The default implementation must have no extra dependencies (so we can delegate to the context module dependencies).
                    // For other implementations, we need to at least perform the check.
                    if (module !is CaDanglingFileModuleImpl) {
                        val allDependencies = computeAggregatedModuleDependencies(module)
                        val contextDependencies = computeAggregatedModuleDependencies(contextModule)

                        val hasAllContextDependencies = contextDependencies.all { it in allDependencies }
                        if (hasAllContextDependencies) {
                            // Exclude dependencies of the context module as they are submitted below
                            val ownDependencies = allDependencies - contextDependencies
                            if (ownDependencies.isNotEmpty()) {
                                val dependencySessions =
                                    computeDependencySessionsFromDependencyModules(ownDependencies, module)
                                addMerged(session, computeDependencySymbolProviders(dependencySessions))
                            }
                            // Share symbol providers (and their caches) with the context session
                            addMerged(session, computeDependencySymbolProviders(listOf(contextSession)))
                        } else {
                            // Dependencies are original, so we need a separate set of providers
                            val dependencySessions =
                                computeDependencySessionsFromDependencyModules(allDependencies, module)
                            addMerged(session, computeDependencySymbolProviders(dependencySessions))
                        }
                    } else {
                        addMerged(session, computeDependencySymbolProviders(listOf(contextSession)))
                    }

                    when (contextSession.caModule) {
                        is CaLibraryModule, is CaLibrarySourceModule -> {
                            // Wrap library dependencies into a single classpath-filtering provider
                            // Also see 'LLDanglingFileDependenciesSymbolProvider.filterSymbols()'
                            val contextDependencies = contextSession.dependenciesSymbolProvider
                            add(LLDanglingFileDependenciesSymbolProvider(contextDependencies))
                        }

                        else -> {
                            val contextDependencies = contextSession.dependenciesSymbolProvider
                            add(contextDependencies)
                        }
                    }

                    // `--no-prelude` 只关闭隐式默认导入，标准库符号仍须供显式 import 解析。
                    add(builtinsSession.symbolProvider)
                }
            }

            /*
             * own 源码 extend 索引 + builtins/依赖会话的 extend provider 组合。
             * 依赖侧的 `.cjo` extend 由各 session 自己的 provider 提供：
             * STUBS 下是反序列化来源，BINARIES 下是 composite/反序列化 provider。
             */
            registerLLCfirExtendProviderFromSessions(module, builtinsSession)

            register(DEPENDENCIES_SYMBOL_PROVIDER_QUALIFIED_KEY, dependencyProvider)

            LLCfirSessionConfigurator.configure(this)

            val context = DanglingFileSessionCreationContext(
                moduleData,
                dependencyProvider,
            )

            additionalSessionConfiguration(this, context)
        }
    }

    /**
     * dangling file session 创建完成后传给额外配置回调的上下文。
     */
    protected class DanglingFileSessionCreationContext(
        /**
         * dangling session 绑定的 module data。
         */
        val moduleData: LLCfirModuleData,

        /**
         * dangling session 的依赖 symbol provider。
         */
        val dependencyProvider: LLDependenciesSymbolProvider,
    )

    /**
     * 为 low-level session 包装语言版本设置，确保 DFA warning 特性开启。
     *
     * IDE 分析需要该特性参与诊断与控制流相关逻辑；如果原设置已开启则直接复用。
     */
    private fun wrapLanguageVersionSettings(original: LanguageVersionSettings): LanguageVersionSettings {
        // Kotlin 对位路径始终返回 delegation wrapper：只覆盖 feature 查询，原设置中的
        // language/API、analysis flags 与其它配置仍由同一实例提供。
        return object : LanguageVersionSettings by original {
            override fun getFeatureSupport(feature: LanguageFeature): LanguageFeature.State =
                if (feature == LanguageFeature.EnableDfaWarnings) {
                    LanguageFeature.State.ENABLED
                } else {
                    original.getFeatureSupport(feature)
                }

            override fun supportsFeature(feature: LanguageFeature): Boolean =
                getFeatureSupport(feature) == LanguageFeature.State.ENABLED
        }
    }

    /**
     * 计算 [module] 的依赖模块对应 session 列表。
     */
    private fun computeDependencySessions(module: CaModule): List<LLCfirSession> {
        val dependencyModules = computeAggregatedModuleDependencies(module)
        return computeDependencySessionsFromDependencyModules(dependencyModules, module)
    }

    /**
     * 聚合 [module] 的直接常规依赖、friend 依赖和传递 dependsOn 依赖。
     */
    private fun computeAggregatedModuleDependencies(module: CaModule): Set<CaModule> {
        // Please update KmpModuleSorterTest#buildDependenciesToTest if the logic of collecting dependencies changes
        return buildSet {
            addAll(module.directRegularDependencies)
            addAll(module.directFriendDependencies)

            // The dependency provider needs to have access to all direct and indirect `dependsOn` dependencies, as `dependsOn`
            // dependencies are transitive.
            addAll(module.transitiveDependsOnDependencies)
        }
    }

    /**
     * 将 [dependencyModules] 转换为 [module] 可使用的依赖 session 列表。
     *
     * Builtins 由调用方单独加入；unstable dangling module 不能作为依赖。
     */
    private fun computeDependencySessionsFromDependencyModules(
        dependencyModules: Set<CaModule>,
        module: CaModule
    ): List<LLCfirSession> {
        val sessionCache = LLCfirSessionCache.getInstance(project)

        fun getOrCreateSessionForDependency(dependency: CaModule): LLCfirSession? = when (dependency) {
            is CaBuiltinsModule -> null // Built-ins are already added

            is CaDanglingFileModule -> {
                requireWithAttachment(
                    dependency.isStable,
                    message = { "Unstable dangling modules cannot be used as a dependency" }) {
                    withCaModuleEntry("module", module)
                    withCaModuleEntry("dependency", dependency)
                    dependency.files.forEachIndexed { index, file -> withPsiEntry("dependencyFile$index", file) }
                }
                sessionCache.getDependencySession(dependency)
            }

            is CaLibraryModule, is CaLibraryFallbackDependenciesModule -> sessionCache.getDependencySession(dependency)

            // 纯源码库（无 `.cjo` 产物）的源码孪生：session cache 已支持为它创建
            // resolvable library session（`createResolvableLibrarySession`），
            // 直接复用即可。此前缺这一分支会让"源码依赖"落到 else 抛
            // `Module X cannot depend on Y`，表现为 `import <依赖包>` 解析中断。
            is CaLibrarySourceModule -> sessionCache.getDependencySession(dependency)

            is CaSourceModule -> sessionCache.getDependencySession(dependency)

            else -> {
                errorWithAttachment("Module ${module::class} cannot depend on ${dependency::class}") {
                    withCaModuleEntry("module", module)
                    withCaModuleEntry("dependency", dependency)
                }
            }
        }

        val orderedDependencyModules = dependencyModules.toList()

        return orderedDependencyModules.mapNotNull(::getOrCreateSessionForDependency)
    }

    /**
     * 计算 [module] 的依赖 symbol provider 列表。
     */
    private fun computeDependencySymbolProviders(module: CaModule): List<CfirSymbolProvider> =
        computeDependencySymbolProviders(computeDependencySessions(module))

    /**
     * 从依赖 session 中抽取可合并的底层 symbol provider。
     */
    private fun computeDependencySymbolProviders(dependencySessions: List<LLCfirSession>): List<CfirSymbolProvider> =
        buildList {
            dependencySessions.forEach { session ->
                when (val dependencyProvider = session.symbolProvider) {
                    is LLModuleWithDependenciesSymbolProvider -> dependencyProvider.providers.forEach {
                        it.flattenTo(
                            this
                        )
                    }

                    else -> dependencyProvider.flattenTo(this)
                }
            }
        }

    /**
     * 将当前 provider 展平写入 [destination]。
     *
     * composite provider 会递归展开，以便后续同类 provider 合并。
     */
    private fun CfirSymbolProvider.flattenTo(destination: MutableList<CfirSymbolProvider>) {
        when (this) {
            is CfirCompositeSymbolProvider -> providers.forEach { it.flattenTo(destination) }
            else -> destination.add(this)
        }
    }

    /**
     * 为 [session] 创建并绑定低阶 CFIR module data。
     */
    private fun createModuleData(session: LLCfirSession): LLCfirModuleData {
        return LLCfirModuleData(session)
    }

    /** 将 Analysis API 源码模块的 depends-on 图注册为 CJMP 消费端事实。 */
    private fun LLCfirSession.registerCjmpSourceModuleGraph(
        module: CaSourceModule,
        sourceModuleData: LLCfirModuleData,
    ) {
        val dependsOnModules = module.transitiveDependsOnDependencies
        val commonPartLibraries = dependsOnModules.filterIsInstance<CaLibraryModule>()
            .filter { it.cjmpCommonPartCjoPaths.isNotEmpty() }
        // 模式来自持久模块配置；未指定时按真实 refinement 图推导，不把目标架构等同于编译角色。
        val mode = when (module.cjmpCompilationMode) {
            CaCjmpCompilationMode.NONE -> CfirCjmpMode.NONE
            CaCjmpCompilationMode.COMMON -> CfirCjmpMode.COMMON
            CaCjmpCompilationMode.SPECIFIC -> CfirCjmpMode.SPECIFIC
            null -> when {
                module.directDependsOnDependencies.isNotEmpty() -> CfirCjmpMode.SPECIFIC
                module.targetPlatform.isMultiPlatform() || projectStructureProvider.getImplementingModules(module).isNotEmpty() ->
                    CfirCjmpMode.COMMON
                else -> CfirCjmpMode.NONE
            }
        }
        val commonPartInputs = CjmpCommonPartInputs.from(
            commonPartLibraries.flatMap { library ->
                library.cjmpCommonPartCjoPaths.map { path ->
                    CjmpCommonPartInput(path.toAbsolutePath().normalize().toString(), chirPath = null)
                }
            },
        )
        register(
            CfirCjmpSettingsComponent::class,
            CfirCjmpSettingsComponent(commonPartInputs = commonPartInputs, explicitMode = mode),
        )

        val moduleDataWithFilters = linkedMapOf<CfirModuleData, LibraryPathFilter>()
        val regularDependencies = (module.directRegularDependencies + module.directFriendDependencies)
            .filterNot { it in dependsOnModules }
        val regularDependenciesModuleData = regularDependencies.firstOrNull()
            ?.let(::LLCfirModuleData)
            ?: sourceModuleData

        fun registerPathOwner(dependency: CaModule) {
            val moduleData = LLCfirModuleData(dependency)
            val library = dependency as? CaLibraryModule
            val roots = library?.binaryRoots.orEmpty().mapNotNull { root ->
                root.virtualFile?.let { File(it.path).toPath() }
            }
            val explicitCommonPaths = library?.cjmpCommonPartCjoPaths.orEmpty()
            val filter = when {
                explicitCommonPaths.isNotEmpty() && roots.isNotEmpty() ->
                    LibraryPathFilter.LibraryPathsAndRoots(explicitCommonPaths, roots)
                explicitCommonPaths.isNotEmpty() -> LibraryPathFilter.LibraryList(explicitCommonPaths.toSet())
                roots.isNotEmpty() -> LibraryPathFilter.LibraryRoots(roots)
                else -> LibraryPathFilter.RejectAll
            }
            moduleDataWithFilters[moduleData] = filter
        }

        // 显式 common CJO 的拥有者先登记，使其精确路径优先于可能重叠的常规依赖根。
        val pathOwners = buildList {
            addAll(commonPartLibraries)
            addAll(dependsOnModules.filterNot { it in commonPartLibraries })
            addAll(regularDependencies)
        }.distinct()
        pathOwners.forEach(::registerPathOwner)
        if (regularDependenciesModuleData !in moduleDataWithFilters) {
            moduleDataWithFilters[regularDependenciesModuleData] = LibraryPathFilter.RejectAll
        }
        val dependsOnModuleData = dependsOnModules.map(::LLCfirModuleData)
        register(
            ModuleDataProvider::class,
            MultipleModuleDataProvider(
                moduleDataWithFilters = moduleDataWithFilters,
                regularDependenciesModuleData = regularDependenciesModuleData,
                dependsOnDependenciesModuleData = dependsOnModuleData,
            ),
        )
    }

    /**
     * 注册所有 session 类型共享的 IDE 与 CFIR 公共组件。
     */
    private fun LLCfirSession.registerAllCommonComponents(
        languageVersionSettings: LanguageVersionSettings,
        module: CaModule,
        annotationSearchScope: GlobalSearchScope,
    ) {
        registerIdeComponents(project, languageVersionSettings)
        registerCommonComponents(languageVersionSettings)
        register(
            CfirPreludeSettingsComponent::class, CfirPreludeSettingsComponent(
                languageVersionSettings.getFlag(
                    AnalysisFlags.noPrelude
                )
            )
        )
        registerResolveComponents(CjRegisteredDiagnosticFactoriesStorage())
    }

    /**
     * 注册源码类 session 需要的额外组件。
     */
    private fun LLCfirSession.registerSourceLikeComponents() {
        register(CfirNameConflictsTracker::class, LLNameConflictsTracker(this))
    }


    /**
     * 注册源码/库/dangling session 的 extend provider。
     *
     * 与主编译器同构：own 源码 extend 索引 + builtins 与依赖会话的 `extendProviderOrNull` 组合；
     * 依赖会话的 extend provider 由各自工厂注册（builtins、binary library、resolvable library）。
     * 循环模块依赖由 [CfirExtendProviderComposer] 的重入防护终止
     * （见 `CfirExtendProviderComposerCycleTest`）。依赖会话自身若已被 builtins 根完全覆盖
     * （`isCoveredByBuiltins`），组合时跳过，避免同一批 `.cjo` 产生两份 extend。
     *
     * 历史备注：早期实现按 symbol provider 扁平装配；该路径无法让
     * `moduleData.session.extendProviderOrNull` 对库 extend 成员可查，故已移除。
     */
    private fun LLCfirResolvableModuleSession.registerLLCfirExtendProviderFromSessions(
        module: CaModule,
        builtinsSession: LLCfirSession,
    ) {
        /*
         * 与主编译器同构：own 源码 extend 索引 + 依赖会话（builtins/refinement/普通依赖）的
         * extend provider 组合。依赖会话的 extend provider 由各自工厂注册（builtins、binary
         * library、resolvable library），这里只做组合，避免每个 session 重复构造
         * `CfirDeserializedSymbolProvider`/`CjoManager`。
         *
         * 循环模块依赖由 `CfirExtendProviderComposer` 的重入防护终止（见
         * `CfirExtendProviderComposerCycleTest`）。
         */
        val ownProvider = LLCfirSessionExtendProvider(this, extendIndexStore)
        register(OWN_EXTEND_PROVIDER_QUALIFIED_KEY, ownProvider)
        val replacedFiles =
            if (module is CaDanglingFileModule) {
                LLCfirDanglingFileDependenciesExtendProvider.replacedFiles(module, projectStructureProvider)
            } else {
                emptySet()
            }
        val combinedProvider = CfirExtendProviderComposer.lazyCombine(ownProvider) {
            buildList {
                if (module !is CaBuiltinsModule) {
                    builtinsSession.extendProviderOrNull?.let(::add)
                }

                for (dependencySession in computeDependencySessions(module).distinct()) {
                    if (dependencySession.isCoveredByBuiltins()) continue
                    // 源码依赖只贡献模块本身的索引；其组合视图会扩大 regular 依赖的传递可见性。
                    val provider = if (dependencySession is LLCfirResolvableModuleSession) {
                        dependencySession.ownExtendProvider
                    } else {
                        dependencySession.extendProviderOrNull
                    }
                    if (provider != null) {
                        if (replacedFiles.isNotEmpty() && module is CaDanglingFileModule &&
                            dependencySession.caModule == module.contextModule && dependencySession is LLCfirResolvableModuleSession
                        ) {
                            add(LLCfirDanglingFileDependenciesExtendProvider(provider, dependencySession, replacedFiles))
                        } else {
                            add(provider)
                        }
                    }
                }
            }
        }

        /*
         * 物化只在「拥有该库的 session」内做一次（builtins session / binary library session），
         * 这里只组合依赖会话的 provider。若在组合层再次包装，会把同一 extend 物化成两份实例，
         * 触发 `CFIR_EXTEND_MEMBER_CANNOT_SHADOW` 等重复成员诊断。
         */
        register(CfirExtendProvider::class, combinedProvider)
    }

    /**
     * 依赖 session 的库模块是否已被 builtins 根完全覆盖（覆盖时它的 extend 由 builtins 来源提供，
     * 不再重复组合，避免同一批 `.cjo` 产生两份 `CfirExtend`）。
     */
    private fun LLCfirSession.isCoveredByBuiltins(): Boolean {
        val dependencyModule = caModule
        return dependencyModule is CaLibraryModule && isLibraryCoveredByBuiltins(dependencyModule)
    }

    /**
     * 库的二进制根是否已被 builtins 根完全覆盖。
     *
     * SDK stdlib 可能同时经 builtins 与项目库两个通道暴露；已被覆盖时再建一份库 extend provider
     * 会对同一批 `.cjo` 产生两份 `CfirExtend` 实例（同名成员出现重复候选）。
     */
    private fun isLibraryCoveredByBuiltins(libraryModule: CaLibraryModule): Boolean {
        val roots = libraryModule.binaryRoots.mapNotNull { item -> item.virtualFile }
        if (roots.isEmpty()) return false
        return org.cangnova.cangjie.analysis.decompiled.psi.BuiltinsVirtualFileProvider.getInstance()
            .areAllInBuiltinRoot(roots, project)
    }

    /**
     * Merges dependency symbol providers of the same kind, and adds the result to the receiver [MutableList].
     * See [mergeDependencySymbolProvidersInto] for more information on symbol provider merging.
     */
    private fun MutableList<CfirSymbolProvider>.addMerged(
        session: LLCfirSession,
        dependencies: List<CfirSymbolProvider>
    ) {
        dependencies.mergeDependencySymbolProvidersInto(session, this)
    }

    /**
     * Merges dependency symbol providers of the same kind if possible. The merged symbol provider usually delegates to its subordinate
     * symbol providers to preserve session semantics, but it will have some form of advantage over individual symbol providers (such as
     * querying an index once instead of N times).
     *
     * [session] should be the session of the dependent module. Because all symbol providers are tied to a session, we need a session to
     * create a combined symbol provider.
     */
    private fun List<CfirSymbolProvider>.mergeDependencySymbolProvidersInto(
        session: LLCfirSession,
        destination: MutableList<CfirSymbolProvider>,
    ) {
        mergeInto(destination) {
            merge<LLCangJieSourceSymbolProvider> { LLCombinedCangJieSymbolProvider.merge(session, project, it) }

            // We place the combined CangJie library symbol provider before the combined Java symbol provider because the former is generally
            // faster due to package and name set checks.
            merge<LLCangJieStubBasedLibrarySymbolProvider> {
                LLCombinedPackageDelegationSymbolProvider.merge(
                    session,
                    it
                )
            }
        }
    }

    /**
     * Creates a [CangJieDeclarationProvider] for the provided files if they are in the search [scope].
     *
     * Otherwise, returns `null`.
     */
    private fun createScopedDeclarationProviderForFiles(
        scope: GlobalSearchScope,
        files: List<CjFile>
    ): CangJieDeclarationProvider? {
        if (files.isEmpty()) {
            return null
        }

        val fileProviders = buildList {
            for (file in files) {
                if (file is CjCodeFragment) {
                    // All declarations inside code fragments are local
                    continue
                }

                val virtualFile = file.virtualFile

                // 'CjFile's without a backing 'VirtualFile' can't be covered by a shadow scope, and are thus assumed in-scope.
                if (virtualFile == null || scope.contains(virtualFile)) {
                    add(CangJieFileBasedDeclarationProvider(file))
                }
            }
        }

        return CangJieCompositeDeclarationProvider.create(fileProviders)
    }
}
