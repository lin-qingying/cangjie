package org.cangnova.cangjie.analysis.api.renderer.declarations.impl

import org.cangnova.cangjie.analysis.api.components.containingDeclaration
import org.cangnova.cangjie.analysis.api.renderer.declarations.CaCallableReturnTypeFilter
import org.cangnova.cangjie.analysis.api.renderer.declarations.CaDeclarationRenderer
import org.cangnova.cangjie.analysis.api.renderer.declarations.bodies.CaPropertyAccessorsRenderer
import org.cangnova.cangjie.analysis.api.renderer.declarations.modifiers.CaModifierListRenderer
import org.cangnova.cangjie.analysis.api.renderer.declarations.modifiers.CaQuickDocumentationModalityModifierProvider
import org.cangnova.cangjie.analysis.api.renderer.declarations.modifiers.CaQuickDocumentationModifierPolicy
import org.cangnova.cangjie.analysis.api.renderer.declarations.modifiers.CaRendererVisibilityModifierProvider
import org.cangnova.cangjie.analysis.api.renderer.declarations.renderers.callables.CaCallableSignatureRenderer
import org.cangnova.cangjie.analysis.api.symbols.CaClassLikeSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaConstructorSymbol
import org.cangnova.cangjie.rendering.CangJieSemanticKind

/** 所有 Quick Doc 消费方共用的定义头渲染策略。 */
object CaDeclarationRendererForQuickDocumentation {
    /**
     * 所有 Quick Doc 消费方统一使用的语义和文本格式，不按消费方类型分支。
     *
     * 同时集中定义短类型名、有效 modality、可见性、构造器所属类型名、局部绑定 `local`、Unit 返回类型和访问器展开规则。
     */
    val WITH_SHORT_NAMES: CaDeclarationRenderer =
        CaDeclarationRendererForSource.WITH_SHORT_NAMES.with {
            callableSignatureRenderer =
                CaCallableSignatureRenderer { analysisSession, symbol, keyword, declarationRenderer, printer ->
                    if (symbol !is CaConstructorSymbol) {
                        CaCallableSignatureRenderer.FOR_SOURCE.renderCallableSignature(
                            analysisSession,
                            symbol,
                            keyword,
                            declarationRenderer,
                            printer,
                        )
                        return@CaCallableSignatureRenderer
                    }

                    // 对齐 Kotlin Quick Doc（`public constructor Foo(...)`）：构造器在 `init` 关键字后展示所属类型名，
                    // 使调用点悬停时能直接辨识构造目标类型及其泛型参数。
                    val ownerSymbol =
                        with(analysisSession) {
                            (symbol.containingDeclaration as? CaClassLikeSymbol)
                                ?: symbol.containingClassId?.let(::getClassLikeSymbol)
                        }
                    printer {
                        " ".separated(
                            {
                                declarationRenderer.modifiersRenderer.renderDeclarationModifiers(analysisSession, symbol, this)
                                if (keyword != null) {
                                    declarationRenderer.keywordsRenderer.renderKeyword(analysisSession, keyword, symbol, this)
                                }
                            },
                            {
                                if (ownerSymbol != null) {
                                    declarationRenderer.nameRenderer.renderName(
                                        analysisSession,
                                        ownerSymbol.name,
                                        ownerSymbol,
                                        declarationRenderer,
                                        this,
                                    )
                                }
                                val typeParams =
                                    symbol.typeParameters.filter { typeParam ->
                                        declarationRenderer.typeParametersFilter.shouldRenderTypeParameter(
                                            analysisSession,
                                            symbol,
                                            typeParam,
                                        )
                                    }
                                if (typeParams.isNotEmpty()) {
                                    printCollection(typeParams, prefix = "<", postfix = ">", separator = ", ") { typeParam ->
                                        declarationRenderer.nameRenderer.renderName(
                                            analysisSession,
                                            typeParam.name,
                                            typeParam,
                                            declarationRenderer,
                                            this,
                                        )
                                    }
                                }
                            },
                        )
                        declarationRenderer.valueParametersRenderer.renderValueParameters(
                            analysisSession,
                            symbol,
                            declarationRenderer,
                            this,
                        )
                    }
                }
            modifiersRenderer =
                modifiersRenderer.with {
                    visibilityProvider = CaRendererVisibilityModifierProvider.WITH_IMPLICIT_VISIBILITY
                    modalityProvider = CaQuickDocumentationModalityModifierProvider
                    modifierListRenderer =
                        CaModifierListRenderer { analysisSession, symbol, renderer, printer ->
                            val modifiers =
                                buildList {
                                    CaQuickDocumentationModifierPolicy.localModifier(symbol)?.let(::add)
                                    val declModifiers =
                                        buildList {
                                            renderer.visibilityProvider.getVisibilityModifier(symbol)?.let(::add)
                                            renderer.modalityProvider.getModalityModifier(symbol)?.let(::add)
                                            addAll(renderer.otherModifiersProvider.getOtherModifiers(symbol))
                                        }.distinct()
                                            .let { renderer.modifiersSorter.sort(analysisSession, it, symbol) }
                                    addAll(declModifiers)
                                }.ifEmpty { return@CaModifierListRenderer }

                            printer {
                                // 修饰符（含 `local` 与 soft keyword 如 `open`、`sealed`、`redef`、`override`、`operator` 等）
                                // 统一并入同一列表，确保末尾始终有空格且全部标注为 KEYWORD。
                                printCollection(modifiers, separator = " ") { modifier ->
                                    printer.withSemanticAnnotation(CangJieSemanticKind.KEYWORD) {
                                        append(modifier)
                                    }
                                }
                                append(" ")
                            }
                        }
                }
            propertyAccessorsRenderer = CaPropertyAccessorsRenderer.NONE
            returnTypeFilter = CaCallableReturnTypeFilter.ALWAYS
        }
}
