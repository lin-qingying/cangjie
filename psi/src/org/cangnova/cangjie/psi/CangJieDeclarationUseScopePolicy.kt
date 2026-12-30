package org.cangnova.cangjie.psi

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.LocalSearchScope
import com.intellij.psi.search.SearchScope
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.lexer.CjTokens
import org.cangnova.cangjie.psi.psiUtil.containingTypeStatement

/**
 * 仓颉声明级 use-scope 统一策略。
 *
 * Kotlin analysis 的 `find usages`、`references search`、导航入口都依赖同一套声明作用域语义。
 * 仓颉这里不能把这套规则散落在不同 PSI 类里各自维护，否则：
 * 1. `CjNamedDeclaration`、模式变量、模式绑定会出现搜索边界不一致；
 * 2. `cj-references` 无法稳定复用 `useScope` 作为正式搜索入口；
 * 3. 后续 generated usages 测试很难把作用域语义收敛成主真相。
 *
 * 因此这里将“局部声明 / 私有声明 / 成员声明”的 use-scope 规则抽成统一策略，
 * 由具名声明与模式变量共同复用。
 */
internal fun computeCangJieDeclarationUseScope(
    declaration: CjDeclaration,
    defaultScope: SearchScope,
): SearchScope {
    val enclosingBlock = CjPsiUtil.getEnclosingElementForLocalDeclaration(declaration, false)
    if (enclosingBlock != null) {
        return LocalSearchScope(enclosingBlock)
    }

    val modifierOwner = declaration as? CjModifierListOwner
    if (modifierOwner?.hasModifier(CjTokens.PRIVATE_KEYWORD) == true) {
        val containingClass = PsiTreeUtil.getParentOfType(
            declaration,
            CjTypeStatement::class.java,
        )

        if (containingClass != null) {
            return LocalSearchScope(containingClass)
        }

        val file = declaration.getContainingCjFile()
        if (declaration is CjTypeStatement) {
            val searchScope = GlobalSearchScope.getScopeRestrictedByFileTypes(
                GlobalSearchScope.allScope(declaration.project),
                CangJieFileType.INSTANCE,
            )

            val fileScope: SearchScope = GlobalSearchScope.fileScope(file)
            val nonCangJieScope: SearchScope = GlobalSearchScope.notScope(searchScope)
            return fileScope.union(nonCangJieScope)
        }

        return LocalSearchScope(file)
    }

    var scope = defaultScope
    declaration.containingTypeStatement?.let { containingType ->
        scope = scope.intersectWith(containingType.useScope)
    }

    return scope
}

/**
 * 仓颉模式绑定（[CjBindingPattern]、[CjTypePattern]、[CjVarOrEnumPattern]）的统一 use-scope 策略。
 *
 * - 属于 [CjPatternVariable] 时，委托变量声明的 use-scope（区分顶层/private/局部块）；
 * - 属于 `match` 分支、`for` 循环或 `if/while let` 条件时，收窄到对应宿主可见范围的 [LocalSearchScope]，
 *   避免局部模式绑定退化为全项目 [GlobalSearchScope]。
 */
internal fun computeCangJiePatternUseScope(
    pattern: CjCasePatternElement,
    defaultScope: SearchScope,
): SearchScope {
    var owner = pattern.parent
    while (owner is CjCasePatternElement) {
        owner = owner.parent
    }

    return when (owner) {
        is CjPatternVariable -> {
            owner.useScope
        }

        is CjMatchEntry -> {
            LocalSearchScope(owner)
        }

        is CjForExpression -> {
            val targets = listOfNotNull(owner.patternGuard, owner.body)
            if (targets.isEmpty()) LocalSearchScope(owner) else LocalSearchScope(targets.toTypedArray())
        }

        is CjLetExpression -> {
            computeLetPatternUseScope(owner, defaultScope)
        }

        else -> {
            val enclosingBlock = PsiTreeUtil.getParentOfType(pattern, CjBlockExpression::class.java, true)
            if (enclosingBlock != null) LocalSearchScope(enclosingBlock) else defaultScope
        }
    }
}

/**
 * 计算 `if (let ... <- ...)` / `while (let ... <- ...)` 条件中模式绑定的可见作用域。
 */
private fun computeLetPatternUseScope(
    letExpression: CjLetExpression,
    defaultScope: SearchScope,
): SearchScope {
    var current = letExpression.parent
    while (current != null) {
        when (current) {
            is CjIfExpression -> {
                val targets = listOfNotNull(current.condition, current.then)
                return if (targets.isEmpty()) LocalSearchScope(current) else LocalSearchScope(targets.toTypedArray())
            }

            is CjWhileExpression -> {
                val targets = listOfNotNull(current.condition, current.body)
                return if (targets.isEmpty()) LocalSearchScope(current) else LocalSearchScope(targets.toTypedArray())
            }

            is CjBlockExpression -> {
                return LocalSearchScope(current)
            }

            is CjDeclaration -> {
                break
            }
        }
        current = current.parent
    }
    val enclosingBlock = PsiTreeUtil.getParentOfType(letExpression, CjBlockExpression::class.java, true)
    return if (enclosingBlock != null) LocalSearchScope(enclosingBlock) else defaultScope
}
