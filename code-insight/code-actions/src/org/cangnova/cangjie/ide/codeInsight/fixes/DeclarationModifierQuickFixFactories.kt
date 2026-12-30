package org.cangnova.cangjie.ide.codeInsight.fixes

import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.ModPsiUpdater
import com.intellij.modcommand.Presentation
import com.intellij.psi.PsiElement
import org.cangnova.cangjie.analysis.api.cfir.diagnostics.CaCfirDiagnostic
import org.cangnova.cangjie.codeinsight.api.applicators.fixes.CangJieQuickFixFactory
import org.cangnova.cangjie.descriptors.Visibilities
import org.cangnova.cangjie.descriptors.Visibility
import org.cangnova.cangjie.lexer.CjKeywordToken
import org.cangnova.cangjie.lexer.CjTokens
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CjCallableDeclaration
import org.cangnova.cangjie.psi.psiUtil.addModifier

/**
 * 声明关系诊断的修饰符修复。访问级别来自诊断的父成员契约，不能用固定 public 代替。
 * WeakVisibility 也可能锚在 extend 类型上，此时没有可直接修改的本地成员，不生成类型修复。
 */
object DeclarationModifierQuickFixFactories {
    val cannotWeakenAccessPrivilege: CangJieQuickFixFactory.ModCommandBased<CaCfirDiagnostic.CannotWeakenAccessPrivilege> =
        CangJieQuickFixFactory.ModCommandBased { diagnostic ->
            visibilityFixes(diagnostic.psi, diagnostic.baseMemberName, diagnostic.baseVisibility)
        }

    val weakVisibility: CangJieQuickFixFactory.ModCommandBased<CaCfirDiagnostic.WeakVisibility> =
        CangJieQuickFixFactory.ModCommandBased { diagnostic ->
            visibilityFixes(diagnostic.psi, diagnostic.baseMemberName, diagnostic.baseVisibility)
        }

    /** 同一诊断承载实例 override 与静态 redef 缺少目标两种情况，按实际关键字生成动作。 */
    val nothingToOverride: CangJieQuickFixFactory.ModCommandBased<CaCfirDiagnostic.NothingToOverride> =
        CangJieQuickFixFactory.ModCommandBased { diagnostic ->
            val declaration = diagnostic.psi
            listOf(CjTokens.OVERRIDE_KEYWORD, CjTokens.REDEF_KEYWORD)
                .filter { declaration.hasModifier(it) }
                .map { token -> RemoveModifierQuickFix(declaration, token, "Remove modifier '${token.value}'") }
        }

    /** 非可继承 class 中的 open 成员没有动态派发契约，移除被忽略的 open。 */
    val ignoreOpen: CangJieQuickFixFactory.ModCommandBased<CaCfirDiagnostic.IgnoreOpen> =
        CangJieQuickFixFactory.ModCommandBased { diagnostic ->
            val declaration = diagnostic.psi.containingCallableDeclaration()
            if (declaration == null || !declaration.hasModifier(CjTokens.OPEN_KEYWORD)) {
                emptyList()
            } else {
                listOf(RemoveModifierQuickFix(declaration, CjTokens.OPEN_KEYWORD, "Remove modifier 'open'"))
            }
        }

    private fun visibilityFixes(
        psi: PsiElement,
        memberName: Name,
        visibility: Visibility,
    ): List<ChangeVisibilityQuickFix> {
        val declaration = psi.containingCallableDeclaration() ?: return emptyList()
        if (declaration.name != memberName.asString()) return emptyList()
        val token =
            when (visibility) {
                Visibilities.Public -> CjTokens.PUBLIC_KEYWORD
                Visibilities.Protected -> CjTokens.PROTECTED_KEYWORD
                Visibilities.Internal -> CjTokens.INTERNAL_KEYWORD
                Visibilities.Private -> CjTokens.PRIVATE_KEYWORD
                else -> return emptyList()
            }
        if (declaration.hasModifier(token)) return emptyList()
        return listOf(ChangeVisibilityQuickFix(declaration, token))
    }

    private fun PsiElement.containingCallableDeclaration(): CjCallableDeclaration? =
        generateSequence(this) { it.parent }.filterIsInstance<CjCallableDeclaration>().firstOrNull()
}

/** 修改访问修饰符时复用 PSI 的互斥替换规则，保留成员的签名、其它修饰符及实现。 */
internal class ChangeVisibilityQuickFix(
    declaration: CjCallableDeclaration,
    private val visibilityToken: CjKeywordToken,
) : CangJiePsiUpdateQuickFix<CjCallableDeclaration>(declaration, RemoveModifierQuickFix.FAMILY_NAME) {
    override fun getPresentation(
        context: ActionContext,
        element: CjCallableDeclaration,
    ): Presentation? =
        if (element.hasModifier(visibilityToken)) {
            null
        } else {
            Presentation.of("Change visibility to '${visibilityToken.value}'")
        }

    override fun invoke(
        context: ActionContext,
        element: CjCallableDeclaration,
        updater: ModPsiUpdater,
    ) {
        addModifier(element, visibilityToken)
    }
}
