

// 本文件由生成器自动生成。参见 cfir/cfir-tree/tree-generator/Readme.md.
// 请勿手动修改。

package org.cangnova.cangjie.cfir.declarations

import org.cangnova.cangjie.cfir.CfirContentSource
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.CfirImplementationDetail
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.expressions.CfirAnnotation
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeParameterSymbol
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.visitors.CfirTransformer
import org.cangnova.cangjie.cfir.visitors.CfirVisitor
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.source.CjSourceElement

/**
 * Generated from: [org.cangnova.cangjie.cfir.tree.generator.CfirTree.typeParameter]
 */
abstract class CfirTypeParameter :
    CfirDeclaration(),
    CfirTypeParameterRef {
    abstract override val source: CjSourceElement?
    abstract override val moduleData: CfirModuleData
    abstract override val contentSource: CfirContentSource
    abstract override val annotations: List<CfirAnnotation>
    abstract override val origin: CfirDeclarationOrigin
    abstract override val attributes: CfirDeclarationAttributes
    abstract val containingDeclarationSymbol: CfirBasedSymbol<*>
    abstract override val symbol: CfirTypeParameterSymbol
    abstract val name: Name
    abstract val bounds: List<CfirTypeRef>

    /** 访问本节点拥有的完整来源子图；独立于 ordinary visitor 的语法子树。 */
    @CfirImplementationDetail
    override fun <R, D> acceptSourceChildren(
        visitor: CfirVisitor<R, D>,
        data: D,
    ) {
        annotations.forEach { it.accept(visitor, data) }
        bounds.forEach { it.accept(visitor, data) }
    }

    override fun <R, D> accept(
        visitor: CfirVisitor<R, D>,
        data: D,
    ): R = visitor.visitTypeParameter(this, data)

    @Suppress("UNCHECKED_CAST")
    override fun <E : CfirElement, D> transform(
        transformer: CfirTransformer<D>,
        data: D,
    ): E = transformer.transformTypeParameter(this, data) as E

    @CfirImplementationDetail
    abstract override fun replaceSource(newSource: CjSourceElement?)

    abstract override fun replaceAnnotations(newAnnotations: List<CfirAnnotation>)

    abstract fun replaceBounds(newBounds: List<CfirTypeRef>)

    abstract override fun <D> transformAnnotations(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirTypeParameter

    abstract fun <D> transformBounds(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirTypeParameter
}
