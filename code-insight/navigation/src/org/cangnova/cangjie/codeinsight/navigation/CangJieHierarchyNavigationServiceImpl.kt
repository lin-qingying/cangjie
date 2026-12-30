@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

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

package org.cangnova.cangjie.codeinsight.navigation

import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.Project
import com.intellij.psi.search.GlobalSearchScope
import org.cangnova.cangjie.analysis.api.CaSession
import org.cangnova.cangjie.analysis.api.analyze
import org.cangnova.cangjie.analysis.api.components.allOverriddenSymbols
import org.cangnova.cangjie.analysis.api.components.directlyOverriddenSymbols
import org.cangnova.cangjie.analysis.api.components.isEquivalentTo
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieDirectInheritorsProvider
import org.cangnova.cangjie.analysis.api.symbols.CaCallableSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaClassSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaExtendSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaFunctionSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPropertySymbol
import org.cangnova.cangjie.analysis.api.symbols.CaSymbolModality
import org.cangnova.cangjie.analysis.api.symbols.CaSymbolVisibility
import org.cangnova.cangjie.analysis.api.symbols.symbol
import org.cangnova.cangjie.codeinsight.api.navigation.CangJieHierarchyNavigationService
import org.cangnova.cangjie.codeinsight.api.navigation.CangJieHierarchyRelationKind
import org.cangnova.cangjie.codeinsight.api.navigation.CangJieHierarchyTarget
import org.cangnova.cangjie.lexer.CjTokens
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.psi.CjClass
import org.cangnova.cangjie.psi.CjDeclaration
import org.cangnova.cangjie.psi.CjExtend
import org.cangnova.cangjie.psi.CjInterface
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjProperty
import org.cangnova.cangjie.psi.CjPropertyAccessor
import org.cangnova.cangjie.psi.CjTypeStatement
import org.cangnova.cangjie.psi.psiUtil.getSuperNames
import org.cangnova.cangjie.psi.psiUtil.normalizeSuperTypeShortName
import org.cangnova.cangjie.psi.psiUtil.parentOfType

/**
 * 仓颉继承层级与重写导航的默认实现。
 *
 * 设计要点（对齐 Kotlin K2）：
 * 1. 向上查询只走局部 Analysis API，不触发全局索引；
 * 2. 向下查询依托平台 `CangJieDirectInheritorsProvider` 做索引缩圈，再通过 Analysis API 精确核验；
 * 3. 全链路采用流式 `processor` 协议，Gutter 图标存在性快查命中首个即短路返回；
 * 4. 显式处理仓颉特色语义：`extend T <: I`、`redef` 静态重定义、省略 `override` 的接口实现、默认非 `open`。
 */
internal class CangJieHierarchyNavigationServiceImpl(
    private val project: Project,
) : CangJieHierarchyNavigationService {
    override fun findDirectSuperTargets(declaration: CjDeclaration): List<CangJieHierarchyTarget> {
        ProgressManager.checkCanceled()
        return when (declaration) {
            is CjNamedFunction,
            is CjProperty,
            is CjPropertyAccessor,
            -> findDirectSuperCallableTargets(declaration)

            is CjExtend -> findDirectSuperExtendTargets(declaration)

            is CjTypeStatement -> findDirectSuperTypeTargets(declaration)

            else -> emptyList()
        }
    }

    override fun processInheritors(
        typeStatement: CjTypeStatement,
        scope: GlobalSearchScope,
        deep: Boolean,
        processor: (CangJieHierarchyTarget) -> Boolean,
    ): Boolean {
        if (!canBeInheritedSyntaxCheck(typeStatement)) {
            return true
        }
        val directProvider = CangJieDirectInheritorsProvider.getInstanceOrNull(project) ?: return true

        val visitedReported = LinkedHashSet<CjTypeStatement>()
        val visitedExpanded = LinkedHashSet<CjTypeStatement>()
        val queue = ArrayDeque<CjTypeStatement>()
        visitedExpanded.add(typeStatement)
        queue.addLast(typeStatement)

        while (queue.isNotEmpty()) {
            ProgressManager.checkCanceled()
            val current = queue.removeFirst()
            val keepGoing =
                directProvider.processDirectCangJieInheritors(
                    baseDeclaration = current,
                    scope = scope,
                    includeLocalInheritors = true,
                ) { inheritor ->
                    ProgressManager.checkCanceled()
                    if (inheritor == typeStatement) return@processDirectCangJieInheritors true

                    if (visitedReported.add(inheritor)) {
                        if (!processor(CangJieHierarchyTarget(inheritor, CangJieHierarchyRelationKind.SUBTYPES))) {
                            return@processDirectCangJieInheritors false
                        }
                    }

                    if (deep) {
                        when (inheritor) {
                            is CjClass,
                            is CjInterface,
                            -> {
                                if (canBeInheritedSyntaxCheck(inheritor) && visitedExpanded.add(inheritor)) {
                                    queue.addLast(inheritor)
                                }
                            }

                            is CjExtend -> {
                                // `extend Base <: I` 使 `Base` 的子类也间接实现了 `I`，需将可继承的 `Base` 入队继续向下发现。
                                resolveExtendedInheritableClass(inheritor)?.let { extendedClass ->
                                    if (visitedExpanded.add(extendedClass)) {
                                        queue.addLast(extendedClass)
                                    }
                                }
                            }
                        }
                    }
                    true
                }
            if (!keepGoing) return false
            if (!deep) break
        }
        return true
    }

    override fun processOverridingMembers(
        member: CjDeclaration,
        scope: GlobalSearchScope,
        deep: Boolean,
        processor: (CangJieHierarchyTarget) -> Boolean,
    ): Boolean {
        val normalizedMember =
            when (member) {
                is CjPropertyAccessor -> member.parentOfType<CjProperty>() ?: return true
                is CjNamedFunction, is CjProperty -> member
                else -> return true
            }
        val memberName = normalizedMember.name ?: return true
        if (normalizedMember.hasModifier(CjTokens.PRIVATE_KEYWORD)) return true

        val ownerType = normalizedMember.parentOfType<CjTypeStatement>() ?: return true
        if (ownerType is CjExtend || !canBeInheritedSyntaxCheck(ownerType)) {
            return true
        }

        val memberDescriptor =
            analyze(normalizedMember) {
                val baseSymbol = normalizedMember.symbol as? CaCallableSymbol ?: return@analyze null
                if (baseSymbol.visibility == CaSymbolVisibility.PRIVATE) return@analyze null
                val isStatic = baseSymbol.isStaticCallable()
                val modality = baseSymbol.modality
                // 仓颉中：interface 成员天然可被实现；class 的非 static 成员必须为 OPEN/ABSTRACT 才可被重写；
                // static 成员在 open/abstract class 中只要非 private 即可被子类 redef。
                val isOverridable =
                    when {
                        ownerType is CjInterface -> true
                        isStatic -> true
                        modality == CaSymbolModality.OPEN || modality == CaSymbolModality.ABSTRACT -> true
                        else -> false
                    }
                if (!isOverridable) return@analyze null
                BaseMemberDescriptor(
                    symbolPointer = baseSymbol.createPointer(),
                    isStatic = isStatic,
                    isAbstract = modality == CaSymbolModality.ABSTRACT,
                )
            } ?: return true

        val reported = LinkedHashSet<CjDeclaration>()
        return processInheritors(ownerType, scope, deep = true) { target ->
            val inheritor = target.declaration as? CjTypeStatement ?: return@processInheritors true
            val candidates = findSameKindMembersByName(inheritor, normalizedMember, memberName)
            for (candidate in candidates) {
                ProgressManager.checkCanceled()
                if (candidate == normalizedMember || candidate in reported) continue

                val matches =
                    analyze(candidate) {
                        val restoredBase = memberDescriptor.symbolPointer.restoreSymbol(this) ?: return@analyze false
                        val candidateSymbol = candidate.symbol as? CaCallableSymbol ?: return@analyze false
                        val overridden =
                            if (deep) {
                                candidateSymbol.allOverriddenSymbols
                            } else {
                                candidateSymbol.directlyOverriddenSymbols
                            }
                        overridden.any { it.isEquivalentTo(restoredBase) }
                    }
                if (!matches) continue

                reported.add(candidate)
                val relationKind =
                    when {
                        memberDescriptor.isStatic -> CangJieHierarchyRelationKind.REDEFS
                        memberDescriptor.isAbstract -> CangJieHierarchyRelationKind.IMPLEMENTS
                        else -> CangJieHierarchyRelationKind.OVERRIDES
                    }
                if (!processor(CangJieHierarchyTarget(candidate, relationKind))) {
                    return@processInheritors false
                }
            }
            true
        }
    }

    private fun findDirectSuperCallableTargets(declaration: CjDeclaration): List<CangJieHierarchyTarget> {
        return analyze(declaration) {
            val symbol = declaration.symbol as? CaCallableSymbol ?: return@analyze emptyList()
            val currentIsStatic = symbol.isStaticCallable()
            val seen = LinkedHashSet<CjDeclaration>()
            val result = mutableListOf<CangJieHierarchyTarget>()

            for (overridden in symbol.directlyOverriddenSymbols) {
                val targetPsi = overridden.psi as? CjDeclaration ?: continue
                if (targetPsi == declaration || !seen.add(targetPsi)) continue

                val relationKind =
                    when {
                        currentIsStatic || overridden.isStaticCallable() -> CangJieHierarchyRelationKind.REDEFS
                        overridden.modality == CaSymbolModality.ABSTRACT -> CangJieHierarchyRelationKind.IMPLEMENTS
                        else -> CangJieHierarchyRelationKind.OVERRIDES
                    }
                result.add(CangJieHierarchyTarget(targetPsi, relationKind))
            }
            result
        }
    }

    private fun findDirectSuperTypeTargets(typeStatement: CjTypeStatement): List<CangJieHierarchyTarget> {
        val explicitSuperShortNames =
            typeStatement
                .getSuperNames()
                .mapNotNull(::normalizeSuperTypeShortName)
                .toSet()
        return analyze(typeStatement) {
            val classSymbol = typeStatement.symbol as? CaClassSymbol ?: return@analyze emptyList()
            val seen = LinkedHashSet<CjDeclaration>()
            val result = mutableListOf<CangJieHierarchyTarget>()

            for (superType in classSymbol.superTypes) {
                val superClass = superType.classLikeSymbol as? CaClassSymbol ?: continue
                if (superClass.isImplicitRootObject() &&
                    superClass.classId?.shortClassName?.asString() !in explicitSuperShortNames
                ) {
                    continue
                }
                val targetPsi = superClass.psi as? CjDeclaration ?: continue
                if (targetPsi == typeStatement || !seen.add(targetPsi)) continue
                result.add(CangJieHierarchyTarget(targetPsi, CangJieHierarchyRelationKind.SUBTYPES))
            }
            result
        }
    }

    private fun findDirectSuperExtendTargets(extend: CjExtend): List<CangJieHierarchyTarget> {
        if (extend.superTypeListEntries.isEmpty()) return emptyList()
        return analyze(extend) {
            val extendSymbol = extend.symbol as? CaExtendSymbol ?: return@analyze emptyList()
            val seen = LinkedHashSet<CjDeclaration>()
            val result = mutableListOf<CangJieHierarchyTarget>()

            for (superType in extendSymbol.superTypes) {
                val superClass = superType.classLikeSymbol as? CaClassSymbol ?: continue
                val targetPsi = superClass.psi as? CjDeclaration ?: continue
                if (targetPsi == extend || !seen.add(targetPsi)) continue
                result.add(CangJieHierarchyTarget(targetPsi, CangJieHierarchyRelationKind.SUBTYPES))
            }
            result
        }
    }

    private fun resolveExtendedInheritableClass(extend: CjExtend): CjClass? {
        return analyze(extend) {
            val extendSymbol = extend.symbol as? CaExtendSymbol ?: return@analyze null
            val extendedClass =
                (extendSymbol.extendedType.classLikeSymbol as? CaClassSymbol)?.psi as? CjClass
                    ?: return@analyze null
            extendedClass.takeIf(::canBeInheritedSyntaxCheck)
        }
    }

    private fun findSameKindMembersByName(
        container: CjTypeStatement,
        baseMember: CjDeclaration,
        memberName: String,
    ): List<CjDeclaration> {
        val declarations = container.declarations
        if (declarations.isEmpty()) return emptyList()
        return when (baseMember) {
            is CjNamedFunction -> declarations.filter { it is CjNamedFunction && it.name == memberName }
            is CjProperty -> declarations.filter { it is CjProperty && it.name == memberName }
            else -> emptyList()
        }
    }

    private fun canBeInheritedSyntaxCheck(typeStatement: CjTypeStatement): Boolean =
        when (typeStatement) {
            is CjInterface -> {
                true
            }

            is CjClass -> {
                typeStatement.hasModifier(CjTokens.OPEN_KEYWORD) ||
                    typeStatement.hasModifier(CjTokens.ABSTRACT_KEYWORD) ||
                    typeStatement.hasModifier(CjTokens.SEALED_KEYWORD)
            }

            else -> {
                false
            }
        }

    private fun CaCallableSymbol.isStaticCallable(): Boolean =
        when (this) {
            is CaFunctionSymbol -> isStatic
            is CaPropertySymbol -> isStatic
            else -> false
        }

    private fun CaClassSymbol.isImplicitRootObject(): Boolean {
        val fqName = classId?.asSingleFqName() ?: return false
        return fqName == OBJECT_FQ_NAME || fqName == ANY_FQ_NAME
    }

    private class BaseMemberDescriptor(
        val symbolPointer: org.cangnova.cangjie.analysis.api.symbols.pointers.CaSymbolPointer<CaCallableSymbol>,
        val isStatic: Boolean,
        val isAbstract: Boolean,
    )

    private companion object {
        val OBJECT_FQ_NAME = FqName("std.core.Object")
        val ANY_FQ_NAME = FqName("std.core.Any")
    }
}
