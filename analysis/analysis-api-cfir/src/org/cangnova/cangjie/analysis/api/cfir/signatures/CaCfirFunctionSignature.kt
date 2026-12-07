package org.cangnova.cangjie.analysis.api.cfir.signatures

import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.CaImplementationDetail
import org.cangnova.cangjie.analysis.api.cfir.CaSymbolByCfirBuilder
import org.cangnova.cangjie.analysis.api.cfir.buildSymbol
import org.cangnova.cangjie.analysis.api.cfir.getExplicitCallableReceiverType
import org.cangnova.cangjie.analysis.api.cfir.types.AbstractCaCfirSubstitutor
import org.cangnova.cangjie.analysis.api.cfir.types.CaCfirType
import org.cangnova.cangjie.analysis.api.cfir.utils.cached
import org.cangnova.cangjie.analysis.api.lifetime.CaLifetimeToken
import org.cangnova.cangjie.analysis.api.lifetime.withValidityAssertion
import org.cangnova.cangjie.analysis.api.signatures.CaFunctionSignature
import org.cangnova.cangjie.analysis.api.signatures.CaVariableSignature
import org.cangnova.cangjie.analysis.api.symbols.CaFunctionSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaValueParameterSymbol
import org.cangnova.cangjie.analysis.api.types.CaSubstitutor
import org.cangnova.cangjie.analysis.api.types.CaType
import org.cangnova.cangjie.cfir.resolve.substitution.CfirChainedSubstitutor
import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor
import org.cangnova.cangjie.cfir.symbols.CfirFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertyAccessorSymbol

/**
 * 对齐 Kotlin `KaFirFunctionSignature` 的 CFIR 函数签名叶子。
 */
@OptIn(CaExperimentalApi::class, CaImplementationDetail::class)
internal sealed class CaCfirFunctionSignature<out S : CaFunctionSymbol> :
    CaFunctionSignature<S>,
    CfirSymbolBasedSignature {
    /**
     * 对当前函数签名应用公开 substitutor。
     */
    abstract override fun substitute(substitutor: CaSubstitutor): CaCfirFunctionSignature<S>

    /**
     * 按签名实现类和底层 CFIR 符号比较函数签名。
     */
    override fun equals(other: Any?): Boolean =
        this === other || (other?.javaClass == javaClass && (other as CaCfirFunctionSignature<*>).cfirSymbol == cfirSymbol)

    /**
     * 返回底层 CFIR 符号的哈希码。
     */
    override fun hashCode(): Int = cfirSymbol.hashCode()
}

/**
 * 未经过 substitutor 替换的函数签名实现。
 */
@OptIn(CaExperimentalApi::class, CaImplementationDetail::class)
internal class CaCfirFunctionDummySignature<out S : CaFunctionSymbol>(
    /**
     * 签名所属生命周期令牌。
     */
    override val token: CaLifetimeToken,
    /**
     * 签名对应的底层 CFIR 函数符号。
     */
    override val cfirSymbol: CfirFunctionSymbol<*>,
    /**
     * 用于构造公开符号和类型的 CFIR builder。
     */
    override val cfirSymbolBuilder: CaSymbolByCfirBuilder,
) : CaCfirFunctionSignature<S>() {
    /**
     * 当前签名对应的公开函数符号。
     */
    @Suppress("UNCHECKED_CAST")
    override val symbol: S
        get() = withValidityAssertion { cfirSymbol.buildSymbol(cfirSymbolBuilder) as S }

    /**
     * 函数返回类型。
     */
    override val returnType: CaType
        get() = withValidityAssertion { symbol.returnType }

    /**
     * 函数 receiver 类型。
     */
    override val receiverType: CaType?
        get() = withValidityAssertion { symbol.receiverType }

    /**
     * 函数值参数签名列表。
     */
    override val valueParameters: List<CaVariableSignature<CaValueParameterSymbol>> by cached {
        cfirSymbol.cfir.valueParameters.map { CaCfirVariableDummySignature(token, it.symbol, cfirSymbolBuilder) }
    }

    /**
     * 根据 substitutor 创建替换后的函数签名。
     */
    override fun substitute(substitutor: CaSubstitutor): CaCfirFunctionSignature<S> =
        withValidityAssertion {
            if (substitutor is CaSubstitutor.Empty) return@withValidityAssertion this
            require(substitutor is AbstractCaCfirSubstitutor<*>)
            CaCfirFunctionSubstitutorBasedSignature(token, cfirSymbol, cfirSymbolBuilder, substitutor.substitutor)
        }
}

/**
 * 基于实际应用符号与 Cone 替换器的函数签名；公开符号保留原声明身份。
 */
@OptIn(CaExperimentalApi::class, CaImplementationDetail::class)
internal class CaCfirFunctionSubstitutorBasedSignature<out S : CaFunctionSymbol>(
    /**
     * 签名所属生命周期令牌。
     */
    override val token: CaLifetimeToken,
    /**
     * 签名对应的底层 CFIR 函数符号。
     */
    override val cfirSymbol: CfirFunctionSymbol<*>,
    /**
     * 用于构造公开符号和类型的 CFIR builder。
     */
    override val cfirSymbolBuilder: CaSymbolByCfirBuilder,
    /** 应用于返回类型、显式 receiver 和参数的底层替换器。 */
    override val coneSubstitutor: ConeSubstitutor = ConeSubstitutor.Empty,
) : CaCfirFunctionSignature<S>(),
    SubstitutorBasedSignature {
    /**
     * 当前签名对应的公开函数符号。
     */
    @Suppress("UNCHECKED_CAST")
    override val symbol: S
        get() = withValidityAssertion { cfirSymbol.buildSymbol(cfirSymbolBuilder) as S }

    /**
     * 从实际应用符号读取返回类型，再应用当前签名的替换器。
     */
    override val returnType: CaType by cached {
        cfirSymbolBuilder.typeBuilder.buildType(coneSubstitutor.substituteOrSelf(cfirSymbol.resolvedReturnType))
    }

    /**
     * accessor 使用原属性 owner；仓颉仅公开真实 extend 的显式 receiver。
     */
    override val receiverType: CaType? by cached {
        val receiverOwner = (cfirSymbol as? CfirPropertyAccessorSymbol)?.propertySymbol ?: cfirSymbol
        cfirSymbolBuilder.analysisSession
            .getExplicitCallableReceiverType(
                backingPsi = null,
                builder = cfirSymbolBuilder,
                cfirSymbolProvider = { receiverOwner },
            )?.let { type ->
                cfirSymbolBuilder.typeBuilder.buildType(coneSubstitutor.substituteOrSelf((type as CaCfirType).coneType))
            }
    }

    /** 参数与返回类型共享当前签名的替换器。 */
    override val valueParameters: List<CaVariableSignature<CaValueParameterSymbol>> by cached {
        cfirSymbol.cfir.valueParameters.map {
            CaCfirVariableSubstitutorBasedSignature(token, it.symbol, cfirSymbolBuilder, coneSubstitutor)
        }
    }

    /** 将新替换应用于当前签名，而不是重新从未实例化声明开始。 */
    override fun substitute(substitutor: CaSubstitutor): CaCfirFunctionSignature<S> =
        withValidityAssertion {
            if (substitutor is CaSubstitutor.Empty) return@withValidityAssertion this
            require(substitutor is AbstractCaCfirSubstitutor<*>)
            CaCfirFunctionSubstitutorBasedSignature(
                token,
                cfirSymbol,
                cfirSymbolBuilder,
                CfirChainedSubstitutor(coneSubstitutor, substitutor.substitutor),
            )
        }

    override fun equals(other: Any?): Boolean =
        super.equals(other) && (other as CaCfirFunctionSubstitutorBasedSignature<*>).coneSubstitutor == coneSubstitutor

    override fun hashCode(): Int = 31 * super.hashCode() + coneSubstitutor.hashCode()
}
