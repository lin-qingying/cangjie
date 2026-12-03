package org.cangnova.cangjie.cfir.types

import org.cangnova.cangjie.cfir.diagnostics.ConeSimpleDiagnostic
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticKind
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.symbols.constructType

/** 字面量、构造调用和推断共用真实 Array 声明身份；缺少 core 不合成伪名义类型。 */
fun CfirSession.constructStandardArrayType(elementType: ConeCangJieType): ConeRigidType {
    val symbol =
        symbolProvider.getClassLikeSymbolByClassId(StdlibClassIds.Array)
            ?: return ConeErrorType(ConeSimpleDiagnostic("std.core.Array declaration is unavailable", DiagnosticKind.NoCoreObject))
    return symbol.constructType(listOf(elementType)) as ConeRigidType
}

/** Array(Collection<T>) 的形参也必须沿用同一 session 的标准库接口身份。 */
fun CfirSession.constructStandardCollectionType(elementType: ConeCangJieType): ConeRigidType {
    val symbol =
        symbolProvider.getClassLikeSymbolByClassId(StdlibClassIds.Collection)
            ?: return ConeErrorType(ConeSimpleDiagnostic("std.core.Collection declaration is unavailable", DiagnosticKind.NoCoreObject))
    return symbol.constructType(listOf(elementType)) as ConeRigidType
}
