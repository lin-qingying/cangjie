package org.cangnova.cangjie.analysis.api.cfir.components

import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.CaImplementationDetail
import org.cangnova.cangjie.analysis.api.cfir.CaCfirSession
import org.cangnova.cangjie.analysis.api.cfir.signatures.CaCfirEnumConstructorSignature
import org.cangnova.cangjie.analysis.api.cfir.signatures.CaCfirFunctionDummySignature
import org.cangnova.cangjie.analysis.api.cfir.signatures.CaCfirVariableDummySignature
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirSymbol
import org.cangnova.cangjie.analysis.api.impl.base.components.CaBaseSignatureSubstitutor
import org.cangnova.cangjie.analysis.api.lifetime.withValidityAssertion
import org.cangnova.cangjie.analysis.api.signatures.CaEnumConstructorSignature
import org.cangnova.cangjie.analysis.api.signatures.CaFunctionSignature
import org.cangnova.cangjie.analysis.api.signatures.CaVariableSignature
import org.cangnova.cangjie.analysis.api.symbols.CaEnumConstructorSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaFunctionSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaVariableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFunctionSymbol

/**
 * 对齐 Kotlin `KaFirSignatureSubstitutor` 的 CFIR 后端实现。
 */
@CaImplementationDetail
internal class CaCfirSignatureSubstitutor(
    /**
     * 延迟取得当前 CFIR Analysis session，签名渲染依赖该 session 的符号和类型构建能力。
     */
    override val analysisSessionProvider: () -> CaCfirSession,
) : CaBaseSignatureSubstitutor<CaCfirSession>() {
    /**
     * 将函数符号转换为可替换、可渲染的公开函数签名。
     */
    @OptIn(CaExperimentalApi::class)
    override fun <S : CaFunctionSymbol> S.asSignature(): CaFunctionSignature<S> =
        withValidityAssertion {
            val cfirSymbol = (this as CaCfirSymbol<*>).cfirSymbol as CfirFunctionSymbol<*>
            CaCfirFunctionDummySignature(analysisSession.token, cfirSymbol, analysisSession.cfirSymbolBuilder)
        }

    /**
     * 将变量符号转换为可替换、可渲染的公开变量签名。
     */
    @OptIn(CaExperimentalApi::class)
    override fun <S : CaVariableSymbol> S.asSignature(): CaVariableSignature<S> =
        withValidityAssertion {
            val cfirSymbol = (this as CaCfirSymbol<*>).cfirSymbol as CfirCallableSymbol<*>
            CaCfirVariableDummySignature(analysisSession.token, cfirSymbol, analysisSession.cfirSymbolBuilder)
        }

    /** 将仓颉枚举构造器映射为携带 payload 类型的公开签名。 */
    override fun <S : CaEnumConstructorSymbol> S.asSignature(): CaEnumConstructorSignature<S> = CaCfirEnumConstructorSignature(this)
}
