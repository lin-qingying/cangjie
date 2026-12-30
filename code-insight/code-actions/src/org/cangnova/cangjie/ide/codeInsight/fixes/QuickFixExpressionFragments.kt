package org.cangnova.cangjie.ide.codeInsight.fixes

import com.intellij.openapi.roots.ProjectRootModificationTracker
import com.intellij.psi.PsiElement
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import org.cangnova.cangjie.psi.CjExpressionCodeFragment
import java.util.concurrent.ConcurrentHashMap

/**
 * 类型修改、导入和名字修复共用的不可变表达式分析输入生命周期。
 *
 * 同一源码上下文、表达式文本与导入计划在后台读动作重试时必须复用同一个片段：片段的 LL 会话拥有
 * 异步宏构造资格，若每次取消都创建新 PSI，重试将永远等待一个新的构造任务。
 * 缓存绑定源码 PSI，源码修改或项目依赖根变化后整体失效；不同上下文、文本或导入计划保持独立。
 * 使用者只分析这些片段，不得修改片段 PSI、文档或导入表。
 */
internal object QuickFixExpressionFragments {
    private data class Input(
        val text: String,
        val imports: String?,
    )

    fun get(
        text: String,
        context: PsiElement,
        imports: String? = null,
    ): CjExpressionCodeFragment {
        require(context.isValid) { "代码修复分析需要有效的源码上下文" }
        val fragments =
            CachedValuesManager.getCachedValue(context) {
                CachedValueProvider.Result.create(
                    ConcurrentHashMap<Input, CjExpressionCodeFragment>(),
                    requireNotNull(context.containingFile),
                    ProjectRootModificationTracker.getInstance(context.project),
                )
            }
        return fragments.computeIfAbsent(Input(text, imports)) {
            CjExpressionCodeFragment(context.project, "fragment.cj", it.text, it.imports, context)
        }
    }
}
