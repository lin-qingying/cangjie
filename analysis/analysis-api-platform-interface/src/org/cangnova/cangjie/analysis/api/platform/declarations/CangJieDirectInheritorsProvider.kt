package org.cangnova.cangjie.analysis.api.platform.declarations

import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.psi.search.GlobalSearchScope
import org.cangnova.cangjie.analysis.api.CaPlatformInterface
import org.cangnova.cangjie.analysis.api.platform.CaPlatformComponent
import org.cangnova.cangjie.psi.CjClass
import org.cangnova.cangjie.psi.CjClassLikeDeclaration
import org.cangnova.cangjie.psi.CjTypeStatement

/**
 * `CangJieDirectInheritorsProvider` 对位 Kotlin `KotlinDirectInheritorsProvider`。
 *
 * 平台实现负责在给定作用域内查找某个物理源码类或接口的直接仓颉继承/实现者（含 `extend` 声明）。
 */
@CaPlatformInterface
interface CangJieDirectInheritorsProvider : CaPlatformComponent {
    /**
     * 返回 [cjClass] 在 [scope] 中的所有直接仓颉继承者。
     *
     * [cjClass] 必须来自物理源码，而不是 dangling file。
     */
    fun getDirectCangJieInheritors(
        cjClass: CjClass,
        scope: GlobalSearchScope,
        includeLocalInheritors: Boolean = true,
    ): Iterable<CjClassLikeDeclaration> {
        return getDirectCangJieInheritors(
            baseDeclaration = cjClass as CjTypeStatement,
            scope = scope,
            includeLocalInheritors = includeLocalInheritors,
        ).filterIsInstance<CjClassLikeDeclaration>()
    }

    /**
     * 返回 [baseDeclaration]（`class` 或 `interface`）在 [scope] 中的所有直接仓颉继承/实现者。
     *
     * 结果包含直接继承的 `class`/`interface`、实现该接口的 `struct`/`enum`，以及 `extend T <: I` 声明。
     * 实现只允许触发到 `SUPER_TYPES` 阶段的惰性解析，不得触发函数体解析。
     */
    fun getDirectCangJieInheritors(
        baseDeclaration: CjTypeStatement,
        scope: GlobalSearchScope,
        includeLocalInheritors: Boolean = true,
    ): Iterable<CjTypeStatement> {
        val result = mutableListOf<CjTypeStatement>()
        processDirectCangJieInheritors(
            baseDeclaration = baseDeclaration,
            scope = scope,
            includeLocalInheritors = includeLocalInheritors,
        ) { inheritor ->
            result.add(inheritor)
            true
        }
        return result
    }

    /**
     * 以流式回调方式枚举 [baseDeclaration] 在 [scope] 中的直接继承/实现者。
     *
     * 当 [processor] 返回 `false` 时立即终止搜索并返回 `false`；完整遍历后返回 `true`。
     * 该入口供 Gutter 图标存在性快查（命中第 1 个即短路）与全量层级搜索共用。
     */
    fun processDirectCangJieInheritors(
        baseDeclaration: CjTypeStatement,
        scope: GlobalSearchScope,
        includeLocalInheritors: Boolean = true,
        processor: (CjTypeStatement) -> Boolean,
    ): Boolean

    @CaPlatformInterface
    companion object {
        fun getInstance(project: Project): CangJieDirectInheritorsProvider = project.service()

        fun getInstanceOrNull(project: Project): CangJieDirectInheritorsProvider? =
            project.getService(CangJieDirectInheritorsProvider::class.java)
    }
}
