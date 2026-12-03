

// 本文件由生成器自动生成。参见 cfir/cfir-tree/tree-generator/Readme.md.
// 请勿手动修改。

@file:Suppress("DuplicatedCode", "unused")

package org.cangnova.cangjie.cfir.expressions.builder

import org.cangnova.cangjie.cfir.builder.CfirBuilderDsl
import org.cangnova.cangjie.cfir.expressions.CfirArgumentList
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.impl.CfirArgumentListImpl
import org.cangnova.cangjie.source.CjSourceElement
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

@CfirBuilderDsl
class CfirArgumentListBuilder {
    var source: CjSourceElement? = null
    val arguments: MutableList<CfirExpression> = mutableListOf()

    fun build(): CfirArgumentList {
        return CfirArgumentListImpl(
            source,
            arguments,
        )
    }

}

@OptIn(ExperimentalContracts::class)
inline fun buildArgumentList(init: CfirArgumentListBuilder.() -> Unit = {}): CfirArgumentList {
    contract {
        callsInPlace(init, InvocationKind.EXACTLY_ONCE)
    }
    return CfirArgumentListBuilder().apply(init).build()
}

@OptIn(ExperimentalContracts::class)
inline fun buildArgumentListCopy(original: CfirArgumentList, init: CfirArgumentListBuilder.() -> Unit = {}): CfirArgumentList {
    contract {
        callsInPlace(init, InvocationKind.EXACTLY_ONCE)
    }
    val copyBuilder = CfirArgumentListBuilder()
    copyBuilder.source = original.source
    copyBuilder.arguments.addAll(original.arguments)
    return copyBuilder.apply(init).build()
}
