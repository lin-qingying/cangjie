package org.cangnova.cangjie.cfir.resolve.providers.macro

import org.cangnova.cangjie.builtins.StandardNames
import org.cangnova.cangjie.cfir.session.CfirSessionComponent
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.parsing.MacroParsingScope

/**
 * Macro surface 的语义位置。
 */
enum class MacroCallSite {
    /** 宏附着在声明或声明级 annotation 位置。 */
    DECLARATION,

    /** 宏附着在形参或参数 annotation 位置。 */
    PARAMETER,

    /** 宏出现在表达式位置。 */
    EXPRESSION,
}

/**
 * stable splice 的目标槽位。
 */
enum class MacroReplacementSlotType {
    /** 替换声明槽位。 */
    DECLARATION,

    /** 替换形参槽位。 */
    PARAMETER,

    /** 替换表达式槽位。 */
    EXPRESSION,

    /** 替换 annotation 槽位。 */
    ANNOTATION,
}

/**
 * construction failure 的传播策略。
 */
enum class MacroFailurePolicy {
    /** strict 模式下错误直接阻断 construction。 */
    STRICT,

    /** degraded 模式下错误可被转换为 typed placeholder。 */
    DEGRADED,
}

/**
 * artifact preparation 前的单个 surface snapshot。
 *
 * @property surface 原始 macro surface。
 * @property callSite surface 所在语义位置。
 * @property kind macro 调用形态。
 * @property qualifiedName 调用限定名；语法缺失时为 null。
 * @property samePackageResult 同包 macro 定义命中结果，用于禁止同包 def/call。
 * @property builtinNonMacroResult builtin non-macro 命中名。
 * @property builtinMacroResult builtin macro 命中条目。
 * @property importCandidates import 与显式限定名推导出的候选包集合。
 * @property annotationCarrier annotation surface 的稳定槽位身份。
 * @property rawMetadata raw builder 记录的 annotation 槽位元数据。
 * @property externalPackageDemand 需要 artifact preparation 的外部 macro package。
 */
data class PreArtifactSurfaceSnapshot(
    /** 原始 macro surface。 */
    val surface: MacroSurface,
    /** surface 所在语义位置。 */
    val callSite: MacroCallSite,
    /** macro 调用形态。 */
    val kind: MacroSurface.Kind,
    /** 调用限定名；语法缺失时为 null。 */
    val qualifiedName: FqName?,
    /** 同包 macro 定义命中结果，用于禁止同包 def/call。 */
    val samePackageResult: MacroDefinitionEntry?,
    /** builtin non-macro 命中名。 */
    val builtinNonMacroResult: Name?,
    /** builtin macro 命中条目。 */
    val builtinMacroResult: MacroDefinitionEntry?,
    /** import 与显式限定名推导出的候选包集合。 */
    val importCandidates: List<FqName>,
    /** annotation surface 的稳定槽位身份。 */
    val annotationCarrier: CfirAnnotationReplaceCarrier?,
    /** raw builder 记录的 annotation 槽位元数据。 */
    val rawMetadata: CfirAnnotationSlotSnapshot?,
    /** 需要 artifact preparation 的外部 macro package（首个候选，保持单值兼容）。 */
    val externalPackageDemand: FqName?,
    /** 需要 artifact preparation 的全部外部 macro package 候选列表。 */
    val externalPackageDemands: List<FqName> = listOfNotNull(externalPackageDemand),
    /** 显式限定或命名导入要求的包；通配候选只有名称查证后才形成执行需求。 */
    val explicitPackageDemands: Set<FqName> = emptySet(),
    /** 候选包中必须查证的真实导出名；命名 import 的 alias 不改变工件内的名字。 */
    val externalCandidateNames: Map<FqName, Set<Name>> = emptyMap(),
    /** 已按真实名称命中的同项目宏声明需要编译其可见包和实际定义包。 */
    val sourcePackageDemands: Set<FqName> = emptySet(),
)

/**
 * raw build 后、artifact/source-package preparation 前冻结的 demand snapshot。
 *
 * @property decisions 每个 surface 在 artifact preparation 前的初步路由判定。
 */
data class PreArtifactDemandSnapshot(
    /** 每个 surface 在 artifact preparation 前的初步路由判定。 */
    val decisions: List<PreArtifactSurfaceSnapshot>,
) {
    /** 按外部包聚合的 surface demand，用于驱动 macro artifact preparation。 */
    val externalPackageDemandSurfaces: Map<FqName, List<MacroSurface>>
        get() =
            buildMap<FqName, MutableList<MacroSurface>> {
                for (decision in decisions) {
                    for (packageFqName in decision.externalPackageDemands) {
                        getOrPut(packageFqName) { mutableListOf() }.add(decision.surface)
                    }
                }
            }
}

/**
 * artifact definitions 回填后的最终 construction routing。
 *
 * @property surface 原始 macro surface。
 * @property callSite surface 所在语义位置。
 * @property slotType stable splice 的目标槽位。
 * @property annotationCarrier annotation surface 的稳定槽位身份。
 * @property resolution 最终解析结果。
 * @property parserMode fragment parser 应使用的解析模式。
 * @property localConstruction 是否允许在本地 construction 阶段处理该 surface。
 * @property executorRequired 是否必须调用 external executor。
 * @property externalPackageDemand 该 surface 依赖的外部 macro package。
 * @property failurePolicy 该 surface 的失败传播策略。
 * @property blockedDiagnostic construction 被阻塞时预先生成的诊断。
 */
data class FinalMacroSurfaceDecision(
    /** 原始 macro surface。 */
    val surface: MacroSurface,
    /** surface 所在语义位置。 */
    val callSite: MacroCallSite,
    /** stable splice 的目标槽位。 */
    val slotType: MacroReplacementSlotType,
    /** annotation surface 的稳定槽位身份。 */
    val annotationCarrier: CfirAnnotationReplaceCarrier?,
    /** 最终解析结果。 */
    val resolution: MacroResolution,
    /** fragment parser 应使用的解析模式。 */
    val parserMode: MacroFragmentParser.Mode,
    /** 是否允许在本地 construction 阶段处理该 surface。 */
    val localConstruction: Boolean,
    /** 是否必须调用 external executor。 */
    val executorRequired: Boolean,
    /** 该 surface 依赖的外部 macro package。 */
    val externalPackageDemand: FqName?,
    /** 该 surface 的失败传播策略。 */
    val failurePolicy: MacroFailurePolicy,
    /** construction 被阻塞时预先生成的诊断。 */
    val blockedDiagnostic: MacroConstructionDiagnostic?,
)

/**
 * 同一 session 内的 two-phase classification 状态。
 *
 * artifact preparation 只读取 [preArtifactSnapshot]；macro expand 只读取
 * [finalDecisions]，禁止重新扫 preFile.surfaces 或二次 resolve/routing。
 *
 * @property pre 当前 session 的 pre-macro raw build 结果。
 * @property preArtifactSnapshot artifact preparation 前冻结的 demand snapshot。
 * @property defaultMacroImports 默认隐式 macro import 包列表。
 * @property builtinRegistries builtin macro / annotation / non-macro 注册表。
 */
class MacroDemandClassification private constructor(
    /** 当前 session 的 pre-macro raw build 结果。 */
    val pre: PreMacroRawBuildResult,
    /** artifact preparation 前冻结的 demand snapshot。 */
    val preArtifactSnapshot: PreArtifactDemandSnapshot,
    /**
     * 默认隐式 macro import 包列表，参与 artifact 前后的宏名解析。
     */
    private val defaultMacroImports: List<FqName>,
    /**
     * builtin macro、annotation 与 non-macro 注册表。
     */
    private val builtinRegistries: MacroBuiltinRegistries,
    knownMacroPackages: Set<FqName>,
) : CfirSessionComponent {
    /** 源码包指令及调用方明确声明的宏包事实；导入/限定调用文本本身不证明包存在。 */
    val knownMacroPackages: Set<FqName> = java.util.Collections.unmodifiableSet(LinkedHashSet(knownMacroPackages))

    /** 当前 construction routing 使用的内建普通 annotation 名称。 */
    val builtinAnnotationRegistry: Set<Name>
        get() = builtinRegistries.annotations

    /** artifact definitions 回填后的最终决策快照；null 表示尚未冻结。 */
    private var frozenFinalDecisions: List<FinalMacroSurfaceDecision>? = null

    /** 最终 routing 是否已经冻结。 */
    val isFinalFrozen: Boolean
        get() = frozenFinalDecisions != null

    /** 已冻结的最终 routing 决策；未冻结时访问会报错以避免二次推导。 */
    val finalDecisions: List<FinalMacroSurfaceDecision>
        get() =
            frozenFinalDecisions
                ?: error("Final macro surface decisions are not frozen for this session.")

    /**
     * 回填库、shared builtin 与 artifact 宏定义后冻结最终 routing 决策。
     *
     * 重复调用返回第一次冻结的结果，保证同一 session 内 macro construction
     * 不会因为外部定义列表顺序或调用时机改变而二次改写路由。
     */
    fun freezeFinal(
        libraryDefinitions: List<MacroDefinitionEntry> = emptyList(),
        sharedBuiltinDefinitions: List<MacroDefinitionEntry> = emptyList(),
        macroArtifactDefinitions: List<MacroDefinitionEntry> = emptyList(),
        failurePolicy: MacroFailurePolicy = MacroFailurePolicy.STRICT,
    ): List<FinalMacroSurfaceDecision> {
        frozenFinalDecisions?.let { return it }
        val symbolIndex =
            buildMacroSymbolIndex(
                pre = pre,
                libraryDefinitions = libraryDefinitions,
                sharedBuiltinDefinitions = sharedBuiltinDefinitions,
                macroArtifactDefinitions = macroArtifactDefinitions,
            )
        val context =
            bindMacroImports(
                pre = pre,
                symbolIndex = symbolIndex,
                defaultMacroImports = defaultMacroImports,
                builtinRegistries = builtinRegistries,
            )
        val decisions =
            preArtifactSnapshot.decisions.map { snapshot ->
                snapshot.toFinalDecision(context.forSurface(snapshot.surface), failurePolicy)
            }
        frozenFinalDecisions = decisions
        return decisions
    }

    /** 在 artifact preparation 失败路径上冻结最终决策，仅保留已有 snapshot 与失败策略。 */
    fun freezeFailurePath(failurePolicy: MacroFailurePolicy = MacroFailurePolicy.STRICT): List<FinalMacroSurfaceDecision> =
        freezeFinal(failurePolicy = failurePolicy)

    /** [MacroDemandClassification] 的构造入口。 */
    companion object {
        /**
         * 从 [pre] 构造两阶段 demand classification。
         *
         * 本函数只读取 pre-macro 文件、annotation metadata registry 与离线 symbol index，
         * 不触碰 final source provider。
         */
        fun create(
            pre: PreMacroRawBuildResult,
            defaultMacroImports: List<FqName> = emptyList(),
            builtinRegistries: MacroBuiltinRegistries = MacroBuiltinRegistries.DEFAULT,
            externalMacroPackages: Set<FqName> = emptySet(),
        ): MacroDemandClassification {
            val symbolIndex = buildMacroSymbolIndex(pre)
            val context =
                bindMacroImports(
                    pre = pre,
                    symbolIndex = symbolIndex,
                    defaultMacroImports = defaultMacroImports,
                    builtinRegistries = builtinRegistries,
                )
            // 已知包种类仅用于生成 artifact demand；具体定义仍必须经 resolver 校验后冻结。
            val knownMacroPackages =
                pre.files
                    .filter { it.isMacroPackage }
                    .mapTo(linkedSetOf()) { it.cfirFile.packageDirective.packageFqName }
                    .apply { addAll(externalMacroPackages) }
            val knownNonMacroPackages =
                pre.files
                    .filterNot { it.isMacroPackage }
                    .mapTo(linkedSetOf()) { it.cfirFile.packageDirective.packageFqName }
                    .apply { removeAll(knownMacroPackages) }
            val snapshots =
                pre.files.flatMap { preFile ->
                    preFile.surfaces.map { surface ->
                        surface.toPreArtifactSnapshot(
                            context.forFile(preFile.cfirFile),
                            preFile,
                            preFile.annotationMetadata,
                            knownMacroPackages,
                            knownNonMacroPackages,
                        )
                    }
                }
            return MacroDemandClassification(
                pre = pre,
                preArtifactSnapshot = PreArtifactDemandSnapshot(snapshots),
                defaultMacroImports = defaultMacroImports,
                builtinRegistries = builtinRegistries,
                knownMacroPackages = knownMacroPackages,
            )
        }
    }
}

/** 将单个 [MacroSurface] 转换为 artifact preparation 前的冻结 snapshot。 */
private fun MacroSurface.toPreArtifactSnapshot(
    context: MacroResolutionContext,
    preFile: PreMacroCfirFile,
    annotationMetadataRegistry: CfirAnnotationMetadata,
    knownMacroPackages: Set<FqName>,
    knownNonMacroPackages: Set<FqName>,
): PreArtifactSurfaceSnapshot {
    val callSite = callSite()
    val annotationCarrier = replaceHandle.annotationCarrier
    val metadata = annotationCarrier?.let { annotationMetadataRegistry.snapshot(it) }
    val name = qualifiedName?.shortName()
    val samePackage =
        name
            ?.takeIf { !isQualifiedName || qualifiedName?.parent() == scopeContext.packageFqName }
            ?.let { context.symbolIndex.samePackageMacroDef(scopeContext.packageFqName, it) }
    val builtinNonMacro =
        name?.takeIf {
            kind == MacroSurface.Kind.PLAIN &&
                !isQualifiedName &&
                samePackage == null &&
                it in context.builtinNonMacroRegistry
        }
    val builtinMacro =
        name
            ?.takeIf { !isQualifiedName && samePackage == null && it in context.builtinMacroRegistry }
            ?.let { context.symbolIndex.lookupByFqName(FqName.topLevel(it)) }
            ?.takeIf { it.source == MacroDefinitionEntry.Source.BUILTIN_MACRO }
    val candidatePackages = collectImportCandidatePackages(preFile, context)
    val demands =
        externalDemandPackages(
            preFile = preFile,
            samePackage = samePackage,
            builtinNonMacro = builtinNonMacro,
            builtinMacro = builtinMacro,
            candidatePackages = candidatePackages,
            knownMacroPackages = knownMacroPackages,
            knownNonMacroPackages = knownNonMacroPackages,
        )
    val discoveryPackages =
        when {
            preFile.isMacroPackage || isMacroDefinitionSignatureSurfaceForClassification() -> emptyList()
            samePackage != null || builtinNonMacro != null || builtinMacro != null -> emptyList()
            annotationCarrier != null && kind == MacroSurface.Kind.FORCED -> emptyList()
            else -> candidatePackages.all
        }
    val candidateNames =
        if (name == null) {
            emptyMap()
        } else {
            discoveryPackages.associateWith { packageFqName ->
                val importedNames =
                    preFile.cfirFile.imports
                        .asSequence()
                        .filter { !it.isAllUnder && it.importedFqName?.parent() == packageFqName }
                        .filter { it.aliasName == name || (it.aliasName == null && it.importedFqName?.shortName() == name) }
                        .mapNotNull { it.importedFqName?.shortName() }
                        .toSet()
                if (importedNames.isEmpty()) setOf(name) else importedNames
            }
        }
    val sourceDefinitions =
        candidateNames
            .flatMap { (packageFqName, names) ->
                names.flatMap { context.symbolIndex.lookupCandidatesByFqName(packageFqName.child(it)) }
            }.filter { it.source == MacroDefinitionEntry.Source.SOURCE_PACKAGE }
    val sourceDemands = sourceDefinitions.flatMapTo(linkedSetOf()) { listOf(it.packageFqName, it.executablePackageFqName) }
    val allDemands = (demands + sourceDemands).distinct()
    val allCandidateNames = candidateNames.toMutableMap()
    for (definition in sourceDefinitions) {
        val packageFqName = definition.executablePackageFqName
        allCandidateNames[packageFqName] = allCandidateNames[packageFqName].orEmpty() + definition.executableName
    }
    return PreArtifactSurfaceSnapshot(
        surface = this,
        callSite = callSite,
        kind = kind,
        qualifiedName = qualifiedName,
        samePackageResult = samePackage,
        builtinNonMacroResult = builtinNonMacro,
        builtinMacroResult = builtinMacro,
        importCandidates = candidatePackages.all,
        annotationCarrier = annotationCarrier,
        rawMetadata = metadata,
        externalPackageDemand = allDemands.singleOrNull(),
        externalPackageDemands = allDemands,
        explicitPackageDemands = candidatePackages.explicit.filterTo(linkedSetOf()) { it in allDemands },
        externalCandidateNames = allCandidateNames,
        sourcePackageDemands = sourceDemands,
    )
}

/** 将 pre-artifact snapshot 回填最终解析结果，形成 construction routing 决策。 */
private fun PreArtifactSurfaceSnapshot.toFinalDecision(
    context: MacroResolutionContext,
    failurePolicy: MacroFailurePolicy,
): FinalMacroSurfaceDecision {
    val name = qualifiedName?.shortName()
    // FQN 可以由裸名称补齐；只有 raw syntax 明确记录的限定形式才参与限定查询。
    val qualifier = qualifiedName?.parent()?.takeIf { surface.isQualifiedName }
    val resolution =
        when {
            name == null -> {
                MacroResolution.Unresolved(Name.special("<missing>"))
            }

            samePackageResult != null -> {
                MacroResolution.SamePackage(samePackageResult)
            }

            annotationCarrier != null && kind == MacroSurface.Kind.FORCED -> {
                MacroResolution.CustomAnnotation(name)
            }

            builtinNonMacroResult != null -> {
                MacroResolution.BuiltinNonMacro(builtinNonMacroResult)
            }

            else -> {
                context
                    .resolveMacroCall(
                        callPackage = surface.scopeContext.packageFqName,
                        qualifier = qualifier,
                        name = name,
                        sourceModuleName = surface.scopeContext.sourceModuleName,
                        kind = surface.kind,
                        hasParenthesis = surface.hasParenthesis,
                        allowsDeclarationInputParenthesisOmission = surface is MacroSurfaceDecl || surface is MacroSurfaceParam,
                        allowBuiltinNonMacro = false,
                        hasAttr = surface.hasAttr,
                    ).let { resolved ->
                        if (annotationCarrier != null && resolved is MacroResolution.Unresolved) {
                            MacroResolution.CustomAnnotation(name)
                        } else {
                            resolved
                        }
                    }
            }
        }
    val parserMode =
        when {
            resolution is MacroResolution.CustomAnnotation -> MacroFragmentParser.Mode.CUSTOM_ANNOTATION
            surface.parsingFacts?.scope is MacroParsingScope.Expression -> MacroFragmentParser.Mode.EXPRESSION
            else -> MacroFragmentParser.Mode.DECLARATION
        }
    val slotType =
        when {
            resolution is MacroResolution.CustomAnnotation -> MacroReplacementSlotType.ANNOTATION
            else -> surface.slotType()
        }
    val blockedDiagnostic =
        (resolution as? MacroResolution.SamePackage)?.let { samePackage ->
            MacroConstructionDiagnostic(
                severity = MacroConstructionDiagnostic.Severity.ERROR,
                message = (
                    "Macro call `@${samePackage.sourceEntry.name.asString()}` cannot resolve to a " +
                        "macro definition declared in the same package `" +
                        "${surface.scopeContext.packageFqName.asString()}`."
                ),
                originSurfaceId = surface.surfaceId,
                kind = MacroConstructionDiagnostic.Kind.MACRO_SAME_PACKAGE_DEF_CALL,
            )
        }
    val resolvedDemandPackage =
        (resolution as? MacroResolution.Resolved)
            ?.entry
            ?.packageFqName
            ?: explicitPackageDemands.singleOrNull()
    return FinalMacroSurfaceDecision(
        surface = surface,
        callSite = callSite,
        slotType = slotType,
        annotationCarrier = annotationCarrier,
        resolution = resolution,
        parserMode = parserMode,
        localConstruction =
            resolution !is MacroResolution.SamePackage &&
                resolution !is MacroResolution.BuiltinAnnotation,
        executorRequired = resolution is MacroResolution.Resolved,
        externalPackageDemand = resolvedDemandPackage,
        failurePolicy = failurePolicy,
        blockedDiagnostic = blockedDiagnostic,
    )
}

/** 推导 surface 的语义调用位置。 */
private fun MacroSurface.callSite(): MacroCallSite =
    when (this) {
        is MacroSurfaceExpr -> MacroCallSite.EXPRESSION
        is MacroSurfaceParam -> MacroCallSite.PARAMETER
        else -> MacroCallSite.DECLARATION
    }

/** 推导 surface 对应的 stable splice 槽位类型。 */
private fun MacroSurface.slotType(): MacroReplacementSlotType =
    when (this) {
        is MacroSurfaceExpr -> MacroReplacementSlotType.EXPRESSION
        is MacroSurfaceParam -> MacroReplacementSlotType.PARAMETER
        else -> MacroReplacementSlotType.DECLARATION
    }

/** 区分显式导入与通配导入推导出的候选包，避免普通通配导入在源码顺序靠前时遮蔽真实宏包。 */
private data class ImportCandidatePackages(
    val explicit: List<FqName>,
    val wildcard: List<FqName>,
) {
    val all: List<FqName> = (explicit + wildcard).distinct()
}

/** 从显式限定名和 import 列表中收集可能需要 artifact preparation 的 macro package。 */
private fun MacroSurface.collectImportCandidatePackages(
    preFile: PreMacroCfirFile,
    context: MacroResolutionContext,
): ImportCandidatePackages {
    val name = qualifiedName?.shortName() ?: return ImportCandidatePackages(emptyList(), emptyList())
    if (isQualifiedName) {
        val qualifier =
            qualifiedName
                ?.parent()
                ?.takeUnless { it.isRoot || it == scopeContext.packageFqName }
                ?: return ImportCandidatePackages(emptyList(), emptyList())
        // 写出的 qualifier 可能是包别名（`import FFF as TT` 的 `@TT.M`）：
        // demand 必须指向真实宏包 FFF，否则 artifact preparation 找不到编译源根。
        val aliasImport =
            if (qualifier.pathSegments().size == 1) {
                context.importBindings.firstOrNull { !it.isAllUnder && it.aliasName == qualifier.shortName() }
            } else {
                null
            }
        if (aliasImport != null && aliasImport.resolvedTargets.isNotEmpty()) {
            return ImportCandidatePackages(emptyList(), emptyList())
        }
        // 未加载的外部包 alias 仍由原始 import 给出其真实包名，不把 alias 文本当工件包名。
        val resolved = listOf(aliasImport?.importedFqName ?: resolveMacroPackageQualifier(qualifier, context.packageAliases))
        return ImportCandidatePackages(explicit = resolved, wildcard = emptyList())
    }
    val explicit = linkedSetOf<FqName>()
    val wildcard = linkedSetOf<FqName>()
    qualifiedName
        ?.parent()
        ?.takeUnless { it.isRoot || it == scopeContext.packageFqName }
        ?.let(explicit::add)
    for (import in preFile.cfirFile.imports) {
        val importedFqName = import.importedFqName ?: continue
        val packageFqName = if (import.isAllUnder) importedFqName else importedFqName.parent()
        if (packageFqName.isRoot || packageFqName == scopeContext.packageFqName) continue
        if (import.isAllUnder) {
            wildcard += packageFqName
        } else if (import.aliasName == name || (import.aliasName == null && importedFqName.shortName() == name)) {
            explicit += packageFqName
        }
    }
    return ImportCandidatePackages(explicit = explicit.toList(), wildcard = wildcard.toList())
}

/** 推导该 surface 需要 artifact preparation 的外部 macro package 集合（按优先级排序、不依赖普通通配导入顺序）。 */
private fun MacroSurface.externalDemandPackages(
    preFile: PreMacroCfirFile,
    samePackage: MacroDefinitionEntry?,
    builtinNonMacro: Name?,
    builtinMacro: MacroDefinitionEntry?,
    candidatePackages: ImportCandidatePackages,
    knownMacroPackages: Set<FqName>,
    knownNonMacroPackages: Set<FqName>,
): List<FqName> {
    if (preFile.isMacroPackage || isMacroDefinitionSignatureSurfaceForClassification()) return emptyList()
    if (samePackage != null || builtinNonMacro != null || builtinMacro != null) return emptyList()
    val rawQualifiedPackage =
        qualifiedName
            ?.parent()
            ?.takeIf { isQualifiedName }
            ?.takeUnless {
                it.isRoot ||
                    it == scopeContext.packageFqName ||
                    it == preFile.cfirFile.packageDirective.packageFqName
            }
    // 包别名还原与 [collectImportCandidatePackages] 保持同一口径：
    // `@TT.M` 的 TT 经 `import FFF as TT` 解析到真实宏包 FFF。
    val qualifiedPackage = rawQualifiedPackage?.let { candidatePackages.explicit.singleOrNull() }
    val isKnownMacro = { pkg: FqName -> pkg in knownMacroPackages || pkg in OFFICIAL_STDLIB_MACRO_PACKAGES }
    if (replaceHandle.annotationCarrier != null) {
        if (kind == MacroSurface.Kind.FORCED) return emptyList()
        if (hasParenthesis) {
            if (qualifiedPackage != null) return listOf(qualifiedPackage)
            if (candidatePackages.explicit.isNotEmpty()) return candidatePackages.explicit
            return candidatePackages.wildcard.filterNot {
                it in knownNonMacroPackages ||
                    (!isKnownMacro(it) && isKnownNonMacroStdlibPackage(it))
            }
        }
        return listOfNotNull(qualifiedPackage)
            .plus(candidatePackages.all)
            .filter(isKnownMacro)
            .distinct()
    }
    if (qualifiedPackage != null) return listOf(qualifiedPackage)
    if (candidatePackages.explicit.isNotEmpty()) {
        return candidatePackages.explicit
    }
    if (candidatePackages.wildcard.isEmpty()) return emptyList()
    // 每个未被证明为普通包的通配导入都参与名称发现；已知宏包不能遮蔽尚未加载的外部包。
    // 普通 stdlib 的同名非宏声明仍由后续 CJO 名称查证阶段处理。
    return candidatePackages.wildcard.filterNot { pkg ->
        pkg in knownNonMacroPackages || (!isKnownMacro(pkg) && isKnownNonMacroStdlibPackage(pkg))
    }
}

/** 判断包名是否属于已知的非宏标准库包（`std` / `std.*` 且不在官方宏包清单中）。 */
private fun isKnownNonMacroStdlibPackage(fqName: FqName): Boolean {
    if (fqName in OFFICIAL_STDLIB_MACRO_PACKAGES) return false
    val text = fqName.asString()
    return text == "std" || text.startsWith("std.")
}

/**
 * 官方编译器在 macro call resolve / evaluation 阶段会把这些标准库包作为内建宏包处理。
 *
 * annotation surface 不能无差别对所有 import 发起 artifact demand，否则普通 annotation
 * import 会被误判为宏包缺失；这里只对官方标准宏包、同项目宏包及调用方已声明的宏包开放。
 */
private val OFFICIAL_STDLIB_MACRO_PACKAGES: Set<FqName> =
    setOf(
        StandardNames.STD_DERIVING_PACKAGE_FQ_NAME,
        StandardNames.STD_UNITTEST_TESTMACRO_PACKAGE_FQ_NAME,
        StandardNames.STD_UNITTEST_MOCK_MOCKMACRO_PACKAGE_FQ_NAME,
    )

/** 类型解析的注解命名空间和 artifact demand 共用官方标准库宏包事实。 */
fun isOfficialStdlibMacroPackage(fqName: FqName): Boolean = fqName in OFFICIAL_STDLIB_MACRO_PACKAGES

/** 判定当前 surface 是否只是 macro 定义签名的一部分，而不是 macro 调用需求。 */
private fun MacroSurface.isMacroDefinitionSignatureSurfaceForClassification(): Boolean {
    val carrier = replaceHandle.carrier
    if (carrier is org.cangnova.cangjie.cfir.declarations.CfirMacroDeclaration) return true
    return carrier is org.cangnova.cangjie.cfir.declarations.CfirValueParameter &&
        carrier.containingDeclarationSymbol is org.cangnova.cangjie.cfir.symbols.CfirMacroDeclarationSymbol
}
