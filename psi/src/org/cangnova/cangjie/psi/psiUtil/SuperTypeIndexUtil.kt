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
 */

package org.cangnova.cangjie.psi.psiUtil

import com.intellij.psi.stubs.StubElement
import org.cangnova.cangjie.psi.CjTypeAlias
import org.cangnova.cangjie.psi.CjUserType
import org.cangnova.cangjie.psi.stubs.CangJieNameReferenceExpressionStub
import org.cangnova.cangjie.psi.stubs.CangJieTypeAliasStub
import org.cangnova.cangjie.psi.stubs.CangJieTypeStatementStub
import org.cangnova.cangjie.psi.stubs.CangJieUserTypeStub
import org.cangnova.cangjie.psi.stubs.elements.CjStubElementTypes

/**
 * 将超类型或类型别名右值中的原始名称规范化为索引短名。
 *
 * 处理以下形式：
 * - 带泛型实参：`Base<Int64>` -> `Base`
 * - 带包/限定前缀：`pkg.sub.Base` -> `Base`
 * - 反引号转义标识符：`` `Base` `` -> `Base`
 * - 可空后缀或空白：裁剪后为空则返回 `null`
 */
fun normalizeSuperTypeShortName(rawName: String): String? {
    val trimmed = rawName.trim()
    if (trimmed.isEmpty()) return null
    val withoutGenerics = trimmed.substringBefore('<').trim()
    val withoutNullable = withoutGenerics.trimEnd('?').trim()
    val lastSegment = withoutNullable.substringAfterLast('.').trim()
    val unquoted = lastSegment.removeSurrounding("`").trim()
    if (unquoted.isEmpty() || unquoted.startsWith("<")) return null
    return unquoted
}

/**
 * 从类型声明或 `extend` 的 Stub 提取规范化后的去重超类型短名集合。
 *
 * 供宿主持久 StubIndex 写侧与 Standalone 内存倒排索引共用，确保两端索引键完全一致。
 */
fun CangJieTypeStatementStub<*>.extractIndexedSuperTypeShortNames(): List<String> {
    val rawNames = getSuperNames()
    if (rawNames.isEmpty()) return emptyList()
    val result = LinkedHashSet<String>(rawNames.size)
    for (rawName in rawNames) {
        normalizeSuperTypeShortName(rawName)?.let(result::add)
    }
    return if (result.isEmpty()) emptyList() else result.toList()
}

/**
 * 从 `typealias` Stub 的子桩树提取右值展开类型的短名，不触发 AST 解析。
 *
 * 结构路径：`CangJieTypeAliasStub` -> `TYPE_REFERENCE` -> `USER_TYPE` -> 直接子 `REFERENCE_EXPRESSION`。
 */
fun CangJieTypeAliasStub.extractExpandedShortName(): String? {
    val typeRefStub = findChildStubByType(CjStubElementTypes.TYPE_REFERENCE) ?: return null
    val userTypeStub =
        typeRefStub.findChildStubByType(CjStubElementTypes.USER_TYPE) as? CangJieUserTypeStub
            ?: return null
    return extractReferencedShortName(userTypeStub)
}

/**
 * 从 `CjTypeAlias` 提取右值展开类型的短名，优先走 Stub，无 Stub 时退回 PSI。
 */
fun CjTypeAlias.extractExpandedShortName(): String? {
    stub?.let { return it.extractExpandedShortName() }
    val userType = getTypeReference()?.typeElement as? CjUserType ?: return null
    val rawName = userType.referencedName ?: return null
    return normalizeSuperTypeShortName(rawName)
}

private fun extractReferencedShortName(userTypeStub: StubElement<*>): String? {
    for (child in userTypeStub.childrenStubs) {
        if (child is CangJieNameReferenceExpressionStub) {
            return normalizeSuperTypeShortName(child.getReferencedName())
        }
    }
    return null
}
