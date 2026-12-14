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

package org.cangnova.cangjie.cfir.resolve.body

import org.cangnova.cangjie.cfir.CfirContentSource
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.CfirFunctionBodyOwner
import org.cangnova.cangjie.cfir.hasImplicitOrInferredReturnType
import org.cangnova.cangjie.cfir.declarations.*
import org.cangnova.cangjie.cfir.diagnostics.ConeSimpleDiagnostic
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticKind
import org.cangnova.cangjie.cfir.expressions.CfirAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.CfirAnnotation
import org.cangnova.cangjie.cfir.expressions.CfirArgumentList
import org.cangnova.cangjie.cfir.expressions.CfirBlock
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirLazyBlock
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCall
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCallOrigin
import org.cangnova.cangjie.cfir.expressions.delegatedConstructorCallOrNull
import org.cangnova.cangjie.cfir.expressions.builder.buildFunctionCall
import org.cangnova.cangjie.cfir.references.builder.buildNamedReference
import org.cangnova.cangjie.source.CjFakeSourceElementKind
import org.cangnova.cangjie.source.fakeElement
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.cfir.expressions.CfirReturnExpression
import org.cangnova.cangjie.cfir.expressions.CfirSpawnExpression
import org.cangnova.cangjie.cfir.resolve.CfirTypeResolutionConfiguration
import org.cangnova.cangjie.cfir.resolve.ResolutionMode
import org.cangnova.cangjie.cfir.resolve.mode
import org.cangnova.cangjie.cfir.resolve.transformers.CfirStatusResolver
import org.cangnova.cangjie.cfir.visitors.transformSingle
import org.cangnova.cangjie.cfir.resolve.createFileLookupScopes
import org.cangnova.cangjie.cfir.resolve.createCurrentScopeList
import org.cangnova.cangjie.cfir.resolve.dfa.CfirControlFlowGraphReferenceImpl
import org.cangnova.cangjie.cfir.resolve.dfa.controlFlowGraph
import org.cangnova.cangjie.cfir.resolve.dfa.cfg.ControlFlowGraph
import org.cangnova.cangjie.cfir.semantics.ErrorTypeInArguments
import org.cangnova.cangjie.cfir.resolve.transformers.CfirSpecificTypeResolverTransformer
import org.cangnova.cangjie.cfir.resolve.transformers.body.resolve.LoopJumpScope
import org.cangnova.cangjie.cfir.resolve.inference.CfirInferenceSession
import org.cangnova.cangjie.cfir.resolve.withExpectedType
import org.cangnova.cangjie.cfir.resolvedTypeFromPrototype
import org.cangnova.cangjie.cfir.patterns.visibleBindingVariables
import org.cangnova.cangjie.cfir.patterns.CfirPattern
import org.cangnova.cangjie.cfir.patterns.bindingVariables
import org.cangnova.cangjie.cfir.scopes.impl.*
import org.cangnova.cangjie.cfir.session.builtinTypes
import org.cangnova.cangjie.cfir.symbols.ConeClassLikeLookupTagImpl
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterTypeImpl
import org.cangnova.cangjie.cfir.types.*
import org.cangnova.cangjie.cfir.types.builder.buildErrorTypeRef
import org.cangnova.cangjie.cfir.types.builder.buildResolvedTypeRef
import org.cangnova.cangjie.cfir.types.impl.ResolvedImplicitTypeRef
import org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid
import org.cangnova.cangjie.cfir.whileAnalysing
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.type.AbstractTypeChecker

/**
 * Declaration-level resolve transformer.
 *
 * 结构对齐 Kotlin K2 `CfirDeclarationsResolveTransformer`：
 *  - 每个 `transformXxx(...)` 用 `whileAnalysing(session, xxx)` 包外壳，负责早退、进入特殊模式等前置决策；
 *  - 真正干活的逻辑挪到 `transformXxxContent(...)`（`protected open`），供低层 body resolver 覆写；
 *  - scope / DFA 推入推出封装在 `withFile`、`forClassLikeBody`、`forConstructorBody` 等辅助函数里，便于替换。
 *
 * 职责：
 *  - 管理文件 / 类 / 函数 / 代码块的作用域栈；
 *  - 解析声明的显式/隐式返回类型，推断 initializer 类型；
 *  - 把局部声明注册到当前 local scope。
 */
open class CfirDeclarationsResolveTransformer(
    transformer: CfirAbstractBodyResolveTransformerDispatcher,
) : CfirPartialBodyResolveTransformer(transformer) {
    /** 最终调用写回复用同一表达式 owner 发布属性 getter，不创建旁路解析会话。 */
    internal fun completePropertyGetter(access: org.cangnova.cangjie.cfir.expressions.CfirNamedAccessExpression) {
        transformer.expressionsTransformer.completePropertyGetter(access)
    }

    internal fun publishAssignmentCanonicalForm(assignment: org.cangnova.cangjie.cfir.expressions.CfirAssignment) {
        transformer.expressionsTransformer.publishAssignmentCanonicalForm(assignment)
    }

    /** 显式类型引用解析器，用于 body resolve 中补解析局部声明和恢复错误类型引用。 */
    private val specificTypeResolverTransformer = CfirSpecificTypeResolverTransformer(session)
    private val statusResolver = CfirStatusResolver(session, components.scopeSession)

    override fun transformDeclarationStatus(declarationStatus: CfirDeclarationStatus, data: ResolutionMode): CfirDeclarationStatus =
        (data as? ResolutionMode.WithStatus)?.status ?: declarationStatus

    private fun CfirDeclaration.resolveStatus(
        containingClass: CfirClassDeclaration? = null,
        containingProperty: CfirProperty? = null,
    ): CfirDeclarationStatus = statusResolver.resolveStatus(
        this, containingClass, containingProperty,
        isLocal = context.containerIfAny != null && containingClass == null,
    )

    /** 局部签名的状态在初值／CFG 之前完成，不等到 writer 或捕获器重新推导。 */
    internal fun resolveLocalVariableStatus(variable: CfirVariable, data: ResolutionMode) {
        if (!variable.isLocal) return
        variable.replaceReturnTypeRef(resolveExplicitTypeRefIfNeeded(variable.returnTypeRef, variable.typeParameters.filterIsInstance<CfirTypeParameter>()))
        context.withContainer(variable) { resolveDeclarationAnnotations(variable, data) }
        variable.transformStatus(this, variable.resolveStatus().mode())
    }

    /** 语法模式容器与实际 binding 分别拥有状态；隐藏／冲突 binding 也完成自身语义发布。 */
    internal fun resolvePatternBindingStatuses(pattern: CfirPattern, data: ResolutionMode) {
        pattern.bindingVariables().forEach { resolveLocalVariableStatus(it, data) }
    }

    /**
     * 对齐 Kotlin FIR 的 declaration-content 入口。
     * low-level body resolver 需要覆写这一层，而不是把局部逻辑硬塞回 transformFunction/transformConstructor。
     */
    protected fun transformDeclarationContent(
        declaration: CfirDeclaration,
        data: ResolutionMode,
    ): CfirDeclaration {
        return transformer.transformDeclarationContent(declaration, data)
    }

    /**
     * 专用声明 content 路径统一解析注解并发布语义快照。
     * generic child 路径由 dispatcher 发布；这里只处理自行遍历签名/初始化器的声明，
     * 并按实际完整解析模式执行，覆盖隐式类型推断过程中已完整解析的局部声明。
     */
    protected fun resolveDeclarationAnnotations(declaration: CfirDeclaration, data: ResolutionMode) {
        if (transformer.implicitTypeOnly) return
        declaration.transformAnnotations(transformer, data)
        declaration.publishAnnotationInfo(session)
    }

    // ── File ───────────────────────────────────────────────────────────────

    /**
     * 解析文件级声明内容，并用 `whileAnalysing` 保护重复进入和阶段状态。
     */
    override fun transformFile(file: CfirFile, data: ResolutionMode): CfirFile =
        whileAnalysing(session, file) {
            doTransformFile(file, data)
        }

    /**
     * 在文件 scope / CFG 生命周期内解析文件内容。
     */
    private fun doTransformFile(file: CfirFile, data: ResolutionMode): CfirFile =
        withFile(file) {
            transformFileContent(file, data)
        }

    /**
     * 包装 file 级别的 scope / DFA 生命周期。对齐 K2 `CfirDeclarationsResolveTransformer.withFile`：
     * 进入 `context.withFile`、装配 imports、开启 file CFG，最后把 CFG 写回 file。
     */
    open fun withFile(file: CfirFile, action: () -> CfirFile): CfirFile {
        val savedContext = context.towerDataContext
        try {
            return context.withFile(file) {
                val importScopes = session.createFileLookupScopes(
                    file,
                    components.scopeSession,
                ).towerInsertionScopes
                context.fileImportsScope.addAll(importScopes)
                context.addNonLocalScopes(importScopes)

                dataFlowAnalyzer.enterFile(file, buildGraph = transformer.buildCfgForFiles)
                val result = action()
                dataFlowAnalyzer.exitFile()?.let { graph ->
                    file.replaceControlFlowGraphReference(CfirControlFlowGraphReferenceImpl(graph))
                }
                result
            }
        } finally {
            context.replaceTowerDataContext(savedContext)
        }
    }

    /**
     * 文件声明内容解析入口，允许 low-level resolver 覆写。
     */
    protected open fun transformFileContent(file: CfirFile, data: ResolutionMode): CfirFile =
        transformDeclarationContent(file, data) as CfirFile

    /**
     * 解析代码片段并维护代码片段级 DFA 生命周期。
     */
    override fun transformCodeFragment(codeFragment: CfirCodeFragment, data: ResolutionMode): CfirCodeFragment {
        dataFlowAnalyzer.enterCodeFragment(codeFragment)
        context.withCodeFragment(codeFragment, components) {
            transformBlock(codeFragment.block, data)
        }
        val completedGraph = dataFlowAnalyzer.exitCodeFragment(codeFragment)
        publishCompletedBodyRootPhases(codeFragment, completedGraph)
        return codeFragment
    }

    // ── Class-like declarations ───────────────────────────────────────────

    /**
     * 解析 class body resolve 内容。
     */
    override fun transformClass(klass: CfirClass, data: ResolutionMode): CfirClass =
        whileAnalysing(session, klass) {
            transformClassContent(klass, data)
        }

    /**
     * 解析 interface body resolve 内容。
     */
    override fun transformInterface(`interface`: CfirInterface, data: ResolutionMode): CfirInterface =
        whileAnalysing(session, `interface`) {
            transformInterfaceContent(`interface`, data)
        }

    /**
     * 解析 struct body resolve 内容。
     */
    override fun transformStruct(struct: CfirStruct, data: ResolutionMode): CfirStruct =
        whileAnalysing(session, struct) {
            transformStructContent(struct, data)
        }

    /**
     * 解析 enum body resolve 内容。
     */
    override fun transformEnum(enum: CfirEnum, data: ResolutionMode): CfirEnum =
        whileAnalysing(session, enum) {
            transformEnumContent(enum, data)
        }

    /**
     * 解析 extend body resolve 内容。
     */
    override fun transformExtend(extend: CfirExtend, data: ResolutionMode): CfirExtend =
        whileAnalysing(session, extend) {
            transformExtendContent(extend, data)
        }

    /**
     * class 声明内容解析入口。
     */
    protected open fun transformClassContent(klass: CfirClass, data: ResolutionMode): CfirClass =
        doTransformRegularClassContent(klass, data)

    /**
     * interface 声明内容解析入口。
     */
    protected open fun transformInterfaceContent(
        interfaceDeclaration: CfirInterface,
        data: ResolutionMode,
    ): CfirInterface = transformOtherClassLikeDeclaration(interfaceDeclaration, data) as CfirInterface

    /**
     * struct 声明内容解析入口。
     */
    protected open fun transformStructContent(struct: CfirStruct, data: ResolutionMode): CfirStruct =
        transformOtherClassLikeDeclaration(struct, data) as CfirStruct

    /**
     * enum 声明内容解析入口。
     */
    protected open fun transformEnumContent(enum: CfirEnum, data: ResolutionMode): CfirEnum =
        transformOtherClassLikeDeclaration(enum, data) as CfirEnum

    /**
     * extend 声明内容解析入口。
     *
     * 该入口建立 extend 专属 scope 和 container，结束时恢复 tower data context 并推进 phase。
     */
    protected open fun transformExtendContent(extend: CfirExtend, data: ResolutionMode): CfirExtend {
        val savedContext = context.towerDataContext
        try {
            return context.withScopesForExtend(extend, components) {
                context.withContainer(extend) {
                    transformDeclarationContent(extend, data) as CfirExtend
                }
            }
        } finally {
            context.replaceTowerDataContext(savedContext)
            bumpPhase(extend)
        }
    }

    /**
     * regular class 对齐 Kotlin `doTransformRegularClassContent`：
     * class body 的 scope / container / CFG 生命周期统一走 dedicated regular-class 入口。
     */
    protected open fun doTransformRegularClassContent(
        klass: CfirClass,
        data: ResolutionMode,
    ): CfirClass {
        val result = forRegularClassBody(klass) {
            transformDeclarationContent(klass, data) as CfirClass
        }
        recordCompletedClassBody(klass, result)
        return result
    }

    /**
     * 解析非 regular class-like 声明内容。
     *
     * interface/struct/enum 共享该入口：建立 class scope，执行声明内容解析，
     * 恢复 tower data context，并把声明推进到 BODY_RESOLVE。
     */
    private fun <T : CfirClassDeclaration> transformOtherClassLikeDeclaration(
        classLike: T,
        data: ResolutionMode,
    ): T {
        val savedContext = context.towerDataContext

        val resolveContent = { transformDeclarationContent(classLike, data) as T }

        context.withContainingClass(classLike) {
            context.forRegularClassBody(classLike, components, resolveContent)
        }

        context.replaceTowerDataContext(savedContext)
        recordCompletedClassBody(classLike, classLike)
        return classLike
    }

    /**
     * 进入 regular class body 的 DFA 区间；exit 后把 CFG 写回 class。
     * 对齐 Kotlin `FirDeclarationsResolveTransformer.forRegularClassBody`。
     */
    open fun forRegularClassBody(klass: CfirClass, action: () -> CfirClass): CfirClass {
        dataFlowAnalyzer.enterClass(klass, buildGraph = transformer.preserveCFGForClasses)
        val result = context.withContainingClass(klass) {
            context.forRegularClassBody(klass, components) {
                action()
            }
        }
        dataFlowAnalyzer.exitClass()?.let { graph ->
            result.replaceControlFlowGraphReference(CfirControlFlowGraphReferenceImpl(graph))
        }
        return result
    }

    // ── Function ──────────────────────────────────────────────────────────

    /**
     * 通用函数分发入口不应被直接调用。
     *
     * CFIR 中每类 function-like 节点都必须走自己的具体 transform 入口，
     * 以便建立正确的局部作用域、container 和 CFG 生命周期。
     */
    override fun transformFunction(
        function: CfirFunction,
        data: ResolutionMode,
    ): CfirFunction {
        error("Concrete transform functions should be called")
    }

    /**
     * 解析函数声明体的公共实现。
     *
     * 当 `shouldResolveEverything` 为 true 时先解析签名和注解，再按返回类型决定 body 的期望类型，
     * 最后退出函数级 DFA 并把 CFG 写回函数。
     */
protected open fun transformFunctionContent(
        function: CfirFunction,
        resolutionModeForBody: ResolutionMode,
        shouldResolveEverything: Boolean,
    ): CfirFunction {
        function.requireOwnedGraphAnalysisReady()
        // 对位 Kotlin FirDeclarationsResolveTransformer.bodyResolved：隐式返回类型阶段已完成
        // 的 body 与 CFG 是同一份分析结果。再次遍历会跳过已解析访问，却用残缺的新图覆盖旧图。
        val bodyResolved = function.body?.coneTypeOrNull != null && function.controlFlowGraphReference != null
        dataFlowAnalyzer.enterFunction(function)
        context.loopJumpScopes.addLast(LoopJumpScope.FunctionBoundary)
        try {
            if (shouldResolveEverything) {
                // 对齐 Kotlin FIR：函数完整 body resolve 必须先解析返回类型、参数默认值和注解，
                // 否则默认参数里的调用不会进入统一的调用解析与诊断流水线。
                function
                    .transformReturnTypeRef(transformer, ResolutionMode.ContextIndependent)
                    .transformValueParameters(transformer, ResolutionMode.ContextIndependent)
                resolveDeclarationAnnotations(function, ResolutionMode.ContextIndependent)
            }

            val body = function.body
            if (body != null && !bodyResolved) {
                val declaredReturnTypeRef = function.returnTypeRef
                    .takeUnless { function.hasImplicitOrInferredReturnType() }
                val bodyResolutionMode = when {
                    (function !is CfirAnonymousFunction || function.isLambda) &&
                        declaredReturnTypeRef?.coneTypeOrNull?.isUnit == true ->
                        ResolutionMode.ContextIndependent.ForDiscardedValue
                    declaredReturnTypeRef != null -> withExpectedType(declaredReturnTypeRef)
                    else -> resolutionModeForBody
                }
                function.transformBody(transformer, bodyResolutionMode)
            }
            val graphReference = dataFlowAnalyzer.exitFunction(function)
            if (!bodyResolved) function.replaceControlFlowGraphReference(graphReference)
            // compiler BODY 和 LL target BODY 共用完成入口；IMPLICIT_TYPES 的临时完整遍历不提前定型。
            if (transformer.transformerPhase == CfirResolvePhase.BODY_RESOLVE &&
                function.symbol !in context.anonymousFunctionsAnalyzedInDependentContext
            ) {
                val approximator = components.integerLiteralAndOperatorApproximationTransformer
                function.body?.let { function.replaceBody(it.transformSingle(approximator, function.returnTypeRef.coneTypeOrNull)) }
                function.valueParameters.forEach { parameter ->
                    parameter.defaultValue?.let { parameter.replaceDefaultValue(it.transformSingle(approximator, parameter.returnTypeRef.coneTypeOrNull)) }
                }
            }
            return function
        } finally {
            context.loopJumpScopes.removeLast()
        }
    }

    /**
     * 普通/局部/匿名函数共用正式根提交边界。候选试跑、活动共享推断以及外层函数尚在分析时
     * 不发布 BODY；最终根的完成遍历包含其局部声明和 parameter-owned helper。
     */
    internal fun publishCompletedFunctionBodyPhase(function: CfirFunction) {
        publishCompletedBodyRootPhases(function)
    }

    /**
     * 只有 dedicated whole-class action 成功返回才登记完成事件。
     * designation 的外壳穿行不调用该入口；class CFG 是否保留不决定 BODY 是否完成。
     */
    private val completedClassBodies = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<CfirClassDeclaration, Boolean>())

    private fun recordCompletedClassBody(
        original: CfirClassDeclaration,
        result: CfirClassDeclaration,
    ) {
        if (transformer.transformerPhase != CfirResolvePhase.BODY_RESOLVE || transformer.implicitTypeOnly) return
        if (context.hasActiveOverloadByLambdaCandidateAnalysis() || context.inferenceSession !== CfirInferenceSession.DEFAULT) return
        check(original.symbol === result.symbol && result.symbol.cfir === result)
        if (!result.hasCompletedClassContent()) return
        completedClassBodies += result
        // 外层 body 未提交时保留事件；其正常根提交遍历只消费真正完成的 class 子域。
        publishCompletedBodyRootPhases(result)
    }

    private fun CfirClassDeclaration.hasCompletedClassContent(): Boolean =
        declarations.all { member ->
            when (member) {
                is CfirFunctionBodyOwner -> {
                    member.returnTypeRef.coneTypeOrNull.isCompleteBodyPhaseType() &&
                        member.valueParameters.all { parameter ->
                            parameter.returnTypeRef.coneTypeOrNull.isCompleteBodyPhaseType() &&
                                (parameter.defaultValue == null || parameter.hasCompletedDefaultForPhasePublication())
                        } &&
                        (member.body == null || member.hasCompletedBodyForPhasePublication())
                }

                is CfirVariable -> {
                    member.returnTypeRef.coneTypeOrNull.isCompleteBodyPhaseType() &&
                        (member.initializer == null || member.initializer?.coneTypeOrNull.isCompleteBodyPhaseType())
                }

                is CfirProperty -> {
                    member.returnTypeRef.coneTypeOrNull.isCompleteBodyPhaseType() &&
                        listOfNotNull(member.getter, member.setter).all { accessor ->
                            accessor.returnTypeRef.coneTypeOrNull.isCompleteBodyPhaseType() &&
                                (accessor.body == null || accessor.hasCompletedBodyForPhasePublication())
                        }
                }

                is CfirTypeAlias -> {
                    member.expandedTypeRef.coneTypeOrNull.isCompleteBodyPhaseType()
                }

                is CfirClassDeclaration -> {
                    member in completedClassBodies || member.resolvePhase >= CfirResolvePhase.BODY_RESOLVE
                }

                else -> {
                    true
                }
            }
        }

    /** 字段/模式初值、constructor、code fragment 同样在实际根提交后封闭其嵌套函数阶段。 */
    private fun publishCompletedBodyRootPhases(root: CfirElement, completedRootGraph: ControlFlowGraph? = null) {
        if (transformer.transformerPhase != CfirResolvePhase.BODY_RESOLVE) return
        if (context.hasActiveOverloadByLambdaCandidateAnalysis() || context.inferenceSession !== CfirInferenceSession.DEFAULT) return
        if (context.hasActiveBodyOwnerOutside(root) || context.containers.any { it is CfirFunctionBodyOwner && it !== root }) return
        when (root) {
            is CfirClassDeclaration -> if (root !in completedClassBodies || !root.hasCompletedClassContent()) return
            is CfirFunctionBodyOwner -> if (!root.hasCompletedBodyForPhasePublication()) return
            is CfirValueParameter -> if (!root.hasCompletedDefaultForPhasePublication()) return
            is CfirVariable -> if (!root.returnTypeRef.coneTypeOrNull.isCompleteBodyPhaseType() ||
                !root.initializer?.coneTypeOrNull.isCompleteBodyPhaseType()
            ) return
            is CfirCodeFragment -> if (!root.block.coneTypeOrNull.isCompleteBodyPhaseType() ||
                completedRootGraph?.declaration !== root
            ) return
            else -> return
        }
        val seen = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<CfirElement, Boolean>())
        val completedFunctions = mutableListOf<CfirFunctionBodyOwner>()
        val completedClasses = mutableListOf<CfirClassDeclaration>()
        val completedVariables = mutableListOf<CfirVariable>()
        var completedClassDepth = 0
        root.accept(object : CfirVisitorVoid() {
            override fun visitElement(element: CfirElement) {
                if (element is org.cangnova.cangjie.cfir.references.CfirControlFlowGraphReference || !seen.add(element)) return
                when (element) {
                    is CfirClassDeclaration -> {
                        if (element !in completedClassBodies || !element.hasCompletedClassContent()) return
                        completedClasses += element
                        completedClassDepth++
                        try {
                            element.declarations.forEach { it.accept(this) }
                        } finally {
                            completedClassDepth--
                        }
                    }
                    is CfirFunctionBodyOwner -> {
                        if (!element.hasCompletedBodyForPhasePublication()) {
                            // whole-class 完成事件授权真正无自身 body 方法的已完成 defaults。
                            // 只进入参数拥有域，不把该方法当作已完成的 function body。
                            if (completedClassDepth > 0 && element.body == null &&
                                element.returnTypeRef.coneTypeOrNull.isCompleteBodyPhaseType() &&
                                element.valueParameters.all { parameter ->
                                    parameter.returnTypeRef.coneTypeOrNull.isCompleteBodyPhaseType() &&
                                        (parameter.defaultValue == null || parameter.hasCompletedDefaultForPhasePublication())
                                }) element.valueParameters.forEach { it.accept(this) }
                            return
                        }
                        completedFunctions += element
                        element.valueParameters.forEach { it.accept(this) }
                        element.body?.accept(this)
                    }
                    is CfirValueParameter -> {
                        if (!element.hasCompletedDefaultForPhasePublication()) return
                        element.defaultValue?.accept(this)
                        element.ownedDefaultParameterHelper?.accept(this)
                    }
                    is CfirVariable -> {
                        // 非局部模式叶子拥有独立 LL 目标事务，owner 的共享投影不授予其 BODY 阶段。
                        if (element is CfirPatternBindingVariable && !element.isLocal && element !== root) return
                        if (!element.returnTypeRef.coneTypeOrNull.isCompleteBodyPhaseType() ||
                            !element.initializer?.coneTypeOrNull.isCompleteBodyPhaseType()
                        ) return
                        // 同一根已完成后，初始化器 owner 和真实 binding 一起发布阶段。
                        // 局部声明可能仍是 RAW/STATUS，不能用旧阶段值否认已经发生的 BODY 完成事件。
                        completedVariables += element
                        element.initializer?.accept(this)
                        if (element is CfirPatternVariable) {
                            element.pattern.bindingVariables().forEach { it.accept(this) }
                        }
                    }
                    is CfirProperty -> {
                        // accessor 是 property 的真实拥有子域，沿各自完成协议消费。
                        element.getter?.accept(this)
                        element.setter?.accept(this)
                    }
                    is CfirCodeFragment -> element.block.accept(this)
                    // 已解析实参列表拥有其实际表达式；不沿 original/mapping 别名重复遍历。
                    is CfirArgumentList -> element.arguments.forEach { it.accept(this) }
                    is CfirAnnotation, is CfirTypeRef -> return
                    is CfirExpression -> element.acceptChildren(this)
                    // 类型/注解/header 声明的可达性不构成正文提交许可。
                    else -> return
                }
            }
        })
        check(completedFunctions.all { it.hasCompletedBodyForPhasePublication() })
        completedFunctions.forEach { function ->
            val original = function.returnTypeRef
            if (function is CfirFunction && function.origin.fromSource && original.typeUseOrigin == CfirTypeRefOrigin.SEMANTIC) {
                // Native AddRetTypeNode/LambdaExpr创建真实COMPILER_ADD返回节点；完成的已知
                // 类型与原始省略标记分别保留，不能仅改变所有known-type构造器的默认来源。
                // 生成来源不改变已经发布的错误产品或原隐式 prototype；错误类型必须继续
                // 以 CfirErrorTypeRef 交给诊断消费者，不能降成普通 resolved ref。
                val generated =
                    if (original.coneTypeOrNull is ConeErrorType) {
                        original.resolvedTypeFromPrototype(checkNotNull(original.coneTypeOrNull), original.source)
                    } else {
                        buildResolvedTypeRef {
                            coneType = checkNotNull(original.coneTypeOrNull)
                            annotations += original.annotations
                            delegatedTypeRef = original
                        }
                    }
                generated.replaceTypeUseOrigin(CfirTypeRefOrigin.COMPILER_ADDED)
                function.replaceReturnTypeRef(generated)
            }
            (function as CfirDeclaration).replaceResolvePhase(CfirResolvePhase.BODY_RESOLVE)
        }
        completedClasses.forEach { klass ->
            // replaceResolvePhase 保持 InProcess/write-lock 协议；实际 target 的最终发布
            // 仍由 low-level unlock 完成，不在这里覆写进行中的 resolve state。
            klass.replaceResolvePhase(CfirResolvePhase.BODY_RESOLVE)
            completedClassBodies.remove(klass)
        }
        completedVariables.forEach { variable ->
            // 依赖与字段 BODY 共用真实提交事件，临时候选和 IMPLICIT_TYPES 不得提前冻结依赖。
            if (variable is CfirFieldVariable && !variable.isLocal && variable.symbol.callableId.classId != null) {
                variable.collectAndPublishInitializationDependencies()
            }
            variable.replaceResolvePhase(CfirResolvePhase.BODY_RESOLVE)
        }
    }

    private fun ConeCangJieType?.isCompleteBodyPhaseType(): Boolean =
        this != null &&
            !contains {
                it is ConeTypeVariableType || it is ConeStubType || it is ConeIdealLiteralType ||
                    (it is ConePrimitiveType && it.kind.isIdeal)
            }

    private fun CfirFunctionBodyOwner.hasCompletedBodyForPhasePublication(): Boolean =
        body?.coneTypeOrNull.isCompleteBodyPhaseType() &&
            controlFlowGraphReference?.controlFlowGraph?.declaration === this &&
            returnTypeRef.coneTypeOrNull.isCompleteBodyPhaseType() &&
            valueParameters.all { it.returnTypeRef.coneTypeOrNull.isCompleteBodyPhaseType() }

    private fun CfirValueParameter.hasCompletedDefaultForPhasePublication(): Boolean =
        defaultValue?.coneTypeOrNull.isCompleteBodyPhaseType() &&
            returnTypeRef.coneTypeOrNull.isCompleteBodyPhaseType() &&
            controlFlowGraphReference?.controlFlowGraph?.declaration === this

    /**
     * Call completion 专用的 lambda body 解析入口。
     *
     * 对齐 Kotlin FIR `doTransformAnonymousFunctionBodyFromCallCompletion`：补全阶段已经
     * 确定了参数类型和候选系统，只能在保存的 lambda tower context 下解析函数体，
     * 不能重新走整个 anonymous-function expression 入口，否则会再次触发 postponed
     * lambda 的上下文存储/早退路径。
     */
    internal fun doTransformAnonymousFunctionBodyFromCallCompletion(
        anonymousFunctionExpression: CfirAnonymousFunctionExpression,
        expectedReturnTypeFromCallPosition: CfirResolvedTypeRef?,
        resolutionModeForBody: ResolutionMode? = null,
    ) {
        val anonymousFunction = anonymousFunctionExpression.anonymousFunction
        val expectedReturnTypeRef = expectedReturnTypeFromCallPosition
            ?: anonymousFunction.returnTypeRef.takeUnless { anonymousFunction.hasImplicitOrInferredReturnType() }
        // 调用位置给出的返回目标是外部输入；自推断返回槽的来源判据不能撤销这项资格。
        val actualResolutionModeForBody =
            if (anonymousFunction.isLambda && expectedReturnTypeFromCallPosition?.coneType?.isUnit == true) {
                ResolutionMode.ContextIndependent.ForDiscardedValue
            } else {
                expectedReturnTypeFromCallPosition?.let(::withExpectedType)
                    ?: resolutionModeForBody
                    ?: expectedReturnTypeRef?.let(::withExpectedType)
                    ?: ResolutionMode.ContextDependent
            }

        if (expectedReturnTypeFromCallPosition == null) {
            context.withLambdaBeingAnalyzedInDependentContext(anonymousFunction.symbol) {
                transformAnonymousFunctionBody(anonymousFunction, expectedReturnTypeRef, actualResolutionModeForBody)
            }
        } else {
            transformAnonymousFunctionBody(anonymousFunction, expectedReturnTypeRef, actualResolutionModeForBody)
        }
    }

    /**
     * 在已经保存的匿名函数上下文中解析 lambda body。
     */
    private fun transformAnonymousFunctionBody(
        anonymousFunction: CfirAnonymousFunction,
        expectedReturnTypeRef: CfirTypeRef?,
        resolutionModeForBody: ResolutionMode,
    ): CfirAnonymousFunction {
        val lambdaType = anonymousFunction.typeRef
        return context.withAnonymousFunction(anonymousFunction, components) {
            withFullBodyResolve {
                if (expectedReturnTypeRef is CfirResolvedTypeRef &&
                    anonymousFunction.returnTypeRef !is CfirResolvedTypeRef
                ) {
                    anonymousFunction.replaceReturnTypeRef(expectedReturnTypeRef)
                }

                whileAnalysing(session, anonymousFunction) {
                    transformFunctionContent(
                        anonymousFunction,
                        resolutionModeForBody = resolutionModeForBody,
                        shouldResolveEverything = true,
                    ) as CfirAnonymousFunction
                }
            }
        }.apply {
            replaceTypeRef(lambdaType)
        }
    }

    // ── Constructor ───────────────────────────────────────────────────────

    /**
     * 解析普通构造器 body resolve 内容。
     */
    override fun transformConstructor(constructor: CfirConstructor, data: ResolutionMode): CfirConstructor =
        whileAnalysing(session, constructor) {
            if (transformer.implicitTypeOnly) return constructor
            // 仓颉的 annotation class 语义与 Kotlin 不完全一致（没有 ClassKind 体系），
            // 当前阶段不对 annotation 构造器做特殊 tower-data 切换；
            // 后续若引入 CfirClass.isAnnotation 标记，可再在此处分流到 withAnnotationContext。
            return transformConstructorContent(constructor, data)
        }

    /**
     * 解析构造器内容，包括签名、委托构造调用、构造器参数作用域和构造器 body。
     */
    protected open fun transformConstructorContent(
        constructor: CfirConstructor,
        data: ResolutionMode,
    ): CfirConstructor {
        resolveDefaultParameterHelpers(constructor)
        val owningClass = context.containerIfAny as? CfirClass
        owningClass?.let { ensureDefaultSuperConstructorCall(constructor, it) }

        dataFlowAnalyzer.enterFunction(constructor)
        context.loopJumpScopes.addLast(LoopJumpScope.FunctionBoundary)
        try {
            context.forConstructor(constructor) {
                constructor.transformTypeParameters(transformer, data)
                    .transformReturnTypeRef(transformer, data)
                resolveDeclarationAnnotations(constructor, data)

                context.forConstructorParameters(constructor, owningClass, components) {
                    constructor.transformValueParameters(transformer, data)
                }
                transformDelegatedConstructorCall(constructor, data)
                context.forConstructorBody(constructor, session) {
                    constructor.transformBody(transformer, ResolutionMode.ContextIndependent.ForDiscardedValue)
                }
            }

            val controlFlowGraphReference = dataFlowAnalyzer.exitFunction(constructor)
            constructor.replaceControlFlowGraphReference(controlFlowGraphReference)
            publishCompletedFunctionBodyPhase(constructor)
            return constructor
        } finally {
            context.loopJumpScopes.removeLast()
        }
    }

    /**
     * 解析构造器 body 中第一条委托构造调用。
     *
     * partial body 路径同样需要调用，否则委托调用的 callee 会停在 `CfirNamedReferenceImpl`。
     */
    private fun ensureDefaultSuperConstructorCall(constructor: CfirConstructor, owner: CfirClass) {
        if (constructor.status.isStatic || owner.symbol.classId == StdlibClassIds.Object) return
        val body = constructor.body ?: return
        if (constructor.isThisDelegatingConstructor) return
        if (body.statements.firstOrNull()?.delegatedConstructorCallOrNull() != null) return
        var hasSuperCall = false
        body.accept(object : CfirVisitorVoid() {
            override fun visitElement(element: CfirElement) { if (!hasSuperCall) element.acceptChildren(this) }
            override fun visitFunction(function: CfirFunction) {}
            override fun visitFunctionCall(functionCall: CfirFunctionCall) {
                if (functionCall.origin.isSuperConstructorDelegation) hasSuperCall = true
                else visitElement(functionCall)
            }
        })
        if (hasSuperCall) return
        // Native AddDefaultSuperCall：没有 this/super 首委托的实例 init 在正常解析前插入父调用。
        // 显式构造器使用构造器自身 source（定位到 init/主构造器名）；隐式默认构造器 source 本身即 owner.source。
        val generatedSource = (constructor.source ?: owner.source)?.fakeElement(CjFakeSourceElementKind.DelegatingConstructorCall)
        val call = buildFunctionCall {
            source = generatedSource
            origin = CfirFunctionCallOrigin.ImplicitConstructorDelegationSuper
            sourceCallHasSideEffect = true
            calleeReference = buildNamedReference { source = generatedSource; name = Name.identifier("super") }
        }
        body.replaceStatements(listOf(call) + body.statements)
    }

    /** 解析真实首委托，生成与显式语法均经同一个调用解析生命周期。 */
    protected fun transformDelegatedConstructorCall(
        constructor: CfirConstructor,
        data: ResolutionMode,
    ) {
        val call = constructor.delegatedConstructor ?: return
        call.transform<CfirExpression, ResolutionMode>(transformer, data)
    }

    // ── Enum constructor ──────────────────────────────────────────────────

    /**
     * 解析 enum constructor body resolve 内容。
     */
    override fun transformEnumConstructor(
        enumConstructor: CfirEnumConstructor,
        data: ResolutionMode,
    ): CfirEnumConstructor = whileAnalysing(session, enumConstructor) {
        transformEnumConstructorContent(enumConstructor, data)
    }

    /**
     * 解析 enum constructor 签名。带正文的已保存 F 使用自己的参数作用域与返回目标。
     */
    protected open fun transformEnumConstructorContent(
        enumConstructor: CfirEnumConstructor,
        data: ResolutionMode,
    ): CfirEnumConstructor {
        // 对位 Kotlin FirMemberTypeParameterScope：只有自有声明进入成员类型参数作用域。
        val ownTypeParameters = enumConstructor.typeParameters.filterIsInstance<CfirTypeParameter>()
        context.withTowerDataCleanup {
            context.withContainer(enumConstructor) {
                if (ownTypeParameters.isNotEmpty()) {
                    context.addNonLocalScope(CfirTypeParameterScopeImpl(ownTypeParameters))
                }
                resolveDeclarationAnnotations(enumConstructor, data)

                enumConstructor.valueParameters.forEach { parameter ->
                    parameter.replaceReturnTypeRef(
                        resolveExplicitTypeRefIfNeeded(parameter.returnTypeRef, ownTypeParameters),
                    )
                }

                val returnTypeRef = enumConstructor.returnTypeRef
                if (returnTypeRef is CfirImplicitTypeRef) {
                    val ownerEnum = context.containers.filterIsInstance<CfirEnum>().lastOrNull()
                    val ownerType = ownerEnum?.let(::buildConstructedTypeForClass)
                        ?: ConeErrorType(ConeSimpleDiagnostic("enum constructor has no owning enum"))
                    enumConstructor.replaceReturnTypeRef(
                        returnTypeRef.resolvedTypeFromPrototype(ownerType, returnTypeRef.source),
                    )
                } else {
                    enumConstructor.replaceReturnTypeRef(
                        resolveExplicitTypeRefIfNeeded(returnTypeRef, ownTypeParameters),
                    )
                }
                if (!transformer.implicitTypeOnly && enumConstructor.contentSource === CfirContentSource.Owned &&
                    enumConstructor.body != null &&
                    enumConstructor.controlFlowGraphReference == null
                ) {
                    dataFlowAnalyzer.enterFunction(enumConstructor)
                    context.loopJumpScopes.addLast(LoopJumpScope.FunctionBoundary)
                    try {
                        context.withFunctionLocalScope(enumConstructor, session, preloadValueParameters = true) {
                            enumConstructor.transformBody(transformer, withExpectedType(enumConstructor.returnTypeRef))
                        }
                        enumConstructor.replaceControlFlowGraphReference(dataFlowAnalyzer.exitFunction(enumConstructor))
                    } finally {
                        context.loopJumpScopes.removeLast()
                    }
                }
            }
        }
        if (enumConstructor.body == null) bumpPhase(enumConstructor)
        else publishCompletedBodyRootPhases(enumConstructor)
        return enumConstructor
    }

    // ── Property ──────────────────────────────────────────────────────────

    /**
     * 解析属性声明 body resolve 内容。
     */
    override fun transformProperty(property: CfirProperty, data: ResolutionMode): CfirProperty =
        whileAnalysing(session, property) {
            transformPropertyContent(property, data)
        }

    /**
     * 解析属性类型、注解、访问器与 body resolve 状态。
     */
    protected open fun transformPropertyContent(
        property: CfirProperty,
        data: ResolutionMode,
    ): CfirProperty {
        if (property.bodyResolveState >= CfirPropertyBodyResolveState.ALL_BODIES_RESOLVED) {
            context.withProperty(property) {
                resolveDeclarationAnnotations(property, data)
            }
            bumpPhase(property)
            return property
        }

        val shouldResolveEverything = !transformer.implicitTypeOnly
        if (property.isLocal) {
            context.storeProperty(property, session)
        }

        context.withProperty(property) {
            property.replaceReturnTypeRef(
                resolveExplicitTypeRefIfNeeded(
                    property.returnTypeRef,
                    property.typeParameters,
                ),
            )

            if (shouldResolveEverything) {
                resolveDeclarationAnnotations(property, data)
                property.transformTypeParameters(transformer, ResolutionMode.ContextIndependent)
            }

            property.getter?.let { getter ->
                transformAccessor(getter, property, shouldResolveEverything)
                property.replaceBodyResolveState(CfirPropertyBodyResolveState.INITIALIZER_AND_GETTER_RESOLVED)
            }

            if (shouldResolveEverything) {
                property.setter?.let { setter ->
                    transformAccessor(setter, property, shouldResolveEverything)
                }
                property.replaceBodyResolveState(CfirPropertyBodyResolveState.ALL_BODIES_RESOLVED)
            }
        }

        bumpPhase(property)
        return property
    }

    /**
     * 访问器节点本身由所属属性统一驱动解析。
     */
    override fun transformPropertyAccessor(
        propertyAccessor: CfirPropertyAccessor,
        data: ResolutionMode,
    ): CfirPropertyAccessor {
        transformProperty(propertyAccessor.propertySymbol.cfir, data)
        return propertyAccessor
    }

    /**
     * 在属性访问器上下文内解析 getter/setter body。
     */
    private fun transformAccessor(
        accessor: CfirPropertyAccessor,
        owner: CfirProperty,
        shouldResolveEverything: Boolean,
    ): Unit = whileAnalysing(session, accessor) {
        context.withPropertyAccessor(owner, accessor, components) {
            prepareSignatureForBodyResolve(accessor)
            withFullBodyResolve {
                transformFunctionWithGivenSignature(
                    accessor,
                    shouldResolveEverything,
                    inferImplicitReturnType = accessor.isGetter,
                )
            }
        }
    }

    // ── Variable (generic fallback) ───────────────────────────────────────

    /**
     * 解析普通变量声明。
     */
    override fun transformVariable(variable: CfirVariable, data: ResolutionMode): CfirVariable =
        whileAnalysing(session, variable) {
            transformVariableContent(variable, data)
        }

    /**
     * 解析变量显式类型、initializer，并从 initializer 回填隐式变量类型。
     */
    protected open fun transformVariableContent(
        variable: CfirVariable,
        data: ResolutionMode,
    ): CfirVariable {
        variable.replaceReturnTypeRef(if (variable is CfirPatternBindingVariable) {
            resolveExplicitTypeRefIfNeeded(variable.returnTypeRef, variable.typeParameters)
        } else resolveExplicitTypeRefIfNeeded(variable.returnTypeRef))
        resolveLocalVariableStatus(variable, data)

        val explicitTypeRef = variable.returnTypeRef
        val initializerMode = if (explicitTypeRef is CfirResolvedTypeRef) {
            ResolutionMode.WithExpectedType(explicitTypeRef)
        } else {
            ResolutionMode.ContextIndependent
        }

        // 对齐 Kotlin FIR：局部变量 initializer 必须落在 CFG declaration enter/exit 之间。
        // 这样 exit 节点才是常量与初始化流事实的唯一写入点。
        dataFlowAnalyzer.enterVariableDeclaration(variable)
        context.withContainer(variable) {
            if (!variable.isLocal || variable is CfirPatternBindingVariable) resolveDeclarationAnnotations(variable, data)
            context.withVariableInitializer(variable) {
                variable.initializer?.let { initializer ->
                    val expectedInitializerType = (explicitTypeRef as? CfirResolvedTypeRef)?.coneType
                    if (expectedInitializerType != null) {
                        context.withInitializerExpectedType(initializer, expectedInitializerType) {
                            variable.transformOwnedInitializer(transformer, initializerMode)
                        }
                    } else {
                        variable.transformOwnedInitializer(transformer, initializerMode)
                    }
                    variable.initializer?.applySingleQuoteStringConversion(
                        expectedInitializerType,
                        session,
                    )
                }
                reportInitializerMismatchToOverloadByLambdaCandidate(
                    expectedTypeRef = explicitTypeRef as? CfirResolvedTypeRef,
                    initializer = variable.initializer,
                )
                variable.resolveImplicitReturnTypeFromInitializer()
            }
        }

        // 资源绑定已由 try 宿主统一发布；普通局部变量在 initializer 完成后进入作用域。
        // 两者的自身 initializer 都由 withVariableInitializer 排除当前声明后继续查找外层。
        if (variable !is CfirResourceVariable) {
            context.storeVariable(variable, session)
        }
        dataFlowAnalyzer.exitVariableDeclaration(variable)

        // Resource 的阶段由正式类型/回调完成协议发布，preview 不推进 BODY。
        if (variable !is CfirResourceVariable) {
            bumpPhase(variable)
            publishCompletedBodyRootPhases(variable)
        }
        return variable
    }

    // ── Value parameter ───────────────────────────────────────────────────

    /**
     * 解析值参数声明。
     */
    override fun transformValueParameter(
        valueParameter: CfirValueParameter,
        data: ResolutionMode,
    ): CfirValueParameter = whileAnalysing(session, valueParameter) {
        transformValueParameterContent(valueParameter, data)
    }

    /**
     * 解析值参数类型、默认值以及参数级 CFG。
     */
    protected open fun transformValueParameterContent(
        valueParameter: CfirValueParameter,
        data: ResolutionMode,
    ): CfirValueParameter {
        // 参数注解在自己的声明上下文中完成，早于 withValueParameter 将参数加入名称作用域。
        context.withContainer(valueParameter) { resolveDeclarationAnnotations(valueParameter, data) }
        dataFlowAnalyzer.enterValueParameter(valueParameter)

        // 参数默认值与函数正文独立完成；重入函数仍登记参数作用域和父图边界，不再解析其默认值。
        if (valueParameter.resolvePhase >= CfirResolvePhase.BODY_RESOLVE) {
            context.withValueParameter(valueParameter, session) { valueParameter }
            dataFlowAnalyzer.exitValueParameter(valueParameter)
            return valueParameter
        }

        val result = context.withValueParameter(valueParameter, session) {
            // 仓颉的 annotation parameter 默认值必须是常量表达式，
            // 但常量求值由后续 checker / codegen 阶段完成，
            // 这里只负责类型推断与 DFA，不做 ArrayLiteralPosition 的注解参数分流。
            valueParameter.replaceReturnTypeRef(
                resolveExplicitTypeRefIfNeeded(valueParameter.returnTypeRef, valueParameter.typeParameters),
            )
            val expectedType = (valueParameter.returnTypeRef as? CfirResolvedTypeRef)?.coneType
            val defaultValue = valueParameter.defaultValue
            if (defaultValue != null && expectedType != null) {
                context.withInitializerExpectedType(defaultValue, expectedType) {
                    transformDeclarationContent(
                        valueParameter,
                        withExpectedType(valueParameter.returnTypeRef),
                    ) as CfirValueParameter
                }
            } else {
                transformDeclarationContent(
                    valueParameter,
                    withExpectedType(valueParameter.returnTypeRef),
                ) as CfirValueParameter
            }
        }.also { resolvedParameter ->
            reportInitializerMismatchToOverloadByLambdaCandidate(
                expectedTypeRef = resolvedParameter.returnTypeRef as? CfirResolvedTypeRef,
                initializer = resolvedParameter.defaultValue,
            )
        }

        dataFlowAnalyzer.exitValueParameter(result)?.let { graph ->
            result.replaceControlFlowGraphReference(CfirControlFlowGraphReferenceImpl(graph))
        }
        publishCompletedBodyRootPhases(result)

        return result
    }

    // ── Field variable ────────────────────────────────────────────────────

    /**
     * 解析字段变量声明。
     */
    override fun transformFieldVariable(
        fieldVariable: CfirFieldVariable,
        data: ResolutionMode,
    ): CfirFieldVariable = whileAnalysing(session, fieldVariable) {
        transformFieldVariableContent(fieldVariable, data)
    }

    /**
     * 解析字段变量显式类型、initializer，并把字段 initializer 的 DFA 生命周期接入上层图。
     */
    protected open fun transformFieldVariableContent(
        fieldVariable: CfirFieldVariable,
        data: ResolutionMode,
    ): CfirFieldVariable {
        // `CfirFieldVariable` 同时承载真实成员字段和函数体内的 `var`。
        // 后者是局部声明，必须和普通变量共享函数 CFG 的 declaration 生命周期，不能
        // 建立独立 VariableInitializer 子图，否则后续 CFG 分析看不到它写入的流事实。
        if (fieldVariable.isLocal) {
            return transformLocalFieldVariableContent(fieldVariable, data)
        }

        fieldVariable.replaceReturnTypeRef(
            resolveExplicitTypeRefIfNeeded(fieldVariable.returnTypeRef, fieldVariable.typeParameters),
        )

        context.withContainer(fieldVariable) {
            resolveDeclarationAnnotations(fieldVariable, data)
        }

        val explicitTypeRef = fieldVariable.returnTypeRef
        val initializerMode = if (explicitTypeRef is CfirResolvedTypeRef) {
            ResolutionMode.WithExpectedType(explicitTypeRef)
        } else {
            ResolutionMode.ContextIndependent
        }

        val initializer = fieldVariable.initializer
        if (initializer != null && !fieldVariable.hasCompletedInitializerGraph()) {
            context.withFieldInitializer(fieldVariable) {
                dataFlowAnalyzer.enterVariableInitializer(fieldVariable)
                val graph: ControlFlowGraph
                run {
                    dataFlowAnalyzer.enterVariableDeclaration(fieldVariable)
                    resolveFieldVariableInitializer(fieldVariable, explicitTypeRef, initializerMode, initializer)
                    fieldVariable.resolveImplicitReturnTypeFromInitializer()
                    dataFlowAnalyzer.exitVariableDeclaration(fieldVariable)
                }
                graph = dataFlowAnalyzer.exitVariableInitializer()
                // 只有成功解析的 initializer 发布图；失败恢复由所属 BODY keeper 负责。
                fieldVariable.replaceControlFlowGraphReference(CfirControlFlowGraphReferenceImpl(graph))
            }
        }

        fieldVariable.resolveImplicitReturnTypeFromInitializer()

        context.storeVariable(fieldVariable, session)

        bumpPhase(fieldVariable)
        publishCompletedBodyRootPhases(fieldVariable)
        return fieldVariable
    }

    /**
     * 解析函数体内用 [CfirFieldVariable] 表示的局部 `var`。
     *
     * 它复用普通局部变量的顺序：先进入函数 CFG，再在变量 initializer 上下文中解析，
     * 类型确定后写入当前 scope，最后退出 declaration。即使 initializer 解析抛出，
     * `finally` 也会平衡 CFG builder 的 enter/exit，避免污染同一函数后续声明的图。
     */
    protected open fun transformLocalFieldVariableContent(
        fieldVariable: CfirFieldVariable,
        data: ResolutionMode,
    ): CfirFieldVariable {
        fieldVariable.replaceReturnTypeRef(
            resolveExplicitTypeRefIfNeeded(fieldVariable.returnTypeRef, fieldVariable.typeParameters),
        )
        resolveLocalVariableStatus(fieldVariable, data)

        val explicitTypeRef = fieldVariable.returnTypeRef
        val initializerMode = if (explicitTypeRef is CfirResolvedTypeRef) {
            ResolutionMode.WithExpectedType(explicitTypeRef)
        } else {
            ResolutionMode.ContextIndependent
        }

        dataFlowAnalyzer.enterVariableDeclaration(fieldVariable)
        try {
            context.withContainer(fieldVariable) {
                context.withVariableInitializer(fieldVariable) {
                    fieldVariable.initializer?.let { initializer ->
                        resolveFieldVariableInitializer(fieldVariable, explicitTypeRef, initializerMode, initializer)
                    }
                    fieldVariable.resolveImplicitReturnTypeFromInitializer()
                }
            }

            // 和普通局部变量相同：initializer 结束后才将名称加入当前 lexical scope。
            context.storeVariable(fieldVariable, session)
        } finally {
            dataFlowAnalyzer.exitVariableDeclaration(fieldVariable)
        }

        bumpPhase(fieldVariable)
        return fieldVariable
    }

    /**
     * 对位 K2 property initializer 的 withFullBodyResolve：初始化器的值完成包含其局部声明。
     * IMPLICIT_TYPES 只限制外层声明的处理范围，不能把嵌套函数/default helper 留在 RAW 后复用值图。
     */
    private fun resolveFieldVariableInitializer(
        fieldVariable: CfirFieldVariable,
        explicitTypeRef: CfirTypeRef,
        initializerMode: ResolutionMode,
        initializer: CfirExpression,
    ): Unit =
        withFullBodyResolve {
            val expectedInitializerType = (explicitTypeRef as? CfirResolvedTypeRef)?.coneType
            if (expectedInitializerType != null) {
                context.withInitializerExpectedType(initializer, expectedInitializerType) {
                    fieldVariable.transformInitializer(transformer, initializerMode)
                }
            } else {
                fieldVariable.transformInitializer(transformer, initializerMode)
            }
            fieldVariable.initializer?.applySingleQuoteStringConversion(
                expectedInitializerType,
                session,
            )
            reportInitializerMismatchToOverloadByLambdaCandidate(
                expectedTypeRef = explicitTypeRef as? CfirResolvedTypeRef,
                initializer = fieldVariable.initializer,
            )
        }

    // ── Declaration (generic fallback) ────────────────────────────────────

    /**
     * 未专门覆盖的声明只推进 body resolve phase。
     */
    override fun transformDeclaration(declaration: CfirDeclaration, data: ResolutionMode): CfirDeclaration =
        whileAnalysing(session, declaration) {
            transformDeclarationBumpPhaseContent(declaration, data)
        }

    /**
     * 通用声明 phase 推进入口。
     */
    protected open fun transformDeclarationBumpPhaseContent(
        declaration: CfirDeclaration,
        data: ResolutionMode,
    ): CfirDeclaration {
        resolveDeclarationAnnotations(declaration, data)
        bumpPhase(declaration)
        return declaration
    }

    // ── Pattern binding / pattern variable ────────────────────────────────

    /**
     * 解析模式绑定变量声明。
     */
    override fun transformPatternBindingVariable(
        patternBindingVariable: CfirPatternBindingVariable,
        data: ResolutionMode,
    ): CfirPatternBindingVariable = whileAnalysing(session, patternBindingVariable) {
        transformPatternBindingVariableContent(patternBindingVariable, data)
    }

    /**
     * 解析模式绑定变量的显式类型与声明注解。
     *
     * 叶子可能在 owner 的模式遍历中被访问，不能在这里发布独立声明的解析阶段。
     * 非局部叶子由自己的目标锁发布，局部叶子随完整正文的阶段更新统一发布。
     */
    protected open fun transformPatternBindingVariableContent(
        patternBindingVariable: CfirPatternBindingVariable,
        data: ResolutionMode,
    ): CfirPatternBindingVariable {
        if (patternBindingVariable.patternTreeOwner == null) {
            transformVariableContent(patternBindingVariable, data)
            return patternBindingVariable
        }
        patternBindingVariable.replaceReturnTypeRef(
            resolveExplicitTypeRefIfNeeded(patternBindingVariable.returnTypeRef, patternBindingVariable.typeParameters),
        )
        context.withContainer(patternBindingVariable) {
            resolveDeclarationAnnotations(patternBindingVariable, data)
        }
        if (patternBindingVariable.isLocal) patternBindingVariable.transformStatus(this, patternBindingVariable.resolveStatus().mode())
        return patternBindingVariable
    }

    /** 本轮模式绑定在成功域中求值真实 ownedInitializer；宿主整值查询及 Some 投影不重复求值。 */
    fun transformForInBindingInitializers(bindings: List<CfirPatternBindingVariable>) {
        for (binding in bindings) {
            dataFlowAnalyzer.enterVariableDeclaration(binding)
            try {
                context.withContainer(binding) {
                    context.withVariableInitializer(bindings) {
                        binding.ownedInitializer?.let { initializer ->
                            val expected = binding.returnTypeRef as? CfirResolvedTypeRef
                            val mode = expected?.let { ResolutionMode.WithExpectedType(it) } ?: ResolutionMode.ContextIndependent
                            if (expected != null) {
                                context.withInitializerExpectedType(initializer, expected.coneType) {
                                    binding.transformOwnedInitializer(transformer, mode)
                                }
                            } else binding.transformOwnedInitializer(transformer, mode)
                            binding.ownedInitializer?.applySingleQuoteStringConversion(expected?.coneType, session)
                            reportInitializerMismatchToOverloadByLambdaCandidate(expected, binding.ownedInitializer)
                        }
                    }
                }
            } finally {
                dataFlowAnalyzer.exitPatternBindingDeclaration(binding)
            }
        }
    }

    /**
     * 解析带 initializer 的模式变量声明。
     */
    override fun transformPatternVariable(
        patternVariable: CfirPatternVariable,
        data: ResolutionMode,
    ): CfirPatternVariable = whileAnalysing(session, patternVariable) {
        transformPatternVariableContent(patternVariable, data)
    }

    /**
     * 解析模式变量类型、initializer、整体模式以及模式绑定类型。
     */
    protected open fun transformPatternVariableContent(
        patternVariable: CfirPatternVariable,
        data: ResolutionMode,
    ): CfirPatternVariable {
        patternVariable.replaceReturnTypeRef(
            resolveExplicitTypeRefIfNeeded(patternVariable.returnTypeRef, patternVariable.typeParameters),
        )
        context.withContainer(patternVariable) {
            resolveDeclarationAnnotations(patternVariable, data)
        }
        if (patternVariable.isLocal) patternVariable.transformStatus(this, patternVariable.resolveStatus().mode())
        resolvePatternBindingStatuses(patternVariable.pattern, data)

        val explicitTypeRef = patternVariable.returnTypeRef
        val initializerMode = if (explicitTypeRef is CfirResolvedTypeRef) {
            ResolutionMode.WithExpectedType(explicitTypeRef)
        } else {
            ResolutionMode.ContextIndependent
        }

        val bindingVariables = patternVariable.pattern.visibleBindingVariables()
        if (!patternVariable.isLocal && patternVariable.hasCompletedInitializerGraph()) {
            registerPatternBindings(patternVariable.pattern)
            bumpPhase(patternVariable)
            publishCompletedBodyRootPhases(patternVariable)
            return patternVariable
        }
        val ownsInitializerGraph = !patternVariable.isLocal && patternVariable.initializer != null
        if (ownsInitializerGraph) dataFlowAnalyzer.enterVariableInitializer(patternVariable)
        val graph: ControlFlowGraph?
        // pattern variable 是语法容器，后续名称解析实际指向其中的 binding variable。
        // 因此 CFG 必须以这些 binding 为 declaration owner：initializer 在 enter/exit
        // 之间求值，随后每个可见 binding 在同一 initializer/函数 CFG 中取得值事实。
        run {
            bindingVariables.forEach(dataFlowAnalyzer::enterVariableDeclaration)
            val initializer = patternVariable.initializer
            if (initializer != null) {
                withFullBodyResolve {
                    context.withPatternInitializer(patternVariable, bindingVariables) {
                        val expectedInitializerType = (explicitTypeRef as? CfirResolvedTypeRef)?.coneType
                        if (expectedInitializerType != null) {
                            context.withInitializerExpectedType(initializer, expectedInitializerType) {
                                patternVariable.transformInitializer(transformer, initializerMode)
                            }
                        } else {
                            patternVariable.transformInitializer(transformer, initializerMode)
                        }
                    }
                }
                reportInitializerMismatchToOverloadByLambdaCandidate(
                    expectedTypeRef = explicitTypeRef as? CfirResolvedTypeRef,
                    initializer = patternVariable.initializer,
                )
            }

            patternVariable.resolveImplicitReturnTypeFromInitializer()
            resolvePatternValueExpressions(patternVariable.pattern, patternVariable.returnTypeRef.coneTypeOrNull)
            transformer.expressionsTransformer.completePatternBindingProjection(
                owner = patternVariable,
                expectedType = patternVariable.returnTypeRef.coneType,
            )
            registerPatternBindings(patternVariable.pattern)
        }
        bindingVariables.forEach(dataFlowAnalyzer::exitPatternBindingDeclaration)
        graph = if (ownsInitializerGraph) dataFlowAnalyzer.exitVariableInitializer() else null
        if (graph != null) patternVariable.replaceControlFlowGraphReference(CfirControlFlowGraphReferenceImpl(graph))

        if (patternVariable.pattern.bindingVariables().all { it.returnTypeRef is CfirResolvedTypeRef }) {
            bumpPhase(patternVariable)
            publishCompletedBodyRootPhases(patternVariable)
        }
        return patternVariable
    }

    /** 已完成 initializer 的同一事件可复用；类型已知或旧 owner 图均不能替代该证明。 */
    private fun <V> V.hasCompletedInitializerGraph(): Boolean
        where V : CfirVariable, V : CfirControlFlowGraphOwner {
        val expression = initializer ?: return false
        if (!expression.coneTypeOrNull.isCompleteBodyPhaseType()) return false
        val graph = controlFlowGraphReference?.controlFlowGraph ?: return false
        if (graph.declaration !== this || graph.kind != ControlFlowGraph.Kind.VariableInitializer) return false
        return graph.nodes.any { node ->
            node.fir === expression && node.flowInitialized &&
                node.flow.getExpressionCompletionOrNull(expression)?.let { it.type == expression.coneTypeOrNull } == true
        }
    }

    /**
     * overload-by-lambda 候选试跑必须把声明 initializer 的目标类型失败写回当前候选。
     * 正常解析仍由声明 checker 产生精确诊断；这里只提供候选成功与否所需的结构化失败信号。
     */
    private fun reportInitializerMismatchToOverloadByLambdaCandidate(
        expectedTypeRef: CfirResolvedTypeRef?,
        initializer: CfirExpression?,
    ) {
        if (!context.hasActiveOverloadByLambdaCandidateAnalysis()) return
        val actualType = initializer?.coneTypeOrNull ?: return
        // 已有结构化错误仍使目标候选失败；这里只写候选诊断，不重复发布源错误消息。
        if (actualType is ConeErrorType) {
            context.reportOverloadByLambdaCandidateDiagnostic(ErrorTypeInArguments)
            return
        }
        val expectedType = expectedTypeRef?.coneType ?: return
        if (expectedType is ConeErrorType) {
            context.reportOverloadByLambdaCandidateDiagnostic(ErrorTypeInArguments)
            return
        }

        val effectiveActualType = IdealTypeResolver.resolveIfIdeal(actualType, expectedType)
        val isCompatible = AbstractTypeChecker.equalTypes(session.typeContext, effectiveActualType, expectedType) ||
                AbstractTypeChecker.isSubtypeOf(session.typeContext, effectiveActualType, expectedType) == true
        if (!isCompatible) {
            context.reportOverloadByLambdaCandidateDiagnostic(ErrorTypeInArguments)
        }
    }

    // ── Block（非 declaration，不走 whileAnalysing） ───────────────────────

    /**
     * 在 block 作用域中解析表达式 block。
     */
    override fun transformBlock(block: CfirBlock, data: ResolutionMode): CfirExpression =
        context.forBlock(session) {
            transformer.expressionsTransformer.transformBlock(block, data)
        }

    // ── Helpers ───────────────────────────────────────────────────────────

    /**
     * 对齐 Kotlin `storeVariableReturnType`：隐式变量类型必须在声明解析阶段收敛。
     * 有 initializer 时取 initializer 类型；没有可用类型时写入 error type ref，避免
     * 后续隐式类型缓存或 checker 继续看到裸 `CfirImplicitTypeRef`。
     */
    private fun CfirVariable.resolveImplicitReturnTypeFromInitializer() {
        if (returnTypeRef !is CfirImplicitTypeRef) return
        replaceReturnTypeRef(inferVariableTypeFromInitializer(this, initializer))
    }

    /** 推断 initializer 的声明类型；类型试算调用该纯结果入口，不向原声明发布阶段或类型。 */
    internal fun inferVariableTypeFromInitializer(variable: CfirVariable, initializer: CfirExpression?): CfirResolvedTypeRef {
        val implicitTypeRef = variable.returnTypeRef as CfirImplicitTypeRef
        val initType = initializer?.coneTypeOrNull
        return if (initType != null) {
            val resolvedType = IdealTypeResolver.replaceIdealTypes(initType).approximateThisTypeForDeclaration()
            implicitTypeRef.resolvedTypeFromPrototype(resolvedType, implicitTypeRef.source)
        } else {
            buildErrorTypeRef {
                source = implicitTypeRef.source ?: variable.source
                diagnostic = ConeSimpleDiagnostic(
                    "Cannot infer variable type without an initializer",
                    DiagnosticKind.InferenceError,
                )
            }
        }
    }

    // ── Named function ────────────────────────────────────────────────────

    /**
     * 仓颉的 named function 解析流程（对齐 K2 `transformNamedFunction` 但按仓颉语义裁剪）：
     *  1. `whileAnalysing` 包外壳，`implicitTypeOnly` 且返回类型已显式时直接返回；
     *  2. 进入 `withNamedFunction`（非类成员时注册到当前局部作用域）；
     *  3. 解析类型参数（仓颉没有 Kotlin 的 receiverParameter 独立声明、contract 系统、repl snippet、
     *     header mode 等，对应分支全部剔除）；
     *  4. 非顶层、非类成员时（即局部嵌套函数）先把签名里的 return / 参数类型解析出来；
     *  5. 进入 `forFunctionBody`，按 `transformFunctionContent` 解析 body，必要时从 body 回推隐式返回类型。
     */
    override fun transformNamedFunction(
        namedFunction: CfirNamedFunction,
        data: ResolutionMode,
    ): CfirNamedFunction = transformFunctionLikeDeclaration(namedFunction) { action ->
        context.withNamedFunction(namedFunction, session, beforeEnter = { resolveDefaultParameterHelpers(namedFunction) }) {
            action()
        }
    }

    /**
     * `main` 在 CFIR 树上是独立声明节点，但 body resolve 约束仍与普通函数一致：
     * 需要走具体声明入口，而不是落回 `transformFunction()` 这个抽象兜底分发。
     */
    override fun transformMainFunction(
        mainFunction: CfirMainFunction,
        data: ResolutionMode,
    ): CfirMainFunction = transformFunctionLikeDeclaration(mainFunction) { action ->
        resolveDefaultParameterHelpers(mainFunction)
        context.withContainer(mainFunction) {
            action()
        }
    }

    /**
     * macro declaration 在 CFIR 树上是独立的 function-like 声明，
     * BODY_RESOLVE 必须走与普通函数一致的局部作用域/CFG 框架，而不是只靠默认 children 递归。
     */
    override fun transformMacroDeclaration(
        macroDeclaration: CfirMacroDeclaration,
        data: ResolutionMode,
    ): CfirMacroDeclaration = transformFunctionLikeDeclaration(macroDeclaration) { action ->
        resolveDefaultParameterHelpers(macroDeclaration)
        context.withContainer(macroDeclaration) {
            action()
        }
    }

    /**
     * finalizer 复用 function body resolve 的作用域与 CFG 生命周期，
     * 但保持现有返回类型行为：不在这里把 block 尾表达式回推到 finalizer 返回类型。
     */
    override fun transformFinalizer(
        finalizer: CfirFinalizer,
        data: ResolutionMode,
    ): CfirFinalizer = transformFunctionLikeDeclaration(
        finalizer,
        inferImplicitReturnType = false,
    ) { action ->
        resolveDefaultParameterHelpers(finalizer)
        context.withContainer(finalizer) {
            action()
        }
    }

    /**
     * `main` / `macro` / `finalizer` 这些独立 function-like 声明在 BODY_RESOLVE 上
     * 共享同一套 header -> local scope -> body -> CFG 框架；
     * 是否额外把声明注册为当前局部函数，由外层 `withFunctionContext` 决定。
     */
    private inline fun <F : CfirFunction> transformFunctionLikeDeclaration(
        function: F,
        inferImplicitReturnType: Boolean = true,
        withFunctionContext: (() -> F) -> F,
    ): F = whileAnalysing(session, function) {
        val shouldResolveEverything = !transformer.implicitTypeOnly
        val returnTypeRef = function.returnTypeRef
        if (returnTypeRef !is CfirImplicitTypeRef && transformer.implicitTypeOnly) {
            return function
        }

        withFunctionContext {
            if (shouldResolveEverything) {
                function.resolveLocalFunctionAnnotations()
                if (!function.isLocal) transformTypeParameterHeaders(function)
            }

            // 局部嵌套函数（不在类体/文件顶层）需要先把签名解析好，
            // 因为类成员的签名由前面的阶段（SUPER_TYPES / STATUS）处理过。
            if (function.isLocal) {
                prepareSignatureForBodyResolve(function)
                function.transformStatus(this, function.resolveStatus().mode())
            }

            val resolveBody = {
                withFullBodyResolve {
                    transformFunctionWithGivenSignature(
                        function,
                        shouldResolveEverything,
                        inferImplicitReturnType = inferImplicitReturnType,
                    )
                }
            }

            if (function is CfirFinalizer) {
                context.forFinalizerBody(
                    finalizer = function,
                    holder = components,
                    resolveParameterDefaultsSequentially = shouldResolveEverything,
                    f = resolveBody,
                )
            } else {
                context.forFunctionBody(
                    function = function,
                    holder = components,
                    resolveParameterDefaultsSequentially = shouldResolveEverything,
                    f = resolveBody,
                )
            }
        }
    }

    /** 在原函数入栈之前，用真实词法 outer 执行 helper 的普通 BODY/CFG 生命周期。 */
    private fun resolveDefaultParameterHelpers(owner: CfirFunction) {
        owner.valueParameters.forEach { parameter ->
            val helper = parameter.ownedDefaultParameterHelper ?: return@forEach
            check(helper.body !is CfirLazyBlock) { "The normal owner reconstruction must materialize its helper body" }
            helper.interopInfo = checkNotNull(helper.interopInfo).copy(isFrozen = owner.interopInfo?.isFrozen == true)
            helper.transformSingle(transformer, ResolutionMode.ContextIndependent)
            if (transformer.transformerPhase == CfirResolvePhase.BODY_RESOLVE) {
                check(helper.body?.coneTypeOrNull != null && helper.controlFlowGraphReference != null) {
                    "Normal helper BODY resolution must publish its actual typed body and CFG"
                }
                publishCompletedFunctionBodyPhase(helper)
            }
        }
    }

    /**
     * 在函数签名、默认参数和函数体之前解析真实类型参数的注解与上界。
     *
     * 类型参数节点本身会落入 declaration fallback；因此这里与 Kotlin
     * `doTransformTypeParameters` 一样，只通过 BODY_RESOLVE dispatcher 转换 children，
     * 让局部函数的 where 上界在 qualifier/member scope 构造前成为 resolved type ref。
     */
    /**
     * 对位 Kotlin FirFunction.resolveLocalFunctionAnnotations。
     * 局部签名先完成注解、返回类型和参数注解，再计算 STATUS；参数尚未进入正文名称作用域。
     * 仓颉没有 Kotlin receiver/context parameter，现有值参数与自有类型参数沿同一声明上下文处理。
     */
    private fun CfirFunction.resolveLocalFunctionAnnotations() {
        if (!isLocal) return

        resolveDeclarationAnnotations(this, ResolutionMode.ContextIndependent)
        transformReturnTypeRef(transformer, ResolutionMode.ContextIndependent)
        valueParameters.forEach { parameter ->
            context.withContainer(parameter) {
                resolveDeclarationAnnotations(parameter, ResolutionMode.ContextIndependent)
                parameter.transformReturnTypeRef(transformer, ResolutionMode.ContextIndependent)
            }
        }
        transformTypeParameterHeaders(this)
    }

    private fun transformTypeParameterHeaders(function: CfirFunction) {
        function.typeParameters
            .filterIsInstance<CfirTypeParameter>()
            .forEach { typeParameter ->
                typeParameter.transformChildren(transformer, ResolutionMode.ContextIndependent)
            }
    }

    /**
     * 解析函数 body 并在需要时回推隐式返回类型。
     * 仓颉没有 Kotlin 的类型近似（`approximateDeclarationType` / `visibilityForApproximation`）和
     * header mode，简化为"若返回类型仍是 implicit，直接用 body 的 cone type 封装"。
     */
    private fun <F : CfirFunction> transformFunctionWithGivenSignature(
        function: F,
        shouldResolveEverything: Boolean,
        inferImplicitReturnType: Boolean = true,
    ): F {
        val resolutionModeForBody = function.returnTypeRef
            .takeUnless { function.hasImplicitOrInferredReturnType() }
            ?.let(::withExpectedType)
            ?: ResolutionMode.ContextIndependent
        @Suppress("UNCHECKED_CAST")
        val result = transformFunctionContent(
            function,
            resolutionModeForBody = resolutionModeForBody,
            shouldResolveEverything = shouldResolveEverything,
        ) as F

        val alreadyResolvedReturnTypeRef = (result.returnTypeRef as? ResolvedImplicitTypeRef)?.typeRef
        if (alreadyResolvedReturnTypeRef != null) {
            result.transformReturnTypeRef(transformer, ResolutionMode.UpdateImplicitTypeRef(alreadyResolvedReturnTypeRef))
        } else if (inferImplicitReturnType && result.returnTypeRef is CfirImplicitTypeRef) {
            val inferredType = inferFunctionReturnType(result)
            // 只有函数体各返回路径没有可见公共类型时，函数返回类型推断本身才拥有该错误，
            // 并且应按 CalcFuncRetTyFromBody 的规则落在 body 尾语句。body 内既有的解析/调用错误
            // 会作为 inferred type 向上传播，但其诊断 owner 仍是原表达式，不能再以 return 语句
            // 重复报告一次函数级错误。
            val fallbackSource = (inferredType as? ConeErrorType)
                ?.takeIf { it.diagnostic is ConeNoSmallestCommonSupertypeDiagnostic }
                ?.let { result.body?.statements?.lastOrNull()?.source }
                ?: result.returnTypeRef.source
            val resolved = result.returnTypeRef.resolvedTypeFromPrototype(
                inferredType,
                fallbackSource,
            )
            result.replaceReturnTypeRef(resolved)
        }

        publishCompletedFunctionBodyPhase(result)
        return result
    }

    /**
     * 从当前函数 body 的官方 AST 返回语义推断函数返回类型。
     *
     * 返回结果统一包含：
     * - 显式 `return expr`
     * - 函数体正常流出时的 block 尾表达式
     *
     * 这样可以让“最后一条表达式是返回值”与显式 return 共享同一套推断入口，
     * 仓颉官方会把显式 return 后面的 block 尾表达式也纳入隐式返回类型推断；
     * 这种尾表达式即使在控制流上不可达，仍会让返回类型推断失败。
     */
    private fun inferFunctionReturnType(function: CfirFunction): ConeCangJieType {
        val returnTypeInputs = function.collectReturnTypeInputsFromBody()
        if (returnTypeInputs.expressions.isEmpty() && !returnTypeInputs.hasUnitTail) {
            return session.builtinTypes.unitType
        }

        val expressionTypes = returnTypeInputs.expressions.map { expression ->
            val originalType = expression.coneTypeOrNull
            val expressionType = originalType ?: ConeErrorType(
                ConeSimpleDiagnostic("Postponed inference", DiagnosticKind.InferenceError)
            )
            // 官方 CheckBodyRetType 在 Join 前对 body/return expression 执行 ReplaceIdealTy；
            // 否则 `{ 1 }` 会把 IDEAL_INT 错误保留为函数声明返回类型。
            // 官方 ReplaceIdealTy 先检查 IsTyCorrect；非法复合类型保持原树，避免默认化其中的有效子项。
            val replacedType = if (expressionType.containsErrorType()) {
                expressionType
            } else {
                IdealTypeResolver.replaceIdealTypes(expressionType)
            }
            expression to replacedType
        }.filterNot { (expression, type) ->
            expression in returnTypeInputs.explicitReturnExpressions &&
                    expression !== returnTypeInputs.bodyTailReturnExpression &&
                    type.containsErrorType()
        }.filterNot { (_, type) -> type.containsRecursiveImplicitReturnType() }
            .mapTo(mutableListOf()) { (_, type) -> type }
        if (returnTypeInputs.hasUnitTail) {
            expressionTypes += session.builtinTypes.unitType
        }

        // 递归占位只属于发起该递归的函数签名；调用者不应把该恢复用错误再次固化为自己的
        // 返回类型。没有其他返回值时，函数按正常语句流出推断为 Unit。
        if (expressionTypes.isEmpty()) {
            return session.builtinTypes.unitType
        }

        // 官方 CalcFuncRetTyFromBody 在 Join 前检查 body 尾类型；复合类型中的错误也必须阻止 Join。
        // 保留含错误节点的原始类型树，使原表达式诊断继续作为根因，不派生函数级 Join 错误。
        expressionTypes.firstOrNull { type -> type.containsErrorType() }?.let { return it }

        if (expressionTypes.size == 1) {
            return expressionTypes.single()
        }

        expressionTypes.commonThisReturnTypeOrNull()?.let { return it }

        val commonType = session.typeContext.commonVisibleSuperTypeOrNull(expressionTypes)
        if (commonType != null && commonType !is ConeErrorType) {
            // 官方 `CalcFuncRetTyFromBody` 收尾经 JoinAsVisibleTy/ReplaceIdealTy；函数签名必须
            // 暴露用户可见的默认 primitive 类型，而不能把字面量的 IDEAL_INT/IDEAL_FLOAT 写进 CJO。
            return IdealTypeResolver.replaceIdealTypes(commonType)
        }

        val message = expressionTypes.joinToString(
            prefix = "The types ",
            postfix = " do not have the smallest common supertype",
        ) { "'$it'" }
        // 对齐官方 cjc Join 失败（FindSmallestTy 返回 InvalidTy →
        // sema_incompatible_func_body_and_return_type）。结构化标记使 checker 能区分
        // 该失败与递归/其他推断失败，无需解析诊断文本。
        return ConeErrorType(
            object : ConeNoSmallestCommonSupertypeDiagnostic {
                override val reason: String = message
            }
        )
    }

    /**
     * 从函数自身的 CFIR body 收集隐式返回类型输入。
     *
     * 返回类型推导与 CFG 可达性不同：顶层尾语句和同一函数的所有 `return` 都是输入；
     * 尾语句为声明时按 `Unit` 处理。嵌套函数/lambda 的 return 属于各自 owner，必须跳过。
     */
    private fun CfirFunction.collectReturnTypeInputsFromBody(): FunctionReturnTypeInputs {
        val functionBody = body ?: return FunctionReturnTypeInputs(
            expressions = emptyList(),
            explicitReturnExpressions = emptySet(),
            bodyTailReturnExpression = null,
            hasUnitTail = false,
        )
        val functionSymbol = symbol
        val expressions = linkedSetOf<CfirExpression>()
        val explicitReturnExpressions = linkedSetOf<CfirExpression>()
        val lastStatement = functionBody.statements.lastOrNull()
        val bodyTailReturnExpression = (lastStatement as? CfirReturnExpression)?.result
        val hasUnitTail = lastStatement is CfirDeclaration

        (lastStatement as? CfirExpression)
            ?.takeUnless { it is CfirReturnExpression }
            ?.let(expressions::add)

        functionBody.acceptChildren(object : CfirVisitorVoid() {
            override fun visitReturnExpression(returnExpression: CfirReturnExpression) {
                if (returnExpression.target.labeledElement.symbol == functionSymbol) {
                    expressions += returnExpression.result
                    explicitReturnExpressions += returnExpression.result
                }
            }

            override fun visitNamedFunction(namedFunction: CfirNamedFunction) = Unit

            override fun visitMainFunction(mainFunction: CfirMainFunction) = Unit

            override fun visitMacroDeclaration(macroDeclaration: CfirMacroDeclaration) = Unit

            override fun visitAnonymousFunction(anonymousFunction: CfirAnonymousFunction) = Unit

            override fun visitAnonymousFunctionExpression(anonymousFunctionExpression: CfirAnonymousFunctionExpression) = Unit

            // spawn 块是独立的闭包边界：其内部 `return` 返回的是被 spawn 的任务函数的
            // 返回值（对应 Future 的值），不应作为外层函数隐式返回类型的输入。
            override fun visitSpawnExpression(spawnExpression: CfirSpawnExpression) = Unit

            override fun visitElement(element: CfirElement) {
                element.acceptChildren(this, null)
            }
        }, null)

        return FunctionReturnTypeInputs(
            expressions = expressions.toList(),
            explicitReturnExpressions = explicitReturnExpressions,
            bodyTailReturnExpression = bodyTailReturnExpression,
            hasUnitTail = hasUnitTail,
        )
    }

    /** 函数 body 为隐式返回类型提供的表达式与声明尾部 Unit 输入。 */
    private data class FunctionReturnTypeInputs(
        val expressions: List<CfirExpression>,
        val explicitReturnExpressions: Set<CfirExpression>,
        val bodyTailReturnExpression: CfirExpression?,
        val hasUnitTail: Boolean,
    )

    /**
     * 判断返回表达式是否依赖递归隐式返回类型占位。
     *
     * 该信息只用于决定当前函数是否必须保留自己已经发布的递归占位；调用者的推断会
     * 丢弃该占位并继续依据自身其他返回路径完成，以免循环错误向整个调用链级联。
     */
    private fun CfirExpression.recursionInImplicitTypeErrorOrNull(): ConeErrorType? {
        fun ConeCangJieType?.recursiveErrorOrNull(): ConeErrorType? {
            var error: ConeErrorType? = null
            this?.contains { type ->
                if (type is ConeErrorType && type.isRecursionInImplicitTypeError()) error = type
                error != null
            }
            return error
        }
        coneTypeOrNull.recursiveErrorOrNull()?.let { return it }

        var result: ConeErrorType? = null
        acceptChildren(object : CfirVisitorVoid() {
            override fun visitElement(element: CfirElement) {
                if (result != null) return
                if (element is CfirExpression) {
                    val errorType = element.coneTypeOrNull.recursiveErrorOrNull()
                    if (errorType != null) {
                        result = errorType
                        return
                    }
                }
                element.acceptChildren(this, null)
            }
        }, null)
        return result
    }

    /** 判断错误类型是否来自隐式类型递归检测。 */
    private fun ConeErrorType.isRecursionInImplicitTypeError(): Boolean {
        val diagnostic = diagnostic.unwrapUnreportedDuplicateDiagnostic() as? ConeSimpleDiagnostic ?: return false
        return diagnostic.kind == DiagnosticKind.RecursionInImplicitTypes
    }

    private tailrec fun ConeDiagnostic.unwrapUnreportedDuplicateDiagnostic(): ConeDiagnostic =
        if (this is ConeUnreportedDuplicateDiagnostic) original.unwrapUnreportedDuplicateDiagnostic() else this

    /** 返回类型树是否包含隐式返回类型递归占位。 */
    private fun ConeCangJieType.containsRecursiveImplicitReturnType(): Boolean =
        contains { type ->
            type is ConeErrorType && type.isRecursionInImplicitTypeError()
        }

    /** 当前声明 return type ref 是否是 ReturnTypeCalculator 发布的递归占位。 */
    private fun CfirTypeRef.isRecursiveImplicitReturnType(): Boolean =
        (this as? CfirErrorTypeRef)?.diagnostic
            ?.unwrapUnreportedDuplicateDiagnostic()
            .let { diagnostic ->
                diagnostic is ConeSimpleDiagnostic && diagnostic.kind == DiagnosticKind.RecursionInImplicitTypes
            }

    /**
     * 非平凡环的入口必须保留其递归占位；平凡自调用仅在返回表达式确实依赖该占位时保留。
     *
     * 这使 `f -> g -> f` 只由环入口 `f` 拥有函数签名诊断，而 `operator f() = ...` 中
     * 已独立失败的源码运算仍能以该运算自身作为诊断 owner。
     */
    private fun CfirFunction.mustRetainRecursiveImplicitReturnType(computationSession: ImplicitBodyResolveComputationSession): Boolean {
        val isNonTrivialLoop = computationSession.belongToSomeNonTrivialLoop(symbol)
        return isNonTrivialLoop || collectReturnTypeInputsFromBody().expressions.any { expression ->
            expression.recursionInImplicitTypeErrorOrNull() != null
        }
    }

    /**
     * 递归占位的最终归属在同一隐式计算事务内确定；BODY 不得以新的 calculator 重评已发布签名。
     * 独立源码错误仍由实际表达式承担，非平凡循环则保留入口声明的推断错误。
     */
    internal fun completeImplicitFunctionReturnType(
        function: CfirFunction,
        computationSession: ImplicitBodyResolveComputationSession,
    ) {
        if (!function.returnTypeRef.isRecursiveImplicitReturnType()) return
        if (function.mustRetainRecursiveImplicitReturnType(computationSession)) return
        val original = function.returnTypeRef
        function.replaceReturnTypeRef(original.resolvedTypeFromPrototype(inferFunctionReturnType(function), original.source))
    }

    /**
     * 如果所有返回表达式都是同一个 `This` 类型，则直接把该 `This` 类型作为公共返回类型。
     */
    private fun List<ConeCangJieType>.commonThisReturnTypeOrNull(): ConeClassLikeType? {
        val thisTypes = map { type -> type as? ConeClassLikeType ?: return null }
        if (thisTypes.any { !it.isThisType }) return null
        val first = thisTypes.firstOrNull() ?: return null
        return first.takeIf { candidate -> thisTypes.all { it == candidate } }
    }


    /**
     * 提前把函数签名（返回类型、各参数类型）解析到 resolved 状态。
     * 用于局部嵌套函数进入 body resolve 前的一次性签名准备。
     */
    private fun prepareSignatureForBodyResolve(callableMember: CfirCallableDeclaration) {
        callableMember.replaceReturnTypeRef(
            resolveExplicitTypeRefIfNeeded(callableMember.returnTypeRef, extractTypeParameters(callableMember)),
        )
        if (callableMember is CfirFunction) {
            callableMember.valueParameters.forEach { parameter ->
                parameter.replaceReturnTypeRef(
                    resolveExplicitTypeRefIfNeeded(parameter.returnTypeRef, extractTypeParameters(callableMember)),
                )
            }
        }
    }

    /**
     * 在当前声明上下文中解析显式类型引用。
     *
     * 隐式类型保持原样；已解析但内部包含错误并保留 delegated type ref 的引用会尝试用 delegated ref 重新解析。
     */
    private fun resolveExplicitTypeRefIfNeeded(
        typeRef: CfirTypeRef,
        additionalTypeParameters: List<CfirTypeParameter> = emptyList(),
    ): CfirTypeRef {
        if (typeRef is CfirImplicitTypeRef) return typeRef
        val typeParametersFromContainers = context.containers
            .filterIsInstance<CfirDeclaration>()
            .flatMap(::extractTypeParameters)
        val config = CfirTypeResolutionConfiguration(
            scopes = components.createCurrentScopeList(),
            containingClassDeclarations = context.containingClassDeclarations.toList(),
            useSiteFile = context.file,
            topContainer = context.containerIfAny,
        ).withAdditionalTypeParameters(typeParametersFromContainers + additionalTypeParameters)
            .withEnclosingClassBodyScopes(context.containingClassDeclarations)

        if (typeRef is CfirResolvedTypeRef) {
            val delegated = typeRef.delegatedTypeRef
            if (
                typeRef.coneType.contains { it is ConeErrorType } &&
                delegated != null &&
                delegated !is CfirImplicitTypeRef
            ) {
                return specificTypeResolverTransformer.transformTypeRef(delegated, config)
            }
            return typeRef
        }

        return specificTypeResolverTransformer.transformTypeRef(
            typeRef,
            config,
        )
    }

    /**
     * 提取声明在当前类型解析上下文中暴露的类型参数。
     */
    private fun extractTypeParameters(declaration: CfirDeclaration): List<CfirTypeParameter> {
        return when (declaration) {
            is CfirClass -> declaration.typeParameters
            is CfirInterface -> declaration.typeParameters
            is CfirStruct -> declaration.typeParameters
            is CfirEnum -> declaration.typeParameters
            is CfirConstructor -> declaration.typeParameters.filterIsInstance<CfirTypeParameter>()
            is CfirProperty -> declaration.typeParameters
            is CfirFieldVariable -> declaration.typeParameters
            is CfirValueParameter -> declaration.typeParameters
            is CfirExtend -> declaration.typeParameters
            is CfirTypeAlias -> declaration.typeParameters
            is CfirPatternVariable -> declaration.typeParameters
            is CfirMacroDeclaration -> declaration.typeParameters
            is CfirMainFunction -> declaration.typeParameters
            is CfirFinalizer -> declaration.typeParameters
            is CfirFunction -> declaration.typeParameters.filterIsInstance<CfirTypeParameter>()

            is CfirEnumConstructor -> declaration.typeParameters.filterIsInstance<CfirTypeParameter>()
            else -> emptyList()
        }
    }

    /**
     * 将声明推进到 BODY_RESOLVE 阶段。
     */
    private fun bumpPhase(declaration: CfirDeclaration) {
        if (declaration.resolvePhase >= CfirResolvePhase.IMPLICIT_TYPES &&
            declaration.resolvePhase < CfirResolvePhase.BODY_RESOLVE
        ) {
            declaration.replaceResolvePhase(CfirResolvePhase.BODY_RESOLVE)
        }
    }

    /**
     * 在当前文件和容器上下文中解析 class-like 声明的稳定 ClassId。
     */
    private fun resolveClassId(klass: CfirClassLikeDeclaration): ClassId? {
        val packageFqName = try {
            context.file.packageDirective.packageFqName
        } catch (_: UninitializedPropertyAccessException) {
            FqName.ROOT
        }

        // 当前 class-like 自身会出现在容器栈里；只有当它外面还包着别的 class-like，
        // 才说明它不属于公开类型标识体系，此时不能再为它构造稳定 ClassId。
        val classLikeContainers = context.containers.filterIsInstance<CfirClassLikeDeclaration>()
        val hasOuterClassLike = classLikeContainers.any { it !== klass }
        return if (hasOuterClassLike) {
            null
        } else {
            ClassId(packageFqName, klass.name)
        }
    }

    /**
     * 为构造器 owner 构造返回类型。
     *
     * class/interface/struct/enum 分别生成对应 Cone 类型，类型实参使用 owner 自身声明的类型参数。
     */
    private fun buildConstructedTypeForClass(klass: CfirClassDeclaration): ConeCangJieType {
        val classId = resolveClassId(klass)
            ?: return ConeErrorType(ConeSimpleDiagnostic("cannot resolve class id for constructor owner"))
        val typeArguments = klass.typeParameters.map { parameter ->
            ConeTypeParameterTypeImpl(parameter.symbol.toLookupTag())
        }
        val lookupTag = ConeClassLikeLookupTagImpl(classId)
        return when (klass) {
            is CfirInterface -> ConeClassLikeType(
                lookupTag = lookupTag,
                typeArguments = typeArguments,
                isInterface = true,
            )

            is CfirStruct -> ConeStructType(
                lookupTag = lookupTag,
                typeArguments = typeArguments,
            )

            is CfirEnum -> ConeEnumType(
                lookupTag = lookupTag,
                typeArguments = typeArguments,
                isRefEnum = klass.isRefEnum,
            )

            else -> ConeClassLikeType(
                lookupTag = lookupTag,
                typeArguments = typeArguments,
            )
        }
    }
}
