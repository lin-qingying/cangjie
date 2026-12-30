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

import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace
import org.cangnova.cangjie.lexer.cdoc.psi.CDoc
import org.cangnova.cangjie.psi.CjDeclaration
import org.cangnova.cangjie.psi.CjDeclarationModifierList
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjPackageDirective

/**
 * 提供 `findDocComment` 操作，封装PSI 工具节点的访问、构造或判断逻辑。
 */
fun findDocComment(declaration: CjDeclaration): CDoc? {
    val containingFile = declaration.containingFile
    if (containingFile is CjFile && containingFile.isCompiled) {
        // can't use containingCjFile due to non-physical code fragments, e.g. ssr
        return null
    }
    declaration.allChildren
        .flatMap {
            if (it is CjDeclarationModifierList) {
                return@flatMap it.children.asSequence()
            }
            sequenceOf(it)
        }
        .dropWhile { it !is CDoc }
        .firstOrNull()
        ?.let { return it as? CDoc }

    // 文件头的 `/** ... */ package ...` 在默认 edge binder 下会挂在 CjFile 直接子节点、紧邻 CjPackageDirective 之前。
    if (declaration is CjPackageDirective && declaration.qualifiedName.isNotEmpty()) {
        var sibling: PsiElement? = declaration.prevSibling
        while (sibling is PsiWhiteSpace || (sibling is PsiComment && sibling !is CDoc)) {
            sibling = sibling.prevSibling
        }
        if (sibling is CDoc) return sibling
    }
    return null
}
