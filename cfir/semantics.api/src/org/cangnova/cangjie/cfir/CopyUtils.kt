package org.cangnova.cangjie.cfir

import org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.types.CfirImplicitTypeRef
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.CfirTypeRefOrigin
import org.cangnova.cangjie.cfir.types.CfirUserTypeRef
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.withReplacedSourceAndType
import org.cangnova.cangjie.source.CjSourceElement

/**
 * 基于现有 type ref 原型构造 resolved type ref。
 *
 * 若当前 type ref 已经 resolved，则保留原始 resolved 节点结构并替换 source/type；
 * 否则使用 [fallbackSource] 和可能存在的 user type ref 创建新的 resolved type ref。
 */
fun CfirTypeRef.resolvedTypeFromPrototype(
    type: ConeCangJieType,
    fallbackSource: CjSourceElement?,
): CfirResolvedTypeRef {
    if (this is CfirResolvedTypeRef) {
        return withReplacedSourceAndType(source ?: fallbackSource, type)
    }
    return type.toCfirResolvedTypeRef(source ?: fallbackSource, this)
}

/**
 * 判断函数返回类型是否仍是隐式类型，或已由函数体推断得到。
 *
 * 普通函数与匿名函数的 BODY 结果都保留 SEMANTIC 原型；已解出的返回变量仍是输出槽，
 * 不能在 lambda 重综合时变成源码声明的返回契约。显式 SOURCE 原型及 CJO 包装保持原有角色。
 */
fun CfirFunction.hasImplicitOrInferredReturnType(): Boolean =
    returnTypeRef is CfirImplicitTypeRef ||
        (
            (this is CfirNamedFunction || this is CfirAnonymousFunction) &&
                (
                    returnTypeRef.typeUseOrigin == CfirTypeRefOrigin.SEMANTIC ||
                        (
                            origin.fromSource &&
                                returnTypeRef.typeUseOrigin == CfirTypeRefOrigin.COMPILER_ADDED &&
                                (returnTypeRef as? CfirResolvedTypeRef)?.delegatedTypeRef?.typeUseOrigin == CfirTypeRefOrigin.SEMANTIC
                        )
                )
        )
