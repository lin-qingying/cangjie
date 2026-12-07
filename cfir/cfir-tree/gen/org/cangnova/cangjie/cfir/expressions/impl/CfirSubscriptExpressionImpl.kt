

// 本文件由生成器自动生成。参见 cfir/cfir-tree/tree-generator/Readme.md.
// 请勿手动修改。

@file:Suppress("DuplicatedCode")

package org.cangnova.cangjie.cfir.expressions.impl

import org.cangnova.cangjie.annotations.CangjieOverflowStrategy
import org.cangnova.cangjie.cfir.CfirImplementationDetail
import org.cangnova.cangjie.cfir.MutableOrEmptyList
import org.cangnova.cangjie.cfir.expressions.CfirAnnotation
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCall
import org.cangnova.cangjie.cfir.expressions.CfirSubscriptExpression
import org.cangnova.cangjie.cfir.toMutableOrEmpty
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.visitors.CfirTransformer
import org.cangnova.cangjie.cfir.visitors.CfirVisitor
import org.cangnova.cangjie.cfir.visitors.transformInplace
import org.cangnova.cangjie.source.CjSourceElement

class CfirSubscriptExpressionImpl @CfirImplementationDetail constructor(
    override var source: CjSourceElement?,
    override var annotations: MutableOrEmptyList<CfirAnnotation>,
    override var coneTypeOrNull: ConeCangJieType?,
    override var mappedExpression: CfirExpression?,
    override var overflowStrategy: CangjieOverflowStrategy?,
    override var receiver: CfirExpression,
    override val indices: MutableList<CfirExpression>,
    override var isTupleAccess: Boolean,
    override var resolvedGetCall: CfirFunctionCall?,
    override var resolvedSetCall: CfirFunctionCall?,
) : CfirSubscriptExpression() {

    override fun <R, D> acceptChildren(visitor: CfirVisitor<R, D>, data: D) {
        annotations.forEach { it.accept(visitor, data) }
        receiver.accept(visitor, data)
        indices.forEach { it.accept(visitor, data) }
    }

    override fun <D> transformChildren(transformer: CfirTransformer<D>, data: D): CfirSubscriptExpressionImpl {
        transformAnnotations(transformer, data)
        transformReceiver(transformer, data)
        transformIndices(transformer, data)
        return this
    }

    override fun <D> transformAnnotations(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirSubscriptExpressionImpl {
        annotations.transformInplace(transformer, data)
        return this
    }

    override fun <D> transformReceiver(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirSubscriptExpressionImpl {
        receiver = receiver.transform(transformer, data)
        return this
    }

    override fun <D> transformIndices(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirSubscriptExpressionImpl {
        indices.transformInplace(transformer, data)
        return this
    }

    @CfirImplementationDetail
    override fun replaceSource(newSource: CjSourceElement?) {
        source = newSource
    }

    override fun replaceAnnotations(newAnnotations: List<CfirAnnotation>) {
        annotations = newAnnotations.toMutableOrEmpty()
    }

    override fun replaceConeTypeOrNull(newConeTypeOrNull: ConeCangJieType?) {
        coneTypeOrNull = newConeTypeOrNull
    }

    override fun replaceMappedExpression(newMappedExpression: CfirExpression?) {
        mappedExpression = newMappedExpression
    }

    override fun replaceOverflowStrategy(newOverflowStrategy: CangjieOverflowStrategy?) {
        overflowStrategy = newOverflowStrategy
    }

    override fun replaceIsTupleAccess(newIsTupleAccess: Boolean) {
        isTupleAccess = newIsTupleAccess
    }

    override fun replaceResolvedGetCall(newResolvedGetCall: CfirFunctionCall?) {
        resolvedGetCall = newResolvedGetCall
    }

    override fun replaceResolvedSetCall(newResolvedSetCall: CfirFunctionCall?) {
        resolvedSetCall = newResolvedSetCall
    }
}
