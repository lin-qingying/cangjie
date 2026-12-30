package org.cangnova.cangjie.ide.codeInsight.fixes

import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.ModPsiUpdater
import com.intellij.modcommand.Presentation
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.api.CaSession
import org.cangnova.cangjie.analysis.api.analyze
import org.cangnova.cangjie.analysis.api.cfir.diagnostics.CaCfirDiagnostic
import org.cangnova.cangjie.analysis.api.renderer.types.impl.CaTypeRendererForSource
import org.cangnova.cangjie.analysis.api.restoreType
import org.cangnova.cangjie.analysis.api.types.CaErrorType
import org.cangnova.cangjie.analysis.api.types.CaIntersectionType
import org.cangnova.cangjie.analysis.api.types.CaPrimitiveType
import org.cangnova.cangjie.analysis.api.types.CaType
import org.cangnova.cangjie.analysis.api.types.CaUnionType
import org.cangnova.cangjie.analysis.api.types.CaUsualClassType
import org.cangnova.cangjie.cfir.types.PrimitiveTypeKind
import org.cangnova.cangjie.cfir.types.StdlibClassIds
import org.cangnova.cangjie.codeinsight.api.applicators.fixes.CangJieQuickFixFactory
import org.cangnova.cangjie.psi.CjCallableDeclaration
import org.cangnova.cangjie.psi.CjExpression
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjNamedPattern
import org.cangnova.cangjie.psi.CjPatternVariable
import org.cangnova.cangjie.psi.CjProperty
import org.cangnova.cangjie.psi.CjPsiFactory
import org.cangnova.cangjie.psi.CjReturnExpression
import org.cangnova.cangjie.psi.CjVariableDeclaration
import org.cangnova.cangjie.psi.setTypeReference

/**
 * 类型诊断的修改入口。与 Kotlin ChangeTypeQuickFixFactories 一样，先在分析期确认整个声明的
 * 实际类型义务，再冻结可反解析的源码类型文本；动作执行期不持有 Analysis 类型或会话。
 */
object ChangeTypeQuickFixFactories {
    val typeMismatch: CangJieQuickFixFactory.ModCommandBased<CaCfirDiagnostic.TypeMismatch> =
        CangJieQuickFixFactory.ModCommandBased { diagnostic -> fixes(diagnostic.psi) }

    val patternInitializerTypeMismatch: CangJieQuickFixFactory.ModCommandBased<CaCfirDiagnostic.PatternInitializerTypeMismatch> =
        CangJieQuickFixFactory.ModCommandBased { diagnostic -> fixes(diagnostic.psi) }

    val returnTypeMismatch: CangJieQuickFixFactory.ModCommandBased<CaCfirDiagnostic.ReturnTypeMismatch> =
        CangJieQuickFixFactory.ModCommandBased { diagnostic -> fixes(diagnostic.psi) }

    val cannotConvertLiteral: CangJieQuickFixFactory.ModCommandBased<CaCfirDiagnostic.CannotConvertLiteral> =
        CangJieQuickFixFactory.ModCommandBased { diagnostic -> fixes(diagnostic.psi) }

    private fun CaSession.fixes(psi: PsiElement): List<UpdateTypeQuickFix> {
        val value =
            (psi as? CjExpression)
                ?: PsiTreeUtil.getParentOfType(psi, CjExpression::class.java, false)
        val target = value?.returnTargetSymbol
        if (target != null) {
            val function = target.psi as? CjNamedFunction ?: return emptyList()
            if (function.typeReference == null) return emptyList()
            val resultTypes = mutableListOf<CaType>()
            for (expression in PsiTreeUtil.findChildrenOfType(function, CjReturnExpression::class.java)) {
                val owner = expression.returnTargetSymbol ?: continue
                if (!owner.isEquivalentTo(target)) continue
                val type =
                    expression.returnedExpression?.let { naturalType(it) }
                        ?: naturalType("()", expression)
                        ?: return emptyList()
                resultTypes += type
            }
            val last = function.bodyBlockExpression?.lastStatement
            if (last != null && last !is CjReturnExpression) {
                val lastType = naturalType(last) ?: return emptyList()
                if (lastType !is CaPrimitiveType || lastType.kind != PrimitiveTypeKind.NOTHING) resultTypes += lastType
            }
            return typeFix(function, resultTypes, isReturnType = true)
        }

        val variable =
            PsiTreeUtil.getParentOfType(psi, CjVariableDeclaration::class.java, false)
                ?: return emptyList()
        // 属性访问器需要同时满足 getter/setter 的类型合同，不能套用单个 initializer 修改。
        if (variable is CjProperty) return emptyList()
        val callable = variable as? CjCallableDeclaration ?: return emptyList()
        val initializer = variable.initializer ?: return emptyList()
        if (!PsiTreeUtil.isAncestor(initializer, psi, false) && psi !== variable) return emptyList()
        if (variable is CjPatternVariable && variable.pattern !is CjNamedPattern) return emptyList()
        if (callable.typeReference == null) return emptyList()
        val actualType = naturalType(initializer) ?: return emptyList()
        return typeFix(callable, listOf(actualType), isReturnType = false)
    }

    /** 独立表达式片段去除原 annotation 的目标约束，保留真实局部、类型参数与导入语境。 */
    private fun CaSession.naturalType(expression: CjExpression): CaType? = naturalType(expression.text, expression)

    private fun CaSession.naturalType(
        text: String,
        context: PsiElement,
    ): CaType? {
        val fragment = QuickFixExpressionFragments.get(text, context)
        val pointer = analyze(fragment) { fragment.getContentElement()?.expressionType?.createPointer() } ?: return null
        return restoreType(pointer)?.takeUnless { it is CaErrorType }
    }

    private fun CaSession.typeFix(
        declaration: CjCallableDeclaration,
        types: List<CaType>,
        isReturnType: Boolean,
    ): List<UpdateTypeQuickFix> {
        if (types.isEmpty()) return emptyList()
        val type = commonSupertype(types) ?: return emptyList()
        if (type is CaErrorType || type is CaUnionType || type is CaIntersectionType) return emptyList()
        // 求解器的内部顶层不能成为仓颉源码 annotation。
        if (type is CaUsualClassType && type.classId == StdlibClassIds.Any) return emptyList()
        if (types.any { !it.isSubTypeOf(type) }) return emptyList()
        val shortText = type.render(CaTypeRendererForSource.WITH_SHORT_NAMES)
        val sourceText = type.render(CaTypeRendererForSource.WITH_QUALIFIED_NAMES)
        val current = declaration.typeReference?.text
        if (current == sourceText || current == shortText) return emptyList()
        return listOf(UpdateTypeQuickFix(declaration, sourceText, shortText, isReturnType))
    }
}

/** 修改真实 callable annotation；完整限定名保证新增类型不依赖猜测的 import。 */
internal class UpdateTypeQuickFix(
    declaration: CjCallableDeclaration,
    private val sourceType: String,
    private val displayType: String,
    private val isReturnType: Boolean,
) : CangJiePsiUpdateQuickFix<CjCallableDeclaration>(declaration, "Change declared type") {
    private val expectedDeclarationText = declaration.text

    override fun getPresentation(
        context: ActionContext,
        element: CjCallableDeclaration,
    ): Presentation? =
        if (element.text == expectedDeclarationText) {
            Presentation.of(if (isReturnType) "Change return type to '$displayType'" else "Change type to '$displayType'")
        } else {
            null
        }

    override fun invoke(
        context: ActionContext,
        element: CjCallableDeclaration,
        updater: ModPsiUpdater,
    ) {
        if (element.text != expectedDeclarationText) return
        element.setTypeReference(CjPsiFactory(context.project).createType(sourceType))
    }
}
