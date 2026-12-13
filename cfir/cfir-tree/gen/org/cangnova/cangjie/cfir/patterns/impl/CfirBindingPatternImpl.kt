

// 本文件由生成器自动生成。参见 cfir/cfir-tree/tree-generator/Readme.md.
// 请勿手动修改。

@file:Suppress("DuplicatedCode")

package org.cangnova.cangjie.cfir.patterns.impl

import org.cangnova.cangjie.cfir.CfirImplementationDetail
import org.cangnova.cangjie.cfir.declarations.CfirPatternBindingVariable
import org.cangnova.cangjie.cfir.expressions.CfirConstantValue
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.patterns.CfirBindingPattern
import org.cangnova.cangjie.cfir.patterns.CfirPattern
import org.cangnova.cangjie.cfir.patterns.CfirPatternTreeOwner
import org.cangnova.cangjie.cfir.patterns.isPatternTreeRootRestoreInProgress
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.visitors.CfirTransformer
import org.cangnova.cangjie.cfir.visitors.CfirVisitor
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.source.CjSourceElement

class CfirBindingPatternImpl @CfirImplementationDetail constructor(
    override var source: CjSourceElement?,
    override var semanticTypeRef: CfirTypeRef?,
    override val constantValues: MutableList<CfirConstantValue>,
    override var contextExpression: CfirExpression?,
    override val name: Name,
    override var typeRef: CfirTypeRef?,
    bindingVariable: CfirPatternBindingVariable?,
    nestedPattern: CfirPattern?,
) : CfirBindingPattern() {
    override var patternTreeOwner: CfirPatternTreeOwner? = null
        private set(value) {
            if (org.cangnova.cangjie.cfir.patterns.isPatternTreeRootRestoreInProgress()) {
                field = value
            } else {
                org.cangnova.cangjie.cfir.patterns.validatePatternTreeNodeOwnerChange(this, field, value)
                field = value
            }
        }
    override var bindingVariable: CfirPatternBindingVariable? = bindingVariable
        private set(value) {
            if (isPatternTreeRootRestoreInProgress()) {
                field = value
                return
            }
            val owner = patternTreeOwner
            val previousTree = owner?.let { org.cangnova.cangjie.cfir.patterns.capturePatternTree(it.patternTreeRoot()) }
            val previousValue = field
            field = value
            try {
                if (owner != null) {
                    org.cangnova.cangjie.cfir.patterns.reconcilePatternTree(owner, previousTree!!, owner.patternTreeRoot())
                } else {
                    org.cangnova.cangjie.cfir.patterns.validateDetachedPatternTree(this)
                }
            } catch (failure: Throwable) {
                field = previousValue
                throw failure
            }
        }
    override var nestedPattern: CfirPattern? = nestedPattern
        private set(value) {
            if (isPatternTreeRootRestoreInProgress()) {
                field = value
                return
            }
            val owner = patternTreeOwner
            val previousTree = owner?.let { org.cangnova.cangjie.cfir.patterns.capturePatternTree(it.patternTreeRoot()) }
            val previousValue = field
            field = value
            try {
                if (owner != null) {
                    org.cangnova.cangjie.cfir.patterns.reconcilePatternTree(owner, previousTree!!, owner.patternTreeRoot())
                } else {
                    org.cangnova.cangjie.cfir.patterns.validateDetachedPatternTree(this)
                }
            } catch (failure: Throwable) {
                field = previousValue
                throw failure
            }
        }

    override fun <R, D> acceptChildren(visitor: CfirVisitor<R, D>, data: D) {
        semanticTypeRef?.accept(visitor, data)
        typeRef?.accept(visitor, data)
        bindingVariable?.accept(visitor, data)
        nestedPattern?.accept(visitor, data)
    }

    override fun <D> transformChildren(transformer: CfirTransformer<D>, data: D): CfirBindingPatternImpl {
        transformSemanticTypeRef(transformer, data)
        transformTypeRef(transformer, data)
        transformBindingVariable(transformer, data)
        transformNestedPattern(transformer, data)
        return this
    }

    override fun <D> transformSemanticTypeRef(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirBindingPatternImpl {
        semanticTypeRef = semanticTypeRef?.transform(transformer, data)
        return this
    }

    override fun <D> transformTypeRef(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirBindingPatternImpl {
        typeRef = typeRef?.transform(transformer, data)
        return this
    }

    override fun <D> transformBindingVariable(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirBindingPatternImpl {
        if (isPatternTreeRootRestoreInProgress()) {
            bindingVariable = bindingVariable?.transform(transformer, data)
            return this
        }
        val owner = patternTreeOwner
        val previousTree = owner?.let { org.cangnova.cangjie.cfir.patterns.capturePatternTree(it.patternTreeRoot()) }
        try {
            bindingVariable = bindingVariable?.transform(transformer, data)
        } finally {
            if (owner != null) {
                org.cangnova.cangjie.cfir.patterns.reconcilePatternTree(owner, previousTree!!, owner.patternTreeRoot())
            } else {
                org.cangnova.cangjie.cfir.patterns.validateDetachedPatternTree(this)
            }
        }
        return this
    }

    override fun <D> transformNestedPattern(
        transformer: CfirTransformer<D>,
        data: D,
    ): CfirBindingPatternImpl {
        if (isPatternTreeRootRestoreInProgress()) {
            nestedPattern = nestedPattern?.transform(transformer, data)
            return this
        }
        val owner = patternTreeOwner
        val previousTree = owner?.let { org.cangnova.cangjie.cfir.patterns.capturePatternTree(it.patternTreeRoot()) }
        try {
            nestedPattern = nestedPattern?.transform(transformer, data)
        } finally {
            if (owner != null) {
                org.cangnova.cangjie.cfir.patterns.reconcilePatternTree(owner, previousTree!!, owner.patternTreeRoot())
            } else {
                org.cangnova.cangjie.cfir.patterns.validateDetachedPatternTree(this)
            }
        }
        return this
    }

    @CfirImplementationDetail
    override fun replaceSource(newSource: CjSourceElement?) {
        source = newSource
    }

    override fun replaceSemanticTypeRef(newSemanticTypeRef: CfirTypeRef?) {
        semanticTypeRef = newSemanticTypeRef
    }

    override fun replaceConstantValues(newConstantValues: List<CfirConstantValue>) {
        if (constantValues === newConstantValues) return
        constantValues.clear()
        constantValues.addAll(newConstantValues)
    }

    override fun replaceContextExpression(newContextExpression: CfirExpression?) {
        contextExpression = newContextExpression
    }

    override fun replacePatternTreeOwner(newPatternTreeOwner: CfirPatternTreeOwner?) {
        patternTreeOwner = newPatternTreeOwner
    }

    override fun replaceTypeRef(newTypeRef: CfirTypeRef?) {
        typeRef = newTypeRef
    }

    override fun replaceBindingVariable(newBindingVariable: CfirPatternBindingVariable?) {
        bindingVariable = newBindingVariable
    }

    override fun replaceNestedPattern(newNestedPattern: CfirPattern?) {
        nestedPattern = newNestedPattern
    }
}
