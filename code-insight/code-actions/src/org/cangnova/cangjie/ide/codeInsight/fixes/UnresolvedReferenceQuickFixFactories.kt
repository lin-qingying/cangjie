@file:OptIn(org.cangnova.cangjie.analysis.api.CaExperimentalApi::class)

package org.cangnova.cangjie.ide.codeInsight.fixes

import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.ModPsiUpdater
import com.intellij.modcommand.Presentation
import com.intellij.openapi.progress.ProgressManager
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.ImportPath
import org.cangnova.cangjie.analysis.api.CaSession
import org.cangnova.cangjie.analysis.api.analyze
import org.cangnova.cangjie.analysis.api.cfir.diagnostics.CaCfirDiagnostic
import org.cangnova.cangjie.analysis.api.completion.CaCompletionCandidateStatus
import org.cangnova.cangjie.analysis.api.components.CaDiagnosticCheckerFilter
import org.cangnova.cangjie.analysis.api.components.CaTypeAccessKind
import org.cangnova.cangjie.analysis.api.diagnostics.CaSeverity
import org.cangnova.cangjie.analysis.api.resolution.successfulFunctionCallOrNull
import org.cangnova.cangjie.analysis.api.restoreType
import org.cangnova.cangjie.analysis.api.scopes.CaScope
import org.cangnova.cangjie.analysis.api.symbols.CaCallableSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaClassLikeSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaClassifierSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaDeclarationSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaNamedFunctionSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaVariableSymbol
import org.cangnova.cangjie.analysis.api.symbols.name
import org.cangnova.cangjie.analysis.api.types.CaErrorType
import org.cangnova.cangjie.codeinsight.api.applicators.fixes.CangJieQuickFixFactory
import org.cangnova.cangjie.lexer.CjTokens
import org.cangnova.cangjie.psi.CjBinaryExpression
import org.cangnova.cangjie.psi.CjCallExpression
import org.cangnova.cangjie.psi.CjDotQualifiedExpression
import org.cangnova.cangjie.psi.CjExpression
import org.cangnova.cangjie.psi.CjPsiFactory
import org.cangnova.cangjie.psi.CjReferenceExpression
import org.cangnova.cangjie.psi.CjSimpleNameExpression
import org.cangnova.cangjie.psi.CjUnaryExpression
import org.cangnova.cangjie.psi.CjUserType
import org.cangnova.cangjie.psi.psiUtil.quoteIfNeeded

/**
 * 未解析名字的 import 与 rename 修复。候选由 Analysis 的真实索引和词法/成员作用域给出，
 * 不扫描 PSI 声明、不猜包名；动作只冻结实际名字和导入计划。
 */
object UnresolvedReferenceQuickFixFactories {
    /** 单次改名修复最多验证的代码片段数，避免大型作用域在 Alt+Enter 时编译过多候选。 */
    private const val MAX_RENAME_CANDIDATES_TO_CHECK = 32

    /** 单次改名修复最多展示的候选项数量。 */
    private const val MAX_RENAME_FIXES = 8

    /** 单次补 import 修复最多验证的同名候选项数量。 */
    private const val MAX_IMPORT_CANDIDATES_TO_CHECK = 16

    val addImport: CangJieQuickFixFactory.ModCommandBased<CaCfirDiagnostic.UnresolvedReference> =
        CangJieQuickFixFactory.ModCommandBased { diagnostic ->
            val reference = diagnostic.psi.reference() ?: return@ModCommandBased emptyList()
            val file = reference.containingCjFile
            if (file.isCompiled) return@ModCommandBased emptyList()
            val name = reference.referencedName
            getDeclarationsByNamePrefix(name)
                .filter { it.name?.asString() == name && it.matchesPosition(reference) }
                .map { it.checkCompletionCandidate(reference) }
                .filter { it.status == CaCompletionCandidateStatus.REQUIRES_IMPORT }
                .map { checkNotNull(it.requiredImport) }
                .distinct()
                .take(MAX_IMPORT_CANDIDATES_TO_CHECK)
                .filter {
                    ProgressManager.checkCanceled()
                    isApplicableReplacement(reference, name, it)
                }.map { AddImportQuickFix(file, it) }
                .toList()
        }

    val rename: CangJieQuickFixFactory.ModCommandBased<CaCfirDiagnostic.UnresolvedReference> =
        CangJieQuickFixFactory.ModCommandBased { diagnostic ->
            renameFixes(diagnostic.psi.reference())
        }

    /** 仓颉成员缺失通过独立 NOT_MEMBER_OF 诊断发布，复用相同的真实候选解析协议。 */
    val renameMember: CangJieQuickFixFactory.ModCommandBased<CaCfirDiagnostic.NotMemberOf> =
        CangJieQuickFixFactory.ModCommandBased { diagnostic ->
            renameFixes(diagnostic.psi.reference())
        }

    private fun CaSession.renameFixes(reference: CjSimpleNameExpression?): List<RenameUnresolvedReferenceQuickFix> {
        reference ?: return emptyList()
        val file = reference.containingCjFile
        if (file.isCompiled) return emptyList()
        // 与 Kotlin rename 的边界一致：类型位置保留 import 修复，不提供未经类型实参验证的改名。
        if (reference.parent is CjUserType) return emptyList()
        val receiver = reference.receiver()
        val scope =
            if (receiver != null) {
                accessScope(receiver) ?: return emptyList()
            } else {
                // 与 Kotlin rename 一致，只枚举当前词法/文件/包声明；import 由独立修复处理。
                file.scopeContext(reference).compositeScope { !it.isImporting }
            }
        val visibility = createUseSiteVisibilityChecker(file.symbol, receiver, reference)
        val expected = reference.qualifiedUse().expectedType?.takeUnless { it is CaErrorType }
        val symbols: Sequence<CaSymbol> = scope.callables { true }
        val targetName = reference.referencedName
        val candidateNames =
            symbols
                .filter {
                    ProgressManager.checkCanceled()
                    it.matchesPosition(reference)
                }.filter { it is CaDeclarationSymbol && visibility.isVisible(it) }
                .filter { symbol ->
                    reference.parent is CjCallExpression || expected == null ||
                        symbol !is CaCallableSymbol || symbol.returnType.isSubTypeOf(expected)
                }.mapNotNull { it.name?.asString() }
                .filter { it != targetName }
                .distinct()
                .toList()
                .sortedWith(
                    compareBy<String>(
                        { !it.startsWith(targetName, ignoreCase = true) },
                        { !it.contains(targetName, ignoreCase = true) },
                        { boundedEditDistance(targetName, it) },
                        { it },
                    ),
                ).take(MAX_RENAME_CANDIDATES_TO_CHECK)

        val applicable = mutableListOf<String>()
        for (candidateName in candidateNames) {
            ProgressManager.checkCanceled()
            if (isApplicableReplacement(reference, candidateName)) {
                applicable += candidateName
                if (applicable.size >= MAX_RENAME_FIXES) break
            }
        }
        return applicable
            .sorted()
            .map { RenameUnresolvedReferenceQuickFix(reference, it) }
    }

    /** 计算两个标识符的忽略大小写编辑距离，用于优先验证最相近的改名候选。 */
    private fun boundedEditDistance(
        a: String,
        b: String,
    ): Int {
        val m = a.length
        val n = b.length
        if (m == 0) return n
        if (n == 0) return m
        var prev = IntArray(n + 1) { it }
        var curr = IntArray(n + 1)
        for (i in 1..m) {
            curr[0] = i
            val ca = a[i - 1].lowercaseChar()
            for (j in 1..n) {
                val cost = if (ca == b[j - 1].lowercaseChar()) 0 else 1
                curr[j] =
                    minOf(
                        prev[j] + 1,
                        curr[j - 1] + 1,
                        prev[j - 1] + cost,
                    )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[n]
    }

    private fun PsiElement.reference(): CjSimpleNameExpression? =
        (this as? CjSimpleNameExpression) ?: PsiTreeUtil.getParentOfType(this, CjSimpleNameExpression::class.java, false)

    private fun CaSymbol.matchesPosition(reference: CjSimpleNameExpression): Boolean =
        when {
            reference.parent is CjUserType -> {
                this is CaClassifierSymbol
            }

            reference.parent is CjCallExpression -> {
                this is CaNamedFunctionSymbol || this is CaClassifierSymbol
            }

            reference.receiver() != null -> {
                this is CaVariableSymbol || this is CaNamedFunctionSymbol
            }

            (reference.parent as? CjDotQualifiedExpression)?.receiverExpression === reference -> {
                this is CaVariableSymbol || this is CaClassifierSymbol
            }

            else -> {
                this is CaVariableSymbol
            }
        }

    private fun CjSimpleNameExpression.receiver(): CjExpression? {
        val selected = (parent as? CjCallExpression)?.takeIf { it.calleeExpression === this } ?: this
        val qualified = selected.parent as? CjDotQualifiedExpression ?: return null
        return qualified.receiverExpression.takeIf { qualified.selectorExpression === selected }
    }

    /** 期望类型属于完整的访问或调用表达式，callee/selector 自身没有这个类型义务。 */
    private fun CjSimpleNameExpression.qualifiedUse(): CjExpression {
        val selected = (parent as? CjCallExpression)?.takeIf { it.calleeExpression === this } ?: this
        return (selected.parent as? CjDotQualifiedExpression)?.takeIf { it.selectorExpression === selected } ?: selected
    }

    /** 类型限定由真正的分类器解析决定；变量与同名类型共存时仍按值接收者处理。 */
    private fun CaSession.accessScope(receiver: CjExpression): CaScope? {
        val symbols = (receiver as? CjReferenceExpression)?.resolveToSymbols().orEmpty()
        val classifier = symbols.filterIsInstance<CaClassLikeSymbol>().singleOrNull()
        val typeAccess = classifier != null && symbols.none { it is CaVariableSymbol }
        val type = if (typeAccess) checkNotNull(classifier).defaultType else receiver.expressionType ?: return null
        val accessKind = if (typeAccess) CaTypeAccessKind.STATIC_THROUGH_TYPE_NAME else CaTypeAccessKind.INSTANCE_THROUGH_RECEIVER
        val scopes = type.memberScopeQueries(accessKind).mapNotNull { it.scope }
        if (scopes.isEmpty()) return null
        return scopes.asCompositeScope()
    }

    /**
     * 在独立片段中解析用户实际的调用，保留接收者、命名实参、泛型实参和局部语境。
     * 参数数量、默认值、vararg 与重载适用性由正式调用解析负责，修复层不另造匹配器。
     */
    private fun CaSession.isApplicableReplacement(
        reference: CjSimpleNameExpression,
        name: String,
        importPath: ImportPath? = null,
    ): Boolean {
        // 类型导入只修改名字绑定；函数/值使用处还需满足当前表达式的全部语义义务。
        if (reference.parent is CjUserType) return true
        val use = reference.qualifiedUse()
        val assignment =
            (use.parent as? CjBinaryExpression)?.takeIf {
                it.left === use && CjTokens.ALL_ASSIGNMENTS.contains(it.operationToken)
            }
        // ++/-- 的可变性与整数义务也属于使用点，不能把它们退化成裸名字验证。
        val unary = (use.parent as? CjUnaryExpression)?.takeIf { it.baseExpression === use }
        val expression = assignment ?: unary ?: use
        val relativeStart = reference.textRange.startOffset - expression.textRange.startOffset
        val text = expression.text.replaceRange(relativeStart, relativeStart + reference.textLength, name.quoteIfNeeded())
        // 构造时传 import，避免在高亮期对片段执行 PSI/document 写操作。
        val fragment = QuickFixExpressionFragments.get(text, reference, importPath?.toString())
        val resultType =
            analyze(fragment) {
                val content = fragment.getContentElement() ?: return@analyze null
                if (fragment.collectDiagnostics(CaDiagnosticCheckerFilter.ONLY_COMMON_CHECKERS).any { it.severity == CaSeverity.ERROR }) {
                    return@analyze null
                }
                val call =
                    when (content) {
                        is CjCallExpression -> content
                        is CjDotQualifiedExpression -> content.selectorExpression as? CjCallExpression
                        else -> null
                    }
                val type =
                    if (call != null) {
                        call
                            .resolveToCall()
                            ?.successfulFunctionCallOrNull()
                            ?.partiallyAppliedSymbol
                            ?.signature
                            ?.returnType
                    } else {
                        content.expressionType
                    }
                type?.takeUnless { it is CaErrorType }?.createPointer()
            } ?: return false
        val actual = restoreType(resultType) ?: return false
        val expected = expression.expectedType?.takeUnless { it is CaErrorType } ?: return true
        return actual.isSubTypeOf(expected)
    }
}

/** 只改用户选中的真实拼写；源使用点已变化后，旧动作不再可用。 */
private class RenameUnresolvedReferenceQuickFix(
    reference: CjSimpleNameExpression,
    private val replacementName: String,
) : CangJiePsiUpdateQuickFix<CjSimpleNameExpression>(reference, "Rename unresolved reference") {
    private val originalName = reference.referencedName

    override fun getPresentation(
        context: ActionContext,
        element: CjSimpleNameExpression,
    ): Presentation? = if (element.referencedName == originalName) Presentation.of("Rename reference to '$replacementName'") else null

    override fun invoke(
        context: ActionContext,
        element: CjSimpleNameExpression,
        updater: ModPsiUpdater,
    ) {
        if (element.referencedName != originalName) return
        element.replace(CjPsiFactory(context.project).createExpression(replacementName.quoteIfNeeded()))
    }
}
