package org.cangnova.cangjie.ide.completion.impl.cfir.sections

import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.analyze
import org.cangnova.cangjie.analysis.api.symbols.CaSymbolUnavailableException
import org.cangnova.cangjie.ide.completion.api.CompletionItemKind
import org.cangnova.cangjie.ide.completion.api.CompletionRequest
import org.cangnova.cangjie.ide.completion.api.CompletionSnapshot
import org.cangnova.cangjie.ide.completion.api.lookup.CompletionOrigin
import org.cangnova.cangjie.ide.completion.api.lookup.ImportCost
import org.cangnova.cangjie.ide.completion.impl.cfir.CfirCompletionSection
import org.cangnova.cangjie.ide.completion.impl.shared.context.CompletionPositionKind
import org.cangnova.cangjie.ide.completion.impl.shared.context.positionContext
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CjDotQualifiedExpression
import org.cangnova.cangjie.psi.CjExpression
import org.cangnova.cangjie.psi.CjImportAlias
import org.cangnova.cangjie.psi.CjImportGroup
import org.cangnova.cangjie.psi.CjImportItem
import org.cangnova.cangjie.psi.CjPackageDirective
import org.cangnova.cangjie.psi.CjSimpleNameExpression

/**
 * `import` 与 `package` 指令专用的层级路径补全区段。
 *
 * 与普通表达式的导入作用域截然不同：`import std.as<caret>` 补全的是父包 `std` 下的
 * 直接子包（如 `ast`）与该包导出的可见顶层声明，而不是当前文件默认导入作用域里的
 * `arraySet`/`arraySize` 等顶层符号。`package` 指令仅补全子包路径，不混入局部或顶层声明。
 */
@OptIn(CaExperimentalApi::class)
class CfirImportAndPackageCompletionSection :
    CfirCompletionSection(
        id = ID,
        executionPriority = PRIORITY,
        supportedPositionKinds =
            setOf(
                CompletionPositionKind.IMPORT,
                CompletionPositionKind.PACKAGE,
            ),
    ) {
    override fun compute(request: CompletionRequest): List<CompletionSnapshot> {
        val positionElement = request.positionElement
        val contextKind = request.positionContext.kind
        // `import pkg.Name as <caret>` 别名位置是用户自命名新标识符，不给包/成员路径候选。
        if (PsiTreeUtil.getParentOfType(positionElement, CjImportAlias::class.java, false) != null) {
            return emptyList()
        }

        val file = request.completionPosition.containingCjFile ?: return emptyList()
        val parentPrefix = extractParentPackagePrefix(positionElement, contextKind) ?: return emptyList()
        val parentFqName = parentPrefix.fqName
        val organizationName = parentPrefix.organizationName
        val prefix = request.prefix
        val nameFilter: (Name) -> Boolean = { name ->
            prefix.isEmpty() || name.asString().startsWith(prefix)
        }
        val origin =
            if (contextKind == CompletionPositionKind.IMPORT) {
                CompletionOrigin.IMPORT
            } else {
                CompletionOrigin.PACKAGE
            }

        return analyze(file) {
            val packageScope =
                if (organizationName != null) {
                    getPackageSymbol(parentFqName, organizationName)?.packageScope
                } else {
                    getPackageScope(parentFqName)
                } ?: return@analyze emptyList()
            val visibilityChecker = createUseSiteVisibilityChecker(file.symbol, null, request.completionPosition)
            buildList {
                // 1. 直接子包候选（`import` 与 `package` 均提供）。
                for (subpackage in packageScope.getPackageSymbols(nameFilter)) {
                    add(packageSnapshot(subpackage, origin, documentStamp = request.documentStamp))
                }

                // 2. `import` 指令下非根包路径允许继续导入可见的顶层分类器与顶层声明（均不附加括号与泛型参数列表）。
                if (contextKind == CompletionPositionKind.IMPORT && !parentFqName.isRoot) {
                    for (classifier in packageScope.classifiers(nameFilter)) {
                        if (!visibilityChecker.isVisible(classifier)) continue
                        try {
                            add(
                                classifierSnapshot(
                                    classifier = classifier,
                                    kind = CompletionItemKind.IMPORT_MEMBER,
                                    origin = CompletionOrigin.IMPORT,
                                    importCost = ImportCost.DIRECT,
                                    documentStamp = request.documentStamp,
                                    constructor = null,
                                    includeTypeParameters = false,
                                ),
                            )
                        } catch (unavailable: CaSymbolUnavailableException) {
                            unavailable.logCompletionDegradation("import classifier")
                        }
                    }

                    for (callable in packageScope.callables(nameFilter)) {
                        if (!callable.isCompletableIdentifier()) continue
                        if (!visibilityChecker.isVisible(callable)) continue
                        try {
                            add(
                                callableSnapshot(
                                    symbol = callable,
                                    kind = CompletionItemKind.IMPORT_MEMBER,
                                    origin = CompletionOrigin.IMPORT,
                                    importCost = ImportCost.DIRECT,
                                    documentStamp = request.documentStamp,
                                    insertParenthesis = false,
                                ),
                            )
                        } catch (unavailable: CaSymbolUnavailableException) {
                            unavailable.logCompletionDegradation("import callable")
                        }
                    }
                }
            }.distinctByIdentity()
        }
    }

    private data class PackagePrefix(
        val organizationName: Name?,
        val fqName: FqName,
    )

    /**
     * 从光标所在 `import` 或 `package` PSI 路径中提取当前待补全段之前的组织名与父包全限定名。
     *
     * 支持：
     * - `import <caret>` / `import st<caret>` -> `(null, FqName.ROOT)`
     * - `import std.<caret>` / `import std.as<caret>` -> `(null, FqName("std"))`
     * - `import org::pkg.<caret>` -> `(Name("org"), FqName("pkg"))`
     * - `import std.collection.{ArrayList, Ha<caret>}` -> `(null, FqName("std.collection"))`
     * - `import std.co<caret>.{ArrayList}` -> `(null, FqName("std"))`（不把当前正在编辑前缀的 group 自身计入外层前缀）
     * - `package a.b.<caret>` -> `(null, FqName("a.b"))`
     * - `package org::a.b.<caret>` -> `(Name("org"), FqName("a.b"))`
     */
    private fun extractParentPackagePrefix(
        position: PsiElement,
        contextKind: CompletionPositionKind,
    ): PackagePrefix? {
        val simpleName = PsiTreeUtil.getParentOfType(position, CjSimpleNameExpression::class.java, false)
        val dotPrefixSegments =
            simpleName?.let { selector ->
                val parentDot = selector.parent as? CjDotQualifiedExpression
                if (parentDot != null && parentDot.selectorExpression === selector) {
                    extractSegments(parentDot.receiverExpression)
                } else {
                    emptyList()
                }
            } ?: extractSegmentsFromIncompleteDot(position)

        if (contextKind == CompletionPositionKind.PACKAGE) {
            val directive = PsiTreeUtil.getParentOfType(position, CjPackageDirective::class.java, false)
            val organizationName = directive?.organizationName
            val adjustedSegments =
                if (organizationName != null &&
                    dotPrefixSegments.firstOrNull() == organizationName.asString()
                ) {
                    dotPrefixSegments.drop(1)
                } else {
                    dotPrefixSegments
                }
            val fqName = if (adjustedSegments.isEmpty()) FqName.ROOT else FqName.fromSegments(adjustedSegments)
            return PackagePrefix(organizationName, fqName)
        }

        // `import std.collection.{Ha<caret>}`：仅合并真正包裹 `{ ... }` 项列表的外层 import group 前缀路径。
        val (organizationName, groupSegments) = collectEnclosingImportGroupPrefix(position)
        val allSegments = groupSegments + dotPrefixSegments
        val fqName = if (allSegments.isEmpty()) FqName.ROOT else FqName.fromSegments(allSegments)
        return PackagePrefix(organizationName, fqName)
    }

    private fun collectEnclosingImportGroupPrefix(position: PsiElement): Pair<Name?, List<String>> {
        val importItem = PsiTreeUtil.getParentOfType(position, CjImportItem::class.java, false)
        val start = importItem?.parent ?: position
        val allEnclosingGroups =
            generateSequence(PsiTreeUtil.getParentOfType(start, CjImportGroup::class.java, false)) { group ->
                PsiTreeUtil.getParentOfType(group, CjImportGroup::class.java, true)
            }.toList().asReversed()
        // 若光标正位于某个 CjImportGroup 的前缀路径（importedReference / organizationReference）中，
        // 则该 group 本身尚未进入 `{ ... }` 项列表，不得把其自身（含 dummy）拼入父前缀。
        val activeGroups =
            allEnclosingGroups.filter { group ->
                val inPrefixRef = group.importedReference?.let { PsiTreeUtil.isAncestor(it, position, false) } == true
                val inOrgRef = group.organizationReference?.let { PsiTreeUtil.isAncestor(it, position, false) } == true
                !inPrefixRef && !inOrgRef
            }
        val organizationName =
            importItem?.organizationName
                ?: allEnclosingGroups.firstNotNullOfOrNull { it.organizationName }
        val segments =
            activeGroups.flatMap { group ->
                group.localFqName
                    ?.pathSegments()
                    ?.map { it.asString() }
                    .orEmpty()
            }
        return organizationName to segments
    }

    private fun extractSegmentsFromIncompleteDot(position: PsiElement): List<String> {
        val dot = PsiTreeUtil.getParentOfType(position, CjDotQualifiedExpression::class.java, false) ?: return emptyList()
        val receiver = dot.receiverExpression
        return if (!PsiTreeUtil.isAncestor(receiver, position, false)) {
            extractSegments(receiver)
        } else {
            emptyList()
        }
    }

    private fun extractSegments(expression: CjExpression?): List<String> =
        when (expression) {
            is CjDotQualifiedExpression -> extractSegments(expression.receiverExpression) + extractSegments(expression.selectorExpression)
            is CjSimpleNameExpression -> listOfNotNull(expression.referencedName?.takeIf(String::isNotBlank))
            else -> emptyList()
        }

    companion object {
        const val ID: String = "cfir.importAndPackage"
        const val PRIORITY: Int = 15
    }
}
