package org.cangnova.cangjie.idea.search.ideaExtensions

import com.intellij.codeInsight.TargetElementEvaluatorEx
import com.intellij.codeInsight.TargetElementEvaluatorEx2
import com.intellij.codeInsight.TargetElementUtil
import com.intellij.codeInsight.TargetElementUtilExtender
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiReference
import com.intellij.psi.impl.source.resolve.reference.impl.PsiMultiReference
import org.cangnova.cangjie.idea.references.CjReference
import org.cangnova.cangjie.idea.references.unwrappedTargets
import org.cangnova.cangjie.lexer.CjTokens
import org.cangnova.cangjie.psi.CangJieReferenceProvidersService
import org.cangnova.cangjie.psi.CjCatchParameter
import org.cangnova.cangjie.psi.CjCommandTypePattern
import org.cangnova.cangjie.psi.CjNamedPattern
import org.cangnova.cangjie.psi.CjParameter
import org.cangnova.cangjie.psi.CjTryResource

/** 平台导航消费规范声明决议，模式语法节点不能凭名字被当成变量声明。 */
class CangJieTargetElementEvaluator : TargetElementEvaluatorEx2(), TargetElementEvaluatorEx, TargetElementUtilExtender {
    override fun getAdditionalDefinitionSearchFlags(): Int = 0

    override fun getAdditionalReferenceSearchFlags(): Int = 0

    override fun getAllAdditionalFlags(): Int = 0

    /** 先消费真实声明决议，资源名的内部 parameter 不能成为平台导航身份。 */
    override fun getNamedElement(element: PsiElement): PsiElement? =
        CangJieReferenceProvidersService.getInstance(element.project).getNamedDeclarationTarget(element)

    override fun isAcceptableNamedParent(parent: PsiElement): Boolean =
        when (parent) {
            // 平台在声明决议缺失时也不能把资源的语法包装参数发布为形参。
            is CjParameter -> {
                parent.parent !is CjTryResource && super.isAcceptableNamedParent(parent)
            }

            is CjNamedPattern, is CjCatchParameter, is CjCommandTypePattern, is CjTryResource -> {
                CangJieReferenceProvidersService.getInstance(parent.project).getNamedDeclarationTarget(parent) === parent
            }

            else -> {
                super.isAcceptableNamedParent(parent)
            }
        }

    override fun getElementByReference(
        ref: PsiReference,
        flags: Int,
    ): PsiElement? {
        if (!ref.isCangJieReference() || flags and TargetElementUtil.REFERENCED_ELEMENT_ACCEPTED == 0) return null
        val target = ref.unwrappedTargets.singleOrNull() ?: return null
        // 宏展开片段中的规范声明目标已由引用语义解析确立；无法通过声明服务重解析时保留该规范目标，避免回退到宏调用锚点。
        return CangJieReferenceProvidersService.getInstance(target.project).getNamedDeclarationTarget(target) ?: target
    }

    override fun getTargetCandidates(ref: PsiReference): Collection<PsiElement>? =
        if (ref.isCangJieReference()) ref.unwrappedTargets else super.getTargetCandidates(ref)

    private fun PsiReference.isCangJieReference(): Boolean =
        this is CjReference || (this is PsiMultiReference && references.any { it is CjReference })

    override fun isIdentifierPart(
        file: PsiFile,
        text: CharSequence,
        offset: Int,
    ): Boolean =
        file.findElementAt(offset)?.node?.elementType in
            setOf(
                CjTokens.IDENTIFIER,
                CjTokens.FIELD_IDENTIFIER,
                CjTokens.INIT_KEYWORD,
            )
}
