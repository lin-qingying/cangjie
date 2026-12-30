package org.cangnova.cangjie.ide.completion.impl.shared.context

import com.intellij.psi.PsiComment
import com.intellij.psi.PsiNameIdentifierOwner
import com.intellij.psi.PsiElement
import org.cangnova.cangjie.psi.CjBinaryExpression
import org.cangnova.cangjie.psi.CjBlockCodeFragment
import org.cangnova.cangjie.psi.CjContainerNode
import org.cangnova.cangjie.psi.CjDotQualifiedExpression
import org.cangnova.cangjie.psi.CjExpressionCodeFragment
import org.cangnova.cangjie.psi.CjBlockExpression
import org.cangnova.cangjie.psi.CjDeclaration
import org.cangnova.cangjie.psi.CjDeclarationWithInitializer
import org.cangnova.cangjie.psi.CjElement
import org.cangnova.cangjie.psi.CjImportDirective
import org.cangnova.cangjie.psi.CjMacroAttr
import org.cangnova.cangjie.psi.CjMacroInput
import org.cangnova.cangjie.psi.CjPackageDirective
import org.cangnova.cangjie.psi.CjTypeReference
import org.cangnova.cangjie.psi.CjValueArgument

/**
 * 补全位置的语义分类。
 *
 * 对齐 Kotlin `KotlinPositionContext`：这里只做**位置形态**分类，
 * 不产出候选，也不做可见性判断。仓颉特有的形态（`match`、命名实参、CDoc）
 * 单独登记，不按 Kotlin 的 `when`/trailing lambda 直接映射。
 *
 * **声明了不等于能产出。** 枚举值由 `classify` 的判据产生，判据没写到的取值就是死分支——
 * 它不会报错，只会让依赖它的代码永远不执行。本变更新发现的两例：
 *
 * - `DOCUMENTATION`：文档注释由 CDoc 词法产出 `CDocImpl`，**不是 `CjElement`**，
 *   注释内最近的 CjElement 祖先是整个文件，过去一直落到 `EXPRESSION`。
 *   现已修通（`CompletionRequest.positionElement` 承载光标处的原始叶子元素）。
 * - `MACRO_TOKENS`：属性方括号与括号宏输入均按 token 容器分类，声明输入保留普通 AST 分类。
 * - `PACKAGE`：曾经也没有判据，包名位置落到 `EXPRESSION`。现已补上
 *   （判据落在 `CjPackageDirective` 上，且必须排在声明名判定**之前**——
 *   `CjPackageDirective` 本身是声明，包名表达式会被 `isOnDeclarationIdentifier()` 认走）。
 *
 * 三例都已修通；「每个取值是否可产出」由 `CompletionPositionKindCoverageTest` 守门：
 * 新增取值而不在它的四张表里登记，测试直接失败——比让它悄悄变成死分支好得多。
 *
 * 没有配套判据的取值，请在 [classify] 里补判据，或把缺口记进变更文档——
 * 别让它停在这里像一项已完成的能力。
 */
enum class CompletionPositionKind {
    /** 普通表达式位置。 */
    EXPRESSION,

    /** 类型引用位置。 */
    TYPE,

    /** 成员访问位置：`receiver.` 之后。 */
    MEMBER_ACCESS,

    /** import 语句位置。 */
    IMPORT,

    /** 包名位置。 */
    PACKAGE,

    /** 声明名位置：函数/类/变量/属性声明的标识符。 */
    DECLARATION_NAME,

    /** 命名实参位置：形参名 + 冒号。 */
    NAMED_ARGUMENT,

    /** 运算符位置。 */
    OPERATOR,

    /** CDoc 标签或引用位置。 */
    DOCUMENTATION,

    /** 宏 Tokens 输入位置。 */
    MACRO_TOKENS,

    /** 函数体内部。 */
    FUNCTION_BODY,

    /** 表达式代码片段内部：没有所属声明，作用域只来自片段自身上下文。 */
    CODE_FRAGMENT_EXPRESSION,

    /** 块代码片段内部：同上，但片段带自己的块层级。 */
    CODE_FRAGMENT_BLOCK,
}

/**
 * 位置分类结果。
 *
 * @param kind 位置语义分类。
 * @param receiverExpression 成员访问的接收者表达式；非成员访问为 `null`。
 * @param declaration 当前位置所属的声明；不属于任何声明时为 `null`。
 */
data class CompletionPositionContext(
    val kind: CompletionPositionKind,
    val receiverExpression: PsiElement? = null,
    val declaration: CjElement? = null,
)

/**
 * 当前请求的位置形态分类。
 *
 * **一律走 [org.cangnova.cangjie.ide.completion.api.CompletionRequest.positionElement]，
 * 而不是 `completionPosition`**：后者是**分析位置**，对于不在仓颉 PSI 里的位置
 * （文档注释、宏 token）它的最近 `CjElement` 祖先是整个文件，分类只会得到 `EXPRESSION`，
 * 于是所有区段都会按表达式位置产出候选。实测：属性宏 token 位置上关键字区段给出
 * `[let, if, return]`、索引区段给出**整个 SDK 的全部声明名**。
 *
 * 区段不要各自写 `classify(request.completionPosition)`——那条路会在这些位置上静默走错。
 */
val org.cangnova.cangjie.ide.completion.api.CompletionRequest.positionContext: CompletionPositionContext
    get() = CompletionPositionContexts.classify(positionElement)

/**
 * 按 PSI 形态判定补全位置。
 *
 * 只读取位置附近的语法结构，不做名称解析：把「这里是什么形状的槽位」与
 * 「这里能补出什么」分开，才能让候选生成按分类选择而不重复判断语法。
 */
object CompletionPositionContexts {
    /**
     * 判定 [position] 的补全位置分类。
     *
     * [position] 可以是光标处的叶子节点，也可以是已完成 dummy 修正的元素。
     */
    fun classify(position: PsiElement): CompletionPositionContext {
        val declaration = position.containingDeclarationOrNull()

        // 官方宏解析器直接收集 [] 与 () 内的 Tokens，不建立普通表达式作用域。
        // token 区域必须先于注释和代码片段分类；无括号声明输入仍按真实声明 AST 分类。
        if (position.insideOf<CjMacroAttr>() != null ||
            position.insideOf<CjMacroInput>()?.hasParenthesisDelimiters == true
        ) {
            return CompletionPositionContext(CompletionPositionKind.MACRO_TOKENS, declaration = declaration)
        }

        // 代码片段必须**先于**块/函数体判定：片段内部也有 `CjBlockExpression`，
        // 若按块位置处理，片段就退化���普通函数体，丢掉「无所属声明、作用域来自片段上下文」
        // 这一事实——而这正是片段候选与文件候选的差别所在。
        position.codeFragmentKindOrNull()?.let { kind ->
            return CompletionPositionContext(kind, declaration = declaration)
        }
        if (position.insideOf<CjImportDirective>() != null) {
            return CompletionPositionContext(CompletionPositionKind.IMPORT, declaration = declaration)
        }
        if (position.insideOf<PsiComment>() != null) {
            return CompletionPositionContext(CompletionPositionKind.DOCUMENTATION, declaration = declaration)
        }
        // 包声明里的包名位置。必须排在声明名判定**之前**：`CjPackageDirective` 本身是一个
        // 声明，包名表达式会被 `isOnDeclarationIdentifier()` 认走，落到 DECLARATION_NAME。
        // 而「补一个包名」与「给这个声明起个名字」是两件事，候选来源也完全不同。
        if (position.insideOf<CjPackageDirective>() != null) {
            return CompletionPositionContext(CompletionPositionKind.PACKAGE, declaration = declaration)
        }
        position.qualifiedReceiverOrNull()?.let { receiver ->
            return CompletionPositionContext(CompletionPositionKind.MEMBER_ACCESS, receiver, declaration)
        }
        if (position.insideOf<CjTypeReference>() != null) {
            return CompletionPositionContext(CompletionPositionKind.TYPE, declaration = declaration)
        }
        position.namedArgumentOrNull()?.let {
            return CompletionPositionContext(CompletionPositionKind.NAMED_ARGUMENT, declaration = declaration)
        }
        // 初始化槽位只看直接父节点：`CjNamedFunction` 本身也是带初始化器的声明，
        // 沿祖先链上溯会把整个函数体误判成初始化表达式位置。
        if (position.parent is CjDeclarationWithInitializer) {
            return CompletionPositionContext(CompletionPositionKind.EXPRESSION, declaration = declaration)
        }
        if (position.isOnDeclarationIdentifier()) {
            return CompletionPositionContext(CompletionPositionKind.DECLARATION_NAME, declaration = declaration)
        }
        if (position.insideOf<CjBlockExpression>() != null) {
            return CompletionPositionContext(CompletionPositionKind.FUNCTION_BODY, declaration = declaration)
        }
        if (position.insideOf<CjBinaryExpression>() != null) {
            return CompletionPositionContext(CompletionPositionKind.OPERATOR, declaration = declaration)
        }
        return CompletionPositionContext(CompletionPositionKind.EXPRESSION, declaration = declaration)
    }

    /**
     * 取得位置所属的代码片段形态；不在片段内返回 `null`。
 *
     * 片段内**可能有**声明（例如块片段里写了一个 `let`），因此这里只回答
     * 「片段形态是什么」，不回答「有没有声明」——后者由 [containingDeclarationOrNull] 负责。
 */
private fun PsiElement.codeFragmentKindOrNull(): CompletionPositionKind? {
    var fragment: PsiElement = this
    while (true) {
        when (fragment) {
            is CjBlockCodeFragment -> return CompletionPositionKind.CODE_FRAGMENT_BLOCK
            is CjExpressionCodeFragment -> return CompletionPositionKind.CODE_FRAGMENT_EXPRESSION
            else -> fragment = fragment.parent as? PsiElement ?: return null
        }
    }
}

/**
     * 判断位置是否处于 `receiver.` 形式成员访问中，并返回接收者表达式。
     */
    private fun PsiElement.qualifiedReceiverOrNull(): PsiElement? {
        var current: PsiElement = this
        while (true) {
            val parent = current.parent as? PsiElement ?: return null
            // 平台传入 identifier 叶子；先定位真实选择器，不能把成员访问误判成函数体位置。
            if (parent is org.cangnova.cangjie.psi.CjSimpleNameExpression) {
                current = parent
                continue
            }
            if (parent is CjContainerNode) {
                current = parent
                continue
            }
            if (parent is org.cangnova.cangjie.psi.CjCallExpression && parent.calleeExpression === current) {
                current = parent
                continue
            }
            val qualifier = parent as? CjDotQualifiedExpression ?: return null
            // 只在光标落在选择器一侧时判定为成员访问：落在接收者一侧属于普通表达式位置。
            val selector = qualifier.selectorExpression ?: return null
            val isOnSelector = selector === current || selector.parent === current
            return if (isOnSelector) qualifier.receiverExpression else null
        }
    }

    /**
     * 判断位置是否在 import 指令内部。
     */
    private inline fun <reified T : PsiElement> PsiElement.insideOf(): T? {
        var current: PsiElement = this
        while (true) {
            if (current is T) return current
            current = current.parent as? PsiElement ?: return null
        }
    }

    /**
     * 取得当前位置所属的声明。
     */
    private fun PsiElement.containingDeclarationOrNull(): CjElement? =
        com.intellij.psi.util.PsiTreeUtil.getParentOfType(this, CjDeclaration::class.java)

    /**
     * 判断位置是否是命名实参的形参名位置。
     */
    private fun PsiElement.namedArgumentOrNull(): PsiElement? {
        val valueArgument = insideOf<CjValueArgument>() ?: return null
        return valueArgument.takeIf { it.isNamed() }
    }

    /**
     * 判断位置是否位于声明的标识符上。
     *
     * 声明名补全只在标识符本身触发；表达式位置的同名文本不属于该形态。
     */
    private fun PsiElement.isOnDeclarationIdentifier(): Boolean {
        val owner = this as? PsiNameIdentifierOwner ?: return false
        val identifier = owner.nameIdentifier ?: return false
        return identifier === this || identifier.parent === this
    }
}
