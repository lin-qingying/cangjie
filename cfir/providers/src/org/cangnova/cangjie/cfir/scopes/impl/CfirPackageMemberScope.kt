package org.cangnova.cangjie.cfir.scopes.impl

import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.resolve.providers.CfirLookupOrigin
import org.cangnova.cangjie.cfir.resolve.providers.CfirLookupOriginScope
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirImportNamespaceContext
import org.cangnova.cangjie.cfir.scopes.CfirPackageScope
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertySymbol
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name

/**
 * 包级声明 scope。
 *
 * 委托 [CfirSymbolProvider] 查找指定包内的顶级函数、属性和类/接口符号。
 * 按名称缓存查找结果以避免重复查询。
 *
 * 参考 K2 FirPackageMemberScope。
 *
 * @property packageFqName 被查询的包名。
 * @property session 当前 use-site session。
 */
class CfirPackageMemberScope(
    /**
     * 被查询的包名。
     */
    private val packageFqName: FqName,
    /**
     * 当前 use-site session。
     */
    val session: CfirSession,

    /**
     * 执行包级 symbol 查询的 provider。
     */
    private val symbolProvider: CfirSymbolProvider = session.symbolProvider,
    /**
     * 当前 scope 查询时需要排除的短名集合。
     */
    private val excludedNames: Set<Name> = emptySet(),
    /** 当前 package scope 是本包词法查询还是显式包限定查询。 */
    override val lookupOrigin: CfirLookupOrigin = CfirLookupOrigin.PACKAGE,
    /** 导入包限定符保留的组织身份；本包普通 scope 不额外施加组织限制。 */
    private val organizationName: Name? = null,
) : CfirPackageScope(),
    CfirLookupOriginScope,
    org.cangnova.cangjie.cfir.scopes.CfirLookupCompletenessScope {
    private val namespace = symbolProvider.getImportNamespace(CfirImportNamespaceContext(packageFqName, organizationName))
    override val lookupIncompleteDiagnostics: List<org.cangnova.cangjie.cfir.types.ConeDiagnostic> get() = namespace.incompleteDiagnostics()

    override fun lookupIncompleteDiagnostics(name: Name): List<org.cangnova.cangjie.cfir.types.ConeDiagnostic> =
        if (name in excludedNames) emptyList() else namespace.incompleteDiagnostics(name)

    /**
     * classifier 查询缓存。
     */
    private val classifierCache = HashMap<Name, List<CfirClassLikeSymbol<*>>>()

    /**
     * callable 查询缓存。
     */
    private val callableCache = HashMap<Name, List<CfirCallableSymbol<*>>>()

    /**
     * 函数查询缓存。
     */
    private val functionCache = HashMap<Name, List<CfirNamedFunctionSymbol>>()

    /**
     * 属性查询缓存。
     */
    private val propertyCache = HashMap<Name, List<CfirPropertySymbol>>()

    /**
     * 返回包内可能存在的 callable 名称集合。
     */
    override fun getCallableNames(): Set<Name> =
        symbolProvider.symbolNamesProvider.getTopLevelCallableNamesInPackage(packageFqName).orEmpty()

    /**
     * 返回包内可能存在的 classifier 名称集合。
     */
    override fun getClassifierNames(): Set<Name> =
        symbolProvider.symbolNamesProvider.getTopLevelClassifierNamesInPackage(packageFqName).orEmpty()

    override fun mayContainName(name: Name): Boolean {
        if (name.asString().isEmpty() || name in excludedNames) return false
        if (lookupIncompleteDiagnostics(name).isNotEmpty()) return true
        val classifierNames = namespace.classifierNames() ?: return true
        if (name in classifierNames) return true
        val callableNames = namespace.callableNames() ?: return true
        return name in callableNames
    }

    /**
     * 按名称处理包级 classifier。
     */
    override fun processClassifiersByName(name: Name, processor: (CfirClassLikeSymbol<*>) -> Unit) {
        if (name.asString().isEmpty() || name in excludedNames) return
        val symbols = classifierCache.getOrPut(name) {
            namespace.classifiers(name)
        }
        symbols.forEach(processor)
    }

    /**
     * 按名称处理包级函数。
     */
    override fun processFunctionsByName(name: Name, processor: (CfirNamedFunctionSymbol) -> Unit) {
        if (name in excludedNames) return
        val symbols = functionCache.getOrPut(name) {
            namespace.functions(name)
        }
        symbols.forEach(processor)
    }

    /**
     * 按名称处理包级 callable。
     */
    override fun processCallablesByName(name: Name, processor: (CfirCallableSymbol<*>) -> Unit) {
        if (name in excludedNames) return
        val symbols = callableCache.getOrPut(name) {
            namespace.callables(name)
        }
        symbols.forEach(processor)
    }

    /**
     * 按名称处理包级属性。
     */
    override fun processPropertiesByName(name: Name, processor: (CfirPropertySymbol) -> Unit) {
        if (name in excludedNames) return
        val symbols = propertyCache.getOrPut(name) {
            namespace.properties(name)
        }
        symbols.forEach(processor)
    }

    /**
     * 包 scope 不支持直接跨 session 替换。
     */
    override fun withReplacedSessionOrNull(
        newSession: CfirSession,
        newScopeSession: ScopeSession,
    ): CfirPackageScope? = null

    /**
     * 返回调试文本。
     */
    override fun toString(): String = "Use site scope of /$packageFqName"
}
