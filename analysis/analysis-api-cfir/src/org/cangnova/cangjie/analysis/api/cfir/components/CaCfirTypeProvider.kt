package org.cangnova.cangjie.analysis.api.cfir.components

import org.cangnova.cangjie.analysis.api.cfir.CaCfirSession
import org.cangnova.cangjie.analysis.api.cfir.CaCfirSessionComponent
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirSymbol
import org.cangnova.cangjie.analysis.api.cfir.types.CaCfirType
import org.cangnova.cangjie.analysis.api.cfir.utils.asCaType
import org.cangnova.cangjie.analysis.api.components.CaTypeProvider
import org.cangnova.cangjie.analysis.api.impl.base.components.CaBaseTypeProvider
import org.cangnova.cangjie.analysis.api.impl.base.components.withPsiValidityAssertion
import org.cangnova.cangjie.analysis.api.lifetime.withValidityAssertion
import org.cangnova.cangjie.analysis.api.symbols.CaClassLikeSymbol
import org.cangnova.cangjie.analysis.api.types.CaType
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfir
import org.cangnova.cangjie.cfir.diagnostics.ConeSimpleDiagnostic
import org.cangnova.cangjie.cfir.expressions.withCfirSymbolEntry
import org.cangnova.cangjie.cfir.resolve.defaultType
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeParameterSymbol
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.commonSuperTypeOrNull
import org.cangnova.cangjie.cfir.types.coneType
import org.cangnova.cangjie.cfir.types.typeContext
import org.cangnova.cangjie.psi.CjTypeReference
import org.cangnova.cangjie.utils.exceptions.errorWithAttachment
import org.cangnova.cangjie.utils.exceptions.withPsiEntry

/**
 * 对齐 Kotlin `KaFirTypeProvider` 的公开类型入口。
 *
 * 当前仓颉公开 API 只在这里暴露 `defaultType` 这类稳定语义，
 * 具体 CFIR type 叶子实现已经独立落位到 `cfir/types`。
 */
internal class CaCfirTypeProvider(
    /**
     * 延迟取得当前 CFIR Analysis session，默认类型计算需要底层 CFIR symbol 和类型构建器。
     */
    override val analysisSessionProvider: () -> CaCfirSession,
) : CaBaseTypeProvider<CaCfirSession>(),
    CaTypeProvider,
    CaCfirSessionComponent {
    /** 对齐 Kotlin TypeProvider：公共类型先还原为 Cone，再由共享类型系统求公共父类型。 */
    override fun commonSupertype(types: Iterable<CaType>): CaType? =
        withValidityAssertion {
            val coneTypes = types.map { (it as CaCfirType).coneType }
            require(coneTypes.isNotEmpty()) { "A common supertype requires at least one actual type." }
            analysisSession.cfirSession.typeContext
                .commonSuperTypeOrNull(coneTypes)
                ?.asCaType(analysisSession)
        }

    /**
     * 返回 class-like 符号在当前 session 下的默认公开类型。
     */
    override val CaClassLikeSymbol.defaultType: CaType
        get() =
            withValidityAssertion {
                with(analysisSession) {
                    // 符号不可恢复时返回错误类型：`defaultType` 是对外非空属性，
                    // 它的「拿不到」必须表达成可传染的 error type，而不是异常。
                    val firSymbol =
                        (this@defaultType as? CaCfirSymbol<*>)?.cfirSymbolOrNull
                            ?: return@withValidityAssertion analysisSession.cfirSymbolBuilder.typeBuilder.buildType(
                                ConeErrorType(ConeSimpleDiagnostic("default type is unavailable for this class-like symbol")),
                            )
                    val defaultConeType =
                        when (firSymbol) {
                            is CfirTypeParameterSymbol -> {
                                firSymbol.defaultType
                            }

                            is CfirClassLikeSymbol<*> -> {
                                firSymbol.defaultType()
                            }

                            else -> {
                                errorWithAttachment("Unexpected ${firSymbol::class.simpleName}") {
                                    withCfirSymbolEntry("symbol", firSymbol)
                                }
                            }
                        }

                    defaultConeType.asCaType()
                }
            }

    /** 通过 low-level CFIR 元素映射解析 PSI 类型引用，并返回其已解析的 Cone 类型。 */
    override val CjTypeReference.type: CaType
        get() =
            withValidityAssertion {
                this@type.withPsiValidityAssertion {
                    val cfirElement = this@type.getOrBuildCfir(analysisSession.resolutionFacade)
                    val cfirTypeRef =
                        cfirElement as? CfirTypeRef
                            ?: errorWithAttachment("CjTypeReference is not mapped to a CFIR type reference") {
                                withPsiEntry("typeReference", this@type)
                            }
                    cfirTypeRef.coneType.asCaType(analysisSession)
                }
            }
}
