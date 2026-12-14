package org.cangnova.cangjie.cfir.types

import org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.scopes.CfirStoredFunctionMember
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterType
import org.cangnova.cangjie.type.AbstractTypeChecker

/**
 * 原生返回相容性只消费完成的存储类型与上界；不在归并期间读取 symbol 或 alias。
 */
internal fun areStoredFunctionReturnTypesCompatible(
    parent: CfirStoredFunctionMember,
    child: CfirStoredFunctionMember,
    session: CfirSession,
): Boolean {
    if (child.returnType is ConeTypeParameterType && !AbstractTypeChecker.equalTypes(session.typeContext, parent.returnType, child.returnType)) {
        fun hasConcreteClass(type: ConeCangJieType): Boolean = when (type) {
            is ConeIntersectionType -> type.intersectedTypes.any(::hasConcreteClass)
            is ConeClassLikeType -> !type.isInterface
            else -> false
        }
        if (child.returnUpperBounds.none(::hasConcreteClass)) return false
    }
    return AbstractTypeChecker.isSubtypeOfWithoutImplicitBoxing(session.typeContext, child.returnType, parent.returnType)
}

/**
 * 仓颉 ChkLamExpr 的返回义务属于完整函数值。实参诊断和 CS 返回约束诊断共用真实函数签名，
 * 保留原参数、函数种类和类型属性；约束系统自身仍比较返回槽，不改变其推断表示。
 */
fun CfirAnonymousFunction.functionTypeForReturnMismatch(
    returnType: ConeCangJieType,
    session: CfirSession,
    useExpectedParameters: Boolean,
): ConeFunctionType {
    val expectedSignature = matchingParameterFunctionType?.fullyExpandedType(session) as? ConeFunctionType
    val parameters =
        if (useExpectedParameters && expectedSignature != null) {
            expectedSignature.parameterTypes
        } else {
            valueParameters.map { checkNotNull(it.returnTypeRef.coneTypeOrNull) }
        }
    return ConeFunctionType(
        parameterTypes = parameters,
        returnType = returnType,
        isCFunc = expectedSignature?.isCFunc ?: false,
        isClosureType = expectedSignature?.isClosureType ?: false,
        hasVariableLenArg = expectedSignature?.hasVariableLenArg ?: false,
        attributes = expectedSignature?.attributes ?: ConeAttributes.Empty,
    )
}
