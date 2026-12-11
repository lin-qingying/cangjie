package org.cangnova.cangjie.cfir.resolve.providers

import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.interopInfo
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.resolve.toSymbol
import org.cangnova.cangjie.cfir.scopes.CfirCompilerFieldLookupCandidate
import org.cangnova.cangjie.cfir.scopes.CfirMemberScopeOwner
import org.cangnova.cangjie.cfir.scopes.impl.CfirClassMemberScopeKind
import org.cangnova.cangjie.cfir.scopes.impl.CfirClassSubstitutionScope
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.builtinTypes
import org.cangnova.cangjie.cfir.session.cangjieScopeProvider
import org.cangnova.cangjie.cfir.symbols.CfirClassDeclarationSymbol
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.ConeFunctionType
import org.cangnova.cangjie.cfir.types.ConePointerType
import org.cangnova.cangjie.cfir.types.coneType
import org.cangnova.cangjie.cfir.types.typeContext
import org.cangnova.cangjie.cfir.unwrapSubstitutionOverrides
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.type.AbstractTypeChecker

/**
 * 官方 Spawn 的句柄查找：先检查完整同名成员集合唯一，再检查函数签名。
 *
 * checker 与 SOURCE 生产器共用已发布的成员图和泛型替换；私有句柄是编译器绑定目标，
 * 不执行普通用户调用的成员访问检查，也不按参数个数预先筛掉其它重载。
 */
fun ConeClassLikeType.resolveSpawnSchedulerHandle(
    session: CfirSession,
    scopeSession: ScopeSession,
    useSiteFile: CfirFile,
): CfirNamedFunction? {
    val name = Name.identifier("getSchedulerHandle")
    val schedulerType = fullyExpandedType(session) as? ConeClassLikeType ?: return null
    val symbol = schedulerType.toSymbol(session) as? CfirClassDeclarationSymbol<*> ?: return null
    val scope =
        session.cangjieScopeProvider.getUseSiteMemberScope(
            classSymbol = symbol,
            useSiteSession = session,
            scopeSession = scopeSession,
            ownerType = schedulerType,
            dispatchReceiverType = schedulerType,
            scopeKind = CfirClassMemberScopeKind.USE_SITE,
            scopeOwner = CfirMemberScopeOwner.CompilerFieldLookup,
            memberRequiredPhase = CfirResolvePhase.STATUS,
        )
    val substituted = CfirClassSubstitutionScope(session, scope, schedulerType)
    val members = mutableListOf<CfirCompilerFieldLookupCandidate>()
    substituted.processCompilerFieldsByName(name, useSiteFile, members::add)
    val function = members.singleOrNull()?.symbol?.cfir as? CfirNamedFunction ?: return null
    // 官方在唯一性检查后比较声明本身的函数类型，而不是按 receiver 放宽泛型句柄契约。
    val declaration = function.unwrapSubstitutionOverrides()
    val actual =
        ConeFunctionType(
            declaration.valueParameters.map { it.returnTypeRef.coneType.fullyExpandedType(session) },
            declaration.returnTypeRef.coneType.fullyExpandedType(session),
            isCFunc = declaration.interopInfo?.resolvedAbi?.isCFunction == true,
            hasVariableLenArg = declaration.hasVariableLenArg,
        )
    val expected = ConeFunctionType(emptyList(), ConePointerType(session.builtinTypes.unitType))
    return function.takeIf { AbstractTypeChecker.isSubtypeOf(session.typeContext, actual, expected) == true }
}
