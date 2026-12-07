package org.cangnova.cangjie.analysis.api.cfir.components

import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.CaPlatformInterface
import org.cangnova.cangjie.analysis.api.cfir.CaCfirSession
import org.cangnova.cangjie.analysis.api.cfir.CaSymbolByCfirBuilder
import org.cangnova.cangjie.analysis.api.cfir.scopes.CaCfirDelegatingNamesAwareScope
import org.cangnova.cangjie.analysis.api.cfir.scopes.CaCfirDelegatingTypeScope
import org.cangnova.cangjie.analysis.api.cfir.scopes.getCallableSignatures
import org.cangnova.cangjie.analysis.api.cfir.scopes.getClassifierSymbols
import org.cangnova.cangjie.analysis.api.cfir.scopes.getConstructors
import org.cangnova.cangjie.analysis.api.components.CaTypeScopeProvider
import org.cangnova.cangjie.analysis.api.impl.base.components.CaBaseSessionComponent
import org.cangnova.cangjie.analysis.api.lifetime.CaLifetimeToken
import org.cangnova.cangjie.analysis.api.lifetime.withValidityAssertion
import org.cangnova.cangjie.analysis.api.scopes.CaScope
import org.cangnova.cangjie.analysis.api.scopes.CaTypeScope
import org.cangnova.cangjie.analysis.api.signatures.CaCallableSignature
import org.cangnova.cangjie.analysis.api.symbols.CaClassifierSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaConstructorSymbol
import org.cangnova.cangjie.analysis.api.types.CaType
import org.cangnova.cangjie.cfir.CfirImplementationDetail
import org.cangnova.cangjie.cfir.calls.typeToScope
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.resolve.toOwningClassLikeSymbol
import org.cangnova.cangjie.cfir.scopes.CfirTypeScope
import org.cangnova.cangjie.cfir.scopes.impl.CfirClassMemberScopeKind
import org.cangnova.cangjie.cfir.scopes.unsubstitutedScope
import org.cangnova.cangjie.name.Name

/**
 * 具体类型作用域组件。
 */
@OptIn(CaPlatformInterface::class, CaExperimentalApi::class, CfirImplementationDetail::class)
internal class CaCfirTypeScopeProvider(
    /**
     * 延迟取得当前 CFIR Analysis session。
     */
    override val analysisSessionProvider: () -> CaCfirSession,
) : CaBaseSessionComponent<CaCfirSession>(),
    CaTypeScopeProvider,
    CaCfirSessionComponent {
    /**
     * 具体类型的替换后成员作用域。
     *
     * 类型无法构造成员视图（错误类型、非 class-like 且非原始类型、无上界的类型变量）时返回 `null`。
     */
    override val CaType.typeScope: CaTypeScope?
        get() =
            withValidityAssertion {
                val coneType = this.requireCfirConeType("类型作用域查询")
                val cfirScope =
                    analysisSession.cacheStorage.getOrCreateTypeScope(coneType) {
                        typeToScope(
                            session = analysisSession.cfirSession,
                            scopeSession = analysisSession.getScopeSessionFor(analysisSession.cfirSession),
                            type = coneType,
                            scopeKind = CfirClassMemberScopeKind.USE_SITE,
                        )
                    } ?: return@withValidityAssertion null
                CaCfirDelegatingTypeScope(cfirScope, analysisSession.cfirSymbolBuilder)
            }

    /**
     * 当前类型作用域的声明符号视图，复用同一个 CFIR scope。
     */
    override val CaTypeScope.declarationScope: CaScope
        get() =
            withValidityAssertion {
                when (this) {
                    is CaCfirDelegatingTypeScope -> CaCfirDelegatingNamesAwareScope(cfirScope, analysisSession.cfirSymbolBuilder)
                    else -> error("Unsupported CFIR type scope: ${this::class.simpleName}")
                }
            }
}
