package org.cangnova.cangjie.codeinsight.hints

import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiRecursiveElementWalkingVisitor
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.api.CaSession
import org.cangnova.cangjie.analysis.api.components.CaMacroExpansionMapping
import org.cangnova.cangjie.psi.CjErrorElement
import org.cangnova.cangjie.psi.CjFile

/**
 * 各收集器共用的候选过滤。
 *
 * 这些判定与「哪一类提示」无关：位置是否在请求范围内、是否处在语法错误里、
 * 是否落在宏展开区间内。集中一处，避免各收集器各写一遍后规则漂移。
 */
internal object CjInlayHintFilters {
    /**
     * 按请求范围剪枝并带取消检查地遍历 PSI 子树。
     *
     * 指定 `range` 时，完全落在范围之外的子树不展开，避免大文件在局部/LSP 范围请求时做整树扫描；
     * 每个节点检查 `ProgressManager.checkCanceled()`，保证击键写锁可以立刻打断后台收集。
     */
    fun walkInRange(
        file: CjFile,
        range: TextRange?,
        onElement: (PsiElement) -> Unit,
    ) {
        file.accept(
            object : PsiRecursiveElementWalkingVisitor() {
                override fun visitElement(element: PsiElement) {
                    ProgressManager.checkCanceled()
                    if (range != null && element !== file) {
                        val elementRange = element.textRange
                        if (elementRange != null && !elementRange.intersects(range)) {
                            return
                        }
                    }
                    onElement(element)
                    super.visitElement(element)
                }
            },
        )
    }

    /**
     * 位置是否落在请求范围内。
     *
     * 两端都算命中：提示恰好落在 range 末尾（视图底行行尾）时不该被裁掉。
     */
    fun isInRange(offset: Int, range: TextRange?): Boolean =
        range == null || (offset >= range.startOffset && offset <= range.endOffset)

    /**
     * 祖先链上是否存在错误节点。
     */
    fun hasErrorAncestor(element: PsiElement): Boolean {
        var current: PsiElement? = element
        while (current != null && current !is CjFile) {
            if (current is CjErrorElement) return true
            current = current.parent
        }
        return false
    }

    /**
     * 子树内是否存在错误节点。
     */
    fun containsErrorElement(element: PsiElement): Boolean =
        PsiTreeUtil.findChildOfType(element, CjErrorElement::class.java) != null

    /**
     * 位置是否落在宏展开区间内。
     *
     * 宏调用区间内的 PSI 由展开产物决定，源码视角的提示会指向用户没写的代码。
     */
    fun isInsideMacroExpansion(
        file: CjFile,
        offset: Int,
        session: CaSession,
    ): Boolean = with(session) {
        macroExpansionMappingAt(file, offset) !is CaMacroExpansionMapping.None
    }
}
