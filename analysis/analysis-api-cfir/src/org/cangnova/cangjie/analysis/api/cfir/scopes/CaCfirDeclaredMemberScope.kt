package org.cangnova.cangjie.analysis.api.cfir.scopes

import org.cangnova.cangjie.analysis.api.cfir.CaSymbolByCfirBuilder
import org.cangnova.cangjie.analysis.api.lifetime.CaLifetimeToken
import org.cangnova.cangjie.cfir.scopes.CfirContainingNamesAwareScope

/**
 * 真实声明容器自身 declared-member 的公开作用域视图。
 */
internal class CaCfirDeclaredMemberScope(
    declaredMemberScope: CfirContainingNamesAwareScope,
    builder: CaSymbolByCfirBuilder,
) : CaCfirDelegatingNamesAwareScope(declaredMemberScope, builder)
