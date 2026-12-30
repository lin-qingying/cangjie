package org.cangnova.cangjie.ide.core.overrideImplement

import com.intellij.codeInsight.generation.ClassMember
import com.intellij.codeInsight.generation.MemberChooserObject
import com.intellij.codeInsight.generation.MemberChooserObjectBase
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.codeStyle.CodeStyleManager
import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.CaSession
import org.cangnova.cangjie.analysis.api.analyze
import org.cangnova.cangjie.analysis.api.components.containingDeclaration
import org.cangnova.cangjie.analysis.api.components.declaredMemberScope
import org.cangnova.cangjie.analysis.api.components.isVisibleInClass
import org.cangnova.cangjie.analysis.api.components.render
import org.cangnova.cangjie.analysis.api.components.scope
import org.cangnova.cangjie.analysis.api.renderer.declarations.impl.CaDeclarationRendererForSource
import org.cangnova.cangjie.analysis.api.symbols.CaCallableSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaClassSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaNamedFunctionSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPropertySymbol
import org.cangnova.cangjie.analysis.api.symbols.CaSymbolModality
import org.cangnova.cangjie.analysis.api.symbols.CaSymbolVisibility
import org.cangnova.cangjie.analysis.api.symbols.pointers.CaSymbolPointer
import org.cangnova.cangjie.codeinsight.api.members.CangJieGeneratableMember
import org.cangnova.cangjie.psi.CjPsiFactory
import org.cangnova.cangjie.psi.CjTypeStatement

/**
 * 基于 analysis API symbol 的成员生成处理器。
 */
internal abstract class GenerateMembersHandler(
    /**
     * 是否以实现抽象成员模式运行。
     */
    final override val toImplement: Boolean
) : AbstractGenerateMembersHandler<CangJieOverrideMemberChooserObject>() {

    /**
     * 从目标类型声明解析 class symbol，并收集可生成成员。
     */
    override fun collectMembersToGenerate(typeStatement: CjTypeStatement): Collection<CangJieOverrideMemberChooserObject> {
        return analyze(typeStatement) {
            val classSymbol = typeStatement.symbol as? CaClassSymbol ?: return@analyze emptyList()
            collectMembersToGenerate(classSymbol, typeStatement.project)
        }
    }

    /**
     * 在 analysis session 中收集指定 class symbol 可生成的成员。
     */
    context(_: CaSession)
    protected abstract fun collectMembersToGenerate(
        classSymbol: CaClassSymbol,
        project: Project
    ): Collection<CangJieOverrideMemberChooserObject>

    /**
     * 将选中的 analysis symbol 渲染为源码声明并插入目标类型。
     */
    override fun generateMembers(
        editor: Editor?,
        typeStatement: CjTypeStatement,
        selectedElements: Collection<CangJieOverrideMemberChooserObject>,
        copyDoc: Boolean
    ) {
        val project = typeStatement.project
        val generatedMembers = analyze(typeStatement) {
            selectedElements.mapNotNull { chooserObject ->
                chooserObject.symbolPointer.restoreSymbol(this)?.toGeneratedMember()
            }
        }
        if (generatedMembers.isEmpty()) return

        WriteCommandAction.runWriteCommandAction(
            project,
            CangJieOverrideImplementBundle.message("implement.members.handler.title"),
            null,
            {
                val lastInserted = insertRenderedMembers(
                    typeStatement,
                    generatedMembers.map { member -> member.kind to member.text },
                )

                CodeStyleManager.getInstance(project).reformat(typeStatement.containingFile)
                lastInserted?.textRange?.startOffset?.let { offset ->
                    editor?.caretModel?.moveToOffset(offset)
                }
            },
            typeStatement.containingFile
        )
    }

    /**
     * 将 callable symbol 转换为可插入的生成成员模型。
     */
    context(_: CaSession)
    private fun CaCallableSymbol.toGeneratedMember(): GeneratedMember = when (this) {
        is CaNamedFunctionSymbol -> GeneratedMember.Function(buildFunctionText(this))
        is CaPropertySymbol -> GeneratedMember.Property(buildPropertyText(this))
        else -> error("Unsupported callable for override/implement generation: ${this::class.qualifiedName}")
    }

    /**
     * 渲染函数 override/implement 声明文本。
     */
    context(_: CaSession)
    private fun buildFunctionText(symbol: CaNamedFunctionSymbol): String = buildOverrideFunctionText(symbol)

    /**
     * 渲染属性 override/implement 声明文本。
     */
    context(_: CaSession)
    private fun buildPropertyText(symbol: CaPropertySymbol): String = buildOverridePropertyText(symbol)

    /**
     * 可插入到 PSI 的生成成员文本模型。
     */
    private sealed interface GeneratedMember {
        val text: String
        val kind: CangJieGeneratableMember.Kind

        /**
         * 函数成员文本。
         */
        data class Function(override val text: String) : GeneratedMember {
            override val kind: CangJieGeneratableMember.Kind
                get() = CangJieGeneratableMember.Kind.FUNCTION
        }

        /**
         * 属性成员文本。
         */
        data class Property(override val text: String) : GeneratedMember {
            override val kind: CangJieGeneratableMember.Kind
                get() = CangJieGeneratableMember.Kind.PROPERTY
        }
    }

    companion object {
        /**
         * 与 IDE 现有 `New CangJie Function Body.cj.ft` / `New CangJie Property Initializer.cj.ft`
         * 的默认占位语义保持一致。
         */
        const val UNIMPLEMENTED_BODY_TEXT = "throw Exception(\"Not yet implemented\")"
    }
}

/**
 * 把已渲染的成员声明插入类型体；IDE、headless 服务和 ModCommand 共用这一 PSI 操作。
 */
internal fun insertRenderedMembers(
    typeStatement: CjTypeStatement,
    members: List<Pair<CangJieGeneratableMember.Kind, String>>,
): PsiElement? {
    val psiFactory = CjPsiFactory(typeStatement.project)
    var lastInserted: PsiElement? = null
    members.forEach { (kind, text) ->
        // addDeclaration 的 reified 类型必须保留函数/属性的具体 PSI 类型，不能推断为交集类型。
        lastInserted =
            when (kind) {
                CangJieGeneratableMember.Kind.FUNCTION -> typeStatement.addDeclaration(psiFactory.createFunction(text))
                CangJieGeneratableMember.Kind.PROPERTY -> typeStatement.addDeclaration(psiFactory.createProperty(text))
            }
    }
    return lastInserted
}

/**
 * 渲染出来的 fake/intersection override 签名可能仍带 `abstract` / `open`，
 * 这里统一规范成 IDE 生成所需的 concrete `override` 形态。
 *
 * IDE 生成与 headless（LSP quick fix）两条路径共用，保证插入文本一致。
 */
internal fun normalizeOverrideSignature(rendered: String): String {
    var normalized = rendered
        .replace("abstract ", "")
        .replace("open ", "")

    if ("override " !in normalized) {
        normalized = when {
            "func " in normalized -> normalized.replaceFirst("func ", "override func ")
            "prop " in normalized -> normalized.replaceFirst("prop ", "override prop ")
            else -> normalized
        }
    }
    return normalized
}

/**
 * 渲染函数 override/implement 声明文本（签名 + 占位函数体）。
 */
context(_: CaSession)
internal fun buildOverrideFunctionText(symbol: CaNamedFunctionSymbol): String {
    val signature = normalizeOverrideSignature(
        symbol.render(CaDeclarationRendererForSource.WITH_SHORT_NAMES)
    )
    return buildString {
        append(signature)
        append(" {\n")
        append(GenerateMembersHandler.UNIMPLEMENTED_BODY_TEXT)
        append("\n}")
    }
}

/**
 * 渲染属性 override/implement 声明文本（签名 + 占位 get/set 体）。
 */
context(_: CaSession)
internal fun buildOverridePropertyText(symbol: CaPropertySymbol): String {
    val signature = normalizeOverrideSignature(
        symbol.render(CaDeclarationRendererForSource.WITH_SHORT_NAMES)
    )
    return buildString {
        append(signature)
        append(" {\n")
        append("get() {\n")
        append(GenerateMembersHandler.UNIMPLEMENTED_BODY_TEXT)
        append("\n}\n")
        if (!symbol.isLet || symbol.setter != null) {
            append("set(value) {\n")
            append(GenerateMembersHandler.UNIMPLEMENTED_BODY_TEXT)
            append("\n}\n")
        }
        append("}")
    }
}

/**
 * 同时被实现成员 action 和 K2 quick-fix factory 复用的未实现成员收集逻辑。
 */
@OptIn(CaExperimentalApi::class)
context(session: CaSession)
internal fun getUnimplementedMemberSymbols(classSymbol: CaClassSymbol): List<CaCallableSymbol> {
    val result = linkedMapOf<String, CaCallableSymbol>()
    val visibleMembers = classSymbol.collectImplementationRelevantCallables()
        .filter { symbol -> symbol.isVisibleInClass(classSymbol) }
        .groupBy { symbol -> symbol.overrideSignatureKey() }

    for ((_, symbols) in visibleMembers) {
        val abstractSymbols = symbols.filter { symbol -> symbol.isAbstractLike() }
        if (abstractSymbols.isEmpty()) continue

        for (abstractSymbol in abstractSymbols) {
            val hasConcreteImplementation = symbols.any { candidate ->
                candidate !== abstractSymbol &&
                    !candidate.isAbstractLike() &&
                    candidate.canImplementAbstractMember(abstractSymbol)
            }
            if (!hasConcreteImplementation) {
                result.putIfAbsent(
                    abstractSymbol.render(CaDeclarationRendererForSource.WITH_SHORT_NAMES_RAW_SIGNATURES),
                    abstractSymbol,
                )
            }
        }
    }
    return result.values.toList()
}

/**
 * 收集实现成员时参与判定的 callable：
 * - 当前类型已经显式声明的成员，用于判断是否已经存在 concrete 实现；
 * - 源码直接父类型暴露的成员，用于定位仍需实现的抽象成员。
 *
 * 这里刻意从 `superTypes` 出发，而不是直接使用当前类型的 `memberScope`，
 * 以保持与 `CfirNotImplementedOverrideChecker` 的 declaration-site 语义一致，
 * 不让 extend 注入的接口义务污染类/struct 本体的实现候选。
 */
context(session: CaSession)
private fun CaClassSymbol.collectImplementationRelevantCallables(): List<CaCallableSymbol> {
    return buildList {
        addAll(declaredMemberScope.callables.toList())
        for (superType in superTypes) {
            addAll(superType.scope?.callables?.toList().orEmpty())
        }
    }
}

/**
 * 渲染 callable 的稳定 override 签名键。
 */
context(session: CaSession)
private fun CaCallableSymbol.overrideSignatureKey(): String =
    render(CaDeclarationRendererForSource.WITH_QUALIFIED_NAMES_RAW_SIGNATURES)

/**
 * 判断 callable 是否仍是抽象义务。
 */
private fun CaCallableSymbol.isAbstractLike(): Boolean =
    modality == CaSymbolModality.ABSTRACT

/**
 * 判断 concrete callable 是否可实现指定抽象 callable。
 */
private fun CaCallableSymbol.canImplementAbstractMember(abstractSymbol: CaCallableSymbol): Boolean {
    val actual = visibility.overrideRank() ?: return false
    val expected = abstractSymbol.visibility.overrideRank() ?: return false
    return actual >= expected
}

/**
 * 将可见性转换为 override 兼容性排序。
 */
private fun CaSymbolVisibility.overrideRank(): Int? = when (this) {
    CaSymbolVisibility.PRIVATE_TO_THIS -> 0
    CaSymbolVisibility.PRIVATE -> 1
    CaSymbolVisibility.INTERNAL,
    CaSymbolVisibility.PROTECTED -> 2
    CaSymbolVisibility.PUBLIC -> 3
    CaSymbolVisibility.LOCAL,
    CaSymbolVisibility.UNKNOWN -> null
}

/**
 * 将 callable symbol 转换为 chooser 展示节点。
 */
context(_: CaSession)
internal fun CaCallableSymbol.toChooserObject(): CangJieOverrideMemberChooserObject {
    val renderedText = render(CaDeclarationRendererForSource.WITH_SHORT_NAMES)
    val parentNodeText = (containingDeclaration as? CaClassSymbol)?.name?.asString()
    return CangJieOverrideMemberChooserObject(
        symbolPointer = createPointer(),
        presentableText = renderedText,
        parentNodeText = parentNodeText
    )
}

/**
 * 成员 chooser 中展示的仓颉 override/implement 候选项。
 */
internal class CangJieOverrideMemberChooserObject(
    /**
     * 可跨 analysis session 恢复 callable symbol 的指针。
     */
    val symbolPointer: CaSymbolPointer<CaCallableSymbol>,
    presentableText: String,
    /**
     * 候选成员所属父类型的展示文本。
     */
    private val parentNodeText: String?
) : MemberChooserObjectBase(presentableText, null), ClassMember {
    /**
     * 返回 chooser 中的父类型分组节点。
     */
    override fun getParentNodeDelegate(): MemberChooserObject? {
        val text = parentNodeText ?: return null
        return MemberChooserObjectBase(text, null)
    }
}
