

// 本文件由生成器自动生成。参见 cfir/cfir-tree/tree-generator/Readme.md.
// 请勿手动修改。

@file:Suppress("DuplicatedCode", "unused")

package org.cangnova.cangjie.cfir.types.builder

import org.cangnova.cangjie.cfir.CfirImplementationDetail
import org.cangnova.cangjie.cfir.CfirQualifierPart
import org.cangnova.cangjie.cfir.builder.CfirBuilderDsl
import org.cangnova.cangjie.cfir.expressions.CfirAnnotation
import org.cangnova.cangjie.cfir.toMutableOrEmpty
import org.cangnova.cangjie.cfir.types.CfirTypeRefOrigin
import org.cangnova.cangjie.cfir.types.CfirUserTypeRef
import org.cangnova.cangjie.cfir.types.impl.CfirUserTypeRefImpl
import org.cangnova.cangjie.source.CjSourceElement
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

@CfirBuilderDsl
class CfirUserTypeRefBuilder {
    val annotations: MutableList<CfirAnnotation> = mutableListOf()
    var customRenderer: Boolean = false
    var typeUseOrigin: CfirTypeRefOrigin = CfirTypeRefOrigin.SEMANTIC
    lateinit var source: CjSourceElement
    val qualifier: MutableList<CfirQualifierPart> = mutableListOf()

    @OptIn(CfirImplementationDetail::class)
    fun build(): CfirUserTypeRef {
        return CfirUserTypeRefImpl(
            annotations.toMutableOrEmpty(),
            customRenderer,
            typeUseOrigin,
            source,
            qualifier.toMutableOrEmpty(),
        )
    }
}

@OptIn(ExperimentalContracts::class)
inline fun buildUserTypeRef(init: CfirUserTypeRefBuilder.() -> Unit): CfirUserTypeRef {
    contract {
        callsInPlace(init, InvocationKind.EXACTLY_ONCE)
    }
    return CfirUserTypeRefBuilder().apply(init).build()
}

@OptIn(ExperimentalContracts::class)
inline fun buildUserTypeRefCopy(original: CfirUserTypeRef, init: CfirUserTypeRefBuilder.() -> Unit): CfirUserTypeRef {
    contract {
        callsInPlace(init, InvocationKind.EXACTLY_ONCE)
    }
    val copyBuilder = CfirUserTypeRefBuilder()
    copyBuilder.annotations.addAll(original.annotations)
    copyBuilder.customRenderer = original.customRenderer
    copyBuilder.typeUseOrigin = original.typeUseOrigin
    copyBuilder.source = original.source
    copyBuilder.qualifier.addAll(original.qualifier)
    return copyBuilder.apply(init).build()
}
