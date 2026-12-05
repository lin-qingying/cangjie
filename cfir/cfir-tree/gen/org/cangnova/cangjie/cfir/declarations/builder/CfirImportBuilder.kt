

// 本文件由生成器自动生成。参见 cfir/cfir-tree/tree-generator/Readme.md.
// 请勿手动修改。

@file:Suppress("DuplicatedCode", "unused")

package org.cangnova.cangjie.cfir.declarations.builder

import org.cangnova.cangjie.cfir.CfirImplementationDetail
import org.cangnova.cangjie.cfir.builder.CfirBuilderDsl
import org.cangnova.cangjie.cfir.declarations.CfirImport
import org.cangnova.cangjie.cfir.declarations.impl.CfirImportImpl
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.descriptors.Visibility
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.source.CjSourceElement
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

@CfirBuilderDsl
class CfirImportBuilder {
    var source: CjSourceElement? = null
    var importedFqName: FqName? = null
    var organizationName: Name? = null
    var isAllUnder: Boolean by kotlin.properties.Delegates.notNull<Boolean>()
    var visibility: Visibility = org.cangnova.cangjie.descriptors.Visibilities.Private
    var aliasName: Name? = null
    var aliasSource: CjSourceElement? = null
    var condition: CfirExpression? = null

    @OptIn(CfirImplementationDetail::class)
    fun build(): CfirImport {
        return CfirImportImpl(
            source,
            importedFqName,
            organizationName,
            isAllUnder,
            visibility,
            aliasName,
            aliasSource,
            condition,
        )
    }

}

@OptIn(ExperimentalContracts::class)
inline fun buildImport(init: CfirImportBuilder.() -> Unit): CfirImport {
    contract {
        callsInPlace(init, InvocationKind.EXACTLY_ONCE)
    }
    return CfirImportBuilder().apply(init).build()
}
