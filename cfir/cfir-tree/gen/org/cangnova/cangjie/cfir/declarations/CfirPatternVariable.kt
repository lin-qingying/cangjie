

// 本文件由生成器自动生成。参见 cfir/cfir-tree/tree-generator/Readme.md.
// 请勿手动修改。

package org.cangnova.cangjie.cfir.declarations

import org.cangnova.cangjie.cfir.CfirContentSource
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.CfirImplementationDetail
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.expressions.CfirAnnotation
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.patterns.CfirPattern
import org.cangnova.cangjie.cfir.patterns.CfirPatternTreeOwner
import org.cangnova.cangjie.cfir.references.CfirControlFlowGraphReference
import org.cangnova.cangjie.cfir.symbols.CfirPatternVariableSymbol
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.ConeSimpleCangJieType
import org.cangnova.cangjie.cfir.visitors.CfirTransformer
import org.cangnova.cangjie.cfir.visitors.CfirVisitor
import org.cangnova.cangjie.source.CjSourceElement

/**
 * Generated from: [org.cangnova.cangjie.cfir.tree.generator.CfirTree.patternVariable]
 */
abstract class CfirPatternVariable :
    CfirVariable(),
    CfirTypeParametersOwner,
    CfirControlFlowGraphOwner,
    CfirPatternTreeOwner {
    abstract override val source: CjSourceElement?
    abstract override val moduleData: CfirModuleData
    abstract override val annotations: List<CfirAnnotation>
    abstract override val origin: CfirDeclarationOrigin
    abstract override val attributes: CfirDeclarationAttributes
    abstract override val isLocal: Boolean
    abstract override val deprecationsProvider: DeprecationsProvider
    abstract override val dispatchReceiverType: ConeSimpleCangJieType?
    abstract override val status: CfirDeclarationStatus
    abstract override val contentSource: CfirContentSource
    abstract override val initializer: CfirExpression?
    abstract override val isVar: Boolean
    abstract override val isTypeImplicit: Boolean
    abstract override val controlFlowGraphReference: CfirControlFlowGraphReference?
    abstract override val typeParameters: List<CfirTypeParameter>
    abstract override val symbol: CfirPatternVariableSymbol
    abstract override val returnTypeRef: CfirTypeRef
    /**
     * 该 pattern 含有由本声明 owner 管理的 binding initializer 语义引用。
     * 浅拷贝必须由调用方显式提供独立 pattern，避免两个 owner 竞争同一 binding。
     */
    abstract val pattern: CfirPattern

    abstract override fun patternTreeRoot(): org.cangnova.cangjie.cfir.CfirElement
    abstract override fun validatePatternTreeRoot(newPatternTreeRoot: org.cangnova.cangjie.cfir.CfirElement)
    abstract override fun replacePatternTreeRoot(newPatternTreeRoot: org.cangnova.cangjie.cfir.CfirElement)

    /** 访问本节点拥有的完整来源子图；独立于 ordinary visitor 的语法子树。 */
    @CfirImplementationDetail
    override fun <R, D> acceptSourceChildren(
        visitor: CfirVisitor<R, D>,
        data: D,
    ) {
        annotations.forEach { it.accept(visitor, data) }
        status.accept(visitor, data)
        initializer?.accept(visitor, data)
        controlFlowGraphReference?.accept(visitor, data)
        typeParameters.forEach { it.accept(visitor, data) }
        returnTypeRef.accept(visitor, data)
        pattern.accept(visitor, data)
    }

    override fun <R, D> accept(
        visitor: CfirVisitor<R, D>,
        data: D,
    ): R = visitor.visitPatternVariable(this, data)

    @Suppress("UNCHECKED_CAST")
    override fun <E : CfirElement, D> transform(
        transformer: CfirTransformer<D>,
        data: D,
    ): E = transformer.transformPatternVariable(this, data) as E

    @CfirImplementationDetail
    abstract override fun replaceSource(newSource: CjSourceElement?)

    abstract override fun replaceAnnotations(newAnnotations: List<CfirAnnotation>)

    abstract override fun replaceDeprecationsProvider(newDeprecationsProvider: DeprecationsProvider)

    abstract override fun replaceDispatchReceiverType(newDispatchReceiverType: ConeSimpleCangJieType?)

    abstract override fun replaceStatus(newStatus: CfirDeclarationStatus)

    abstract override fun replaceInitializer(newInitializer: CfirExpression?)

    abstract override fun replaceControlFlowGraphReference(newControlFlowGraphReference: CfirControlFlowGraphReference?)

    abstract override fun replaceReturnTypeRef(newReturnTypeRef: CfirTypeRef)

    abstract fun replacePattern(newPattern: CfirPattern)

    abstract override fun <D> transformAnnotations(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirPatternVariable

    abstract override fun <D> transformStatus(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirPatternVariable

    abstract override fun <D> transformInitializer(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirPatternVariable

    abstract override fun <D> transformTypeParameters(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirPatternVariable

    abstract override fun <D> transformReturnTypeRef(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirPatternVariable

    abstract fun <D> transformPattern(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirPatternVariable
}
