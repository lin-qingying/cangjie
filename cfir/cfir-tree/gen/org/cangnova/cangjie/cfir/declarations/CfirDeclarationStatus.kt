

// 本文件由生成器自动生成。参见 cfir/cfir-tree/tree-generator/Readme.md.
// 请勿手动修改。

package org.cangnova.cangjie.cfir.declarations

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.CfirImplementationDetail
import org.cangnova.cangjie.cfir.visitors.CfirTransformer
import org.cangnova.cangjie.cfir.visitors.CfirVisitor
import org.cangnova.cangjie.descriptors.Modality
import org.cangnova.cangjie.descriptors.Visibility
import org.cangnova.cangjie.source.CjSourceElement

/**
 * Generated from: [org.cangnova.cangjie.cfir.tree.generator.CfirTree.declarationStatus]
 */
interface CfirDeclarationStatus : CfirElement {
    override val source: CjSourceElement?
    val visibility: Visibility
    val modality: Modality?
    val visibilityExplicitness: CfirModifierExplicitness
    val modalityExplicitness: CfirModifierExplicitness
    val bodyPresence: CfirBodyPresence
    val isDeclarationFile: Boolean
    val isVisibilityExplicit: Boolean
    val isModalityExplicit: Boolean
    val isAbstractExplicit: Boolean
    val isOverride: Boolean
    val isOperator: Boolean
    val isStatic: Boolean
    val isConst: Boolean
    val isMut: Boolean
    val isUnsafe: Boolean
    val isForeign: Boolean
    val isC: Boolean
    val isCommon: Boolean
    val isFromCommonPart: Boolean
    val isSpecific: Boolean
    val isCommonWithDefault: Boolean
    val isRedef: Boolean
    val isDefault: Boolean
    val isAbstract: Boolean
    val isOpen: Boolean
    val isSealed: Boolean

    /** 访问本节点拥有的完整来源子图；独立于 ordinary visitor 的语法子树。 */
    @CfirImplementationDetail
    override fun <R, D> acceptSourceChildren(
        visitor: CfirVisitor<R, D>,
        data: D,
    ) {
    }

    override fun <R, D> accept(
        visitor: CfirVisitor<R, D>,
        data: D,
    ): R = visitor.visitDeclarationStatus(this, data)

    @Suppress("UNCHECKED_CAST")
    override fun <E : CfirElement, D> transform(
        transformer: CfirTransformer<D>,
        data: D,
    ): E = transformer.transformDeclarationStatus(this, data) as E

    @CfirImplementationDetail
    override fun replaceSource(newSource: CjSourceElement?)
}
