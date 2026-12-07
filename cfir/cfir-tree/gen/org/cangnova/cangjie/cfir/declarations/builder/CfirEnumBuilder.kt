

// 本文件由生成器自动生成。参见 cfir/cfir-tree/tree-generator/Readme.md.
// 请勿手动修改。

@file:Suppress("DuplicatedCode", "unused")

package org.cangnova.cangjie.cfir.declarations.builder

import org.cangnova.cangjie.cfir.CfirContentSource
import org.cangnova.cangjie.cfir.CfirImplementationDetail
import org.cangnova.cangjie.cfir.builder.CfirBuilderDsl
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationStatus
import org.cangnova.cangjie.cfir.declarations.CfirEnum
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameter
import org.cangnova.cangjie.cfir.declarations.DeprecationsProvider
import org.cangnova.cangjie.cfir.declarations.UnresolvedDeprecationProvider
import org.cangnova.cangjie.cfir.declarations.impl.CfirEnumImpl
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.expressions.CfirAnnotation
import org.cangnova.cangjie.cfir.scopes.CfirScopeProvider
import org.cangnova.cangjie.cfir.symbols.CfirEnumSymbol
import org.cangnova.cangjie.cfir.toMutableOrEmpty
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.source.CjSourceElement
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

@CfirBuilderDsl
class CfirEnumBuilder : CfirClassDeclarationBuilder {
    override var source: CjSourceElement? = null
    override lateinit var moduleData: CfirModuleData
    override lateinit var resolvePhase: CfirResolvePhase
    override var contentSource: CfirContentSource = CfirContentSource.Owned
    override val annotations: MutableList<CfirAnnotation> = mutableListOf()
    override lateinit var origin: CfirDeclarationOrigin
    override lateinit var attributes: CfirDeclarationAttributes
    override var deprecationsProvider: DeprecationsProvider = UnresolvedDeprecationProvider
    override lateinit var scopeProvider: CfirScopeProvider
    override val typeParameters: MutableList<CfirTypeParameter> = mutableListOf()
    override lateinit var status: CfirDeclarationStatus
    lateinit var symbol: CfirEnumSymbol
    override val superTypeRefs: MutableList<CfirTypeRef> = mutableListOf()
    override val declarations: MutableList<CfirDeclaration> = mutableListOf()
    override lateinit var name: Name
    var isRefEnum: Boolean by kotlin.properties.Delegates.notNull<Boolean>()
    var isNonExhaustive: Boolean by kotlin.properties.Delegates.notNull<Boolean>()

    @OptIn(CfirImplementationDetail::class)
    override fun build(): CfirEnum =
        CfirEnumImpl(
            source,
            moduleData,
            resolvePhase,
            contentSource,
            annotations.toMutableOrEmpty(),
            origin,
            attributes,
            deprecationsProvider,
            scopeProvider,
            typeParameters,
            status,
            symbol,
            superTypeRefs,
            declarations,
            name,
            isRefEnum,
            isNonExhaustive,
        )
}

@OptIn(ExperimentalContracts::class)
inline fun buildEnum(init: CfirEnumBuilder.() -> Unit): CfirEnum {
    contract {
        callsInPlace(init, InvocationKind.EXACTLY_ONCE)
    }
    return CfirEnumBuilder().apply(init).build()
}

@OptIn(ExperimentalContracts::class)
inline fun buildEnumCopy(
    original: CfirEnum,
    init: CfirEnumBuilder.() -> Unit,
): CfirEnum {
    contract {
        callsInPlace(init, InvocationKind.EXACTLY_ONCE)
    }
    val copyBuilder = CfirEnumBuilder()
    copyBuilder.source = original.source
    copyBuilder.moduleData = original.moduleData
    copyBuilder.resolvePhase = original.resolvePhase
    copyBuilder.annotations.addAll(original.annotations)
    copyBuilder.origin = original.origin
    copyBuilder.attributes = original.attributes.copy()
    copyBuilder.deprecationsProvider = original.deprecationsProvider
    copyBuilder.scopeProvider = original.scopeProvider
    copyBuilder.typeParameters.addAll(original.typeParameters)
    copyBuilder.status = original.status
    copyBuilder.superTypeRefs.addAll(original.superTypeRefs)
    copyBuilder.declarations.addAll(original.declarations)
    copyBuilder.name = original.name
    copyBuilder.isRefEnum = original.isRefEnum
    copyBuilder.isNonExhaustive = original.isNonExhaustive
    return copyBuilder.apply(init).build()
}
