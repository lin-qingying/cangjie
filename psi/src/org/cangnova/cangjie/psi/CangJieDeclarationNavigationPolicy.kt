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

package org.cangnova.cangjie.psi

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.psi.PsiElement
import org.cangnova.cangjie.parsing.compilationParsingResultOrNull

/**
 * 定义 `CangJieDeclarationNavigationPolicy` 接口，约束仓颉 PSI节点或服务需要暴露的结构能力。
 */
interface CangJieDeclarationNavigationPolicy {
    /**
     * 提供 `getOriginalElement` 操作，封装仓颉 PSI节点的访问、构造或判断逻辑。
     */
    fun getOriginalElement(declaration: CjDeclaration): CjElement
    /**
     * 提供 `getNavigationElement` 操作，封装仓颉 PSI节点的访问、构造或判断逻辑。
     */
    fun getNavigationElement(declaration: CjDeclaration): CjElement

    /** 将已发布的生成声明投影到产生它的物理宏调用。 */
    fun getMacroNavigationElement(element: CjElement): CjElement?
}

internal fun CjElement.findMacroNavigationElement(): CjElement? {
    // 生成片段可以有不同 PSI 文件外壳；是否为已发布生成声明由 policy 的 exact source 索引裁决。
    if (!isValid) return null
    return ApplicationManager.getApplication().getService(CangJieDeclarationNavigationPolicy::class.java)
        ?.getMacroNavigationElement(this)
}

/** 编译器保持 target 对象；平台导航按本代完整对应返回真实来源，退休产品直接取消请求。 */
internal fun CjElement.findCompilationNavigationElement(): PsiElement? {
    val product = (containingFile as? CjFile)?.compilationParsingResultOrNull() ?: return null
    if (!product.isCurrent()) throw ProcessCanceledException()
    val original = product.originalElementOrNull(this) ?: return null
    return original.takeUnless { it === this }?.navigationElement
}
