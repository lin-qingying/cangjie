

// 本文件由生成器自动生成。参见 cfir/cfir-tree/tree-generator/Readme.md.
// 请勿手动修改。

@file:Suppress("DuplicatedCode", "unused")

package org.cangnova.cangjie.cfir.declarations.builder

import org.cangnova.cangjie.cfir.CfirContentSource
import org.cangnova.cangjie.cfir.builder.CfirAnnotationContainerBuilder
import org.cangnova.cangjie.cfir.builder.CfirBuilderDsl
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationStatus
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameter
import org.cangnova.cangjie.cfir.declarations.DeprecationsProvider
import org.cangnova.cangjie.cfir.expressions.CfirAnnotation
import org.cangnova.cangjie.cfir.scopes.CfirScopeProvider
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.source.CjSourceElement

@CfirBuilderDsl
sealed interface CfirClassDeclarationBuilder :
    CfirDeclarationBuilder,
    CfirAnnotationContainerBuilder {
    abstract override var source: CjSourceElement?
    abstract override var moduleData: CfirModuleData
    abstract override var resolvePhase: CfirResolvePhase
    abstract override var contentSource: CfirContentSource
    abstract override val annotations: MutableList<CfirAnnotation>
    abstract override var origin: CfirDeclarationOrigin
    abstract override var attributes: CfirDeclarationAttributes
    abstract var status: CfirDeclarationStatus
    abstract var deprecationsProvider: DeprecationsProvider
    abstract var name: Name
    abstract var scopeProvider: CfirScopeProvider
    abstract val superTypeRefs: MutableList<CfirTypeRef>
    abstract val declarations: MutableList<CfirDeclaration>
    abstract val typeParameters: MutableList<CfirTypeParameter>

    override fun build(): CfirClassDeclaration
}
