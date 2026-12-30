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

package org.cangnova.cangjie.codeinsight.api.navigation

import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.psi.search.GlobalSearchScope
import org.cangnova.cangjie.psi.CjDeclaration
import org.cangnova.cangjie.psi.CjTypeStatement

/**
 * 仓颉继承与覆盖导航关系的语义种类。
 */
enum class CangJieHierarchyRelationKind {
    /** 重写父类的 `open` 实例成员。 */
    OVERRIDES,

    /** 实现抽象类或接口中的抽象成员。 */
    IMPLEMENTS,

    /** 使用 `redef` 重定义父类型的静态成员。 */
    REDEFS,

    /** 类型继承、接口继承、类型实现接口或 `extend` 扩展实现接口。 */
    SUBTYPES,
}

/**
 * 继承/覆盖导航查询返回的一条目标声明记录。
 */
data class CangJieHierarchyTarget(
    /** 目标源码或反编译声明 PSI。 */
    val declaration: CjDeclaration,

    /** 目标与查询源之间的继承/覆盖关系种类。 */
    val relationKind: CangJieHierarchyRelationKind,
)

/**
 * 仓颉继承层级与重写导航的共享核心服务契约（IDE 与 LSP 共用）。
 *
 * 职责边界：
 * - 向上查询（`findDirectSuperTargets`）：基于 Analysis API 解析直接父类、超接口、被重写/实现/重定义成员；
 * - 向下查询（`processInheritors` / `processOverridingMembers`）：基于平台 `CangJieDirectInheritorsProvider`
 *   进行索引缩圈与语义精确核验，支持流式早停，供 Gutter 图标存在性快查与 `Ctrl+Alt+B` 全量搜索复用。
 */
interface CangJieHierarchyNavigationService {
    /**
     * 查找 [declaration] 直接覆盖或直接继承的父级声明列表。
     *
     * 支持函数、属性、属性访问器、类、接口、结构体、枚举及 `extend` 声明。
     */
    fun findDirectSuperTargets(declaration: CjDeclaration): List<CangJieHierarchyTarget>

    /**
     * 流式枚举 [typeStatement] 在 [scope] 中的直接或传递继承/实现者（含 `extend` 实现）。
     *
     * 当 [processor] 返回 `false` 时立即终止并返回 `false`；完整遍历结束返回 `true`。
     */
    fun processInheritors(
        typeStatement: CjTypeStatement,
        scope: GlobalSearchScope,
        deep: Boolean = true,
        processor: (CangJieHierarchyTarget) -> Boolean,
    ): Boolean

    /**
     * 流式枚举 [member] 在 [scope] 中的重写、实现或 `redef` 子成员。
     *
     * 当 [processor] 返回 `false` 时立即终止并返回 `false`；完整遍历结束返回 `true`。
     */
    fun processOverridingMembers(
        member: CjDeclaration,
        scope: GlobalSearchScope,
        deep: Boolean = true,
        processor: (CangJieHierarchyTarget) -> Boolean,
    ): Boolean

    /**
     * 判断 [typeStatement] 在 [scope] 中是否至少存在一个继承/实现者（命中第 1 个即早停）。
     */
    fun hasInheritors(
        typeStatement: CjTypeStatement,
        scope: GlobalSearchScope,
    ): Boolean = !processInheritors(typeStatement, scope, deep = false) { false }

    /**
     * 判断 [member] 在 [scope] 中是否至少存在一个重写/实现/`redef` 成员（命中第 1 个即早停）。
     */
    fun hasOverridingMembers(
        member: CjDeclaration,
        scope: GlobalSearchScope,
    ): Boolean = !processOverridingMembers(member, scope, deep = true) { false }

    companion object {
        fun getInstance(project: Project): CangJieHierarchyNavigationService = project.service()

        fun getInstanceOrNull(project: Project): CangJieHierarchyNavigationService? =
            project.getService(CangJieHierarchyNavigationService::class.java)
    }
}
