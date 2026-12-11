/*
 * Copyright 2010-2024 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.cangnova.cangjie.analysis.low.level.api.cfir

import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirResolvableModuleSession
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.llCfirResolvableSession
import org.cangnova.cangjie.cfir.CfirElementWithResolveState
import org.cangnova.cangjie.cfir.ThreadSafeMutableState
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.resolve.lookupSuperTypes
import org.cangnova.cangjie.cfir.resolve.toClassLikeSymbol
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.symbols.CfirLazyDeclarationResolver
import org.cangnova.cangjie.cfir.types.coneTypeOrNull

/**
 * low-level CFIR session 暴露给 CFIR 树的 lazy declaration resolver 实现。
 */
@ThreadSafeMutableState
internal class LLCfirLazyDeclarationResolver : CfirLazyDeclarationResolver() {
    /**
     * low-level resolver 的阶段开始回调由模块级 lazy resolver 处理，这里保持空实现。
     */
    override fun startResolvingPhase(phase: CfirResolvePhase) {}

    /**
     * low-level resolver 的阶段结束回调由模块级 lazy resolver 处理，这里保持空实现。
     */
    override fun finishResolvingPhase(phase: CfirResolvePhase) {}

    /**
     * 将单个 CFIR 元素推进到指定解析阶段。
     */
    override fun lazyResolveToPhase(
        element: CfirElementWithResolveState,
        toPhase: CfirResolvePhase,
    ) {
        assertLazyResolveAllowed()
        val session = element.llCfirResolvableSession ?: return
        session.moduleComponents.cfirModuleLazyDeclarationResolver.lazyResolve(
            target = element,
            toPhase = toPhase,
        )
    }

    /**
     * 将 class 本身和 callable 成员推进到指定解析阶段。
     */
    override fun lazyResolveToPhaseWithCallableMembers(
        clazz: CfirClassDeclaration,
        toPhase: CfirResolvePhase,
    ) {
        assertLazyResolveAllowed()
        val session = clazz.llCfirResolvableSession ?: return
        lazyResolveWithOwnCallableMembers(clazz, session, toPhase)

        if (toPhase == CfirResolvePhase.STATUS && clazz.declarations.none { it is CfirCallableDeclaration }) {
            for (superType in clazz.superTypeRefs) {
                val classSymbol =
                    superType.coneTypeOrNull?.toClassLikeSymbol(session) as? org.cangnova.cangjie.cfir.symbols.CfirClassDeclarationSymbol<*>
                        ?: continue
                lazyResolveToPhaseWithCallableMembers(classSymbol.cfir, toPhase)
            }
        }
    }

    /** 每个真实 class-like 身份只访问一次，父层次解析复用各自所属模块的正常 callable 目标。 */
    override fun lazyResolveToPhaseWithCallableMembersInSupertypes(
        clazz: CfirClassDeclaration,
        useSiteSession: CfirSession,
        toPhase: CfirResolvePhase,
    ) {
        assertLazyResolveAllowed()
        lazyResolveWithOwnCallableMembers(clazz, toPhase)
        for (superType in lookupSuperTypes(clazz, lookupInterfaces = true, deep = true, useSiteSession, substituteTypes = false)) {
            val declaration = superType.toClassLikeSymbol(useSiteSession)?.cfir as? CfirClassDeclaration ?: continue
            lazyResolveWithOwnCallableMembers(declaration, toPhase)
        }
    }

    /** 只解析当前名义声明及自身 callable；alias 展开归共同 supertype supplier。 */
    private fun lazyResolveWithOwnCallableMembers(
        clazz: CfirClassDeclaration,
        toPhase: CfirResolvePhase,
    ) {
        val session = clazz.llCfirResolvableSession ?: return
        lazyResolveWithOwnCallableMembers(clazz, session, toPhase)
    }

    private fun lazyResolveWithOwnCallableMembers(
        clazz: CfirClassDeclaration,
        session: LLCfirResolvableModuleSession,
        toPhase: CfirResolvePhase,
    ) {
        session.moduleComponents.cfirModuleLazyDeclarationResolver.lazyResolveWithCallableMembers(clazz, toPhase)
    }

    /**
     * 递归推进目标元素及其声明子树到指定解析阶段。
     */
    override fun lazyResolveToPhaseRecursively(
        element: CfirElementWithResolveState,
        toPhase: CfirResolvePhase,
    ) {
        assertLazyResolveAllowed()
        val session = element.llCfirResolvableSession ?: return
        session.moduleComponents.cfirModuleLazyDeclarationResolver.lazyResolveRecursively(
            target = element,
            toPhase = toPhase,
        )
    }
}
