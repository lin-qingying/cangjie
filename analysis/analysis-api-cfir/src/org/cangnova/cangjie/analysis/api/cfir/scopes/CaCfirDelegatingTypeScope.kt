package org.cangnova.cangjie.analysis.api.cfir.scopes

import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.cfir.CaSymbolByCfirBuilder
import org.cangnova.cangjie.analysis.api.cfir.utils.cached
import org.cangnova.cangjie.analysis.api.lifetime.CaLifetimeToken
import org.cangnova.cangjie.analysis.api.lifetime.withValidityAssertion
import org.cangnova.cangjie.analysis.api.scopes.CaTypeScope
import org.cangnova.cangjie.analysis.api.signatures.CaCallableSignature
import org.cangnova.cangjie.analysis.api.symbols.CaClassifierSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaConstructorSymbol
import org.cangnova.cangjie.cfir.CfirImplementationDetail
import org.cangnova.cangjie.cfir.scopes.CfirContainingNamesAwareScope
import org.cangnova.cangjie.name.Name

/**
 * 对位 Kotlin KaFirDelegatingTypeScope，直接提供当前 CFIR scope 的应用签名与分类器。
 *
 * 声明符号视图复用 [cfirScope]，不重新选择 owner 或构造另一份未替换作用域。
 */
@OptIn(CaExperimentalApi::class, CfirImplementationDetail::class)
internal open class CaCfirDelegatingTypeScope(
    val cfirScope: CfirContainingNamesAwareScope,
    private val builder: CaSymbolByCfirBuilder,
) : CaTypeScope {
    override val token: CaLifetimeToken get() = builder.token

    private val allNamesCached by cached {
        getPossibleCallableNames() + getPossibleClassifierNames()
    }

    override fun getAllPossibleNames(): Set<Name> = withValidityAssertion { allNamesCached }

    override fun getPossibleCallableNames(): Set<Name> = withValidityAssertion { cfirScope.getCallableNames() }

    override fun getPossibleClassifierNames(): Set<Name> = withValidityAssertion { cfirScope.getClassifierNames() }

    override fun callableSignatures(nameFilter: (Name) -> Boolean): Sequence<CaCallableSignature<*>> =
        withValidityAssertion {
            cfirScope.getCallableSignatures(getPossibleCallableNames().filter(nameFilter), builder)
        }

    override fun callableSignatures(names: Collection<Name>): Sequence<CaCallableSignature<*>> =
        withValidityAssertion { cfirScope.getCallableSignatures(names, builder) }

    override fun classifiers(nameFilter: (Name) -> Boolean): Sequence<CaClassifierSymbol> =
        withValidityAssertion {
            cfirScope.getClassifierSymbols(getPossibleClassifierNames().filter(nameFilter), builder)
        }

    override fun classifiers(names: Collection<Name>): Sequence<CaClassifierSymbol> =
        withValidityAssertion { cfirScope.getClassifierSymbols(names, builder) }

    override val constructors: Sequence<CaConstructorSymbol>
        get() = withValidityAssertion { cfirScope.getConstructors(builder) }

    override fun mayContainName(name: Name): Boolean =
        withValidityAssertion {
            name in getAllPossibleNames()
        }
}
