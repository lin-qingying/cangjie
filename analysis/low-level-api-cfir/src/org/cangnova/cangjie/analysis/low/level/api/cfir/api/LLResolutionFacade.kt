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
 *
 * The use of this source code is governed by the Apache License 2.0,
 * which allows users to freely use, modify, and distribute the code,
 * provided they adhere to the terms of the license.
 *
 * The software is provided "as-is", and the authors are not responsible for
 * any damages or issues arising from its use.
 *
 */

package org.cangnova.cangjie.analysis.low.level.api.cfir.api

import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CangJieProjectStructureProvider
import org.cangnova.cangjie.analysis.api.projectStructure.CaDanglingFileModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaLibrarySourceModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaModule
import org.cangnova.cangjie.analysis.api.util.withPsiEntry
import org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirModuleResolveComponents
import org.cangnova.cangjie.analysis.low.level.api.cfir.element.builder.getNonLocalContainingOrThisElement
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirSession
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirSessionCache
import org.cangnova.cangjie.analysis.low.level.api.cfir.state.*
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbols.CfirResolution
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbols.getOrThrow
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbols.map
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.*
import org.cangnova.cangjie.analysis.utils.errors.requireIsInstance
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.diagnostics.CjPsiDiagnostic
import org.cangnova.cangjie.cfir.expressions.CfirAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.cfir.resolve.providers.cfirProvider
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.psi.*
import org.cangnova.cangjie.psi.psiUtil.parentOfType
import org.cangnova.cangjie.utils.exceptions.errorWithAttachment
import org.cangnova.cangjie.utils.exceptions.requireWithAttachment

/**
 * An entry point for a CFIR Low Level API resolution. Represents a project view from a use-site [CaModule].
 */
class LLResolutionFacade internal constructor(
    /**
     * 根据 PSI 或模块上下文定位 Analysis API 模块的 provider。
     */
    val moduleProvider: LLModuleProvider,
    /**
     * 决定模块使用 lazy 解析还是 static 已编译解析的策略 provider。
     */
    val resolutionStrategyProvider: LLModuleResolutionStrategyProvider,
    /**
     * 负责创建和复用 use-site、依赖模块、可解析模块 session 的 provider。
     */
    val sessionProvider: LLSessionProvider,
    /**
     * 负责以 low-level session 为上下文收集 diagnostics 的 provider。
     */
    val diagnosticProvider: LLDiagnosticProvider,
) {
    /**
     * 当前 facade 代表的 use-site Analysis API 模块。
     */
    val useSiteModule: CaModule
        get() = moduleProvider.useSiteModule

    /**
     * 当前 use-site 模块所属 IntelliJ project。
     */
    val project: Project
        get() = useSiteModule.project

    /**
     * use-site 模块对应的 CFIR low-level session。
     */
    val useSiteCfirSession: LLCfirSession
        get() = sessionProvider.useSiteSession

    /**
     * 取得指定 Analysis API 模块对应的 CFIR low-level session。
     */
    fun getSessionFor(module: CaModule): LLCfirSession {
        return sessionProvider.getSession(module)
    }

    /**
     * @see LLSessionProvider.getDependencySession
     */
    fun getDependencySessionFor(module: CaModule): LLCfirSession? =
        sessionProvider.getDependencySession(module)

    /**
     * 取得指定 CFIR session 对应的作用域缓存 session。
     */
    fun getScopeSessionFor(cfirSession: CfirSession): ScopeSession {
        requireIsInstance<LLCfirSession>(cfirSession)
        return LLDefaultScopeSessionProvider.getScopeSession(cfirSession)
    }

    /**
     * Build [CfirElement] node in its final resolved state for a requested element.
     *
     * Note: that it isn't always [BODY_RESOLVE][CfirResolvePhase.BODY_RESOLVE]
     * as not all declarations have types/bodies/etc. to resolve.
     *
     * This operation could be time-consuming because it creates
     * [FileStructureElement][org.cangnova.cangjie.analysis.low.level.api.cfir.file.structure.FileStructureElement]
     * and may resolve non-local declarations into [BODY_RESOLVE][CfirResolvePhase.BODY_RESOLVE] phase.
     *
     * Please use [getOrBuildCfirFile] to get [CfirFile] in undefined phase.
     *
     * @return associated [CfirElement] in final resolved state if it exists.
     *
     * @see getOrBuildCfirFile
     * @see org.cangnova.cangjie.analysis.low.level.api.cfir.element.builder.CfirElementBuilder.getOrBuildCfirFor
     */
    internal fun getOrBuildCfirFor(element: CjElement): CfirElement? {
        if (element.containingCjFile.isCompiled) {
            val typeReference =
                when (element) {
                    is CjTypeReference -> element
                    is CjTypeElement, is CjSimpleNameExpression -> element.parentOfType<CjTypeReference>()
                    else -> null
                }
            if (typeReference != null) return findCompiledTypeRef(typeReference)
        }
        val patternDeclaration: CjElement? =
            when (element) {
                is CjNamedPattern, is CjPatternVariable, is CjFieldVariable, is CjEnumConstructor -> {
                    element
                }

                else -> {
                    when (val parent = element.parent) {
                        is CjBindingPattern -> parent.takeIf { it.expression === element }
                        is CjTypePattern -> parent.takeIf { it.reference === element }
                        is CjVarOrEnumPattern -> parent.takeIf { it.reference === element }
                        else -> null
                    }
                }
            }
        val compiledDeclaration =
            (patternDeclaration ?: element as? CjDeclaration)
                ?.takeIf { it.containingCjFile.isCompiled }
        if (compiledDeclaration != null) {
            val searcher = compiledDeclarationSearcher(compiledDeclaration)
            val result =
                when (compiledDeclaration) {
                    is CjNamedPattern -> searcher.findNonLocalPatternBinding(compiledDeclaration)
                    is CjDeclaration -> searcher.findNonLocalDeclaration(compiledDeclaration)
                    else -> error("A compiled declaration query must identify its CJO declaration model.")
                }
            return (result as? CfirResolution.Resolved)?.value
        }
        if (element.containingCjFile.isCompiled) return null
        val moduleComponents = getModuleComponentsForElement(element)
        return moduleComponents.elementsBuilder.getOrBuildCfirFor(element)
    }

    /** CJO 签名类型与声明符号共用二进制所属 session，不能由反编译文本创建另一组类型参数。 */
    private fun findCompiledTypeRef(typeReference: CjTypeReference): CfirResolvedTypeRef? =
        compiledDeclarationSearcher(typeReference).findTypeReference(typeReference)

    /**
     * Get or build or get cached [CfirFile] for the requested file in undefined phase
     */
    internal fun getOrBuildCfirFile(cjFile: CjFile): CfirFile {
        require(!cjFile.isCompiled) { "A CJO file belongs to its binary declaration model, not a source CFIR file." }
        val moduleComponents = getModuleComponentsForElement(cjFile)
        return moduleComponents.cfirFileBuilder.getOrBuildFileForResolution(cjFile)
    }

    /**
     * 根据 PSI 所属模块取得可解析 session 的模块解析组件。
     */
    private fun getModuleComponentsForElement(element: CjElement): LLCfirModuleResolveComponents {
        val module = getModule(element)
        if (module is CaDanglingFileModule) {
            val contextSession = sessionProvider.getResolvableSession(module.contextModule)
            if (contextSession.macroSemanticSnapshot?.ownsReparsedPsi(element) == true) {
                return contextSession.moduleComponents
            }
        }
        return sessionProvider.getResolvableSession(module).moduleComponents
    }

    /**
     * @see LLDiagnosticProvider.getDiagnostics
     */
    internal fun getDiagnostics(
        element: CjElement,
        filter: DiagnosticCheckerFilter,
    ): List<CjPsiDiagnostic> = diagnosticProvider.getDiagnostics(element, filter)

    /**
     * @see LLDiagnosticProvider.collectDiagnostics
     */
    internal fun collectDiagnosticsForFile(
        cjFile: CjFile,
        filter: DiagnosticCheckerFilter,
    ): Collection<CjPsiDiagnostic> = diagnosticProvider.collectDiagnostics(cjFile, filter)

    /** 宏刷新消费已有 construction 诊断，普通 checker 与函数体解析不属于该查询。 */
    internal fun collectMacroConstructionDiagnosticsForFile(cjFile: CjFile): Collection<CjPsiDiagnostic> {
        val components = getModuleComponentsForElement(cjFile)
        val file = components.cfirFileBuilder.getOrBuildFileForResolution(cjFile)
        return org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics
            .collectMacroConstructionDiagnostics(file, cjFile, components)
    }

    /**
     * 将仓颉声明 PSI 解析为对应 CFIR symbol，并按请求推进到指定 resolve phase。
     *
     * 该重载面向“符号必须存在”的调用点。缺失时抛出携带 [org.cangnova.cangjie.analysis.low.level.api.cfir.symbols.UnresolvedReason]
     * 的异常，调用方应优先改用 [resolveToCfirSymbolOrUnresolved] 以按原因降级。
     */
    internal fun resolveToCfirSymbol(cjDeclaration: CjDeclaration, phase: CfirResolvePhase): CfirBasedSymbol<*> {
        return resolveToCfirSymbolOrUnresolved(cjDeclaration, phase).getOrThrow()
    }

    /**
     * 将仓颉声明 PSI 解析为对应 CFIR symbol；无法恢复时返回结构化缺失原因。
     *
     * 符号恢复是部分函数：库声明可能尚未进入索引、反编译 PSI 可能失效、局部声明没有全局身份。
     * 这些情况以 [CfirResolution.Unresolved] 返回，而不是异常。
     */
    internal fun resolveToCfirSymbolOrUnresolved(
        cjDeclaration: CjDeclaration,
        phase: CfirResolvePhase,
    ): CfirResolution<CfirBasedSymbol<*>> {
        val containingCjFile = cjDeclaration.containingCjFile
        val module = getModule(containingCjFile)

        if (containingCjFile.isCompiled) return findCompiledCfirSymbol(cjDeclaration, module)

        return when (getModuleResolutionStrategy(module)) {
            LLModuleResolutionStrategy.LAZY ->
                CfirResolution.Resolved(findSourceCfirSymbol(cjDeclaration).also { it.cfir.lazyResolveToPhase(phase) })

            LLModuleResolutionStrategy.STATIC -> findCompiledCfirSymbol(cjDeclaration, module)
        }
    }

    /**
     * 取得模块的 low-level 解析策略。
     */
    private fun getModuleResolutionStrategy(module: CaModule): LLModuleResolutionStrategy {
        return resolutionStrategyProvider.getKind(module)
    }

    /**
     * 在 lazy source 模块中通过 PSI 所属非局部容器恢复 CFIR symbol。
     */
    private fun findSourceCfirSymbol(cjDeclaration: CjDeclaration): CfirBasedSymbol<*> {
        val sourceDeclaration = cjDeclaration.originalDeclaration ?: cjDeclaration
        val targetModule = getModule(sourceDeclaration)

        require(getModuleResolutionStrategy(targetModule) == LLModuleResolutionStrategy.LAZY) {
            "Declaration should be resolvable module, instead it had ${targetModule::class}"
        }

        val moduleComponents = getModuleComponentsForElement(sourceDeclaration)
        val snapshot = moduleComponents.macroSemanticSnapshotStore.snapshot
        if (snapshot?.ownsReparsedPsi(sourceDeclaration) == true) {
            // 规范生成声明已由快照按 PSI 身份索引。符号查询由外层推进请求 phase，
            // 不能为恢复 enum/class owner 先进入 BODY_RESOLVE 并破坏当前解析的阶段契约。
            snapshot.generatedDeclarationForPsi(sourceDeclaration)?.let { return it.symbol }
            // identity 宏也可以保留原声明 source；按快照已登记的规范 PSI 恢复它的实际 owner。
            val owner = snapshot.declarationForReparsedPsi(sourceDeclaration)
            val canonicalPsi = snapshot.canonicalPsiForReparsedPsi(sourceDeclaration)
            if (owner != null && owner.psi === canonicalPsi) return owner.symbol
            return findSourceCfirDeclarationViaResolve(sourceDeclaration).symbol
        }
        moduleComponents.cfirFileBuilder.getOrBuildFileForResolution(sourceDeclaration.containingCjFile)
        val targetDeclaration = checkNotNull(moduleComponents.cache.compilationElement(sourceDeclaration) as? CjDeclaration) {
            "The source declaration must correspond to one declaration in the current target parser product."
        }

        // All elements inside a code fragment are local
        val nonLocalContainer = targetDeclaration.containingCjFile as? CjCodeFragment
            ?: targetDeclaration.getNonLocalContainingOrThisElement()
            ?: errorWithAttachment("Declaration should have non-local container") {
                withPsiEntry("ktDeclaration", targetDeclaration, ::getModule)
                withEntry("module", targetModule) { it.moduleDescription }
            }

        val cfirDeclaration = if ((nonLocalContainer as? CjDeclaration) == targetDeclaration) {
            val session = sessionProvider.getResolvableSession(targetModule)
            nonLocalContainer.findSourceNonLocalCfirDeclaration(
                cfirFileBuilder = session.moduleComponents.cfirFileBuilder,
                provider = session.cfirProvider,
            )
        } else {
            findSourceCfirDeclarationViaResolve(targetDeclaration)
        }

        return cfirDeclaration.symbol
    }

    /**
     * 对需要表达式解析的局部声明执行 CFIR 构建，并还原出对应 CFIR declaration。
     */
    private fun findSourceCfirDeclarationViaResolve(cjDeclaration: CjExpression): CfirDeclaration {
        val targetExpression = cjDeclaration.unwrapForCfirLookup()
        return when (val cfir = getOrBuildCfirFor(targetExpression)) {
            is CfirDeclaration -> cfir
            is CfirAnonymousFunctionExpression -> cfir.anonymousFunction
            else -> errorWithCfirSpecificEntries(
                "CfirDeclaration was not found for declaration ${cjDeclaration::class}, cfir is ${cfir?.let { it::class }}",
                cfir = cfir,
                psi = cjDeclaration,
            )
        }
    }

    /**
     * 仓颉 lambda 的语法节点是 `CjFunctionLiteral`，但对应 CFIR 锚点是外层 `CjLambdaExpression`。
     *
     * 因此在“声明经由表达式回找 CFIR”这条 low-level 路径上，需要先把 function-literal 提升到
     * 真正承载 `CfirAnonymousFunctionExpression` 的 PSI，再复用和 Kotlin 相同的
     * `AnonymousFunctionExpression -> anonymousFunction` 恢复链。
     */
    private fun CjExpression.unwrapForCfirLookup(): CjExpression {
        return when (this) {
            is CjFunctionLiteral -> (parent as? CjLambdaExpression)?.unwrapForCfirLookup() ?: this
            else -> this
        }
    }

    /** compiled PSI 的恢复统一进入其 CJO owner；库源码模块先对应到实际 binary 模块。 */
    private fun compiledDeclarationSearcher(declaration: CjElement): CfirDeclarationForCompiledElementSearcher {
        require(declaration.containingCjFile.isCompiled)
        val owningModule = CangJieProjectStructureProvider.getModule(project, declaration, useSiteModule = null)
        val binaryModule = if (owningModule is CaLibrarySourceModule) owningModule.binaryLibraryModule else owningModule
        val session = LLCfirSessionCache.getInstance(project).getSession(binaryModule, preferBinary = true)
        return CfirDeclarationForCompiledElementSearcher(session)
    }

    /**
     * 在 compiled/static 模块中通过反编译声明搜索器恢复 CFIR symbol。
     *
     * 缺失不是异常：搜索器返回结构化原因，由 Analysis API 边界决定降级方式。
     */
    private fun findCompiledCfirSymbol(cjDeclaration: CjDeclaration, module: CaModule): CfirResolution<CfirBasedSymbol<*>> {
        requireWithAttachment(
            cjDeclaration.containingCjFile.isCompiled,
            { "`findCfirCompiledSymbol` only works on compiled declarations, but the given declaration is not compiled." },
        ) {
            withPsiEntry("declaration", cjDeclaration, module)
        }

        // compiled 声明属于其所在文件（library/builtins）的模块，与 use-site 无关；
        // 用 use-site module 查会落到完成/表达式所在的 source/temp module，找不到库 class-like 符号。
        val searcher = compiledDeclarationSearcher(cjDeclaration)
        return searcher.findNonLocalDeclaration(cjDeclaration).map { it.symbol }
    }

}

/**
 * 通过项目结构 provider 取得 PSI 元素在当前 use-site 视图下所属的 Analysis API 模块。
 */
fun LLResolutionFacade.getModule(element: PsiElement): CaModule {
    return moduleProvider.getModule(element)
}
