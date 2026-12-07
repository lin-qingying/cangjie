package org.cangnova.cangjie.analysis.api.components

import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.CaSession
import org.cangnova.cangjie.analysis.api.lifetime.CaLifetimeOwner
import org.cangnova.cangjie.analysis.api.scopes.CaScope
import org.cangnova.cangjie.analysis.api.scopes.CaTypeScope
import org.cangnova.cangjie.analysis.api.types.CaType

/**
 * 具体类型的作用域查询协议。
 *
 * [CaScopeProvider.scope] 提供符号查询，[typeScope] 提供同一实际接收者作用域的应用签名查询。
 * 两种视图都使用完整类型实参；`Box<Int64>` 的应用签名包含 `Int64`。
 * [declarationScope] 将已经持有的类型作用域投影成符号视图，不重新选择其 owner。
 *
 * 对齐 Kotlin Analysis API 的 `KaScopeProvider.scope` / `KaTypeScope.declarationScope`。
 */
@CaExperimentalApi
@OptIn(CaExperimentalApi::class)
interface CaTypeScopeProvider : CaLifetimeOwner {
    /**
     * 该类型作为**具体类型**时的成员作用域；错误类型或无法构造成员视图时返回 `null`。
     *
     * 进入本入口的类型必须携带实际类型实参（`Box<Int64>`）；类型变量按其上界展开，
     * 交叉类型合并各分支的成员，ideal primitive 类型按 primitive extend 规则处理。
     */
    val CaType.typeScope: CaTypeScope?

    /**
     * 当前类型作用域的声明符号视图，复用同一底层作用域和它的成员关系。
     * 符号身份由符号构建器处理，不能通过重新构造未替换 scope 推断。
     */
    val CaTypeScope.declarationScope: CaScope
}

/**
 * 自动生成的 context 桥接。请勿手工修改。
 *
 * 对齐 Kotlin Analysis API `KaTypeScopeProvider` 的 context bridge。
 */
@OptIn(CaExperimentalApi::class)
context(session: CaSession)
val CaType.typeScope: CaTypeScope?
    get() = with(session) { typeScope }

/**
 * 自动生成的 context 桥接。请勿手工修改。
 *
 * 对齐 Kotlin Analysis API `KaTypeScopeProvider` 的 context bridge。
 */
@OptIn(CaExperimentalApi::class)
context(session: CaSession)
val CaTypeScope.declarationScope: CaScope
    get() = with(session) { declarationScope }
