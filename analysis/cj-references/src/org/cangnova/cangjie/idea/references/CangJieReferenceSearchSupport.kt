package org.cangnova.cangjie.idea.references

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiNamedElement
import com.intellij.psi.PsiReference
import org.cangnova.cangjie.psi.CangJieReferenceProvidersService
import org.cangnova.cangjie.psi.CjConstructor
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjTypeStatement

/**
 * 仓颉 references / find usages / navigation 共享的目标匹配协议。
 *
 * Kotlin `kt-references` 的核心价值不是“有很多 reference 类”，而是：
 * 1. 主引用选择统一；
 * 2. `isReferenceTo()` 语义统一；
 * 3. usages 搜索与引用解析共用同一套 target identity。
 *
 * 仓颉没有 Java PSI / light classes，但依然需要把 source-backed navigation、
 * import alias、canonical/original declaration 这些语义统一到一个位置，避免
 * search executor、reference 基类、测试各自维护一份“目标相等性”逻辑。
 */
internal object CangJieReferenceSearchSupport {
    /**
     * 计算目标元素在 usages 搜索中应使用的基础名称集合。
     *
     * 只枚举规范声明及其 original element 的名字；导航终点不参与变量身份。
     */
    fun baseSearchNames(target: PsiElement): Set<String> {
        return linkedSetOf<String>().apply {
            addTargetNames(target)
            addTargetNames(target.originalElement.takeIf { it != target })
        }
    }

    /**
     * 对单个文件扩展搜索名集合。
     *
     * 当目标声明被 `import ... as alias` 引入时，`find usages` 搜索原声明也必须能命中
     * alias 调用位，否则“引用可解析、但 usages 搜不到”的链路会断掉。
     * 对构造器而言，源码调用书写的是所属类型名或所属类型的 import alias，因此一并按所属类型扩展。
     */
    fun searchNamesForFile(
        file: CjFile,
        target: PsiElement,
        baseNames: Set<String>,
    ): Set<String> {
        val referenceTarget = if (target is CjConstructor<*>) target.getContainingTypeStatement() else target
        val declaration = CangJieReferenceProvidersService.getInstance(target.project)
            .getNamedDeclarationTarget(referenceTarget) ?: return baseNames
        val fqName = CangJieReferenceProvidersService.getInstance(target.project)
            .getDeclarationFqName(declaration) ?: return baseNames

        return linkedSetOf<String>().apply {
            addAll(baseNames)
            file.findAliasesByFqName(fqName).mapNotNullTo(this) { it.name?.takeIf(String::isNotBlank) }
        }
    }

    /**
     * 判断 reference 公开的可能解析名称是否与搜索名集合有交集。
     */
    fun mayResolveByName(
        reference: PsiReference,
        searchNames: Set<String>,
    ): Boolean {
        val resolvesByNames = (reference as? CjReference)
            ?.resolvesByNames
            ?.map { name -> name.asString() }
            ?.filter(String::isNotBlank)
            .orEmpty()

        return resolvesByNames.isEmpty() || resolvesByNames.any(searchNames::contains)
    }

    /**
     * 判断单个 reference 是否匹配目标元素。
     */
    fun matchesTarget(
        reference: PsiReference,
        target: PsiElement,
    ): Boolean {
        return reference.isReferenceTo(target)
    }

    /**
     * 判断一组解析目标是否与候选目标等价。
     *
     * 对齐 Kotlin `KtSimpleNameReference.isReferenceTo`：当引用解析到某类型的构造器
     * （例如 `Meter(42)` 解析到 `Meter.init`）时，查找所属类型 `class Meter` 的使用者也应命中该调用位；
     * 反向不成立（类型引用 `let x: Meter` 不会误匹配具体 `init` 构造器）。
     */
    fun matchesResolvedTargets(
        resolvedTargets: Set<PsiElement>,
        candidateTarget: PsiElement,
    ): Boolean {
        val candidateChain = candidateTarget.referenceIdentityChain()
        val candidateIsTypeStatement = candidateChain.any { it is CjTypeStatement }
        return resolvedTargets.any { resolved ->
            val resolvedChain = resolved.referenceIdentityChain()
            if (resolvedChain.any { resolvedIdentity ->
                    candidateChain.any { candidateIdentity ->
                        areEquivalent(resolvedIdentity, candidateIdentity)
                    }
                }
            ) {
                return@any true
            }
            if (!candidateIsTypeStatement) {
                return@any false
            }
            resolvedChain.filterIsInstance<CjConstructor<*>>().any { constructor ->
                val ownerChain = constructor.getContainingTypeStatement().referenceIdentityChain()
                ownerChain.any { ownerIdentity ->
                    candidateChain.any { candidateIdentity ->
                        areEquivalent(ownerIdentity, candidateIdentity)
                    }
                }
            }
        }
    }

    /**
     * 构造用于 reference 目标等价判断的 PSI 身份链。
     */
    private fun PsiElement.referenceIdentityChain(): Set<PsiElement> {
        val identities = linkedSetOf<PsiElement>()

        fun collect(element: PsiElement?) {
            if (element == null || !identities.add(element)) {
                return
            }

            val original = element.originalElement
            if (original != element) {
                collect(original)
            }

        }

        collect(this)
        return identities
    }

    /**
     * 判断两个 PSI 元素是否可视为同一个引用目标。
     */
    private fun areEquivalent(
        left: PsiElement,
        right: PsiElement,
    ): Boolean {
        if (left == right) {
            return true
        }

        return left.manager == right.manager && left.manager.areElementsEquivalent(left, right)
    }

    /**
     * 将目标元素的搜索名加入集合。
     *
     * 仓颉构造器在调用点通过所属类型名（如 `Meter(42)`）或委托关键字（`super(...)` / `this(...)`）引用，
     * 不以 `init` 出现，因此必须纳入所属类型名和委托关键字。
     */
    private fun MutableSet<String>.addTargetNames(element: PsiElement?) {
        if (element is CjConstructor<*>) {
            addNamedElement(element.getContainingTypeStatement())
            add("super")
            add("this")
        }
        addNamedElement(element)
    }

    /**
     * 将具名 PSI 元素的名称加入搜索名集合。
     */
    private fun MutableSet<String>.addNamedElement(element: PsiElement?) {
        val name = (element as? PsiNamedElement)?.name
        if (!name.isNullOrBlank()) {
            add(name)
        }
    }
}
