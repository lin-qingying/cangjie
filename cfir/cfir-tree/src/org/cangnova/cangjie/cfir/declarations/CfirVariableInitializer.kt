package org.cangnova.cangjie.cfir.declarations

import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.visitors.CfirTransformer

/** 实际初始化拥有槽；模式 binding 的宿主整值查询不构成自己的表达式子树。 */
val CfirVariable.ownedInitializerExpression: CfirExpression?
    get() = when (this) {
        is CfirPatternBindingVariable -> ownedInitializer
        else -> initializer
    }

/** 声明解析与后续近似共用物理初始化槽，保留 binding 查询属性的不可变所有权合同。 */
fun <D> CfirVariable.transformOwnedInitializer(transformer: CfirTransformer<D>, data: D): CfirVariable =
    when (this) {
        is CfirPatternBindingVariable -> transformOwnedInitializer(transformer, data)
        else -> transformInitializer(transformer, data)
    }
