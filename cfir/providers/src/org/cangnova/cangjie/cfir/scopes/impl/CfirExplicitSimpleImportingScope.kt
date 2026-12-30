package org.cangnova.cangjie.cfir.scopes.impl

import org.cangnova.cangjie.cfir.resolve.providers.CfirImportNamespaceContext
import org.cangnova.cangjie.cfir.resolve.providers.CfirLookupOrigin
import org.cangnova.cangjie.cfir.resolve.providers.CfirLookupOriginScope
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProvider
import org.cangnova.cangjie.cfir.resolve.providers.importPackageFqNameCandidates
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.resolve.services.CfirResolvedImportBinding
import org.cangnova.cangjie.cfir.resolve.services.CfirResolvedImportTarget
import org.cangnova.cangjie.cfir.resolve.services.resolveSymbols
import org.cangnova.cangjie.cfir.scopes.CfirImportScope
import org.cangnova.cangjie.cfir.scopes.CfirLookupCompletenessScope
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertySymbol
import org.cangnova.cangjie.cfir.symbols.CfirVariableSymbol
import org.cangnova.cangjie.cfir.types.ConeDiagnostic
import org.cangnova.cangjie.name.Name

/**
 * 简单导入 scope，处理形如 `import foo.bar.Baz` 的精确导入。
 *
 * 逐条处理导入声明，按导入别名（或原始短名称）注册符号。
 * 查找时通过名称直接定位已注册的符号。
 *
 * 参考 K2 FirExplicitSimpleImportingScope。
 */
class CfirExplicitSimpleImportingScope(
    resolvedImports: List<CfirResolvedImportBinding>,
    /** 当前查找使用的 provider；文件 binding 本身只保存结构身份。 */
    private val symbolProvider: CfirSymbolProvider,
) : CfirImportScope(),
    CfirLookupOriginScope,
    CfirLookupCompletenessScope {
    override val lookupIncompleteDiagnostics: List<ConeDiagnostic> get() =
        resolvedImportsByName.keys.flatMap(::lookupIncompleteDiagnostics).distinct()

    /** 未完成的精确导入只阻挡它实际绑定的短名/别名，不影响其它词法名称。 */
    override fun lookupIncompleteDiagnostics(name: Name): List<ConeDiagnostic> =
        resolvedImportsByName[name].orEmpty().flatMap { binding ->
            val import = binding.importDirective
            val target = import.importedFqName ?: return@flatMap emptyList()
            importPackageFqNameCandidates(target.parent(), import.organizationName).flatMap { packageName ->
                symbolProvider
                    .getImportNamespace(CfirImportNamespaceContext(packageName, import.organizationName))
                    .incompleteDiagnostics(target.shortName())
            }
        }

    /** 当前 simple import scope 的结构性来源。 */
    override val lookupOrigin: CfirLookupOrigin = resolvedImports.singleImportLookupOrigin()

    /**
     * 按有效名称索引的已解析导入绑定。
     */
    val resolvedImports: List<CfirResolvedImportBinding> = resolvedImports.toList()

    private val resolvedImportsByName: Map<Name, List<CfirResolvedImportBinding>>

    init {
        require(resolvedImports.none { it.importDirective.isAllUnder }) {
            "Simple importing scope received an all-under import binding"
        }
        resolvedImportsByName = this.resolvedImports
            .groupBy { it.effectiveName }
    }

    /**
     * 按名称处理精确导入的 classifier。
     */
    override fun processClassifiersByName(name: Name, processor: (CfirClassLikeSymbol<*>) -> Unit) {
        resolvedImportsByName[name]
            ?.forEachTarget<CfirResolvedImportTarget.ClassLike> { target ->
                target.resolveSymbols(symbolProvider).forEach(processor)
            }
    }

    /**
     * 按名称处理精确导入的函数。
     */
    override fun processFunctionsByName(name: Name, processor: (CfirNamedFunctionSymbol) -> Unit) {
        resolvedImportsByName[name]?.forEachCallableTarget(processor)
    }

    /**
     * 按名称处理精确导入的 callable。
     */
    override fun processCallablesByName(name: Name, processor: (CfirCallableSymbol<*>) -> Unit) {
        resolvedImportsByName[name]?.forEachCallableTarget(processor)
    }

    /**
     * 按名称处理精确导入的属性。
     */
    override fun processPropertiesByName(name: Name, processor: (CfirPropertySymbol) -> Unit) {
        resolvedImportsByName[name]?.forEachCallableTarget(processor)
    }

    /** 按名称处理显式导入的顶层模式绑定变量。 */
    override fun processVariablesByName(name: Name, processor: (CfirVariableSymbol<*>) -> Unit) {
        resolvedImportsByName[name]?.forEachCallableTarget(processor)
    }

    /**
     * 遍历已解析导入绑定中的指定目标类型。
     */
    private inline fun <reified T : CfirResolvedImportTarget> List<CfirResolvedImportBinding>.forEachTarget(processor: (T) -> Unit) {
        for (import in this) {
            import.targets.filterIsInstance<T>().forEach(processor)
        }
    }

    /**
     * 遍历已解析导入绑定中的 callable 目标。
     */
    private inline fun <reified S : CfirCallableSymbol<*>> List<CfirResolvedImportBinding>.forEachCallableTarget(
        processor: (S) -> Unit,
    ) {
        forEachTarget<CfirResolvedImportTarget.Callable> { target ->
            target.resolveSymbols(symbolProvider).filterIsInstance<S>().forEach(processor)
        }
    }
}

/** simple/star importing scope 共享的单一 origin 不变量。 */
internal fun List<CfirResolvedImportBinding>.singleImportLookupOrigin(): CfirLookupOrigin {
    require(isNotEmpty()) { "Importing scope requires at least one resolved import binding" }
    val origins = mapTo(linkedSetOf()) { it.lookupOrigin }
    require(origins.size == 1) { "Importing scope cannot mix lookup origins: $origins" }
    return origins.single()
}
