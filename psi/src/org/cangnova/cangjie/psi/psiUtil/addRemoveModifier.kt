/*
 * Copyright 2026 LinQingYing. and contributors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * The use of this source code is governed by the Apache License 2.0,
 * which allows users to freely use, modify, and distribute the code,
 * provided they adhere to the terms of the license.
 *
 * The software is provided "as-is", and the authors are not responsible for
 * any damages or issues arising from its use.
 *
 */

package org.cangnova.cangjie.psi.psiUtil

import org.cangnova.cangjie.lexer.CjKeywordToken
import org.cangnova.cangjie.lexer.CjModifierKeywordToken
import org.cangnova.cangjie.lexer.CjTokens.*
import org.cangnova.cangjie.psi.*
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace

/**
 * 提供 `Sequence` 操作，封装PSI 工具节点的访问、构造或判断逻辑。
 */
inline fun <reified T : Any> Sequence<*>.firstIsInstanceOrNull(): T? {
    for (element in this) if (element is T) return element
    return null
}

/**
 * 提供 `addModifier` 操作，封装PSI 工具节点的访问、构造或判断逻辑。
 */
fun addModifier(owner: CjModifierListOwner, modifier: CjKeywordToken) {
    val modifierList = owner.modifierList
    if (modifierList == null) {
        createModifierList(modifier.value, owner)
    } else {
        addModifier(modifierList, modifier)
    }
}

/**
 * 执行 `addModifierList` 内部辅助逻辑，支撑PSI 工具节点的结构解析与访问。
 */
private fun CjModifierListOwner.addModifierList(newModifierList: CjModifierList): CjModifierList {
    val anchor =
        firstChild!!
            .siblings(forward = true)
            .dropWhile { it is PsiComment || it is PsiWhiteSpace }
            .first()
    val inserted = addBefore(newModifierList, anchor) as CjModifierList
    // PSI 节点插入不会自动补词法分隔；新 modifierList 与 func/prop 等关键字必须显式分开。
    if (inserted.nextSibling !is PsiWhiteSpace) {
        addAfter(CjPsiFactory(project).createWhiteSpace(), inserted)
    }
    return inserted
}

/**
 * 执行 `createModifierList` 内部辅助逻辑，支撑PSI 工具节点的结构解析与访问。
 */
private fun createModifierList(
    text: String,
    owner: CjModifierListOwner,
): CjModifierList = owner.addModifierList(CjPsiFactory(owner.project).createModifierList(text))

/**
 * 提供 `addModifier` 操作，封装PSI 工具节点的访问、构造或判断逻辑。
 */
internal fun addModifier(
    modifierList: CjModifierList,
    modifier: CjKeywordToken,
) {
    if (modifierList.hasModifier(modifier)) return

    val newModifier = CjPsiFactory(modifierList.project).createModifier(modifier)
    val modifierToReplace =
        MODIFIERS_TO_REPLACE[modifier]
            ?.mapNotNull { modifierList.getModifier(it) }
            ?.firstOrNull()

    if (modifierToReplace != null) {
        // 原位替换保留相邻空白和注释，也适用于 private override 等多修饰符声明。
        modifierToReplace.replace(newModifier)
    } else {
        val newModifierOrder = MODIFIERS_ORDER.indexOf(modifier)

        fun placeAfter(child: PsiElement): Boolean {
            if (child is PsiWhiteSpace) return false

            val elementType = child.node!!.elementType
            val order = MODIFIERS_ORDER.indexOf(elementType)
            return newModifierOrder > order
        }

        val lastChild = modifierList.lastChild
        val anchor =
            lastChild?.siblings(forward = false)?.firstOrNull(::placeAfter).let {
                when {
                    it?.nextSibling is PsiWhiteSpace && it is PsiComment -> it.nextSibling
                    it == null && modifierList.firstChild is PsiWhiteSpace -> modifierList.firstChild
                    else -> it
                }
            }
        val inserted = modifierList.addAfter(newModifier, anchor)
        val factory = CjPsiFactory(modifierList.project)
        // 新节点与两侧 token 分隔，不依赖 IDE 格式化器；LSP/ModCommand 也必须得到可解析源码。
        val previous = inserted.prevSibling
        if (previous != null && previous !is PsiWhiteSpace) {
            val separator =
                if (previous is PsiComment && previous.text.startsWith("//")) {
                    factory.createNewLine()
                } else {
                    factory.createWhiteSpace()
                }
            modifierList.addBefore(separator, inserted)
        }
        if (inserted.nextSibling != null && inserted.nextSibling !is PsiWhiteSpace) {
            modifierList.addAfter(factory.createWhiteSpace(), inserted)
        }
    }
}

/**
 * 提供 `removeModifier` 操作，封装PSI 工具节点的访问、构造或判断逻辑。
 */
fun removeModifier(owner: CjModifierListOwner, modifier: CjKeywordToken) {
    owner.modifierList?.let {
        it.getModifier(modifier)?.delete()
        if (it.firstChild == null) {
            it.delete()
            return
        }

        val lastChild = it.lastChild
        if (lastChild is PsiComment) {
            it.addAfter(CjPsiFactory(owner.project).createNewLine(), lastChild)
        }
    }
}

/**
 * 提供 `sortModifiers` 操作，封装PSI 工具节点的访问、构造或判断逻辑。
 */
fun sortModifiers(modifiers: List<CjModifierKeywordToken>): List<CjModifierKeywordToken> =
    modifiers.sortedBy {
        val index = MODIFIERS_ORDER.indexOf(it)
        if (index == -1) Int.MAX_VALUE else index
    }

/**
 * 保存 `MODIFIERS_TO_REPLACE` 的内部状态，供PSI 工具实现维护节点缓存或解析上下文。
 */
private val MODIFIERS_TO_REPLACE =
    mapOf(
        OVERRIDE_KEYWORD to listOf(OPEN_KEYWORD),
        ABSTRACT_KEYWORD to listOf(OPEN_KEYWORD),
        OPEN_KEYWORD to listOf(ABSTRACT_KEYWORD),
//    FINAL_KEYWORD to listOf(ABSTRACT_KEYWORD, OPEN_KEYWORD),
        PUBLIC_KEYWORD to listOf(PROTECTED_KEYWORD, PRIVATE_KEYWORD, INTERNAL_KEYWORD),
        PROTECTED_KEYWORD to listOf(PUBLIC_KEYWORD, PRIVATE_KEYWORD, INTERNAL_KEYWORD),
        PRIVATE_KEYWORD to listOf(PUBLIC_KEYWORD, PROTECTED_KEYWORD, INTERNAL_KEYWORD),
        INTERNAL_KEYWORD to listOf(PUBLIC_KEYWORD, PROTECTED_KEYWORD, PRIVATE_KEYWORD),
    )

/**
 * 保存 `MODIFIERS_ORDER`，供PSI 工具流程读取节点结构或语义信息。
 */
val MODIFIERS_ORDER =
    listOf(
        PUBLIC_KEYWORD,
        PROTECTED_KEYWORD,
        PRIVATE_KEYWORD,
        INTERNAL_KEYWORD,
        OPEN_KEYWORD,
        ABSTRACT_KEYWORD,
        SEALED_KEYWORD,
        STATIC_KEYWORD,
        CONST_KEYWORD,
        OVERRIDE_KEYWORD,
        REDEF_KEYWORD,
        ENUM_KEYWORD,
        MUT_KEYWORD,
        OPERATOR_KEYWORD,
    )
