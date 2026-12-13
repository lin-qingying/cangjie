package org.cangnova.cangjie.cfir.analysis.checkers.declaration

import com.intellij.lang.LighterASTNode
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import com.intellij.openapi.util.Ref
import com.intellij.psi.tree.IElementType
import com.intellij.util.diff.FlyweightCapableTreeStructure
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.LanguageFeature
import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext
import org.cangnova.cangjie.cfir.analysis.checkers.context.accessContext
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirImport
import org.cangnova.cangjie.cfir.declarations.CfirPlatformAnnotationClassIds
import org.cangnova.cangjie.cfir.diagnostic.ConeAmbiguityError
import org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticReporter
import org.cangnova.cangjie.cfir.diagnostics.reportOn
import org.cangnova.cangjie.cfir.expressions.CfirAnnotation
import org.cangnova.cangjie.cfir.expressions.CfirAnnotationCall
import org.cangnova.cangjie.cfir.expressions.CfirIfAvailableExpression
import org.cangnova.cangjie.cfir.expressions.CfirResolvedQualifier
import org.cangnova.cangjie.cfir.references.CfirErrorNamedReference
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.references.CfirResolvedErrorReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.resolve.providers.CfirAccessKind
import org.cangnova.cangjie.cfir.resolve.providers.CfirAccessibilityResult
import org.cangnova.cangjie.cfir.resolve.providers.isPackageVisibleSourceImport
import org.cangnova.cangjie.cfir.resolve.providers.isUnusedImportCheckExempt
import org.cangnova.cangjie.cfir.resolve.providers.hasPackageOrSubpackages
import org.cangnova.cangjie.cfir.resolve.services.CfirResolvedImportBinding
import org.cangnova.cangjie.cfir.resolve.services.CfirResolvedImportTarget
import org.cangnova.cangjie.cfir.resolve.services.collectImportedPackageFqNames
import org.cangnova.cangjie.cfir.resolve.services.importBindingsOrNull
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurfaceExpr
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.CfirCjmpLoadDiagnostic
import org.cangnova.cangjie.cfir.session.annotationMetadataRegistryOrNull
import org.cangnova.cangjie.cfir.resolve.providers.cfirProvider
import org.cangnova.cangjie.cfir.session.accessibilityChecker
import org.cangnova.cangjie.cfir.session.extendProviderOrNull
import org.cangnova.cangjie.cfir.session.extendRuleQueryServiceOrNull
import org.cangnova.cangjie.cfir.session.macroExpansionRegistry
import org.cangnova.cangjie.cfir.session.rawMacroSurfaceUsageStoreOrNull
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.session.services.CfirExtendMemberPeerDisposition
import org.cangnova.cangjie.cfir.session.services.CfirExtendMemberPeerSequenceConflict
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.CfirUserTypeRef
import org.cangnova.cangjie.cfir.types.ConeDiagnostic
import org.cangnova.cangjie.cfir.types.expandedExtendTargetKey
import org.cangnova.cangjie.cfir.types.classId
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.visitors.CfirDefaultVisitorVoid
import org.cangnova.cangjie.cfir.containingClassLookupTag
import org.cangnova.cangjie.cfir.unwrapFakeOverridesOrDelegated
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CjNodeTypes
import org.cangnova.cangjie.cfir.references.CfirNamedReferenceWithCandidateBase
import org.cangnova.cangjie.source.CjLightSourceElement
import org.cangnova.cangjie.source.CjSourceElement
import org.cangnova.cangjie.source.psi
import org.cangnova.cangjie.source.toCjLightSourceElement
import org.cangnova.cangjie.source.toCjPsiSourceElement
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol

/**
 * CFIR 文件级导入检查器。
 *
 * 该检查器负责基于导入解析阶段产出的 binding 检查 import 的可解析性、命名冲突、
 * 别名冲突以及未使用导入，并把所有诊断统一落在原始 import 指令或其具体路径片段上。
 */
object CfirImportsChecker : CfirFileChecker(MppCheckerKind.Common) {
    /**
     * 对单个 CFIR 文件执行导入相关诊断检查。
     *
     * 检查流程先从当前 session 的 import binding store 取得解析事实，再区分普通导入、
     * 别名导入、重复导入和 unresolved 导入，最后把重复导入集合传给 unused-import 检查，
     * 避免同一条 import 同时报告冲突和未使用。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(declaration: CfirFile) {
        val resolvedImports = declaration.importBindingsOrNull()?.imports.orEmpty()
        val reportedCjmpLoadDiagnostics = linkedSetOf<CfirCjmpLoadDiagnostic>()
        reportCjmpLoadDiagnosticsForFilePackage(declaration, reportedCjmpLoadDiagnostics)
        val importBindingsByImport = resolvedImports.associateBy { it.importDirective }
        val conflictingNameImports = resolvedImports
            .filter { it.targets.isNotEmpty() && it.importDirective.aliasName == null }
            .filterNot { it.hasOnlyPackageTargets() }
            .groupBy { it.effectiveName }
            .collectCurrentConflictingImports()
        val conflictingAliasImports = resolvedImports
            .filter { it.targets.isNotEmpty() && it.importDirective.aliasName != null }
            .filterNot { it.hasOnlyPackageTargets() }
            .groupBy { it.importDirective.aliasName!! }
            .collectCurrentConflictingImports()

        declaration.imports.forEach { import ->
            if (import.source?.kind?.shouldSkipErrorTypeReporting == true) return@forEach
            reportImportResolutionDiagnostic(
                declaration,
                import,
                importBindingsByImport,
                reportedCjmpLoadDiagnostics,
            )

            if (import in conflictingNameImports) {
                val effectiveName = import.importedFqName?.shortName()
                if (effectiveName != null) {
                    reporter.reportOn(import.source, CfirErrors.IMPORT_CONFLICT, effectiveName)
                }
            }
            if (import in conflictingAliasImports) {
                val aliasName = import.aliasName
                if (aliasName != null) {
                    reporter.reportOn(import.source, CfirErrors.IMPORT_ALIAS_CONFLICT, aliasName)
                }
            }
        }
        val duplicateImports = declaration.imports.filterTo(linkedSetOf()) { import ->
            import in conflictingNameImports || import in conflictingAliasImports
        } + resolvedImports
            .filter { it.targets.isNotEmpty() }
            .allCurrentConflictingImports()
            .toSet()
        reportUnusedImports(declaration, duplicateImports)
        reportImportedExtendConflicts(declaration)
    }

    /**
     * 在消费包复查可见的导入扩展，源码和 CJO 使用同一目标分组及成员检查。
     *
     * 官方 `TypeCheckExtend::BuildImportedExtendMap` 按导入包收集完整 extend 集合，
     * 随后 `StructInheritanceChecker` 在消费包的 use-site 过滤后检查 shadow 与默认接口
     * 冲突。扩展声明所属包的 declaration checker 没有这个 use-site 信息，因此不能承担
     * 该跨包复查。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun reportImportedExtendConflicts(
        declaration: CfirFile,
    ) {
        val provider = context.session.extendProviderOrNull ?: return
        val query = context.session.extendRuleQueryServiceOrNull ?: return
        val currentPackage = declaration.packageDirective.packageFqName
        val importedPackages =
            declaration
                .collectImportedPackageFqNames(context.session)
                .filterTo(linkedSetOf()) { it != currentPackage }
        if (importedPackages.size < 2) return
        val useSiteAccessContext = context.accessContext(CfirAccessKind.EXTEND)
        val importedExtends =
            importedPackages
                .flatMap { packageFqName -> provider.getExtendsInPackage(packageFqName) }
                .distinctBy { it.symbol }
                .filter { extend ->
                    context.session.accessibilityChecker.checkExtend(extend, useSiteAccessContext) is CfirAccessibilityResult.Accessible
                }
        val groups = importedExtends.groupBy { it.extendedTypeRef.coneTypeOrNull?.expandedExtendTargetKey }
        for ((targetKey, group) in groups) {
            if (targetKey == null || group.map(provider::getPackageFqName).distinct().size < 2) continue
            val participatingExtends = group.toSet()
            for (extend in group) {
                val importedContext = CfirImportedExtendCheckContext(participatingExtends, extend, declaration, context)
                val ownerPackage = provider.getPackageFqName(extend)
                val sequenceConflicts = group.mapNotNull { peer ->
                    if (peer === extend || provider.getPackageFqName(peer) == ownerPackage) return@mapNotNull null
                    val decision = query.extendMemberPeerDecision(extend, peer)
                    if (decision.disposition != CfirExtendMemberPeerDisposition.UNDECIDABLE) return@mapNotNull null
                    CfirExtendMemberPeerSequenceConflict(
                        peerDeclaration = peer,
                        witness = checkNotNull(decision.conflictWitness) {
                            "Undecidable imported extend order must retain its interface witness"
                        },
                    )
                }
                val diagnosticSource = extend.source?.firstCharacterDiagnosticSource()
                    ?: extend.extendedTypeRef.source?.firstCharacterDiagnosticSource()
                reporter.reportExtendCheckSequenceConflicts(
                    conflicts = sequenceConflicts,
                    context = importedContext,
                    source = importedContext.sourceForDeclaration(diagnosticSource),
                )
                CfirExtendExtraChecker.checkMemberShadowing(extend, importedContext)
                CfirInheritanceDeepChecker.checkImportedExtendDefaultInterfaceMemberConflicts(extend, importedContext)
            }
        }
    }

    /**
     * 收集当前文件内所有需要作为重复导入处理的冲突 import。
     *
     * 普通导入和别名导入分开分组，包目标导入不参与冲突判定；同名但目标签名不同的
     * import 会被视为真正冲突并进入返回集合。
     */
    private fun List<CfirResolvedImportBinding>.allCurrentConflictingImports(): Set<CfirImport> {
        val conflictingNameImports = filter { it.importDirective.aliasName == null }
            .filterNot { it.hasOnlyPackageTargets() }
            .groupBy { it.effectiveName }
            .collectAllCurrentConflictingImports()
        val conflictingAliasImports = filter { it.importDirective.aliasName != null }
            .filterNot { it.hasOnlyPackageTargets() }
            .groupBy { it.importDirective.aliasName!! }
            .collectAllCurrentConflictingImports()
        return conflictingNameImports + conflictingAliasImports
    }

    /**
     * 判断某条解析后的导入是否只解析到包目标。
     *
     * 纯包导入不会引入具体类或可调用符号，因此不参与导入冲突诊断。
     */
    private fun CfirResolvedImportBinding.hasOnlyPackageTargets(): Boolean =
        targets.isNotEmpty() && targets.all { it is CfirResolvedImportTarget.Package }

    /**
     * 从按有效名称分组的 import binding 中收集全部冲突 import。
     *
     * 该方法用于构造重复导入集合，因此同一名称组内只要存在多个稳定目标签名，
     * 组内所有 import 都会被纳入冲突集合。
     */
    private fun Map<Name, List<CfirResolvedImportBinding>>.collectAllCurrentConflictingImports(): Set<CfirImport> {
        val result = linkedSetOf<CfirImport>()
        for (bindings in values) {
            if (bindings.map { it.stableTargetSignature() }.toSet().size > 1) {
                bindings.mapTo(result) { it.importDirective }
            }
        }
        return result
    }

    /**
     * 报告单条 import 的解析失败诊断。
     *
     * 父路径片段无法解析时，诊断优先落在最早失败的路径片段；父路径可解析但终端目标
     * 不存在时，诊断落在整条 import 上并报告终端简单名。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun reportImportResolutionDiagnostic(
        declaration: CfirFile,
        import: CfirImport,
        importBindingsByImport: Map<CfirImport, CfirResolvedImportBinding>,
        reportedCjmpLoadDiagnostics: MutableSet<CfirCjmpLoadDiagnostic>,
    ) {
        val importedFqName = import.importedFqName?.takeUnless { it.isRoot } ?: return

        // 加载门拒绝 CJO 时，provider 仍保留失败事实。先由本文件 checker 报到消费侧路径，
        // 并阻止同一加载失败再退化成“包不存在”的普通 unresolved-import 诊断。
        if (reportCjmpLoadDiagnosticsForImport(import, importedFqName, reportedCjmpLoadDiagnostics)) return

        // 宏 import 在 construction 阶段由独立的 macro binding 消费，普通 IMPORTS
        // binding 可能没有 class/callable target。只要 construction registry 已记录该
        // 包的真实宏调用，它就是一个已解析的 import，不能再次报告 UNRESOLVED_IMPORT。
        if (context.session.macroExpansionRegistry
                ?.usedMacroNames(declaration, importedFqName)
                .orEmpty()
                .isNotEmpty()
        ) return
        if (import.isAllUnder && context.session.macroExpansionRegistry
                ?.usedMacroPackages(declaration)
                .orEmpty()
                .contains(importedFqName)
        ) return

        // APILevel/Hide 是平台 system macro。它们的 `@!` 形式必须由 macro surface
        // 保留 provenance，不能因为当前 session 没有把 ohos.labels 的声明装入普通
        // symbol provider，就把合法的平台 annotation import 误报为 unresolved。
        if (declaration.hasPlatformAnnotationUsage(import)) return

        // IMPORTS 已经按精确包身份解析目标；合法导入不再由 checker 重新解释父路径。
        if (hasResolvedTerminalImportTarget(import, importBindingsByImport)) return

        val pathSegments = importedFqName.pathSegments()
        if (pathSegments.isEmpty()) return

        val unresolvedParentSegmentIndex = findUnresolvedParentSegmentIndex(pathSegments, import.isAllUnder)
        if (unresolvedParentSegmentIndex != null) {
            val indexFromLast = pathSegments.lastIndex - unresolvedParentSegmentIndex
            val source = import.getSourceForImportSegment(indexFromLast) ?: import.source
            reporter.reportOn(source, CfirErrors.UNRESOLVED_IMPORT, pathSegments[unresolvedParentSegmentIndex].asString())
            return
        }

        reporter.reportOn(import.source, CfirErrors.UNRESOLVED_IMPORT, importedFqName.shortName().asString())
    }

    /**
     * 把符号 provider 汇总的 CJMP 加载事实报告在对应 import 包路径上。
     *
     * 查询每个路径前缀是为了区分 `import package.Type` 中的包与终端声明；每条加载事实
     * 携带原始请求包名，因此不会用 CJO header 中的错误包名反向猜测消费侧位置。
     *
     * @return 是否有错误级加载门诊断；错误级事实已解释该 import 失败，不再报告 unresolved import。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun reportCjmpLoadDiagnosticsForFilePackage(
        declaration: CfirFile,
        reportedDiagnostics: MutableSet<CfirCjmpLoadDiagnostic>,
    ) {
        val packageFqName = declaration.packageDirective.packageFqName
        val firstFileInModule = context.session.cfirProvider.getCfirFilesByPackage(packageFqName)
            .firstOrNull { it.moduleData == declaration.moduleData }
        if (firstFileInModule != null && firstFileInModule !== declaration) return

        val source = declaration.packageDirective.source ?: declaration.source
        val preload = context.session.symbolProvider.preloadCjmpCommonPart(packageFqName, context.session)
        val commonDiagnostics =
            context.session.symbolProvider.getCjmpCommonPartDiagnostics(
                packageFqName,
                context.session,
                declaration.featuresDirective
                    ?.featureIds
                    .orEmpty()
                    .toSet(),
            )
        (
            preload.diagnostics +
                context.session.symbolProvider.getCjmpLoadDiagnostics(packageFqName, context.session) +
                commonDiagnostics
        ).forEach { diagnostic ->
            if (reportedDiagnostics.add(diagnostic)) {
                reportCjmpLoadDiagnostic(source, diagnostic)
            }
        }
    }

    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun reportCjmpLoadDiagnosticsForImport(
        import: CfirImport,
        importedFqName: FqName,
        reportedDiagnostics: MutableSet<CfirCjmpLoadDiagnostic>,
    ): Boolean {
        val pathSegments = importedFqName.pathSegments()
        val symbolProvider = context.session.symbolProvider
        var hasErrors = false

        for (prefixLength in 1..pathSegments.size) {
            val packageFqName = FqName.fromSegments(pathSegments.take(prefixLength).map(Name::asString))
            val diagnostics = symbolProvider.getCjmpLoadDiagnostics(packageFqName, context.session)
            if (diagnostics.isEmpty()) continue

            val indexFromLast = pathSegments.size - prefixLength
            val source = import.getSourceForImportSegment(indexFromLast) ?: import.source
            for (diagnostic in diagnostics) {
                if (reportedDiagnostics.add(diagnostic)) {
                    reportCjmpLoadDiagnostic(source, diagnostic)
                }
                hasErrors = hasErrors || diagnostic.isError
            }
        }
        return hasErrors
    }

    /** 以 CFIR 诊断工厂报告一个具体的 CJO 加载事实。 */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun reportCjmpLoadDiagnostic(
        source: CjSourceElement?,
        diagnostic: CfirCjmpLoadDiagnostic,
    ) {
        when (diagnostic) {
            is CfirCjmpLoadDiagnostic.CjoVersion -> reporter.reportOn(
                source,
                CfirErrors.CJMP_COMMON_CJO_FORMAT_VERSION,
                diagnostic.requestedPackageName,
                diagnostic.actualVersion ?: "missing",
                diagnostic.supportedMajor.toString(),
                diagnostic.supportedMinor.toString(),
            )

            is CfirCjmpLoadDiagnostic.WrongPackage -> reporter.reportOn(
                source,
                CfirErrors.CJMP_COMMON_CJO_PACKAGE_MISMATCH,
                diagnostic.requestedPackageName,
                diagnostic.actualPackageName,
            )

            is CfirCjmpLoadDiagnostic.FeaturesNotSubset -> reporter.reportOn(
                source,
                CfirErrors.CJMP_COMMON_CJO_FEATURES_NOT_SUBSET,
                diagnostic.requestedPackageName,
                diagnostic.commonFileName,
                diagnostic.extraFeatures,
            )

            is CfirCjmpLoadDiagnostic.OptionsMissing -> reporter.reportOn(
                source,
                CfirErrors.CJMP_COMMON_CJO_OPTIONS_MISSING,
                diagnostic.requestedPackageName,
            )

            is CfirCjmpLoadDiagnostic.DebugMismatch -> reporter.reportOn(
                source,
                CfirErrors.CJMP_COMMON_CJO_DEBUG_MISMATCH,
                diagnostic.requestedPackageName,
                diagnostic.commonDebug.toDebugModeName(),
                diagnostic.currentDebug.toDebugModeName(),
            )

            is CfirCjmpLoadDiagnostic.OptLevelMismatch -> reporter.reportOn(
                source,
                CfirErrors.CJMP_COMMON_CJO_OPT_LEVEL_MISMATCH,
                diagnostic.requestedPackageName,
                diagnostic.commonOptLevel,
                diagnostic.currentOptLevel,
            )

            is CfirCjmpLoadDiagnostic.InputFileInvalid -> reporter.reportOn(
                source,
                CfirErrors.CJMP_COMMON_CJO_INPUT_FILE_INVALID,
                diagnostic.requestedPackageName,
                diagnostic.path,
            )
        }
    }

    private fun Boolean.toDebugModeName(): String = if (this) "enabled" else "disabled"

    /**
     * 未使用导入检查与 Analysis API 的 import optimization 语义保持一致：
     * - 只统计真实代码中的简单名引用，不把 import 自身计为使用；
     * - `*` 导入默认不参与 unused 判定；
     * - 已重复或已解析失败的导入不重复报 unused。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun reportUnusedImports(
        declaration: CfirFile,
        duplicateImports: Set<CfirImport>,
    ) {
        val localUsage = declaration.collectImportUsage(context.session)
        val packageUsage by lazy { declaration.collectPackageImportUsage(context.session) }
        // 官方 sema_unused_import 自 v1.0.2 起才存在（v1.0.0 双 SDK 实测零诊断），
        // 旧语言版本下整个 unused-import 检查关闭。
        if (!context.languageVersionSettings.supportsFeature(LanguageFeature.UnusedImportCheck)) return
        val importBindingsByImport = declaration.importBindingsOrNull()
            ?.imports
            .orEmpty()
            .associateBy { it.importDirective }

        for (import in declaration.imports) {
            if (import in duplicateImports) continue
            if (import.isUnusedImportCheckExempt(context.session)) continue

            val importedFqName = import.importedFqName?.takeUnless { it.isRoot } ?: continue
            if (!hasResolvedTerminalImportTarget(import, importBindingsByImport)) continue

            // 官方语义：import macro package 是宏注册（external ImportManager 允许导入宏包且不报 unused）。
            // 普通成员导入的导入名可能是宏包成员，故同时核对父包身份。
            val macroExpansionRegistry = context.session.macroExpansionRegistry
            if (macroExpansionRegistry != null &&
                (macroExpansionRegistry.isDeclaredMacroPackage(importedFqName) ||
                    macroExpansionRegistry.isDeclaredMacroPackage(importedFqName.parent()))
            ) {
                continue
            }

            val usage = if (import.isPackageVisibleSourceImport()) packageUsage else localUsage
            if (import.isAllUnder) {
                if (import.referencesAnyStarImportedTarget(usage.targets, usage.names, context.session)) continue
                if (context.session.macroExpansionRegistry?.usedMacroNames(declaration, importedFqName).orEmpty().isNotEmpty()) continue
                reporter.reportOn(import.source, CfirErrors.UNUSED_IMPORT, importedFqName)
                continue
            }

            val importedName = import.aliasName ?: importedFqName.shortName()
            if (importedName in usage.names) continue
            if (import.aliasName == null && import.referencesAnyClassId(usage.targets, importBindingsByImport)) continue
            if (import.aliasName == null && importedFqName in usage.targets.macroPackages) continue
            if (importedFqName in usage.targets.macroCallFqNames) continue
            if (import.referencesUsedMacroPackage(declaration, context.session, importBindingsByImport)) continue

            reporter.reportOn(import.source, CfirErrors.UNUSED_IMPORT, importedFqName)
        }
    }

    /**
     * 收集单个文件内用于 unused-import 判定的引用事实。
     */
    private fun CfirFile.collectImportUsage(session: CfirSession): ImportUsage =
        ImportUsage(
            names = collectReferencedNames() + collectMacroSurfaceReferencedNames(session),
            targets = collectReferencedImportTargets(session),
        )

    /**
     * 收集当前包全部源码文件的引用事实。
     *
     * 官方 unused-import 实现对 private import 使用文件级使用图，对非 private 的包级可见
     * import 使用整个 AST/package 使用图；这里对应 `internal import` 的同包可见语义。
     */
    private fun CfirFile.collectPackageImportUsage(session: CfirSession): ImportUsage {
        val packageFqName = packageDirective.packageFqName
        val files = session.cfirProvider.getCfirFilesByPackage(packageFqName)
        val names = linkedSetOf<Name>()
        val classIds = linkedSetOf<ClassId>()
        val classTargetNames = linkedSetOf<ReferencedClassTarget>()
        val callablePackages = linkedSetOf<FqName>()
        val macroPackages = linkedSetOf<FqName>()
        val macroCallFqNames = linkedSetOf<FqName>()

        for (file in files) {
            val usage = file.collectImportUsage(session)
            names += usage.names
            classIds += usage.targets.classIds
            classTargetNames += usage.targets.classTargetNames
            callablePackages += usage.targets.callablePackages
            macroPackages += usage.targets.macroPackages
            macroCallFqNames += usage.targets.macroCallFqNames
        }

        return ImportUsage(
            names = names,
            targets = ReferencedImportTargets(
                classIds = classIds,
                classTargetNames = classTargetNames,
                callablePackages = callablePackages,
                macroPackages = macroPackages,
                macroCallFqNames = macroCallFqNames,
            ),
        )
    }

    /**
     * 收集文件正文中真实引用过的简单名。
     *
     * 收集范围覆盖命名引用和用户类型引用中的限定名片段；只有带 source 的引用会被认为
     * 来自用户源码，从而避免把合成节点或 import 指令本身误计为使用。
     */
    private fun CfirFile.collectReferencedNames(): Set<Name> {
        val result = linkedSetOf<Name>()
        accept(object : CfirDefaultVisitorVoid() {
            override fun visitElement(element: CfirElement) {
                element.acceptChildren(this)
            }

            override fun visitAnnotation(annotation: CfirAnnotation) {
                // Annotation usage is accounted for by the resolved type/ClassId
                // graph in collectReferencedImportTargets. Adding only the short
                // name here can make a different same-named import look used.
                annotation.typeRef.accept(this)
                annotation.arguments.forEach { it.accept(this) }
            }

            override fun visitIfAvailableExpression(ifAvailableExpression: CfirIfAvailableExpression) {
                // `syscap` 的官方脱糖目标是 `ohos.base.canIUse`；保留这个
                // source-level reference name，避免 unused-import 把其 callable
                // import 当成未使用。`level` 的 class target 由下方 target 图记录。
                if (ifAvailableExpression.conditionName.asString() == "syscap") {
                    result += Name.identifier("canIUse")
                }
                super.visitIfAvailableExpression(ifAvailableExpression)
            }

            override fun visitNamedReference(namedReference: CfirNamedReference) {
                // 独立歧义引用可能保留用于诊断的本地 candidate 占位符，但尚无实际 target。
                // 官方此时清除目标，不把仅出现了该名字的导入算作已使用。
                val diagnostic = (namedReference as? CfirDiagnosticHolder)?.diagnostic
                val hasReferenceTarget = diagnostic !is ConeAmbiguityError || diagnostic.isCallLike
                if (namedReference.source != null && hasReferenceTarget) {
                    result += namedReference.name
                }
                super.visitNamedReference(namedReference)
            }

            /** 包限定符解析后已替换 NamedReference，仍须保留真实源码中使用的短名或 alias。 */
            override fun visitResolvedQualifier(resolvedQualifier: CfirResolvedQualifier) {
                if (resolvedQualifier.source != null) result += resolvedQualifier.referenceName
                super.visitResolvedQualifier(resolvedQualifier)
            }

            override fun visitErrorNamedReference(errorNamedReference: CfirErrorNamedReference) {
                // ErrorNamedReference 的默认 visitor 不经过 NamedReference；普通调用候选仍消费显式导入名和别名。
                if (errorNamedReference.diagnostic is ConeAmbiguityError) {
                    visitNamedReference(errorNamedReference)
                } else {
                    super.visitErrorNamedReference(errorNamedReference)
                }
            }

            override fun visitUserTypeRef(userTypeRef: CfirUserTypeRef) {
                for (qualifierPart in userTypeRef.qualifier) {
                    if (qualifierPart.source != null) {
                        result += qualifierPart.name
                    }
                }
                super.visitUserTypeRef(userTypeRef)
            }

            override fun visitResolvedTypeRef(resolvedTypeRef: CfirResolvedTypeRef) {
                super.visitResolvedTypeRef(resolvedTypeRef)
                resolvedTypeRef.delegatedTypeRef?.accept(this)
            }
        })
        return result
    }

    /**
     * 收集当前源文件中 construction 阶段已经消费过的 macro surface 名称。
     *
     * 普通 checker 看到的是 macro construction 后的 final CFIR，原始 `@Macro` 节点可能已经
     * 被展开产物替换；unused-import 必须像官方 `GetUsedMacroDecls(file)` 一样，把这些
     * construction-only macro 调用也计为 import 使用。
     */
    private fun CfirFile.collectMacroSurfaceReferencedNames(session: CfirSession): Set<Name> {
        return buildSet {
            addAll(session.macroExpansionRegistry?.usedMacroNames(this@collectMacroSurfaceReferencedNames).orEmpty())
            for (surface in rawMacroExpressionSurfaces(session)) {
                if (!surface.isQualifiedName) {
                    surface.qualifiedName?.shortName()?.let(::add)
                }
            }
        }
    }

    /** 从发起 Raw CFIR 构建的 session 读取同一文件对象的 expression macro surface。 */
    private fun CfirFile.rawMacroExpressionSurfaces(session: CfirSession): List<MacroSurfaceExpr> {
        val sourceFileIdentity = this@rawMacroExpressionSurfaces.psi ?: return emptyList()
        return buildList {
            session.rawMacroSurfaceUsageStoreOrNull?.let { store ->
                addAll(store.expressionSurfaces(this@rawMacroExpressionSurfaces))
                addAll(store.expressionSurfacesForSourceFile(sourceFileIdentity))
            }
            moduleData.session.takeUnless { it === session }
                ?.rawMacroSurfaceUsageStoreOrNull
                ?.let { store ->
                    addAll(store.expressionSurfaces(this@rawMacroExpressionSurfaces))
                    addAll(store.expressionSurfacesForSourceFile(sourceFileIdentity))
                }
        }.distinctBy { it.surfaceId }
    }

    /**
     * IMPORTS 阶段已经产出的 binding 是本文件 import 可解析性的唯一事实来源。
     * 缺少 binding 是阶段契约错误，不能绕过宏导入、组织限定和重导出规则重新查询。
     */
    context(context: CheckerContext)
    private fun hasResolvedTerminalImportTarget(
        import: CfirImport,
        importBindingsByImport: Map<CfirImport, CfirResolvedImportBinding>,
    ): Boolean {
        return checkNotNull(importBindingsByImport[import]) {
            "Import bindings must be available before diagnostics: ${import.importedFqName}"
        }.targets.isNotEmpty()
    }

    /**
     * 收集文件正文中通过可调用符号间接引用到的所属类 ID。
     *
     * 该集合用于识别只通过成员调用触达的类导入，避免成员解析已经证明导入被使用时
     * 仍把对应类导入报告为未使用。
     */
    private fun CfirFile.collectReferencedImportTargets(session: CfirSession): ReferencedImportTargets {
        val classIds = linkedSetOf<ClassId>()
        val classTargetNames = linkedSetOf<ReferencedClassTarget>()
        val callablePackages = linkedSetOf<FqName>()
        val macroPackages = linkedSetOf<FqName>()
        val macroCallFqNames = linkedSetOf<FqName>()
        for ((_, qualifiedName1, isQualifiedName) in rawMacroExpressionSurfaces(session)) {
            if (!isQualifiedName) continue
            val qualifiedName = qualifiedName1 ?: continue
            macroCallFqNames += qualifiedName
            qualifiedName.parent().takeUnless { it.isRoot }?.let(macroPackages::add)
        }
        accept(object : CfirDefaultVisitorVoid() {
            override fun visitElement(element: CfirElement) {
                element.acceptChildren(this)
            }

            override fun visitAnnotation(annotation: CfirAnnotation) {
                recordMacroAnnotationUsage(annotation, macroPackages, macroCallFqNames, session)
                annotation.platformAnnotationClassIdOrNull()?.let { classId ->
                    classIds += classId
                    classTargetNames += ReferencedClassTarget(classId, classId.shortClassName)
                }
                super.visitAnnotation(annotation)
            }

            override fun visitIfAvailableExpression(ifAvailableExpression: CfirIfAvailableExpression) {
                when (ifAvailableExpression.conditionName.asString()) {
                    "level" -> {
                        val classId = ClassId(FqName("ohos.device_info"), Name.identifier("DeviceInfo"))
                        classIds += classId
                        classTargetNames += ReferencedClassTarget(classId, Name.identifier("DeviceInfo"))
                    }

                    "syscap" -> callablePackages += FqName("ohos.base")
                }
                super.visitIfAvailableExpression(ifAvailableExpression)
            }

            override fun visitResolvedTypeRef(resolvedTypeRef: CfirResolvedTypeRef) {
                resolvedTypeRef.coneType.classId?.let { classId ->
                    classIds += classId
                    (resolvedTypeRef.delegatedTypeRef as? CfirUserTypeRef)
                        ?.qualifier
                        ?.lastOrNull()
                        ?.name
                        ?.let { name -> classTargetNames += ReferencedClassTarget(classId, name) }
                }
                super.visitResolvedTypeRef(resolvedTypeRef)
                resolvedTypeRef.delegatedTypeRef?.accept(this)
            }

            /** 限定类型访问的真实 class target 与词法名称共同参与 import 使用判定。 */
            override fun visitResolvedQualifier(resolvedQualifier: CfirResolvedQualifier) {
                if (resolvedQualifier.source != null) {
                    resolvedQualifier.qualifierSymbol?.classId?.let { classId ->
                        classIds += classId
                        classTargetNames += ReferencedClassTarget(classId, resolvedQualifier.referenceName)
                    }
                }
                super.visitResolvedQualifier(resolvedQualifier)
            }

            override fun visitResolvedNamedReference(resolvedNamedReference: CfirResolvedNamedReference) {
                recordCallableImportTargets(
                    resolvedNamedReference.resolvedSymbol,
                    classIds,
                    classTargetNames,
                    callablePackages,
                    session,
                )
                super.visitResolvedNamedReference(resolvedNamedReference)
            }

            override fun visitErrorNamedReference(errorNamedReference: CfirErrorNamedReference) {
                recordCallAmbiguityImportTargets(
                    errorNamedReference.diagnostic,
                    classIds,
                    classTargetNames,
                    callablePackages,
                    session,
                )
                super.visitErrorNamedReference(errorNamedReference)
            }

            override fun visitResolvedErrorReference(resolvedErrorReference: CfirResolvedErrorReference) {
                recordCallAmbiguityImportTargets(
                    resolvedErrorReference.diagnostic,
                    classIds,
                    classTargetNames,
                    callablePackages,
                    session,
                )
                super.visitResolvedErrorReference(resolvedErrorReference)
            }

            override fun visitNamedReferenceWithCandidateBase(namedReferenceWithCandidateBase: CfirNamedReferenceWithCandidateBase) {
                recordCallableImportTargets(
                    namedReferenceWithCandidateBase.candidateSymbol,
                    classIds,
                    classTargetNames,
                    callablePackages,
                    session,
                )
                super.visitNamedReferenceWithCandidateBase(namedReferenceWithCandidateBase)
            }
        })
        return ReferencedImportTargets(
            classIds = classIds,
            classTargetNames = classTargetNames,
            callablePackages = callablePackages,
            macroPackages = macroPackages,
            macroCallFqNames = macroCallFqNames,
        )
    }

    /**
     * 官方 AddUsedPackage 在调用失败时仍读取 GetTargets，保留全部调用候选的导出来源。
     * 独立函数引用歧义会清空 target，不消费导入，因此不能把其候选也计入使用图。
     */
    private fun recordCallAmbiguityImportTargets(
        diagnostic: ConeDiagnostic,
        classIds: MutableSet<ClassId>,
        classTargetNames: MutableSet<ReferencedClassTarget>,
        callablePackages: MutableSet<FqName>,
        session: CfirSession,
    ) {
        val ambiguity = diagnostic as? ConeAmbiguityError ?: return
        if (!ambiguity.isCallLike) return
        for (symbol in ambiguity.candidateSymbols) {
            recordCallableImportTargets(symbol, classIds, classTargetNames, callablePackages, session)
        }
    }

    /**
     * 记录 annotation metadata 中的 macro surface 包使用。
     *
     * 声明宏在 construction 或 degraded 路径中可能仍以 annotation 形式保留在 final CFIR；
     * unused-import 判定必须读取 raw-builder 写入的 slot metadata，而不是把它当普通类型引用。
     */
    private fun recordMacroAnnotationUsage(
        annotation: CfirAnnotation,
        macroPackages: MutableSet<FqName>,
        macroCallFqNames: MutableSet<FqName>,
        session: CfirSession,
    ) {
        val annotationCall = annotation as? CfirAnnotationCall ?: return
        val qualifiedName = session.annotationMetadataRegistryOrNull
            ?.snapshot(annotationCall)
            ?.qualifiedName
            ?: return
        val packageName = qualifiedName.parent().takeUnless { it.isRoot } ?: return
        macroPackages += packageName
        macroCallFqNames += qualifiedName
    }

    /**
     * 识别平台 annotation 的稳定 class identity。
     *
     * `@!APILevel` / `@!Hide` 在没有声明 sidecar 的 source-only session 中可能没有
     * resolved typeRef，但它们仍然不是普通文本。这里仅接受官方固定 ClassId 对应的
     * 两个 provenance 名称；其它 custom annotation 不得通过短名进入 import 使用图。
     */
    private fun CfirAnnotation.platformAnnotationClassIdOrNull(): ClassId? {
        val resolvedClassId = annotationClassIdOrNull()
        if (resolvedClassId == CfirPlatformAnnotationClassIds.API_LEVEL ||
            resolvedClassId == CfirPlatformAnnotationClassIds.HIDE
        ) return resolvedClassId

        val call = this as? CfirAnnotationCall ?: return null
        if (!call.forcedCustom) return null
        // Raw PSI/LightTree may preserve the `!` marker in the source spelling
        // while the resolved annotation identity is still unavailable.  The
        // fallback is restricted to forced custom syntax and the two exact
        // imported ClassIds; it does not promote arbitrary short names.
        return when (call.annotationSourceName?.removePrefix("@")?.removePrefix("!")) {
            CfirPlatformAnnotationClassIds.API_LEVEL.shortClassName.asString() ->
                CfirPlatformAnnotationClassIds.API_LEVEL

            CfirPlatformAnnotationClassIds.HIDE.shortClassName.asString() ->
                CfirPlatformAnnotationClassIds.HIDE

            else -> null
        }
    }

    /** 从已解析 annotation type 或 callee 读取 class identity，不读取短名作为一般事实。 */
    private fun CfirAnnotation.annotationClassIdOrNull(): ClassId? =
        (typeRef as? CfirResolvedTypeRef)?.coneType?.classId
            ?: (this as? CfirAnnotationCall)
                ?.calleeReference
                ?.let { it as? CfirResolvedNamedReference }
                ?.resolvedSymbol
                ?.let { it as? org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol<*> }
                ?.classId

    /**
     * 判断一个 import 是否被 source-only 平台 annotation 使用。
     *
     * 只有 `ohos.labels.APILevel`/`Hide` 的完整目标可以命中；普通同名 custom annotation
     * 不会被该路径当成平台语义。
     */
    private fun CfirFile.hasPlatformAnnotationUsage(import: CfirImport): Boolean {
        val importedFqName = import.importedFqName ?: return false
        val targetNames = when {
            import.isAllUnder && importedFqName == CfirPlatformAnnotationClassIds.API_LEVEL.packageFqName ->
                setOf(
                    CfirPlatformAnnotationClassIds.API_LEVEL.shortClassName,
                    CfirPlatformAnnotationClassIds.HIDE.shortClassName,
                )

            !import.isAllUnder && importedFqName == CfirPlatformAnnotationClassIds.API_LEVEL ->
                setOf(CfirPlatformAnnotationClassIds.API_LEVEL.shortClassName)

            !import.isAllUnder && importedFqName == CfirPlatformAnnotationClassIds.HIDE ->
                setOf(CfirPlatformAnnotationClassIds.HIDE.shortClassName)

            else -> return false
        }

        var found = false
        accept(object : CfirDefaultVisitorVoid() {
            override fun visitElement(element: CfirElement) {
                if (!found) element.acceptChildren(this)
            }

            override fun visitAnnotation(annotation: CfirAnnotation) {
                if (annotation.platformAnnotationClassIdOrNull()?.shortClassName in targetNames) {
                    found = true
                    return
                }
                super.visitAnnotation(annotation)
            }
        })
        return found
    }

    /**
     * 记录 resolved/candidate callable 的声明所属 class。
     *
     * 成员可能以 fake override / substitution override 形式挂在当前 receiver 类型上；
     * unused-import 判定必须同时看原始声明所属 class，才能对齐官方基于 AST target 的使用记录。
     */
    private fun recordCallableImportTargets(
        symbol: CfirBasedSymbol<*>,
        classIds: MutableSet<ClassId>,
        classTargetNames: MutableSet<ReferencedClassTarget>,
        callablePackages: MutableSet<FqName>,
        session: CfirSession,
    ) {
        val callableSymbol = symbol as? CfirCallableSymbol<*> ?: return
        callablePackages += callableSymbol.callableId.packageName
        callableSymbol.callableId.classId?.let { classId ->
            classIds += classId
            classTargetNames += ReferencedClassTarget(classId, classId.shortClassName)
        }
        callableSymbol.containingClassLookupTag()?.classId?.let { classId ->
            classIds += classId
            classTargetNames += ReferencedClassTarget(classId, classId.shortClassName)
        }
        val originalSymbol = callableSymbol.unwrapFakeOverridesOrDelegated()
        callablePackages += originalSymbol.callableId.packageName
        originalSymbol.callableId.classId?.let { classId ->
            classIds += classId
            classTargetNames += ReferencedClassTarget(classId, classId.shortClassName)
        }
        originalSymbol.containingClassLookupTag()?.classId?.let { classId ->
            classIds += classId
            classTargetNames += ReferencedClassTarget(classId, classId.shortClassName)
        }

        val ownerExtend = session.extendProviderOrNull
            ?.getContainingExtend(originalSymbol)
            ?: return
        for (typeParameter in ownerExtend.typeParameters) {
            for (bound in typeParameter.bounds) {
                bound.coneTypeOrNull?.classId?.let { classId ->
                    classIds += classId
                    classTargetNames += ReferencedClassTarget(classId, classId.shortClassName)
                }
            }
        }
        for (superTypeRef in ownerExtend.superTypeRefs) {
            superTypeRef.coneTypeOrNull?.classId?.let { classId ->
                classIds += classId
                classTargetNames += ReferencedClassTarget(classId, classId.shortClassName)
            }
        }
    }

    /**
     * 判断当前 import 是否解析到了正文引用集合中的任一类目标。
     *
     * 该检查只使用 import binding store 中记录的类目标，确保 unused-import 判定与
     * 导入解析阶段看到的真实目标保持一致。
     */
    private fun CfirImport.referencesAnyClassId(
        referencedTargets: ReferencedImportTargets,
        importBindingsByImport: Map<CfirImport, CfirResolvedImportBinding>,
    ): Boolean {
        val importedName = aliasName ?: importedFqName?.shortName() ?: return false
        val bindingTargets = importBindingsByImport[this]
            ?.targets
            .orEmpty()
            .filterIsInstance<CfirResolvedImportTarget.ClassLike>()
        if (bindingTargets.isEmpty()) return false

        if (bindingTargets.any { target ->
                ReferencedClassTarget(target.classId, importedName) in referencedTargets.classTargetNames
            }
        ) return true

        // A resolved type/pattern may no longer retain its source name. Preserve the
        // official target-based fact in that case, but only when no sibling import
        // introduces the same declaration under another name (the alias case in 014).
        val targetClassIds = bindingTargets.mapTo(linkedSetOf()) { it.classId }
        val hasSiblingBindingForSameTarget = importBindingsByImport
            .filterKeys { it !== this }
            .values
            .flatMap { binding -> binding.targets.filterIsInstance<CfirResolvedImportTarget.ClassLike>() }
            .any { it.classId in targetClassIds }
        return !hasSiblingBindingForSameTarget && targetClassIds.any { it in referencedTargets.classIds }
    }

    /**
     * 判断星号导入的目标包中是否有任一 class-like 或 callable 被当前文件解析使用。
     */
    private fun CfirImport.referencesAnyStarImportedTarget(
        referencedTargets: ReferencedImportTargets,
        referencedNames: Set<Name>,
        session: CfirSession,
    ): Boolean {
        val packageFqName = importedFqName ?: return false
        return referencedTargets.classIds.any { it.packageFqName == packageFqName } ||
            packageFqName in referencedTargets.callablePackages ||
            packageFqName in referencedTargets.macroPackages ||
            referencedTargets.classIds.any { classId ->
                session.symbolProvider.getClassLikeSymbolByClassId(
                    ClassId(packageFqName, classId.shortClassName),
                ) != null
            } ||
            referencedNames.any { name -> session.symbolProvider.hasTopLevelName(packageFqName, name) }
    }

    /**
     * 判断普通包导入是否被限定 macro 调用消费。
     *
     * macro construction 记录的是解析后的定义包使用事实；对于 `import a` 后的
     * `@a.Derive`，final CFIR 已经不一定保留原始限定调用，因此 unused-import 需要
     * 直接按导入包名查询 construction registry。
     */
    private fun CfirImport.referencesUsedMacroPackage(
        file: CfirFile,
        session: CfirSession,
        importBindingsByImport: Map<CfirImport, CfirResolvedImportBinding>,
    ): Boolean {
        val importedFqName = importedFqName ?: return false
        val registry = session.macroExpansionRegistry ?: return false
        val usedMacroNames = registry.usedMacroNames(file, importedFqName)
        if (usedMacroNames.isEmpty()) return false

        val resolvedBinding = importBindingsByImport[this]
        if (resolvedBinding != null) {
            return resolvedBinding.targets.any { it is CfirResolvedImportTarget.Package }
        }

        return session.symbolProvider.hasPackage(importedFqName)
    }

    /**
     * 判断指定包是否通过 source/delegated provider 暴露给定顶层名称。
     *
     * 这里使用 symbol provider 的 reexport 后视图，覆盖 `public import a.*` 再被
     * `import pkg.*` 消费的路径，避免星号导入只按真实声明包名判断而误报未使用。
     */
    private fun org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProvider.hasTopLevelName(
        packageFqName: FqName,
        name: Name,
    ): Boolean {
        if (getClassLikeSymbolByClassId(ClassId(packageFqName, name)) != null) return true
        return getTopLevelCallableSymbols(packageFqName, name).isNotEmpty()
    }

    /**
     * 当前文件中已解析引用触达的 import 目标集合。
     */
    private data class ReferencedImportTargets(
        val classIds: Set<ClassId>,
        val classTargetNames: Set<ReferencedClassTarget>,
        val callablePackages: Set<FqName>,
        val macroPackages: Set<FqName>,
        /** Raw-builder annotation metadata identifies the exact macro/custom annotation target. */
        val macroCallFqNames: Set<FqName>,
    )

    /** 官方 unused-import 使用图中的 `(identifier, declaration target)` 配对。 */
    private data class ReferencedClassTarget(
        val classId: ClassId,
        val referencedName: Name,
    )

    /**
     * unused-import 判定使用的名称引用与解析目标引用集合。
     */
    private data class ImportUsage(
        val names: Set<Name>,
        val targets: ReferencedImportTargets,
    )

    /**
     * 查找 import 路径中「包名不再对应任何已声明包」的首个片段下标。
     *
     * 官方以包查找判定包是否存在（`external/cangjie_compiler/src/Modules/ImportManager.cpp` 的
     * `CheckCjoPathLegality` 与 `package_search_error`），**名字前缀本身不是包**：只有整段包名
     * 真的对应一个已声明包时 import 才解析成功。
     *
     * 包部分的长度由最长已声明包前缀决定：整条路径就是包时（`import m1.p1`）是包导入；星号导入
     * 要求整条路径都是包；普通导入的包部分是终端名称之前的片段，终端名称也可以解析为包。
     * 因此失败位置就是该最长前缀长度——包名正是在这一段脱离了真实包。
     */
    context(context: CheckerContext)
    private fun findUnresolvedParentSegmentIndex(pathSegments: List<Name>, isAllUnderImport: Boolean): Int? {
        if (pathSegments.isEmpty()) return null

        val symbolProvider = context.session.symbolProvider
        var declaredPrefixLength = 0
        for (length in pathSegments.size downTo 1) {
            val candidate = FqName.fromSegments(pathSegments.subList(0, length).map { it.asString() })
            if (symbolProvider.hasPackage(candidate)) {
                declaredPrefixLength = length
                break
            }
        }

        if (declaredPrefixLength == pathSegments.size) return null

        val packageSegmentCount = if (isAllUnderImport) pathSegments.size else pathSegments.size - 1
        return if (declaredPrefixLength < packageSegmentCount) declaredPrefixLength else null
    }


    /**
     * 取得 import 路径中从末尾倒数指定位置的源码元素。
     *
     * 该方法同时支持 PSI source 和 light-tree source，用于把 unresolved-import 诊断
     * 精确定位到失败的限定名片段。
     */
    private fun CfirImport.getSourceForImportSegment(indexFromLast: Int): CjSourceElement? {
        var segmentSource: CjSourceElement = source ?: return null
        repeat(indexFromLast + 1) {
            segmentSource = segmentSource.getChild(IMPORT_PARENT_TOKEN_TYPES, depth = 1) ?: return null
        }

        return if (segmentSource.elementType == CjNodeTypes.REFERENCE_EXPRESSION) {
            segmentSource
        } else {
            segmentSource.getChild(setOf(CjNodeTypes.REFERENCE_EXPRESSION), depth = 1, reverse = true)
        }
    }

    /**
     * 在 source element 的直接或限定深度子树中查找指定类型的子 source。
     *
     * PSI 与 light-tree 两种 source 表示会走不同的子节点遍历路径，但返回值统一包装为
     * CangJie source element，供诊断定位层直接使用。
     */
    private fun CjSourceElement.getChild(
        types: Set<IElementType>,
        index: Int = 0,
        depth: Int = -1,
        reverse: Boolean = false,
    ): CjSourceElement? {
        var targetIndex = index
        var result: CjSourceElement? = null

        when (this) {
            is CjLightSourceElement -> {
                forEachChildOfType(
                    root = lighterASTNode,
                    types = types,
                    depth = depth,
                    reverse = reverse,
                    getElementType = { it.tokenType },
                    getChildren = { it.childrenOf(treeStructure) },
                ) { child ->
                    if (result == null && targetIndex-- == 0) {
                        result = buildChildSourceElement(child)
                    }
                }
            }

            else -> {
                val rootPsi = psi ?: return null
                forEachChildOfType(
                    root = rootPsi,
                    types = types,
                    depth = depth,
                    reverse = reverse,
                    getElementType = { it.node?.elementType },
                    getChildren = { it.children.toList() },
                ) { child ->
                    if (result == null && targetIndex-- == 0) {
                        result = child.toCjPsiSourceElement(kind)
                    }
                }
            }
        }

        return result
    }

    /**
     * 根据 light-tree 子节点构造与当前 source element 对齐的子 source。
     *
     * light-tree 节点的偏移以原始树为基准，因此需要叠加当前 source 与根节点之间的
     * offset delta，才能得到诊断系统期望的文件内偏移。
     */
    private fun CjLightSourceElement.buildChildSourceElement(childNode: LighterASTNode): CjLightSourceElement {
        val offsetDelta = startOffset - lighterASTNode.startOffset
        return childNode.toCjLightSourceElement(
            tree = treeStructure,
            kind = kind,
            startOffset = childNode.startOffset + offsetDelta,
            endOffset = childNode.endOffset + offsetDelta,
        )
    }

    /**
     * 从 IntelliJ flyweight light-tree 结构中读取当前节点的非空子节点列表。
     */
    private fun LighterASTNode.childrenOf(tree: FlyweightCapableTreeStructure<LighterASTNode>): List<LighterASTNode> {
        val childrenRef = Ref<Array<LighterASTNode?>>()
        tree.getChildren(this, childrenRef)
        return childrenRef.get()?.filterNotNull().orEmpty()
    }

    /**
     * 以非递归深度优先方式遍历子树，并处理匹配指定 token 类型的节点。
     *
     * reverse 控制同一层子节点的访问方向，depth 控制最大下探深度；根节点本身不会被
     * 作为匹配结果处理，因此调用方可以直接以当前 source 或 PSI 作为遍历根。
     */
    private fun <T> forEachChildOfType(
        root: T,
        types: Set<IElementType>,
        depth: Int,
        reverse: Boolean,
        getElementType: (T) -> IElementType?,
        getChildren: (T) -> List<T>,
        processChild: (T) -> Unit,
    ) {
        val stack = mutableListOf(root to 0)

        while (stack.isNotEmpty()) {
            val (element, currentDepth) = stack.removeAt(stack.lastIndex)
            val elementType = getElementType(element)

            if (currentDepth != 0 && elementType != null && elementType in types) {
                processChild(element)
            }

            if (depth >= 0 && currentDepth == depth) continue

            val children = getChildren(element)
            val orderedChildren = if (reverse) children else children.asReversed()
            for (child in orderedChildren) {
                stack += child to (currentDepth + 1)
            }
        }
    }

    /**
     * import 路径向父级回退时允许穿过的语法节点类型集合。
     */
    private val IMPORT_PARENT_TOKEN_TYPES = setOf(
        CjNodeTypes.DOT_QUALIFIED_EXPRESSION,
        CjNodeTypes.REFERENCE_EXPRESSION,
    )

    /**
     * 从按名称分组的 binding 中收集当前应立即报告的冲突 import。
     *
     * 与全量重复集合不同，该方法保留第一个目标签名作为基准，只把后续解析到不同目标的
     * import 加入结果，从而让冲突诊断集中落在真正引入冲突的 import 指令上。
     */
    private fun Map<Name, List<CfirResolvedImportBinding>>.collectCurrentConflictingImports(): Set<CfirImport> {
        val result = linkedSetOf<CfirImport>()
        for (bindings in values) {
            val seenTargetSignatures = linkedSetOf<String>()
            for (binding in bindings) {
                val signature = binding.stableTargetSignature()
                if (seenTargetSignatures.isNotEmpty() && signature !in seenTargetSignatures) {
                    result += binding.importDirective
                }
                seenTargetSignatures += signature
            }
        }
        return result
    }

    /**
     * 为 import binding 构造稳定的目标签名。
     *
     * 签名包含 import 文本目标、是否星号导入以及排序后的解析目标集合，用于同名 import
     * 冲突判定时消除目标顺序差异。
     */
    private fun CfirResolvedImportBinding.stableTargetSignature(): String {
        val targetSignatures = targets.map { target -> target.toString() }.sorted()
        return buildString {
            append(importDirective.importedFqName?.asString() ?: "")
            append('|')
            append(importDirective.isAllUnder)
            append('|')
            append(targetSignatures.joinToString(";"))
        }
    }
}
