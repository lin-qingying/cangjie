package org.cangnova.cangjie.analysis.api.impl.base.components

import org.cangnova.cangjie.analysis.api.CaSession
import org.cangnova.cangjie.analysis.api.lifetime.withValidityAssertion
import org.cangnova.cangjie.analysis.api.symbols.CaDeclarationSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaSymbolProvider
import org.cangnova.cangjie.psi.CjCatchParameter
import org.cangnova.cangjie.psi.CjConstructor
import org.cangnova.cangjie.psi.CjDeclaration
import org.cangnova.cangjie.psi.CjEnumConstructor
import org.cangnova.cangjie.psi.CjExtend
import org.cangnova.cangjie.psi.CjFieldVariable
import org.cangnova.cangjie.psi.CjFinalizer
import org.cangnova.cangjie.psi.CjFunctionLiteral
import org.cangnova.cangjie.psi.CjMacroDeclaration
import org.cangnova.cangjie.psi.CjMainFunction
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjParameter
import org.cangnova.cangjie.psi.CjPatternVariable
import org.cangnova.cangjie.psi.CjProperty
import org.cangnova.cangjie.psi.CjPropertyAccessor
import org.cangnova.cangjie.psi.CjTypeAlias
import org.cangnova.cangjie.psi.CjTypeParameter
import org.cangnova.cangjie.psi.CjTypeStatement

/**
 * 对声明 PSI 的统一分派层。
 *
 * 这层只负责把宽泛的 `CjDeclaration.symbol` 请求路由到更具体的 PSI 入口，
 * 不承担任何后端恢复或缓存逻辑。
 * 绑定模式不是声明 PSI，其符号通过 `CjBindingPattern.symbol` 的专用入口查询。
 */
abstract class CaBaseSymbolProvider<T : CaSession> : CaBaseSessionComponent<T>(), CaSymbolProvider {
    /**
     * 将任意仓颉声明 PSI 分派为对应的 Analysis API 声明符号。
     */
    override val CjDeclaration.symbol: CaDeclarationSymbol
        get() = withValidityAssertion {
            when (this) {
                is CjCatchParameter -> checkNotNull(bindingSymbol)
                is CjEnumConstructor -> symbol

                is CjParameter -> symbol
                is CjNamedFunction -> symbol
                is CjMainFunction -> symbol
                is CjFunctionLiteral -> symbol
                is CjConstructor<*> -> symbol
                is CjMacroDeclaration -> symbol
                is CjFinalizer -> symbol
                is CjTypeParameter -> symbol
                is CjTypeAlias -> symbol
                is CjProperty -> symbol
                is CjPropertyAccessor -> symbol
                is CjFieldVariable -> symbol
                is CjPatternVariable -> symbol
                is CjExtend -> symbol
                is CjTypeStatement -> classSymbol
                else -> error("Cannot build symbol for ${this::class}")
            }
        }
}
