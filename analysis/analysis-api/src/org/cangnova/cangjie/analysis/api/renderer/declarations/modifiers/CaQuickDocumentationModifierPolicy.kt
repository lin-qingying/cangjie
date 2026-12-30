package org.cangnova.cangjie.analysis.api.renderer.declarations.modifiers

import org.cangnova.cangjie.analysis.api.symbols.CaDeclarationSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaParameterSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaSymbolVisibility
import org.cangnova.cangjie.analysis.api.symbols.CaTypeParameterSymbol
import org.cangnova.cangjie.analysis.api.symbols.markers.CaNamedSymbol

/** Quick Doc 的非模态 modifier 语义，供共享文本 renderer 与高亮 renderer 共用。 */
object CaQuickDocumentationModifierPolicy {
    /** 局部变量与局部函数显示 `local`；类型参数与函数/构造器形参本身不显示该前缀。 */
    fun localModifier(symbol: CaDeclarationSymbol): String? =
        if (
            symbol !is CaTypeParameterSymbol &&
            symbol !is CaParameterSymbol &&
            symbol is CaNamedSymbol &&
            symbol.visibility == CaSymbolVisibility.LOCAL
        ) {
            "local"
        } else {
            null
        }
}
