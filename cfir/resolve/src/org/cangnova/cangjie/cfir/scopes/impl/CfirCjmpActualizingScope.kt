package org.cangnova.cangjie.cfir.scopes.impl

import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.declarations.cjmpMatchResultForActualization
import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor
import org.cangnova.cangjie.cfir.scopes.CfirCallableLookupProvenanceScope
import org.cangnova.cangjie.cfir.scopes.CfirCallableWithLookupProvenance
import org.cangnova.cangjie.cfir.scopes.CfirScope
import org.cangnova.cangjie.cfir.scopes.processCallablesByNameWithLookupProvenance
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.isCjmpSpecificCompilationEnabled
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassifierSymbol
import org.cangnova.cangjie.cfir.symbols.CfirConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertySymbol
import org.cangnova.cangjie.cfir.symbols.CfirVariableSymbol
import org.cangnova.cangjie.cfir.unwrapSubstitutionOverrides
import org.cangnova.cangjie.name.Name

/**
 * body callable 查询的实际化视图，对位 Kotlin FirActualizingScope 的查询职责。
 * 在适用性、隐藏性及重载优先级判断之前排除已对应的 common，并保留原始来源路径。
 * 成员查询同样使用此视图；类型作用域的继承归并、缓存、可访问性和候选 originScope
 * 仍由原作用域负责。视图仅在 body 查询时建立，不进入结构作用域缓存。
 */
class CfirCjmpActualizingScope(
    private val delegate: CfirScope,
    private val session: CfirSession,
) : CfirScope(),
    CfirCallableLookupProvenanceScope {
    override val scopeOwnerLookupNames: List<String> get() = delegate.scopeOwnerLookupNames

    override fun mayContainName(name: Name): Boolean = delegate.mayContainName(name)

    override fun processClassifiersByName(
        name: Name,
        processor: (CfirClassLikeSymbol<*>) -> Unit,
    ) = delegate.processClassifiersByName(name, processor)

    override fun processClassifiersByNameWithSubstitution(
        name: Name,
        processor: (CfirClassifierSymbol<*>, ConeSubstitutor) -> Unit,
    ) = delegate.processClassifiersByNameWithSubstitution(name, processor)

    override fun processDeclaredConstructors(processor: (CfirConstructorSymbol) -> Unit) = delegate.processDeclaredConstructors(processor)

    override fun processOwnNonTypeBindingsByName(
        name: Name,
        processor: (CfirCallableSymbol<*>) -> Unit,
    ) = delegate.processOwnNonTypeBindingsByName(name, processor)

    override fun processFunctionsByName(
        name: Name,
        processor: (CfirNamedFunctionSymbol) -> Unit,
    ) {
        val symbols = mutableListOf<CfirNamedFunctionSymbol>()
        delegate.processFunctionsByName(name) { symbols += it }
        actualizeCandidates(symbols, session) { it }.forEach(processor)
    }

    override fun processVariablesByName(
        name: Name,
        processor: (CfirVariableSymbol<*>) -> Unit,
    ) {
        val symbols = mutableListOf<CfirVariableSymbol<*>>()
        delegate.processVariablesByName(name) { symbols += it }
        actualizeCandidates(symbols, session) { it }.forEach(processor)
    }

    override fun processPropertiesByName(
        name: Name,
        processor: (CfirPropertySymbol) -> Unit,
    ) {
        val symbols = mutableListOf<CfirPropertySymbol>()
        delegate.processPropertiesByName(name) { symbols += it }
        actualizeCandidates(symbols, session) { it }.forEach(processor)
    }

    override fun processCallablesByName(
        name: Name,
        processor: (CfirCallableSymbol<*>) -> Unit,
    ) {
        val symbols = mutableListOf<CfirCallableSymbol<*>>()
        delegate.processCallablesByName(name) { symbols += it }
        actualizeCandidates(symbols, session) { it }.forEach(processor)
    }

    override fun processCallablesByNameWithLookupProvenance(
        name: Name,
        processor: (CfirCallableWithLookupProvenance) -> Unit,
    ) {
        val candidates = mutableListOf<CfirCallableWithLookupProvenance>()
        delegate.processCallablesByNameWithLookupProvenance(name) { candidates += it }
        actualizeCandidates(candidates, session) { it.symbol }.forEach(processor)
    }

    override fun withReplacedSessionOrNull(
        newSession: CfirSession,
        newScopeSession: ScopeSession,
    ): CfirScope? = delegate.withReplacedSessionOrNull(newSession, newScopeSession)?.withCjmpActualization(newSession)

    companion object {
        /**
         * 对完整的同次查询集合实际化，保留候选对象与 lookup provenance。
         * precollected 入口在 export/expected-return 规约之前复用此算法；
         * 只有集合中存在对应 specific 时才剔除 common。
         */
        internal fun <T> actualizeCandidates(
            candidates: List<T>,
            session: CfirSession,
            symbol: (T) -> CfirCallableSymbol<*>,
        ): List<T> {
            if (!session.isCjmpSpecificCompilationEnabled()) return candidates
            val hiddenCommon = mutableSetOf<CfirBasedSymbol<*>>()
            for (candidate in candidates) {
                hiddenCommon +=
                    symbol(candidate)
                        .cjmpMatchResultForActualization()
                        ?.counterparts
                        .orEmpty()
                        .map { it.commonSymbol }
            }
            return candidates
                .filter { candidate ->
                    val declaration = symbol(candidate).cfir.unwrapSubstitutionOverrides()
                    !declaration.status.isCommon || declaration.symbol !in hiddenCommon
                }.distinct()
        }
    }
}

/** 只在 body 查询建立实际化包装，不污染 STATUS/TYPES 已缓存的结构作用域。 */
fun CfirScope.withCjmpActualization(session: CfirSession): CfirScope =
    if (session.isCjmpSpecificCompilationEnabled() && this !is CfirCjmpActualizingScope) {
        CfirCjmpActualizingScope(this, session)
    } else {
        this
    }
