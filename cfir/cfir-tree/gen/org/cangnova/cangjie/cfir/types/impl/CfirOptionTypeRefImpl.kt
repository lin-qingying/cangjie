

// 本文件由生成器自动生成。参见 cfir/cfir-tree/tree-generator/Readme.md.
// 请勿手动修改。

@file:Suppress("DuplicatedCode")

package org.cangnova.cangjie.cfir.types.impl

import org.cangnova.cangjie.cfir.CfirImplementationDetail
import org.cangnova.cangjie.cfir.MutableOrEmptyList
import org.cangnova.cangjie.cfir.expressions.CfirAnnotation
import org.cangnova.cangjie.cfir.toMutableOrEmpty
import org.cangnova.cangjie.cfir.types.CfirOptionTypeRef
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.CfirTypeRefOrigin
import org.cangnova.cangjie.cfir.visitors.CfirTransformer
import org.cangnova.cangjie.cfir.visitors.CfirVisitor
import org.cangnova.cangjie.cfir.visitors.transformInplace
import org.cangnova.cangjie.source.CjSourceElement

internal class CfirOptionTypeRefImpl(
    override var annotations: MutableOrEmptyList<CfirAnnotation>,
    override val customRenderer: Boolean,
    override var typeUseOrigin: CfirTypeRefOrigin,
    override var source: CjSourceElement,
    override var componentTypeRef: CfirTypeRef,
) : CfirOptionTypeRef() {

    override fun <R, D> acceptChildren(visitor: CfirVisitor<R, D>, data: D) {
        annotations.forEach { it.accept(visitor, data) }
        componentTypeRef.accept(visitor, data)
    }

    override fun <D> transformChildren(transformer: CfirTransformer<D>, data: D): CfirOptionTypeRefImpl {
        transformAnnotations(transformer, data)
        transformComponentTypeRef(transformer, data)
        return this
    }

    override fun <D> transformAnnotations(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirOptionTypeRefImpl {
        annotations.transformInplace(transformer, data)
        return this
    }

    override fun <D> transformComponentTypeRef(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirOptionTypeRefImpl {
        componentTypeRef = componentTypeRef.transform(transformer, data)
        return this
    }

    override fun replaceAnnotations(newAnnotations: List<CfirAnnotation>) {
        annotations = newAnnotations.toMutableOrEmpty()
    }

    override fun replaceTypeUseOrigin(newTypeUseOrigin: CfirTypeRefOrigin) {
        typeUseOrigin = newTypeUseOrigin
    }

    @CfirImplementationDetail
    override fun replaceSource(newSource: CjSourceElement?) {
        require(newSource != null)
        source = newSource
    }
}
