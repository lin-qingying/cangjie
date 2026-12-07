package org.cangnova.cangjie.analysis.api.cfir.signatures

import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.CaImplementationDetail
import org.cangnova.cangjie.analysis.api.cfir.CaSymbolByCfirBuilder
import org.cangnova.cangjie.analysis.api.cfir.buildSymbol
import org.cangnova.cangjie.analysis.api.cfir.getExplicitCallableReceiverType
import org.cangnova.cangjie.analysis.api.cfir.types.AbstractCaCfirSubstitutor
import org.cangnova.cangjie.analysis.api.cfir.types.CaCfirType
import org.cangnova.cangjie.analysis.api.cfir.utils.cached
import org.cangnova.cangjie.analysis.api.impl.base.signatures.CaBaseVariableSignature
import org.cangnova.cangjie.analysis.api.lifetime.CaLifetimeToken
import org.cangnova.cangjie.analysis.api.lifetime.withValidityAssertion
import org.cangnova.cangjie.analysis.api.symbols.CaVariableSymbol
import org.cangnova.cangjie.analysis.api.types.CaSubstitutor
import org.cangnova.cangjie.analysis.api.types.CaType
import org.cangnova.cangjie.cfir.resolve.substitution.CfirChainedSubstitutor
import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol

/**
 * 对齐 Kotlin `KaFirVariableSignature` 的 CFIR 变量签名叶子。
 *
 * 仓颉 property 在 CFIR 中独立于 variable 父链，底层使用共同 callable 符号；
 * 公开层保持变量签名合同。
 */
@OptIn(CaExperimentalApi::class, CaImplementationDetail::class)
internal sealed class CaCfirVariableSignature<out S : CaVariableSymbol> :
    CaBaseVariableSignature<S>(),
    CfirSymbolBasedSignature {
    abstract override fun substitute(substitutor: CaSubstitutor): CaCfirVariableSignature<S>

    override fun equals(other: Any?): Boolean =
        this === other || (other?.javaClass == javaClass && (other as CaCfirVariableSignature<*>).cfirSymbol == cfirSymbol)

    override fun hashCode(): Int = cfirSymbol.hashCode()
}

/** 未应用替换器的声明变量签名。 */
@OptIn(CaExperimentalApi::class, CaImplementationDetail::class)
internal class CaCfirVariableDummySignature<out S : CaVariableSymbol>(
    /**
     * 签名所属生命周期令牌。
     */
    override val token: CaLifetimeToken,
    /**
     * 签名对应的底层 CFIR callable 符号。
     */
    override val cfirSymbol: CfirCallableSymbol<*>,
    /**
     * 用于构造公开符号和类型的 CFIR builder。
     */
    override val cfirSymbolBuilder: CaSymbolByCfirBuilder,
) : CaCfirVariableSignature<S>() {
    /**
     * 当前签名对应的公开变量符号。
     */
    @Suppress("UNCHECKED_CAST")
    override val symbol: S
        get() = withValidityAssertion { cfirSymbol.buildSymbol(cfirSymbolBuilder) as S }

    /**
     * 声明变量的返回类型。
     */
    override val returnType: CaType
        get() = withValidityAssertion { symbol.returnType }

    /**
     * 声明变量的显式 receiver 类型。
     */
    override val receiverType: CaType?
        get() = withValidityAssertion { symbol.receiverType }

    /** 从原声明建立实际替换签名。 */
    override fun substitute(substitutor: CaSubstitutor): CaCfirVariableSignature<S> =
        withValidityAssertion {
            if (substitutor is CaSubstitutor.Empty) return@withValidityAssertion this
            require(substitutor is AbstractCaCfirSubstitutor<*>)
            CaCfirVariableSubstitutorBasedSignature(token, cfirSymbol, cfirSymbolBuilder, substitutor.substitutor)
        }
}

/**
 * 基于 Cone substitutor 的变量签名实现。
 */
@OptIn(CaExperimentalApi::class, CaImplementationDetail::class)
internal class CaCfirVariableSubstitutorBasedSignature<out S : CaVariableSymbol>(
    /**
     * 签名所属生命周期令牌。
     */
    override val token: CaLifetimeToken,
    /**
     * 签名对应的底层 CFIR callable 符号。
     */
    override val cfirSymbol: CfirCallableSymbol<*>,
    /**
     * 用于构造公开符号和类型的 CFIR builder。
     */
    override val cfirSymbolBuilder: CaSymbolByCfirBuilder,
    /**
     * 应用于返回类型和 receiver 的底层替换器。
     */
    override val coneSubstitutor: ConeSubstitutor = ConeSubstitutor.Empty,
) : CaCfirVariableSignature<S>(),
    SubstitutorBasedSignature {
    /**
     * 当前签名对应的公开变量符号。
     */
    @Suppress("UNCHECKED_CAST")
    override val symbol: S
        get() = withValidityAssertion { cfirSymbol.buildSymbol(cfirSymbolBuilder) as S }

    /**
     * 替换后的变量返回类型。
     */
    override val returnType: CaType by cached {
        cfirSymbolBuilder.typeBuilder.buildType(coneSubstitutor.substituteOrSelf(cfirSymbol.resolvedReturnType))
    }

    /**
     * 替换后的 receiver 类型。
     */
    override val receiverType: CaType? by cached {
        cfirSymbolBuilder.analysisSession
            .getExplicitCallableReceiverType(
                backingPsi = null,
                builder = cfirSymbolBuilder,
                cfirSymbolProvider = { cfirSymbol },
            )?.let { type ->
                cfirSymbolBuilder.typeBuilder.buildType(coneSubstitutor.substituteOrSelf((type as CaCfirType).coneType))
            }
    }

    /** 将新替换应用于当前签名，保留 property/field/局部变量的原声明身份。 */
    override fun substitute(substitutor: CaSubstitutor): CaCfirVariableSignature<S> =
        withValidityAssertion {
            if (substitutor is CaSubstitutor.Empty) return@withValidityAssertion this
            require(substitutor is AbstractCaCfirSubstitutor<*>)
            CaCfirVariableSubstitutorBasedSignature(
                token,
                cfirSymbol,
                cfirSymbolBuilder,
                CfirChainedSubstitutor(coneSubstitutor, substitutor.substitutor),
            )
        }

    override fun equals(other: Any?): Boolean =
        super.equals(other) && (other as CaCfirVariableSubstitutorBasedSignature<*>).coneSubstitutor == coneSubstitutor

    override fun hashCode(): Int = 31 * super.hashCode() + coneSubstitutor.hashCode()
}
