package org.cangnova.cangjie.analysis.references

import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.extensions.ExtensionPointName
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.project.DumbService
import com.intellij.openapi.project.Project
import com.intellij.psi.ContributedReferenceHost
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiNameIdentifierOwner
import com.intellij.psi.PsiReference
import com.intellij.psi.impl.source.resolve.reference.ReferenceProvidersRegistry
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker
import com.intellij.util.containers.ConcurrentFactoryMap
import com.intellij.util.containers.MultiMap
import org.cangnova.cangjie.analysis.api.CaAllowAnalysisFromWriteAction
import org.cangnova.cangjie.analysis.api.CaAllowAnalysisOnEdt
import org.cangnova.cangjie.analysis.api.analyze
import org.cangnova.cangjie.analysis.api.permissions.allowAnalysisFromWriteAction
import org.cangnova.cangjie.analysis.api.permissions.allowAnalysisOnEdt
import org.cangnova.cangjie.analysis.api.resolution.CaSymbolResolutionSuccess
import org.cangnova.cangjie.analysis.api.symbols.CaLocalVariableSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPatternBindingSymbol
import org.cangnova.cangjie.psi.CangJieReferenceProvidersService
import org.cangnova.cangjie.psi.CjBindingPattern
import org.cangnova.cangjie.psi.CjElement
import org.cangnova.cangjie.psi.CjNamedPattern
import org.cangnova.cangjie.psi.CjSimpleNameExpression
import org.cangnova.cangjie.psi.psiUtil.parentOfType
import org.cangnova.cangjie.references.CangJiePsiReferenceProviderContributor
import org.cangnova.cangjie.references.CangJiePsiReferenceProviderContributor.ReferenceProvider
import org.cangnova.cangjie.utils.exceptions.shouldIjPlatformExceptionBeRethrown
import java.util.concurrent.CancellationException

/**
 * 对齐 Kotlin `KotlinReferenceProvidersServiceImpl` 的 contributor 分发实现。
 *
 * 这里不再维护“手写 when + 少量特判”的中心化逻辑，而是：
 * 1. 从 `org.cangnova.cangjie.psiReferenceProvider` 扩展点收集 contributor；
 * 2. 按 PSI 元素类型分发 provider；
 * 3. 统一缓存 provider 产出的 `PsiReference[]`。
 */
internal class CangJieReferenceProvidersServiceImpl(
    /**
     * 用于按项目读取 reference provider 扩展点和缓存 PSI reference 的 IntelliJ project。
     */
    private val project: Project,
) : CangJieReferenceProvidersService() {
    /**
     * 扩展点声明的原始 PSI 元素类型到 provider 的绑定表。
     */
    private val originalProvidersBinding: MultiMap<Class<out PsiElement>, ReferenceProvider<CjElement>> by lazy {
        MultiMap<Class<out PsiElement>, ReferenceProvider<CjElement>>(LinkedHashMap()).apply {
            EP_NAME.getExtensionList(project).forEach { contributor ->
                runSafely {
                    putValue(contributor.elementClass, contributor.referenceProvider)
                }
            }
        }
    }

    /**
     * 按具体 PSI 运行时类型缓存可适用 provider 列表。
     *
     * 缓存会把父类/接口上注册的 provider 展开到具体元素类，避免每次取引用都扫描扩展点绑定表。
     */
    private val providersBindingCache: Map<Class<out PsiElement>, List<ReferenceProvider<CjElement>>> =
        ConcurrentFactoryMap.createMap { klass ->
            buildList {
                for (bindingClass in originalProvidersBinding.keySet()) {
                    if (bindingClass.isAssignableFrom(klass)) {
                        addAll(originalProvidersBinding[bindingClass])
                    }
                }
            }
        }

    /**
     * 从仓颉 contributor provider 中收集指定上下文元素的 references。
     *
     * 返回 `null` 表示收集过程中有 provider 失败（例如索引/分析尚未就绪）。这种结果
     * **不能**进入缓存：缓存依赖 `PsiModificationTracker.MODIFICATION_COUNT`，只有用户
     * 修改文件才会失效，否则一次加载期的失败会让导航一直为空，直到用户重新输入。
     */
    private fun doGetCangJieReferencesFromProviders(context: CjElement): Array<PsiReference>? {
        if (context is CjSimpleNameExpression && isDeclarationNameExpression(context)) {
            return PsiReference.EMPTY_ARRAY
        }

        val providers = providersBindingCache[context.javaClass]
        if (providers.isNullOrEmpty()) return PsiReference.EMPTY_ARRAY

        var failed = false
        val result =
            buildList {
                for (provider in providers) {
                    try {
                        addAll(provider(context))
                    } catch (e: ProcessCanceledException) {
                        throw e
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        if (shouldIjPlatformExceptionBeRethrown(t)) throw t
                        failed = true
                        // 索引/分析未就绪时的 provider 失败是可恢复的，不应升级为 IDE internal error。
                        LOG.warn(t)
                    }
                }
            }

        if (failed) return null
        return if (result.isEmpty()) PsiReference.EMPTY_ARRAY else result.toTypedArray()
    }

    /** 成功解析结果中的当前 active binder 才是声明；constructor 保留引用使用身份。 */
    @OptIn(CaAllowAnalysisOnEdt::class, CaAllowAnalysisFromWriteAction::class)
    override fun getNamedDeclarationTarget(psiElement: PsiElement): PsiNameIdentifierOwner? {
        val namedOwner = psiElement.parentOfType<PsiNameIdentifierOwner>(withSelf = true) ?: return null
        val owner =
            if (namedOwner is org.cangnova.cangjie.psi.CjParameter && namedOwner.parent is org.cangnova.cangjie.psi.CjTryResource) {
                namedOwner.parent as PsiNameIdentifierOwner
            } else {
                namedOwner
            }
        // 构造器在 PSI 中没有常规 nameIdentifier（返回 null），其可定位标识节点为 getIdentifyingElement()
        // （CjSecondaryConstructor 为 init 关键字，CjPrimaryConstructor 为主构造器标识符）。
        val name =
            if (owner is org.cangnova.cangjie.psi.CjConstructor<*>) {
                owner.getIdentifyingElement()
            } else {
                owner.nameIdentifier
            } ?: return null
        if (psiElement !== owner && !name.textRange.contains(psiElement.textRange)) return null
        val semanticOwner =
            when (owner) {
                is CjNamedPattern -> owner
                is org.cangnova.cangjie.psi.CjCatchParameter -> owner
                is org.cangnova.cangjie.psi.CjCommandTypePattern -> owner
                is org.cangnova.cangjie.psi.CjTryResource -> owner
                else -> return owner
            }
        return allowAnalysisOnEdt {
            allowAnalysisFromWriteAction {
                analyze(semanticOwner) {
                    val success = semanticOwner.tryResolveSymbols() as? CaSymbolResolutionSuccess ?: return@analyze null
                    success.symbols
                        .singleOrNull { symbol ->
                            (symbol is CaPatternBindingSymbol || symbol is CaLocalVariableSymbol) &&
                                symbol.psi === owner
                        }?.let { owner }
                }
            }
        }
    }

    /** 导入别名使用真实 CallableId/ClassId，生成 fragment 的 PSI 包名不能替代声明身份。 */
    @OptIn(CaAllowAnalysisOnEdt::class, CaAllowAnalysisFromWriteAction::class)
    override fun getDeclarationFqName(declaration: PsiNameIdentifierOwner): org.cangnova.cangjie.name.FqName? {
        val element = declaration as? CjElement ?: return null
        return allowAnalysisOnEdt {
            allowAnalysisFromWriteAction {
                analyze(element) {
                    val success = element.tryResolveSymbols() as? CaSymbolResolutionSuccess ?: return@analyze null
                    when (val symbol = success.symbols.singleOrNull()) {
                        is org.cangnova.cangjie.analysis.api.symbols.CaCallableSymbol -> symbol.callableId?.asSingleFqName()
                        is org.cangnova.cangjie.analysis.api.symbols.CaClassLikeSymbol -> symbol.classId?.asSingleFqName()
                        else -> null
                    }
                }
            }
        }
    }

    private fun isDeclarationNameExpression(expression: CjSimpleNameExpression): Boolean {
        // CjBindingPattern 自身实现 CjSimpleNameExpression，但其 referencedNameElement 是子 CjNameReferenceExpression，
        // 而 nameIdentifier 是叶子 IDENTIFIER；它是声明绑定容器而非引用使用点，绝不应挂接简单名引用。
        if (expression is CjBindingPattern) return true
        val owner = getNamedDeclarationTarget(expression) ?: return false
        val identifier =
            if (owner is org.cangnova.cangjie.psi.CjConstructor<*>) {
                owner.getIdentifyingElement()
            } else {
                owner.nameIdentifier
            }
        return expression === owner || expression.referencedNameElement == identifier
    }

    /**
     * 返回指定 PSI 元素上的引用集合。
     *
     * IntelliJ contributed reference host 交回平台 registry；仓颉 PSI 走本模块 contributor 分发，
     * 非仓颉 PSI 直接返回空引用。
     *
     * 索引构建期（dumb mode）或 provider 失败时不写缓存，保证分析就绪后能重新收集到引用，
     * 而不是等用户修改文件（PSI 修改计数变化）才恢复导航。
     */
    override fun getReferences(psiElement: PsiElement): Array<PsiReference> =
        when (psiElement) {
            is ContributedReferenceHost -> {
                ReferenceProvidersRegistry.getReferencesFromProviders(psiElement)
            }

            !is CjElement -> {
                PsiReference.EMPTY_ARRAY
            }

            else -> {
                val references = doGetCangJieReferencesFromProviders(psiElement)
                if (references == null || references.isEmpty() || DumbService.isDumb(project)) {
                    // 失败/空结果不缓存：空结果可能来自索引或分析尚未就绪，缓存后只能等
                    // 用户修改文件（PSI 修改计数变化）才会重算，表现为“重新输入后才能跳转”。
                    references ?: PsiReference.EMPTY_ARRAY
                } else {
                    CachedValuesManager.getCachedValue(psiElement) {
                        CachedValueProvider.Result.create(references, PsiModificationTracker.MODIFICATION_COUNT)
                    }
                }
            }
        }

    private companion object {
        /**
         * reference provider 扩展点异常上报使用的 logger。
         */
        val LOG: Logger = Logger.getInstance(CangJieReferenceProvidersServiceImpl::class.java)

        /**
         * 仓颉 PSI reference provider contributor 扩展点。
         */
        val EP_NAME: ExtensionPointName<CangJiePsiReferenceProviderContributor<in CjElement>> =
            ExtensionPointName(
                "org.cangnova.cangjie.psiReferenceProvider",
            )
    }

    /**
     * 运行扩展点代码并把异常集中记录到日志。
     */
    private inline fun runSafely(action: () -> Unit) {
        try {
            action()
        } catch (e: ProcessCanceledException) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            if (shouldIjPlatformExceptionBeRethrown(t)) throw t
            LOG.error(t)
        }
    }
}

/**
 * 仓颉的声明名 PSI 当前会物化成 [CjSimpleNameExpression]。
 *
 * Kotlin 的声明名通常不会沿着 simple-name reference provider 这条链路分发，
 * 但仓颉这里如果不先过滤，会把 `let result = ...` 里的 `result` 错当成引用。
 * 因此统一在 reference service 入口排除 declaration-name 场景，再继续 contributor 分发。
 *
 * `extend` 没有声明名（[org.cangnova.cangjie.psi.CjExtend.getNameIdentifier] 返回 null），
 * 其接收者类型名是普通引用位置，不会被这里过滤。
 */
