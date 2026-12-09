

package org.cangnova.cangjie.analysis.low.level.api.cfir.file.structure

import com.intellij.psi.PsiElement
import org.cangnova.cangjie.*
import org.cangnova.cangjie.analysis.low.level.api.cfir.element.builder.DuplicatedCfirSourceElementsException
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.isErrorElement
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.builder.toCompoundAssignName
import org.cangnova.cangjie.cfir.declarations.CfirPatternBindingVariable
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameter
import org.cangnova.cangjie.cfir.expressions.*
import org.cangnova.cangjie.cfir.expressions.builder.buildLiteralExpression
import org.cangnova.cangjie.cfir.patterns.CfirBindingPattern
import org.cangnova.cangjie.cfir.patterns.CfirEnumPattern
import org.cangnova.cangjie.cfir.patterns.CfirTypePattern
import org.cangnova.cangjie.cfir.patterns.CfirVarOrEnumPattern
import org.cangnova.cangjie.cfir.patterns.simpleVariableBindingOrNull
import org.cangnova.cangjie.cfir.references.*
import org.cangnova.cangjie.cfir.types.*
import org.cangnova.cangjie.cfir.types.impl.CfirResolvedTypeRefImpl
import org.cangnova.cangjie.cfir.visitors.CfirVisitor
import org.cangnova.cangjie.lexer.CjTokens
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.name.OperatorConventions
import org.cangnova.cangjie.psi.*
import org.cangnova.cangjie.psi.psiUtil.findDescendantOfType
import org.cangnova.cangjie.name.OperatorNameConventions
import org.cangnova.cangjie.source.CjFakeSourceElementKind
import org.cangnova.cangjie.source.CjPsiSourceElement
import org.cangnova.cangjie.source.CjRealSourceElementKind
import org.cangnova.cangjie.source.CjSourceElement
import org.cangnova.cangjie.source.psi
import org.cangnova.cangjie.source.toCjPsiSourceElement

/**
 * 遍历 CFIR 子树并记录 PSI 元素到 CFIR 元素的映射。
 */
internal open class CfirElementsRecorder : CfirVisitor<Unit, MutableMap<CjElement, CfirElement>>() {

    /**
     * Note: generally, each CFIR element with a `CjRealPsiSourceElement` source should be mapped to a unique PSI element.
     * If multiple CFIR elements have the same real source PSI element, it is probably a bug in Raw CFIR building code.
     */
    private fun cache(psi: CjElement, fir: CfirElement, cache: MutableMap<CjElement, CfirElement>) {
        val existingCfir = cache[psi]
        if (existingCfir != null && existingCfir !== fir) {
            when {
                existingCfir is CfirTypeRef && fir is CfirTypeRef && psi is CjTypeReference -> {
                    // CfirTypeRefs are often created during resolve
                    // a lot of them with have the same source
                    // we want to take the most "resolved one" here
                    if (fir is CfirResolvedTypeRefImpl && existingCfir !is CfirResolvedTypeRefImpl) {
                        cache[psi] = fir
                    }
                }
                existingCfir.isErrorElement && !fir.isErrorElement -> {
                    // TODO better handle error elements
                    // but for now just take first non-error one if such exist
                    cache[psi] = fir
                }
                existingCfir.isErrorElement || fir.isErrorElement -> {
                    // do nothing and maybe upgrade to a non-error element in the branch above in the future
                }
                else -> {
                    if (DuplicatedCfirSourceElementsException.IS_ENABLED) {
                        throw DuplicatedCfirSourceElementsException(existingCfir, fir, psi)
                    }
                }
            }
        }
        if (existingCfir == null) {
            cache[psi] = fir
        }
    }

    /**
     * 默认记录当前元素锚点并继续访问子元素。
     */
    override fun visitElement(element: CfirElement, data: MutableMap<CjElement, CfirElement>) {
        cacheElement(element, data)
        element.acceptChildren(this, data)
    }

    /** 惰性块尚无可记录的源码节点，必须在函数体解析后建立内部映射。 */
    override fun visitLazyBlock(lazyBlock: CfirLazyBlock, data: MutableMap<CjElement, CfirElement>) = Unit

    /**
     * 记录 where/type constraint 中 subject 名称到类型参数声明的映射。
     */
    override fun visitTypeParameter(typeParameter: CfirTypeParameter, data: MutableMap<CjElement, CfirElement>) {
        for (bound in typeParameter.bounds) {
            val boundPsi = (bound.source as? CjPsiSourceElement)?.psi
            val constraintSubject = (boundPsi?.parent as? CjTypeConstraint)?.subjectTypeParameterName ?: continue
            cache(constraintSubject, typeParameter, data)
        }
        super.visitTypeParameter(typeParameter, data)
    }

    /**
     * 记录赋值左侧 PSI 到 assignment CFIR 节点的写入语义映射。
     */
    override fun visitAssignment(assignment: CfirAssignment, data: MutableMap<CjElement, CfirElement>) {
        // 对标 Kotlin 的 write-mapping 语义：赋值左侧命中赋值节点本身。
        val lValuePsi = (assignment.lValue.source as? CjPsiSourceElement)?.psi as? CjElement
        lValuePsi?.let { cache(it, assignment, data) }
        visitElement(assignment, data)
    }

    /**
     * 记录 literal expression，并为负数字面量补充常量子节点到转换后 literal 的映射。
     */
    override fun visitLiteralExpression(literalExpression: CfirLiteralExpression, data: MutableMap<CjElement, CfirElement>) {
        cacheElement(literalExpression, data)
        literalExpression.annotations.forEach {
            it.accept(this, data)
        }
        // CjPrefixExpression(-, CjConstExpression(n)) is represented as CfirLiteralExpression(-n) with converted constant value.
        // If one queries CFIR for CjConstExpression, we still return CfirLiteralExpression(-n) even though its source is CjPrefixExpression.
        // Here, we cache CfirLiteralExpression(n) for CjConstExpression(n) to make everything natural and intuitive!
        if (literalExpression.isConverted) {
            literalExpression.kind.reverseConverted(literalExpression)?.let { cacheElement(it, data) }
        }
    }

    /**
     * 记录 binding pattern 到语义绑定变量，并继续访问类型、变量和嵌套 pattern。
     */
    override fun visitBindingPattern(bindingPattern: CfirBindingPattern, data: MutableMap<CjElement, CfirElement>) {
        bindingPattern.typeRef?.accept(this, data)
        bindingPattern.bindingVariable?.accept(this, data)
        bindingPattern.nestedPattern?.accept(this, data)
        recordPatternBindingVariable(bindingPattern, bindingPattern.bindingVariable, data)
    }

    /**
     * 记录 var/enum pattern 到语义绑定变量。
     */
    override fun visitVarOrEnumPattern(varOrEnumPattern: CfirVarOrEnumPattern, data: MutableMap<CjElement, CfirElement>) {
        varOrEnumPattern.bindingVariable?.accept(this, data)
        recordPatternBindingVariable(varOrEnumPattern, varOrEnumPattern.bindingVariable, data)
    }

    /** enum root 保留模式语义，名字 child 映射实际 constructor reference，不发布变量声明。 */
    override fun visitEnumPattern(enumPattern: CfirEnumPattern, data: MutableMap<CjElement, CfirElement>) {
        visitElement(enumPattern, data)
        val psi = enumPattern.anchorPsi
        val reference = when (psi) {
            is CjEnumPattern -> when (val expression = psi.expression) {
                is CjDotQualifiedExpression -> expression.selectorExpression as? CjSimpleNameExpression
                is CjSimpleNameExpression -> expression
                else -> null
            }
            is CjVarOrEnumPattern -> psi.reference
            else -> null
        }
        val constructorReference = enumPattern.constructorReference
        if (reference != null && constructorReference != null) {
            val expression = data[reference] as? CfirResolvable
            if (expression?.calleeReference === constructorReference) {
                data[reference] = constructorReference
            } else {
                cache(reference, constructorReference, data)
            }
        }
    }

    /**
     * Type 的绑定属于真实 inner；外层语法映射与 inner 的名字/类型遍历分别保留。
     */
    override fun visitTypePattern(typePattern: CfirTypePattern, data: MutableMap<CjElement, CfirElement>) {
        typePattern.typeRef.accept(this, data)
        typePattern.nestedPattern.accept(this, data)
        // 派生 returnTypeRef 可能复用同一模式 source；完成 children 后再登记规范 binder，
        // 防止该类型节点覆盖模式/名字的声明身份。type child 仍保留自己的独立映射。
        recordPatternBindingVariable(typePattern, typePattern.nestedPattern.simpleVariableBindingOrNull(), data)
    }

    //@formatter:off
    /** 引用节点没有直接 PSI 到 CFIR 映射需求。 */
    override fun visitReference(reference: CfirReference, data: MutableMap<CjElement, CfirElement>) {}
    /** 控制流图引用节点没有直接 PSI 到 CFIR 映射需求。 */
    override fun visitControlFlowGraphReference(controlFlowGraphReference: CfirControlFlowGraphReference, data: MutableMap<CjElement, CfirElement>) {}
    /** 命名引用节点没有直接 PSI 到 CFIR 映射需求。 */
    override fun visitNamedReference(namedReference: CfirNamedReference, data: MutableMap<CjElement, CfirElement>) {}
    /** this 引用节点没有直接 PSI 到 CFIR 映射需求。 */
    override fun visitThisReference(thisReference: CfirThisReference, data: MutableMap<CjElement, CfirElement>) {}
    //@formatter:on

    /**
     * 记录错误类型引用，并保留其 qualifier 与 delegated type ref 映射。
     */
    override fun visitErrorTypeRef(errorTypeRef: CfirErrorTypeRef, data: MutableMap<CjElement, CfirElement>) {
        super.visitResolvedTypeRef(errorTypeRef, data)
        recordTypeQualifiers(errorTypeRef, data)
        errorTypeRef.delegatedTypeRef?.accept(this, data)
    }

    /**
     * 记录已解析类型引用，并为多段 qualifier 补充映射。
     */
    override fun visitResolvedTypeRef(resolvedTypeRef: CfirResolvedTypeRef, data: MutableMap<CjElement, CfirElement>) {
        super.visitResolvedTypeRef(resolvedTypeRef, data)
        recordTypeQualifiers(resolvedTypeRef, data)
        resolvedTypeRef.delegatedTypeRef?.accept(this, data)
    }

    /**
     * user type ref 自身不直接缓存，只继续访问子节点。
     */
    override fun visitUserTypeRef(userTypeRef: CfirUserTypeRef, data: MutableMap<CjElement, CfirElement>) {
        userTypeRef.acceptChildren(this, data)
    }

    /**
     * option type ref 自身不直接缓存，只继续访问子节点。
     */
    override fun visitOptionTypeRef(optionTypeRef: CfirOptionTypeRef, data: MutableMap<CjElement, CfirElement>) {
        optionTypeRef.acceptChildren(this, data)
    }

    /**
     * 将 CFIR 元素的 anchor PSI 写入映射缓存。
     */
    protected fun cacheElement(element: CfirElement, cache: MutableMap<CjElement, CfirElement>) {
        val psi = element.anchorPsi as? CjElement ?: return
        cache(psi, element, cache)
    }

    /**
     * 直接查询 leaf 时仍登记其规范模式及名字 child，与访问 pattern owner 的记录规则一致。
     * 官方 VarPattern.varDecl 的身份是内部绑定变量，模式容器不替代该声明。
     */
    override fun visitPatternBindingVariable(
        patternBindingVariable: CfirPatternBindingVariable,
        data: MutableMap<CjElement, CfirElement>,
    ) {
        visitElement(patternBindingVariable, data)
        val psi = patternBindingVariable.source?.psi as? org.cangnova.cangjie.psi.CjNamedPattern ?: return
        recordNamedPatternBinding(psi, patternBindingVariable, data)
    }

    private fun recordNamedPatternBinding(
        psi: CjElement,
        variable: CfirPatternBindingVariable,
        cache: MutableMap<CjElement, CfirElement>,
    ) {
        cache[psi] = variable
        val nameExpression = when (psi) {
            is CjBindingPattern -> psi.expression
            is CjTypePattern -> psi.reference
            is CjVarOrEnumPattern -> psi.reference
            else -> null
        }
        nameExpression?.let { cache(it, variable, cache) }
    }

    private fun recordPatternBindingVariable(
        pattern: CfirElement,
        bindingVariable: CfirPatternBindingVariable?,
        cache: MutableMap<CjElement, CfirElement>,
    ) {
        val psi = pattern.anchorPsi as? CjElement ?: return
        val variable = bindingVariable ?: return
        // 完成 children 后登记 active binder，派生 type-ref 不覆盖模式名字的变量身份。
        recordNamedPatternBinding(psi, variable, cache)
    }

    override fun visitCatchPattern(catchPattern: org.cangnova.cangjie.cfir.patterns.CfirCatchPattern, data: MutableMap<CjElement, CfirElement>) {
        catchPattern.acceptChildren(this, data)
        recordPatternBindingVariable(catchPattern, catchPattern.nestedPattern.simpleVariableBindingOrNull(), data)
    }

    override fun visitCommandTypePattern(commandTypePattern: org.cangnova.cangjie.cfir.patterns.CfirCommandTypePattern, data: MutableMap<CjElement, CfirElement>) {
        commandTypePattern.acceptChildren(this, data)
        recordPatternBindingVariable(commandTypePattern, commandTypePattern.nestedPattern.simpleVariableBindingOrNull(), data)
    }

    override fun visitResourceVariable(resourceVariable: org.cangnova.cangjie.cfir.declarations.CfirResourceVariable, data: MutableMap<CjElement, CfirElement>) {
        visitElement(resourceVariable, data)
        val psi = resourceVariable.anchorPsi as? CjTryResource ?: return
        psi.parameter?.let { cache(it, resourceVariable, data) }
    }

    /**
     * 判断 literal 是否由负号前缀表达式转换而来。
     */
    private val CfirLiteralExpression.isConverted: Boolean
        get() {
            val cfirSourcePsi = this.source?.psi ?: return false
            return cfirSourcePsi is CjPrefixExpression && cfirSourcePsi.operationToken == CjTokens.MINUS
        }

    /**
     * 返回 converted literal 内部的原始常量表达式。
     */
    private val CfirLiteralExpression.constantExpression: CjConstantExpression?
        get() {
            val cfirSourcePsi = this.source?.psi
            return cfirSourcePsi?.findDescendantOfType()
        }

    /**
     * 为被负号折叠的 literal 构造常量子表达式对应的反向 literal。
     */
    private fun CfirLiteralKind.reverseConverted(original: CfirLiteralExpression): CfirLiteralExpression? {
        val value = original.value as? Number ?: return null
        val convertedValue: Any = when (this) {
            CfirLiteralKind.INT -> when (value) {
                is Byte -> value.toByte().unaryMinus()
                is Short -> value.toShort().unaryMinus()
                is Int -> value.toInt().unaryMinus()
                is Long -> value.toLong().unaryMinus()
                else -> return null
            }
            CfirLiteralKind.FLOAT -> when (value) {
                is Float -> value.toFloat().unaryMinus()
                is Double -> value.toDouble().unaryMinus()
                else -> return null
            }
            else -> null
        } ?: return null
        return buildLiteralExpression {
            source = original.constantExpression?.toCjPsiSourceElement()
            kind = this@reverseConverted
            this.value = convertedValue
        }.also {
            it.replaceConeTypeOrNull(original.resolvedType)
        }
    }

    /**
     * 为多段 user type qualifier 记录每个 qualifier 到 resolved type ref 的映射。
     */
    private fun recordTypeQualifiers(resolvedTypeRef: CfirResolvedTypeRef, data: MutableMap<CjElement, CfirElement>) {
        val userTypeRef = resolvedTypeRef.delegatedTypeRef as? CfirUserTypeRef ?: return
        val qualifiers = userTypeRef.qualifier
        if (qualifiers.size <= 1) return
        qualifiers.forEach { qualifier ->
            val qualifierPsi = qualifier.anchorPsi as? CjElement ?: return@forEach
            cache(qualifierPsi, resolvedTypeRef, data)
        }
    }

    companion object {
        fun recordElementsFrom(cfirElement: CfirElement, recorder: CfirElementsRecorder): Map<CjElement, CfirElement> =
            buildMap { cfirElement.accept(recorder, this) }

        /**
         * The PSI element which can be used as an anchor point for CFIR <–> PSI mapping.
         *
         * Not all fake CFIR elements might have an anhor PSI element to avoid conflict with the original source element.
         * For instance, the synthetic enum supertype would have the same psi as the class itself, so it shouldn't be used
         * as an anchor to avoid ambiguity. Clients won't expect to see the supertype type reference value instead of the [CfirClass][org.cangnova.cangjie.cfir.declarations.CfirClass]
         * by [CjClass] key.
         */
        val CfirElement.anchorPsi: PsiElement?
            get() {
                val source = source as? CjPsiSourceElement? ?: return null
                when (source.kind) {
                    CjRealSourceElementKind,
                    CjFakeSourceElementKind.ReferenceInAtomicQualifiedAccess,
                    CjFakeSourceElementKind.FromUseSiteTarget,
                        // To allow type retrieval from erroneous typealias even though it is erroneous
                    CjFakeSourceElementKind.ErroneousTypealiasExpansion,
                        // For secondary constructors without explicit delegated constructor call, the PSI tree always create an empty
                        // CjConstructorDelegationCall. In this case, the source in CFIR has this fake source kind.
                    CjFakeSourceElementKind.ImplicitConstructor,
                    CjFakeSourceElementKind.DanglingModifierList,
                        -> Unit

                    else if (
                            source.isSourceForSmartCasts(this) ||
                                    source.isSourceForArrayAugmentedAssign(this) ||
                                    source.isSourceForCompoundAccess(this)
                            )
                        -> Unit

                    else -> return null
                }

                return source.psi
            }

        /**
         * CFIR represents compound assignment and inc/dec operations as multiple smaller instructions. Here we choose the write operation as the
         * resolved CfirElement for binary and unary expressions. For example, the `CfirVariableAssignment` or the call to `set` or `plusAssign`
         * function, etc. This is because the write CfirElement can be used to retrieve all other information related to this compound operation.

         * On the other hand, if the PSI is the left operand of an assignment or the base expression of a unary expression, we take the read CFIR
         * element so the user of the Analysis API is able to retrieve such read calls reliably.
         */
        private fun CjSourceElement.isSourceForCompoundAccess(fir: CfirElement): Boolean {
            val psi = psi
            val parentPsi = psi?.parent
            if (kind !is CjFakeSourceElementKind.DesugaredAugmentedAssign && kind !is CjFakeSourceElementKind.DesugaredIncrementOrDecrement) {
                return false
            }
            return when {
                psi is CjBinaryExpression || psi is CjUnaryExpression -> fir.isWriteInCompoundCall()
                parentPsi is CjBinaryExpression && psi == parentPsi.left -> fir.isReadInCompoundCall()
                parentPsi is CjUnaryExpression && psi == parentPsi.baseExpression -> fir.isReadInCompoundCall()
                else -> false
            }
        }

        // After desugaring, we also have CfirBlock with the same source element.
        // We need to filter it out to map this source element to set/plusAssign call, so we check `is CfirFunctionCall`
        private fun CjSourceElement.isSourceForArrayAugmentedAssign(fir: CfirElement): Boolean {
            return kind is CjFakeSourceElementKind.DesugaredAugmentedAssign && (fir is CfirFunctionCall || fir is CfirThisReceiverExpression)
        }

        // `CfirSmartCastExpression` forward the source from the original expression,
        // and implicit receivers have fake sources pointing to a wider part of the expression.
        // Thus, `CfirElementsRecorder` may try assigning an unnecessarily wide source
        // to smart cast expressions, which will affect the
        // `org.cangnova.cangjie.idea.highlighting.highlighters.ExpressionsSmartcastHighlighter#highlightExpression`
        // function in intellij.git
        private fun CjSourceElement.isSourceForSmartCasts(fir: CfirElement) =
            (kind is CjFakeSourceElementKind.SmartCastExpression) && fir is CfirSmartCastExpression && !fir.originalExpression.isImplicitThisReceiver

        private val CfirExpression.isImplicitThisReceiver get() = this is CfirThisReceiverExpression && this.calleeReference.isImplicit

        private fun CfirElement.isReadInCompoundCall(): Boolean {
            if (this is CfirNamedAccessExpression) return true
            if (this !is CfirFunctionCall) return false
            val name = (calleeReference as? CfirResolvedNamedReference)?.name ?: getFallbackCompoundCalleeName()
            return name == OperatorNameConventions.GET
        }

        private fun CfirElement.isWriteInCompoundCall(): Boolean {
            if (this is CfirAssignment) return true
            if (this !is CfirFunctionCall) return false
            val name = (calleeReference as? CfirResolvedNamedReference)?.name ?: getFallbackCompoundCalleeName()
            return name == OperatorNameConventions.SET || name in OperatorConventions.ASSIGNMENT_OPERATIONS.values
        }

        /**
         * If the callee reference is not a [CfirResolvedNamedReference], we can get the compound callee name from the source instead. For
         * example, if the callee reference is a [CfirErrorNamedReference] with an unresolved name `plusAssign`, the operation element type from
         * the source will be `CjTokens.PLUSEQ`, which can be transformed to `plusAssign`.
         */
        private fun CfirElement.getFallbackCompoundCalleeName(): Name? {
            val psi = source.psi as? CjOperationExpression ?: return null
            val operationReference = psi.operationReference
            return operationReference.getAssignmentOperationName() ?: operationReference.referencedNameAsName
        }

        private fun CjSimpleNameExpression.getAssignmentOperationName(): Name? {
            return referencedNameElementType.toCompoundAssignName()
        }
    }
}
