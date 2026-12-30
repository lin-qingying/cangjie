package org.cangnova.cangjie.analysis.api.cfir.scopes

import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.CaPlatformInterface
import org.cangnova.cangjie.analysis.api.cfir.CaCfirSession
import org.cangnova.cangjie.analysis.api.lifetime.CaLifetimeToken
import org.cangnova.cangjie.analysis.api.lifetime.withValidityAssertion
import org.cangnova.cangjie.analysis.api.scopes.CaScope
import org.cangnova.cangjie.analysis.api.symbols.CaCallableSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaClassifierSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaConstructorSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPackageSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaTypeParameterSymbol
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.scopes.impl.CfirPackageMemberScope
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name

/**
 * 包级公开作用域。
 */
@OptIn(CaPlatformInterface::class, CaExperimentalApi::class)
internal class CaCfirPackageScope(
    /**
     * 当前作用域表示的包名。
     */
    private val fqName: FqName,
    /**
     * 当前 CFIR Analysis API 会话。
     */
    private val analysisSession: CaCfirSession,
    /** 包成员的真实解析会话；二进制使用点保留其静态声明模型。 */
    private val cfirSession: CfirSession = analysisSession.resolutionFacade.getSessionFor(analysisSession.useSiteModule),
    /** 可选组织限定名。 */
    private val organizationName: Name? = null,
) : CaScope {
    /**
     * 当前作用域公开对象的生命周期令牌。
     */
    override val token: CaLifetimeToken get() = analysisSession.token

    /**
     * 底层 CFIR 包成员作用域。
     */
    private val firScope: CfirPackageMemberScope by lazy(LazyThreadSafetyMode.PUBLICATION) {
        CfirPackageMemberScope(fqName, cfirSession, organizationName = organizationName)
    }

    private val isUseSiteSession: Boolean
        get() = cfirSession === analysisSession.cfirSession

    /**
     * 计算二进制库侧名称索引键：带组织限定时二进制 CJO 按 `pkg@org` 索引，无组织限定时直接按 `fqName` 索引。
     */
    private val libraryLookupFqName: FqName
        get() {
            val org = organizationName ?: return fqName
            if (fqName.isRoot) return fqName
            val raw = fqName.asString()
            val suffix = "@${org.asString()}"
            return if (raw.endsWith(suffix)) fqName else FqName("$raw$suffix")
        }

    /**
     * 返回当前包中的顶层 callable 名称（含源码顶层枚举构造器）。
     *
     * 严格遵循 `CaCfirSymbolProvider` 的名称发现架构：源码侧走平台声明索引（不触碰源码 `symbolNamesProvider`
     * 避免全量源码扫描），库侧与宏生成侧走 `libraryDeclarationsNamesProvider` 与
     * `macroGeneratedSourceDeclarationsNamesProvider`。
     */
    override fun getPossibleCallableNames(): Set<Name> =
        withValidityAssertion {
            val result = linkedSetOf<Name>()
            if (isUseSiteSession) {
                val declProvider = analysisSession.useSiteScopeDeclarationProvider
                result.addAll(declProvider.getTopLevelCallableNamesInPackage(fqName))
                result.addAll(declProvider.getTopLevelEnumConstructorNamesInPackage(fqName))
            }
            val symbolProvider = cfirSession.symbolProvider
            symbolProvider.libraryDeclarationsNamesProvider
                .getTopLevelCallableNamesInPackage(libraryLookupFqName)
                ?.let(result::addAll)
            symbolProvider.macroGeneratedSourceDeclarationsNamesProvider
                .getTopLevelCallableNamesInPackage(fqName)
                ?.let(result::addAll)
            result
        }

    /**
     * 返回当前包中的顶层 class-like 名称（合并源码索引、库侧名称视图与宏生成视图）。
     */
    override fun getPossibleClassifierNames(): Set<Name> =
        withValidityAssertion {
            val result = linkedSetOf<Name>()
            if (isUseSiteSession) {
                result.addAll(analysisSession.useSiteScopeDeclarationProvider.getTopLevelCangJieClassLikeDeclarationNamesInPackage(fqName))
            }
            val symbolProvider = cfirSession.symbolProvider
            symbolProvider.libraryDeclarationsNamesProvider
                .getTopLevelClassifierNamesInPackage(libraryLookupFqName)
                ?.let(result::addAll)
            symbolProvider.macroGeneratedSourceDeclarationsNamesProvider
                .getTopLevelClassifierNamesInPackage(fqName)
                ?.let(result::addAll)
            result
        }

    /**
     * 按名称过滤器查询包内 callable 符号。
     */
    override fun callables(nameFilter: (Name) -> Boolean): Sequence<CaCallableSymbol> =
        withValidityAssertion {
            firScope.getCallableSymbols(getPossibleCallableNames().filter(nameFilter), analysisSession.cfirSymbolBuilder)
        }

    /**
     * 按名称集合查询包内 callable 符号。
     */
    override fun callables(names: Collection<Name>): Sequence<CaCallableSymbol> =
        withValidityAssertion {
            firScope.getCallableSymbols(names, analysisSession.cfirSymbolBuilder)
        }

    /**
     * 按名称过滤器查询包内 classifier 符号。
     */
    override fun classifiers(nameFilter: (Name) -> Boolean): Sequence<CaClassifierSymbol> =
        withValidityAssertion {
            firScope.getClassifierSymbols(getPossibleClassifierNames().filter(nameFilter), analysisSession.cfirSymbolBuilder)
        }

    /**
     * 按名称集合查询包内 classifier 符号。
     */
    override fun classifiers(names: Collection<Name>): Sequence<CaClassifierSymbol> =
        withValidityAssertion {
            firScope.getClassifierSymbols(names, analysisSession.cfirSymbolBuilder)
        }

    /**
     * 包作用域没有类型参数：类型参数只存在于泛型声明的声明体内。
     */
    override fun typeParameters(nameFilter: (Name) -> Boolean): Sequence<CaTypeParameterSymbol> = emptySequence()

    /**
     * 包作用域不直接提供构造器集合。
     */
    override val constructors: Sequence<CaConstructorSymbol>
        get() = withValidityAssertion { emptySequence() }

    /**
     * 查询当前包的直接子包符号（按组织命名空间严格隔离，合并源码包索引与二进制/宏包名视图）。
     */
    override fun getPackageSymbols(nameFilter: (Name) -> Boolean): Sequence<CaPackageSymbol> =
        withValidityAssertion {
            val childNames = linkedSetOf<Name>()
            val targetOrg = organizationName?.asString()
            if (isUseSiteSession) {
                if (organizationName == null) {
                    analysisSession.useSitePackageProvider.getSubpackageNames(fqName).forEach { childNames.add(it) }
                } else {
                    // 组织限定包：从源码声明索引中精确筛出同组织的后代包文件并提取直接子包段。
                    val parentSegments = fqName.pathSegments()
                    analysisSession.useSiteScopeDeclarationProvider
                        .getPackageFiles(fqName, organizationName, includeSubpackages = true)
                        .forEach { file ->
                            val segments = file.packageFqName.pathSegments()
                            if (segments.size > parentSegments.size &&
                                segments.subList(0, parentSegments.size) == parentSegments
                            ) {
                                childNames.add(segments[parentSegments.size])
                            }
                        }
                }
            }
            val parentSegments = fqName.pathSegments()

            fun collectDirectChildren(packageNames: Set<String>?) {
                packageNames?.forEach { rawPackageName ->
                    val atIndex = rawPackageName.indexOf('@')
                    val pkgOrg = if (atIndex >= 0) rawPackageName.substring(atIndex + 1) else null
                    // 组织命名空间必须精确匹配：无组织作用域不得混入 `@org` 包，组织作用域不得混入无组织或其他组织包。
                    if (pkgOrg != targetOrg) return@forEach
                    val normalized = if (atIndex >= 0) rawPackageName.substring(0, atIndex) else rawPackageName
                    if (normalized.isBlank()) return@forEach
                    val segments = FqName(normalized).pathSegments()
                    if (segments.size > parentSegments.size &&
                        segments.subList(0, parentSegments.size) == parentSegments
                    ) {
                        childNames.add(segments[parentSegments.size])
                    }
                }
            }
            val symbolProvider = cfirSession.symbolProvider
            collectDirectChildren(symbolProvider.libraryDeclarationsNamesProvider.getPackageNames())
            collectDirectChildren(symbolProvider.macroGeneratedSourceDeclarationsNamesProvider.getPackageNames())
            sequence {
                for (name in childNames) {
                    if (nameFilter(name)) {
                        yield(analysisSession.cfirSymbolBuilder.createPackageSymbol(fqName.child(name), organizationName))
                    }
                }
            }
        }
}
