package org.cangnova.cangjie.ide.codeInsight.fixes

import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.ModPsiUpdater
import com.intellij.modcommand.Presentation
import org.cangnova.cangjie.analysis.api.CaSession
import org.cangnova.cangjie.analysis.api.cfir.diagnostics.CaCfirDiagnostic
import org.cangnova.cangjie.analysis.api.symbols.CaClassKind
import org.cangnova.cangjie.analysis.api.symbols.CaClassSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaExtendSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPropertySymbol
import org.cangnova.cangjie.analysis.api.types.CaUsualClassType
import org.cangnova.cangjie.cfir.types.StdlibClassIds
import org.cangnova.cangjie.codeinsight.api.applicators.fixes.CangJieQuickFixFactory
import org.cangnova.cangjie.ide.core.overrideImplement.GenerateMembersHandler
import org.cangnova.cangjie.lexer.CjTokens
import org.cangnova.cangjie.psi.CjProperty
import org.cangnova.cangjie.psi.CjPropertyAccessor
import org.cangnova.cangjie.psi.CjPropertyBody
import org.cangnova.cangjie.psi.CjPsiFactory
import org.cangnova.cangjie.psi.psiUtil.addModifier

/** 仓颉 prop 的可变性与访问器修复，与 override/implement 复用同一份未实现函数体。 */
object PropertyQuickFixFactories {
    /** 属性是 prop 声明；带 setter 时通过 mut 修饰属性，不能替换为变量声明。 */
    val immutablePropertyWithSetter: CangJieQuickFixFactory.ModCommandBased<CaCfirDiagnostic.ImmutablePropertyWithSetter> =
        CangJieQuickFixFactory.ModCommandBased { diagnostic ->
            val property = diagnostic.psi as? CjProperty ?: return@ModCommandBased emptyList()
            if (property.isVar || property.setter == null) return@ModCommandBased emptyList()
            buildList {
                if (canMakeMutable(property)) add(MakePropertyMutableQuickFix(property))
                add(RemovePropertySetterQuickFix(property))
            }
        }

    /** 一次补齐本声明缺失的 getter/setter，保留已实现访问器及其注释。 */
    val propertyMustHaveAccessors: CangJieQuickFixFactory.ModCommandBased<CaCfirDiagnostic.PropertyMustHaveAccessors> =
        CangJieQuickFixFactory.ModCommandBased { diagnostic ->
            val property = diagnostic.psi as? CjProperty
            if (property == null || property.name == null || property.typeReference == null || !property.hasMissingAccessors()) {
                emptyList()
            } else {
                listOf(AddPropertyAccessorsQuickFix(property))
            }
        }

    /**
     * mut 受 owner 与继承契约共同约束。enum、不可变内建类型及不可变父属性不能被修成 mut。
     * 作用域关系在分析期读取，ModCommand 仅持有已选定的 PSI 修改，不携带会话或符号。
     */
    private fun CaSession.canMakeMutable(property: CjProperty): Boolean {
        val symbol = property.symbol as? CaPropertySymbol ?: return false
        if (symbol.directlyOverriddenSymbols.filterIsInstance<CaPropertySymbol>().any { !it.isMutating }) return false
        return when (val owner = symbol.containingDeclaration) {
            is CaClassSymbol -> {
                owner.classKind in MUTABLE_PROPERTY_OWNER_KINDS
            }

            is CaExtendSymbol -> {
                val target = owner.extendedType.fullyExpandedType as? CaUsualClassType ?: return false
                target.classId !in IMMUTABLE_PROPERTY_OWNER_IDS &&
                    (target.symbol as? CaClassSymbol)?.classKind in MUTABLE_PROPERTY_OWNER_KINDS
            }

            else -> {
                false
            }
        }
    }

    private val MUTABLE_PROPERTY_OWNER_KINDS = setOf(CaClassKind.CLASS, CaClassKind.STRUCT, CaClassKind.INTERFACE)
    private val IMMUTABLE_PROPERTY_OWNER_IDS = setOf(StdlibClassIds.String, StdlibClassIds.Range)
}

/** 保持属性不可变的另一条明确选择：删除 setter，不改变 getter 与调用方的取值契约。 */
internal class RemovePropertySetterQuickFix(
    property: CjProperty,
) : CangJiePsiUpdateQuickFix<CjProperty>(property, MakePropertyMutableQuickFix.FAMILY_NAME) {
    override fun getPresentation(
        context: ActionContext,
        element: CjProperty,
    ): Presentation? = if (element.isVar || element.setter == null) null else Presentation.of("Remove property setter")

    override fun invoke(
        context: ActionContext,
        element: CjProperty,
        updater: ModPsiUpdater,
    ) {
        element.setter?.delete()
    }
}

/** 非 mut prop 只要求 getter，mut prop 必须同时具有 getter 和 setter。 */
private fun CjProperty.hasMissingAccessors(): Boolean = getter == null || (isVar && setter == null)

internal class MakePropertyMutableQuickFix(
    property: CjProperty,
) : CangJiePsiUpdateQuickFix<CjProperty>(property, FAMILY_NAME) {
    override fun getPresentation(
        context: ActionContext,
        element: CjProperty,
    ): Presentation? = if (element.isVar || element.setter == null) null else Presentation.of("Make property mutable")

    override fun invoke(
        context: ActionContext,
        element: CjProperty,
        updater: ModPsiUpdater,
    ) {
        addModifier(element, CjTokens.MUT_KEYWORD)
    }

    companion object {
        const val FAMILY_NAME: String = "CangJie property quick fixes"
    }
}

/**
 * 访问器只在 ModCommand 的副本 PSI 中生成。已有 body 按节点插入，避免重建整个属性丢失注释。
 * 未实现函数体明确抛出异常，由用户填写实现，不猜测属性的存储或默认值。
 */
internal class AddPropertyAccessorsQuickFix(
    property: CjProperty,
) : CangJiePsiUpdateQuickFix<CjProperty>(property, MakePropertyMutableQuickFix.FAMILY_NAME) {
    override fun getPresentation(
        context: ActionContext,
        element: CjProperty,
    ): Presentation? = if (element.hasMissingAccessors()) Presentation.of("Add missing property accessors") else null

    override fun invoke(
        context: ActionContext,
        element: CjProperty,
        updater: ModPsiUpdater,
    ) {
        val missingGetter = element.getter == null
        val missingSetter = element.isVar && element.setter == null
        if (!missingGetter && !missingSetter) return
        val factory = CjPsiFactory(context.project)
        val generatedProperty =
            factory.createProperty(
                buildString {
                    append("mut prop generated: Unit {\n")
                    if (missingGetter) append("get() { ${GenerateMembersHandler.UNIMPLEMENTED_BODY_TEXT} }\n")
                    if (missingSetter) append("set(value) { ${GenerateMembersHandler.UNIMPLEMENTED_BODY_TEXT} }\n")
                    append("}")
                },
            )
        val generatedBody = checkNotNull(generatedProperty.body)
        val existingBody = element.body
        val inserted =
            if (existingBody == null) {
                element.add(factory.createWhiteSpace(" "))
                val body = element.add(generatedBody) as CjPropertyBody
                body.accessors.first()
            } else {
                val closingBrace = checkNotNull(existingBody.node.findChildByType(CjTokens.RBRACE)?.psi)
                var firstInserted: CjPropertyAccessor? = null
                for (accessor in generatedBody.accessors) {
                    existingBody.addBefore(factory.createNewLine(), closingBrace)
                    val added = existingBody.addBefore(accessor, closingBrace) as CjPropertyAccessor
                    if (firstInserted == null) firstInserted = added
                    existingBody.addBefore(factory.createNewLine(), closingBrace)
                }
                checkNotNull(firstInserted)
            }
        inserted.bodyExpression?.let { updater.moveCaretTo(it.textRange.startOffset + 1) }
    }
}
